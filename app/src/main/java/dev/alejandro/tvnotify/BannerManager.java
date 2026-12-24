package dev.alejandro.tvnotify;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class BannerManager {
    private static final String TAG = "TVNotify";
    private static volatile BannerManager sInstance;
    private final List<Runnable> mActiveCallbacks = new ArrayList<>();
    private final Context mContext;
    private PeekBannerView mCurrentBannerView;
    private boolean mLeaving;
    private NotificationPayload mWaiting; // arrived while the previous banner was leaving; the latest wins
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
        if (this.mLeaving) {
            this.mWaiting = notificationPayload;
            return;
        }
        present(notificationPayload);
    }

    private void present(NotificationPayload payload) {
        if (mDismissRunnable != null) {
            mMainHandler.removeCallbacks(mDismissRunnable);
            mDismissRunnable = null;
        }
        if (mCurrentBannerView != null && mCurrentBannerView.isAttachedToWindow()) {
            mCurrentBannerView.updatePayload(payload);
        } else {
            mCurrentBannerView = new PeekBannerView(mContext);
            mCurrentBannerView.bindPayload(payload);
            try {
                mWindowManager.addView(mCurrentBannerView, createLayoutParams());
            } catch (Exception e) {
                Log.e(TAG, "Failed to attach overlay window to WindowManager", e);
                mCurrentBannerView = null;
                run(takeCallbacks());
                return;
            }
        }
        // The only timer that closes the banner: the view never decides, so it also works with animations off.
        mDismissRunnable = this::dismissCurrentBanner;
        mMainHandler.postDelayed(mDismissRunnable, payload.getSeconds() * 1000L);
    }

    private void dismissCurrentBanner() {
        mDismissRunnable = null;
        final PeekBannerView leaving = mCurrentBannerView;
        final List<Runnable> callbacks = takeCallbacks(); // those of a banner that arrives from now on must wait for it
        if (leaving == null) {
            run(callbacks);
            return;
        }
        mCurrentBannerView = null;
        mLeaving = true;
        mMainHandler.postDelayed(() -> {
            try {
                if (leaving.isAttachedToWindow()) {
                    mWindowManager.removeViewImmediate(leaving);
                }
            } catch (Exception e) {
                Log.w(TAG, "Error removing overlay window", e);
            }
            mLeaving = false;
            NotificationPayload next = mWaiting;
            mWaiting = null;
            if (next != null) {
                present(next);
            }
            run(callbacks);
        }, leaving.startExitAnimation());
    }

    private List<Runnable> takeCallbacks() {
        List<Runnable> callbacks = new ArrayList<>(mActiveCallbacks);
        mActiveCallbacks.clear();
        return callbacks;
    }

    private static void run(List<Runnable> callbacks) {
        for (Runnable callback : callbacks) {
            try {
                callback.run();
            } catch (Throwable th) {
                Log.w(TAG, "Error executing dismiss callback", th);
            }
        }
    }

    private WindowManager.LayoutParams createLayoutParams() {
        WindowManager.LayoutParams layoutParams = new WindowManager.LayoutParams(-2, -2, Build.VERSION.SDK_INT >= 26 ? 2038 : 2003, 16777240, -3);
        layoutParams.gravity = Gravity.BOTTOM | Gravity.RIGHT;
        layoutParams.x = 0;
        layoutParams.y = Math.round(36 * mContext.getResources().getDisplayMetrics().density);
        layoutParams.setTitle("Notify");
        return layoutParams;
    }
}
