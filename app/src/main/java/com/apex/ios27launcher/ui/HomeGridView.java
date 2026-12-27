package com.apex.ios27launcher.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.apex.ios27launcher.data.AppRepository;
import com.apex.ios27launcher.data.LayoutStore;
import com.apex.ios27launcher.data.SystemStatusProvider;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.IconRenderer;
import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.HomeItem;
import com.apex.ios27launcher.model.LauncherPrefs;
import com.apex.ios27launcher.model.WidgetWeatherData;

import java.util.List;

/**
 * Renders one 4x6 iOS 27 Home Screen page with Liquid Glass apps, widgets,
 * optional labels (default OFF for the sleek Large/Clear iOS 27 aesthetic),
 * long-press edit/jiggle mode, and drag-and-drop cell reordering.
 */
public final class HomeGridView extends View {
    public interface Callback {
        void onAppClicked(AppEntry app);
        void onWidgetClicked(HomeItem widget);
        void onItemMoved(HomeItem item, int newCol, int newRow);
        void onItemRemoveRequested(HomeItem item);
        void onEnterEditMode(HomeItem target);
        void onEmptyLongPressed();
    }

    private final int pageIndex;
    private final GlassEngine glassEngine;
    private final LauncherPrefs prefs;
    private final AppRepository repo;
    private final SystemStatusProvider statusProvider;
    private final Callback callback;
    private final IconRenderer iconRenderer = new IconRenderer();
    private final WidgetRenderer widgetRenderer = new WidgetRenderer();

    private List<HomeItem> items;
    private WidgetWeatherData weatherData;
    private boolean editMode = false;
    private boolean mediaPlaying = false;

    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint removeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint removeLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dropHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cellRect = new RectF();
    private final RectF iconLocal = new RectF();
    private final RectF iconScreen = new RectF();
    private final int[] loc = new int[2];

    private HomeItem pressedItem = null;
    private HomeItem draggingItem = null;
    private float touchDownX, touchDownY, dragX, dragY;
    private int hoverCol = -1, hoverRow = -1;
    private boolean longPressFired = false;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            longPressFired = true;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (pressedItem != null) {
                draggingItem = pressedItem;
                dragX = touchDownX;
                dragY = touchDownY;
                if (callback != null) callback.onEnterEditMode(pressedItem);
            } else if (callback != null) {
                callback.onEmptyLongPressed();
            }
            invalidate();
        }
    };

    public HomeGridView(
            Context context,
            int pageIndex,
            GlassEngine glassEngine,
            LauncherPrefs prefs,
            AppRepository repo,
            SystemStatusProvider statusProvider,
            Callback callback
    ) {
        super(context);
        this.pageIndex = pageIndex;
        this.glassEngine = glassEngine;
        this.prefs = prefs;
        this.repo = repo;
        this.statusProvider = statusProvider;
        this.callback = callback;

        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setColor(Color.argb(242, 255, 255, 255));
        removeBgPaint.setColor(Color.argb(228, 240, 240, 245));
        removeLinePaint.setColor(Color.rgb(45, 45, 48));
        removeLinePaint.setStrokeCap(Paint.Cap.ROUND);
        dropHighlightPaint.setStyle(Paint.Style.STROKE);
        dropHighlightPaint.setColor(Color.argb(120, 255, 255, 255));
    }

    public int getPageIndex() {
        return pageIndex;
    }

    public void setItems(List<HomeItem> pageItems) {
        this.items = pageItems;
        invalidate();
    }

    public void setWeatherData(WidgetWeatherData data) {
        this.weatherData = data;
        invalidate();
    }

    public void setEditMode(boolean editMode) {
        this.editMode = editMode;
        invalidate();
    }

    public void setMediaPlaying(boolean playing) {
        this.mediaPlaying = playing;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (items == null || getWidth() <= 0 || getHeight() <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        getLocationOnScreen(loc);

        float padH = 16f * d;
        float padV = 6f * d;
        float gap = 12f * d;
        float availW = getWidth() - padH * 2f - gap * (LayoutStore.COLS - 1);
        float availH = getHeight() - padV * 2f - gap * (LayoutStore.ROWS - 1);
        float cellW = availW / LayoutStore.COLS;
        float cellH = availH / LayoutStore.ROWS;

        // Draw subtle drop target highlight while dragging
        if (draggingItem != null && hoverCol >= 0 && hoverRow >= 0) {
            float l = padH + hoverCol * (cellW + gap);
            float t = padV + hoverRow * (cellH + gap);
            float r = l + draggingItem.spanX * cellW + (draggingItem.spanX - 1) * gap;
            float b = t + draggingItem.spanY * cellH + (draggingItem.spanY - 1) * gap;
            dropHighlightPaint.setStrokeWidth(2f * d);
            canvas.drawRoundRect(l, t, r, b, 20f * d, 20f * d, dropHighlightPaint);
        }

        // Draw non-dragged items first
        for (int i = 0; i < items.size(); i++) {
            HomeItem item = items.get(i);
            if (item == draggingItem) continue;
            computeCellRect(item, padH, padV, gap, cellW, cellH, cellRect);
            drawItem(canvas, item, cellRect, d, item == pressedItem, i);
        }

        // Draw dragged item floating smoothly on top
        if (draggingItem != null) {
            computeCellRect(draggingItem, padH, padV, gap, cellW, cellH, cellRect);
            float cx = cellRect.centerX(), cy = cellRect.centerY();
            float dx = dragX - touchDownX;
            float dy = dragY - touchDownY;
            cellRect.offset(dx, dy);
            canvas.save();
            canvas.scale(1.06f, 1.06f, cx + dx, cy + dy);
            drawItem(canvas, draggingItem, cellRect, d, false, 0);
            canvas.restore();
        }

        if (editMode) {
            postInvalidateOnAnimation();
        }
    }

    private void drawItem(Canvas canvas, HomeItem item, RectF rect, float d, boolean pressed, int seed) {
        canvas.save();
        if (editMode && item != draggingItem) {
            float t = (System.currentTimeMillis() + seed * 137L) * 0.017f;
            float angle = (float) Math.sin(t) * (item.isWidget() ? 0.65f : 1.45f);
            canvas.rotate(angle, rect.centerX(), rect.centerY());
        }

        if (item.isWidget()) {
            iconScreen.set(loc[0] + rect.left, loc[1] + rect.top, loc[0] + rect.right, loc[1] + rect.bottom);
            widgetRenderer.drawWidget(
                    canvas, item, rect, iconScreen, glassEngine, prefs,
                    weatherData, statusProvider, d, mediaPlaying
            );
        } else if (item.type == HomeItem.TYPE_APP) {
            AppEntry app = repo.getByKey(item.appKey);
            boolean showLabel = prefs.isShowLabels();
            float labelReserve = showLabel ? 16f * d : 0f;
            float availIcon = Math.min(rect.width(), rect.height() - labelReserve);
            float size = prefs.isLargeIcons() ? availIcon * 0.94f : availIcon * 0.84f;

            float cx = rect.centerX();
            float cy = showLabel ? (rect.top + availIcon * 0.5f) : rect.centerY();
            iconLocal.set(cx - size * 0.5f, cy - size * 0.5f, cx + size * 0.5f, cy + size * 0.5f);
            iconScreen.set(loc[0] + iconLocal.left, loc[1] + iconLocal.top, loc[0] + iconLocal.right, loc[1] + iconLocal.bottom);

            iconRenderer.drawAppIcon(canvas, app, iconLocal, iconScreen, glassEngine, prefs, d, pressed);

            if (showLabel && app != null) {
                labelPaint.setTextSize(11f * d);
                labelPaint.setShadowLayer(3f * d, 0f, 1f * d, Color.argb(120, 0, 0, 0));
                String shortLabel = TextUtils.ellipsize(app.label, new android.text.TextPaint(labelPaint), rect.width() + 4f * d, TextUtils.TruncateAt.END).toString();
                canvas.drawText(shortLabel, cx, rect.bottom - 2f * d, labelPaint);
                labelPaint.clearShadowLayer();
            }
        }

        // Edit-mode remove ("-") pill
        if (editMode) {
            float bx = rect.left + 8f * d;
            float by = rect.top + 8f * d;
            float br = 9.5f * d;
            canvas.drawCircle(bx, by, br, removeBgPaint);
            removeLinePaint.setStrokeWidth(2.2f * d);
            canvas.drawLine(bx - 4.2f * d, by, bx + 4.2f * d, by, removeLinePaint);
        }

        canvas.restore();
    }

    private void computeCellRect(HomeItem item, float padH, float padV, float gap, float cellW, float cellH, RectF out) {
        float l = padH + item.col * (cellW + gap);
        float t = padV + item.row * (cellH + gap);
        float r = l + item.spanX * cellW + (item.spanX - 1) * gap;
        float b = t + item.spanY * cellH + (item.spanY - 1) * gap;
        out.set(l, t, r, b);
    }

    private HomeItem hitTest(float x, float y) {
        if (items == null) return null;
        float d = getResources().getDisplayMetrics().density;
        float padH = 16f * d, padV = 6f * d, gap = 12f * d;
        float cellW = (getWidth() - padH * 2f - gap * (LayoutStore.COLS - 1)) / LayoutStore.COLS;
        float cellH = (getHeight() - padV * 2f - gap * (LayoutStore.ROWS - 1)) / LayoutStore.ROWS;

        for (int i = items.size() - 1; i >= 0; i--) {
            HomeItem item = items.get(i);
            computeCellRect(item, padH, padV, gap, cellW, cellH, cellRect);
            if (cellRect.contains(x, y)) return item;
        }
        return null;
    }

    private boolean isRemoveBadgeHit(HomeItem item, float x, float y) {
        if (!editMode || item == null) return false;
        float d = getResources().getDisplayMetrics().density;
        float padH = 16f * d, padV = 6f * d, gap = 12f * d;
        float cellW = (getWidth() - padH * 2f - gap * (LayoutStore.COLS - 1)) / LayoutStore.COLS;
        float cellH = (getHeight() - padV * 2f - gap * (LayoutStore.ROWS - 1)) / LayoutStore.ROWS;
        computeCellRect(item, padH, padV, gap, cellW, cellH, cellRect);
        float bx = cellRect.left + 8f * d;
        float by = cellRect.top + 8f * d;
        float dx = x - bx, dy = y - by;
        return dx * dx + dy * dy <= (18f * d) * (18f * d);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        float d = getResources().getDisplayMetrics().density;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchDownX = x;
                touchDownY = y;
                longPressFired = false;
                pressedItem = hitTest(x, y);
                if (editMode && pressedItem != null && isRemoveBadgeHit(pressedItem, x, y)) {
                    if (callback != null) callback.onItemRemoveRequested(pressedItem);
                    pressedItem = null;
                    return true;
                }
                postDelayed(longPressRunnable, 460);
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                float dist = (float) Math.hypot(x - touchDownX, y - touchDownY);
                if (draggingItem != null) {
                    dragX = x;
                    dragY = y;
                    float padH = 16f * d, padV = 6f * d, gap = 12f * d;
                    float cellW = (getWidth() - padH * 2f - gap * (LayoutStore.COLS - 1)) / LayoutStore.COLS;
                    float cellH = (getHeight() - padV * 2f - gap * (LayoutStore.ROWS - 1)) / LayoutStore.ROWS;
                    hoverCol = Math.max(0, Math.min(LayoutStore.COLS - draggingItem.spanX, Math.round((x - padH - draggingItem.spanX * cellW * 0.5f) / (cellW + gap))));
                    hoverRow = Math.max(0, Math.min(LayoutStore.ROWS - draggingItem.spanY, Math.round((y - padV - draggingItem.spanY * cellH * 0.5f) / (cellH + gap))));
                    invalidate();
                    return true;
                } else if (dist > 14f * d) {
                    removeCallbacks(longPressRunnable);
                    pressedItem = null;
                    invalidate();
                    return false;
                }
                return true;

            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRunnable);
                if (draggingItem != null) {
                    HomeItem moved = draggingItem;
                    draggingItem = null;
                    if (hoverCol >= 0 && hoverRow >= 0 && callback != null) {
                        callback.onItemMoved(moved, hoverCol, hoverRow);
                    }
                    hoverCol = -1;
                    hoverRow = -1;
                    pressedItem = null;
                    invalidate();
                    return true;
                }
                HomeItem target = pressedItem;
                pressedItem = null;
                invalidate();
                if (!longPressFired && target != null && !editMode) {
                    if (target.isWidget()) {
                        if (callback != null) callback.onWidgetClicked(target);
                    } else if (target.type == HomeItem.TYPE_APP) {
                        AppEntry app = repo.getByKey(target.appKey);
                        if (app != null && callback != null) callback.onAppClicked(app);
                    }
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                pressedItem = null;
                draggingItem = null;
                hoverCol = -1;
                hoverRow = -1;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
