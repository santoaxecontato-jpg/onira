package org.json;
import com.aiuniverse.nexus.core.Json;
import java.util.*;
/** Just enough of Android's JSONObject for BridgeClient. */
public class JSONObject { public final Map<String,Object> m; public JSONObject() { m = new LinkedHashMap<>(); } public JSONObject(String s) throws JSONException { m = Json.object(s); if (m == null) throw new JSONException("bad"); } JSONObject(Map<String,Object> m) { this.m = m; }
  public JSONObject put(String k, Object v) throws JSONException { m.put(k, v instanceof JSONObject ? ((JSONObject) v).m : v); return this; } public JSONObject put(String k, boolean v) throws JSONException { m.put(k, v); return this; }
  public String getString(String k) throws JSONException { if (!m.containsKey(k)) throw new JSONException(k); return Json.str(m.get(k)); } public int getInt(String k) throws JSONException { if (!(m.get(k) instanceof Number)) throw new JSONException(k); return ((Number) m.get(k)).intValue(); }
  public String optString(String k) { return Json.str(m.get(k)); } public String optString(String k, String d) { return m.containsKey(k) ? Json.str(m.get(k)) : d; } public boolean optBoolean(String k) { return Boolean.TRUE.equals(m.get(k)); } public JSONObject optJSONObject(String k) { return m.get(k) instanceof Map ? new JSONObject(Json.map(m.get(k))) : null; } public long optLong(String k) { return Json.num(m.get(k)); }
  @Override public String toString() { return Json.write(m); } }
