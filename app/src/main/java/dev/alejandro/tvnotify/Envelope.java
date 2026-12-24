package dev.alejandro.tvnotify;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** An encrypted and authenticated message between two paired sides: AES-256-GCM, bound to its sender's id. */
final class Envelope {
    private static final int NONCE = 12;
    private static final int TAG_BITS = 128;

    private Envelope() {
    }

    static String seal(byte[] key, String from, String plain) {
        byte[] nonce = new byte[NONCE];
        new SecureRandom().nextBytes(nonce);
        return "{\"v\":1,\"from\":\"" + from + "\",\"nonce\":\"" + Crypto.base64(nonce) + "\",\"box\":\""
                + Crypto.base64(encrypt(key, from, nonce, plain)) + "\"}";
    }

    static byte[] encrypt(byte[] key, String from, byte[] nonce, String plain) {
        try {
            return cipher(Cipher.ENCRYPT_MODE, key, from, nonce).doFinal(Crypto.utf8(plain));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The text inside [json], or null unless [from] sealed it with [key]. */
    static String open(byte[] key, String from, String json) {
        Map<String, Object> fields = LanRequest.parse(json);
        return fields == null ? null : open(key, from, fields);
    }

    static String open(byte[] key, String from, Map<String, Object> fields) {
        if (!Long.valueOf(1).equals(fields.get("v")) || !from.equals(fields.get("from"))) return null;
        byte[] nonce = Crypto.unbase64(text(fields, "nonce"));
        if (nonce.length != NONCE) return null;
        try {
            byte[] plain = cipher(Cipher.DECRYPT_MODE, key, from, nonce).doFinal(Crypto.unbase64(text(fields, "box")));
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException refused) {
            return null;
        }
    }

    /** A string field, or null when it is missing or has another type. */
    static String text(Map<String, Object> fields, String name) {
        Object value = fields.get(name);
        return value instanceof String ? (String) value : null;
    }

    private static Cipher cipher(int mode, byte[] key, String from, byte[] nonce) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(Crypto.utf8("notify|1|" + from));
        return cipher;
    }
}
