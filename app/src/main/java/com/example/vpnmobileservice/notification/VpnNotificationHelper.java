package com.example.vpnmobileservice.notification;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.ui.MainActivity;

/**
 * Помощник создания каналов и отправки локальных уведомлений Android
 * (постоянное уведомление фонового сервиса, подключение к VPN, потеря сети).
 */
public class VpnNotificationHelper {

    public static final int NOTIFICATION_ID_FOREGROUND = 1001;
    public static final int NOTIFICATION_ID_CONNECTED = 1002;
    public static final int NOTIFICATION_ID_NO_NETWORK = 1003;

    private static final String CHANNEL_SESSION = "vpn_active_session";
    private static final String CHANNEL_ALERTS = "vpn_status_alerts";

    private final Context appContext;
    private final NotificationManager systemManager;

    public VpnNotificationHelper(Context context) {
        this.appContext = context.getApplicationContext();
        this.systemManager = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
        ensureChannels();
    }

    /**
     * Создаёт каналы уведомлений (обязательно для Android 8.0 / API 26+).
     */
    public void ensureChannels() {
        if (systemManager == null) {
            return;
        }
        NotificationChannel sessionChannel = new NotificationChannel(
                CHANNEL_SESSION,
                appContext.getString(R.string.notif_channel_session_name),
                NotificationManager.IMPORTANCE_LOW
        );
        sessionChannel.setDescription(appContext.getString(R.string.notif_channel_session_desc));
        sessionChannel.setShowBadge(false);

        NotificationChannel alertsChannel = new NotificationChannel(
                CHANNEL_ALERTS,
                appContext.getString(R.string.notif_channel_alerts_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        alertsChannel.setDescription(appContext.getString(R.string.notif_channel_alerts_desc));

        systemManager.createNotificationChannel(sessionChannel);
        systemManager.createNotificationChannel(alertsChannel);
    }

    /**
     * Строит постоянное уведомление для удержания VPN-сервиса в фоновом режиме (Foreground Service).
     */
    public Notification buildForegroundNotification(
            String serverName,
            @Nullable PendingIntent disconnectActionIntent
    ) {
        ensureChannels();
        NotificationCompat.Builder builder = new NotificationCompat.Builder(appContext, CHANNEL_SESSION)
                .setSmallIcon(R.drawable.ic_vpn_shield)
                .setContentTitle(appContext.getString(R.string.notif_foreground_title))
                .setContentText(appContext.getString(R.string.notif_foreground_text, serverName))
                .setContentIntent(createOpenAppPendingIntent())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_LOW);

        if (disconnectActionIntent != null) {
            builder.addAction(
                    R.drawable.ic_power,
                    appContext.getString(R.string.notif_action_disconnect),
                    disconnectActionIntent
            );
        }
        return builder.build();
    }

    /**
     * Показывает локальное уведомление об успешном подключении к VPN-серверу.
     */
    public void notifyVpnConnected(String serverName) {
        if (!canPostNotifications()) {
            return;
        }
        Notification notification = new NotificationCompat.Builder(appContext, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_vpn_shield)
                .setContentTitle(appContext.getString(R.string.notif_connected_title))
                .setContentText(appContext.getString(R.string.notif_connected_text, serverName))
                .setContentIntent(createOpenAppPendingIntent())
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build();
        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID_CONNECTED, notification);
    }

    public void cancelConnectedNotification() {
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID_CONNECTED);
    }

    /**
     * Показывает локальное уведомление об отсутствии интернет-соединения.
     */
    public void notifyNetworkLost() {
        if (!canPostNotifications()) {
            return;
        }
        Notification notification = new NotificationCompat.Builder(appContext, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_info)
                .setContentTitle(appContext.getString(R.string.notif_no_network_title))
                .setContentText(appContext.getString(R.string.notif_no_network_text))
                .setContentIntent(createOpenAppPendingIntent())
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build();
        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID_NO_NETWORK, notification);
    }

    public void cancelNetworkLostNotification() {
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID_NO_NETWORK);
    }

    public boolean canPostNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private PendingIntent createOpenAppPendingIntent() {
        Intent intent = new Intent(appContext, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                appContext,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
