package com.aiuniverse.nexus;

import android.content.Context;
import android.content.SharedPreferences;
import com.aiuniverse.nexus.core.Velocidade;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;

/** Where the time of an answer goes, measured on this tablet. Keeps numbers only, never what was said. */
final class Lat {
    private static final int KEEP = 60;
    static final String[] STAGES = {"voz","decisao","ferramentas","primeira","resposta","fala","total"};
    /** Measures by installed version, one small JSON text in the same file (rules in core/Velocidade). */
    private static final String HISTORY = "historico";
    private static SharedPreferences prefs; private static final Map<String,Long> marks = new LinkedHashMap<>();
    private static long version; private static boolean opened;
    static synchronized void init(Context c) {
        if (prefs != null) return; Context app = c.getApplicationContext(); prefs = app.getSharedPreferences("nexus_lat", Context.MODE_PRIVATE); version = Updater.current(app);
        if (!prefs.contains(HISTORY)) keepOld();
    }
    /** What was measured before versions were noted counts as "before". The old lists stay where they are. */
    private static void keepOld() {
        String h = "";
        for (String s : STAGES) { JSONArray a = values(s); for (int i = 0; i < a.length(); i++) h = Velocidade.add(h, 0, s, a.optLong(i)); }
        prefs.edit().putString(HISTORY, h).apply();
    }
    static synchronized long version() { return version; }
    static synchronized String history() { return prefs == null ? "" : prefs.getString(HISTORY, ""); }
    private static void note(String stage, long value) {
        String was = history(), now = Velocidade.add(was, version, stage, value); if (!now.equals(was)) prefs.edit().putString(HISTORY, now).apply();
    }
    /** Marks sent by the screen: "abertura" (the screen is ready) and "quadros" (frames per second times ten, from "Medir desempenho"). */
    static synchronized void marca(String stage, long value) {
        if (prefs == null) return;
        if ("abertura".equals(stage)) {
            // Once per process. A process started long before (by an alarm or a service) is not an opening, so it is left out.
            long ms = android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime(); if (!opened && ms > 0 && ms < 30_000) note(stage, ms); opened = true;
        } else if ("quadros".equals(stage) && value > 0 && value <= 2400) note(stage, value);
    }
    static synchronized void mark(String k) { marks.put(k, android.os.SystemClock.elapsedRealtime()); }
    static synchronized void markOnce(String k) { if (!marks.containsKey(k)) mark(k); }
    static synchronized long since(String k) { Long t = marks.get(k); return t == null ? -1 : android.os.SystemClock.elapsedRealtime() - t; }
    static synchronized void drop(String... k) { for (String x : k) marks.remove(x); }
    static synchronized void add(String stage, long ms) {
        if (prefs == null || ms < 0 || ms > 600_000) return;
        try { JSONArray a = new JSONArray(prefs.getString(stage, "[]")); a.put(ms); while (a.length() > KEEP) a.remove(0); prefs.edit().putString(stage, a.toString()).apply(); note(stage, ms); } catch (Exception ignored) {}
    }
    static synchronized JSONArray values(String stage) { try { return new JSONArray(prefs == null ? "[]" : prefs.getString(stage, "[]")); } catch (Exception e) { return new JSONArray(); } }
    static synchronized void clear() { if (prefs != null) prefs.edit().clear().apply(); }
    static long values(JSONArray a, int p) { long[] v = new long[a.length()]; for (int i = 0; i < v.length; i++) v[i] = a.optLong(i); return AgentLogic.percentile(v, p); }
    static JSONObject stat(JSONArray a) throws org.json.JSONException {
        long[] v = new long[a.length()]; for (int i = 0; i < v.length; i++) v[i] = a.optLong(i);
        return new JSONObject().put("n", v.length).put("p50", AgentLogic.percentile(v, 50)).put("p95", AgentLogic.percentile(v, 95));
    }
    static synchronized JSONObject summary() { JSONObject o = new JSONObject(); try { for (String s : STAGES) o.put(s, stat(values(s))); o.put("comparacao", new JSONObject(Velocidade.table(history(), version))); } catch (Exception ignored) {} return o; }
}
