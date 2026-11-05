package dev.alejandro.tvnotify;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.WindowManager;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class BannerManager {
    private static final String TAG = "TVNotify";
    private static volatile BannerManager sInstance;
    private final List<Runnable> mActiveCallbacks = new ArrayList();
    private final Context mContext;
    private GlassBannerView mCurrentBannerView;
    private Runnable mDismissRunnable;
    private final Handler mMainHandler;
    private final WindowManager mWindowManager;

    private BannerManager(Context context) {
        Context applicationContext = context.getApplicationContext();
        this.mContext = applicationContext;
        this.mMainHandler = new Handler(Looper.getMainLooper());
        this.mWindowManager = (WindowManager) applicationContext.getSystemService("window");
    }

    public static BannerManager getInstance(Context context) {
        if (sInstance == null) {
            synchronized (BannerManager.class) {
                if (sInstance == null) {
                    sInstance = new BannerManager(context);
                }
            }
        }
        return sInstance;
    }

    public void showBanner(final NotificationPayload notificationPayload, final Runnable runnable) {
        String str;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            this.mMainHandler.post(new Runnable() {
                @Override // java.lang.Runnable
                public void run() {
                    BannerManager.this.showBanner(notificationPayload, runnable);
                }
            });
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this.mContext)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW not granted, falling back to Toast. Grant with: adb shell appops set dev.alejandro.tvnotify SYSTEM_ALERT_WINDOW allow");
            StringBuilder sb = new StringBuilder();
            sb.append(notificationPayload.getTitle());
            if (notificationPayload.getText().isEmpty()) {
                str = "";
            } else {
                str = ": " + notificationPayload.getText();
            }
            sb.append(str);
            Toast.makeText(this.mContext, sb.toString(), 1).show();
            if (runnable != null) {
                this.mMainHandler.postDelayed(runnable, 3500L);
                return;
            }
            return;
        }
        if (runnable != null) {
            this.mActiveCallbacks.add(runnable);
        }
        Runnable runnable2 = this.mDismissRunnable;
        if (runnable2 != null) {
            this.mMainHandler.removeCallbacks(runnable2);
            this.mDismissRunnable = null;
        }
        GlassBannerView glassBannerView = this.mCurrentBannerView;
        if (glassBannerView != null && glassBannerView.isAttachedToWindow()) {
            this.mCurrentBannerView.updatePayload(notificationPayload);
        } else {
            GlassBannerView glassBannerView2 = new GlassBannerView(this.mContext);
            this.mCurrentBannerView = glassBannerView2;
            glassBannerView2.bindPayload(notificationPayload);
            glassBannerView2.setOnExpired(new Runnable() { // the border running out closes it, no second timer to drift from
                @Override
                public void run() {
                    BannerManager.this.dismissCurrentBanner();
                }
            });
            try {
                this.mWindowManager.addView(this.mCurrentBannerView, createLayoutParams());
                this.mCurrentBannerView.startEntranceAnimation();
            } catch (Exception e) {
                Log.e(TAG, "Failed to attach overlay window to WindowManager", e);
                this.mCurrentBannerView = null;
                notifyCallbacks();
                return;
            }
        }
        Runnable runnable3 = new Runnable() {
            @Override // java.lang.Runnable
            public void run() {
                BannerManager.this.dismissCurrentBanner();
            }
        };
        this.mDismissRunnable = runnable3;
        this.mMainHandler.postDelayed(runnable3, ((long) notificationPayload.getSeconds()) * 1000);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void dismissCurrentBanner() {
        final GlassBannerView glassBannerView = this.mCurrentBannerView;
        if (glassBannerView == null) {
            notifyCallbacks();
        } else {
            this.mCurrentBannerView = null;
            glassBannerView.startExitAnimation(new Runnable() {
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        if (glassBannerView.isAttachedToWindow()) {
                            BannerManager.this.mWindowManager.removeViewImmediate(glassBannerView);
                        }
                    } catch (Exception e) {
                        Log.w(BannerManager.TAG, "Error removing overlay window", e);
                    }
                    BannerManager.this.notifyCallbacks();
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void notifyCallbacks() {
        ArrayList arrayList;
        synchronized (this.mActiveCallbacks) {
            arrayList = new ArrayList(this.mActiveCallbacks);
            this.mActiveCallbacks.clear();
        }
        Iterator it = arrayList.iterator();
        while (it.hasNext()) {
            try {
                ((Runnable) it.next()).run();
            } catch (Throwable th) {
                Log.w(TAG, "Error executing dismiss callback", th);
            }
        }
    }

    private WindowManager.LayoutParams createLayoutParams() {
        WindowManager.LayoutParams layoutParams = new WindowManager.LayoutParams(-2, -2, Build.VERSION.SDK_INT >= 26 ? 2038 : 2003, 16777240, -3);
        layoutParams.gravity = 49;
        layoutParams.x = 0;
        layoutParams.y = 0; // the eyebrow hangs from the top edge of the screen
        return layoutParams;
    }
}
