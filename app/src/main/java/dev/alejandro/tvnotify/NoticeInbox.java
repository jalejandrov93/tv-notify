package dev.alejandro.tvnotify;

import android.content.Context;
import android.content.SharedPreferences;

/** Where every notice enters the phone: checked, never repeated, kept, and then shown. */
final class NoticeInbox {
    private static NoticeInbox sInstance;

    private final Context mContext;
    private final NoticeGate mGate;
    private final NoticeHistory mHistory;
    private volatile Runnable mListener;

    private NoticeInbox(Context context) {
        mContext = context.getApplicationContext();
        PairedSenders senders = PairedSenders.get(mContext);
        mGate = new NoticeGate(senders, senders.seen(), senders);
        SharedPreferences prefs = mContext.getSharedPreferences("history", Context.MODE_PRIVATE);
        mHistory = new NoticeHistory(prefs.getString("notices", ""), notices -> prefs.edit().putString("notices", notices).apply());
    }

    static synchronized NoticeInbox get(Context context) {
        if (sInstance == null) sInstance = new NoticeInbox(context);
        return sInstance;
    }

    NoticeHistory history() {
        return mHistory;
    }

    /** Called on any thread when a notice arrives; null stops it. */
    void setListener(Runnable listener) {
        mListener = listener;
    }

    /** Takes a sealed envelope. Anything that a paired PC did not seal is dropped without a trace on screen. */
    void receive(String envelope) {
        long now = System.currentTimeMillis();
        LanRequest.Result result = mGate.notify(envelope, now);
        if (result.sealedFields() != null) add(Notice.from(result.sealedFields(), now));
    }

    void add(Notice notice) {
        mHistory.add(notice);
        SystemNotifications.show(mContext, notice);
        Runnable listener = mListener;
        if (listener != null) listener.run();
    }
}
