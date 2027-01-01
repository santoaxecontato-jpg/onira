package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** A reading of the book made once per change: what may be repeated, and the sums. Nothing here changes the book. */
final class Contas {
    /** Money that moves once: an installment, or a line without installments. */
    static final class Ev { Row row; int part; long value; LocalDate day; boolean paid; boolean taken; }
    static final class Row {
        Map<String,Object> m; String id, type, origin, cat, person, name, linked, lot, desc; LocalDate day; long value; boolean parts, review, payout; final List<Ev> events = new ArrayList<>();
        boolean in() { return type.equals("entrada"); }
        boolean order() { return origin.equals("nuvemshop") || origin.equals("bling"); }
    }
    /** Something the person should decide: the same money written twice, or the payment of an open installment. */
    static final class Doubt { String kind, id, other, why; int part; boolean out; }

    final List<Row> rows = new ArrayList<>(); final Map<String,Row> byId = new HashMap<>(); final Map<String,Doubt> doubts = new LinkedHashMap<>(); private final Set<String> orderMonths = new HashSet<>();

    static int rank(String origin) { switch (origin) { case "manual": return 5; case "nuvemshop": return 4; case "bling": return 3; case "pix": return 2; default: return 1; } }
    static String pair(String a, String b) { return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a; }

    static Row row(Map<String,Object> m) { return row(m, new HashMap<>()); }
    /** Names repeat a lot: their keys are worked out once per reading. */
    private static Row row(Map<String,Object> m, Map<String,String> keys) {
        Row r = new Row(); r.m = m; r.id = Json.str(m.get("id")); r.type = Json.str(m.get("tipo")); r.origin = Json.str(m.get("origem")); r.cat = Json.str(m.get("categoria")); r.value = Json.num(m.get("valor")); r.day = Valor.iso(Json.str(m.get("data"))); r.person = Json.str(m.get("pessoa_id")); r.name = keys.computeIfAbsent(Json.str(m.get("pessoa")), Nomes::key); r.linked = Json.str(m.get("ligado")); r.lot = Json.str(m.get("lote")); r.desc = Json.str(m.get("descricao")); r.review = Boolean.TRUE.equals(m.get("conferir")); r.payout = Boolean.TRUE.equals(m.get("repasse"));
        List<Object> parts = Json.list(m.get("parcelas")); r.parts = !parts.isEmpty();
        for (int i = 0; i < parts.size(); i++) { Map<String,Object> p = Json.map(parts.get(i)); Ev e = new Ev(); e.row = r; e.part = i; e.value = Json.num(p.get("valor")); LocalDate paid = Valor.iso(Json.str(p.get("paga_em"))); e.paid = paid != null; e.day = paid != null ? paid : Valor.iso(Json.str(p.get("vence"))); if (e.day == null) e.day = r.day; r.events.add(e); }
        if (!r.parts) { Ev e = new Ev(); e.row = r; e.part = -1; e.value = r.value; e.day = r.day; e.paid = !r.order(); r.events.add(e); }
        return r;
    }

    Contas(Collection<Object> lines, Map<String,Object> distinct) {
        Map<String,String> keys = new HashMap<>(); for (Object o : lines) { Row r = row(Json.map(o), keys); if (r.day == null) continue; rows.add(r); byId.put(r.id, r); if (r.order() && r.linked.isEmpty()) orderMonths.add(YearMonth.from(r.day).toString()); }
        Map<String,List<Ev>> byValue = new HashMap<>(); for (Row r : rows) if (r.linked.isEmpty()) { for (Ev e : r.events) byValue.computeIfAbsent(r.type + e.value, k -> new ArrayList<>()).add(e); if (r.events.size() > 1) { Ev whole = new Ev(); whole.row = r; whole.part = -2; whole.value = r.value; whole.day = r.day; whole.paid = true; byValue.computeIfAbsent(r.type + r.value, k -> new ArrayList<>()).add(whole); } }
        for (List<Ev> l : byValue.values()) l.sort((a, b) -> a.day.compareTo(b.day));
        // Lines that were linked before still use up the money they explain.
        for (Row r : rows) if (!r.linked.isEmpty()) { Row to = byId.get(r.linked); if (to != null) { int part = (int) Json.num(r.m.get("parcela_ligada")); for (Ev e : to.events) if (e.value == r.value && (to.events.size() == 1 || e.part == part)) { e.taken = true; break; } } }
        List<Row> order = new ArrayList<>(rows); order.sort((a, b) -> rank(b.origin) != rank(a.origin) ? rank(b.origin) - rank(a.origin) : a.id.compareTo(b.id));
        for (Row x : order) {
            if (!x.linked.isEmpty() || x.events.size() > 1) continue; List<Ev> l = byValue.get(x.type + x.value); if (l == null || l.size() < 2) continue;
            int lo = 0, hi = l.size(); LocalDate from = x.day.minusDays(45); while (lo < hi) { int mid = (lo + hi) >>> 1; if (l.get(mid).day.isBefore(from)) lo = mid + 1; else hi = mid; }
            Ev best = null; long score = Long.MAX_VALUE; String why = ""; LocalDate until = x.day.plusDays(11);
            for (int i = lo; i < l.size() && !l.get(i).day.isAfter(until); i++) {
                Ev e = l.get(i); Row y = e.row; if (y == x || e.taken || !distinct.isEmpty() && distinct.containsKey(pair(x.id, y.id))) continue;
                boolean both = x.origin.equals("manual") && y.origin.equals("manual");
                if (both) { if (y.id.compareTo(x.id) > 0) continue; } else if (rank(y.origin) < rank(x.origin) || rank(y.origin) == rank(x.origin) && !(x.origin.equals("extrato") && !x.lot.equals(y.lot) && y.id.compareTo(x.id) < 0)) continue;
                long gap = x.day.toEpochDay() - e.day.toEpochDay(); boolean open = !e.paid && !y.order();
                if (open ? x.order() || gap < -10 || gap > 45 : Math.abs(gap) > (both ? 1 : x.order() && y.order() ? 2 : 3)) continue;
                int same = Nomes.like(x.name, y.name); if (same == 0 && !x.name.isEmpty() && !y.name.isEmpty()) continue;
                boolean named = same > 0 || Nomes.inside(y.name, x.desc) || Nomes.inside(x.name, y.desc);
                if (both && !named && !Text.key(x.desc).equals(Text.key(y.desc))) continue;
                long s = Math.abs(gap) + (named ? 0 : 100) + (open ? 0 : 1000);
                if (s < score) { score = s; best = e; why = "mesmo valor (" + Valor.money(x.value) + "), " + (gap == 0 ? "mesmo dia" : Math.abs(gap) + (Math.abs(gap) == 1 ? " dia" : " dias") + " de diferença") + (named ? ", nome parecido" : ", um dos lados sem nome"); }
            }
            if (best == null) continue; best.taken = true;
            Doubt d = new Doubt(); d.id = x.id; d.other = best.row.id; d.part = best.part; d.kind = !best.paid && !best.row.order() ? "baixa" : "repetida"; d.why = (d.kind.equals("baixa") ? "parece o pagamento da parcela em aberto: " : "") + why; d.out = !x.origin.equals("manual"); doubts.put(x.id, d);
        }
    }

    private Contas() {}
    /** The same reading, looking only at some lines: one company, one channel. */
    Contas so(java.util.function.Predicate<Row> keep) { Contas c = new Contas(); for (Row r : rows) if (keep.test(r)) { c.rows.add(r); c.byId.put(r.id, r); Doubt d = doubts.get(r.id); if (d != null) c.doubts.put(r.id, d); } c.orderMonths.addAll(orderMonths); return c; }
    boolean has(String id) { return byId.containsKey(id); }
    boolean transfer(Row r) { return r.cat.equals(Cats.TRANSFERENCIA); }
    /** A platform payout in a month whose orders are already there: money, not a new sale. */
    boolean repeatsOrders(Row r) { return r.payout && orderMonths.contains(YearMonth.from(r.day).toString()); }

    /** Sums of a period. Revenue and cost count by the day of the sale or purchase; cash counts by the day the money moved. */
    static final class Sum {
        long faturamento, outras, custos, pessoal, recebido, pago, aReceber, aPagar, aReceberTotal, aPagarTotal, semClasseSaida, semClasseEntrada, retido, atrasadoReceber, atrasadoPagar; int vendas, nSemClasse, nRetido;
        final Map<String,Long> cat = new TreeMap<>(); final Map<String,Long> month = new TreeMap<>();
        long receitas() { return faturamento + outras; } long lucro() { return receitas() - custos; }
    }
    Sum sum(LocalDate de, LocalDate ate, LocalDate today) {
        Sum s = new Sum();
        for (Row r : rows) {
            if (!r.linked.isEmpty()) continue; Doubt d = doubts.get(r.id); boolean held = d != null && d.out; boolean in = r.in();
            boolean period = !r.day.isBefore(de) && !r.day.isAfter(ate), transfer = transfer(r);
            if (held && period && !transfer) { s.retido += r.value; s.nRetido++; }
            for (Ev e : r.events) {
                if (transfer || e.day == null) continue;
                if (e.paid) { if (!(held && d.kind.equals("repetida")) && !(r.order() && !r.parts) && !e.day.isBefore(de) && !e.day.isAfter(ate)) { if (in) s.recebido += e.value; else s.pago += e.value; } continue; }
                if (r.order()) continue;
                if (in) s.aReceberTotal += e.value; else s.aPagarTotal += e.value;
                if (!e.day.isAfter(ate)) { if (in) s.aReceber += e.value; else s.aPagar += e.value; }
                if (e.day.isBefore(today)) { if (in) s.atrasadoReceber += e.value; else s.atrasadoPagar += e.value; }
            }
            if (!period || held || transfer) continue;
            if (in) {
                if (r.cat.equals(Cats.ABERTA)) { s.semClasseEntrada += r.value; s.nSemClasse++; }
                else if (r.cat.equals(Cats.VENDA)) { if (!repeatsOrders(r)) { s.faturamento += r.value; s.vendas++; } }
                else s.outras += r.value;
            } else {
                s.cat.merge(r.cat, r.value, Long::sum);
                if (r.cat.equals(Cats.PESSOAL)) s.pessoal += r.value; else { s.custos += r.value; if (r.cat.equals(Cats.ABERTA)) { s.semClasseSaida += r.value; s.nSemClasse++; } }
            }
        }
        return s;
    }
    /** Revenue of each month from sales, for the tax estimate. */
    Map<String,Long> revenueByMonth() {
        Map<String,Long> m = new HashMap<>(); for (Row r : rows) { if (!r.linked.isEmpty() || !r.in() || !r.cat.equals(Cats.VENDA) || repeatsOrders(r)) continue; Doubt d = doubts.get(r.id); if (d == null || !d.out) m.merge(YearMonth.from(r.day).toString(), r.value, Long::sum); } return m;
    }

    /** Outflows that come back around the same day in at least three months. */
    List<Object> recurring(LocalDate today) {
        Map<String,List<Row>> g = new LinkedHashMap<>(); LocalDate from = today.minusMonths(6);
        for (Row r : rows) if (!r.in() && r.linked.isEmpty() && !transfer(r) && !r.day.isBefore(from) && !r.day.isAfter(today) && !(doubts.containsKey(r.id) && doubts.get(r.id).out)) { String k = !r.name.isEmpty() ? r.name : Text.key(r.desc).replaceAll("\\d+", "").trim(); if (!k.isEmpty()) g.computeIfAbsent(k, z -> new ArrayList<>()).add(r); }
        List<Object> out = new ArrayList<>();
        for (List<Row> l : g.values()) {
            Set<YearMonth> months = new HashSet<>(); long sum = 0, min = Long.MAX_VALUE, max = 0; int lowDay = 31, highDay = 1; for (Row r : l) { months.add(YearMonth.from(r.day)); sum += r.value; min = Math.min(min, r.value); max = Math.max(max, r.value); lowDay = Math.min(lowDay, r.day.getDayOfMonth()); highDay = Math.max(highDay, r.day.getDayOfMonth()); }
            if (months.size() < 3 || l.size() > months.size() + 1 || max - min > max / 5 || highDay - lowDay > 7) continue;
            Row last = l.get(0); for (Row r : l) if (r.day.isAfter(last.day)) last = r; Map<String,Object> m = new LinkedHashMap<>(); m.put("descricao", last.desc); m.put("categoria", last.cat); m.put("valor", sum / l.size()); m.put("dia", (long) last.day.getDayOfMonth()); m.put("meses", (long) months.size()); out.add(m);
        }
        return out;
    }
    /** Personal spending of this month against the average of the three before. Null while there is nothing to compare. */
    String personalAlert(LocalDate today) {
        YearMonth now = YearMonth.from(today); long cur = sum(now.atDay(1), now.atEndOfMonth(), today).pessoal, total = 0; int n = 0; for (int i = 1; i <= 3; i++) { YearMonth m = now.minusMonths(i); long v = sum(m.atDay(1), m.atEndOfMonth(), today).pessoal; if (v > 0) { total += v; n++; } }
        if (n < 2 || cur <= total / n * 6 / 5) return null; long avg = total / n; return "Gasto pessoal acima do seu normal: " + Valor.money(cur) + " neste mês, contra média de " + Valor.money(avg) + " nos meses anteriores (" + (cur - avg) * 100 / avg + "% a mais).";
    }
}
