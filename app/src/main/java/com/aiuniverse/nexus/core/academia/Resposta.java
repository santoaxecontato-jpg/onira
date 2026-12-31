package com.aiuniverse.nexus.core.academia;

import java.util.ArrayList;
import java.util.List;

/** Resposta de uma área. Diz de onde veio e quão firme é, para a ONIRA nunca apresentar simulação como lei. */
public final class Resposta {
    /** Situação da regra usada. */
    public enum Situacao { VIGENTE, FUTURA, PROJETO, SIMULACAO, ESTIMATIVA, CONCEITO, FALTA_DADO }
    /** Prioridade de alerta proativo. */
    public enum Nivel { CRITICO, URGENTE, IMPORTANTE, OPORTUNIDADE, INFORMATIVO }

    public final String area;
    public String texto;
    public Situacao situacao;
    public final List<String> fontes = new ArrayList<>();
    /** Data em que a regra foi conferida (AAAA-MM-DD). */
    public String conferidoEm = "";
    public final List<String> limites = new ArrayList<>();
    /** Precisa de contador, advogado ou outro profissional antes de agir. */
    public boolean profissional;
    /** Ação real (pagar, demitir, mudar regime...) nunca é feita pela ONIRA: só sugerida. */
    public boolean decisaoHumana;

    public Resposta(String area, String texto, Situacao situacao) { this.area = area; this.texto = texto; this.situacao = situacao; }
    public Resposta fonte(String f) { fontes.add(f); return this; }
    public Resposta limite(String l) { limites.add(l); return this; }
    public Resposta conferido(String d) { conferidoEm = d; return this; }
    public Resposta comProfissional() { profissional = true; return this; }
    public Resposta comDecisaoHumana() { decisaoHumana = true; return this; }

    /** Texto final para tela e voz: resposta, situação, limites e fonte. */
    public String falar() {
        StringBuilder b = new StringBuilder(texto);
        switch (situacao) {
            case FUTURA: b.append("\nAinda não vale: é regra aprovada para o futuro."); break;
            case PROJETO: b.append("\nÉ projeto, não é lei."); break;
            case SIMULACAO: b.append("\nIsto é uma simulação."); break;
            case ESTIMATIVA: b.append("\nIsto é uma estimativa."); break;
            default: break;
        }
        for (String l : limites) b.append("\n").append(l);
        if (profissional) b.append("\nConfirme com o contador ou advogado antes de decidir.");
        if (!fontes.isEmpty()) b.append("\nFonte: ").append(String.join("; ", fontes)).append(conferidoEm.isEmpty() ? "" : " (conferido em " + conferidoEm + ")");
        return b.toString();
    }
}
