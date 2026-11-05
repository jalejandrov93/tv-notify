package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SegmentedBarTest {
    @Test
    public void fullBarLightsEverySegmentAndEmptyNone() {
        assertEquals(24, SegmentedBar.litSegments(1f));
        assertEquals(0, SegmentedBar.litSegments(0f));
    }

    @Test
    public void halfwayLightsHalfTheSegments() {
        assertEquals(12, SegmentedBar.litSegments(0.5f));
    }

    @Test
    public void aStartedSegmentStaysLitUntilItRunsOut() {
        assertEquals(1, SegmentedBar.litSegments(0.01f));
        assertEquals(24, SegmentedBar.litSegments(0.99f));
    }

    @Test
    public void outOfRangeProgressIsClamped() {
        assertEquals(24, SegmentedBar.litSegments(1.5f));
        assertEquals(0, SegmentedBar.litSegments(-0.2f));
    }
}
