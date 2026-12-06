package android.app;
import android.content.Context;
import android.view.View;
public class AlertDialog {
    public void show() {}
    public void dismiss() {}
    public static class Builder {
        CharSequence[] items; OnClickListener listener;
        public Builder(Context c) {}
        public Builder setTitle(CharSequence s) { return this; }
        public Builder setMessage(CharSequence s) { return this; }
        public Builder setView(View v) { return this; }
        public Builder setItems(CharSequence[] items, final OnClickListener l) { this.items = items; this.listener = l; return this; }
        public Builder setCancelable(boolean b) { return this; }
        public Builder setPositiveButton(CharSequence s, OnClickListener l) { return this; }
        public Builder setNegativeButton(CharSequence s, OnClickListener l) { return this; }
        public AlertDialog create() { return new AlertDialog(); }
        public AlertDialog show() { return new AlertDialog(); }
        public interface OnClickListener { void onClick(AlertDialog d, int which); }
    }
}
