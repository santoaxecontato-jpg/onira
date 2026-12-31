package org.json;

import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Stand-in for org.json (see JSONException). Same behaviour for the calls the router uses. */
public class JSONObject {
    public static final Object NULL = new Object() { @Override public String toString() { return "null"; } @Override public boolean equals(Object o) { return o == null || o == this; } @Override public int hashCode() { return 0; } };
    final Map<String,Object> map = new LinkedHashMap<>();
    public JSONObject() {}
    public JSONObject(String s) { Object o = new Reader(s).value(); if (!(o instanceof JSONObject)) throw new JSONException("A JSONObject text must begin with '{'"); map.putAll(((JSONObject) o).map); }
    public JSONObject(Map<?,?> m) { if (m != null) for (Map.Entry<?,?> e : m.entrySet()) if (e.getValue() != null) map.put(String.valueOf(e.getKey()), wrap(e.getValue())); }

    static Object wrap(Object o) {
        if (o == null) return NULL; if (o instanceof JSONObject || o instanceof JSONArray || o == NULL || o instanceof String || o instanceof Number || o instanceof Boolean || o instanceof Character) return o instanceof Character ? o.toString() : o;
        if (o instanceof Map) return new JSONObject((Map<?,?>) o); if (o instanceof Collection) return new JSONArray((Collection<?>) o); return o.toString();
    }
    static Number num(Object o, String where) {
        if (o instanceof Number) return (Number) o; if (o instanceof String) try { String s = ((String) o).trim(); return s.matches("-?\\d+") ? (Number) Long.parseLong(s) : (Number) Double.parseDouble(s); } catch (NumberFormatException ignored) {}
        throw new JSONException(where + " is not a number.");
    }
    public JSONObject put(String k, Object v) { if (k == null) throw new NullPointerException("Null key."); if (v == null) map.remove(k); else { if (v instanceof Double && (((Double) v).isNaN() || ((Double) v).isInfinite())) throw new JSONException("JSON does not allow non-finite numbers."); map.put(k, wrap(v)); } return this; }
    public JSONObject put(String k, int v) { return put(k, (Object) v); } public JSONObject put(String k, long v) { return put(k, (Object) v); } public JSONObject put(String k, double v) { return put(k, (Object) v); } public JSONObject put(String k, boolean v) { return put(k, (Object) v); }
    public JSONObject putOpt(String k, Object v) { return k == null || v == null ? this : put(k, v); }
    public Object remove(String k) { return map.remove(k); }
    public boolean has(String k) { return map.containsKey(k); }
    public boolean isNull(String k) { Object o = map.get(k); return o == null || o == NULL; }
    public int length() { return map.size(); }
    public Iterator<String> keys() { return map.keySet().iterator(); }
    public Set<String> keySet() { return map.keySet(); }
    public JSONArray names() { if (map.isEmpty()) return null; JSONArray a = new JSONArray(); for (String k : map.keySet()) a.put(k); return a; }
    public Object opt(String k) { return k == null ? null : map.get(k); }
    public Object get(String k) { Object o = opt(k); if (o == null) throw new JSONException("JSONObject[\"" + k + "\"] not found."); return o; }
    public String getString(String k) { Object o = get(k); if (o instanceof String) return (String) o; throw new JSONException("JSONObject[\"" + k + "\"] is not a string."); }
    public String optString(String k) { return optString(k, ""); }
    public String optString(String k, String d) { Object o = opt(k); return o == null || o == NULL ? d : o.toString(); }
    public int getInt(String k) { return num(get(k), "JSONObject[\"" + k + "\"]").intValue(); }
    public int optInt(String k) { return optInt(k, 0); } public int optInt(String k, int d) { try { return num(opt(k), "").intValue(); } catch (RuntimeException e) { return d; } }
    public long getLong(String k) { return num(get(k), "JSONObject[\"" + k + "\"]").longValue(); }
    public long optLong(String k) { return optLong(k, 0); } public long optLong(String k, long d) { try { return num(opt(k), "").longValue(); } catch (RuntimeException e) { return d; } }
    public double getDouble(String k) { return num(get(k), "JSONObject[\"" + k + "\"]").doubleValue(); }
    public double optDouble(String k) { return optDouble(k, Double.NaN); } public double optDouble(String k, double d) { try { return num(opt(k), "").doubleValue(); } catch (RuntimeException e) { return d; } }
    public boolean getBoolean(String k) { Object o = get(k); if (o instanceof Boolean) return (Boolean) o; if ("true".equalsIgnoreCase(String.valueOf(o))) return true; if ("false".equalsIgnoreCase(String.valueOf(o))) return false; throw new JSONException("JSONObject[\"" + k + "\"] is not a Boolean."); }
    public boolean optBoolean(String k) { return optBoolean(k, false); } public boolean optBoolean(String k, boolean d) { try { return getBoolean(k); } catch (RuntimeException e) { return d; } }
    public JSONObject getJSONObject(String k) { Object o = get(k); if (o instanceof JSONObject) return (JSONObject) o; throw new JSONException("JSONObject[\"" + k + "\"] is not a JSONObject."); }
    public JSONObject optJSONObject(String k) { Object o = opt(k); return o instanceof JSONObject ? (JSONObject) o : null; }
    public JSONArray getJSONArray(String k) { Object o = get(k); if (o instanceof JSONArray) return (JSONArray) o; throw new JSONException("JSONObject[\"" + k + "\"] is not a JSONArray."); }
    public JSONArray optJSONArray(String k) { Object o = opt(k); return o instanceof JSONArray ? (JSONArray) o : null; }

    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); switch (c) { case '"': b.append("\\\""); break; case '\\': b.append("\\\\"); break; case '\n': b.append("\\n"); break; case '\r': b.append("\\r"); break; case '\t': b.append("\\t"); break; case '\b': b.append("\\b"); break; case '\f': b.append("\\f"); break; case '/': b.append(i > 0 && s.charAt(i - 1) == '<' ? "\\/" : "/"); break; default: if (c < 0x20 || c >= 0x80 && c < 0xa0 || c >= 0x2000 && c < 0x2100) b.append(String.format("\\u%04x", (int) c)); else b.append(c); } }
        return b.append('"').toString();
    }
    static String text(Object o) {
        if (o == null || o == NULL) return "null"; if (o instanceof String) return quote((String) o);
        if (o instanceof Double || o instanceof Float) { double d = ((Number) o).doubleValue(); if (d == Math.rint(d) && Math.abs(d) < 1e15) return String.valueOf((long) d); return String.valueOf(d); }
        return o.toString();
    }
    @Override public String toString() { StringBuilder b = new StringBuilder("{"); for (Map.Entry<String,Object> e : map.entrySet()) { if (b.length() > 1) b.append(','); b.append(quote(e.getKey())).append(':').append(text(e.getValue())); } return b.append('}').toString(); }

    /** Strict enough reader: objects, arrays, strings with escapes, numbers, true, false, null. */
    static final class Reader {
        private final String s; private int i;
        Reader(String s) { if (s == null) throw new NullPointerException(); this.s = s; }
        private void space() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        private JSONException bad(String m) { return new JSONException(m + " at " + i); }
        Object value() { space(); Object v = read(); space(); if (i < s.length()) throw bad("Unexpected text"); return v; }
        private Object read() {
            space(); if (i >= s.length()) throw bad("End of text"); char c = s.charAt(i);
            if (c == '{') { i++; JSONObject o = new JSONObject(); space(); if (peek('}')) { i++; return o; } for (;;) { space(); if (!peek('"')) throw bad("Expected a key"); String k = string(); space(); if (!peek(':')) throw bad("Expected ':'"); i++; o.map.put(k, read()); space(); if (peek(',')) { i++; continue; } if (peek('}')) { i++; return o; } throw bad("Expected ',' or '}'"); } }
            if (c == '[') { i++; JSONArray a = new JSONArray(); space(); if (peek(']')) { i++; return a; } for (;;) { a.list.add(read()); space(); if (peek(',')) { i++; continue; } if (peek(']')) { i++; return a; } throw bad("Expected ',' or ']'"); } }
            if (c == '"') return string();
            int start = i; while (i < s.length() && "{}[],:\"".indexOf(s.charAt(i)) < 0 && !Character.isWhitespace(s.charAt(i))) i++; String w = s.substring(start, i);
            if (w.equals("true")) return Boolean.TRUE; if (w.equals("false")) return Boolean.FALSE; if (w.equals("null")) return NULL;
            try { if (w.matches("-?\\d+")) { long l = Long.parseLong(w); return l == (int) l ? (Object) (int) l : (Object) l; } if (w.matches("-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?")) return Double.parseDouble(w); } catch (NumberFormatException ignored) {}
            throw bad("Unexpected value '" + w + "'");
        }
        private boolean peek(char c) { return i < s.length() && s.charAt(i) == c; }
        private String string() {
            StringBuilder b = new StringBuilder(); i++;
            while (i < s.length()) { char c = s.charAt(i++); if (c == '"') return b.toString(); if (c != '\\') { b.append(c); continue; } if (i >= s.length()) break; char e = s.charAt(i++);
                switch (e) { case 'n': b.append('\n'); break; case 't': b.append('\t'); break; case 'r': b.append('\r'); break; case 'b': b.append('\b'); break; case 'f': b.append('\f'); break; case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break; default: b.append(e); } }
            throw bad("Unterminated string");
        }
    }
}
