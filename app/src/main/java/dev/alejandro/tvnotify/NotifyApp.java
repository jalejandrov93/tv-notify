package dev.alejandro.tvnotify;

import android.app.Application;
import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

/** One app for the TV and the phone. Only the phone starts Firebase. */
public class NotifyApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        if (isTv(this)) return;
        SystemNotifications.createChannels(this);
        if (!pushConfigured()) return;
        FirebaseApp.initializeApp(this, new FirebaseOptions.Builder()
                .setProjectId(BuildConfig.FCM_PROJECT)
                .setApplicationId(BuildConfig.FCM_APP_ID)
                .setApiKey(BuildConfig.FCM_API_KEY)
                .setGcmSenderId(BuildConfig.FCM_SENDER)
                .build());
    }

    static boolean isTv(Context c) {
        UiModeManager mode = c.getSystemService(UiModeManager.class);
        return mode != null && mode.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION
                || c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK);
    }

    /** False in a build made without the Firebase settings. */
    static boolean pushConfigured() {
        return !BuildConfig.FCM_APP_ID.isEmpty();
    }
}
