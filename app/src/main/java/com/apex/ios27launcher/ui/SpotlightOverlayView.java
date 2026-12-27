package com.apex.ios27launcher.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.apex.ios27launcher.data.AppRepository;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.IconRenderer;
import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.LauncherPrefs;

import java.net.URLEncoder;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen iOS 27 Liquid Glass Spotlight Search overlay
 * styled after the WWDC 2026 smoked-top / clear-refraction intelligence card.
 * Supports instant app filtering, simple math evaluation, and web search.
 */
public final class SpotlightOverlayView extends FrameLayout {
    public interface Callback {
        void onAppSelected(AppEntry app);
        void onDismissRequested();
    }

    private final GlassEngine glassEngine;
    private final LauncherPrefs prefs;
    private final AppRepository repo;
    private final Callback callback;
    private final EditText searchInput;
    private final LinearLayout resultsList;
    private final IconRenderer iconRenderer = new IconRenderer();

    public SpotlightOverlayView(Context context, GlassEngine engine, LauncherPrefs prefs, AppRepository repo, Callback callback) {
        super(context);
        this.glassEngine = engine;
        this.prefs = prefs;
        this.repo = repo;
        this.callback = callback;

        float d = context.getResources().getDisplayMetrics().density;

        // Smoked glass scrim fading gracefully toward bottom (inspired by WWDC 2026 reference #1)
        GradientDrawable scrim = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(218, 12, 11, 12), Color.argb(175, 22, 20, 20), Color.argb(130, 14, 13, 15)}
        );
        setBackground(scrim);
        setClickable(true);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                if (callback != null) callback.onDismissRequested();
            }
        });

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(Math.round(18 * d), Math.round(54 * d), Math.round(18 * d), Math.round(24 * d));
        container.setClickable(true);
        container.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                // Keep clicks inside card from dismissing unintentionally
            }
        });

        // Curved WWDC 2026-style Liquid Glass header capsule containing search bar
        LinearLayout searchRow = new LinearLayout(context);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(Math.round(16 * d), Math.round(6 * d), Math.round(12 * d), Math.round(6 * d));
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.argb(72, 255, 255, 255));
        inputBg.setCornerRadius(26 * d);
        inputBg.setStroke(Math.max(1, Math.round(1.2f * d)), Color.argb(148, 255, 252, 245));
        searchRow.setBackground(inputBg);

        TextView mag = new TextView(context);
        mag.setText("\uD83D\uDD0D");
        mag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        searchRow.addView(mag);

        searchInput = new EditText(context);
        searchInput.setHint("Search apps, math, or web\u2026");
        searchInput.setHintTextColor(Color.argb(170, 255, 255, 255));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        searchInput.setBackground(null);
        searchInput.setSingleLine(true);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setPadding(Math.round(10 * d), Math.round(8 * d), Math.round(8 * d), Math.round(8 * d));
        searchRow.addView(searchInput, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView cancelBtn = new TextView(context);
        cancelBtn.setText("Cancel");
        cancelBtn.setTextColor(Color.argb(235, 255, 248, 238));
        cancelBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cancelBtn.setPadding(Math.round(8 * d), Math.round(6 * d), Math.round(4 * d), Math.round(6 * d));
        cancelBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                if (callback != null) callback.onDismissRequested();
            }
        });
        searchRow.addView(cancelBtn);
        container.addView(searchRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        resultsList = new LinearLayout(context);
        resultsList.setOrientation(LinearLayout.VERTICAL);
        resultsList.setPadding(0, Math.round(18 * d), 0, Math.round(18 * d));
        scroll.addView(resultsList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        container.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        addView(container, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateResults(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        searchInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    launchWebSearch(searchInput.getText().toString());
                    return true;
                }
                return false;
            }
        });
    }

    public void openAndFocus() {
        searchInput.setText("");
        updateResults("");
        setVisibility(VISIBLE);
        setAlpha(0f);
        animate().alpha(1f).setDuration(200).start();
        searchInput.postDelayed(new Runnable() {
            @Override
            public void run() {
                searchInput.requestFocus();
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 60);
    }

    public void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
    }

    private void updateResults(String query) {
        resultsList.removeAllViews();
        Context ctx = getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        String q = query.trim().toLowerCase(Locale.US);

        // Quick inline calculator (e.g. "24*15" or "120+45")
        String calcResult = tryEvaluateSimpleMath(q);
        if (calcResult != null) {
            resultsList.addView(buildGlassRow(ctx, "=", calcResult, "Instant Calculation", null, d));
        }

        List<AppEntry> all = repo.getAllApps();
        int shown = 0;
        for (final AppEntry app : all) {
            if (q.isEmpty() || app.label.toLowerCase(Locale.US).contains(q) || app.packageName.toLowerCase(Locale.US).contains(q)) {
                resultsList.addView(buildAppRow(ctx, app, d));
                shown++;
                if (q.isEmpty() && shown >= 8) break;
                if (shown >= 24) break;
            }
        }

        if (!q.isEmpty()) {
            View webRow = buildGlassRow(ctx, "\uD83C\uDF10", "Search the web for \"" + query.trim() + "\"", "Open in default browser", new OnClickListener() {
                @Override
                public void onClick(View v) {
                    launchWebSearch(query.trim());
                }
            }, d);
            resultsList.addView(webRow);
        }
    }

    private View buildAppRow(Context ctx, final AppEntry app, float d) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(12 * d), Math.round(10 * d), Math.round(14 * d), Math.round(10 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(46, 255, 255, 255));
        bg.setCornerRadius(20 * d);
        bg.setStroke(1, Color.argb(85, 255, 255, 255));
        row.setBackground(bg);

        AppLibraryView.AppIconThumb thumb = new AppLibraryView.AppIconThumb(ctx, app, glassEngine, prefs, iconRenderer);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d));
        tLp.rightMargin = Math.round(14 * d);
        row.addView(thumb, tLp);

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ctx);
        title.setText(app.label);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        texts.addView(title);

        TextView sub = new TextView(ctx);
        sub.setText(app.category);
        sub.setTextColor(Color.argb(175, 255, 255, 255));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        texts.addView(sub);

        row.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                if (callback != null) callback.onAppSelected(app);
            }
        });

        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rLp.bottomMargin = Math.round(8 * d);
        row.setLayoutParams(rLp);
        return row;
    }

    private View buildGlassRow(Context ctx, String badge, String titleStr, String subtitleStr, OnClickListener click, float d) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(16 * d), Math.round(14 * d), Math.round(16 * d), Math.round(14 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(66, 255, 255, 255));
        bg.setCornerRadius(22 * d);
        bg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(135, 255, 252, 244));
        row.setBackground(bg);

        TextView icon = new TextView(ctx);
        icon.setText(badge);
        icon.setTextColor(Color.WHITE);
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        icon.setPadding(0, 0, Math.round(14 * d), 0);
        row.addView(icon);

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ctx);
        title.setText(titleStr);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        texts.addView(title);
        TextView sub = new TextView(ctx);
        sub.setText(subtitleStr);
        sub.setTextColor(Color.argb(190, 255, 255, 255));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        if (click != null) row.setOnClickListener(click);

        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rLp.bottomMargin = Math.round(10 * d);
        row.setLayoutParams(rLp);
        return row;
    }

    private void launchWebSearch(String query) {
        if (query == null || query.trim().isEmpty()) return;
        try {
            String trimmed = query.trim();
            Uri uri = (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.contains(".")) && !trimmed.contains(" ")
                    ? Uri.parse(trimmed.startsWith("http") ? trimmed : "https://" + trimmed)
                    : Uri.parse("https://www.google.com/search?q=" + URLEncoder.encode(trimmed, "UTF-8"));
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
        } catch (Exception ignored) {
        }
        hideKeyboard();
        if (callback != null) callback.onDismissRequested();
    }

    private static String tryEvaluateSimpleMath(String expr) {
        String s = expr.replace(" ", "");
        if (s.length() < 3) return null;
        char op = 0;
        int idx = -1;
        for (int i = 1; i < s.length() - 1; i++) {
            char c = s.charAt(i);
            if (c == '+' || c == '-' || c == '*' || c == '/') {
                op = c;
                idx = i;
                break;
            }
        }
        if (idx < 0) return null;
        try {
            double a = Double.parseDouble(s.substring(0, idx));
            double b = Double.parseDouble(s.substring(idx + 1));
            double res;
            switch (op) {
                case '+': res = a + b; break;
                case '-': res = a - b; break;
                case '*': res = a * b; break;
                case '/': if (b == 0) return null; res = a / b; break;
                default: return null;
            }
            if (Math.abs(res - Math.rint(res)) < 1e-9) {
                return String.valueOf((long) Math.rint(res));
            }
            return String.format(Locale.US, "%.4f", res).replaceAll("0+$", "").replaceAll("\\.$", "");
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
