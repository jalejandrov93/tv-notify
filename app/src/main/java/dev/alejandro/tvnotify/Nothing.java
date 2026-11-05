package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.widget.TextView;

/** Tokens of the Nothing design system (dark mode): OLED black, grey hierarchy, one red, three fonts. */
final class Nothing {
    static final int BLACK = 0xFF000000;
    static final int SURFACE = 0xFF111111;
    static final int BORDER = 0xFF222222;
    static final int BORDER_VISIBLE = 0xFF333333;
    static final int TEXT_DISABLED = 0xFF666666;
    static final int TEXT_SECONDARY = 0xFF999999;
    static final int TEXT_PRIMARY = 0xFFE8E8E8;
    static final int DISPLAY = 0xFFFFFFFF;
    static final int ACCENT = 0xFFD71921;

    private static Typeface doto;
    private static Typeface grotesk;
    private static Typeface mono;
    private static Typeface monoBold;

    private Nothing() {
    }

    /** Doto: dot-matrix, 36sp and up, hero moments only. */
    static synchronized Typeface doto(Context c) {
        if (doto == null) doto = Typeface.createFromAsset(c.getAssets(), "fonts/doto.ttf");
        return doto;
    }

    /** Space Grotesk: names, titles and body. */
    static synchronized Typeface grotesk(Context c) {
        if (grotesk == null) grotesk = Typeface.createFromAsset(c.getAssets(), "fonts/space_grotesk.ttf");
        return grotesk;
    }

    /** Space Mono: labels and data, always upper case. */
    static synchronized Typeface mono(Context c, boolean bold) {
        if (mono == null) mono = Typeface.createFromAsset(c.getAssets(), "fonts/space_mono.ttf");
        if (monoBold == null) monoBold = Typeface.createFromAsset(c.getAssets(), "fonts/space_mono_bold.ttf");
        return bold ? monoBold : mono;
    }

    /** Sets the weight axis of a variable font (Doto, Space Grotesk); older Android keeps the default weight. */
    static void weight(TextView view, int wght) {
        if (Build.VERSION.SDK_INT >= 26) view.setFontVariationSettings("'wght' " + wght);
    }

    /** An "instrument panel" label: Space Mono, upper case, wide tracking, secondary grey. */
    static void label(TextView view, float sp) {
        view.setTypeface(mono(view.getContext(), false));
        view.setTextSize(2, sp);
        view.setAllCaps(true);
        view.setLetterSpacing(0.08f);
        view.setTextColor(TEXT_SECONDARY);
        view.setIncludeFontPadding(false);
    }
}
