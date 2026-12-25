package dev.alejandro.tvnotify;

import java.util.LinkedHashMap;
import java.util.Map;

/** Decides which notices get in: sealed by a paired sender, recent and not seen before. */
final class NoticeGate {
    static final int REMEMBERED = 500;
    private static final long MAX_AGE_MS = 28L * 86_400_000L;

    interface Senders {
        /** The key shared with that sender, or null when it is not paired. */
        byte[] key(String id);

        /** True from the first pairing on: unsigned notices are refused. */
        boolean onlyPaired();
    }

    interface Store {
        void save(String seen);
    }

    private final Senders mSenders;
    private final Store mStore;
    private final Map<String, Long> mSeen = new LinkedHashMap<>(); // notice, creation time
    private long mFloor; // everything this old or older was already forgotten, so it is refused

    NoticeGate(Senders senders, String seen, Store store) {
        mSenders = senders;
        mStore = store;
        String[] lines = seen.split("\n");
        for (int i = 0; i < lines.length; i++) {
            int space = lines[i].lastIndexOf(' ');
            if (i == 0) mFloor = lines[i].isEmpty() ? 0L : Long.parseLong(lines[i]);
            else if (space > 0) mSeen.put(lines[i].substring(0, space), Long.parseLong(lines[i].substring(space + 1)));
        }
    }

    synchronized LanRequest.Result notify(String body, long now) {
        Map<String, Object> fields = LanRequest.parse(body);
        if (fields == null || !fields.containsKey("box")) {
            return mSenders.onlyPaired() ? refused() : LanRequest.handle("POST", LanRequest.PATH_NOTIFY, body);
        }
        String from = Envelope.text(fields, "from");
        byte[] key = from == null ? null : mSenders.key(from);
        String plain = key == null ? null : Envelope.open(key, from, fields);
        Map<String, Object> notice = plain == null ? null : LanRequest.parse(plain);
        String id = notice == null ? null : Envelope.text(notice, "id");
        if (id == null || !id.matches("[0-9A-Za-z-]{1,64}") || !(notice.get("at") instanceof Number)) return refused();

        long at = ((Number) notice.get("at")).longValue();
        String seen = from + ":" + id;
        if (mSeen.containsKey(seen)) return LanRequest.Result.of(200, receipt(key, id));
        if (at <= mFloor || now - at > MAX_AGE_MS) return LanRequest.Result.error(403, "too old");
        LanRequest.Result result = LanRequest.handle("POST", LanRequest.PATH_NOTIFY, plain);
        if (result.getStatus() != 200) return result;
        remember(seen, at);
        return result.answering(receipt(key, id)).sealed(notice);
    }

    /** Proves to the PC that the real device took the notice, not something else that answers on its address. */
    private static String receipt(byte[] key, String id) {
        return Envelope.seal(key, "device", "{\"id\":\"" + id + "\"}");
    }

    private static LanRequest.Result refused() {
        return LanRequest.Result.error(403, "not paired");
    }

    private void remember(String seen, long at) {
        mSeen.put(seen, at);
        while (mSeen.size() > REMEMBERED) {
            String oldest = null;
            for (Map.Entry<String, Long> entry : mSeen.entrySet()) {
                if (oldest == null || entry.getValue() < mSeen.get(oldest)) oldest = entry.getKey();
            }
            mFloor = Math.max(mFloor, mSeen.remove(oldest));
        }
        StringBuilder out = new StringBuilder().append(mFloor);
        for (Map.Entry<String, Long> entry : mSeen.entrySet()) out.append('\n').append(entry.getKey()).append(' ').append(entry.getValue());
        mStore.save(out.toString());
    }
}
