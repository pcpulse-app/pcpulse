package android.app;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import java.util.HashMap;
import java.util.Map;
public class Activity extends Context {
    private final Map<Integer, View> byId = new HashMap<Integer, View>();
    protected void onCreate(Bundle b) {}
    public void onBackPressed() {}
    public void setContentView(int layoutId) {}
    public View findViewById(int id) { return byId.get(id); }
    public void registerView(int id, View v) { byId.put(id, v); }
    public void startActivity(Intent i) {}
}
