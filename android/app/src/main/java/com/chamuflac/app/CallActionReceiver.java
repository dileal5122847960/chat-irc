package com.chamuflac.app;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** «Rechazar» en el aviso de llamada: lo quita (quien llama deja de esperar a los 45 s). */
public class CallActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancel(CallMessagingService.NOTIF_ID);
    }
}
