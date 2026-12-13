package com.md.mread;

import android.graphics.drawable.Drawable;

public class AppInfo {
    public final String label;
    public final String pkg;
    public Drawable icon;

    public AppInfo(String label, String pkg) {
        this.label = label;
        this.pkg = pkg;
    }
}
