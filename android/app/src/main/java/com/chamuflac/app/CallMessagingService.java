package com.chamuflac.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import com.capacitorjs.plugins.pushnotifications.MessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

/**
 * Avisos push de ChamuFlac.
 * Las llamadas llegan como mensaje de datos (sin «notification»): así este servicio se ejecuta
 * aunque la app esté cerrada y muestra la llamada a PANTALLA COMPLETA sobre la pantalla de
 * bloqueo (como una llamada de teléfono), con tono y vibración, y botones Contestar / Rechazar.
 * Todo lo demás sigue como siempre (complemento de avisos de Capacitor).
 */
public class CallMessagingService extends MessagingService {
    static final String CHANNEL = "incoming_calls";
    static final int NOTIF_ID = 4711;

    @Override
    public void onMessageReceived(@NonNull RemoteMessage msg) {
        Map<String, String> d = msg.getData();
        if ("call".equals(d.get("kind")) && msg.getNotification() == null && !MainActivity.inForeground) {
            showIncomingCall(this, d);
            return;
        }
        super.onMessageReceived(msg);
    }

    static void showIncomingCall(Context ctx, Map<String, String> d) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        Uri ring = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Llamadas entrantes", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Llamadas y videollamadas de tus amigos");
            ch.setSound(ring, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[] { 0, 800, 600, 800, 600, 800 });
            ch.setLockscreenVisibility(NotificationCompat.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        String nick = d.get("nick") != null ? d.get("nick") : "ChamuFlac";
        boolean video = "1".equals(d.get("video"));
        Uri base = Uri.parse("com.chamuflac.app://call").buildUpon()
            .appendQueryParameter("from", nz(d.get("from")))
            .appendQueryParameter("id", nz(d.get("id")))
            .appendQueryParameter("nick", nick)
            .appendQueryParameter("video", video ? "1" : "0").build();
        PendingIntent open = activity(ctx, base, 1);                                              // pantalla completa / tocar el aviso
        PendingIntent answer = activity(ctx, base.buildUpon().appendQueryParameter("answer", "1").build(), 2);
        Intent dec = new Intent(ctx, CallActionReceiver.class).setAction("decline");
        PendingIntent decline = PendingIntent.getBroadcast(ctx, 3, dec, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_chamuflac)
            .setContentTitle(nick)
            .setContentText(video ? "📹 Videollamada entrante" : "📞 Llamada entrante")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(ring)
            .setOngoing(true)
            .setAutoCancel(true)
            .setTimeoutAfter(45000)                     // si nadie contesta, el aviso se va solo
            .setContentIntent(open)
            .setFullScreenIntent(open, true)             // sobre la pantalla de bloqueo
            .addAction(0, "Rechazar", decline)
            .addAction(0, "Contestar", answer);
        nm.notify(NOTIF_ID, b.build());
    }

    private static PendingIntent activity(Context ctx, Uri uri, int code) {
        Intent i = new Intent(Intent.ACTION_VIEW, uri, ctx, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("chamuflac_call", true);
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
