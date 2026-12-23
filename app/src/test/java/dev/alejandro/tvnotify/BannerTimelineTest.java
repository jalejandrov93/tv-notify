package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BannerTimelineTest {
    @Test
    public void theOrbArrivesClosedAndOpensAfterwards() {
        assertEquals(0f, BannerTimeline.open(0), 1e-6f);
        assertEquals(0f, BannerTimeline.open(BannerTimeline.OPEN_AT_MS), 1e-6f);
        assertTrue(BannerTimeline.open(BannerTimeline.OPEN_AT_MS + 200) > 0.5f);
        assertEquals(1f, BannerTimeline.open(3_000), 1e-3f);
    }

    @Test
    public void theExitClosesTheCapsuleThenLiftsItAway() {
        assertEquals(1f, BannerTimeline.exitOpen(0), 1e-6f);
        assertEquals(0f, BannerTimeline.exitOpen(BannerTimeline.EXIT_MS), 1e-6f);
        assertEquals(0f, BannerTimeline.exitLift(200), 1e-6f);
        assertEquals(1f, BannerTimeline.exitLift(BannerTimeline.EXIT_MS), 1e-6f);
        assertEquals(1f, BannerTimeline.exitTextAlpha(0), 1e-6f);
        assertEquals(0f, BannerTimeline.exitTextAlpha(140), 1e-6f);
    }

    @Test
    public void theCountdownRunsFromFullToEmptyForEveryAllowedDuration() {
        for (int seconds : new int[]{1, 6, 30}) {
            for (boolean first : new boolean[]{true, false}) {
                long total = seconds * 1000L;
                assertEquals(1f, BannerTimeline.remaining(0, total, first), 1e-6f);
                assertEquals(0f, BannerTimeline.remaining(total, total, first), 1e-6f);
                float last = 1f;
                for (long t = 0; t <= total + 500; t += 50) {
                    float now = BannerTimeline.remaining(t, total, first);
                    assertTrue(now >= 0f && now <= last);
                    last = now;
                }
            }
        }
    }

    @Test
    public void theTitleIsCompleteInTimeWhateverItsLength() {
        for (int letters : new int[]{1, 12, 60}) {
            assertEquals(0f, BannerTimeline.letter(0, 0, letters, true), 1e-6f);
            assertEquals(1f, BannerTimeline.letter(BannerTimeline.TITLE_DONE_MS, letters - 1, letters, true), 1e-6f);
        }
    }

    @Test
    public void aReplacementRevealsItsTextSoonerThanTheFirstMessage() {
        assertTrue(BannerTimeline.letter(300, 0, 10, false) > BannerTimeline.letter(300, 0, 10, true));
    }

    @Test
    public void theBorderLightRunsOnce() {
        assertEquals(0f, BannerTimeline.borderLight(0, true), 1e-6f);
        assertEquals(1f, BannerTimeline.borderLight(5_000, true), 1e-6f);
    }
}
