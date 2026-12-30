package android.content;
import java.util.*;
public class Context { public static final int MODE_PRIVATE = 0; private final Map<String,Map<String,Object>> all = new HashMap<>(); public Context getApplicationContext() { return this; }
  public SharedPreferences getSharedPreferences(String n, int m) { Map<String,Object> v = all.computeIfAbsent(n, k -> new java.util.concurrent.ConcurrentHashMap<>()); return new SharedPreferences() {
    @SuppressWarnings("unchecked") private <T> T g(String k, T d) { Object o = v.get(k); return o == null ? d : (T) o; }
    public String getString(String k, String d) { return g(k, d); } public boolean getBoolean(String k, boolean d) { return g(k, d); } public long getLong(String k, long d) { return g(k, d); } public int getInt(String k, int d) { return g(k, d); }
    public boolean contains(String k) { return v.containsKey(k); } public Map<String,?> getAll() { return v; }
    public Editor edit() { return new Editor() { public Editor putString(String k, String x) { v.put(k, x); return this; } public Editor putBoolean(String k, boolean x) { v.put(k, x); return this; } public Editor putLong(String k, long x) { v.put(k, x); return this; } public Editor putInt(String k, int x) { v.put(k, x); return this; } public Editor remove(String k) { v.remove(k); return this; } public Editor clear() { v.clear(); return this; } public void apply() {} }; } }; } }
