package ua.polissia.studentvote.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKeys;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

import ua.polissia.studentvote.BuildConfig;

/**
 * Сесія користувача. Токен зберігається в EncryptedSharedPreferences (AES-256, ключ у Android Keystore).
 */
public class Session {
    private static final String FILE = "studentvote_secure";
    private final SharedPreferences prefs;

    public Session(Context context) {
        SharedPreferences p;
        try {
            String key = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC);
            p = EncryptedSharedPreferences.create(FILE, key, context,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
        } catch (Exception e) {
            // Запасний варіант для пристроїв без коректного Keystore (емулятори старих версій).
            p = context.getSharedPreferences(FILE + "_plain", Context.MODE_PRIVATE);
        }
        prefs = p;
    }

    public void save(JSONObject login) {
        Set<String> roles = new HashSet<>();
        JSONArray arr = login.optJSONArray("roles");
        if (arr != null) for (int i = 0; i < arr.length(); i++) roles.add(arr.optString(i));
        prefs.edit()
                .putString("token", login.optString("token"))
                .putString("fullName", login.optString("fullName"))
                .putString("email", login.optString("email"))
                .putString("provider", login.optString("provider"))
                .putBoolean("demoIdentity", login.optBoolean("demoIdentity"))
                .putStringSet("roles", roles)
                .apply();
    }

    public boolean isLoggedIn() { return getToken() != null; }
    public String getToken() { return prefs.getString("token", null); }
    public String getFullName() { return prefs.getString("fullName", ""); }
    public String getEmail() { return prefs.getString("email", ""); }
    public String getProvider() { return prefs.getString("provider", ""); }
    public boolean isDemoIdentity() { return prefs.getBoolean("demoIdentity", false); }

    public boolean hasRole(String role) {
        return prefs.getStringSet("roles", new HashSet<>()).contains(role);
    }

    public String getBaseUrl() {
        String url = prefs.getString("baseUrl", BuildConfig.API_BASE_URL);
        return url.endsWith("/") ? url : url + "/";
    }

    public void setBaseUrl(String url) {
        prefs.edit().putString("baseUrl", url.trim()).apply();
    }

    public void clear() {
        String base = getBaseUrl();
        prefs.edit().clear().putString("baseUrl", base).apply();
    }
}
