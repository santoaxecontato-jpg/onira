package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sequences the person taught. Stored as ready actions, so running one never needs a model. */
public final class Routines {
    private static final int MAX = 60; private final Store store; private final Map<String,Object> all;
    Routines(Store s) { store = s; Map<String,Object> m = Json.object(s.read("rotinas")); all = m == null ? new LinkedHashMap<>() : m; }
    private void save() { store.write("rotinas", Json.write(all)); }
    static String name(String n) { return Text.key(n).replaceFirst("^(?:o |a )?(?:rotina )?", ""); }

    /** Saves or replaces a routine. Returns what went wrong, or "". */
    synchronized String save(String name, String words, Reading r, Reading alone, String now) {
        String k = name(name); if (k.length() < 4) return "Escolha um nome maior para a rotina.";
        if (alone.operational() && !all.containsKey(k)) return "\"" + name + "\" já é um comando do NEXUS. Escolha outro nome.";
        if (!r.operational() || !r.routine.isEmpty()) return "Não entendi todos os passos, então não salvei a rotina." + (r.unknown.isEmpty() ? "" : " A parte que faltou: " + String.join("; ", r.unknown) + ".");
        List<Object> steps = new ArrayList<>();
        for (Act a : Planner.plan(r.acts)) { if (a.tool.equals(Act.AI)) return "Uma rotina só pode ter passos que eu faço sozinho. Este precisa de IA: " + a.arg("texto") + "."; ToolBook.Tool t = ToolBook.get(a.tool); if (t == null || t.risk >= 3) return "Por segurança, não coloco em rotina: " + a.said + "."; Map<String,Object> s = new LinkedHashMap<>(); s.put("ferramenta", a.tool); s.put("args", new LinkedHashMap<String,Object>(a.args)); s.put("frase", a.said); if (a.when != null) { Map<String,Object> c = new LinkedHashMap<>(); c.put("fato", a.when.fact); c.put("op", a.when.op); c.put("valor", a.when.value); c.put("nao", a.when.not); s.put("se", c); } steps.add(s); }
        if (!all.containsKey(k) && all.size() >= MAX) return "Já há " + MAX + " rotinas. Exclua uma antes."; Map<String,Object> old = Json.map(all.get(k)), o = new LinkedHashMap<>();
        o.put("nome", name.trim()); o.put("frase", words); o.put("passos", steps); o.put("versao", Json.num(old.get("versao")) + 1); o.put("criada_em", old.containsKey("criada_em") ? old.get("criada_em") : now); o.put("alterada_em", now); o.put("usos", Json.num(old.get("usos"))); o.put("ativa", true); if (!old.isEmpty()) o.put("anterior", old.get("frase")); all.put(k, o); save(); return "";
    }
    /** Trigger of an active routine for this sentence, or null. */
    synchronized String find(String key) {
        String k = name(key.replaceFirst("^(?:ativ(?:a|e|ar)|execut(?:a|e|ar)|rod(?:a|e|ar)|inici(?:a|e|ar)|lig(?:a|ue|ar)|comec(?:a|e)|comece|entr(?:a|e) (?:em|no)) ", "")); Object o = all.get(k); if (o == null) o = all.get(k = name(key)); return o != null && Boolean.TRUE.equals(Json.map(o).get("ativa")) ? k : null;
    }
    synchronized List<Act> steps(String k) {
        List<Act> l = new ArrayList<>(); Map<String,Object> r = Json.map(all.get(k)); r.put("usos", Json.num(r.get("usos")) + 1); save();
        for (Object o : Json.list(r.get("passos"))) { Map<String,Object> s = Json.map(o); Act a = new Act(Json.str(s.get("ferramenta"))); for (Map.Entry<String,Object> e : Json.map(s.get("args")).entrySet()) a.args.put(e.getKey(), Json.str(e.getValue())); a.said = Json.str(s.get("frase")); if (s.get("se") != null) { Map<String,Object> c = Json.map(s.get("se")); a.when = new Act.Cond(Json.str(c.get("fato")), Json.str(c.get("op")), (int) Json.num(c.get("valor")), Boolean.TRUE.equals(c.get("nao"))); } a.after = true; l.add(a); } return l;
    }
    public synchronized boolean remove(String n) { boolean b = all.remove(name(n)) != null; if (b) save(); return b; }
    public synchronized boolean enable(String n, boolean on) { Object o = all.get(name(n)); if (o == null) return false; Json.map(o).put("ativa", on); save(); return true; }
    synchronized List<String> names() { List<String> l = new ArrayList<>(); for (Object o : all.values()) l.add(Json.str(Json.map(o).get("nome"))); return l; }
    public synchronized String export() { return Json.write(all); }
    /** Brings routines from a file. Each one is checked again against the contracts; what does not pass stays out. */
    public synchronized int bring(String json) {
        Map<String,Object> in = Json.object(json); int n = 0; if (in == null) return 0;
        next: for (Map.Entry<String,Object> e : in.entrySet()) { Map<String,Object> r = Json.map(e.getValue()); List<Object> steps = Json.list(r.get("passos")); if (steps.isEmpty() || steps.size() > 14 || all.size() >= MAX || all.containsKey(name(e.getKey()))) continue;
            for (Object o : steps) { Map<String,Object> s = Json.map(o); Act a = new Act(Json.str(s.get("ferramenta"))); for (Map.Entry<String,Object> x : Json.map(s.get("args")).entrySet()) a.args.put(x.getKey(), Json.str(x.getValue())); ToolBook.Tool t = ToolBook.get(a.tool); if (t == null || t.risk > 1 || !ToolBook.check(a).isEmpty()) continue next; }
            r.put("ativa", false); all.put(name(e.getKey()), r); n++; } // arrives switched off: the person turns it on
        if (n > 0) save(); return n;
    }
}
