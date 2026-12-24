package dev.alejandro.tvnotify;

import android.graphics.Canvas;
import android.graphics.Paint;

/** The shape and the word of each level, so a level is never told by colour alone. */
final class LevelMark {
    private static final float[] CHECK = {2.5f, 7.5f, 6f, 11f, 6f, 11f, 12f, 3.5f};
    private static final float[] EXCLAMATION = {7f, 1.5f, 7f, 8f, 7f, 11.5f, 7f, 12f};
    private static final float[] CROSS = {3f, 3f, 11f, 11f, 11f, 3f, 3f, 11f};
    private static final float[] SQUARE = {2f, 2f, 12f, 2f, 12f, 2f, 12f, 12f, 12f, 12f, 2f, 12f, 2f, 12f, 2f, 2f};

    private LevelMark() {
    }

    static String word(String level) {
        if ("ok".equals(level)) return "Terminó";
        if ("warn".equals(level)) return "Te necesita";
        return "error".equals(level) ? "Falló" : "En curso";
    }

    static String status(String level, String app) {
        return app == null ? word(level) : word(level) + ", " + app;
    }

    /** Draws the shape in a [size] box whose top left corner is [x, y]. */
    static void draw(Canvas canvas, Paint paint, String level, float x, float y, float size, int color) {
        float[] shape = "ok".equals(level) ? CHECK : "warn".equals(level) ? EXCLAMATION : "error".equals(level) ? CROSS : SQUARE;
        int saved = canvas.save();
        canvas.translate(x, y);
        canvas.scale(size / 14f, size / 14f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
        canvas.drawLines(shape, paint);
        canvas.restoreToCount(saved);
    }
}
