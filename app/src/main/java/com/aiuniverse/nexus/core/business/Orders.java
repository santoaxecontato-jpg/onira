package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Orders of one company, by source and order number: reading twice never doubles, and an order that was cancelled later is corrected. No customer is kept. */
public final class Orders {
    static final int MAX = 12_000, KEEP_DAYS = 400;
    /** Situations: V valid, C cancelled, D returned, P waiting for payment. */
    static final class Order { String id = "", channel = "", customer = ""; LocalDate day; double total = Double.NaN, cost = Double.NaN; char state = 'V'; boolean detailed; final List<Object[]> items = new ArrayList<>(); void item(String sku, String name, double qty, double price) { if (!sku.isEmpty() && qty > 0 && price >= 0) items.add(new Object[]{sku, name, qty, price}); } }
    private Orders() {}
    static char state(String status) { String s = Text.fold(status); return s.matches(".*(?:cancel|recus|voided|abandon|estorn).*") ? 'C' : s.matches(".*(?:devolv|reembols|refunded).*") && !s.contains("partial") && !s.contains("parcial") ? 'D' : s.matches(".*(?:nao pag|pendente|pending|aguard|digitacao|agendad|authorized).*") ? 'P' : 'V'; }

    /** Adds or replaces these orders and rebuilds the monthly numbers they touch. @param from first day the source surely covers, or null when unknown */
    static void ingest(Company c, String source, List<Order> in, LocalDate from, LocalDate today, String certainty) {
        Map<String,Object> all = Json.map(c.part("pedidos").computeIfAbsent(source, k -> new LinkedHashMap<String,Object>())); LocalDate old = today.minusDays(KEEP_DAYS); Set<String> months = new HashSet<>(); LocalDate low = from;
        for (Order o : in) { if (o.day == null || Double.isNaN(o.total) || o.day.isBefore(old)) continue; Map<String,Object> was = Json.map(all.get(o.id)), r = new LinkedHashMap<>(); r.put("d", o.day.toString()); r.put("c", o.channel); r.put("t", o.total); r.put("s", String.valueOf(o.state)); if (!Double.isNaN(o.cost)) r.put("k", o.cost); else if (was.get("k") != null) r.put("k", was.get("k"));
            if (!o.items.isEmpty() || o.detailed) { List<Object> l = new ArrayList<>(); for (Object[] i : o.items) { List<Object> x = new ArrayList<>(); x.add(i[0]); x.add(i[2]); x.add(i[3]); l.add(x); if (!((String) i[1]).isEmpty() && c.entity("produtos", (String) i[0]) == null) { Map<String,Object> nm = new LinkedHashMap<>(); nm.put("nome", i[1]); c.entity("produtos", (String) i[0], nm); } } r.put("i", l); } else if (was.get("i") != null) r.put("i", was.get("i"));
            all.put(o.id, r); months.add(r.get("d").toString().substring(0, 7)); if (was.get("d") != null) months.add(Json.str(was.get("d")).substring(0, 7)); if (from == null && (low == null || o.day.isBefore(low))) low = o.day; }
        all.values().removeIf(x -> Json.str(Json.map(x).get("d")).compareTo(old.toString()) < 0); while (all.size() > MAX) all.remove(all.keySet().iterator().next());
        Map<String,Object> cov = c.part("cobertura"); if (low != null) { String w = Json.str(cov.get(source)); boolean guess = from == null && low.getDayOfMonth() <= 7; String l = (guess ? low.withDayOfMonth(1) : low).toString(); if (w.isEmpty() || l.compareTo(w) < 0) cov.put(source, l); } c.touched(); rebuild(c, source, months, today, certainty); }

    /** Monthly totals from the orders. A month the source covers only in part is left out: it would look like a fall in sales. */
    static void rebuild(Company c, String source, Set<String> months, LocalDate today, String certainty) {
        String cover = Json.str(c.part("cobertura").get(source)); Map<String,double[]> m = new TreeMap<>(); for (Object x : Json.map(c.part("pedidos").get(source)).values()) { Map<String,Object> r = Json.map(x); String k = Json.str(r.get("d")).substring(0, 7); if (months.contains(k)) add(m.computeIfAbsent(k, z -> new double[8]), View.withCost(c, r)); }
        for (String k : months) { LocalDate a = LocalDate.parse(k + "-01"), b = a.plusMonths(1).minusDays(1); c.list("numeros").removeIf(x -> source.equals(Json.map(x).get("fonte")) && Json.str(Json.map(x).get("de")).startsWith(k)); double[] x = m.get(k); if (x == null || !cover.isEmpty() && cover.compareTo(a.toString()) > 0) continue; if (b.isAfter(today)) b = today; numbers(c, x, a, b, source, certainty, today); }
    }
    /** New costs change the margin of what was already sold. */
    static void refresh(Company c, LocalDate today) { for (String s : new ArrayList<>(c.part("pedidos").keySet())) { Set<String> m = new HashSet<>(); for (Object x : Json.map(c.part("pedidos").get(s)).values()) m.add(Json.str(Json.map(x).get("d")).substring(0, 7)); rebuild(c, s, m, today, "confirmado"); } }
    /** gross, net, orders, cancelled, returned, cost, orders without cost, waiting */
    static void add(double[] x, Map<String,Object> r) { double t = Calc.d(r.get("t")); switch (Json.str(r.get("s"))) { case "C": x[0] += t; x[3]++; return; case "P": x[7]++; return; case "D": x[0] += t; x[2]++; x[4]++; return; default: x[0] += t; x[1] += t; x[2]++; if (r.get("k") == null) x[6]++; else x[5] += Calc.d(r.get("k")); } }
    static void numbers(Company c, double[] x, LocalDate a, LocalDate b, String s, String certainty, LocalDate today) { String guess = certainty.equals("desatualizado") ? certainty : "estimado"; c.put("receita_bruta", x[0], a, b, s, certainty, today, "BRL"); c.put("receita_liquida", x[1], a, b, s, guess, today, "BRL"); c.put("receita_pedidos_validos", x[1], a, b, s, certainty, today, "BRL"); c.put("pedidos_validos", x[2], a, b, s, certainty, today, "BRL"); c.put("pedidos_cancelados", x[3], a, b, s, certainty, today, "BRL"); c.put("pedidos_devolvidos", x[4], a, b, s, certainty, today, "BRL"); if (x[6] == 0 && x[2] > x[4]) c.put("cmv", x[5], a, b, s, guess, today, "BRL"); long n = java.time.temporal.ChronoUnit.DAYS.between(a, b) + 1; c.put("pedidos_por_dia", x[2] / n, a, b, s, certainty, today, "BRL"); }
    /** The one source that answers for these days: sources are never added, because an order of the site also enters the sales system. */
    static String best(Company c, LocalDate from, LocalDate to) { String best = null; double top = -1; for (String s : c.part("pedidos").keySet()) { String cov = Json.str(c.part("cobertura").get(s)); if (cov.isEmpty()) cov = "9999"; double q = Company.trust(s) + (cov.compareTo(from.toString()) <= 0 ? 100 : 0); Object at = Json.map(c.part("fontes").get(s)).get("em"); q += at != null && at.toString().compareTo(to.minusDays(3).toString()) >= 0 ? 50 : 0; if (q > top) { top = q; best = s; } } return best; }
}
