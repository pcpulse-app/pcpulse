package org.json;
import java.util.ArrayList;
import java.util.List;
public class JSONArray {
    final List<Object> list = new ArrayList<Object>();
    public JSONArray() {}
    public JSONArray(String s) throws JSONException {
        Object o = Json.parse(s);
        if (!(o instanceof JSONArray)) throw new JSONException("not an array");
        list.addAll(((JSONArray) o).list);
    }
    void addRaw(Object o) { list.add(o); }
    public int length() { return list.size(); }
    public JSONObject getJSONObject(int i) throws JSONException {
        Object o = list.get(i);
        if (!(o instanceof JSONObject)) throw new JSONException("not an object at " + i);
        return (JSONObject) o;
    }
    public JSONArray getJSONArray(int i) throws JSONException {
        Object o = list.get(i);
        if (!(o instanceof JSONArray)) throw new JSONException("not an array at " + i);
        return (JSONArray) o;
    }
    public JSONObject optJSONObject(int i) { return i < list.size() && list.get(i) instanceof JSONObject ? (JSONObject) list.get(i) : null; }
    public JSONArray optJSONArray(int i) { return i < list.size() && list.get(i) instanceof JSONArray ? (JSONArray) list.get(i) : null; }
    public String optString(int i, String def) { return i < list.size() && list.get(i) instanceof String ? (String) list.get(i) : def; }
    public String getString(int i) throws JSONException {
        Object o = list.get(i);
        if (!(o instanceof String)) throw new JSONException("not a string at " + i);
        return (String) o;
    }
}
