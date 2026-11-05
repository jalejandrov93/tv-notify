package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BorderProgressTest {
    private static final float LENGTH = 100f;
    private static final float DELTA = 0.001f;

    @Test
    public void fullProgressLightsTheWholeBorder() {
        float[] range = BorderProgress.litRange(LENGTH, 1f);
        assertEquals(0f, range[0], DELTA);
        assertEquals(LENGTH, range[1], DELTA);
    }

    @Test
    public void emptyProgressCollapsesToTheMiddle() {
        float[] range = BorderProgress.litRange(LENGTH, 0f);
        assertEquals(LENGTH / 2f, range[0], DELTA);
        assertEquals(LENGTH / 2f, range[1], DELTA);
    }

    @Test
    public void halfwayLightsTheCentredHalf() {
        float[] range = BorderProgress.litRange(LENGTH, 0.5f);
        assertEquals(LENGTH / 4f, range[0], DELTA);
        assertEquals(3f * LENGTH / 4f, range[1], DELTA);
    }

    @Test
    public void progressAboveOneIsClamped() {
        float[] range = BorderProgress.litRange(LENGTH, 1.5f);
        assertEquals(0f, range[0], DELTA);
        assertEquals(LENGTH, range[1], DELTA);
    }

    @Test
    public void negativeProgressIsClamped() {
        float[] range = BorderProgress.litRange(LENGTH, -0.2f);
        assertEquals(LENGTH / 2f, range[0], DELTA);
        assertEquals(LENGTH / 2f, range[1], DELTA);
    }

    @Test
    public void nanProgressIsTreatedAsEmpty() {
        float[] range = BorderProgress.litRange(LENGTH, Float.NaN);
        assertEquals(LENGTH / 2f, range[0], DELTA);
        assertEquals(LENGTH / 2f, range[1], DELTA);
    }
}
