package com.apex.ios27launcher.data;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * Optional Android NotificationListenerService powering real live
 * iOS 27 notification badge pills on Home Screen & Dock icons.
 */
public final class BadgeListenerService extends NotificationListenerService {
    public static final String ACTION_BADGES_UPDATED = "com.apex.ios27launcher.BADGES_UPDATED";
    private static volatile Map<String, Integer> latestCounts = new HashMap<>();

    public static Map<String, Integer> getLatestCounts() {
        return new HashMap<>(latestCounts);
    }

    public static boolean isPermissionGranted(Context context) {
        String flat = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) return false;
        String pkg = context.getPackageName();
        String[] names = flat.split(":");
        for (String name : names) {
            ComponentName cn = ComponentName.unflattenFromString(name);
            if (cn != null && pkg.equals(cn.getPackageName())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        refreshCounts();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        super.onNotificationPosted(sbn);
        refreshCounts();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        super.onNotificationRemoved(sbn);
        refreshCounts();
    }

    private void refreshCounts() {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            Map<String, Integer> map = new HashMap<>();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    if (sbn == null || sbn.isOngoing()) continue;
                    String pkg = sbn.getPackageName();
                    if (pkg == null) continue;
                    int num = 1;
                    if (sbn.getNotification() != null && sbn.getNotification().number > 1) {
                        num = sbn.getNotification().number;
                    }
                    Integer prev = map.get(pkg);
                    map.put(pkg, (prev == null ? 0 : prev) + num);
                }
            }
            latestCounts = map;
            Intent intent = new Intent(ACTION_BADGES_UPDATED);
            intent.setPackage(getPackageName());
            sendBroadcast(intent);
        } catch (Exception ignored) {
        }
    }
}
