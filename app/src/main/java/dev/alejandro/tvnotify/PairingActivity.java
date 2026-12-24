package dev.alejandro.tvnotify;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pairs one PC. The device answers pairing messages only while this screen is visible. */
public class PairingActivity extends Activity {
    private static final long POLL_MS = 250L;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mPoll = this::poll;
    private Pairing mPairing;
    private Router mRouter;
    private String mShown = "";
    private boolean mSureToForget;
    private TextView mTitle;
    private TextView mBig;
    private TextView mText;
    private LinearLayout mButtons;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Brand.INK);
        page.setPadding(Brand.dp(this, 58), Brand.dp(this, 54), Brand.dp(this, 58), Brand.dp(this, 36));
        mTitle = line(page, 0, 30f, Brand.PAPER);
        mTitle.setTypeface(Brand.display(this));
        mBig = line(page, 34, 30f, Brand.PAPER);
        Brand.weight(mBig, 600);
        mText = line(page, 22, 20f, Brand.SAGE);
        mButtons = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = Brand.dp(this, 32);
        page.addView(mButtons, params);
        setContentView(page);
    }

    @Override
    protected void onStart() {
        super.onStart();
        open();
    }

    @Override
    protected void onStop() {
        mHandler.removeCallbacks(mPoll);
        endAttempt();
        super.onStop();
    }

    private void open() {
        endAttempt();
        mShown = "";
        mSureToForget = false;
        mPairing = new Pairing(PairedSenders.get(this).deviceId(), Brand.deviceName(this), "tv", SystemClock.elapsedRealtime());
        mHandler.removeCallbacks(mPoll);
        poll();
    }

    private void endAttempt() {
        if (mPairing == null) return;
        mPairing.cancel();
        if (mRouter != null) mRouter.close(mPairing);
        mRouter = null;
    }

    private void poll() {
        Router router = LanService.router();
        if (router != null && router != mRouter) { // the receiver just started, or restarted
            router.open(mPairing);
            mRouter = router;
        }
        String code = mPairing.code();
        if (mPairing.stored()) {
            show("done", getString(R.string.pair_done), mPairing.paired().name, 44f, getString(R.string.pair_done_text));
            return;
        }
        if (mPairing.closed(SystemClock.elapsedRealtime())) {
            show("closed", getString(R.string.pair_closed), "", 1f, getString(R.string.pair_closed_text));
            return;
        }
        if (code != null && !"confirmed".equals(mShown)) {
            show("code", getString(R.string.pair_compare), code.substring(0, 3) + " " + code.substring(3), 96f, getString(R.string.pair_compare_text));
        } else if (code == null) {
            String address = MainActivity.findLanAddress();
            show("waiting", getString(R.string.pair_title), address == null ? getString(R.string.main_lan_unavailable) : "notify pair " + address, 36f,
                    getString(R.string.pair_waiting_text));
        }
        mHandler.postDelayed(mPoll, POLL_MS);
    }

    private void show(String state, String title, String big, float size, String text) {
        if (state.equals(mShown)) return;
        mShown = state;
        mTitle.setText(title);
        mBig.setText(big);
        mBig.setTextSize(2, size);
        mBig.setVisibility(big.isEmpty() ? View.GONE : View.VISIBLE);
        mText.setText(text);
        mButtons.removeAllViews();
        if ("code".equals(state)) {
            button(R.string.pair_yes, view -> {
                mPairing.confirm();
                show("confirmed", getString(R.string.pair_confirmed), mBig.getText().toString(), 96f, getString(R.string.pair_confirmed_text));
            });
            button(R.string.pair_no, view -> mPairing.cancel());
        } else if ("closed".equals(state)) {
            button(R.string.pair_retry, view -> open());
            button(R.string.pair_back, view -> finish());
        } else {
            button("done".equals(state) ? R.string.pair_ready : R.string.pair_back, view -> finish());
            if ("waiting".equals(state) && !PairedSenders.get(this).names().isEmpty()) button(R.string.pair_forget, this::forget);
        }
        mButtons.getChildAt("code".equals(state) ? 1 : 0).requestFocus(); // a stray OK must not approve a code
    }

    private void forget(View view) {
        if (!mSureToForget) {
            mSureToForget = true;
            ((TextView) view).setText(R.string.pair_forget_sure);
            return;
        }
        PairedSenders.get(this).forgetAll();
        finish();
    }

    private void button(int text, View.OnClickListener action) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.rightMargin = Brand.dp(this, 14);
        mButtons.addView(Brand.button(this, text, action), params);
    }

    private TextView line(LinearLayout page, int top, float size, int color) {
        TextView view = new TextView(this);
        view.setTypeface(Brand.geist(this));
        view.setTextSize(2, size);
        view.setTextColor(color);
        view.setLineSpacing(Brand.dp(this, 4), 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = Brand.dp(this, top);
        page.addView(view, params);
        return view;
    }
}
