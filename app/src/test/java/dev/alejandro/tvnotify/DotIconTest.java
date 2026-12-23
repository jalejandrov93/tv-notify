package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.junit.Test;

public class DotIconTest {
    private static final String[] LEVELS = {"ok", "info", "warn", "error"};

    @Test
    public void everyLevelHasItsOwnIconInsideTheRoundDisplay() {
        for (String level : LEVELS) {
            boolean[][] icon = DotIcon.pattern(level);
            assertEquals(DotIcon.SIZE, icon.length);
            int lit = 0;
            for (int row = 0; row < DotIcon.SIZE; row++) {
                assertEquals(DotIcon.SIZE, icon[row].length);
                for (int col = 0; col < DotIcon.SIZE; col++) {
                    if (icon[row][col]) {
                        lit++;
                        assertTrue(level + " " + col + "," + row, DotIcon.inDisplay(col, row));
                    }
                }
            }
            assertTrue(lit > 5);
            for (String other : LEVELS) {
                if (!other.equals(level)) assertFalse(Arrays.deepEquals(icon, DotIcon.pattern(other)));
            }
        }
    }

    @Test
    public void anUnknownLevelUsesTheInfoIcon() {
        assertSame(DotIcon.pattern("info"), DotIcon.pattern("other"));
        assertSame(DotIcon.pattern("info"), DotIcon.pattern(null));
    }

    @Test
    public void theRippleLeavesNoDotLit() {
        for (double d = 0; d <= 5.6; d += 0.4) {
            assertEquals(0f, DotIcon.ripple(d, 900), 1e-6f);
        }
    }
}
