package android.app;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import java.util.HashMap;
import java.util.Map;
public class Activity extends Context {
    public static final int RESULT_OK = -1;
    public static final int RESULT_CANCELED = 0;
    private final Map<Integer, View> byId = new HashMap<Integer, View>();
    protected void onCreate(Bundle b) {}
    protected void onResume() {}
    protected void onPause() {}
    protected void onDestroy() {}
    protected void onActivityResult(int req, int res, Intent data) {}
    public void onBackPressed() {}
    public void setContentView(int layoutId) {}
    public View findViewById(int id) { return byId.get(id); }
    public void registerView(int id, View v) { byId.put(id, v); }
    public void startActivity(Intent i) {}
    public void startActivityForResult(Intent i, int req) {}
    public void runOnUiThread(Runnable r) { r.run(); }
}
