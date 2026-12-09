package com.example.vpnmobileservice.vpn;

import com.example.vpnmobileservice.model.WireGuardConfigData;
import com.wireguard.config.BadConfigException;
import com.wireguard.config.Config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;

/**
 * Собирает и валидирует объект конфигурации библиотеки WireGuard из параметров подключения.
 */
public final class WireGuardConfigBuilder {

    private static final int PERSISTENT_KEEPALIVE_SECONDS = 25;

    private WireGuardConfigBuilder() {
    }

    /**
     * Формирует клиентский объект {@link Config} для запуска WireGuard-туннеля.
     */
    public static Config build(WireGuardConfigData data) throws BadConfigException, IOException {
        if (data == null || !data.isComplete()) {
            throw new IllegalArgumentException("Incomplete WireGuard configuration");
        }
        String wgText = toIniString(data);
        try (BufferedReader reader = new BufferedReader(new StringReader(wgText))) {
            return Config.parse(reader);
        }
    }

    /**
     * Собирает локальный INI-текст клиентской конфигурации ([Interface] и [Peer]).
     * Приватный ключ устройства используется только локально и никуда не передаётся по сети.
     */
    public static String toIniString(WireGuardConfigData data) {
        StringBuilder sb = new StringBuilder();
        sb.append("[Interface]\n");
        sb.append("PrivateKey = ").append(data.getClientPrivateKey()).append('\n');
        sb.append("Address = ").append(data.getClientAddress()).append('\n');
        if (!data.getDns().isEmpty()) {
            sb.append("DNS = ").append(data.getDns()).append('\n');
        }
        sb.append('\n');
        sb.append("[Peer]\n");
        sb.append("PublicKey = ").append(data.getServerPublicKey()).append('\n');
        if (!data.getPresharedKey().isEmpty()) {
            sb.append("PresharedKey = ").append(data.getPresharedKey()).append('\n');
        }
        sb.append("Endpoint = ").append(data.getEndpoint()).append('\n');
        sb.append("AllowedIPs = ").append(data.getAllowedIps()).append('\n');
        sb.append("PersistentKeepalive = ").append(PERSISTENT_KEEPALIVE_SECONDS).append('\n');
        return sb.toString();
    }
}
