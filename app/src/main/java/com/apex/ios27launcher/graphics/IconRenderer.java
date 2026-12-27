package com.apex.ios27launcher.graphics;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.LauncherPrefs;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Renders any installed Android app icon in authentic iOS 27 appearance modes:
 *   - STYLE_CLEAR         (Liquid Glass translucent squircle + crisp frosted monochrome white glyph!)
 *   - STYLE_LIGHT         (Clean light iOS squircle)
 *   - STYLE_DARK          (Deep charcoal dark-mode squircle with vibrant original artwork)
 *   - STYLE_TINTED        (Single-color tinted Liquid Glass using eyedropper hue)
 *   - STYLE_BLACK_CRYSTAL (Smoked obsidian glass with silver-white specular glyph)
 *
 * Also renders exact iOS 27 frosted white pill notification badges (clear/tinted/crystal)
 * and classic red pill badges (light/dark).
 */
public final class IconRenderer {
    private static final int GLYPH_CACHE_SIZE = 128;
    private static final Map<String, Bitmap> MONO_CACHE = new HashMap<>();
    private static final Map<String, Bitmap> FULL_CACHE = new HashMap<>();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path squircle = new Path();
    private final RectF iconRect = new RectF();
    private final RectF badgeRect = new RectF();

    public IconRenderer() {
        badgeTextPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        badgeTextPaint.setTextAlign(Paint.Align.CENTER);
        rimPaint.setStyle(Paint.Style.STROKE);
    }

    public static void clearCaches() {
        MONO_CACHE.clear();
        FULL_CACHE.clear();
    }

    public void drawAppIcon(
            Canvas canvas,
            AppEntry app,
            RectF localRect,
            RectF screenRect,
            GlassEngine engine,
            LauncherPrefs prefs,
            float density,
            boolean pressed
    ) {
        int style = prefs.getIconStyle();
        float frost = prefs.getGlassFrost();
        int tint = prefs.getTintColor();

        float size = Math.min(localRect.width(), localRect.height());
        float r = SquirclePath.iosIconRadius(size);

        iconRect.set(localRect);
        if (pressed) {
            float shrink = size * 0.045f;
            iconRect.inset(shrink, shrink);
        }
        SquirclePath.build(squircle, iconRect, r);

        if (style == LauncherPrefs.STYLE_CLEAR) {
            LiquidGlassRenderer.drawGlassCard(
                    canvas, squircle, iconRect, screenRect, engine, r,
                    frost, 0, 0f, false, false, Math.max(1f, 1.15f * density)
            );
            drawMonochromeGlyph(canvas, app, iconRect, Color.WHITE, 242, density, true);
        } else if (style == LauncherPrefs.STYLE_BLACK_CRYSTAL) {
            LiquidGlassRenderer.drawGlassCard(
                    canvas, squircle, iconRect, screenRect, engine, r,
                    Math.min(1f, frost + 0.12f), 0, 0f, true, true, Math.max(1f, 1.15f * density)
            );
            drawMonochromeGlyph(canvas, app, iconRect, Color.rgb(238, 242, 248), 245, density, true);
        } else if (style == LauncherPrefs.STYLE_TINTED) {
            LiquidGlassRenderer.drawGlassCard(
                    canvas, squircle, iconRect, screenRect, engine, r,
                    Math.max(0.28f, frost), tint, 0.34f, false, false, Math.max(1f, 1.15f * density)
            );
            int lumColor = brighten(tint, 0.35f);
            drawMonochromeGlyph(canvas, app, iconRect, lumColor, 248, density, true);
        } else if (style == LauncherPrefs.STYLE_DARK) {
            bgPaint.setShader(new LinearGradient(
                    iconRect.left, iconRect.top, iconRect.left, iconRect.bottom,
                    Color.rgb(42, 44, 50), Color.rgb(22, 23, 27), Shader.TileMode.CLAMP
            ));
            canvas.drawPath(squircle, bgPaint);
            bgPaint.setShader(null);
            drawOriginalArtwork(canvas, app, iconRect, squircle, 0.86f, true);
            drawThinSpecularBorder(canvas, squircle, iconRect, 1.0f * density, 70);
        } else {
            // STYLE_LIGHT
            bgPaint.setShader(new LinearGradient(
                    iconRect.left, iconRect.top, iconRect.left, iconRect.bottom,
                    Color.rgb(252, 252, 254), Color.rgb(234, 236, 242), Shader.TileMode.CLAMP
            ));
            canvas.drawPath(squircle, bgPaint);
            bgPaint.setShader(null);
            drawOriginalArtwork(canvas, app, iconRect, squircle, 1.0f, false);
            drawThinSpecularBorder(canvas, squircle, iconRect, 1.0f * density, 120);
        }

        if (prefs.isShowBadges() && app != null && app.badgeCount > 0) {
            drawBadge(canvas, iconRect, app.badgeCount, style, density);
        }
    }

    private void drawMonochromeGlyph(
            Canvas canvas,
            AppEntry app,
            RectF rect,
            int glyphColor,
            int alpha,
            float density,
            boolean withShadow
    ) {
        if (app == null) return;
        Bitmap mono = getOrBuildMonoGlyph(app);
        if (mono == null) return;

        float pad = rect.width() * 0.14f;
        RectF dst = new RectF(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad);

        if (withShadow) {
            paint.setColorFilter(new PorterDuffColorFilter(Color.argb(62, 0, 0, 0), PorterDuff.Mode.SRC_IN));
            paint.setAlpha(150);
            canvas.save();
            canvas.translate(0f, 1.3f * density);
            canvas.drawBitmap(mono, null, dst, paint);
            canvas.restore();
        }

        paint.setColorFilter(new PorterDuffColorFilter(glyphColor, PorterDuff.Mode.SRC_IN));
        paint.setAlpha(alpha);
        canvas.drawBitmap(mono, null, dst, paint);
        paint.setColorFilter(null);
        paint.setAlpha(255);
    }

    private void drawOriginalArtwork(
            Canvas canvas,
            AppEntry app,
            RectF rect,
            Path clip,
            float scale,
            boolean dimBackdrop
    ) {
        if (app == null) return;
        Bitmap full = getOrBuildFullBitmap(app);
        if (full == null) return;
        canvas.save();
        canvas.clipPath(clip);
        float inset = rect.width() * (1f - scale) * 0.5f;
        RectF dst = new RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset);
        if (dimBackdrop) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(1.08f);
            paint.setColorFilter(new ColorMatrixColorFilter(cm));
        } else {
            paint.setColorFilter(null);
        }
        canvas.drawBitmap(full, null, dst, paint);
        paint.setColorFilter(null);
        canvas.restore();
    }

    private void drawThinSpecularBorder(Canvas canvas, Path path, RectF r, float w, int alpha) {
        rimPaint.setStrokeWidth(w);
        rimPaint.setShader(new LinearGradient(
                r.left, r.top, r.right, r.bottom,
                new int[]{Color.argb(alpha, 255, 255, 255), Color.TRANSPARENT, Color.argb(alpha / 2, 255, 255, 255)},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawPath(path, rimPaint);
        rimPaint.setShader(null);
    }

    public void drawBadge(Canvas canvas, RectF anchorRect, int count, int style, float density) {
        String label = formatBadgeCount(count);
        float h = Math.max(19f * density, anchorRect.height() * 0.31f);
        badgeTextPaint.setTextSize(h * 0.62f);
        float textW = badgeTextPaint.measureText(label);
        float w = Math.max(h, textW + h * 0.64f);

        float cx = anchorRect.right - h * 0.16f;
        float cy = anchorRect.top + h * 0.18f;
        badgeRect.set(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f);
        float rad = h * 0.5f;

        boolean glassPill = (style == LauncherPrefs.STYLE_CLEAR
                || style == LauncherPrefs.STYLE_BLACK_CRYSTAL
                || style == LauncherPrefs.STYLE_TINTED);

        // Soft drop shadow
        badgePaint.setColor(Color.argb(65, 0, 0, 0));
        canvas.save();
        canvas.translate(0f, 1.4f * density);
        canvas.drawRoundRect(badgeRect, rad, rad, badgePaint);
        canvas.restore();

        if (glassPill) {
            // Exact iOS 27 frosted white capsule badge with crisp charcoal digits (matches reference!)
            badgePaint.setColor(Color.argb(236, 248, 248, 250));
            canvas.drawRoundRect(badgeRect, rad, rad, badgePaint);
            badgeTextPaint.setColor(Color.rgb(32, 30, 30));
        } else {
            badgePaint.setColor(Color.rgb(255, 59, 48));
            canvas.drawRoundRect(badgeRect, rad, rad, badgePaint);
            badgeTextPaint.setColor(Color.WHITE);
        }

        Paint.FontMetrics fm = badgeTextPaint.getFontMetrics();
        float baseline = badgeRect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(label, badgeRect.centerX(), baseline, badgeTextPaint);
    }

    private static String formatBadgeCount(int count) {
        if (count >= 1000) {
            return String.format(Locale.US, "%,d", Math.min(count, 9999));
        }
        return String.valueOf(count);
    }

    private static Bitmap getOrBuildFullBitmap(AppEntry app) {
        if (app == null || app.iconDrawable == null) return null;
        String key = app.getKey();
        Bitmap cached = FULL_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) return cached;

        try {
            Bitmap bmp = Bitmap.createBitmap(GLYPH_CACHE_SIZE, GLYPH_CACHE_SIZE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Drawable d = app.iconDrawable.getConstantState() != null
                    ? app.iconDrawable.getConstantState().newDrawable()
                    : app.iconDrawable;
            d.setBounds(0, 0, GLYPH_CACHE_SIZE, GLYPH_CACHE_SIZE);
            d.draw(c);
            FULL_CACHE.put(key, bmp);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Converts any Android app icon (AdaptiveIcon foreground or legacy icon) into a
     * crisp, high-contrast white alpha glyph mask suitable for iOS 27 Clear Liquid Glass.
     * Fully hardened against HARDWARE bitmaps, broken drawables, and low-RAM devices.
     */
    private static Bitmap getOrBuildMonoGlyph(AppEntry app) {
        if (app == null) return null;
        String key = app.getKey();
        Bitmap cached = MONO_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) return cached;

        Bitmap src = null;
        try {
            src = Bitmap.createBitmap(GLYPH_CACHE_SIZE, GLYPH_CACHE_SIZE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(src);

            boolean usedAdaptiveFg = false;
            if (app.foregroundDrawable != null) {
                try {
                    Drawable fg = app.foregroundDrawable.getConstantState() != null
                            ? app.foregroundDrawable.getConstantState().newDrawable()
                            : app.foregroundDrawable;
                    int expand = Math.round(GLYPH_CACHE_SIZE * 0.19f);
                    fg.setBounds(-expand, -expand, GLYPH_CACHE_SIZE + expand, GLYPH_CACHE_SIZE + expand);
                    fg.draw(c);
                    usedAdaptiveFg = true;
                } catch (Throwable ignored) {
                    // Fallback to full icon below
                }
            } else if (Build.VERSION.SDK_INT >= 26 && app.iconDrawable instanceof AdaptiveIconDrawable) {
                try {
                    Drawable fg = ((AdaptiveIconDrawable) app.iconDrawable).getForeground();
                    if (fg != null) {
                        int expand = Math.round(GLYPH_CACHE_SIZE * 0.19f);
                        fg.setBounds(-expand, -expand, GLYPH_CACHE_SIZE + expand, GLYPH_CACHE_SIZE + expand);
                        fg.draw(c);
                        usedAdaptiveFg = true;
                    }
                } catch (Throwable ignored) {
                }
            }

            if (!usedAdaptiveFg && app.iconDrawable != null) {
                try {
                    Drawable d = app.iconDrawable.getConstantState() != null
                            ? app.iconDrawable.getConstantState().newDrawable()
                            : app.iconDrawable;
                    d.setBounds(0, 0, GLYPH_CACHE_SIZE, GLYPH_CACHE_SIZE);
                    d.draw(c);
                } catch (Throwable ignored) {
                    // Draw a clean fallback rounded glyph square so icon never crashes
                    Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    fp.setColor(Color.WHITE);
                    c.drawRoundRect(28, 28, GLYPH_CACHE_SIZE - 28, GLYPH_CACHE_SIZE - 28, 22, 22, fp);
                }
            }

            int[] px = new int[GLYPH_CACHE_SIZE * GLYPH_CACHE_SIZE];
            src.getPixels(px, 0, GLYPH_CACHE_SIZE, 0, 0, GLYPH_CACHE_SIZE, GLYPH_CACHE_SIZE);

            if (usedAdaptiveFg) {
                for (int i = 0; i < px.length; i++) {
                    int p = px[i];
                    int a = Color.alpha(p);
                    if (a < 18) {
                        px[i] = 0;
                        continue;
                    }
                    int r = Color.red(p), g = Color.green(p), b = Color.blue(p);
                    float lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
                    int outA = Math.min(255, Math.round(a * (0.72f + 0.28f * lum)));
                    px[i] = Color.argb(outA, 255, 255, 255);
                }
            } else {
                int bg = sampleEdgeColor(px, GLYPH_CACHE_SIZE);
                int br = Color.red(bg), bgG = Color.green(bg), bb = Color.blue(bg);
                int fgHits = 0;
                int[] out = new int[px.length];
                for (int i = 0; i < px.length; i++) {
                    int p = px[i];
                    int a = Color.alpha(p);
                    if (a < 32) {
                        out[i] = 0;
                        continue;
                    }
                    int dr = Color.red(p) - br;
                    int dg = Color.green(p) - bgG;
                    int db = Color.blue(p) - bb;
                    float dist = (float) Math.sqrt(dr * dr + dg * dg + db * db) / 441.67f;
                    if (dist > 0.14f) {
                        int outA = Math.min(255, Math.round(Math.min(1f, (dist - 0.10f) * 3.8f) * a));
                        out[i] = Color.argb(outA, 255, 255, 255);
                        fgHits++;
                    }
                }
                if (fgHits > GLYPH_CACHE_SIZE * 4) {
                    px = out;
                } else {
                    for (int i = 0; i < px.length; i++) {
                        int p = px[i];
                        int a = Color.alpha(p);
                        float lum = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f;
                        int outA = Math.min(255, Math.round(a * Math.max(0.25f, lum)));
                        px[i] = Color.argb(outA, 255, 255, 255);
                    }
                }
            }

            Bitmap mono = Bitmap.createBitmap(GLYPH_CACHE_SIZE, GLYPH_CACHE_SIZE, Bitmap.Config.ARGB_8888);
            mono.setPixels(px, 0, GLYPH_CACHE_SIZE, 0, 0, GLYPH_CACHE_SIZE, GLYPH_CACHE_SIZE);
            MONO_CACHE.put(key, mono);
            return mono;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (src != null && !src.isRecycled()) {
                src.recycle();
            }
        }
    }

    private static int sampleEdgeColor(int[] px, int size) {
        int[] samples = {
                px[4 * size + 4],
                px[4 * size + (size - 5)],
                px[(size - 5) * size + 4],
                px[(size - 5) * size + (size - 5)]
        };
        int r = 0, g = 0, b = 0, n = 0;
        for (int s : samples) {
            if (Color.alpha(s) > 100) {
                r += Color.red(s);
                g += Color.green(s);
                b += Color.blue(s);
                n++;
            }
        }
        return n > 0 ? Color.rgb(r / n, g / n, b / n) : Color.WHITE;
    }

    private static int brighten(int color, float amount) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        return Color.rgb(
                Math.min(255, Math.round(r + (255 - r) * amount)),
                Math.min(255, Math.round(g + (255 - g) * amount)),
                Math.min(255, Math.round(b + (255 - b) * amount))
        );
    }
}
