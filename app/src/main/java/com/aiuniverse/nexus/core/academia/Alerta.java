package com.aiuniverse.nexus.core.academia;

/** Um aviso proativo. É uma hipótese para a pessoa conferir: a ONIRA não faz nada sozinha. */
public final class Alerta {
    public final String id;
    public final Resposta.Nivel nivel;
    public final String titulo, evidencia, hipotese, validar, acao;
    Alerta(String id, Resposta.Nivel nivel, String titulo, String evidencia, String hipotese, String validar, String acao) {
        this.id = id; this.nivel = nivel; this.titulo = titulo; this.evidencia = evidencia; this.hipotese = hipotese; this.validar = validar; this.acao = acao;
    }
    public String falar() { return "[" + nivel + "] " + titulo + " Evidência: " + evidencia + ". Hipótese (correlação não prova causa): " + hipotese + ". Para confirmar: " + validar + ". Sugestão: " + acao + "."; }
}
