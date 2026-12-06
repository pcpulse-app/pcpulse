package android.content;
import java.util.HashMap;
import java.util.Map;
public class SharedPreferences {
    private final Map<String, String> values = new HashMap<String, String>();
    public boolean contains(String k) { return values.containsKey(k); }
    public String getString(String k, String def) { return values.containsKey(k) ? values.get(k) : def; }
    public boolean getBoolean(String k, boolean def) { return def; }
    public long getLong(String k, long def) { return def; }
    public Editor edit() { return new Editor(this); }
    public static class Editor {
        private final SharedPreferences p;
        Editor(SharedPreferences p) { this.p = p; }
        public Editor putString(String k, String v) { p.values.put(k, v); return this; }
        public Editor putBoolean(String k, boolean v) { return this; }
        public Editor putLong(String k, long v) { return this; }
        public void apply() {}
        public boolean commit() { return true; }
    }
}
