package dev.alejandro.tvnotify;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/** The app's one screen: its state on the left, four sample banners to try with the remote on the right. */
public class MainActivity extends Activity {
    private static final String TAG = "TVNotify";
    private TextView mStateView;
    private TextView mLanView;
    private TextView mHelpView;
    private DotGridView mGrid;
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

        FrameLayout root = new FrameLayout(this);
        mGrid = new DotGridView(this);
        root.addView(mGrid, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.HORIZONTAL);
        page.setGravity(Gravity.CENTER_VERTICAL);
        page.setPadding(dp(58), dp(150), dp(58), dp(36)); // the top stays free for the sample banner
        page.setClipChildren(false); // the focused row grows past its bounds
        page.setClipToPadding(false);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        page.addView(buildState(), new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout samples = buildSamples();
        LinearLayout.LayoutParams samplesParams = new LinearLayout.LayoutParams(0, -2, 1.15f);
        samplesParams.leftMargin = dp(48);
        page.addView(samples, samplesParams);

        setContentView(root);
        samples.post(() -> samples.getChildAt(0).requestFocus());
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean ready = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        mStateView.setText(ready ? R.string.main_ready : R.string.main_not_ready);
        mStateView.setTextColor(ready ? NotificationPayload.COLOR_OK : NotificationPayload.COLOR_WARN);
        mHelpView.setText(ready ? R.string.main_help : R.string.main_grant);
        mHelpView.setTypeface(ready ? Nothing.grotesk(this) : Nothing.mono(this, false));
        mHelpView.setTextSize(2, ready ? 19f : 15f);
        String lan = findLanAddress();
        mLanView.setText(lan == null ? getString(R.string.main_lan_unavailable) : getString(R.string.main_lan, lan));
    }

    private LinearLayout buildState() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setTypeface(Nothing.doto(this));
        Nothing.weight(title, 800);
        title.setTextSize(2, 64f);
        title.setTextColor(Nothing.DISPLAY);
        title.setLetterSpacing(-0.04f);
        title.setIncludeFontPadding(false);
        title.setMaxLines(1);
        title.setText(R.string.main_title);
        column.addView(title);
        mStateView = addLine(column, 18, 600);
        mLanView = addLine(column, 14, 400);
        mHelpView = addLine(column, 14, 400);
        return column;
    }

    private TextView addLine(LinearLayout column, int top, int weight) {
        TextView line = new TextView(this);
        line.setTypeface(Nothing.grotesk(this));
        Nothing.weight(line, weight);
        line.setTextSize(2, 19f);
        line.setTextColor(0xFFC6D6D0);
        line.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        column.addView(line, params);
        return line;
    }

    private LinearLayout buildSamples() {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setClipChildren(false);
        addSample(rows, "ok", R.string.sample_ok, R.string.sample_ok_hint, R.string.sample_ok_title, R.string.sample_ok_text);
        addSample(rows, "warn", R.string.sample_warn, R.string.sample_warn_hint, R.string.sample_warn_title, R.string.sample_warn_text);
        addSample(rows, "error", R.string.sample_error, R.string.sample_error_hint, R.string.sample_error_title, R.string.sample_error_text);
        addSample(rows, "info", R.string.sample_info, R.string.sample_info_hint, R.string.sample_info_title, R.string.sample_info_text);
        return rows;
    }

    private void addSample(LinearLayout rows, String level, int name, int hint, int title, int text) {
        SampleRowView row = new SampleRowView(this, level, getString(name), getString(hint));
        row.setOnFocused(() -> {
            int[] at = new int[2];
            int[] origin = new int[2];
            row.getLocationInWindow(at);
            mGrid.getLocationInWindow(origin);
            mGrid.ripple(at[0] - origin[0] + row.getWidth() / 2f, at[1] - origin[1] + row.getHeight() / 2f);
        });
        row.setOnClickListener(view -> BannerManager.getInstance(this).showBanner(
                new NotificationPayload(getString(title), getString(text), level, 6, "TV Notify"), null));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(74));
        if (rows.getChildCount() > 0) params.topMargin = dp(12);
        rows.addView(row, params);
    }

    private int dp(float value) {
        return Math.round(value * mDensity);
    }

    private static String findLanAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                if (!networkInterface.isUp() || networkInterface.isLoopback()) {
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
