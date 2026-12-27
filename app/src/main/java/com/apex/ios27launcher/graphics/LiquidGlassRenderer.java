package com.apex.ios27launcher.graphics;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Shared optical renderer for authentic iOS 27 Liquid Glass surfaces:
 *   1. Soft ambient depth shadow beneath the floating glass slab
 *   2. Refracted / blurred wallpaper slice clipped to continuous squircle path
 *   3. Adaptive translucent veil & sheen controlled by the Liquid Glass Slider
 *   4. Smoked dark edge inner rim (real glass thickness)
 *   5. Razor-sharp dual-lobe specular bevel border (responds to gyro tilt!)
 */
public final class LiquidGlassRenderer {
    private static final Paint BITMAP_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Paint FILL_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint STROKE_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint SHADOW_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);

    static {
        STROKE_PAINT.setStyle(Paint.Style.STROKE);
        FILL_PAINT.setStyle(Paint.Style.FILL);
        SHADOW_PAINT.setStyle(Paint.Style.FILL);
    }

    private LiquidGlassRenderer() {}

    public static void drawGlassCard(
            Canvas canvas,
            Path clipPath,
            RectF localRect,
            RectF screenRect,
            GlassEngine engine,
            float cornerRadius,
            float frost,           // 0.0 crystal clear -> 1.0 frosted
            int baseTintRgb,       // 0 for neutral frosted clear, or tint color
            float tintAlpha,       // 0..1 additional tint veil
            boolean blackCrystal,  // deep smoked obsidian glass variant
            boolean drawCornerGlow,// strong top-right specular lens highlight (Weather / Clock / Search cards)
            float strokeWidthPx
    ) {
        if (canvas == null || clipPath == null || localRect == null
                || localRect.width() <= 1f || localRect.height() <= 1f) {
            return;
        }
        // 1. Subtle floating elevation shadow
        SHADOW_PAINT.setColor(Color.argb(blackCrystal ? 95 : 58, 0, 0, 0));
        canvas.save();
        canvas.translate(0f, Math.max(2f, strokeWidthPx * 2.2f));
        canvas.drawPath(clipPath, SHADOW_PAINT);
        canvas.restore();

        // 2. Clipped optical glass interior
        canvas.save();
        canvas.clipPath(clipPath);

        if (engine != null && screenRect != null) {
            engine.drawGlassBackdropSlice(canvas, screenRect, localRect, frost, BITMAP_PAINT);
        }

        // 3. Adaptive veil (Liquid Glass slider scales translucency smoothly!)
        if (blackCrystal) {
            int veilTop = Color.argb(Math.round(135 + frost * 78), 16, 18, 24);
            int veilBot = Color.argb(Math.round(165 + frost * 72), 8, 10, 14);
            FILL_PAINT.setShader(new LinearGradient(
                    localRect.left, localRect.top, localRect.right, localRect.bottom,
                    veilTop, veilBot, Shader.TileMode.CLAMP
            ));
            canvas.drawRect(localRect, FILL_PAINT);
        } else if (baseTintRgb != 0 && tintAlpha > 0.01f) {
            int r = Color.red(baseTintRgb), g = Color.green(baseTintRgb), b = Color.blue(baseTintRgb);
            int aTop = Math.min(230, Math.round((46 + frost * 92) + tintAlpha * 88));
            int aBot = Math.min(235, Math.round((28 + frost * 78) + tintAlpha * 102));
            FILL_PAINT.setShader(new LinearGradient(
                    localRect.left, localRect.top, localRect.right, localRect.bottom,
                    Color.argb(aTop, r, g, b),
                    Color.argb(aBot, Math.max(0, r - 28), Math.max(0, g - 28), Math.max(0, b - 28)),
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRect(localRect, FILL_PAINT);
        } else {
            // Signature iOS 27 Clear Liquid Glass: smoky warm depth + crisp top sheen
            int aTop = Math.round(46 + frost * 88);
            int aMid = Math.round(22 + frost * 64);
            int aBot = Math.round(38 + frost * 80);
            FILL_PAINT.setShader(new LinearGradient(
                    localRect.left, localRect.top, localRect.left, localRect.bottom,
                    new int[]{
                            Color.argb(aTop, 255, 255, 255),
                            Color.argb(aMid, 225, 218, 210),
                            Color.argb(aBot, 28, 24, 22)
                    },
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRect(localRect, FILL_PAINT);
        }

        // 4. Curved internal specular reflection flare (like Weather & Search widgets in iOS 27 ref)
        if (drawCornerGlow && engine != null) {
            float gx = localRect.right - localRect.width() * (0.20f - engine.getParallaxX() * 0.008f);
            float gy = localRect.top + localRect.height() * (0.16f - engine.getParallaxY() * 0.008f);
            float rad = Math.max(localRect.width(), localRect.height()) * 0.65f;
            FILL_PAINT.setShader(new RadialGradient(
                    gx, gy, rad,
                    new int[]{
                            Color.argb(blackCrystal ? 46 : 74, 255, 252, 246),
                            Color.argb(14, 255, 255, 255),
                            Color.TRANSPARENT
                    },
                    new float[]{0f, 0.48f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRect(localRect, FILL_PAINT);
        }

        // 5. Inner dark edge thickness line
        FILL_PAINT.setShader(null);
        STROKE_PAINT.setShader(null);
        STROKE_PAINT.setStrokeWidth(strokeWidthPx * 2.1f);
        STROKE_PAINT.setColor(Color.argb(blackCrystal ? 85 : 36, 0, 0, 0));
        canvas.drawPath(clipPath, STROKE_PAINT);

        canvas.restore();

        // 6. Signature iOS 27 Dual-Lobe Specular Bevel Rim (shifts subtly with gyro tilt!)
        float shiftX = engine != null ? engine.getParallaxX() * 1.8f : 0f;
        float shiftY = engine != null ? engine.getParallaxY() * 1.8f : 0f;
        int rimHi = blackCrystal ? 185 : 228;
        int rimLow = blackCrystal ? 105 : 148;
        int rimMid = blackCrystal ? 18 : 28;
        STROKE_PAINT.setStrokeWidth(strokeWidthPx);
        STROKE_PAINT.setShader(new LinearGradient(
                localRect.left + shiftX, localRect.top + shiftY,
                localRect.right - shiftX, localRect.bottom - shiftY,
                new int[]{
                        Color.argb(rimHi, 255, 252, 246),
                        Color.argb(rimMid, 255, 255, 255),
                        Color.argb(rimMid, 255, 255, 255),
                        Color.argb(rimLow, 255, 250, 242)
                },
                new float[]{0f, 0.36f, 0.68f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawPath(clipPath, STROKE_PAINT);
        STROKE_PAINT.setShader(null);
    }
}
