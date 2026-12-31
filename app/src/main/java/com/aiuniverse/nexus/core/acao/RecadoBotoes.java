package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Text;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Os botões de cada tipo de demanda, com o efeito escrito antes do toque. Sem Android, sem IA. */
public final class RecadoBotoes {
    private RecadoBotoes() {}
    /** CONFIRMAR, NEGAR e TEXTO respondem ao agente; os outros só agem no tablet. */
    public enum Acao { CONFIRMAR, NEGAR, TEXTO, ABRIR, PREPARAR, LEMBRAR, AGENDAR, ORIGEM, DISPENSAR }
    /** Tipos que um agente pode pedir. Ele nunca manda endereço para abrir nem rotina para rodar. */
    static final List<String> DE_AGENTE = Collections.unmodifiableList(Arrays.asList("autorizar", "pergunta", "sugestao", "proposta"));

    public static final class Botao {
        public final String rotulo, efeito; public final Acao acao;
        /** Pede um segundo toque antes de valer. */
        public final boolean confirmarDeNovo;
        Botao(String rotulo, Acao acao, String efeito, boolean deNovo) { this.rotulo = rotulo; this.acao = acao; this.efeito = efeito; this.confirmarDeNovo = deNovo; }
        @Override public String toString() { return rotulo; }
    }
    private static Botao b(String r, Acao a, String e) { return new Botao(r, a, e, false); }

    /** O card de um recado conferido e ainda aberto. */
    public static List<Botao> de(Recado r) {
        boolean s = r.sensivel(); String so = " Vale só para este escopo, uma vez, até o prazo do card.";
        String mais = s ? " A ONIRA só envia a resposta; pagamento, exclusão, envio ou contrato continuam pedindo confirmação própria." : "";
        String sim = r.seSim.isEmpty() ? "" : " O agente diz que então: " + r.seSim, nao = r.seNao.isEmpty() ? "" : " O agente diz que então: " + r.seNao;
        List<Botao> l = new ArrayList<>();
        String rs, rn, es, en;
        switch (r.tipo) {
            case "autorizar": rs = "Autorizar continuidade"; rn = "Não autorizar"; es = "Envia ao agente " + r.agente + " que ele pode continuar."; en = "Envia ao agente " + r.agente + " para manter a tarefa suspensa."; break;
            case "proposta": rs = "Aprovar proposta"; rn = "Recusar"; es = "Envia a aprovação ao agente " + r.agente + "."; en = "Envia a recusa ao agente " + r.agente + "."; break;
            case "sugestao": rs = "Aceitar sugestão"; rn = "Dispensar"; es = "Envia ao agente " + r.agente + " que a sugestão foi aceita."; en = "Envia ao agente " + r.agente + " que a sugestão foi dispensada."; break;
            default: rs = "Confirmar"; rn = "Negar"; es = "Responde sim ao agente " + r.agente + "."; en = "Responde não ao agente " + r.agente + ".";
        }
        l.add(new Botao(rs, Acao.CONFIRMAR, es + sim + so + mais, s));
        l.add(b(rn, Acao.NEGAR, en + nao));
        l.add(b("Responder", Acao.TEXTO, "Envia o seu texto ao agente. Texto livre não conta como autorização."));
        return l;
    }

    /** Demandas que não são de agente. {@code conferida}: a origem foi conferida pelo aplicativo, não pelo que o texto diz. */
    public static List<Botao> de(String tipo, boolean conferida) {
        List<Botao> l = new ArrayList<>(); Botao origem = b("Abrir a origem", Acao.ORIGEM, "Mostra a mensagem onde ela chegou."), fora = b("Dispensar", Acao.DISPENSAR, "Tira o card. Nada é enviado.");
        switch (tipo) {
            case "renovacao": l.add(b("Abrir renovação", Acao.ABRIR, "Abre a página oficial ou a que você cadastrou. Abrir não compra nem paga.")); break;
            case "orcamento": l.add(b("Preparar orçamento", Acao.PREPARAR, "Monta um rascunho para você conferir. Nada é enviado ao cliente.")); break;
            case "pedido": l.add(b("Consultar pedido", Acao.ABRIR, "Abre o sistema de vendas para você ver o pedido. Não altera nada.")); break;
            case "cobranca": l.add(b("Conferir cobrança", Acao.ORIGEM, "Abre a mensagem da cobrança para conferir quem cobra, valor e vencimento. Não paga nada.")); l.add(b("Criar lembrete", Acao.LEMBRAR, "Cria um lembrete do vencimento. Não paga nada.")); l.add(fora); return l;
            case "reuniao": l.add(b("Agendar reunião", Acao.AGENDAR, "Abre o calendário preenchido; você confere e salva. Ninguém é convidado.")); break;
            case "reclamacao": l.add(b("Preparar resposta", Acao.PREPARAR, "Monta um rascunho para você revisar. Nada é enviado ao cliente.")); break;
            case "proposta": l.add(b("Ver proposta", Acao.ORIGEM, "Mostra a proposta. Não aceita nada.")); break;
            case "resposta": l.add(b("Responder cliente", Acao.PREPARAR, "Monta um rascunho; o envio é seu.")); break;
            default: break;
        }
        // Origem não conferida: nenhum botão que use o texto para preencher algo além do rascunho ou abra endereço.
        if (!conferida && (tipo.equals("renovacao") || tipo.equals("cobranca"))) l.clear();
        l.add(origem); l.add(fora); return l;
    }

    /**
     * Resposta curta falada ou digitada. Só vale quando há exatamente um card aberto, não sensível, e a frase é inteira:
     * "sim" nunca autoriza vários, nem "tudo", nem o que envolve dinheiro, exclusão ou envio. Null = perguntar qual.
     */
    public static Acao fala(String frase, List<Recado> abertos) {
        if (abertos.size() != 1) return null;
        String f = Text.key(frase);
        if (f.matches("(nao|nego|negar|nao autorizo|nao autorizar|nao confirmo|nao pode)")) return Acao.NEGAR;
        if (abertos.get(0).sensivel()) return null;
        return f.matches("(sim|confirmo|confirmar|confirmado|autorizo|autorizar|pode continuar|autorizo a continuidade)") ? Acao.CONFIRMAR : null;
    }
}
