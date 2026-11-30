package com.chamuflac.app;

import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    /** Para que una llamada con la app abierta la atienda la propia app (no el aviso a pantalla completa). */
    static volatile boolean inForeground = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        handleCall(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleCall(intent);
    }

    @Override
    public void onResume() { super.onResume(); inForeground = true; }

    @Override
    public void onPause() { super.onPause(); inForeground = false; }

    /** Abierta desde una llamada: se muestra encima de la pantalla de bloqueo y la enciende. */
    private void handleCall(Intent intent) {
        if (intent == null || !intent.getBooleanExtra("chamuflac_call", false)) return;
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).cancel(CallMessagingService.NOTIF_ID);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null) km.requestDismissKeyguard(this, null);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        }
    }
}
