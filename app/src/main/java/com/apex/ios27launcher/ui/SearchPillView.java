package com.apex.ios27launcher.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.LiquidGlassRenderer;
import com.apex.ios27launcher.model.LauncherPrefs;

/**
 * Centered iOS 27 frosted "Q Search" capsule pill sitting cleanly above the Dock.
 */
public final class SearchPillView extends View {
    private final GlassEngine glassEngine;
    private final LauncherPrefs prefs;
    private final Path pillPath = new Path();
    private final RectF local = new RectF();
    private final RectF screen = new RectF();
    private final int[] loc = new int[2];
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean pressed = false;
    private Runnable onClick;

    public SearchPillView(Context context, GlassEngine engine, LauncherPrefs prefs, Runnable onClick) {
        super(context);
        this.glassEngine = engine;
        this.prefs = prefs;
        this.onClick = onClick;
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setColor(Color.argb(242, 255, 255, 255));
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setColor(Color.argb(235, 255, 255, 255));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float d = getResources().getDisplayMetrics().density;
        getLocationOnScreen(loc);

        local.set(0, 0, w, h);
        if (pressed) local.inset(2f * d, 1.5f * d);
        screen.set(loc[0] + local.left, loc[1] + local.top, loc[0] + local.right, loc[1] + local.bottom);

        float r = local.height() * 0.5f;
        pillPath.reset();
        pillPath.addRoundRect(local, r, r, Path.Direction.CW);

        LiquidGlassRenderer.drawGlassCard(
                canvas, pillPath, local, screen, glassEngine, r,
                Math.max(0.28f, prefs.getGlassFrost()),
                0, 0f, prefs.getIconStyle() == LauncherPrefs.STYLE_BLACK_CRYSTAL, false, 1.1f * d
        );

        String label = "Search";
        textPaint.setTextSize(13f * d);
        float tw = textPaint.measureText(label);
        float iconS = 11f * d;
        float gap = 5.5f * d;
        float totalW = iconS + gap + tw;
        float startX = (w - totalW) * 0.5f;

        float cx = startX + iconS * 0.42f;
        float cy = h * 0.48f;
        iconPaint.setStrokeWidth(1.6f * d);
        canvas.drawCircle(cx, cy, 4.1f * d, iconPaint);
        canvas.drawLine(cx + 3.0f * d, cy + 3.0f * d, cx + 6.0f * d, cy + 6.0f * d, iconPaint);

        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = h * 0.5f - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(label, startX + iconS + gap, baseline, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            pressed = true;
            invalidate();
            return true;
        } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            pressed = false;
            invalidate();
            if (onClick != null) onClick.run();
            return true;
        } else if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            pressed = false;
            invalidate();
            return true;
        }
        return super.onTouchEvent(event);
    }
}
