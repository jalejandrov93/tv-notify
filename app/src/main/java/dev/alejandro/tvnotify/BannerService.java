package dev.alejandro.tvnotify;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

public class BannerService extends Service {
    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, final int i2) {
        if (intent == null) {
            stopSelf(i2);
            return 2;
        }
        BannerManager.getInstance(this).showBanner(NotificationPayload.fromIntent(intent), new Runnable() {
            @Override // java.lang.Runnable
            public void run() {
                BannerService.this.stopSelf(i2);
            }
        });
        return 2;
    }
}
