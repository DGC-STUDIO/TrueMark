package com.orilux.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Offline local registry of issued Orilux Owner Certificates & user badge preferences.
 */
public class CertificateStore {
    private static final String PREFS_NAME = "orilux_certificates";
    private static final String KEY_LIST = "issued_list";
    private static final String KEY_LAST_OWNER = "last_owner_name";
    private static final String KEY_LAST_STYLE = "last_badge_style";
    private static final String KEY_LAST_SCALE = "last_badge_scale";
    private static final String KEY_HASH_PREFIX = "hash_";

    private final SharedPreferences prefs;

    public CertificateStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getLastOwnerName() {
        return prefs.getString(KEY_LAST_OWNER, "");
    }

    public String getLastBadgeStyle() {
        return prefs.getString(KEY_LAST_STYLE, CertificateData.STYLE_GLASS);
    }

    public int getLastBadgeScale() {
        return prefs.getInt(KEY_LAST_SCALE, 100);
    }

    public void saveBadgePrefs(String style, int scalePercent) {
        prefs.edit()
                .putString(KEY_LAST_STYLE, style)
                .putInt(KEY_LAST_SCALE, scalePercent)
                .apply();
    }

    public void saveCertificate(CertificateData cert, String outputSha256) {
        prefs.edit().putString(KEY_LAST_OWNER, cert.ownerName).apply();

        if (outputSha256 != null && !outputSha256.isEmpty()) {
            prefs.edit().putString(KEY_HASH_PREFIX + outputSha256, cert.toJson()).apply();
        }
        if (cert.imageSha256 != null && !cert.imageSha256.isEmpty()) {
            prefs.edit().putString(KEY_HASH_PREFIX + cert.imageSha256, cert.toJson()).apply();
        }

        try {
            JSONArray existing = new JSONArray(prefs.getString(KEY_LIST, "[]"));
            JSONArray updated = new JSONArray();
            updated.put(new JSONObject(cert.toJson()));
            for (int i = 0; i < existing.length() && i < 99; i++) {
                JSONObject item = existing.getJSONObject(i);
                if (!cert.certificateId.equals(item.optString("id"))) {
                    updated.put(item);
                }
            }
            prefs.edit().putString(KEY_LIST, updated.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public CertificateData findByHash(String sha256) {
        if (sha256 == null || sha256.isEmpty()) return null;
        String json = prefs.getString(KEY_HASH_PREFIX + sha256, null);
        if (json == null) return null;
        return CertificateData.fromJson(json);
    }

    public List<CertificateData> getAllCertificates() {
        List<CertificateData> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_LIST, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                CertificateData data = CertificateData.fromJson(arr.getJSONObject(i).toString());
                if (data != null) list.add(data);
            }
        } catch (JSONException ignored) {
        }
        return list;
    }

    public static String sha256Hex(byte[] data) {
        if (data == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
