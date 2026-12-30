package com.aiuniverse.nexus.core;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A pretend tablet. New skills are tried here first; it never touches the real one. */
public class Bench implements Env {
    public final Map<String,String> state = new LinkedHashMap<>(); public final List<String> ran = java.util.Collections.synchronizedList(new ArrayList<>()), asked = new ArrayList<>(); public final Set<String> denied = new HashSet<>(), broken = new HashSet<>();
    public boolean yes = true; public long clock = 1; private final Env real; public LocalDateTime now;
    public Bench(Env real) { this.real = real; now = real.now(); state.put("brilho", "60"); state.put("volume", "50"); state.put("modo_brilho", "manual"); state.put("bateria", "80"); state.put("carregando", "0"); state.put("rede", "1"); state.put("app", "NEXUS"); }
    public LocalDateTime now() { return now; } public List<String> apps() { return real.apps(); } public String app(String n) { return real.app(n); } public String panel(String f) { return real.panel(f); } public Act known(String c) { return real.known(c); }
    public boolean allowed(String p) { return !denied.contains(p); } public boolean confirm(String t) { asked.add(t); return yes; } public void progress(String t) {} public long clock() { return clock; } public void pause(long ms) { clock += ms; }
    public String probe(String w) {
        if (w.startsWith("evento:")) return state.containsKey(w) ? "1" : "0"; if (w.startsWith("conflito:")) { String[] p = w.substring(9).split("\\|"); return state.getOrDefault("ocupado:" + p[0] + "|" + (p.length > 1 ? p[1] : ""), ""); } return state.get(w);
    }
    public String run(Act a) throws Exception {
        ran.add(a.toString()); if (broken.contains(a.tool)) return "Não consegui.";
        switch (a.tool) {
            case "brilho": case "volume": { String n = a.arg("nivel"); if (n.matches("auto|manual")) { state.put("modo_brilho", n); return "Brilho " + (n.equals("auto") ? "automático" : "manual") + "."; } state.put(a.tool, n); return (a.tool.equals("brilho") ? "Brilho" : "Volume") + " em " + n + "%."; }
            case "abrir_app": { String l = app(a.arg("nome")); if (l == null) return "NAO_ENCONTRADO: não há aplicativo chamado \"" + a.arg("nome") + "\" neste tablet."; state.put("app", l); return "Abri " + l + "."; }
            case "compromisso": state.put("evento:" + a.arg("data") + "|" + a.arg("hora") + "|" + a.arg("titulo"), "1"); return "Compromisso criado: " + a.arg("titulo") + ", " + a.arg("data") + (a.arg("hora").isEmpty() ? "" : " às " + a.arg("hora")) + ".";
            case "bateria": return "Bateria em " + state.get("bateria") + "%."; case "agenda_listar": return "Nenhum compromisso nesse período."; case "painel": return "Painel " + a.arg("nome") + " aberto.";
            default: return "Feito.";
        }
    }
}
