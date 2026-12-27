package com.apex.ios27launcher.graphics;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Generates authentic iOS continuous-curvature squircle paths (superellipse)
 * so app icons, widgets, folders, and Liquid Glass panels match Apple's silhouette
 * instead of plain circular-arc rounded rectangles.
 */
public final class SquirclePath {
    private SquirclePath() {}

    /**
     * Fills {@code out} with a smooth superellipse-like continuous corner rectangle.
     *
     * @param cornerRatio Typical iOS icon ratio is ~0.228f (of shorter side).
     */
    public static void build(Path out, float left, float top, float right, float bottom, float cornerRadius) {
        out.reset();
        float w = right - left;
        float h = bottom - top;
        if (w <= 0f || h <= 0f) return;

        float maxR = Math.min(w, h) * 0.5f;
        float r = Math.max(0f, Math.min(cornerRadius, maxR));
        // Slight continuous-curve extension factor creates Apple's signature smooth shoulder
        float s = Math.min(maxR, r * 1.24f);
        float c1 = r * 0.22f; // Outer shoulder control
        float c2 = r * 0.56f; // Inner curve control

        out.moveTo(left + s, top);
        out.lineTo(right - s, top);
        // Top-right continuous corner
        out.cubicTo(right - c2, top, right, top + c2, right, top + s);
        out.lineTo(right, bottom - s);
        // Bottom-right continuous corner
        out.cubicTo(right, bottom - c2, right - c2, bottom, right - s, bottom);
        out.lineTo(left + s, bottom);
        // Bottom-left continuous corner
        out.cubicTo(left + c2, bottom, left, bottom - c2, left, bottom - s);
        out.lineTo(left, top + s);
        // Top-left continuous corner
        out.cubicTo(left, top + c2, left + c2, top, left + s, top);
        out.close();

        // Keep unused parameter note clean for future tuning
        if (c1 < 0f) {
            out.addRoundRect(new RectF(left, top, right, bottom), r, r, Path.Direction.CW);
        }
    }

    public static void build(Path out, RectF rect, float cornerRadius) {
        build(out, rect.left, rect.top, rect.right, rect.bottom, cornerRadius);
    }

    public static float iosIconRadius(float size) {
        return size * 0.232f;
    }

    public static float iosWidgetRadius(float shorterSide) {
        return shorterSide * 0.165f;
    }
}
