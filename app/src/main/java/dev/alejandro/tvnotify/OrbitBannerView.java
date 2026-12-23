package dev.alejandro.tvnotify;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.animation.AnimationUtils;

import java.text.Bidi;
import java.text.BreakIterator;
import java.util.List;

/**
 * The banner: a small dot display drops in, opens into a floating capsule and closes back into it.
 * The border is the countdown. A new message rewrites the open capsule instead of replaying the entrance.
 *
 * The view has a fixed size that fits the largest capsule, so the motion never relayouts the overlay window.
 * It draws in dp: the canvas is scaled once per frame.
 */
public class OrbitBannerView extends View {
    private static final float TOP = 28f;
    private static final float MARGIN = 32f; // room for the shadow and the spring's overshoot
    private static final float ORB = 66f;
    private static final float HEIGHT_ONE_LINE = 94f;
    private static final float HEIGHT_TWO_LINES = 122f;
    private static final float RADIUS = 47f;
    private static final float MIN_WIDTH = 310f;
    private static final float MAX_WIDTH = 650f;
    private static final float SCREEN_MARGIN = 96f;
    private static final float TEXT_LEFT = 102f;
    private static final float TEXT_RIGHT = 38f;
    private static final float TITLE_SIZE = 29f;
    private static final float BODY_SIZE = 20f;
    private static final float SHADOW_BLUR = 22f;
    private static final int LIGHT_PIECES = 12;
    private static final int FILL = 0xED0F1315;
    private static final int BODY_COLOR = 0xE2EBE7;

    private final float mDensity;
    private final float mFontScale;
    private final float mWidthLimit;
    private final boolean mStill; // the system has animations turned off

    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDots = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint mBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint mShadowPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private final RectF mCard = new RectF();
    private final RectF mArc = new RectF();
    private final Path mBorder = new Path();
    private final Path mSegment = new Path();
    private final PathMeasure mMeasure = new PathMeasure();
    private final Matrix mGlowMatrix = new Matrix();
    private final Bitmap mShadow;
    private final Rect mShadowSrc = new Rect();
    private final RectF mShadowDst = new RectF();

    private Message mMessage;
    private Message mPrevious;
    private float mFromWidth;
    private float mFromHeight;
    private int mFromColor;
    private float mShownWidth; // the open size and colour last drawn, where the next blend starts
    private float mShownHeight;
    private int mShownColor;
    private boolean mFirst = true;
    private long mEnteredAt = -1L;
    private long mMessageAt = -1L;
    private long mPreviousAt;
    private boolean mPreviousFirst;
    private long mExitAt = -1L;

    public OrbitBannerView(Context context) {
        super(context);
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        mDensity = metrics.density;
        mFontScale = Math.max(0.85f, Math.min(1.3f, metrics.scaledDensity / metrics.density));
        mWidthLimit = Math.min(MAX_WIDTH, metrics.widthPixels / metrics.density - SCREEN_MARGIN);
        mStill = Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;

        Typeface grotesk = Nothing.grotesk(context);
        prepare(mTitlePaint, grotesk, TITLE_SIZE, 700);
        prepare(mBodyPaint, grotesk, BODY_SIZE, 400);
        mTitlePaint.setLetterSpacing(-0.01f);
        mFill.setColor(FILL);
        mStroke.setStyle(Paint.Style.STROKE);
        mStroke.setStrokeCap(Paint.Cap.ROUND);
        mShadow = renderShadow();
    }

    private void prepare(Paint paint, Typeface typeface, float size, int weight) {
        paint.setTypeface(typeface);
        paint.setTextSize(size * mFontScale);
        if (android.os.Build.VERSION.SDK_INT >= 26) paint.setFontVariationSettings("'wght' " + weight);
    }

    /** Sets the first message. */
    public void bindPayload(NotificationPayload payload) {
        mMessage = new Message(payload);
        mShownWidth = mFromWidth = mMessage.width;
        mShownHeight = mFromHeight = mMessage.height;
        mShownColor = mFromColor = mMessage.color;
        announce(payload);
        invalidate();
    }

    /** Rewrites a banner that is already on screen and restarts its countdown. */
    public void updatePayload(NotificationPayload payload) {
        long now = AnimationUtils.currentAnimationTimeMillis();
        if (mMessageAt < 0L) { // nothing was drawn yet
            bindPayload(payload);
            return;
        }
        mPrevious = mMessage;
        mPreviousAt = mMessageAt;
        mPreviousFirst = mFirst;
        mFromWidth = mShownWidth;
        mFromHeight = mShownHeight;
        mFromColor = mShownColor;
        mMessage = new Message(payload);
        mMessageAt = now;
        mFirst = false;
        announce(payload);
        invalidate();
    }

    private void announce(NotificationPayload payload) {
        setContentDescription(payload.getText().isEmpty() ? payload.getTitle() : payload.getTitle() + ". " + payload.getText());
    }

    /** Starts leaving. Returns how long to keep the view on screen, in milliseconds. */
    public long startExitAnimation() {
        if (mStill) return 0L;
        mExitAt = AnimationUtils.currentAnimationTimeMillis();
        invalidate();
        return BannerTimeline.EXIT_MS;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        float width = mWidthLimit + 2f * MARGIN;
        float height = TOP + HEIGHT_TWO_LINES * Math.max(1f, mFontScale) + 2f * MARGIN;
        setMeasuredDimension(Math.round(width * mDensity), Math.round(height * mDensity));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mMessage == null) return;
        long now = AnimationUtils.currentAnimationTimeMillis();
        if (mEnteredAt < 0L) mEnteredAt = mMessageAt = now; // the entrance starts with the first real frame
        long time = now - mEnteredAt;
        long since = now - mMessageAt;
        long exit = mExitAt < 0L ? -1L : now - mExitAt;
        if (mStill) {
            time = since = 10_000L;
            mPrevious = null;
        }
        if (since >= BannerTimeline.REPLACE_MS) mPrevious = null;

        int saved = canvas.save();
        canvas.scale(mDensity, mDensity);
        drawFrame(canvas, time, since, exit);
        canvas.restoreToCount(saved);
        if (!mStill) postInvalidateOnAnimation();
    }

    private void drawFrame(Canvas canvas, long time, long since, long exit) {
        float blend = mFirst ? 1f : BannerTimeline.resize(since);
        float fullWidth = BannerTimeline.mix(mFromWidth, mMessage.width, blend);
        float fullHeight = BannerTimeline.mix(mFromHeight, mMessage.height, blend);
        int color = mixColor(mFromColor, mMessage.color, BannerTimeline.clamp(blend));
        mShownWidth = fullWidth;
        mShownHeight = fullHeight;
        mShownColor = color;

        float open = BannerTimeline.open(time);
        float lift = 0f;
        float textAlpha = 1f;
        if (exit >= 0L) {
            open *= BannerTimeline.exitOpen(exit);
            lift = BannerTimeline.exitLift(exit);
            textAlpha = BannerTimeline.exitTextAlpha(exit);
        }
        float settled = BannerTimeline.clamp(open);
        float width = BannerTimeline.mix(ORB, fullWidth, open);
        float height = BannerTimeline.mix(ORB, fullHeight, Math.min(open, 1.05f));
        float centerX = getWidth() / mDensity / 2f;
        float hidden = -ORB;
        float centerY = BannerTimeline.mix(hidden, TOP + fullHeight / 2f, BannerTimeline.drop(time));
        centerY = BannerTimeline.mix(centerY, hidden, lift);
        mCard.set(centerX - width / 2f, centerY - height / 2f, centerX + width / 2f, centerY + height / 2f);
        float radius = Math.min(RADIUS, Math.min(width, height) / 2f);

        float scale = BannerTimeline.mix(0.4f, 1f, BannerTimeline.appear(time));
        canvas.scale(scale, scale, centerX, centerY);

        drawShadow(canvas);
        canvas.drawRoundRect(mCard, radius, radius, mFill);
        float glow = BannerTimeline.mix(1.3f, 0.7f, settled);
        if (mFirst) {
            drawGlow(canvas, mMessage.glow, radius, time, glow);
        } else {
            float share = BannerTimeline.clamp(blend);
            if (mPrevious != null) drawGlow(canvas, mPrevious.glow, radius, time, glow * (1f - share));
            drawGlow(canvas, mMessage.glow, radius, time, glow * share);
        }

        float textLeft = mCard.left + TEXT_LEFT;
        if (textAlpha > 0f && open > 0f) {
            int clip = canvas.save();
            canvas.clipRect(mCard.left, mCard.top, mCard.right - 12f, mCard.bottom);
            if (mPrevious != null) {
                float left = BannerTimeline.outgoing(since);
                mPrevious.draw(canvas, textLeft, centerY - 14f * (1f - left), since + (mMessageAt - mPreviousAt), mPreviousFirst, textAlpha * left);
            }
            mMessage.draw(canvas, textLeft, centerY, since, mFirst, textAlpha);
            canvas.restoreToCount(clip);
        }
        DotIcon.draw(canvas, mDots, mCard.left + BannerTimeline.mix(ORB / 2f, 52f, settled), centerY,
                BannerTimeline.mix(4.9f, 5.6f, settled), mMessage.icon, color,
                mPrevious == null ? null : mPrevious.icon, BannerTimeline.outgoing(since), since, mFirst, exit);
        drawBorder(canvas, radius, color, since, exit);
    }

    private void drawBorder(Canvas canvas, float radius, int color, long since, long exit) {
        mStroke.setStrokeWidth(1f);
        mStroke.setColor(0x21FFFFFF);
        canvas.drawRoundRect(mCard, radius, radius, mStroke);
        if (exit >= 0L) return;

        float left = mStill ? 1f : BannerTimeline.remaining(since, mMessage.duration, mFirst) * BannerTimeline.strokeIn(since, mFirst);
        float light = BannerTimeline.borderLight(since, mFirst);
        boolean lit = light > 0f && light < 1f;
        if (left <= 0f && !lit) return;
        buildBorder(radius);
        float length = mMeasure.getLength();
        if (left > 0f) {
            mStroke.setStrokeWidth(2.6f);
            mStroke.setColor(color);
            drawSegment(canvas, 0f, length * left);
        }
        if (lit) {
            float head = BannerTimeline.easeInOut(light) * length;
            float strength = (float) Math.sin(Math.PI * light);
            float step = length * 0.015f;
            for (int i = 0; i < LIGHT_PIECES; i++) {
                float end = head - i * step;
                if (end <= 0f) break;
                float fade = 1f - i / (float) LIGHT_PIECES;
                mStroke.setStrokeWidth(3.2f * (0.35f + 0.65f * fade));
                mStroke.setColor(i < 2 ? 0xFFFFFFFF : color);
                mStroke.setAlpha(Math.round(255f * strength * fade));
                drawSegment(canvas, Math.max(0f, end - step), end);
            }
        }
    }

    private void drawSegment(Canvas canvas, float from, float to) {
        mSegment.rewind();
        if (mMeasure.getSegment(from, to, mSegment, true)) canvas.drawPath(mSegment, mStroke);
    }

    /** The outline, clockwise from the middle of the top edge. */
    private void buildBorder(float r) {
        RectF c = mCard;
        mBorder.rewind();
        mBorder.moveTo(c.centerX(), c.top);
        mBorder.lineTo(c.right - r, c.top);
        corner(c.right - 2f * r, c.top, r, 270f);
        mBorder.lineTo(c.right, c.bottom - r);
        corner(c.right - 2f * r, c.bottom - 2f * r, r, 0f);
        mBorder.lineTo(c.left + r, c.bottom);
        corner(c.left, c.bottom - 2f * r, r, 90f);
        mBorder.lineTo(c.left, c.top + r);
        corner(c.left, c.top, r, 180f);
        mBorder.lineTo(c.centerX(), c.top);
        mMeasure.setPath(mBorder, false);
    }

    private void corner(float left, float top, float r, float startAngle) {
        mArc.set(left, top, left + 2f * r, top + 2f * r);
        mBorder.arcTo(mArc, startAngle, 90f);
    }

    /** Two soft lights in the level colour that drift slowly inside the capsule. */
    private void drawGlow(Canvas canvas, Shader shader, float radius, long time, float strength) {
        if (strength <= 0.01f) return;
        float h = mCard.height();
        float sway = (float) Math.sin(time / 1300.0) * 18f;
        float drift = (float) Math.sin(time / 1700.0) * 46f;
        glowAt(canvas, shader, radius, mCard.left + h * 0.4f + sway, mCard.top + h * 0.55f, h * 1.7f, 0.34f * strength);
        glowAt(canvas, shader, radius, mCard.left + mCard.width() * 0.82f + drift, mCard.top + h * 1.35f, h * 1.6f, 0.2f * strength);
    }

    private void glowAt(Canvas canvas, Shader shader, float radius, float x, float y, float size, float alpha) {
        mGlowMatrix.setScale(size, size);
        mGlowMatrix.postTranslate(x, y);
        shader.setLocalMatrix(mGlowMatrix);
        mGlow.setShader(shader);
        mGlow.setAlpha(Math.round(255f * Math.min(1f, alpha)));
        canvas.drawRoundRect(mCard, radius, radius, mGlow);
    }

    /** The shadow is blurred once into a half-resolution bitmap, then stretched in three slices. */
    private Bitmap renderShadow() {
        float unit = mDensity / 2f;
        int size = Math.round((HEIGHT_ONE_LINE + 2f * MARGIN) * unit);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0x6B000000);
        paint.setMaskFilter(new BlurMaskFilter(SHADOW_BLUR * unit, BlurMaskFilter.Blur.NORMAL));
        canvas.drawCircle(size / 2f, size / 2f, RADIUS * unit, paint);
        return bitmap;
    }

    private void drawShadow(Canvas canvas) {
        float scale = mCard.height() / HEIGHT_ONE_LINE;
        float pad = MARGIN * scale;
        float top = mCard.top - pad + 12f;
        float bottom = mCard.bottom + pad + 12f;
        float cap = mCard.height() / 2f;
        int size = mShadow.getWidth();
        int middle = size / 2;
        shadowSlice(canvas, 0, middle, mCard.left - pad, mCard.left + cap, top, bottom);
        shadowSlice(canvas, middle, middle + 1, mCard.left + cap, mCard.right - cap, top, bottom);
        shadowSlice(canvas, middle, size, mCard.right - cap, mCard.right + pad, top, bottom);
    }

    private void shadowSlice(Canvas canvas, int from, int to, float left, float right, float top, float bottom) {
        if (right <= left) return;
        mShadowSrc.set(from, 0, to, mShadow.getHeight());
        mShadowDst.set(left, top, right, bottom);
        canvas.drawBitmap(mShadow, mShadowSrc, mShadowDst, mShadowPaint);
    }

    private static int mixColor(int from, int to, float k) {
        int color = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 0xFF;
            int b = to >> shift & 0xFF;
            color |= Math.round(a + (b - a) * k) << shift;
        }
        return color;
    }

    /** One message, measured once: every letter and word already has its place. */
    private final class Message {
        final int color;
        final boolean[][] icon;
        final Shader glow;
        final long duration;
        final float width;
        final float height;
        private final String title;
        private final String[] letters;
        private final float[] letterX;
        private final String[] words;
        private final float[] wordX;
        private final float[] wordY;
        private final float titleY; // baselines relative to the capsule's centre

        Message(NotificationPayload payload) {
            color = payload.getLevelColor();
            icon = DotIcon.pattern(payload.getLevel());
            glow = new RadialGradient(0f, 0f, 1f, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP);
            duration = payload.getSeconds() * 1000L;

            float room = mWidthLimit - TEXT_LEFT - TEXT_RIGHT;
            title = LineWrap.wrap(payload.getTitle(), room, 1, mTitlePaint::measureText).get(0);
            letters = split(title);
            letterX = new float[letters.length];
            StringBuilder before = new StringBuilder();
            for (int i = 0; i < letters.length; i++) {
                letterX[i] = mTitlePaint.measureText(before.toString());
                before.append(letters[i]);
            }

            List<String> lines = LineWrap.wrap(payload.getText(), room, 2, mBodyPaint::measureText);
            float s = mFontScale;
            titleY = (lines.isEmpty() ? 10f : lines.size() == 1 ? -4f : -21f) * s;
            float widest = mTitlePaint.measureText(title);
            int count = 0;
            for (String line : lines) {
                count += line.split(" ").length;
                widest = Math.max(widest, mBodyPaint.measureText(line));
            }
            words = new String[count];
            wordX = new float[count];
            wordY = new float[count];
            int index = 0;
            for (int row = 0; row < lines.size(); row++) {
                String[] parts = lines.get(row).split(" ");
                String line = "";
                for (String part : parts) {
                    words[index] = part;
                    wordX[index] = mBodyPaint.measureText(line);
                    wordY[index] = titleY + (30f + row * 26.5f) * s;
                    line += part + " ";
                    index++;
                }
                if (isRightToLeft(lines.get(row))) { // word order is the text engine's job: keep the line whole
                    for (int i = index - parts.length; i < index; i++) words[i] = "";
                    words[index - parts.length] = lines.get(row);
                }
            }
            width = Math.max(MIN_WIDTH, Math.min(mWidthLimit, widest + TEXT_LEFT + TEXT_RIGHT));
            height = (lines.size() > 1 ? HEIGHT_TWO_LINES : HEIGHT_ONE_LINE) * Math.max(1f, s);
        }

        void draw(Canvas canvas, float left, float centerY, long since, boolean first, float alpha) {
            if (since >= BannerTimeline.TITLE_DONE_MS) {
                mTitlePaint.setColor(0xFFFFFFFF);
                mTitlePaint.setAlpha(Math.round(255f * alpha));
                canvas.drawText(title, left, centerY + titleY, mTitlePaint);
            } else {
                for (int i = 0; i < letters.length; i++) {
                    float k = BannerTimeline.letter(since, i, letters.length, first);
                    if (k <= 0f) break;
                    mTitlePaint.setColor(0xFFFFFFFF);
                    mTitlePaint.setAlpha(Math.round(255f * k * alpha));
                    canvas.drawText(letters[i], left + letterX[i], centerY + titleY + (1f - k) * 20f, mTitlePaint);
                }
            }
            mBodyPaint.setColor(0xFF000000 | BODY_COLOR);
            for (int i = 0; i < words.length; i++) {
                float k = BannerTimeline.word(since, i, first);
                if (k <= 0f) break;
                mBodyPaint.setAlpha(Math.round(235f * k * alpha));
                canvas.drawText(words[i], left + wordX[i], centerY + wordY[i] + (1f - k) * 9f, mBodyPaint);
            }
        }

        /** Whole user-visible characters; right-to-left text stays in one piece because its letters join. */
        private String[] split(String text) {
            if (isRightToLeft(text)) return new String[]{text};
            BreakIterator breaks = BreakIterator.getCharacterInstance();
            breaks.setText(text);
            int count = 0;
            while (breaks.next() != BreakIterator.DONE) count++;
            String[] parts = new String[count];
            int start = breaks.first();
            for (int i = 0; i < count; i++) {
                int end = breaks.next();
                parts[i] = text.substring(start, end);
                start = end;
            }
            return parts;
        }

        private boolean isRightToLeft(String text) {
            return Bidi.requiresBidi(text.toCharArray(), 0, text.length());
        }
    }
}
