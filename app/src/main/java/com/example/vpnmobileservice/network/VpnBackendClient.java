package com.example.vpnmobileservice.network;

import com.example.vpnmobileservice.model.VpnServer;
import com.example.vpnmobileservice.model.WireGuardConfigData;

/**
 * Клиент взаимодействия с логикой сервера управления:
 * проверяет токен авторизации, подписку для платных серверов и выдаёт параметры подключения WireGuard.
 */
public class VpnBackendClient {

    public enum Status {
        GRANTED,
        AUTH_REQUIRED,
        SUBSCRIPTION_REQUIRED,
        CONFIG_MISSING
    }

    public static class ProvisionResult {
        private final Status status;
        private final WireGuardConfigData config;

        private ProvisionResult(Status status, WireGuardConfigData config) {
            this.status = status;
            this.config = config;
        }

        public static ProvisionResult granted(WireGuardConfigData config) {
            return new ProvisionResult(Status.GRANTED, config);
        }

        public static ProvisionResult error(Status status) {
            return new ProvisionResult(status, null);
        }

        public Status getStatus() {
            return status;
        }

        public WireGuardConfigData getConfig() {
            return config;
        }
    }

    /**
     * Проверяет права пользователя на выбранный сервер и формирует клиентскую конфигурацию WireGuard.
     */
    public ProvisionResult requestVpnConfiguration(
            String accessToken,
            boolean hasActiveSubscription,
            VpnServer server,
            WireGuardConfigData localEnvOrServerConfig
    ) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            return ProvisionResult.error(Status.AUTH_REQUIRED);
        }

        // Сервер управления проверяет права пользователя: для платного сервера нужна активная подписка.
        if (server.isPaid() && !hasActiveSubscription) {
            return ProvisionResult.error(Status.SUBSCRIPTION_REQUIRED);
        }

        // В системе с бэкендом здесь отправляется POST /devices с Bearer-токеном, server_id и публичным ключом
        // устройства; бэкенд регистрирует Peer на VPS и возвращает endpoint, server_public_key, vpn_address, dns.
        // Так как бэкенда нет, берём готовые переменные из локального конфига (vpn-config.properties / свой сервер).
        if (localEnvOrServerConfig == null || !localEnvOrServerConfig.isComplete()) {
            return ProvisionResult.error(Status.CONFIG_MISSING);
        }

        return ProvisionResult.granted(localEnvOrServerConfig);
    }
}
