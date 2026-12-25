package dev.alejandro.tvnotify;

import java.util.ArrayList;
import java.util.List;

/** The last notices of the phone, newest first. */
final class NoticeHistory {
    static final int KEPT = 50;
    private static final int EARLIER = 3;
    private static final long PENDING_MS = 24L * 3_600_000L;

    interface Store {
        void save(String notices);
    }

    private final Store mStore;
    private final List<Notice> mNotices = new ArrayList<>();

    NoticeHistory(String saved, Store store) {
        mStore = store;
        for (String line : saved.split("\n")) {
            Notice notice = Notice.parse(line);
            if (notice != null) mNotices.add(notice);
        }
    }

    synchronized void add(Notice notice) {
        int place = 0;
        while (place < mNotices.size() && mNotices.get(place).at() > notice.at()) place++;
        mNotices.add(place, notice);
        while (mNotices.size() > KEPT) mNotices.remove(mNotices.size() - 1);
        save();
    }

    synchronized List<Notice> all() {
        return new ArrayList<>(mNotices);
    }

    synchronized Notice find(String id) {
        for (Notice notice : mNotices) if (notice.id.equals(id)) return notice;
        return null;
    }

    synchronized void markOpened(String id) {
        for (int i = 0; i < mNotices.size(); i++) {
            Notice notice = mNotices.get(i);
            if (!notice.id.equals(id) || notice.opened) continue;
            mNotices.set(i, notice.asOpened());
            save();
        }
    }

    /** The newest notice of the last 24 hours that needs the person and was not opened, or null. */
    synchronized Notice pending(long now) {
        for (Notice notice : mNotices) {
            if ("warn".equals(notice.level) && !notice.opened && now - notice.at() < PENDING_MS) return notice;
        }
        return null;
    }

    /** Up to three notices of the same project that came before [notice]. */
    synchronized List<Notice> before(Notice notice) {
        List<Notice> earlier = new ArrayList<>();
        if (notice.project.isEmpty()) return earlier;
        for (Notice other : mNotices) {
            if (other.at() < notice.at() && other.project.equals(notice.project) && earlier.size() < EARLIER) earlier.add(other);
        }
        return earlier;
    }

    private void save() {
        StringBuilder out = new StringBuilder();
        for (Notice notice : mNotices) out.append(notice.toJson()).append('\n');
        mStore.save(out.toString());
    }
}
