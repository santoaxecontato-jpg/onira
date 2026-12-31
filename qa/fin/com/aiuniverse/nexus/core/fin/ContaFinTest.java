package com.aiuniverse.nexus.core.fin;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/** Money, spoken numbers, dates, names and the tax tables, each band worked out by hand. */
public final class ContaFinTest {
    static int n; static final LocalDate D = LocalDate.of(2027, 1, 5); // Tuesday
    static void eq(Object got, Object want) { n++; if (!String.valueOf(got).equals(String.valueOf(want))) throw new AssertionError("\n veio " + got + "\n quer " + want); }
    static Object due(String s) { Matcher m = Valor.DUE.matcher(s); return m.find() ? Valor.due(m, D) : null; }

    public static void main(String[] a) {
        eq(Valor.cents("1.250,90"), 125090); eq(Valor.cents("R$ 1.200"), 120000); eq(Valor.cents("1234.56"), 123456); eq(Valor.cents("-35,90"), -3590); eq(Valor.cents("35,90-"), -3590); eq(Valor.cents("0,1"), 10); eq(Valor.cents("abc"), null); eq(Valor.cents("99999999999"), null);
        eq(Valor.money(5), "R$ 0,05"); eq(Valor.money(123456789), "R$ 1.234.567,89"); eq(Valor.money(-100), "-R$ 1,00");
        for (long total : new long[]{1, 2, 99, 100, 101, 125090, 1_000_000_07L}) for (int parts = 1; parts <= 12; parts++) { long[] w = new long[parts]; java.util.Arrays.fill(w, 1); long sum = 0; for (long v : Valor.split(total, w)) sum += v; eq(sum, total); }
        eq(java.util.Arrays.toString(Valor.split(10000, 1, 1, 1)), "[3333, 3333, 3334]"); eq(java.util.Arrays.toString(Valor.split(1001, 4000, 6000)), "[400, 601]");
        String[][] say = {{"cem reais", "100 reais"}, {"mil e duzentos", "1200"}, {"dois mil e quinhentos reais", "2500 reais"}, {"trezentos e cinquenta e cinco", "355"}, {"duzentas e vinte", "220"}, {"um milhão", "1000000"}, {"um milhão de reais", "1000000 reais"}, {"100R$", "100 reais"}, {"R$ 1.250,90", "1.250,90 reais"}, {"quarenta por cento", "40%"}, {"1,5 mil", "1500"}, {"2 mil e 500", "2500"}, {"cinquenta reais e vinte centavos", "50,20 reais"}, {"dez reais e meio", "10,50 reais"}, {"comprei um bolo", "comprei um bolo"}, {"um real", "1 reais"}, {"trinta contos", "30 reais"}, {"em Três Testes", "em Três Testes"}, {"dois e três", "2 e 3"}, {"vinte e cinco", "25"}, {"cento e um", "101"}};
        for (String[] x : say) eq(Valor.digits(x[0]), x[1]);
        eq(due("daqui 15 dias"), "2027-01-20"); eq(due("daqui a 2 semanas"), "2027-01-19"); eq(due("em 1 mes"), "2027-02-05"); eq(due("dia 10"), "2027-01-10"); eq(due("100 dia 10"), "2027-01-10"); eq(due("dia 5"), "2027-01-05"); eq(due("dia 3"), "2027-02-03"); eq(due("dia 31"), "2027-01-31"); eq(due("dia 10 do mes que vem"), "2027-02-10"); eq(due("dia 10/3"), "2027-03-10"); eq(due("dia 1/1"), "2028-01-01"); eq(due("dia 31/02"), null); eq(due("15 de marco"), null); eq(due("dia 15 de marco"), "2027-03-15"); eq(due("sexta"), "2027-01-08"); eq(due("terca"), "2027-01-12"); eq(due("amanha"), "2027-01-06"); eq(due("semana que vem"), "2027-01-12"); eq(due("mes que vem"), "2027-02-05"); eq(Valor.onDay(LocalDate.of(2027, 2, 1), 31), "2027-02-28");
        eq(Nomes.like(Nomes.key("Fulaninho"), Nomes.key("fulaninho")), 2); eq(Nomes.like(Nomes.key("Seu Fulano"), Nomes.key("Fulano")), 2); eq(Nomes.like(Nomes.key("Fulano"), Nomes.key("Fulano Teste")), 1); eq(Nomes.like(Nomes.key("Fulaninho"), Nomes.key("Fulanino")), 1); eq(Nomes.like(Nomes.key("Ana"), Nomes.key("Ane")), 0); eq(Nomes.like(Nomes.key("Fulano Silva"), Nomes.key("Sicrano Silva")), 0);

        // DAS, Anexo I: R$ 10.000,00 sold in the month, one case per band. effective = (rbt12 × rate − deduction) ÷ rbt12
        YearMonth y26 = YearMonth.of(2026, 12), y27 = YearMonth.of(2027, 1), y27m = YearMonth.of(2027, 3); long month = 1_000_000;
        long[][] bands = {{100_000, 40000, 40000}, {300_000, 53200, 53200}, {600_000, 71900, 71900}, {1_200_000, 88250, 88250}, {2_400_000, 106625, 106625}, {4_000_000, 95500, 94500}};
        for (int i = 0; i < bands.length; i++) { long rbt = bands[i][0] * 100; eq(Das.band(y26, rbt)[2], i + 1); eq(Das.simples(month, rbt, Das.band(y26, rbt)), bands[i][1]); eq(Das.simples(month, rbt, Das.band(y27m, rbt)), bands[i][2]); eq(Das.simples(month, rbt, Das.band(y27, rbt)), bands[i][1]); }
        // sixth band: (4.000.000 × 19% − 378.000) ÷ 4.000.000 = 9,55%; from March 2027, 18,9% gives 9,45%; January and February 2027 keep the 2026 table (Resolução CGSN 200/2026)
        eq(Das.percent(400_000_000, Das.band(y26, 400_000_000)), "9,55"); eq(Das.percent(400_000_000, Das.band(y27m, 400_000_000)), "9,45"); eq(Das.percent(400_000_000, Das.band(y27, 400_000_000)), "9,55");
        eq(Das.band(y26, 18_000_000)[2], 1); eq(Das.band(y26, 18_000_001)[2], 2); eq(Das.band(y26, 36_000_000)[2], 2); eq(Das.band(y26, 36_000_001)[2], 3); eq(Das.band(y26, 72_000_001)[2], 4); eq(Das.band(y26, 180_000_001)[2], 5); eq(Das.band(y26, 360_000_001)[2], 6); eq(Das.band(y26, 480_000_000)[2], 6); eq(Das.band(y26, 480_000_001), null);
        eq(Das.simples(month, 18_000_001, Das.band(y26, 18_000_001)), 40000); eq(Das.simples(month, 0, Das.band(y26, 0)), 40000);
        eq(Das.dueDate(YearMonth.of(2026, 12)), "2027-01-20"); eq(Das.dueDate(YearMonth.of(2027, 1)), "2027-02-22"); // 20/02/2027 is a Saturday
        String[][] mei = {{"2026-12", "comercio", "8205"}, {"2026-12", "servico", "8605"}, {"2026-12", "comercio_servico", "8705"}, {"2027-01", "comercio", "8815"}, {"2027-01", "servico", "9215"}, {"2027-01", "comercio_servico", "9315"}, {"2027-03", "comercio", "8915"}, {"2027-03", "servico", "9315"}, {"2027-03", "comercio_servico", "9415"}};
        for (String[] x : mei) { Map<String,Object> c = new LinkedHashMap<>(); c.put("regime", "mei"); c.put("atividade", x[1]); eq(Das.estimate(c, new java.util.HashMap<>(), YearMonth.parse(x[0])).get("valor"), x[2]); }
        Map<String,Object> c = new LinkedHashMap<>(); eq(((List<?>) Das.estimate(c, new java.util.HashMap<>(), y27).get("falta")).get(0), "Diga o regime da empresa: MEI ou Simples Nacional.");
        c.put("regime", "simples"); eq(String.valueOf(Das.estimate(c, new java.util.HashMap<>(), y27).get("falta")).contains("01/2026"), true);
        Map<String,Long> h = new java.util.HashMap<>(); for (int i = 1; i <= 12; i++) h.put(YearMonth.of(2026, i).toString(), 2_500_000L); h.put("2027-01", 1_000_000L); Map<String,Object> e = Das.estimate(c, h, y27); eq(e.get("rbt12"), 30_000_000L); eq(e.get("valor"), 53200); eq(e.get("aliquota_efetiva"), "5,32"); eq(e.get("faixa"), 2);
        // a company opened three months ago: average × 12
        Map<String,Long> young = new java.util.HashMap<>(); young.put("2026-10", 1_000_000L); young.put("2026-11", 2_000_000L); young.put("2026-12", 3_000_000L); young.put("2027-01", 1_000_000L); c.put("inicio", "2026-10"); eq(Das.estimate(c, young, y27).get("rbt12"), 24_000_000L);
        System.out.println("PASS " + n + " contas: dinheiro, datas, números falados, nomes e DAS em cada faixa");
    }
}
