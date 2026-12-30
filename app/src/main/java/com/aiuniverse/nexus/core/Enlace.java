package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** The rules of the link with the PC: what each failure means, when to try again, when to look for the PC and what may be sent twice.
 *  No network, no clock and no Android in here: time comes from outside, so every rule is tested on any computer. */
public final class Enlace {
    /** What the person sees. */
    public enum Estado {
        SEM_PAR("Nenhum computador pareado", "Este tablet ainda não conhece o seu PC.", "No PC, abra ABRIR_NEXUS_PC.cmd e depois PAREAR_TABLET.cmd. Aqui, toque em Importar pareamento."),
        CONECTADO("Conectado", "O tablet e o computador estão se falando, com a chave do seu PC conferida.", ""),
        RECONECTANDO("Reconectando", "A conversa com o computador caiu agora há pouco.", "Não precisa fazer nada: estou tentando de novo sozinha."),
        INDISPONIVEL("Computador indisponível", "Ninguém respondeu no endereço do PC. Ele pode estar desligado, dormindo, em outra rede ou com a janela do NEXUS fechada.", "Ligue ou acorde o PC, confira se ele está na mesma rede Wi-Fi e se a janela do NEXUS está aberta."),
        INTERROMPIDO("Serviço interrompido", "O computador está ligado, mas o programa do NEXUS não está atendendo.", "No PC, abra ABRIR_NEXUS_PC.cmd e deixe a janela aberta."),
        AUTENTICACAO("Autenticação necessária", "O computador não reconheceu este tablet, ou quem respondeu não é o PC pareado. Nada foi enviado a ele.", "No PC, rode PAREAR_TABLET.cmd. Aqui, toque em Importar pareamento."),
        SEM_REDE("Rede indisponível", "O tablet está sem Wi-Fi ou cabo.", "Ligue o Wi-Fi do tablet na mesma rede do PC. Eu reconecto sozinha quando a rede voltar.");
        public final String titulo, explica, fazer;
        Estado(String t, String e, String f) { titulo = t; explica = e; fazer = f; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    /** What really happened on the wire. */
    public enum Falha {
        SEM_REDE, RECUSOU, SEM_ROTA, SEM_RESPOSTA, CAIU, OUTRA_CHAVE, OUTRO_ENDERECO, DATA, NAO_PAREADO, EXPIRADO, ESPERE;
        /** The PC may simply have another address now. */
        boolean procura() { return this == RECUSOU || this == SEM_ROTA || this == SEM_RESPOSTA || this == OUTRA_CHAVE || this == OUTRO_ENDERECO; }
        /** Trying again by itself will not help; only the person can. */
        boolean pessoa() { return this == NAO_PAREADO || this == EXPIRADO; }
    }

    public static final long MINUTO = 60_000, GIRO = 7 * 24 * 60 * MINUTO;
    private static final long BASE = 2_000, TETO = 5 * MINUTO, BUSCA = 5 * MINUTO, BUSCA_TETO = 60 * MINUTO;
    private final Random sorte;
    private boolean par, rede = true, jaFalou; private Estado estado = Estado.SEM_PAR; private Falha falha; private String detalhe = "";
    private int falhas, buscas; private long busca = Long.MIN_VALUE, desde, visto, perdeu;

    public Enlace(Random r) { sorte = r; }

    public synchronized Estado estado() { return estado; }
    public synchronized Falha falha() { return falha; }
    public synchronized int falhas() { return falhas; }
    public synchronized boolean temPar() { return par; }
    /** The PC itself refused this tablet: only a new pairing, or one careful question from time to time, makes sense. */
    public synchronized boolean barrado() { return par && falha != null && falha.pessoa(); }
    /** Since when it is like this, and when the PC last answered (0: never in this session). */
    public synchronized long desde() { return desde; }
    public synchronized long visto() { return visto; }
    public synchronized String explica() { return detalhe.isEmpty() ? estado.explica : detalhe; }
    public synchronized String fazer() { return falha == Falha.DATA ? "Acerte a data e a hora do tablet e do PC para automáticas." : estado.fazer; }
    /** One line for whoever asked for something and could not get it. */
    public synchronized String frase() { return estado.titulo + ". " + explica() + (fazer().isEmpty() ? "" : " " + fazer()); }

    private boolean muda(Estado e, String d, long agora) { boolean m = e != estado || !d.equals(detalhe); if (e != estado) desde = agora; estado = e; detalhe = d; return m; }
    /** @return whether the screen must be told. */
    public synchronized boolean pareado(boolean sim, long agora) {
        par = sim; falhas = buscas = 0; busca = Long.MIN_VALUE; falha = null; jaFalou = false; visto = 0;
        return muda(!sim ? Estado.SEM_PAR : rede ? Estado.RECONECTANDO : Estado.SEM_REDE, sim && rede ? "Procurando o computador pareado." : "", agora);
    }
    public synchronized boolean rede(boolean tem, long agora) {
        boolean voltou = tem && !rede; if (!tem && rede) perdeu = agora; rede = tem; if (!par) return false;
        if (!tem) return muda(Estado.SEM_REDE, "", agora);
        if (voltou) { zerar(); return muda(Estado.RECONECTANDO, "A rede voltou; falando com o computador.", agora); } return false;
    }
    public boolean ok(long agora) { return ok(agora, agora); }
    /** @param inicio when the request left: an answer already on its way when the Wi-Fi fell does not mean the Wi-Fi is back. */
    public synchronized boolean ok(long inicio, long agora) { if (!par || !rede && inicio <= perdeu) return false; falhas = buscas = 0; busca = Long.MIN_VALUE; falha = null; jaFalou = true; visto = agora; rede = true; return muda(Estado.CONECTADO, "", agora); }
    public synchronized boolean falhou(Falha f, long agora) {
        if (!par || !rede && f != Falha.SEM_REDE) return false;
        // Having to wait is not news about who the PC is.
        if (f == Falha.ESPERE && estado == Estado.AUTENTICACAO) { falhas++; return false; }
        falhas++; falha = f;
        // Right after a good conversation one failure is a hiccup; a second one gets its real name.
        if (falhas == 1 && jaFalou && !f.pessoa() && f != Falha.SEM_REDE && f != Falha.DATA) return muda(Estado.RECONECTANDO, "", agora);
        switch (f) {
            case SEM_REDE: return muda(Estado.SEM_REDE, "", agora);
            case RECUSOU: return muda(Estado.INTERROMPIDO, "", agora);
            case SEM_ROTA: return muda(Estado.INDISPONIVEL, "O endereço do PC não existe na rede agora: ele está desligado, dormindo ou em outra rede.", agora);
            case OUTRA_CHAVE: return muda(Estado.AUTENTICACAO, "Quem respondeu no endereço do PC não provou ter a chave dele. Nada foi enviado.", agora);
            case NAO_PAREADO: return muda(Estado.AUTENTICACAO, "O computador é o seu, mas não aceita mais este tablet. O pareamento foi renovado ou desfeito.", agora);
            case EXPIRADO: return muda(Estado.AUTENTICACAO, "O pareamento venceu por falta de uso (90 dias).", agora);
            case DATA: return muda(Estado.AUTENTICACAO, "O certificado do PC está fora da validade para a data deste tablet.", agora);
            case ESPERE: return muda(Estado.RECONECTANDO, "O computador pediu para esperar um pouco antes de tentar de novo.", agora);
            case OUTRO_ENDERECO: return muda(Estado.RECONECTANDO, "O PC está trocando de endereço.", agora);
            case CAIU: return muda(Estado.INTERROMPIDO, "O computador atende, mas a conversa cai no meio.", agora);
            default: return muda(Estado.INDISPONIVEL, "", agora);
        }
    }
    /** The person asked, or the network changed: start over without waiting. */
    public synchronized void zerar() { falhas = buscas = 0; busca = Long.MIN_VALUE; }

    /** How long until the next contact. Apart from the first tries it grows and never lines up with a clock; 0 means wait for an event. */
    public synchronized long espera(long parado) {
        if (!par || !rede) return 0;
        if (estado == Estado.CONECTADO) return parado < 2 * MINUTO ? 30_000 : parado < 10 * MINUTO ? MINUTO : 5 * MINUTO;
        if (falhas == 0) return 200;
        if (falha != null && falha.pessoa()) return 15 * MINUTO;
        long t = Math.min(TETO, BASE << Math.min(12, falhas - 1)); return t / 2 + (long) (sorte.nextDouble() * t / 2);
    }
    /** Whether to look for the PC in the network now. Asking counts as doing it: the next one is only allowed later and later. */
    public synchronized boolean procurar(long agora) {
        if (!par || !rede || falhas < 2 || falha == null || !falha.procura() || busca != Long.MIN_VALUE && agora < busca) return false;
        busca = agora + Math.min(BUSCA_TETO, BUSCA << Math.min(6, buscas)); buscas++; return true;
    }

    // ---- addresses
    public static boolean privado(String host) {
        if (host == null || !host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false; String[] s = host.split("\\."); int[] n = new int[4];
        for (int i = 0; i < 4; i++) { n[i] = Integer.parseInt(s[i]); if (n[i] > 255 || !Integer.toString(n[i]).equals(s[i])) return false; }
        return n[0] == 10 || n[0] == 192 && n[1] == 168 || n[0] == 172 && n[1] >= 16 && n[1] <= 31;
    }
    private static String base(String ip) { return ip.substring(0, ip.lastIndexOf('.') + 1); }
    /** The other addresses of the same /24, nearest first. Empty when the tablet is in another network: nobody else's network is ever searched by itself. */
    public static List<String> vizinhos(String pc, String meu, boolean pediu) {
        List<String> l = new ArrayList<>(); if (pc == null || meu == null || meu.indexOf('.') < 0 || pc.indexOf('.') < 0 || !pediu && !base(pc).equals(base(meu))) return l;
        String b = base(meu); int c = Integer.parseInt(pc.substring(pc.lastIndexOf('.') + 1));
        for (int d = 0; d < 255; d++) for (int n : d == 0 ? new int[]{c} : new int[]{c - d, c + d}) if (n > 0 && n < 255 && !(b + n).equals(meu) && !(b + n).equals(pc)) l.add(b + n);
        return l;
    }

    // ---- what may go twice
    private static final Set<String> LE = new HashSet<>(Arrays.asList("summary", "detail", "file")), MUDA = new HashSet<>(Arrays.asList("start", "resume", "answer", "tool_result", "cancel", "pause", "priority"));
    public static boolean muda(String op) { return MUDA.contains(op); }
    /** Only what reads, or what this PC promises to do once for the same number, goes again by itself. */
    public static boolean repete(String caminho, String op, boolean numerado, int servidor) {
        if (caminho.equals("/ola") || caminho.equals("/status") || caminho.equals("/dashboard")) return true;
        if (caminho.equals("/token")) return "novo".equals(op);
        if (caminho.equals("/claude")) return LE.contains(op) || MUDA.contains(op) && numerado && servidor >= 2;
        return caminho.equals("/action") && numerado && servidor >= 2; // questions to a model cost a turn each: never repeated
    }
}
