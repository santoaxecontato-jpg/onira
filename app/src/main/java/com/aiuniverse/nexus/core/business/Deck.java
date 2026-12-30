package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Presentation of one company: a list of screens and, on each, the sentences ONIRA says and what lights up while she says them.
 *  A screen without data does not exist: the presentation shrinks and tells, at the end, what was left out. */
final class Deck {
    /** model | name | indicators, up to six | screens in order */
    static final String[][] MODELS = {
        {"executivo", "Resumo executivo", "receita_liquida,pedidos_validos,ticket_medio,margem_contribuicao_pct,roas,lucro_liquido_calc", "cartoes,evolucao,comparacao,diagnostico,plano,metas"},
        {"mensal", "Relatório mensal", "receita_bruta,receita_liquida,pedidos_validos,ticket_medio,margem_contribuicao_pct,investimento_ads", "cartoes,comparacao,evolucao,canais,produtos,campanhas,custos,metas,diagnostico,plano"},
        {"comercial", "Vendas", "receita_liquida,pedidos_validos,ticket_medio,conversao,recompra,cancelamento", "cartoes,evolucao,canais,produtos,funil,metas,plano"},
        {"campanha", "Campanhas de anúncio", "investimento_ads,roas,cpa,ctr,cpc,conversao", "cartoes,campanhas,funil,plano"},
        {"financeiro", "Financeiro gerencial", "receita_liquida,margem_bruta,margem_contribuicao_pct,lucro_liquido_calc,ponto_equilibrio,fluxo_caixa", "cartoes,comparacao,custos,caixa,metas"},
        {"comparacao", "Comparação de períodos", "receita_liquida,pedidos_validos,ticket_medio,margem_contribuicao_pct,roas,conversao", "comparacao,evolucao,canais"},
        {"plano", "Plano de ação", "", "plano,metas,agenda"},
        {"diagnostico", "Diagnóstico", "", "diagnostico,plano,comparacao"}};
    private static final Map<String,String> NAMES = new LinkedHashMap<>(); static { String[][] n = {{"cartoes", "Indicadores"}, {"evolucao", "Evolução das vendas"}, {"comparacao", "Comparação de períodos"}, {"funil", "Funil de compra"}, {"metas", "Metas"}, {"custos", "Custos"}, {"canais", "Canais de venda"}, {"produtos", "Produtos"}, {"campanhas", "Campanhas"}, {"caixa", "Entradas e saídas"}, {"diagnostico", "Diagnóstico"}, {"plano", "Plano de ação"}, {"agenda", "Calendário"}}; for (String[] x : n) NAMES.put(x[0], x[1]); }
    private final Company c; private final View w; private final Board b; private final String[] model; private final String who; private final boolean open; private final LocalDate today; private final List<Object> out = new ArrayList<>(); private String why = "";

    Deck(Company c, String model, String who, Map<String,Object> f, LocalDate today, Map<String,Object> learned) {
        this.c = c; this.today = today; String[] m = MODELS[0]; for (String[] x : MODELS) if (x[0].equals(model)) m = x; this.model = m; this.who = who.matches("gestor|cliente") ? who : "dono"; open = this.who.equals("cliente");
        Map<String,Object> q = new LinkedHashMap<>(f); if (m[0].equals("mensal")) { q.put("periodo", "mes_passado"); q.remove("de"); q.remove("ate"); } w = new View(c, q, today); b = new Board(c, w, today, learned); }
    private static Map<String,Object> m(Object... kv) { Map<String,Object> m = new LinkedHashMap<>(); for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]); return m; }
    /** One sentence and what it points to. "" points to the screen as a whole. */
    private static Map<String,Object> say(String text, String target) { return m("t", text, "alvo", target); }
    /** The bank shows salaries and withdrawals, so only the owner sees it; a client sees nothing of the house. */
    private boolean may(String id) { return open ? !Board.inside(id) && !id.matches("custos|caixa") : who.equals("dono") || !id.matches("caixa|fluxo_caixa"); }

    Map<String,Object> build() {
        List<Object> left = new ArrayList<>(); for (String s : model[3].split(",")) { if (!may(s)) continue; why = ""; Map<String,Object> t = screen(s); if (t != null) { t.put("id", s); t.putIfAbsent("titulo", NAMES.get(s)); out.add(t); } else left.add(m("nome", NAMES.get(s), "porque", why)); }
        List<Object> all = new ArrayList<>(); int n = out.size(); all.add(cover(n)); all.addAll(out); if (!left.isEmpty()) all.add(missing(left, n));
        Map<String,Object> o = m("empresa", c.id, "nome", c.name(), "modelo", model[0], "modelo_nome", model[1], "publico", who, "periodo", b.span(), "filtro", w.filter, "gerado", today.toString(), "telas", all); if (open) o.put("reserva", "Versão para cliente: custo, margem, lucro, caixa e metas internas ficam fora."); else if (who.equals("gestor")) o.put("reserva", "Versão para gestor: o extrato do banco e o saldo ficam fora."); return o;
    }
    private String filter() { List<String> l = new ArrayList<>(); if (!w.channel.isEmpty()) l.add("canal " + w.channel); if (!w.product.isEmpty()) { Map<String,Object> p = c.entity("produtos", w.product); l.add("produto " + (p == null || Json.str(p.get("nome")).isEmpty() ? w.product : Json.str(p.get("nome")))); } if (!w.campaign.isEmpty()) { Map<String,Object> p = c.entity("campanhas", w.campaign); l.add("campanha " + (p == null ? w.campaign : Json.str(p.get("nome")))); } return String.join(", ", l); }
    private Map<String,Object> cover(int n) { String f = filter(); Map<String,Object> o = m("id", "capa", "tipo", "capa", "titulo", c.name(), "subtitulo", model[1], "periodo", b.span(), "falas", Arrays.asList(say(c.name() + ". " + model[1] + ", " + b.span() + "." + (f.isEmpty() ? "" : " Só " + f + ".") + (n == 0 ? " Ainda não há dados para apresentar." : ""), "")));  if (!f.isEmpty()) o.put("recorte", f); return o; }
    private Map<String,Object> missing(List<Object> l, int n) { List<String> names = new ArrayList<>(); for (Object x : l) names.add(Json.str(Json.map(x).get("nome")).toLowerCase(java.util.Locale.ROOT)); return m("id", "fora", "tipo", "fora", "titulo", n == 0 ? "O que falta para apresentar" : "O que ficou de fora, por falta de dado", "itens", l, "falas", Arrays.asList(say((l.size() == 1 ? "Ficou de fora, por falta de dado: " : "Ficaram de fora, por falta de dado: ") + String.join(", ", names) + ".", ""))); }

    private Map<String,Object> screen(String s) {
        switch (s) {
            case "cartoes": return cards();
            case "evolucao": case "comparacao": case "funil": case "metas": case "custos": case "canais": return chart(s);
            case "campanhas": return campaigns();
            case "produtos": { List<Object> l = w.top(6), t = new ArrayList<>(); if (l.isEmpty()) { why = "Os pedidos não trazem a lista de produtos deste período."; return null; } for (Object x : l) { Map<String,Object> p = new LinkedHashMap<>(Json.map(x)); if (open) p.remove("sobra"); t.add(p); } Map<String,Object> a = Json.map(t.get(0)); return m("tipo", "produtos", "titulo", "O que mais vendeu?", "itens", t, "falas", Arrays.asList(say(a.get("nome") + " foi o que mais vendeu: " + a.get("receita") + ", em " + a.get("vendidos") + " unidades.", "0"))); }
            case "caixa": { Map<String,Object> x = w.filter.get("canal").equals("") && w.product.isEmpty() && w.campaign.isEmpty() ? Cash.view(c, w.from, w.to) : null; if (x == null || Json.list(x.get("entradas")).isEmpty() && Json.list(x.get("saidas")).isEmpty()) { why = "Falta o extrato do banco deste período."; return null; } return m("tipo", "caixa", "titulo", "O que entrou e saiu do banco?", "resumo", x.get("resumo"), "entradas", x.get("entradas"), "saidas", x.get("saidas"), "notas", x.get("notas"), "falas", Arrays.asList(say(Json.str(x.get("resumo")), ""))); }
            case "diagnostico": return diagnosis();
            case "plano": { Map<String,Object> d = b.diagnosis(open); List<Object> l = Json.list(d.get("fazer")); if (l.isEmpty()) { why = "Nada com prova suficiente nos dados para virar ação."; return null; } List<Object> t = new ArrayList<>(); t.add(say(l.size() == 1 ? "Uma ação para agora." : "Prioridades, em ordem.", "")); for (Object x : l) { Map<String,Object> a = Json.map(x); t.add(say(Json.str(a.get("titulo")) + ", até " + Calc.day(Json.str(a.get("ate"))) + ". Motivo: " + Board.low(Json.str(a.get("porque"))) + ".", "acao" + a.get("ordem"))); } return m("tipo", "plano", "titulo", "O que fazer primeiro?", "itens", l, "falas", t); }
            case "agenda": { List<Object> l = new ArrayList<>(); for (Map<String,Object> e : c.entities("calendario")) if (Json.str(e.get("fim")).compareTo(today.toString()) >= 0) l.add(m("nome", Json.str(e.get("nome")), "inicio", Json.str(e.get("inicio")), "fim", Json.str(e.get("fim")))); if (l.isEmpty()) { why = "Não há campanha marcada daqui para a frente."; return null; } l.sort((x, y) -> Json.str(Json.map(x).get("inicio")).compareTo(Json.str(Json.map(y).get("inicio")))); if (l.size() > 6) l = new ArrayList<>(l.subList(0, 6)); Map<String,Object> a = Json.map(l.get(0)); return m("tipo", "agenda", "titulo", "O que vem no calendário?", "itens", l, "falas", Arrays.asList(say("No calendário: " + a.get("nome") + ", de " + Calc.day(Json.str(a.get("inicio"))) + " a " + Calc.day(Json.str(a.get("fim"))) + (l.size() > 1 ? ", e mais " + (l.size() - 1) : "") + ".", "0"))); }
            default: return null;
        }
    }
    private Map<String,Object> cards() {
        List<Object> l = new ArrayList<>(), t = new ArrayList<>(); List<String> miss = new ArrayList<>(); for (String i : model[2].split(",")) { if (!may(i)) continue; Map<String,Object> x = b.card(i); if (x.get("valor") == null) { miss.add(Json.str(x.get("nome"))); continue; }
            Map<String,Object> y = new LinkedHashMap<>(); for (String k : new String[]{"id", "nome", "estado", "valor", "periodo", "fonte", "atribuida", "mudou", "bom", "comparacao", "sem_comparacao", "aviso"}) if (x.get(k) != null) y.put(k, x.get(k)); l.add(y); t.add(say(spoken(y), i)); }
        if (l.isEmpty()) { why = "Faltam: " + String.join(", ", miss) + "."; return null; } Map<String,Object> o = m("tipo", "cartoes", "titulo", "Como estão os números?", "cartoes", l, "falas", t); if (!miss.isEmpty()) o.put("faltam", miss); return o;
    }
    /** What the ear needs: how sure it is comes before the number, and what a platform claims is said as a claim. */
    static String spoken(Map<String,Object> x) { String st = Json.str(x.get("estado")), v = x.get("nome") + (x.get("atribuida") != null ? ", pelo que a plataforma de anúncios informa" : st.equals(Board.GUESS) ? ", número estimado" : st.equals(Board.OLD) ? ", dado desatualizado" : "") + ": " + x.get("valor"); Map<String,Object> k = Json.map(x.get("comparacao")); double p = Calc.d(k.get("pct")); return v + (k.isEmpty() ? "" : Math.abs(p) < 1 ? ", estável" : ", " + Calc.num(Math.abs(p), 0) + "% " + (p > 0 ? "acima" : "abaixo") + " do período anterior") + "."; }
    private Map<String,Object> chart(String id) {
        Map<String,Object> g; if (id.equals("comparacao")) { List<String> l = new ArrayList<>(); for (String i : (model[2].isEmpty() ? MODELS[0][2] : model[2]).split(",")) if (may(i)) l.add(i); g = b.comparison(l.toArray(new String[0])); } else g = id.equals("metas") ? b.goals(open) : b.chart(id);
        if (g.get("falta") != null) { why = "Falta " + g.get("falta") + "."; return null; } List<Object> t = new ArrayList<>(); String st = Json.str(g.get("estado")); t.add(say((st.equals(Board.GUESS) ? "Com números estimados. " : st.equals(Board.OLD) ? "Atenção, dado desatualizado. " : "") + g.get("resposta"), id.equals("funil") && g.get("pior") != null ? Json.str(Json.map(Json.list(g.get("etapas")).get(((Number) g.get("pior")).intValue())).get("id")) : id.matches("custos|canais") ? "0" : ""));
        if (id.equals("comparacao")) { int n = 0; for (Object x : Json.list(g.get("itens"))) { Map<String,Object> i = Json.map(x); if (Json.str(i.get("bom")).isEmpty() || n++ >= 4) continue; t.add(say(i.get("nome") + ": de " + i.get("antes") + " para " + i.get("agora") + ".", Json.str(i.get("id")))); } }
        return m("tipo", "grafico", "titulo", g.get("pergunta"), "grafico", g, "falas", t);
    }
    private Map<String,Object> campaigns() {
        List<Object> l = b.campaigns(open); l.removeIf(x -> !(Calc.d(Json.map(x).get("n")) > 0)); if (l.isEmpty()) { why = "Nenhuma campanha com gasto registrado."; return null; } if (l.size() > 7) l = new ArrayList<>(l.subList(0, 7)); List<Object> t = new ArrayList<>(); Map<String,Object> a = Json.map(l.get(0)); t.add(say("A maior verba está em " + a.get("nome") + ": " + a.get("gasto") + ". A plataforma atribui a ela " + a.get("atribuida") + ", o que não é venda confirmada.", "0"));
        if (!open) for (int i = 0; i < l.size(); i++) { Map<String,Object> x = Json.map(l.get(i)); if ("perda".equals(x.get("estado"))) { t.add(say(x.get("nome") + " não se paga: " + x.get("porque") + ".", String.valueOf(i))); break; } } return m("tipo", "campanhas", "titulo", open ? "O que cada campanha trouxe?" : "Cada campanha se paga?", "itens", l, "nota", "Total informado por cada plataforma, sem recorte de período. " + Board.CLAIM, "falas", t);
    }
    private Map<String,Object> diagnosis() {
        Map<String,Object> d = b.diagnosis(open); if ("sem dado".equals(d.get("situacao"))) { why = "Faltam dados de dois períodos para comparar."; return null; } List<Object> t = new ArrayList<>(); Map<String,Object> y = Json.map(d.get("causa")), i = Json.map(d.get("impacto")); t.add(say(Json.str(d.get("o_que")), "o_que"));
        if (y.get("texto") != null && Json.str(y.get("estado")).matches("hipótese|confirmada")) t.add(say(("hipótese".equals(y.get("estado")) ? "Causa provável, ainda uma hipótese: " : "Causa confirmada: ") + Board.low(Json.str(y.get("texto"))) + ".", "causa")); if (!Board.NONE.equals(i.get("estado"))) t.add(say("Impacto: " + Board.low(Json.str(i.get("texto"))), "impacto")); if (!Json.list(d.get("fazer")).isEmpty()) t.add(say(d.get("prioridade") + ".", "prioridade"));
        return m("tipo", "diagnostico", "titulo", "O que está acontecendo?", "diagnostico", d, "falas", t);
    }
}
