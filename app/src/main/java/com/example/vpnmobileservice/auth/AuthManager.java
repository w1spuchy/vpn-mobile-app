package com.example.vpnmobileservice.auth;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.UUID;

/**
 * Локальное управление регистрацией, входом в аккаунт, токеном сессии и выходом.
 */
public class AuthManager {

    public enum AuthResult {
        SUCCESS,
        EMPTY_FIELDS,
        INVALID_EMAIL,
        WEAK_PASSWORD,
        PASSWORDS_DO_NOT_MATCH,
        USER_ALREADY_EXISTS,
        INVALID_CREDENTIALS
    }

    private static final String PREFS_NAME = "vpn_auth_prefs";
    private static final String KEY_LOGGED_IN = "is_logged_in";
    private static final String KEY_USER_LOGIN = "user_login";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REGISTERED_USERS_JSON = "registered_users_json";

    private final SharedPreferences prefs;

    public AuthManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_LOGGED_IN, false)
                && hasRegisteredUsers()
                && !getAccessToken().isEmpty()
                && !getCurrentLogin().isEmpty();
    }

    /**
     * Проверяет, зарегистрирован ли на устройстве хотя бы один аккаунт.
     */
    public boolean hasRegisteredUsers() {
        return loadUsersObject().length() > 0;
    }

    public String getCurrentLogin() {
        return prefs.getString(KEY_USER_LOGIN, "");
    }

    public String getAccessToken() {
        return prefs.getString(KEY_ACCESS_TOKEN, "");
    }

    /**
     * Регистрирует нового пользователя локально и сразу открывает активную сессию.
     */
    public AuthResult register(String login, String password, String confirmPassword) {
        String cleanLogin = normalizeLogin(login);
        String cleanPassword = password == null ? "" : password.trim();
        String cleanConfirm = confirmPassword == null ? "" : confirmPassword.trim();

        if (cleanLogin.isEmpty() || cleanPassword.isEmpty() || cleanConfirm.isEmpty()) {
            return AuthResult.EMPTY_FIELDS;
        }
        if (!cleanPassword.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$")) {
            return AuthResult.WEAK_PASSWORD;
        }
        if (!cleanPassword.equals(cleanConfirm)) {
            return AuthResult.PASSWORDS_DO_NOT_MATCH;
        }
        if (login.contains("@")) {
            if (!login.matches("(?i)^[A-Za-z0-9._%+-]+@(gmail\\.com|mail\\.ru|yandex\\.ru)$")) {
                return AuthResult.INVALID_EMAIL;
            }
        }

        JSONObject users = loadUsersObject();
        String loginKey = cleanLogin.toLowerCase(Locale.ROOT);
        if (users.has(loginKey)) {
            return AuthResult.USER_ALREADY_EXISTS;
        }

        try {
            JSONObject record = new JSONObject();
            record.put("displayLogin", cleanLogin);
            record.put("passwordHash", sha256(cleanPassword));
            users.put(loginKey, record);
        } catch (JSONException ignored) {
            return AuthResult.EMPTY_FIELDS;
        }

        // Здесь в системе с бэкендом отправляется POST /register, сервер создаёт пользователя
        // и возвращает access_token. Сохраняем аккаунт и токен локально.
        String token = "local_token_" + UUID.randomUUID().toString();
        prefs.edit()
                .putString(KEY_REGISTERED_USERS_JSON, users.toString())
                .putBoolean(KEY_LOGGED_IN, true)
                .putString(KEY_USER_LOGIN, cleanLogin)
                .putString(KEY_ACCESS_TOKEN, token)
                .apply();
        return AuthResult.SUCCESS;
    }

    /**
     * Проверяет логин и пароль по локально зарегистрированным аккаунтам и создаёт сессию.
     */
    public AuthResult login(String login, String password) {
        String cleanLogin = normalizeLogin(login);
        String cleanPassword = password == null ? "" : password.trim();
        if (cleanLogin.isEmpty() || cleanPassword.isEmpty()) {
            return AuthResult.EMPTY_FIELDS;
        }

        JSONObject users = loadUsersObject();
        String loginKey = cleanLogin.toLowerCase(Locale.ROOT);
        JSONObject record = users.optJSONObject(loginKey);
        if (record == null) {
            return AuthResult.INVALID_CREDENTIALS;
        }

        String expectedHash = record.optString("passwordHash", "");
        if (!expectedHash.equals(sha256(cleanPassword))) {
            return AuthResult.INVALID_CREDENTIALS;
        }

        String displayLogin = record.optString("displayLogin", cleanLogin);

        // Здесь в системе с бэкендом отправляется HTTPS-запрос POST /login с логином и паролем,
        // а сервер управления возвращает access_token. Сохраняем локальный токен сессии.
        String token = "local_token_" + UUID.randomUUID().toString();
        prefs.edit()
                .putBoolean(KEY_LOGGED_IN, true)
                .putString(KEY_USER_LOGIN, displayLogin)
                .putString(KEY_ACCESS_TOKEN, token)
                .apply();
        return AuthResult.SUCCESS;
    }

    /**
     * Выполняет выход из аккаунта (сессия сбрасывается, но зарегистрированный аккаунт остаётся).
     */
    public void logout() {
        prefs.edit()
                .remove(KEY_LOGGED_IN)
                .remove(KEY_USER_LOGIN)
                .remove(KEY_ACCESS_TOKEN)
                .apply();
    }

    private JSONObject loadUsersObject() {
        String raw = prefs.getString(KEY_REGISTERED_USERS_JSON, "{}");
        try {
            return new JSONObject(raw);
        } catch (JSONException ignored) {
            return new JSONObject();
        }
    }

    private static String normalizeLogin(String login) {
        return login == null ? "" : login.trim();
    }

    static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format(Locale.ROOT, "%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
