package dev.alejandro.tvnotify;

import android.graphics.Canvas;
import android.graphics.Paint;

/** The round 11x11 dot display that shows the level: patterns, ripple and drawing. */
final class DotIcon {
    static final int SIZE = 11;
    private static final float RADIUS = 5.6f; // in dots
    private static final float DOT_OFF = 0.218f; // dot radius, in pitches
    private static final float DOT_ON = 0.427f;
    private static final long RIPPLE_MS = 900L;

    private static final boolean[][] OK = parse(
            "...........", "...........", ".........#.", "........##.", ".......##..", ".#....##...",
            ".##..##....", "..####.....", "...##......", "...........", "...........");
    private static final boolean[][] INFO = parse(
            "...........", "...........", "...........", "...........", ".#...#...#.", "###.###.###",
            ".#...#...#.", "...........", "...........", "...........", "...........");
    private static final boolean[][] WARN = parse(
            "...........", ".....#.....", "....###....", "....###....", "....###....", ".....#.....",
            ".....#.....", "...........", "....###....", "....###....", "...........");
    private static final boolean[][] ERROR = parse(
            "...........", "...........", "..#.....#..", "..##...##..", "...##.##...", "....###....",
            "...##.##...", "..##...##..", "..#.....#..", "...........", "...........");

    private DotIcon() {
    }

    static boolean[][] pattern(String level) {
        if ("ok".equals(level)) return OK;
        if ("warn".equals(level)) return WARN;
        if ("error".equals(level)) return ERROR;
        return INFO;
    }

    static boolean inDisplay(int col, int row) {
        return distance(col, row) <= RADIUS;
    }

    /** Light of the arrival wave at [distance] dots from the centre. */
    static float ripple(double distance, long sinceMessage) {
        if (sinceMessage < 0L || sinceMessage >= RIPPLE_MS) return 0f;
        double gap = distance - sinceMessage / 620.0 * 9.0;
        return (float) Math.exp(-gap * gap / 1.6);
    }

    /** Draws the settled icon, for places without motion. */
    static void drawStill(Canvas canvas, Paint paint, float cx, float cy, float pitch, boolean[][] icon, int color, int offColor) {
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                if (!inDisplay(col, row)) continue;
                paint.setColor(icon[row][col] ? color : offColor);
                canvas.drawCircle(cx + (col - 5) * pitch, cy + (row - 5) * pitch, pitch * (icon[row][col] ? DOT_ON : DOT_OFF), paint);
            }
        }
    }

    /**
     * Draws one animated frame.
     *
     * @param previous      icon being rewritten, or null
     * @param previousAlpha its remaining light
     * @param sinceMessage  milliseconds since this icon was requested
     * @param exit          milliseconds since the exit began, or -1
     */
    static void draw(Canvas canvas, Paint paint, float cx, float cy, float pitch, boolean[][] icon, int color,
                     boolean[][] previous, float previousAlpha, long sinceMessage, boolean first, long exit) {
        float start = first ? 330f : 160f;
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                double distance = distance(col, row);
                if (distance > RADIUS) continue;
                float light = 0f;
                if (icon[row][col]) {
                    light = BannerTimeline.easeOut(BannerTimeline.phase(sinceMessage, start + (float) distance * 22f, 520f));
                    if (icon == INFO && sinceMessage > 1_000L && exit < 0L) {
                        double wave = 0.5 + 0.5 * Math.sin(sinceMessage / 260.0 - col * 0.8);
                        light *= 0.35f + 0.65f * (float) (wave * wave);
                    }
                }
                if (previous != null && previous[row][col]) light = Math.max(light, previousAlpha);
                light = Math.max(light, ripple(distance, sinceMessage));
                float present = 1f;
                if (exit >= 0L) { // the dots switch off in a scattered order
                    present = 1f - BannerTimeline.phase(exit, (col * 7 + row * 13) % SIZE * 14f, 70f);
                    light *= present;
                }
                float x = cx + (col - 5) * pitch;
                float y = cy + (row - 5) * pitch;
                if (light < 0.99f && present > 0f) {
                    paint.setColor(0xFFFFFFFF);
                    paint.setAlpha(Math.round(38f * present));
                    canvas.drawCircle(x, y, pitch * DOT_OFF, paint);
                }
                if (light > 0.01f) {
                    paint.setColor(color);
                    paint.setAlpha(Math.round(255f * light));
                    canvas.drawCircle(x, y, pitch * BannerTimeline.mix(DOT_OFF, DOT_ON, light), paint);
                }
            }
        }
    }

    private static double distance(int col, int row) {
        return Math.hypot(col - 5, row - 5);
    }

    private static boolean[][] parse(String... rows) {
        boolean[][] dots = new boolean[SIZE][SIZE];
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) dots[row][col] = rows[row].charAt(col) == '#';
        }
        return dots;
    }
}
