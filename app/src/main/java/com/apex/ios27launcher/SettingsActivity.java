package com.apex.ios27launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.apex.ios27launcher.data.BadgeListenerService;
import com.apex.ios27launcher.data.LayoutStore;
import com.apex.ios27launcher.data.SystemStatusProvider;
import com.apex.ios27launcher.graphics.IconRenderer;
import com.apex.ios27launcher.model.HomeItem;
import com.apex.ios27launcher.model.LauncherPrefs;

/**
 * Full authentic iOS 27 Settings App with inset grouped cards, colored squircle icons,
 * animated iOS toggle switches, live Liquid Glass controls, Wallpaper gallery,
 * Grid/Widget management, Clock & Weather settings, Gestures, System Integration,
 * and About / Diagnostics.
 */
public final class SettingsActivity extends Activity {
    public static final String ACTION_RESET_LAYOUT = "com.apex.ios27launcher.RESET_LAYOUT";
    public static final String ACTION_ADD_WIDGET = "com.apex.ios27launcher.ADD_WIDGET";
    public static final String EXTRA_WIDGET_TYPE = "widget_type";

    private LauncherPrefs prefs;
    private SystemStatusProvider status;
    private LinearLayout contentList;
    private String searchQuery = "";

    private boolean isDark() {
        return prefs.isDarkSettings();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new LauncherPrefs(this);
        status = new SystemStatusProvider(this);
        buildScreen();
    }

    private void buildScreen() {
        float d = getResources().getDisplayMetrics().density;
        boolean dark = isDark();
        int bgColor = dark ? Color.rgb(0, 0, 0) : Color.rgb(242, 242, 247);
        int textPrimary = dark ? Color.WHITE : Color.rgb(18, 18, 22);
        int textSecondary = dark ? Color.argb(165, 235, 235, 245) : Color.argb(165, 60, 60, 67);
        int inputBgColor = dark ? Color.rgb(28, 28, 30) : Color.rgb(227, 227, 232);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bgColor);
        root.setPadding(0, getTopSafeInset(d), 0, getBottomSafeInset(d));

        // Top nav row ("< Home" back button)
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(Math.round(16 * d), Math.round(10 * d), Math.round(16 * d), Math.round(2 * d));

        TextView back = new TextView(this);
        back.setText("\u2039  Home");
        back.setTextColor(Color.rgb(10, 132, 255));
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        back.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        nav.addView(back);
        root.addView(nav);

        // Large iOS Title
        TextView title = new TextView(this);
        title.setText("Settings");
        title.setTextColor(textPrimary);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setPadding(Math.round(20 * d), Math.round(2 * d), Math.round(20 * d), Math.round(10 * d));
        root.addView(title);

        // iOS Search Bar
        LinearLayout searchWrap = new LinearLayout(this);
        searchWrap.setPadding(Math.round(16 * d), 0, Math.round(16 * d), Math.round(12 * d));
        EditText search = new EditText(this);
        search.setHint("Search");
        search.setHintTextColor(textSecondary);
        search.setTextColor(textPrimary);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        search.setSingleLine(true);
        search.setPadding(Math.round(14 * d), Math.round(10 * d), Math.round(14 * d), Math.round(10 * d));
        GradientDrawable sBg = new GradientDrawable();
        sBg.setColor(inputBgColor);
        sBg.setCornerRadius(12 * d);
        search.setBackground(sBg);
        search.setText(searchQuery);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                searchQuery = s == null ? "" : s.toString().trim().toLowerCase();
                populateSections(d);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchWrap.addView(search, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(searchWrap);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        contentList = new LinearLayout(this);
        contentList.setOrientation(LinearLayout.VERTICAL);
        contentList.setPadding(Math.round(16 * d), Math.round(4 * d), Math.round(16 * d), Math.round(32 * d));
        scroll.addView(contentList);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        applySystemBars(dark);
        populateSections(d);
    }

    private void applySystemBars(boolean dark) {
        try {
            Window w = getWindow();
            if (w == null) return;
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 30) {
                w.setDecorFitsSystemWindows(false);
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    int flags = dark ? 0
                            : (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                    c.setSystemBarsAppearance(flags,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void populateSections(float d) {
        contentList.removeAllViews();

        // Top Profile / Hero Card
        if (matches("ios 27 launcher default home liquid glass")) {
            contentList.addView(buildHeroCard(d));
        }

        // 1. APPEARANCE & LIQUID GLASS
        LinearLayout glassCard = newCard(d);
        int gCount = 0;
        if (matches("icon style clear light dark tinted black crystal")) {
            addRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(10, 132, 255), "G", d),
                    "Icon Style", LauncherPrefs.styleLabel(prefs.getIconStyle()), true, d,
                    v -> pickIconStyle());
        }
        if (matches("liquid glass slider frost transparency blur")) {
            addSliderRow(glassCard, gCount++ > 0, "Liquid Glass Slider",
                    Math.round(prefs.getGlassFrost() * 100), "Clear", "Frosted", d,
                    val -> prefs.setGlassFrost(val / 100f));
        }
        if (matches("tint color eyedropper champagne")) {
            addRow(glassCard, gCount++ > 0, iconBadge(prefs.getTintColor(), "T", d),
                    "Tinted Eyedropper Hue", "Tap to pick tint", true, d,
                    v -> pickTintColor());
        }
        if (matches("large icons size")) {
            addToggleRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(94, 92, 230), "L", d),
                    "Large Icons", prefs.isLargeIcons(), d, checked -> prefs.setLargeIcons(checked));
        }
        if (matches("app labels text names")) {
            addToggleRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(142, 142, 147), "A", d),
                    "Show App Labels", prefs.isShowLabels(), d, checked -> prefs.setShowLabels(checked));
        }
        if (matches("badges notifications pill")) {
            addToggleRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(255, 59, 48), "1", d),
                    "Notification Badges", prefs.isShowBadges(), d, checked -> prefs.setShowBadges(checked));
        }
        if (matches("search pill spotlight")) {
            addToggleRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(48, 176, 199), "Q", d),
                    "Show Search Pill", prefs.isShowSearchPill(), d, checked -> prefs.setShowSearchPill(checked));
        }
        if (matches("gyro parallax motion depth specular")) {
            addToggleRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(255, 159, 10), "3D", d),
                    "Gyro Specular Parallax", prefs.isGyroParallax(), d, checked -> prefs.setGyroParallax(checked));
        }
        if (matches("dock style floating minimal compact")) {
            addRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(52, 199, 89), "D", d),
                    "Dock Style", LauncherPrefs.dockStyleLabel(prefs.getDockStyle()), true, d,
                    v -> pickDockStyle());
        }
        if (matches("dark mode light theme settings appearance")) {
            addToggleRow(glassCard, gCount++ > 0, iconBadge(Color.rgb(44, 44, 46), "\u263E", d),
                    "Dark Settings Theme", prefs.isDarkSettings(), d, checked -> {
                        prefs.setDarkSettings(checked);
                        buildScreen();
                    });
        }
        if (gCount > 0) {
            contentList.addView(sectionHeader("LIQUID GLASS & APPEARANCE", d));
            contentList.addView(glassCard);
        }

        // 2. WALLPAPER
        LinearLayout wallCard = newCard(d);
        int wCount = 0;
        if (matches("wallpaper silk bronze black crystal iridescent system")) {
            addRow(wallCard, wCount++ > 0, iconBadge(Color.rgb(176, 142, 108), "W", d),
                    "Wallpaper", LauncherPrefs.wallpaperLabel(prefs.getWallpaperId()), true, d,
                    v -> pickWallpaper());
        }
        if (wCount > 0) {
            contentList.addView(sectionHeader("WALLPAPER", d));
            contentList.addView(wallCard);
        }

        // 3. HOME SCREEN & WIDGETS
        LinearLayout homeCard = newCard(d);
        int hCount = 0;
        if (matches("grid layout columns rows 4x6 4x5 5x6")) {
            addRow(homeCard, hCount++ > 0, iconBadge(Color.rgb(10, 132, 255), "#", d),
                    "Home Screen Grid", LauncherPrefs.gridLabel(prefs.getGridPreset()), true, d,
                    v -> pickGridPreset());
        }
        if (matches("add widget clock weather search battery media")) {
            addRow(homeCard, hCount++ > 0, iconBadge(Color.rgb(52, 199, 89), "+", d),
                    "Add Glass Widget", "Clock, Weather, Battery\u2026", true, d,
                    v -> pickWidgetToAdd());
        }
        if (matches("reset layout default reference")) {
            addRow(homeCard, hCount++ > 0, iconBadge(Color.rgb(255, 69, 58), "\u21BA", d),
                    "Reset to iOS 27 Layout", "", false, d, v -> confirmResetLayout());
        }
        if (hCount > 0) {
            contentList.addView(sectionHeader("HOME SCREEN & LAYOUT", d));
            contentList.addView(homeCard);
        }

        // 4. CLOCK & WEATHER
        LinearLayout cwCard = newCard(d);
        int cwCount = 0;
        if (matches("weather city location")) {
            addRow(cwCard, cwCount++ > 0, iconBadge(Color.rgb(90, 200, 250), "\u2601", d),
                    "Weather City", prefs.getWeatherCity(), true, d, v -> promptCity());
        }
        if (matches("temperature unit celsius fahrenheit")) {
            addToggleRow(cwCard, cwCount++ > 0, iconBadge(Color.rgb(255, 149, 0), "\u00B0F", d),
                    "Use Fahrenheit (\u00B0F)", prefs.isUseFahrenheit(), d, checked -> prefs.setUseFahrenheit(checked));
        }
        if (matches("clock 24 hour time format")) {
            addToggleRow(cwCard, cwCount++ > 0, iconBadge(Color.rgb(255, 159, 10), "24", d),
                    "24-Hour Clock", prefs.isClock24Hour(), d, checked -> prefs.setClock24Hour(checked));
        }
        if (matches("clock seconds tick")) {
            addToggleRow(cwCard, cwCount++ > 0, iconBadge(Color.rgb(175, 82, 222), "s", d),
                    "Clock Seconds Marker", prefs.isClockSecondsTick(), d, checked -> prefs.setClockSecondsTick(checked));
        }
        if (cwCount > 0) {
            contentList.addView(sectionHeader("CLOCK & WEATHER", d));
            contentList.addView(cwCard);
        }

        // 5. GESTURES & HAPTICS
        LinearLayout gestCard = newCard(d);
        int geCount = 0;
        if (matches("swipe down center spotlight notifications")) {
            addRow(gestCard, geCount++ > 0, iconBadge(Color.rgb(88, 86, 214), "\u2193", d),
                    "Swipe Down (Center)", LauncherPrefs.gestureLabel(prefs.getSwipeDownCenterAction()), true, d,
                    v -> pickGesture("Swipe Down (Center)", prefs.getSwipeDownCenterAction(),
                            a -> prefs.setSwipeDownCenterAction(a)));
        }
        if (matches("swipe down right corner control center")) {
            addRow(gestCard, geCount++ > 0, iconBadge(Color.rgb(10, 132, 255), "\u2199", d),
                    "Swipe Down (Top-Right)", LauncherPrefs.gestureLabel(prefs.getSwipeDownRightAction()), true, d,
                    v -> pickGesture("Swipe Down (Top-Right)", prefs.getSwipeDownRightAction(),
                            a -> prefs.setSwipeDownRightAction(a)));
        }
        if (matches("double tap empty space")) {
            addRow(gestCard, geCount++ > 0, iconBadge(Color.rgb(48, 176, 199), "2x", d),
                    "Double-Tap Home", LauncherPrefs.gestureLabel(prefs.getDoubleTapAction()), true, d,
                    v -> pickGesture("Double-Tap Home", prefs.getDoubleTapAction(),
                            a -> prefs.setDoubleTapAction(a)));
        }
        if (matches("haptics vibration feedback")) {
            addToggleRow(gestCard, geCount++ > 0, iconBadge(Color.rgb(255, 55, 95), "~", d),
                    "Haptic Feedback", prefs.isHapticsEnabled(), d, checked -> prefs.setHapticsEnabled(checked));
        }
        if (geCount > 0) {
            contentList.addView(sectionHeader("GESTURES & HAPTICS", d));
            contentList.addView(gestCard);
        }

        // 6. SYSTEM INTEGRATION
        LinearLayout sysCard = newCard(d);
        int sCount = 0;
        if (matches("default home launcher")) {
            addRow(sysCard, sCount++ > 0, iconBadge(Color.rgb(52, 199, 89), "H", d),
                    "Default Home App", "Choose iOS 27", true, d, v -> status.openDefaultHomeSettings());
        }
        if (matches("notification access badge permission")) {
            String st = BadgeListenerService.isPermissionGranted(this) ? "Active" : "Tap to enable";
            addRow(sysCard, sCount++ > 0, iconBadge(Color.rgb(255, 59, 48), "!", d),
                    "Notification Badges Access", st, true, d, v -> status.openNotificationAccessSettings());
        }
        if (matches("wifi internet network")) {
            addRow(sysCard, sCount++ > 0, iconBadge(Color.rgb(10, 132, 255), "Wi", d),
                    "Wi-Fi", "", true, d, v -> status.openWifiSettings());
        }
        if (matches("bluetooth")) {
            addRow(sysCard, sCount++ > 0, iconBadge(Color.rgb(0, 122, 255), "B", d),
                    "Bluetooth", "", true, d, v -> status.openBluetoothSettings());
        }
        if (matches("display brightness")) {
            addRow(sysCard, sCount++ > 0, iconBadge(Color.rgb(10, 132, 255), "\u2600", d),
                    "Display & Brightness", "", true, d, v -> status.openDisplaySettings());
        }
        if (matches("sound volume ringtone")) {
            addRow(sysCard, sCount++ > 0, iconBadge(Color.rgb(255, 45, 85), "\u266A", d),
                    "Sound & Haptics", "", true, d, v -> status.openSoundSettings());
        }
        if (matches("android system settings")) {
            addRow(sysCard, sCount++ > 0, iconBadge(Color.rgb(142, 142, 147), "\u2699", d),
                    "Android System Settings", "", true, d, v -> {
                        try {
                            Intent i = new Intent(Settings.ACTION_SETTINGS);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Throwable ignored) {}
                    });
        }
        if (sCount > 0) {
            contentList.addView(sectionHeader("SYSTEM", d));
            contentList.addView(sysCard);
        }

        // 7. ABOUT & DIAGNOSTICS
        LinearLayout aboutCard = newCard(d);
        int aCount = 0;
        if (matches("about version model android")) {
            addRow(aboutCard, aCount++ > 0, iconBadge(Color.rgb(142, 142, 147), "i", d),
                    "iOS 27 Launcher", "v1.1.0", false, d, null);
            addRow(aboutCard, aCount++ > 0, iconBadge(Color.rgb(99, 99, 102), "OS", d),
                    "Device", Build.MODEL + " (Android " + Build.VERSION.RELEASE + ")", false, d, null);
        }
        if (matches("clear cache reload icons")) {
            addRow(aboutCard, aCount++ > 0, iconBadge(Color.rgb(255, 159, 10), "C", d),
                    "Clear Icon Cache", "", false, d, v -> {
                        IconRenderer.clearCaches();
                        Toast.makeText(this, "Cleared icon cache", Toast.LENGTH_SHORT).show();
                    });
        }
        if (matches("crash log diagnostics debug")) {
            boolean hasLog = !prefs.getLastCrashLog().isEmpty();
            addRow(aboutCard, aCount++ > 0, iconBadge(Color.rgb(255, 69, 58), "D", d),
                    "Diagnostics & Crash Log", hasLog ? "Log available" : "Clean", true, d, v -> {
                        Intent i = new Intent(this, CrashActivity.class);
                        startActivity(i);
                    });
        }
        if (aCount > 0) {
            contentList.addView(sectionHeader("ABOUT & DIAGNOSTICS", d));
            contentList.addView(aboutCard);
        }
    }

    private View buildHeroCard(float d) {
        LinearLayout card = newCard(d);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Math.round(16 * d), Math.round(16 * d), Math.round(16 * d), Math.round(16 * d));

        TextView avatar = new TextView(this);
        avatar.setText("27");
        avatar.setTextColor(Color.WHITE);
        avatar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        avatar.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable avBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(176, 146, 114), Color.rgb(66, 56, 48)}
        );
        avBg.setShape(GradientDrawable.OVAL);
        avatar.setBackground(avBg);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(Math.round(52 * d), Math.round(52 * d));
        avLp.rightMargin = Math.round(14 * d);
        card.addView(avatar, avLp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText("iOS 27 Liquid Glass");
        name.setTextColor(isDark() ? Color.WHITE : Color.rgb(18, 18, 22));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        texts.addView(name);

        TextView sub = new TextView(this);
        sub.setText("Launcher Settings, Appearance & System Controls");
        sub.setTextColor(isDark() ? Color.argb(170, 235, 235, 245) : Color.argb(170, 60, 60, 67));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        texts.addView(sub);
        card.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        card.setOnClickListener(v -> status.openDefaultHomeSettings());
        return card;
    }

    private LinearLayout newCard(float d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(isDark() ? Color.rgb(28, 28, 30) : Color.WHITE);
        bg.setCornerRadius(16 * d);
        if (isDark()) {
            bg.setStroke(1, Color.argb(28, 255, 255, 255));
        }
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Math.round(14 * d);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView sectionHeader(String text, float d) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(isDark() ? Color.argb(145, 235, 235, 245) : Color.argb(165, 60, 60, 67));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(Math.round(14 * d), Math.round(6 * d), Math.round(14 * d), Math.round(6 * d));
        return tv;
    }

    private View iconBadge(int color, String glyph, float d) {
        TextView tv = new TextView(this);
        tv.setText(glyph);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, glyph.length() > 1 ? 11 : 14);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(7.5f * d);
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(29 * d), Math.round(29 * d));
        lp.rightMargin = Math.round(13 * d);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void addDivider(LinearLayout card, float d) {
        View div = new View(this);
        div.setBackgroundColor(isDark() ? Color.argb(35, 255, 255, 255) : Color.argb(28, 0, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = Math.round(56 * d);
        card.addView(div, lp);
    }

    private void addRow(LinearLayout card, boolean withDivider, View badge, String title, String value,
                        boolean chevron, float d, View.OnClickListener onClick) {
        if (withDivider) addDivider(card, d);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(14 * d), Math.round(12 * d), Math.round(14 * d), Math.round(12 * d));
        if (badge != null) row.addView(badge);

        TextView tTv = new TextView(this);
        tTv.setText(title);
        tTv.setTextColor(isDark() ? Color.WHITE : Color.rgb(18, 18, 22));
        tTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        row.addView(tTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (value != null && !value.isEmpty()) {
            TextView vTv = new TextView(this);
            vTv.setText(value);
            vTv.setTextColor(isDark() ? Color.argb(150, 235, 235, 245) : Color.argb(150, 60, 60, 67));
            vTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            row.addView(vTv);
        }
        if (chevron) {
            TextView ch = new TextView(this);
            ch.setText("  \u203A");
            ch.setTextColor(isDark() ? Color.argb(110, 235, 235, 245) : Color.argb(110, 60, 60, 67));
            ch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            row.addView(ch);
        }
        if (onClick != null) row.setOnClickListener(onClick);
        card.addView(row);
    }

    private interface BoolCallback {
        void onToggle(boolean value);
    }

    private interface IntCallback {
        void onPick(int value);
    }

    private void addToggleRow(LinearLayout card, boolean withDivider, View badge, String title,
                              final boolean initial, float d, final BoolCallback cb) {
        if (withDivider) addDivider(card, d);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(14 * d), Math.round(10 * d), Math.round(14 * d), Math.round(10 * d));
        if (badge != null) row.addView(badge);

        TextView tTv = new TextView(this);
        tTv.setText(title);
        tTv.setTextColor(isDark() ? Color.WHITE : Color.rgb(18, 18, 22));
        tTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        row.addView(tTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final boolean[] state = {initial};
        final FrameLayout toggle = buildIosSwitch(state[0], d);
        View.OnClickListener click = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                state[0] = !state[0];
                updateIosSwitch(toggle, state[0], d);
                if (cb != null) cb.onToggle(state[0]);
            }
        };
        toggle.setOnClickListener(click);
        row.setOnClickListener(click);
        row.addView(toggle);
        card.addView(row);
    }

    private FrameLayout buildIosSwitch(boolean on, float d) {
        FrameLayout track = new FrameLayout(this);
        track.setLayoutParams(new LinearLayout.LayoutParams(Math.round(50 * d), Math.round(30 * d)));
        View thumb = new View(this);
        thumb.setTag("thumb");
        GradientDrawable thBg = new GradientDrawable();
        thBg.setShape(GradientDrawable.OVAL);
        thBg.setColor(Color.WHITE);
        thumb.setBackground(thBg);
        FrameLayout.LayoutParams thLp = new FrameLayout.LayoutParams(Math.round(26 * d), Math.round(26 * d), Gravity.CENTER_VERTICAL);
        thLp.leftMargin = Math.round(2 * d);
        track.addView(thumb, thLp);
        updateIosSwitch(track, on, d);
        return track;
    }

    private void updateIosSwitch(FrameLayout track, boolean on, float d) {
        GradientDrawable trBg = new GradientDrawable();
        trBg.setCornerRadius(15 * d);
        trBg.setColor(on ? Color.rgb(52, 199, 89) : (isDark() ? Color.rgb(58, 58, 60) : Color.rgb(220, 220, 224)));
        track.setBackground(trBg);
        View thumb = track.findViewWithTag("thumb");
        if (thumb != null) {
            thumb.animate().translationX(on ? 20f * d : 0f).setDuration(140).start();
        }
    }

    private void addSliderRow(LinearLayout card, boolean withDivider, String title, int initial,
                              String leftLabel, String rightLabel, float d, final IntCallback cb) {
        if (withDivider) addDivider(card, d);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(Math.round(16 * d), Math.round(12 * d), Math.round(16 * d), Math.round(12 * d));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(isDark() ? Color.WHITE : Color.rgb(18, 18, 22));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        top.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        final TextView pct = new TextView(this);
        pct.setText(initial + "%");
        pct.setTextColor(isDark() ? Color.argb(165, 235, 235, 245) : Color.argb(165, 60, 60, 67));
        pct.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        top.addView(pct);
        wrap.addView(top);

        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        sb.setProgress(initial);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                pct.setText(progress + "%");
                if (fromUser && cb != null) cb.onPick(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        wrap.addView(sb);

        LinearLayout hints = new LinearLayout(this);
        TextView l = new TextView(this);
        l.setText(leftLabel);
        l.setTextColor(isDark() ? Color.argb(130, 235, 235, 245) : Color.argb(130, 60, 60, 67));
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        hints.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView r = new TextView(this);
        r.setText(rightLabel);
        r.setTextColor(isDark() ? Color.argb(130, 235, 235, 245) : Color.argb(130, 60, 60, 67));
        r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        hints.addView(r);
        wrap.addView(hints);

        card.addView(wrap);
    }

    private void pickIconStyle() {
        final String[] names = {"Clear Glass", "Light", "Dark", "Tinted", "Black Crystal"};
        final int[] vals = {
                LauncherPrefs.STYLE_CLEAR, LauncherPrefs.STYLE_LIGHT, LauncherPrefs.STYLE_DARK,
                LauncherPrefs.STYLE_TINTED, LauncherPrefs.STYLE_BLACK_CRYSTAL
        };
        showChoiceDialog("Icon Style", names, findIndex(vals, prefs.getIconStyle()), idx -> {
            prefs.setIconStyle(vals[idx]);
            populateSections(getResources().getDisplayMetrics().density);
        });
    }

    private void pickTintColor() {
        final String[] names = {"Champagne Bronze", "Ice Azure", "Pearl Lavender", "Mist Sage", "Brushed Silver", "Rose Titanium"};
        final int[] cols = {
                Color.rgb(218, 192, 158),
                Color.rgb(138, 182, 230),
                Color.rgb(192, 174, 232),
                Color.rgb(154, 206, 184),
                Color.rgb(212, 218, 226),
                Color.rgb(226, 176, 172)
        };
        showChoiceDialog("Tinted Eyedropper Hue", names, findIndex(cols, prefs.getTintColor()), idx -> {
            prefs.setTintColor(cols[idx]);
            prefs.setIconStyle(LauncherPrefs.STYLE_TINTED);
            populateSections(getResources().getDisplayMetrics().density);
        });
    }

    private void pickWallpaper() {
        final String[] names = {"Silk Bronze (iOS 27 Default)", "Black Crystal", "Iridescent Glass", "Android System Wallpaper"};
        final int[] vals = {
                LauncherPrefs.WALL_SILK_BRONZE, LauncherPrefs.WALL_BLACK_CRYSTAL,
                LauncherPrefs.WALL_IRIDESCENT_GLASS, LauncherPrefs.WALL_SYSTEM
        };
        showChoiceDialog("Wallpaper", names, findIndex(vals, prefs.getWallpaperId()), idx -> {
            prefs.setWallpaperId(vals[idx]);
            populateSections(getResources().getDisplayMetrics().density);
        });
    }

    private void pickDockStyle() {
        final String[] names = {"Floating Glass", "Minimal Clear", "Compact"};
        final int[] vals = {
                LauncherPrefs.DOCK_FLOATING_GLASS, LauncherPrefs.DOCK_MINIMAL_CLEAR, LauncherPrefs.DOCK_COMPACT
        };
        showChoiceDialog("Dock Style", names, findIndex(vals, prefs.getDockStyle()), idx -> {
            prefs.setDockStyle(vals[idx]);
            populateSections(getResources().getDisplayMetrics().density);
        });
    }

    private void pickGridPreset() {
        final String[] names = {"4 × 6 iOS 27 (Reference)", "4 × 5 Classic", "5 × 6 Dense"};
        final int[] vals = {LauncherPrefs.GRID_4X6, LauncherPrefs.GRID_4X5, LauncherPrefs.GRID_5X6};
        showChoiceDialog("Home Screen Grid", names, findIndex(vals, prefs.getGridPreset()), idx -> {
            prefs.setGridPreset(vals[idx]);
            populateSections(getResources().getDisplayMetrics().density);
        });
    }

    private void pickGesture(String title, int current, final IntCallback cb) {
        final String[] names = {"Spotlight Search", "Control Center", "Customize Sheet", "System Shade", "None"};
        final int[] vals = {
                LauncherPrefs.GESTURE_SPOTLIGHT, LauncherPrefs.GESTURE_CONTROL_CENTER,
                LauncherPrefs.GESTURE_CUSTOMIZE, LauncherPrefs.GESTURE_NOTIFICATIONS,
                LauncherPrefs.GESTURE_NONE
        };
        showChoiceDialog(title, names, findIndex(vals, current), idx -> {
            if (cb != null) cb.onPick(vals[idx]);
            populateSections(getResources().getDisplayMetrics().density);
        });
    }

    private void pickWidgetToAdd() {
        final String[] names = {"Tick Digital Clock (2×2)", "Live Weather (2×2)", "Search / URL Card (2×2)", "Battery Ring (2×2)", "Now Playing (2×2)"};
        final int[] vals = {
                HomeItem.TYPE_WIDGET_CLOCK, HomeItem.TYPE_WIDGET_WEATHER,
                HomeItem.TYPE_WIDGET_SEARCH, HomeItem.TYPE_WIDGET_BATTERY, HomeItem.TYPE_WIDGET_MEDIA
        };
        new AlertDialog.Builder(this)
                .setTitle("Add Glass Widget")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Intent i = new Intent(ACTION_ADD_WIDGET);
                        i.setPackage(getPackageName());
                        i.putExtra(EXTRA_WIDGET_TYPE, vals[which]);
                        sendBroadcast(i);
                        Toast.makeText(SettingsActivity.this, "Added " + names[which], Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void confirmResetLayout() {
        new AlertDialog.Builder(this)
                .setTitle("Reset Home Screen?")
                .setMessage("Restore the default iOS 27 reference layout (Clock, Weather, Search, and Dock)?")
                .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Intent i = new Intent(ACTION_RESET_LAYOUT);
                        i.setPackage(getPackageName());
                        sendBroadcast(i);
                        Toast.makeText(SettingsActivity.this, "Layout reset", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptCity() {
        final EditText input = new EditText(this);
        input.setText(prefs.getWeatherCity());
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Weather City")
                .setView(input)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String c = input.getText().toString().trim();
                        if (!c.isEmpty()) {
                            prefs.setWeatherCity(c);
                            populateSections(getResources().getDisplayMetrics().density);
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showChoiceDialog(String title, String[] names, int checkedIdx, final IntCallback cb) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(names, checkedIdx, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (cb != null) cb.onPick(which);
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean matches(String keywords) {
        return searchQuery.isEmpty() || keywords.contains(searchQuery);
    }

    private static int findIndex(int[] arr, int val) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == val) return i;
        return 0;
    }

    private int getTopSafeInset(float d) {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) + Math.round(6 * d) : Math.round(34 * d);
    }

    private int getBottomSafeInset(float d) {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) + Math.round(6 * d) : Math.round(24 * d);
    }
}
