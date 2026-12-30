package android.content;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
public class Context { public static final int MODE_PRIVATE = 0; static final Map<String,Map<String,Object>> all = new ConcurrentHashMap<>(); public static final android.net.ConnectivityManager CM = new android.net.ConnectivityManager();
  public Context getApplicationContext() { return this; } public <T> T getSystemService(Class<T> c) { return c.cast(CM); }
  public SharedPreferences getSharedPreferences(String n, int m) { Map<String,Object> v = all.computeIfAbsent(n, k -> new ConcurrentHashMap<>()); return new SharedPreferences() {
    @SuppressWarnings("unchecked") private <T> T g(String k, T d) { Object o = v.get(k); return o == null ? d : (T) o; }
    public String getString(String k, String d) { return g(k, d); } public boolean getBoolean(String k, boolean d) { return g(k, d); } public long getLong(String k, long d) { return g(k, d); } public int getInt(String k, int d) { return g(k, d); } public boolean contains(String k) { return v.containsKey(k); }
    public Editor edit() { return new Editor() { final List<Runnable> l = new ArrayList<>(); Editor on(Runnable r) { l.add(r); return this; } public Editor putString(String k, String x) { return on(() -> v.put(k, x)); } public Editor putLong(String k, long x) { return on(() -> v.put(k, x)); } public Editor putInt(String k, int x) { return on(() -> v.put(k, x)); } public Editor remove(String k) { return on(() -> v.remove(k)); } public Editor clear() { return on(v::clear); } public void apply() { commit(); } public boolean commit() { l.forEach(Runnable::run); return true; } }; } }; } }
