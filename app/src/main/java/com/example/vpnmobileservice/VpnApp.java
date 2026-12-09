package com.example.vpnmobileservice;

import android.app.Application;

import com.example.vpnmobileservice.settings.AppPreferences;

/**
 * Точка инициализации приложения: применяет выбранные пользователем тему и язык интерфейса.
 */
public class VpnApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        new AppPreferences(this).applyStartupSettings();
    }
}
