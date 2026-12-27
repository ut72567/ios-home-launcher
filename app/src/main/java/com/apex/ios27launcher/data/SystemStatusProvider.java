package com.apex.ios27launcher.data;

import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.Settings;

/**
 * Provides live device telemetry & safe Control Center toggles on Android 11+
 * (Battery %, Charging, Wi-Fi, Bluetooth, Flashlight, Granular Volumes, Brightness).
 */
public final class SystemStatusProvider {
    private final Context context;
    private final AudioManager audioManager;
    private boolean torchOn = false;

    public SystemStatusProvider(Context context) {
        this.context = context.getApplicationContext();
        this.audioManager = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
    }

    public int getBatteryPercent() {
        try {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent status = context.registerReceiver(null, filter);
            if (status == null) return 82;
            int level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level >= 0 && scale > 0) {
                return Math.round((level * 100f) / scale);
            }
        } catch (Exception ignored) {
        }
        return 82;
    }

    public boolean isCharging() {
        try {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent status = context.registerReceiver(null, filter);
            if (status == null) return false;
            int plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            return plugged != 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    public boolean isWifiEnabled() {
        try {
            WifiManager wm = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            return wm != null && wm.isWifiEnabled();
        } catch (Exception ignored) {
            return true;
        }
    }

    public boolean isBluetoothEnabled() {
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            return ba != null && ba.isEnabled();
        } catch (SecurityException ignored) {
            return false;
        } catch (Exception ignored) {
            return false;
        }
    }

    public boolean isTorchOn() {
        return torchOn;
    }

    public boolean toggleTorch() {
        try {
            CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return false;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    torchOn = !torchOn;
                    cm.setTorchMode(id, torchOn);
                    return torchOn;
                }
            }
        } catch (Exception ignored) {
        }
        return torchOn;
    }

    public float getStreamFraction(int streamType) {
        if (audioManager == null) return 0.5f;
        int max = Math.max(1, audioManager.getStreamMaxVolume(streamType));
        int cur = audioManager.getStreamVolume(streamType);
        return (float) cur / max;
    }

    public void setStreamFraction(int streamType, float frac) {
        if (audioManager == null) return;
        float clamped = Math.max(0f, Math.min(1f, frac));
        int max = Math.max(1, audioManager.getStreamMaxVolume(streamType));
        try {
            audioManager.setStreamVolume(streamType, Math.round(clamped * max), 0);
        } catch (SecurityException ignored) {
        }
    }

    public float getBrightnessFraction() {
        try {
            int val = Settings.System.getInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 140);
            return Math.max(0f, Math.min(1f, val / 255f));
        } catch (Exception ignored) {
            return 0.55f;
        }
    }

    public void setBrightnessFraction(float frac) {
        if (!Settings.System.canWrite(context)) return;
        try {
            int val = Math.round(Math.max(0.05f, Math.min(1f, frac)) * 255f);
            Settings.System.putInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, val);
        } catch (Exception ignored) {
        }
    }

    public void openWifiSettings() {
        launchSettings(Build.VERSION.SDK_INT >= 29 ? Settings.Panel.ACTION_WIFI : Settings.ACTION_WIFI_SETTINGS);
    }

    public void openBluetoothSettings() {
        launchSettings(Settings.ACTION_BLUETOOTH_SETTINGS);
    }

    public void openDisplaySettings() {
        launchSettings(Settings.ACTION_DISPLAY_SETTINGS);
    }

    public void openSoundSettings() {
        launchSettings(Settings.ACTION_SOUND_SETTINGS);
    }

    public void openDefaultHomeSettings() {
        launchSettings(Settings.ACTION_HOME_SETTINGS);
    }

    public void openNotificationAccessSettings() {
        launchSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
    }

    private void launchSettings(String action) {
        try {
            Intent i = new Intent(action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
        } catch (Exception ignored) {
        }
    }
}
