package com.orilux.app;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Represents an Orilux Owner Certificate of Provenance embedded in a verified (non-AI) image.
 */
public class CertificateData {
    public static final String CORNER_TOP_LEFT = "TOP_LEFT";
    public static final String CORNER_TOP_RIGHT = "TOP_RIGHT";

    public static final String STYLE_GLASS = "GLASS";
    public static final String STYLE_EMBLEM = "EMBLEM";
    public static final String STYLE_STAMP = "STAMP";

    public final String certificateId;
    public final String ownerName;
    public final long timestampMs;
    public final String formattedDate;
    public final String corner;
    public final String badgeStyle;
    public final int aiScore;
    public final String imageSha256;
    public final String originalFileName;
    public final String savedFileName;
    public String detectedVia; // Transient: how it was recovered on rescan

    public CertificateData(
            String certificateId,
            String ownerName,
            long timestampMs,
            String corner,
            String badgeStyle,
            int aiScore,
            String imageSha256,
            String originalFileName,
            String savedFileName
    ) {
        this.certificateId = certificateId;
        this.ownerName = ownerName;
        this.timestampMs = timestampMs;
        this.formattedDate = formatDate(timestampMs);
        this.corner = corner != null ? corner : CORNER_TOP_LEFT;
        this.badgeStyle = badgeStyle != null ? badgeStyle : STYLE_GLASS;
        this.aiScore = aiScore;
        this.imageSha256 = imageSha256;
        this.originalFileName = originalFileName;
        this.savedFileName = savedFileName;
    }

    public static CertificateData createNew(
            String ownerName,
            String corner,
            String badgeStyle,
            int aiScore,
            String imageSha256,
            String originalFileName
    ) {
        String id = "OX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.US);
        long now = System.currentTimeMillis();
        String safeOwner = sanitizeForFileName(ownerName);
        String savedName = "Orilux_" + safeOwner + "_" + id + ".png";
        return new CertificateData(id, ownerName.trim(), now, corner, badgeStyle, aiScore,
                imageSha256, originalFileName, savedName);
    }

    public static String sanitizeForFileName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "Owner";
        String cleaned = raw.trim().replaceAll("[^a-zA-Z0-9\\-_]", "_");
        cleaned = cleaned.replaceAll("_+", "_");
        if (cleaned.startsWith("_")) cleaned = cleaned.substring(1);
        if (cleaned.endsWith("_")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        if (cleaned.isEmpty()) return "Owner";
        return cleaned.length() > 28 ? cleaned.substring(0, 28) : cleaned;
    }

    public static String formatDate(long ms) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US);
        return sdf.format(new Date(ms));
    }

    public String getCornerLabel() {
        return CORNER_TOP_RIGHT.equals(corner) ? "Top-Right" : "Top-Left";
    }

    public String getStyleLabel() {
        if (STYLE_EMBLEM.equals(badgeStyle)) return "Pure Emblem";
        if (STYLE_STAMP.equals(badgeStyle)) return "Atelier Stamp";
        return "Glass Pill";
    }

    public int getAuthenticityScore() {
        return Math.max(0, Math.min(100, 100 - aiScore));
    }

    public String toJson() {
        try {
            JSONObject obj = new JSONObject();
            obj.put("brand", "Orilux");
            obj.put("id", certificateId);
            obj.put("owner", ownerName);
            obj.put("ts", timestampMs);
            obj.put("corner", corner);
            obj.put("style", badgeStyle);
            obj.put("aiScore", aiScore);
            obj.put("sha256", imageSha256);
            obj.put("origFile", originalFileName != null ? originalFileName : "");
            obj.put("savedFile", savedFileName != null ? savedFileName : "");
            return obj.toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    public static CertificateData fromJson(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(json);
            String id = obj.optString("id", "");
            String owner = obj.optString("owner", "");
            if (id.isEmpty() || owner.isEmpty()) return null;
            return new CertificateData(
                    id,
                    owner,
                    obj.optLong("ts", System.currentTimeMillis()),
                    obj.optString("corner", CORNER_TOP_LEFT),
                    obj.optString("style", STYLE_GLASS),
                    obj.optInt("aiScore", 0),
                    obj.optString("sha256", ""),
                    obj.optString("origFile", ""),
                    obj.optString("savedFile", "")
            );
        } catch (JSONException e) {
            return null;
        }
    }
}
