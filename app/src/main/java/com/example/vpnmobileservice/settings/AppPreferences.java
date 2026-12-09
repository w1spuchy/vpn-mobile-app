package com.example.vpnmobileservice.settings;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/**
 * Хранит пользовательские настройки оформления (тема, язык интерфейса) и выбранный DNS-сервер.
 */
public class AppPreferences {

    public static final String DNS_DEFAULT = "default";
    public static final String DNS_CLOUDFLARE = "1.1.1.1";
    public static final String DNS_GOOGLE = "8.8.8.8";
    public static final String DNS_ADGUARD = "94.140.14.14";

    public static final String LANG_RU = "ru";
    public static final String LANG_EN = "en";

    private static final String PREFS_NAME = "vpn_settings_prefs";
    private static final String KEY_DARK_THEME = "dark_theme_enabled";
    private static final String KEY_LANGUAGE = "app_language";
    private static final String KEY_DNS_MODE = "dns_mode";

    private final SharedPreferences prefs;

    public AppPreferences(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isDarkTheme() {
        return prefs.getBoolean(KEY_DARK_THEME, true);
    }

    public void setDarkTheme(boolean dark) {
        prefs.edit().putBoolean(KEY_DARK_THEME, dark).apply();
        applyTheme(dark);
    }

    public String getLanguage() {
        return prefs.getString(KEY_LANGUAGE, LANG_RU);
    }

    public void setLanguage(String languageCode) {
        String code = LANG_EN.equals(languageCode) ? LANG_EN : LANG_RU;
        prefs.edit().putString(KEY_LANGUAGE, code).apply();
        applyLanguage(code);
    }

    public String getDnsMode() {
        return prefs.getString(KEY_DNS_MODE, DNS_DEFAULT);
    }

    public void setDnsMode(String dnsMode) {
        String clean = (dnsMode == null || dnsMode.trim().isEmpty()) ? DNS_DEFAULT : dnsMode.trim();
        prefs.edit().putString(KEY_DNS_MODE, clean).apply();
    }

    /**
     * Применяет сохранённые тему и язык при старте приложения.
     */
    public void applyStartupSettings() {
        applyTheme(isDarkTheme());
        applyLanguage(getLanguage());
    }

    private static void applyTheme(boolean dark) {
        AppCompatDelegate.setDefaultNightMode(
                dark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
        );
    }

    private static void applyLanguage(String languageCode) {
        AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageCode)
        );
    }
}
