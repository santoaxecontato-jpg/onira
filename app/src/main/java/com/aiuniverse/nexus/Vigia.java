package com.aiuniverse.nexus;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import com.aiuniverse.nexus.core.Diary;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The tablet's diary: screen, battery, heat, memory and how the app ended, so an unexpected dark screen can be explained later. Only numbers and states; nothing of what the person did. Nothing leaves the tablet. */
final class Vigia {
    private static final ExecutorService DISK = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "nexus-vigia"); t.setPriority(Thread.MIN_PRIORITY); return t; });
    private static File file; private static Context app; static volatile boolean awake; static volatile long touchedAt = System.currentTimeMillis(); private static long sampledAt; private Vigia() {}
    static synchronized void start(Context c) {
        if (file != null) return; app = c.getApplicationContext(); file = new File(app.getFilesDir(), "diario.txt"); int boots = Settings.Global.getInt(app.getContentResolver(), Settings.Global.BOOT_COUNT, -1); android.content.SharedPreferences p = app.getSharedPreferences("nexus_vigia", Context.MODE_PRIVATE); int had = p.getInt("boots", -1);
        if (had >= 0 && boots > had) mark("ligou", ""); if (boots != had) p.edit().putInt("boots", boots).apply(); mark("inicio", Updater.name(app));
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SHUTDOWN);
        app.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { String a = String.valueOf(i.getAction());
            if (a.equals(Intent.ACTION_SCREEN_ON)) { touchedAt = System.currentTimeMillis(); mark("tela_acendeu", ""); } else if (a.equals(Intent.ACTION_SHUTDOWN)) { sample(app); mark("desligando", ""); try { DISK.submit(() -> {}).get(800, java.util.concurrent.TimeUnit.MILLISECONDS); } catch (Exception ignored) {} }
            else { sampledAt = 0; sample(app); Map<String,Double> n = new LinkedHashMap<>(); n.put("parado", (System.currentTimeMillis() - touchedAt) / 1000.0); n.put("limite", Settings.System.getInt(app.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, -1000) / 1000.0); n.put("presa", awake ? 1.0 : 0); n.put("calor", (double) app.getSystemService(PowerManager.class).getCurrentThermalStatus()); put("tela_apagou", "", n); } } }, f);
    }
    static void mark(String kind, String text) { put(kind, text, null); }
    private static void put(String kind, String text, Map<String,Double> n) { File f = file; if (f == null) return; String line = Diary.write(System.currentTimeMillis(), kind, text, n); DISK.execute(() -> { try { List<String> l = f.isFile() ? new ArrayList<>(Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) : new ArrayList<>(); l.add(line); while (l.size() > 500) l.remove(0); Files.write(f.toPath(), l, StandardCharsets.UTF_8); } catch (Exception ignored) {} }); }
    private static Intent battery(Context c) { return c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); }
    static boolean lowBattery(Context c) { Intent b = battery(c); return b != null && b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0 && b.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) * 100 / Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)) <= 5; }
    /** At most one measure every ten minutes, and only with ONIRA on screen. */
    static void sample(Context c) {
        long now = System.currentTimeMillis(); if (now - sampledAt < 600_000) return; sampledAt = now; Map<String,Double> n = new LinkedHashMap<>(); Intent b = battery(c);
        if (b != null) { n.put("bat", b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100.0 / Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100))); n.put("carga", b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) > 0 ? 1.0 : 0); n.put("temp", b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0); }
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo(); c.getSystemService(ActivityManager.class).getMemoryInfo(m); n.put("livre", m.availMem / 1048576.0); n.put("calor", (double) c.getSystemService(PowerManager.class).getCurrentThermalStatus()); put("amostra", "", n);
    }
    private static List<Diary.Event> events(Context c) throws Exception {
        List<String> raw = DISK.submit(() -> file != null && file.isFile() ? Files.readAllLines(file.toPath(), StandardCharsets.UTF_8) : new ArrayList<String>()).get(); List<Diary.Exit> ex = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 30) for (ApplicationExitInfo e : c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(c.getPackageName(), 0, 24)) if (System.currentTimeMillis() - e.getTimestamp() < 14L * 86_400_000) { String d = String.valueOf(e.getDescription()); ex.add(new Diary.Exit(e.getTimestamp(), e.getReason(), "null".equals(d) ? "" : d.length() > 140 ? d.substring(0, 140) : d)); }
        return Diary.explain(Diary.readAll(raw), ex);
    }
    static JSONObject report(Context c) { JSONObject o = new JSONObject(); try { JSONArray a = new JSONArray(); for (Diary.Event e : events(c)) { if (a.length() >= 30) break; a.put(new JSONObject().put("at", e.at).put("title", e.title).put("why", e.why).put("evidence", e.evidence).put("sure", e.sure).put("bad", e.bad)); } o.put("events", a).put("speak", speak(c)); } catch (Exception e) { ErrLog.add("diário", e); } return o; }
    static String speak(Context c) { try { return Diary.speak(events(c), System.currentTimeMillis()); } catch (Exception e) { return "Não consegui ler o diário do tablet."; } }
}
