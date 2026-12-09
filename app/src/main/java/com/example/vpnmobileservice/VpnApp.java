package com.example.vpnmobileservice;

import android.app.Application;
import android.content.Context;

import com.example.vpnmobileservice.network.NetworkMonitor;
import com.example.vpnmobileservice.settings.AppPreferences;

/**
 * Точка инициализации приложения: применяет настройки оформления и запускает мониторинг сети.
 */
public class VpnApp extends Application {

    private NetworkMonitor networkMonitor;

    @Override
    public void onCreate() {
        super.onCreate();
        new AppPreferences(this).applyStartupSettings();
        networkMonitor = new NetworkMonitor(this);
        networkMonitor.start();
    }

    public static NetworkMonitor getNetworkMonitor(Context context) {
        Context app = context.getApplicationContext();
        if (app instanceof VpnApp) {
            return ((VpnApp) app).networkMonitor;
        }
        NetworkMonitor fallback = new NetworkMonitor(app);
        fallback.start();
        return fallback;
    }
}
