package com.apex.ios27launcher;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.apex.ios27launcher.model.LauncherPrefs;

/**
 * Clean iOS-styled recovery & diagnostics screen shown if an unexpected crash occurs.
 * Lets the user copy the full stack trace, reset layout preferences, or relaunch safely.
 */
public final class CrashActivity extends Activity {
    public static final String EXTRA_STACK_TRACE = "stack_trace";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float d = getResources().getDisplayMetrics().density;

        String trace = getIntent().getStringExtra(EXTRA_STACK_TRACE);
        if (trace == null || trace.isEmpty()) {
            trace = new LauncherPrefs(this).getLastCrashLog();
        }
        if (trace == null || trace.isEmpty()) {
            trace = "No crash details recorded.";
        }
        final String finalTrace = trace;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(18, 18, 22));
        root.setPadding(Math.round(20 * d), Math.round(52 * d), Math.round(20 * d), Math.round(28 * d));

        TextView title = new TextView(this);
        title.setText("Recovery & Diagnostics");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("iOS 27 Launcher caught an error so you can copy the details or reset safely.");
        sub.setTextColor(Color.argb(185, 255, 255, 255));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = Math.round(6 * d);
        sLp.bottomMargin = Math.round(16 * d);
        root.addView(sub, sLp);

        ScrollView scroll = new ScrollView(this);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.rgb(28, 28, 34));
        cardBg.setCornerRadius(18 * d);
        cardBg.setStroke(Math.max(1, Math.round(1 * d)), Color.argb(60, 255, 255, 255));
        scroll.setBackground(cardBg);
        scroll.setPadding(Math.round(14 * d), Math.round(14 * d), Math.round(14 * d), Math.round(14 * d));

        TextView logTv = new TextView(this);
        logTv.setText(finalTrace);
        logTv.setTextColor(Color.rgb(255, 198, 178));
        logTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        logTv.setTypeface(Typeface.MONOSPACE);
        logTv.setTextIsSelectable(true);
        scroll.addView(logTv);

        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = Math.round(16 * d);

        btnRow.addView(button("Copy Log", false, d, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("iOS27CrashLog", finalTrace));
                    Toast.makeText(CrashActivity.this, "Copied error log", Toast.LENGTH_SHORT).show();
                }
            }
        }));
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(Math.round(10 * d), 1));
        btnRow.addView(gap);
        btnRow.addView(button("Relaunch", true, d, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(CrashActivity.this, LauncherActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            }
        }));
        root.addView(btnRow, bLp);

        TextView resetBtn = new TextView(this);
        resetBtn.setText("Reset Layout & Preferences and Relaunch");
        resetBtn.setTextColor(Color.rgb(255, 112, 102));
        resetBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setPadding(0, Math.round(14 * d), 0, Math.round(6 * d));
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                getSharedPreferences(LauncherPrefs.PREFS_NAME, MODE_PRIVATE).edit().clear().apply();
                getSharedPreferences("ios27_layout_store", MODE_PRIVATE).edit().clear().apply();
                Intent i = new Intent(CrashActivity.this, LauncherActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
            }
        });
        root.addView(resetBtn);

        setContentView(root);
    }

    private TextView button(String text, boolean primary, float d, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setPadding(0, Math.round(13 * d), 0, Math.round(13 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? Color.rgb(10, 132, 255) : Color.rgb(44, 44, 52));
        bg.setCornerRadius(14 * d);
        tv.setBackground(bg);
        tv.setTextColor(Color.WHITE);
        tv.setOnClickListener(click);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return tv;
    }
}
