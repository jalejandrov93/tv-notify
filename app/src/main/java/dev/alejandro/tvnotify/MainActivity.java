package dev.alejandro.tvnotify;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/** The app's one screen, in the Nothing style: a Doto title, data rows with mono labels, one pill button. */
public class MainActivity extends Activity {
    private static final String TAG = "TVNotify";
    private TextView mPermStatusView;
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
        root.setBackgroundColor(Nothing.BLACK);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(96), dp(40), dp(96), dp(40));
        scroll.addView(page, new FrameLayout.LayoutParams(dp(900), -2));

        // Primary: the name, in dot-matrix. Tertiary: what it is, as a mono label above it.
        TextView kind = new TextView(this);
        Nothing.label(kind, 12f);
        kind.setText(getString(R.string.main_subtitle));
        page.addView(kind);
        TextView title = new TextView(this);
        title.setTypeface(Nothing.doto(this));
        Nothing.weight(title, 700);
        title.setTextSize(2, 64f);
        title.setTextColor(Nothing.DISPLAY);
        title.setLetterSpacing(-0.03f);
        title.setIncludeFontPadding(false);
        title.setPadding(0, dp(8), 0, dp(28));
        title.setText(getString(R.string.main_title));
        page.addView(title);

        // Secondary: the three facts a user needs, as label / value rows.
        String lan = findLanAddress();
        addRow(page, R.string.label_lan, lan == null ? getString(R.string.main_lan_unavailable) : getString(R.string.main_lan_endpoint, lan), Nothing.TEXT_PRIMARY);
        addRow(page, R.string.label_adb, getString(R.string.main_adb_command), Nothing.TEXT_SECONDARY);
        mPermStatusView = addRow(page, R.string.label_overlay, "", Nothing.TEXT_PRIMARY);

        final Button button = new Button(this);
        button.setText(getString(R.string.main_btn_test));
        button.setTypeface(Nothing.mono(this, true));
        button.setAllCaps(true);
        button.setLetterSpacing(0.08f);
        button.setTextSize(2, 14f);
        button.setStateListAnimator(null);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        final GradientDrawable idle = pill(Nothing.BLACK, Nothing.TEXT_DISABLED);
        final GradientDrawable focused = pill(Nothing.DISPLAY, Nothing.DISPLAY);
        button.setBackground(idle);
        button.setTextColor(Nothing.DISPLAY);
        button.setPadding(dp(40), dp(14), dp(40), dp(14));
        // Focus inverts the button (white fill, black ink): no glow, no scale.
        button.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                button.setBackground(hasFocus ? focused : idle);
                button.setTextColor(hasFocus ? Nothing.BLACK : Nothing.DISPLAY);
            }
        });
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                BannerManager.getInstance(MainActivity.this).showBanner(new NotificationPayload(
                        getString(R.string.test_banner_title), getString(R.string.test_banner_text), "ok", 6, "TV Notify"), null);
            }
        });
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-2, -2);
        buttonParams.topMargin = dp(36);
        page.addView(button, buttonParams);

        setContentView(root);
        button.post(new Runnable() {
            @Override
            public void run() {
                button.requestFocus();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionStatus();
    }

    /** One data row: a mono label on the left, the value on the right, a hairline underneath. Returns the value view. */
    private TextView addRow(LinearLayout page, int label, String value, int color) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(14), 0, dp(14));
        TextView name = new TextView(this);
        Nothing.label(name, 12f);
        name.setText(getString(label));
        row.addView(name, new LinearLayout.LayoutParams(dp(200), -2));
        TextView data = new TextView(this);
        data.setTypeface(Nothing.mono(this, false));
        data.setTextSize(2, 14f);
        data.setTextColor(color);
        data.setIncludeFontPadding(false);
        data.setLineSpacing(dp(3), 1f);
        data.setText(value);
        row.addView(data, new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(row, new LinearLayout.LayoutParams(-1, -2));
        View line = new View(this);
        line.setBackgroundColor(Nothing.BORDER);
        page.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        return data;
    }

    private GradientDrawable pill(int fill, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(999));
        drawable.setColor(fill);
        drawable.setStroke(Math.max(1, dp(1)), stroke);
        return drawable;
    }

    private void updatePermissionStatus() {
        if (mPermStatusView == null) {
            return;
        }
        if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) {
            mPermStatusView.setText(getString(R.string.perm_granted));
            mPermStatusView.setTextColor(NotificationPayload.COLOR_OK);
            return;
        }
        mPermStatusView.setText(getString(R.string.perm_missing));
        mPermStatusView.setTextColor(NotificationPayload.COLOR_WARN);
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
