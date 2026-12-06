package android.app;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
public class Service extends Context {
    public static final int START_STICKY = 1;
    public static final int START_NOT_STICKY = 2;
    public boolean foreground = false;
    public boolean stopped = false;
    public int onStartCommand(Intent intent, int flags, int startId) { return START_STICKY; }
    public void onCreate() {}
    public void onDestroy() {}
    public void startForeground(int id, Notification n) { foreground = true; }
    public void stopForeground(boolean remove) { foreground = false; }
    public void stopSelf() { stopped = true; }
}
