package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PeekTimelineTest {
    private static final long LATER = 20_000L;

    @Test public void keyArrivesBeforeThePieceOpens() {
        assertEquals(0f, PeekTimeline.keyIn(0), 1e-6f);
        assertTrue(PeekTimeline.keyIn(300) > 0.8f);
        assertEquals(0f, PeekTimeline.slabOpen(300), 1e-6f);
        assertEquals(1f, PeekTimeline.keyIn(PeekTimeline.ENTER_MS), 1e-6f);
        assertEquals(1f, PeekTimeline.slabOpen(PeekTimeline.ENTER_MS), 1e-6f);
    }

    @Test public void thePieceClosesBeforeKeyLeavesAndTheExitIsFasterThanTheEntrance() {
        assertEquals(1f, PeekTimeline.exitSlab(0), 1e-6f);
        assertEquals(1f, PeekTimeline.exitKey(100), 1e-6f);
        assertEquals(0f, PeekTimeline.exitSlab(PeekTimeline.EXIT_MS), 1e-6f);
        assertEquals(0f, PeekTimeline.exitKey(PeekTimeline.EXIT_MS), 1e-6f);
        assertTrue(PeekTimeline.EXIT_MS < PeekTimeline.ENTER_MS);
    }

    @Test public void onlyWarnHopsAndItHopsTwice() {
        int landings = 0;
        boolean up = false;
        for (long t = 0; t < 5_000; t += 5) {
            boolean now = PeekTimeline.hop("warn", t, true) > 0.01f;
            if (up && !now) landings++;
            up = now;
            assertEquals(0f, PeekTimeline.hop("ok", t, true), 0f);
            assertEquals(0f, PeekTimeline.hop("error", t, true), 0f);
        }
        assertEquals(2, landings);
    }

    @Test public void waitingBannersStopDrawing() {
        for (String level : new String[]{"ok", "warn", "error"}) {
            for (boolean first : new boolean[]{true, false}) {
                assertEquals(0L, PeekTimeline.nextFrame(level, 0, first));
                assertEquals(level, PeekTimeline.NONE, PeekTimeline.nextFrame(level, 3_000, first));
                assertEquals(level, PeekTimeline.NONE, PeekTimeline.nextFrame(level, LATER, first));
            }
        }
    }

    @Test public void infoLooksAroundAndRestsBetweenLooks() {
        int drawn = 0;
        long t = PeekTimeline.ENTER_MS;
        while (t < LATER) {
            long wait = PeekTimeline.nextFrame("info", t, true);
            assertTrue(wait >= 0);
            t += Math.max(16, wait);
            drawn++;
        }
        assertTrue("drew " + drawn, drawn < 20_000 / 16 / 3);
        assertEquals(0f, PeekTimeline.gaze("ok", LATER, true), 0f);
    }

    @Test public void aReplacementNeverReplaysTheEntrance() {
        assertEquals(1f, PeekTimeline.oldText(0), 1e-6f);
        assertEquals(0f, PeekTimeline.oldText(PeekTimeline.REPLACE_MS), 1e-6f);
        assertEquals(0f, PeekTimeline.newText(0), 1e-6f);
        assertEquals(1f, PeekTimeline.newText(PeekTimeline.REPLACE_MS), 1e-6f);
    }
}
