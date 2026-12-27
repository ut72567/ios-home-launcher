package com.apex.ios27launcher.model;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

/**
 * Persistent user customization preferences for iOS 27 Launcher & iOS 27 Settings.
 */
public final class LauncherPrefs {
    public static final String PREFS_NAME = "ios27_launcher_prefs";

    // iOS 27 Icon Style Modes
    public static final int STYLE_CLEAR = 0;          // Translucent Liquid Glass + monochrome glyph (reference default)
    public static final int STYLE_LIGHT = 1;          // Crisp light iOS squircle
    public static final int STYLE_DARK = 2;           // Deep dark iOS squircle
    public static final int STYLE_TINTED = 3;         // Single-color tinted Liquid Glass (eyedropper hue)
    public static final int STYLE_BLACK_CRYSTAL = 4;  // Smoked obsidian crystal with silver rim

    // Built-in iOS 27 wallpapers
    public static final int WALL_SILK_BRONZE = 0;
    public static final int WALL_BLACK_CRYSTAL = 1;
    public static final int WALL_IRIDESCENT_GLASS = 2;
    public static final int WALL_SYSTEM = 3;

    // Dock styles
    public static final int DOCK_FLOATING_GLASS = 0;
    public static final int DOCK_MINIMAL_CLEAR = 1;
    public static final int DOCK_COMPACT = 2;

    // Grid presets
    public static final int GRID_4X6 = 0;
    public static final int GRID_4X5 = 1;
    public static final int GRID_5X6 = 2;

    // Gesture actions
    public static final int GESTURE_NONE = 0;
    public static final int GESTURE_SPOTLIGHT = 1;
    public static final int GESTURE_CONTROL_CENTER = 2;
    public static final int GESTURE_CUSTOMIZE = 3;
    public static final int GESTURE_NOTIFICATIONS = 4;

    private static final String KEY_ICON_STYLE = "icon_style";
    private static final String KEY_GLASS_FROST = "glass_frost";
    private static final String KEY_GLASS_REFRACTION = "glass_refraction";
    private static final String KEY_TINT_COLOR = "tint_color";
    private static final String KEY_SHOW_LABELS = "show_labels";
    private static final String KEY_LARGE_ICONS = "large_icons";
    private static final String KEY_SHOW_BADGES = "show_badges";
    private static final String KEY_GYRO_PARALLAX = "gyro_parallax";
    private static final String KEY_WALLPAPER_ID = "wallpaper_id";
    private static final String KEY_WEATHER_CITY = "weather_city";
    private static final String KEY_WEATHER_LAT = "weather_lat";
    private static final String KEY_WEATHER_LON = "weather_lon";
    private static final String KEY_USE_FAHRENHEIT = "use_fahrenheit";
    private static final String KEY_CLOCK_24H = "clock_24h";
    private static final String KEY_CLOCK_SECONDS_TICK = "clock_seconds_tick";
    private static final String KEY_SHOW_SEARCH_PILL = "show_search_pill";
    private static final String KEY_DOCK_STYLE = "dock_style";
    private static final String KEY_GRID_PRESET = "grid_preset";
    private static final String KEY_HAPTICS = "haptics_enabled";
    private static final String KEY_SWIPE_DOWN_CENTER = "swipe_down_center";
    private static final String KEY_SWIPE_DOWN_RIGHT = "swipe_down_right";
    private static final String KEY_DOUBLE_TAP = "double_tap_action";
    private static final String KEY_DARK_SETTINGS = "dark_settings";
    private static final String KEY_LAST_CRASH_LOG = "last_crash_log";

    private final SharedPreferences prefs;

    public LauncherPrefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getIconStyle() { return prefs.getInt(KEY_ICON_STYLE, STYLE_CLEAR); }
    public void setIconStyle(int style) { prefs.edit().putInt(KEY_ICON_STYLE, style).apply(); }

    public float getGlassFrost() { return prefs.getFloat(KEY_GLASS_FROST, 0.34f); }
    public void setGlassFrost(float value) { prefs.edit().putFloat(KEY_GLASS_FROST, Math.max(0f, Math.min(1f, value))).apply(); }

    public float getGlassRefraction() { return prefs.getFloat(KEY_GLASS_REFRACTION, 0.72f); }
    public void setGlassRefraction(float value) { prefs.edit().putFloat(KEY_GLASS_REFRACTION, Math.max(0f, Math.min(1f, value))).apply(); }

    public int getTintColor() { return prefs.getInt(KEY_TINT_COLOR, Color.rgb(218, 192, 158)); }
    public void setTintColor(int color) { prefs.edit().putInt(KEY_TINT_COLOR, color).apply(); }

    public boolean isShowLabels() { return prefs.getBoolean(KEY_SHOW_LABELS, false); }
    public void setShowLabels(boolean show) { prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply(); }

    public boolean isLargeIcons() { return prefs.getBoolean(KEY_LARGE_ICONS, true); }
    public void setLargeIcons(boolean large) { prefs.edit().putBoolean(KEY_LARGE_ICONS, large).apply(); }

    public boolean isShowBadges() { return prefs.getBoolean(KEY_SHOW_BADGES, true); }
    public void setShowBadges(boolean show) { prefs.edit().putBoolean(KEY_SHOW_BADGES, show).apply(); }

    public boolean isGyroParallax() { return prefs.getBoolean(KEY_GYRO_PARALLAX, true); }
    public void setGyroParallax(boolean enabled) { prefs.edit().putBoolean(KEY_GYRO_PARALLAX, enabled).apply(); }

    public int getWallpaperId() { return prefs.getInt(KEY_WALLPAPER_ID, WALL_SILK_BRONZE); }
    public void setWallpaperId(int id) { prefs.edit().putInt(KEY_WALLPAPER_ID, id).apply(); }

    public String getWeatherCity() { return prefs.getString(KEY_WEATHER_CITY, "Hyderabad"); }
    public void setWeatherCity(String city) {
        prefs.edit().putString(KEY_WEATHER_CITY, city == null || city.trim().isEmpty() ? "Hyderabad" : city.trim()).apply();
    }

    public float getWeatherLat() { return prefs.getFloat(KEY_WEATHER_LAT, 17.3850f); }
    public float getWeatherLon() { return prefs.getFloat(KEY_WEATHER_LON, 78.4867f); }
    public void setWeatherCoords(float lat, float lon) {
        prefs.edit().putFloat(KEY_WEATHER_LAT, lat).putFloat(KEY_WEATHER_LON, lon).apply();
    }

    public boolean isUseFahrenheit() { return prefs.getBoolean(KEY_USE_FAHRENHEIT, false); }
    public void setUseFahrenheit(boolean f) { prefs.edit().putBoolean(KEY_USE_FAHRENHEIT, f).apply(); }

    public boolean isClock24Hour() { return prefs.getBoolean(KEY_CLOCK_24H, false); }
    public void setClock24Hour(boolean h24) { prefs.edit().putBoolean(KEY_CLOCK_24H, h24).apply(); }

    public boolean isClockSecondsTick() { return prefs.getBoolean(KEY_CLOCK_SECONDS_TICK, true); }
    public void setClockSecondsTick(boolean show) { prefs.edit().putBoolean(KEY_CLOCK_SECONDS_TICK, show).apply(); }

    public boolean isShowSearchPill() { return prefs.getBoolean(KEY_SHOW_SEARCH_PILL, true); }
    public void setShowSearchPill(boolean show) { prefs.edit().putBoolean(KEY_SHOW_SEARCH_PILL, show).apply(); }

    public int getDockStyle() { return prefs.getInt(KEY_DOCK_STYLE, DOCK_FLOATING_GLASS); }
    public void setDockStyle(int style) { prefs.edit().putInt(KEY_DOCK_STYLE, style).apply(); }

    public int getGridPreset() { return prefs.getInt(KEY_GRID_PRESET, GRID_4X6); }
    public void setGridPreset(int preset) { prefs.edit().putInt(KEY_GRID_PRESET, preset).apply(); }

    public boolean isHapticsEnabled() { return prefs.getBoolean(KEY_HAPTICS, true); }
    public void setHapticsEnabled(boolean enabled) { prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply(); }

    public int getSwipeDownCenterAction() { return prefs.getInt(KEY_SWIPE_DOWN_CENTER, GESTURE_SPOTLIGHT); }
    public void setSwipeDownCenterAction(int action) { prefs.edit().putInt(KEY_SWIPE_DOWN_CENTER, action).apply(); }

    public int getSwipeDownRightAction() { return prefs.getInt(KEY_SWIPE_DOWN_RIGHT, GESTURE_CONTROL_CENTER); }
    public void setSwipeDownRightAction(int action) { prefs.edit().putInt(KEY_SWIPE_DOWN_RIGHT, action).apply(); }

    public int getDoubleTapAction() { return prefs.getInt(KEY_DOUBLE_TAP, GESTURE_CUSTOMIZE); }
    public void setDoubleTapAction(int action) { prefs.edit().putInt(KEY_DOUBLE_TAP, action).apply(); }

    public boolean isDarkSettings() { return prefs.getBoolean(KEY_DARK_SETTINGS, true); }
    public void setDarkSettings(boolean dark) { prefs.edit().putBoolean(KEY_DARK_SETTINGS, dark).apply(); }

    public String getLastCrashLog() { return prefs.getString(KEY_LAST_CRASH_LOG, ""); }
    public void setLastCrashLog(String log) { prefs.edit().putString(KEY_LAST_CRASH_LOG, log == null ? "" : log).commit(); }

    public int getStyleNameResId() { return getIconStyle(); }

    public static String styleLabel(int style) {
        switch (style) {
            case STYLE_LIGHT: return "Light";
            case STYLE_DARK: return "Dark";
            case STYLE_TINTED: return "Tinted";
            case STYLE_BLACK_CRYSTAL: return "Black Crystal";
            default: return "Clear Glass";
        }
    }

    public static String wallpaperLabel(int id) {
        switch (id) {
            case WALL_BLACK_CRYSTAL: return "Black Crystal";
            case WALL_IRIDESCENT_GLASS: return "Iridescent Glass";
            case WALL_SYSTEM: return "System Wallpaper";
            default: return "Silk Bronze";
        }
    }

    public static String dockStyleLabel(int style) {
        switch (style) {
            case DOCK_MINIMAL_CLEAR: return "Minimal Clear";
            case DOCK_COMPACT: return "Compact";
            default: return "Floating Glass";
        }
    }

    public static String gestureLabel(int action) {
        switch (action) {
            case GESTURE_SPOTLIGHT: return "Spotlight Search";
            case GESTURE_CONTROL_CENTER: return "Control Center";
            case GESTURE_CUSTOMIZE: return "Customize Sheet";
            case GESTURE_NOTIFICATIONS: return "System Shade";
            default: return "None";
        }
    }

    public static String gridLabel(int preset) {
        switch (preset) {
            case GRID_4X5: return "4 × 5 Classic";
            case GRID_5X6: return "5 × 6 Dense";
            default: return "4 × 6 iOS 27";
        }
    }
}
