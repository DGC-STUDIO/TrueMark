package com.orilux.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Light, ethereal studio backdrop painting soft pastel watercolor-like orbs
 * (glacier blue, pearl lavender, warm alabaster) inspired by the Orilux glass prism.
 */
public class AmbientCanvasView extends View {

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orb1 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orb2 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint orb3 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridLine = new Paint(Paint.ANTI_ALIAS_FLAG);

    public AmbientCanvasView(Context context) {
        super(context);
        init();
    }

    public AmbientCanvasView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public AmbientCanvasView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        gridLine.setColor(Color.argb(14, 92, 146, 178));
        gridLine.setStrokeWidth(1.5f);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        bgPaint.setShader(new LinearGradient(0, 0, w * 0.4f, h,
                Color.parseColor("#F8FBFE"),
                Color.parseColor("#EEF4FA"),
                Shader.TileMode.CLAMP));

        orb1.setShader(new RadialGradient(w * 0.88f, h * 0.08f, w * 0.72f,
                Color.argb(140, 198, 228, 244),
                Color.argb(0, 198, 228, 244),
                Shader.TileMode.CLAMP));

        orb2.setShader(new RadialGradient(w * 0.12f, h * 0.36f, w * 0.65f,
                Color.argb(110, 228, 223, 249),
                Color.argb(0, 228, 223, 249),
                Shader.TileMode.CLAMP));

        orb3.setShader(new RadialGradient(w * 0.82f, h * 0.84f, w * 0.68f,
                Color.argb(105, 250, 234, 224),
                Color.argb(0, 250, 234, 224),
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        canvas.drawRect(0, 0, w, h, bgPaint);
        canvas.drawRect(0, 0, w, h, orb1);
        canvas.drawRect(0, 0, w, h, orb2);
        canvas.drawRect(0, 0, w, h, orb3);

        // Subtle editorial diagonal prism accent line in top-right sky
        canvas.drawLine(w * 0.55f, 0, w, h * 0.22f, gridLine);
        canvas.drawLine(0, h * 0.62f, w * 0.42f, h, gridLine);
    }
}
