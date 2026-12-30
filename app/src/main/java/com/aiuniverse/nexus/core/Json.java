package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small JSON reader and writer: maps, lists, strings, numbers, booleans. Keeps the core free of libraries. */
public final class Json {
    private final String s; private int i, depth;
    private Json(String s) { this.s = s; }

    public static Object parse(String s) { Json j = new Json(s); Object v = j.value(); j.space(); if (j.i < s.length()) throw j.bad(); return v; }
    /** The object in this text, or null when it is not one. */
    @SuppressWarnings("unchecked") public static Map<String,Object> object(String s) { try { Object o = parse(s); return o instanceof Map ? (Map<String,Object>) o : null; } catch (RuntimeException e) { return null; } }
    @SuppressWarnings("unchecked") public static List<Object> list(Object o) { return o instanceof List ? (List<Object>) o : new ArrayList<>(); }
    @SuppressWarnings("unchecked") public static Map<String,Object> map(Object o) { return o instanceof Map ? (Map<String,Object>) o : new LinkedHashMap<>(); }
    public static String str(Object o) { return o == null ? "" : o instanceof Double && (Double) o == Math.rint((Double) o) ? String.valueOf(((Double) o).longValue()) : String.valueOf(o); }
    public static long num(Object o) { return o instanceof Number ? ((Number) o).longValue() : 0; }

    private IllegalArgumentException bad() { return new IllegalArgumentException("JSON inválido na posição " + i); }
    private void space() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    private Object value() {
        space(); if (i >= s.length() || ++depth > 40) throw bad();
        try {
            char c = s.charAt(i);
            if (c == '{') { Map<String,Object> m = new LinkedHashMap<>(); i++; space(); if (eat('}')) return m;
                do { space(); if (i >= s.length() || s.charAt(i) != '"') throw bad(); String k = text(); space(); if (!eat(':')) throw bad(); m.put(k, value()); space(); } while (eat(',')); if (!eat('}')) throw bad(); return m; }
            if (c == '[') { List<Object> l = new ArrayList<>(); i++; space(); if (eat(']')) return l; do { l.add(value()); space(); } while (eat(',')); if (!eat(']')) throw bad(); return l; }
            if (c == '"') return text();
            if (s.startsWith("true", i)) { i += 4; return true; } if (s.startsWith("false", i)) { i += 5; return false; } if (s.startsWith("null", i)) { i += 4; return null; }
            int a = i; while (i < s.length() && "+-.eE0123456789".indexOf(s.charAt(i)) >= 0) i++; if (a == i) throw bad(); String n = s.substring(a, i);
            try { return n.matches("-?\\d{1,18}") ? (Object) Long.valueOf(n) : Double.valueOf(n); } catch (NumberFormatException e) { throw bad(); }
        } finally { depth--; }
    }
    private boolean eat(char c) { if (i < s.length() && s.charAt(i) == c) { i++; return true; } return false; }
    private String text() {
        StringBuilder b = new StringBuilder(); i++;
        while (i < s.length()) { char c = s.charAt(i++); if (c == '"') return b.toString(); if (c != '\\') { b.append(c); continue; }
            if (i >= s.length()) break; char e = s.charAt(i++);
            if (e == 'n') b.append('\n'); else if (e == 't') b.append('\t'); else if (e == 'r') b.append('\r'); else if (e == 'b') b.append('\b'); else if (e == 'f') b.append('\f');
            else if (e == 'u') { if (i + 4 > s.length()) throw bad(); try { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); } catch (NumberFormatException x) { throw bad(); } i += 4; } else b.append(e); }
        throw bad();
    }
    public static String write(Object o) { StringBuilder b = new StringBuilder(); put(b, o); return b.toString(); }
    private static void put(StringBuilder b, Object o) {
        if (o instanceof Map) { b.append('{'); boolean f = true; for (Map.Entry<?,?> e : ((Map<?,?>) o).entrySet()) { if (!f) b.append(','); f = false; quote(b, String.valueOf(e.getKey())); b.append(':'); put(b, e.getValue()); } b.append('}'); }
        else if (o instanceof Iterable) { b.append('['); boolean f = true; for (Object x : (Iterable<?>) o) { if (!f) b.append(','); f = false; put(b, x); } b.append(']'); }
        else if (o == null || o instanceof Number || o instanceof Boolean) b.append(o); else quote(b, String.valueOf(o));
    }
    private static void quote(StringBuilder b, String s) {
        b.append('"'); for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c == '"' || c == '\\') b.append('\\').append(c); else if (c == '\n') b.append("\\n"); else if (c == '\t') b.append("\\t"); else if (c == '\r') b.append("\\r"); else if (c < 32 || c == 0x2028 || c == 0x2029) b.append(String.format("\\u%04x", (int) c)); else b.append(c); } b.append('"');
    }
}
