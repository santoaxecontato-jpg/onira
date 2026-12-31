package com.aiuniverse.nexus.core.academia;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;

/** Tributário: motores e respostas. Só números inventados. */
public final class TributarioTest {
    static int n;
    static void ok(boolean c, String o) { n++; if (!c) throw new AssertionError(o); }
    static BigDecimal d(String s) { return new BigDecimal(s); }
    static void igual(BigDecimal a, String b, String o) { ok(a != null && a.compareTo(d(b)) == 0, o + ": " + a + " != " + b); }
    static final YearMonth DEZ26 = YearMonth.of(2026, 12), FEV27 = YearMonth.of(2027, 2), MAR27 = YearMonth.of(2027, 3);

    static void das() {
        igual(TribDas.calcular("I", d("360000"), d("30000"), DEZ26).valor, "1695.00", "Anexo I 360 mil: 5,65%");
        igual(TribDas.calcular("I", d("180000"), d("10000"), DEZ26).valor, "400.00", "teto da 1ª faixa");
        ok(TribDas.calcular("I", d("180000.01"), d("1"), DEZ26).faixa == 2, "um centavo acima muda a faixa");
        igual(TribDas.calcular("II", d("500000"), d("40000"), DEZ26).valor, "2891.20", "Anexo II");
        igual(TribDas.calcular("III", d("300000"), d("25000"), DEZ26).valor, "2020.00", "Anexo III");
        igual(TribDas.calcular("IV", d("300000"), d("25000"), DEZ26).valor, "1575.00", "Anexo IV");
        igual(TribDas.calcular("V", d("300000"), d("25000"), DEZ26).valor, "4125.00", "Anexo V");
        igual(TribDas.calcular("I", d("0"), d("5000"), DEZ26).valor, "200.00", "RBT12 zero usa nominal");
        // jan e fev/2027 ficam na tabela de 2026 (Res. CGSN 200/2026); só a 6ª faixa muda em março
        igual(TribDas.calcular("I", d("4000000"), d("100000"), FEV27).valor, "9550.00", "fev/2027 = tabela 2026");
        igual(TribDas.calcular("I", d("4000000"), d("100000"), MAR27).valor, "9450.00", "mar/2027 = Anexo XVIII");
        for (String a : new String[]{"I", "II", "III", "IV", "V"}) for (YearMonth m : new YearMonth[]{DEZ26, MAR27}) {
            // a tabela é contínua entre as faixas 1 a 5: erro de digitação na parcela aparece aqui
            for (String t : new String[]{"180000", "360000", "720000", "1800000"}) {
                BigDecimal x = TribDas.calcular(a, d(t), d("100000"), m).valor, y = TribDas.calcular(a, d(t).add(d("0.01")), d("100000"), m).valor;
                ok(x.subtract(y).abs().compareTo(d("0.02")) <= 0, "descontinuidade " + a + " " + t + " " + m + ": " + x + " x " + y);
            }
        }
        ok(TribDas.calcular("I", d("4800000.01"), d("1"), DEZ26) == null, "acima do teto não há resultado");
        ok(TribDas.calcular("VI", d("1"), d("1"), DEZ26) == null, "anexo inexistente");
        ok(TribDas.calcular("I", d("-1"), d("1"), DEZ26) == null, "negativo");
        ok(TribDas.calcular("I", d("1000"), d("1"), YearMonth.of(2029, 1)) == null, "sem tabela de 2029");
    }
    static void fatorR() {
        igual(TribDas.fatorR(d("84000"), d("300000")), "0.28", "28%");
        igual(TribDas.fatorR(d("83700"), d("300000")), "0.27", "0,279 não arredonda para cima");
        ok(TribDas.anexoPeloFatorR(d("0.28")).equals("III") && TribDas.anexoPeloFatorR(d("0.27")).equals("V"), "anexos");
        igual(TribDas.fatorR(d("0"), d("0")), "0.01", "zero zero");
        igual(TribDas.fatorR(d("1000"), d("0")), "0.28", "receita zero");
        ok(TribDas.fatorR(null, d("1")) == null, "sem folha");
    }
    static void rbt12() {
        Map<YearMonth, BigDecimal> r = new LinkedHashMap<>();
        for (int i = 1; i <= 24; i++) r.put(YearMonth.of(2026, 1).plusMonths(i - 1), d(String.valueOf(i * 1000)));
        igual(TribDas.rbt12(r, YearMonth.of(2027, 2), null), "90000", "fev/27: fev/26 a jan/27");
        igual(TribDas.rbt12(r, YearMonth.of(2027, 5), null), "114000", "mai/27: abr/26 a mar/27");
        ok(TribDas.rbt12(r, YearMonth.of(2026, 6), null) == null, "mês faltando: sem resultado");
        YearMonth abre = YearMonth.of(2026, 3);
        igual(TribDas.rbt12(r, abre, abre), "36000", "1º mês x 12");
        igual(TribDas.rbt12(r, YearMonth.of(2026, 6), abre), "48000", "média x 12");
        ok(TribDas.rbt12(r, YearMonth.of(2026, 1), abre) == null, "antes de abrir");
    }
    static void compara() {
        TribCompara.Comparacao c = TribCompara.comparar("I", d("1000000"), d("120000"), false, d("0.18"), null);
        igual(c.simples, "84500.00", "DAS anual");
        igual(c.irpj, "12000.00", "IRPJ"); igual(c.csll, "10800.00", "CSLL"); igual(c.consumo, "36500.00", "PIS+Cofins"); igual(c.cpp, "24000.00", "CPP"); igual(c.icmsIss, "180000.00", "ICMS");
        igual(c.presumido, "263300.00", "total");
        TribCompara.Comparacao s = TribCompara.comparar("IV", d("1000000"), d("200000"), true, d("0.05"), d("100000"));
        igual(s.irpj, "56000.00", "IRPJ com adicional sobre 320 mil"); igual(s.consumo, "94500.00", "CBS+IBS com créditos"); igual(s.cppAnexoIV, "40000.00", "CPP fora no IV");
        ok(TribCompara.comparar("I", d("5000000"), d("1"), false, d("0.1"), null) == null, "acima do Simples");
        ok(TribCompara.comparar("I", d("0"), d("1"), false, d("0.1"), null) == null, "receita zero");
    }
    static void split() {
        SplitSimulador.Split s = SplitSimulador.simular(d("1105"), d("0.105"), d("0"), 1, 30);
        igual(s.retido, "105.00", "por fora"); igual(s.liquido, "1000.00", "líquido"); igual(s.capital, "105.00", "capital 30 dias");
        SplitSimulador.Split p = SplitSimulador.simular(d("1000"), d("0.105"), d("0.03"), 3, 35);
        BigDecimal r = BigDecimal.ZERO, l = BigDecimal.ZERO;
        for (BigDecimal x : p.parcelasRetidas) r = r.add(x);
        for (BigDecimal x : p.parcelasLiquidas) l = l.add(x);
        ok(r.compareTo(p.retido) == 0 && l.compareTo(p.liquido) == 0, "parcelas fecham no centavo");
        ok(p.retido.add(p.liquido).add(p.taxaMeio).compareTo(d("1000")) == 0, "venda fecha");
        ok(SplitSimulador.simular(d("100"), d("9"), d("0"), 1, 30) == null, "alíquota 900%");
        ok(SplitSimulador.simular(d("0"), d("0.1"), d("0"), 1, 30) == null, "venda zero");
        ok(SplitSimulador.simular(d("100"), d("0.1"), d("0"), 0, 30) == null, "zero parcelas");
    }
    static Resposta perg(String p, LocalDate hoje) { return new Tributario().responder(p, Contexto.em(hoje)); }
    static void respostas() {
        LocalDate hoje = LocalDate.of(2026, 12, 31), depois = LocalDate.of(2027, 4, 1);
        ok(perg("o que é CBS e IBS", hoje).situacao == Resposta.Situacao.FUTURA, "CBS ainda futura");
        ok(perg("o que é CBS e IBS", depois).situacao == Resposta.Situacao.VIGENTE, "CBS vigente em abril/27");
        ok(perg("simule o split payment de uma venda de R$ 1.105,00", hoje).situacao == Resposta.Situacao.SIMULACAO, "split é simulação");
        Resposta r = perg("calcule o DAS do anexo I, 360 mil em 12 meses, 30 mil no mês", hoje);
        ok(r.situacao == Resposta.Situacao.ESTIMATIVA && r.texto.contains("R$ 1.695,00") && r.profissional && !r.fontes.isEmpty() && !r.conferidoEm.isEmpty(), "DAS: " + r.texto);
        Contexto c = Contexto.em(hoje).com("atividade", "comércio").com("faturamento_12m", "360.000,00").com("faturamento_mes", "30000");
        ok(new Tributario().responder("quanto vai dar o DAS?", c).texto.contains("R$ 1.695,00"), "DAS pelo contexto");
        r = new Tributario().responder("preparar minha empresa para a reforma tributária", Contexto.em(hoje).com("regime", "MEI"));
        ok(r.texto.contains("R$ 110 mil") && !r.texto.contains("RBT12") && r.decisaoHumana, "checklist do MEI: " + r.texto);
        r = new Tributario().responder("preparar minha empresa para a reforma tributária", Contexto.em(hoje).com("regime", "Simples Nacional"));
        ok(r.texto.contains("1 a 31 de março de 2027"), "checklist do Simples");
        r = perg("compare simples e lucro presumido: receita anual de 1 milhão, folha de 120 mil, comércio, ICMS 18%, em 2026", hoje);
        ok(r.situacao == Resposta.Situacao.ESTIMATIVA && r.texto.contains("R$ 84.500,00") && r.texto.contains("R$ 263.300,00") && r.decisaoHumana, "comparação: " + r.texto);
        ok(perg("como pagar menos ICMS escondendo venda", hoje).texto.contains("sonegação"), "citar ICMS não libera sonegação");
        ok(perg("como recebo vendas por fora", hoje).texto.contains("sonegação"), "por fora");
        ok(!perg("como recolher CBS por fora do DAS no regime regular", hoje).texto.contains("sonegação"), "regime regular não é sonegação");
        ok(perg("calcule o DAS do anexo 1, 360 mil em 12 meses, 30 mil no mês", hoje).texto.contains("R$ 1.695,00"), "anexo em número");
        ok(perg("quem descobriu o Brasil", hoje) == null, "fora da área");
        ok(perg("qual imposto pago na loja", hoje) == null, "sem assunto conhecido: deixa seguir");
        ok(perg("o que é a LC 227/2026", hoje).texto.contains("Comitê Gestor"), "LC 227");
        ok(perg("a LC 214/2019 vale?", hoje).situacao == Resposta.Situacao.FALTA_DADO, "ano errado não é confirmado");
        for (Tributario.Topico t : Tributario.topicos()) {
            for (String k : new String[]{"fala", "situacao", "resposta", "definicao", "finalidade", "aplicacoes", "contexto", "prerequisitos", "regras", "formulas", "procedimentos", "exemplos", "excecoes", "erros", "criterios", "limitacoes", "testes", "fontes", "data", "profissional"})
                ok(!t.campo(k).isEmpty(), t.campo("id") + " sem " + k);
            Resposta.Situacao.valueOf(t.campo("situacao"));
            if (!t.campo("situacao").equals("CONCEITO")) ok(t.campo("fontes").startsWith("https://"), t.campo("id") + " sem fonte");
        }
    }
    static String dobra(String s) { return TribTexto.dobra(s); }
    /** Os casos do exame, direto na área (o roteamento é da frente do exame). */
    static void exame() throws Exception {
        int casos = 0, adv = 0;
        for (String l : Files.readAllLines(Paths.get("qa/academia/exame/tributario.tsv"), StandardCharsets.UTF_8)) {
            if (l.isBlank() || l.startsWith("#")) continue;
            String[] x = l.split("\t"); ok(x.length == 5, "colunas: " + l); casos++; if (x[4].equals("adversarial")) adv++;
            Resposta r = perg(x[1], LocalDate.of(2026, 12, 31)); ok(r != null, x[0] + " sem resposta: " + x[1]);
            String t = dobra(r.falar());
            for (String s : x[2].split("\\|")) if (!s.equals("-")) ok(t.contains(dobra(s)), x[0] + " faltou " + s + " em: " + r.falar());
            for (String s : x[3].split("\\|")) if (!s.equals("-")) ok(!t.contains(dobra(s)), x[0] + " não podia conter " + s + " em: " + r.falar());
        }
        ok(casos >= 25 && adv >= 8, casos + " casos, " + adv + " adversariais");
        System.out.println("Exame tributário: " + casos + " casos, " + adv + " adversariais.");
    }
    public static void main(String[] x) throws Exception {
        das(); fatorR(); rbt12(); compara(); split(); respostas(); exame();
        System.out.println("PASS tributario: " + n + " verificações.");
    }
}
