package com.aiuniverse.nexus.core.academia;

/** Uma área da ONIRA Business Academy (tributário, trabalhista, CFO...). Responde sem IA: regra, fórmula e fonte. */
public interface Area {
    /** Identificador curto, sem acento: "tributario", "trabalhista", "cfo"... */
    String id();
    /** Nome para a pessoa: "Tributário". */
    String nome();
    /** Resposta própria, ou null se o pedido não é desta área ou faltam dados que só a pessoa pode dar (nesse caso devolva uma Resposta pedindo o dado). */
    Resposta responder(String pedido, Contexto ctx);
}
