package android.app;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
public class AlertDialog {
    public static String lastTitle, lastMessage;
    public void show() {}
    public void dismiss() {}
    public static class Builder {
        public Builder(Context c) {}
        public Builder setTitle(CharSequence s) { lastTitle = String.valueOf(s); return this; }
        public Builder setMessage(CharSequence s) { lastMessage = String.valueOf(s); return this; }
        public Builder setView(View v) { return this; }
        public Builder setCancelable(boolean b) { return this; }
        public Builder setItems(CharSequence[] items, DialogInterface.OnClickListener l) { return this; }
        public Builder setPositiveButton(CharSequence s, DialogInterface.OnClickListener l) { return this; }
        public Builder setNegativeButton(CharSequence s, DialogInterface.OnClickListener l) { return this; }
        public AlertDialog create() { return new AlertDialog(); }
        public AlertDialog show() { return new AlertDialog(); }
    }
}
