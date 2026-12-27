package com.apex.ios27launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Scroller;
import android.widget.TextView;
import android.widget.Toast;

import com.apex.ios27launcher.data.AppRepository;
import com.apex.ios27launcher.data.BadgeListenerService;
import com.apex.ios27launcher.data.LayoutStore;
import com.apex.ios27launcher.data.SystemStatusProvider;
import com.apex.ios27launcher.graphics.GlassEngine;
import com.apex.ios27launcher.graphics.GyroParallax;
import com.apex.ios27launcher.graphics.IconRenderer;
import com.apex.ios27launcher.model.AppEntry;
import com.apex.ios27launcher.model.HomeItem;
import com.apex.ios27launcher.model.LauncherPrefs;
import com.apex.ios27launcher.model.WidgetWeatherData;
import com.apex.ios27launcher.ui.AppLibraryView;
import com.apex.ios27launcher.ui.ControlCenterView;
import com.apex.ios27launcher.ui.CustomizeSheetView;
import com.apex.ios27launcher.ui.DockView;
import com.apex.ios27launcher.ui.HomeGridView;
import com.apex.ios27launcher.ui.SearchPillView;
import com.apex.ios27launcher.ui.SpotlightOverlayView;

import java.util.ArrayList;
import java.util.List;

/**
 * Main Android HOME Launcher Activity replicating the iOS 27 "Liquid Glass" experience.
 * Minimum Android version: Android 11 (API 30).
 */
public final class LauncherActivity extends Activity {
    private LauncherPrefs prefs;
    private GlassEngine glassEngine;
    private AppRepository appRepo;
    private LayoutStore layoutStore;
    private SystemStatusProvider statusProvider;
    private WidgetWeatherData weatherData;
    private GyroParallax gyroParallax;

    private FrameLayout rootLayout;
    private WallpaperBackdropView wallpaperView;
    private SmoothPagerContainer pager;
    private final List<HomeGridView> pageViews = new ArrayList<>();
    private AppLibraryView appLibraryView;
    private DockView dockView;
    private SearchPillView searchPillView;
    private LinearLayout dotsRow;
    private TextView editDoneChip;

    private SpotlightOverlayView spotlightOverlay;
    private ControlCenterView controlCenterOverlay;
    private CustomizeSheetView customizeSheet;

    private boolean editMode = false;
    private boolean mediaPlaying = false;
    private int currentPage = 0;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTicker = new Runnable() {
        @Override
        public void run() {
            for (HomeGridView pv : pageViews) {
                pv.invalidate();
            }
            mainHandler.postDelayed(this, 1000L);
        }
    };

    private final BroadcastReceiver badgeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            appRepo.applyBadgeCounts(BadgeListenerService.getLatestCounts());
            refreshAllVisuals();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadAppsAndLayout();
        }
    };

    private final BroadcastReceiver settingsActionReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String action = intent.getAction();
            if (SettingsActivity.ACTION_RESET_LAYOUT.equals(action)) {
                layoutStore.resetToReferenceLayout(appRepo);
                rebuildPages();
            } else if (SettingsActivity.ACTION_ADD_WIDGET.equals(action)) {
                int wType = intent.getIntExtra(SettingsActivity.EXTRA_WIDGET_TYPE, HomeItem.TYPE_WIDGET_CLOCK);
                layoutStore.placeWidget(wType, 2, 2);
                rebuildPages();
            }
        }
    };

    private boolean receiversRegistered = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            prefs = new LauncherPrefs(this);
            glassEngine = new GlassEngine();
            appRepo = new AppRepository(this);
            layoutStore = new LayoutStore(this);
            statusProvider = new SystemStatusProvider(this);
            weatherData = new WidgetWeatherData();
            weatherData.city = prefs.getWeatherCity();

            int screenW = Math.max(320, getResources().getDisplayMetrics().widthPixels);
            int screenH = Math.max(480, getResources().getDisplayMetrics().heightPixels);
            glassEngine.setScreenSize(screenW, screenH);
            glassEngine.loadWallpaper(this, prefs.getWallpaperId(), prefs.getGlassFrost());

            appRepo.reload();
            appRepo.applyBadgeCounts(BadgeListenerService.getLatestCounts());
            layoutStore.loadOrSeed(appRepo);

            buildUi();
            setContentView(rootLayout);
            setupEdgeToEdge();
            glassEngine.addListener(this::refreshAllVisuals);

            gyroParallax = new GyroParallax(this, (px, py) -> {
                if (!prefs.isGyroParallax() || wallpaperView == null) return;
                glassEngine.setParallax(px, py);
                wallpaperView.invalidate();
                if (currentPage >= 0 && currentPage < pageViews.size()) {
                    pageViews.get(currentPage).invalidate();
                }
                if (dockView != null) dockView.invalidate();
                if (searchPillView != null) searchPillView.invalidate();
            });

            registerReceivers();
            fetchWeather();
        } catch (Throwable fatal) {
            String stack = Ios27Application.formatStack(Thread.currentThread(), fatal);
            new LauncherPrefs(this).setLastCrashLog(stack);
            Intent i = new Intent(this, CrashActivity.class);
            i.putExtra(CrashActivity.EXTRA_STACK_TRACE, stack);
            startActivity(i);
            finish();
        }
    }

    private void setupEdgeToEdge() {
        try {
            Window window = getWindow();
            if (window == null) return;
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 30) {
                window.setDecorFitsSystemWindows(false);
                View decor = window.getDecorView();
                if (decor != null) {
                    WindowInsetsController controller = decor.getWindowInsetsController();
                    if (controller != null) {
                        controller.setSystemBarsAppearance(
                                0,
                                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        );
                    }
                }
            }
        } catch (Throwable ignored) {
            // Never crash on OEM WindowInsets quirks
        }
    }

    private void buildUi() {
        float d = getResources().getDisplayMetrics().density;
        rootLayout = new FrameLayout(this);

        // 1. Live parallax wallpaper canvas
        wallpaperView = new WallpaperBackdropView(this, glassEngine);
        rootLayout.addView(wallpaperView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2. Main vertical home frame (Pager + Page Indicator/Search Pill + Floating Dock)
        LinearLayout homeShell = new LinearLayout(this);
        homeShell.setOrientation(LinearLayout.VERTICAL);

        // Top inset padding matches modern punch-hole / Dynamic Island status bar nicely
        int topSafe = getStatusBarHeight() + Math.round(14 * d);
        int botSafe = getNavBarHeight() + Math.round(12 * d);
        homeShell.setPadding(0, topSafe, 0, botSafe);

        pager = new SmoothPagerContainer(this, new SmoothPagerContainer.Callback() {
            @Override
            public void onPageChanged(int page) {
                currentPage = page;
                updateDots();
                // Show Dock & Search Pill on home pages, gently tuck them on App Library page
                boolean isAppLib = page >= pageViews.size();
                dockView.animate().alpha(isAppLib ? 0f : 1f).translationY(isAppLib ? 32 * d : 0f).setDuration(200).start();
                searchPillView.animate().alpha(isAppLib ? 0f : 1f).setDuration(180).start();
                dotsRow.animate().alpha(isAppLib ? 0f : 1f).setDuration(180).start();
            }

            @Override
            public void onSwipeDown(boolean fromRightCorner) {
                int action = fromRightCorner
                        ? prefs.getSwipeDownRightAction()
                        : prefs.getSwipeDownCenterAction();
                performGestureAction(action);
            }
        });
        homeShell.addView(pager, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Page dots row (subtle when only few pages)
        dotsRow = new LinearLayout(this);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(14 * d));
        drLp.topMargin = Math.round(2 * d);
        homeShell.addView(dotsRow, drLp);

        // Centered iOS 27 frosted "Q Search" pill above the Dock
        searchPillView = new SearchPillView(this, glassEngine, prefs, this::openSpotlight);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(Math.round(92 * d), Math.round(32 * d));
        spLp.gravity = Gravity.CENTER_HORIZONTAL;
        spLp.topMargin = Math.round(4 * d);
        spLp.bottomMargin = Math.round(12 * d);
        homeShell.addView(searchPillView, spLp);

        // Floating Liquid Glass Dock capsule
        dockView = new DockView(this, glassEngine, prefs, appRepo, new DockView.Callback() {
            @Override
            public void onDockAppClicked(AppEntry app) {
                if (!editMode) appRepo.launchApp(app);
            }

            @Override
            public void onDockAppLongPressed(AppEntry app) {
                showAppContextDialog(app);
            }
        });
        LinearLayout.LayoutParams dockLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(92 * d));
        dockLp.leftMargin = Math.round(14 * d);
        dockLp.rightMargin = Math.round(14 * d);
        homeShell.addView(dockView, dockLp);

        rootLayout.addView(homeShell, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Floating Edit Mode "Done" + "Customize" bar at top
        editDoneChip = new TextView(this);
        editDoneChip.setText("Done  \u2022  Customize");
        editDoneChip.setTextColor(Color.WHITE);
        editDoneChip.setTextSize(13f);
        editDoneChip.setPadding(Math.round(18 * d), Math.round(8 * d), Math.round(18 * d), Math.round(8 * d));
        GradientDrawable chipBg = new GradientDrawable();
        chipBg.setColor(Color.argb(185, 28, 26, 28));
        chipBg.setCornerRadius(20 * d);
        chipBg.setStroke(Math.max(1, Math.round(1.1f * d)), Color.argb(155, 255, 255, 255));
        editDoneChip.setBackground(chipBg);
        editDoneChip.setVisibility(View.GONE);
        editDoneChip.setOnClickListener(v -> {
            setEditMode(false);
            openCustomizeSheet();
        });
        FrameLayout.LayoutParams edLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        edLp.topMargin = Math.max(Math.round(10 * d), getStatusBarHeight() + Math.round(4 * d));
        edLp.rightMargin = Math.round(16 * d);
        rootLayout.addView(editDoneChip, edLp);

        // Overlays (created lazily or ready hidden)
        spotlightOverlay = new SpotlightOverlayView(this, glassEngine, prefs, appRepo, new SpotlightOverlayView.Callback() {
            @Override
            public void onAppSelected(AppEntry app) {
                closeSpotlight();
                appRepo.launchApp(app);
            }

            @Override
            public void onDismissRequested() {
                closeSpotlight();
            }
        });
        spotlightOverlay.setVisibility(View.GONE);
        rootLayout.addView(spotlightOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        controlCenterOverlay = new ControlCenterView(this, statusProvider, new ControlCenterView.Callback() {
            @Override
            public void onDismissRequested() {
                closeControlCenter();
            }

            @Override
            public void onCustomizeRequested() {
                openCustomizeSheet();
            }

            @Override
            public void onSettingsRequested() {
                openSettingsActivity();
            }
        });
        controlCenterOverlay.setVisibility(View.GONE);
        rootLayout.addView(controlCenterOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        rebuildPages();
    }

    private void rebuildPages() {
        pager.removeAllViews();
        pageViews.clear();

        int totalPages = Math.max(1, layoutStore.getPageCount());
        for (int p = 0; p < totalPages; p++) {
            final int pageIdx = p;
            HomeGridView gv = new HomeGridView(this, pageIdx, glassEngine, prefs, appRepo, statusProvider, new HomeGridView.Callback() {
                @Override
                public void onAppClicked(AppEntry app) {
                    appRepo.launchApp(app);
                }

                @Override
                public void onWidgetClicked(HomeItem widget) {
                    handleWidgetClick(widget);
                }

                @Override
                public void onItemMoved(HomeItem item, int newCol, int newRow) {
                    layoutStore.moveOrSwap(item, pageIdx, newCol, newRow);
                    rebuildPagesDataOnly();
                }

                @Override
                public void onItemRemoveRequested(HomeItem item) {
                    layoutStore.removeItem(item);
                    rebuildPages();
                }

                @Override
                public void onEnterEditMode(HomeItem target) {
                    setEditMode(true);
                }

                @Override
                public void onEmptyLongPressed() {
                    openCustomizeSheet();
                }
            });
            gv.setItems(layoutStore.getItemsForPage(p));
            gv.setWeatherData(weatherData);
            gv.setEditMode(editMode);
            gv.setMediaPlaying(mediaPlaying);
            pageViews.add(gv);
            pager.addView(gv);
        }

        // Last swipe page = iOS 27 App Library!
        appLibraryView = new AppLibraryView(this, glassEngine, prefs, appRepo, new AppLibraryView.Callback() {
            @Override
            public void onAppSelected(AppEntry app) {
                appRepo.launchApp(app);
            }

            @Override
            public void onSearchBarTapped() {
                openSpotlight();
            }
        });
        pager.addView(appLibraryView);

        dockView.setDockKeys(layoutStore.getDockKeys());
        currentPage = Math.min(currentPage, pager.getChildCount() - 1);
        pager.snapToPage(currentPage);
        updateDots();
    }

    private void rebuildPagesDataOnly() {
        for (HomeGridView pv : pageViews) {
            pv.setItems(layoutStore.getItemsForPage(pv.getPageIndex()));
            pv.setWeatherData(weatherData);
            pv.setMediaPlaying(mediaPlaying);
        }
        dockView.setDockKeys(layoutStore.getDockKeys());
    }

    private void refreshAllVisuals() {
        wallpaperView.invalidate();
        for (HomeGridView pv : pageViews) {
            pv.invalidate();
        }
        if (dockView != null) dockView.invalidate();
        if (searchPillView != null) {
            searchPillView.setVisibility(prefs.isShowSearchPill() ? View.VISIBLE : View.INVISIBLE);
            searchPillView.invalidate();
        }
        if (appLibraryView != null) appLibraryView.refresh();
    }

    private void updateDots() {
        dotsRow.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int count = pager.getChildCount();
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(i == currentPage ? Color.WHITE : Color.argb(105, 255, 255, 255));
            dot.setBackground(bg);
            int sz = Math.round((i == currentPage ? 6.5f : 5.5f) * d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.leftMargin = Math.round(4 * d);
            lp.rightMargin = Math.round(4 * d);
            dotsRow.addView(dot, lp);
        }
    }

    private void setEditMode(boolean enabled) {
        editMode = enabled;
        for (HomeGridView pv : pageViews) pv.setEditMode(enabled);
        editDoneChip.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }

    private void handleWidgetClick(HomeItem widget) {
        switch (widget.type) {
            case HomeItem.TYPE_WIDGET_SEARCH:
                openSpotlight();
                break;
            case HomeItem.TYPE_WIDGET_WEATHER:
                fetchWeather();
                Toast.makeText(this, weatherData.city + ": " + weatherData.currentTempC + "\u00B0 \u2022 " + weatherData.condition, Toast.LENGTH_SHORT).show();
                break;
            case HomeItem.TYPE_WIDGET_CLOCK: {
                AppEntry clock = appRepo.findFirstMatching("deskclock", "clock", "alarm");
                if (clock != null) appRepo.launchApp(clock);
                break;
            }
            case HomeItem.TYPE_WIDGET_BATTERY:
                Toast.makeText(this, "Battery: " + statusProvider.getBatteryPercent() + "%"
                        + (statusProvider.isCharging() ? " (Charging)" : ""), Toast.LENGTH_SHORT).show();
                break;
            case HomeItem.TYPE_WIDGET_MEDIA: {
                mediaPlaying = !mediaPlaying;
                rebuildPagesDataOnly();
                AppEntry music = appRepo.findFirstMatching("music", "spotify", "ytmusic");
                if (music != null && !mediaPlaying) appRepo.launchApp(music);
                break;
            }
            default:
                break;
        }
    }

    private void showAppContextDialog(final AppEntry app) {
        String[] options = {"Open", "App Info", "Customize Home", "Uninstall"};
        new AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) appRepo.launchApp(app);
                        else if (which == 1) appRepo.openAppInfo(app);
                        else if (which == 2) openCustomizeSheet();
                        else if (which == 3) appRepo.requestUninstall(app);
                    }
                })
                .show();
    }

    private void openSpotlight() {
        closeControlCenter();
        closeCustomizeSheet();
        spotlightOverlay.openAndFocus();
    }

    private void closeSpotlight() {
        if (spotlightOverlay.getVisibility() == View.VISIBLE) {
            spotlightOverlay.hideKeyboard();
            spotlightOverlay.setVisibility(View.GONE);
        }
    }

    private void openControlCenter() {
        closeSpotlight();
        closeCustomizeSheet();
        controlCenterOverlay.refreshStatus();
        controlCenterOverlay.setVisibility(View.VISIBLE);
        controlCenterOverlay.setAlpha(0f);
        controlCenterOverlay.animate().alpha(1f).setDuration(200).start();
    }

    private void closeControlCenter() {
        controlCenterOverlay.setVisibility(View.GONE);
    }

    private void openCustomizeSheet() {
        closeSpotlight();
        closeControlCenter();
        if (customizeSheet != null) {
            rootLayout.removeView(customizeSheet);
        }
        customizeSheet = new CustomizeSheetView(this, prefs, glassEngine, statusProvider, new CustomizeSheetView.Callback() {
            @Override
            public void onPrefsChanged(boolean reloadWallpaper) {
                if (reloadWallpaper) {
                    glassEngine.loadWallpaper(LauncherActivity.this, prefs.getWallpaperId(), prefs.getGlassFrost());
                } else {
                    glassEngine.updateFrost(prefs.getGlassFrost());
                }
                refreshAllVisuals();
            }

            @Override
            public void onAddWidget(int widgetType) {
                layoutStore.placeWidget(widgetType, 2, 2);
                rebuildPages();
                Toast.makeText(LauncherActivity.this, "Added Glass Widget", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onUndo() {
                if (layoutStore.undo()) rebuildPages();
            }

            @Override
            public void onRedo() {
                if (layoutStore.redo()) rebuildPages();
            }

            @Override
            public void onResetLayout() {
                layoutStore.resetToReferenceLayout(appRepo);
                rebuildPages();
            }

            @Override
            public void onCityChanged(String city) {
                weatherData.city = city;
                fetchWeather();
                rebuildPagesDataOnly();
            }

            @Override
            public void onOpenSettings() {
                openSettingsActivity();
            }

            @Override
            public void onDismissRequested() {
                closeCustomizeSheet();
            }
        });
        rootLayout.addView(customizeSheet, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void closeCustomizeSheet() {
        if (customizeSheet != null) {
            rootLayout.removeView(customizeSheet);
            customizeSheet = null;
        }
    }

    private void fetchWeather() {
        weatherData.fetchLive(prefs.getWeatherCity(), prefs.getWeatherLat(), prefs.getWeatherLon(), updated -> {
            rebuildPagesDataOnly();
        });
    }

    private void reloadAppsAndLayout() {
        IconRenderer.clearCaches();
        appRepo.reload();
        appRepo.applyBadgeCounts(BadgeListenerService.getLatestCounts());
        layoutStore.loadOrSeed(appRepo);
        rebuildPages();
    }

    private void openSettingsActivity() {
        try {
            Intent i = new Intent(this, SettingsActivity.class);
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private void performGestureAction(int action) {
        switch (action) {
            case LauncherPrefs.GESTURE_SPOTLIGHT:
                openSpotlight();
                break;
            case LauncherPrefs.GESTURE_CONTROL_CENTER:
                openControlCenter();
                break;
            case LauncherPrefs.GESTURE_CUSTOMIZE:
                openCustomizeSheet();
                break;
            case LauncherPrefs.GESTURE_NOTIFICATIONS:
                expandSystemNotificationShade();
                break;
            default:
                break;
        }
    }

    private void expandSystemNotificationShade() {
        try {
            Object sb = getSystemService("statusbar");
            if (sb != null) {
                sb.getClass().getMethod("expandNotificationsPanel").invoke(sb);
            }
        } catch (Throwable ignored) {
        }
    }

    private void registerReceivers() {
        if (receiversRegistered) return;
        try {
            IntentFilter badgeFilter = new IntentFilter(BadgeListenerService.ACTION_BADGES_UPDATED);
            IntentFilter settingsFilter = new IntentFilter();
            settingsFilter.addAction(SettingsActivity.ACTION_RESET_LAYOUT);
            settingsFilter.addAction(SettingsActivity.ACTION_ADD_WIDGET);

            IntentFilter pkgFilter = new IntentFilter();
            pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
            pkgFilter.addDataScheme("package");

            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(badgeReceiver, badgeFilter, Context.RECEIVER_NOT_EXPORTED);
                registerReceiver(settingsActionReceiver, settingsFilter, Context.RECEIVER_NOT_EXPORTED);
                registerReceiver(packageReceiver, pkgFilter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(badgeReceiver, badgeFilter);
                registerReceiver(settingsActionReceiver, settingsFilter);
                registerReceiver(packageReceiver, pkgFilter);
            }
            receiversRegistered = true;
        } catch (Throwable ignored) {
        }
    }

    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Math.round(28 * getResources().getDisplayMetrics().density);
    }

    private int getNavBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Math.round(20 * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs == null || glassEngine == null) return;
        if (gyroParallax != null) gyroParallax.start();
        mainHandler.removeCallbacks(clockTicker);
        mainHandler.post(clockTicker);
        glassEngine.loadWallpaper(this, prefs.getWallpaperId(), prefs.getGlassFrost());
        if (!prefs.getWeatherCity().equals(weatherData.city)) {
            weatherData.city = prefs.getWeatherCity();
            fetchWeather();
        }
        appRepo.applyBadgeCounts(BadgeListenerService.getLatestCounts());
        refreshAllVisuals();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (gyroParallax != null) gyroParallax.stop();
        mainHandler.removeCallbacks(clockTicker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (receiversRegistered) {
            try { unregisterReceiver(badgeReceiver); } catch (Throwable ignored) {}
            try { unregisterReceiver(settingsActionReceiver); } catch (Throwable ignored) {}
            try { unregisterReceiver(packageReceiver); } catch (Throwable ignored) {}
            receiversRegistered = false;
        }
    }

    @Override
    public void onBackPressed() {
        if (customizeSheet != null) {
            closeCustomizeSheet();
            return;
        }
        if (spotlightOverlay.getVisibility() == View.VISIBLE) {
            closeSpotlight();
            return;
        }
        if (controlCenterOverlay.getVisibility() == View.VISIBLE) {
            closeControlCenter();
            return;
        }
        if (editMode) {
            setEditMode(false);
            return;
        }
        if (currentPage != 0) {
            pager.smoothScrollToPage(0);
        }
        // Intentionally never finishes Home Launcher Activity
    }

    /** Full-bleed parallax wallpaper backdrop renderer. */
    private static final class WallpaperBackdropView extends View {
        private final GlassEngine engine;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Rect src = new Rect();
        private final RectF dst = new RectF();

        WallpaperBackdropView(Context ctx, GlassEngine engine) {
            super(ctx);
            this.engine = engine;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            Bitmap bmp = engine.getRawWallpaper();
            if (bmp == null || bmp.isRecycled()) {
                canvas.drawColor(Color.rgb(29, 26, 24));
                return;
            }
            float pad = 16f;
            float px = engine.getParallaxX();
            float py = engine.getParallaxY();
            src.set(0, 0, bmp.getWidth(), bmp.getHeight());
            dst.set(-pad + px, -pad + py, getWidth() + pad + px, getHeight() + pad + py);
            canvas.drawBitmap(bmp, src, dst, paint);
        }
    }

    /** Zero-dependency smooth horizontal spring pager with swipe-down gesture routing. */
    private static final class SmoothPagerContainer extends ViewGroup {
        interface Callback {
            void onPageChanged(int page);
            void onSwipeDown(boolean fromRightCorner);
        }

        private final Scroller scroller;
        private final Callback callback;
        private VelocityTracker velocityTracker;
        private float downX, downY, lastX;
        private boolean horizontalDrag = false;
        private boolean verticalGestureFired = false;
        private int currentPage = 0;

        SmoothPagerContainer(Context ctx, Callback cb) {
            super(ctx);
            this.scroller = new Scroller(ctx, new DecelerateInterpolator(1.8f));
            this.callback = cb;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int h = MeasureSpec.getSize(heightMeasureSpec);
            setMeasuredDimension(w, h);
            int cw = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
            int ch = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(cw, ch);
            }
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = r - l;
            int h = b - t;
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).layout(i * w, 0, (i + 1) * w, h);
            }
        }

        void snapToPage(int page) {
            currentPage = Math.max(0, Math.min(getChildCount() - 1, page));
            scrollTo(currentPage * getWidth(), 0);
        }

        void smoothScrollToPage(int page) {
            int clamped = Math.max(0, Math.min(getChildCount() - 1, page));
            currentPage = clamped;
            int dx = clamped * getWidth() - getScrollX();
            scroller.startScroll(getScrollX(), 0, dx, 0, 320);
            invalidate();
            if (callback != null) callback.onPageChanged(clamped);
        }

        @Override
        public void computeScroll() {
            if (scroller.computeScrollOffset()) {
                scrollTo(scroller.getCurrX(), 0);
                postInvalidateOnAnimation();
            }
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            float x = ev.getX(), y = ev.getY();
            float d = getResources().getDisplayMetrics().density;
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = x;
                    downY = y;
                    lastX = x;
                    horizontalDrag = false;
                    verticalGestureFired = false;
                    if (!scroller.isFinished()) scroller.abortAnimation();
                    return false;
                case MotionEvent.ACTION_MOVE: {
                    float dx = Math.abs(x - downX);
                    float dy = y - downY;
                    if (dx > 16 * d && dx > Math.abs(dy) * 1.25f) {
                        horizontalDrag = true;
                        return true;
                    }
                    if (!verticalGestureFired && dy > 42 * d && dy > dx * 1.6f) {
                        verticalGestureFired = true;
                        if (callback != null) {
                            callback.onSwipeDown(downX > getWidth() * 0.68f && downY < getHeight() * 0.25f);
                        }
                        return true;
                    }
                    return false;
                }
                default:
                    return false;
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
            velocityTracker.addMovement(ev);

            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = ev.getX();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (horizontalDrag) {
                        float dx = lastX - ev.getX();
                        lastX = ev.getX();
                        int maxScroll = Math.max(0, (getChildCount() - 1) * getWidth());
                        int targetX = getScrollX() + Math.round(dx);
                        if (targetX < 0) targetX = targetX / 3;
                        if (targetX > maxScroll) targetX = maxScroll + (targetX - maxScroll) / 3;
                        scrollTo(targetX, 0);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    velocityTracker.computeCurrentVelocity(1000);
                    float vx = velocityTracker.getXVelocity();
                    velocityTracker.recycle();
                    velocityTracker = null;
                    if (horizontalDrag && getWidth() > 0) {
                        int target = currentPage;
                        if (vx < -550f) target = currentPage + 1;
                        else if (vx > 550f) target = currentPage - 1;
                        else target = Math.round((float) getScrollX() / getWidth());
                        smoothScrollToPage(target);
                    }
                    horizontalDrag = false;
                    return true;
                default:
                    return super.onTouchEvent(ev);
            }
        }
    }
}
