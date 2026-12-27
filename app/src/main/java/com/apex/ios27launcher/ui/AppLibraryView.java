package com.apex.ios27launcher.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.apex.ios27launcher.data.AppRepository;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.IconRenderer;
import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.LauncherPrefs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Swipe-right iOS 27 App Library page featuring smart frosted 2x2 category pods.
 * Uses pure nested LinearLayout rows (zero GridLayout layout-spec crashes across OEMs).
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
    private final LinearLayout rowsContainer;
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
        root.setPadding(Math.round(18 * d), Math.round(16 * d), Math.round(18 * d), Math.round(24 * d));

        // Top Liquid Glass Search Bar
        TextView searchBar = new TextView(context);
        searchBar.setText("Search App Library");
        searchBar.setTextColor(Color.argb(235, 255, 255, 255));
        searchBar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchBar.setGravity(Gravity.CENTER);
        searchBar.setPadding(0, Math.round(12 * d), 0, Math.round(12 * d));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(Color.argb(72, 255, 255, 255));
        barBg.setCornerRadius(24 * d);
        barBg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(128, 255, 252, 245));
        searchBar.setBackground(barBg);
        searchBar.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) callback.onSearchBarTapped();
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sLp.bottomMargin = Math.round(18 * d);
        root.addView(searchBar, sLp);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);

        rowsContainer = new LinearLayout(context);
        rowsContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rowsContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        refresh();
    }

    public void refresh() {
        rowsContainer.removeAllViews();
        Context ctx = getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        Map<String, List<AppEntry>> groups = repo.getGroupedByCategory();
        List<Map.Entry<String, List<AppEntry>>> entries = new ArrayList<>(groups.entrySet());

        for (int idx = 0; idx < entries.size(); idx += 2) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = Math.round(18 * d);
            row.setLayoutParams(rLp);

            row.addView(buildPod(ctx, entries.get(idx).getKey(), entries.get(idx).getValue(), d));
            View spacer = new View(ctx);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(Math.round(14 * d), 1));
            row.addView(spacer);

            if (idx + 1 < entries.size()) {
                row.addView(buildPod(ctx, entries.get(idx + 1).getKey(), entries.get(idx + 1).getValue(), d));
            } else {
                View empty = new View(ctx);
                empty.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                row.addView(empty);
            }
            rowsContainer.addView(row);
        }
    }

    private View buildPod(Context ctx, String catName, List<AppEntry> catApps, float d) {
        LinearLayout podWrap = new LinearLayout(ctx);
        podWrap.setOrientation(LinearLayout.VERTICAL);
        podWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        podWrap.setLayoutParams(new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        int podSize = Math.round(156 * d);
        LinearLayout pod = new LinearLayout(ctx);
        pod.setOrientation(LinearLayout.VERTICAL);
        pod.setGravity(Gravity.CENTER);
        pod.setPadding(Math.round(12 * d), Math.round(12 * d), Math.round(12 * d), Math.round(12 * d));
        GradientDrawable podBg = new GradientDrawable();
        podBg.setColor(Color.argb(Math.round(52 + prefs.getGlassFrost() * 48), 255, 255, 255));
        podBg.setCornerRadius(30 * d);
        podBg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(132, 255, 252, 245));
        pod.setBackground(podBg);

        int cellSize = Math.round(60 * d);
        for (int r = 0; r < 2; r++) {
            LinearLayout innerRow = new LinearLayout(ctx);
            innerRow.setOrientation(LinearLayout.HORIZONTAL);
            innerRow.setGravity(Gravity.CENTER);
            for (int c = 0; c < 2; c++) {
                int i = r * 2 + c;
                if (i < catApps.size()) {
                    final AppEntry app = catApps.get(i);
                    AppIconThumb thumb = new AppIconThumb(ctx, app, glassEngine, prefs, iconRenderer);
                    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(cellSize, cellSize);
                    tLp.setMargins(Math.round(4 * d), Math.round(4 * d), Math.round(4 * d), Math.round(4 * d));
                    thumb.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callback != null) callback.onAppSelected(app);
                        }
                    });
                    innerRow.addView(thumb, tLp);
                } else {
                    View blank = new View(ctx);
                    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(cellSize, cellSize);
                    tLp.setMargins(Math.round(4 * d), Math.round(4 * d), Math.round(4 * d), Math.round(4 * d));
                    innerRow.addView(blank, tLp);
                }
            }
            pod.addView(innerRow);
        }
        podWrap.addView(pod, new LinearLayout.LayoutParams(podSize, podSize));

        TextView label = new TextView(ctx);
        label.setText(catName);
        label.setTextColor(Color.argb(238, 255, 255, 255));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lLp.topMargin = Math.round(7 * d);
        podWrap.addView(label, lLp);
        return podWrap;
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
            if (getWidth() <= 0 || getHeight() <= 0) return;
            float d = getResources().getDisplayMetrics().density;
            getLocationOnScreen(loc);
            float pad = 2f * d;
            local.set(pad, pad, getWidth() - pad, getHeight() - pad);
            screen.set(loc[0] + local.left, loc[1] + local.top, loc[0] + local.right, loc[1] + local.bottom);
            renderer.drawAppIcon(canvas, app, local, screen, engine, prefs, d, false);
        }
    }
}
