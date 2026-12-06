package org.json;
import java.util.LinkedHashMap;
import java.util.Map;
public class JSONObject {
    final Map<String, Object> map = new LinkedHashMap<String, Object>();
    public JSONObject() {}
    public JSONObject(String s) throws JSONException {
        Object o = Json.parse(s);
        if (!(o instanceof JSONObject)) throw new JSONException("not an object");
        map.putAll(((JSONObject) o).map);
    }
    void putRaw(String k, Object v) { map.put(k, v); }
    public JSONArray getJSONArray(String k) throws JSONException {
        Object o = map.get(k);
        if (!(o instanceof JSONArray)) throw new JSONException("not an array: " + k);
        return (JSONArray) o;
    }
    public JSONArray optJSONArray(String k) { Object o = map.get(k); return o instanceof JSONArray ? (JSONArray) o : null; }
    public String getString(String k) throws JSONException {
        Object o = map.get(k);
        if (!(o instanceof String)) throw new JSONException("not a string: " + k);
        return (String) o;
    }
    public String optString(String k) { return optString(k, ""); }
    public String optString(String k, String def) { Object o = map.get(k); return o instanceof String ? (String) o : def; }
    public boolean optBoolean(String k) { Object o = map.get(k); return o instanceof Boolean && (Boolean) o; }
    public JSONObject getJSONObject(String k) throws JSONException {
        Object o = map.get(k);
        if (!(o instanceof JSONObject)) throw new JSONException("not an object: " + k);
        return (JSONObject) o;
    }
    public int length() { return map.size(); }
}
