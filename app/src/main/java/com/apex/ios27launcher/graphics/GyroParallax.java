package com.apex.ios27launcher.graphics;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/**
 * Low-pass filtered device tilt sensor driving subtle iOS 27 Liquid Glass
 * specular rim reflections and background parallax depth.
 */
public final class GyroParallax implements SensorEventListener {
    public interface Listener {
        void onTiltChanged(float xDpOffset, float yDpOffset);
    }

    private final SensorManager sensorManager;
    private final Sensor gravitySensor;
    private final Listener listener;
    private boolean registered = false;
    private float smoothX = 0f;
    private float smoothY = 0f;

    public GyroParallax(Context context, Listener listener) {
        this.sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        Sensor s = null;
        if (sensorManager != null) {
            s = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (s == null) {
                s = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
        }
        this.gravitySensor = s;
        this.listener = listener;
    }

    public void start() {
        if (registered || sensorManager == null || gravitySensor == null) return;
        sensorManager.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_UI);
        registered = true;
    }

    public void stop() {
        if (!registered || sensorManager == null) return;
        sensorManager.unregisterListener(this);
        registered = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.values == null || event.values.length < 2) return;
        float tx = Math.max(-1f, Math.min(1f, -event.values[0] / 6.5f)) * 9f;
        float ty = Math.max(-1f, Math.min(1f, (event.values[1] - 4.5f) / 6.5f)) * 7f;
        smoothX += (tx - smoothX) * 0.08f;
        smoothY += (ty - smoothY) * 0.08f;
        if (listener != null) {
            listener.onTiltChanged(smoothX, smoothY);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
