package com.aiuniverse.nexus.core.academia;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Procedimento "Preparar minha empresa para a reforma tributária": passos em ordem, conforme o regime. Nada é executado. */
final class TribPreparar {
    private TribPreparar() {}

    /** "mei", "simples", "hibrido", "regular" (Presumido ou Real) ou "" quando não dá para saber. */
    static String regime(String informado) {
        String r = TribTexto.dobra(informado);
        if (TribTexto.tem(r, "mei|simei")) return "mei";
        if (TribTexto.tem(r, "hibrido")) return "hibrido";
        if (TribTexto.tem(r, "simples")) return r.contains("regime regular") ? "hibrido" : "simples";
        if (TribTexto.tem(r, "presumido|real|regular")) return "regular";
        return "";
    }
    static List<String> passos(String regime, LocalDate hoje) {
        List<String> l = new ArrayList<>();
        l.add("Confirme o regime, os CNAEs e a inscrição estadual e municipal com o contador.");
        l.add("Atualize o cadastro de produtos e serviços (NCM, NBS, descrição) e os dados de clientes e fornecedores.");
        if (regime.equals("mei")) {
            l.add("Acompanhe o teto do MEI: R$ 81 mil em 2026, R$ 110 mil em 2027 e R$ 140 mil de 2028 em diante (LC 238/2026, com condição orçamentária no art. 3º que confirmo que existe, não se foi cumprida).");
            l.add("Confira no PGMEI o valor do boleto de cada mês e, no portal da NFS-e ou da sua secretaria de fazenda, como emitir nota.");
        } else if (regime.equals("simples")) {
            l.add("Simples sem regime regular: até 28/02/2027 não precisa destacar CBS e IBS na nota; prepare o emissor para as regras de março.");
            l.add("Separe as receitas por anexo e separe monofásicas e substituição tributária.");
            l.add("Compare ficar no DAS com recolher IBS e CBS por fora, olhando quem são seus clientes (empresa usa crédito, consumidor não). Janela do 2º semestre de 2027: 1 a 31 de março de 2027, efeito em julho, cancelamento até 31 de maio.");
            l.add("Refaça a conta do RBT12: de março de 2027 em diante são os 12 meses antes do mês anterior.");
        } else if (regime.equals("hibrido") || regime.equals("regular")) {
            l.add("Desde 01/01/2027 destaque CBS (10,4%) e IBS (0,1%) nos documentos, com as reduções que couberem; até 28/02/2027 é teste, sem recolhimento.");
            l.add("Antes de 01/03/2027: teste o ERP, o emissor e a apuração de débitos e créditos; confira fornecedores que geram crédito.");
            l.add("Levante o saldo de créditos de PIS e Cofins; a Receita diz que os de janeiro e fevereiro de 2027 podem ser usados na CBS a partir de março.");
            if (regime.equals("hibrido")) l.add("Simples com regime regular: CBS e IBS saem do DAS e passam a ter apuração própria; confirme o cálculo do DAS que sobra.");
        } else l.add("Diga o regime (MEI, Simples, Simples com regime regular, Presumido ou Real): os próximos passos mudam.");
        l.add("Recalcule preço e margem separando o tributo do preço (CBS e IBS são calculados por fora).");
        l.add("Simule o caixa com split payment: ele começa em 2027 de forma gradual, opcional e só entre empresas.");
        l.add("Combine com o meio de pagamento e o marketplace como vão informar parcelas, devoluções e cancelamentos, e concilie venda, nota e recebimento todo mês.");
        l.add("Revise contratos longos, treine quem emite nota e marque uma revisão com o contador a cada mudança oficial.");
        if (!hoje.isBefore(LocalDate.of(2027, 3, 1))) l.add("Como já passou de 1º/03/2027, confira também a primeira apuração da CBS.");
        return l;
    }
}
