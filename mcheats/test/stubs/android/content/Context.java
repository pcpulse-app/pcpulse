package android.content;
import android.content.res.AssetManager;
import android.content.res.Resources;
import java.io.File;
public class Context {
    public static final String ACTION_VIEW = "android.intent.action.VIEW";
    private final Resources res = new Resources();
    private final AssetManager assets;
    public Context() {
        String base = System.getProperty("mcheats.assets", "assets");
        assets = new AssetManager(base);
    }
    public Resources getResources() { return res; }
    public Resources.Theme getTheme() { return res.getTheme(); }
    public AssetManager getAssets() { return assets; }
    public File getCacheDir() { return new File(System.getProperty("java.io.tmpdir"), "mcheats-cache"); }
    public void startActivity(Intent i) {}
}
