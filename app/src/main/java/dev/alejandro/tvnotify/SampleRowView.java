package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One focusable row of the home screen. The focused row is the only lime one, which reads from across the room. */
final class SampleRowView extends LinearLayout {
    private static final float SHAPE = 22f;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GradientDrawable mFill = new GradientDrawable();
    private final TextView mName;
    private final TextView mHint;
    private final String mLevel;
    private final float mDensity;

    SampleRowView(Context context, String level, String name, String hint) {
        super(context);
        mLevel = level;
        mDensity = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Math.round(68 * mDensity), 0, Math.round(20 * mDensity), 0);
        setFocusable(true);
        setClickable(true);
        setWillNotDraw(false);
        mFill.setCornerRadius(12 * mDensity);
        setBackground(mFill);
        if (android.os.Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false);
        mName = line(name, 21f, 650);
        mHint = line(hint, 16f, 400);
        paintState(false);
    }

    private TextView line(String text, float size, int weight) {
        TextView view = new TextView(getContext());
        view.setTypeface(Brand.geist(getContext()));
        Brand.weight(view, weight);
        view.setTextSize(2, size);
        view.setMaxLines(1);
        view.setIncludeFontPadding(false);
        view.setPadding(0, Math.round(2 * mDensity), 0, Math.round(2 * mDensity));
        view.setText(text);
        addView(view);
        return view;
    }

    private void paintState(boolean focused) {
        mFill.setColor(focused ? Brand.KEY : Brand.INK_RAISED);
        mName.setTextColor(focused ? Brand.INK : Brand.PAPER);
        mHint.setTextColor(focused ? 0xFF2C3A14 : Brand.MUTED);
        invalidate();
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        paintState(focused);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = SHAPE * mDensity;
        LevelMark.draw(canvas, mPaint, mLevel, 24 * mDensity, (getHeight() - size) / 2f, size, isFocused() ? Brand.INK : Brand.SAGE);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }
}
