package com.aiuniverse.nexus.core.academia;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Contas de folha em BigDecimal, 2 casas, arredondamento HALF_UP em cada item. Tudo é ESTIMATIVA e valor BRUTO
 * (sem INSS, IRRF, pensão ou norma coletiva). Não paga, não desliga, não altera cadastro.
 */
public final class Folha {
    private Folha() {}

    public enum Regime { SIMPLES, SIMPLES_ANEXO_IV, MEI, PRESUMIDO_OU_REAL }
    public enum Tipo { SEM_JUSTA_CAUSA, PEDIDO_DEMISSAO, JUSTA_CAUSA, ACORDO }

    private static final BigDecimal DOZE = new BigDecimal(12), TRINTA = new BigDecimal(30);
    /** Hipóteses de estimativa: RAT médio (a lei fixa 1, 2 ou 3%) e contribuições a terceiros (varia pela atividade). */
    static final BigDecimal RAT_HIPOTESE = new BigDecimal("0.02"), TERCEIROS_HIPOTESE = new BigDecimal("0.058");

    static BigDecimal r(BigDecimal v) { return v.setScale(2, RoundingMode.HALF_UP); }
    private static BigDecimal pct(BigDecimal v, String p) { return r(v.multiply(new BigDecimal(p))); }
    private static BigDecimal fracao(BigDecimal salario, long num, BigDecimal den) { return salario.multiply(BigDecimal.valueOf(num)).divide(den, 2, RoundingMode.HALF_UP); }
    private static void valido(BigDecimal salario) { if (salario == null || salario.signum() <= 0) throw new IllegalArgumentException("Salário deve ser positivo"); }

    /** 13º proporcional: meses de 0 a 12 (Lei 4.090/1962: 1/12 por mês; 15 dias ou mais contam). */
    public static BigDecimal decimoTerceiro(BigDecimal salario, int meses) {
        valido(salario); if (meses < 0 || meses > 12) throw new IllegalArgumentException("Meses de 0 a 12");
        return fracao(salario, meses, DOZE);
    }
    /** Dias de férias pelas faltas injustificadas (CLT art. 130). Acima de 32 faltas não há direito. */
    public static int diasFerias(int faltas) { return faltas <= 5 ? 30 : faltas <= 14 ? 24 : faltas <= 23 ? 18 : faltas <= 32 ? 12 : 0; }
    /** Férias proporcionais com o terço (CF art. 7º XVII; CLT arts. 146 e 147). */
    public static BigDecimal ferias(BigDecimal salario, int meses) {
        valido(salario); if (meses < 0 || meses > 12) throw new IllegalArgumentException("Meses de 0 a 12");
        BigDecimal base = fracao(salario, meses, DOZE);
        return base.add(base.divide(new BigDecimal(3), 2, RoundingMode.HALF_UP));
    }
    /** Hora normal (salário / divisor) e hora extra com o adicional. */
    public static BigDecimal horaExtra(BigDecimal salario, int divisor, int adicionalPct, BigDecimal horas) {
        valido(salario); if (divisor <= 0 || adicionalPct < 50 || horas == null || horas.signum() < 0) throw new IllegalArgumentException("Dados da hora extra inválidos");
        return salario.multiply(BigDecimal.valueOf(100 + adicionalPct)).multiply(horas).divide(BigDecimal.valueOf(divisor).multiply(new BigDecimal(100)), 2, RoundingMode.HALF_UP);
    }
    /** Divisor do salário-hora (Decreto 13.173/2026, art. 5º): 220 antes, 210 com 42h, 200 com 40h. */
    public static int divisor(LocalDate d) { return d.isBefore(Escala.FASE_42) ? 220 : d.isBefore(Escala.FASE_40) ? 210 : 200; }

    /** Custo mensal com provisões. Itens na ordem; a chave "total" fecha. */
    public static Map<String, BigDecimal> custoMensal(BigDecimal salario, BigDecimal beneficios, Regime regime) {
        valido(salario); if (regime == null) throw new IllegalArgumentException("Regime não informado");
        BigDecimal b = beneficios == null ? BigDecimal.ZERO : beneficios;
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("salário", r(salario));
        BigDecimal d13 = fracao(salario, 1, DOZE), fer = ferias(salario, 1);
        m.put("provisão de 13º", d13); m.put("provisão de férias com 1/3", fer);
        BigDecimal base = salario.add(d13).add(fer);
        m.put("FGTS 8%", pct(base, "0.08"));
        if (regime == Regime.MEI) m.put("INSS patronal MEI 3%", pct(base, "0.03"));
        if (regime == Regime.SIMPLES_ANEXO_IV || regime == Regime.PRESUMIDO_OU_REAL) {
            m.put("INSS patronal 20%", pct(base, "0.20"));
            m.put("RAT 2% (hipótese)", r(base.multiply(RAT_HIPOTESE)));
        }
        if (regime == Regime.PRESUMIDO_OU_REAL) m.put("terceiros 5,8% (hipótese)", r(base.multiply(TERCEIROS_HIPOTESE)));
        if (b.signum() > 0) m.put("benefícios", r(b));
        BigDecimal total = BigDecimal.ZERO; for (BigDecimal v : m.values()) total = total.add(v);
        m.put("total", total);
        return m;
    }

    /** Aviso prévio em dias (Lei 12.506/2011): 30 mais 3 por ano completo, até 90. */
    public static int avisoDias(LocalDate admissao, LocalDate saida) {
        long anos = ChronoUnit.YEARS.between(admissao, saida.plusDays(1));
        return (int) Math.min(90, 30 + 3 * Math.max(0, anos));
    }

    public static final class Rescisao {
        public final Map<String, BigDecimal> verbas = new LinkedHashMap<>();
        public BigDecimal total = BigDecimal.ZERO, multaFgts = BigDecimal.ZERO, descontoAvisoPossivel = BigDecimal.ZERO;
        public int avisoDias, meses13, mesesFerias;
        public LocalDate fimProjetado;
        public boolean fgtsEstimado;
        private void soma(String nome, BigDecimal v) { if (v.signum() > 0) { verbas.put(nome, v); total = total.add(v); } }
    }

    /**
     * Rescisão simplificada de contrato por prazo indeterminado, aviso não trabalhado.
     * @param saida último dia trabalhado
     * @param feriasVencidas períodos completos ainda não gozados (sem dobra)
     * @param saldoFgts saldo para fins rescisórios, ou null para estimar
     */
    public static Rescisao rescisao(Tipo tipo, BigDecimal salario, LocalDate admissao, LocalDate saida, int feriasVencidas, BigDecimal saldoFgts) {
        valido(salario);
        if (tipo == null || admissao == null || saida == null || saida.isBefore(admissao) || feriasVencidas < 0 || feriasVencidas > 5)
            throw new IllegalArgumentException("Dados da rescisão inválidos");
        Rescisao x = new Rescisao();
        x.avisoDias = tipo == Tipo.SEM_JUSTA_CAUSA || tipo == Tipo.ACORDO ? avisoDias(admissao, saida) : 0;
        int pagos = tipo == Tipo.ACORDO ? x.avisoDias / 2 : x.avisoDias;
        x.fimProjetado = saida.plusDays(pagos);
        int dia = saida.getDayOfMonth() == saida.lengthOfMonth() ? 30 : saida.getDayOfMonth();
        // admissão no meio do mês de saída conta só os dias trabalhados
        if (YearMonth.from(admissao).equals(YearMonth.from(saida))) dia = Math.min(30, saida.getDayOfMonth() - admissao.getDayOfMonth() + 1);
        x.soma("saldo de salário (" + dia + " dias)", fracao(salario, dia, TRINTA));
        BigDecimal aviso = pagos > 0 ? fracao(salario, pagos, TRINTA) : BigDecimal.ZERO;
        x.soma("aviso prévio indenizado (" + pagos + " dias)", aviso);
        BigDecimal d13 = BigDecimal.ZERO;
        if (tipo != Tipo.JUSTA_CAUSA) {
            x.meses13 = meses13(admissao, saida, x.fimProjetado);
            d13 = fracao(salario, x.meses13, DOZE);
            x.soma(x.meses13 <= 12 ? "13º proporcional (" + x.meses13 + "/12)" : "13º (12/12 do ano da saída mais " + (x.meses13 - 12) + "/12 do seguinte, pelo aviso)", d13);
        }
        int anos = (int) ChronoUnit.YEARS.between(admissao, x.fimProjetado.plusDays(1));
        int adquiridosNoAviso = anos - (int) ChronoUnit.YEARS.between(admissao, saida.plusDays(1));
        int vencidas = feriasVencidas + Math.max(0, adquiridosNoAviso);
        if (vencidas > 0) x.soma("férias vencidas com 1/3 (" + vencidas + ")", ferias(salario, 12).multiply(BigDecimal.valueOf(vencidas)));
        if (tipo != Tipo.JUSTA_CAUSA) {
            LocalDate ini = admissao.plusYears(anos);
            int m = 0; while (!ini.plusMonths(m + 1L).minusDays(1).isAfter(x.fimProjetado)) m++;
            if (ChronoUnit.DAYS.between(ini.plusMonths(m), x.fimProjetado.plusDays(1)) >= 15) m++;
            x.mesesFerias = Math.min(12, m);
            x.soma("férias proporcionais com 1/3 (" + x.mesesFerias + "/12)", ferias(salario, x.mesesFerias));
        }
        if (tipo == Tipo.PEDIDO_DEMISSAO) x.descontoAvisoPossivel = r(salario);
        if (tipo == Tipo.SEM_JUSTA_CAUSA || tipo == Tipo.ACORDO) {
            BigDecimal base = saldoFgts;
            if (base == null) {
                long meses = Math.max(0, ChronoUnit.MONTHS.between(admissao, saida));
                base = salario.multiply(BigDecimal.valueOf(meses)).multiply(new BigDecimal(13)).divide(DOZE, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("0.08"));
                x.fgtsEstimado = true;
            }
            BigDecimal rescisorio = pct(fracao(salario, dia, TRINTA).add(aviso).add(d13), "0.08");
            x.multaFgts = pct(r(base).add(rescisorio), tipo == Tipo.ACORDO ? "0.20" : "0.40");
            x.soma("multa do FGTS " + (tipo == Tipo.ACORDO ? "20%" : "40%") + " (depositada no FGTS)", x.multaFgts);
        }
        return x;
    }

    private static int meses13(LocalDate admissao, LocalDate saida, LocalDate fim) {
        LocalDate inicio = LocalDate.of(saida.getYear(), 1, 1);
        if (admissao.isAfter(inicio)) inicio = admissao;
        int n = 0;
        for (YearMonth m = YearMonth.from(inicio); !m.isAfter(YearMonth.from(fim)); m = m.plusMonths(1)) {
            LocalDate a = m.atDay(1).isBefore(inicio) ? inicio : m.atDay(1), b = m.atEndOfMonth().isAfter(fim) ? fim : m.atEndOfMonth();
            if (ChronoUnit.DAYS.between(a, b) + 1 >= 15) n++;
        }
        return n;
    }

    /** Rotatividade em %: ((admissões + desligamentos) / 2) / quadro médio. Null se o quadro for zero. */
    public static BigDecimal rotatividade(int admissoes, int desligamentos, int quadro) {
        if (quadro <= 0 || admissoes < 0 || desligamentos < 0) return null;
        return BigDecimal.valueOf((admissoes + desligamentos) * 50L).divide(BigDecimal.valueOf(quadro), 2, RoundingMode.HALF_UP);
    }
    /** Absenteísmo em %: horas perdidas / horas previstas. Null se não houver horas previstas. */
    public static BigDecimal absenteismo(BigDecimal perdidas, BigDecimal previstas) {
        if (perdidas == null || previstas == null || previstas.signum() <= 0 || perdidas.signum() < 0) return null;
        return perdidas.multiply(new BigDecimal(100)).divide(previstas, 2, RoundingMode.HALF_UP);
    }
}
