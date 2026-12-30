package com.aiuniverse.nexus;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.LocalDate;

/** How much each service was used, kept on the tablet for 31 days. Only counts: no question, answer or audio is stored. */
final class Usage {
    private static SharedPreferences prefs; private Usage() {}
    static synchronized void init(Context c) { if (prefs == null) prefs = c.getApplicationContext().getSharedPreferences("nexus_usage", Context.MODE_PRIVATE); }
    private static JSONObject day(String d) { try { return new JSONObject(prefs.getString(d, "{}")); } catch (Exception e) { return new JSONObject(); } }
    /** @param what conversa, conselho, voz, imagem, video, arquivo, local, claude_app, claude_pc */
    static synchronized void add(String service, String what, long tokens, double audioSeconds, boolean ok) {
        if (prefs == null) return;
        try { String d = LocalDate.now().toString(); boolean fresh = !prefs.contains(d); JSONObject o = day(d), s = o.optJSONObject(service); if (s == null) o.put(service, s = new JSONObject()); JSONObject w = s.optJSONObject(what); if (w == null) s.put(what, w = new JSONObject());
            w.put("n", w.optInt("n") + 1); if (!ok) w.put("err", w.optInt("err") + 1); if (tokens > 0) w.put("tok", w.optLong("tok") + tokens); if (audioSeconds > 0) w.put("sec", Math.round((w.optDouble("sec", 0) + audioSeconds) * 10) / 10.0);
            SharedPreferences.Editor e = prefs.edit().putString(d, o.toString()); if (fresh) { String old = LocalDate.now().minusDays(31).toString(); for (String k : prefs.getAll().keySet()) if (k.matches("\\d{4}-.*") && k.compareTo(old) < 0) e.remove(k); } e.apply();
        } catch (Exception ignored) {}
    }
    static synchronized int today(String service, String what) { JSONObject s = prefs == null ? null : day(LocalDate.now().toString()).optJSONObject(service); JSONObject w = s == null ? null : s.optJSONObject(what); return w == null ? 0 : w.optInt("n"); }
    static synchronized double secondsToday(String service, String what) { JSONObject s = prefs == null ? null : day(LocalDate.now().toString()).optJSONObject(service); JSONObject w = s == null ? null : s.optJSONObject(what); return w == null ? 0 : w.optDouble("sec", 0); }
    static synchronized JSONArray days(int n) { JSONArray a = new JSONArray(); if (prefs == null) return a; try { for (int i = n - 1; i >= 0; i--) { String d = LocalDate.now().minusDays(i).toString(); a.put(new JSONObject().put("day", d).put("use", day(d))); } } catch (Exception ignored) {} return a; }
    static synchronized void clear() { if (prefs != null) prefs.edit().clear().apply(); }
}
