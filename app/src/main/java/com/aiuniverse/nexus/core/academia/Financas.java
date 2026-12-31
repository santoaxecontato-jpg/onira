package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.business.Formula;
import com.aiuniverse.nexus.core.business.Shelf;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Contas do CFO. Só código, nunca IA. null quer dizer "não existe resultado" (divisor zero, dado faltando ou número impossível).
 * Contas em BigDecimal (16 dígitos); quem mostra o número arredonda para 2 casas, metade para cima ({@link #r2}).
 * O que já está em onira/negocios/indicadores.txt é calculado pela fórmula de lá ({@link #conta}), para haver um só número.
 * Percentuais entram e saem de 0 a 100.
 */
public final class Financas {
    private Financas() {}
    private static final MathContext MC = MathContext.DECIMAL64;
    static final BigDecimal CEM = BigDecimal.valueOf(100);

    public static BigDecimal n(double v) { return BigDecimal.valueOf(v); }
    /** Arredondamento declarado: 2 casas, metade para cima. */
    public static BigDecimal r2(BigDecimal v) { return v == null ? null : v.setScale(2, RoundingMode.HALF_UP); }
    private static BigDecimal div(BigDecimal a, BigDecimal b) { return a == null || b == null || b.signum() == 0 ? null : a.divide(b, MC); }
    private static BigDecimal pct(BigDecimal a, BigDecimal b) { BigDecimal x = div(a, b); return x == null ? null : x.multiply(CEM); }
    private static boolean neg(BigDecimal... v) { for (BigDecimal x : v) if (x == null || x.signum() < 0) return true; return false; }

    /** Calcula um indicador da biblioteca de negócios. Pares: nome do dado, valor. */
    public static BigDecimal conta(String indicador, Object... pares) {
        Map<String,Double> in = new HashMap<>();
        for (int i = 0; i + 1 < pares.length; i += 2) if (pares[i + 1] != null) in.put((String) pares[i], ((BigDecimal) pares[i + 1]).doubleValue());
        double v = new Formula(Shelf.get().indicators.get(indicador).get("conta")).value(in);
        return Double.isNaN(v) || Double.isInfinite(v) ? null : new BigDecimal(v, new MathContext(14));
    }

    /* ---- preço e margem ---- */
    /** Markup sobre o custo que dá essa margem sobre o preço. Margem de 100% ou mais não existe. */
    public static BigDecimal markupDaMargem(BigDecimal margemPct) { return margemPct == null || margemPct.signum() < 0 || margemPct.compareTo(CEM) >= 0 ? null : pct(margemPct, CEM.subtract(margemPct)); }
    public static BigDecimal margemDoMarkup(BigDecimal markupPct) { return neg(markupPct) ? null : pct(markupPct, CEM.add(markupPct)); }
    /** Markup divisor: preço = custo / (1 - (percentuais sobre o preço + margem desejada)). */
    public static BigDecimal precoDivisor(BigDecimal custo, BigDecimal sobrePrecoPct, BigDecimal margemPct) {
        if (neg(custo, sobrePrecoPct, margemPct) || custo.signum() == 0) return null;
        BigDecimal resto = CEM.subtract(sobrePrecoPct).subtract(margemPct);
        return resto.signum() <= 0 ? null : div(custo.multiply(CEM), resto);
    }
    /** O que uma unidade deixa: preço - custo - variáveis em reais - percentuais sobre o preço. */
    public static BigDecimal contribuicaoUnit(BigDecimal preco, BigDecimal custo, BigDecimal fixoPorUnidade, BigDecimal sobrePrecoPct) {
        if (neg(preco, custo, fixoPorUnidade, sobrePrecoPct)) return null;
        return preco.subtract(custo).subtract(fixoPorUnidade).subtract(preco.multiply(sobrePrecoPct).divide(CEM, MC));
    }
    public static BigDecimal margemPct(BigDecimal contribuicao, BigDecimal preco) { return contribuicao == null || preco == null || preco.signum() <= 0 ? null : pct(contribuicao, preco); }

    /* ---- ponto de equilíbrio contábil ---- */
    public static BigDecimal equilibrioReais(BigDecimal custoFixo, BigDecimal margemPct) {
        return neg(custoFixo) || margemPct == null || margemPct.signum() <= 0 || margemPct.compareTo(CEM) > 0 ? null : div(custoFixo.multiply(CEM), margemPct);
    }
    /** Unidades inteiras, arredondadas para cima: com uma a menos ainda há prejuízo. */
    public static BigDecimal equilibrioUnidades(BigDecimal custoFixo, BigDecimal contribuicaoUnit) {
        return neg(custoFixo) || contribuicaoUnit == null || contribuicaoUnit.signum() <= 0 ? null : custoFixo.divide(contribuicaoUnit, 0, RoundingMode.CEILING);
    }

    /* ---- DRE gerencial ---- */
    /** Linhas da DRE na ordem. Faltando receita bruta, custo da mercadoria ou custo fixo não há DRE; o resto, ausente, vale zero. */
    public static Map<String,BigDecimal> dre(BigDecimal bruta, BigDecimal deducoes, BigDecimal impostosVenda, BigDecimal cmv, BigDecimal variaveis, BigDecimal fixos, BigDecimal depreciacao, BigDecimal financeiro, BigDecimal impostosLucro) {
        if (neg(bruta, cmv, fixos)) return null;
        BigDecimal z = BigDecimal.ZERO, d = deducoes == null ? z : deducoes, i = impostosVenda == null ? z : impostosVenda, v = variaveis == null ? z : variaveis, dp = depreciacao == null ? z : depreciacao, f = financeiro == null ? z : financeiro, il = impostosLucro == null ? z : impostosLucro;
        if (neg(d, i, v, dp, il)) return null;
        Map<String,BigDecimal> m = new LinkedHashMap<>();
        BigDecimal liquida = bruta.subtract(d).subtract(i), lucroBruto = liquida.subtract(cmv), contrib = lucroBruto.subtract(v), ebitda = contrib.subtract(fixos), ebit = ebitda.subtract(dp), lucro = ebit.subtract(f).subtract(il);
        m.put("Receita bruta", bruta); m.put("(-) Devoluções e descontos", d); m.put("(-) Impostos sobre a venda", i); m.put("Receita líquida", liquida); m.put("(-) Custo das mercadorias", cmv); m.put("Lucro bruto", lucroBruto); m.put("(-) Despesas variáveis", v); m.put("Margem de contribuição", contrib); m.put("(-) Custos e despesas fixas", fixos); m.put("EBITDA", ebitda); m.put("(-) Depreciação e amortização", dp); m.put("Lucro operacional (EBIT)", ebit); m.put("(-) Resultado financeiro", f); m.put("(-) Impostos sobre o lucro", il); m.put("Lucro líquido", lucro);
        return m;
    }
    public static BigDecimal ebitda(BigDecimal lucroOperacional, BigDecimal depreciacaoAmortizacao) { return lucroOperacional == null || neg(depreciacaoAmortizacao) ? null : lucroOperacional.add(depreciacaoAmortizacao); }

    /* ---- fluxo de caixa projetado ---- */
    /** Entrada (+) ou saída (-) daqui a tantos dias. */
    public static final class Lanc { final int dias; final BigDecimal valor; public Lanc(int dias, BigDecimal valor) { this.dias = dias; this.valor = valor; } }
    public static final class Fluxo {
        public BigDecimal em30, em60, em90, menor; /** Dia do menor saldo, 0 = hoje. */ public int diaMenor;
        /** Primeiro dia com saldo negativo, ou -1. */ public int diaNegativo = -1;
    }
    /** Cada mês de 30 dias repete a entrada e a saída mensais, contadas no fim do mês; os avulsos entram no seu dia. */
    public static Fluxo fluxo(BigDecimal saldo, BigDecimal entradaMes, BigDecimal saidaMes, List<Lanc> avulsos) {
        if (saldo == null || neg(entradaMes, saidaMes)) return null;
        BigDecimal[] dia = new BigDecimal[91]; for (int i = 0; i <= 90; i++) dia[i] = BigDecimal.ZERO;
        for (int m = 30; m <= 90; m += 30) dia[m] = entradaMes.subtract(saidaMes);
        if (avulsos != null) for (Lanc l : avulsos) if (l.dias >= 0 && l.dias <= 90 && l.valor != null) dia[l.dias] = dia[l.dias].add(l.valor);
        Fluxo f = new Fluxo(); BigDecimal s = saldo; f.menor = saldo;
        for (int i = 0; i <= 90; i++) {
            s = s.add(dia[i]);
            if (s.compareTo(f.menor) < 0) { f.menor = s; f.diaMenor = i; }
            if (s.signum() < 0 && f.diaNegativo < 0) f.diaNegativo = i;
            if (i == 30) f.em30 = s; if (i == 60) f.em60 = s; if (i == 90) f.em90 = s;
        }
        return f;
    }

    /* ---- capital de giro e estoque ---- */
    /** Prazo médio em dias: saldo / movimento do período x dias do período. Serve para PMR, PMP e PME. */
    public static BigDecimal prazoMedio(BigDecimal saldoMedio, BigDecimal movimento, int dias) { return neg(saldoMedio, movimento) || dias <= 0 ? null : div(saldoMedio.multiply(n(dias)), movimento); }
    public static BigDecimal cicloOperacional(BigDecimal pme, BigDecimal pmr) { return pme == null || pmr == null ? null : pme.add(pmr); }
    public static BigDecimal cicloFinanceiro(BigDecimal pme, BigDecimal pmr, BigDecimal pmp) { return pme == null || pmr == null || pmp == null ? null : pme.add(pmr).subtract(pmp); }
    public static BigDecimal capitalGiro(BigDecimal receber, BigDecimal estoque, BigDecimal pagar) { return neg(receber, estoque, pagar) ? null : conta("capital_giro", "contas_receber", receber, "valor_estoque", estoque, "contas_pagar", pagar); }
    public static BigDecimal giro(BigDecimal cmv, BigDecimal estoque) { return neg(cmv, estoque) ? null : conta("giro_estoque", "cmv", cmv, "valor_estoque", estoque); }
    public static BigDecimal cobertura(BigDecimal estoque, BigDecimal cmv, int dias) { return neg(cmv, estoque) || dias <= 0 ? null : conta("cobertura_estoque", "valor_estoque", estoque, "cmv", cmv, "dias_periodo", n(dias)); }

    public static final class Item { public final String nome; public final BigDecimal valor; public BigDecimal parte, acumulado; public String classe; Item(String n, BigDecimal v) { nome = n; valor = v; } }
    /** Curva ABC: do maior para o menor; A enquanto o que veio antes soma menos de 80%, B menos de 95%, C o resto. */
    public static List<Item> curvaAbc(Map<String,BigDecimal> valores) {
        if (valores == null || valores.isEmpty()) return null;
        List<Item> l = new ArrayList<>(); BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String,BigDecimal> e : valores.entrySet()) { if (neg(e.getValue())) return null; l.add(new Item(e.getKey(), e.getValue())); total = total.add(e.getValue()); }
        if (total.signum() == 0) return null;
        l.sort((a, b) -> b.valor.compareTo(a.valor));
        BigDecimal antes = BigDecimal.ZERO;
        for (Item i : l) {
            BigDecimal p = pct(antes, total); i.classe = p.compareTo(n(80)) < 0 ? "A" : p.compareTo(n(95)) < 0 ? "B" : "C";
            antes = antes.add(i.valor); i.parte = pct(i.valor, total); i.acumulado = pct(antes, total);
        }
        return l;
    }

    /* ---- anúncio e cliente ---- */
    public static BigDecimal roasEquilibrio(BigDecimal margemAntesAdsPct) {
        if (margemAntesAdsPct == null || margemAntesAdsPct.signum() <= 0 || margemAntesAdsPct.compareTo(CEM) > 0) return null;
        return conta("roas_equilibrio", "receita_liquida", CEM, "cmv", CEM.subtract(margemAntesAdsPct), "variaveis_sem_ads", BigDecimal.ZERO);
    }
    public static BigDecimal roas(BigDecimal receita, BigDecimal gasto) { return neg(receita, gasto) ? null : conta("roas", "receita_atribuida", receita, "investimento_ads", gasto); }
    public static BigDecimal cac(BigDecimal ads, BigDecimal outros, BigDecimal clientesNovos) { return neg(ads, outros, clientesNovos) ? null : conta("cac", "investimento_ads", ads, "custo_aquisicao_extra", outros, "clientes_novos", clientesNovos); }
    public static BigDecimal ltv(BigDecimal ticket, BigDecimal comprasAno, BigDecimal anos, BigDecimal margemPct) {
        return neg(ticket, comprasAno, anos) || margemPct == null || margemPct.compareTo(CEM) > 0 ? null : conta("ltv", "ticket_medio_base", ticket, "compras_por_cliente_ano", comprasAno, "anos_de_relacao", anos, "margem_contribuicao_dec", margemPct.divide(CEM, MC));
    }
    /** Meses para o cliente devolver o que custou; não existe se ele não deixa nada por mês. */
    public static BigDecimal payback(BigDecimal cac, BigDecimal contribuicaoMensal) { return neg(cac) || contribuicaoMensal == null || contribuicaoMensal.signum() <= 0 ? null : conta("payback", "cac", cac, "contribuicao_mensal_por_cliente", contribuicaoMensal); }

    /* ---- endividamento ---- */
    public static BigDecimal endividamentoGeral(BigDecimal passivoExigivel, BigDecimal ativoTotal) { return neg(passivoExigivel, ativoTotal) ? null : pct(passivoExigivel, ativoTotal); }
    /** Anos de EBITDA para pagar a dívida líquida. Sem EBITDA positivo não existe. */
    public static BigDecimal dividaLiquidaEbitda(BigDecimal divida, BigDecimal caixa, BigDecimal ebitda) { return neg(divida, caixa) || ebitda == null || ebitda.signum() <= 0 ? null : div(divida.subtract(caixa), ebitda); }
    public static BigDecimal comprometimento(BigDecimal parcelaMes, BigDecimal receitaMes) { return neg(parcelaMes, receitaMes) ? null : pct(parcelaMes, receitaMes); }

    /* ---- desconto ---- */
    /** Margem (%) que sobra depois do desconto, sobre o preço novo. */
    public static BigDecimal margemComDesconto(BigDecimal margemPct, BigDecimal descontoPct) { return margemPct == null || neg(descontoPct) || descontoPct.compareTo(CEM) >= 0 ? null : pct(margemPct.subtract(descontoPct), CEM.subtract(descontoPct)); }
    /** Quanto (%) a mais precisa vender para deixar o mesmo dinheiro. Não existe se o desconto come toda a margem. */
    public static BigDecimal volumeParaEmpatar(BigDecimal margemPct, BigDecimal descontoPct) {
        if (margemPct == null || margemPct.signum() <= 0 || neg(descontoPct) || margemPct.compareTo(descontoPct) <= 0) return null;
        return pct(descontoPct, margemPct.subtract(descontoPct));
    }
}
