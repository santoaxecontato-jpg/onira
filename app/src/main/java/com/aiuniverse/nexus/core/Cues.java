package com.aiuniverse.nexus.core;

import java.util.EnumSet;
import java.util.Set;

/** Which short sound is heard, and when. Pure rules, so they are tested without a tablet: no two sounds almost together, and never one for something that did not happen. */
public final class Cues {
    /** file, length in ms, weight (the higher one wins when two arrive together), name on screen */
    public enum Cue {
        OPEN("abre", 150, 5, "Microfone ligado"), BACK("volta", 95, 3, "Voltando a escutar"), CLOSE("fecha", 150, 4, "Microfone desligado"), NAME("nome", 190, 7, "Ouvi o nome ONI"), HEARD("ouvi", 110, 6, "Você terminou de falar"),
        SENT("envia", 130, 2, "Pedido encaminhado"), SPEAK("fala", 120, 1, "Vou responder"), CUT("corta", 90, 6, "Resposta interrompida"), CANCEL("cancela", 190, 6, "Gravação cancelada"), FAIL("falha", 300, 9, "Algo falhou"), BYE("fim", 330, 8, "Conversa encerrada");
        public final String file, label; public final int ms, weight; Cue(String f, int m, int w, String l) { file = f; ms = m; weight = w; label = l; }
    }
    /** essencial: only what tells whether I am being heard; equilibrado: all, without the confirmations that would come right after another sound; completo: all. */
    public static final String[] LEVELS = {"essencial", "equilibrado", "completo"};
    private static final Set<Cue> ESSENTIAL = EnumSet.of(Cue.OPEN, Cue.CLOSE, Cue.NAME, Cue.HEARD, Cue.FAIL, Cue.CUT);
    public boolean on = true; public String level = "equilibrado"; public final Set<Cue> off = EnumSet.noneOf(Cue.class);
    private Cue last; private long lastAt = Long.MIN_VALUE / 2;

    public synchronized boolean allow(Cue c, long now) {
        if (!on || off.contains(c)) return false; if (level.equals("essencial") && !ESSENTIAL.contains(c)) return false;
        long since = now - lastAt; if (last != null && since >= 0) {
            if (since < Math.max(260, last.ms + 90) && c.weight <= last.weight) return false;      // two at once: only the one that matters more
            if (c == Cue.OPEN && last == Cue.NAME && since < 1500) return false;                    // the name was heard: that sound already says "I am listening"
            if ((c == Cue.OPEN || c == Cue.BACK) && last == Cue.CUT && since < 1200) return false;
            if (c == last && since < 700) return false;
            if (!level.equals("completo") && (c == Cue.SENT && last == Cue.HEARD && since < 1600 || c == Cue.SPEAK && since < 1600)) return false;
        }
        last = c; lastAt = now; return true;
    }
    /** A session that opens right after an answer, or after a silence, is the same talk: it returns, it does not begin. */
    public static Cue opening(long sinceSpeech, long sinceSilence) { return sinceSilence >= 0 && sinceSilence < 2500 ? null : sinceSpeech >= 0 && sinceSpeech < 3000 ? Cue.BACK : Cue.OPEN; }
}
