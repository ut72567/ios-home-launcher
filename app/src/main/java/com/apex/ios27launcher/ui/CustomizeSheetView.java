package com.apex.ios27launcher.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.apex.ios27launcher.data.BadgeListenerService;
import com.apex.ios27launcher.data.SystemStatusProvider;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.model.HomeItem;
import com.apex.ios27launcher.model.LauncherPrefs;

import java.util.List;

/**
 * Authentic iOS 27 Home Screen Edit & Customize Bottom Sheet:
 *   - System-wide Liquid Glass Slider (Crystal Clear <-> Frosted!)
 *   - Universal Icon Style modes: Clear | Light | Dark | Tinted | Black Crystal
 *   - Wallpaper-sampled Tinted Eyedropper swatches
 *   - Large / Label-less toggle
 *   - Built-in iOS 27 Wallpaper switcher
 *   - Undo / Redo layout history + Add Widgets + City + Badge Access + Set Default Home
 */
public final class CustomizeSheetView extends FrameLayout {
    public interface Callback {
        void onPrefsChanged(boolean reloadWallpaper);
        void onAddWidget(int widgetType);
        void onUndo();
        void onRedo();
        void onResetLayout();
        void onCityChanged(String city);
        void onOpenSettings();
        void onDismissRequested();
    }

    private final LauncherPrefs prefs;
    private final GlassEngine glassEngine;
    private final SystemStatusProvider status;
    private final Callback callback;
    private final LinearLayout styleRow;
    private final LinearLayout tintRow;
    private final LinearLayout wallRow;

    public CustomizeSheetView(
            Context context,
            LauncherPrefs prefs,
            GlassEngine glassEngine,
            SystemStatusProvider status,
            Callback callback
    ) {
        super(context);
        this.prefs = prefs;
        this.glassEngine = glassEngine;
        this.status = status;
        this.callback = callback;

        float d = context.getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.argb(65, 0, 0, 0));
        setClickable(true);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) callback.onDismissRequested();
            }
        });

        LinearLayout sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true);
        sheet.setPadding(Math.round(20 * d), Math.round(14 * d), Math.round(20 * d), Math.round(26 * d));
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(Color.argb(218, 22, 20, 22));
        sheetBg.setCornerRadii(new float[]{32 * d, 32 * d, 32 * d, 32 * d, 0, 0, 0, 0});
        sheetBg.setStroke(Math.max(1, Math.round(1.2f * d)), Color.argb(128, 255, 252, 244));
        sheet.setBackground(sheetBg);

        // Grab handle
        View handle = new View(context);
        GradientDrawable hBg = new GradientDrawable();
        hBg.setColor(Color.argb(115, 255, 255, 255));
        hBg.setCornerRadius(3 * d);
        handle.setBackground(hBg);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(Math.round(42 * d), Math.round(5 * d));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.bottomMargin = Math.round(12 * d);
        sheet.addView(handle, hLp);

        // Header + Done button
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText("Customize iOS 27");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        header.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView done = pillButton(context, "Done", true, d, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) callback.onDismissRequested();
            }
        });
        header.addView(done);
        sheet.addView(header);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);

        // 1. Signature iOS 27 Liquid Glass Slider
        body.addView(sectionLabel(context, "LIQUID GLASS SLIDER  (CLEAR \u2194 FROSTED)", d));
        SeekBar frostSlider = new SeekBar(context);
        frostSlider.setMax(100);
        frostSlider.setProgress(Math.round(prefs.getGlassFrost() * 100));
        frostSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    float f = progress / 100f;
                    prefs.setGlassFrost(f);
                    glassEngine.updateFrost(f);
                    if (callback != null) callback.onPrefsChanged(false);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        body.addView(frostSlider);

        // 2. Icon Style selector
        body.addView(sectionLabel(context, "ICON STYLE", d));
        HorizontalScrollView styleScroll = new HorizontalScrollView(context);
        styleScroll.setHorizontalScrollBarEnabled(false);
        styleRow = new LinearLayout(context);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        styleScroll.addView(styleRow);
        body.addView(styleScroll);

        // 3. Tinted Eyedropper swatches (auto-sampled from wallpaper!)
        body.addView(sectionLabel(context, "TINTED EYEDROPPER (FROM WALLPAPER)", d));
        tintRow = new LinearLayout(context);
        tintRow.setOrientation(LinearLayout.HORIZONTAL);
        body.addView(tintRow);

        // 4. Layout options row (Labels, Large icons, Undo, Redo)
        body.addView(sectionLabel(context, "LAYOUT & HISTORY", d));
        HorizontalScrollView optScroll = new HorizontalScrollView(context);
        optScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout optRow = new LinearLayout(context);
        optRow.setOrientation(LinearLayout.HORIZONTAL);
        optRow.addView(marginRight(pillButton(context, prefs.isShowLabels() ? "Labels: On" : "Labels: Off", !prefs.isShowLabels(), d, new OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !prefs.isShowLabels();
                prefs.setShowLabels(next);
                ((TextView) v).setText(next ? "Labels: On" : "Labels: Off");
                stylePill((TextView) v, !next, d);
                if (callback != null) callback.onPrefsChanged(false);
            }
        }), 8, d));
        optRow.addView(marginRight(pillButton(context, "Undo", false, d, new OnClickListener() {
            @Override public void onClick(View v) { if (callback != null) callback.onUndo(); }
        }), 8, d));
        optRow.addView(marginRight(pillButton(context, "Redo", false, d, new OnClickListener() {
            @Override public void onClick(View v) { if (callback != null) callback.onRedo(); }
        }), 8, d));
        optRow.addView(pillButton(context, "Reset Grid", false, d, new OnClickListener() {
            @Override public void onClick(View v) { if (callback != null) callback.onResetLayout(); }
        }));
        optScroll.addView(optRow);
        body.addView(optScroll);

        // 5. Wallpaper switcher
        body.addView(sectionLabel(context, "WALLPAPER", d));
        HorizontalScrollView wallScroll = new HorizontalScrollView(context);
        wallScroll.setHorizontalScrollBarEnabled(false);
        wallRow = new LinearLayout(context);
        wallRow.setOrientation(LinearLayout.HORIZONTAL);
        wallScroll.addView(wallRow);
        body.addView(wallScroll);

        // 6. Add Widgets row
        body.addView(sectionLabel(context, "ADD GLASS WIDGETS", d));
        HorizontalScrollView wScroll = new HorizontalScrollView(context);
        wScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout wRow = new LinearLayout(context);
        wRow.setOrientation(LinearLayout.HORIZONTAL);
        wRow.addView(marginRight(pillButton(context, "+ Clock", false, d, v -> addW(HomeItem.TYPE_WIDGET_CLOCK)), 8, d));
        wRow.addView(marginRight(pillButton(context, "+ Weather", false, d, v -> addW(HomeItem.TYPE_WIDGET_WEATHER)), 8, d));
        wRow.addView(marginRight(pillButton(context, "+ Search", false, d, v -> addW(HomeItem.TYPE_WIDGET_SEARCH)), 8, d));
        wRow.addView(marginRight(pillButton(context, "+ Battery", false, d, v -> addW(HomeItem.TYPE_WIDGET_BATTERY)), 8, d));
        wRow.addView(pillButton(context, "+ Media", false, d, v -> addW(HomeItem.TYPE_WIDGET_MEDIA)));
        wScroll.addView(wRow);
        body.addView(wScroll);

        // 7. System Integration actions
        body.addView(sectionLabel(context, "LAUNCHER SETTINGS", d));
        HorizontalScrollView sysScroll = new HorizontalScrollView(context);
        sysScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout sysRow = new LinearLayout(context);
        sysRow.setOrientation(LinearLayout.HORIZONTAL);
        sysRow.addView(marginRight(pillButton(context, "All Settings \u203A", true, d, v -> {
            if (callback != null) {
                callback.onDismissRequested();
                callback.onOpenSettings();
            }
        }), 8, d));
        sysRow.addView(marginRight(pillButton(context, "Set Default Home", false, d, v -> status.openDefaultHomeSettings()), 8, d));
        String badgeState = BadgeListenerService.isPermissionGranted(context) ? "Badges: Active" : "Enable Badges";
        sysRow.addView(marginRight(pillButton(context, badgeState, false, d, v -> status.openNotificationAccessSettings()), 8, d));
        sysRow.addView(pillButton(context, "Weather City", false, d, v -> promptWeatherCity()));
        sysScroll.addView(sysRow);
        body.addView(sysScroll);

        scroll.addView(body);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.round(390 * d));
        scLp.topMargin = Math.round(6 * d);
        sheet.addView(scroll, scLp);

        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addView(sheet, lp);

        rebuildStyleButtons(d);
        rebuildTintSwatches(d);
        rebuildWallpaperButtons(d);
    }

    private void addW(int type) {
        if (callback != null) callback.onAddWidget(type);
    }

    private void rebuildStyleButtons(float d) {
        styleRow.removeAllViews();
        String[] labels = {"Clear", "Light", "Dark", "Tinted", "Black Crystal"};
        int[] values = {
                LauncherPrefs.STYLE_CLEAR,
                LauncherPrefs.STYLE_LIGHT,
                LauncherPrefs.STYLE_DARK,
                LauncherPrefs.STYLE_TINTED,
                LauncherPrefs.STYLE_BLACK_CRYSTAL
        };
        int cur = prefs.getIconStyle();
        for (int i = 0; i < labels.length; i++) {
            final int val = values[i];
            TextView b = pillButton(getContext(), labels[i], cur == val, d, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setIconStyle(val);
                    rebuildStyleButtons(d);
                    if (callback != null) callback.onPrefsChanged(false);
                }
            });
            styleRow.addView(marginRight(b, 8, d));
        }
    }

    private void rebuildTintSwatches(float d) {
        tintRow.removeAllViews();
        List<Integer> swatches = glassEngine.getExtractedSwatches();
        int cur = prefs.getTintColor();
        for (final int color : swatches) {
            View dot = new View(getContext());
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(color);
            bg.setStroke(Math.round((color == cur ? 3f : 1.2f) * d), Color.argb(color == cur ? 255 : 110, 255, 255, 255));
            dot.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(32 * d), Math.round(32 * d));
            lp.rightMargin = Math.round(12 * d);
            dot.setLayoutParams(lp);
            dot.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setTintColor(color);
                    prefs.setIconStyle(LauncherPrefs.STYLE_TINTED);
                    rebuildStyleButtons(d);
                    rebuildTintSwatches(d);
                    if (callback != null) callback.onPrefsChanged(false);
                }
            });
            tintRow.addView(dot);
        }
    }

    private void rebuildWallpaperButtons(float d) {
        wallRow.removeAllViews();
        String[] labels = {"Silk Bronze", "Black Crystal", "Iridescent", "System"};
        int[] values = {
                LauncherPrefs.WALL_SILK_BRONZE,
                LauncherPrefs.WALL_BLACK_CRYSTAL,
                LauncherPrefs.WALL_IRIDESCENT_GLASS,
                LauncherPrefs.WALL_SYSTEM
        };
        int cur = prefs.getWallpaperId();
        for (int i = 0; i < labels.length; i++) {
            final int val = values[i];
            TextView b = pillButton(getContext(), labels[i], cur == val, d, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setWallpaperId(val);
                    rebuildWallpaperButtons(d);
                    if (callback != null) callback.onPrefsChanged(true);
                    rebuildTintSwatches(d);
                }
            });
            wallRow.addView(marginRight(b, 8, d));
        }
    }

    private void promptWeatherCity() {
        final EditText input = new EditText(getContext());
        input.setText(prefs.getWeatherCity());
        input.setSingleLine(true);
        new AlertDialog.Builder(getContext())
                .setTitle("Weather City")
                .setView(input)
                .setPositiveButton("Update", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String city = input.getText().toString().trim();
                        if (!city.isEmpty()) {
                            prefs.setWeatherCity(city);
                            if (callback != null) callback.onCityChanged(city);
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private TextView sectionLabel(Context ctx, String text, float d) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(Color.argb(165, 255, 255, 255));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(14 * d);
        lp.bottomMargin = Math.round(7 * d);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView pillButton(Context ctx, String text, boolean active, float d, OnClickListener click) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setPadding(Math.round(15 * d), Math.round(9 * d), Math.round(15 * d), Math.round(9 * d));
        stylePill(tv, active, d);
        tv.setOnClickListener(click);
        return tv;
    }

    private void stylePill(TextView tv, boolean active, float d) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(active ? Color.argb(232, 250, 248, 244) : Color.argb(48, 255, 255, 255));
        bg.setCornerRadius(18 * d);
        bg.setStroke(1, Color.argb(active ? 255 : 108, 255, 255, 255));
        tv.setBackground(bg);
        tv.setTextColor(active ? Color.rgb(22, 22, 24) : Color.WHITE);
    }

    private View marginRight(View v, int dp, float d) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Math.round(dp * d);
        v.setLayoutParams(lp);
        return v;
    }
}
