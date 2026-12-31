package com.aiuniverse.nexus.core.academia;

import java.time.LocalDate;

/** Os 40 comandos da seção 19: a área certa responde, sem número inventado; com cadastro, faz a conta. Empresa inventada. */
public final class ComandosTest {
    static int n;
    static void ok(boolean c, String o) { if (!c) throw new AssertionError(o); n++; }

    public static void main(String[] x) {
        Academia a = new Academia();
        Contexto vazio = Contexto.em(LocalDate.of(2026, 12, 31));
        for (Academia.Comando c : a.comandos()) {
            Resposta r = a.responder(c.frase, vazio);
            ok(r != null, "sem resposta: " + c.frase);
            ok(r.area.equals(c.area), "área " + r.area + " em " + c.frase);
            ok(r.situacao == Resposta.Situacao.FALTA_DADO || !r.fontes.isEmpty(), "sem fonte: " + c.frase);
        }
        // cada roteiro completo, com situação válida e sem frase repetida
        for (Roteiros.Roteiro t : Roteiros.todos()) {
            for (String k : "area fala titulo situacao passos fontes data".split(" ")) ok(!t.campo(k).isEmpty(), t.id() + " sem " + k);
            Resposta.Situacao.valueOf(t.campo("situacao"));
            ok(t.campo("completo").isEmpty() || !t.campo("situacao_completa").isEmpty(), t.id() + " sem situacao_completa");
            ok(!t.campo("situacao").equals("FALTA_DADO") || !t.campo("preciso").isEmpty(), t.id() + " não diz o que precisa");
            Roteiros.padrao(t);
        }
        // a frase inteira: o que só começa igual não é tomado
        for (String s : new String[]{"analise meu caixa de som", "revise meu estoque de memes do grupo", "organize minhas compras de natal da família", "prepare um treinamento para o meu cachorro", "quais são meus maiores problemas de saúde", "revise meu instagram pessoal e escreva uma bio"})
            for (Roteiros.Roteiro t : Roteiros.todos()) ok(!Roteiros.padrao(t).matcher(Academia.limpo(s)).matches(), t.id() + " tomou: " + s);
        // jeitos parecidos de pedir
        for (String s : new String[]{"analise o caixa", "revisa o estoque", "organize minhas obrigações", "faça um treinamento", "quero organizar as férias da equipe", "analisa minhas vendas do mês"})
            ok(a.responder(s, vazio) != null, "variação sem resposta: " + s);
        // com o cadastro (empresa inventada)
        Contexto e = Contexto.em(LocalDate.of(2026, 12, 31)).com("saldo_inicial", "3000").com("recebimentos_previstos", "5000").com("pagamentos_previstos", "4000")
            .com("custos_fixos", "11000").com("custos_fixos_anterior", "10000").com("receita_bruta", "50000").com("cmv", "20000")
            .com("regime", "Simples Nacional").com("atividade", "loja de velas").com("uf", "XX").com("funcionarios", "2").com("faturamento_mes", "10000");
        String t = a.responder("analise meu caixa", e).falar(); ok(t.contains("R$ 6.000,00 em 90"), t);
        t = a.responder("revise minhas despesas", e).falar(); ok(t.contains("alta de 10%"), t);
        t = a.responder("analise minha rentabilidade", e).falar(); ok(t.contains("DRE gerencial"), t);
        t = a.responder("analise o impacto do split payment", e).falar(); ok(t.contains("retido no pagamento") && t.contains("cadastro"), t);
        Resposta r = a.responder("organize minha lista de obrigações", e); ok(r.situacao == Resposta.Situacao.CONCEITO && !r.texto.contains("preciso de"), r.texto);
        r = a.responder("quais mudanças tributárias podem me afetar?", e); ok(r.situacao == Resposta.Situacao.FUTURA, r.texto);
        r = a.responder("quais são meus maiores problemas atualmente?", Contexto.em(LocalDate.of(2026, 12, 31)).com("maior_cliente_pct", "55")); ok(r.situacao == Resposta.Situacao.ESTIMATIVA && r.texto.contains("URGENTE"), r.texto);
        r = a.responder("calcule o custo estimado de uma contratação com salário de R$ 2.000 no simples", vazio); ok(r.situacao == Resposta.Situacao.ESTIMATIVA && r.texto.contains("Custo mensal"), r.texto);
        r = a.responder("qual a diferença entre ME e MEI?", vazio); ok(r != null && r.texto.contains("R$ 360 mil") && r.texto.contains("R$ 81 mil"), "ME x MEI");
        System.out.println("ComandosTest: " + n + " verificações, " + a.comandos().size() + " comandos.");
    }
}
