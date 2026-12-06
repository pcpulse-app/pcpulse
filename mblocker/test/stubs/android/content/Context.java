package android.content;
import android.content.res.AssetManager;
import android.content.res.Resources;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
public class Context {
    public static final int MODE_PRIVATE = 0;
    public static final String NOTIFICATION_SERVICE = "notification";
    public static final String CONNECTIVITY_SERVICE = "connectivity";
    public static final List<Intent> started = new ArrayList<Intent>();
    private final Resources res = new Resources();
    private final AssetManager assets;
    private SharedPreferences prefs;
    public Context() {
        String base = System.getProperty("mblocker.assets", "assets");
        assets = new AssetManager(base);
    }
    public Resources getResources() { return res; }
    public Resources.Theme getTheme() { return res.getTheme(); }
    public AssetManager getAssets() { return assets; }
    public File getFilesDir() { return new File(System.getProperty("mblocker.files", "/tmp/mblocker-files")); }
    public File getCacheDir() { return new File(System.getProperty("java.io.tmpdir"), "mblocker-cache"); }
    public String getPackageName() { return "com.mdibrahim.mblocker"; }
    public Object getSystemService(String name) {
        if (CONNECTIVITY_SERVICE.equals(name)) return new android.net.ConnectivityManager();
        return new android.app.NotificationManager();
    }
    public SharedPreferences getSharedPreferences(String n, int m) {
        if (prefs == null) prefs = new SharedPreferences();
        return prefs;
    }
    public void startService(Intent i) { started.add(i); }
    public void stopService(Intent i) {}
    public void startActivity(Intent i) {}
    public void runOnUiThread(Runnable r) { r.run(); }
}
