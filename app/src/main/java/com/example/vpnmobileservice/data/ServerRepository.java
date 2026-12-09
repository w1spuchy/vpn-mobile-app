package com.example.vpnmobileservice.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.model.VpnServer;
import com.example.vpnmobileservice.model.WireGuardConfigData;
import com.example.vpnmobileservice.settings.AppPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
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

    private final Context resourceContext;
    private final SharedPreferences prefs;
    private final EnvConfigProvider envConfigProvider;
    private final AppPreferences appPreferences;

    public ServerRepository(Context context) {
        this.resourceContext = context;
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.envConfigProvider = new EnvConfigProvider();
        this.appPreferences = new AppPreferences(context);
    }

    /**
     * Возвращает полный список: сервер по умолчанию, пользовательские серверы и PRO-локации.
     */
    public List<VpnServer> getServers() {
        List<VpnServer> result = new ArrayList<>();
        result.add(buildDefaultServer());
        for (CustomServerEntry entry : loadCustomEntries()) {
            result.add(entry.server);
        }
        result.add(new VpnServer(
                "pro_de",
                resourceContext.getString(R.string.server_de_name),
                resourceContext.getString(R.string.server_de_sub),
                true,
                false,
                false
        ));
        result.add(new VpnServer(
                "pro_ch",
                resourceContext.getString(R.string.server_ch_name),
                resourceContext.getString(R.string.server_ch_sub),
                true,
                false,
                false
        ));
        result.add(new VpnServer(
                "pro_sg",
                resourceContext.getString(R.string.server_sg_name),
                resourceContext.getString(R.string.server_sg_sub),
                true,
                false,
                false
        ));
        result.add(new VpnServer(
                "pro_us",
                resourceContext.getString(R.string.server_us_name),
                resourceContext.getString(R.string.server_us_sub),
                true,
                false,
                false
        ));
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
        return buildDefaultServer();
    }

    public void setSelectedServerId(String serverId) {
        prefs.edit().putString(KEY_SELECTED_SERVER_ID, serverId).apply();
    }

    /**
     * Возвращает конфигурацию WireGuard для выбранного сервера с учётом выбранного DNS.
     */
    public WireGuardConfigData getConfigForServer(String serverId) {
        WireGuardConfigData base = null;
        if (DEFAULT_SERVER_ID.equals(serverId)) {
            base = envConfigProvider.getDefaultServerConfig();
        } else {
            for (CustomServerEntry entry : loadCustomEntries()) {
                if (entry.server.getId().equals(serverId)) {
                    base = entry.config;
                    break;
                }
            }
        }
        if (base == null) {
            return new WireGuardConfigData("", "", "", "", WireGuardConfigData.DEFAULT_DNS);
        }
        String dnsMode = appPreferences.getDnsMode();
        if (!AppPreferences.DNS_DEFAULT.equals(dnsMode)) {
            return base.withDns(dnsMode);
        }
        return base;
    }

    /**
     * Добавляет пользовательский сервер WireGuard и сразу выбирает его активным.
     */
    public VpnServer addCustomServer(String name, WireGuardConfigData config) {
        List<CustomServerEntry> entries = loadCustomEntries();
        String id = "custom_" + UUID.randomUUID().toString();
        String fallbackName = resourceContext.getString(R.string.server_custom_fallback);
        String trimmedName = name == null || name.trim().isEmpty() ? fallbackName : name.trim();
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

    private VpnServer buildDefaultServer() {
        return new VpnServer(
                DEFAULT_SERVER_ID,
                resourceContext.getString(R.string.server_default_name),
                resourceContext.getString(R.string.server_default_sub),
                false,
                true,
                false
        );
    }

    private List<CustomServerEntry> loadCustomEntries() {
        List<CustomServerEntry> entries = new ArrayList<>();
        String raw = prefs.getString(KEY_CUSTOM_SERVERS_JSON, "[]");
        String fallbackName = resourceContext.getString(R.string.server_custom_fallback);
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
                        obj.optString("dns", WireGuardConfigData.DEFAULT_DNS),
                        obj.optString("allowedIps", WireGuardConfigData.DEFAULT_ALLOWED_IPS),
                        obj.optString("presharedKey", "")
                );
                if (!id.isEmpty()) {
                    VpnServer server = new VpnServer(
                            id,
                            name.isEmpty() ? fallbackName : name,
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
                obj.put("allowedIps", entry.config.getAllowedIps());
                obj.put("presharedKey", entry.config.getPresharedKey());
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
