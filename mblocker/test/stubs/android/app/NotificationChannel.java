package android.app;
public class NotificationChannel {
    public String id, name;
    public int importance;
    public NotificationChannel(String id, CharSequence name, int importance) {
        this.id = id; this.name = String.valueOf(name); this.importance = importance;
    }
    public void setDescription(String d) {}
    public void setShowBadge(boolean b) {}
}
