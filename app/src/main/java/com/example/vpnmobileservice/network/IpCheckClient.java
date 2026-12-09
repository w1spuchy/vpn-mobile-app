package com.example.vpnmobileservice.network;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Проверяет текущий тип сетевого интерфейса и запрашивает внешний публичный IP-адрес устройства.
 */
public class IpCheckClient {

    public enum TransportType {
        VPN,
        WIFI,
        CELLULAR,
        OTHER,
        NONE
    }

    public static class IpInfo {
        private final String ip;
        private final String location;
        private final String org;

        public IpInfo(String ip, String location, String org) {
            this.ip = ip == null ? "" : ip;
            this.location = location == null ? "" : location;
            this.org = org == null ? "" : org;
        }

        public String getIp() {
            return ip;
        }

        public String getLocation() {
            return location;
        }

        public String getOrg() {
            return org;
        }
    }

    public interface IpCheckCallback {
        void onSuccess(IpInfo info);
        void onError(String errorMessage);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    /**
     * Определяет активный тип подключения устройства (VPN / Wi-Fi / Мобильная сеть / Нет сети).
     */
    public TransportType detectTransport(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getApplicationContext()
                .getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return TransportType.NONE;
        }
        Network active = cm.getActiveNetwork();
        if (active == null) {
            return TransportType.NONE;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        if (caps == null) {
            return TransportType.NONE;
        }
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
            return TransportType.VPN;
        }
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return TransportType.WIFI;
        }
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
            return TransportType.CELLULAR;
        }
        return TransportType.OTHER;
    }

    /**
     * Асинхронно запрашивает внешний IP, страну/город и провайдера.
     */
    public void fetchPublicIp(IpCheckCallback callback) {
        executor.execute(() -> {
            try {
                String json = httpGet("https://ipinfo.io/json");
                IpInfo info = parseIpJson(json);
                if (!info.getIp().isEmpty()) {
                    mainHandler.post(() -> callback.onSuccess(info));
                    return;
                }
            } catch (IOException ignored) {
                // Пробуем резервный сервис, если основной недоступен.
            }

            try {
                String fallbackJson = httpGet("https://api.ipify.org?format=json");
                IpInfo info = parseIpJson(fallbackJson);
                if (!info.getIp().isEmpty()) {
                    mainHandler.post(() -> callback.onSuccess(info));
                    return;
                }
                mainHandler.post(() -> callback.onError("Empty IP response"));
            } catch (IOException e) {
                mainHandler.post(() -> callback.onError(e.getMessage() != null ? e.getMessage() : "Network error"));
            }
        });
    }

    /**
     * Разбирает JSON-ответ от сервиса проверки IP (ipinfo.io или api.ipify.org).
     */
    public static IpInfo parseIpJson(String jsonText) {
        if (jsonText == null || jsonText.trim().isEmpty()) {
            return new IpInfo("", "", "");
        }
        String ip = extractJsonField(jsonText, "ip");
        String city = extractJsonField(jsonText, "city");
        String country = extractJsonField(jsonText, "country");
        String org = extractJsonField(jsonText, "org");

        String location;
        if (!city.isEmpty() && !country.isEmpty()) {
            location = city + ", " + country;
        } else if (!country.isEmpty()) {
            location = country;
        } else {
            location = city;
        }
        return new IpInfo(ip, location, org);
    }

    private static String extractJsonField(String json, String fieldName) {
        String keyPattern = "\"" + fieldName + "\"";
        int keyIdx = json.indexOf(keyPattern);
        if (keyIdx < 0) {
            return "";
        }
        int colonIdx = json.indexOf(':', keyIdx + keyPattern.length());
        if (colonIdx < 0) {
            return "";
        }
        int firstQuote = json.indexOf('"', colonIdx + 1);
        if (firstQuote < 0) {
            return "";
        }
        StringBuilder value = new StringBuilder();
        boolean escaped = false;
        for (int i = firstQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                value.append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            } else {
                value.append(c);
            }
        }
        return value.toString().trim();
    }

    private static String httpGet(String urlString) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }
}
