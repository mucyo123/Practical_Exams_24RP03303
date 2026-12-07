package com.example.a24rp03303_practical_exam.network;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.a24rp03303_practical_exam.BuildConfig;
import com.example.a24rp03303_practical_exam.model.User;

public class SessionManager {
    private static final String PREFS_NAME = "campus_print_session";
    private static final String KEY_TOKEN = "auth_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_ROLE = "role";
    private static final String KEY_API_BASE_URL = "api_base_url";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void saveSession(String token, User user) {
        prefs.edit()
                .putString(KEY_TOKEN, token)
                .putInt(KEY_USER_ID, user.getUserId())
                .putString(KEY_FULL_NAME, user.getFullName())
                .putString(KEY_USERNAME, user.getUsername())
                .putString(KEY_ROLE, user.getRole())
                .apply();
    }

    public void clearSession() {
        prefs.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_USER_ID)
                .remove(KEY_FULL_NAME)
                .remove(KEY_USERNAME)
                .remove(KEY_ROLE)
                .apply();
    }

    public boolean isLoggedIn() {
        String token = getToken();
        return token != null && !token.isEmpty() && getUser() != null;
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, null);
    }

    public User getUser() {
        int id = prefs.getInt(KEY_USER_ID, 0);
        String username = prefs.getString(KEY_USERNAME, null);
        String role = prefs.getString(KEY_ROLE, null);
        String fullName = prefs.getString(KEY_FULL_NAME, null);
        if (id <= 0 || username == null || role == null) {
            return null;
        }
        return new User(id, fullName == null ? username : fullName, username, role);
    }

    public String getApiBaseUrl() {
        return normalizeBaseUrl(BuildConfig.API_BASE_URL);
    }

    public void setApiBaseUrl(String url) {
        prefs.edit().putString(KEY_API_BASE_URL, normalizeBaseUrl(url)).apply();
    }

    public static String normalizeBaseUrl(String url) {
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    public static String validateHostedDomainUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return "Server URL cannot be empty.";
        }
        String lower = rawUrl.trim().toLowerCase();
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return "Server URL must start with https:// or http://";
        }
        try {
            java.net.URI uri = new java.net.URI(lower);
            String host = uri.getHost();
            if (host == null || host.isEmpty()) {
                return "Enter a valid domain or subdomain URL.";
            }
            if (host.equals("localhost") || host.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
                return "Localhost and IP-address API URLs are prohibited. Enter your hosted domain or subdomain.";
            }
            if (!host.contains(".")) {
                return "Enter a publicly reachable domain or subdomain.";
            }
            return null;
        } catch (Exception e) {
            return "Invalid URL format.";
        }
    }
}
