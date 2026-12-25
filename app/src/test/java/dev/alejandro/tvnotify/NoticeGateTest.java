package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class NoticeGateTest {
    private static final long NOW = 1_798_000_000_000L;
    private final byte[] mKey = new byte[32];
    private final Map<String, byte[]> mSenders = new HashMap<>();
    private boolean mClosed;
    private String mSaved = "";
    private NoticeGate mGate = newGate();

    private NoticeGate newGate() {
        return new NoticeGate(new NoticeGate.Senders() {
            @Override public byte[] key(String id) {
                return mSenders.get(id);
            }

            @Override public boolean onlyPaired() {
                return mClosed;
            }
        }, mSaved, seen -> mSaved = seen);
    }

    private String notice(String from, String id, long at) {
        return Envelope.seal(mKey, from, "{\"id\":\"" + id + "\",\"at\":" + at + ",\"title\":\"Ñandú\",\"text\":\"x\",\"level\":\"ok\"}");
    }

    private void pair() {
        mSenders.put("pc1", mKey);
        mClosed = true;
    }

    @Test public void aPairedSenderIsShownOnce() {
        pair();
        String body = notice("pc1", "a", NOW);
        LanRequest.Result first = mGate.notify(body, NOW);
        assertEquals(200, first.getStatus());
        assertEquals("Ñandú", first.toPayload().getTitle());
        LanRequest.Result again = mGate.notify(body, NOW);
        assertEquals(200, again.getStatus());
        assertNull(again.toPayload());
    }

    @Test public void repeatsAreRememberedAfterARestart() {
        pair();
        String body = notice("pc1", "a", NOW);
        mGate.notify(body, NOW);
        mGate = newGate();
        assertNull(mGate.notify(body, NOW).toPayload());
    }

    @Test public void aForgottenIdCannotBeReplayed() {
        pair();
        String first = notice("pc1", "first", NOW);
        mGate.notify(first, NOW);
        for (int i = 0; i < NoticeGate.REMEMBERED + 5; i++) assertNotNull(mGate.notify(notice("pc1", "n" + i, NOW + 1 + i), NOW).toPayload());
        assertNull(mGate.notify(first, NOW).toPayload());
    }

    @Test public void strangersTamperingAndOldNoticesAreRefused() {
        pair();
        assertEquals(403, mGate.notify(notice("pc2", "a", NOW), NOW).getStatus());
        assertEquals(403, mGate.notify(notice("pc1", "a", NOW).replace("\"box\":\"", "\"box\":\"AAAA"), NOW).getStatus());
        assertEquals(403, mGate.notify(notice("pc1", "a", NOW - 29L * 86_400_000L), NOW).getStatus());
        assertEquals("a refused notice does not spend its id", 200, mGate.notify(notice("pc1", "a", NOW), NOW).getStatus());
    }

    @Test public void unsignedNoticesWorkOnlyUntilTheFirstPairing() {
        String plain = "{\"title\":\"T\",\"text\":\"x\"}";
        assertNotNull(mGate.notify(plain, NOW).toPayload());
        assertEquals("{\"ok\":false,\"error\":\"bad json\"}", mGate.notify("{", NOW).getBody());
        mClosed = true; // stays so even if every sender is forgotten later
        LanRequest.Result refused = mGate.notify(plain, NOW);
        assertEquals(403, refused.getStatus());
        assertNull(refused.toPayload());
    }

    @Test public void onlyASealedNoticeGivesItsFields() {
        LanRequest.Result open = mGate.notify("{\"text\":\"x\"}", NOW);
        assertEquals(200, open.getStatus());
        assertNull(open.sealedFields());
        pair();
        assertEquals("a", mGate.notify(notice("pc1", "a", NOW), NOW).sealedFields().get("id"));
        assertNull(mGate.notify(notice("pc1", "a", NOW), NOW).sealedFields());
    }
}
