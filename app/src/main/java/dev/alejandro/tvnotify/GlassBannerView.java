package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class GlassBannerView extends FrameLayout {
    private final TextView mAppView;
    private final Paint mBaseWhitePaint;
    private final RectF mCardRect;
    private final LinearLayout mContentContainer;
    private final float mCornerRadius;
    private final float mDensity;
    private final Paint mGradientPaint;
    private NotificationPayload mPayload;
    private final View mProgressBar;
    private final Paint mScrimPaint;
    private final int mShadowPadding;
    private final Paint mShadowPaint;
    private final RectF mShadowRect;
    private final View mStatusDotView;
    private final Paint mStrokePaint;
    private final RectF mStrokeRect;
    private final float mStrokeWidth;
    private final TextView mTextView;
    private final TextView mTitleView;

    public GlassBannerView(Context context) {
        super(context);
        this.mCardRect = new RectF();
        this.mStrokeRect = new RectF();
        this.mShadowRect = new RectF();
        Paint paint = new Paint(1);
        this.mShadowPaint = paint;
        Paint paint2 = new Paint(1);
        this.mScrimPaint = paint2;
        Paint paint3 = new Paint(1);
        this.mBaseWhitePaint = paint3;
        Paint paint4 = new Paint(1);
        this.mGradientPaint = paint4;
        Paint paint5 = new Paint(1);
        this.mStrokePaint = paint5;
        this.mDensity = context.getResources().getDisplayMetrics().density;
        int iDpToPx = dpToPx(8.0f);
        this.mShadowPadding = iDpToPx;
        this.mCornerRadius = dpToPx(28.0f);
        float fDpToPx = dpToPx(1.0f);
        this.mStrokeWidth = fDpToPx;
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        paint2.setStyle(Paint.Style.FILL);
        paint2.setColor(1191182336);
        paint3.setStyle(Paint.Style.FILL);
        paint3.setColor(704643071);
        paint4.setStyle(Paint.Style.FILL);
        paint5.setStyle(Paint.Style.STROKE);
        paint5.setStrokeWidth(fDpToPx);
        paint.setStyle(Paint.Style.FILL);
        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.setClipChildren(false);
        frameLayout.setClipToPadding(false);
        frameLayout.setPadding(dpToPx(22.0f), dpToPx(14.0f), dpToPx(24.0f), dpToPx(16.0f));
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(iDpToPx, iDpToPx, iDpToPx, iDpToPx);
        addView(frameLayout, layoutParams);
        LinearLayout linearLayout = new LinearLayout(context);
        this.mContentContainer = linearLayout;
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        frameLayout.addView(linearLayout, new FrameLayout.LayoutParams(-1, -2));
        View view = new View(context);
        this.mStatusDotView = view;
        int iDpToPx2 = dpToPx(14.0f);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(iDpToPx2, iDpToPx2);
        layoutParams2.gravity = 49;
        layoutParams2.rightMargin = dpToPx(16.0f);
        layoutParams2.topMargin = dpToPx(4.0f);
        linearLayout.addView(view, layoutParams2);
        LinearLayout linearLayout2 = new LinearLayout(context);
        linearLayout2.setOrientation(1);
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView = new TextView(context);
        this.mAppView = textView;
        textView.setTextSize(2, 13.0f);
        textView.setTextColor(-1929379841);
        textView.setTypeface(Typeface.create("sans-serif", 0));
        textView.setSingleLine(true);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setPadding(0, 0, 0, dpToPx(1.0f));
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(-1, -2));
        TextView textView2 = new TextView(context);
        this.mTitleView = textView2;
        textView2.setTextSize(2, 22.0f);
        textView2.setTextColor(-1);
        textView2.setTypeface(Typeface.create("sans-serif-medium", 0));
        textView2.setSingleLine(true);
        textView2.setEllipsize(TextUtils.TruncateAt.END);
        linearLayout2.addView(textView2, new LinearLayout.LayoutParams(-1, -2));
        TextView textView3 = new TextView(context);
        this.mTextView = textView3;
        textView3.setTextSize(2, 18.0f);
        textView3.setTextColor(-939524097);
        textView3.setTypeface(Typeface.create("sans-serif", 0));
        textView3.setMaxLines(2);
        textView3.setEllipsize(TextUtils.TruncateAt.END);
        textView3.setPadding(0, dpToPx(3.0f), 0, 0);
        linearLayout2.addView(textView3, new LinearLayout.LayoutParams(-1, -2));
        View view2 = new View(context);
        this.mProgressBar = view2;
        FrameLayout.LayoutParams layoutParams3 = new FrameLayout.LayoutParams(-1, dpToPx(2.0f));
        layoutParams3.gravity = 80;
        layoutParams3.leftMargin = dpToPx(28.0f);
        layoutParams3.rightMargin = dpToPx(28.0f);
        layoutParams3.bottomMargin = dpToPx(1.0f);
        frameLayout.addView(view2, layoutParams3);
    }

    public void bindPayload(NotificationPayload notificationPayload) {
        this.mPayload = notificationPayload;
        if (notificationPayload.getApp() != null && !notificationPayload.getApp().isEmpty()) {
            this.mAppView.setText(notificationPayload.getApp());
            this.mAppView.setVisibility(0);
        } else {
            this.mAppView.setVisibility(8);
        }
        this.mTitleView.setText(notificationPayload.getTitle());
        if (notificationPayload.getText() != null && !notificationPayload.getText().isEmpty()) {
            this.mTextView.setText(notificationPayload.getText());
            this.mTextView.setVisibility(0);
        } else {
            this.mTextView.setVisibility(8);
        }
        int levelColor = notificationPayload.getLevelColor();
        this.mStatusDotView.setBackground(new StatusDotDrawable(levelColor, this.mDensity));
        this.mProgressBar.setBackgroundColor((levelColor & 16777215) | 1879048192);
    }

    /* JADX WARN: Failed to analyze thrown exceptions
    java.util.ConcurrentModificationException
    	at java.base/java.util.ArrayList$Itr.checkForComodification(ArrayList.java:1013)
    	at java.base/java.util.ArrayList$Itr.next(ArrayList.java:967)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.processInstructions(MethodThrowsVisitor.java:130)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.visit(MethodThrowsVisitor.java:68)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.checkInsn(MethodThrowsVisitor.java:178)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.processInstructions(MethodThrowsVisitor.java:131)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.visit(MethodThrowsVisitor.java:68)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.checkInsn(MethodThrowsVisitor.java:178)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.processInstructions(MethodThrowsVisitor.java:131)
    	at jadx.core.dex.visitors.MethodThrowsVisitor.visit(MethodThrowsVisitor.java:68)
     */
    public void updatePayload(final NotificationPayload notificationPayload) {
        this.mContentContainer.animate().alpha(0.2f).setDuration(120L).withEndAction(new Runnable() {
            @Override // java.lang.Runnable
            public void run() {
                GlassBannerView.this.bindPayload(notificationPayload);
                GlassBannerView.this.mContentContainer.animate().alpha(1.0f).setDuration(160L).start();
            }
        }).start();
        this.mProgressBar.animate().cancel();
        this.mProgressBar.setPivotX(0.0f);
        this.mProgressBar.setScaleX(1.0f);
        this.mProgressBar.animate().scaleX(0.0f).setDuration(((long) notificationPayload.getSeconds()) * 1000).setInterpolator(new LinearInterpolator()).start();
    }

    public void startEntranceAnimation() {
        setAlpha(0.0f);
        setTranslationY(-dpToPx(16.0f));
        setScaleX(0.96f);
        setScaleY(0.96f);
        animate().alpha(1.0f).translationY(0.0f).scaleX(1.0f).scaleY(1.0f).setDuration(320L).setInterpolator(new DecelerateInterpolator(1.8f)).start();
        if (this.mPayload != null) {
            this.mProgressBar.setPivotX(0.0f);
            this.mProgressBar.setScaleX(1.0f);
            this.mProgressBar.animate().scaleX(0.0f).setDuration(((long) this.mPayload.getSeconds()) * 1000).setInterpolator(new LinearInterpolator()).start();
        }
    }

    public void startExitAnimation(final Runnable runnable) {
        animate().alpha(0.0f).translationY(-dpToPx(8.0f)).setDuration(220L).setInterpolator(new DecelerateInterpolator(1.5f)).withEndAction(new Runnable() {
            @Override // java.lang.Runnable
            public void run() {
                Runnable runnable2 = runnable;
                if (runnable2 != null) {
                    runnable2.run();
                }
            }
        }).start();
    }

    @Override // android.widget.FrameLayout, android.view.View
    protected void onMeasure(int i, int i2) {
        int iMakeMeasureSpec;
        int iMin = Math.min(dpToPx(560.0f), getResources().getDisplayMetrics().widthPixels - dpToPx(96.0f)) + (this.mShadowPadding * 2);
        int mode = View.MeasureSpec.getMode(i);
        int size = View.MeasureSpec.getSize(i);
        if (mode == 1073741824 || mode == Integer.MIN_VALUE) {
            iMakeMeasureSpec = View.MeasureSpec.makeMeasureSpec(Math.min(size, iMin), mode);
        } else {
            iMakeMeasureSpec = View.MeasureSpec.makeMeasureSpec(iMin, Integer.MIN_VALUE);
        }
        super.onMeasure(iMakeMeasureSpec, i2);
    }

    @Override // android.view.View
    protected void onSizeChanged(int i, int i2, int i3, int i4) {
        super.onSizeChanged(i, i2, i3, i4);
        RectF rectF = this.mCardRect;
        int i5 = this.mShadowPadding;
        rectF.set(i5, i5, i - i5, i2 - i5);
        float f = this.mStrokeWidth / 2.0f;
        this.mStrokeRect.set(this.mCardRect.left + f, this.mCardRect.top + f, this.mCardRect.right - f, this.mCardRect.bottom - f);
        this.mGradientPaint.setShader(new LinearGradient(0.0f, this.mCardRect.top, 0.0f, this.mCardRect.bottom, 956301311, 352321535, Shader.TileMode.CLAMP));
        this.mStrokePaint.setShader(new LinearGradient(0.0f, this.mCardRect.top, 0.0f, this.mCardRect.bottom, 1946157055, 352321535, Shader.TileMode.CLAMP));
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (this.mCardRect.isEmpty()) {
            return;
        }
        this.mShadowRect.set(this.mCardRect.left - dpToPx(5.0f), this.mCardRect.top - dpToPx(3.0f), this.mCardRect.right + dpToPx(5.0f), this.mCardRect.bottom + dpToPx(6.0f));
        this.mShadowPaint.setColor(167772160);
        canvas.drawRoundRect(this.mShadowRect, this.mCornerRadius + dpToPx(4.0f), this.mCornerRadius + dpToPx(4.0f), this.mShadowPaint);
        this.mShadowRect.set(this.mCardRect.left - dpToPx(3.0f), this.mCardRect.top - dpToPx(1.0f), this.mCardRect.right + dpToPx(3.0f), this.mCardRect.bottom + dpToPx(4.0f));
        this.mShadowPaint.setColor(335544320);
        canvas.drawRoundRect(this.mShadowRect, this.mCornerRadius + dpToPx(2.0f), this.mCornerRadius + dpToPx(2.0f), this.mShadowPaint);
        this.mShadowRect.set(this.mCardRect.left - dpToPx(1.0f), this.mCardRect.top + dpToPx(1.0f), this.mCardRect.right + dpToPx(1.0f), this.mCardRect.bottom + dpToPx(3.0f));
        this.mShadowPaint.setColor(687865856);
        RectF rectF = this.mShadowRect;
        float f = this.mCornerRadius;
        canvas.drawRoundRect(rectF, f, f, this.mShadowPaint);
        RectF rectF2 = this.mCardRect;
        float f2 = this.mCornerRadius;
        canvas.drawRoundRect(rectF2, f2, f2, this.mScrimPaint);
        RectF rectF3 = this.mCardRect;
        float f3 = this.mCornerRadius;
        canvas.drawRoundRect(rectF3, f3, f3, this.mBaseWhitePaint);
        RectF rectF4 = this.mCardRect;
        float f4 = this.mCornerRadius;
        canvas.drawRoundRect(rectF4, f4, f4, this.mGradientPaint);
        RectF rectF5 = this.mStrokeRect;
        float f5 = this.mCornerRadius;
        float f6 = this.mStrokeWidth;
        canvas.drawRoundRect(rectF5, f5 - (f6 / 2.0f), f5 - (f6 / 2.0f), this.mStrokePaint);
    }

    private int dpToPx(float f) {
        return Math.round(f * this.mDensity);
    }

    private static class StatusDotDrawable extends Drawable {
        private final int mColor;
        private final float mDensity;
        private final Paint mPaint = new Paint(1);

        @Override // android.graphics.drawable.Drawable
        public int getOpacity() {
            return -3;
        }

        public StatusDotDrawable(int i, float f) {
            this.mColor = i;
            this.mDensity = f;
        }

        @Override // android.graphics.drawable.Drawable
        public void draw(Canvas canvas) {
            float fCenterX = getBounds().centerX();
            float fCenterY = getBounds().centerY();
            float fMin = Math.min(fCenterX, fCenterY) - (this.mDensity * 1.5f);
            this.mPaint.setStyle(Paint.Style.STROKE);
            this.mPaint.setStrokeWidth(this.mDensity * 2.0f);
            this.mPaint.setColor((this.mColor & 16777215) | 1291845632);
            canvas.drawCircle(fCenterX, fCenterY, fMin, this.mPaint);
            this.mPaint.setStyle(Paint.Style.FILL);
            this.mPaint.setColor(this.mColor);
            canvas.drawCircle(fCenterX, fCenterY, fMin - (this.mDensity * 1.0f), this.mPaint);
        }

        @Override // android.graphics.drawable.Drawable
        public void setAlpha(int i) {
            this.mPaint.setAlpha(i);
        }

        @Override // android.graphics.drawable.Drawable
        public void setColorFilter(ColorFilter colorFilter) {
            this.mPaint.setColorFilter(colorFilter);
        }
    }
}
