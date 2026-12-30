package com.aiuniverse.nexus.core;

/** What really happened with one step, with the evidence. */
public final class Receipt {
    /** CONFERIDO: the tablet's state proves it. ENVIADO: handed over, no way to check. The others did not happen. */
    public enum State { CONFERIDO, ENVIADO, FALHOU, SEM_PERMISSAO, NEGADO, PULADO, CANCELADO;
        public boolean done() { return this == CONFERIDO || this == ENVIADO; } }
    public final Act act; public State state; public String text = "", before = "", evidence = ""; public long ms; public int tries;
    Receipt(Act a) { act = a; }
    @Override public String toString() { return state + " " + act + " | " + text + (evidence.isEmpty() ? "" : " | " + evidence) + " | " + ms + " ms"; }
}
