package com.orilux.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Artistic animated circular ring gauge displaying image Authenticity Score (0-100%).
 */
public class AuthenticityGaugeView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float animatedProgress = 0f;
    private int targetValue = 0;
    private int accentColor = Color.parseColor("#0E9F87");
    private String caption = "REAL";
    private ValueAnimator animator;

    public AuthenticityGaugeView(Context context) {
        super(context);
        init();
    }

    public AuthenticityGaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public AuthenticityGaugeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setColor(Color.parseColor("#E3EEF5"));
        trackPaint.setStrokeCap(Paint.Cap.ROUND);

        haloPaint.setStyle(Paint.Style.STROKE);
        haloPaint.setStrokeCap(Paint.Cap.ROUND);

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);

        valuePaint.setColor(Color.parseColor("#132238"));
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));

        labelPaint.setColor(Color.parseColor("#6D859E"));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        labelPaint.setLetterSpacing(0.10f);
    }

    public void setScoreAnimated(int percent, boolean isAiBlocked) {
        this.targetValue = Math.max(0, Math.min(100, percent));
        this.accentColor = isAiBlocked
                ? Color.parseColor("#D94E66")
                : Color.parseColor("#0E9F87");
        this.caption = isAiBlocked ? "AI RISK" : "REAL";

        arcPaint.setColor(accentColor);
        haloPaint.setColor(Color.argb(42, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));

        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, targetValue);
        animator.setDuration(900);
        animator.setInterpolator(new DecelerateInterpolator(2.2f));
        animator.addUpdateListener(a -> {
            animatedProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float size = Math.min(w, h);
        float stroke = size * 0.095f;
        float pad = stroke * 1.15f;

        arcBounds.set((w - size) / 2f + pad, (h - size) / 2f + pad,
                (w + size) / 2f - pad, (h + size) / 2f - pad);

        trackPaint.setStrokeWidth(stroke);
        haloPaint.setStrokeWidth(stroke * 1.65f);
        arcPaint.setStrokeWidth(stroke);

        // Background track ring
        canvas.drawArc(arcBounds, 135f, 270f, false, trackPaint);

        // Sweep arc with soft halo
        float sweep = (animatedProgress / 100f) * 270f;
        if (sweep > 1f) {
            canvas.drawArc(arcBounds, 135f, sweep, false, haloPaint);
            canvas.drawArc(arcBounds, 135f, sweep, false, arcPaint);
        }

        // Crisp readout text inside ring
        float cx = w / 2f;
        float cy = h / 2f;
        valuePaint.setTextSize(size * 0.27f);
        labelPaint.setTextSize(size * 0.115f);

        String numText = Math.round(animatedProgress) + "%";
        canvas.drawText(numText, cx, cy + size * 0.045f, valuePaint);
        canvas.drawText(caption, cx, cy + size * 0.21f, labelPaint);
    }
}
