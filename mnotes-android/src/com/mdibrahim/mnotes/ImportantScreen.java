package com.mdibrahim.mnotes;

import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** Important data: encrypted, password first, fingerprint optional, entries he designs himself. */
public class ImportantScreen {
    private final MainActivity a;

    public ImportantScreen(MainActivity a) { this.a = a; }

    public View build() {
        LinearLayout root = UI.col(a);
        root.setBackgroundColor(Palette.bg());
        if (!a.lock.hasPassword()) {
            root.addView(a.header("Important data", -1, null));
            root.addView(setupView());
        } else if (!a.lock.isUnlocked()) {
            root.addView(a.header("Important data", -1, null));
            root.addView(lockView());
        } else {
            root.addView(a.header("Important data", Icon.LOCK, new View.OnClickListener() {
                public void onClick(View v) { relock(); }
            }));
            root.addView(listView());
        }
        return root;
    }

    void relock() {
        if (a.lock.plain() != null) a.lock.save(a.lock.plain());
        a.lock.lock();
        a.replaceTop(build());
    }

    // ---------------- first run ----------------

    View setupView() {
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        UI.pad(body, 20, 26, 20, 30);
        scroll.addView(body);

        body.addView(badge(Icon.SHIELD, Palette.gold()));
        body.addView(UI.spacer(a, 18));
        TextView t = UI.text(a, "Create your password", 22, Palette.ink(), UI.MED);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        body.addView(t);
        body.addView(UI.spacer(a, 8));
        TextView s = UI.text(a, "This section is encrypted with your password. It is not stored anywhere, "
                + "so nobody can open these entries without it, and a forgotten password cannot be recovered.",
                13.5f, Palette.sub(), UI.REG);
        s.setGravity(Gravity.CENTER_HORIZONTAL);
        body.addView(s);

        body.addView(UI.spacer(a, 26));
        final android.widget.EditText pw = UI.input(a, "Password", false, true);
        body.addView(pw);
        body.addView(UI.spacer(a, 10));
        final android.widget.EditText pw2 = UI.input(a, "Repeat password", false, true);
        body.addView(pw2);
        body.addView(UI.spacer(a, 10));
        final android.widget.EditText hint = UI.input(a, "Hint (optional, shown on the lock screen)", false, false);
        body.addView(Pad.forPassword(a, pw, pw2));
        body.addView(UI.spacer(a, 14));
        body.addView(hint);
        body.addView(UI.spacer(a, 22));

        LinearLayout save = UI.buttonRow(a, "Save password", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.SHIELD);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String p1 = pw.getText().toString();
                String p2 = pw2.getText().toString();
                if (p1.length() < 4) { UI.shake(pw); UI.toast(a, "Use at least 4 characters"); return; }
                if (!p1.equals(p2)) { UI.shake(pw2); UI.toast(a, "The two passwords do not match"); return; }
                if (a.lock.create(p1, hint.getText().toString().trim())) {
                    a.buzz(18);
                    UI.toast(a, "Password set");
                    a.replaceTop(build());
                } else {
                    UI.toast(a, "Could not save the password");
                }
            }
        });
        body.addView(save);

        body.addView(UI.spacer(a, 16));
        TextView note = UI.text(a, "Fingerprint unlock can be turned on once you are inside.",
                12, Palette.alpha(Palette.sub(), 0.9f), UI.REG);
        note.setGravity(Gravity.CENTER_HORIZONTAL);
        body.addView(note);
        return scroll;
    }

    // ---------------- locked ----------------

    View lockView() {
        final ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout body = UI.col(a);
        UI.pad(body, 20, 26, 20, 30);
        scroll.addView(body);

        body.addView(badge(Icon.LOCK, Palette.accent()));
        body.addView(UI.spacer(a, 18));
        TextView t = UI.text(a, "Locked", 22, Palette.ink(), UI.MED);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        body.addView(t);
        body.addView(UI.spacer(a, 8));
        TextView s = UI.text(a, "Enter your password to open your important data.", 13.5f, Palette.sub(), UI.REG);
        s.setGravity(Gravity.CENTER_HORIZONTAL);
        body.addView(s);
        body.addView(UI.spacer(a, 24));

        final android.widget.EditText pw = UI.input(a, "Password", false, true);
        body.addView(pw);
        if (!a.lock.hint().isEmpty()) {
            body.addView(UI.spacer(a, 8));
            TextView h = UI.text(a, "Hint: " + a.lock.hint(), 12, Palette.gold(), UI.REG);
            h.setGravity(Gravity.CENTER_HORIZONTAL);
            body.addView(h);
        }
        body.addView(Pad.forPassword(a, pw));
        body.addView(UI.spacer(a, 20));

        LinearLayout unlock = UI.buttonRow(a, "Unlock", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.KEY);
        unlock.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String p = pw.getText().toString();
                if (a.lock.unlock(p)) {
                    a.buzz(16);
                    a.replaceTop(build());
                } else {
                    UI.shake(pw);
                    a.buzz(40);
                    UI.toast(a, "Wrong password");
                }
            }
        });
        body.addView(unlock);

        if (Fp.hardware(a) && Fp.enabled(a)) {
            body.addView(UI.spacer(a, 12));
            final LinearLayout fpBtn = UI.buttonRow(a, "Use fingerprint", Palette.surf2(), Palette.ink(), Icon.SHIELD);
            final TextView label = (TextView) fpBtn.getChildAt(fpBtn.getChildCount() - 1);
            fpBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    label.setText("Touch the sensor…");
                    Fp.unlock(a, new Fp.Callback() {
                        public void ok(byte[] key, byte[] unused) {
                            label.setText("Use fingerprint");
                            if (a.lock.unlockWithKey(key)) {
                                a.buzz(16);
                                a.replaceTop(build());
                            } else {
                                UI.toast(a, "Fingerprint could not unlock. Use your password.");
                            }
                        }
                        public void fail(String m) {
                            label.setText("Use fingerprint");
                            UI.toast(a, m);
                        }
                    });
                }
            });
            body.addView(fpBtn);
        }

        body.addView(UI.spacer(a, 24));
        TextView forgot = UI.text(a, "Forgot password?", 13, Palette.danger(), UI.MED);
        forgot.setGravity(Gravity.CENTER_HORIZONTAL);
        forgot.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                a.confirm("Forgot password", "Without the password these entries cannot be opened. "
                        + "The only way out is to erase this section and start again.", "Erase and start over",
                        new Runnable() {
                            public void run() {
                                a.lock.wipe();
                                Fp.disable(a);
                                a.replaceTop(build());
                            }
                        });
            }
        });
        UI.press(forgot);
        body.addView(forgot);
        return scroll;
    }

    // ---------------- unlocked ----------------

    ArrayList<Store.Item> items() {
        ArrayList<Store.Item> out = new ArrayList<Store.Item>();
        try {
            JSONObject p = a.lock.plain();
            if (p == null) return out;
            out.addAll(Store.itemsFrom(p.optJSONArray("items")));
        } catch (Exception ignored) {}
        return out;
    }

    void persist(ArrayList<Store.Item> list) {
        JSONObject o = new JSONObject();
        try {
            o.put("items", Store.itemsJson(list));
        } catch (Exception ignored) {}
        a.lock.save(o);
    }

    View listView() {
        final ArrayList<Store.Item> list = items();
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        UI.pad(body, 16, 16, 16, 30);
        scroll.addView(body);

        if (Fp.hardware(a) && !Fp.enabled(a)) {
            LinearLayout offer = UI.row(a);
            offer.setBackground(UI.round(Palette.alpha(Palette.gold(), 0.12f), UI.ip(a, 16)));
            UI.pad(offer, 14, 12, 14, 12);
            offer.addView(new Icon(a, Icon.SHIELD, Palette.gold(), 20));
            TextView ot = UI.text(a, "Turn on fingerprint unlock", 13.5f, Palette.ink(), UI.MED);
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, -2, 1f);
            olp.leftMargin = UI.ip(a, 10);
            ot.setLayoutParams(olp);
            offer.addView(ot);
            offer.addView(new Icon(a, Icon.CHEV, Palette.gold(), 16));
            offer.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { enableFingerprint(); }
            });
            UI.press(offer);
            body.addView(offer);
            body.addView(UI.spacer(a, 14));
        }

        if (list.isEmpty()) {
            body.addView(emptyState());
        } else {
            int i = 0;
            for (final Store.Item it : list) {
                View row = itemRow(it);
                body.addView(row);
                body.addView(UI.spacer(a, 10));
                UI.fadeUp(row, Math.min(i, 8) * 45, 12);
                i++;
            }
        }

        if (!list.isEmpty()) {
            body.addView(UI.spacer(a, 18));
            LinearLayout add = UI.buttonRow(a, "New entry", Palette.accent(),
                    Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.PLUS);
            add.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { editor(null); }
            });
            body.addView(add);
        }
        return scroll;
    }

    View emptyState() {
        LinearLayout c = UI.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(c, 10, 40, 10, 20);
        c.addView(badge(Icon.LOCK_OPEN, Palette.accent()));
        c.addView(UI.spacer(a, 16));
        TextView head = UI.text(a, "Nothing saved yet", 17, Palette.ink(), UI.MED);
        head.setGravity(Gravity.CENTER);
        c.addView(head);
        c.addView(UI.spacer(a, 6));
        TextView s = UI.text(a, "Write whatever you want to keep. Add as many fields as you need.", 13, Palette.sub(), UI.REG);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        c.addView(UI.spacer(a, 18));
        LinearLayout start = UI.buttonRow(a, "New entry", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.PLUS);
        start.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { editor(null); }
        });
        c.addView(start);
        return c;
    }

    View itemRow(final Store.Item it) {
        LinearLayout card = UI.col(a);
        card.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 18), Palette.alpha(Palette.gold(), 0.10f)));
        UI.pad(card, 16, 15, 16, 15);
        card.setElevation(UI.dp(a, 1));
        LinearLayout top = UI.row(a);
        top.addView(new Icon(a, Icon.KEY, Palette.gold(), 18));
        TextView title = UI.text(a, it.title.isEmpty() ? "Untitled" : it.title, 15.5f, Palette.ink(), UI.MED);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = UI.ip(a, 10);
        title.setLayoutParams(tlp);
        title.setTextDirection(android.view.View.TEXT_DIRECTION_FIRST_STRONG);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(title);
        card.addView(top);

        String preview = "";
        for (Store.Field f : it.fields) {
            if (f.value.trim().isEmpty()) continue;
            preview = (f.label.isEmpty() ? "" : f.label + ": ") + f.value.trim();
            break;
        }
        if (preview.isEmpty()) preview = it.notes.trim();
        if (!preview.isEmpty()) {
            card.addView(UI.spacer(a, 7));
            TextView pv = UI.text(a, preview, 12.5f, Palette.sub(), UI.REG);
            pv.setSingleLine(true);
            pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(pv);
        }
        if (!it.fields.isEmpty()) {
            card.addView(UI.spacer(a, 8));
            TextView count = UI.text(a, it.fields.size() + (it.fields.size() == 1 ? " field" : " fields"),
                    11, Palette.gold(), UI.MED);
            count.setBackground(UI.round(Palette.alpha(Palette.gold(), 0.12f), UI.ip(a, 8)));
            count.setPadding(UI.ip(a, 8), UI.ip(a, 3), UI.ip(a, 8), UI.ip(a, 3));
            LinearLayout wrap = UI.row(a);
            wrap.addView(count);
            card.addView(wrap);
        }

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { editor(it); }
        });
        card.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                a.confirmDelete("Delete entry", it.title.isEmpty() ? "Untitled" : it.title,
                        it.fields.isEmpty() ? "" : it.fields.size() + (it.fields.size() == 1 ? " field" : " fields"),
                        new Runnable() {
                            public void run() {
                                ArrayList<Store.Item> list = items();
                                for (int i = 0; i < list.size(); i++)
                                    if (list.get(i).id.equals(it.id)) { list.remove(i); break; }
                                persist(list);
                                a.replaceTop(build());
                            }
                        });
                return true;
            }
        });
        return card;
    }

    void enableFingerprint() {
        Fp.enable(a, a.lock.keyBytes(), new Fp.Callback() {
            public void ok(byte[] a1, byte[] b1) {
                UI.toast(a, "Fingerprint unlock is on");
                a.buzz(18);
                a.replaceTop(build());
            }
            public void fail(String m) { UI.toast(a, m); }
        });
    }

    // ---------------- editor ----------------

    void editor(final Store.Item existing) {
        final LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 26);

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout inner = UI.col(a);
        scroll.addView(inner);
        body.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        inner.addView(UI.text(a, existing == null ? "New entry" : "Edit entry", 18, Palette.ink(), UI.MED));
        inner.addView(UI.spacer(a, 14));
        final android.widget.EditText title = UI.input(a, "Title", false, false);
        if (existing != null) title.setText(existing.title);
        inner.addView(title);

        inner.addView(UI.spacer(a, 18));
        inner.addView(UI.text(a, "Fields", 13, Palette.sub(), UI.MED));
        inner.addView(UI.spacer(a, 8));
        final LinearLayout fieldsBox = UI.col(a);
        inner.addView(fieldsBox);
        final ArrayList<android.widget.EditText[]> fieldInputs = new ArrayList<android.widget.EditText[]>();

        final Runnable addField = new Runnable() {
            public void run() { addFieldRow(fieldsBox, fieldInputs, "", ""); }
        };
        if (existing != null && !existing.fields.isEmpty()) {
            for (Store.Field f : existing.fields) addFieldRow(fieldsBox, fieldInputs, f.label, f.value);
        } else {
            addFieldRow(fieldsBox, fieldInputs, "", "");
        }

        LinearLayout addBtn = UI.row(a);
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setBackground(UI.ripple(Palette.surf2(), UI.ip(a, 14), Palette.alpha(Palette.gold(), 0.12f)));
        UI.pad(addBtn, 14, 12, 14, 12);
        addBtn.addView(new Icon(a, Icon.PLUS, Palette.gold(), 16));
        TextView al = UI.text(a, "Add field", 13.5f, Palette.gold(), UI.MED);
        LinearLayout.LayoutParams alpl = new LinearLayout.LayoutParams(-2, -2);
        alpl.leftMargin = UI.ip(a, 8);
        al.setLayoutParams(alpl);
        addBtn.addView(al);
        addBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { addField.run(); }
        });
        UI.press(addBtn);
        inner.addView(UI.spacer(a, 8));
        inner.addView(addBtn);

        inner.addView(UI.spacer(a, 18));
        inner.addView(UI.text(a, "Notes", 13, Palette.sub(), UI.MED));
        inner.addView(UI.spacer(a, 8));
        final android.widget.EditText notes = UI.input(a, "Anything else", true, false);
        if (existing != null) notes.setText(existing.notes);
        inner.addView(notes);

        LinearLayout btns = UI.row(a);
        btns.setGravity(Gravity.END);
        btns.setPadding(0, UI.ip(a, 14), 0, 0);
        TextView cancel = UI.flatButton(a, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.closeOverlay(); }
        });
        TextView save = UI.flatButton(a, "Save", Palette.accent());
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Store.Item it = existing == null ? Store.Item.make() : existing;
                it.title = title.getText().toString().trim();
                it.notes = notes.getText().toString().trim();
                it.fields.clear();
                for (android.widget.EditText[] pair : fieldInputs) {
                    String l = pair[0].getText().toString().trim();
                    String val = pair[1].getText().toString().trim();
                    if (l.isEmpty() && val.isEmpty()) continue;
                    it.fields.add(new Store.Field(l, val));
                }
                it.updated = System.currentTimeMillis();
                ArrayList<Store.Item> list = items();
                if (existing == null) list.add(0, it);
                persist(list);
                a.closeOverlayNow();
                a.replaceTop(build());
            }
        });
        btns.addView(cancel);
        btns.addView(save);
        body.addView(btns);

        a.showSheet(body);
        title.requestFocus();
    }

    void addFieldRow(final LinearLayout box, final ArrayList<android.widget.EditText[]> inputs, String label, String value) {
        final LinearLayout row = UI.row(a);
        row.setBackground(UI.round(Palette.field(), UI.ip(a, 14)));
        UI.pad(row, 10, 8, 8, 8);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.bottomMargin = UI.ip(a, 8);
        row.setLayoutParams(rlp);

        LinearLayout col = UI.col(a);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        final android.widget.EditText lab = UI.input(a, "Field name", false, false);
        lab.setText(label);
        lab.setTextSize(12.5f);
        lab.setBackground(null);
        lab.setPadding(0, 0, 0, 0);
        final android.widget.EditText val = UI.input(a, "Value", false, false);
        val.setText(value);
        val.setTextSize(14.5f);
        val.setBackground(null);
        val.setPadding(0, UI.ip(a, 4), 0, 0);
        col.addView(lab);
        col.addView(val);
        row.addView(col);

        LinearLayout x = UI.row(a);
        x.setGravity(Gravity.CENTER);
        x.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, 34), UI.ip(a, 34)));
        x.addView(new Icon(a, Icon.CLOSE, Palette.sub(), 15));
        x.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                box.removeView(row);
                for (int i = inputs.size() - 1; i >= 0; i--)
                    if (inputs.get(i)[0] == lab) inputs.remove(i);
            }
        });
        UI.press(x);
        row.addView(x);
        box.addView(row);
        inputs.add(new android.widget.EditText[]{lab, val});
    }

    View badge(int icon, int tint) {
        FrameLayout badge = new FrameLayout(a);
        badge.setBackground(UI.round(Palette.alpha(tint, 0.13f), UI.ip(a, 26)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UI.ip(a, 76), UI.ip(a, 76));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        badge.setLayoutParams(lp);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UI.ip(a, 36), UI.ip(a, 36));
        ilp.gravity = Gravity.CENTER;
        badge.addView(new Icon(a, icon, tint, 36), ilp);
        return badge;
    }
}
