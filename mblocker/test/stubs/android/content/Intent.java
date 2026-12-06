package android.content;
public class Intent {
    public static final String ACTION_VIEW = "android.intent.action.VIEW";
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000;
    public static final int FLAG_ACTIVITY_CLEAR_TOP = 0x04000000;
    private String action;
    private Class<?> target;
    private int flags;
    public Intent() {}
    public Intent(Context c, Class<?> cls) { this.target = cls; }
    public Intent setAction(String a) { this.action = a; return this; }
    public String getAction() { return action; }
    public Intent setFlags(int f) { this.flags = f; return this; }
    public int getFlags() { return flags; }
    public Class<?> target() { return target; }
}
