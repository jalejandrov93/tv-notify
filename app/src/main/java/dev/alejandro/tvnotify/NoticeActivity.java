package dev.alejandro.tvnotify;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** One notice in full, on a field of its level's colour. */
public class NoticeActivity extends PhoneActivity {
    static final String ANSWER = "answer";
    private static final String ID = "id";

    static Intent intent(Context c, String id) {
        return new Intent(c, NoticeActivity.class).putExtra(ID, id);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        show(saved == null);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        show(true);
    }

    private void show(boolean fresh) {
        String id = getIntent().getStringExtra(ID);
        NoticeHistory history = NoticeInbox.get(this).history();
        Notice notice = id == null ? null : history.find(id);
        if (notice == null) { // older than the last fifty
            goBack();
            return;
        }
        history.markOpened(id);
        SystemNotifications.cancel(this, id);
        render(notice, history.before(notice), fresh);
        scrollToTop();
        if (fresh && getIntent().getBooleanExtra(ANSWER, false)) {
            getIntent().removeExtra(ANSWER);
            openClaude();
        }
    }

    private void render(Notice notice, List<Notice> earlier, boolean fresh) {
        boolean asks = "warn".equals(notice.level);
        boolean failed = "error".equals(notice.level);
        boolean done = "ok".equals(notice.level);
        int fill = asks ? Brand.KEY : failed ? Brand.ERROR : done ? getColor(R.color.phone_field_ok) : Brand.SAGE;
        int ink = done ? Brand.PAPER : Brand.INK;
        clear(fill, !done);

        LinearLayout field = column();
        field.setPadding(0, 0, 0, dp(16 + 104 + 22)); // room for Key and the time, which stay at the foot
        field.addView(backBar(notice.project.isEmpty() ? getString(R.string.app_name) : notice.project, ink));
        field.addView(status(notice.level, LevelMark.word(notice.level), ink), block(8));
        TextView title = text(notice.title, 32, 400, ink);
        title.setTypeface(Brand.display(this));
        if (Build.VERSION.SDK_INT >= 26) title.setFontVariationSettings(null);
        title.setLetterSpacing(-0.025f);
        title.setLineSpacing(0, 0.95f);
        heading(title);
        field.addView(title, block(12));
        if (!notice.text.isEmpty()) {
            TextView body = text(notice.text, 16, 400, ink);
            body.setLineSpacing(0, 1.15f);
            field.addView(body, block(12));
        }
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.BOTTOM);
        TextView when = text(when(notice), 14, 400, ink);
        when.setPadding(dp(16), 0, dp(8), dp(20));
        bottom.addView(when, new LinearLayout.LayoutParams(0, -2, 1f));
        KeyView key = new KeyView(this, failed ? KeyView.Mood.FAILURE : "info".equals(notice.level) ? KeyView.Mood.LOOKING : KeyView.Mood.AWAKE,
                asks || failed ? 0xFFFFFFFF : Brand.KEY);
        LinearLayout.LayoutParams keyParams = new LinearLayout.LayoutParams(dp(104), dp(104));
        keyParams.setMargins(0, 0, -dp(28), dp(22));
        bottom.addView(key, keyParams);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(fill);
        frame.setMinimumHeight(dp(300));
        frame.addView(field);
        frame.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        boolean alone = notice.options.isEmpty() && earlier.isEmpty(); // then the colour fills the screen
        content.addView(frame, alone ? new LinearLayout.LayoutParams(-1, 0, 1f) : new LinearLayout.LayoutParams(-1, -2));
        if (asks && fresh) key.hop();

        if (!notice.options.isEmpty()) {
            section(getString(R.string.notice_options));
            for (Notice.Option option : notice.options) {
                LinearLayout item = card();
                item.addView(text(option.label, 16, 600, getColor(R.color.phone_text)));
                if (!option.description.isEmpty()) item.addView(soft(option.description, 14), under(2));
                content.addView(item, block(8));
            }
        }
        if (!earlier.isEmpty()) {
            section(getString(R.string.notice_before, notice.project));
            for (Notice other : earlier) content.addView(row(other), block(8));
        }
        if (!alone) content.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(16)));
        View open = mainButton(asks ? R.string.answer_claude : R.string.open_claude, view -> openClaude());
        if (failed) addFooter(plainButton(R.string.copy_error, view -> copy(notice)), open);
        else addFooter(open);
    }

    private String when(Notice notice) {
        String at = Notice.daysAgo(notice.at(), System.currentTimeMillis(), java.util.TimeZone.getDefault()) > 0
                ? day(notice.at()) + ", " + time(notice.at()) : time(notice.at());
        long delay = notice.delay();
        return delay < 0 ? at : getString(R.string.notice_arrival, at, Notice.duration(delay));
    }

    private void openClaude() {
        if (!ClaudeApp.open(this)) Toast.makeText(this, R.string.claude_failed, Toast.LENGTH_LONG).show();
    }

    private void copy(Notice notice) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(notice.title, notice.title + "\n" + notice.text));
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show(); // newer Android says it itself
    }
}
