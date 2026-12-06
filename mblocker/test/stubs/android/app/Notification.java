package android.app;
import android.content.Intent;
public class Notification {
    public static final int PRIORITY_LOW = -1;
    public String title, text;
    public int actions = 0;
    public boolean ongoing;
    public static class Builder {
        private final Notification n = new Notification();
        public Builder(android.content.Context c, String channel) {}
        public Builder setContentTitle(CharSequence s) { n.title = String.valueOf(s); return this; }
        public Builder setContentText(CharSequence s) { n.text = String.valueOf(s); return this; }
        public Builder setSmallIcon(int id) { return this; }
        public Builder setOngoing(boolean b) { n.ongoing = b; return this; }
        public Builder setOnlyAlertOnce(boolean b) { return this; }
        public Builder setContentIntent(PendingIntent p) { return this; }
        public Builder setPriority(int p) { return this; }
        public Builder addAction(Action a) { n.actions++; return this; }
        public Notification build() { return n; }
    }
    public static class Action {
        public static class Builder {
            public Builder(int icon, CharSequence title, PendingIntent p) {}
            public Action build() { return new Action(); }
        }
    }
}
