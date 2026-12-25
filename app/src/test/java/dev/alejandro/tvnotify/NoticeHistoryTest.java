package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.TimeZone;

public class NoticeHistoryTest {
    private static final long NOW = 1_798_000_000_000L;
    private static final long HOUR = 3_600_000L;
    private String mSaved = "";
    private NoticeHistory mHistory = new NoticeHistory("", saved -> mSaved = saved);

    private static Notice notice(String id, String level, String project, long sentAt) {
        return Notice.from(LanRequest.parse("{\"id\":\"" + id + "\",\"at\":" + sentAt + ",\"title\":\"T " + id + "\",\"text\":\"línea 1\\nlínea \\\"2\\\"\","
                + "\"level\":\"" + level + "\",\"project\":\"" + project + "\",\"options\":\"Postgres\\tYa se usa\\nSQLite\"}"), sentAt + 1500);
    }

    @Test public void aNoticeSurvivesARestart() {
        mHistory.add(notice("a", "warn", "demo", NOW));
        Notice read = new NoticeHistory(mSaved, saved -> { }).find("a");
        assertEquals("T a", read.title);
        assertEquals("línea 1\nlínea \"2\"", read.text);
        assertEquals("demo", read.project);
        assertEquals(2, read.options.size());
        assertEquals("Postgres", read.options.get(0).label);
        assertEquals("Ya se usa", read.options.get(0).description);
        assertEquals("", read.options.get(1).description);
        assertEquals(1500, read.delay());
        assertFalse(read.opened);
    }

    @Test public void keepsTheNewestFifty() {
        for (int i = 0; i < 60; i++) mHistory.add(notice("n" + i, "ok", "p", NOW + i));
        assertEquals(50, mHistory.all().size());
        assertEquals("n59", mHistory.all().get(0).id);
        assertNull(mHistory.find("n9"));
    }

    @Test public void aLateNoticeTakesItsPlaceByDate() {
        mHistory.add(notice("new", "ok", "p", NOW));
        mHistory.add(notice("late", "ok", "p", NOW - HOUR));
        assertEquals("new", mHistory.all().get(0).id);
    }

    @Test public void pendingIsTheNewestUnopenedQuestionOfTheDay() {
        mHistory.add(notice("old", "warn", "p", NOW - 25 * HOUR));
        assertNull(mHistory.pending(NOW));
        mHistory.add(notice("first", "warn", "p", NOW - 2 * HOUR));
        mHistory.add(notice("second", "warn", "p", NOW - HOUR));
        mHistory.add(notice("fine", "ok", "p", NOW));
        assertEquals("second", mHistory.pending(NOW).id);
        mHistory.markOpened("second");
        assertEquals("first", mHistory.pending(NOW).id);
        assertTrue(new NoticeHistory(mSaved, saved -> { }).find("second").opened);
    }

    @Test public void earlierNoticesOfTheSameProject() {
        for (int i = 0; i < 5; i++) mHistory.add(notice("p" + i, "ok", "p", NOW + i));
        mHistory.add(notice("other", "ok", "q", NOW + 2));
        assertEquals(3, mHistory.before(mHistory.find("p4")).size());
        assertEquals("p3", mHistory.before(mHistory.find("p4")).get(0).id);
        assertTrue(mHistory.before(mHistory.find("p0")).isEmpty());
        assertTrue(mHistory.before(notice("x", "ok", "", NOW + 9)).isEmpty());
    }

    @Test public void clocksThatDisagreeGiveNoDelay() {
        Notice future = Notice.from(LanRequest.parse("{\"id\":\"f\",\"at\":" + (NOW + HOUR) + ",\"text\":\"x\"}"), NOW);
        assertEquals(-1, future.delay());
        assertEquals(NOW, future.at());
        assertEquals("Aviso", future.title);
        assertTrue(future.options.isEmpty());
    }

    @Test public void aDamagedLineDoesNotLoseTheRest() {
        mHistory.add(notice("a", "ok", "p", NOW));
        assertEquals(1, new NoticeHistory("{broken\n{}\n" + mSaved, saved -> { }).all().size());
    }

    @Test public void daysAreCountedOnTheLocalCalendar() {
        TimeZone zone = TimeZone.getTimeZone("GMT-05:00");
        long midnight = 1_798_002_000_000L - Math.floorMod(1_798_002_000_000L + zone.getRawOffset(), 24 * HOUR);
        assertEquals(0, Notice.daysAgo(midnight, midnight + 23 * HOUR, zone));
        assertEquals(1, Notice.daysAgo(midnight - 1, midnight, zone));
        assertEquals(2, Notice.daysAgo(midnight - 24 * HOUR - 1, midnight, zone));
    }

    @Test public void delaysReadNaturally() {
        assertEquals("1\u00A0s", Notice.duration(200));
        assertEquals("59\u00A0s", Notice.duration(59_400));
        assertEquals("3\u00A0min", Notice.duration(3 * 60_000L + 5_000));
        assertEquals("2\u00A0h", Notice.duration(2 * HOUR + 1));
        assertEquals("1\u00A0día", Notice.duration(30 * HOUR));
        assertEquals("3\u00A0días", Notice.duration(75 * HOUR));
    }
}
