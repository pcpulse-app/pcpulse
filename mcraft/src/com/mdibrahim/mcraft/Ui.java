package com.mdibrahim.mcraft;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colours, spacing and the small set of shapes the screens are built from. */
public final class Ui {

    public static final int BG = 0xFF000000;
    public static final int PANEL = 0xFF101610;
    public static final int PANEL2 = 0xFF17211A;
    public static final int STROKE = 0xFF2A3B2C;
    public static final int GRASS = 0xFF5EA83C;
    public static final int GRASS_DIM = 0xFF3C6B27;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int DIM = 0xFF9DB3A0;

    private Ui() {}

    public static int dp(Context c, float v) {
        float d = c.getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 2f;
        return (int) (v * d + 0.5f);
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    /** A rounded dark panel with a green hairline. */
    public static class Card extends LinearLayout {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int fill = PANEL;
        private int stroke = STROKE;
        private float radius = 14f;

        public Card(Context c) { super(c); init(); }
        public Card(Context c, AttributeSet a) { super(c, a); init(); }
        public Card(Context c, AttributeSet a, int d) { super(c, a, d); init(); }

        private void init() {
            setWillNotDraw(false);
            setOrientation(LinearLayout.VERTICAL);
        }

        public Card fill(int color) { fill = color; return this; }
        public Card radius(float r) { radius = r; return this; }
        public Card stroke(int color) { stroke = color; return this; }

        @Override
        protected void onDraw(Canvas canvas) {
            float r = radius * getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.FILL);
            p.setColor(fill);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density));
            p.setColor(stroke);
            canvas.drawRoundRect(0.5f, 0.5f, getWidth() - 0.5f, getHeight() - 0.5f, r, r, p);
        }
    }

    /** A small block-style badge: rounded square in a section colour with one or two letters. */
    public static class Tile extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String label = "";
        private int color = GRASS;
        private int letters = 0;

        public Tile(Context c) { super(c); }
        public Tile(Context c, AttributeSet a) { super(c, a); }
        public Tile(Context c, AttributeSet a, int d) { super(c, a, d); }

        public Tile set(String label, int color) {
            this.label = label == null ? "" : label;
            this.color = color;
            this.letters = 2;
            return this;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float d = getResources().getDisplayMetrics().density;
            float r = 6f * d;
            int w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            canvas.drawRoundRect(0, 0, w, h, r, r, p);
            // a lighter top band, like a block's grass edge
            p.setColor(0x33000000);
            canvas.drawRoundRect(0, h * 0.62f, w, h, r, r, p);
            String s = label;
            if (s.length() > letters) s = s.substring(0, letters);
            p.setColor(0xFF0B120B);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(h * 0.44f);
            p.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(s.toUpperCase(), w / 2f, h * 0.62f, p);
        }
    }

    /** Adds a panel row with a title, a subtitle and a tap target. */
    public static Card listRow(Context c, String title, String sub, int accent, final Runnable tap) {
        TextView subView = null;
        if (sub != null && sub.length() > 0) {
            subView = text(c, sub, 12.5f, DIM, false);
        }
        return listRow(c, title, subView, accent, tap);
    }

    /** The same row, with a subtitle view the caller owns, so it can animate its text. */
    public static Card listRow(Context c, String title, TextView subView, int accent, final Runnable tap) {
        Card card = new Card(c);
        card.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 8);
        card.setLayoutParams(lp);

        LinearLayout line = row(c);
        Tile t = new Tile(c);
        int size = dp(c, 34);
        t.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        t.set(initials(title), accent);
        line.addView(t);

        LinearLayout col = column(c);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = dp(c, 12);
        col.setLayoutParams(clp);
        col.addView(text(c, title, 16f, TEXT, true));
        if (subView != null) {
            subView.setPadding(0, dp(c, 3), 0, 0);
            col.addView(subView);
        }
        line.addView(col);
        TextView arrow = text(c, ">", 18f, GRASS, true);
        line.addView(arrow);
        card.addView(line);

        if (tap != null) {
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    press(v);
                    tap.run();
                }
            });
        }
        return card;
    }

    /** The press animation: a quick, cheap scale and fade that leaves the view as it was. */
    public static void press(View v) {
        v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(70).withEndAction(new Runnable() {
            public void run() {
                v.animate().scaleX(1f).scaleY(1f).setDuration(90);
            }
        });
    }

    /** Rows come in one after another, quickly, and only the first few are staggered. */
    public static void stagger(ViewGroup parent) {
        int n = Math.min(parent.getChildCount(), 12);
        Context c = parent.getContext();
        for (int i = 0; i < parent.getChildCount(); i++) {
            View v = parent.getChildAt(i);
            if (i >= n) {
                v.setAlpha(1f);
                v.setTranslationY(0f);
                continue;
            }
            v.setAlpha(0f);
            v.setTranslationY(dp(c, 14));
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 28L).setDuration(190);
        }
    }

    /** A number that climbs to its value when the screen appears. Stops on its own. */
    public static void countUp(final android.widget.TextView view, final String prefix, final int target,
                               final String suffix) {
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final long start = System.currentTimeMillis();
        final long span = 420;
        final Runnable step = new Runnable() {
            public void run() {
                long t = System.currentTimeMillis() - start;
                if (t >= span) {
                    view.setText(prefix + target + suffix);
                    return;
                }
                float f = t / (float) span;
                int value = (int) (target * (1f - (1f - f) * (1f - f)));
                view.setText(prefix + value + suffix);
                h.postDelayed(this, 24);
            }
        };
        h.postDelayed(step, 24);
    }

    public static void fadeIn(View v) {
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 10));
        v.animate().alpha(1f).translationY(0f).setDuration(180);
    }

    /** Two letters that stand for an entry, for the badge. */
    public static String initials(String name) {
        if (name == null || name.length() == 0) return "?";
        String[] words = name.trim().split("\\s+");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < words.length && b.length() < 2; i++) {
            if (words[i].length() == 0) continue;
            char c = words[i].charAt(0);
            if (!Character.isLetter(c)) continue;      // skip "&" and the like
            b.append(c);
        }
        if (b.length() == 0) return "?";
        if (b.length() == 1) {
            String w = words[0];
            return w.length() >= 2 ? w.substring(0, 2) : w.substring(0, 1);
        }
        return b.toString();
    }

    public static int colorFor(String section) {
        if ("Mobs".equals(section)) return 0xFF8B3A2E;
        if ("Animals".equals(section)) return 0xFF3F6E9C;
        if ("Enchantments".equals(section)) return 0xFF7B5AA6;
        if ("Potions".equals(section)) return 0xFF2E7D6B;
        return GRASS;
    }
}
