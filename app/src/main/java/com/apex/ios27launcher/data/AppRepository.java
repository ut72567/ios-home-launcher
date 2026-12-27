package com.apex.ios27launcher.data;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import com.apex.ios27launcher.model.AppEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads all installed launchable Android apps, extracts adaptive icon foregrounds
 * for iOS 27 Clear Liquid Glass rendering, categorizes apps for the App Library,
 * and handles safe launching / app info / uninstall actions.
 */
public final class AppRepository {
    private final Context context;
    private final PackageManager pm;
    private final List<AppEntry> apps = new ArrayList<>();
    private final Map<String, AppEntry> byKey = new HashMap<>();

    public AppRepository(Context context) {
        this.context = context.getApplicationContext();
        this.pm = this.context.getPackageManager();
    }

    public synchronized void reload() {
        apps.clear();
        byKey.clear();

        String selfPkg = context.getPackageName();
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved;
        try {
            resolved = pm.queryIntentActivities(intent, 0);
        } catch (Throwable ignored) {
            resolved = Collections.emptyList();
        }
        if (resolved == null) resolved = Collections.emptyList();

        for (ResolveInfo ri : resolved) {
            if (ri == null || ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            String cls = ri.activityInfo.name;
            if (pkg == null || cls == null || selfPkg.equals(pkg)) continue;

            String key = pkg + "/" + cls;
            if (byKey.containsKey(key)) continue;

            String label = pkg;
            try {
                CharSequence cs = ri.loadLabel(pm);
                if (cs != null && cs.length() > 0) label = cs.toString();
            } catch (Throwable ignored) {
            }
            Drawable icon = null;
            Drawable fg = null;
            try {
                icon = ri.loadIcon(pm);
                if (Build.VERSION.SDK_INT >= 26 && icon instanceof AdaptiveIconDrawable) {
                    fg = ((AdaptiveIconDrawable) icon).getForeground();
                }
            } catch (Throwable ignored) {
                // Keep null; renderer handles gracefully
            }

            boolean isSystem = false;
            int appCategory = ApplicationInfo.CATEGORY_UNDEFINED;
            try {
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                if (ai != null) {
                    isSystem = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    appCategory = ai.category;
                }
            } catch (Exception ignored) {
            }

            String category = resolveCategory(pkg, label, appCategory);
            AppEntry entry = new AppEntry(pkg, cls, label, category, isSystem, icon, fg);
            apps.add(entry);
            byKey.put(key, entry);
        }

        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    public synchronized List<AppEntry> getAllApps() {
        return new ArrayList<>(apps);
    }

    public synchronized AppEntry getByKey(String key) {
        if (key == null) return null;
        return byKey.get(key);
    }

    public synchronized AppEntry findFirstMatching(String... needles) {
        for (String n : needles) {
            String q = n.toLowerCase(Locale.US);
            for (AppEntry a : apps) {
                if (a.packageName.toLowerCase(Locale.US).contains(q)
                        || a.label.toLowerCase(Locale.US).contains(q)) {
                    return a;
                }
            }
        }
        return null;
    }

    public synchronized void applyBadgeCounts(Map<String, Integer> counts) {
        for (AppEntry a : apps) {
            Integer c = counts.get(a.packageName);
            a.badgeCount = c != null ? c : 0;
        }
    }

    public synchronized Map<String, List<AppEntry>> getGroupedByCategory() {
        Map<String, List<AppEntry>> map = new LinkedHashMap<>();
        String[] order = {
                "Suggestions", "Social", "Communication", "Entertainment",
                "Productivity", "Creativity", "Utilities", "Finance", "Shopping", "Games"
        };
        for (String cat : order) {
            map.put(cat, new ArrayList<AppEntry>());
        }
        // Seed top 4 suggestions (or user-frequent apps)
        List<AppEntry> sug = map.get("Suggestions");
        for (int i = 0; i < Math.min(4, apps.size()); i++) {
            sug.add(apps.get(i));
        }
        for (AppEntry a : apps) {
            List<AppEntry> list = map.get(a.category);
            if (list == null) {
                list = new ArrayList<>();
                map.put(a.category, list);
            }
            list.add(a);
        }
        // Remove empty buckets
        List<String> emptyKeys = new ArrayList<>();
        for (Map.Entry<String, List<AppEntry>> e : map.entrySet()) {
            if (e.getValue().isEmpty()) emptyKeys.add(e.getKey());
        }
        for (String k : emptyKeys) map.remove(k);
        return map;
    }

    public boolean launchApp(AppEntry app) {
        if (app == null) return false;
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(app.componentName);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            context.startActivity(i);
            return true;
        } catch (Exception e) {
            try {
                Intent fallback = pm.getLaunchIntentForPackage(app.packageName);
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(fallback);
                    return true;
                }
            } catch (Exception ignored) {
            }
            return false;
        }
    }

    public void openAppInfo(AppEntry app) {
        if (app == null) return;
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + app.packageName));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
        } catch (Exception ignored) {
        }
    }

    public void requestUninstall(AppEntry app) {
        if (app == null) return;
        try {
            Intent i = new Intent(Intent.ACTION_DELETE);
            i.setData(Uri.parse("package:" + app.packageName));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private static String resolveCategory(String pkg, String label, int sysCategory) {
        String s = (pkg + " " + label).toLowerCase(Locale.US);
        if (containsAny(s, "whatsapp", "telegram", "signal", "slack", "discord", "message", "dialer", "phone", "contacts", "gmail", "mail", "outlook", "sms")) {
            return "Communication";
        }
        if (containsAny(s, "instagram", "threads", "twitter", "facebook", "snapchat", "reddit", "tiktok", "linkedin", "social", "pinterest")) {
            return "Social";
        }
        if (containsAny(s, "youtube", "netflix", "spotify", "music", "podcast", "twitch", "vlc", "video", "audio", "prime", "disney")) {
            return "Entertainment";
        }
        if (containsAny(s, "camera", "photos", "gallery", "lightroom", "snapseed", "canva", "figma", "edit")) {
            return "Creativity";
        }
        if (containsAny(s, "bank", "pay", "wallet", "upi", "gpay", "phonepe", "paytm", "crypto", "robinhood", "finance")) {
            return "Finance";
        }
        if (containsAny(s, "amazon", "flipkart", "shop", "store", "ebay", "myntra", "uber", "zomato", "swiggy")) {
            return "Shopping";
        }
        if (containsAny(s, "docs", "sheets", "drive", "notion", "notes", "keep", "calendar", "chatgpt", "claude", "gemini", "chrome", "browser", "pdf", "office")) {
            return "Productivity";
        }
        if (sysCategory == ApplicationInfo.CATEGORY_GAME) return "Games";
        if (sysCategory == ApplicationInfo.CATEGORY_SOCIAL) return "Social";
        if (sysCategory == ApplicationInfo.CATEGORY_AUDIO || sysCategory == ApplicationInfo.CATEGORY_VIDEO) return "Entertainment";
        if (sysCategory == ApplicationInfo.CATEGORY_IMAGE) return "Creativity";
        if (sysCategory == ApplicationInfo.CATEGORY_PRODUCTIVITY) return "Productivity";
        return "Utilities";
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }
}
