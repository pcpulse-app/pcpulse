package com.mdibrahim.mcheats;

import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Launches the real activity on the real Android framework: cold start, first taps, no exception. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ColdStartTest {

    @Test
    public void coldStartRendersAndSurvivesTheFirstTaps() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class);
        MainActivity a = controller.create().start().resume().visible().get();
        ShadowLooper.idleMainLooper();

        assertNotNull("the layout inflated", a.findViewById(R.id.headerBig));
        assertNotNull(a.findViewById(R.id.selectBox));
        TextView title = (TextView) a.findViewById(R.id.gameTitle);
        TextView version = (TextView) a.findViewById(R.id.versionText);
        assertNotNull(title.getText());
        assertTrue("version line: " + version.getText(), version.getText().toString().startsWith("Version 1.0.6"));

        // open the game list, then close it: the two first taps a new user makes
        a.findViewById(R.id.selectBox).performClick();
        ShadowLooper.idleMainLooper();
        a.findViewById(R.id.backBtn).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(a.findViewById(R.id.contentBox));
    }
}
