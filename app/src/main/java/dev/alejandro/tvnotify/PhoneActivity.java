package dev.alejandro.tvnotify;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Date;
import java.util.TimeZone;

/** The frame of every phone screen: a strip behind the status bar, content that scrolls and buttons that stay below. */
abstract class PhoneActivity extends Activity {
    private View mStrip;
    private ScrollView mScroll;
    LinearLayout content;
    LinearLayout footer;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout page = column();
        page.setBackgroundColor(getColor(R.color.phone_background));
        mStrip = new View(this);
        page.addView(mStrip, new LinearLayout.LayoutParams(-1, 0));
        mScroll = new ScrollView(this);
        mScroll.setFillViewport(true);
        content = column();
        mScroll.addView(content);
        page.addView(mScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        footer = column();
        page.addView(footer, new LinearLayout.LayoutParams(-1, -2));
        page.setOnApplyWindowInsetsListener((view, insets) -> {
            Rect bars = bars(insets);
            page.setPadding(bars.left, 0, bars.right, bars.bottom);
            mStrip.getLayoutParams().height = bars.top;
            mStrip.requestLayout();
            return insets;
        });
        setContentView(page);
        drawBehindBars();
        clear(getColor(R.color.phone_background), !night());
    }

    /** Empties the screen. [strip] colours the status bar, whose icons are dark when [darkIcons]. */
    void clear(int strip, boolean darkIcons) {
        content.removeAllViews();
        footer.removeAllViews();
        footer.setPadding(0, 0, 0, 0);
        mStrip.setBackgroundColor(strip);
        View decor = getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility() & ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        if (darkIcons) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (!night() && Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        decor.setSystemUiVisibility(flags);
    }

    void scrollToTop() {
        mScroll.scrollTo(0, 0);
    }

    @SuppressWarnings("deprecation") // the only way that also works on Android 7 to 10
    private void drawBehindBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION : 0));
        if (Build.VERSION.SDK_INT >= 26) getWindow().setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
    }

    @SuppressWarnings("deprecation")
    private static Rect bars(WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new Rect(bars.left, bars.top, bars.right, bars.bottom);
        }
        return new Rect(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
    }

    boolean night() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    int dp(float value) {
        return Brand.dp(this, value);
    }

    LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    /** Layout for a block of the page: full width, with the page's side margins. */
    LinearLayout.LayoutParams block(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(16), dp(top), dp(16), 0);
        return params;
    }

    LinearLayout.LayoutParams under(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        return params;
    }

    TextView text(CharSequence value, float size, int weight, int color) {
        TextView view = new TextView(this);
        view.setTypeface(Brand.geist(this));
        Brand.weight(view, weight);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setText(value);
        return view;
    }

    TextView soft(CharSequence value, float size) {
        TextView view = text(value, size, 400, getColor(R.color.phone_soft));
        view.setLineSpacing(0, 1.12f);
        return view;
    }

    void heading(TextView view) {
        if (Build.VERSION.SDK_INT >= 28) view.setAccessibilityHeading(true);
    }

    void section(CharSequence title) {
        TextView view = text(title, 14, 500, getColor(R.color.phone_soft));
        heading(view);
        content.addView(view, block(22));
    }

    /** The shape and the word of a level. */
    TextView status(String level, CharSequence word, int color) {
        TextView view = text(word, 14, 500, color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setCompoundDrawablePadding(dp(7));
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(new Mark(level, color, dp(14)), null, null, null);
        return view;
    }

    int levelColor(String level) {
        if ("ok".equals(level)) return getColor(R.color.phone_ok);
        if ("warn".equals(level)) return getColor(R.color.phone_warn);
        return getColor("error".equals(level) ? R.color.phone_error : R.color.phone_soft);
    }

    LinearLayout card() {
        LinearLayout card = column();
        card.setBackground(rounded(getColor(R.color.phone_surface), 12));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        return card;
    }

    GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    void makeButton(View view, Drawable shape, int radius, int touch, View.OnClickListener action) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(touch), shape, rounded(0xFFFFFFFF, radius)));
        view.setOnClickListener(action);
        view.setFocusable(true);
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
    }

    /** The one main button of a screen carries Key's small square. */
    View mainButton(int text, View.OnClickListener action) {
        return button(text, getColor(R.color.phone_action), getColor(R.color.phone_on_action), getColor(R.color.phone_dot), action);
    }

    View inkButton(int text, View.OnClickListener action) {
        return button(text, Brand.INK, Brand.PAPER, Brand.KEY, action);
    }

    View plainButton(int text, View.OnClickListener action) {
        return button(text, 0, getColor(R.color.phone_text), 0, action);
    }

    private View button(int text, int fill, int color, int dot, View.OnClickListener action) {
        TextView label = text(getString(text), 16, 500, color);
        label.setGravity(Gravity.CENTER);
        if (dot != 0) {
            GradientDrawable square = rounded(dot, 2);
            square.setSize(dp(9), dp(9));
            label.setCompoundDrawablePadding(dp(10));
            label.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, square, null);
        }
        LinearLayout button = new LinearLayout(this);
        button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(48));
        button.setPadding(dp(18), dp(10), dp(18), dp(10));
        GradientDrawable shape = rounded(fill, 8);
        if (fill == 0) shape.setStroke(dp(1), getColor(R.color.phone_line));
        makeButton(button, shape, 8, color & 0x33FFFFFF, action);
        button.addView(label);
        return button;
    }

    ImageButton iconButton(int icon, int label, int color, View.OnClickListener action) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(color));
        button.setContentDescription(getString(label));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(color & 0x33FFFFFF), null, rounded(0xFFFFFFFF, 8)));
        button.setOnClickListener(action);
        return button;
    }

    /** The arrow and the title of an inner screen. */
    LinearLayout backBar(CharSequence title, int color) {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(dp(56));
        bar.setPadding(dp(4), 0, dp(16), 0);
        bar.addView(iconButton(R.drawable.ic_back, R.string.back, color, view -> goBack()), new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView name = text(title, 20, 600, color);
        name.setPadding(dp(4), dp(6), 0, dp(6));
        heading(name);
        bar.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        return bar;
    }

    /** A screen opened from a notification has nothing behind it, so the arrow leads home. */
    void goBack() {
        if (isTaskRoot()) startActivity(new android.content.Intent(this, HomeActivity.class));
        finish();
    }

    void addFooter(View... buttons) {
        footer.setPadding(dp(16), dp(2), dp(16), dp(16));
        for (View button : buttons) footer.addView(button, under(8));
    }

    View row(Notice notice) {
        LinearLayout row = column();
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        makeButton(row, rounded(getColor(R.color.phone_surface), 12), 12, 0x33A3E635, view -> startActivity(NoticeActivity.intent(this, notice.id)));
        LinearLayout top = new LinearLayout(this);
        top.addView(status(notice.level, LevelMark.word(notice.level), levelColor(notice.level)), new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(soft(time(notice.at()), 13));
        row.addView(top);
        row.addView(text(notice.title, 16, 600, getColor(R.color.phone_text)), under(3));
        if (!notice.project.isEmpty()) row.addView(soft(notice.project, 14), under(3));
        return row;
    }

    String time(long at) {
        return DateFormat.getTimeFormat(this).format(new Date(at));
    }

    String day(long at) {
        int ago = Notice.daysAgo(at, System.currentTimeMillis(), TimeZone.getDefault());
        if (ago <= 0) return getString(R.string.today);
        return ago == 1 ? getString(R.string.yesterday) : DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY);
    }

    private static final class Mark extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String mLevel;
        private final int mColor;
        private final int mSize;

        Mark(String level, int color, int size) {
            mLevel = level;
            mColor = color;
            mSize = size;
        }

        @Override public void draw(Canvas canvas) {
            LevelMark.draw(canvas, mPaint, mLevel, getBounds().left, getBounds().top, mSize, mColor);
        }

        @Override public int getIntrinsicWidth() {
            return mSize;
        }

        @Override public int getIntrinsicHeight() {
            return mSize;
        }

        @Override public void setAlpha(int alpha) {
        }

        @Override public void setColorFilter(ColorFilter filter) {
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
