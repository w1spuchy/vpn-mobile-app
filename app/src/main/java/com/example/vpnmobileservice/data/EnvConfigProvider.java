package com.example.vpnmobileservice.data;

import com.example.vpnmobileservice.BuildConfig;
import com.example.vpnmobileservice.model.WireGuardConfigData;

/**
 * Читает параметры WireGuard из локального окружения (vpn-config.properties -> BuildConfig),
 * подставленные при сборке приложения.
 */
public class EnvConfigProvider {

    public WireGuardConfigData getDefaultServerConfig() {
        return new WireGuardConfigData(
                BuildConfig.DEFAULT_WG_ENDPOINT,
                BuildConfig.DEFAULT_WG_SERVER_PUBLIC_KEY,
                BuildConfig.DEFAULT_WG_CLIENT_PRIVATE_KEY,
                BuildConfig.DEFAULT_WG_CLIENT_ADDRESS,
                BuildConfig.DEFAULT_WG_DNS,
                BuildConfig.DEFAULT_WG_ALLOWED_IPS,
                BuildConfig.DEFAULT_WG_PRESHARED_KEY
        );
    }
}
