package dev.alejandro.tvnotify;

/** When and how far everything in the banner moves. Pure functions of elapsed milliseconds. */
final class PeekTimeline {
    static final long ENTER_MS = 900L;
    static final long EXIT_MS = 420L;
    static final long REPLACE_MS = 260L;
    static final long NONE = -1L;

    private static final long KEY_MS = 420L;
    private static final long SLAB_AT_MS = 380L;
    private static final long EXIT_KEY_AT_MS = 180L;
    private static final long HOP_MS = 460L;
    private static final int HOPS = 2;
    private static final long LOOK_CYCLE_MS = 3_000L;
    private static final long LOOK_MOVE_MS = 200L;
    private static final long[] LOOK_AT_MS = {600L, 1_400L, 2_200L};
    private static final float[] LOOK_TO = {-1f, 1f, 0f};

    private PeekTimeline() {
    }

    /** Key's way in from the edge: 0 hidden, 1 in place. */
    static float keyIn(long t) {
        return easeOut(t / (float) KEY_MS);
    }

    /** How much of the text piece has come out from behind Key. */
    static float slabOpen(long t) {
        return easeOut((t - SLAB_AT_MS) / (float) (ENTER_MS - SLAB_AT_MS));
    }

    static float exitSlab(long t) {
        return 1f - easeIn(t / 220f);
    }

    static float exitKey(long t) {
        return 1f - easeIn((t - EXIT_KEY_AT_MS) / (float) (EXIT_MS - EXIT_KEY_AT_MS));
    }

    static float oldText(long since) {
        return 1f - clamp(since / 110f);
    }

    static float newText(long since) {
        return easeOut((since - 90L) / (float) (REPLACE_MS - 90L));
    }

    /** Height of the hop from 0 to 1. Only a notice that needs the person hops, twice. */
    static float hop(String level, long since, boolean first) {
        long t = since - settledAt(first);
        if (!"warn".equals(level) || t <= 0L || t >= HOPS * HOP_MS) return 0f;
        return (float) Math.sin(Math.PI * (t % HOP_MS) / HOP_MS);
    }

    /** Where the eyes point, from -1 (left) to 1 (right). Only work in progress looks around. */
    static float gaze(String level, long since, boolean first) {
        long t = since - settledAt(first);
        if (!"info".equals(level) || t <= 0L) return 0f;
        t %= LOOK_CYCLE_MS;
        float from = 0f;
        for (int i = 0; i < LOOK_AT_MS.length; i++) {
            if (t < LOOK_AT_MS[i]) return from;
            float moved = easeOut((t - LOOK_AT_MS[i]) / (float) LOOK_MOVE_MS);
            if (moved < 1f) return from + (LOOK_TO[i] - from) * moved;
            from = LOOK_TO[i];
        }
        return from;
    }

    /** Milliseconds until the next frame is needed: 0 for the very next one, {@link #NONE} when nothing will move again. */
    static long nextFrame(String level, long since, boolean first) {
        long settled = settledAt(first);
        if (since < settled) return 0L;
        if ("warn".equals(level)) return since < settled + HOPS * HOP_MS ? 0L : NONE;
        if (!"info".equals(level)) return NONE;
        long t = (since - settled) % LOOK_CYCLE_MS;
        for (long at : LOOK_AT_MS) {
            if (t < at) return at - t;
            if (t < at + LOOK_MOVE_MS) return 0L;
        }
        return LOOK_CYCLE_MS - t + LOOK_AT_MS[0];
    }

    private static long settledAt(boolean first) {
        return first ? ENTER_MS : REPLACE_MS;
    }

    private static float easeOut(float t) {
        float left = 1f - clamp(t);
        return 1f - left * left * left * left;
    }

    private static float easeIn(float t) {
        float k = clamp(t);
        return k * k * k;
    }

    private static float clamp(float t) {
        return Math.max(0f, Math.min(1f, t));
    }
}
