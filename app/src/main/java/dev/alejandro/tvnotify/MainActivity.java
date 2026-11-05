package dev.alejandro.tvnotify;

import android.app.Activity;
import android.graphics.Typeface;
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

public class MainActivity extends Activity {
    private static final String TAG = "TVNotify";
    private TextView mPermStatusView;

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        try {
            LanService.start(this);
        } catch (Exception e) {
            Log.w(TAG, "Cannot start LanService (" + e.getMessage() + ")");
        }
        float f = getResources().getDisplayMetrics().density;
        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setBackgroundColor(-15986662);
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        frameLayout.addView(scrollView, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(1);
        int iDp = dp(f, 48.0f);
        int iDp2 = dp(f, 36.0f);
        linearLayout.setPadding(iDp, iDp2, iDp, iDp2);
        scrollView.addView(linearLayout, new FrameLayout.LayoutParams(dp(f, 680.0f), -2, 17));
        TextView textView = new TextView(this);
        textView.setText(getString(R.string.main_title));
        textView.setTextSize(2, 30.0f);
        textView.setTextColor(-1);
        textView.setTypeface(Typeface.create("sans-serif-medium", 0));
        textView.setGravity(1);
        linearLayout.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(getString(R.string.main_subtitle));
        textView2.setTextSize(2, 15.0f);
        textView2.setTextColor(-1711276033);
        textView2.setTypeface(Typeface.create("sans-serif", 0));
        textView2.setGravity(1);
        textView2.setPadding(0, dp(f, 4.0f), 0, dp(f, 20.0f));
        linearLayout.addView(textView2);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setPadding(dp(f, 24.0f), dp(f, 20.0f), dp(f, 24.0f), dp(f, 20.0f));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(0);
        gradientDrawable.setCornerRadius(dp(f, 20.0f));
        gradientDrawable.setColor(452984831);
        gradientDrawable.setStroke(dp(f, 1.0f), 872415231);
        linearLayout2.setBackground(gradientDrawable);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.bottomMargin = dp(f, 24.0f);
        linearLayout.addView(linearLayout2, layoutParams);
        TextView textView3 = new TextView(this);
        textView3.setText(getString(R.string.main_desc));
        textView3.setTextSize(2, 15.0f);
        textView3.setTextColor(-855638017);
        textView3.setLineSpacing(dp(f, 3.0f), 1.0f);
        textView3.setPadding(0, 0, 0, dp(f, 16.0f));
        linearLayout2.addView(textView3);
        TextView textView4 = new TextView(this);
        textView4.setText(getString(R.string.main_adb_label));
        textView4.setTextSize(2, 13.0f);
        textView4.setTextColor(-2130706433);
        textView4.setTypeface(Typeface.DEFAULT_BOLD);
        textView4.setPadding(0, 0, 0, dp(f, 6.0f));
        linearLayout2.addView(textView4);
        TextView textView5 = new TextView(this);
        textView5.setText(getString(R.string.main_adb_command));
        textView5.setTextSize(2, 13.0f);
        textView5.setTextColor(NotificationPayload.COLOR_OK);
        textView5.setTypeface(Typeface.MONOSPACE);
        textView5.setPadding(dp(f, 14.0f), dp(f, 10.0f), dp(f, 14.0f), dp(f, 10.0f));
        GradientDrawable gradientDrawable2 = new GradientDrawable();
        gradientDrawable2.setShape(0);
        gradientDrawable2.setCornerRadius(dp(f, 10.0f));
        gradientDrawable2.setColor(1291845632);
        gradientDrawable2.setStroke(dp(f, 1.0f), 654311423);
        textView5.setBackground(gradientDrawable2);
        linearLayout2.addView(textView5);
        TextView textViewLan = new TextView(this);
        String lanAddress = findLanAddress();
        if (lanAddress == null) {
            textViewLan.setText(getString(R.string.main_lan_unavailable));
        } else {
            textViewLan.setText(getString(R.string.main_lan_endpoint, lanAddress));
        }
        textViewLan.setTextSize(2, 14.0f);
        textViewLan.setTextColor(NotificationPayload.COLOR_INFO);
        textViewLan.setTypeface(Typeface.MONOSPACE);
        textViewLan.setPadding(0, dp(f, 12.0f), 0, 0);
        linearLayout2.addView(textViewLan);
        TextView textView6 = new TextView(this);
        this.mPermStatusView = textView6;
        textView6.setTextSize(2, 13.0f);
        this.mPermStatusView.setPadding(0, dp(f, 14.0f), 0, 0);
        linearLayout2.addView(this.mPermStatusView);
        final Button button = new Button(this);
        button.setText(getString(R.string.main_btn_test));
        button.setTextSize(2, 16.0f);
        button.setTextColor(-1);
        button.setTypeface(Typeface.create("sans-serif-medium", 0));
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        final GradientDrawable gradientDrawable3 = new GradientDrawable();
        gradientDrawable3.setShape(0);
        gradientDrawable3.setCornerRadius(dp(f, 16.0f));
        gradientDrawable3.setColor(856327423);
        gradientDrawable3.setStroke(dp(f, 1.5f), NotificationPayload.COLOR_INFO);
        final GradientDrawable gradientDrawable4 = new GradientDrawable();
        gradientDrawable4.setShape(0);
        gradientDrawable4.setCornerRadius(dp(f, 16.0f));
        gradientDrawable4.setColor(NotificationPayload.COLOR_INFO);
        gradientDrawable4.setStroke(dp(f, 2.0f), -1);
        button.setBackground(gradientDrawable3);
        button.setPadding(dp(f, 32.0f), dp(f, 12.0f), dp(f, 32.0f), dp(f, 12.0f));
        button.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override // android.view.View.OnFocusChangeListener
            public void onFocusChange(View view, boolean z) {
                if (z) {
                    button.setBackground(gradientDrawable4);
                    button.animate().scaleX(1.06f).scaleY(1.06f).setDuration(150L).start();
                } else {
                    button.setBackground(gradientDrawable3);
                    button.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150L).start();
                }
            }
        });
        button.setOnClickListener(new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                BannerManager.getInstance(MainActivity.this).showBanner(new NotificationPayload(MainActivity.this.getString(R.string.test_banner_title), MainActivity.this.getString(R.string.test_banner_text), "ok", 6, "TV Notify"), null);
            }
        });
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams2.gravity = 1;
        linearLayout.addView(button, layoutParams2);
        setContentView(frameLayout);
        button.post(new Runnable() {
            @Override // java.lang.Runnable
            public void run() {
                button.requestFocus();
            }
        });
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        updatePermissionStatus();
    }

    private void updatePermissionStatus() {
        if (this.mPermStatusView == null) {
            return;
        }
        if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) {
            this.mPermStatusView.setText("● " + getString(R.string.perm_granted));
            this.mPermStatusView.setTextColor(NotificationPayload.COLOR_OK);
            return;
        }
        this.mPermStatusView.setText("▲ " + getString(R.string.perm_missing));
        this.mPermStatusView.setTextColor(NotificationPayload.COLOR_WARN);
    }

    private int dp(float f, float f2) {
        return Math.round(f2 * f);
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
