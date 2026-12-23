package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.view.View;
import android.view.animation.AnimationUtils;

/** The home screen's background: a quiet dot grid crossed by one ripple from the focused row. */
final class DotGridView extends View {
    private static final float STEP_DP = 20f;
    private static final float SPEED_DP = 520f; // per second
    private static final float BAND_DP = 46f;
    private static final long RIPPLE_MS = 2_200L;

    private final Paint mGrid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mDensity;
    private final boolean mStill;
    private float[] mPoints = new float[0];
    private float mX;
    private float mY;
    private long mStartedAt = -1L;

    DotGridView(Context context) {
        super(context);
        mDensity = getResources().getDisplayMetrics().density;
        mStill = Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        setBackgroundColor(0xFF050606);
        mGrid.setColor(0x1AFFFFFF);
        mGrid.setStrokeCap(Paint.Cap.ROUND);
        mGrid.setStrokeWidth(2.6f * mDensity);
        mLit.setColor(0xFFFFFFFF);
    }

    /** Starts a ripple at a point of this view. */
    void ripple(float x, float y) {
        if (mStill) return;
        mX = x;
        mY = y;
        mStartedAt = AnimationUtils.currentAnimationTimeMillis();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        float step = STEP_DP * mDensity;
        int columns = (int) Math.ceil(w / step);
        int rows = (int) Math.ceil(h / step);
        mPoints = new float[columns * rows * 2];
        int i = 0;
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                mPoints[i++] = (column + 0.5f) * step;
                mPoints[i++] = (row + 0.5f) * step;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawPoints(mPoints, mGrid);
        if (mStartedAt < 0L) return;
        long time = AnimationUtils.currentAnimationTimeMillis() - mStartedAt;
        if (time >= RIPPLE_MS) {
            mStartedAt = -1L;
            return;
        }
        float front = time / 1000f * SPEED_DP * mDensity;
        float band = BAND_DP * mDensity;
        float fade = 1f - time / (float) RIPPLE_MS;
        for (int i = 0; i < mPoints.length; i += 2) {
            float gap = ((float) Math.hypot(mPoints[i] - mX, mPoints[i + 1] - mY) - front) / band;
            if (gap < -2f || gap > 2f) continue;
            float light = (float) Math.exp(-gap * gap) * fade;
            mLit.setAlpha(Math.round(190f * light));
            canvas.drawCircle(mPoints[i], mPoints[i + 1], (1.3f + 2f * light) * mDensity, mLit);
        }
        postInvalidateOnAnimation();
    }
}
