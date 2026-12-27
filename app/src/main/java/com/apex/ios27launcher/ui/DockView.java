package com.apex.ios27launcher.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.apex.ios27launcher.data.AppRepository;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.IconRenderer;
import com.apex.ios27launcher.graphics.LiquidGlassRenderer;
import com.apex.ios27launcher.graphics.SquirclePath;
import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.LauncherPrefs;

import java.util.List;

/**
 * Floating iOS 27 Liquid Glass Dock capsule anchoring up to 4 pinned apps.
 */
public final class DockView extends View {
    public interface Callback {
        void onDockAppClicked(AppEntry app);
        void onDockAppLongPressed(AppEntry app);
    }

    private final GlassEngine glassEngine;
    private final LauncherPrefs prefs;
    private final AppRepository repo;
    private final IconRenderer iconRenderer = new IconRenderer();
    private final Callback callback;
    private List<String> dockKeys;

    private final Path dockPath = new Path();
    private final RectF dockLocal = new RectF();
    private final RectF dockScreen = new RectF();
    private final RectF slotLocal = new RectF();
    private final RectF slotScreen = new RectF();
    private final int[] loc = new int[2];
    private int pressedIndex = -1;
    private boolean longPressTriggered = false;
    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (pressedIndex >= 0 && dockKeys != null && pressedIndex < dockKeys.size()) {
                longPressTriggered = true;
                AppEntry app = repo.getByKey(dockKeys.get(pressedIndex));
                if (app != null && callback != null) callback.onDockAppLongPressed(app);
            }
        }
    };

    public DockView(Context context, GlassEngine engine, LauncherPrefs prefs, AppRepository repo, Callback callback) {
        super(context);
        this.glassEngine = engine;
        this.prefs = prefs;
        this.repo = repo;
        this.callback = callback;
        setWillNotDraw(false);
    }

    public void setDockKeys(List<String> keys) {
        this.dockKeys = keys;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float density = getResources().getDisplayMetrics().density;
        getLocationOnScreen(loc);

        dockLocal.set(0, 0, w, h);
        dockScreen.set(loc[0], loc[1], loc[0] + w, loc[1] + h);

        boolean blackCrystal = prefs.getIconStyle() == LauncherPrefs.STYLE_BLACK_CRYSTAL;
        int tint = prefs.getIconStyle() == LauncherPrefs.STYLE_TINTED ? prefs.getTintColor() : 0;
        float tintAlpha = prefs.getIconStyle() == LauncherPrefs.STYLE_TINTED ? 0.24f : 0f;
        int dockStyle = prefs.getDockStyle();
        float radius = dockStyle == LauncherPrefs.DOCK_COMPACT ? h * 0.28f : h * 0.36f;

        if (dockStyle != LauncherPrefs.DOCK_MINIMAL_CLEAR) {
            SquirclePath.build(dockPath, dockLocal, radius);
            LiquidGlassRenderer.drawGlassCard(
                    canvas, dockPath, dockLocal, dockScreen, glassEngine, radius,
                    Math.max(0.18f, prefs.getGlassFrost()),
                    tint, tintAlpha, blackCrystal, false, 1.3f * density
            );
        }

        if (dockKeys == null || dockKeys.isEmpty()) return;
        int count = Math.min(4, dockKeys.size());
        float padH = 14f * density;
        float slotW = (w - padH * 2f) / 4f;
        float iconSize = Math.min(slotW * 0.80f, h * 0.72f);

        for (int i = 0; i < count; i++) {
            AppEntry app = repo.getByKey(dockKeys.get(i));
            if (app == null) continue;
            float cx = padH + slotW * (i + 0.5f);
            float cy = h * 0.5f;
            slotLocal.set(cx - iconSize * 0.5f, cy - iconSize * 0.5f, cx + iconSize * 0.5f, cy + iconSize * 0.5f);
            slotScreen.set(loc[0] + slotLocal.left, loc[1] + slotLocal.top, loc[0] + slotLocal.right, loc[1] + slotLocal.bottom);
            iconRenderer.drawAppIcon(canvas, app, slotLocal, slotScreen, glassEngine, prefs, density, i == pressedIndex);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (dockKeys == null || dockKeys.isEmpty()) return false;
        float density = getResources().getDisplayMetrics().density;
        float padH = 14f * density;
        float slotW = (getWidth() - padH * 2f) / 4f;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                int idx = (int) ((event.getX() - padH) / slotW);
                if (idx >= 0 && idx < Math.min(4, dockKeys.size())) {
                    pressedIndex = idx;
                    longPressTriggered = false;
                    postDelayed(longPressRunnable, 480);
                    invalidate();
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_UP: {
                removeCallbacks(longPressRunnable);
                int idx = pressedIndex;
                pressedIndex = -1;
                invalidate();
                if (!longPressTriggered && idx >= 0 && idx < dockKeys.size()) {
                    AppEntry app = repo.getByKey(dockKeys.get(idx));
                    if (app != null && callback != null) callback.onDockAppClicked(app);
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                pressedIndex = -1;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
