package com.mdibrahim.mnotes;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.fingerprint.FingerprintManager;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import org.json.JSONObject;

import java.io.File;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Fingerprint unlock for the Important data section.
 *  A hardware-backed key in the Android keystore, usable only after a fingerprint,
 *  unlocks the data key. Without the fingerprint it cannot be used at all. */
public class Fp {
    static final String ALIAS = "mnotes_fp";
    static CancellationSignal signal;

    public interface Callback { void ok(byte[] a, byte[] b); void fail(String message); }

    static File file(Context c) { return new File(c.getFilesDir(), "fp.json"); }

    public static boolean hardware(Context c) {
        try {
            FingerprintManager fm = (FingerprintManager) c.getSystemService(Context.FINGERPRINT_SERVICE);
            return fm != null && fm.isHardwareDetected() && fm.hasEnrolledFingerprints()
                    && c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FINGERPRINT);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean enabled(Context c) { return file(c).exists(); }

    static SecretKey key(boolean create) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        if (!create) return null;
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
                .build();
        kg.init(spec);
        return kg.generateKey();
    }

    public static void disable(Context c) {
        file(c).delete();
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS);
        } catch (Throwable ignored) {}
    }

    /** Turn fingerprint unlock on: one fingerprint press seals the data key into the keystore. */
    public static void enable(final Activity a, final byte[] dataKey, final Callback cb) {
        try {
            SecretKey k = key(true);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, k);
            authenticate(a, c, new Callback() {
                public void ok(byte[] iv, byte[] ct) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("iv", Lock.b64(iv));
                        o.put("ct", Lock.b64(ct));
                    } catch (Exception ignored) {}
                    Store.writeJson(file(a), o);
                    cb.ok(iv, ct);
                }
                public void fail(String m) { cb.fail(m); }
            }, dataKey);
        } catch (Throwable t) {
            cb.fail("Fingerprint unlock is not available on this phone.");
        }
    }

    /** Unlock: one fingerprint press returns the data key. */
    public static void unlock(final Activity a, final Callback cb) {
        JSONObject o = Store.readJson(file(a));
        if (o == null) { cb.fail("Fingerprint unlock is off."); return; }
        final byte[] iv = Lock.unb64(o.optString("iv", ""));
        final byte[] ct = Lock.unb64(o.optString("ct", ""));
        try {
            SecretKey k = key(false);
            if (k == null) { disable(a); cb.fail("Fingerprint unlock is off."); return; }
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, iv));
            authenticate(a, c, new Callback() {
                public void ok(byte[] x, byte[] y) { cb.ok(x, y); }
                public void fail(String m) { cb.fail(m); }
            }, ct);
        } catch (Throwable t) {
            disable(a);
            cb.fail("Fingerprint unlock needs to be set up again. Open with your password.");
        }
    }

    private static void authenticate(final Activity a, final Cipher cipher, final Callback cb, final byte[] payload) {
        try {
            FingerprintManager fm = (FingerprintManager) a.getSystemService(Context.FINGERPRINT_SERVICE);
            if (fm == null) { cb.fail("Fingerprint unlock is not available on this phone."); return; }
            cancel();
            signal = new CancellationSignal();
            final boolean encrypt = cipher.getIV() == null;
            fm.authenticate(new FingerprintManager.CryptoObject(cipher), signal, 0,
                    new FingerprintManager.AuthenticationCallback() {
                        @Override public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                            try {
                                Cipher c = result.getCryptoObject().getCipher();
                                if (encrypt) {
                                    byte[] ct = c.doFinal(payload);
                                    cb.ok(c.getIV(), ct);
                                } else {
                                    byte[] out = c.doFinal(payload);
                                    cb.ok(out, null);
                                }
                            } catch (Throwable t) {
                                cb.fail("Could not unlock. Try your password.");
                            }
                        }
                        @Override public void onAuthenticationFailed() { }
                        @Override public void onAuthenticationError(int code, CharSequence msg) {
                            if (code == FingerprintManager.FINGERPRINT_ERROR_CANCELED) return;
                            cb.fail(msg == null ? "Fingerprint failed." : msg.toString());
                        }
                    }, new Handler(Looper.getMainLooper()));
        } catch (Throwable t) {
            cb.fail("Fingerprint unlock is not available on this phone.");
        }
    }

    public static void cancel() {
        try {
            if (signal != null) signal.cancel();
        } catch (Throwable ignored) {}
        signal = null;
    }
}
