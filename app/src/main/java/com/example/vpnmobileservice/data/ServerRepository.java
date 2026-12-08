package com.example.vpnmobileservice.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.vpnmobileservice.model.VpnServer;
import com.example.vpnmobileservice.model.WireGuardConfigData;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Хранилище встроенных серверов, пользовательских серверов WireGuard и выбранной локации.
 */
public class ServerRepository {

    public static final String DEFAULT_SERVER_ID = "default_wg";

    private static final String PREFS_NAME = "vpn_app_prefs";
    private static final String KEY_SELECTED_SERVER_ID = "selected_server_id";
    private static final String KEY_CUSTOM_SERVERS_JSON = "custom_servers_json";

    private static final VpnServer DEFAULT_SERVER = new VpnServer(
            DEFAULT_SERVER_ID,
            "Нидерланды",
            "Основной сервер • WireGuard",
            false,
            true,
            false
    );

    private static final List<VpnServer> PRO_SERVERS = Collections.unmodifiableList(Arrays.asList(
            new VpnServer("pro_de", "Германия", "Франкфурт • 24 мс", true, false, false),
            new VpnServer("pro_ch", "Швейцария", "Цюрих • 31 мс", true, false, false),
            new VpnServer("pro_sg", "Сингапур", "Сингапур • 95 мс", true, false, false),
            new VpnServer("pro_us", "США", "Нью-Йорк • 88 мс", true, false, false)
    ));

    private final SharedPreferences prefs;
    private final EnvConfigProvider envConfigProvider;

    public ServerRepository(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.envConfigProvider = new EnvConfigProvider();
    }

    /**
     * Возвращает полный список: сервер по умолчанию, пользовательские серверы и PRO-локации.
     */
    public List<VpnServer> getServers() {
        List<VpnServer> result = new ArrayList<>();
        result.add(DEFAULT_SERVER);
        for (CustomServerEntry entry : loadCustomEntries()) {
            result.add(entry.server);
        }
        result.addAll(PRO_SERVERS);
        return result;
    }

    /**
     * Возвращает текущий выбранный сервер (по умолчанию — основной бесплатный сервер).
     */
    public VpnServer getSelectedServer() {
        String selectedId = prefs.getString(KEY_SELECTED_SERVER_ID, DEFAULT_SERVER_ID);
        for (VpnServer server : getServers()) {
            if (server.getId().equals(selectedId)) {
                return server;
            }
        }
        return DEFAULT_SERVER;
    }

    public void setSelectedServerId(String serverId) {
        prefs.edit().putString(KEY_SELECTED_SERVER_ID, serverId).apply();
    }

    /**
     * Возвращает конфигурацию WireGuard для выбранного сервера.
     */
    public WireGuardConfigData getConfigForServer(String serverId) {
        if (DEFAULT_SERVER_ID.equals(serverId)) {
            return envConfigProvider.getDefaultServerConfig();
        }
        for (CustomServerEntry entry : loadCustomEntries()) {
            if (entry.server.getId().equals(serverId)) {
                return entry.config;
            }
        }
        return new WireGuardConfigData("", "", "", "", WireGuardConfigData.DEFAULT_DNS);
    }

    /**
     * Добавляет пользовательский сервер WireGuard и сразу выбирает его активным.
     */
    public VpnServer addCustomServer(String name, WireGuardConfigData config) {
        List<CustomServerEntry> entries = loadCustomEntries();
        String id = "custom_" + UUID.randomUUID().toString();
        String trimmedName = name == null || name.trim().isEmpty() ? "Мой сервер" : name.trim();
        VpnServer server = new VpnServer(
                id,
                trimmedName,
                config.getEndpoint(),
                false,
                true,
                true
        );
        entries.add(new CustomServerEntry(server, config));
        saveCustomEntries(entries);
        setSelectedServerId(id);
        return server;
    }

    /**
     * Удаляет пользовательский сервер. Если он был выбран, возвращает выбор на основной сервер.
     */
    public void deleteCustomServer(String serverId) {
        List<CustomServerEntry> entries = loadCustomEntries();
        List<CustomServerEntry> updated = new ArrayList<>();
        for (CustomServerEntry entry : entries) {
            if (!entry.server.getId().equals(serverId)) {
                updated.add(entry);
            }
        }
        saveCustomEntries(updated);
        if (serverId.equals(prefs.getString(KEY_SELECTED_SERVER_ID, DEFAULT_SERVER_ID))) {
            setSelectedServerId(DEFAULT_SERVER_ID);
        }
    }

    private List<CustomServerEntry> loadCustomEntries() {
        List<CustomServerEntry> entries = new ArrayList<>();
        String raw = prefs.getString(KEY_CUSTOM_SERVERS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String id = obj.optString("id");
                String name = obj.optString("name");
                WireGuardConfigData config = new WireGuardConfigData(
                        obj.optString("endpoint"),
                        obj.optString("serverPublicKey"),
                        obj.optString("clientPrivateKey"),
                        obj.optString("clientAddress"),
                        obj.optString("dns", WireGuardConfigData.DEFAULT_DNS)
                );
                if (!id.isEmpty()) {
                    VpnServer server = new VpnServer(
                            id,
                            name.isEmpty() ? "Мой сервер" : name,
                            config.getEndpoint(),
                            false,
                            true,
                            true
                    );
                    entries.add(new CustomServerEntry(server, config));
                }
            }
        } catch (JSONException ignored) {
            return new ArrayList<>();
        }
        return entries;
    }

    private void saveCustomEntries(List<CustomServerEntry> entries) {
        JSONArray array = new JSONArray();
        for (CustomServerEntry entry : entries) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", entry.server.getId());
                obj.put("name", entry.server.getName());
                obj.put("endpoint", entry.config.getEndpoint());
                obj.put("serverPublicKey", entry.config.getServerPublicKey());
                obj.put("clientPrivateKey", entry.config.getClientPrivateKey());
                obj.put("clientAddress", entry.config.getClientAddress());
                obj.put("dns", entry.config.getDns());
                array.put(obj);
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_CUSTOM_SERVERS_JSON, array.toString()).apply();
    }

    private static class CustomServerEntry {
        final VpnServer server;
        final WireGuardConfigData config;

        CustomServerEntry(VpnServer server, WireGuardConfigData config) {
            this.server = server;
            this.config = config;
        }
    }
}
