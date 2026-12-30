package org.json;
import com.aiuniverse.nexus.core.Json;
import java.util.*;
/** Only what Sched uses, over the core's own reader. Test double. */
public class JSONObject { final Map<String,Object> m; public JSONObject() { m = new LinkedHashMap<>(); } JSONObject(Map<String,Object> x) { m = x; } public JSONObject(String s) throws JSONException { m = Json.object(s); if (m == null) throw new JSONException("JSON"); }
    public JSONObject put(String k, Object v) throws JSONException { m.put(k, v instanceof JSONObject ? ((JSONObject) v).m : v); return this; } public JSONObject put(String k, boolean v) throws JSONException { m.put(k, v); return this; } public JSONObject put(String k, long v) throws JSONException { m.put(k, v); return this; }
    public String optString(String k) { return optString(k, ""); } public String optString(String k, String d) { return m.get(k) == null ? d : Json.str(m.get(k)); } public String getString(String k) { return optString(k); } public boolean optBoolean(String k) { return optBoolean(k, false); } public boolean optBoolean(String k, boolean d) { return m.get(k) instanceof Boolean ? (Boolean) m.get(k) : d; } public long optLong(String k) { return Json.num(m.get(k)); } public String toString() { return Json.write(m); } }
