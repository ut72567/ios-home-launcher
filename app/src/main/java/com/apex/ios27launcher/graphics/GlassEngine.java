package com.apex.ios27launcher.graphics;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import com.apex.ios27launcher.R;
import com.apex.ios27launcher.model.LauncherPrefs;

import java.util.ArrayList;
import java.util.List;

/**
 * Core iOS 27 Liquid Glass optical engine.
 *
 * Maintains:
 *  - Crisp full-res wallpaper bitmap scaled to screen bounds (centerCrop)
 *  - Ultra-fast cached downsampled frosted wallpaper bitmap (Stack Blur)
 *    driven by the user's Liquid Glass Slider (0.0 clear -> 1.0 heavily frosted)
 *  - Subtle magnified/refracted wallpaper bitmap for curved edge lensing
 *  - Adaptive luminance & extracted swatch palette for the Tinted Eyedropper
 */
public final class GlassEngine {
    private Bitmap rawWallpaper;
    private Bitmap blurredWallpaper;
    private Bitmap clearLensedWallpaper;
    private int screenW = 1080;
    private int screenH = 2340;
    private int currentWallpaperId = -1;
    private float currentFrost = -1f;
    private float averageLuminance = 0.26f;
    private final List<Integer> extractedSwatches = new ArrayList<>();
    private final List<Runnable> listeners = new ArrayList<>();

    private float parallaxX = 0f;
    private float parallaxY = 0f;

    public GlassEngine() {
        extractedSwatches.add(Color.rgb(218, 192, 158)); // Champagne bronze
        extractedSwatches.add(Color.rgb(160, 134, 108)); // Warm taupe
        extractedSwatches.add(Color.rgb(138, 178, 224)); // Ice azure
        extractedSwatches.add(Color.rgb(188, 176, 226)); // Soft lavender
        extractedSwatches.add(Color.rgb(168, 198, 182)); // Sage glass
        extractedSwatches.add(Color.rgb(212, 216, 224)); // Brushed silver
    }

    public void addListener(Runnable r) {
        if (r != null && !listeners.contains(r)) listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    private void notifyChanged() {
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).run();
        }
    }

    public void setScreenSize(int w, int h) {
        if (w <= 0 || h <= 0) return;
        if (w == screenW && h == screenH) return;
        screenW = w;
        screenH = h;
    }

    public int getScreenWidth() {
        return screenW;
    }

    public int getScreenHeight() {
        return screenH;
    }

    public void setParallax(float px, float py) {
        parallaxX = px;
        parallaxY = py;
    }

    public float getParallaxX() {
        return parallaxX;
    }

    public float getParallaxY() {
        return parallaxY;
    }

    public float getAverageLuminance() {
        return averageLuminance;
    }

    public List<Integer> getExtractedSwatches() {
        return extractedSwatches;
    }

    public Bitmap getRawWallpaper() {
        return rawWallpaper;
    }

    public Bitmap getBlurredWallpaper() {
        return blurredWallpaper != null ? blurredWallpaper : rawWallpaper;
    }

    public Bitmap getClearLensedWallpaper() {
        return clearLensedWallpaper != null ? clearLensedWallpaper : rawWallpaper;
    }

    public void loadWallpaper(Context ctx, int wallpaperId, float frost) {
        try {
            boolean sameWall = (wallpaperId == currentWallpaperId && rawWallpaper != null && !rawWallpaper.isRecycled());
            if (sameWall && Math.abs(frost - currentFrost) < 0.02f && blurredWallpaper != null && !blurredWallpaper.isRecycled()) {
                return;
            }
            if (!sameWall) {
                currentWallpaperId = wallpaperId;
                Bitmap decoded = decodeWallpaper(ctx, wallpaperId);
                if (decoded != null) {
                    Bitmap scaled = centerCropScale(decoded, Math.max(100, Math.min(1080, screenW)), Math.max(200, Math.min(2340, screenH)));
                    if (scaled != null) {
                        rawWallpaper = scaled;
                        if (decoded != scaled && !decoded.isRecycled()) decoded.recycle();
                        analyzePalette(rawWallpaper);
                        clearLensedWallpaper = createBlurredCopy(rawWallpaper, 0.18f, 3);
                    }
                }
            }
            rebuildBlur(frost);
            notifyChanged();
        } catch (Throwable ignored) {
            // Keep existing wallpaper or fallback gradient color
        }
    }

    public void updateFrost(float frost) {
        try {
            if (rawWallpaper == null || rawWallpaper.isRecycled()) return;
            if (Math.abs(frost - currentFrost) < 0.015f && blurredWallpaper != null && !blurredWallpaper.isRecycled()) return;
            rebuildBlur(frost);
            notifyChanged();
        } catch (Throwable ignored) {
        }
    }

    private void rebuildBlur(float frost) {
        currentFrost = Math.max(0f, Math.min(1f, frost));
        if (rawWallpaper == null) return;
        // Scale down to 1/6th for silky-smooth real-time multi-radius frost in <5ms
        int radius = Math.round(2 + currentFrost * 18);
        float scale = 0.22f - currentFrost * 0.08f; // 0.22 -> 0.14
        Bitmap next = createBlurredCopy(rawWallpaper, Math.max(0.11f, scale), radius);
        if (next != null) {
            blurredWallpaper = next;
        }
    }

    private Bitmap decodeWallpaper(Context ctx, int id) {
        if (id == LauncherPrefs.WALL_SYSTEM) {
            try {
                Drawable d = WallpaperManager.getInstance(ctx).getDrawable();
                if (d instanceof BitmapDrawable) {
                    Bitmap b = ((BitmapDrawable) d).getBitmap();
                    if (b != null && !b.isRecycled()) {
                        Bitmap copy = b.copy(Bitmap.Config.ARGB_8888, false);
                        if (copy != null) return copy;
                    }
                } else if (d != null) {
                    int tw = Math.max(100, Math.min(1080, screenW));
                    int th = Math.max(200, Math.min(2340, screenH));
                    Bitmap b = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(b);
                    d.setBounds(0, 0, tw, th);
                    d.draw(c);
                    return b;
                }
            } catch (Throwable ignored) {
                // Fall through to bundled Silk Bronze wallpaper if permission/HW bitmap restricted
            }
        }

        int resId = R.drawable.wallpaper_silk_bronze;
        if (id == LauncherPrefs.WALL_BLACK_CRYSTAL) {
            resId = R.drawable.wallpaper_black_crystal;
        } else if (id == LauncherPrefs.WALL_IRIDESCENT_GLASS) {
            resId = R.drawable.wallpaper_iridescent_glass;
        }
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            opts.inMutable = false;
            return BitmapFactory.decodeResource(ctx.getResources(), resId, opts);
        } catch (OutOfMemoryError oom) {
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                opts.inPreferredConfig = Bitmap.Config.RGB_565;
                return BitmapFactory.decodeResource(ctx.getResources(), resId, opts);
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static Bitmap centerCropScale(Bitmap src, int targetW, int targetH) {
        if (src.getWidth() == targetW && src.getHeight() == targetH) return src;
        Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float scale = Math.max((float) targetW / src.getWidth(), (float) targetH / src.getHeight());
        float dx = (targetW - src.getWidth() * scale) * 0.5f;
        float dy = (targetH - src.getHeight() * scale) * 0.5f;
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(dx, dy);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        c.drawBitmap(src, m, p);
        return out;
    }

    private void analyzePalette(Bitmap bmp) {
        if (bmp == null) return;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int stepX = Math.max(1, w / 16);
        int stepY = Math.max(1, h / 24);
        double lumSum = 0;
        int count = 0;
        int bestSat = 0;
        int warmSample = Color.rgb(218, 192, 158);
        int lightSample = Color.rgb(220, 224, 232);
        float bestBright = 0f;
        float[] hsv = new float[3];

        for (int y = stepY; y < h; y += stepY) {
            for (int x = stepX; x < w; x += stepX) {
                int c = bmp.getPixel(x, y);
                int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
                lumSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
                count++;
                Color.colorToHSV(c, hsv);
                int satScore = (int) (hsv[1] * hsv[2] * 1000f);
                if (satScore > bestSat && hsv[2] > 0.35f) {
                    bestSat = satScore;
                    warmSample = Color.HSVToColor(new float[]{hsv[0], Math.min(0.45f, hsv[1] + 0.15f), Math.max(0.76f, hsv[2])});
                }
                if (hsv[2] > bestBright && hsv[1] < 0.35f) {
                    bestBright = hsv[2];
                    lightSample = Color.HSVToColor(new float[]{hsv[0], Math.min(0.18f, hsv[1]), Math.min(0.95f, hsv[2] + 0.08f)});
                }
            }
        }
        averageLuminance = count > 0 ? (float) (lumSum / count) : 0.26f;

        extractedSwatches.clear();
        extractedSwatches.add(warmSample);
        extractedSwatches.add(lightSample);
        extractedSwatches.add(Color.rgb(218, 192, 158)); // Champagne
        extractedSwatches.add(Color.rgb(142, 184, 230)); // Ice Blue
        extractedSwatches.add(Color.rgb(192, 174, 232)); // Pearl Lavender
        extractedSwatches.add(Color.rgb(156, 206, 186)); // Mist Sage
    }

    /**
     * Draws a refracted, slightly magnified wallpaper slice behind a Liquid Glass surface
     * expressed in screen coordinates.
     */
    public void drawGlassBackdropSlice(
            Canvas canvas,
            RectF viewBoundsInScreen,
            RectF localDest,
            float frostAmount,
            Paint paint
    ) {
        Bitmap bmp = frostAmount < 0.18f ? getClearLensedWallpaper() : getBlurredWallpaper();
        if (bmp == null || bmp.isRecycled()) return;
        float sx = (float) bmp.getWidth() / screenW;
        float sy = (float) bmp.getHeight() / screenH;
        // Subtle optical lensing magnification (3.5% inward stretch mimics convex glass refraction)
        float zoom = 0.032f;
        float l = viewBoundsInScreen.left - parallaxX * 1.4f;
        float t = viewBoundsInScreen.top - parallaxY * 1.4f;
        float r = viewBoundsInScreen.right - parallaxX * 1.4f;
        float b = viewBoundsInScreen.bottom - parallaxY * 1.4f;
        float insetX = (r - l) * zoom;
        float insetY = (b - t) * zoom;

        android.graphics.Rect srcRect = new android.graphics.Rect(
                Math.max(0, Math.round((l + insetX) * sx)),
                Math.max(0, Math.round((t + insetY) * sy)),
                Math.min(bmp.getWidth(), Math.round((r - insetX) * sx)),
                Math.min(bmp.getHeight(), Math.round((b - insetY) * sy))
        );
        if (srcRect.width() <= 0 || srcRect.height() <= 0) return;
        canvas.drawBitmap(bmp, srcRect, localDest, paint);
    }

    /**
     * Fast Mario Klingemann Stack Blur — runs natively on Android 11+ with zero external libs.
     */
    private static Bitmap createBlurredCopy(Bitmap src, float scale, int radius) {
        if (src == null || src.isRecycled()) return null;
        int w = Math.max(16, Math.round(src.getWidth() * scale));
        int h = Math.max(16, Math.round(src.getHeight() * scale));
        Bitmap small = Bitmap.createScaledBitmap(src, w, h, true);
        if (radius < 1) return small;
        Bitmap out = small.isMutable() ? small : small.copy(Bitmap.Config.ARGB_8888, true);
        if (out != small) small.recycle();
        stackBlur(out, Math.min(24, radius));
        return out;
    }

    private static void stackBlur(Bitmap bitmap, int radius) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] pix = new int[w * h];
        bitmap.getPixels(pix, 0, w, 0, 0, w, h);

        int wm = w - 1;
        int hm = h - 1;
        int wh = w * h;
        int div = radius + radius + 1;

        int[] r = new int[wh];
        int[] g = new int[wh];
        int[] b = new int[wh];
        int rsum, gsum, bsum, x, y, i, p, yp, yi, yw;
        int[] vmin = new int[Math.max(w, h)];

        int divsum = (div + 1) >> 1;
        divsum *= divsum;
        int[] dv = new int[256 * divsum];
        for (i = 0; i < 256 * divsum; i++) dv[i] = (i / divsum);

        yw = yi = 0;
        int[][] stack = new int[div][3];
        int stackpointer, stackstart, rbs;
        int[] sir;
        int r1 = radius + 1;
        int routsum, goutsum, boutsum, rinsum, ginsum, binsum;

        for (y = 0; y < h; y++) {
            rinsum = ginsum = binsum = routsum = goutsum = boutsum = rsum = gsum = bsum = 0;
            for (i = -radius; i <= radius; i++) {
                p = pix[yi + Math.min(wm, Math.max(i, 0))];
                sir = stack[i + radius];
                sir[0] = (p & 0xff0000) >> 16;
                sir[1] = (p & 0x00ff00) >> 8;
                sir[2] = (p & 0x0000ff);
                rbs = r1 - Math.abs(i);
                rsum += sir[0] * rbs;
                gsum += sir[1] * rbs;
                bsum += sir[2] * rbs;
                if (i > 0) {
                    rinsum += sir[0];
                    ginsum += sir[1];
                    binsum += sir[2];
                } else {
                    routsum += sir[0];
                    goutsum += sir[1];
                    boutsum += sir[2];
                }
            }
            stackpointer = radius;
            for (x = 0; x < w; x++) {
                r[yi] = dv[rsum];
                g[yi] = dv[gsum];
                b[yi] = dv[bsum];

                rsum -= routsum;
                gsum -= goutsum;
                bsum -= boutsum;

                stackstart = stackpointer - radius + div;
                sir = stack[stackstart % div];

                routsum -= sir[0];
                goutsum -= sir[1];
                boutsum -= sir[2];

                if (y == 0) vmin[x] = Math.min(x + radius + 1, wm);
                p = pix[yw + vmin[x]];
                sir[0] = (p & 0xff0000) >> 16;
                sir[1] = (p & 0x00ff00) >> 8;
                sir[2] = (p & 0x0000ff);

                rinsum += sir[0];
                ginsum += sir[1];
                binsum += sir[2];

                rsum += rinsum;
                gsum += ginsum;
                bsum += binsum;

                stackpointer = (stackpointer + 1) % div;
                sir = stack[stackpointer % div];

                routsum += sir[0];
                goutsum += sir[1];
                boutsum += sir[2];

                rinsum -= sir[0];
                ginsum -= sir[1];
                binsum -= sir[2];

                yi++;
            }
            yw += w;
        }

        for (x = 0; x < w; x++) {
            rinsum = ginsum = binsum = routsum = goutsum = boutsum = rsum = gsum = bsum = 0;
            yp = -radius * w;
            for (i = -radius; i <= radius; i++) {
                yi = Math.max(0, yp) + x;
                sir = stack[i + radius];
                sir[0] = r[yi];
                sir[1] = g[yi];
                sir[2] = b[yi];
                rbs = r1 - Math.abs(i);
                rsum += r[yi] * rbs;
                gsum += g[yi] * rbs;
                bsum += b[yi] * rbs;
                if (i > 0) {
                    rinsum += sir[0];
                    ginsum += sir[1];
                    binsum += sir[2];
                } else {
                    routsum += sir[0];
                    goutsum += sir[1];
                    boutsum += sir[2];
                }
                if (i < hm) yp += w;
            }
            yi = x;
            stackpointer = radius;
            for (y = 0; y < h; y++) {
                pix[yi] = (0xff000000 & pix[yi]) | (dv[rsum] << 16) | (dv[gsum] << 8) | dv[bsum];

                rsum -= routsum;
                gsum -= goutsum;
                bsum -= boutsum;

                stackstart = stackpointer - radius + div;
                sir = stack[stackstart % div];

                routsum -= sir[0];
                goutsum -= sir[1];
                boutsum -= sir[2];

                if (x == 0) vmin[y] = Math.min(y + r1, hm) * w;
                p = x + vmin[y];
                sir[0] = r[p];
                sir[1] = g[p];
                sir[2] = b[p];

                rinsum += sir[0];
                ginsum += sir[1];
                binsum += sir[2];

                rsum += rinsum;
                gsum += ginsum;
                bsum += binsum;

                stackpointer = (stackpointer + 1) % div;
                sir = stack[stackpointer];

                routsum += sir[0];
                goutsum += sir[1];
                boutsum += sir[2];

                rinsum -= sir[0];
                ginsum -= sir[1];
                binsum -= sir[2];

                yi += w;
            }
        }
        bitmap.setPixels(pix, 0, w, 0, 0, w, h);
    }
}
