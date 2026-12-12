package com.mdibrahim.mnotes;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/** The number pad every password in M Notes uses instead of the phone keyboard.
 *  Round keys 1-9, then ABC (only for a password that holds letters), 0 and backspace.
 *  When a screen has two fields (password and repeat) the field tapped last takes the digits. */
public class Pad extends LinearLayout {

    private static final int KEY = 58, GAP = 9;

    private final Activity a;
    private final ArrayList<EditText> fields = new ArrayList<EditText>();
    private int sel = 0;

    public Pad(Activity a) {
        super(a);
        this.a = a;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
    }

    /** Builds the pad and takes over the given fields: no phone keyboard, digits come from here. */
    public static Pad forPassword(Activity a, EditText... fs) {
        Pad p = new Pad(a);
        for (EditText f : fs) {
            final EditText field = f;
            f.setFocusable(false);
            f.setFocusableInTouchMode(false);
            f.setCursorVisible(false);
            f.setLongClickable(false);
            f.setShowSoftInputOnFocus(false);
            f.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    p.select(p.fields.indexOf(field));
                }
            });
            p.fields.add(f);
        }
        p.build();
        p.select(0);
        return p;
    }

    private void build() {
        addView(UI.spacer(a, 12));
        row(new String[]{"1", "2", "3"}, new String[]{null, null, null});
        row(new String[]{"4", "5", "6"}, new String[]{null, null, null});
        row(new String[]{"7", "8", "9"}, new String[]{null, null, null});
        row(new String[]{"ABC", "0", ""}, new String[]{null, null, "back"});
    }

    private void row(String[] labels, String[] kinds) {
        LinearLayout r = UI.row(a);
        r.setGravity(Gravity.CENTER);
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                View gap = new View(a);
                gap.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, GAP), 1));
                r.addView(gap);
            }
            View k = key(labels[i], kinds[i]);
            k.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, KEY), UI.ip(a, KEY)));
            r.addView(k);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = UI.ip(a, GAP);
        addView(r, lp);
    }

    private View key(final String label, String kind) {
        int size = UI.ip(a, KEY);
        if ("back".equals(kind)) {
            FrameHolder f = new FrameHolder(a, size);
            // centred in the circle with the same optical size as a digit, not pinned to the top left
            int glyph = UI.ip(a, 22);
            f.addView(new Icon(a, Icon.BACKSPACE, Palette.ink(), 22),
                    new android.widget.FrameLayout.LayoutParams(glyph, glyph, Gravity.CENTER));
            f.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { back(); }
            });
            f.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) { clear(); return true; }
            });
            return f;
        }
        TextView t = UI.text(a, label, "ABC".equals(label) ? 13 : 23,
                "ABC".equals(label) ? Palette.sub() : Palette.ink(), UI.REG);
        t.setGravity(Gravity.CENTER);
        t.setBackground(UI.ripple(Palette.surf2(), size / 2f, Palette.alpha(Palette.ink(), 0.12f)));
        t.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        if ("ABC".equals(label)) {
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { letters(); }
            });
        } else {
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { type(label); }
            });
        }
        return t;
    }

    /** A square holder so the backspace glyph sits in the same round key as the digits. */
    static class FrameHolder extends android.widget.FrameLayout {
        FrameHolder(Context c, int size) {
            super(c);
            setLayoutParams(new LinearLayout.LayoutParams(size, size));
            setBackground(UI.ripple(Palette.surf2(), size / 2f, Palette.alpha(Palette.ink(), 0.12f)));
            setClipChildren(true);
        }
    }

    private void select(int i) {
        if (i < 0 || i >= fields.size()) return;
        sel = i;
        for (int k = 0; k < fields.size(); k++) {
            EditText f = fields.get(k);
            if (k == sel) {
                f.setBackground(UI.roundStroke(Palette.field(), UI.ip(a, 14), Palette.gold(), UI.dp(a, 1.5f)));
            } else {
                f.setBackground(UI.roundStroke(Palette.field(), UI.ip(a, 14), Palette.line(), UI.dp(a, 1)));
            }
        }
    }

    private void type(String s) {
        EditText f = fields.get(sel);
        String t = f.getText().toString();
        if (t.length() >= 40) return;
        f.setText(t + s);
        f.setSelection(f.getText().length());
    }

    private void back() {
        EditText f = fields.get(sel);
        String t = f.getText().toString();
        if (t.length() == 0) return;
        f.setText(t.substring(0, t.length() - 1));
        f.setSelection(f.getText().length());
    }

    private void clear() {
        EditText f = fields.get(sel);
        f.setText("");
    }

    /** For a password that holds letters: bring the phone keyboard back for the selected field. */
    private void letters() {
        EditText f = fields.get(sel);
        f.setFocusable(true);
        f.setFocusableInTouchMode(true);
        f.setCursorVisible(true);
        f.setShowSoftInputOnFocus(true);
        f.requestFocus();
        InputMethodManager im = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.showSoftInput(f, InputMethodManager.SHOW_IMPLICIT);
    }
}
