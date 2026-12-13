package com.md.mread;

import android.app.Notification;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Watches the notification stream and speaks the ones whose app is ticked. */
public class ReadNotifService extends NotificationListenerService {

    public static volatile boolean connected = false;

    private static final Pattern CODE = Pattern.compile("(?<!\\d)\\d{4,8}(?!\\d)");
    private static final Pattern SPACED_CODE = Pattern.compile("(?<!\\d)\\d{3}[ -]\\d{3}(?!\\d)");
    private static final Pattern ANY_DIGIT = Pattern.compile("\\d");

    private final Map<String, String> labelCache = new HashMap<>();

    private String lastFingerprint = "";
    private long lastAt = 0L;

    @Override
    public void onListenerConnected() {
        connected = true;
    }

    @Override
    public void onListenerDisconnected() {
        connected = false;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            handle(sbn);
        } catch (Exception e) {
            Log.w("MRead", "notification skipped", e);
        }
    }

    private void handle(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null) return;
        if (getPackageName().equals(pkg)) return;

        Prefs p = Prefs.get(this);
        if (!p.master()) return;
        if (!p.isSelected(pkg)) return;

        Notification n = sbn.getNotification();
        if (n == null) return;
        int flags = n.flags;
        if ((flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        if ((flags & Notification.FLAG_ONGOING_EVENT) != 0) return;

        Bundle ex = n.extras;
        if (ex == null) return;

        String title = str(ex.getCharSequence(Notification.EXTRA_TITLE));
        String text = str(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (text.length() == 0) text = str(ex.getCharSequence(Notification.EXTRA_TEXT));
        if (text.length() == 0) text = str(ex.getCharSequence(Notification.EXTRA_SUB_TEXT));
        if (text.length() == 0) {
            CharSequence[] lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0) text = str(lines[0]);
        }
        if (text.length() == 0 && title.length() == 0) return;
        if (p.skipCodes() && looksLikeCode(title + " " + text)) return;

        String label = appLabel(pkg);
        if (text.length() == 0) text = title;
        if (title.length() > 0 && title.equalsIgnoreCase(label)) title = "";
        if (title.length() > 0 && title.equals(text)) title = "";

        String fingerprint = pkg + "|" + title + "|" + text;
        long now = System.currentTimeMillis();
        if (fingerprint.equals(lastFingerprint) && now - lastAt < 10000L) return;
        lastFingerprint = fingerprint;
        lastAt = now;

        StringBuilder spoken = new StringBuilder();
        spoken.append(label).append(". ");
        if (title.length() > 0) spoken.append(title).append(". ");
        spoken.append(text);

        SpeechEngine.get(this).speak(spoken.toString());
        p.addRecent(label, title.length() > 0 ? title + ": " + text : text);
    }

    /** One-time codes and verification numbers, which should not be read out loud. */
    static boolean looksLikeCode(String s) {
        if (s == null || s.length() == 0) return false;
        if (CODE.matcher(s).find() || SPACED_CODE.matcher(s).find()) return true;
        String t = s.toLowerCase(Locale.ROOT);
        boolean keyword = t.contains("otp") || t.contains("code") || t.contains("verification")
                || t.contains("verify") || t.contains("one-time") || t.contains("2fa")
                || t.contains("رمز") || t.contains("كود") || t.contains("التحقق")
                || t.contains("تأكيد") || t.contains("تاكيد") || t.contains("كلمة المرور");
        return keyword && ANY_DIGIT.matcher(s).find();
    }

    private static String str(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }

    private String appLabel(String pkg) {
        String cached = labelCache.get(pkg);
        if (cached != null) return cached;
        String label = pkg;
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            label = pm.getApplicationLabel(ai).toString();
        } catch (Exception ignored) {
        }
        labelCache.put(pkg, label);
        return label;
    }
}
