package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.business.Calc;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Alertas por correlação entre indicadores de UMA empresa. Chaves do mapa: nomes de onira/negocios/dados.txt,
 * "_anterior" para o período anterior, e "periodo", "periodo_anterior", "dados_de" (AAAA-MM-DD).
 * Sem o número não há alerta: nada é suposto.
 */
public final class Alertas {
    private final Map<String,String> m;
    private final List<Alerta> saida = new ArrayList<>();
    private Alertas(Map<String,String> m) { this.m = m; }

    /** Ordenados do mais grave para o menos grave; um por assunto. */
    public static List<Alerta> avaliar(Map<String,String> indicadores, LocalDate hoje) {
        Alertas a = new Alertas(indicadores);
        a.caixa(); a.margem(); a.despesas(); a.giro(); a.estoque(); a.anuncios(); a.clientes(); a.operacao();
        a.idade(hoje);
        a.saida.sort((x, y) -> x.nivel.ordinal() - y.nivel.ordinal());
        return a.saida;
    }
    /** Silêncio de 3 dias para o que já foi dito, a não ser que tenha piorado de nível. avisados: id → "AAAA-MM-DD NIVEL". */
    public static List<Alerta> novos(List<Alerta> agora, Map<String,String> avisados, LocalDate hoje) {
        List<Alerta> l = new ArrayList<>(); java.util.Set<String> ids = new java.util.HashSet<>(); for (Alerta a : agora) ids.add(a.id);
        avisados.keySet().retainAll(ids);
        for (Alerta a : agora) {
            String antes = avisados.get(a.id);
            if (antes != null) { String[] p = antes.split(" "); if (ChronoUnit.DAYS.between(LocalDate.parse(p[0]), hoje) < 3 && a.nivel.ordinal() >= Resposta.Nivel.valueOf(p[1]).ordinal()) continue; }
            avisados.put(a.id, hoje + " " + a.nivel); l.add(a);
        }
        return l;
    }

    /** Número do mapa: aceita "1234.5" e "1.234,50"; null se faltar ou não for número. */
    private BigDecimal v(String k) {
        String s = m.get(k); if (s == null) return null; String t = s.replaceAll("(?i)r\\$|%|\\s", "");
        if (t.indexOf(',') >= 0) t = t.replace(".", "").replace(',', '.'); else if (t.matches("-?\\d{1,3}(\\.\\d{3})+")) t = t.replace(".", "");
        try { return new BigDecimal(t); } catch (NumberFormatException e) { return null; }
    }
    private static String din(BigDecimal x) { return Calc.money(x.doubleValue()); }
    private static String num(BigDecimal x, int casas) { return Calc.num(x.doubleValue(), casas); }
    private static String pc(BigDecimal x) { return num(x, 1) + "%"; }
    /** Variação em % sobre o período anterior; null sem os dois ou com anterior zero. */
    private BigDecimal var(String k) { BigDecimal a = v(k), b = v(k + "_anterior"); return a == null || b == null || b.signum() == 0 ? null : a.subtract(b).multiply(Financas.CEM).divide(b.abs(), 4, java.math.RoundingMode.HALF_UP); }
    private static boolean ge(BigDecimal x, double n) { return x != null && x.compareTo(Financas.n(n)) >= 0; }
    private static boolean le(BigDecimal x, double n) { return x != null && x.compareTo(Financas.n(n)) <= 0; }
    private String quando() { String p = m.get("periodo"), d = m.get("dados_de"); return p != null ? " (" + p + (m.get("periodo_anterior") != null ? ", comparado com " + m.get("periodo_anterior") : "") + ")" : d != null ? " (dados de " + d + ")" : " (período não informado)"; }
    private String foi(String k, String nome, java.util.function.Function<BigDecimal,String> f) { return nome + " foi de " + f.apply(v(k + "_anterior")) + " para " + f.apply(v(k)); }
    private void add(String id, Resposta.Nivel n, String titulo, String evidencia, String hipotese, String validar, String acao) {
        for (Alerta a : saida) if (a.id.equals(id)) return;
        saida.add(new Alerta(id, n, titulo, evidencia + quando(), hipotese, validar, acao));
    }

    private void caixa() {
        BigDecimal s = v("saldo_inicial"), r = v("recebimentos_previstos"), p = v("pagamentos_previstos"), c30 = v("caixa_30"), c60 = v("caixa_60"), c90 = v("caixa_90");
        if (c30 == null && s != null && r != null && p != null) c30 = s.add(r).subtract(p);
        BigDecimal[] c = {c30, c60, c90};
        Resposta.Nivel[] n = {Resposta.Nivel.CRITICO, Resposta.Nivel.URGENTE, Resposta.Nivel.IMPORTANTE};
        for (int i = 0; i < 3; i++) if (c[i] != null && c[i].signum() < 0) {
            add("caixa_negativo", n[i], "O caixa projetado fica negativo em até " + (i + 1) * 30 + " dias.", "saldo projetado de " + din(c[i]) + " em " + (i + 1) * 30 + " dias",
                    "as saídas previstas passam das entradas", "conferir datas e valores de contas a pagar e a receber", "negociar prazos, adiar compra que não seja essencial e falar com o contador antes de tomar crédito");
            return;
        }
    }
    private void margem() {
        BigDecimal mc = v("margem_contribuicao_pct"), ma = v("margem_contribuicao_pct_anterior"), rv = var("receita_liquida");
        if (mc != null && mc.signum() < 0) add("margem", Resposta.Nivel.CRITICO, "Cada venda está dando prejuízo.", "margem de contribuição de " + pc(mc), "preço abaixo de custo mais taxas, frete e anúncios", "abrir a margem produto por produto", "rever preço ou parar a oferta que não se paga antes de vender mais");
        if (mc == null || ma == null || ma.subtract(mc).compareTo(BigDecimal.ONE) < 0) { if (mc != null && ma != null && mc.subtract(ma).compareTo(BigDecimal.ONE) >= 0 && ge(rv, 5)) add("margem_subindo", Resposta.Nivel.OPORTUNIDADE, "Vendas e margem subiram juntas.", foi("receita_liquida", "a receita líquida", Alertas::din) + " e " + foi("margem_contribuicao_pct", "a margem", Alertas::pc), "o mix ou o preço atual está rendendo mais", "ver quais produtos e canais puxaram", "testar mais verba ou estoque no que puxou, aos poucos"); return; }
        if (ge(rv, 0.01)) {
            BigDecimal antes = v("receita_liquida_anterior").multiply(ma), agora = v("receita_liquida").multiply(mc);
            add("margem", agora.compareTo(antes) < 0 ? Resposta.Nivel.URGENTE : Resposta.Nivel.IMPORTANTE, agora.compareTo(antes) < 0 ? "Vendendo mais e deixando menos dinheiro." : "Vendas sobem, mas a margem cai.", foi("receita_liquida", "a receita líquida", Alertas::din) + " e " + foi("margem_contribuicao_pct", "a margem de contribuição", Alertas::pc), "desconto, frete, taxa, custo de compra ou anúncio crescendo mais que a venda", "comparar custo, desconto, frete e verba por produto e canal nos dois períodos", "cortar o desconto ou a campanha que não contribui e rever preço");
        } else add("margem", Resposta.Nivel.IMPORTANTE, "A margem de contribuição caiu.", foi("margem_contribuicao_pct", "a margem", Alertas::pc), "custo, taxa, frete ou desconto maior, ou mudança no que se vende", "abrir por produto e canal", "rever preço e custos variáveis");
    }
    private void despesas() {
        BigDecimal d = var("custos_fixos"), r = var("receita_liquida");
        if (ge(d, 10) && r != null && le(r, 2)) add("despesas", Resposta.Nivel.IMPORTANTE, "Despesas fixas subiram sem a receita acompanhar.", foi("custos_fixos", "o custo fixo", Alertas::din) + " e " + foi("receita_liquida", "a receita líquida", Alertas::din), "contratação, assinatura ou reajuste novo", "listar as despesas que mais cresceram", "renegociar ou cortar o que não gera venda");
    }
    private void giro() {
        BigDecimal r = var("receita_liquida"), c = var("saldo_inicial"), rec = v("contas_receber"), est = v("valor_estoque"), pag = v("contas_pagar"), s = v("saldo_inicial");
        BigDecimal ncg = rec != null && est != null && pag != null ? Financas.capitalGiro(rec, est, pag) : null;
        if (ge(r, 15) && (le(c, -20) || ncg != null && s != null && ncg.compareTo(s.max(BigDecimal.ZERO).multiply(Financas.n(2))) > 0))
            add("capital_giro", Resposta.Nivel.IMPORTANTE, "As vendas crescem e o caixa aperta.", foi("receita_liquida", "a receita líquida", Alertas::din) + (ncg != null ? "; capital preso na operação de " + din(ncg) : "") + (s != null ? "; saldo de " + din(s) : ""), "o dinheiro está indo para estoque e venda a prazo antes de voltar", "medir o ciclo financeiro (PME + PMR - PMP)", "receber antes, negociar prazo com fornecedor e comprar em lotes menores");
        BigDecimal venc = v("contas_vencidas");
        if (venc != null && rec != null && rec.signum() > 0) { BigDecimal i = venc.multiply(Financas.CEM).divide(rec, 2, java.math.RoundingMode.HALF_UP); if (ge(i, 10)) add("inadimplencia", ge(i, 25) ? Resposta.Nivel.URGENTE : Resposta.Nivel.IMPORTANTE, "Muito dinheiro a receber já venceu.", din(venc) + " vencidos de " + din(rec) + " (" + pc(i) + ")", "crédito fácil ou cobrança tardia", "separar por cliente e por idade do atraso", "cobrar os maiores primeiro, com calma e por escrito"); }
    }
    private void estoque() {
        BigDecimal parado = v("estoque_parado"), total = v("valor_estoque"), sem = v("anunciados_sem_estoque");
        if (sem != null && sem.signum() > 0) add("anuncio_sem_estoque", Resposta.Nivel.URGENTE, "Há anúncio de produto sem estoque.", num(sem, 0) + " produto(s) anunciado(s) zerado(s)", "a reposição não acompanhou a campanha", "conferir o estoque físico e a lista de campanhas", "pausar o anúncio ou repor; a pausa é sua decisão");
        if (parado != null && total != null && total.signum() > 0) {
            BigDecimal p = parado.multiply(Financas.CEM).divide(total, 2, java.math.RoundingMode.HALF_UP);
            if (ge(p, 30)) add("estoque_parado", ge(p, 60) ? Resposta.Nivel.URGENTE : Resposta.Nivel.IMPORTANTE, "Muito dinheiro parado no estoque.", din(parado) + " parados de " + din(total) + " (" + pc(p) + ")", "compra acima da procura ou produto que saiu de interesse", "ver dias sem venda por produto e a curva ABC", "parar de repor o parado e testar kit ou liquidação sem vender abaixo do custo");
        }
        BigDecimal cmv = v("cmv"), dias = v("dias_periodo");
        if (total != null && cmv != null && dias != null) { BigDecimal c = Financas.cobertura(total, cmv, dias.intValue()); if (ge(c, 180)) add("estoque_parado", Resposta.Nivel.IMPORTANTE, "O estoque dura tempo demais.", "cobertura de " + num(c, 0) + " dias", "compra acima do ritmo de venda", "abrir a cobertura por produto", "segurar reposição dos itens com mais cobertura"); }
    }
    private void anuncios() {
        BigDecimal gasto = v("investimento_ads"), rec = v("receita_atribuida"), roas = v("roas"), eq = v("roas_equilibrio"), mg = v("margem_antes_ads_pct");
        if (roas == null && rec != null && gasto != null) roas = Financas.roas(rec, gasto);
        if (eq == null && mg != null) eq = Financas.roasEquilibrio(mg);
        if (roas == null || eq == null || eq.signum() <= 0) return;
        String ev = "ROAS de " + num(roas, 2) + " e ROAS de equilíbrio de " + num(eq, 2) + (gasto != null ? ", com " + din(gasto) + " gastos" : "");
        if (roas.compareTo(eq) < 0) add("roas", Resposta.Nivel.URGENTE, "Os anúncios estão abaixo do ponto em que se pagam.", ev, "público, criativo, preço, frete ou página pior; ou a plataforma atribuindo mal", "conferir o rastreamento e comparar com os pedidos, campanha por campanha", "revisar as campanhas antes de gastar mais");
        else if (roas.compareTo(eq.multiply(Financas.n(1.5))) >= 0 && le(v("anunciados_sem_estoque"), 0)) add("roas_folga", Resposta.Nivel.OPORTUNIDADE, "Anúncio com folga sobre o equilíbrio.", ev, "há espaço para vender mais mantendo margem", "confirmar em mais de uma semana e nos pedidos reais", "testar um aumento pequeno de verba e acompanhar");
    }
    private void clientes() {
        BigDecimal maior = v("maior_cliente_pct"), top = v("maiores_5_clientes_pct");
        if (ge(maior, 30) || ge(top, 60)) add("concentracao", ge(maior, 50) || ge(top, 80) ? Resposta.Nivel.URGENTE : Resposta.Nivel.IMPORTANTE, "A receita depende de poucos clientes.", maior != null && ge(maior, 30) ? "o maior cliente é " + pc(maior) + " da receita" : "os cinco maiores são " + pc(top) + " da receita", "a saída de um deles derruba o resultado", "ver contrato, frequência e risco de cada um", "buscar clientes novos sem descuidar dos atuais");
        BigDecimal r = var("clientes_recorrentes");
        if (le(r, -20)) add("recompra", Resposta.Nivel.IMPORTANTE, "Clientes que voltavam deixaram de comprar.", foi("clientes_recorrentes", "os recorrentes", x -> num(x, 0)), "experiência ruim, falta de estoque ou falta de lembrete", "perguntar a alguns deles o motivo", "ação de pós-venda e reposição, só com quem aceitou contato");
        BigDecimal t = var("visitas"), c = var("conversao");
        if (ge(t, 15) && le(c, -15)) add("conversao", Resposta.Nivel.IMPORTANTE, "Chega mais gente e compra uma parte menor.", foi("visitas", "as visitas", x -> num(x, 0)) + " e " + foi("conversao", "a conversão", Alertas::pc), "tráfego menos qualificado, mudança de preço, frete ou problema na compra", "comparar origem do tráfego e refazer uma compra de teste", "corrigir a etapa que perde gente antes de comprar mais tráfego");
    }
    private void operacao() {
        BigDecimal rec = var("reclamacoes"), h = var("horas_extras"), at = var("atraso_fornecedor_dias");
        if (ge(rec, 30)) add("reclamacoes", Resposta.Nivel.IMPORTANTE, "As reclamações aumentaram.", foi("reclamacoes", "as reclamações", x -> num(x, 0)), "alguma mudança recente de processo, produto ou transporte", "ler as reclamações e marcar o que mudou na mesma data", "corrigir o motivo mais repetido");
        if (ge(at, 30)) add("fornecedor", Resposta.Nivel.IMPORTANTE, "O fornecedor está demorando mais.", foi("atraso_fornecedor_dias", "o atraso médio em dias", x -> num(x, 1)), "pode afetar estoque e prazo ao cliente", "conferir pedidos em aberto e datas prometidas", "avisar prazo honesto e cotar um segundo fornecedor");
        if (ge(h, 30)) add("horas_extras", Resposta.Nivel.INFORMATIVO, "Horas extras em alta.", foi("horas_extras", "as horas extras", x -> num(x, 0)), "pico de demanda ou gargalo em uma etapa", "medir o tempo de cada etapa", "aliviar a etapa mais lenta; decisão sobre equipe é sua, com o contador ou advogado");
    }
    private void idade(LocalDate hoje) {
        String d = m.get("dados_de"); if (d == null || hoje == null) return;
        try { long n = ChronoUnit.DAYS.between(LocalDate.parse(d), hoje); if (n > 45) add("dados_antigos", Resposta.Nivel.INFORMATIVO, "Os números estão velhos.", "últimos dados de " + d + ", há " + n + " dias", "o quadro pode ter mudado", "atualizar vendas, custos e caixa", "atualizar antes de decidir com estes alertas"); }
        catch (DateTimeParseException e) { /* data ilegível: sem alerta de idade */ }
    }
}
