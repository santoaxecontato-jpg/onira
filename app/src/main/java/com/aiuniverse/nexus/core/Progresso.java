package com.aiuniverse.nexus.core;

import java.util.Locale;

/**
 * From the real steps of a task (core/Etapa) to what the card shows and what the voice says. Pure rules, without Android and without any AI:
 * the same event always gives the same card and the same sentence. The page has a copy of the card part (onira-progresso.js); both read
 * qa/voz/progresso-casos.json in their tests, so they cannot drift apart.
 *
 * Progress is only what can be counted: tools that finished without failing. Never a percentage and never an estimate.
 */
public final class Progresso {
    /** How the person wants to hear about a task. AUTO is the suggested default: only the card outside a conversation, short narration inside one. */
    public enum Modo {
        SILENCIOSO("silencioso"), VISUAL("visual"), SOM("som"), RESUMIDA("resumida"), DETALHADA("detalhada");
        public final String id; Modo(String id) { this.id = id; }
        /** @param conversa the request was spoken, so the answer comes by voice too */
        public static Modo de(String id, boolean conversa) {
            for (Modo m : values()) if (m.id.equals(id)) return m;
            return conversa ? RESUMIDA : VISUAL;
        }
    }
    /** A short sound in place of words (mode SOM). */
    public enum Som { PASSO, FALHA }
    /** What to tell aloud about one step: a sentence, a sound, or nothing (both null). */
    public static final class Aviso {
        public final String fala; public final Som som;
        Aviso(String fala, Som som) { this.fala = fala; this.som = som; }
        @Override public String toString() { return fala != null ? fala : som != null ? "♪" + som.name().toLowerCase(Locale.ROOT) : ""; }
    }
    /** Waits more than this after the start before the first spoken notice in short narration: a quick request is answered, not narrated. */
    public static final long CALMA = 1500;

    // the card of the task in hand
    private String tarefa = "", titulo = "", etapa = "", ferramenta = "", falada = "", faladaFerramenta = "";
    private Etapa.Tipo estado; private int tentativa, restantes = -1, feitas, falhas; private boolean aberta, fim, cancelando; private long inicio; private int faladas;

    /**
     * Takes an event of the task in hand. Refused (false): one of another task that is not a new start, anything after the end,
     * and, after cancel(), everything but the one CANCELADO. That is what makes a stop final: nothing is shown or said afterwards.
     */
    public synchronized boolean aceita(Etapa e) {
        if (e == null || e.tipo == null) return false;
        if (e.tipo == Etapa.Tipo.INICIO) {
            if (e.tarefa.equals(tarefa) && !fim) return false; // the same task does not start twice
            tarefa = e.tarefa; titulo = curta(e.texto, 90); etapa = ""; ferramenta = e.ferramenta; falada = ""; faladaFerramenta = "";
            estado = Etapa.Tipo.INICIO; tentativa = 0; restantes = -1; feitas = 0; falhas = 0; aberta = false; fim = false; cancelando = false; inicio = e.quando; faladas = 0; return true;
        }
        if (!e.tarefa.equals(tarefa) || fim) return false;
        if (cancelando && e.tipo != Etapa.Tipo.CANCELADO) return false;
        switch (e.tipo) {
            case FERRAMENTA: if (aberta) feitas++; aberta = true; ferramenta = e.ferramenta; etapa = e.texto; break;
            // A phase of the tool still open (the answer to an authorization) does not close it; any other phase means the tool returned.
            case ETAPA: if (aberta && !(e.ferramenta.length() > 0 && e.ferramenta.equals(ferramenta))) { feitas++; aberta = false; } if (!e.ferramenta.isEmpty()) ferramenta = e.ferramenta; etapa = e.texto; break;
            case FALHA: aberta = false; falhas++; if (!e.texto.isEmpty()) etapa = e.texto; break;
            case TROCA: aberta = true; ferramenta = e.ferramenta; if (!e.texto.isEmpty()) etapa = e.texto; break;
            case AUTORIZACAO: if (!e.texto.isEmpty()) etapa = e.texto; break;
            case CONCLUIDO: if (aberta) feitas++; aberta = false; fim = true; if (!e.texto.isEmpty()) etapa = e.texto; break; // the answer, as the result
            case CANCELADO: case DESISTENCIA: aberta = false; fim = true; if (!e.texto.isEmpty()) etapa = e.texto; break;
            default: break;
        }
        estado = e.tipo; if (e.tipo == Etapa.Tipo.FERRAMENTA || e.tipo == Etapa.Tipo.TROCA) tentativa = Math.max(0, e.tentativa); else if (e.tentativa > 0) tentativa = e.tentativa;
        if (e.restantes >= 0 || e.tipo == Etapa.Tipo.TROCA) restantes = e.restantes;
        return true;
    }

    /** The person stopped the task: from now on only its CANCELADO gets through. */
    public synchronized void cancela(String id) { if (id != null && id.equals(tarefa) && !fim) cancelando = true; }
    public synchronized String tarefa() { return tarefa; }
    public synchronized boolean ativa() { return !tarefa.isEmpty() && !fim; }
    public synchronized int feitas() { return feitas; }
    public synchronized int falhas() { return falhas; }
    public synchronized boolean fim() { return fim; }

    /** Status in words, as the card shows it. */
    public static String rotulo(Etapa.Tipo t, int restantes) {
        if (t == null) return "";
        switch (t) {
            case FALHA: return restantes == 0 ? "Falhou" : "Falhou, tentando de novo";
            case TROCA: return "Trocando de ferramenta";
            case AUTORIZACAO: return "Aguardando você";
            case CONCLUIDO: return "Concluído";
            case CANCELADO: return "Cancelado";
            case DESISTENCIA: return "Não concluído";
            default: return "Em andamento";
        }
    }

    /** The card, as the page receives it inside "task_step" (field "vista"). */
    public synchronized String vista() {
        return "{\"tarefa\":" + Json.write(tarefa) + ",\"titulo\":" + Json.write(titulo) + ",\"estado\":\"" + (estado == null ? "" : estado.name().toLowerCase(Locale.ROOT))
            + "\",\"rotulo\":" + Json.write(rotulo(estado, restantes)) + ",\"etapa\":" + Json.write(etapa) + ",\"ferramenta\":" + Json.write(ferramenta)
            + ",\"tentativa\":" + tentativa + ",\"restantes\":" + restantes + ",\"feitas\":" + feitas + ",\"falhas\":" + falhas + ",\"fim\":" + fim + "}";
    }

    /**
     * What to tell aloud about an event already taken by aceita(). Deterministic, short, never the same sentence twice in a row.
     * @param conversa the request was spoken (the page already reads an authorization aloud then)
     * @param respostaFalada the answer itself will be spoken: then the end needs no "Pronto."
     */
    public synchronized Aviso aviso(Etapa e, Modo m, boolean conversa, boolean respostaFalada) {
        if (e == null || m == null || !e.tarefa.equals(tarefa) || m == Modo.SILENCIOSO || m == Modo.VISUAL) return null;
        boolean detalhe = m == Modo.DETALHADA; String f = null;
        switch (e.tipo) {
            case INICIO: if (detalhe) f = "Começando."; break;
            case ETAPA: if (detalhe && real(e.texto)) f = curta(e.texto, 60); break;
            case FERRAMENTA: {
                boolean nova = !e.ferramenta.equals(faladaFerramenta);
                if (detalhe ? real(e.texto) : nova && (faladas > 0 || e.quando - inicio >= CALMA)) f = curta(e.texto, 60);
                break;
            }
            case TROCA: f = "Tentando outro caminho."; break;
            case FALHA: if (detalhe || relevante(e)) f = falha(e.falha); break;
            case AUTORIZACAO: if (!conversa) f = "Preciso da sua autorização."; break;
            case DESISTENCIA: f = "Não consegui concluir."; break;
            case CONCLUIDO: if (!respostaFalada && (detalhe || faladas > 0)) f = "Pronto."; break;
            default: break; // CANCELADO: the person asked for it and already heard the short sound
        }
        if (f == null || f.isEmpty() || f.equals(falada)) return null;
        falada = f; faladas++; if (e.tipo == Etapa.Tipo.FERRAMENTA || e.tipo == Etapa.Tipo.TROCA) faladaFerramenta = e.ferramenta;
        if (m == Modo.SOM) return e.tipo == Etapa.Tipo.FALHA || e.tipo == Etapa.Tipo.DESISTENCIA ? new Aviso(null, Som.FALHA) : new Aviso(null, Som.PASSO);
        return new Aviso(f, null);
    }

    /** A failure worth telling in short narration: nothing is left to try, or the person can do something about it. */
    static boolean relevante(Etapa e) {
        if (e.restantes == 0) return true; Etapa.Falha f = e.falha;
        return f == Etapa.Falha.SEM_INTERNET || f == Etapa.Falha.SEM_PERMISSAO || f == Etapa.Falha.LIMITE || f == Etapa.Falha.CONFIGURACAO;
    }
    static String falha(Etapa.Falha f) {
        if (f == null) return "Essa etapa falhou.";
        switch (f) {
            case SEM_INTERNET: return "Estou sem internet.";
            case SEM_PERMISSAO: return "Falta uma permissão.";
            case LIMITE: return "O limite grátis acabou.";
            case CONFIGURACAO: return "Falta configurar isso.";
            default: return "Essa etapa falhou.";
        }
    }
    /** "Pensando…" and "Decidindo o próximo passo…" are the executor waiting for a model, not a step of the task. */
    public static boolean real(String t) { String s = t == null ? "" : t.trim(); return !s.isEmpty() && !s.startsWith("Pensando") && !s.startsWith("Decidindo"); }
    /** Why a tool did not deliver, from the words of its result. Only the obvious cases; the rest is temporary. */
    public static Etapa.Falha motivo(String resultado) {
        String r = resultado == null ? "" : resultado.toLowerCase(Locale.ROOT);
        if (r.startsWith("permissao") || r.contains("permissão")) return Etapa.Falha.SEM_PERMISSAO;
        if (r.contains("sem internet") || r.contains("sem conexão") || r.contains("unknownhost")) return Etapa.Falha.SEM_INTERNET;
        if (r.contains("limite") || r.contains("429")) return Etapa.Falha.LIMITE;
        if (r.contains("chave") || r.contains("configur")) return Etapa.Falha.CONFIGURACAO;
        if (r.contains("indispon") || r.contains("fora do ar")) return Etapa.Falha.INDISPONIVEL;
        return Etapa.Falha.TEMPORARIA;
    }
    /** A tool result that says it did not work. */
    public static boolean falhou(String resultado) { return resultado != null && (resultado.startsWith("Falhou") || resultado.startsWith("Bloqueado") || resultado.startsWith("PERMISSAO")); }
    /** Cut at a word, so a spoken notice stays short. */
    public static String curta(String t, int max) {
        String s = t == null ? "" : t.replaceAll("\\s+", " ").trim(); if (s.length() <= max) return s;
        int c = s.lastIndexOf(' ', max - 1); return (c > max / 2 ? s.substring(0, c) : s.substring(0, max - 1)).replaceAll("[,;:.\\s]+$", "") + "…";
    }

    /** What to do with a notice now. */
    public enum Vez { AGORA, ESPERA, DESCARTA }
    /**
     * Notices never get in the way: never while the person is being heard, never over an answer. If another notice is being said, the new one waits
     * (replacing one that already waited); see Fila.
     */
    public static Vez vez(boolean ouvindo, boolean respondendo, boolean avisando) {
        if (ouvindo || respondendo) return Vez.DESCARTA;
        return avisando ? Vez.ESPERA : Vez.AGORA;
    }
    /** One place in line: the newest notice replaces the one waiting, and one that waited too long is dropped. */
    public static final class Fila {
        public static final long VALIDADE = 4000;
        private String texto; private long em;
        public synchronized void poe(String t, long agora) { texto = t; em = agora; }
        /** The notice to say now, or null when none or too old. */
        public synchronized String tira(long agora) { String t = texto; texto = null; return t != null && agora - em <= VALIDADE ? t : null; }
        public synchronized void limpa() { texto = null; }
    }
}
