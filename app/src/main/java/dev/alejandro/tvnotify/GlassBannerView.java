package dev.alejandro.tvnotify;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The banner, in the Nothing style: a flat black card with a 1 px border (no shadow, blur or gradient), a status
 * dot, a mono label, the title and text in Space Grotesk, and a segmented bar that counts the seconds down.
 * The name is kept from the first version so BannerManager does not change.
 */
public class GlassBannerView extends FrameLayout {
    private final TextView mLabelView;
    private final TextView mTitleView;
    private final TextView mTextView;
    private final View mStatusDotView;
    private final SegmentedBar mProgressBar;
    private final LinearLayout mContentContainer;
    private final float mDensity;
    private ValueAnimator mCountdown;
    private NotificationPayload mPayload;

    public GlassBannerView(Context context) {
        super(context);
        mDensity = context.getResources().getDisplayMetrics().density;
        GradientDrawable card = new GradientDrawable();
        card.setColor(Nothing.BLACK);
        card.setCornerRadius(dp(12));
        card.setStroke(Math.max(1, dp(1)), Nothing.BORDER_VISIBLE);
        setBackground(card);
        setPadding(dp(24), dp(20), dp(24), dp(20));

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new FrameLayout.LayoutParams(-1, -2));

        mContentContainer = new LinearLayout(context);
        mContentContainer.setOrientation(LinearLayout.HORIZONTAL);
        column.addView(mContentContainer, new LinearLayout.LayoutParams(-1, -2));

        mStatusDotView = new View(context);
        LinearLayout.LayoutParams dot = new LinearLayout.LayoutParams(dp(10), dp(10));
        dot.topMargin = dp(3);
        dot.rightMargin = dp(16);
        mContentContainer.addView(mStatusDotView, dot);

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        mContentContainer.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));

        mLabelView = new TextView(context);
        Nothing.label(mLabelView, 12f);
        mLabelView.setMaxLines(1); // not setSingleLine: it would replace the all-caps transformation
        mLabelView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(mLabelView, new LinearLayout.LayoutParams(-1, -2));

        mTitleView = new TextView(context);
        mTitleView.setTypeface(Nothing.grotesk(context));
        Nothing.weight(mTitleView, 500);
        mTitleView.setTextSize(2, 22f);
        mTitleView.setTextColor(Nothing.DISPLAY);
        mTitleView.setIncludeFontPadding(false);
        mTitleView.setSingleLine(true);
        mTitleView.setEllipsize(TextUtils.TruncateAt.END);
        mTitleView.setPadding(0, dp(8), 0, 0);
        texts.addView(mTitleView, new LinearLayout.LayoutParams(-1, -2));

        mTextView = new TextView(context);
        mTextView.setTypeface(Nothing.grotesk(context));
        Nothing.weight(mTextView, 400);
        mTextView.setTextSize(2, 18f);
        mTextView.setTextColor(Nothing.TEXT_PRIMARY);
        mTextView.setIncludeFontPadding(false);
        mTextView.setLineSpacing(dp(2), 1f);
        mTextView.setMaxLines(2);
        mTextView.setEllipsize(TextUtils.TruncateAt.END);
        mTextView.setPadding(0, dp(6), 0, 0);
        texts.addView(mTextView, new LinearLayout.LayoutParams(-1, -2));

        mProgressBar = new SegmentedBar(context);
        LinearLayout.LayoutParams bar = new LinearLayout.LayoutParams(-1, dp(4));
        bar.topMargin = dp(18);
        column.addView(mProgressBar, bar);
    }

    public void bindPayload(NotificationPayload payload) {
        mPayload = payload;
        String level = payload.getLevel() == null ? NotificationPayload.DEFAULT_LEVEL : payload.getLevel();
        String app = payload.getApp();
        mLabelView.setText(app != null && !app.isEmpty() ? level + " / " + app : level);
        mTitleView.setText(payload.getTitle());
        String text = payload.getText();
        if (text != null && !text.isEmpty()) {
            mTextView.setText(text);
            mTextView.setVisibility(View.VISIBLE);
        } else {
            mTextView.setVisibility(View.GONE);
        }
        int color = payload.getLevelColor();
        mStatusDotView.setBackground(new DotDrawable(color));
        mProgressBar.setLitColor(color);
    }

    /** Swaps the content of a banner that is already on screen: fade out, rebind, fade in, restart the countdown. */
    public void updatePayload(final NotificationPayload payload) {
        mContentContainer.animate().alpha(0.2f).setDuration(120L).withEndAction(new Runnable() {
            @Override
            public void run() {
                bindPayload(payload);
                mContentContainer.animate().alpha(1f).setDuration(160L).start();
            }
        }).start();
        startCountdown(payload.getSeconds());
    }

    /** Opacity only: elements fade, they do not slide or scale. */
    public void startEntranceAnimation() {
        setAlpha(0f);
        animate().alpha(1f).setDuration(200L).setInterpolator(new LinearInterpolator()).start();
        if (mPayload != null) {
            startCountdown(mPayload.getSeconds());
        }
    }

    public void startExitAnimation(final Runnable end) {
        animate().alpha(0f).setDuration(200L).setInterpolator(new LinearInterpolator()).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (end != null) {
                    end.run();
                }
            }
        }).start();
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
                mProgressBar.setProgress((Float) animation.getAnimatedValue());
            }
        });
        mCountdown.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mCountdown != null) {
            mCountdown.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(96));
        int mode = MeasureSpec.getMode(widthSpec);
        int size = MeasureSpec.getSize(widthSpec);
        if (mode == MeasureSpec.EXACTLY || mode == MeasureSpec.AT_MOST) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(Math.min(size, width), mode), heightSpec);
        } else {
            super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), heightSpec);
        }
    }

    private int dp(float value) {
        return Math.round(value * mDensity);
    }

    /** A solid dot: the one colour on the card, which says the level. */
    private static class DotDrawable extends android.graphics.drawable.Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotDrawable(int color) {
            paint.setColor(color);
        }

        @Override
        public void draw(Canvas canvas) {
            float r = Math.min(getBounds().width(), getBounds().height()) / 2f;
            canvas.drawCircle(getBounds().centerX(), getBounds().centerY(), r, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }
}
