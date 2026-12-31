package com.aiuniverse.nexus.core;

/**
 * One real step of a task, told to the person: the progress card, the spoken notice and the learning log read the same thing.
 * Made only from what the executor actually did; never a guessed percentage.
 */
public final class Etapa {
    /** What happened. The card and the voice decide what to show or say from this, without asking any AI. */
    public enum Tipo { INICIO, ETAPA, FERRAMENTA, FALHA, TROCA, AUTORIZACAO, CONCLUIDO, CANCELADO, DESISTENCIA }

    /** Why a tool did not deliver. Each one has its own handling (Smart Fallback). */
    public enum Falha { TEMPORARIA, INDISPONIVEL, LIMITE, SEM_INTERNET, SEM_PERMISSAO, CONFIGURACAO, INCOMPATIVEL, FORMATO, SEM_CAPACIDADE, BAIXA_QUALIDADE }

    public final String tarefa;      // id of the task, the same in every step of it
    public final Tipo tipo;
    public final String texto;       // short sentence in plain Portuguese, ready to show or speak
    public final String ferramenta;  // tool or provider in use, "" when none
    public final int tentativa;      // 1 on the first try of this step, 0 when not a try
    public final int restantes;      // eligible alternatives still left, -1 when unknown
    public final Falha falha;        // only for FALHA, TROCA and DESISTENCIA, else null
    public final long quando;

    public Etapa(String tarefa, Tipo tipo, String texto, String ferramenta, int tentativa, int restantes, Falha falha, long quando) {
        this.tarefa = tarefa == null ? "" : tarefa; this.tipo = tipo; this.texto = texto == null ? "" : texto;
        this.ferramenta = ferramenta == null ? "" : ferramenta; this.tentativa = tentativa; this.restantes = restantes; this.falha = falha; this.quando = quando;
    }

    /** Whoever shows or tells the steps. Must return fast: it runs on the executor's thread. */
    public interface Ouvinte { void etapa(Etapa e); }

    /** As the WebView receives it, message "task_step". */
    public String json() {
        return "{\"tarefa\":" + Json.write(tarefa) + ",\"tipo\":\"" + tipo.name().toLowerCase(java.util.Locale.ROOT) + "\",\"texto\":" + Json.write(texto)
                + ",\"ferramenta\":" + Json.write(ferramenta) + ",\"tentativa\":" + tentativa + ",\"restantes\":" + restantes
                + ",\"falha\":" + (falha == null ? "null" : "\"" + falha.name().toLowerCase(java.util.Locale.ROOT) + "\"") + ",\"quando\":" + quando + "}";
    }
}
