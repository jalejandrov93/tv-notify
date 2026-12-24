package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.widget.TextView;

/** Tokens of the codedbyjav design system, and Key, its mascot. */
final class Brand {
    static final int INK = 0xFF10130E;
    static final int INK_RAISED = 0xFF1D2219;
    static final int PAPER = 0xFFF1F4EC;
    static final int SAGE = 0xFFDDE3D5;
    static final int MUTED = 0xFFAAB3A1;
    static final int KEY = 0xFFA3E635;
    static final int ERROR = 0xFFF87171;
    static final int WARNING = 0xFFFBBF24;

    private static Typeface geist;
    private static Typeface display;

    private Brand() {
    }

    /** Geist: everything except the name. */
    static synchronized Typeface geist(Context c) {
        if (geist == null) geist = Typeface.createFromAsset(c.getAssets(), "fonts/geist.ttf");
        return geist;
    }

    /** Bricolage Grotesque 800: the name of the app. */
    static synchronized Typeface display(Context c) {
        if (display == null) display = Typeface.createFromAsset(c.getAssets(), "fonts/bricolage_800.ttf");
        return display;
    }

    /** Sets Geist's weight; Android 7 and older keep the regular weight. */
    static void weight(TextView view, int wght) {
        if (Build.VERSION.SDK_INT >= 26) view.setFontVariationSettings("'wght' " + wght);
    }

    static void weight(Paint paint, int wght) {
        if (Build.VERSION.SDK_INT >= 26) paint.setFontVariationSettings("'wght' " + wght);
    }

    /** Key: a lime square of [size] centred at [cx, cy]. [gaze] moves the eyes, from -1 (left) to 1 (right). */
    static void drawKey(Canvas canvas, Paint paint, float cx, float cy, float size, float gaze) {
        float u = size / 100f;
        square(canvas, paint, cx, cy, size, KEY);
        paint.setColor(INK);
        float x = cx + gaze * 9f * u;
        for (int left : new int[]{-27, 13}) {
            canvas.drawRoundRect(x + left * u, cy - 22 * u, x + (left + 14) * u, cy + 10 * u, 7 * u, 7 * u, paint);
        }
    }

    /** What stands in Key's place when something failed: Key never appears next to an error. */
    static void drawFailure(Canvas canvas, Paint paint, float cx, float cy, float size) {
        float u = size / 100f;
        square(canvas, paint, cx, cy, size, ERROR);
        paint.setColor(INK);
        paint.setStrokeWidth(13 * u);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(cx - 20 * u, cy - 20 * u, cx + 20 * u, cy + 20 * u, paint);
        canvas.drawLine(cx + 20 * u, cy - 20 * u, cx - 20 * u, cy + 20 * u, paint);
    }

    private static void square(Canvas canvas, Paint paint, float cx, float cy, float size, int color) {
        float half = size / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawRoundRect(cx - half, cy - half, cx + half, cy + half, size * 0.23f, size * 0.23f, paint);
    }
}
