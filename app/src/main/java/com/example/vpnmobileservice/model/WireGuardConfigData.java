package com.example.vpnmobileservice.model;

/**
 * Клиентские параметры подключения к WireGuard-серверу.
 * Хранятся локально на устройстве и не попадают в Git.
 */
public class WireGuardConfigData {

    public static final String DEFAULT_DNS = "1.1.1.1";
    public static final String DEFAULT_ALLOWED_IPS = "0.0.0.0/0";

    private final String endpoint;
    private final String serverPublicKey;
    private final String clientPrivateKey;
    private final String clientAddress;
    private final String dns;
    private final String allowedIps;
    private final String presharedKey;

    public WireGuardConfigData(
            String endpoint,
            String serverPublicKey,
            String clientPrivateKey,
            String clientAddress,
            String dns
    ) {
        this(endpoint, serverPublicKey, clientPrivateKey, clientAddress, dns, DEFAULT_ALLOWED_IPS, "");
    }

    public WireGuardConfigData(
            String endpoint,
            String serverPublicKey,
            String clientPrivateKey,
            String clientAddress,
            String dns,
            String allowedIps
    ) {
        this(endpoint, serverPublicKey, clientPrivateKey, clientAddress, dns, allowedIps, "");
    }

    public WireGuardConfigData(
            String endpoint,
            String serverPublicKey,
            String clientPrivateKey,
            String clientAddress,
            String dns,
            String allowedIps,
            String presharedKey
    ) {
        this.endpoint = safeTrim(endpoint);
        this.serverPublicKey = safeTrim(serverPublicKey);
        this.clientPrivateKey = safeTrim(clientPrivateKey);
        this.clientAddress = safeTrim(clientAddress);
        String trimmedDns = safeTrim(dns);
        this.dns = trimmedDns.isEmpty() ? DEFAULT_DNS : trimmedDns;
        String trimmedAllowed = safeTrim(allowedIps);
        this.allowedIps = trimmedAllowed.isEmpty() ? DEFAULT_ALLOWED_IPS : trimmedAllowed;
        this.presharedKey = safeTrim(presharedKey);
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getServerPublicKey() {
        return serverPublicKey;
    }

    public String getClientPrivateKey() {
        return clientPrivateKey;
    }

    public String getClientAddress() {
        return clientAddress;
    }

    public String getDns() {
        return dns;
    }

    public String getAllowedIps() {
        return allowedIps;
    }

    public String getPresharedKey() {
        return presharedKey;
    }

    /**
     * Проверяет, что заполнены все обязательные поля для запуска туннеля.
     */
    public boolean isComplete() {
        return !endpoint.isEmpty()
                && !serverPublicKey.isEmpty()
                && !clientPrivateKey.isEmpty()
                && !clientAddress.isEmpty();
    }

    /**
     * Возвращает новый объект с обновлённым адресом сервера (IP:порт или домен:порт).
     */
    public WireGuardConfigData withEndpoint(String newEndpoint) {
        return new WireGuardConfigData(
                newEndpoint,
                serverPublicKey,
                clientPrivateKey,
                clientAddress,
                dns,
                allowedIps,
                presharedKey
        );
    }

    /**
     * Возвращает копию конфигурации с переопределённым DNS-сервером.
     */
    public WireGuardConfigData withDns(String newDns) {
        return new WireGuardConfigData(
                endpoint,
                serverPublicKey,
                clientPrivateKey,
                clientAddress,
                newDns,
                allowedIps,
                presharedKey
        );
    }

    /**
     * Разбирает стандартный текст клиентского .conf-файла WireGuard.
     */
    public static WireGuardConfigData fromWireGuardConf(String confText) {
        String endpoint = "";
        String serverPublicKey = "";
        String clientPrivateKey = "";
        String clientAddress = "";
        String dns = DEFAULT_DNS;
        String allowedIps = DEFAULT_ALLOWED_IPS;
        String presharedKey = "";

        if (confText == null || confText.trim().isEmpty()) {
            return new WireGuardConfigData("", "", "", "", DEFAULT_DNS);
        }

        String section = "";
        String[] lines = confText.split("\\r?\\n");
        for (String rawLine : lines) {
            String line = stripComment(rawLine).trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length() - 1).trim().toLowerCase();
                continue;
            }
            int eqIndex = line.indexOf('=');
            if (eqIndex <= 0) {
                continue;
            }
            String key = line.substring(0, eqIndex).trim().toLowerCase();
            String value = line.substring(eqIndex + 1).trim();

            if ("interface".equals(section)) {
                if ("privatekey".equals(key)) {
                    clientPrivateKey = value;
                } else if ("address".equals(key)) {
                    clientAddress = firstCommaValue(value);
                } else if ("dns".equals(key)) {
                    dns = firstCommaValue(value);
                }
            } else if ("peer".equals(section)) {
                if ("publickey".equals(key)) {
                    serverPublicKey = value;
                } else if ("presharedkey".equals(key)) {
                    presharedKey = value;
                } else if ("endpoint".equals(key)) {
                    endpoint = value;
                } else if ("allowedips".equals(key) && !value.isEmpty()) {
                    allowedIps = value;
                }
            }
        }

        return new WireGuardConfigData(
                endpoint,
                serverPublicKey,
                clientPrivateKey,
                clientAddress,
                dns,
                normalizeAllowedIps(allowedIps, clientAddress),
                presharedKey
        );
    }

    private static String normalizeAllowedIps(String rawAllowedIps, String clientAddr) {
        if (rawAllowedIps == null || rawAllowedIps.trim().isEmpty()) {
            return DEFAULT_ALLOWED_IPS;
        }
        boolean clientHasIpv6 = clientAddr != null && clientAddr.contains(":");
        if (clientHasIpv6) {
            return rawAllowedIps.trim();
        }
        StringBuilder filtered = new StringBuilder();
        for (String part : rawAllowedIps.split(",")) {
            String token = part.trim();
            if (!token.isEmpty() && !token.contains(":")) {
                if (filtered.length() > 0) {
                    filtered.append(", ");
                }
                filtered.append(token);
            }
        }
        return filtered.length() > 0 ? filtered.toString() : DEFAULT_ALLOWED_IPS;
    }

    private static String stripComment(String line) {
        int hashIndex = line.indexOf('#');
        return hashIndex >= 0 ? line.substring(0, hashIndex) : line;
    }

    private static String firstCommaValue(String value) {
        int commaIndex = value.indexOf(',');
        return (commaIndex >= 0 ? value.substring(0, commaIndex) : value).trim();
    }

    private static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }
}
