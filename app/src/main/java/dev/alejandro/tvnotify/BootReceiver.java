package dev.alejandro.tvnotify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "TVNotify";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        try {
            LanService.start(context);
        } catch (Exception e) {
            Log.w(TAG, "Cannot start LanService after boot (" + e.getMessage() + ")");
        }
    }
}
