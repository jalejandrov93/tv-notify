package dev.alejandro.tvnotify;

import java.security.KeyPair;
import java.security.SecureRandom;
import java.util.Map;

/**
 * The device's half of one pairing attempt. It lives as long as the pairing screen and accepts a single PC.
 *
 * The device commits to its nonce before it sees the PC's, so nobody in the middle can steer the six digits that the
 * person compares. Nothing is paired until the person confirms here and the PC proves that it holds the same key.
 */
final class Pairing {
    static final long WINDOW_MS = 120_000L;
    private static final int NONCE = 16;
    private static final int NAME_MAX = 40;

    private enum Step { WAITING, HELLO, CODE, CLOSED }

    static final class Paired {
        final String id;
        final String name;
        final byte[] key;

        Paired(String id, String name, byte[] key) {
            this.id = id;
            this.name = name;
            this.key = key;
        }
    }

    private final String mId;
    private final String mName;
    private final String mKind;
    private final String mToken;
    private final long mOpenedAt;
    private final KeyPair mKeys = Crypto.newKeyPair();
    private final byte[] mPub = Crypto.encode(mKeys);
    private final byte[] mNonce = new byte[NONCE];
    private Step mStep = Step.WAITING;
    private byte[] mPcPub;
    private byte[] mSecret;
    private Crypto.Agreed mAgreed;
    private boolean mConfirmed;
    private Paired mPaired;
    private boolean mStored;

    Pairing(String id, String name, String kind, long now) {
        this(id, name, kind, now, null);
    }

    /** [token] is the address of a phone in Firebase; it only leaves encrypted. */
    Pairing(String id, String name, String kind, long now, String token) {
        mToken = token;
        mId = id;
        mName = name;
        mKind = kind;
        mOpenedAt = now;
        new SecureRandom().nextBytes(mNonce);
    }

    /** The six digits to compare, or null before a PC arrives. */
    synchronized String code() {
        return mStep == Step.CODE ? mAgreed.code : null;
    }

    /** The person says that both screens show the same digits. */
    synchronized void confirm() {
        if (mStep == Step.CODE) mConfirmed = true;
    }

    synchronized void cancel() {
        mStep = Step.CLOSED;
    }

    /** The PC that was paired, or null while either side has not confirmed. */
    synchronized Paired paired() {
        return mPaired;
    }

    /** True once the paired PC is safely stored: only then is it paired for the person. */
    synchronized boolean stored() {
        return mStored;
    }

    synchronized void setStored() {
        mStored = true;
    }

    synchronized boolean expired(long now) {
        return mPaired == null && now - mOpenedAt >= WINDOW_MS;
    }

    /** Refused, failed or out of time: only a new attempt can pair. */
    synchronized boolean closed(long now) {
        return mPaired == null && (mStep == Step.CLOSED || expired(now));
    }

    synchronized LanRequest.Result handle(String path, String body, long now) {
        if (expired(now)) mStep = Step.CLOSED;
        Map<String, Object> fields = LanRequest.parse(body);
        if (fields == null) return LanRequest.Result.error(400, "bad json");
        if (mStep == Step.WAITING && "/pair/hello".equals(path)) return hello(fields);
        if (mStep == Step.HELLO && "/pair/nonce".equals(path)) return nonce(fields);
        if (mStep == Step.CODE && "/pair/finish".equals(path)) return finish(fields);
        return LanRequest.Result.error(409, "pairing is not open");
    }

    private LanRequest.Result hello(Map<String, Object> fields) {
        byte[] pub = Crypto.unbase64(Envelope.text(fields, "pub"));
        try {
            mSecret = Crypto.secret(mKeys, pub);
        } catch (IllegalArgumentException e) {
            return LanRequest.Result.error(400, "bad key");
        }
        mPcPub = pub;
        mStep = Step.HELLO;
        return LanRequest.Result.of(200, "{\"name\":" + LanRequest.quote(mName) + ",\"pub\":\"" + Crypto.base64(mPub)
                + "\",\"commit\":\"" + Crypto.base64(Crypto.commitment(mNonce, mPub, mPcPub)) + "\"}");
    }

    private LanRequest.Result nonce(Map<String, Object> fields) {
        byte[] theirs = Crypto.unbase64(Envelope.text(fields, "nonce"));
        if (theirs.length != NONCE) return LanRequest.Result.error(400, "bad nonce");
        mAgreed = Crypto.derive(mSecret, mPcPub, mPub, theirs, mNonce);
        mStep = Step.CODE;
        return LanRequest.Result.of(200, "{\"nonce\":\"" + Crypto.base64(mNonce) + "\"}");
    }

    private LanRequest.Result finish(Map<String, Object> envelope) {
        String plain = Envelope.open(mAgreed.key, "pc", envelope);
        Map<String, Object> pc = plain == null ? null : LanRequest.parse(plain);
        String id = pc == null ? null : Envelope.text(pc, "id");
        if (id == null || !id.matches("[0-9a-f]{16}")) {
            mStep = Step.CLOSED;
            return LanRequest.Result.error(403, "not paired");
        }
        if (!mConfirmed) return LanRequest.Result.of(202, "{\"ok\":true,\"waiting\":true}");
        if (mPaired == null) {
            String name = Envelope.text(pc, "name");
            name = name == null ? "" : name.replaceAll("\\p{C}+", " ").trim();
            if (name.isEmpty()) name = "PC";
            mPaired = new Paired(id, name.substring(0, Math.min(NAME_MAX, name.length())), mAgreed.key);
        }
        return LanRequest.Result.of(200, Envelope.seal(mAgreed.key, "device",
                "{\"id\":\"" + mId + "\",\"name\":" + LanRequest.quote(mName) + ",\"kind\":\"" + mKind + "\""
                        + (mToken == null ? "" : ",\"token\":" + LanRequest.quote(mToken)) + "}"));
    }
}
