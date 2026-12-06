package android.content;
import android.net.Uri;
public class Intent {
    public static final int FLAG_GRANT_READ_URI_PERMISSION = 1;
    public static final int FLAG_ACTIVITY_NEW_TASK = 2;
    public static final String ACTION_VIEW = "android.intent.action.VIEW";
    private String action; private Uri data; private String type; private int flags;
    public Intent() {}
    public Intent(String action) { this.action = action; }
    public Intent setDataAndType(Uri u, String t) { data = u; type = t; return this; }
    public Intent addFlags(int f) { flags |= f; return this; }
    public String getAction() { return action; }
    public Uri getData() { return data; }
}
