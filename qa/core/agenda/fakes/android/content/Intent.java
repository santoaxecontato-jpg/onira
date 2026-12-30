package android.content;
import java.util.*;
public class Intent { public static final String ACTION_BOOT_COMPLETED = "boot", ACTION_MY_PACKAGE_REPLACED = "replaced"; private String action; private final Map<String,Object> x = new HashMap<>(); public Intent() {} public Intent(Context c, Class<?> k) {}
    public Intent setAction(String a) { action = a; return this; } public String getAction() { return action; } public Intent putExtra(String k, String v) { x.put(k, v); return this; } public Intent putExtra(String k, int v) { x.put(k, v); return this; } public String getStringExtra(String k) { return (String) x.get(k); } public int getIntExtra(String k, int d) { return x.containsKey(k) ? (Integer) x.get(k) : d; } }
