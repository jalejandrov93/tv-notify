package dev.alejandro.tvnotify;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;


/** Foreground service that keeps the LAN receiver alive and shows its notices. */
public class LanService extends Service {
    public static final String CHANNEL_ID = "lan";
    private static final int NOTIFICATION_ID = 1;
    private static final String TAG = "TVNotify";
    private static final int TIMEOUT_MS = 5000;

    private static final long RETRY_MS = 2000L;

    private static volatile LanServer.State sState = LanServer.State.STOPPED;
    private static Runnable sStateListener; // main thread only

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private LanServer mServer;
    private PairedSenders mSenders;
    private NoticeGate mGate;
    private static volatile Pairing sPairing;

    /** The attempt of the visible pairing screen; null refuses every pairing message. */
    static void setPairing(Pairing pairing) {
        sPairing = pairing;
    }

    /** Runs on a worker thread of the server. */
    private LanRequest.Result handle(String method, String path, String body) {
        if ("POST".equals(method) && LanRequest.PATH_NOTIFY.equals(path)) return mGate.notify(body, System.currentTimeMillis());
        Pairing pairing = sPairing;
        if (!"POST".equals(method) || !path.startsWith("/pair/")) return LanRequest.handle(method, path, body);
        if (pairing == null) return LanRequest.Result.error(409, "pairing is not open");
        LanRequest.Result result = pairing.handle(path, body, SystemClock.elapsedRealtime());
        Pairing.Paired pc = pairing.paired();
        if (pc != null && !mSenders.add(pc)) return LanRequest.Result.error(500, "cannot store the pairing");
        return result;
    }

    static LanServer.State state() {
        return sState;
    }

    /** Calls [listener] on the main thread when the state changes; null stops it. Call from the main thread. */
    static void setStateListener(Runnable listener) {
        sStateListener = listener;
    }

    public static void start(Context context) {
        Intent intent = new Intent(context, LanService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        mSenders = PairedSenders.get(this);
        mGate = new NoticeGate(mSenders, mSenders.seen(), mSenders);
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
        mServer = new LanServer(LanRequest.PORT, TIMEOUT_MS, RETRY_MS, this::handle,
                payload -> mMainHandler.post(() -> BannerManager.getInstance(this).showBanner(payload, null)),
                state -> mMainHandler.post(() -> onState(state)));
        mServer.start();
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        return START_STICKY;
    }

    @Override // android.app.Service
    public void onDestroy() {
        mServer.stop();
        mServer = null;
        publish(LanServer.State.STOPPED);
        stopForeground(true);
        super.onDestroy();
    }

    private void onState(LanServer.State state) {
        if (mServer == null) return; // destroyed: a newer service may already be reporting
        publish(state);
        NotificationManager manager = (NotificationManager) getSystemService("notification");
        if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification());
    }

    private static void publish(LanServer.State state) {
        Log.i(TAG, "LAN server: " + state);
        sState = state;
        if (sStateListener != null) sStateListener.run();
    }

    /** What to tell the person about the receiver. */
    static int stateText() {
        if (sState == LanServer.State.PORT_BUSY) return R.string.lan_port_busy;
        return sState == LanServer.State.LISTENING ? R.string.lan_notification_text : R.string.lan_stopped;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationManager manager = (NotificationManager) getSystemService("notification");
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getString(R.string.lan_channel_name), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.lan_channel_description));
        manager.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        return builder
                .setSmallIcon(R.drawable.ic_status)
                .setContentTitle(getString(R.string.lan_notification_title))
                .setContentText(getString(stateText()))
                .setOngoing(true)
                .build();
    }
}
