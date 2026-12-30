package com.aiuniverse.nexus.core;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/** The person's scheduled actions by voice: hear them, know why one did not run, pause, resume and cancel. No model. */
public final class Agendadas implements Specialty {
    /** Where the actions really live. Each change gives "" or what went wrong. */
    public interface Book { List<Map<String,Object>> items(); String enable(String id, boolean on); String delete(String id); }
    private static final String[] TOOLS = {
        "agendadas|NEXUS|Diz as ações agendadas e por que uma não rodou|Automação|quais são minhas ações agendadas; por que não rodou a ação das 7h|qual?,ver?|||nenhuma|nenhum|0|nunca|lista guardada no tablet|leitura|repete fala",
        "agendada_mudar|NEXUS|Pausa, retoma ou cancela uma ação agendada|Automação|pause a ação agendada das 7h|op,qual?|||a ação existir|muda ou apaga a ação agendada|2|ferramenta|a lista mudou|texto|fala"};
    public static final String GUIDE = "\nagendadas{qual?,ver?:motivo} ações agendadas; com ver=motivo, por que uma não rodou\nagendada_mudar{op:pausar|retomar|cancelar,qual} qual = horário, dia ou palavras do pedido";
    private final Env env; private final Book book; private final ZoneId zone; private volatile List<String> offered = new ArrayList<>(); private volatile String offeredOp = ""; private volatile long offeredAt = -1;
    public Agendadas(Env e, Book b, ZoneId z) { env = e; book = b; zone = z; }
    @Override public String[] tools() { return TOOLS; }

    private static final String THING = "(?:ac(?:ao|oes)|pedidos?|tarefas?|comandos?|automac(?:ao|oes))", SET = "(?:agendad|programad)[oa]s?", MINE = "(?: (?:os|as|o|a|sao|minhas?|meus?|todas|todos|que|de|estao|eu|tenho|tem|ainda))*",
        NAMED = "(?:" + THING + " " + SET + "|agendamentos?)", CLOCK = "(?:d?[ao]s? |de )\\d{1,2}(?:[:h]\\d{0,2}| horas?)?(?: da (?:manha|tarde|noite))?";
    private static final List<String> ORDER = Arrays.asList("primeira", "segunda", "terceira", "quarta", "quinta", "sexta", "setima", "oitava");

    @Override public Act read(String said, boolean whole) {
        String k = Text.key(said).replaceAll("(\\d)h(\\d{2})\\b", "$1:$2").trim(); if (k.length() > 160) return null; Matcher m; boolean asked = whole && offeredAt >= 0 && env.clock() - offeredAt < 120_000;
        if (!asked && !Text.re("agend|program|\\bac(?:ao|oes)\\b|automac|\\brod(?:ou|aram)\\b|\\b(?:pedido|tarefa|comando)s?\\b").matcher(k).find()) return null;
        if (asked) { String id = chosen(k); if (id != null) return offeredOp.equals("motivo") ? new Act("agendadas", "ver", "motivo", "qual", id) : new Act("agendada_mudar", "op", offeredOp, "qual", id); }
        m = Text.re("^por ?que (?:e que )?(?:a |o |as |os |minha |meu )*(?:(" + THING + "(?: " + SET + ")?|agendamento)(.*?) )?nao (?:rodou|rodaram|tocou|funcionou|aconteceu|executou|foi (?:feit[ao]|executad[ao]))(?: hoje| ontem)?(?: (?:a |o |minha |meu )*(" + THING + "(?: " + SET + ")?|agendamento)(.*))?$").matcher(k);
        if (m.find() && (m.group(1) != null || m.group(3) != null)) { String noun = m.group(1) != null ? m.group(1) : m.group(3), rest = (m.group(1) != null ? m.group(2) : m.group(4)).trim(); if (scheduled(noun) || Text.is(rest, CLOCK + ".*")) return reason(rest); }
        if (Text.is(k, "(?:qual|quais|que|tem|houve|alguma)(?: foi| foram| alguma)? ?" + NAMED + " (?:que )?nao (?:rodou|rodaram|funcionou|funcionaram)(?: hoje| ontem)?|o que nao rodou(?: hoje| ontem)?")) return reason("");
        if (Text.is(k, "(?:(?:me )?(?:quais|qual|quantas|quantos|list\\w+|mostr\\w+|ver|veja|diga|diz|fal\\w+|leia|ler|tenho|tem|ha|o que)" + MINE + " )?(?:as |os |minhas |meus )*" + NAMED + "(?: (?:que )?(?:eu )?(?:tenho|estao|existem|ativ[oa]s|ligad[oa]s|ha))*") || Text.is(k, "o que (?:esta|eu tenho|tenho|tem) (?:agendad|programad)[oa]")) return new Act("agendadas");
        m = Text.re("^(paus|suspend|desativ|deslig|interromp|retom|reativ|relig|ativ|lig|despaus|cancel|exclu|apag|remov|delet|tir)\\w*(?: (?:as|os|a|o|minhas?|meus?|todas|todos|uma|um))* (.+)$").matcher(k);
        if (!m.find()) return null; String op = Text.is(m.group(1), "paus|suspend|desativ|deslig|interromp") ? "pausar" : Text.is(m.group(1), "retom|reativ|relig|ativ|lig|despaus") ? "retomar" : "cancelar", rest = m.group(2);
        boolean all = Text.is(k, "\\w+ (?:as |os |minhas |meus )*tod[ao]s .*"); Matcher t = Text.re("^(?:" + NAMED + ")(.*)$").matcher(rest);
        if (t.find()) { String q = t.group(1).trim(); if (all && q.isEmpty()) q = "todas"; return change(op, q); }
        t = Text.re("^" + THING + " (" + CLOCK + ".*)$").matcher(rest); if (t.find()) return change(op, t.group(1)); // "cancele a ação das 7h"
        t = Text.re("^(.{3,60}?) " + SET + "(?: (?:para |pra )?(" + CLOCK + ".*|tod[oa] .*))?$").matcher(rest); // "cancele o relatório agendado das 7h"
        return t.find() && !Text.is(t.group(1), ".*\\b(?:compromisso|reuniao|evento|alarme|post|postagem|publicacao|e-?mail|consulta|campanha)s?\\b.*") ? change(op, (t.group(1) + " " + (t.group(2) == null ? "" : t.group(2))).trim()) : null;
    }
    private static boolean scheduled(String noun) { return Text.is(noun, ".*" + SET + "|agendamento"); }
    private static Act reason(String q) { return q.isEmpty() ? new Act("agendadas", "ver", "motivo") : new Act("agendadas", "ver", "motivo", "qual", q); }
    private static Act change(String op, String q) { return q.isEmpty() ? new Act("agendada_mudar", "op", op) : new Act("agendada_mudar", "op", op, "qual", q); }
    /** "a 2", "número 2", "a segunda", "a das 9h", "todas": an answer to "qual delas?". */
    private String chosen(String k) {
        String s = k.replaceFirst("^(?:e )?(?:a |o |as |os )?(?:numero |opcao )?", "");
        if (Text.is(s, "tod[ao]s(?: elas)?|as duas|duas|ambas")) return offeredOp.equals("motivo") ? null : "#todas"; if (Text.is(s, "ultima") && !offered.isEmpty()) return "#" + offered.get(offered.size() - 1);
        int i = Text.is(s, "\\d{1,2}") ? Integer.parseInt(s) - 1 : ORDER.indexOf(s); if (i >= 0) return i < offered.size() ? "#" + offered.get(i) : null;
        return Text.is(s, CLOCK) || Text.is(s, "de .{3,40}") ? s : null;
    }

    /* ---- answering ---- */
    @Override public String run(Act a) throws Exception {
        List<Map<String,Object>> all = new ArrayList<>(book.items()); if (all.isEmpty()) return a.tool.equals("agendadas") && a.arg("ver").isEmpty() ? "Você não tem ações agendadas. Diga, por exemplo: toda segunda às 9h, leia os recados." : "SEM_DADOS: Você não tem ações agendadas.";
        LocalDateTime now = env.now(); long ms = Missed.millis(now, zone);
        if (a.tool.equals("agendadas") && a.arg("ver").isEmpty() && a.arg("qual").isEmpty()) return list(all);
        String op = a.tool.equals("agendadas") ? "motivo" : Text.fold(a.arg("op")); if (!Text.is(op, "motivo|pausar|retomar|cancelar")) return "SEM_DADOS: Posso pausar, retomar ou cancelar.";
        String q = a.arg("qual"); boolean every = Text.is(q, "#?todas"); List<Map<String,Object>> l = q.equals("#todas") ? offered(all, op) : every ? all : pick(all, q);
        if (l.isEmpty()) return "SEM_DADOS: Não achei ação agendada com \"" + q + "\". " + list(all);
        if (!every && q.isEmpty() && l.size() > 1) { // nothing said about which: only those the order makes sense for
            List<Map<String,Object>> fit = new ArrayList<>(); for (Map<String,Object> x : l) if (op.equals("cancelar") || op.equals("pausar") && Missed.enabled(x) || op.equals("retomar") && !Missed.enabled(x) || op.equals("motivo") && Json.num(x.get("missed")) > 0) fit.add(x);
            if (fit.isEmpty()) return op.equals("motivo") ? "Nenhuma ação agendada deixou de rodar, pelo que está registrado." : "SEM_DADOS: " + (op.equals("pausar") ? "Todas já estão pausadas." : "Nenhuma está pausada."); l = fit;
            if (op.equals("motivo")) { StringBuilder b = new StringBuilder(); for (Map<String,Object> x : l.subList(0, Math.min(5, l.size()))) b.append(b.length() == 0 ? "" : " ").append(Speakable.cap(name(x))).append(". ").append(Missed.why(x, ms, zone)); return b.toString(); } }
        if (!every && l.size() > 1) return which(l, op);
        offeredAt = -1; if (op.equals("motivo")) return Speakable.cap(name(l.get(0))) + ". " + Missed.why(l.get(0), ms, zone);
        if (op.equals("cancelar")) {
            if (!env.confirm(l.size() == 1 ? "Cancelar a ação agendada " + name(l.get(0)) + "? Ela será apagada." : "Apagar " + l.size() + " ações agendadas: " + names(l) + "?")) return "SEM_DADOS: Mantive. Nada foi cancelado.";
            for (Map<String,Object> x : l) { String no = book.delete(Json.str(x.get("id"))); if (!no.isEmpty()) return "SEM_DADOS: Não consegui cancelar " + name(x) + ": " + no; } return l.size() == 1 ? "Cancelei a ação " + name(l.get(0)) + "." : "Cancelei " + l.size() + " ações agendadas."; }
        boolean on = op.equals("retomar"); List<String> did = new ArrayList<>(), no = new ArrayList<>();
        for (Map<String,Object> x : l) { if (Missed.enabled(x) == on) { no.add(name(x) + (on ? " já está ligada" : " já está pausada")); continue; } String e = book.enable(Json.str(x.get("id")), on); if (e.isEmpty()) did.add(name(x)); else no.add(name(x) + ": " + e); }
        String bad = no.isEmpty() ? "" : Speakable.cap(String.join("; ", no)).replaceAll("[.]+$", "") + "."; if (did.isEmpty()) return "SEM_DADOS: " + bad;
        return (on ? "Retomei " : "Pausei ") + Repeat.and(did) + "." + (on ? "" : " Para voltar, diga: retome a ação agendada.") + (bad.isEmpty() ? "" : " " + bad);
    }
    private List<Map<String,Object>> offered(List<Map<String,Object>> all, String op) { if (offeredAt < 0 || env.clock() - offeredAt >= 120_000 || !op.equals(offeredOp)) return all; List<Map<String,Object>> l = new ArrayList<>(); for (Map<String,Object> x : all) if (offered.contains(Json.str(x.get("id")))) l.add(x); return l; }
    private String which(List<Map<String,Object>> l, String op) {
        List<String> ids = new ArrayList<>(); StringBuilder b = new StringBuilder("SEM_DADOS: Qual delas?"); for (Map<String,Object> x : l.subList(0, Math.min(6, l.size()))) { ids.add(Json.str(x.get("id"))); b.append(" Número ").append(ids.size()).append(": ").append(name(x)).append('.'); }
        offered = ids; offeredOp = op; offeredAt = env.clock(); return b.append(" Diga o número. Ainda não mudei nada.").toString();
    }
    /** Actions that fit the time, the day and the words said. Everything said has to fit; nothing is chosen by guess. */
    static List<Map<String,Object>> pick(List<Map<String,Object>> all, String said) {
        List<Map<String,Object>> l = new ArrayList<>(all); if (said.startsWith("#")) { l.removeIf(x -> !said.equals("#" + Json.str(x.get("id")))); return l; }
        String q = " " + Text.key(said) + " "; Matcher m = Text.re(" (?:(?:d?[ao]s?|de) )?(\\d{1,2})(?:[:h](\\d{2})?|(?= horas?| da (?:manha|tarde|noite)|\\s*$))(?: horas?)?(?: da (manha|tarde|noite))? ").matcher(q);
        if (m.find()) { int h = Integer.parseInt(m.group(1)); if (m.group(3) != null && !m.group(3).equals("manha") && h < 12) h += 12; String min = m.group(2); List<Map<String,Object>> hit = at(l, h, min == null ? "00" : min); if (hit.isEmpty() && min == null) hit = at(l, h, ""); if (hit.isEmpty() && m.group(3) == null && h < 12) hit = at(l, h + 12, min == null ? "00" : min); l = hit; q = q.substring(0, m.start()) + " " + q.substring(m.end()); }
        Matcher r = Text.re(" (?:de |d[ao]s? )?(" + Repeat.WEEKEND + "|" + Repeat.MONTH + "|" + Repeat.WEEK + "|" + Repeat.DAILY + "|" + Repeat.WORKDAYS + "|" + Repeat.SOME + ") ").matcher(q);
        if (r.find()) { String v = Repeat.parse(r.group(1)); if (!v.isEmpty()) { l.removeIf(x -> !within(v, Repeat.parse(Json.str(x.get("repeat"))))); q = q.substring(0, r.start()) + " " + q.substring(r.end()); } }
        for (String w : q.trim().split(" ")) { if (w.length() < 3 || Text.is(w, "que|das|dos|com|para|pra|uma|hoje|ontem|acao|acoes|agendad[ao]s?|programad[ao]s?|horas?|chamad[ao]|hora|dia|pausad[ao]s?|ligad[ao]s?")) continue; l.removeIf(x -> { for (String y : Text.key(Json.str(x.get("text"))).split(" ")) if (y.equals(w) || w.length() > 4 && (Text.distance(w, y, 1) <= 1 || y.length() > 4 && y.startsWith(w.substring(0, 5)))) return false; return true; }); }
        return l;
    }
    private static boolean within(String v, String saved) { if (v.equals(saved)) return true; if (v.startsWith("week:") && saved.startsWith("week:")) return Arrays.asList(saved.substring(5).split(",")).containsAll(Arrays.asList(v.substring(5).split(","))); return v.startsWith("month:") && saved.startsWith("month:") && Arrays.asList(saved.substring(6).split(",")).containsAll(Arrays.asList(v.substring(6).split(","))); }
    private static List<Map<String,Object>> at(List<Map<String,Object>> l, int h, String min) { String p = String.format(java.util.Locale.ROOT, "%02d:%s", h, min); List<Map<String,Object>> o = new ArrayList<>(); for (Map<String,Object> x : l) if (Json.str(x.get("time")).startsWith(p)) o.add(x); return o; }
    /** "das 7h, todo dia: leia os recados". */
    static String name(Map<String,Object> x) { String t = Json.str(x.get("text")).trim().replaceAll("[.\\s]+$", ""), v = Repeat.parse(Json.str(x.get("repeat"))), d = Json.str(x.get("date")); return "das " + Repeat.hour(Json.str(x.get("time"))) + ", " + (v.equals("once") ? "uma vez" + (d.length() == 10 ? " em " + d.substring(8) + "/" + d.substring(5, 7) : "") : Repeat.words(v)) + ": " + (t.length() > 90 ? t.substring(0, 90) + "…" : t); }
    private static String names(List<Map<String,Object>> l) { List<String> n = new ArrayList<>(); for (Map<String,Object> x : l) { if (n.size() == 6) { n.add("e mais " + (l.size() - 6)); break; } n.add(name(x)); } return String.join("; ", n); }
    private static String list(List<Map<String,Object>> all) {
        List<Map<String,Object>> l = new ArrayList<>(all); l.sort((x, y) -> Json.str(x.get("time")).compareTo(Json.str(y.get("time")))); int lost = 0, off = 0; for (Map<String,Object> x : l) { if (!Missed.enabled(x)) off++; if (Json.num(x.get("missed")) > Json.num(x.get("ran"))) lost++; }
        StringBuilder b = new StringBuilder(l.size() == 1 ? "Você tem uma ação agendada: " : "Você tem " + l.size() + " ações agendadas" + (off == 0 ? "" : off == l.size() ? ", todas pausadas" : ", " + off + (off == 1 ? " pausada" : " pausadas")) + ". "); int n = 0;
        for (Map<String,Object> x : l) { if (n == 8) { b.append("E mais ").append(l.size() - 8).append(". "); break; } n++; String s = name(x); b.append(l.size() == 1 ? s : Speakable.cap(s)).append(Missed.enabled(x) ? "" : " (pausada)").append(". "); }
        return b.append(lost == 0 ? "" : lost == 1 ? "Uma delas não rodou da última vez; pergunte por quê." : lost + " não rodaram da última vez; pergunte por quê.").toString().trim();
    }
    private static final class Speakable { static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); } }
    /* Nothing here is learned from a model. */
    @Override public boolean owns(Map<String,Object> g) { return false; } @Override public boolean solved(Map<String,Object> g) { return false; } @Override public String lesson(Map<String,Object> g) { return ""; } @Override public String study(Map<String,Object> g, String a) { return ""; }
}
