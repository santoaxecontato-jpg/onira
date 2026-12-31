package com.aiuniverse.nexus.core.academia;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.YearMonth;

/** Comparação ANUAL e simplificada Simples × Lucro Presumido. Supõe receita igual em todos os meses.
 *  Fora da conta: RAT, terceiros, FGTS, IPI, ICMS-ST, DIFAL, monofásico, créditos de ICMS, retenções e benefícios locais. */
final class TribCompara {
    private TribCompara() {}
    static final class Comparacao { BigDecimal simples, presumido, irpj, csll, consumo, cpp, icmsIss, cppAnexoIV; TribDas.Das das; }

    private static BigDecimal c(BigDecimal v) { return v.setScale(2, RoundingMode.HALF_UP); }

    /** @param servico serviço (presunção 32%/32%) ou comércio e indústria (8%/12%), Lei 9.249, arts. 15 e 20.
     *  @param icmsIss fração informada pela pessoa (0.18 = 18%) usada só no Presumido.
     *  @param comprasComCredito null = regra com PIS 0,65% e Cofins 3% (até fev/2027); número = cenário CBS 10,4% + IBS 0,1% sobre receita menos compras. */
    static Comparacao comparar(String anexo, BigDecimal receitaAno, BigDecimal folhaAno, boolean servico, BigDecimal icmsIss, BigDecimal comprasComCredito) {
        if (receitaAno == null || folhaAno == null || icmsIss == null || receitaAno.signum() <= 0 || folhaAno.signum() < 0 || icmsIss.signum() < 0 || icmsIss.compareTo(BigDecimal.ONE) >= 0) return null;
        TribDas.Das d = TribDas.calcular(anexo, receitaAno, receitaAno, comprasComCredito == null ? YearMonth.of(2026, 12) : YearMonth.of(2027, 3));
        if (d == null) return null; // acima de R$ 4,8 milhões não existe Simples para comparar
        Comparacao x = new Comparacao(); x.das = d;
        x.cppAnexoIV = anexo.equals("IV") ? c(folhaAno.multiply(new BigDecimal("0.20"))) : BigDecimal.ZERO.setScale(2);
        x.simples = d.valor.add(x.cppAnexoIV);
        BigDecimal baseIr = receitaAno.multiply(new BigDecimal(servico ? "0.32" : "0.08"), MathContext.DECIMAL64);
        BigDecimal excedente = baseIr.subtract(new BigDecimal("240000")).max(BigDecimal.ZERO);
        x.irpj = c(baseIr.multiply(new BigDecimal("0.15")).add(excedente.multiply(new BigDecimal("0.10"))));
        x.csll = c(receitaAno.multiply(new BigDecimal(servico ? "0.32" : "0.12")).multiply(new BigDecimal("0.09")));
        x.consumo = comprasComCredito == null ? c(receitaAno.multiply(new BigDecimal("0.0365")))
            : c(receitaAno.subtract(comprasComCredito).max(BigDecimal.ZERO).multiply(new BigDecimal("0.105")));
        x.cpp = c(folhaAno.multiply(new BigDecimal("0.20")));
        x.icmsIss = c(receitaAno.multiply(icmsIss));
        x.presumido = x.irpj.add(x.csll).add(x.consumo).add(x.cpp).add(x.icmsIss);
        return x;
    }
}
