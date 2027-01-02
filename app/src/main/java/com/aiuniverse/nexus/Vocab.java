package com.aiuniverse.nexus;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The person's own words and validated corrections. Stays on the tablet; only the spelling of the names goes along as a hint to the speech service. */
final class Vocab {
    private static Vocab shared; private final SharedPreferences p; private final Context app; private Set<String> common;
    static synchronized Vocab get(Context c) { if (shared == null) shared = new Vocab(c.getApplicationContext()); return shared; }
    private Vocab(Context c) { app = c; p = c.getSharedPreferences("nexus_voice", Context.MODE_PRIVATE); }
    /** Names of the applications the person installed: recognized as they are written. Filled by AppsLink. */ static volatile List<String> APPS = new ArrayList<>();
    SharedPreferences prefs() { return p; }
    private JSONArray array(String k) { try { return new JSONArray(p.getString(k, "[]")); } catch (Exception e) { return new JSONArray(); } }
    synchronized List<String> mine() { List<String> o = new ArrayList<>(); JSONArray a = array("words"); for (int i = 0; i < a.length(); i++) o.add(a.optString(i)); return o; }
    synchronized Map<String,String> learned() { Map<String,String> m = new LinkedHashMap<>(); try { JSONObject o = new JSONObject(p.getString("learned", "{}")); for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); m.put(k, o.optString(k)); } } catch (Exception ignored) {} return m; }
    /** The person's words first: they matter most and the hint is short. */
    List<String> all() { Set<String> s = new LinkedHashSet<>(mine()); s.addAll(learned().values()); s.addAll(APPS); s.addAll(VoiceLogic.BASE); JSONArray off = array("off"); for (int i = 0; i < off.length(); i++) s.remove(off.optString(i)); return new ArrayList<>(s); }
    synchronized String add(String word) {
        String w = word == null ? "" : word.replaceAll("\\s+", " ").trim(); if (w.length() < 2 || w.length() > 40 || w.matches(".*\\d{4,}.*")) return "Use uma palavra ou nome curto, sem números de documento."; List<String> m = mine(); for (String x : m) if (x.equalsIgnoreCase(w)) { m.remove(x); break; } m.add(0, w); while (m.size() > 200) m.remove(m.size() - 1); p.edit().putString("words", new JSONArray(m).toString()).apply(); return "Aprendi a palavra " + w + ".";
    }
    synchronized void remove(String word) { List<String> m = mine(); if (m.remove(word)) p.edit().putString("words", new JSONArray(m).toString()).apply(); else if (VoiceLogic.BASE.contains(word)) { JSONArray a = array("off"); a.put(word); p.edit().putString("off", a.toString()).apply(); } }
    synchronized String learn(String wrong, String right) {
        String a = AgentLogic.norm(wrong), b = right == null ? "" : right.replaceAll("\\s+", " ").trim(); if (a.length() < 2 || b.isEmpty() || a.length() > 60 || b.length() > 60) return "Me diga a palavra errada e a certa."; for (String w : a.split(" ")) if (VoiceLogic.guarded(w)) return "Não gravo correção de números, datas, valores ou senhas.";
        // A single everyday word would change other sentences too: it needs a neighbour.
        if (!a.contains(" ") && common().contains(a) && !a.equals(AgentLogic.norm(b))) return "“" + wrong + "” é uma palavra comum. Me ensine com a palavra do lado, para eu não trocar em outras frases.";
        try { JSONObject o = new JSONObject(p.getString("learned", "{}")); o.put(a, b); p.edit().putString("learned", o.toString()).apply(); } catch (Exception ignored) {} if (b.length() <= 40 && !b.equals(b.toLowerCase(java.util.Locale.ROOT))) add(b); return "Combinado: quando eu ouvir “" + wrong + "”, escrevo “" + b + "”.";
    }
    synchronized void forget(String wrong) { try { JSONObject o = new JSONObject(p.getString("learned", "{}")); o.remove(wrong); p.edit().putString("learned", o.toString()).apply(); } catch (Exception ignored) {} }
    synchronized Set<String> common() {
        if (common == null) { Set<String> s = new HashSet<>(9000); try (BufferedReader r = new BufferedReader(new InputStreamReader(app.getAssets().open("palavras-pt.txt")))) { String l; while ((l = r.readLine()) != null) s.add(l); } catch (Exception ignored) {} common = s; } return common;
    }
    VoiceLogic.Fixed fix(String raw) { return VoiceLogic.fix(raw, all(), learned(), common()); }
    /** Text of the last requests, so a mistake can be corrected later. Never the sound. */
    synchronized void log(JSONObject x) { if (!p.getBoolean("keep_log", true)) return; JSONArray a = array("log"), o = new JSONArray(); o.put(x); for (int i = 0; i < a.length() && i < 29; i++) o.put(a.opt(i)); p.edit().putString("log", o.toString()).apply(); }
    JSONArray log() { return array("log"); }
    void clearLog() { p.edit().remove("log").apply(); }
}
