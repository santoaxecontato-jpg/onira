package org.json;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Stand-in for org.json (see JSONException). Same behaviour for the calls the router uses. */
public class JSONArray {
    final List<Object> list = new ArrayList<>();
    public JSONArray() {}
    public JSONArray(String s) { Object o = new JSONObject.Reader(s).value(); if (!(o instanceof JSONArray)) throw new JSONException("A JSONArray text must start with '['"); list.addAll(((JSONArray) o).list); }
    public JSONArray(Collection<?> c) { if (c != null) for (Object o : c) list.add(JSONObject.wrap(o)); }
    public int length() { return list.size(); }
    public JSONArray put(Object o) { list.add(JSONObject.wrap(o)); return this; }
    public JSONArray put(int v) { list.add(v); return this; } public JSONArray put(long v) { list.add(v); return this; } public JSONArray put(double v) { list.add(v); return this; } public JSONArray put(boolean v) { list.add(v); return this; }
    public JSONArray put(int i, Object o) { while (list.size() <= i) list.add(JSONObject.NULL); list.set(i, JSONObject.wrap(o)); return this; }
    public Object remove(int i) { return i >= 0 && i < list.size() ? list.remove(i) : null; }
    public Object opt(int i) { return i >= 0 && i < list.size() ? list.get(i) : null; }
    public Object get(int i) { Object o = opt(i); if (o == null) throw new JSONException("JSONArray[" + i + "] not found."); return o; }
    public boolean isNull(int i) { Object o = opt(i); return o == null || o == JSONObject.NULL; }
    public String getString(int i) { Object o = get(i); if (o instanceof String) return (String) o; throw new JSONException("JSONArray[" + i + "] is not a string."); }
    public String optString(int i) { return optString(i, ""); }
    public String optString(int i, String d) { Object o = opt(i); return o == null || o == JSONObject.NULL ? d : o.toString(); }
    public int getInt(int i) { return JSONObject.num(get(i), "JSONArray[" + i + "]").intValue(); }
    public int optInt(int i) { return optInt(i, 0); } public int optInt(int i, int d) { try { return JSONObject.num(opt(i), "").intValue(); } catch (RuntimeException e) { return d; } }
    public long getLong(int i) { return JSONObject.num(get(i), "JSONArray[" + i + "]").longValue(); }
    public long optLong(int i) { return optLong(i, 0); } public long optLong(int i, long d) { try { return JSONObject.num(opt(i), "").longValue(); } catch (RuntimeException e) { return d; } }
    public double optDouble(int i) { try { return JSONObject.num(opt(i), "").doubleValue(); } catch (RuntimeException e) { return Double.NaN; } }
    public boolean getBoolean(int i) { Object o = get(i); if (o instanceof Boolean) return (Boolean) o; if ("true".equalsIgnoreCase(String.valueOf(o))) return true; if ("false".equalsIgnoreCase(String.valueOf(o))) return false; throw new JSONException("JSONArray[" + i + "] is not a boolean."); }
    public boolean optBoolean(int i) { try { return getBoolean(i); } catch (RuntimeException e) { return false; } }
    public JSONObject getJSONObject(int i) { Object o = get(i); if (o instanceof JSONObject) return (JSONObject) o; throw new JSONException("JSONArray[" + i + "] is not a JSONObject."); }
    public JSONObject optJSONObject(int i) { Object o = opt(i); return o instanceof JSONObject ? (JSONObject) o : null; }
    public JSONArray getJSONArray(int i) { Object o = get(i); if (o instanceof JSONArray) return (JSONArray) o; throw new JSONException("JSONArray[" + i + "] is not a JSONArray."); }
    public JSONArray optJSONArray(int i) { Object o = opt(i); return o instanceof JSONArray ? (JSONArray) o : null; }
    public String join(String sep) { StringBuilder b = new StringBuilder(); for (int i = 0; i < list.size(); i++) { if (i > 0) b.append(sep); b.append(JSONObject.text(list.get(i))); } return b.toString(); }
    public List<Object> toList() { return new ArrayList<>(list); }
    @Override public String toString() { return "[" + join(",") + "]"; }
}
