package dev.alejandro.tvnotify;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/** The app's one screen: its state on the left, four sample notices to try with the remote on the right. */
public class MainActivity extends Activity {
    private static final String TAG = "TVNotify";
    private TextView mStateView;
    private TextView mLanView;
    private TextView mHelpView;
    private TextView mAllow;
    private LinearLayout mSamples;
    private boolean mNoOverlayScreen; // opening it failed, so home shows the adb command instead
    private float mDensity;

    @Override
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        try {
            LanService.start(this);
        } catch (Exception e) {
            Log.w(TAG, "Cannot start LanService (" + e.getMessage() + ")");
        }
        mDensity = getResources().getDisplayMetrics().density;

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.HORIZONTAL);
        page.setBackgroundColor(Brand.INK);
        page.setPadding(dp(58), dp(54), dp(58), dp(36)); // the bottom right corner stays free for the notice
        page.addView(buildState(), new LinearLayout.LayoutParams(0, -1, 1f));
        mSamples = buildSamples();
        LinearLayout.LayoutParams samplesParams = new LinearLayout.LayoutParams(0, -2, 1.1f);
        samplesParams.leftMargin = dp(48);
        page.addView(mSamples, samplesParams);

        setContentView(page);
        mSamples.post(() -> (mAllow.getVisibility() == View.VISIBLE ? mAllow : mSamples.getChildAt(0)).requestFocus());
    }

    @Override
    protected void onResume() {
        super.onResume();
        LanService.setStateListener(this::refresh);
        refresh();
    }

    @Override
    protected void onPause() {
        LanService.setStateListener(null);
        super.onPause();
    }

    private void refresh() {
        boolean ready = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        boolean canAsk = !ready && !mNoOverlayScreen && overlaySettings().resolveActivity(getPackageManager()) != null;
        mStateView.setText(ready ? R.string.main_ready : R.string.main_not_ready);
        mStateView.setTextColor(ready ? Brand.PAPER : Brand.WARNING);
        if (!canAsk && mAllow.isFocused()) mSamples.getChildAt(0).requestFocus();
        mAllow.setVisibility(canAsk ? View.VISIBLE : View.GONE);
        PairedSenders senders = PairedSenders.get(this);
        if (ready) mHelpView.setText(!senders.onlyPaired() ? getString(R.string.main_open) : senders.names().isEmpty()
                ? getString(R.string.main_no_pc) : getString(R.string.main_paired, TextUtils.join(", ", senders.names())));
        else if (!canAsk) mHelpView.setText(getString(R.string.main_allow_adb) + "\n" + getString(R.string.main_grant));
        mHelpView.setVisibility(canAsk ? View.GONE : View.VISIBLE);
        String lan = findLanAddress();
        if (LanService.state() != LanServer.State.LISTENING) mLanView.setText(LanService.stateText());
        else mLanView.setText(lan == null ? getString(R.string.main_lan_unavailable) : getString(R.string.main_lan, lan));
    }

    private Intent overlaySettings() {
        return new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
    }

    private void askForOverlay() {
        try {
            startActivity(overlaySettings());
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "This device has no overlay permission screen");
            mNoOverlayScreen = true;
            refresh();
        }
    }

    private LinearLayout buildState() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_mark);
        column.addView(mark, new LinearLayout.LayoutParams(dp(78), dp(80)));
        TextView title = new TextView(this);
        title.setTypeface(Brand.display(this));
        title.setTextSize(2, 56f);
        title.setTextColor(Brand.PAPER);
        title.setLetterSpacing(-0.03f);
        title.setIncludeFontPadding(false);
        title.setMaxLines(1);
        title.setText(R.string.main_title);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(22);
        column.addView(title, titleParams);
        mStateView = addLine(column, 14, 600, 20f, Brand.PAPER);
        mLanView = addLine(column, 8, 400, 18f, Brand.SAGE);
        mHelpView = addLine(column, 8, 400, 18f, Brand.SAGE);
        mAllow = Brand.button(this, R.string.main_allow, view -> askForOverlay());
        LinearLayout.LayoutParams allowParams = new LinearLayout.LayoutParams(-2, -2);
        allowParams.topMargin = dp(18);
        column.addView(mAllow, allowParams);
        LinearLayout.LayoutParams pairParams = new LinearLayout.LayoutParams(-2, -2);
        pairParams.topMargin = dp(18);
        column.addView(Brand.button(this, R.string.main_pair, view -> startActivity(new Intent(this, PairingActivity.class))), pairParams);
        column.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));
        addLine(column, 0, 500, 15f, Brand.MUTED).setText(R.string.main_by);
        return column;
    }

    private TextView addLine(LinearLayout column, int top, int weight, float size, int color) {
        TextView line = new TextView(this);
        line.setTypeface(Brand.geist(this));
        Brand.weight(line, weight);
        line.setTextSize(2, size);
        line.setTextColor(color);
        line.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        column.addView(line, params);
        return line;
    }

    private LinearLayout buildSamples() {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        addSample(rows, "ok", R.string.sample_ok, R.string.sample_ok_hint, R.string.sample_ok_title, R.string.sample_ok_text);
        addSample(rows, "warn", R.string.sample_warn, R.string.sample_warn_hint, R.string.sample_warn_title, R.string.sample_warn_text);
        addSample(rows, "error", R.string.sample_error, R.string.sample_error_hint, R.string.sample_error_title, R.string.sample_error_text);
        addSample(rows, "info", R.string.sample_info, R.string.sample_info_hint, R.string.sample_info_title, R.string.sample_info_text);
        return rows;
    }

    private void addSample(LinearLayout rows, String level, int name, int hint, int title, int text) {
        SampleRowView row = new SampleRowView(this, level, getString(name), getString(hint));
        row.setOnClickListener(view -> BannerManager.getInstance(this).showBanner(
                new NotificationPayload(getString(title), getString(text), level, 6, getString(R.string.app_name)), null));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(76));
        if (rows.getChildCount() > 0) params.topMargin = dp(12);
        rows.addView(row, params);
    }

    private int dp(float value) {
        return Math.round(value * mDensity);
    }

    static String findLanAddress() {
        return findLanAddress(".*");
    }

    /** The first IPv4 address of an interface whose name matches [names]. */
    static String findLanAddress(String names) {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                if (!networkInterface.isUp() || networkInterface.isLoopback() || !networkInterface.getName().matches(names)) {
                    continue;
                }
                Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Cannot resolve LAN address (" + e.getMessage() + ")");
        }
        return null;
    }
}
