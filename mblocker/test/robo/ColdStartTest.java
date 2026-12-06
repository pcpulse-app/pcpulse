package com.mdibrahim.mblocker;

import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Launches the real activity on the real Android framework and drives a cold start. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ColdStartTest {

    @Test
    public void coldStartRendersAndSurvivesTheFirstTap() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class);
        MainActivity a = controller.create().start().resume().visible().get();
        ShadowLooper.idleMainLooper();

        assertNotNull("the layout inflated", a.findViewById(R.id.pulse));
        assertNotNull(a.findViewById(R.id.power));
        TextView status = (TextView) a.findViewById(R.id.status);
        TextView counter = (TextView) a.findViewById(R.id.counterBig);
        TextView listInfo = (TextView) a.findViewById(R.id.listInfo);
        assertEquals("Off", status.getText().toString());
        assertEquals("0", counter.getText().toString());
        assertTrue("list size is shown: " + listInfo.getText(), listInfo.getText().toString().contains("domains"));

        // first run, no VPN permission yet: tapping must not throw
        a.findViewById(R.id.power).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull(a.findViewById(R.id.status));

        // and again, in case the first tap asked for permission
        a.findViewById(R.id.power).performClick();
        ShadowLooper.idleMainLooper();

        controller.pause().stop().destroy();
    }
}
