package com.aiuniverse.nexus.core.academia;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Simulador de split payment: venda → parte retida de CBS/IBS → líquido → efeito no caixa.
 *  A retenção NÃO é o imposto final devido: créditos e outras formas de pagamento mudam o saldo. */
final class SplitSimulador {
    private SplitSimulador() {}
    static final BigDecimal CBS_2027 = new BigDecimal("0.104"), IBS_2027 = new BigDecimal("0.001");

    static final class Split {
        BigDecimal venda, taxaMeio, retido, liquido, aliquota, capital;
        int dias;
        final List<BigDecimal> parcelasRetidas = new ArrayList<>(), parcelasLiquidas = new ArrayList<>();
    }
    /** @param venda preço cobrado, com CBS/IBS dentro (o tributo é calculado por fora: venda × a ÷ (1 + a)).
     *  @param aliquota CBS + IBS em fração. @param taxa tarifa do meio de pagamento em fração (não é tributo).
     *  @param parcelas a segregação é proporcional em cada uma (LC 214, art. 34); o centavo que sobra vai na última.
     *  @param dias dias entre o recebimento e a data em que o tributo seria pago sem split (hipótese).
     *  Null se algum número não faz sentido. */
    static Split simular(BigDecimal venda, BigDecimal aliquota, BigDecimal taxa, int parcelas, int dias) {
        if (venda == null || venda.signum() <= 0 || aliquota == null || aliquota.signum() < 0 || aliquota.compareTo(BigDecimal.ONE) >= 0
                || taxa == null || taxa.signum() < 0 || taxa.compareTo(BigDecimal.ONE) >= 0 || parcelas < 1 || parcelas > 48 || dias < 0 || dias > 365) return null;
        Split s = new Split(); s.venda = venda.setScale(2, RoundingMode.HALF_UP); s.aliquota = aliquota; s.dias = dias;
        s.retido = s.venda.multiply(aliquota).divide(BigDecimal.ONE.add(aliquota), 2, RoundingMode.HALF_UP);
        s.taxaMeio = s.venda.multiply(taxa).setScale(2, RoundingMode.HALF_UP);
        s.liquido = s.venda.subtract(s.retido).subtract(s.taxaMeio);
        if (s.liquido.signum() < 0) return null;
        BigDecimal n = BigDecimal.valueOf(parcelas);
        BigDecimal r = s.retido.divide(n, 2, RoundingMode.DOWN), l = s.liquido.divide(n, 2, RoundingMode.DOWN);
        for (int i = 1; i <= parcelas; i++) {
            boolean ultima = i == parcelas; BigDecimal antes = BigDecimal.valueOf(i - 1);
            s.parcelasRetidas.add(ultima ? s.retido.subtract(r.multiply(antes)) : r);
            s.parcelasLiquidas.add(ultima ? s.liquido.subtract(l.multiply(antes)) : l);
        }
        // capital de giro a repor se a venda se repete todo mês: o retido deixa de ficar no caixa por "dias" dias
        s.capital = s.retido.multiply(BigDecimal.valueOf(dias)).divide(BigDecimal.valueOf(30), 2, RoundingMode.HALF_UP);
        return s;
    }
}
