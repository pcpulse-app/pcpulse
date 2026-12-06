package android.app;
public class NotificationManager {
    public static final int IMPORTANCE_LOW = 2;
    public NotificationChannel channel;
    public Notification last;
    public void createNotificationChannel(NotificationChannel c) { channel = c; }
    public void notify(int id, Notification n) { last = n; }
    public void cancel(int id) {}
}
