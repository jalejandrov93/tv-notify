package dev.alejandro.tvnotify;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.UUID;

/** The phone's home: what waits for an answer first, then every notice by day. */
public class HomeActivity extends PhoneActivity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (NotifyApp.isTv(this)) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        SharedPreferences prefs = getSharedPreferences("phone", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("welcomed", false)) {
            prefs.edit().putBoolean("welcomed", true).apply();
            startActivity(new Intent(this, SettingsActivity.class)); // the first time, permissions come first
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        NoticeInbox.get(this).setListener(() -> runOnUiThread(this::render));
    }

    @Override
    protected void onStop() {
        NoticeInbox.get(this).setListener(null);
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render(); // permissions and pairings may have changed on other screens
    }

    private void render() {
        clear(getColor(R.color.phone_background), !night());
        content.addView(header());
        NoticeHistory history = NoticeInbox.get(this).history();
        List<Notice> notices = history.all();
        Notice pending = history.pending(System.currentTimeMillis());
        if (pending != null) content.addView(pendingBlock(pending), block(8));
        View alert = alert(!notices.isEmpty());
        if (alert != null) content.addView(alert, block(12));
        if (notices.isEmpty()) {
            empty();
            return;
        }
        String day = "";
        for (Notice notice : notices) {
            if (pending != null && notice.id.equals(pending.id)) continue;
            String of = day(notice.at());
            if (!of.equals(day)) section(day = of);
            content.addView(row(notice), block(8));
        }
        content.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(20)));
    }

    private View header() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(dp(56));
        bar.setPadding(dp(16), 0, dp(4), 0);
        ImageView mark = new ImageView(this);
        mark.setImageResource(night() ? R.drawable.ic_mark : R.drawable.ic_mark_day);
        bar.addView(mark, new LinearLayout.LayoutParams(dp(25), dp(26)));
        TextView name = text(getString(R.string.app_name), 20, 600, getColor(R.color.phone_text));
        name.setPadding(dp(10), 0, 0, 0);
        heading(name);
        bar.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        bar.addView(iconButton(R.drawable.ic_settings, R.string.settings_title, getColor(R.color.phone_text),
                view -> startActivity(new Intent(this, SettingsActivity.class))), new LinearLayout.LayoutParams(dp(48), dp(48)));
        return bar;
    }

    private View pendingBlock(Notice notice) {
        FrameLayout block = new FrameLayout(this);
        block.setClipToOutline(true);
        makeButton(block, rounded(Brand.KEY, 12), 12, 0x2210130E, view -> startActivity(NoticeActivity.intent(this, notice.id)));
        LinearLayout column = column();
        column.setPadding(dp(18), dp(18), dp(18), dp(18));
        column.addView(status("warn", LevelMark.word("warn"), Brand.INK));
        TextView question = text(notice.title, 22, 600, Brand.INK);
        question.setPadding(0, 0, dp(52), 0);
        question.setMinHeight(dp(44));
        column.addView(question, under(8));
        String ago = DateUtils.getRelativeTimeSpanString(notice.at(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
        column.addView(text(notice.project.isEmpty() ? ago : notice.project + ", " + ago.substring(0, 1).toLowerCase() + ago.substring(1), 14, 400, Brand.INK), under(6));
        column.addView(inkButton(R.string.answer, view -> answer(notice)), under(14));
        block.addView(column);
        KeyView key = new KeyView(this, KeyView.Mood.AWAKE, 0xFFFFFFFF);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.TOP | Gravity.RIGHT);
        params.setMargins(0, dp(16), -dp(16), 0);
        block.addView(key, params);
        return block;
    }

    private void answer(Notice notice) {
        if (!ClaudeApp.open(this)) {
            android.widget.Toast.makeText(this, R.string.claude_failed, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        NoticeInbox.get(this).history().markOpened(notice.id);
        SystemNotifications.cancel(this, notice.id);
    }

    /** The most important thing that keeps notices from arriving or being seen, or null. */
    private View alert(boolean hasNotices) {
        PairedSenders senders = PairedSenders.get(this);
        if (!NotifyApp.pushConfigured()) return alert(R.string.alert_push, R.string.alert_push_text, 0, null);
        if (senders.tokenChanged()) return alert(R.string.alert_token, R.string.alert_token_text, R.string.main_pair, this::pair);
        if (hasNotices && senders.names().isEmpty()) return alert(R.string.alert_unpaired, R.string.home_unpaired_text, R.string.main_pair, this::pair);
        if (!PhonePermissions.notifications(this)) {
            return alert(R.string.alert_notifications, R.string.alert_notifications_text, R.string.alert_fix, () -> PhonePermissions.askNotifications(this));
        }
        if (!PhonePermissions.battery(this)) {
            return alert(R.string.alert_battery, R.string.alert_battery_text, R.string.alert_fix, () -> PhonePermissions.askBattery(this));
        }
        return null;
    }

    private View alert(int title, int text, int button, Runnable action) {
        LinearLayout card = card();
        card.addView(text(getString(title), 16, 600, getColor(R.color.phone_text)));
        card.addView(soft(getString(text), 14), under(4));
        if (action != null) card.addView(plainButton(button, view -> action.run()), under(12));
        return card;
    }

    private void pair() {
        startActivity(new Intent(this, PhonePairingActivity.class));
    }

    private void empty() {
        boolean paired = !PairedSenders.get(this).names().isEmpty();
        LinearLayout middle = column();
        middle.setGravity(Gravity.CENTER);
        middle.setPadding(dp(32), dp(24), dp(32), dp(24));
        middle.addView(new KeyView(this, KeyView.Mood.ASLEEP, Brand.KEY), new LinearLayout.LayoutParams(dp(84), dp(84)));
        TextView title = text(getString(R.string.home_empty), 20, 600, getColor(R.color.phone_text));
        title.setGravity(Gravity.CENTER);
        middle.addView(title, under(20));
        TextView hint = soft(getString(paired ? R.string.home_empty_text : R.string.home_unpaired_text), 14);
        hint.setGravity(Gravity.CENTER);
        middle.addView(hint, under(10));
        content.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1f));
        if (paired) addFooter(mainButton(R.string.home_test, view -> sendTest(this)));
        else if (NotifyApp.pushConfigured()) addFooter(mainButton(R.string.main_pair, view -> pair()));
    }

    /** A notice made on the phone itself: it checks the permission, the sound and the look. */
    static void sendTest(Context c) {
        String json = "{\"id\":\"" + UUID.randomUUID() + "\",\"level\":\"ok\",\"title\":" + LanRequest.quote(c.getString(R.string.test_title))
                + ",\"text\":" + LanRequest.quote(c.getString(R.string.test_text)) + "}";
        NoticeInbox.get(c).add(Notice.from(LanRequest.parse(json), System.currentTimeMillis()));
    }
}
