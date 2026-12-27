package com.apex.ios27launcher.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.apex.ios27launcher.data.SystemStatusProvider;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.LiquidGlassRenderer;
import com.apex.ios27launcher.graphics.SquirclePath;
import com.apex.ios27launcher.model.HomeItem;
import com.apex.ios27launcher.model.LauncherPrefs;
import com.apex.ios27launcher.model.WidgetWeatherData;

import java.util.Calendar;
import java.util.Locale;

/**
 * Renders pixel-crisp iOS 27 Liquid Glass Home Screen widgets:
 *   1. Rounded-perimeter Tick Digital Clock (matches WWDC 2026 / reference screenshot!)
 *   2. Live Weather Glass Card (city, giant thin temp, vector weather icon, H:/L:)
 *   3. Browser / Search Glass Card ("Search or type URL" with subtle ring emblem)
 *   4. Battery Ring Glass Card (live %, arc gauge, phone silhouette)
 *   5. Now Playing Glass Card (playback controls + translucent scrub bar)
 */
public final class WidgetRenderer {
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path squircle = new Path();
    private final Path tickPath = new Path();
    private final PathMeasure pathMeasure = new PathMeasure();
    private final RectF innerRect = new RectF();
    private final RectF arcRect = new RectF();

    public WidgetRenderer() {
        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void drawWidget(
            Canvas canvas,
            HomeItem item,
            RectF localRect,
            RectF screenRect,
            GlassEngine engine,
            LauncherPrefs prefs,
            WidgetWeatherData weather,
            SystemStatusProvider status,
            float density,
            boolean mediaPlaying
    ) {
        int style = prefs.getIconStyle();
        float frost = prefs.getGlassFrost();
        boolean blackCrystal = (style == LauncherPrefs.STYLE_BLACK_CRYSTAL);
        int tint = (style == LauncherPrefs.STYLE_TINTED) ? prefs.getTintColor() : 0;
        float tintAlpha = (style == LauncherPrefs.STYLE_TINTED) ? 0.30f : 0f;

        float rad = SquirclePath.iosWidgetRadius(Math.min(localRect.width(), localRect.height()));
        SquirclePath.build(squircle, localRect, rad);

        // Signature curved corner specular glow on glass widgets
        LiquidGlassRenderer.drawGlassCard(
                canvas, squircle, localRect, screenRect, engine, rad,
                Math.max(0.08f, frost * 0.92f),
                tint, tintAlpha, blackCrystal,
                item.type != HomeItem.TYPE_WIDGET_CLOCK,
                Math.max(1.1f, 1.35f * density)
        );

        switch (item.type) {
            case HomeItem.TYPE_WIDGET_CLOCK:
                drawClockWidget(canvas, localRect, prefs, density);
                break;
            case HomeItem.TYPE_WIDGET_WEATHER:
                drawWeatherWidget(canvas, localRect, weather, prefs, density);
                break;
            case HomeItem.TYPE_WIDGET_SEARCH:
                drawSearchWidget(canvas, localRect, density);
                break;
            case HomeItem.TYPE_WIDGET_BATTERY:
                drawBatteryWidget(canvas, localRect, status, density);
                break;
            case HomeItem.TYPE_WIDGET_MEDIA:
                drawMediaWidget(canvas, localRect, density, mediaPlaying);
                break;
            default:
                break;
        }
    }

    private void drawClockWidget(Canvas canvas, RectF r, LauncherPrefs prefs, float density) {
        // Perimeter rounded-square tick ring (signature iOS 27 clock widget look!)
        float pad = 7.5f * density;
        innerRect.set(r.left + pad, r.top + pad, r.right - pad, r.bottom - pad);
        float innerRad = SquirclePath.iosWidgetRadius(Math.min(innerRect.width(), innerRect.height()));
        SquirclePath.build(tickPath, innerRect, innerRad);
        pathMeasure.setPath(tickPath, true);

        float len = pathMeasure.getLength();
        int totalTicks = 60;
        float[] pos = new float[2];
        float[] tan = new float[2];

        Calendar cal = Calendar.getInstance();
        boolean is24 = prefs != null && prefs.isClock24Hour();
        boolean showSec = prefs == null || prefs.isClockSecondsTick();
        int hour = is24 ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR);
        if (!is24 && hour == 0) hour = 12;
        int minute = cal.get(Calendar.MINUTE);
        int second = cal.get(Calendar.SECOND);

        tickPaint.setStrokeWidth(Math.max(1.6f, 1.9f * density));
        for (int i = 0; i < totalTicks; i++) {
            float d = (len * i) / totalTicks;
            pathMeasure.getPosTan(d, pos, tan);
            // Normal pointing inward toward center
            float nx = -tan[1];
            float ny = tan[0];
            float tickLen = (i % 5 == 0) ? 7.0f * density : 4.2f * density;
            int alpha = (showSec && i == second) ? 255 : ((i % 5 == 0) ? 210 : 120);
            tickPaint.setColor(Color.argb(alpha, 255, 253, 250));
            canvas.drawLine(pos[0], pos[1], pos[0] + nx * tickLen, pos[1] + ny * tickLen, tickPaint);
        }

        String timeStr = is24
                ? String.format(Locale.US, "%02d:%02d", hour, minute)
                : String.format(Locale.US, "%d:%02d", hour, minute);
        textPaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(r.height() * 0.42f);
        textPaint.setColor(Color.argb(232, 248, 246, 242));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = r.centerY() - (fm.ascent + fm.descent) * 0.5f;
        textPaint.setShadowLayer(4f * density, 0f, 1.5f * density, Color.argb(48, 0, 0, 0));
        canvas.drawText(timeStr, r.centerX(), baseline, textPaint);
        textPaint.clearShadowLayer();
    }

    private void drawWeatherWidget(Canvas canvas, RectF r, WidgetWeatherData w, LauncherPrefs prefs, float density) {
        String city = w != null ? w.city : "Hyderabad";
        boolean useF = prefs != null && prefs.isUseFahrenheit();
        int curC = w != null ? w.currentTempC : 34;
        int hiC = w != null ? w.highTempC : 35;
        int loC = w != null ? w.lowTempC : 26;
        int cur = useF ? Math.round(curC * 9f / 5f + 32f) : curC;
        int hi = useF ? Math.round(hiC * 9f / 5f + 32f) : hiC;
        int lo = useF ? Math.round(loC * 9f / 5f + 32f) : loC;
        String cond = w != null ? w.condition : "Mostly Cloudy";

        float padX = r.width() * 0.11f;
        float padY = r.height() * 0.12f;

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setShadowLayer(3f * density, 0f, 1f * density, Color.argb(42, 0, 0, 0));

        // City name
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.105f);
        textPaint.setColor(Color.argb(245, 255, 255, 255));
        float yCity = r.top + padY + textPaint.getTextSize() * 0.9f;
        canvas.drawText(city, r.left + padX, yCity, textPaint);

        // Large thin temperature readout
        textPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.305f);
        float yTemp = yCity + r.height() * 0.285f;
        canvas.drawText(cur + "\u00B0", r.left + padX - 1f * density, yTemp, textPaint);

        // Vector cloud / sun icon above condition
        float iconY = r.bottom - padY - r.height() * 0.24f;
        drawWeatherGlyph(canvas, r.left + padX + 9f * density, iconY, 9.5f * density, w != null ? w.wmoCode : 2);

        // Condition line
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.088f);
        float yCond = r.bottom - padY - r.height() * 0.105f;
        canvas.drawText(cond, r.left + padX, yCond, textPaint);

        // High / Low line
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.084f);
        textPaint.setColor(Color.argb(220, 255, 255, 255));
        canvas.drawText("H:" + hi + "\u00B0 L:" + lo + "\u00B0", r.left + padX, r.bottom - padY, textPaint);
        textPaint.clearShadowLayer();
    }

    private void drawWeatherGlyph(Canvas canvas, float cx, float cy, float size, int code) {
        drawPaint.setShader(null);
        drawPaint.setStyle(Paint.Style.FILL);
        if (code == 0 || code == 1) {
            drawPaint.setColor(Color.argb(245, 255, 250, 232));
            canvas.drawCircle(cx, cy, size * 0.56f, drawPaint);
            return;
        }
        // Crisp minimalist iOS white cloud silhouette
        drawPaint.setColor(Color.argb(242, 255, 255, 255));
        canvas.drawCircle(cx - size * 0.36f, cy + size * 0.14f, size * 0.42f, drawPaint);
        canvas.drawCircle(cx + size * 0.05f, cy - size * 0.12f, size * 0.52f, drawPaint);
        canvas.drawCircle(cx + size * 0.52f, cy + size * 0.16f, size * 0.36f, drawPaint);
        canvas.drawRoundRect(
                cx - size * 0.72f, cy + size * 0.04f,
                cx + size * 0.85f, cy + size * 0.56f,
                size * 0.25f, size * 0.25f, drawPaint
        );
    }

    private void drawSearchWidget(Canvas canvas, RectF r, float density) {
        // Subtle sweeping internal glass sheen matching the reference Chrome-glass card
        canvas.save();
        canvas.clipPath(squircle);
        drawPaint.setStyle(Paint.Style.STROKE);
        drawPaint.setStrokeWidth(2.2f * density);
        drawPaint.setShader(new LinearGradient(
                r.left, r.bottom, r.right, r.top,
                new int[]{Color.TRANSPARENT, Color.argb(95, 255, 255, 255), Color.TRANSPARENT},
                new float[]{0.15f, 0.58f, 0.92f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(r.right + r.width() * 0.12f, r.bottom + r.height() * 0.06f, r.width() * 0.92f, drawPaint);
        drawPaint.setShader(null);
        canvas.restore();

        // Top-left frosted ring emblem
        float pad = r.width() * 0.11f;
        float cx = r.left + pad + 12f * density;
        float cy = r.top + pad + 12f * density;
        drawPaint.setStyle(Paint.Style.STROKE);
        drawPaint.setStrokeWidth(4.5f * density);
        drawPaint.setColor(Color.argb(215, 245, 245, 248));
        canvas.drawCircle(cx, cy, 10.5f * density, drawPaint);
        drawPaint.setStyle(Paint.Style.FILL);
        drawPaint.setColor(Color.argb(125, 255, 255, 255));
        canvas.drawCircle(cx, cy, 5.2f * density, drawPaint);

        // Bottom-left prompt
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.098f);
        textPaint.setColor(Color.argb(232, 255, 255, 255));
        float x = r.left + pad;
        float y1 = r.bottom - pad - textPaint.getTextSize() * 1.18f;
        float y2 = r.bottom - pad;
        canvas.drawText("Search or", x, y1, textPaint);
        canvas.drawText("type URL", x, y2, textPaint);
    }

    private void drawBatteryWidget(Canvas canvas, RectF r, SystemStatusProvider status, float density) {
        int pct = status != null ? status.getBatteryPercent() : 84;
        boolean charging = status != null && status.isCharging();

        float cx = r.centerX();
        float cy = r.centerY() - r.height() * 0.06f;
        float radius = r.width() * 0.28f;
        float stroke = 6.5f * density;

        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        tickPaint.setStrokeWidth(stroke);
        tickPaint.setColor(Color.argb(65, 255, 255, 255));
        canvas.drawArc(arcRect, 0f, 360f, false, tickPaint);

        tickPaint.setColor(charging ? Color.rgb(92, 232, 134) : Color.argb(238, 255, 255, 255));
        float sweep = (pct / 100f) * 360f;
        canvas.drawArc(arcRect, -90f, sweep, false, tickPaint);

        // Minimal phone icon centered
        float pw = 11f * density;
        float ph = 18f * density;
        drawPaint.setStyle(Paint.Style.STROKE);
        drawPaint.setStrokeWidth(2.0f * density);
        drawPaint.setColor(Color.argb(240, 255, 255, 255));
        canvas.drawRoundRect(cx - pw * 0.5f, cy - ph * 0.5f, cx + pw * 0.5f, cy + ph * 0.5f, 3f * density, 3f * density, drawPaint);
        drawPaint.setStyle(Paint.Style.FILL);
        canvas.drawLine(cx - 3f * density, cy + ph * 0.34f, cx + 3f * density, cy + ph * 0.34f, drawPaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.135f);
        textPaint.setColor(Color.argb(245, 255, 255, 255));
        canvas.drawText(pct + "%", cx, r.bottom - r.height() * 0.12f, textPaint);
    }

    private void drawMediaWidget(Canvas canvas, RectF r, float density, boolean playing) {
        float pad = r.width() * 0.11f;
        // Frosted mini artwork square
        float artSize = r.width() * 0.32f;
        RectF art = new RectF(r.left + pad, r.top + pad, r.left + pad + artSize, r.top + pad + artSize);
        drawPaint.setStyle(Paint.Style.FILL);
        drawPaint.setShader(new LinearGradient(
                art.left, art.top, art.right, art.bottom,
                Color.rgb(176, 152, 126), Color.rgb(72, 62, 54), Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(art, 9f * density, 9f * density, drawPaint);
        drawPaint.setShader(null);

        // Music note glyph inside art
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(artSize * 0.48f);
        textPaint.setColor(Color.argb(235, 255, 255, 255));
        Paint.FontMetrics nfm = textPaint.getFontMetrics();
        canvas.drawText("\u266B", art.centerX(), art.centerY() - (nfm.ascent + nfm.descent) * 0.5f, textPaint);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.095f);
        textPaint.setColor(Color.argb(245, 255, 255, 255));
        canvas.drawText(playing ? "Now Playing" : "Music", r.left + pad, art.bottom + r.height() * 0.16f, textPaint);

        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        textPaint.setTextSize(r.height() * 0.078f);
        textPaint.setColor(Color.argb(185, 255, 255, 255));
        canvas.drawText(playing ? "Tap to pause" : "Tap to open", r.left + pad, art.bottom + r.height() * 0.255f, textPaint);

        // Bottom controls bar
        float barY = r.bottom - pad - 20f * density;
        drawPaint.setColor(Color.argb(72, 255, 255, 255));
        canvas.drawRoundRect(r.left + pad, barY - 2f * density, r.right - pad, barY + 2f * density, 2f * density, 2f * density, drawPaint);
        drawPaint.setColor(Color.argb(230, 255, 255, 255));
        canvas.drawRoundRect(r.left + pad, barY - 2f * density, r.left + pad + (r.width() - pad * 2f) * 0.42f, barY + 2f * density, 2f * density, 2f * density, drawPaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(15f * density);
        textPaint.setColor(Color.argb(240, 255, 255, 255));
        canvas.drawText(playing ? "\u275A\u275A" : "\u25B6", r.centerX(), r.bottom - pad + 1f * density, textPaint);
    }
}
