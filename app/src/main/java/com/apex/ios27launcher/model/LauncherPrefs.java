package com.apex.ios27launcher.model;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

/**
 * Persistent user customization preferences for iOS 27 Launcher.
 * Exposes the signature iOS 27 Liquid Glass Slider, icon appearance modes,
 * Tinted eyedropper hue, Large/label-less mode, and wallpaper selection.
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

    private static final String KEY_ICON_STYLE = "icon_style";
    private static final String KEY_GLASS_FROST = "glass_frost";         // 0.0f (crystal clear) -> 1.0f (heavily frosted)
    private static final String KEY_GLASS_REFRACTION = "glass_refraction";
    private static final String KEY_TINT_COLOR = "tint_color";
    private static final String KEY_SHOW_LABELS = "show_labels";         // false = iOS 27 large label-less look
    private static final String KEY_LARGE_ICONS = "large_icons";
    private static final String KEY_SHOW_BADGES = "show_badges";
    private static final String KEY_GYRO_PARALLAX = "gyro_parallax";
    private static final String KEY_WALLPAPER_ID = "wallpaper_id";
    private static final String KEY_WEATHER_CITY = "weather_city";
    private static final String KEY_WEATHER_LAT = "weather_lat";
    private static final String KEY_WEATHER_LON = "weather_lon";
    private static final String KEY_DEMO_BADGES = "demo_badges";
    private static final String KEY_SHOW_SEARCH_PILL = "show_search_pill";

    private final SharedPreferences prefs;

    public LauncherPrefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getIconStyle() {
        return prefs.getInt(KEY_ICON_STYLE, STYLE_CLEAR);
    }

    public void setIconStyle(int style) {
        prefs.edit().putInt(KEY_ICON_STYLE, style).apply();
    }

    /** iOS 27 Liquid Glass Slider: 0.0 (crystal clear) to 1.0 (heavily frosted). */
    public float getGlassFrost() {
        return prefs.getFloat(KEY_GLASS_FROST, 0.34f);
    }

    public void setGlassFrost(float value) {
        prefs.edit().putFloat(KEY_GLASS_FROST, Math.max(0f, Math.min(1f, value))).apply();
    }

    public float getGlassRefraction() {
        return prefs.getFloat(KEY_GLASS_REFRACTION, 0.72f);
    }

    public void setGlassRefraction(float value) {
        prefs.edit().putFloat(KEY_GLASS_REFRACTION, Math.max(0f, Math.min(1f, value))).apply();
    }

    public int getTintColor() {
        return prefs.getInt(KEY_TINT_COLOR, Color.rgb(218, 192, 158)); // Warm champagne bronze default
    }

    public void setTintColor(int color) {
        prefs.edit().putInt(KEY_TINT_COLOR, color).apply();
    }

    public boolean isShowLabels() {
        return prefs.getBoolean(KEY_SHOW_LABELS, false); // Default matches reference label-less Clear Glass grid
    }

    public void setShowLabels(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply();
    }

    public boolean isLargeIcons() {
        return prefs.getBoolean(KEY_LARGE_ICONS, true);
    }

    public void setLargeIcons(boolean large) {
        prefs.edit().putBoolean(KEY_LARGE_ICONS, large).apply();
    }

    public boolean isShowBadges() {
        return prefs.getBoolean(KEY_SHOW_BADGES, true);
    }

    public void setShowBadges(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_BADGES, show).apply();
    }

    public boolean isGyroParallax() {
        return prefs.getBoolean(KEY_GYRO_PARALLAX, true);
    }

    public void setGyroParallax(boolean enabled) {
        prefs.edit().putBoolean(KEY_GYRO_PARALLAX, enabled).apply();
    }

    public int getWallpaperId() {
        return prefs.getInt(KEY_WALLPAPER_ID, WALL_SILK_BRONZE);
    }

    public void setWallpaperId(int id) {
        prefs.edit().putInt(KEY_WALLPAPER_ID, id).apply();
    }

    public String getWeatherCity() {
        return prefs.getString(KEY_WEATHER_CITY, "Hyderabad");
    }

    public void setWeatherCity(String city) {
        prefs.edit().putString(KEY_WEATHER_CITY, city == null || city.trim().isEmpty() ? "Hyderabad" : city.trim()).apply();
    }

    public float getWeatherLat() {
        return prefs.getFloat(KEY_WEATHER_LAT, 17.3850f);
    }

    public float getWeatherLon() {
        return prefs.getFloat(KEY_WEATHER_LON, 78.4867f);
    }

    public void setWeatherCoords(float lat, float lon) {
        prefs.edit().putFloat(KEY_WEATHER_LAT, lat).putFloat(KEY_WEATHER_LON, lon).apply();
    }

    public boolean isShowSearchPill() {
        return prefs.getBoolean(KEY_SHOW_SEARCH_PILL, true);
    }

    public void setShowSearchPill(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_SEARCH_PILL, show).apply();
    }

    public boolean isDemoBadgesEnabled() {
        return prefs.getBoolean(KEY_DEMO_BADGES, false);
    }

    public void setDemoBadgesEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DEMO_BADGES, enabled).apply();
    }
}
