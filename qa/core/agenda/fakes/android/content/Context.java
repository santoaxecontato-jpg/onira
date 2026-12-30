package android.content;
import java.util.*;
public class Context { public static final int MODE_PRIVATE = 0; public final Map<String,String> disk = new HashMap<>(); private final Map<Class<?>,Object> sys = new HashMap<>();
    public Context getApplicationContext() { return this; } @SuppressWarnings("unchecked") public <T> T getSystemService(Class<T> k) { return (T) sys.computeIfAbsent(k, x -> { try { return x.getDeclaredConstructor().newInstance(); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }); }
    public void reboot() { sys.clear(); }
    public SharedPreferences getSharedPreferences(String n, int m) { return new SharedPreferences() { public String getString(String k, String d) { return disk.getOrDefault(n + "." + k, d); } public Editor edit() { return new Editor() { public Editor putString(String k, String v) { disk.put(n + "." + k, v); return this; } public void apply() {} }; } }; } }
