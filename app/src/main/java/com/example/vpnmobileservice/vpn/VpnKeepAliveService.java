package com.example.vpnmobileservice.vpn;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.vpnmobileservice.VpnApp;
import com.example.vpnmobileservice.notification.VpnNotificationHelper;

/**
 * Сервис переднего плана (Foreground Service), удерживающий процесс приложения и VPN-туннель
 * активными в фоне при сворачивании приложения или переходе в другие программы.
 */
public class VpnKeepAliveService extends Service {

    public static final String ACTION_START = "com.example.vpnmobileservice.action.START_FG";
    public static final String ACTION_STOP = "com.example.vpnmobileservice.action.STOP_FG";
    public static final String ACTION_DISCONNECT = "com.example.vpnmobileservice.action.DISCONNECT_VPN";
    public static final String EXTRA_SERVER_NAME = "extra_server_name";

    public static void startForServer(Context context, String serverName) {
        Context app = context.getApplicationContext();
        Intent intent = new Intent(app, VpnKeepAliveService.class);
        intent.setAction(ACTION_START);
        intent.putExtra(EXTRA_SERVER_NAME, serverName);
        ContextCompat.startForegroundService(app, intent);
    }

    public static void stopService(Context context) {
        Context app = context.getApplicationContext();
        Intent intent = new Intent(app, VpnKeepAliveService.class);
        app.stopService(intent);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        if (ACTION_DISCONNECT.equals(action)) {
            VpnApp.getVpnTunnelManager(this).disconnect();
            stopForegroundCompat();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_STOP.equals(action)) {
            stopForegroundCompat();
            stopSelf();
            return START_NOT_STICKY;
        }

        String serverName = intent != null ? intent.getStringExtra(EXTRA_SERVER_NAME) : null;
        if (serverName == null || serverName.trim().isEmpty()) {
            serverName = "WireGuard";
        }

        VpnNotificationHelper helper = new VpnNotificationHelper(this);
        PendingIntent disconnectPendingIntent = createDisconnectPendingIntent();
        Notification notification = helper.buildForegroundNotification(serverName, disconnectPendingIntent);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                    VpnNotificationHelper.NOTIFICATION_ID_FOREGROUND,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(VpnNotificationHelper.NOTIFICATION_ID_FOREGROUND, notification);
        }

        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        stopForegroundCompat();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE);
    }

    private PendingIntent createDisconnectPendingIntent() {
        Intent disconnectIntent = new Intent(this, VpnKeepAliveService.class);
        disconnectIntent.setAction(ACTION_DISCONNECT);
        return PendingIntent.getService(
                this,
                1,
                disconnectIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
