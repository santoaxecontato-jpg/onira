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
    static String name(String n) { return Text.key(n).replaceFirst("^(?:o |a )?(?:(?:rotina|comando) )?", ""); }
    /** "Abra a loja" and "abrir loja" are the same command. */
    private static String same(String k) { return name(k).replaceFirst("^(?:abra|abre) ", "abrir ").replaceFirst("^(?:feche|fecha) ", "fechar ").replaceAll(" (?:o|a) ", " "); }
    /** Deleting, sending, buying and installing never happen by repetition, whatever the risk written in the contract. */
    static boolean forbidden(Act a) {
        ToolBook.Tool t = ToolBook.get(a.tool);
        return t == null || t.risk >= 3 || a.tool.matches(".*(?:excluir|apagar|remover|enviar|comprar|pagar|instalar|publicar).*|tocar|digitar|claude_missao|claude_app|conselho|escrever_arquivo|mover_arquivo|criar_imagem|criar_video|analisar_arquivo|analisar_youtube") || a.tool.equals("agendada_mudar") && a.arg("op").equals("cancelar");
    }

    /** Saves or replaces a routine. Returns what went wrong, or "". */
    synchronized String save(String name, String words, Reading r, Reading alone, String now, java.time.LocalDate today) {
        String k = name(name); if (k.length() < 4) return "Escolha um nome maior para a rotina.";
        if (alone.operational() && !all.containsKey(k)) return "\"" + name + "\" já é um comando do NEXUS. Escolha outro nome.";
        if (!r.operational() || !r.routine.isEmpty()) return "Não entendi todos os passos, então não salvei a rotina." + (r.unknown.isEmpty() ? "" : " A parte que faltou: " + String.join("; ", r.unknown) + ".");
        List<Object> steps = new ArrayList<>();
        for (Act a : Planner.plan(r.acts)) { if (a.tool.equals(Act.AI)) return "Uma rotina só pode ter passos que eu faço sozinho. Este precisa de IA: " + a.arg("texto") + "."; if (forbidden(a)) return "Por segurança, não coloco em rotina: " + a.said + ". Exclusão, envio, compra e instalação ficam de fora."; Map<String,Object> s = new LinkedHashMap<>(); s.put("ferramenta", a.tool); s.put("args", new LinkedHashMap<String,Object>(a.args)); s.put("frase", a.said); int in = relative(a, today); if (in >= 0) s.put("daqui", in); if (a.when != null) { Map<String,Object> c = new LinkedHashMap<>(); c.put("fato", a.when.fact); c.put("op", a.when.op); c.put("valor", a.when.value); c.put("nao", a.when.not); s.put("se", c); } steps.add(s); }
        if (steps.size() > 14) return "Passos demais. Use no máximo 14."; if (!all.containsKey(k) && all.size() >= MAX) return "Já há " + MAX + " rotinas. Exclua uma antes."; Map<String,Object> old = Json.map(all.get(k)), o = new LinkedHashMap<>();
        o.put("nome", name.trim()); o.put("frase", words); o.put("passos", steps); o.put("versao", Json.num(old.get("versao")) + 1); o.put("criada_em", old.containsKey("criada_em") ? old.get("criada_em") : now); o.put("alterada_em", now); o.put("usos", Json.num(old.get("usos"))); o.put("ativa", true); if (!old.isEmpty()) { o.put("anterior", old.get("frase")); if (old.get("ultima") != null) o.put("ultima", old.get("ultima")); } all.put(k, o); save(); return "";
    }
    /** An appointment taught without a date is for the day the command runs, not for the day it was taught. -1: the date was said and stays. */
    private static int relative(Act a, java.time.LocalDate today) {
        if (!a.tool.equals("compromisso")) return -1; String s = Text.key(a.said);
        if (s.matches(".*(?:\\b(?:segunda|terca|quarta|quinta|sexta|sabado|domingo|dia \\d{1,2}|semana|mes|janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro)\\b|\\d{1,2}/\\d{1,2}).*")) return -1;
        return s.contains("depois de amanha") ? 2 : s.contains("amanha") ? 1 : 0;
    }
    /** Trigger of an active routine for this sentence, or null. */
    synchronized String find(String key) {
        String k = name(key.replaceFirst("^(?:ativ(?:a|e|ar)|execut(?:a|e|ar)|rod(?:a|e|ar)|inici(?:a|e|ar)|lig(?:a|ue|ar)|comec(?:a|e)|comece|entr(?:a|e) (?:em|no)) ", "")); Object o = all.get(k); if (o == null) o = all.get(k = name(key)); if (o == null) { String w = same(key.replaceFirst("^(?:ativ(?:a|e|ar)|execut(?:a|e|ar)|rod(?:a|e|ar)|inici(?:a|e|ar)|comec(?:a|e)|comece) ", "")); for (String c : all.keySet()) if (same(c).equals(w)) { k = c; o = all.get(c); break; } } return o != null && Boolean.TRUE.equals(Json.map(o).get("ativa")) ? k : null;
    }
    /** The company diagnosis was called "diagnostico" until 12.0.215, the same name as the tablet's own, which takes no arguments. */
    private static String tool(Map<String,Object> s) { String t = Json.str(s.get("ferramenta")); return t.equals("diagnostico") && !Json.map(s.get("args")).isEmpty() ? "diagnostico_empresa" : t; }
    synchronized List<Act> steps(String k, java.time.LocalDateTime now) {
        Map<String,Object> r = Json.map(all.get(k)); r.put("usos", Json.num(r.get("usos")) + 1); r.put("ultima", now.withNano(0).toString()); save(); return acts(r, now.toLocalDate());
    }
    /** The sentence a routine was taught with, or null when there is no such routine. */
    synchronized String sentence(String n) { Object o = all.get(name(n)); return o == null ? null : Json.str(Json.map(o).get("frase")); }
    /** A copy of each routine, for the screen. */
    synchronized List<Map<String,Object>> details(java.time.LocalDate today) { Map<String,Object> m = Json.object(Json.write(all)); List<Map<String,Object>> l = new ArrayList<>(); if (m != null) for (Object o : m.values()) l.add(Json.map(o)); return l; }
    /** The steps in words, in order, with what would not work now. Reads the tablet's state and nothing else. Null when there is no such routine.
     *  @param dry a rehearsal: also says which conditions hold at this moment. */
    synchronized String describe(String n, Env env, boolean dry) {
        Map<String,Object> r = Json.map(all.get(name(n))); if (r.isEmpty()) return null; List<Act> l = acts(r, env.now().toLocalDate()); List<String> bad = new ArrayList<>(); StringBuilder b = new StringBuilder(dry ? "Ensaio da rotina \"" : "A rotina \"").append(Json.str(r.get("nome"))).append(dry ? "\": " : "\" tem ").append(dry ? "" : l.size() + (l.size() == 1 ? " passo: " : " passos: "));
        for (int i = 0; i < l.size(); i++) { Act a = l.get(i); b.append(i == 0 ? "" : "; ").append(i + 1).append(", ");
            if (a.when != null) { b.append("se ").append(a.when.words()).append(", "); if (dry) { Boolean yes = a.when.test(env); if (yes == null) bad.add("no passo " + (i + 1) + ", não consigo verificar a condição, então ele seria pulado"); else if (!yes) bad.add("o passo " + (i + 1) + " seria pulado agora, porque a condição não vale"); } }
            b.append(a.said.isEmpty() ? Runner.label(a) : a.said); String no = blocked(a, env); if (!no.isEmpty()) bad.add("o passo " + (i + 1) + " falharia agora: " + no); }
        b.append("."); if (!Boolean.TRUE.equals(r.get("ativa"))) b.append(" Ela está desativada."); for (String x : bad) b.append(' ').append(Character.toUpperCase(x.charAt(0))).append(x.substring(1)).append('.'); if (dry && bad.isEmpty()) b.append(" Não vejo nada que impeça agora."); return b.append(dry ? " Não executei nada." : "").toString();
    }
    private static String blocked(Act a, Env env) {
        ToolBook.Tool t = ToolBook.get(a.tool); if (t == null) return "não tenho mais essa função"; String x = ToolBook.check(a); if (!x.isEmpty()) return x.replaceAll("[.]$", "");
        for (String p : t.needs) if (!env.allowed(p)) return "falta ativar " + Runner.PERMISSION.getOrDefault(p, p); if (a.tool.equals("abrir_app") && env.app(a.arg("nome")) == null) return "não achei o aplicativo " + a.arg("nome");
        return t.network && "0".equals(env.probe("rede")) ? "o tablet está sem internet" : "";
    }
    private static List<Act> acts(Map<String,Object> r, java.time.LocalDate today) {
        List<Act> l = new ArrayList<>();
        for (Object o : Json.list(r.get("passos"))) { Map<String,Object> s = Json.map(o); Act a = new Act(tool(s)); for (Map.Entry<String,Object> e : Json.map(s.get("args")).entrySet()) a.args.put(e.getKey(), Json.str(e.getValue())); a.said = Json.str(s.get("frase")); if (s.get("daqui") != null && today != null) a.args.put("data", today.plusDays(Json.num(s.get("daqui"))).toString()); if (s.get("se") != null) { Map<String,Object> c = Json.map(s.get("se")); a.when = new Act.Cond(Json.str(c.get("fato")), Json.str(c.get("op")), (int) Json.num(c.get("valor")), Boolean.TRUE.equals(c.get("nao"))); } a.after = true; l.add(a); } return l;
    }
    public synchronized boolean remove(String n) { boolean b = all.remove(name(n)) != null; if (b) save(); return b; }
    public synchronized boolean enable(String n, boolean on) { Object o = all.get(name(n)); if (o == null) return false; Json.map(o).put("ativa", on); save(); return true; }
    synchronized List<String> names() { List<String> l = new ArrayList<>(); for (Object o : all.values()) l.add(Json.str(Json.map(o).get("nome"))); return l; }
    public synchronized String export() { return Json.write(all); }
    /** Brings routines from a file. Each one is checked again against the contracts; what does not pass stays out. */
    public synchronized int bring(String json) {
        Map<String,Object> in = Json.object(json); int n = 0; if (in == null) return 0;
        next: for (Map.Entry<String,Object> e : in.entrySet()) { Map<String,Object> r = Json.map(e.getValue()); List<Object> steps = Json.list(r.get("passos")); if (steps.isEmpty() || steps.size() > 14 || all.size() >= MAX || all.containsKey(name(e.getKey()))) continue;
            for (Object o : steps) { Map<String,Object> s = Json.map(o); Act a = new Act(tool(s)); for (Map.Entry<String,Object> x : Json.map(s.get("args")).entrySet()) a.args.put(x.getKey(), Json.str(x.getValue())); ToolBook.Tool t = ToolBook.get(a.tool); if (t == null || t.risk > 1 || forbidden(a) || !ToolBook.check(a).isEmpty()) continue next; }
            r.put("ativa", false); all.put(name(e.getKey()), r); n++; } // arrives switched off: the person turns it on
        if (n > 0) save(); return n;
    }
}
