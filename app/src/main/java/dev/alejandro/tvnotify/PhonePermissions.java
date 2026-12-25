package dev.alejandro.tvnotify;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

/** What the phone needs so that a notice is seen and is on time. Refusing any of it never blocks the app. */
final class PhonePermissions {
    private static final String NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS";

    private PhonePermissions() {
    }

    static boolean notifications(Context c) {
        return c.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }

    static boolean battery(Context c) {
        return c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName());
    }

    /** The Android dialog while it may still appear, then the app's notification settings. */
    static void askNotifications(Activity a) {
        android.content.SharedPreferences asked = a.getSharedPreferences("phone", Context.MODE_PRIVATE);
        boolean dialog = Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                && (!asked.getBoolean("asked_notifications", false) || a.shouldShowRequestPermissionRationale(NOTIFICATIONS));
        if (dialog) {
            asked.edit().putBoolean("asked_notifications", true).apply();
            a.requestPermissions(new String[]{NOTIFICATIONS}, 1);
        } else if (Build.VERSION.SDK_INT < 26 || !start(a, new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName()))) {
            openAppSettings(a);
        }
    }

    @android.annotation.SuppressLint("BatteryLife") // notices have to arrive while the phone sleeps; the app is not on Google Play
    static void askBattery(Activity a) {
        if (!start(a, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + a.getPackageName())))
                && !start(a, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) openAppSettings(a);
    }

    static void openAppSettings(Activity a) {
        start(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
    }

    private static boolean start(Activity a, Intent intent) {
        try {
            a.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
