package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Runs a plan step by step and leaves one receipt for each. A step that fails does not hide the others. */
public final class Runner {
    public static final class Result {
        public final List<Receipt> receipts = new ArrayList<>(); /** Words left for a model, after the native part. */ public String forAi = ""; public String text = ""; public boolean cancelled;
        public boolean ok() { if (cancelled) return false; for (Receipt r : receipts) if (!r.state.done() && r.state != Receipt.State.PULADO) return false; return true; }
        private static final java.util.List<String> PRIVATE = java.util.Arrays.asList("agenda_listar", "compromisso", "ler_painel", "relatorio_dia", "dicas", "projetos", "lembrar", "tarefa_criar", "claude_status", "capacidades", "agendadas", "agendada_mudar", "noticias_painel", "tarefas_recomendadas", "tarefa_recomendada", "comando_listar", "anotacoes");
        /** What was done, for a model that continues the request. */
        public String done() { StringBuilder b = new StringBuilder(); for (Receipt r : receipts) b.append("- ").append(r.act.said).append(": ").append(r.state).append(". ").append((PRIVATE.contains(r.act.tool) || ToolBook.get(r.act.tool) != null && ToolBook.get(r.act.tool).area.equals("Negócios")) ? "(já dito à pessoa; dado pessoal não enviado)" : r.text).append('\n'); return b.toString(); }
    }
    static final java.util.Map<String,String> PERMISSION = new java.util.HashMap<>();
    static { PERMISSION.put("brilho", "\"Alterar ajustes do sistema\", em Ajustes › Permissões do NEXUS"); PERMISSION.put("agenda", "\"Agenda\", em Ajustes › Permissões"); PERMISSION.put("arquivos", "\"Arquivos\", em Ajustes › Permissões"); PERMISSION.put("controle_tela", "\"Controlar a tela\", em Ajustes › Permissões"); PERMISSION.put("computador", "o pareamento com o computador, em Ajustes"); }

    private final Env env; private final Guardian guard; private final Health health; private volatile boolean stop; /** Answers about NEXUS itself never leave the core. */ Abilities self; java.util.List<Specialty> fields = new java.util.concurrent.CopyOnWriteArrayList<>();
    private Specialty owner(String tool) { for (Specialty f : fields) for (String l : f.tools()) if (l.startsWith(tool + "|")) return f; return null; }
    final java.util.Set<String> doubts = new java.util.HashSet<>();
    Runner(Env e, Guardian g, Health h) { env = e; guard = g; health = h; }
    void stop() { stop = true; }

    Result run(List<Act> plan) throws InterruptedException {
        Result out = new Result(); stop = false;
        if (guard.twice(plan)) { out.text = "Esse mesmo pedido acabou de ser feito. Não repeti."; return out; }
        for (int i = 0; i < plan.size(); i++) {
            Act a = plan.get(i); if (a.tool.equals(Act.AI)) { out.forAi = a.arg("texto"); continue; }
            if (stop || Thread.interrupted()) { stop = true; for (int k = i; k < plan.size(); k++) { Receipt r = new Receipt(plan.get(k)); r.state = Receipt.State.CANCELADO; out.receipts.add(r); } out.cancelled = true; break; }
            int j = i; while (j < plan.size() && side(plan.get(j))) j++;
            if (j - i > 1) { out.receipts.addAll(together(plan.subList(i, j))); i = j - 1; continue; }
            if (plan.size() > 1) env.progress((i + 1) + " de " + plan.size() + ": " + label(a)); else env.progress(label(a));
            out.receipts.add(step(a));
        }
        out.text = report(out); return out;
    }
    private static boolean side(Act a) { ToolBook.Tool t = ToolBook.get(a.tool); return t != null && t.parallel && t.risk == 0 && a.when == null; }
    /** Reading several independent facts at once. Order of the answers stays the order of the request. */
    private List<Receipt> together(List<Act> l) throws InterruptedException {
        ExecutorService x = Executors.newFixedThreadPool(Math.min(3, l.size())); List<Future<Receipt>> f = new ArrayList<>(); List<Receipt> r = new ArrayList<>();
        try { for (Act a : l) f.add(x.submit((Callable<Receipt>) () -> step(a))); for (int i = 0; i < f.size(); i++) try { r.add(f.get(i).get()); } catch (ExecutionException e) { Receipt q = new Receipt(l.get(i)); q.state = Receipt.State.FALHOU; q.text = "Falhou: " + e.getCause(); r.add(q); } return r; }
        finally { x.shutdownNow(); }
    }
    static String label(Act a) { return a.said.isEmpty() ? ToolBook.get(a.tool) == null ? a.tool : ToolBook.get(a.tool).about : a.said; }

    private static final java.util.Random LUCK = new java.util.Random();
    private Receipt step(Act asked) throws InterruptedException {
        long t0 = env.clock(); Receipt r = new Receipt(asked); ToolBook.Tool t = ToolBook.get(asked.tool);
        try {
            String bad = ToolBook.check(asked); if (!bad.isEmpty()) { r.state = Receipt.State.FALHOU; r.text = bad; return r; }
            if (asked.when != null) { Boolean yes = asked.when.test(env); if (yes == null) { r.state = Receipt.State.PULADO; r.text = "Não consegui verificar se " + asked.when.words() + ", então não fiz: " + label(asked) + "."; return r; }
                if (!yes) { r.state = Receipt.State.PULADO; r.text = "Não precisei: " + label(asked) + " só valia se " + asked.when.words() + "."; return r; } }
            for (String p : t.needs) if (!env.allowed(p)) { r.state = Receipt.State.SEM_PERMISSAO; r.text = "Para " + goal(asked) + ", ative " + PERMISSION.getOrDefault(p, p) + "."; return r; }
            if (t.network && "0".equals(env.probe("rede"))) { r.state = Receipt.State.FALHOU; r.text = "Para " + goal(asked) + " preciso de internet, e o tablet está sem conexão."; return r; } // no wait for a timeout
            Act a = ready(asked, r);
            if (ToolBook.oneOf(a.tool, "compromisso", "alarme")) for (String w : (" " + Text.key(a.said) + " ").trim().split(" ")) if (doubts.contains(w) || doubts.contains(w.replaceAll("[^a-z0-9]", ""))) { // a day or a name heard with doubt is never written silently
                if (!env.confirm("Ouvi: \"" + a.said + "\". " + heard(a) + " Está certo?")) { r.state = Receipt.State.NEGADO; r.text = "Não criei. Diga de novo, por favor."; return r; } break; }
            if (t.confirm.equals("nucleo")) { String q = question(a); if (!q.isEmpty() && !env.confirm(q)) { r.state = Receipt.State.NEGADO; r.text = "Não criei: " + a.arg("titulo") + "."; return r; } }
            for (r.tries = 1; ; r.tries++) {
                if (a.tool.equals("capacidades") && self != null) { r.text = self.answer(a.arg("pergunta")); r.state = Receipt.State.CONFERIDO; r.evidence = "contratos e estado lidos agora"; return r; }
                if (a.tool.equals("conversa")) { String v = Conversa.answer(a.arg("pedido"), env, LUCK); boolean no = v.startsWith("SEM_DADOS: "); r.text = no ? v.substring(11) : v; r.state = no ? Receipt.State.PULADO : Receipt.State.CONFERIDO; r.evidence = no ? "" : "respondido no tablet"; return r; }
                if (a.tool.equals("conta")) { String v = Conta.answer(a.arg("pedido"), env.now().toLocalDate()); boolean no = v.startsWith("SEM_DADOS: "); r.text = no ? v.substring(11) : v; r.state = no ? Receipt.State.PULADO : Receipt.State.CONFERIDO; r.evidence = no ? "" : "calculado agora"; return r; }
                Specialty field = owner(a.tool); if (field != null) { String t1; try { t1 = field.run(a); } catch (InterruptedException e) { throw e; } catch (Exception e) { r.state = Receipt.State.FALHOU; r.text = "Não consegui fazer essa análise: " + e.getMessage(); return r; } boolean none = t1.startsWith("SEM_DADOS: "); r.text = none ? t1.substring(11) : t1; r.state = none ? Receipt.State.PULADO : Receipt.State.CONFERIDO; r.evidence = none ? "faltam dados" : "calculado agora com os dados guardados";
                    if (t1.startsWith("FALHOU: ")) { r.text = t1.substring(8); r.state = Receipt.State.FALHOU; r.evidence = ""; } else if (t1.startsWith("ENVIADO: ")) { r.text = t1.substring(9); r.state = Receipt.State.ENVIADO; r.evidence = "pedido entregue; o efeito não dá para conferir por inteiro"; } return r; }
                try { r.text = env.run(a); } catch (InterruptedException e) { throw e; } catch (Exception e) { String m = e.getMessage(); r.text = m != null && m.startsWith("PERMISSAO") ? m : "Falhou: " + (m == null ? e.getClass().getSimpleName() : m); if (m != null && m.startsWith("A pessoa não autorizou")) { r.state = Receipt.State.NEGADO; r.text = "Você não autorizou: " + label(asked) + "."; return r; } }
                if (r.text == null) r.text = ""; Receipt look = new Receipt(a); look.text = r.text; look.before = r.before; guard.review(look, t); r.state = look.state; r.text = look.text; r.evidence = look.evidence;
                if (r.state != Receipt.State.FALHOU || !t.repeatable || r.tries >= 2 || t.network || r.text.startsWith("NAO_ENCONTRADO") || stop) break; // one second try, only where repeating is harmless
                env.pause(250);
            }
            return r;
        } finally { r.ms = env.clock() - t0; if (r.state != null) health.record(r, env.now()); }
    }
    private static String heard(Act a) { return a.tool.equals("alarme") ? "Alarme às " + a.arg("hora") + "." : a.arg("titulo") + ", " + a.arg("data").replaceFirst("(\\d{4})-(\\d\\d)-(\\d\\d)", "$3/$2/$1") + (a.arg("hora").isEmpty() ? "" : " às " + a.arg("hora")) + "."; }
    private static String goal(Act a) { return a.tool.equals("brilho") ? "mudar o brilho" : a.tool.equals("compromisso") ? "criar o compromisso" : Text.fold(ToolBook.get(a.tool).about.substring(0, 1)) + ToolBook.get(a.tool).about.substring(1); }
    /** "+" and "-" become a real value, so the step can be checked, repeated and undone. */
    private Act ready(Act a, Receipt r) {
        if (!a.tool.equals("brilho") && !a.tool.equals("volume")) return a;
        String n = a.arg("nivel"), now = env.probe(a.tool); r.before = now == null ? "" : now; if (n.matches("auto|manual")) { String m = env.probe("modo_brilho"); r.before = m == null ? "" : m; return a; }
        if (!n.matches("[+-]\\d*") || now == null) return a; int step = n.length() > 1 ? Integer.parseInt(n.substring(1)) : a.tool.equals("brilho") ? 20 : 15, to = Integer.parseInt(now) + (n.startsWith("+") ? step : -step);
        Act b = a.copy(); b.args.put("nivel", String.valueOf(Math.max(a.tool.equals("brilho") ? 5 : 0, Math.min(100, to)))); return b;
    }
    private String question(Act a) {
        String w = env.probe("conflito:" + a.arg("data") + "|" + a.arg("hora") + "|" + (a.arg("duracao_min").isEmpty() ? "60" : a.arg("duracao_min")));
        return w == null || w.isEmpty() ? "" : "Nesse horário você já tem \"" + w + "\". Crio \"" + a.arg("titulo") + "\" mesmo assim?";
    }
    static String report(Result o) {
        if (o.cancelled) { StringBuilder b = new StringBuilder("Parei."); for (Receipt r : o.receipts) if (r.state.done()) b.append(" Já tinha feito: ").append(end(r.text)); return b.toString(); }
        StringBuilder good = new StringBuilder(), bad = new StringBuilder();
        for (Receipt r : o.receipts) { String x = end(r.text.replaceFirst("^NAO_ENCONTRADO: n", "N").replaceFirst("^PERMISSAO: (.)", "$1")); if (x.isEmpty()) continue; StringBuilder b = r.state.done() ? good : bad; if (b.length() > 0) b.append(' '); b.append(x); }
        return (good + (good.length() > 0 && bad.length() > 0 ? " " : "") + bad).trim();
    }
    private static String end(String s) { s = s.trim(); return s.isEmpty() || ".!?…:".indexOf(s.charAt(s.length() - 1)) >= 0 ? s : s + "."; }
}
