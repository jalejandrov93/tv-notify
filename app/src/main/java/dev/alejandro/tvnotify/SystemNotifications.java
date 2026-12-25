package dev.alejandro.tvnotify;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** The phone's notifications: Android draws them, with Key as the large icon. */
final class SystemNotifications {
    private static final String[] LEVELS = {"warn", "ok", "error", "info"};
    private static final int[] HINTS = {R.string.sample_warn_hint, R.string.sample_ok_hint, R.string.sample_error_hint, R.string.sample_info_hint};
    private static final int ID = 7; // the tag, the notice's id, tells them apart

    private SystemNotifications() {
    }

    static void createChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        List<NotificationChannel> channels = new ArrayList<>();
        for (int i = 0; i < LEVELS.length; i++) {
            NotificationChannel channel = new NotificationChannel(LEVELS[i], LevelMark.word(LEVELS[i]),
                    "info".equals(LEVELS[i]) ? NotificationManager.IMPORTANCE_LOW : NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(c.getString(HINTS[i]));
            channels.add(channel);
        }
        c.getSystemService(NotificationManager.class).createNotificationChannels(channels);
    }

    static void show(Context c, Notice notice) {
        boolean asks = "warn".equals(notice.level);
        String text = summary(notice);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, notice.level) : legacy(c, notice);
        builder.setSmallIcon(R.drawable.ic_status)
                .setLargeIcon(face(c, notice.level))
                .setContentTitle(notice.title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setSubText(notice.project.isEmpty() ? null : notice.project)
                .setCategory("error".equals(notice.level) ? Notification.CATEGORY_ERROR : asks ? Notification.CATEGORY_REMINDER : Notification.CATEGORY_STATUS)
                .setWhen(notice.at())
                .setShowWhen(true)
                .setAutoCancel(true)
                .setContentIntent(open(c, notice, false));
        if (asks) {
            builder.addAction(new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_status), c.getString(R.string.answer),
                    open(c, notice, true)).build());
        }
        c.getSystemService(NotificationManager.class).notify(notice.id, ID, builder.build());
    }

    static void cancel(Context c, String id) {
        c.getSystemService(NotificationManager.class).cancel(id, ID);
    }

    /** The options of a question say more than its context; any other notice shows its text. */
    private static String summary(Notice notice) {
        if (notice.options.isEmpty()) return notice.text;
        StringBuilder out = new StringBuilder();
        for (Notice.Option option : notice.options) out.append(out.length() == 0 ? "" : " / ").append(option.label);
        return out.toString();
    }

    /** Both open the notice's screen; "Responder" goes on to Claude from there, as Android asks of notification actions. */
    private static PendingIntent open(Context c, Notice notice, boolean answer) {
        Intent intent = NoticeActivity.intent(c, notice.id).putExtra(NoticeActivity.ANSWER, answer);
        return PendingIntent.getActivity(c, (notice.id + answer).hashCode(), intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @SuppressWarnings("deprecation") // Android 7 has no channels
    private static Notification.Builder legacy(Context c, Notice notice) {
        boolean quiet = "info".equals(notice.level);
        return new Notification.Builder(c).setPriority(quiet ? Notification.PRIORITY_LOW : Notification.PRIORITY_HIGH)
                .setDefaults(quiet ? 0 : Notification.DEFAULT_ALL);
    }

    private static Bitmap face(Context c, String level) {
        int size = Brand.dp(c, 48);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        if ("error".equals(level)) Brand.drawFailure(new Canvas(bitmap), paint, size / 2f, size / 2f, size);
        else Brand.drawKey(new Canvas(bitmap), paint, size / 2f, size / 2f, size, 0f);
        return bitmap;
    }
}
