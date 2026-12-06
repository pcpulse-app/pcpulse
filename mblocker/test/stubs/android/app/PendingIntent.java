package android.app;
import android.content.Context;
import android.content.Intent;
public class PendingIntent {
    public static final int FLAG_IMMUTABLE = 0x04000000;
    public static PendingIntent getActivity(Context c, int req, Intent i, int flags) { return new PendingIntent(); }
    public static PendingIntent getService(Context c, int req, Intent i, int flags) { return new PendingIntent(); }
}
