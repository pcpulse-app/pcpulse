package com.mdibrahim.mnotes;

import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h914dp-xxhdpi")
public class Debug {
    @Test public void look() {
        Context c = RuntimeEnvironment.getApplication();
        System.out.println("pkg=" + c.getPackageName());
        System.out.println("logo id=" + c.getResources().getIdentifier("logo", "drawable", c.getPackageName()));
        System.out.println("theme=" + c.getResources().getIdentifier("AppTheme", "style", c.getPackageName()));
        System.out.println("icon=" + c.getResources().getIdentifier("ic_launcher", "mipmap", c.getPackageName()));
        System.out.println("res dirs=" + c.getResources().getResourceName(android.R.drawable.ic_delete));
        try { System.out.println("manifest label=" + c.getApplicationInfo().loadLabel(c.getPackageManager())); } catch (Throwable t) { System.out.println("label err " + t); }
    }
}
