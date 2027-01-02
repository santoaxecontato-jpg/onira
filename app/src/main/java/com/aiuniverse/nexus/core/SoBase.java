package com.aiuniverse.nexus.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Só a minha base": the person tests what OFOM answers by herself, with no AI from outside, no search, no internet and no computer.
 * Two things live here: the sentences that ask for it ({@link #ler}), and the lock on the way out ({@link #fechar}).
 *
 * The lock is for the whole application while such a request is being answered, not only for its thread: nothing a request
 * starts on another thread can slip through. Every point that talks to the outside calls {@link #exigir} or looks at
 * {@link #fechado}; qa/core/.../SoBaseTest fails when a new way out is written without it.
 */
public final class SoBase {
    private SoBase() {}

    /* ---------------- the lock ---------------- */
    /** An IOException on purpose: whoever talks to the network already knows what to do when it cannot. */
    public static final class Bloqueado extends IOException {
        private static final long serialVersionUID = 1L;
        public Bloqueado(String oque) { super("modo só base: não consulto nada de fora (" + oque + ")"); }
    }
    /** An open request in this mode; close it when the answer is ready. */
    public static final class Janela implements AutoCloseable {
        private final long id; private Janela(long id) { this.id = id; }
        @Override public void close() { ABERTAS.remove(id); }
    }
    private static final Map<Long,Long> ABERTAS = new ConcurrentHashMap<>();
    private static final AtomicLong NUMERO = new AtomicLong();
    /** A request that was abandoned stuck never keeps the application cut off for good. */
    private static final long VALE_NANOS = 10L * 60 * 1_000_000_000L;
    private static final AtomicInteger BARRADAS = new AtomicInteger();
    public static Janela fechar() { long id = NUMERO.incrementAndGet(); ABERTAS.put(id, System.nanoTime()); return new Janela(id); }
    public static boolean fechado() {
        if (ABERTAS.isEmpty()) return false; long agora = System.nanoTime(); ABERTAS.values().removeIf(t -> agora - t > VALE_NANOS); return !ABERTAS.isEmpty();
    }
    /** At every way out. */
    public static void exigir(String oque) throws Bloqueado { if (fechado()) { BARRADAS.incrementAndGet(); throw new Bloqueado(oque); } }
    /** How many times something tried to leave while the lock was on. */
    public static int barradas() { return BARRADAS.get(); }
    /** Tools that consult someone or something outside the tablet, besides those whose contract already says "internet". */
    public static boolean externa(String tool) {
        return tool.equals(Act.AI) || tool.matches("claude_\\w+|conselho|pesquisar_web|ler_pagina|abrir_link|clima|criar_imagem|criar_video|analisar_\\w+|buscar_concorrentes|fin_banco|fin_google|vitrine|noticias_mundo|descobrir_ferramenta|instalar_app|app_estudar");
    }

    /* ---------------- what the person said ---------------- */
    /** What one sentence asks about this mode. */
    public static final class Pedido {
        /** The sentence asks for the mode (for what comes with it). */ public boolean pede;
        /** Stays on until told otherwise, for at most {@link #MINUTOS}. */ public boolean ligar;
        public boolean desligar;
        /** "O que você acha disso": a question about knowing, nothing is changed. */ public boolean opiniao;
        /** "Consegue fazer isso": only says whether she can; nothing runs. */ public boolean capacidade;
        /** Asked by the name of the command, "Academia". A command of the person's with that name wins. */ public boolean academia;
        /** What is left to be answered, in the person's own words; empty when only the mode was said. */ public String resto = "";
    }
    public static final int MINUTOS = 30;

    private static final String SO = "(?:so|somente|apenas|unicamente|exclusivamente)";
    private static final String BASE = "(?:base|baze|basi|bases|vase)(?: de (?:dados?|conhecimentos?))?(?: propria| interna)?";
    private static final String OUTRA = "(?:ia|ias|i\\.? ?a\\.?s?|iais|is|ai|ais|ahi|aias|as|inteligencias?(?: artificia(?:l|is))?)";
    private static final String MODO = "(?:modo (?:de )?(?:" + SO + " )?(?:(?:a|na|da|de) )?(?:(?:sua|minha) )?(?:base|baze|basi|bases|sobase)|(?:modo|comando) (?:da |de )?academia)";
    /** The command "Academia" of the network, said only by its name. "Vou à academia" and "academia às 18h" stay out: the whole sentence has to be this. */
    private static final String FRENTE = "^(?:(?:ok|ei|oi|ola|hey)[, ]+)?(?:(?:fom|fon|ofom|oni|onira|nexus)[,.!: ]+)?(?:por favor[, ]+)?", FIM = "(?: por favor| agora)?[\\s.!?]*$";
    private static final Pattern ACADEMIA = Pattern.compile(FRENTE + "(?:(?:lig|ativ|inici|execut|rod|us|acion|abr|cham)\\w* (?:a |o )?|entr\\w+ na )?academia" + FIM),
        ACADEMIA_FIM = Pattern.compile(FRENTE + "(?:deslig\\w+|desativ\\w+|encerr\\w+|par[ae]r?|sa[ie]r?(?: da)?|saia da|fech\\w+) (?:a |com a )?academia" + FIM),
        ACADEMIA_PERGUNTA = Pattern.compile(FRENTE + "academia *[:;] *(?=\\S)");
    /** Creating, changing or deleting a command that has this name is about the command. */
    private static final Pattern MEXE_NO_COMANDO = Pattern.compile(FRENTE + "(?:cri|salv|grav|edit|mud|alter|refa|renome|apag|exclu|remov|delet|adicion|acrescent)\\w* .*\\b(?:comando|rotina)\\b.*");
    /** The words that may come glued before the request for the mode and go away with it. */
    private static final String ANTES = "(?:(?:e )?(?:responda|responde|responder|me (?:diga|responda|fale)|pense|resolva)(?: (?:isso|me))?[, ]+)?";
    private static Pattern p(String r) { return Pattern.compile("(?<![a-z0-9])(?:" + r + ")(?![a-z0-9])"); }
    /** These ask for the mode wherever they are. */
    private static final Pattern[] FORTES = {
        p(ANTES + "(?:" + SO + " )?(?:(?:de )?dentro d[aeo]|com base n[ao]|a partir d[ae]|com|pela|na|no|em|usando(?: " + SO + ")?|consultando(?: " + SO + ")?(?: n?[ao])?)(?: a)? (?:sua|tua)(?: propria)? " + BASE),
        p(ANTES + "us(?:e|a|ar|ando) " + SO + " (?:a )?(?:(?:sua|tua) )?" + BASE),
        p(ANTES + "(?:(?:de )?dentro d[ae]|" + SO + " (?:com |na |pela |usando )?)(?:a )?(?:base de (?:dados|conhecimentos?)|propria base)"),
        p(ANTES + SO + "(?: (?:com|usando|pelo|do|o|no|aquilo))* que (?:voce|vc|tu)(?: mesm[ao])?(?: ja)? (?:sabe|aprendeu|conhece|tem (?:ai|na memoria|guardado))(?: sozinh[ao])?"),
        p(ANTES + "(?:com|usando) (?:o )?que (?:voce|vc)(?: ja)? sabe(?: sozinh[ao])?"),
        p(ANTES + "(?:(?:" + SO + "|usando|com) )+(?:o )?(?:seu|teu)(?: proprio)? conhecimento|com (?:o )?(?:seu|teu) proprio conhecimento"),
        p(ANTES + "sem (?:(?:usar|consultar|chamar|acionar|perguntar (?:a|para|pra|as?)|pedir ajuda (?:a|de|para|pra|das?)|a ajuda d[eo]a?s?|ajuda d[eo]a?s?) )?(?:(?:a|as|o|os|nenhuma|nenhum) )?outr[ao]s? " + OUTRA),
        p(ANTES + "sem (?:usar|consultar|chamar|acionar|pesquisar n[ao]) (?:(?:a|o|as|os|nenhuma|nenhum|uma) )?(?:ia|ias|i\\.a\\.|inteligencias? artificia(?:l|is)|internet|web|claude|gemini|chatgpt|groq)"),
        p(ANTES + "sem (?:consultar(?: (?:nada|ninguem))?(?: (?:de )?(?:fora|externo)| nenhuma fonte(?: externa)?)|(?:ajuda|fonte)s? (?:externas?|de fora)|nada (?:de fora|externo))|sem consultar(?: (?:nada|ninguem))?(?=\\s*(?:$|[,.!?;:]))"),
        p(ANTES + "(?:(?:n[ao]|pelo|em) )?" + MODO),
        p("(?:(?:vamos|quero|deixa eu|posso|vou) )?(?:teste|testar|testa|testando) (?:um pouco )?(?:o )?(?:(?:seu|teu)(?: proprio)? conhecimentos?|o que (?:voce|vc) (?:ja )?sabe)"),
    };
    private static final Pattern SEM_IA = p(ANTES + "sem (?:(?:a|nenhuma) )?(?:ia|ias|i\\.a\\.|inteligencia artificial)(?: (?:externa|de fora)s?)?");
    private static final Pattern SEM_NET = p(ANTES + "sem (?:(?:a|nenhuma) )?internet");
    /** "O que você faz sem internet", "estou sem internet": about the network, not an order. */
    private static final Pattern FALA_DA_REDE = Pattern.compile(".*\\b(?:funciona\\w*|faz|fazer|faco|consegue|consigo|posso|pode|da (?:pra|para)|usar|uso|usa|roda|trabalha|jog\\w+|musicas?|mapas?|apps?|aplicativos?|videos?|filmes?|estou|to|esta|ta|estamos|ficou|fiquei|fico|ficar)\\b.*\\bsem (?:a )?internet\\b.*");
    /** "Quais operações você consegue realizar sem IA externa?": asking what she can do is already answered as before. */
    private static final Pattern LISTA_DO_QUE_SABE = Pattern.compile("^(?:(?:fom|fon|ofom|oni|onira|nexus)[,.!: ]+)?(?!.*\\b(?:isso|disso)\\b)(?:(?:quais|que) (?:\\w+ ){0,2}?(?:voce )?(?:consegue|pode|sabe|faz|funcionam?)|o que (?:e que )?(?:voce )?(?:(?:consegue|pode|sabe) (?:fazer|realizar|executar)|faz|funciona))\\b[^,:]*\\bsem [^,:]*$");
    /** What is being written down or taught keeps its words. */
    private static final Pattern GUARDANDO = Pattern.compile("^(?:(?:ok |ei |oi |ola )?(?:fom|fon|ofom|oni|onira|nexus)[,.!: ]+)?(?:anot\\w+|lembr\\w+|guard\\w+|memoriz\\w+|quando eu (?:disser|falar)|sempre que eu)\\b.*");
    private static final Pattern DESLIGA = p("(?:(?:pode )?(?:deslig\\w+|desativ\\w+|sai[ar]?(?: d[oe])?|encerr\\w+|par[ae]r?(?: com)?|cancel\\w+|tir[ae]r?|fim d[oe]) (?:o |do )?" + MODO + ")");
    private static final Pattern VOLTA = p("(?:volt[ae]r? (?:ao|pro|para o) (?:modo )?normal|modo normal|pode (?:voltar a )?(?:usar|consultar|chamar) (?:a |as )?(?:outras )?(?:internet|ias?|inteligencias?(?: artificia\\w+)?)(?: de novo| novamente)?)");
    private static final Pattern LIGA = p("(?:lig\\w+|ativ\\w+|execut\\w+|rod(?:a|e|ar)|acion\\w+|abr(?:a|e|ir)|entr\\w+ n[oe]|inici\\w+|comec\\w+|use|usa|fiqu\\w+ n[oe]|fica n[oe]|coloqu?\\w* n[oe]) (?:o )?" + MODO);
    private static final Pattern SEMPRE = p("(?:a partir de agora|de agora em diante|daqui (?:pra|para) (?:a )?frente|ate eu (?:mandar|falar|dizer) (?:o contrario|parar))");
    /** Asking about the mode itself is not asking for it: the manual answers. */
    private static final Pattern SOBRE_O_MODO = Pattern.compile("^(?:(?:fom|fon|ofom|oni|onira|nexus)[,.!: ]+)?(?:me )?(?:como|o que (?:e|faz)|para que serve|pra que serve|explique|explica|quando)\\b.*\\b" + MODO + "\\b.*");

    private static final Pattern CHAMADO = Pattern.compile("^(?:(?:ok|ei|oi|ola|hey)[, ]+)?(?:fom|fon|ofom|oni|onira|nexus)\\b[,.!:; ]*");
    private static final Pattern SOBRA_INICIO = Pattern.compile("^(?:[,.!?:;\\- ]+|(?:e|mas|entao|ai|agora|para(?! que)|pra(?! que)|por favor|ok|certo)(?=[,.:; ]|$))");
    private static final Pattern SOBRA_FIM = Pattern.compile("(?:[,.!:;\\- ]+|[, ]+(?:e|mas|ou|entao|ai|por favor|agora|ta|ta bom))$");
    private static final Pattern DIGA = Pattern.compile("^(?:me )?(?:responda|responde|diga|diz|fale|fala)(?: me)?[,:]? +(?=(?:o que|qual|quais|quanto|como|quem|quando|onde|por que|porque)\\b)");
    private static final Pattern ACHA = Pattern.compile("(?:^|(?<=[,.:;?] )|(?<=\\bou ))(?:e )?(?:(?:o que|oque|oq)(?: (?:que )?(?:voce|vc|tu))? (?:acha|achas|pensa)|qual (?:e )?(?:a )?(?:sua|tua) opiniao)(?: (?:disso|disto|nisso|sobre isso|sobre|de|do|da|em)(?![a-z0-9]))?(?: isso(?![a-z0-9]))?");
    private static final Pattern FAZ_ISSO = Pattern.compile("(?:^|(?<=[,.:;?] )|(?<=\\bou ))(?:e )?(?:(?:ou|e) )?(?:se )?(?:(?:voce|vc) )?(?:consegue|pode|sabe|e capaz de|da (?:pra|para))(?: (?:fazer|faze-?lo|me ajudar (?:com|n)))?(?: )?(?:isso|isto|disso)(?![a-z0-9])");

    /** Reads one sentence. Nothing is changed here. */
    public static Pedido ler(String said) {
        Pedido r = new Pedido(); String s = Text.tidy(said); if (s.isEmpty()) return r; String f = Text.fold(s);
        if (SOBRE_O_MODO.matcher(f).matches() || LISTA_DO_QUE_SABE.matcher(f).matches() || GUARDANDO.matcher(f).matches() || MEXE_NO_COMANDO.matcher(f).matches()) { r.resto = s; return r; }
        r.academia = f.matches(".*\\bacademia\\b.*");
        if (ACADEMIA_FIM.matcher(f).matches()) { r.desligar = true; return r; }
        if (ACADEMIA.matcher(f).matches()) { r.pede = r.ligar = true; return r; }
        Matcher dois = ACADEMIA_PERGUNTA.matcher(f); if (dois.find()) { r.pede = true; r.resto = limpa(s.substring(dois.end()).trim()); moldura(r); return r; }
        List<int[]> fora = new ArrayList<>();
        if (acha(DESLIGA, f, fora) | acha(VOLTA, f, fora)) { r.desligar = true; r.resto = sobra(s, fora); return r; }
        boolean liga = acha(LIGA, f, fora);
        boolean pede = liga; for (Pattern x : FORTES) pede |= acha(x, f, fora);
        pede |= acha(SEM_IA, f, fora);
        if (!FALA_DA_REDE.matcher(f).matches()) pede |= acha(SEM_NET, f, fora);
        // "Adicione na sua base": putting something in is not asking to answer from it.
        if (pede && !liga && f.matches(".*\\b(?:adicion|inclu|acrescent|salv|coloc|coloqu|aprend|registr)\\w* .{0,40}\\b(?:n|em )[ao]? ?(?:sua|tua) base\\b.*")) pede = false;
        if (!pede) { r.resto = s; return r; }
        r.pede = true; boolean sempre = acha(SEMPRE, f, fora); r.resto = sobra(s, fora);
        r.ligar = liga || sempre || r.resto.isEmpty() && f.matches(".*\\b" + MODO + "\\b.*");
        moldura(r); return r;
    }
    private static boolean acha(Pattern x, String f, List<int[]> onde) { Matcher m = x.matcher(f); boolean yes = false; while (m.find()) { onde.add(new int[]{m.start(), m.end()}); yes = true; } return yes; }
    /** The sentence without the pieces that spoke of the mode, nor the call and the connectors left hanging. */
    private static String sobra(String s, List<int[]> fora) {
        boolean[] sai = new boolean[s.length()]; for (int[] x : fora) for (int i = x[0]; i < x[1] && i < sai.length; i++) sai[i] = true;
        StringBuilder b = new StringBuilder(); for (int i = 0; i < s.length(); i++) if (!sai[i]) b.append(s.charAt(i)); else if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
        return limpa(b.toString().replaceAll("\\s+([,.!?:;])", "$1").replaceAll("([,:;])(?:\\s*[,:;])+", "$1").replaceAll("\\s+", " ").trim());
    }
    private static String limpa(String s) {
        for (int i = 0; i < 6; i++) {
            String antes = s; String f = Text.fold(s); Matcher m = CHAMADO.matcher(f); if (m.find()) s = s.substring(m.end()).trim();
            f = Text.fold(s); m = SOBRA_INICIO.matcher(f); if (m.find()) s = s.substring(m.end()).trim();
            f = Text.fold(s); m = DIGA.matcher(f); if (m.find()) s = s.substring(m.end()).trim();
            f = Text.fold(s); m = SOBRA_FIM.matcher(f); if (m.find()) s = s.substring(0, m.start()).trim();
            if (s.equals(antes)) break;
        }
        return s;
    }
    /** "O que você acha disso, ou consegue fazer isso" is the frame; what is left is the subject. */
    private static void moldura(Pedido r) {
        String s = r.resto, f = Text.fold(s); List<int[]> fora = new ArrayList<>();
        r.opiniao = acha(ACHA, f, fora); r.capacidade = acha(FAZ_ISSO, f, fora);
        if (r.opiniao || r.capacidade) r.resto = limpa(sobra(s, fora).replaceFirst("(?iu)^(?:ou|sobre|de|disso)\\b[,: ]*", ""));
    }
}
