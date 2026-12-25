package dev.alejandro.tvnotify;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/** The PCs that may send notices, in app-private storage that backups leave out. */
final class PairedSenders implements NoticeGate.Senders, NoticeGate.Store, Router.PairedStore {
    private static final String SENDER = "sender.";
    private static final String TOKEN_GIVEN = "token_given.";
    private static PairedSenders sInstance;

    private final SharedPreferences mPrefs;

    private PairedSenders(Context context) {
        mPrefs = context.getApplicationContext().getSharedPreferences("pairing", Context.MODE_PRIVATE);
    }

    static synchronized PairedSenders get(Context context) {
        if (sInstance == null) sInstance = new PairedSenders(context);
        return sInstance;
    }

    /** This device's own id, made on first use. */
    synchronized String deviceId() {
        String id = mPrefs.getString("device", null);
        if (id == null) {
            byte[] bytes = new byte[8];
            new SecureRandom().nextBytes(bytes);
            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) hex.append(String.format("%02x", b & 0xFF));
            id = hex.toString();
            mPrefs.edit().putString("device", id).apply();
        }
        return id;
    }

    /** Stores a PC, replacing its previous key. Returns false when the storage failed. */
    @Override
    public boolean add(Pairing.Paired pc) {
        return mPrefs.edit().putString(SENDER + pc.id, Crypto.base64(pc.key) + " " + pc.name).putBoolean("closed", true).commit();
    }

    /** Forgets every PC. Unsigned notices stay refused. */
    void forgetAll() {
        SharedPreferences.Editor editor = mPrefs.edit();
        for (String name : mPrefs.getAll().keySet()) if (name.startsWith(SENDER) || name.startsWith(TOKEN_GIVEN)) editor.remove(name);
        editor.apply();
    }

    List<String> names() {
        List<String> names = new ArrayList<>();
        for (String name : mPrefs.getAll().keySet()) {
            if (name.startsWith(SENDER)) names.add(mPrefs.getString(name, "").split(" ", 2)[1]);
        }
        return names;
    }

    @Override
    public byte[] key(String id) {
        String stored = mPrefs.getString(SENDER + id, null);
        return stored == null ? null : Crypto.unbase64(stored.split(" ", 2)[0]);
    }

    @Override
    public boolean onlyPaired() {
        return mPrefs.getBoolean("closed", false);
    }

    /** The phone's current address in Firebase, or null before Google gives one. */
    String token() {
        return mPrefs.getString("token", null);
    }

    void setToken(String token) {
        mPrefs.edit().putString("token", token).apply();
    }

    /** Remembers which address that PC got when it was paired. */
    void setTokenGiven(String pc, String token) {
        mPrefs.edit().putString(TOKEN_GIVEN + pc, token).apply();
    }

    /** True when Google changed the address after a pairing: that PC still sends to the old one. */
    boolean tokenChanged() {
        if (token() == null) return false;
        for (String name : mPrefs.getAll().keySet()) {
            if (name.startsWith(TOKEN_GIVEN) && !token().equals(mPrefs.getString(name, null))) return true;
        }
        return false;
    }

    String seen() {
        return mPrefs.getString("seen", "");
    }

    @Override
    public void save(String seen) {
        mPrefs.edit().putString("seen", seen).apply();
    }
}
