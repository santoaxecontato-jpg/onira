package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the executive screen and the presentation show about ONE company: indicators, charts and the diagnosis in six parts.
 *  It only arranges what Calc, View, Cash and Doctor already know. A number without data says what is missing; nothing is filled in. */
final class Board {
    static final String SURE = "confirmado", GUESS = "estimado", OLD = "desatualizado", NONE = "indisponível";
    static final String CLAIM = "Receita que a plataforma de anúncio atribui a si. Não é venda confirmada e não entra em nenhuma soma.";
    /** Indicator → tree of causes that explains it. */
    private static final String[][] TREE = {{"receita_.*|pedidos_validos|conversao|cancelamento|ticket_medio|abandono_.*", "vendas_cairam"}, {"roas|cpa|cac|investimento_ads|ctr|cpc|cpm|frequencia", "anuncio_ruim"}, {"margem_.*|lucro_.*|ponto_equilibrio|roas_equilibrio", "prejuizo"}, {"fluxo_caixa|capital_giro|inadimplencia", "caixa_apertado"}, {"cobertura_estoque|giro_estoque", "estoque_parado"}, {"atraso|ocupacao", "atrasos"}, {"recompra|churn|devolucao", "clientes_nao_voltam"}};
    /** Which symptom comes first when more than one is there. */
    private static final List<String> FIRST = Arrays.asList("caixa_apertado", "vendas_cairam", "prejuizo", "anuncio_ruim", "atrasos", "clientes_nao_voltam", "estoque_parado", "crescer", "sem_foco", "sem_diferencial");
    /** Causes that are the arithmetic itself. Every other one stays a hypothesis until it is tested. */
    private static final List<String> PROVEN = Arrays.asList("margem_contribuicao < 0", "fluxo_caixa < 0", "regra:abaixo_equilibrio");

    final Company c; final View w; final Company seen; final Calc k; final Doctor d; final LocalDate today; private final Map<String,Object> learned;
    Board(Company c, View w, LocalDate today, Map<String,Object> learned) { this.c = c; this.w = w; this.today = today; this.learned = learned; seen = w == null ? c : w.seen; /* the period was chosen, so its own end is the reference: last month is not old data for who asked for last month */ k = new Calc(seen, w == null ? today : w.to, learned); d = new Doctor(seen, k, today); }

    private static Map<String,Object> m(Object... kv) { Map<String,Object> m = new LinkedHashMap<>(); for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]); return m; }
    private boolean filtered() { return w != null && !(w.channel.isEmpty() && w.product.isEmpty() && w.campaign.isEmpty()); }
    String span() { return w == null ? "" : "de " + date(w.from) + " a " + date(w.to); }
    private String date(LocalDate x) { return Calc.day(x.toString()) + (x.getYear() == today.getYear() && (w == null || w.from.getYear() == w.to.getYear()) ? "" : "/" + x.getYear()); }
    /** Does this number depend on what an ad platform says about itself? */
    boolean claimed(String id) { return claimed(id, 0); }
    private boolean claimed(String id, int depth) { if (id.matches("receita_atribuida|conversoes_ads")) return true; String f = k.formula(id); if (f.isEmpty() || depth > 4) return false; for (String n : new Formula(f).names()) if (claimed(n, depth + 1)) return true; return false; }
    String state(Calc.Out v) { return !v.ok() ? NONE : v.stale ? OLD : v.estimated || claimed(v.id) || v.note.contains("divergem") /* two sources, two numbers: neither is confirmed */ ? GUESS : SURE; }
    /** The period before is old by nature; only the certainty of its number counts. */
    private String was(Calc.Out b) { return b.estimated || claimed(b.id) ? GUESS : SURE; }
    static String worst(String a, String b) { List<String> o = Arrays.asList(SURE, GUESS, OLD, NONE); return o.indexOf(a) >= o.indexOf(b) ? a : b; }
    Calc.Out now(String id) { return w == null ? k.last(id) : k.at(id, w.from.toString(), w.to.toString()); }
    /** "" when the direction says nothing by itself. */
    String good(String id, double pct) { String b = k.better(id); return Double.isNaN(pct) || Math.abs(pct) < 1 || b.equals("contexto") || b.isEmpty() && !id.matches("receita_.*|pedidos_validos") ? "" : (pct >= 0) != b.equals("menor") ? "sim" : "nao"; }
    static String moved(double pct) { return Math.abs(pct) < 1 ? "Estável" : (pct > 0 ? "+" : "") + Calc.num(pct, 0) + "%"; }

    /* ================= indicators ================= */
    /** One indicator with its state, period, comparison and everything the expanded card shows. */
    Map<String,Object> card(String id) {
        Calc.Out v = now(id); Shelf.Card q = Shelf.get().indicators.get(id); Map<String,Object> o = m("id", id, "nome", Doctor.cap(v.name), "estado", state(v));
        if (v.ok()) { o.put("valor", Calc.say(v.v, v.unit)); o.put("periodo", Calc.span(v)); o.put("fonte", String.join(", ", v.sources)); if (claimed(id)) o.put("atribuida", CLAIM); }
        else { List<Object> miss = new ArrayList<>(v.missing); if (v.missing.isEmpty()) miss.add(v.note.isEmpty() ? "dados deste período" : v.note); o.put("falta", miss); if (w != null) o.put("periodo", span()); }
        Calc.Out b = v.ok() ? k.before(v) : null; double x = Calc.change(v, b);
        if (!Double.isNaN(x)) { o.put("mudou", moved(x)); o.put("bom", good(id, x)); o.put("comparacao", m("antes", Calc.say(b.v, b.unit), "periodo", Calc.span(b), "estado", was(b), "pct", Math.round(x * 10) / 10.0)); }
        else if (v.ok()) o.put("sem_comparacao", b != null ? "O período anterior deu zero, então não há percentual." : "Não há dado do período anterior completo.");
        if (!v.note.isEmpty()) o.put("aviso", v.note); if (q != null) { o.put("conta", Business.words(q.get("conta"))); o.put("explica", q.get("define")); o.put("le", q.get("le")); o.put("cuidado", q.get("limita")); o.put("causas", q.list("causas")); o.put("melhora", q.list("melhora")); }
        else if (Shelf.get().data.containsKey(id)) { String[] r = Shelf.get().data.get(id); o.put("explica", r[1]); o.put("conta", "Lido direto de: " + r[3]); }
        List<Object> t = trend(id); if (t.size() > 1) o.put("tendencia", t); detail(id, v, x, q, o); return o;
    }
    /** Closed months only, up to six in a row: a month still open would look like a fall. Filters do not reach the monthly numbers, so then there is no trend. */
    private List<Object> trend(String id) { List<Object> l = new ArrayList<>(); if (filtered()) return l; Calc all = new Calc(c, today, learned); YearMonth end = YearMonth.from(today).minusMonths(1); for (int i = 5; i >= 0; i--) { YearMonth y = end.minusMonths(i); Calc.Out v = all.at(id, y.atDay(1).toString(), y.atEndOfMonth().toString()); if (!v.ok()) { l.clear(); continue; } l.add(m("mes", String.format("%02d/%d", y.getMonthValue(), y.getYear()), "v", v.v, "texto", Calc.say(v.v, v.unit))); } return l; }
    static String tree(String id) { for (String[] t : TREE) if (id.matches(t[0])) return t[1]; return ""; }
    /** Causes checked in the data, one recommendation and the steps to follow it. General advice is told apart from what the data showed. */
    private void detail(String id, Calc.Out v, double change, Shelf.Card q, Map<String,Object> o) {
        Shelf.Card p = Shelf.get().problems.get(tree(id)); Doctor.Finding best = null; List<Object> l = new ArrayList<>();
        if (p != null) for (Doctor.Finding f : d.tree(p)) { if (f.type.equals("contexto")) continue; l.add(m("causa", f.cause, "situacao", f.hit == Doctor.Hit.SIM ? "aparece nos dados" : f.hit == Doctor.Hit.NAO ? "descartada" : "sem dado para verificar", "prova", f.proof)); if (best == null && f.hit == Doctor.Hit.SIM) best = f; }
        o.put("causas_vistas", l); if (!v.ok()) { o.put("recomendacao", m("texto", "Trazer o dado que falta: " + String.join(", ", strings(o.get("falta"))), "base", "dado que falta")); return; }
        boolean bad = "nao".equals(good(id, change)); List<String> tips = q == null ? new ArrayList<>() : q.list("melhora"); String text, base; if (best != null && !"sim".equals(good(id, change))) { text = Doctor.cap(best.action); base = "O que os dados mostraram: " + best.proof; } else if (!tips.isEmpty()) { text = Doctor.cap(tips.get(0)); base = "Orientação geral da biblioteca, não uma conclusão sobre esta empresa"; } else return;
        o.put("recomendacao", m("texto", text, "base", base)); List<Object> plan = new ArrayList<>(); List<String> look = q == null ? new ArrayList<>() : q.list("investiga"); if (!look.isEmpty()) plan.add(m("passo", "Conferir: " + look.get(0), "ate", day(1))); plan.add(m("passo", text, "ate", day(bad ? 3 : 7), "autorizacao", true)); plan.add(m("passo", "Medir de novo: " + v.name + ", hoje em " + Calc.say(v.v, v.unit), "ate", day(14))); o.put("plano", plan);
    }
    private String day(int n) { return today.plusDays(n).toString(); }
    static List<String> strings(Object o) { List<String> l = new ArrayList<>(); for (Object x : Json.list(o)) l.add(Json.str(x)); return l; }

    /* ================= charts: each one answers the question in its title ================= */
    static final String[] CHARTS = {"evolucao", "comparacao", "funil", "metas", "custos", "canais"};
    List<Object> charts() { List<Object> l = new ArrayList<>(); for (String x : CHARTS) l.add(chart(x)); return l; }
    Map<String,Object> chart(String id) { switch (id) { case "evolucao": return evolution(); case "comparacao": return comparison(Business.CARDS); case "funil": return funnel(); case "metas": return goals(false); case "custos": return costs(); default: return channels(); } }
    private Map<String,Object> chart(String id, String ask) { return m("id", id, "pergunta", ask, "periodo", span()); }
    private static Map<String,Object> lack(Map<String,Object> o, String what, String how) { o.put("estado", NONE); o.put("falta", what); o.put("como", how); return o; }
    private static final String SHEET = "Envie a planilha de vendas ou conecte um sistema.";

    private Map<String,Object> evolution() {
        Map<String,Object> o = chart("evolucao", "As vendas estão subindo ou caindo?"); if (w == null || !w.covers(w.from, w.to) && now("receita_pedidos_validos").v != now("receita_pedidos_validos").v) return lack(o, "pedidos por dia neste período", SHEET);
        List<Object> s = w.series(); double sum = 0, was = 0; for (Object x : s) sum += Calc.d(Json.map(x).get("v")); LocalDate b = w.from.minusDays(1), a = w.from.minusDays(w.days()); if (sum <= 0) return lack(o, "venda válida neste período", "Escolha outro período ou confira a fonte.");
        o.put("passo", w.step() == 7 ? "semana" : "dia"); o.put("pontos", s); o.put("estado", state(now("receita_pedidos_validos"))); String say = "Vendas válidas de " + Calc.money(sum);
        if (w.covers(a, b)) { double[] v = w.steps(a, b); List<Object> l = new ArrayList<>(); for (int i = 0; i < v.length; i++) { was += v[i]; l.add(m("dia", a.plusDays((long) i * w.step()).toString(), "v", Math.round(v[i] * 100) / 100.0, "texto", Calc.money(v[i]))); } if (was > 0) { o.put("antes", l); double p = (sum - was) / was * 100; say += Math.abs(p) < 1 ? ", o mesmo do período anterior" : ", " + Calc.num(Math.abs(p), 0) + "% " + (p > 0 ? "acima" : "abaixo") + " dos " + Calc.money(was) + " do período anterior"; } else say += ". O período anterior não teve venda"; }
        else say += ". Sem o período anterior completo, não comparo"; o.put("resposta", say + "."); return o;
    }
    /** @param ids which indicators may enter */
    Map<String,Object> comparison(String[] ids) {
        Map<String,Object> o = chart("comparacao", "O que mudou em relação ao período anterior?"); List<Object> l = new ArrayList<>(); String st = SURE, span = ""; int up = 0, down = 0;
        for (String i : ids) { Calc.Out v = now(i); if (!v.ok()) continue; Calc.Out b = k.before(v); double x = Calc.change(v, b); if (Double.isNaN(x)) continue; String g = good(i, x); if (g.equals("sim")) up++; if (g.equals("nao")) down++; st = worst(st, worst(state(v), was(b))); span = Calc.span(b); l.add(m("id", i, "nome", Doctor.cap(v.name), "agora", Calc.say(v.v, v.unit), "antes", Calc.say(b.v, b.unit), "pct", Math.round(x * 10) / 10.0, "mudou", moved(x), "bom", g, "estado", worst(state(v), was(b)))); }
        if (l.isEmpty()) return lack(o, "um período anterior do mesmo tamanho, completo", SHEET); o.put("itens", l); o.put("anterior", span); o.put("estado", st); o.put("resposta", up == 0 && down == 0 ? "Nada mudou de forma clara." : (up > 0 ? up + (up == 1 ? " indicador melhorou" : " indicadores melhoraram") : "Nenhum indicador melhorou") + " e " + (down > 0 ? down + (down == 1 ? " piorou" : " pioraram") : "nenhum piorou") + "."); return o;
    }
    private static final String[][] STEPS = {{"visitas", "Visitas"}, {"carrinhos", "Carrinhos"}, {"checkouts", "Checkout"}, {"pedidos_validos", "Pedidos pagos"}};
    private Map<String,Object> funnel() {
        Map<String,Object> o = chart("funil", "Em que etapa as pessoas desistem de comprar?"); if (filtered()) return lack(o, "visitas e carrinhos separados por filtro", "Limpe os filtros para ver o funil.");
        // the period chosen, or the newest one that has the steps; never steps of different periods
        List<String[]> ps = new ArrayList<>(); if (w != null) ps.add(new String[]{w.from.toString(), w.to.toString()}); ps.addAll(c.periods()); Calc all = new Calc(c, today, learned); List<Object> l = new ArrayList<>(); List<String> miss = new ArrayList<>(); String[] at = null; List<Calc.Out> got = new ArrayList<>();
        for (int i = 0; i < ps.size(); i++) { List<Calc.Out> g = new ArrayList<>(); List<String> no = new ArrayList<>(); Calc src = w != null && i == 0 ? k : all; for (String[] s : STEPS) { Calc.Out v = src.at(s[0], ps.get(i)[0], ps.get(i)[1]); if (v.ok()) g.add(v); else no.add(s[1].toLowerCase(java.util.Locale.ROOT)); } if (i == 0) miss = no; if (g.size() >= 3 && Json.str(g.get(0).id).equals("visitas") && g.get(g.size() - 1).id.equals("pedidos_validos")) { at = ps.get(i); got = g; miss = no; break; } }
        if (at == null) return lack(o, miss.isEmpty() ? "visitas, carrinhos e checkout" : String.join(", ", miss), "Esses números vêm da análise do site. Diga, por exemplo: as visitas da empresa em dezembro foram 15 mil.");
        o.put("periodo", Calc.span(got.get(0))); String st = SURE, worst = ""; double prev = Double.NaN, lost = -1; for (Calc.Out v : got) { String nm = v.id; for (String[] s : STEPS) if (s[0].equals(v.id)) nm = s[1]; st = worst(st, state(v)); Map<String,Object> r = m("id", v.id, "nome", nm, "v", v.v, "texto", Calc.num(v.v, 0), "fonte", String.join(", ", v.sources)); if (!Double.isNaN(prev)) { if (v.v > prev || prev <= 0) { o.put("aviso", "Os números das etapas não batem: há mais em " + nm.toLowerCase(java.util.Locale.ROOT) + " do que na etapa antes. Confira o rastreamento."); } else { double p = v.v / prev * 100; r.put("passa", Calc.num(p, 1) + "%"); if (100 - p > lost) { lost = 100 - p; worst = Json.str(Json.map(l.get(l.size() - 1)).get("nome")) + " para " + nm.toLowerCase(java.util.Locale.ROOT); o.put("pior", l.size()); } } } prev = v.v; l.add(r); }
        o.put("etapas", l); o.put("estado", st); if (!miss.isEmpty()) o.put("faltam", miss); o.put("resposta", lost < 0 ? "Não dá para dizer onde se perde gente." : "A maior perda é de " + worst + ": " + Calc.num(lost, 0) + "% não seguem."); return o;
    }
    Map<String,Object> goals(boolean open) {
        Map<String,Object> o = chart("metas", "Quanto falta para a meta?"); List<Object> l = new ArrayList<>(); Calc all = new Calc(c, today, learned); String st = SURE; List<String> blind = new ArrayList<>(), say = new ArrayList<>();
        for (Map<String,Object> g : c.entities("metas")) { String id = Json.str(g.get("indicador")); if (open && inside(id)) continue; double want = Calc.d(g.get("alvo")); if (!(want > 0)) continue; Calc.Out v = all.last(id); if (!v.ok()) { blind.add(all.name(id) + " (falta " + Doctor.some(new ArrayList<>(v.missing)) + ")"); continue; }
            boolean low = all.better(id).equals("menor"); String s = state(v); st = worst(st, s); boolean met = low ? v.v <= want : v.v >= want; double p = v.v / want * 100; String left = met ? (low ? "Dentro do limite" : "Meta atingida") : low ? Calc.say(v.v - want, v.unit) + " acima do limite" : "Faltam " + Calc.say(want - v.v, v.unit); l.add(m("id", id, "nome", Doctor.cap(v.name), "agora", Calc.say(v.v, v.unit), "alvo", Calc.say(want, v.unit), "ate", Json.str(g.get("ate")), "pct", Math.round(p * 10) / 10.0, "menor", low, "bateu", met, "falta", left, "periodo", Calc.span(v), "estado", s)); say.add(Doctor.cap(v.name) + " em " + Calc.say(v.v, v.unit) + ", " + Calc.span(v) + ": " + left.toLowerCase(java.util.Locale.ROOT).replace("r$", "R$")); }
        o.remove("periodo"); if (l.isEmpty()) return lack(o, blind.isEmpty() ? "uma meta com número e prazo" : String.join("; ", blind), "Diga, por exemplo: a meta da empresa é faturamento de 50 mil até 31 de janeiro."); o.put("itens", l); o.put("estado", st); if (!blind.isEmpty()) o.put("aviso", "Sem dado para: " + String.join("; ", blind) + "."); o.put("resposta", String.join(". ", say) + "."); return o;
    }
    private Map<String,Object> costs() {
        Map<String,Object> o = chart("custos", "Para onde vai o dinheiro?"); if (filtered()) return lack(o, "custos separados por filtro", "Limpe os filtros para ver os custos."); List<Object> l = new ArrayList<>(); double sum = 0; Map<String,Object> cx = w == null ? null : Cash.view(c, w.from, w.to); String st = SURE;
        if (cx != null && !Json.list(cx.get("saidas")).isEmpty()) { List<Object> out = Json.list(cx.get("saidas")); double rest = 0; for (Object x : out) sum += Calc.d(Json.map(x).get("n")); for (Object x : out) { Map<String,Object> r = Json.map(x); double v = Calc.d(r.get("n")); if (l.size() >= 6 && out.size() > 7) { rest += v; continue; } l.add(share(Json.str(r.get("nome")), v, sum)); } if (rest > 0) l.add(share("Outras saídas menores", rest, sum)); o.put("fonte", "extrato do banco"); if (!Cash.covered(c, w.from, w.to)) { st = GUESS; o.put("aviso", "O extrato não cobre todo o período: o total real pode ser maior."); } }
        else { String[] ids = {"cmv", "variaveis_sem_ads", "investimento_ads", "custos_fixos", "impostos_lucro"}; List<Calc.Out> got = new ArrayList<>(); List<String> no = new ArrayList<>(); for (String i : ids) { Calc.Out v = now(i); if (v.ok()) { got.add(v); sum += v.v; st = worst(st, state(v)); } else no.add(v.name); } if (got.size() < 2 || sum <= 0) return lack(o, "o extrato do banco ou os custos deste período", "Envie o extrato em .ofx: ele separa as saídas em categorias."); got.sort((a, b) -> Double.compare(b.v, a.v)); for (Calc.Out v : got) l.add(share(Doctor.cap(v.name), v.v, sum)); o.put("fonte", "números informados"); if (!no.isEmpty()) o.put("aviso", "Fora da conta, por falta de dado: " + String.join(", ", no) + "."); }
        o.put("itens", l); o.put("total", Calc.money(sum)); o.put("estado", st); Map<String,Object> top = Json.map(l.get(0)); o.put("resposta", top.get("nome") + " leva " + Calc.num(Calc.d(top.get("parte")), 0) + "% dos " + Calc.money(sum) + "."); return o;
    }
    private static Map<String,Object> share(String name, double v, double sum) { return m("nome", name, "v", v, "texto", Calc.money(v), "parte", Math.round(v / sum * 1000) / 10.0); }
    private Map<String,Object> channels() {
        Map<String,Object> o = chart("canais", "Qual canal vende mais?"); if (w == null || w.source == null) return lack(o, "pedidos com o canal de venda", SHEET); if (!w.channel.isEmpty()) return lack(o, "os outros canais, que o filtro escondeu", "Escolha Todos em Canal."); Map<String,double[]> a = w.channels(w.from, w.to); if (a.isEmpty() || Double.isNaN(now("receita_pedidos_validos").v)) return lack(o, "venda válida neste período", "Escolha outro período ou confira a fonte."); if (a.size() == 1 && a.containsKey("Sem canal informado")) return lack(o, "o canal de cada pedido", "Inclua a coluna Canal na planilha.");
        LocalDate y = w.from.minusDays(1), x = w.from.minusDays(w.days()); boolean cmp = w.covers(x, y); Map<String,double[]> b = cmp ? w.channels(x, y) : new LinkedHashMap<>(); List<String> ks = new ArrayList<>(a.keySet()); for (String s : b.keySet()) if (!ks.contains(s)) ks.add(s); double sum = 0; for (double[] v : a.values()) sum += v[0]; ks.sort((p, q) -> Double.compare(a.getOrDefault(q, new double[2])[0], a.getOrDefault(p, new double[2])[0])); List<Object> l = new ArrayList<>(); double rest = 0, restN = 0;
        for (String s : ks) { double[] v = a.getOrDefault(s, new double[2]), u = b.get(s); if (l.size() >= 7) { rest += v[0]; restN += v[1]; continue; } Map<String,Object> r = share(s, v[0], Math.max(0.01, sum)); r.put("pedidos", (long) v[1]); if (v[1] > 0) r.put("ticket", Calc.money(v[0] / v[1])); if (cmp) { r.put("antes", Calc.money(u == null ? 0 : u[0])); r.put("va", u == null ? 0.0 : u[0]); if (u != null && u[0] > 0) r.put("mudou", moved((v[0] - u[0]) / u[0] * 100)); } l.add(r); }
        if (rest > 0) { Map<String,Object> r = share("Outros canais", rest, sum); r.put("pedidos", (long) restN); l.add(r); } o.put("itens", l); o.put("estado", state(now("receita_pedidos_validos"))); o.put("aviso", "Canal escrito no pedido. Não é a receita que a plataforma de anúncio atribui a si."); Map<String,Object> top = Json.map(l.get(0)); o.put("resposta", top.get("nome") + " vende mais: " + top.get("texto") + ", " + Calc.num(Calc.d(top.get("parte")), 0) + "% do total."); return o;
    }
    /** Campaigns side by side, each with what its own platform claims. There is no total line on purpose. */
    List<Object> campaigns(boolean open) {
        List<Object> l = new ArrayList<>(); for (Map<String,Object> x : seen.entities("campanhas")) { Calc.Camp y = k.campaign(x); String at = Json.str(x.get("em")); Map<String,Object> r = m("nome", y.name, "gasto", Calc.money(y.spend), "atribuida", Calc.money(y.rev), "roas", Double.isNaN(y.roas) ? "" : Calc.num(y.roas, 2), "em", at, "conversoes", y.conv, "estado_dado", at.isEmpty() || at.compareTo(today.minusDays(5).toString()) < 0 ? OLD : GUESS, "n", y.spend); if (!open) { r.put("equilibrio", Double.isNaN(y.even) || Double.isInfinite(y.even) ? "" : Calc.num(y.even, 2)); r.put("estado", y.kind); r.put("porque", y.why); } l.add(r); }
        l.sort((a, b) -> Double.compare(Calc.d(Json.map(b).get("n")), Calc.d(Json.map(a).get("n")))); return l;
    }

    /* ================= one diagnosis, always in the same six parts ================= */
    /** Numbers of the house that do not belong in front of a client. */
    static boolean inside(String rule) { return rule.matches(".*(?:margem|lucro|custo|cmv|impostos|variaveis|fluxo_caixa|saldo|capital_giro|contas|inadimplencia|cobertura|estoque|equilibrio|ads_abaixo|parado|projetos|sem_meta|sem_diferencial|fonte_parada|roi|ltv|cac|payback|markup|ocupacao|capacidade|horas|hora).*"); }
    /** o_que, evidencias, causa, impacto, fazer, prioridade. @param open leaves the numbers of the house out */
    Map<String,Object> diagnosis(boolean open) {
        Shelf.Card main = null; Doctor.Finding sign = null; List<String> also = new ArrayList<>(); int checked = 0; List<String> blind = new ArrayList<>();
        for (String id : FIRST) { if (open && !id.matches("vendas_cairam|anuncio_ruim")) continue; Shelf.Card p = Shelf.get().problems.get(id); if (p == null) continue; Doctor.Finding s = d.test(new String[]{"", p.get("sintoma"), "", "contexto"}); if (s.hit == Doctor.Hit.SEM_DADO) { blind.add(p.get("nome")); continue; } checked++; if (s.hit != Doctor.Hit.SIM || id.equals("crescer") && main != null) continue; if (main == null) { main = p; sign = s; } else also.add(p.get("nome")); }
        Map<String,Object> o = new LinkedHashMap<>(); List<Object> ev = new ArrayList<>(), todo = new ArrayList<>(); List<Doctor.Finding> hits = new ArrayList<>(); List<String> no = new ArrayList<>(), un = new ArrayList<>(); java.util.Set<String> done = new java.util.HashSet<>();
        if (main != null) for (Doctor.Finding f : d.tree(main)) { if (open && inside(f.rule)) continue; if (f.hit == Doctor.Hit.SIM) hits.add(f); else if (f.hit == Doctor.Hit.NAO) no.add(f.cause); else un.add(f.cause); }
        List<Doctor.Todo> all = new ArrayList<>(); for (Doctor.Todo t : d.todo()) if (!open || !inside(t.rule)) all.add(t); Doctor.Todo direct = null; if (main == null) for (Doctor.Todo t : all) if (t.type.equals("correcao")) { direct = t; break; }
        o.put("o_que", main != null ? Doctor.cap(main.get("nome")) + ": " + sign.proof + "." : direct != null ? Doctor.cap(direct.why) + "." : checked == 0 ? "Ainda não há dados para dizer o que aconteceu." : "Nenhum problema apareceu nos dados deste período."); o.put("situacao", main != null || direct != null ? "problema" : checked == 0 ? "sem dado" : "sem problema");
        if (main != null) ev.add(sign.proof); for (Doctor.Finding f : hits) if (ev.size() < 4 && !f.proof.isEmpty() && !ev.contains(f.proof)) ev.add(f.proof); if (main == null) for (Doctor.Todo t : all) if (ev.size() < 3 && !t.why.isEmpty() && t.type.equals("correcao")) ev.add(t.why); for (int i = 0; i < ev.size(); i++) ev.set(i, Doctor.cap(Json.str(ev.get(i)))); o.put("evidencias", ev);
        Doctor.Finding first = null; for (Doctor.Finding f : hits) if (!f.type.equals("contexto")) { first = f; break; } Map<String,Object> why = new LinkedHashMap<>();
        if (first != null) { boolean sure = PROVEN.contains(first.rule); why.put("estado", sure ? "confirmada" : "hipótese"); why.put("texto", Doctor.cap(first.cause)); why.put("porque", sure ? "É a própria conta que mostra." : "Apareceu junto nos dados, mas só um teste confirma que foi isso."); if (hits.size() > 1) { List<Object> more = new ArrayList<>(); for (Doctor.Finding f : hits) if (f != first && more.size() < 3) more.add(f.cause); why.put("outras", more); } }
        else if (direct != null) { why.put("estado", "desconhecida"); why.put("texto", "Os dados mostram o fato, não o motivo dele"); }
        else { why.put("estado", "desconhecida"); why.put("texto", main != null ? "Nenhuma causa conhecida apareceu nos dados" : "Sem problema para explicar"); }
        if (!no.isEmpty()) why.put("descartadas", new ArrayList<Object>(no.subList(0, Math.min(4, no.size())))); if (!un.isEmpty()) why.put("sem_dado", new ArrayList<Object>(un.subList(0, Math.min(4, un.size())))); o.put("causa", why); o.put("impacto", impact(main, first, direct, open));
        for (Doctor.Finding f : hits) { if (f.type.equals("contexto") || todo.size() >= 3 || !done.add(f.rule)) continue; todo.add(act(f.action, f.proof, f.type, open ? Double.NaN : f.impact, f.rule, todo.size())); } for (Doctor.Todo t : all) { if (todo.size() >= 3) break; if (done.add(t.rule)) todo.add(act(t.title, t.why, t.type, open ? Double.NaN : t.impact, t.rule, todo.size())); } o.put("fazer", todo);
        o.put("prioridade", todo.isEmpty() ? "Nada com prova suficiente para mandar fazer" : Doctor.cap(Json.str(Json.map(todo.get(0)).get("tipo"))) + ": começar por " + low(Json.str(Json.map(todo.get(0)).get("titulo")))); if (!also.isEmpty() && !open) o.put("tambem", also); if (!blind.isEmpty() && !open) o.put("nao_verificado", blind);
        Doctor.Finding stop = d.test(new String[]{"", "regra:fonte_parada", "", "contexto"}); if (stop.hit == Doctor.Hit.SIM && !open) o.put("cuidado", "Há fonte parada: " + stop.proof + ". Reconecte antes de decidir com estes números."); return o;
    }
    static String low(String s) { return s.isEmpty() || s.length() > 1 && Character.isUpperCase(s.charAt(1)) ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1); }
    /** The same words of the calculation behind each number (see the rules of Doctor). */
    private static String stake(String rule, String money) { return rule.equals("regra:sem_estoque") ? "Cerca de " + money + " por semana que deixam de entrar, pela margem e pelo ritmo de venda registrados." : rule.equals("regra:ads_abaixo") ? "Cerca de " + money + " gastos sem retorno nas campanhas que não se pagam." : rule.equals("regra:abaixo_equilibrio") ? "Faltaram cerca de " + money + " de contribuição para empatar." : "Cerca de " + money + " em jogo."; }
    private Map<String,Object> impact(Shelf.Card main, Doctor.Finding f, Doctor.Todo direct, boolean open) {
        double x = open ? Double.NaN : f != null ? f.impact : direct != null ? direct.impact : Double.NaN; if (!Double.isNaN(x)) return m("estado", GUESS, "texto", stake(f != null ? f.rule : direct.rule, Calc.money(x)));
        if (main != null && main.id.matches("vendas_cairam|crescer")) { Calc.Out v = k.last("receita_liquida"), b = k.before(v); if (b != null && v.v < b.v) return m("estado", worst(state(v), was(b)), "texto", "Entraram " + Calc.money(b.v - v.v) + " a menos em receita líquida que no período anterior."); }
        return m("estado", NONE, "texto", main == null && direct == null ? "Sem problema para medir." : "Não dá para calcular com os dados atuais.");
    }
    private Map<String,Object> act(String title, String why, String type, double impact, String rule, int n) {
        String[][] how = {{"sem_estoque", "pedidos_validos"}, {"ads_abaixo", "roas"}, {"rastreio", "conversoes_ads"}, {"calendario", "receita_liquida"}, {"abaixo_equilibrio", "margem_contribuicao_pct"}, {"parado", "valor_estoque"}, {"fadiga", "ctr"}, {"preco_mudou", "pedidos_validos"}}; String r = rule.replace("regra:", "").split(" ")[0], id = rule.startsWith("regra:") ? "" : r; for (String[] h : how) if (h[0].equals(r)) id = h[1];
        Map<String,Object> o = m("ordem", n + 1, "titulo", Doctor.cap(title), "porque", Doctor.cap(why), "tipo", Doctor.TYPE.get(type), "ate", day(type.equals("correcao") ? 3 : type.equals("estrategico") ? 30 : 14)); if (!id.isEmpty()) o.put("medir", k.name(id)); if (!Double.isNaN(impact)) o.put("impacto", Calc.money(impact)); return o;
    }
}
