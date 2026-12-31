package com.aiuniverse.nexus.core.academia;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Motor do DAS do Simples Nacional (Anexos I a V). Fórmula: (RBT12 × nominal − parcela) ÷ RBT12 (LC 123, art. 18, § 1º-A).
 *  Arredonda uma vez, meio para cima, no centavo. Estimativa: não considera ST, monofásico, retenções nem exportação. */
final class TribDas {
    private TribDas() {}
    static final BigDecimal SUBLIMITE = new BigDecimal("3600000"), TETO = new BigDecimal("4800000"), FATOR_R = new BigDecimal("0.28");

    static final class Periodo { YearMonth de, ate; String ato; final Map<String, List<BigDecimal[]>> anexos = new HashMap<>(); }
    private static List<Periodo> periodos;

    static synchronized List<Periodo> periodos() {
        if (periodos != null) return periodos;
        List<Periodo> l = new ArrayList<>(); Periodo atual = null;
        try (InputStream in = TribDas.class.getResourceAsStream("/onira/academia/tributario-tabelas.txt")) {
            if (in == null) throw new IllegalStateException("Falta a tabela do Simples");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String x; (x = r.readLine()) != null; ) {
                if (x.isBlank() || x.startsWith("#")) continue;
                String[] p = x.split(" ");
                if (p[0].equals("periodo")) { atual = new Periodo(); atual.de = YearMonth.parse(p[1]); atual.ate = YearMonth.parse(p[2]); atual.ato = x.substring(("periodo " + p[1] + " " + p[2] + " ").length()); l.add(atual); continue; }
                if (atual == null) throw new IllegalStateException("Tabela sem período");
                List<BigDecimal[]> faixas = new ArrayList<>();
                for (int i = 1; i < p.length; i++) { String[] f = p[i].split(":"); faixas.add(new BigDecimal[]{new BigDecimal(f[0]), new BigDecimal(f[1]).movePointLeft(2), new BigDecimal(f[2])}); }
                atual.anexos.put(p[0], faixas);
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        return periodos = l;
    }
    static Periodo periodo(YearMonth m) { for (Periodo p : periodos()) if (!m.isBefore(p.de) && !m.isAfter(p.ate)) return p; return null; }

    static final class Das { String anexo, ato; int faixa; BigDecimal rbt12, nominal, deduzir, efetiva, valor; boolean acimaSublimite; }

    /** Null = sem resultado: sem tabela para o mês, anexo desconhecido, número negativo ou RBT12 acima do teto.
     *  RBT12 zero (início) usa a alíquota nominal da 1ª faixa. */
    static Das calcular(String anexo, BigDecimal rbt12, BigDecimal receitaMes, YearMonth competencia) {
        Periodo p = periodo(competencia);
        if (p == null || rbt12 == null || receitaMes == null || rbt12.signum() < 0 || receitaMes.signum() < 0 || rbt12.compareTo(TETO) > 0) return null;
        List<BigDecimal[]> faixas = p.anexos.get(anexo); if (faixas == null) return null;
        int i = 0; while (i < faixas.size() - 1 && rbt12.compareTo(faixas.get(i)[0]) > 0) i++;
        BigDecimal[] f = faixas.get(i);
        Das d = new Das(); d.anexo = anexo; d.ato = p.ato; d.faixa = i + 1; d.rbt12 = rbt12; d.nominal = f[1]; d.deduzir = f[2];
        d.efetiva = rbt12.signum() == 0 ? f[1] : rbt12.multiply(f[1]).subtract(f[2]).divide(rbt12, MathContext.DECIMAL64);
        d.valor = receitaMes.multiply(d.efetiva, MathContext.DECIMAL64).setScale(2, RoundingMode.HALF_UP);
        d.acimaSublimite = rbt12.compareTo(SUBLIMITE) > 0;
        return d;
    }
    /** Fator R com duas casas sem arredondar (Manual do PGDAS-D, 8.2.1, com os casos de zero). Null se faltar número. */
    static BigDecimal fatorR(BigDecimal folha12, BigDecimal rbt12) {
        if (folha12 == null || rbt12 == null || folha12.signum() < 0 || rbt12.signum() < 0) return null;
        if (folha12.signum() == 0) return new BigDecimal("0.01");
        if (rbt12.signum() == 0) return FATOR_R;
        return folha12.divide(rbt12, 2, RoundingMode.DOWN);
    }
    static String anexoPeloFatorR(BigDecimal r) { return r.compareTo(FATOR_R) >= 0 ? "III" : "V"; }

    /** Receita acumulada de 12 meses para a competência. Até fev/2027: os 12 meses anteriores. De mar/2027 em diante:
     *  os 12 meses antes do mês anterior (LC 214, art. 517; Res. CGSN 200/2026). Início de atividade: 1º mês × 12, depois média × 12.
     *  Null quando falta algum mês (mês sem venda se informa como zero). */
    static BigDecimal rbt12(Map<YearMonth, BigDecimal> receitas, YearMonth competencia, YearMonth abertura) {
        if (abertura != null && competencia.isBefore(abertura)) return null;
        if (abertura != null && competencia.equals(abertura)) { BigDecimal v = receitas.get(competencia); return v == null ? null : v.multiply(BigDecimal.valueOf(12)); }
        boolean novo = !competencia.isBefore(YearMonth.of(2027, 3));
        BigDecimal soma = BigDecimal.ZERO; int n = 0;
        if (abertura != null && abertura.isAfter(competencia.minusMonths(12))) {
            for (YearMonth m = abertura; m.isBefore(competencia); m = m.plusMonths(1)) { BigDecimal v = receitas.get(m); if (v == null) return null; soma = soma.add(v); n++; }
            return soma.multiply(BigDecimal.valueOf(12)).divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
        }
        YearMonth fim = competencia.minusMonths(novo ? 2 : 1);
        for (int i = 11; i >= 0; i--) { BigDecimal v = receitas.get(fim.minusMonths(i)); if (v == null) return null; soma = soma.add(v); }
        return soma;
    }
}
