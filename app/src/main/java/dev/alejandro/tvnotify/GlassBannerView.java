package dev.alejandro.tvnotify;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The banner, in the Nothing style: a flat, semi-transparent "eyebrow" tab that hangs from the top edge of the
 * screen. Its top corners flare out into the screen edge (no border there) and its bottom corners are rounded.
 * The border doubles as the countdown: the lit stretch is centred on the bottom edge and shrinks toward it.
 * The name is kept from the first version so BannerManager does not change.
 */
public class GlassBannerView extends FrameLayout {
    private static final long ENTER_MS = 520L;
    private static final long EXIT_MS = 340L;
    private static final float CAPSULE_X = 0.55f; // width of the capsule the tab grows from
    private static final float CAPSULE_Y = 0.2f; // height of that capsule
    private static final float SLIDE_DP = 36f; // how far above its place the tab starts and ends
    private static final float FLARE_DP = 20f;
    private static final float CORNER_DP = 24f;

    private final TextView mTitleView;
    private final TextView mTextView;
    private final TextView mChipView;
    private final LinearLayout mContentContainer;
    private final BellDrawable mBellDrawable;
    private final float mDensity;
    private final Path mBodyPath = new Path();
    private final Path mBorderPath = new Path();
    private final Path mProgressPath = new Path();
    private final Paint mFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mProgressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private PathMeasure mBorderMeasure;
    private float mProgress = 1f;
    private ValueAnimator mCountdown;
    private ValueAnimator mMotion; // the enter or exit spring, one at a time
    private Runnable mOnExpired;
    private NotificationPayload mPayload;

    public GlassBannerView(Context context) {
        super(context);
        mDensity = context.getResources().getDisplayMetrics().density;

        setWillNotDraw(false);
        setPadding(dp(FLARE_DP) + dp(18), dp(10), dp(FLARE_DP) + dp(20), dp(12));

        mFillPaint.setStyle(Paint.Style.FILL);
        mFillPaint.setColor(0xB3000000);

        mBorderPaint.setStyle(Paint.Style.STROKE);
        mBorderPaint.setStrokeWidth(Math.max(1f, dp(1)));
        mBorderPaint.setStrokeCap(Paint.Cap.ROUND);
        mBorderPaint.setStrokeJoin(Paint.Join.ROUND);
        mBorderPaint.setColor(Nothing.BORDER_VISIBLE);

        mProgressPaint.setStyle(Paint.Style.STROKE);
        mProgressPaint.setStrokeWidth(Math.max(1f, dp(2)));
        mProgressPaint.setStrokeCap(Paint.Cap.BUTT); // a round cap would leave a dot after the border has run out
        mProgressPaint.setStrokeJoin(Paint.Join.ROUND);
        mProgressPaint.setColor(Nothing.DISPLAY);

        mContentContainer = new LinearLayout(context);
        mContentContainer.setOrientation(LinearLayout.HORIZONTAL);
        mContentContainer.setGravity(Gravity.CENTER_VERTICAL);
        addView(mContentContainer, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        mBellDrawable = new BellDrawable();
        View icon = new View(context);
        icon.setBackground(mBellDrawable);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(26), dp(26));
        iconParams.rightMargin = dp(14);
        iconParams.gravity = Gravity.CENTER_VERTICAL;
        mContentContainer.addView(icon, iconParams);

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        mContentContainer.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        mTitleView = new TextView(context);
        mTitleView.setTypeface(Nothing.grotesk(context));
        Nothing.weight(mTitleView, 500);
        mTitleView.setTextSize(2, 16f);
        mTitleView.setTextColor(Nothing.DISPLAY);
        mTitleView.setIncludeFontPadding(false);
        mTitleView.setMaxLines(1);
        mTitleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(mTitleView, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        mTextView = new TextView(context);
        mTextView.setTypeface(Nothing.grotesk(context));
        Nothing.weight(mTextView, 400);
        mTextView.setTextSize(2, 14f);
        mTextView.setTextColor(Nothing.TEXT_SECONDARY);
        mTextView.setIncludeFontPadding(false);
        mTextView.setMaxLines(1);
        mTextView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        textParams.topMargin = dp(2);
        texts.addView(mTextView, textParams);

        mChipView = new TextView(context);
        Nothing.label(mChipView, 11f);
        mChipView.setMaxLines(1);
        GradientDrawable chip = new GradientDrawable();
        chip.setColor(Color.TRANSPARENT);
        chip.setCornerRadius(dp(999));
        chip.setStroke(Math.max(1, dp(1)), Nothing.BORDER_VISIBLE);
        mChipView.setBackground(chip);
        mChipView.setPadding(dp(10), dp(4), dp(10), dp(4));
        mChipView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        chipParams.leftMargin = dp(16);
        chipParams.gravity = Gravity.CENTER_VERTICAL;
        mContentContainer.addView(mChipView, chipParams);
    }

    public void bindPayload(NotificationPayload payload) {
        mPayload = payload;
        mTitleView.setText(payload.getTitle());
        String text = payload.getText();
        if (text != null && !text.isEmpty()) {
            mTextView.setText(text);
            mTextView.setVisibility(View.VISIBLE);
        } else {
            mTextView.setVisibility(View.GONE);
        }
        String level = payload.getLevel() == null ? NotificationPayload.DEFAULT_LEVEL : payload.getLevel();
        mChipView.setText(level);
        int color = payload.getLevelColor();
        mBellDrawable.setBadgeColor(color);
        mProgressPaint.setColor(color);
    }

    /** Swaps the content of a banner that is already on screen: fade out, rebind, fade in, restart the countdown. */
    public void updatePayload(final NotificationPayload payload) {
        mContentContainer.animate().alpha(0f).setDuration(120L).withEndAction(new Runnable() {
            @Override
            public void run() {
                bindPayload(payload);
                mContentContainer.animate().alpha(1f).setDuration(160L).start();
            }
        }).start();
        startCountdown(payload.getSeconds());
    }

    /** Called once when the countdown reaches the end, so the banner closes exactly when its border runs out. */
    public void setOnExpired(Runnable onExpired) {
        mOnExpired = onExpired;
    }

    /**
     * Drop-down: the tab slides out of the top edge, grows from a small capsule (scale Y from the top, scale X from
     * the centre) and fades in, settling with a slight elastic bounce. The countdown starts with it.
     */
    public void startEntranceAnimation() {
        applyMotion(0f, 0f);
        runMotion(ENTER_MS, 0.7f, 13f, false, null);
        if (mPayload != null) {
            startCountdown(mPayload.getSeconds());
        }
    }

    /** Retraction: a spring contracts the tab toward its centre, it slides back up into the top edge and fades out. */
    public void startExitAnimation(final Runnable end) {
        if (mCountdown != null) {
            mCountdown.cancel();
        }
        runMotion(EXIT_MS, 0.85f, 12f, true, end);
    }

    /** 0 = hidden capsule at the top edge, 1 = resting tab; [fade] is the linear 0..1 opacity. */
    private void applyMotion(float spring, float fade) {
        setScaleX(CAPSULE_X + (1f - CAPSULE_X) * spring);
        setScaleY(CAPSULE_Y + (1f - CAPSULE_Y) * spring);
        setTranslationY(-dp(SLIDE_DP) * (1f - spring));
        setAlpha(Math.max(0f, Math.min(1f, fade)));
    }

    private void runMotion(long duration, final float zeta, final float omega, final boolean leaving, final Runnable end) {
        if (mMotion != null) {
            mMotion.cancel();
        }
        mMotion = ValueAnimator.ofFloat(0f, 1f);
        mMotion.setDuration(duration);
        mMotion.setInterpolator(new LinearInterpolator());
        mMotion.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float t = (Float) animation.getAnimatedValue();
                float spring = Spring.value(t, zeta, omega);
                if (leaving) {
                    applyMotion(1f - spring, 1f - t);
                } else {
                    applyMotion(spring, t * 2.5f);
                }
            }
        });
        mMotion.addListener(new AnimatorListenerAdapter() {
            private boolean mCanceled;

            @Override
            public void onAnimationCancel(Animator animation) {
                mCanceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!mCanceled && end != null) {
                    end.run();
                }
            }
        });
        mMotion.start();
    }

    private void startCountdown(int seconds) {
        if (mCountdown != null) {
            mCountdown.cancel();
        }
        mCountdown = ValueAnimator.ofFloat(1f, 0f);
        mCountdown.setDuration(seconds * 1000L);
        mCountdown.setInterpolator(new LinearInterpolator());
        mCountdown.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                mProgress = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        mCountdown.addListener(new AnimatorListenerAdapter() {
            private boolean mCanceled;

            @Override
            public void onAnimationCancel(Animator animation) {
                mCanceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!mCanceled && mOnExpired != null) {
                    mOnExpired.run();
                }
            }
        });
        mCountdown.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mCountdown != null) {
            mCountdown.cancel();
        }
        if (mMotion != null) {
            mMotion.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }
        setPivotX(w / 2f); // scale X from the centre, scale Y from the top edge
        setPivotY(0f);
        buildOutline(mBodyPath, w, h, true);
        buildOutline(mBorderPath, w, h, false);
        mBorderMeasure = new PathMeasure(mBorderPath, false);
        mProgressPath.reset();
    }

    /** Builds one outline: the closed body (fill) or the open border (stroke, no top edge). */
    private void buildOutline(Path path, int w, int h, boolean close) {
        float f = dp(FLARE_DP);
        float r = dp(CORNER_DP);
        RectF arc = new RectF();
        path.reset();
        path.moveTo(0f, 0f);
        arc.set(-f, 0f, f, 2f * f);
        path.arcTo(arc, 270f, 90f);
        path.lineTo(f, h - r);
        arc.set(f, h - 2f * r, f + 2f * r, h);
        path.arcTo(arc, 180f, -90f); // left side down to the bottom edge: counter-clockwise on screen
        path.lineTo(w - f - r, h);
        arc.set(w - f - 2f * r, h - 2f * r, w - f, h);
        path.arcTo(arc, 90f, -90f); // bottom edge up to the right side
        path.lineTo(w - f, f);
        arc.set(w - f, 0f, w + f, 2f * f);
        path.arcTo(arc, 180f, 90f);
        if (close) {
            path.close();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mBodyPath.isEmpty()) {
            return;
        }
        canvas.drawPath(mBodyPath, mFillPaint);
        canvas.drawPath(mBorderPath, mBorderPaint);
        if (mBorderMeasure == null || mProgress <= 0f) {
            return;
        }
        float length = mBorderMeasure.getLength();
        if (length <= 0f) {
            return;
        }
        float[] range = BorderProgress.litRange(length, mProgress);
        if (range[1] - range[0] < mDensity) {
            return;
        }
        mProgressPath.reset();
        if (mBorderMeasure.getSegment(range[0], range[1], mProgressPath, true)) {
            canvas.drawPath(mProgressPath, mProgressPaint);
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int mode = MeasureSpec.getMode(widthSpec);
        if (mode == MeasureSpec.EXACTLY) {
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        int flare = dp(FLARE_DP);
        int minimum = dp(300) + 2 * flare;
        int maximum = dp(480) + 2 * flare;
        int screenCap = getResources().getDisplayMetrics().widthPixels - dp(96);
        int cap = Math.min(maximum, screenCap);
        if (mode == MeasureSpec.AT_MOST) {
            cap = Math.min(cap, MeasureSpec.getSize(widthSpec));
        }
        int lower = Math.min(minimum, cap);

        // Measure the row without a width limit first: a weighted child inside an AT_MOST row would stretch
        // to the cap, so the natural width is what lets the tab wrap between the minimum and the maximum.
        int unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        mContentContainer.measure(unbounded, unbounded);
        int natural = getPaddingLeft() + mContentContainer.getMeasuredWidth() + getPaddingRight();
        int width = Math.max(lower, Math.min(natural, cap));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightSpec);
    }

    private int dp(float value) {
        return Math.round(value * mDensity);
    }

    /** A monoline bell with a solid level-coloured badge at its top-right, drawn in a 26-unit box. */
    private static class BellDrawable extends Drawable {
        private final Paint mStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mBadgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mBellPath = new Path();
        private final Path mClapperPath = new Path();

        BellDrawable() {
            mStrokePaint.setStyle(Paint.Style.STROKE);
            mStrokePaint.setStrokeWidth(1.5f);
            mStrokePaint.setStrokeCap(Paint.Cap.ROUND);
            mStrokePaint.setStrokeJoin(Paint.Join.ROUND);
            mStrokePaint.setColor(Nothing.TEXT_PRIMARY);

            mBadgePaint.setStyle(Paint.Style.FILL);
            mBadgePaint.setColor(Nothing.TEXT_PRIMARY);

            mBellPath.moveTo(13f, 4.6f);
            mBellPath.lineTo(13f, 5.6f);
            mBellPath.moveTo(7f, 18.4f);
            mBellPath.lineTo(7f, 12f);
            mBellPath.cubicTo(7f, 8.2f, 9.6f, 5.8f, 13f, 5.8f);
            mBellPath.cubicTo(16.4f, 5.8f, 19f, 8.2f, 19f, 12f);
            mBellPath.lineTo(19f, 18.4f);
            mBellPath.quadTo(19f, 19.8f, 21f, 20.4f);
            mBellPath.lineTo(5f, 20.4f);
            mBellPath.quadTo(7f, 19.8f, 7f, 18.4f);

            mClapperPath.moveTo(11f, 21.2f);
            mClapperPath.quadTo(13f, 23.2f, 15f, 21.2f);
        }

        void setBadgeColor(int color) {
            mBadgePaint.setColor(color);
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float size = Math.min(bounds.width(), bounds.height());
            if (size <= 0f) {
                return;
            }
            float scale = size / 26f;
            canvas.save();
            canvas.translate(bounds.left + (bounds.width() - size) / 2f, bounds.top + (bounds.height() - size) / 2f);
            canvas.scale(scale, scale);
            canvas.drawPath(mBellPath, mStrokePaint);
            canvas.drawPath(mClapperPath, mStrokePaint);
            canvas.drawCircle(22f, 4f, 4f, mBadgePaint);
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha) {
            mStrokePaint.setAlpha(alpha);
            mBadgePaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
            mStrokePaint.setColorFilter(filter);
            mBadgePaint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }
}
