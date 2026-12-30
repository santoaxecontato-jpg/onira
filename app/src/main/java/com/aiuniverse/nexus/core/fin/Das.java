package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Json;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Estimate of the monthly tax: MEI fixed value, or Simples Nacional, Anexo I (commerce). Tables live in a resource file. */
final class Das {
    private Das() {}
    static final String WARNING = "Estimativa, confira com o contador.";
    private static Map<String,Object> tables;
    static synchronized Map<String,Object> tables() {
        if (tables != null) return tables;
        try (InputStream in = Das.class.getResourceAsStream("/onira/financas/das.json")) {
            if (in == null) throw new IllegalStateException("Falta a tabela do DAS"); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[4096]; int k; while ((k = in.read(x)) > 0) b.write(x, 0, k);
            return tables = Json.object(new String(b.toByteArray(), StandardCharsets.UTF_8));
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }
    private static Map<String,Object> valid(String list, YearMonth m) { for (Object x : Json.list(tables().get(list))) { Map<String,Object> t = Json.map(x); if (m.toString().compareTo(Json.str(t.get("de"))) >= 0 && m.toString().compareTo(Json.str(t.get("ate"))) <= 0) return t; } return null; }
    /** The 20th of the next month, moved to Monday on weekends. Holidays are not considered. */
    static LocalDate dueDate(YearMonth m) { LocalDate d = m.plusMonths(1).atDay((int) Json.num(tables().get("vencimento_dia"))); return d.getDayOfWeek() == DayOfWeek.SATURDAY ? d.plusDays(2) : d.getDayOfWeek() == DayOfWeek.SUNDAY ? d.plusDays(1) : d; }

    /** Nominal rate (in hundredths of percent) and deduction (centavos) of the band. Null above the limit of the Simples. */
    static long[] band(YearMonth m, long rbt12) {
        Map<String,Object> t = valid("anexo1", m); if (t == null) return null; int i = 0; for (Object x : Json.list(t.get("faixas"))) { List<Object> f = Json.list(x); i++; if (rbt12 <= Json.num(f.get(0)) * 100) return new long[]{Json.num(f.get(1)), Json.num(f.get(2)) * 100, i}; } return null;
    }
    /** revenue × (rbt12 × rate − deduction) ÷ rbt12, rounded once, to the centavo. */
    static long simples(long revenue, long rbt12, long[] band) {
        BigDecimal rate = BigDecimal.valueOf(band[0]).movePointLeft(4); if (rbt12 <= 0) return BigDecimal.valueOf(revenue).multiply(rate).setScale(0, RoundingMode.HALF_UP).longValue();
        BigDecimal tax = BigDecimal.valueOf(rbt12).multiply(rate).subtract(BigDecimal.valueOf(band[1])); return tax.multiply(BigDecimal.valueOf(revenue)).divide(BigDecimal.valueOf(rbt12), 0, RoundingMode.HALF_UP).longValue();
    }
    static String percent(long rbt12, long[] band) { BigDecimal rate = BigDecimal.valueOf(band[0]).movePointLeft(4); BigDecimal e = rbt12 <= 0 ? rate : BigDecimal.valueOf(rbt12).multiply(rate).subtract(BigDecimal.valueOf(band[1])).divide(BigDecimal.valueOf(rbt12), MathContext.DECIMAL64); return e.movePointRight(2).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ','); }

    /** @param config regime, atividade, inicio and the informed revenue by month @param book revenue by month found in the book */
    static Map<String,Object> estimate(Map<String,Object> config, Map<String,Long> book, YearMonth m) {
        Map<String,Object> o = new LinkedHashMap<>(); List<Object> missing = new ArrayList<>(), notes = new ArrayList<>(); String regime = Json.str(config.get("regime")); Map<String,Object> informed = Json.map(config.get("historico"));
        o.put("competencia", m.toString()); o.put("regime", regime); o.put("vence", dueDate(m).toString()); o.put("aviso", WARNING); o.put("falta", missing); o.put("observacoes", notes);
        notes.add("Vencimento no dia 20 do mês seguinte; fim de semana passa para segunda. Feriado não é considerado.");
        if (regime.equals("mei")) {
            Map<String,Object> t = valid("mei", m); String what = Json.str(config.get("atividade")); if (what.isEmpty()) what = "comercio";
            if (t == null) { missing.add("Não tenho os valores do MEI para " + m.getYear() + "."); return o; }
            long v = Json.num(t.get("inss")) + (what.contains("comercio") ? Json.num(t.get("comercio")) : 0) + (what.contains("servico") ? Json.num(t.get("servico")) : 0) + Json.num(t.get("sempre"));
            o.put("valor", v); long year = 0; for (int i = 1; i <= m.getMonthValue(); i++) { String k = YearMonth.of(m.getYear(), i).toString(); year += informed.containsKey(k) ? Json.num(informed.get(k)) : book.getOrDefault(k, 0L); }
            long limit = Json.num(t.get("limite")) * 100; o.put("faturamento_ano", year); o.put("limite", limit);
            if (year > limit) notes.add("O faturamento do ano (" + Valor.money(year) + ") passou do limite do MEI (" + Valor.money(limit) + "). Fale com o contador já.");
            else if (year * 10 > limit * 8) notes.add("Atenção: você já usou " + year * 100 / limit + "% do limite anual do MEI.");
            return o;
        }
        if (!regime.equals("simples")) { missing.add("Diga o regime da empresa: MEI ou Simples Nacional."); return o; }
        if (valid("anexo1", m) == null) { missing.add("Não tenho a tabela do Simples para " + m.getYear() + "."); return o; }
        long rbt = 0, revenue; String key = m.toString(); Map<String,Object> used = new LinkedHashMap<>(); List<String> gaps = new ArrayList<>(); YearMonth open = null; if (!Json.str(config.get("inicio")).isEmpty()) try { open = YearMonth.parse(Json.str(config.get("inicio"))); } catch (java.time.DateTimeException e) { open = null; }
        revenue = informed.containsKey(key) ? Json.num(informed.get(key)) : book.getOrDefault(key, 0L); o.put("faturamento_mes", revenue);
        int counted = 0; for (int i = 12; i >= 1; i--) { YearMonth x = m.minusMonths(i); if (open != null && x.isBefore(open)) continue; String k = x.toString(); counted++; Long v = informed.containsKey(k) ? Long.valueOf(Json.num(informed.get(k))) : book.get(k); if (v == null) gaps.add(k.substring(5) + "/" + k.substring(0, 4)); else { rbt += v; used.put(k, v); } }
        o.put("meses", used);
        if (!gaps.isEmpty()) { missing.add("Falta o faturamento de: " + String.join(", ", gaps) + ". Informe o total de cada mês (ou zero)."); return o; }
        if (open != null && counted < 12) { rbt = counted == 0 ? revenue * 12 : BigDecimal.valueOf(rbt).multiply(BigDecimal.valueOf(12)).divide(BigDecimal.valueOf(counted), 0, RoundingMode.HALF_UP).longValue(); notes.add("Empresa com menos de 12 meses: a receita de 12 meses foi proporcionalizada."); }
        o.put("rbt12", rbt); long[] band = band(m, rbt);
        if (band == null) { missing.add("Receita de 12 meses de " + Valor.money(rbt) + " está acima do limite do Simples Nacional."); return o; }
        o.put("faixa", band[2]); o.put("aliquota_efetiva", percent(rbt, band)); o.put("valor", simples(revenue, rbt, band));
        if (rbt > 360_000_000L) notes.add("Acima de R$ 3.600.000,00 o ICMS é recolhido fora do DAS.");
        notes.add("Só comércio (Anexo I). Não considera substituição tributária, produtos monofásicos nem serviços.");
        if (m.getYear() >= 2027) notes.add("De 2027 em diante a CBS entra no DAS. Recolher IBS e CBS por fora muda o valor e não está nesta conta.");
        return o;
    }
}
