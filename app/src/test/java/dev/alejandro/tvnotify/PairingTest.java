package dev.alejandro.tvnotify;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.io.InputStream;
import java.security.KeyPair;
import java.util.Map;
import java.util.Scanner;

public class PairingTest {
    private static final String PC_ID = "00112233445566aa";
    private final Pairing mPairing = new Pairing("aabbccddeeff0011", "Tele", "tv", 0L);
    private final KeyPair mPc = Crypto.newKeyPair();
    private final byte[] mPcPub = Crypto.encode(mPc);
    private final byte[] mPcNonce = new byte[16];

    static Map<String, Object> vectors() {
        InputStream in = PairingTest.class.getResourceAsStream("/vectors.json");
        try (Scanner scanner = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            return LanRequest.parse(scanner.next());
        }
    }

    private static byte[] bytes(Map<String, Object> from, String name) {
        return Crypto.unbase64((String) from.get(name));
    }

    /** The PC's side: returns the agreed secret, or null when the device refused. */
    private Crypto.Agreed agree() {
        LanRequest.Result hello = mPairing.handle("/pair/hello", "{\"name\":\"PC\",\"pub\":\"" + Crypto.base64(mPcPub) + "\"}", 1L);
        assertEquals(hello.getBody(), 200, hello.getStatus());
        Map<String, Object> device = LanRequest.parse(hello.getBody());
        LanRequest.Result answer = mPairing.handle("/pair/nonce", "{\"nonce\":\"" + Crypto.base64(mPcNonce) + "\"}", 2L);
        assertEquals(200, answer.getStatus());
        byte[] nonce = bytes(LanRequest.parse(answer.getBody()), "nonce");
        byte[] pub = bytes(device, "pub");
        assertArrayEquals(bytes(device, "commit"), Crypto.commitment(nonce, pub, mPcPub));
        return Crypto.derive(Crypto.secret(mPc, pub), mPcPub, pub, mPcNonce, nonce);
    }

    private LanRequest.Result finish(byte[] key) {
        return mPairing.handle("/pair/finish", Envelope.seal(key, "pc", "{\"id\":\"" + PC_ID + "\",\"name\":\"PC\"}"), 3L);
    }

    @Test public void matchesTheNodeVectors() {
        Map<String, Object> v = vectors();
        assertEquals(v.get("box"), Crypto.base64(Envelope.encrypt(bytes(v, "key"), (String) v.get("from"), bytes(v, "nonce"), (String) v.get("plain"))));
        Crypto.Agreed agreed = Crypto.derive(bytes(v, "secret"), bytes(v, "pcPub"), bytes(v, "devicePub"), bytes(v, "pcNonce"), bytes(v, "deviceNonce"));
        assertEquals(v.get("code"), agreed.code);
        assertArrayEquals(bytes(v, "derivedKey"), agreed.key);
        assertArrayEquals(bytes(v, "commit"), Crypto.commitment(bytes(v, "deviceNonce"), bytes(v, "devicePub"), bytes(v, "pcPub")));
    }

    @Test public void pairsOnlyAfterBothSidesConfirm() {
        Crypto.Agreed pc = agree();
        assertEquals(pc.code, mPairing.code());
        assertEquals(202, finish(pc.key).getStatus());
        assertNull(mPairing.paired());
        mPairing.confirm();
        LanRequest.Result done = finish(pc.key);
        assertEquals(200, done.getStatus());
        assertEquals("{\"id\":\"aabbccddeeff0011\",\"name\":\"Tele\",\"kind\":\"tv\"}", Envelope.open(pc.key, "device", done.getBody()));
        assertEquals(PC_ID, mPairing.paired().id);
        assertArrayEquals(pc.key, mPairing.paired().key);
        assertEquals("a lost answer can be asked for again", 200, finish(pc.key).getStatus());
    }

    @Test public void confirmingOnlyOnTheDeviceStoresNothing() {
        agree();
        mPairing.confirm();
        assertNull(mPairing.paired());
    }

    @Test public void aWrongKeyEndsTheAttempt() {
        Crypto.Agreed pc = agree();
        mPairing.confirm();
        assertEquals(403, finish(new byte[32]).getStatus());
        assertEquals(409, finish(pc.key).getStatus());
        assertNull(mPairing.paired());
    }

    @Test public void onlyOneAttemptPerScreen() {
        agree();
        assertEquals(409, mPairing.handle("/pair/hello", "{\"name\":\"X\",\"pub\":\"" + Crypto.base64(mPcPub) + "\"}", 3L).getStatus());
        assertNotNull(mPairing.code());
    }

    @Test public void refusingOrRunningOutOfTimeStoresNothing() {
        Crypto.Agreed pc = agree();
        mPairing.cancel();
        assertEquals(409, finish(pc.key).getStatus());

        Pairing late = new Pairing("aabbccddeeff0011", "Tele", "tv", 0L);
        assertEquals(409, late.handle("/pair/hello", "{\"name\":\"PC\",\"pub\":\"" + Crypto.base64(mPcPub) + "\"}", Pairing.WINDOW_MS).getStatus());
    }

    @Test public void aPointOutsideTheCurveIsRefused() {
        byte[] bad = mPcPub.clone();
        bad[64] ^= 1;
        assertEquals(400, mPairing.handle("/pair/hello", "{\"name\":\"PC\",\"pub\":\"" + Crypto.base64(bad) + "\"}", 1L).getStatus());
        assertEquals(400, mPairing.handle("/pair/hello", "{\"name\":\"PC\"}", 1L).getStatus());
        agree(); // a malformed message does not spend the attempt
    }

    @Test public void aPhoneGivesItsTokenOnlyInsideTheEnvelope() {
        Pairing phone = new Pairing("aabbccddeeff0011", "Celular", "phone", 0L, "secret-token");
        LanRequest.Result hello = phone.handle("/pair/hello", "{\"name\":\"PC\",\"pub\":\"" + Crypto.base64(mPcPub) + "\"}", 1L);
        LanRequest.Result nonce = phone.handle("/pair/nonce", "{\"nonce\":\"" + Crypto.base64(mPcNonce) + "\"}", 2L);
        byte[] pub = bytes(LanRequest.parse(hello.getBody()), "pub");
        byte[] key = Crypto.derive(Crypto.secret(mPc, pub), mPcPub, pub, mPcNonce, bytes(LanRequest.parse(nonce.getBody()), "nonce")).key;
        phone.confirm();
        String done = phone.handle("/pair/finish", Envelope.seal(key, "pc", "{\"id\":\"" + PC_ID + "\",\"name\":\"PC\"}"), 3L).getBody();
        for (String body : new String[]{hello.getBody(), nonce.getBody(), done}) assertEquals(-1, body.indexOf("secret-token"));
        Map<String, Object> device = LanRequest.parse(Envelope.open(key, "device", done));
        assertEquals("secret-token", device.get("token"));
        assertEquals("phone", device.get("kind"));
    }
}
