package com.aiuniverse.nexus.core.acao;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Prioridade de 0 a 100, feita de contas: assunto, prazo, quem espera, o que está parado, risco e tempo sem resposta.
 *  Urgente é o que tem hora; importante é o que pesa. Nada aqui muda permissão. */
public final class Prioridade {
    private Prioridade() {}
    public static final int URGENTE = 75, IMPORTANTE = 45;

    static int base(String tema) {
        switch (tema) {
            case Central.RECLAMACAO: return 60; case Central.AUTORIZACAO: return 58; case Central.ORCAMENTO: return 52; case Central.FINANCEIRO: return 45;
            case Central.ATENDIMENTO: case Central.COMPROMISSO: return 40; case Central.OPERACIONAL: return 35; case Central.OPORTUNIDADE: return 30; case Central.ACOMPANHAR: return 25; default: return 5;
        }
    }
    /** @param horas sem resposta da pessoa. {@code aprendido} vem das correções dela (de -20 a +20). */
    public static int calcular(Evento e, String tema, boolean urgenteNoTexto, long horas, LocalDate hoje, int aprendido) {
        if (tema.equals(Central.INFO)) return 5;
        int p = base(tema); boolean suspeito = Seguranca.suspeito(e.alertas);
        if (urgenteNoTexto && !suspeito) p += 20; // a pressa de um golpe não fura a fila
        LocalDate prazo = data(e.prazo);
        if (prazo != null) { long d = ChronoUnit.DAYS.between(hoje, prazo); p += d < 0 ? 30 : d == 0 ? 25 : d == 1 ? 18 : d <= 3 ? 10 : d <= 7 ? 4 : d > 30 ? -10 : 0; }
        if (tema.equals(Central.RECLAMACAO) || tema.equals(Central.ATENDIMENTO) || tema.equals(Central.ORCAMENTO)) p += 8; // cliente esperando
        if (tema.equals(Central.AUTORIZACAO) && !e.projeto.isEmpty()) p += 12; // projeto parado
        if (e.tipos.contains(Evento.Tipo.RISCO)) p += 6;
        if (e.estado == Evento.Estado.NOVO || e.estado == Evento.Estado.PENDENTE || e.estado == Evento.Estado.AGUARDANDO_AUTORIZACAO) p += (int) Math.min(20, Math.max(0, horas) / 3);
        p += Math.max(-20, Math.min(20, aprendido));
        if (suspeito) p = Math.min(p, 40);
        return Math.max(0, Math.min(100, p));
    }
    public static String palavra(int p) { return p >= URGENTE ? "urgente" : p >= IMPORTANTE ? "importante" : p >= 20 ? "normal" : "baixa"; }
    static LocalDate data(String iso) { try { return iso == null || iso.length() < 10 ? null : LocalDate.parse(iso.substring(0, 10)); } catch (java.time.DateTimeException e) { return null; } }
}
