package com.example.vpnmobileservice.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Локальный журнал последних событий и подключений приложения.
 */
public class ConnectionLogRepository {

    private static final String PREFS_NAME = "vpn_connection_logs";
    private static final String KEY_LOGS_JSON = "logs_json";
    private static final int MAX_ENTRIES = 50;

    private final SharedPreferences prefs;

    public ConnectionLogRepository(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Записывает новое событие с текущей отметкой времени в начало журнала.
     */
    public void addLog(String message) {
        if (message == null || message.trim().isEmpty()) {
            return;
        }
        String timestamp = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
        String entry = "[" + timestamp + "] " + message.trim();

        List<String> current = getLogs();
        List<String> updated = new ArrayList<>();
        updated.add(entry);
        for (int i = 0; i < current.size() && updated.size() < MAX_ENTRIES; i++) {
            updated.add(current.get(i));
        }

        JSONArray array = new JSONArray();
        for (String item : updated) {
            array.put(item);
        }
        prefs.edit().putString(KEY_LOGS_JSON, array.toString()).apply();
    }

    /**
     * Возвращает список записей журнала от новых к старым.
     */
    public List<String> getLogs() {
        List<String> result = new ArrayList<>();
        String raw = prefs.getString(KEY_LOGS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                String item = array.optString(i, "");
                if (!item.isEmpty()) {
                    result.add(item);
                }
            }
        } catch (JSONException ignored) {
            return new ArrayList<>();
        }
        return result;
    }

    public void clearLogs() {
        prefs.edit().remove(KEY_LOGS_JSON).apply();
    }
}
