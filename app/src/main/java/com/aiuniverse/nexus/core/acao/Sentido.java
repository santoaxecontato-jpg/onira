package com.aiuniverse.nexus.core.acao;

import java.util.ArrayList;
import java.util.List;

/** O que um texto quer dizer (Action Center). Uma mensagem pode ter várias intenções. Sem IA: regras e aprendizado. */
public final class Sentido {
    public enum Intencao { PEDIDO, PERGUNTA, AUTORIZA, NEGA, ADIA, RECLAMACAO, ELOGIO, SUGESTAO, OPINIAO, PRAZO, COMPROMISSO, OBRIGACAO, URGENCIA, AGUARDA, CONFIRMA_RECEBIMENTO, ORCAMENTO, PAGAMENTO, ENTREGA, REUNIAO, INFORMA }

    /** Uma intenção achada, com o trecho que a sustenta e sobre o que ela fala. */
    public static final class Parte {
        public final Intencao intencao; public final String trecho; public String assunto = ""; public boolean negada; public String referencia = ""; public String quando = "";
        public Parte(Intencao i, String trecho) { this.intencao = i; this.trecho = trecho; }
        @Override public String toString() { return intencao + (negada ? "(negada)" : "") + (assunto.isEmpty() ? "" : ":" + assunto) + (quando.isEmpty() ? "" : "@" + quando); }
    }

    public final String texto;
    public final List<Parte> partes = new ArrayList<>();
    /** 0 a 1. Abaixo de 0,6 a ONIRA pode pedir ajuda a uma IA gratuita ou perguntar à pessoa. */
    public double confianca;
    /** Termos que ficaram ambíguos (ex.: "isso", "aquele") e não foram resolvidos. */
    public final List<String> ambiguo = new ArrayList<>();

    public Sentido(String texto) { this.texto = texto == null ? "" : texto; }
    public boolean tem(Intencao i) { for (Parte p : partes) if (p.intencao == i && !p.negada) return true; return false; }
    @Override public String toString() { return partes + " conf=" + String.format(java.util.Locale.ROOT, "%.2f", confianca); }
}
