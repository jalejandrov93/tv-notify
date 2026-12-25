package dev.alejandro.tvnotify;

/** Sends each request to the one place that may answer it. Notices always go through the gate. */
final class Router {
    interface PairedStore {
        /** Keeps the PC for good; false when the storage failed. */
        boolean add(Pairing.Paired pc);
    }

    private final NoticeGate mGate;
    private final PairedStore mStore;
    private Pairing mPairing;

    /** Without a [gate] this device takes no notices over the network. */
    Router(NoticeGate gate, PairedStore store) {
        mGate = gate;
        mStore = store;
    }

    /** Lets a PC pair through [pairing], in place of any earlier attempt. */
    synchronized void open(Pairing pairing) {
        mPairing = pairing;
    }

    /** Ends [pairing]; a newer attempt stays open. */
    synchronized void close(Pairing pairing) {
        if (mPairing == pairing) mPairing = null;
    }

    private synchronized Pairing pairing() {
        return mPairing;
    }

    /** [now] is the date in milliseconds; [uptime] is a clock that never jumps. */
    LanRequest.Result handle(String method, String target, String body, long now, long uptime) {
        int query = target.indexOf('?');
        String path = query < 0 ? target : target.substring(0, query);
        if (mGate != null && "POST".equals(method) && LanRequest.PATH_NOTIFY.equals(path)) return mGate.notify(body, now);
        if ("POST".equals(method) && path.startsWith("/pair/")) return pair(path, body, uptime);
        if ("GET".equals(method) && LanRequest.PATH_HEALTH.equals(path)) return LanRequest.handle(method, path, body);
        return LanRequest.Result.error(404, "not found");
    }

    private LanRequest.Result pair(String path, String body, long uptime) {
        Pairing pairing = pairing();
        if (pairing == null) return LanRequest.Result.error(409, "pairing is not open");
        LanRequest.Result result = pairing.handle(path, body, uptime);
        if (pairing.paired() == null || pairing.stored()) return result;
        if (!mStore.add(pairing.paired())) return LanRequest.Result.error(500, "cannot store the pairing");
        pairing.setStored();
        return result;
    }
}
