import android.app.Application;
import android.speech.tts.Voice;

import com.md.mread.Prefs;
import com.md.mread.SpeechEngine;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The app must never speak through a voice that needs the internet unless the person chose it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class VoiceTest {

    private Application app;
    private Prefs prefs;
    private SpeechEngine engine;

    @Before
    @SuppressWarnings("unchecked")
    public void setUp() throws Exception {
        app = RuntimeEnvironment.getApplication();

        Field pf = Prefs.class.getDeclaredField("instance");
        pf.setAccessible(true);
        pf.set(null, null);
        app.getSharedPreferences("mread", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        prefs = Prefs.get(app);

        Field ef = SpeechEngine.class.getDeclaredField("instance");
        ef.setAccessible(true);
        ef.set(null, null);
        engine = SpeechEngine.get(app);

        Field readyF = SpeechEngine.class.getDeclaredField("ready");
        readyF.setAccessible(true);
        readyF.setBoolean(engine, true);

        Field offF = SpeechEngine.class.getDeclaredField("offlineVoices");
        offF.setAccessible(true);
        List<Voice> offline = (List<Voice>) offF.get(engine);
        offline.clear();
        offline.add(new Voice("ar-eg-x-egf-local", new Locale("ar", "EG"), 400, 200, false, new HashSet<String>()));

        Field onF = SpeechEngine.class.getDeclaredField("onlineVoices");
        onF.setAccessible(true);
        List<Voice> online = (List<Voice>) onF.get(engine);
        online.clear();
        online.add(new Voice("ar-sa-x-saf-network", new Locale("ar", "SA"), 300, 400, true, new HashSet<String>()));
    }

    @Test
    public void offlineVoiceIsTheDefault() {
        assertEquals("ar-eg-x-egf-local", engine.activeVoice().getName());
        assertFalse(engine.activeIsOnline());
    }

    @Test
    public void onlineVoiceIsIgnoredUntilConfirmed() {
        prefs.setVoiceName("ar-sa-x-saf-network");
        assertFalse("an online voice must not be used on its own", engine.activeIsOnline());
        assertEquals("ar-eg-x-egf-local", engine.activeVoice().getName());

        prefs.setNetworkConfirmed(true);
        assertTrue("after an explicit yes the online voice may be used", engine.activeIsOnline());
        assertEquals("ar-sa-x-saf-network", engine.activeVoice().getName());
    }

    @Test
    public void noOfflineVoiceMeansSilence() throws Exception {
        Field offF = SpeechEngine.class.getDeclaredField("offlineVoices");
        offF.setAccessible(true);
        ((List<Voice>) offF.get(engine)).clear();
        assertEquals(null, engine.activeVoice());
    }
}
