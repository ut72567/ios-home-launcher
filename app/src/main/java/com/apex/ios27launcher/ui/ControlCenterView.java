package com.apex.ios27launcher.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.apex.ios27launcher.data.SystemStatusProvider;

/**
 * Pull-down iOS 27 Liquid Glass Control Center featuring:
 *  - Connectivity toggles (Wi-Fi, Bluetooth, Flashlight, Customize)
 *  - Display Brightness slider
 *  - Granular iOS 27 Audio sliders (Media, Alarm, Ringer!)
 *  - Battery telemetry badge
 */
public final class ControlCenterView extends FrameLayout {
    public interface Callback {
        void onDismissRequested();
        void onCustomizeRequested();
        void onSettingsRequested();
    }

    private final SystemStatusProvider status;
    private final Callback callback;
    private final TextView torchTile;
    private final TextView batteryLabel;

    public ControlCenterView(Context context, SystemStatusProvider status, Callback callback) {
        super(context);
        this.status = status;
        this.callback = callback;

        float d = context.getResources().getDisplayMetrics().density;
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(215, 16, 16, 20), Color.argb(180, 22, 20, 24)}
        );
        setBackground(bg);
        setClickable(true);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) callback.onDismissRequested();
            }
        });

        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(Math.round(20 * d), Math.round(52 * d), Math.round(20 * d), Math.round(28 * d));

        // Header row
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText("Control Center");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        header.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        batteryLabel = new TextView(context);
        batteryLabel.setTextColor(Color.argb(225, 255, 255, 255));
        batteryLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        header.addView(batteryLabel);
        panel.addView(header);

        // Quick connectivity glass tiles row
        LinearLayout tileRow1 = new LinearLayout(context);
        tileRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        trLp.topMargin = Math.round(22 * d);

        tileRow1.addView(buildTile(context, "Wi-Fi", status.isWifiEnabled() ? "On" : "Settings", status.isWifiEnabled(), d, new OnClickListener() {
            @Override public void onClick(View v) { status.openWifiSettings(); }
        }));
        tileRow1.addView(spacer(context, 12, d));
        tileRow1.addView(buildTile(context, "Bluetooth", status.isBluetoothEnabled() ? "On" : "Settings", status.isBluetoothEnabled(), d, new OnClickListener() {
            @Override public void onClick(View v) { status.openBluetoothSettings(); }
        }));
        panel.addView(tileRow1, trLp);

        LinearLayout tileRow2 = new LinearLayout(context);
        tileRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tr2Lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tr2Lp.topMargin = Math.round(12 * d);

        torchTile = buildTile(context, "Flashlight", status.isTorchOn() ? "On" : "Off", status.isTorchOn(), d, new OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean on = status.toggleTorch();
                styleTile(torchTile, on, d);
                torchTile.setText("Flashlight\n" + (on ? "On" : "Off"));
            }
        });
        tileRow2.addView(torchTile);
        tileRow2.addView(spacer(context, 12, d));
        tileRow2.addView(buildTile(context, "Settings", "iOS 27", false, d, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) {
                    callback.onDismissRequested();
                    callback.onSettingsRequested();
                }
            }
        }));
        panel.addView(tileRow2, tr2Lp);

        // Display & iOS 27 Granular System Audio Sliders card
        LinearLayout slidersCard = new LinearLayout(context);
        slidersCard.setOrientation(LinearLayout.VERTICAL);
        slidersCard.setPadding(Math.round(18 * d), Math.round(16 * d), Math.round(18 * d), Math.round(16 * d));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.argb(56, 255, 255, 255));
        cardBg.setCornerRadius(28 * d);
        cardBg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(128, 255, 252, 245));
        slidersCard.setBackground(cardBg);

        slidersCard.addView(buildSlider(context, "Brightness", status.getBrightnessFraction(), d, new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) status.setBrightnessFraction(progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        }));
        slidersCard.addView(buildSlider(context, "Media Volume", status.getStreamFraction(AudioManager.STREAM_MUSIC), d, new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) status.setStreamFraction(AudioManager.STREAM_MUSIC, progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        }));
        slidersCard.addView(buildSlider(context, "Alarm Volume", status.getStreamFraction(AudioManager.STREAM_ALARM), d, new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) status.setStreamFraction(AudioManager.STREAM_ALARM, progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        }));
        slidersCard.addView(buildSlider(context, "Ringer & Alerts", status.getStreamFraction(AudioManager.STREAM_RING), d, new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) status.setStreamFraction(AudioManager.STREAM_RING, progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        }));

        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        scLp.topMargin = Math.round(18 * d);
        panel.addView(slidersCard, scLp);

        TextView closeHint = new TextView(context);
        closeHint.setText("Tap outside to close");
        closeHint.setTextColor(Color.argb(150, 255, 255, 255));
        closeHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        closeHint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        chLp.topMargin = Math.round(24 * d);
        panel.addView(closeHint, chLp);

        addView(panel, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        refreshStatus();
    }

    public void refreshStatus() {
        int pct = status.getBatteryPercent();
        String chg = status.isCharging() ? " \u26A1" : "";
        batteryLabel.setText(pct + "%" + chg);
    }

    private TextView buildTile(Context ctx, String title, String state, boolean active, float d, OnClickListener click) {
        TextView tv = new TextView(ctx);
        tv.setText(title + "\n" + state);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setPadding(Math.round(18 * d), Math.round(18 * d), Math.round(18 * d), Math.round(18 * d));
        styleTile(tv, active, d);
        tv.setOnClickListener(click);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        return tv;
    }

    private void styleTile(TextView tv, boolean active, float d) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(active ? Color.argb(215, 250, 248, 242) : Color.argb(54, 255, 255, 255));
        bg.setCornerRadius(24 * d);
        bg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(active ? 255 : 118, 255, 255, 255));
        tv.setBackground(bg);
        tv.setTextColor(active ? Color.rgb(24, 24, 26) : Color.WHITE);
    }

    private View buildSlider(Context ctx, String label, float frac, float d, SeekBar.OnSeekBarChangeListener listener) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Math.round(12 * d);
        wrap.setLayoutParams(lp);

        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Color.argb(225, 255, 255, 255));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        wrap.addView(tv);

        SeekBar sb = new SeekBar(ctx);
        sb.setMax(100);
        sb.setProgress(Math.round(frac * 100));
        sb.setOnSeekBarChangeListener(listener);
        wrap.addView(sb);
        return wrap;
    }

    private View spacer(Context ctx, int dp, float d) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(Math.round(dp * d), 1));
        return v;
    }
}
