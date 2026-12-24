package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.animation.AnimationUtils;

/**
 * The banner: Key peeks in from the right edge and a piece with the title opens from behind it.
 * A new message rewrites the open piece instead of replaying the entrance.
 *
 * The view has a fixed size that fits the widest piece, so the motion never relayouts the overlay window. It draws in
 * dp, and only while something moves: a waiting banner costs nothing.
 */
public class PeekBannerView extends View {
    private static final float KEY = 70f;
    private static final float KEY_HIDDEN = 14f; // past the right edge
    private static final float GAP = 8f;
    private static final float HOP = KEY * 0.09f;
    private static final float RADIUS = 12f;
    private static final float PADDING = 20f;
    private static final float TITLE_MAX = 440f;
    private static final float TITLE_SIZE = 22f;
    private static final float STATUS_SIZE = 16f;
    private static final float SHAPE = 14f;

    private final float mDensity;
    private final float mFontScale;
    private final float mSlabHeight;
    private final float mTitleMax;
    private final boolean mStill; // the system has animations turned off
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint mStatusPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private Message mMessage;
    private Message mPrevious;
    private float mFromWidth;
    private float mShownWidth;
    private boolean mFirst = true;
    private long mMessageAt = -1L; // set by the first real frame
    private long mEnteredAt = -1L;
    private long mExitAt = -1L;

    public PeekBannerView(Context context) {
        super(context);
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        mDensity = metrics.density;
        mFontScale = Math.max(0.85f, Math.min(1.3f, metrics.scaledDensity / metrics.density));
        mSlabHeight = Math.max(KEY, 20f + 50f * mFontScale);
        mTitleMax = Math.min(TITLE_MAX, metrics.widthPixels / metrics.density - KEY - GAP - 2f * PADDING - 24f);
        mStill = Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        mTitlePaint.setTypeface(Brand.geist(context));
        mTitlePaint.setTextSize(TITLE_SIZE * mFontScale);
        mTitlePaint.setLetterSpacing(-0.015f);
        Brand.weight(mTitlePaint, 650);
        mStatusPaint.setTypeface(Brand.geist(context));
        mStatusPaint.setTextSize(STATUS_SIZE * mFontScale);
        Brand.weight(mStatusPaint, 500);
    }

    /** Sets the first message. */
    public void bindPayload(NotificationPayload payload) {
        mMessage = new Message(payload);
        mFromWidth = mShownWidth = mMessage.width;
        invalidate();
    }

    /** Rewrites a banner that is already on screen. */
    public void updatePayload(NotificationPayload payload) {
        if (mMessageAt < 0L) { // nothing was drawn yet
            bindPayload(payload);
            return;
        }
        mPrevious = mMessage;
        mFromWidth = mShownWidth;
        mMessage = new Message(payload);
        mMessageAt = AnimationUtils.currentAnimationTimeMillis();
        mFirst = false;
        invalidate();
    }

    /** Starts leaving. Returns how long to keep the view on screen, in milliseconds. */
    public long startExitAnimation() {
        if (mStill) return 0L;
        mExitAt = AnimationUtils.currentAnimationTimeMillis();
        invalidate();
        return PeekTimeline.EXIT_MS;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        float width = mTitleMax + 2f * PADDING + GAP + KEY - KEY_HIDDEN;
        setMeasuredDimension((int) Math.ceil(width * mDensity), (int) Math.ceil((mSlabHeight + HOP + 1f) * mDensity));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mMessage == null) return;
        long now = AnimationUtils.currentAnimationTimeMillis();
        if (mEnteredAt < 0L) mEnteredAt = mMessageAt = now;
        long entered = mStill ? PeekTimeline.ENTER_MS : now - mEnteredAt;
        long since = mStill ? PeekTimeline.ENTER_MS : now - mMessageAt;
        long exit = mExitAt < 0L ? 0L : now - mExitAt;

        int saved = canvas.save();
        canvas.scale(mDensity, mDensity);
        drawFrame(canvas, entered, since, exit);
        canvas.restoreToCount(saved);

        if (mStill) return;
        if (mExitAt >= 0L || entered < PeekTimeline.ENTER_MS) {
            postInvalidateOnAnimation();
            return;
        }
        long wait = PeekTimeline.nextFrame(mMessage.level, since, mFirst);
        if (wait == 0L) postInvalidateOnAnimation();
        else if (wait != PeekTimeline.NONE) postInvalidateDelayed(wait);
    }

    private void drawFrame(Canvas canvas, long entered, long since, long exit) {
        float right = getWidth() / mDensity;
        float bottom = getHeight() / mDensity;
        float middle = bottom - mSlabHeight / 2f;
        float keyShown = KEY - KEY_HIDDEN;
        float key = PeekTimeline.keyIn(entered) * PeekTimeline.exitKey(exit);
        float open = PeekTimeline.slabOpen(entered) * PeekTimeline.exitSlab(exit);
        float text = mFirst || mStill ? 1f : PeekTimeline.newText(since);

        float width = mShownWidth = mFromWidth + (mMessage.width - mFromWidth) * (mFirst ? 1f : text);
        if (open > 0f) {
            float edge = right - keyShown - GAP;
            float left = edge - width * open;
            int saved = canvas.save();
            canvas.clipRect(0f, 0f, edge, bottom);
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(Brand.INK);
            canvas.drawRoundRect(left, bottom - mSlabHeight, left + width, bottom, RADIUS, RADIUS, mPaint);
            canvas.clipRect(left, 0f, Math.min(edge, left + width - PADDING / 2f), bottom);
            if (mPrevious != null && !mStill) {
                float old = PeekTimeline.oldText(since);
                if (old > 0f) mPrevious.draw(canvas, left + PADDING, middle, old);
                else mPrevious = null;
            }
            mMessage.draw(canvas, left + PADDING, middle, text);
            canvas.restoreToCount(saved);
        }

        float x = right - keyShown + KEY / 2f + (1f - key) * (keyShown + 1f);
        if ("error".equals(mMessage.level)) {
            Brand.drawFailure(canvas, mPaint, x, middle, KEY);
        } else {
            float y = middle - (mStill ? 0f : HOP * PeekTimeline.hop(mMessage.level, since, mFirst));
            Brand.drawKey(canvas, mPaint, x, y, KEY, mStill ? 0f : PeekTimeline.gaze(mMessage.level, since, mFirst));
        }
    }

    /** One message, measured once. */
    private final class Message {
        final String level;
        final float width;
        private final String mTitle;
        private final String mStatus;

        Message(NotificationPayload payload) {
            level = payload.getLevel();
            float statusLeft = (SHAPE + 8f) * mFontScale;
            mTitle = LineWrap.wrap(payload.getTitle(), mTitleMax, 1, mTitlePaint::measureText).get(0);
            mStatus = LineWrap.wrap(LevelMark.status(level, payload.getApp()), mTitleMax - statusLeft, 1, mStatusPaint::measureText).get(0);
            width = 2f * PADDING + Math.max(mTitlePaint.measureText(mTitle), statusLeft + mStatusPaint.measureText(mStatus));
            setContentDescription(mTitle + ". " + LevelMark.status(level, payload.getApp()));
        }

        void draw(Canvas canvas, float left, float middle, float alpha) {
            int visible = Math.round(255f * alpha);
            float s = mFontScale;
            mTitlePaint.setColor(Brand.PAPER);
            mTitlePaint.setAlpha(visible);
            canvas.drawText(mTitle, left, middle - 3f * s, mTitlePaint);
            mStatusPaint.setColor(Brand.SAGE);
            mStatusPaint.setAlpha(visible);
            canvas.drawText(mStatus, left + (SHAPE + 8f) * s, middle + 20f * s, mStatusPaint);
            LevelMark.draw(canvas, mPaint, level, left, middle + 7.5f * s, SHAPE * s, (Brand.SAGE & 0xFFFFFF) | visible << 24);
        }
    }
}
