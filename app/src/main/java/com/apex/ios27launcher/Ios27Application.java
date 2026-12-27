package com.apex.ios27launcher;

import android.app.Application;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import com.apex.ios27launcher.model.LauncherPrefs;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Application entry point providing a global safety net so unexpected OEM/device
 * exceptions are captured into an iOS-styled recovery & diagnostics screen
 * instead of silently showing "iOS 27 Launcher Keeps Stopping".
 */
public final class Ios27Application extends Application {
    private static final String TAG = "Ios27Launcher";

    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable throwable) {
                try {
                    String stack = formatStack(thread, throwable);
                    Log.e(TAG, "Uncaught exception captured:\n" + stack);
                    new LauncherPrefs(getApplicationContext()).setLastCrashLog(stack);

                    Intent i = new Intent(getApplicationContext(), CrashActivity.class);
                    i.putExtra(CrashActivity.EXTRA_STACK_TRACE, stack);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                    android.os.Process.killProcess(android.os.Process.myPid());
                    System.exit(10);
                } catch (Throwable secondary) {
                    if (previous != null) {
                        previous.uncaughtException(thread, throwable);
                    }
                }
            }
        });
    }

    public static String formatStack(Thread t, Throwable e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.println("iOS 27 Launcher Crash Report");
        pw.println("Device: " + Build.MANUFACTURER + " " + Build.MODEL);
        pw.println("Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        pw.println("Thread: " + (t != null ? t.getName() : "unknown"));
        pw.println("--------------------------------");
        if (e != null) {
            e.printStackTrace(pw);
        }
        pw.flush();
        return sw.toString();
    }
}
