import android.app.Application;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.provider.Settings;
import android.speech.tts.Voice;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;

import com.md.mread.MainActivity;
import com.md.mread.Prefs;
import com.md.mread.R;
import com.md.mread.SpeechEngine;
import com.md.mread.VoiceAdapter;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowPackageManager;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TestShots {

    private static final String[][] APPS = {
            {"com.whatsapp", "WhatsApp", "whatsapp"},
            {"org.telegram.messenger", "Telegram", "telegram"},
            {"com.facebook.katana", "Facebook", "facebook"},
            {"com.facebook.orca", "Messenger", "messenger"},
            {"com.instagram.android", "Instagram", "instagram"},
            {"com.google.android.youtube", "YouTube", "youtube"},
            {"com.google.android.gm", "Gmail", "gmail"},
            {"com.twitter.android", "X", "x"},
            {"com.snapchat.android", "Snapchat", "snapchat"},
            {"com.discord", "Discord", "discord"},
            {"com.linkedin.android", "LinkedIn", "linkedin"},
            {"com.netflix.mediaclient", "Netflix", "netflix"},
    };

    private Application app;
    private ShadowPackageManager spm;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        spm = shadowOf(app.getPackageManager());
        for (String[] a : APPS) {
            addApp(a[0], a[1], a[2]);
        }
        seedVoices();
    }

    private void addApp(String pkg, String label, String iconName) {
        PackageInfo pi = new PackageInfo();
        pi.packageName = pkg;
        ApplicationInfo ai = new ApplicationInfo();
        ai.packageName = pkg;
        ai.nonLocalizedLabel = label;
        ai.icon = 0x7f990001;
        pi.applicationInfo = ai;
        spm.installPackage(pi);

        ComponentName cn = new ComponentName(pkg, pkg + ".MainActivity");
        spm.addActivityIfNotPresent(cn);
        IntentFilter f = new IntentFilter(Intent.ACTION_MAIN);
        f.addCategory(Intent.CATEGORY_LAUNCHER);
        spm.addIntentFilterForActivity(cn, f);

        Drawable d = loadIcon(iconName);
        if (d != null) {
            spm.setApplicationIcon(pkg, d);
            spm.addDrawableResolution(pkg, 0x7f990001, d);
        }
    }

    private Drawable loadIcon(String name) {
        File f = new File("/tmp/icons4/" + name + ".png");
        if (!f.exists()) return null;
        Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (b == null) return null;
        return new BitmapDrawable(app.getResources(), b);
    }

    @SuppressWarnings("unchecked")
    private void seedVoices() {
        SpeechEngine se = SpeechEngine.get(app);
        try {
            Field readyF = SpeechEngine.class.getDeclaredField("ready");
            readyF.setAccessible(true);
            readyF.setBoolean(se, true);

            Field offF = SpeechEngine.class.getDeclaredField("offlineVoices");
            offF.setAccessible(true);
            List<Voice> offline = (List<Voice>) offF.get(se);
            offline.clear();
            offline.add(new Voice("ar-eg-x-egf-local", new Locale("ar", "EG"), 400, 200, false, new HashSet<String>()));
            offline.add(new Voice("ar-eg-x-egm-local", new Locale("ar", "EG"), 300, 300, false, new HashSet<String>()));

            Field onF = SpeechEngine.class.getDeclaredField("onlineVoices");
            onF.setAccessible(true);
            List<Voice> online = (List<Voice>) onF.get(se);
            online.clear();
            online.add(new Voice("ar-sa-x-saf-network", new Locale("ar", "SA"), 300, 400, true, new HashSet<String>()));
        } catch (Exception e) {
            System.out.println("voice seed failed: " + e);
        }
    }

    private void settle() {
        try {
            shadowOf(Looper.getMainLooper()).idle();
        } catch (Throwable ignored) {
        }
    }

    private void forceVisible(View v) {
        v.setAlpha(1f);
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) forceVisible(g.getChildAt(i));
        }
    }

    private void shot(ActivityController<MainActivity> c, String name) throws Exception {
        shot(c, name, 0);
    }

    private void shot(ActivityController<MainActivity> c, String name, final int scrollY) throws Exception {
        settle();
        forceVisible(c.get().getWindow().getDecorView());
        settle();
        View root = c.get().getWindow().getDecorView();
        int w = 1080, h = 2400;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        if (scrollY > 0) {
            View sv = c.get().findViewById(R.id.pageHome);
            if (sv instanceof android.widget.ScrollView) ((android.widget.ScrollView) sv).scrollTo(0, scrollY);
            settle();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF07070A);
        root.draw(canvas);
        File out = new File("/tmp/shots/" + name + ".png");
        FileOutputStream fos = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("wrote " + out + " " + out.length());
    }

    /** Renders the activity with the confirm dialog drawn over it. */
    private void shotWithDialog(ActivityController<MainActivity> c, String name) throws Exception {
        settle();
        forceVisible(c.get().getWindow().getDecorView());
        View root = c.get().getWindow().getDecorView();
        int w = 1080, h = 2400;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF07070A);
        root.draw(canvas);

        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        if (dialog != null && dialog.isShowing()) {
            View dv = dialog.getWindow().getDecorView();
            int dw = (int) (w * 0.9f);
            dv.measure(View.MeasureSpec.makeMeasureSpec(dw, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
            int dh = dv.getMeasuredHeight();
            dv.layout(0, 0, dw, dh);
            canvas.save();
            canvas.drawColor(0x88000000);
            canvas.translate((w - dw) / 2f, (h - dh) / 2f);
            dv.draw(canvas);
            canvas.restore();
        }

        File out = new File("/tmp/shots/" + name + ".png");
        FileOutputStream fos = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("wrote " + out + " " + out.length());
    }

    @Test
    public void firstRun() throws Exception {
        Prefs p = Prefs.get(app);
        p.clearAll();
        p.setMaster(true);
        p.setFemale(false);
        Settings.Secure.putString(app.getContentResolver(), "enabled_notification_listeners", "");
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        Thread.sleep(400);
        settle();
        shot(c, "01-home-first-run");
        c.pause().stop().destroy();
    }

    @Test
    public void ready() throws Exception {
        Prefs p = Prefs.get(app);
        p.clearAll();
        p.setMaster(true);
        p.setFemale(true);
        p.selectAll(Arrays.asList("com.whatsapp", "org.telegram.messenger", "com.facebook.katana",
                "com.facebook.orca", "com.google.android.youtube", "com.instagram.android"));
        Settings.Secure.putString(app.getContentResolver(), "enabled_notification_listeners",
                "com.md.mread/com.md.mread.ReadNotifService");
        p.addRecent("WhatsApp", "محمود: تمام يا هندسة، الملف جاهز وهبعتهولك بكرة الصبح");
        p.addRecent("Telegram", "شغل جديد: الرسالة وصلت من شركة النور");
        p.addRecent("Facebook", "سارة كتبت تعليق على البوست بتاعك");
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        Thread.sleep(400);
        settle();
        shot(c, "02-home-ready");
        shot(c, "05-home-bottom", 900);

        c.get().findViewById(R.id.btnChoose).performClick();
        settle();
        shot(c, "03-apps");

        c.get().findViewById(R.id.backApps).performClick();
        settle();
        c.get().findViewById(R.id.btnVoices).performClick();
        settle();
        shot(c, "04-voices");

        // tap the voice that needs the internet: the confirm dialog must appear
        ListView list = (ListView) c.get().findViewById(R.id.voiceList);
        VoiceAdapter va = (VoiceAdapter) list.getAdapter();
        for (int i = 0; i < va.getCount(); i++) {
            Object row = va.getItem(i);
            if (row instanceof Voice && ((Voice) row).isNetworkConnectionRequired()) {
                va.getView(i, null, list).performClick();
                break;
            }
        }
        settle();
        shotWithDialog(c, "06-online-voice-confirm");
        c.pause().stop().destroy();
    }
}
