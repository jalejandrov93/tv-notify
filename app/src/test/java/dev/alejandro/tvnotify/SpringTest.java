package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SpringTest {
    private static float peak(float zeta, float omega) {
        float max = 0f;
        for (int i = 0; i <= 1000; i++) {
            max = Math.max(max, Spring.value(i / 1000f, zeta, omega));
        }
        return max;
    }

    @Test
    public void startsAtZeroAndSettlesAtOne() {
        assertEquals(0f, Spring.value(0f, 0.7f, 13f), 1e-6f);
        assertEquals(1f, Spring.value(1f, 0.7f, 13f), 1e-6f);
        assertEquals(1f, Spring.value(1.4f, 0.7f, 13f), 1e-6f);
        assertEquals(0f, Spring.value(-0.2f, 0.7f, 13f), 1e-6f);
    }

    @Test
    public void anUnderdampedSpringOvershootsALittle() {
        float peak = peak(0.7f, 13f);
        assertTrue("peak " + peak, peak > 1.02f && peak < 1.10f);
    }

    @Test
    public void moreDampingMeansLessBounce() {
        assertTrue(peak(0.9f, 13f) < peak(0.6f, 13f));
    }

    @Test
    public void movesStraightAwayFromZero() {
        assertTrue(Spring.value(0.05f, 0.7f, 13f) > 0.05f);
    }
}
