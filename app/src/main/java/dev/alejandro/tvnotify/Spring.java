package dev.alejandro.tvnotify;

/** A damped spring from 0 to 1 over normalised time, for elastic motion without a library. */
final class Spring {
    private Spring() {
    }

    /**
     * Position at [t] (0..1) of an underdamped spring released from rest: [zeta] below 1 is the damping ratio (lower
     * bounces more), [omega] the natural frequency over the whole run (higher settles sooner). Exactly 0 before the
     * start and exactly 1 from the end on.
     */
    static float value(float t, float zeta, float omega) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        double damped = omega * Math.sqrt(1.0 - zeta * zeta);
        double decay = Math.exp(-zeta * omega * t);
        return (float) (1.0 - decay * (Math.cos(damped * t) + (zeta * omega / damped) * Math.sin(damped * t)));
    }
}
