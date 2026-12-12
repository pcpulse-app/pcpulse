package com.mdibrahim.mnotes;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** The password lock for the Important data section.
 *  The entries are AES-256-GCM encrypted with a key derived from his password.
 *  Nothing in that section is stored in the clear, so nothing can be read without the password. */
public class Lock {
    static final int ITER = 120000;
    static final int KEY_BITS = 256;

    private final File file;
    private byte[] salt, verifier, iv, ct;
    private String hint = "";
    private byte[] keyBytes;      // in memory only, while unlocked
    private JSONObject plain;     // decrypted entries, in memory only
    private boolean unlocked;

    public Lock(Context c) { this(c, "important.json"); }

    public Lock(Context c, String fileName) {
        file = new File(c.getFilesDir(), fileName);
        load();
    }

    public static byte[] random(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return b;
    }

    public static byte[] derive(String password, byte[] salt, int iter) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iter, KEY_BITS);
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return f.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            return null;
        }
    }

    static byte[] sha256(byte[] b) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(b);
        } catch (Exception e) {
            return new byte[0];
        }
    }

    public static String b64(byte[] b) {
        return android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP);
    }

    public static byte[] unb64(String s) {
        try {
            return android.util.Base64.decode(s, android.util.Base64.NO_WRAP);
        } catch (Exception e) {
            return new byte[0];
        }
    }

    /** AES-GCM: returns {iv, ct} */
    public static byte[][] seal(byte[] key, byte[] data) {
        try {
            byte[] iv = random(12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            return new byte[][]{iv, c.doFinal(data)};
        } catch (Exception e) {
            return null;
        }
    }

    public static byte[] open(byte[] key, byte[] iv, byte[] ct) {
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            return c.doFinal(ct);
        } catch (Exception e) {
            return null;
        }
    }

    public void load() {
        JSONObject o = Store.readJson(file);
        if (o == null) return;
        salt = unb64(o.optString("salt", ""));
        verifier = unb64(o.optString("verifier", ""));
        iv = unb64(o.optString("iv", ""));
        ct = unb64(o.optString("ct", ""));
        hint = o.optString("hint", "");
    }

    public boolean hasPassword() {
        return salt != null && salt.length > 0 && ct != null && ct.length > 0;
    }

    public String hint() { return hint; }
    public boolean isUnlocked() { return unlocked; }
    public JSONObject plain() { return plain; }
    public byte[] keyBytes() { return keyBytes; }

    /** First-time setup: he chooses the password. */
    public boolean create(String password, String hintText) {
        try {
            salt = random(16);
            byte[] k = derive(password, salt, ITER);
            if (k == null) return false;
            JSONObject empty = new JSONObject();
            empty.put("items", new org.json.JSONArray());
            byte[] plainBytes = empty.toString().getBytes("UTF-8");
            byte[][] sealed = seal(k, plainBytes);
            if (sealed == null) return false;
            iv = sealed[0];
            ct = sealed[1];
            verifier = sha256(k);
            hint = hintText == null ? "" : hintText;
            keyBytes = k;
            plain = empty;
            unlocked = true;
            write();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean unlock(String password) {
        if (!hasPassword()) return false;
        byte[] k = derive(password, salt, ITER);
        if (k == null) return false;
        if (!Arrays.equals(sha256(k), verifier)) return false;
        byte[] data = open(k, iv, ct);
        if (data == null) return false;
        try {
            plain = new JSONObject(new String(data, "UTF-8"));
        } catch (Exception e) {
            return false;
        }
        keyBytes = k;
        unlocked = true;
        return true;
    }

    /** Unlock with a key recovered from the fingerprint-protected keystore entry. */
    public boolean unlockWithKey(byte[] k) {
        if (k == null || iv == null) return false;
        byte[] data = open(k, iv, ct);
        if (data == null) return false;
        try {
            plain = new JSONObject(new String(data, "UTF-8"));
        } catch (Exception e) {
            return false;
        }
        keyBytes = k;
        unlocked = true;
        return true;
    }

    public void lock() {
        unlocked = false;
        keyBytes = null;
        plain = null;
    }

    /** Encrypt and write the entries back. Requires an unlocked section. */
    public void save(JSONObject entries) {
        if (keyBytes == null) return;
        plain = entries;
        try {
            byte[][] sealed = seal(keyBytes, entries.toString().getBytes("UTF-8"));
            if (sealed == null) return;
            iv = sealed[0];
            ct = sealed[1];
            write();
        } catch (Exception ignored) {}
    }

    public boolean changePassword(String oldPw, String newPw) {
        if (!unlock(oldPw)) return false;
        JSONObject data = plain;
        try {
            salt = random(16);
            byte[] k = derive(newPw, salt, ITER);
            if (k == null) return false;
            byte[][] sealed = seal(k, data.toString().getBytes("UTF-8"));
            if (sealed == null) return false;
            iv = sealed[0];
            ct = sealed[1];
            verifier = sha256(k);
            keyBytes = k;
            unlocked = true;
            write();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void wipe() {
        file.delete();
        new File(file.getParentFile(), "fp.json").delete();
        salt = verifier = iv = ct = null;
        keyBytes = null;
        plain = null;
        unlocked = false;
        hint = "";
    }

    private void write() {
        JSONObject o = new JSONObject();
        try {
            o.put("v", 1);
            o.put("iter", ITER);
            o.put("salt", b64(salt));
            o.put("verifier", b64(verifier));
            o.put("iv", b64(iv));
            o.put("ct", b64(ct));
            o.put("hint", hint);
        } catch (Exception ignored) {}
        Store.writeJson(file, o);
    }
}
