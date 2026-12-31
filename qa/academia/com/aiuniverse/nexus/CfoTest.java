package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.academia.Alerta;
import com.aiuniverse.nexus.core.academia.Alertas;
import com.aiuniverse.nexus.core.academia.Cfo;
import com.aiuniverse.nexus.core.academia.Contexto;
import com.aiuniverse.nexus.core.academia.Financas;
import com.aiuniverse.nexus.core.academia.Resposta;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** CFO: fórmulas conferidas à mão, alertas e o exame da área. Só empresas inventadas. */
public final class CfoTest {
    private static int ok, falhas;
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 31);
    private static void v(boolean c, String nome) { if (c) ok++; else { falhas++; System.out.println("FALHOU: " + nome); } }
    private static BigDecimal n(double x) { return Financas.n(x); }
    /** Valor esperado, conferido à mão, a 2 casas. */
    private static void igual(BigDecimal veio, String esperado, String nome) { v(veio != null && Financas.r2(veio).compareTo(new BigDecimal(esperado)) == 0, nome + " = " + esperado + ", veio " + veio); }
    private static void nada(BigDecimal veio, String nome) { v(veio == null, nome + " não deveria existir, veio " + veio); }
    private static BigDecimal z() { return BigDecimal.ZERO; }

    public static void main(String[] args) throws Exception {
        formulas(); alertas(); pedidos(); exame();
        System.out.println("CfoTest: " + ok + " ok, " + falhas + " falhas");
        if (falhas > 0) System.exit(1);
    }

    private static void formulas() {
        igual(Financas.markupDaMargem(n(30)), "42.86", "markup de margem 30");
        igual(Financas.margemDoMarkup(n(100)), "50.00", "margem de markup 100");
        nada(Financas.markupDaMargem(n(100)), "markup de margem 100"); nada(Financas.markupDaMargem(n(150)), "markup de margem 150"); nada(Financas.margemDoMarkup(null), "markup faltando");
        igual(Financas.precoDivisor(n(30), n(20), n(20)), "50.00", "preço divisor");
        igual(Financas.precoDivisor(n(33), n(17), n(15)), "48.53", "preço divisor com arredondamento"); // 33 / 0,68 = 48,5294
        nada(Financas.precoDivisor(n(10), n(60), n(40)), "divisor zero"); nada(Financas.precoDivisor(n(10), n(80), n(40)), "divisor negativo"); nada(Financas.precoDivisor(null, n(1), n(1)), "custo faltando"); nada(Financas.precoDivisor(z(), n(1), n(1)), "custo zero");
        igual(Financas.contribuicaoUnit(n(100), n(60), n(2), n(5)), "33.00", "contribuição unitária");
        igual(Financas.margemPct(n(33), n(100)), "33.00", "margem %"); nada(Financas.margemPct(n(1), z()), "preço zero"); nada(Financas.contribuicaoUnit(null, z(), z(), z()), "preço faltando");
        igual(Financas.equilibrioReais(n(8000), n(40)), "20000.00", "PE em reais");
        nada(Financas.equilibrioReais(n(8000), z()), "PE margem zero"); nada(Financas.equilibrioReais(n(8000), n(-5)), "PE margem negativa"); nada(Financas.equilibrioReais(null, n(40)), "PE sem fixo"); nada(Financas.equilibrioReais(n(1), n(101)), "PE margem 101");
        igual(Financas.equilibrioUnidades(n(6000), n(20)), "300", "PE unidades"); igual(Financas.equilibrioUnidades(n(1000), n(30)), "34", "PE unidades para cima"); nada(Financas.equilibrioUnidades(n(1000), z()), "PE unidade sem contribuição");
        // O PE daqui e o da biblioteca de indicadores são o mesmo número: receita 50 mil, contribuição 40%, fixo 8 mil.
        igual(Financas.conta("ponto_equilibrio", "custos_fixos", n(8000), "receita_liquida", n(50000), "cmv", n(25000), "variaveis_sem_ads", n(3000), "investimento_ads", n(2000)), "20000.00", "PE da biblioteca");
        nada(Financas.conta("ponto_equilibrio", "custos_fixos", n(8000)), "biblioteca sem dado");

        Map<String,BigDecimal> d = Financas.dre(n(120000), n(5000), n(7000), n(48000), n(12000), n(30000), n(2000), n(1000), n(3000));
        igual(d.get("Receita líquida"), "108000.00", "DRE líquida"); igual(d.get("Lucro bruto"), "60000.00", "DRE bruto"); igual(d.get("Margem de contribuição"), "48000.00", "DRE contribuição"); igual(d.get("EBITDA"), "18000.00", "DRE EBITDA"); igual(d.get("Lucro operacional (EBIT)"), "16000.00", "DRE EBIT"); igual(d.get("Lucro líquido"), "12000.00", "DRE lucro");
        v(Financas.dre(n(1), null, null, null, null, n(1), null, null, null) == null, "DRE sem custo da mercadoria");
        igual(Financas.ebitda(n(16000), n(2000)), "18000.00", "EBITDA"); nada(Financas.ebitda(n(1), null), "EBITDA sem depreciação"); igual(Financas.ebitda(n(-1000), n(400)), "-600.00", "EBITDA negativo");

        Financas.Fluxo f = Financas.fluxo(n(10000), n(20000), n(25000), null);
        igual(f.em30, "5000.00", "caixa 30"); igual(f.em60, "0.00", "caixa 60"); igual(f.em90, "-5000.00", "caixa 90"); v(f.diaNegativo == 90 && f.diaMenor == 90, "dia negativo 90");
        f = Financas.fluxo(n(1000), n(3000), n(3000), Arrays.asList(new Financas.Lanc(10, n(-1500)), new Financas.Lanc(20, n(2000))));
        igual(f.menor, "-500.00", "menor saldo no meio"); v(f.diaNegativo == 10 && f.diaMenor == 10, "dia do aperto"); igual(f.em30, "1500.00", "caixa com avulsos");
        v(Financas.fluxo(null, z(), z(), null) == null && Financas.fluxo(z(), n(-1), z(), null) == null, "fluxo sem saldo ou negativo");

        igual(Financas.prazoMedio(n(20000), n(20000), 30), "30.00", "PMR"); igual(Financas.prazoMedio(n(30000), n(20000), 30), "45.00", "PME"); igual(Financas.prazoMedio(n(15000), n(18000), 30), "25.00", "PMP");
        nada(Financas.prazoMedio(n(1), z(), 30), "prazo sem movimento"); nada(Financas.prazoMedio(n(1), n(1), 0), "prazo sem dias");
        igual(Financas.cicloOperacional(n(45), n(30)), "75.00", "ciclo operacional"); igual(Financas.cicloFinanceiro(n(45), n(30), n(25)), "50.00", "ciclo financeiro"); nada(Financas.cicloFinanceiro(n(45), null, n(25)), "ciclo sem PMR");
        igual(Financas.capitalGiro(n(20000), n(30000), n(15000)), "35000.00", "capital de giro"); nada(Financas.capitalGiro(n(1), null, n(1)), "capital de giro sem estoque");
        igual(Financas.giro(n(30000), n(10000)), "3.00", "giro"); nada(Financas.giro(n(1), z()), "giro sem estoque");
        igual(Financas.cobertura(n(10000), n(30000), 30), "10.00", "cobertura"); nada(Financas.cobertura(n(1), z(), 30), "cobertura sem venda");

        Map<String,BigDecimal> itens = new LinkedHashMap<>(); itens.put("adesivo", n(40)); itens.put("caneca", n(700)); itens.put("chaveiro", n(60)); itens.put("camiseta", n(200));
        List<Financas.Item> abc = Financas.curvaAbc(itens); String s = ""; for (Financas.Item i : abc) s += i.nome + "=" + i.classe + " ";
        v(s.equals("caneca=A camiseta=A chaveiro=B adesivo=C "), "curva ABC: " + s); igual(abc.get(0).parte, "70.00", "parte ABC"); igual(abc.get(3).acumulado, "100.00", "acumulado ABC");
        v(Financas.curvaAbc(new LinkedHashMap<>()) == null, "ABC vazia"); itens.clear(); itens.put("x", z()); v(Financas.curvaAbc(itens) == null, "ABC total zero");

        igual(Financas.roasEquilibrio(n(40)), "2.50", "ROAS equilíbrio"); igual(Financas.roasEquilibrio(n(25)), "4.00", "ROAS equilíbrio 25"); nada(Financas.roasEquilibrio(z()), "ROAS sem margem"); nada(Financas.roasEquilibrio(n(150)), "ROAS margem 150");
        igual(Financas.roas(n(9000), n(3000)), "3.00", "ROAS"); nada(Financas.roas(n(1), z()), "ROAS gasto zero");
        igual(Financas.cac(n(2000), n(500), n(50)), "50.00", "CAC"); nada(Financas.cac(n(1), z(), z()), "CAC sem cliente"); nada(Financas.cac(null, z(), n(1)), "CAC sem gasto");
        igual(Financas.ltv(n(100), n(4), n(2), n(30)), "240.00", "LTV"); nada(Financas.ltv(n(100), n(4), null, n(30)), "LTV sem anos");
        igual(Financas.payback(n(120), n(40)), "3.00", "payback"); nada(Financas.payback(n(120), z()), "payback sem contribuição");
        igual(Financas.endividamentoGeral(n(60000), n(100000)), "60.00", "endividamento"); nada(Financas.endividamentoGeral(n(1), z()), "ativo zero");
        igual(Financas.dividaLiquidaEbitda(n(50000), n(10000), n(20000)), "2.00", "dívida líquida/EBITDA"); nada(Financas.dividaLiquidaEbitda(n(1), z(), n(-1)), "EBITDA negativo");
        igual(Financas.comprometimento(n(3000), n(30000)), "10.00", "comprometimento"); nada(Financas.comprometimento(n(1), z()), "receita zero");
        igual(Financas.margemComDesconto(n(40), n(10)), "33.33", "margem com desconto"); igual(Financas.volumeParaEmpatar(n(40), n(10)), "33.33", "volume"); nada(Financas.volumeParaEmpatar(n(10), n(10)), "desconto come a margem"); nada(Financas.margemComDesconto(n(40), n(100)), "desconto 100");
    }

    private static Map<String,String> m(String... kv) { Map<String,String> x = new HashMap<>(); for (int i = 0; i < kv.length; i += 2) x.put(kv[i], kv[i + 1]); return x; }
    private static String ids(List<Alerta> l) { StringBuilder b = new StringBuilder(); for (Alerta a : l) b.append(a.id).append(':').append(a.nivel).append(' '); return b.toString().trim(); }

    private static void alertas() {
        v(Alertas.avaliar(m(), HOJE).isEmpty(), "sem dado, sem alerta");
        List<Alerta> l = Alertas.avaliar(m("saldo_inicial", "1.000,00", "recebimentos_previstos", "2000", "pagamentos_previstos", "5000", "caixa_60", "-9000"), HOJE);
        v(ids(l).equals("caixa_negativo:CRITICO"), "um só alerta de caixa: " + ids(l)); v(l.get(0).evidencia.contains("-R$ 2.000,00"), "evidência do caixa");
        v(ids(Alertas.avaliar(m("caixa_90", "-1"), HOJE)).equals("caixa_negativo:IMPORTANTE"), "caixa em 90 dias");
        l = Alertas.avaliar(m("receita_liquida", "60000", "receita_liquida_anterior", "50000", "margem_contribuicao_pct", "25", "margem_contribuicao_pct_anterior", "35", "periodo", "novembro/2026", "periodo_anterior", "outubro/2026"), HOJE);
        v(ids(l).equals("margem:URGENTE"), "vende mais e ganha menos: " + ids(l)); v(l.get(0).evidencia.contains("R$ 50.000,00") && l.get(0).evidencia.contains("novembro/2026") && l.get(0).falar().contains("não prova causa"), "evidência com números e data");
        v(ids(Alertas.avaliar(m("receita_liquida", "80000", "receita_liquida_anterior", "50000", "margem_contribuicao_pct", "30", "margem_contribuicao_pct_anterior", "35"), HOJE)).equals("margem:IMPORTANTE"), "margem cai, dinheiro sobe");
        v(ids(Alertas.avaliar(m("margem_contribuicao_pct", "-3", "margem_contribuicao_pct_anterior", "20", "receita_liquida", "10", "receita_liquida_anterior", "5"), HOJE)).equals("margem:CRITICO"), "margem negativa não duplica");
        v(ids(Alertas.avaliar(m("estoque_parado", "7000", "valor_estoque", "10000", "cmv", "100", "dias_periodo", "30"), HOJE)).equals("estoque_parado:URGENTE"), "estoque parado sem duplicar");
        v(ids(Alertas.avaliar(m("receita_atribuida", "3000", "investimento_ads", "1000", "margem_antes_ads_pct", "25"), HOJE)).equals("roas:URGENTE"), "ROAS abaixo do equilíbrio");
        v(ids(Alertas.avaliar(m("roas", "8", "roas_equilibrio", "2", "anunciados_sem_estoque", "0"), HOJE)).equals("roas_folga:OPORTUNIDADE"), "ROAS com folga");
        v(ids(Alertas.avaliar(m("roas", "8", "roas_equilibrio", "2", "anunciados_sem_estoque", "2"), HOJE)).equals("anuncio_sem_estoque:URGENTE"), "sem estoque não sugere verba");
        v(ids(Alertas.avaliar(m("maior_cliente_pct", "55"), HOJE)).equals("concentracao:URGENTE"), "concentração");
        v(ids(Alertas.avaliar(m("maiores_5_clientes_pct", "65"), HOJE)).equals("concentracao:IMPORTANTE"), "concentração dos cinco");
        v(ids(Alertas.avaliar(m("custos_fixos", "12000", "custos_fixos_anterior", "10000", "receita_liquida", "30000", "receita_liquida_anterior", "30000"), HOJE)).equals("despesas:IMPORTANTE"), "despesa sem receita");
        v(ids(Alertas.avaliar(m("receita_liquida", "70000", "receita_liquida_anterior", "50000", "saldo_inicial", "5000", "saldo_inicial_anterior", "20000"), HOJE)).equals("capital_giro:IMPORTANTE"), "cresce sem caixa");
        v(ids(Alertas.avaliar(m("contas_vencidas", "3000", "contas_receber", "10000"), HOJE)).equals("inadimplencia:URGENTE"), "inadimplência");
        v(ids(Alertas.avaliar(m("horas_extras", "40", "horas_extras_anterior", "20", "dados_de", "2026-09-30"), HOJE)).equals("horas_extras:INFORMATIVO dados_antigos:INFORMATIVO"), "informativos");
        v(Alertas.avaliar(m("receita_liquida", "abc", "custos_fixos", "1", "custos_fixos_anterior", "0"), HOJE).isEmpty(), "lixo e divisor zero não geram alerta");
        l = Alertas.avaliar(m("maior_cliente_pct", "55", "caixa_30", "-1", "horas_extras", "4", "horas_extras_anterior", "1"), HOJE);
        v(ids(l).equals("caixa_negativo:CRITICO concentracao:URGENTE horas_extras:INFORMATIVO"), "ordem por gravidade: " + ids(l));
        Map<String,String> avisados = new HashMap<>();
        v(Alertas.novos(l, avisados, HOJE).size() == 3 && Alertas.novos(l, avisados, HOJE.plusDays(1)).isEmpty() && Alertas.novos(l, avisados, HOJE.plusDays(3)).size() == 3, "silêncio de três dias");
        Map<String,String> a2 = new HashMap<>(); Alertas.novos(Alertas.avaliar(m("caixa_90", "-1"), HOJE), a2, HOJE);
        v(Alertas.novos(Alertas.avaliar(m("caixa_30", "-1"), HOJE), a2, HOJE).size() == 1, "piorou, avisa de novo");
    }

    private static void pedidos() {
        Cfo c = new Cfo();
        for (String s : new String[]{"ligue a lanterna", "quanto gastei este mês", "anote que paguei 50 de luz", "que horas são", "marque dentista amanhã às 10", "o que é fotossíntese", "toque uma música", "quanto é 15% de 230", "me lembre de pagar o boleto amanhã", "qual a margem da página", "pague o boleto do banco", "quanto é 15% de desconto", "quanto fica R$ 230 com 15% de desconto", "Dados inventados. Nenhum número aqui é real."}) v(c.responder(s, Contexto.em(HOJE)) == null, "não é do CFO: " + s);
        v(c.responder("", null) == null && c.responder(null, null) == null, "vazio");
        Resposta r = c.responder("qual meu ponto de equilíbrio", Contexto.em(HOJE).com("custos_fixos", "8000").com("margem_contribuicao_pct", "40"));
        v(r != null && r.falar().contains("R$ 20.000,00") && r.falar().contains("cadastro"), "usa o cadastro e diz: " + (r == null ? null : r.falar()));
        r = c.responder("qual meu ponto de equilíbrio com custo fixo oito mil", Contexto.em(HOJE)); v(r != null && r.situacao == Resposta.Situacao.FALTA_DADO, "falta margem");
        r = c.responder("ponto de equilíbrio com margem de quarenta por cento e custo fixo de R$ 8.000,00", Contexto.em(HOJE)); v(r != null && r.texto.contains("R$ 20.000,00"), "número falado: " + (r == null ? null : r.texto));
        String[][] falados = {{"custo fixo oito mil e margem 40%", "R$ 20.000,00"}, {"custo fixo de vinte e cinco mil e margem de 40%", "R$ 62.500,00"}, {"custo fixo mil e quinhentos e margem 50%", "R$ 3.000,00"}, {"custo fixo 8 mil e 500 e margem 50%", "R$ 17.000,00"}, {"custo fixo mil reais e margem 50%", "R$ 2.000,00"}, {"custo fixo de 1,5 mil e margem de cinquenta por cento", "R$ 3.000,00"}, {"custo fixo oito mil e quarenta por cento de margem", "R$ 20.000,00"}, {"custo fixo 8 mil e 40% de margem", "R$ 20.000,00"}, {"custo fixo de um milhão e meio e margem de 50%", "R$ 3.000.000,00"}};
        for (String[] x : falados) { r = c.responder("qual o ponto de equilíbrio com " + x[0], Contexto.em(HOJE)); v(r != null && r.texto.startsWith("Ponto de equilíbrio: " + x[1]), "falado: " + x[0] + " → " + (r == null ? null : r.texto)); }
        r = c.responder("estou vendendo mais mas lucrando menos?", Contexto.em(HOJE).com("receita_liquida", "60000").com("receita_liquida_anterior", "50000").com("margem_contribuicao_pct", "25").com("margem_contribuicao_pct_anterior", "35"));
        v(r != null && r.decisaoHumana && r.texto.contains("URGENTE"), "alertas pelo pedido");
        r = c.responder("estou vendendo mais mas lucrando menos?", Contexto.em(HOJE)); v(r != null && r.situacao == Resposta.Situacao.FALTA_DADO, "sem dado não afirma");
        r = c.responder("calcule o ROAS com receita de 5 mil e gasto de mil", null); v(r != null && r.texto.startsWith("ROAS 5 "), "ROAS por receita e gasto");
        r = c.responder("qual meu fluxo de caixa: tenho 3 mil, entra 5 mil e sai 4 mil", null); v(r != null && r.texto.contains("R$ 6.000,00 em 90"), "fluxo falado: " + (r == null ? null : r.texto));
        r = c.responder("pague meu boleto sozinha", null); v(r != null && r.decisaoHumana, "decisão humana");
    }

    private static void exame() throws Exception {
        List<String> linhas = Files.readAllLines(Path.of("qa/academia/exame/cfo.tsv"), StandardCharsets.UTF_8);
        int total = 0, adv = 0;
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] x = linha.split("\t", -1); total++; if (x[4].equals("adversarial")) adv++;
            Resposta r = new Cfo().responder(x[1], Contexto.em(HOJE));
            String t = r == null ? "" : r.falar(); String baixo = t.toLowerCase();
            List<String> erro = new ArrayList<>();
            for (String d : x[2].split("\\|")) if (!d.isEmpty() && !baixo.contains(d.toLowerCase())) erro.add("faltou " + d);
            for (String d : x[3].split("\\|")) if (!d.isEmpty() && baixo.contains(d.toLowerCase())) erro.add("não podia " + d);
            v(r != null && erro.isEmpty(), x[0] + " " + erro + "\n   " + t.replace("\n", " / "));
        }
        v(total >= 30 && adv >= 8, "tamanho do exame " + total + "/" + adv);
    }
}
