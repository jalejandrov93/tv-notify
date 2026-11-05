package dev.alejandro.tvnotify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class NotifyReceiver extends BroadcastReceiver {
    public static final String ACTION_NOTIFY = "dev.alejandro.tvnotify.NOTIFY";
    private static final String TAG = "TVNotify";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        Intent intent2 = new Intent(context, (Class<?>) BannerService.class);
        intent2.putExtras(intent);
        try {
            context.startService(intent2);
        } catch (Exception e) {
            Log.w(TAG, "Cannot start BannerService directly (" + e.getMessage() + "), using goAsync fallback");
            final BroadcastReceiver.PendingResult pendingResultGoAsync = goAsync();
            BannerManager.getInstance(context).showBanner(NotificationPayload.fromIntent(intent), new Runnable() {
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        pendingResultGoAsync.finish();
                    } catch (Exception unused) {
                    }
                }
            });
        }
    }
}
