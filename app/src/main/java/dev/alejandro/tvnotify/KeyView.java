package dev.alejandro.tvnotify;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.animation.PathInterpolator;

/** Key on the phone: blinks, looks around, sleeps, or gives its place to the cross. Still when animations are off. */
final class KeyView extends View {
    enum Mood { AWAKE, LOOKING, ASLEEP, FAILURE }

    private static final long BLINK_EVERY_MS = 3_700L;
    private static final long LOOK_EVERY_MS = 1_500L;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Mood mMood;
    private final int mColor;
    private final Runnable mNext = this::move;
    private ValueAnimator mAnimator;
    private float mGaze;
    private float mOpen = 1f;

    KeyView(Context context, Mood mood, int color) {
        super(context);
        mMood = mood;
        mColor = color;
        mGaze = mood == Mood.LOOKING ? -1f : 0f;
        mOpen = mood == Mood.ASLEEP ? 0f : 1f;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** One small jump, for a notice that needs the person. */
    void hop() {
        if (!animationsOn()) return;
        ValueAnimator hop = ValueAnimator.ofFloat(0f, 1f).setDuration(520);
        hop.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            setTranslationY(-4f * t * (1f - t) * Brand.dp(getContext(), 16));
        });
        hop.setStartDelay(260);
        hop.setInterpolator(null);
        hop.start();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        removeCallbacks(mNext);
        if (mAnimator != null) mAnimator.cancel();
        if (visible && (mMood == Mood.AWAKE || mMood == Mood.LOOKING) && animationsOn()) schedule();
    }

    private void schedule() {
        postDelayed(mNext, mMood == Mood.LOOKING ? LOOK_EVERY_MS : BLINK_EVERY_MS);
    }

    private void move() {
        if (mMood == Mood.LOOKING) {
            mAnimator = ValueAnimator.ofFloat(mGaze, mGaze < 0 ? 1f : -1f).setDuration(300);
            mAnimator.setInterpolator(new PathInterpolator(0.77f, 0f, 0.175f, 1f));
            mAnimator.addUpdateListener(a -> {
                mGaze = (float) a.getAnimatedValue();
                invalidate();
            });
        } else {
            mAnimator = ValueAnimator.ofFloat(1f, 0f, 1f).setDuration(180);
            mAnimator.addUpdateListener(a -> {
                mOpen = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        mAnimator.start();
        schedule();
    }

    private boolean animationsOn() {
        if (Build.VERSION.SDK_INT >= 26) return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(getContext().getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight());
        if (mMood == Mood.FAILURE) Brand.drawFailure(canvas, mPaint, getWidth() / 2f, getHeight() / 2f, size, mColor);
        else Brand.drawKey(canvas, mPaint, getWidth() / 2f, getHeight() / 2f, size, mGaze, mOpen, mColor);
    }
}
