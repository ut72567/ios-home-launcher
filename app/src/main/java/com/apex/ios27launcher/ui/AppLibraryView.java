package com.apex.ios27launcher.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.apex.ios27launcher.data.AppRepository;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.IconRenderer;
import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.LauncherPrefs;

import java.util.List;
import java.util.Map;

/**
 * Swipe-right iOS 27 App Library page featuring smart frosted 2x2 category pods
 * (Suggestions, Social, Communication, Entertainment, Productivity, Utilities, etc.)
 * with direct tap-to-launch icons and a top Spotlight search bar.
 */
public final class AppLibraryView extends FrameLayout {
    public interface Callback {
        void onAppSelected(AppEntry app);
        void onSearchBarTapped();
    }

    private final GlassEngine glassEngine;
    private final LauncherPrefs prefs;
    private final AppRepository repo;
    private final Callback callback;
    private final GridLayout grid;
    private final IconRenderer iconRenderer = new IconRenderer();

    public AppLibraryView(Context context, GlassEngine engine, LauncherPrefs prefs, AppRepository repo, Callback callback) {
        super(context);
        this.glassEngine = engine;
        this.prefs = prefs;
        this.repo = repo;
        this.callback = callback;

        float d = context.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Math.round(18 * d), Math.round(52 * d), Math.round(18 * d), Math.round(28 * d));

        // Top Liquid Glass Search Bar
        TextView searchBar = new TextView(context);
        searchBar.setText("\uD83D\uDD0D   App Library");
        searchBar.setTextColor(Color.argb(235, 255, 255, 255));
        searchBar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchBar.setGravity(Gravity.CENTER);
        searchBar.setPadding(0, Math.round(12 * d), 0, Math.round(12 * d));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(Color.argb(72, 255, 255, 255));
        barBg.setCornerRadius(24 * d);
        barBg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(120, 255, 255, 255));
        searchBar.setBackground(barBg);
        searchBar.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) callback.onSearchBarTapped();
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sLp.bottomMargin = Math.round(18 * d);
        root.addView(searchBar, sLp);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);

        grid = new GridLayout(context);
        grid.setColumnCount(2);
        scroll.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        refresh();
    }

    public void refresh() {
        grid.removeAllViews();
        Context ctx = getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        Map<String, List<AppEntry>> groups = repo.getGroupedByCategory();

        int col = 0;
        for (Map.Entry<String, List<AppEntry>> e : groups.entrySet()) {
            String catName = e.getKey();
            List<AppEntry> catApps = e.getValue();

            LinearLayout podWrap = new LinearLayout(ctx);
            podWrap.setOrientation(LinearLayout.VERTICAL);
            podWrap.setGravity(Gravity.CENTER_HORIZONTAL);

            GridLayout.LayoutParams gLp = new GridLayout.LayoutParams();
            gLp.width = 0;
            gLp.height = LayoutParams.WRAP_CONTENT;
            gLp.columnSpec = GridLayout.spec(col % 2, 1f);
            gLp.setMargins(Math.round(8 * d), Math.round(6 * d), Math.round(8 * d), Math.round(14 * d));
            podWrap.setLayoutParams(gLp);

            // Frosted 2x2 Pod container
            FrameLayout pod = new FrameLayout(ctx);
            int podSize = Math.round(156 * d);
            GradientDrawable podBg = new GradientDrawable();
            podBg.setColor(Color.argb(Math.round(54 + prefs.getGlassFrost() * 48), 255, 255, 255));
            podBg.setCornerRadius(28 * d);
            podBg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(128, 255, 255, 255));
            pod.setBackground(podBg);
            pod.setPadding(Math.round(12 * d), Math.round(12 * d), Math.round(12 * d), Math.round(12 * d));

            GridLayout inner = new GridLayout(ctx);
            inner.setColumnCount(2);
            inner.setRowCount(2);
            int cellSize = Math.round(62 * d);
            for (int i = 0; i < Math.min(4, catApps.size()); i++) {
                final AppEntry app = catApps.get(i);
                AppIconThumb thumb = new AppIconThumb(ctx, app, glassEngine, prefs, iconRenderer);
                GridLayout.LayoutParams tLp = new GridLayout.LayoutParams();
                tLp.width = cellSize;
                tLp.height = cellSize;
                tLp.setMargins(Math.round(3 * d), Math.round(3 * d), Math.round(3 * d), Math.round(3 * d));
                thumb.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (callback != null) callback.onAppSelected(app);
                    }
                });
                inner.addView(thumb, tLp);
            }
            pod.addView(inner, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            podWrap.addView(pod, new LinearLayout.LayoutParams(podSize, podSize));

            TextView label = new TextView(ctx);
            label.setText(catName);
            label.setTextColor(Color.argb(235, 255, 255, 255));
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lLp.topMargin = Math.round(6 * d);
            podWrap.addView(label, lLp);

            grid.addView(podWrap);
            col++;
        }
    }

    /** Lightweight standalone Liquid Glass icon view used inside App Library & Spotlight. */
    static final class AppIconThumb extends View {
        private final AppEntry app;
        private final GlassEngine engine;
        private final LauncherPrefs prefs;
        private final IconRenderer renderer;
        private final android.graphics.RectF local = new android.graphics.RectF();
        private final android.graphics.RectF screen = new android.graphics.RectF();
        private final int[] loc = new int[2];

        AppIconThumb(Context ctx, AppEntry app, GlassEngine engine, LauncherPrefs prefs, IconRenderer renderer) {
            super(ctx);
            this.app = app;
            this.engine = engine;
            this.prefs = prefs;
            this.renderer = renderer;
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            getLocationOnScreen(loc);
            float pad = 2f * d;
            local.set(pad, pad, getWidth() - pad, getHeight() - pad);
            screen.set(loc[0] + local.left, loc[1] + local.top, loc[0] + local.right, loc[1] + local.bottom);
            renderer.drawAppIcon(canvas, app, local, screen, engine, prefs, d, false);
        }
    }
}
