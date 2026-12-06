package com.mdibrahim.mcraft;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Renders the real screens to PNG files, so the screenshots are the app's own pixels. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w380dp-h780dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ShotsTest {

    private static void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static View rowOf(MainActivity a, String label) {
        List<TextView> all = new ArrayList<TextView>();
        collect(a.getWindow().getDecorView(), all);
        for (TextView t : all) {
            String s = t.getText() == null ? "" : t.getText().toString();
            if (!s.contains(label)) continue;
            View v = t;
            for (int i = 0; i < 6 && v != null; i++) {
                if (v.isClickable()) return v;
                if (!(v.getParent() instanceof View)) break;
                v = (View) v.getParent();
            }
            return t;
        }
        return null;
    }

    private static void shot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1560, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 760, 1560);
        Bitmap bmp = Bitmap.createBitmap(760, 1560, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        root.draw(c);
        File f = new File("preview/" + name + ".png");
        f.getParentFile().mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("wrote " + f.getPath() + " " + f.length() + " bytes");
    }

    @Test
    public void renderTheScreens() throws Exception {
        RuntimeEnvironment.setQualifiers("w380dp-h780dp-xhdpi");
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class);
        MainActivity a = controller.create().start().resume().visible().get();
        ShadowLooper.idleMainLooper();
        shot(a, "shot_home");

        a.stack.clear();
        a.stack.add(new String[]{"section", "crafting"});
        a.render();
        shot(a, "shot_crafting");

        a.stack.clear();
        a.stack.add(new String[]{"recipe", "Anvil"});
        a.render();
        shot(a, "shot_recipe");

        a.stack.clear();
        a.stack.add(new String[]{"mob", "Creeper"});
        a.render();
        shot(a, "shot_mob");

        a.stack.clear();
        a.stack.add(new String[]{"search", null});
        a.render();
        List<TextView> all = new ArrayList<TextView>();
        collect(a.getWindow().getDecorView(), all);
        EditText box = null;
        List<View> q = new ArrayList<View>();
        q.add(a.getWindow().getDecorView());
        while (!q.isEmpty()) {
            View v = q.remove(0);
            if (v instanceof EditText) { box = (EditText) v; break; }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) q.add(g.getChildAt(i));
            }
        }
        if (box != null) box.setText("creeper");
        shot(a, "shot_search");
    }
}
