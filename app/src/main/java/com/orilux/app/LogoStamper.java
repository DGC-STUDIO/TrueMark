package com.orilux.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Stamps the authentic Orilux prism logo onto the Top-Left or Top-Right corner
 * in one of three refined gallery styles:
 *   1) GLASS  - Luminous frosted white glass pill with Orilux logo + owner name
 *   2) EMBLEM - Minimalist floating Orilux glass logo with delicate soft halo shadow
 *   3) STAMP  - Editorial pearl gallery card with hairline ice-blue border & caption
 */
public class LogoStamper {

    public static Bitmap stampCornerBadge(
            Context context,
            Bitmap source,
            String corner,
            String style,
            String ownerName,
            int scalePercent
    ) {
        Bitmap result = source.copy(Bitmap.Config.ARGB_8888, true);
        Canvas canvas = new Canvas(result);

        Bitmap logo = BitmapFactory.decodeResource(context.getResources(), R.drawable.orilux_logo_badge);
        float scaleFactor = Math.max(0.65f, Math.min(1.45f, scalePercent / 100f));

        int w = result.getWidth();
        int h = result.getHeight();
        float baseSize = Math.min(w, h);
        boolean isRight = CertificateData.CORNER_TOP_RIGHT.equals(corner);

        float margin = Math.max(14f, baseSize * 0.032f);

        if (CertificateData.STYLE_EMBLEM.equals(style)) {
            stampEmblemOnly(canvas, logo, w, margin, baseSize * 0.115f * scaleFactor, isRight);
        } else if (CertificateData.STYLE_STAMP.equals(style)) {
            stampAtelierCard(canvas, logo, w, margin, baseSize * 0.095f * scaleFactor, ownerName, isRight);
        } else {
            stampGlassPill(canvas, logo, w, margin, baseSize * 0.088f * scaleFactor, ownerName, isRight);
        }

        if (logo != null && !logo.isRecycled()) {
            logo.recycle();
        }
        return result;
    }

    private static void stampEmblemOnly(Canvas canvas, Bitmap logo, int w, float margin, float size, boolean isRight) {
        float clampedSize = Math.max(46f, Math.min(260f, size));
        float left = isRight ? (w - margin - clampedSize) : margin;
        float top = margin;

        // Soft glowing pearl backing so the glass prism shines gracefully on dark AND light photos
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setColor(Color.argb(65, 255, 255, 255));
        float cx = left + clampedSize / 2f;
        float cy = top + clampedSize / 2f;
        canvas.drawCircle(cx, cy, clampedSize * 0.56f, halo);

        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setShadowLayer(clampedSize * 0.10f, 0f, clampedSize * 0.04f, Color.argb(95, 20, 42, 66));

        RectF dst = new RectF(left, top, left + clampedSize, top + clampedSize);
        if (logo != null) {
            Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(logo, null, dst, bmpPaint);
        }
    }

    private static void stampGlassPill(Canvas canvas, Bitmap logo, int w, float margin, float badgeH, String ownerName, boolean isRight) {
        badgeH = Math.max(46f, Math.min(190f, badgeH));
        float padX = badgeH * 0.28f;
        float iconSize = badgeH * 0.68f;
        float gap = badgeH * 0.20f;

        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.parseColor("#132238"));
        titlePaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        titlePaint.setTextSize(badgeH * 0.34f);

        Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subPaint.setColor(Color.parseColor("#2D7FA8"));
        subPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        subPaint.setTextSize(badgeH * 0.19f);
        subPaint.setLetterSpacing(0.06f);

        String topLine = "Orilux";
        String subLine = "VERIFIED";
        if (ownerName != null && !ownerName.trim().isEmpty()) {
            String shortOwner = ownerName.trim();
            if (shortOwner.length() > 16) shortOwner = shortOwner.substring(0, 15) + "…";
            subLine = shortOwner.toUpperCase();
        }

        float textW = Math.max(titlePaint.measureText(topLine), subPaint.measureText(subLine));
        float badgeW = padX + iconSize + gap + textW + padX * 1.15f;
        float left = isRight ? (w - margin - badgeW) : margin;
        float top = margin;

        RectF bg = new RectF(left, top, left + badgeW, top + badgeH);
        float radius = badgeH * 0.50f;

        // Soft diffused elevation shadow
        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
        sh.setColor(Color.argb(55, 19, 34, 56));
        RectF shRect = new RectF(bg);
        shRect.offset(0f, badgeH * 0.065f);
        canvas.drawRoundRect(shRect, radius, radius, sh);

        // Luminous frosted white-ice gradient fill
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(left, top, left + badgeW, top + badgeH,
                Color.argb(232, 255, 255, 255),
                Color.argb(220, 233, 245, 252),
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(bg, radius, radius, fill);

        // Delicate glacier-blue hairline border
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1.8f, badgeH * 0.032f));
        stroke.setColor(Color.argb(215, 148, 196, 222));
        canvas.drawRoundRect(bg, radius, radius, stroke);

        // Draw Orilux prism logo
        if (logo != null) {
            float iconTop = top + (badgeH - iconSize) / 2f;
            RectF dst = new RectF(left + padX, iconTop, left + padX + iconSize, iconTop + iconSize);
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(logo, null, dst, bp);
        }

        // Draw wordmark & owner name
        float tx = left + padX + iconSize + gap;
        Paint.FontMetrics tFm = titlePaint.getFontMetrics();
        Paint.FontMetrics sFm = subPaint.getFontMetrics();
        float textBlockH = (tFm.descent - tFm.ascent) * 0.90f + (sFm.descent - sFm.ascent) * 0.90f;
        float startY = top + (badgeH - textBlockH) / 2f - tFm.ascent * 0.92f;
        canvas.drawText(topLine, tx, startY, titlePaint);
        canvas.drawText(subLine, tx, startY + (sFm.descent - sFm.ascent) * 0.95f + badgeH * 0.04f, subPaint);
    }

    private static void stampAtelierCard(Canvas canvas, Bitmap logo, int w, float margin, float badgeH, String ownerName, boolean isRight) {
        badgeH = Math.max(50f, Math.min(200f, badgeH));
        float pad = badgeH * 0.24f;
        float iconSize = badgeH * 0.64f;
        float gap = badgeH * 0.20f;

        Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelPaint.setColor(Color.parseColor("#6D859E"));
        labelPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        labelPaint.setTextSize(badgeH * 0.17f);
        labelPaint.setLetterSpacing(0.14f);

        Paint ownerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ownerPaint.setColor(Color.parseColor("#132238"));
        ownerPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC));
        ownerPaint.setTextSize(badgeH * 0.30f);

        String topLine = "ORILUX ORIGINAL";
        String ownerLine = (ownerName != null && !ownerName.trim().isEmpty()) ? ownerName.trim() : "Verified";
        if (ownerLine.length() > 18) ownerLine = ownerLine.substring(0, 17) + "…";

        float textW = Math.max(labelPaint.measureText(topLine), ownerPaint.measureText(ownerLine));
        float badgeW = pad + iconSize + gap + textW + pad * 1.2f;
        float left = isRight ? (w - margin - badgeW) : margin;
        float top = margin;

        RectF bg = new RectF(left, top, left + badgeW, top + badgeH);
        float radius = badgeH * 0.22f;

        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
        sh.setColor(Color.argb(48, 19, 34, 56));
        RectF shRect = new RectF(bg);
        shRect.offset(0f, badgeH * 0.055f);
        canvas.drawRoundRect(shRect, radius, radius, sh);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(Color.argb(238, 251, 252, 254));
        canvas.drawRoundRect(bg, radius, radius, fill);

        // Outer border + inner gallery hairline frame
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1.5f, badgeH * 0.024f));
        border.setColor(Color.parseColor("#BCD9E8"));
        canvas.drawRoundRect(bg, radius, radius, border);

        float inset = badgeH * 0.075f;
        RectF inner = new RectF(left + inset, top + inset, left + badgeW - inset, top + badgeH - inset);
        Paint innerBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerBorder.setStyle(Paint.Style.STROKE);
        innerBorder.setStrokeWidth(Math.max(1f, badgeH * 0.012f));
        innerBorder.setColor(Color.parseColor("#DCEBF3"));
        canvas.drawRoundRect(inner, radius * 0.7f, radius * 0.7f, innerBorder);

        if (logo != null) {
            float iconTop = top + (badgeH - iconSize) / 2f;
            RectF dst = new RectF(left + pad, iconTop, left + pad + iconSize, iconTop + iconSize);
            canvas.drawBitmap(logo, null, dst, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        }

        float tx = left + pad + iconSize + gap;
        Paint.FontMetrics lFm = labelPaint.getFontMetrics();
        Paint.FontMetrics oFm = ownerPaint.getFontMetrics();
        float blockH = (lFm.descent - lFm.ascent) + (oFm.descent - oFm.ascent) * 0.92f;
        float sy = top + (badgeH - blockH) / 2f - lFm.ascent;
        canvas.drawText(topLine, tx, sy, labelPaint);
        canvas.drawText(ownerLine, tx, sy + (oFm.descent - oFm.ascent) * 0.95f + badgeH * 0.04f, ownerPaint);
    }
}
