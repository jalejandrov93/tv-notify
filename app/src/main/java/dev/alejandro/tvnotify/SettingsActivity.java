package dev.alejandro.tvnotify;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Permissions first, because the app opens here the first time; then the paired PCs, a test and About. */
public class SettingsActivity extends PhoneActivity {
    private boolean mSureToForget;
    private boolean mMainUsed; // the first thing still missing gets the main button

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        render();
    }

    private void render() {
        clear(getColor(R.color.phone_background), !night());
        mMainUsed = false;
        content.addView(backBar(getString(R.string.settings_title), getColor(R.color.phone_text)));

        section(getString(R.string.settings_permissions));
        permission(PhonePermissions.notifications(this), R.string.permission_notifications, R.string.permission_notifications_text,
                view -> PhonePermissions.askNotifications(this));
        permission(PhonePermissions.battery(this), R.string.permission_battery, R.string.permission_battery_text,
                view -> PhonePermissions.askBattery(this));
        LinearLayout autostart = item(getString(R.string.permission_autostart), getString(R.string.permission_autostart_text));
        autostart.addView(plainButton(R.string.permission_settings, view -> PhonePermissions.openAppSettings(this)), under(12));

        section(getString(R.string.settings_pcs));
        if (!NotifyApp.pushConfigured()) {
            item(getString(R.string.alert_push), getString(R.string.alert_push_text));
        } else {
            List<String> names = PairedSenders.get(this).names();
            LinearLayout pcs = card();
            for (String name : names) pcs.addView(text(name, 16, 600, getColor(R.color.phone_text)), under(2));
            if (names.isEmpty()) pcs.addView(soft(getString(R.string.settings_no_pcs), 14));
            View.OnClickListener pair = view -> startActivity(new Intent(this, PhonePairingActivity.class));
            pcs.addView(names.isEmpty() ? nextButton(R.string.main_pair, pair) : plainButton(R.string.main_pair, pair), under(12));
            if (!names.isEmpty()) pcs.addView(plainButton(mSureToForget ? R.string.pair_forget_sure : R.string.pair_forget, view -> forget()), under(8));
            content.addView(pcs, block(8));
        }

        section(getString(R.string.settings_test));
        item(null, getString(R.string.settings_test_text)).addView(plainButton(R.string.home_test, view -> HomeActivity.sendTest(this)), under(12));

        section(getString(R.string.settings_about));
        content.addView(soft(getString(R.string.settings_version, BuildConfig.VERSION_NAME), 14), block(8));
        content.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(24)));
    }

    private View nextButton(int text, View.OnClickListener action) {
        if (mMainUsed) return plainButton(text, action);
        mMainUsed = true;
        return mainButton(text, action);
    }

    private void permission(boolean on, int title, int text, View.OnClickListener ask) {
        LinearLayout card = card();
        String level = on ? "ok" : "warn";
        card.addView(status(level, getString(on ? R.string.permission_on : R.string.permission_off), levelColor(level)));
        card.addView(text(getString(title), 16, 600, getColor(R.color.phone_text)), under(6));
        card.addView(soft(getString(text), 14), under(4));
        if (!on) card.addView(nextButton(R.string.permission_allow, ask), under(12));
        content.addView(card, block(8));
    }

    private LinearLayout item(String title, String text) {
        LinearLayout card = card();
        if (title != null) card.addView(text(title, 16, 600, getColor(R.color.phone_text)));
        TextView body = soft(text, 14);
        card.addView(body, under(title == null ? 0 : 4));
        content.addView(card, block(8));
        return card;
    }

    private void forget() {
        if (mSureToForget) PairedSenders.get(this).forgetAll();
        mSureToForget = !mSureToForget;
        render();
    }
}
