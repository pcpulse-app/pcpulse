package com.mdibrahim.mnotifylog;

import android.app.Notification;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class NotifService extends NotificationListenerService {
    final Map<String, String> labels = new HashMap<>();
    final Map<String, String> last = new HashMap<>();
    final Handler main = new Handler(Looper.getMainLooper());

    String label(String pkg) {
        String l = labels.get(pkg);
        if (l != null) return l;
        try {
            PackageManager pm = getPackageManager();
            l = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { l = pkg; }
        labels.put(pkg, l);
        return l;
    }

    static String str(Bundle b, String k) {
        CharSequence c = b.getCharSequence(k);
        return c == null ? "" : c.toString().trim();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (!Db.logging(this)) return;
            String pkg = sbn.getPackageName();
            if (pkg.equals(getPackageName())) return;
            Set<String> ign = Db.ignored(this);
            if (ign.contains(pkg)) return;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
            Bundle e = n.extras;
            if (e == null) return;
            String title = str(e, Notification.EXTRA_TITLE_BIG);
            if (title.isEmpty()) title = str(e, Notification.EXTRA_TITLE);
            String text = str(e, Notification.EXTRA_BIG_TEXT);
            if (text.isEmpty()) text = str(e, Notification.EXTRA_TEXT);
            if (title.isEmpty() && text.isEmpty()) return;
            String key = sbn.getKey();
            String sig = title + "\u0001" + text;
            if (sig.equals(last.get(key))) return;
            last.put(key, sig);
            if (last.size() > 500) last.clear();
            long ts = sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis();
            Db.get(this).insert(pkg, label(pkg), title, text, ts);
            Runnable r = Db.listener;
            if (r != null) main.post(r);
        } catch (Throwable ignored) {}
    }
}
