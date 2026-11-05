package dev.alejandro.tvnotify;

/** Pure geometry for the countdown border: where the lit stretch starts and ends on the open outline path. */
final class BorderProgress {
    private BorderProgress() {
    }

    /**
     * The lit stretch is centred on {@code length / 2} and shrinks symmetrically as the progress drops,
     * so the two flare ends switch off first and the middle of the bottom edge last.
     *
     * @return {@code {start, end}} distances along the path; NaN progress behaves like 0
     */
    static float[] litRange(float length, float progress) {
        float clamped = progress;
        if (Float.isNaN(clamped)) {
            clamped = 0f;
        }
        if (clamped < 0f) {
            clamped = 0f;
        } else if (clamped > 1f) {
            clamped = 1f;
        }
        float middle = length / 2f;
        float half = length * clamped / 2f;
        return new float[]{middle - half, middle + half};
    }
}
