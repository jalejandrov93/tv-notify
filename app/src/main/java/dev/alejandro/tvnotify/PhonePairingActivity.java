package dev.alejandro.tvnotify;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.firebase.messaging.FirebaseMessaging;

/** Pairs one PC over Wi-Fi. The phone listens only while this screen is visible, and never takes notices there. */
public class PhonePairingActivity extends PhoneActivity {
    private static final long POLL_MS = 250L;
    private static final String WIFI = "(wlan|swlan|ap|eth).*";

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mPoll = this::poll;
    private LanServer mServer;
    private Router mRouter;
    private Pairing mPairing; // null until Google gives the phone its address
    private boolean mTokenFailed;
    private boolean mVisible;
    private boolean mConfirmed;
    private String mShown = "";

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (!NotifyApp.pushConfigured()) finish();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (isFinishing()) return;
        mVisible = true;
        begin();
    }

    @Override
    protected void onStop() {
        mVisible = false;
        end();
        super.onStop();
    }

    private void begin() {
        end();
        mShown = "";
        mConfirmed = false;
        mTokenFailed = false;
        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(this, task -> {
            if (!mVisible || mPairing != null) return;
            if (task.isSuccessful() && task.getResult() != null) listen(task.getResult());
            else mTokenFailed = true;
        });
        poll();
    }

    private void listen(String token) {
        PairedSenders senders = PairedSenders.get(this);
        senders.setToken(token);
        mPairing = new Pairing(senders.deviceId(), Brand.deviceName(this), "phone", SystemClock.elapsedRealtime(), token);
        Router router = mRouter = new Router(null, pc -> {
            if (!senders.add(pc)) return false;
            senders.setTokenGiven(pc.id, token);
            return true;
        });
        router.open(mPairing);
        mServer = new LanServer(LanRequest.PORT, 5_000, 1_000L,
                (method, path, body) -> router.handle(method, path, body, System.currentTimeMillis(), SystemClock.elapsedRealtime()),
                payload -> { }, null);
        mServer.start();
    }

    private void end() {
        mHandler.removeCallbacks(mPoll);
        if (mPairing != null) {
            mPairing.cancel();
            mRouter.close(mPairing);
        }
        if (mServer != null) mServer.stop();
        mPairing = null;
        mServer = null;
    }

    private void poll() {
        if (mTokenFailed) {
            show("token failed", R.string.pair_phone_no_token, null, 0, R.string.pair_phone_no_token_text);
            return;
        }
        if (mPairing == null) {
            show("token", R.string.pair_phone_token, null, 0, R.string.pair_phone_token_text);
        } else if (mPairing.stored()) {
            show("done", R.string.pair_done, mPairing.paired().name, 28, R.string.pair_phone_done_text);
            return;
        } else if (mPairing.closed(SystemClock.elapsedRealtime())) {
            show("closed", R.string.pair_closed, null, 0, R.string.pair_closed_text);
            return;
        } else if (mPairing.code() != null) {
            String code = mPairing.code();
            String big = code.substring(0, 3) + " " + code.substring(3);
            if (mConfirmed) show("confirmed", R.string.pair_confirmed, big, 52, R.string.pair_confirmed_text);
            else show("code", R.string.pair_compare, big, 52, R.string.pair_compare_text);
        } else {
            String address = MainActivity.findLanAddress(WIFI);
            if (address == null) show("no wifi", R.string.pair_phone_no_wifi, null, 0, R.string.pair_phone_no_wifi_text);
            else show("waiting " + address, R.string.main_pair, "notify pair " + address, 20, R.string.pair_phone_text);
        }
        mHandler.postDelayed(mPoll, POLL_MS);
    }

    private void show(String state, int title, String big, int size, int text) {
        if (state.equals(mShown)) return;
        mShown = state;
        clear(getColor(R.color.phone_background), !night());
        content.addView(backBar(getString(R.string.main_pair), getColor(R.color.phone_text)));
        if (title != R.string.main_pair) {
            TextView heading = text(getString(title), 24, 600, getColor(R.color.phone_text));
            heading(heading);
            heading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            content.addView(heading, block(8));
        }
        TextView explain = soft(getString(text), 16);
        content.addView(explain, block(8));
        if (big != null) {
            LinearLayout frame = card();
            TextView value = text(big, size, 600, getColor(R.color.phone_text));
            value.setGravity(Gravity.CENTER);
            value.setPadding(0, dp(12), 0, dp(12));
            if (size > 40) value.setLetterSpacing(-0.02f);
            frame.addView(value);
            content.addView(frame, block(24));
        }
        if (state.equals("code")) {
            addFooter(mainButton(R.string.pair_yes, view -> {
                mPairing.confirm();
                mConfirmed = true;
            }), plainButton(R.string.pair_no, view -> mPairing.cancel()));
        } else if (state.equals("done")) {
            addFooter(mainButton(R.string.pair_ready, view -> finish()));
        } else if (state.equals("closed") || state.equals("token failed")) {
            addFooter(mainButton(R.string.pair_retry, view -> begin()));
        }
    }
}
