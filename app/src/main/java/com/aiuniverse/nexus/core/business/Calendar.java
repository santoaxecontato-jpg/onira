package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Commercial calendar: one campaign and every piece that must agree with it. */
final class Calendar {
    /** One disagreement: what, which piece, how serious (1 to 3), what to do. */
    static final class Issue { final String kind, text, fix; final int level; Issue(String k, int l, String t, String f) { kind = k; level = l; text = t; fix = f; } }
    private static LocalDate date(Object o) { try { return o == null ? null : LocalDate.parse(o.toString()); } catch (java.time.DateTimeException e) { return null; } }

    static List<Issue> check(Company c, Map<String,Object> e, LocalDate today) {
        List<Issue> l = new ArrayList<>(); String n = Json.str(e.get("nome")); LocalDate a = date(e.get("inicio")), b = date(e.get("fim")); if (a == null || b == null || b.isBefore(a)) { l.add(new Issue("periodo", 3, n + ": sem período válido", "definir início e fim")); return l; }
        double off = Calc.d(e.get("desconto")); String coupon = Text.key(Json.str(e.get("cupom"))); boolean now = !today.isBefore(a) && !today.isAfter(b), soon = today.isBefore(a) && !today.plusDays(7).isBefore(a);
        for (String k : new String[]{"objetivo","publico","oferta","meta","responsavel","encerramento"}) if ((now || soon) && Json.str(e.get(k)).isEmpty()) l.add(new Issue("faltando", 1, n + ": falta " + (k.equals("publico") ? "o público" : k.equals("meta") ? "a meta" : k.equals("oferta") ? "a oferta" : k.equals("encerramento") ? "o critério de encerramento" : "o " + k.replace("responsavel", "responsável")), "preencher antes de lançar"));
        List<Object> pieces = Json.list(e.get("pecas")); boolean traffic = false;
        for (Object x : pieces) { Map<String,Object> p = Json.map(x); String t = Json.str(p.get("tipo")), id = (t.equals("anuncio") ? "anúncio" : t) + " \"" + Json.str(p.get("nome")) + "\""; boolean live = "ativo".equals(p.get("status")); LocalDate pa = date(p.get("inicio")), pb = date(p.get("fim"));
            if (live && (today.isAfter(b) || today.isBefore(a))) l.add(new Issue("fora_periodo", 3, id + " está no ar fora do período de " + n, "tirar do ar ou ajustar a data"));
            else if (pa != null && pa.isBefore(a) || pb != null && pb.isAfter(b)) l.add(new Issue("fora_periodo", 2, id + " está programado para além do período de " + n, "alinhar as datas"));
            if (now && t.equals("banner") && !live) l.add(new Issue("banner", 2, id + " deveria estar no ar", "publicar o banner"));
            double pd = Calc.d(p.get("desconto")); if (!Double.isNaN(pd) && !Double.isNaN(off) && Math.abs(pd - off) > 0.01) l.add(new Issue("oferta", 3, id + " anuncia " + Calc.num(pd, 0) + "% e a oferta é " + Calc.num(off, 0) + "%", "corrigir a peça antes de gastar mais"));
            String pc = Text.key(Json.str(p.get("cupom"))); if (!pc.isEmpty() && !pc.equals(coupon)) l.add(new Issue("cupom", 3, id + " usa um cupom diferente do da campanha", "usar o cupom certo"));
            Map<String,Object> prices = Json.map(p.get("precos")); for (Map.Entry<String,Object> q : prices.entrySet()) { Map<String,Object> pr = c.entity("produtos", q.getKey()); if (pr == null) continue; double want = Calc.d(pr.get("preco")) * (1 - (Double.isNaN(off) ? 0 : off) / 100), got = Calc.d(q.getValue()); if (!Double.isNaN(want) && Math.abs(want - got) > 0.05) l.add(new Issue("preco", 3, id + " mostra " + Calc.money(got) + " em " + pr.get("nome") + ", mas o preço da campanha é " + Calc.money(want), "corrigir o preço da peça ou da loja")); }
            String link = Json.str(p.get("link")); if (t.matches("anuncio|email|whatsapp|post") && link.isEmpty()) l.add(new Issue("link", 2, id + " está sem link", "colocar o link")); else if (!link.isEmpty() && (!link.startsWith("https://") || "erro".equals(p.get("link_estado")) || !Json.str(e.get("pagina")).isEmpty() && !link.startsWith(Json.str(e.get("pagina"))))) l.add(new Issue("link", 3, id + " leva a um endereço diferente ou com erro", "corrigir o link"));
            if (t.equals("anuncio")) { traffic = true; if (!link.contains("utm_") && !Boolean.TRUE.equals(p.get("rastreio"))) l.add(new Issue("rastreio", 2, id + " está sem rastreamento", "colocar UTM e conferir o evento de compra")); }
            LocalDate made = date(p.get("feito_em")), chg = date(e.get("oferta_mudou_em")); if (made != null && chg != null && made.isBefore(chg)) l.add(new Issue("antigo", 2, id + " foi feito antes da última mudança da oferta", "refazer com a informação atual")); }
        LocalDate ce = date(e.get("cupom_ate")); if (!coupon.isEmpty() && ce != null && ce.isBefore(b) && (now || soon)) l.add(new Issue("cupom", 3, "o cupom de " + n + " vence antes do fim da campanha", "estender o cupom"));
        for (Object i : Json.list(e.get("produtos"))) { Map<String,Object> p = c.entity("produtos", Json.str(i)); if (p == null) { l.add(new Issue("produto", 2, "produto " + i + " de " + n + " não está no cadastro", "conferir o código")); continue; } double st = Calc.d(p.get("estoque")); if (st <= 0) l.add(new Issue("estoque", 3, p.get("nome") + " está sem estoque em " + n, "repor ou tirar da campanha")); else { double day = Calc.d(p.get("vendidos_dia")); if (day > 0 && st / day < java.time.temporal.ChronoUnit.DAYS.between(today.isAfter(a) ? today : a, b) + 1) l.add(new Issue("estoque", 2, p.get("nome") + " acaba antes do fim de " + n, "repor ou limitar a oferta")); }
            double m = Calc.contribution(p, Double.isNaN(off) ? 0 : off); if (!Double.isNaN(m) && m <= 0) l.add(new Issue("margem", 3, p.get("nome") + " dá prejuízo de " + Calc.money(-m) + " por unidade com a oferta de " + n, "reduzir o desconto ou tirar o item")); else if (Double.isNaN(m)) l.add(new Issue("margem", 1, "não dá para conferir a margem de " + p.get("nome") + " em " + n, "informar custo e taxas")); }
        if (now && !traffic && pieces.isEmpty()) l.add(new Issue("faltando", 2, n + " está no período e não tem nenhuma peça registrada", "listar banner, anúncio, posts e mensagens"));
        l.sort((x, y) -> y.level - x.level); return l;
    }
}
