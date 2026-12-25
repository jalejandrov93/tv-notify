package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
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
        drawKey(canvas, paint, cx, cy, size, gaze, 1f, KEY);
    }

    /** [open] goes from 0, eyes closed, to 1. On a lime field Key is white. */
    static void drawKey(Canvas canvas, Paint paint, float cx, float cy, float size, float gaze, float open, int color) {
        float u = size / 100f;
        square(canvas, paint, cx, cy, size, color);
        paint.setColor(INK);
        float x = cx + gaze * 9f * u;
        for (int left : new int[]{-27, 13}) {
            float half = Math.max(3f, 16f * open) * u;
            float middle = cy - 6 * u;
            canvas.drawRoundRect(x + left * u, middle - half, x + (left + 14) * u, middle + half, Math.min(7 * u, half), Math.min(7 * u, half), paint);
        }
    }

    /** What stands in Key's place when something failed: Key never appears next to an error. */
    static void drawFailure(Canvas canvas, Paint paint, float cx, float cy, float size) {
        drawFailure(canvas, paint, cx, cy, size, ERROR);
    }

    static void drawFailure(Canvas canvas, Paint paint, float cx, float cy, float size, int color) {
        float u = size / 100f;
        square(canvas, paint, cx, cy, size, color);
        paint.setColor(INK);
        paint.setStrokeWidth(13 * u);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(cx - 20 * u, cy - 20 * u, cx + 20 * u, cy + 20 * u, paint);
        canvas.drawLine(cx + 20 * u, cy - 20 * u, cx - 20 * u, cy + 20 * u, paint);
    }

    static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    /** A button for the remote: lime only while it has the focus. */
    static TextView button(Context c, int text, View.OnClickListener action) {
        TextView view = new TextView(c);
        view.setTypeface(geist(c));
        weight(view, 650);
        view.setTextSize(2, 19f);
        view.setText(text);
        view.setPadding(dp(c, 22), dp(c, 13), dp(c, 22), dp(c, 13));
        view.setFocusable(true);
        view.setClickable(true);
        if (Build.VERSION.SDK_INT >= 26) view.setDefaultFocusHighlightEnabled(false);
        view.setOnClickListener(action);
        view.setOnFocusChangeListener((button, focused) -> paintButton(view, focused));
        paintButton(view, false);
        return view;
    }

    private static void paintButton(TextView view, boolean focused) {
        GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadius(dp(view.getContext(), 12));
        fill.setColor(focused ? KEY : INK_RAISED);
        view.setBackground(fill);
        view.setTextColor(focused ? INK : PAPER);
    }

    /** The name the person gave this device, or its model. */
    static String deviceName(Context c) {
        String name = Build.VERSION.SDK_INT >= 25 ? Settings.Global.getString(c.getContentResolver(), Settings.Global.DEVICE_NAME) : null;
        return name == null || name.trim().isEmpty() ? Build.MODEL : name.trim();
    }

    private static void square(Canvas canvas, Paint paint, float cx, float cy, float size, int color) {
        float half = size / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawRoundRect(cx - half, cy - half, cx + half, cy + half, size * 0.23f, size * 0.23f, paint);
    }
}
