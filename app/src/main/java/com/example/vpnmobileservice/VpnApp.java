package com.example.vpnmobileservice;

import android.app.Application;
import android.content.Context;

import com.example.vpnmobileservice.network.NetworkMonitor;
import com.example.vpnmobileservice.settings.AppPreferences;
import com.example.vpnmobileservice.vpn.VpnTunnelManager;

/**
 * Точка инициализации приложения: настройки оформления, мониторинг сети и менеджер VPN-туннеля.
 */
public class VpnApp extends Application {

    private NetworkMonitor networkMonitor;
    private VpnTunnelManager vpnTunnelManager;

    @Override
    public void onCreate() {
        super.onCreate();
        new AppPreferences(this).applyStartupSettings();
        networkMonitor = new NetworkMonitor(this);
        networkMonitor.start();
        vpnTunnelManager = new VpnTunnelManager(this);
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

    public static VpnTunnelManager getVpnTunnelManager(Context context) {
        Context app = context.getApplicationContext();
        if (app instanceof VpnApp) {
            return ((VpnApp) app).vpnTunnelManager;
        }
        return new VpnTunnelManager(app);
    }
}
