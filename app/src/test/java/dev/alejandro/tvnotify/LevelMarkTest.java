package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LevelMarkTest {
    @Test public void everyLevelHasItsWordAndNamesTheApp() {
        assertEquals("Terminó, Claude Code", LevelMark.status("ok", "Claude Code"));
        assertEquals("Te necesita, Claude Code", LevelMark.status("warn", "Claude Code"));
        assertEquals("Falló, Claude Code", LevelMark.status("error", "Claude Code"));
        assertEquals("En curso, Claude Code", LevelMark.status("info", "Claude Code"));
    }

    @Test public void withoutAnAppOnlyTheWordRemains() {
        assertEquals("Terminó", LevelMark.status("ok", null));
    }
}
