package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class LineWrapTest {
    /** One unit per character. */
    private static final LineWrap.Measure CHARS = String::length;

    @Test
    public void keepsShortTextOnOneLine() {
        assertEquals(Collections.singletonList("uno dos"), LineWrap.wrap("uno dos", 10, 2, CHARS));
    }

    @Test
    public void breaksBetweenWordsAndCollapsesWhitespace() {
        assertEquals(Arrays.asList("uno dos", "tres"), LineWrap.wrap(" uno\n dos   tres ", 8, 2, CHARS));
    }

    @Test
    public void endsTheLastLineWithAnEllipsisWhenTextIsLeftOver() {
        assertEquals(Arrays.asList("uno dos", "tres cu\u2026"), LineWrap.wrap("uno dos tres cuatro cinco", 8, 2, CHARS));
    }

    @Test
    public void splitsAWordThatIsWiderThanALine() {
        assertEquals(Arrays.asList("abcdefgh", "ij kl"), LineWrap.wrap("abcdefghij kl", 8, 2, CHARS));
    }

    @Test
    public void neverCutsAnEmojiInHalf() {
        assertEquals(Collections.singletonList("ab\u2026"), LineWrap.wrap("ab\uD83D\uDE00cdef", 4, 1, CHARS));
    }

    @Test
    public void blankTextHasNoLines() {
        assertEquals(Collections.emptyList(), LineWrap.wrap("  \n ", 8, 2, CHARS));
    }
}
