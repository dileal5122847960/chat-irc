-- =====================================================================
-- 0017 — Fotos, videos, audios y documentos en los grupos de amigos
-- • El archivo se cifra EN EL DISPOSITIVO (AES-GCM, clave nueva por archivo) y se sube cifrado al
--   almacenamiento privado "group-files", carpeta = id del grupo. Solo los miembros pueden subir,
--   bajar y borrar en la carpeta de su grupo. La clave viaja en el mensaje (cifrado por dispositivo),
--   así que el servidor nunca puede abrir el archivo.
-- • Se borran a los 7 días: group_files guarda el vencimiento y cualquier miembro, al abrir la app,
--   borra los vencidos de sus grupos (expired_group_files + borrado del archivo).
-- • Máximo 25 MB por archivo.
-- =====================================================================

insert into storage.buckets (id, name, public, file_size_limit)
values ('group-files', 'group-files', false, 26214400)
on conflict (id) do nothing;

create table if not exists public.group_files (
  path        text primary key,              -- <grupo>/<id>.bin
  group_id    uuid not null references public.groups (id) on delete cascade,
  uploader    bigint not null,
  size        bigint not null default 0,
  created_at  timestamptz not null default now(),
  expires_at  timestamptz not null default now() + interval '7 days'
);
create index if not exists group_files_expiry on public.group_files (group_id, expires_at);
alter table public.group_files enable row level security; -- sin políticas: solo con funciones

-- Grupo de una ruta "<uuid>/<archivo>" (null si no lo es)
create or replace function public.group_of_path(p_name text)
returns uuid language sql immutable set search_path = '' as $$
  select case when split_part(p_name, '/', 1) ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
              then split_part(p_name, '/', 1)::uuid end;
$$;

drop policy if exists "group_files_upload" on storage.objects;
create policy "group_files_upload" on storage.objects for insert to authenticated
  with check (bucket_id = 'group-files' and public.is_group_member(public.group_of_path(name)));
drop policy if exists "group_files_read" on storage.objects;
create policy "group_files_read" on storage.objects for select to authenticated
  using (bucket_id = 'group-files' and public.is_group_member(public.group_of_path(name)));
drop policy if exists "group_files_delete" on storage.objects;
create policy "group_files_delete" on storage.objects for delete to authenticated
  using (bucket_id = 'group-files' and public.is_group_member(public.group_of_path(name)));

-- Anotar un archivo recién subido (para poder borrarlo a los 7 días)
create or replace function public.register_group_file(p_path text, p_size bigint)
returns void language plpgsql security definer set search_path = '' as $$
declare g uuid := public.group_of_path(p_path);
begin
  if g is null or not public.is_group_member(g) then raise exception 'No eres parte de este grupo' using errcode = '42501'; end if;
  insert into public.group_files (path, group_id, uploader, size) values (p_path, g, public.my_number(), greatest(0, p_size))
  on conflict (path) do nothing;
end;
$$;

-- Archivos vencidos de mis grupos: se quitan de la lista y se devuelven para borrarlos del almacenamiento
create or replace function public.expired_group_files()
returns setof text language sql security definer set search_path = '' as $$
  delete from public.group_files f
  where f.expires_at < now()
    and exists (select 1 from public.group_members m where m.group_id = f.group_id and m.user_number = public.my_number())
  returning f.path;
$$;

revoke all on function public.register_group_file(text, bigint) from public, anon;
grant execute on function public.register_group_file(text, bigint) to authenticated;
revoke all on function public.expired_group_files() from public, anon;
grant execute on function public.expired_group_files() to authenticated;
grant execute on function public.group_of_path(text) to authenticated;
