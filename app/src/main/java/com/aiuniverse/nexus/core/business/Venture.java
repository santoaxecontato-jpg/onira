package com.aiuniverse.nexus.core.business;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** From an idea to an operating business. The method is the one of EMP-CRIAR: each phase has an exit and a gate. */
final class Venture {
    /** phase | what must come out | gate | first questions */
    static final String[][] PHASES = {
        {"Descoberta","dor descrita por quem a sente, alternativas usadas hoje e restrições","escopo e hipóteses escritos; limite de gasto dito por você","Que problema a ideia resolve?;Quem tem esse problema?;Como essa pessoa resolve hoje?;Qual é o limite de gasto? Sem um valor seu, é zero"},
        {"Mercado","concorrentes, preços praticados, procura e barreiras, com fonte e data","uma fonte para cada afirmação","Em que cidade ou país?;Quem você já conhece que vende algo parecido?"},
        {"Validação","oferta testada com gente de verdade e um critério de desistência","o que faria desistir está escrito","Quem aceitaria pagar antes de existir?;Que resultado faria você parar?"},
        {"Viabilidade","três cenários, ponto de equilíbrio e capital necessário","premissas com origem","Qual o preço?;Quanto custa cada venda?;Quanto custa manter por mês?;Quanto precisa investir?"},
        {"Marca","nome, posicionamento, proposta de valor e identidade","nome sem conflito evidente; registro só com sua aprovação","Como quer ser lembrado?"},
        {"Produto","requisitos, versão mínima e critérios de aceite","aprovado por você","O que não pode faltar na primeira versão?"},
        {"Operação","fornecedores, processos, responsáveis e controle financeiro","cada etapa com dono","Quem faz o quê no primeiro mês?"},
        {"Lançamento","calendário, página, anúncio, rastreamento e teste de compra","sua autorização por escrito","Qual a data e o canal principal?"},
        {"Crescimento","diagnóstico, experimentos e retenção","métrica comparada com a hipótese","O que mais trouxe cliente até agora?"},
        {"Aprendizagem","decisões e resultados registrados","lição reutilizável separada do caso","O que faria diferente?"}};
    /** Three scenarios, what each assumption weighs and the conditions that make it not worth doing. */
    static String viable(double price, double unit, double fixed, double volume, double invest) {
        double left = price - unit; if (price <= 0 || volume < 0) return "Preciso de um preço e de uma quantidade válidos."; if (left <= 0) return "Inviável com esses números: cada venda perde " + Calc.money(-left) + ". Nenhum volume resolve; mude o preço ou o custo."; double even = fixed / left; StringBuilder b = new StringBuilder("Cada venda deixa " + Calc.money(left) + ". Para empatar são " + Calc.num(Math.ceil(even), 0) + " vendas por mês. "); if (volume <= 0) return b.append("Diga quantas vendas espera por mês para eu montar os três cenários.").toString(); String[] n = {"Pessimista", "Base", "Otimista"}; double[] v = {0.6, 1, 1.3}, u = {1.1, 1, 0.97}; double base = 0;
        for (int i = 0; i < 3; i++) { double r = (price - unit * u[i]) * volume * v[i] - fixed; if (i == 1) base = r; b.append(n[i]).append(": ").append(Calc.num(volume * v[i], 0)).append(" vendas, ").append(r >= 0 ? "sobram " + Calc.money(r) : "faltam " + Calc.money(-r)).append(" por mês. "); }
        if (invest > 0) b.append(base > 0 ? "No cenário base, o investimento volta em " + Calc.num(Math.ceil(invest / base), 0) + " meses. " : "No cenário base, o investimento não volta. ");
        double p = price * 0.1 * volume, c = unit * 0.1 * volume, q = left * 0.1 * volume, f = fixed * 0.1; double top = Math.max(Math.max(p, c), Math.max(q, f)); b.append("O que mais pesa é ").append(top == p ? "o preço" : top == c ? "o custo por venda" : top == q ? "a quantidade" : "o custo fixo").append(": 10% de diferença muda o resultado em ").append(Calc.money(top)).append(" por mês. "); return b.append("São projeções, não promessa. No pessimista usei 40% menos vendas e custo 10% maior; no otimista, 30% mais vendas e custo 3% menor.").toString();
    }
    static List<String> questions(int phase) { return new ArrayList<>(Shelf.split(PHASES[Math.max(0, Math.min(9, phase))][3], ";")); }
    static int phase(Map<String,Object> v) { return (int) Math.max(0, Math.min(9, Double.isNaN(Calc.d(v.get("fase"))) ? 0 : Calc.d(v.get("fase")))); }
}
