import android.app.Application;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;

import com.md.mread.Prefs;
import com.md.mread.ReadNotifService;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks the notification pipeline without a phone: which notifications get read, which are skipped. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ReadServiceTest {

    private Application app;
    private ReadNotifService service;
    private Prefs prefs;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        try {
            java.lang.reflect.Field f = Prefs.class.getDeclaredField("instance");
            f.setAccessible(true);
            f.set(null, null);
        } catch (Exception ignored) {
        }
        app.getSharedPreferences("mread", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        prefs = Prefs.get(app);
        install("com.whatsapp", "WhatsApp");
        install("com.facebook.katana", "Facebook");
        prefs.clearAll();
        prefs.setMaster(true);
        service = Robolectric.buildService(ReadNotifService.class).create().get();
    }

    private void install(String pkg, String label) {
        org.robolectric.shadows.ShadowPackageManager spm = org.robolectric.Shadows.shadowOf(app.getPackageManager());
        android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo();
        pi.packageName = pkg;
        android.content.pm.ApplicationInfo ai = new android.content.pm.ApplicationInfo();
        ai.packageName = pkg;
        ai.nonLocalizedLabel = label;
        pi.applicationInfo = ai;
        spm.installPackage(pi);
    }

    private StatusBarNotification notif(String pkg, String title, String text, int flags) {
        Notification n = new Notification();
        n.flags = flags;
        n.extras = new Bundle();
        if (title != null) n.extras.putCharSequence(Notification.EXTRA_TITLE, title);
        if (text != null) n.extras.putCharSequence(Notification.EXTRA_TEXT, text);
        return new StatusBarNotification(pkg, pkg, 1, null, 1000, 1000, 0, n,
                android.os.Process.myUserHandle(), System.currentTimeMillis());
    }

    @Test
    public void readsTickedAppOnly() {
        prefs.selectAll(Arrays.asList("com.whatsapp"));

        service.onNotificationPosted(notif("com.whatsapp", "محمود", "تمام يا هندسة، الملف جاهز", 0));
        assertEquals(1, prefs.recent().size());
        String[] row = prefs.recent().get(0);
        assertEquals("WhatsApp", row[1]);
        assertTrue(row[2].contains("محمود"));
        assertTrue(row[2].contains("تمام يا هندسة"));

        service.onNotificationPosted(notif("com.facebook.katana", "سارة", "تعليق جديد", 0));
        assertEquals("unticked app must not be read", 1, prefs.recent().size());
    }

    @Test
    public void skipsDuplicatesGroupSummariesAndOngoing() {
        prefs.selectAll(Arrays.asList("com.whatsapp"));

        StatusBarNotification sbn = notif("com.whatsapp", "محمود", "الرسالة وصلت", 0);
        service.onNotificationPosted(sbn);
        service.onNotificationPosted(sbn);
        assertEquals("same notification twice is read once", 1, prefs.recent().size());

        service.onNotificationPosted(notif("com.whatsapp", "3 محادثات", "3 رسائل جديدة", Notification.FLAG_GROUP_SUMMARY));
        assertEquals("group summary is skipped", 1, prefs.recent().size());

        service.onNotificationPosted(notif("com.whatsapp", "مشغل الموسيقى", "أغنية", Notification.FLAG_ONGOING_EVENT));
        assertEquals("ongoing notification is skipped", 1, prefs.recent().size());
    }

    @Test
    public void masterSwitchStopsReading() {
        prefs.selectAll(Arrays.asList("com.whatsapp"));
        prefs.setMaster(false);
        service.onNotificationPosted(notif("com.whatsapp", "محمود", "تمام", 0));
        assertEquals("paused app reads nothing", 0, prefs.recent().size());
    }

    @Test
    public void emptyNotificationIsIgnored() {
        prefs.selectAll(Arrays.asList("com.whatsapp"));
        service.onNotificationPosted(notif("com.whatsapp", null, null, 0));
        assertEquals(0, prefs.recent().size());
    }

    @Test
    public void ownNotificationsAreIgnored() {
        prefs.selectAll(Arrays.asList(app.getPackageName()));
        service.onNotificationPosted(notif(app.getPackageName(), "M Read", "hi", 0));
        assertEquals(0, prefs.recent().size());
    }

    @Test
    public void verificationCodesAreSkippedByDefault() {
        prefs.selectAll(Arrays.asList("com.whatsapp"));
        service.onNotificationPosted(notif("com.whatsapp", "WhatsApp", "Your code is 123456", 0));
        service.onNotificationPosted(notif("com.whatsapp", "بنك مصر", "رمز التحقق 4821 لا تشاركه مع أحد", 0));
        assertEquals("codes must not be read out", 0, prefs.recent().size());
    }

    @Test
    public void verificationCodesReadWhenTurnedOn() {
        prefs.selectAll(Arrays.asList("com.whatsapp"));
        prefs.setSkipCodes(false);
        service.onNotificationPosted(notif("com.whatsapp", "WhatsApp", "Your code is 123456", 0));
        assertEquals(1, prefs.recent().size());
    }

    @Test
    public void normalMessageWithSmallNumbersIsStillRead() {
        prefs.selectAll(Arrays.asList("com.whatsapp"));
        service.onNotificationPosted(notif("com.whatsapp", "محمود", "هعدي عليك الساعة 10", 0));
        assertEquals(1, prefs.recent().size());
    }
}
