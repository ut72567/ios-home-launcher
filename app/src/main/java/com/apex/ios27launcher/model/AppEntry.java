package com.apex.ios27launcher.model;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

/**
 * Represents an installed launchable Android application.
 */
public final class AppEntry {
    public final String packageName;
    public final String activityName;
    public final String label;
    public final String category;
    public final ComponentName componentName;
    public final boolean isSystemApp;
    public Drawable iconDrawable;
    public Drawable foregroundDrawable;
    public int badgeCount;

    public AppEntry(
            String packageName,
            String activityName,
            String label,
            String category,
            boolean isSystemApp,
            Drawable iconDrawable,
            Drawable foregroundDrawable
    ) {
        this.packageName = packageName;
        this.activityName = activityName;
        this.label = label == null ? packageName : label;
        this.category = category == null ? "Utilities" : category;
        this.componentName = new ComponentName(packageName, activityName);
        this.isSystemApp = isSystemApp;
        this.iconDrawable = iconDrawable;
        this.foregroundDrawable = foregroundDrawable;
        this.badgeCount = 0;
    }

    public String getKey() {
        return packageName + "/" + activityName;
    }
}
