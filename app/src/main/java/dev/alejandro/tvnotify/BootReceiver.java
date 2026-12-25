package dev.alejandro.tvnotify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Starts the LAN receiver after the TV restarts and after the app is updated. */
public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "TVNotify";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        if (!NotifyApp.isTv(context)) return; // a phone never listens in the background
        try {
            LanService.start(context);
        } catch (Exception e) {
            Log.w(TAG, "Cannot start LanService after a restart or an update (" + e.getMessage() + ")");
        }
    }
}
