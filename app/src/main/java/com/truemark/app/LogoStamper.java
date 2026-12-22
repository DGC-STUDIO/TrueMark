package com.truemark.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Stamps the TrueMark verification shield badge onto either the Top-Left or Top-Right corner.
 */
public class LogoStamper {

    public static Bitmap stampCornerBadge(Bitmap source, String corner, String ownerName) {
        Bitmap result = source.copy(Bitmap.Config.ARGB_8888, true);
        Canvas canvas = new Canvas(result);

        int w = result.getWidth();
        int h = result.getHeight();
        float baseSize = Math.min(w, h);

        // Scale badge smoothly for small thumbnails through 4K photos
        float badgeHeight = Math.max(44f, Math.min(180f, baseSize * 0.085f));
        float margin = Math.max(12f, badgeHeight * 0.28f);
        float iconSize = badgeHeight * 0.62f;
        float padX = badgeHeight * 0.28f;

        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.WHITE);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        titlePaint.setTextSize(badgeHeight * 0.30f);

        Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subPaint.setColor(Color.parseColor("#6EE7B7")); // Emerald-300
        subPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        subPaint.setTextSize(badgeHeight * 0.20f);

        String topLine = "TRUEMARK";
        String subLine = "VERIFIED REAL";
        if (ownerName != null && !ownerName.trim().isEmpty()) {
            String shortOwner = ownerName.trim();
            if (shortOwner.length() > 16) {
                shortOwner = shortOwner.substring(0, 15) + "…";
            }
            subLine = "BY " + shortOwner.toUpperCase();
        }

        float textWidth = Math.max(titlePaint.measureText(topLine), subPaint.measureText(subLine));
        float badgeWidth = padX + iconSize + (badgeHeight * 0.20f) + textWidth + padX;

        // Position in Top-Left or Top-Right
        float left = CertificateData.CORNER_TOP_RIGHT.equals(corner)
                ? (w - margin - badgeWidth)
                : margin;
        float top = margin;

        RectF bgRect = new RectF(left, top, left + badgeWidth, top + badgeHeight);
        float radius = badgeHeight * 0.32f;

        // Outer subtle shadow
        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(Color.argb(95, 0, 0, 0));
        RectF shadowRect = new RectF(bgRect);
        shadowRect.offset(0, badgeHeight * 0.06f);
        canvas.drawRoundRect(shadowRect, radius, radius, shadowPaint);

        // Dark frosted glass pill background
        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(Color.argb(215, 15, 23, 42)); // Slate-900 translucent
        canvas.drawRoundRect(bgRect, radius, radius, bgPaint);

        // Emerald border ring
        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Math.max(2f, badgeHeight * 0.045f));
        borderPaint.setColor(Color.parseColor("#10B981")); // Emerald-500
        canvas.drawRoundRect(bgRect, radius, radius, borderPaint);

        // Shield + checkmark logo icon
        float cx = left + padX + (iconSize / 2f);
        float cy = top + (badgeHeight / 2f);
        drawShieldCheckIcon(canvas, cx, cy, iconSize);

        // Text labels
        float textX = left + padX + iconSize + (badgeHeight * 0.20f);
        Paint.FontMetrics tFm = titlePaint.getFontMetrics();
        Paint.FontMetrics sFm = subPaint.getFontMetrics();
        float totalTextH = (tFm.descent - tFm.ascent) + (sFm.descent - sFm.ascent) * 0.9f;
        float textStartY = top + (badgeHeight - totalTextH) / 2f - tFm.ascent;
        canvas.drawText(topLine, textX, textStartY, titlePaint);
        canvas.drawText(subLine, textX, textStartY + (sFm.descent - sFm.ascent) * 0.92f + (badgeHeight * 0.04f), subPaint);

        return result;
    }

    private static void drawShieldCheckIcon(Canvas canvas, float cx, float cy, float size) {
        float halfW = size * 0.42f;
        float topY = cy - size * 0.46f;
        float midY = cy + size * 0.06f;
        float botY = cy + size * 0.48f;

        Path shield = new Path();
        shield.moveTo(cx, topY);
        shield.lineTo(cx + halfW, topY + size * 0.16f);
        shield.quadTo(cx + halfW, midY + size * 0.18f, cx, botY);
        shield.quadTo(cx - halfW, midY + size * 0.18f, cx - halfW, topY + size * 0.16f);
        shield.close();

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(Color.parseColor("#10B981"));
        fill.setStyle(Paint.Style.FILL);
        canvas.drawPath(shield, fill);

        // Crisp white checkmark inside shield
        Path check = new Path();
        check.moveTo(cx - size * 0.19f, cy + size * 0.01f);
        check.lineTo(cx - size * 0.04f, cy + size * 0.16f);
        check.lineTo(cx + size * 0.21f, cy - size * 0.13f);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setColor(Color.WHITE);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(2.5f, size * 0.12f));
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(check, stroke);
    }
}
