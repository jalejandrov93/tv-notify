package dev.alejandro.tvnotify;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** The primitives behind pairing. The Node side is sender/protocol.mjs; both must match vectors.json. */
final class Crypto {
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    private static final int POINT = 65;

    static final class Agreed {
        final byte[] key;
        final String code;

        Agreed(byte[] key, String code) {
            this.key = key;
            this.code = code;
        }
    }

    private Crypto() {
    }

    static KeyPair newKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The public key as an uncompressed point: 4, x, y. */
    static byte[] encode(KeyPair pair) {
        ECPoint point = ((ECPublicKey) pair.getPublic()).getW();
        byte[] out = new byte[POINT];
        out[0] = 4;
        put(point.getAffineX(), out, 1);
        put(point.getAffineY(), out, 33);
        return out;
    }

    private static void put(BigInteger value, byte[] out, int at) {
        byte[] bytes = value.toByteArray(); // may have a sign byte or be short
        int length = Math.min(32, bytes.length);
        System.arraycopy(bytes, bytes.length - length, out, at + 32 - length, length);
    }

    /** The shared secret. Throws IllegalArgumentException when [pub] is not a point of the curve. */
    static byte[] secret(KeyPair own, byte[] pub) {
        ECParameterSpec curve = ((ECPublicKey) own.getPublic()).getParams();
        ECPoint point = decode(pub, curve);
        try {
            KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
            agreement.init(own.getPrivate());
            agreement.doPhase(KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, curve)), true);
            return agreement.generateSecret();
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static ECPoint decode(byte[] pub, ECParameterSpec curve) {
        if (pub.length != POINT || pub[0] != 4) throw new IllegalArgumentException("not a public key");
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(pub, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(pub, 33, POINT));
        BigInteger p = ((ECFieldFp) curve.getCurve().getField()).getP();
        BigInteger right = x.multiply(x).add(curve.getCurve().getA()).multiply(x).add(curve.getCurve().getB()).mod(p);
        if (x.compareTo(p) >= 0 || y.compareTo(p) >= 0 || !y.multiply(y).mod(p).equals(right)) {
            throw new IllegalArgumentException("not a point of the curve");
        }
        return new ECPoint(x, y);
    }

    static byte[] commitment(byte[] deviceNonce, byte[] devicePub, byte[] pcPub) {
        return sha256(utf8("notify-commit"), deviceNonce, devicePub, pcPub);
    }

    static Agreed derive(byte[] secret, byte[] pcPub, byte[] devicePub, byte[] pcNonce, byte[] deviceNonce) {
        byte[] digest = sha256(utf8("notify-code"), pcPub, devicePub, pcNonce, deviceNonce);
        String number = new BigInteger(1, Arrays.copyOf(digest, 8)).mod(BigInteger.valueOf(1_000_000L)).toString();
        String code = "000000".substring(number.length()) + number;
        byte[] seed = hmac(join(pcNonce, deviceNonce), secret); // HKDF: extract, then one block of expand
        return new Agreed(hmac(seed, join(utf8("notify-key"), pcPub, devicePub, new byte[]{1})), code);
    }

    private static byte[] hmac(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] sha256(byte[]... parts) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(join(parts));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.write(part, 0, part.length);
        return out.toByteArray();
    }

    static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /** Unpadded base64url. java.util.Base64 needs Android 8 and android.util.Base64 does not run in JVM tests. */
    static String base64(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < bytes.length; i += 3) {
            int left = Math.min(3, bytes.length - i);
            int block = (bytes[i] & 0xFF) << 16 | (left > 1 ? (bytes[i + 1] & 0xFF) << 8 : 0) | (left > 2 ? bytes[i + 2] & 0xFF : 0);
            for (int c = 0; c <= left; c++) out.append(ALPHABET.charAt(block >> 18 - 6 * c & 63));
        }
        return out.toString();
    }

    /** The bytes of [text], or an empty array when it is null or not base64url. */
    static byte[] unbase64(String text) {
        if (text == null || text.length() % 4 == 1) return new byte[0];
        byte[] out = new byte[text.length() * 3 / 4];
        int bits = 0;
        int block = 0;
        int at = 0;
        for (int i = 0; i < text.length(); i++) {
            int value = ALPHABET.indexOf(text.charAt(i));
            if (value < 0) return new byte[0];
            block = block << 6 | value;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                out[at++] = (byte) (block >> bits);
            }
        }
        return out;
    }
}
