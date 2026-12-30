package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Indicators of one company, always with period, source and how sure the number is. */
public final class Calc {
    public static final class Out { public double v = Double.NaN; public String id, name, unit, from = "", to = "", note = "", formula = ""; public final Set<String> missing = new LinkedHashSet<>(), sources = new LinkedHashSet<>(); public boolean estimated, stale; public boolean ok() { return !Double.isNaN(v); } }
    private final Company c; private final LocalDate today; private final Map<String,Object> learned;
    /** @param learned formulas acquired by the evolution: id → {nome, formula, unidade, melhor} */
    Calc(Company c, LocalDate today, Map<String,Object> learned) { this.c = c; this.today = today; this.learned = learned; }

    String formula(String id) { Shelf.Card k = Shelf.get().indicators.get(id); return k != null ? k.get("conta") : Json.str(Json.map(learned.get(id)).get("formula")); }
    String unit(String id) { Shelf.Card k = Shelf.get().indicators.get(id); if (k != null) return k.get("unidade"); String[] d = Shelf.get().data.get(id); return d != null ? d[2] : Json.str(Json.map(learned.get(id)).get("unidade")); }
    String name(String id) { Shelf.Card k = Shelf.get().indicators.get(id); if (k != null) return k.get("nome"); String[] d = Shelf.get().data.get(id); return d != null ? d[1].split(",")[0] : Json.str(Json.map(learned.get(id)).get("nome")); }
    String better(String id) { Shelf.Card k = Shelf.get().indicators.get(id); return k != null ? k.get("melhor") : Json.str(Json.map(learned.get(id)).get("melhor")); }

    /** Value in one exact period. Numbers of different periods are never mixed. */
    public Out at(String id, String from, String to) { return at(id, from, to, 0); }
    private Out at(String id, String from, String to, int depth) {
        Out o = new Out(); o.id = id; o.name = name(id); o.unit = unit(id); o.from = from; o.to = to; String f = formula(id);
        Company.Num n = c.num(id, from, to); if (n != null) { o.v = n.v; o.sources.add(n.source); o.stale = n.state.equals("desatualizado") || stale(id, n); o.estimated = !n.state.matches("confirmado|desatualizado"); o.note = n.note; return o; }
        if (id.equals("dias_periodo")) { o.v = ChronoUnit.DAYS.between(LocalDate.parse(from), LocalDate.parse(to)) + 1; return o; }
        if (id.equals("margem_contribuicao_dec") && depth < 4) { Out m = at("margem_contribuicao_pct", from, to, depth + 1); m.v /= 100; return m; } if (id.equals("ticket_medio_base") && depth < 4) return at("ticket_medio", from, to, depth + 1); if (id.equals("lucro_liquido") && depth < 4) { Out l = at("lucro_liquido_calc", from, to, depth + 1); l.estimated = true; return l; }
        if (f.isEmpty() || depth > 4) { o.missing.add(name(id)); return o; }
        Formula x = new Formula(f); o.formula = f; Map<String,Double> in = new HashMap<>(); for (String k : x.names()) { Out p = at(k, from, to, depth + 1); if (!p.ok()) { o.missing.addAll(p.missing.isEmpty() ? java.util.Collections.singleton(p.name) : p.missing); continue; } in.put(k, p.v); o.sources.addAll(p.sources); o.estimated |= p.estimated; o.stale |= p.stale; if (o.note.isEmpty()) o.note = p.note; }
        if (o.missing.isEmpty()) { o.v = x.value(in); if (Double.isNaN(o.v)) o.note = "o divisor é zero nesse período"; } return o;
    }
    private boolean stale(String id, Company.Num n) { String[] d = Shelf.get().data.get(id); if (d == null) return false; long len = ChronoUnit.DAYS.between(LocalDate.parse(n.from), LocalDate.parse(n.to)) + 1; return ChronoUnit.DAYS.between(LocalDate.parse(n.to), today) > Long.parseLong(d[4].trim()) + Math.max(3, len / 2); }
    /** Newest period where this can be calculated; when none, tells what is missing in the newest one. */
    public Out last(String id) { Out first = null; for (String[] p : c.periods()) { Out o = at(id, p[0], p[1]); if (o.ok()) return o; if (first == null || o.missing.size() < first.missing.size()) first = o; } if (first == null) { first = new Out(); first.id = id; first.name = name(id); first.unit = unit(id); String f = formula(id); if (f.isEmpty()) first.missing.add(first.name); else for (String k : new Formula(f).names()) first.missing.add(name(k)); } return first; }
    /** The period of the same length that ended just before this one, tolerating calendar months of different sizes. */
    public Out before(Out o) { if (!o.ok()) return null; LocalDate a = LocalDate.parse(o.from), b = LocalDate.parse(o.to); long len = ChronoUnit.DAYS.between(a, b) + 1; for (String[] p : c.periods()) { LocalDate x = LocalDate.parse(p[0]), y = LocalDate.parse(p[1]); long l = ChronoUnit.DAYS.between(x, y) + 1, gap = ChronoUnit.DAYS.between(y, a); if (gap < 1 || gap > 3 || Math.abs(l - len) > Math.max(0, len / 9)) continue; Out q = at(o.id, p[0], p[1]); if (q.ok()) return q; } return null; }
    /** Same dates one year earlier, for seasonality. */
    Out yearAgo(Out o) { if (!o.ok()) return null; LocalDate a = LocalDate.parse(o.from).minusYears(1), b = LocalDate.parse(o.to).minusYears(1); Out q = at(o.id, a.toString(), b.toString()); return q.ok() ? q : null; }
    /** Change in percent, or NaN. */
    static double change(Out now, Out was) { return now == null || was == null || Math.abs(was.v) < 1e-9 ? Double.NaN : (now.v - was.v) / Math.abs(was.v) * 100; }

    /* ---- money of one sale and of one campaign ---- */
    /** What one unit leaves before any ad: price minus cost and variable expenses. NaN when a cost is unknown. */
    static double contribution(Map<String,Object> p, double discountPct) { double price = d(p.get("preco")) * (1 - discountPct / 100), pct = Double.isNaN(d(p.get("variaveis_pct"))) ? 0 : d(p.get("variaveis_pct")), fix = Double.isNaN(d(p.get("variaveis"))) ? 0 : d(p.get("variaveis")); boolean known = p.get("variaveis_pct") != null || p.get("variaveis") != null; return known ? price - d(p.get("custo")) - fix - price * pct / 100 : Double.NaN; }
    static double d(Object o) { if (o instanceof Number) return ((Number) o).doubleValue(); try { return o == null || o.toString().isEmpty() ? Double.NaN : Double.parseDouble(o.toString()); } catch (NumberFormatException e) { return Double.NaN; } }
    /** Contribution before ads over revenue, in decimal, for the products of a campaign; falls back to the company average. */
    double beforeAds(Map<String,Object> camp, StringBuilder how) {
        double price = 0, left = 0; int n = 0; List<Object> ids = Json.list(camp.get("produtos")); double off = Double.isNaN(d(camp.get("desconto"))) ? 0 : d(camp.get("desconto"));
        for (Object i : ids) { Map<String,Object> p = c.entity("produtos", Json.str(i)); if (p == null) continue; double x = contribution(p, off); if (Double.isNaN(x)) continue; price += d(p.get("preco")) * (1 - off / 100); left += x; n++; }
        if (n > 0 && n == ids.size()) { how.append("margem dos ").append(n).append(n == 1 ? " produto anunciado" : " produtos anunciados"); return left / price; }
        Out r = last("roas_equilibrio"); if (r.ok() && r.v > 0) { how.append("margem média da empresa"); return 1 / r.v; } return Double.NaN;
    }
    /** Verdict of a campaign: {resultado, texto}. resultado is NaN when only a hypothesis is possible. */
    static final class Camp { String id, name, verdict; double spend, rev, roas, even = Double.NaN, left = Double.NaN; long conv; String how = "", why = ""; /** perda, lucro, sem_margem, amostra */ String kind = "sem_margem"; }
    Camp campaign(Map<String,Object> k) {
        Camp o = new Camp(); o.id = Json.str(k.get("id")); o.name = Json.str(k.get("nome")); o.spend = zero(d(k.get("gasto"))); o.rev = zero(d(k.get("receita_atribuida"))); o.conv = (long) zero(d(k.get("conversoes"))); o.roas = o.spend > 0 ? o.rev / o.spend : Double.NaN; StringBuilder how = new StringBuilder(); double m = beforeAds(k, how); o.how = how.toString();
        if (!Double.isNaN(m)) { o.even = m > 0 ? 1 / m : Double.POSITIVE_INFINITY; o.left = o.rev * m - o.spend; }
        if (o.spend <= 0) { o.kind = "sem_gasto"; o.why = "sem gasto registrado"; }
        else if (!Double.isNaN(m)) { o.kind = o.left < 0 ? "perda" : "lucro"; o.why = o.left < 0 ? "ficou " + money(-o.left) + " abaixo de se pagar" : "deixou " + money(o.left) + " depois do anúncio"; if (o.conv < 10) o.why += "; com só " + o.conv + (o.conv == 1 ? " compra" : " compras") + ", ainda é pouco para condenar ou aprovar"; }
        else if (o.rev < o.spend) { o.kind = "perda"; o.left = o.rev - o.spend; o.why = "vendeu menos do que gastou: faltam " + money(o.spend - o.rev) + " antes mesmo do custo do produto"; if (o.conv < 10) o.why += "; a amostra é pequena (" + o.conv + (o.conv == 1 ? " compra" : " compras") + ")"; }
        else o.why = "vendeu mais do que gastou, mas sem o custo dos produtos não dá para dizer se sobra"; return o;
    }
    private static double zero(double x) { return Double.isNaN(x) ? 0 : x; }

    /** Effect of a price change on the money each unit leaves, and how much volume may drop before it is a bad deal. */
    static String price(String name, double price, double contribution, double pct) {
        double np = price * (1 + pct / 100), nc = contribution + (np - price); if (contribution <= 0) return name + " hoje deixa " + money(contribution) + " por unidade. Com " + money(np) + ", deixaria " + money(nc) + "."; if (nc <= 0) return "Com " + money(np) + ", cada unidade de " + name + " daria prejuízo de " + money(-nc) + ". Não faça.";
        double vol = contribution / nc - 1; return name + " passa de " + money(price) + " para " + money(np) + ", e cada unidade deixa " + money(nc) + " em vez de " + money(contribution) + ". " + (pct > 0 ? "Você pode perder até " + num(-vol * 100, 0) + "% das vendas e ainda empatar." : "Precisa vender " + num(vol * 100, 0) + "% a mais só para empatar.") + " A conta não prevê como o cliente vai reagir: teste em poucos itens."; }
    /** Cash day by day: {menor saldo, data, saldo final}. items: {data, valor} with sign. */
    static Object[] cash(double start, List<Object[]> items) { items.sort((a, b) -> ((LocalDate) a[0]).compareTo((LocalDate) b[0])); double s = start, low = start; LocalDate when = null; for (int i = 0; i < items.size(); i++) { s += (Double) items.get(i)[1]; boolean end = i + 1 == items.size() || !items.get(i + 1)[0].equals(items.get(i)[0]); if (end && s < low) { low = s; when = (LocalDate) items.get(i)[0]; } } return new Object[]{low, when, s}; }

    /* ---- how numbers are said ---- */
    public static String money(double v) { return (v < -0.004 ? "-" : "") + "R$ " + num(Math.abs(v), 2); }
    public static String num(double v, int dec) { return String.format(Locale.forLanguageTag("pt-BR"), "%,." + dec + "f", v + 0.0); }
    static String say(double v, String unit) { switch (unit) { case "dinheiro": return money(v); case "porcento": return num(v, 1) + "%"; case "vezes": return num(v, 2); case "dias": return num(v, 0) + (Math.round(v) == 1 ? " dia" : " dias"); case "meses": return num(v, 1) + " meses"; default: return num(v, v == Math.rint(v) ? 0 : 1); } }
    static String day(String iso) { return iso.length() < 10 ? iso : iso.substring(8, 10) + "/" + iso.substring(5, 7); }
    static String span(Out o) { return o.from.equals(o.to) ? "em " + day(o.to) : "de " + day(o.from) + " a " + day(o.to); }
}
