package org.json;
import com.aiuniverse.nexus.core.Json;
import java.util.*;
public class JSONArray { final List<Object> l; public JSONArray() { l = new ArrayList<>(); } public JSONArray(String s) throws JSONException { try { l = Json.list(Json.parse(s)); } catch (RuntimeException e) { throw new JSONException("JSON"); } }
    public int length() { return l.size(); } public Object get(int i) { return l.get(i); } public JSONObject optJSONObject(int i) { return l.get(i) instanceof Map ? new JSONObject(Json.map(l.get(i))) : l.get(i) instanceof JSONObject ? (JSONObject) l.get(i) : null; } public JSONObject getJSONObject(int i) { return optJSONObject(i); }
    public JSONArray put(Object o) { l.add(o instanceof JSONObject ? ((JSONObject) o).m : o); return this; } public JSONArray put(int i, Object o) { while (l.size() <= i) l.add(null); l.set(i, ((JSONObject) o).m); return this; } public String toString() { return Json.write(l); } }
