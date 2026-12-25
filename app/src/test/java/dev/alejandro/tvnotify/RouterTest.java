package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RouterTest {
    private static final String PLAIN = "{\"text\":\"x\"}";
    private final byte[] mKey = new byte[32];
    private boolean mStorageWorks = true;
    private final Router mRouter = new Router(new NoticeGate(new NoticeGate.Senders() {
        @Override public byte[] key(String id) {
            return "pc1".equals(id) ? mKey : null;
        }

        @Override public boolean onlyPaired() {
            return true;
        }
    }, "", seen -> { }), pc -> mStorageWorks);

    @Test public void noSpellingOfThePathSkipsTheGate() {
        for (String path : new String[]{"/notify", "/notify?x", "/notify?", "/notify/", "//notify", "/notify#a", "/NOTIFY", "/notify;a", "/%6eotify"}) {
            LanRequest.Result result = mRouter.handle("POST", path, PLAIN, 0L, 0L);
            assertNull(path, result.toPayload());
            assertTrue(path, result.getStatus() >= 400);
        }
        assertEquals("{\"ok\":true,\"app\":\"tvnotify\"}", mRouter.handle("GET", "/health", "", 0L, 0L).getBody());
    }

    @Test public void anAcceptedNoticeIsAcknowledgedWithTheKey() {
        String notice = Envelope.seal(mKey, "pc1", "{\"id\":\"n1\",\"at\":5,\"text\":\"x\"}");
        LanRequest.Result first = mRouter.handle("POST", "/notify", notice, 5L, 0L);
        assertEquals("x", first.toPayload().getText());
        assertEquals("{\"id\":\"n1\"}", Envelope.open(mKey, "device", first.getBody()));
        LanRequest.Result again = mRouter.handle("POST", "/notify", notice, 5L, 0L);
        assertNull(again.toPayload());
        assertEquals("{\"id\":\"n1\"}", Envelope.open(mKey, "device", again.getBody()));
    }

    @Test public void pairingIsRefusedUnlessAScreenIsOpenAndAnOldScreenCannotCloseTheNewOne() {
        assertEquals(409, mRouter.handle("POST", "/pair/hello", "{}", 0L, 0L).getStatus());
        Pairing old = new Pairing("aabbccddeeff0011", "Tele", "tv", 0L);
        Pairing fresh = new Pairing("aabbccddeeff0011", "Tele", "tv", 0L);
        mRouter.open(old);
        mRouter.open(fresh);
        mRouter.close(old);
        assertEquals(400, mRouter.handle("POST", "/pair/hello", "{}", 0L, 0L).getStatus());
        mRouter.close(fresh);
        assertEquals(409, mRouter.handle("POST", "/pair/hello", "{}", 0L, 0L).getStatus());
    }

    @Test public void aPairingCountsOnlyOnceItIsStored() {
        Pairing pairing = new Pairing("aabbccddeeff0011", "Tele", "tv", 0L);
        mRouter.open(pairing);
        java.security.KeyPair pc = Crypto.newKeyPair();
        byte[] pub = Crypto.encode(pc);
        byte[] nonce = new byte[16];
        byte[] device = Crypto.unbase64((String) LanRequest.parse(mRouter.handle("POST", "/pair/hello",
                "{\"pub\":\"" + Crypto.base64(pub) + "\"}", 0L, 0L).getBody()).get("pub"));
        byte[] theirs = Crypto.unbase64((String) LanRequest.parse(mRouter.handle("POST", "/pair/nonce",
                "{\"nonce\":\"" + Crypto.base64(nonce) + "\"}", 0L, 0L).getBody()).get("nonce"));
        byte[] key = Crypto.derive(Crypto.secret(pc, device), pub, device, nonce, theirs).key;
        String finish = Envelope.seal(key, "pc", "{\"id\":\"00112233445566aa\",\"name\":\"PC\\u001b[2J\"}");
        pairing.confirm();
        mStorageWorks = false;
        assertEquals(500, mRouter.handle("POST", "/pair/finish", finish, 0L, 0L).getStatus());
        assertFalse(pairing.stored());
        mStorageWorks = true;
        assertEquals(200, mRouter.handle("POST", "/pair/finish", finish, 0L, 0L).getStatus());
        assertTrue(pairing.stored());
        assertEquals("PC [2J", pairing.paired().name);
    }

    @Test public void aPhoneTakesNoNoticesOverTheNetwork() {
        Router phone = new Router(null, pc -> true);
        assertEquals(404, phone.handle("POST", "/notify", PLAIN, 0L, 0L).getStatus());
        assertEquals(200, phone.handle("GET", "/health", "", 0L, 0L).getStatus());
    }
}
