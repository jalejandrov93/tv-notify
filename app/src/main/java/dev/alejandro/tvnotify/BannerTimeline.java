package dev.alejandro.tvnotify;

/** Pure timing of the banner: elapsed milliseconds in, animation phases (mostly 0..1) out. */
final class BannerTimeline {
    static final long OPEN_AT_MS = 300L; // the orb opens into the capsule
    static final long EXIT_MS = 460L;
    static final long REPLACE_MS = 260L; // the outgoing message is gone
    static final long TITLE_DONE_MS = 1_100L; // every title letter is in place
    static final long SETTLED_MS = 1_600L; // the whole message, border light included, has arrived

    private static final float FIRST_TEXT_AT_MS = 300f;
    private static final float NEXT_TEXT_AT_MS = 90f;

    private BannerTimeline() {
    }

    static float clamp(float value) {
        return value > 0f ? Math.min(1f, value) : 0f;
    }

    /** Progress of a phase that starts at [start] and lasts [length]. */
    static float phase(float time, float start, float length) {
        return clamp((time - start) / length);
    }

    static float easeOut(float k) {
        return k >= 1f ? 1f : 1f - (float) Math.pow(2.0, -10.0 * k);
    }

    static float easeInOut(float k) {
        return k * k * (3f - 2f * k);
    }

    static float mix(float from, float to, float k) {
        return from + (to - from) * k;
    }

    /** Scale-in of the orb. */
    static float appear(long time) {
        return phase(time, 0f, 200f);
    }

    /** Fall of the orb from above the screen to its place. */
    static float drop(long time) {
        return Spring.value(time / 1000f, 0.8f, 13f);
    }

    /** 0 = orb, 1 = open capsule; overshoots slightly. */
    static float open(long time) {
        return Spring.value((time - OPEN_AT_MS) / 1000f, 0.74f, 11f);
    }

    /** Size blend from the previous message to the new one. */
    static float resize(long sinceMessage) {
        return open(sinceMessage + OPEN_AT_MS);
    }

    static float exitTextAlpha(long exit) {
        return 1f - phase(exit, 0f, 140f);
    }

    static float exitOpen(long exit) {
        return 1f - easeInOut(phase(exit, 40f, 240f));
    }

    static float exitLift(long exit) {
        float k = phase(exit, 210f, EXIT_MS - 210f);
        return k * k;
    }

    /** Reveal of title letter [index] out of [count]; the stagger shrinks so long titles are not slower. */
    static float letter(long sinceMessage, int index, int count, boolean first) {
        float stagger = Math.min(17f, 330f / Math.max(1, count));
        return easeOut(phase(sinceMessage - textStart(first), index * stagger, 430f));
    }

    /** Reveal of message word [index]. */
    static float word(long sinceMessage, int index, boolean first) {
        return easeOut(phase(sinceMessage - textStart(first), 170f + Math.min(index, 20) * 22f, 480f));
    }

    static float outgoing(long sinceMessage) {
        return 1f - easeOut(phase(sinceMessage, 0f, REPLACE_MS));
    }

    /** Position of the light that travels the border once. */
    static float borderLight(long sinceMessage, boolean first) {
        return phase(sinceMessage, first ? 420f : 60f, 1_050f);
    }

    /** Fade-in of the countdown stroke on the first message. */
    static float strokeIn(long sinceMessage, boolean first) {
        return first ? phase(sinceMessage, 700f, 500f) : 1f;
    }

    /** Share of the time left. It stays full while the message arrives and is empty exactly at [total]. */
    static float remaining(long sinceMessage, long total, boolean first) {
        float hold = Math.min(first ? 900f : 500f, total * 0.4f);
        return 1f - phase(sinceMessage, hold, total - hold);
    }

    private static float textStart(boolean first) {
        return first ? FIRST_TEXT_AT_MS : NEXT_TEXT_AT_MS;
    }
}
