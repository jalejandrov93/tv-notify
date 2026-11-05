package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A segmented progress bar: square blocks, no rounding. The lit blocks run out left to right as time passes. */
public class SegmentedBar extends View {
    private static final int SEGMENTS = 24;
    private final Paint paint = new Paint();
    private final float gap;
    private float progress = 1f;
    private int litColor = Nothing.DISPLAY;

    public SegmentedBar(Context context) {
        super(context);
        gap = 2f * context.getResources().getDisplayMetrics().density;
    }

    /** How many blocks stay lit for [progress] (1 = all, 0 = none): the last started block counts. */
    static int litSegments(float progress) {
        return Math.max(0, Math.min(SEGMENTS, (int) Math.ceil(progress * SEGMENTS - 1e-4)));
    }

    public void setProgress(float value) {
        progress = value;
        invalidate();
    }

    public void setLitColor(int color) {
        litColor = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = (getWidth() - gap * (SEGMENTS - 1)) / SEGMENTS;
        int lit = litSegments(progress);
        for (int i = 0; i < SEGMENTS; i++) {
            paint.setColor(i < lit ? litColor : Nothing.BORDER);
            float left = i * (width + gap);
            canvas.drawRect(left, 0, left + width, getHeight(), paint);
        }
    }
}
