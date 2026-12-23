package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One focusable row of the home screen. Focus turns it white and lifts it, which reads from across the room. */
final class SampleRowView extends LinearLayout {
    private static final float FOCUSED_SCALE = 1.045f;
    private static final int IDLE_FILL = 0xFF191B1B;
    private static final int FOCUSED_FILL = 0xFFF4F8F3;
    private static final int FOCUSED_INK = 0xFF0C1716;

    private final Paint mDots = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GradientDrawable mFill = new GradientDrawable();
    private final TextView mName;
    private final TextView mHint;
    private final String mLevel;
    private final float mDensity;
    private Runnable mOnFocused;

    SampleRowView(Context context, String level, String name, String hint) {
        super(context);
        mLevel = level;
        mDensity = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Math.round(88 * mDensity), 0, Math.round(20 * mDensity), 0);
        setFocusable(true);
        setClickable(true);
        setWillNotDraw(false);
        mFill.setCornerRadius(20 * mDensity);
        setBackground(mFill);
        if (android.os.Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false);
        mName = line(name, 22f, 700);
        mHint = line(hint, 16f, 400);
        paintState(false);
    }

    void setOnFocused(Runnable onFocused) {
        mOnFocused = onFocused;
    }

    private TextView line(String text, float size, int weight) {
        TextView view = new TextView(getContext());
        view.setTypeface(Nothing.grotesk(getContext()));
        Nothing.weight(view, weight);
        view.setTextSize(2, size);
        view.setIncludeFontPadding(false);
        view.setMaxLines(1);
        view.setText(text);
        addView(view);
        return view;
    }

    private void paintState(boolean focused) {
        mFill.setColor(focused ? FOCUSED_FILL : IDLE_FILL);
        mName.setTextColor(focused ? FOCUSED_INK : 0xFFFFFFFF);
        mHint.setTextColor(focused ? 0xFF3F4E4B : 0xFFBCC8C4);
        invalidate();
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        paintState(focused);
        float scale = focused ? FOCUSED_SCALE : 1f;
        animate().scaleX(scale).scaleY(scale).setDuration(220L).setInterpolator(new DecelerateInterpolator(2.5f)).start();
        if (focused && mOnFocused != null) mOnFocused.run();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean focused = isFocused();
        DotIcon.drawStill(canvas, mDots, 46 * mDensity, getHeight() / 2f, 4.4f * mDensity, DotIcon.pattern(mLevel),
                focused ? inkFor(mLevel) : NotificationPayload.getColorForLevel(mLevel), focused ? 0x1F000000 : 0x26FFFFFF);
    }

    /** The level colours are made for black; on the white focused row they need a darker version. */
    private static int inkFor(String level) {
        if ("ok".equals(level)) return 0xFF0B7A43;
        if ("warn".equals(level)) return 0xFF955800;
        if ("error".equals(level)) return 0xFFBD2A1D;
        return 0xFF1261B0;
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }
}
