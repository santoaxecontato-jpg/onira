package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns what the person said into {@link Act}s with rules only: no network, no model.
 *  One rule above the others: a request that is not fully understood is never executed by halves. */
public final class Interpreter {
    /** Learned patterns: gives the equivalent native sentence, or null. Set by the evolution module. */
    public Function<String,String[]> learned = s -> null;
    /** Extra word corrections taught by the person or by the voice module, folded wrong → right. */
    public Function<String,String> heard = w -> null;
    /** Panel, routine and other whole sentences answered before anything else (folded key → is it a routine name?). */
    public Function<String,String> routine = k -> null;

    /** Fields of knowledge that also read requests. */
    public final List<Specialty> fields = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Asked only when no rule understood, before a model is called: what she knows about herself. */ public Specialty last;
    private boolean dentro;
    private Act field(String s, boolean whole) { for (Specialty f : fields) { Act a = f.read(s, whole); if (a != null) return a; } return null; }

    private final Env env; private String espera, esperou; private long esperaAt; private Act lastAdjust; private long lastAt = -1; private List<Act> lastPlan;
    public Interpreter(Env e) { env = e; }
    /** Called after a plan ran, so "mais um pouco" and "de novo" know what they refer to. */
    public void remember(List<Act> done) { lastPlan = new ArrayList<>(done); lastAt = env.clock(); for (Act a : done) if (a.tool.equals("brilho") || a.tool.equals("volume")) lastAdjust = a; }
    private boolean fresh() { return lastAt >= 0 && env.clock() - lastAt < 300_000; }

    // ---- vocabulary (folded) ----
    private static final String UP = "(?:aument(?:a|e|ar)|sub(?:a|ir)|sob(?:e|a)|levant(?:a|e|ar)|elev(?:a|e|ar)|clarei(?:a|e)|clarear|intensifi(?:ca|que))",
        DOWN = "(?:diminu(?:a|i|ir)|(?:a?baix|abaix)(?:a|e|ar|o)|reduz(?:a|ir)?|desc(?:a|e|er)|escure(?:ca|ce|cer))",
        SET = "(?:coloc(?:a|ar)|coloque|bot(?:a|e|ar)|poe|ponha|por|deix(?:a|e|ar)|ajust(?:a|e|ar)|defin(?:a|e|ir)|regul(?:a|e|ar)|mud(?:a|e|ar)|configur(?:a|e|ar)|fix(?:a|e|ar)|pass(?:a|e|ar))",
        OPEN = "(?:abr(?:a|e|ir)|inici(?:a|e|ar)|mostr(?:a|e|ar)|exib(?:a|e|ir)|apresent(?:a|e|ar)|ver|va para|ir para|volte para|voltar para|entr(?:a|e|ar) n[ao]s?|entr(?:a|e|ar) em)",
        CHECK = "(?:consult(?:a|e|ar)|list(?:a|e|ar)|le(?:ia|r)?|verifi(?:ca|que|car)|vej(?:a)|diga|diz|fal(?:a|e|ar)|cont(?:a|e|ar)|inform(?:a|e|ar)|chec(?:a|ar)|cheque)",
        MAKE = "(?:cri(?:a|e|ar)|marc(?:a|ar)|marque|agend(?:a|e|ar)|adicion(?:a|e|ar)|inclu(?:a|i|ir)|nov[ao]|registr(?:a|e|ar))";
    private static final String OTHER = "(?:paus(?:a|e|ar)|par(?:a|e|ar) (?=a |o |de )|toc(?:a|ar)|toque|pul(?:a|e|ar)|proxim[ao]|continu(?:a|e|ar)|desinstal\\w+|instal(?:a|e|ar)|remov(?:a|e|er)|exclu(?:a|i|ir)|apag(?:a|ue|ar)|delet(?:a|e|ar)|tir(?:a|e|ar)|silenci(?:a|e|ar)|pesquis(?:a|e|ar)|procur(?:a|e|ar)|busc(?:a|ar)|busque|anot(?:a|e|ar)|lembr(?:a|e|ar)|guard(?:a|e|ar)|memoriz(?:a|e|ar)|avis(?:a|e|ar)|acord(?:a|e|ar)|deslig(?:a|ue|ar)|lig(?:a|ue|ar)|ativ(?:a|e|ar)|desativ(?:a|e|ar)|envi(?:a|e|ar)|mand(?:a|e|ar)|escrev(?:a|e|er)|compar(?:a|e|ar)|explic(?:a|ar)|explique|analis(?:a|e|ar)|resum(?:a|e|ir)|identifi(?:ca|que|car)|prepar(?:a|e|ar)|organiz(?:a|e|ar)|fac?a|faz(?:er)?|repit(?:a)|repet(?:e|ir)|desfa(?:ca|z|zer)|fech(?:a|e|ar)|respond(?:a|e|er)|traduz(?:a|ir)?|calcul(?:a|e|ar)|qual|quais|quant[oa]s?|que horas|me \\w+|desper\\w+|cancel(?:a|e|ar)|compartilh(?:a|e|ar)|public(?:a|ar)|publique|compr(?:a|e|ar)|gr(?:ave|avar|ava)|execut(?:a|e|ar)|rod(?:a|e|ar)|nao|se|caso|recomend(?:a|e|ar)|sugir(?:a)|sug(?:ere|erir))";
    private static final Pattern VERB = Text.re("^(?:" + String.join("|", UP, DOWN, SET, OPEN, CHECK, MAKE, OTHER) + ")\\b");
    private static final Pattern NOUN_START = Text.re("^(?:o )?(?:brilho|volume|som|tela|timer|temporizador|alarme|despertador|rotina|modo|bateria) (?:\\S+ )*?(?:\\d|em|no|na|para|pra|a|automatico|maximo|minimo|de|trabalho)\\b|^(?:proxima|pular)\\b");
    private static final Pattern SEP = Pattern.compile("\\s*[,;.!?]+\\s+(?:(?:e|mas)\\s+)?(?:(?:tambem|ai|entao)\\s+)?(?:(?:depois disso|depois|em seguida|logo depois|por fim|por ultimo)[, ]+)?|\\s+(?:e|mas)\\s+(?:(?:tambem|ai|entao)\\s+)?(?:(?:depois disso|depois|em seguida|logo depois|por fim|por ultimo)[, ]+)?|\\s+(?:depois|em seguida|logo depois|por fim)\\s+");
    private static final Pattern POLITE = Text.re("^(?:(?:ok|ei|oi|ola|hey)[, ]+)?(?:(?:fom|fon|ofom|oni|onira|nexus)\\b[,.!: ]*)?(?:(?:bom dia|boa tarde|boa noite)[,.! ]+)?(?:por favor[, ]*|por gentileza[, ]*|agora[, ]+|entao[, ]+|ai[, ]+)?(?:(?:voce |vc )?(?:pode(?:ria)?|consegue|podia)(?: me)? |(?:eu )?(?:quero|queria|preciso|gostaria)(?: de)?(?: que voce)? )?(?:por favor[, ]*)?(?:primeiro[, ]+|primeiramente[, ]+)?");
    private static final Pattern TAIL = Pattern.compile("(?:[, ]+(?:por favor|por gentileza|pra mim|para mim|obrigad[oa]|valeu|rapidinho|ai|aqui|agora|ja|entao|tambem|ta bom|ta|beleza))+$");
    /** Clauses only words can answer: safe to leave to a model after the native part is done. */
    private static final Pattern TALK = Text.re("^(?:me )?(?:cont(?:a|e|ar)|explic\\w+|explique|escrev\\w+|traduz\\w*|resum\\w+|recomend\\w+|sugir\\w+|sug\\w+|diga|diz|fal(?:a|e)|calcul\\w+|qual|quais|quem|quanto|por que|porque|como|o que)\\b.*");
    private static final Pattern RISKY = Pattern.compile("\\b(?:envi\\w+|mand\\w+|compr\\w+|pag(?:ar|ue|a)\\b|pix|transf\\w+|public\\w+|apag\\w+|exclu\\w+|delet\\w+|mensagem|e-?mails?|senha|whatsapp|tela|botao)\\b");
    private static final Set<String> WORDS = new HashSet<>(Arrays.asList(("abra abre abrir abaixe abaixa abaixar diminua diminui diminuir aumente aumenta aumentar reduza reduzir coloque coloca colocar mostre mostra mostrar ajuste ajustar brilho volume tela bateria agenda compromisso compromissos lembrete alarme temporizador configuracoes internet painel aplicativo aplicativos musica automatico maximo minimo pausar pause escureca escurece clareia "
        + "depois tambem quero minha minhas nexus fom ofom oni onira dicas melhorias relatorio noticias manchetes sugestoes recomendados amanha hoje minutos horas aumento diminuicao baixo baixa baixe baixar barco banho milho vinho carinho caminho menino tecla telas mostro agente alarmes volumes panela musicas pausa pauso abriu aberto aberta").split(" ")));
    private static final String[] FIXABLE = "abra abre abaixe abaixa diminua diminui aumente aumenta reduza coloque coloca mostre mostra ajuste brilho volume bateria agenda compromisso compromissos lembrete alarme temporizador configuracoes internet painel aplicativo automatico maximo minimo pause escureca clareia".split(" ");
    private static final String[][] HEARD = {{"iutube","youtube"},{"yutube","youtube"},{"utube","youtube"},{"iutubi","youtube"},{"you tube","youtube"},{"abaxe","abaixe"},{"abaxa","abaixa"},{"brio","brilho"},{"briu","brilho"},{"brilio","brilho"},{"uaifai","wifi"},{"wi-fi","wifi"},{"wi fi","wifi"},{"blutufe","bluetooth"},{"blutuf","bluetooth"},{"istagram","instagram"},{"instagran","instagram"},{"uatsap","whatsapp"},{"watsap","whatsapp"},{"zapzap","whatsapp"}};

    // ---- reading ----
    /** The manual asks these same rules what a tool takes; it is not asked again inside. */ private boolean asking;
    public Reading read(String said) {
        long t0 = System.nanoTime(); seen.remove(); Reading r = pass(said, false);
        // A second look, with corrected words, only when the first one did not understand.
        // Also when the first look opened an app nobody installed and a corrected name is installed: "abre o iutube" is YouTube.
        if (r.toAi || r.acts.isEmpty() && r.teach.isEmpty() && r.question.isEmpty() || missingApp(r)) { Reading b = new Reading(); String c = correct(Text.tidy(said), b); if (!b.fixed.isEmpty()) { Reading s = pass(c, false); if (!s.toAi && !missingApp(s)) { s.fixed.putAll(b.fixed); r = s; } } }
        // Other words for what the native tools already do: only when nothing else understood, and only if the rewritten sentence is read whole.
        if (r.toAi) { String w = rewrite(Text.tidy(said)); if (w != null) { Reading s = pass(w, false); if (s.operational() && !has(s, Act.AI)) r = s; } }
        if (r.toAi) { String[] k = learned.apply(core(said)); if (k != null) { Reading s = pass(k[1], true); if (!s.toAi && !s.acts.isEmpty()) { s.skill = k[0]; r = s; } } }
        // A procedure that once solved this same request with native tools and was confirmed (or will be, on first use).
        if (r.toAi) { Reading p = procedure.apply(core(said)); if (p != null && p.operational()) r = p; }
        if (r.toAi && last != null && !asking) { asking = true; try { Act a = last.read(strip(Text.tidy(said)), true); if (a == null) a = last.read(Text.tidy(said), true); if (a != null) { a.said = Text.tidy(said); r = new Reading(); r.acts.add(a); } } finally { asking = false; } }
        if (r.toAi && ToolBook.get("aparelho") != null) { Act a = AcoesTablet.semFerramenta(said); if (a != null) { a.said = Text.tidy(said); r = new Reading(); r.acts.add(a); } }
        r.original = said; r.micros = (System.nanoTime() - t0) / 1000; return r;
    }
    /** Everyday words for requests the native tools already answer, said the way those tools read them. The left side is the folded sentence without courtesy.
     *  Only used when nothing else understood; a new line needs a case in qa/core/nativa/frases.tsv. */
    private static final String[][] SAME = {
        {"^(?:o )?((?:volume|som) d[aoe]s? (?:notificac\\w+|avisos|alarmes?|despertador|chamadas?|ligac\\w+|toques?|campainha|sistema)\\b.*)$", "coloque o $1"},
        {"^silenci\\w* (?:as |os |o |a )?(notificac\\w+|alarmes?|toques?|chamadas?)$", "zere o volume das $1"},
        {"^quanto (?:que )?(?:eu )?(?:entrou|caiu|ganhei|recebemos|recebeu|faturou)\\b(.*)$", "quanto recebi$1"},
        {"^(?:quais|que) (?:sao )?(?:as )?(?:minhas )?contas (?:que )?(?:vencem|vao vencer|vencendo|estao (?:para|pra) vencer|a vencer|tenho (?:que|pra|para) pagar)\\b(.*)$", "o que tenho a pagar$1"},
        {"^(?:quais (?:sao )?(?:as )?)?prioridades d(?:as|e) (?:minhas )?empresas(?: hoje)?$", "como estao minhas empresas hoje"},
        {"^quanto (?:a |o )?(.{2,40}?) (?:vendeu|faturou)\\b(.*)$", "qual o faturamento da $1$2"},
        {"^(?:o )?(?:tablet|aparelho) (?:esta|ta|anda|ficou) (?:muito |meio )?(?:lento|travando|devagar|pesado|lerdo)$", "por que o tablet esta lento"},
        {"^(?:me )?(?:lev(?:a|e)|leve-me) (?:ate|para|pra) (?:as |os |a |o )?(.{3,60})$", "abra $1"},
        {"^como (?:eu )?(?:fa(?:co|z) (?:para|pra) )?(desativ|deslig|ativ|lig)\\w* (?:a |o )?rotacao(?: automatica)?(?: da tela)?$", "como $1o girar a tela automaticamente"},
    };
    static String rewrite(String said) { String k = Text.key(strip(said)); for (String[] x : SAME) { Matcher m = Text.re(x[0]).matcher(k); if (m.find()) return m.replaceFirst(x[1]).trim(); } return null; }
    private boolean missingApp(Reading r) { for (Act a : r.acts) if (a.tool.equals("abrir_app") && env.app(a.arg("nome")) == null) return true; return false; }
    private static boolean has(Reading r, String tool) { for (Act a : r.acts) if (a.tool.equals(tool)) return true; return false; }
    /** Learned procedures: the native steps of a request a model once solved with native tools. Set by the core. */
    public Function<String,Reading> procedure = s -> null;
    /** The request without greeting and courtesy, as learned patterns compare it. */
    static String core(String s) { return strip(Text.numbers(Text.tidy(s))); }

    private Reading pass(String said, boolean inside) {
        Reading r = new Reading(); r.original = said; String s = Text.numbers(Text.tidy(said)); if (s.isEmpty() || s.length() > 900) { r.toAi = true; return r; }
        String bare = strip(s), key = Text.key(bare);
        // Words taught to the voice module keep the person's spelling, so the original sentence goes to the rules that own them.
        if (Text.is(key, "(?:quando|se) eu (?:disser|falar|digo|falo) .* (?:escrev|entend|quero dizer).*|(?:aprend|guard|grav)\\w+ (?:a |o )?(?:palavra|nome) .*")) { Act a = env.known(said); if (a != null && a.tool.equals("corrigir_palavra")) { a.said = said; r.acts.add(a); return r; } }
        // Teaching a routine: "sempre que eu disser modo trabalho, faça…"
        Matcher m = Text.re("^(?:sempre que|toda vez que|quando) eu (?:disser|falar|pedir|digo|falo) \"?(.{3,40}?)\"?(?:\\s*[,:]\\s*|\\s+(?=(?:" + String.join("|", UP, DOWN, SET, OPEN, CHECK) + ")\\b))(?:voce (?:deve |vai )?|faca o seguinte:? ?|quero que voce )?(.{5,})$|^(?:cri(?:a|e|ar)|salv(?:a|e|ar)|grav(?:a|e|ar)|edit(?:a|e|ar)|mud(?:a|e|ar)|alter(?:a|e|ar)|refaca|refazer) (?:uma |um |a |o )?(?:rotina|comando) (?:chamad[ao] |de nome |com o nome )?\"?(.{3,40}?)\"?\\s*(?::|,? que |, )\\s*(.{5,})$").matcher(Text.fold(bare));
        if (m.find()) { int g = m.start(1) >= 0 ? 1 : 3; String body = bare.substring(m.start(g + 1), m.end(g + 1)); if (!Text.fold(body).matches("(?:escrev|entend|e |quero dizer).*")) { r.teach = bare.substring(m.start(g), m.end(g)).trim(); r.teachBody = body; return r; } }
        m = Text.re("^(?:adicion|acrescent)\\w* (?:ao|no) (?:comando|rotina) (.{3,40}?)\\s*[:,]\\s*(.{5,})$").matcher(Text.fold(bare));
        if (m.find()) { r.teach = "+" + bare.substring(m.start(1), m.end(1)).trim(); r.teachBody = bare.substring(m.start(2), m.end(2)); return r; }
        String name = routine.apply(key); if (name != null) { r.routine = name; return r; }
        // Before courtesy is cut off: in "boa noite, OFOM" the greeting is all there is. A routine with that name still wins.
        { Act a = Conversa.talk(s); if (a != null) { name = routine.apply(Conversa.bare(s)); if (name != null) { r.routine = name; return r; } a.said = s; r.acts.add(a); return r; } }
        // An action on the tablet is hers (core/AcoesTablet), before any other reading.
        { Act a = tablet(s); if (a != null) { a.said = bare; r.acts.add(a); return r; } }
        // "Abra o note in e anote…": an installed application, said in any way (core/Aprende).
        if (!dentro) for (Specialty x : fields) { Reading p; dentro = true; try { p = x.antes(s, this::read); } finally { dentro = false; } if (p != null) { espera = null; return p; } }
        // Applications are hers (core/Aplicativos), before any other reading. The name may come in the next sentence.
        { Aplicativos.Lido p = Text.is(key, ".*\\b(?:claude|conselho)\\b.*") && !Text.is(key, ".*\\b(?:abr|fech|instal|desinstal)\\w* (?:o |a )?(?:app |aplicativo )?(?:do |da )?claude") ? null : Aplicativos.ler(s, env::app, env::panel);
          if (p != null && !p.falta.isEmpty()) { espera = p.falta; esperaAt = env.clock(); esperou = null; r.question = p.pergunta(); return r; }
          if (p != null) { espera = null; for (Act a : p.acts) { a.said = p.acts.size() == 1 ? bare : a.arg("nome"); r.acts.add(a); } return r; }
          if (espera != null) { boolean mine = env.clock() - esperaAt < 90_000 && (esperou == null || esperou.equals(s)); String n = Aplicativos.nome(Text.fold(bare));
            if (mine && !n.isEmpty() && n.split(" ").length <= 4 && !Text.is(n, "(?:nenhum|nada|deix|esquec|cancel|nao|para|pare)\\w*\\b.*") && (env.app(n) != null || Aplicativos.famoso(n) || one(bare) == null)) { esperou = s; String w = env.app(n); Act a = new Act(espera, "nome", w == null ? n : w); a.said = bare; r.acts.add(a); return r; }
            espera = null; } }
        // Context: repeat, undo, a bit more.
        if (Text.is(key, "(?:(?:faca|faz|fazer|executa|execute|repete|repita|repetir) )?(?:(?:isso|tudo) )?(?:de novo|novamente|outra vez)|repita|repete|repetir") && fresh() && lastPlan != null) { for (Act a : lastPlan) r.acts.add(a.copy()); return r; }
        if (Text.is(key, "(?:mais|menos|aumenta|aumente|diminui|diminua|abaixa|baixa|sobe)(?: mais)?(?: um)?(?: pouco| pouquinho)?(?: mais)?|(?:so )?(?:um )?(?:pouco|pouquinho) (?:mais|menos)") && lastAdjust != null && fresh()) {
            boolean down = Text.is(key, ".*\\b(?:menos|diminui|diminua|abaixa|baixa)\\b.*"), up = Text.is(key, ".*\\b(?:aumenta|aumente|sobe)\\b.*"); String was = lastAdjust.arg("nivel"); if (!down && !up) down = was.startsWith("-");
            Act a = new Act(lastAdjust.tool, "nivel", down ? "-" : "+"); a.said = bare; r.acts.add(a); return r; }
        // "Liga o brilho automático": the brightness tool sets it by itself; the Android guide would ask for screen control first.
        { Act a = key.split(" ").length <= 14 ? adjust(Text.fold(bare)) : null; if (a != null && a.tool.equals("brilho") && a.arg("nivel").matches("auto|manual")) { a.said = bare; r.acts.add(a); return r; } }
        { Act a = field(bare, true); if (a != null) { a.said = bare; if (a.tool.startsWith("?")) r.question = a.arg("pergunta"); else { r.acts.add(a); r.skill = a.skill; } return r; } }
        { Act a = Conta.read(bare); if (a == null) a = Conversa.measure(bare); if (a != null) { a.said = bare; r.acts.add(a); return r; } } // after the fields of knowledge, so "calcule o ROAS" stays with them
        if (Abilities.asks(key)) { Act a = new Act("capacidades", "pergunta", Text.tidy(said)); a.said = bare; r.acts.add(a); return r; }
        // "As sugestões e as notícias" is one reading, not two.
        if (Text.is(key, ".*\\b(?:noticias|manchetes|sugestoes)\\b.*")) { Act a = env.known(bare); if (a != null && a.tool.equals("vitrine")) { a.said = bare; r.acts.add(a); return r; } }
        // Projects for Claude go whole, as they always did.
        if (Text.is(key, ".*\\b(?:claude|claudio|claud|conselho)\\b.*")) { Act a = env.known(said); if (a != null) { a.said = said; r.acts.add(a); } else r.toAi = true; return r; }
        if (later(bare, r)) return r;
        if (!clauses(bare, r, null, 0)) { r.acts.clear(); r.toAi = true; }
        if (r.acts.isEmpty() && r.question.isEmpty()) r.toAi = true;
        return r;
    }
    static String strip(String s) {
        for (int i = 0; i < 3; i++) { Matcher m = POLITE.matcher(Text.fold(s)); if (m.find() && m.end() > 0 && m.end() < s.length()) s = s.substring(m.end()).trim(); else break; }
        s = s.replaceAll("[\\s,.!?;:]+$", ""); Matcher t = TAIL.matcher(Text.fold(s)); if (t.find() && t.start() > 0) s = s.substring(0, t.start()); return s;
    }

    private static final String REPEAT = Repeat.WEEKEND + "|" + Repeat.MONTH + "|" + Repeat.WEEK + "|" + Repeat.WORKDAYS + "|" + Repeat.DAILY,
        /** Repetitions that exist in speech but not here: the person is asked, never answered with "every day". */
        ODD = "a cada .{1,25}?|(?:de )?(?:\\d{1,2}|dois|duas|tres|quatro|quinze) em (?:\\d{1,2}|dois|duas|tres|quatro|quinze) (?:dias|semanas|meses|horas)|dia sim,? dia nao|toda semana|todo mes|todo ano|semanalmente|mensalmente|quinzenalmente|anualmente|(?:uma|duas|tres|\\d) vez(?:es)? (?:por|ao|na) (?:dia|semana|mes|ano)|tod[oa] (?:primeir|segund|terceir|ultim)[oa] (?!.*\\bdia\\b).{3,30}?",
        CLOCK = "(?:as|a) (\\d{1,2})(?:(?::|h)(\\d{2})|h| horas)?(?: da (manha|tarde|noite))?";
    /** "Todo dia às 7h …", "toda segunda e quinta às 9h …", "às 22h …", "daqui a 10 minutos …": the rest becomes a scheduled request, kept in the person's words. */
    private boolean later(String s, Reading r) {
        String f = Text.fold(s); if (!Text.re("\\d").matcher(f).find()) return false; Matcher m = Text.re("^(?:(" + REPEAT + ")|(hoje|amanha))?[, ]*" + CLOCK + "[, ]+(.{4,})$").matcher(f);
        Matcher k = Text.re("^(?:daqui a|em) (\\d{1,3}) ?(minutos?|min|horas?|h)[, ]+(.{4,})$").matcher(f), end = Text.re("^(.{4,}?)[, ]+(" + REPEAT + ")[, ]+" + CLOCK + "$").matcher(f), odd = Text.re("^(?:(?:" + ODD + ")[, ]+" + CLOCK + "[, ]+(.{4,})|(.{4,}?)[, ]+(?:" + ODD + ")[, ]+" + CLOCK + ")$").matcher(f);
        String body, time, rep, date = "";
        if (m.find()) { time = clock(m.group(3), m.group(4), m.group(5), m.group(1)); if (time.isEmpty()) return false; body = s.substring(m.start(6)); rep = m.group(1) == null ? "once" : Repeat.parse(m.group(1));
            if (rep.equals("once")) { java.time.LocalDate d = env.now().toLocalDate(); if ("amanha".equals(m.group(2)) || m.group(2) == null && java.time.LocalTime.parse(time).isBefore(env.now().toLocalTime())) d = d.plusDays(1); date = d.toString(); } }
        else if (k.find()) { java.time.LocalDateTime t = env.now().plusMinutes(Long.parseLong(k.group(1)) * (k.group(2).startsWith("h") ? 60 : 1)); time = String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute()); date = t.toLocalDate().toString(); rep = "once"; body = s.substring(k.start(3)); }
        else if (end.find()) { time = clock(end.group(3), end.group(4), end.group(5), end.group(2)); if (time.isEmpty()) return false; rep = Repeat.parse(end.group(2)); body = s.substring(0, end.end(1)); }
        else if (odd.find()) { rep = ""; time = ""; body = odd.group(4) != null ? s.substring(odd.start(4)) : s.substring(0, odd.end(5)); }
        else return false;
        String bf = Text.fold(strip(body)); if (!VERB.matcher(bf).find()) return false;
        // The calendar gets one appointment at a time; "every Monday" used to become a single one without a word about it.
        if (!rep.equals("once") && (Text.is(bf, "(?:marc|marqu)\\w* .*|(?:me )?(?:lembr|avis)\\w* .*|(?:cri|adicion|agend|coloc|coloqu)\\w* (?:um |uma |o |a )?(?:novo |nova )?(?:compromisso|evento|reuniao|consulta|lembrete)\\b.*"))) { r.question = "Na agenda eu crio um compromisso de cada vez, sem repetição, então não criei nada. Diga só a primeira data, ou ligue a repetição no Google Agenda."; return true; }
        if (rep.isEmpty()) { r.question = "Não sei repetir desse jeito, então não agendei nada. Posso repetir todo dia, nos dias úteis, em dias da semana, como toda segunda e quinta, ou em um dia do mês, como todo dia 5. Como prefere?"; return true; }
        Act a = new Act("agendar", "texto", body, "hora", time, "repetir", Repeat.words(rep)); if (!date.isEmpty()) a.args.put("data", date); a.said = s; r.acts.add(a); return true;
    }
    /** "toda noite às 8h" is 20:00: the part of the day may come with the hour or with the repetition. */
    private static String clock(String hour, String min, String part, String rep) {
        int h = Integer.parseInt(hour); if (part == null && rep != null) part = rep.endsWith("noite") && h > 4 ? "noite" : rep.endsWith("tarde") ? "tarde" : null; if (part != null && !part.equals("manha") && h < 12) h += 12; int mi = min == null ? 0 : Integer.parseInt(min); return h > 23 || mi > 59 ? "" : String.format(Locale.ROOT, "%02d:%02d", h, mi);
    }

    private static final Pattern IF = Text.re("^(?:se|caso) (?:(?:a |minha )?bateria (?:estiver |esteja |tiver )?(?:(abaixo de|menor (?:do )?que|menos de|com menos de|acima de|maior (?:do )?que|mais de|com mais de|para menos de) )(\\d{1,3}) ?%?|(?:o tablet )?(nao )?(?:estiver|esteja|tiver|houver) (?:(sem|com) )?(?:internet|conexao|conectado|online|wifi|rede)(?: a internet| na internet)?|(?:o tablet )?(nao )?(?:estiver|esteja) (?:carregando|na tomada))(?:\\s*,\\s*(?:entao )?|\\s+(?:entao )?|$)");

    /** Reads every clause from here on. False when something was not understood. */
    private boolean clauses(String s, Reading r, Act.Cond cond, int depth) {
        if (depth > 6 || s.isEmpty()) return !s.isEmpty();
        String f = Text.fold(s); Matcher c = IF.matcher(f);
        if (c.find()) {
            Act.Cond k = cond(c); String rest = s.substring(c.end()); String[] parts = rest.split("(?iu)[\\s,.;]+(?:sen[aã]o|se n[aã]o|caso contr[aá]rio)[\\s,]+", 2);
            if (parts[0].trim().isEmpty()) return false; boolean ok = clauses(parts[0].trim(), r, k, depth + 1); return ok && (parts.length < 2 || clauses(parts[1].trim(), r, k.negate(), depth + 1)); }
        // Condition at the end: "diminua o brilho se a bateria estiver abaixo de 20%".
        int at = f.lastIndexOf(" se "); if (at < 0) at = f.lastIndexOf(" caso ");
        if (at > 0) { Matcher e = IF.matcher(f.substring(at + 1)); if (e.find() && e.end() == f.length() - at - 1) return clauses(s.substring(0, at).replaceAll("[,\\s]+$", ""), r, cond(e), depth + 1); }
        if (Text.is(f, "(?:se|caso|quando|enquanto|a menos que|assim que)\\b.*") || Text.is(f, ".*\\b(?:se|caso|assim que|a menos que|enquanto) .*") && !Text.is(f, "(?:anot|lembr|guard|memoriz|registr|cri|adicion).*")) return false; // a condition nobody can check here

        List<String> atoms = new ArrayList<>(), seps = new ArrayList<>(); Matcher m = SEP.matcher(f); int from = 0;
        while (m.find()) { if (m.start() == from || f.startsWith("quanto e ", m.start() - 6)) continue; /* "quanto é" is not "quanto e" */ atoms.add(s.substring(from, m.start())); seps.add(s.substring(m.start(), m.end())); from = m.end(); }
        atoms.add(s.substring(from)); atoms.removeIf(String::isEmpty); if (atoms.isEmpty() || atoms.size() > 14) return false;

        List<Act> found = new ArrayList<>(); String cur = atoms.get(0), verb = verb(cur); boolean after = false, nextAfter = false; Act act = one(cur); List<String> lost = new ArrayList<>();
        for (int i = 1; i <= atoms.size(); i++) {
            String next = i < atoms.size() ? strip(atoms.get(i)) : null;
            if (next != null) {
                String sep = seps.get(i - 1); boolean order = Text.fold(sep).matches(".*(?:depois|seguida|por fim|ultimo).*"); Boolean cut = null; String use = next, nf = Text.fold(next); Act n = one(next);
                boolean content = act != null && ToolBook.oneOf(act.tool, "lembrar", "compromisso", "tarefa_criar", "?compromisso");
                Matcher rem = Text.re("^(?:me )?(?:lembr|avis)\\w+(?: disso)?(?: (?:as|a) \\d{1,2}(?:[:h]\\d{2}|h| horas)?$| meia hora(?: antes)?| (?:\\d{1,3}) ?(?:min\\w*|h\\w*|dias?)(?: antes| de antecedencia)?| antes| na hora)$|^(?:(?:configur|coloc|coloqu|cri|adicion|ponh|poe)\\w* )?(?:um |o )?(?:lembrete|aviso)(?: .{0,30})?$").matcher(nf);
                if (act != null && act.tool.endsWith("compromisso") && rem.find()) cut = false; // the reminder belongs to the appointment
                else if (content && n != null && !Text.is(nf, "\\w+(?:ar|er|ir)\\b.*") && VERB.matcher(nf).find()) cut = true;
                else if (content && !order) cut = false;
                else if (VERB.matcher(nf).find() || NOUN_START.matcher(nf).find() || n != null && !n.tool.equals("abrir_app")) cut = true;
                else if (!verb.isEmpty()) { Act e = one(verb + " " + next); // same verb, another object: "diminua o brilho e o volume"
                    if (e != null && act != null && (family(e) == family(act) && family(e) > 0) && (!e.tool.equals("abrir_app") || env.app(e.arg("nome")) != null)) { cut = true; use = verb + " " + next; } }
                if (cut == null) cut = false;
                if (!cut) { cur = cur + sep + next; act = one(cur); continue; }
                nextAfter = order; next = use;
            }
            if (act == null) { String cf = Text.fold(cur); if (!Text.is(cf, "(?:obrigad[oa]|valeu|beleza|ok|certo|isso)")) lost.add(cur); }
            else { if (act.tool.startsWith("?")) { r.question = act.arg("pergunta"); return true; } act.said = cur; act.when = cond; act.after = after || act.tool.equals("tela_agir") || act.tool.equals("app_pagina") || act.tool.equals("aparelho") && act.arg("acao").matches("print.*|bloquear"); // "abra o YouTube e tire um print": in the order it was said
                if (!lost.isEmpty() && !act.tool.equals(Act.AI)) lost.add(""); found.add(act); }
            if (next == null) break;
            cur = next; String v = verb(cur); if (!v.isEmpty()) verb = v; act = one(cur); after = nextAfter;
        }
        List<String> words = new ArrayList<>(); for (String l : lost) if (!l.isEmpty()) words.add(l); r.unknown.addAll(words);
        if (!words.isEmpty()) {
            // Only a question for words, asked after the native part, may be split off. Anything operational goes whole to the model.
            boolean tail = !found.isEmpty() && !lost.contains("") && cond == null && depth == 0; for (String w : words) { String x = Text.fold(w); if (!TALK.matcher(x).matches() || RISKY.matcher(x).find()) tail = false; }
            for (Act a : found) { ToolBook.Tool t = ToolBook.get(a.tool); if (t == null || t.risk > 1) tail = false; }
            if (!tail) return false;
            Act ai = new Act(Act.AI, "texto", String.join(" e ", words)); ai.said = ai.arg("texto"); r.acts.addAll(found); r.acts.add(ai); return true;
        }
        r.acts.addAll(found); return !found.isEmpty();
    }
    private static Act.Cond cond(Matcher c) {
        if (c.group(1) != null) return new Act.Cond("bateria", c.group(1).matches(".*(?:abaixo|menor|menos).*") ? "<" : ">", Integer.parseInt(c.group(2)), false);
        if (c.group().matches(".*\\b(?:carregando|tomada)\\b.*")) return new Act.Cond("carregando", "", 0, c.group(5) != null);
        return new Act.Cond("rede", "", 0, c.group(3) != null ^ "sem".equals(c.group(4)));
    }
    private static String verb(String s) { Matcher m = VERB.matcher(Text.fold(s)); return m.find() ? s.substring(0, m.end()).trim() : ""; }
    private static int family(Act a) { return ToolBook.oneOf(a.tool, "brilho", "volume") ? 1 : ToolBook.oneOf(a.tool, "abrir_app", "painel") ? 2 : ToolBook.oneOf(a.tool, "bateria", "rede", "armazenamento", "hora", "dispositivo") ? 3 : 0; }

    /** One clause, one action. Null when this is not something NEXUS does by itself. */
    Act one(String clause) {
        Map<String,Act> m = seen.get(); if (m == null || m.size() > 200) seen.set(m = new java.util.HashMap<>()); Act a = m.get(clause); if (a == null && !m.containsKey(clause)) m.put(clause, a = read1(clause)); return a == null ? null : a.copy();
    }
    /** The same clause is looked at several times while a request is cut into parts; each is worked out once per request. */
    private final ThreadLocal<Map<String,Act>> seen = new ThreadLocal<>();
    /** Only where the tools of the tablet are plugged in. */
    private Act tablet(String s) { Act a = ToolBook.get("aparelho") == null ? null : AcoesTablet.ler(s, env); if (a != null && a.tool.equals("arquivo_nome") && Text.is(Text.fold(a.arg("nome")), "n[oa] (?!tablet|downloads?|documentos|pasta|cartao|galeria).+ (?:chamad[oa]|de nome|com o nome) .+")) a = null; /* a folder inside an application */ return a == null || ToolBook.get(a.tool) == null ? null : a; }
    private Act read1(String clause) {
        String s = strip(clause), f = Text.fold(s); if (f.isEmpty() || f.length() > 400) return null; int words = f.split(" ").length;
        if (Text.is(f, "(?:nao|nunca|jamais|evite|sem) .*")) return null;
        { Act t = tablet(s); if (t != null) return t; }
        { Act b = field(s, false); if (b != null && !b.tool.startsWith("?") && b.skill.isEmpty()) return b; }
        Act a = Assistir.ler(s); if (a != null) return a;
        if ((a = Conta.read(s)) != null) return a;
        if (words <= 14 && (a = adjust(f)) != null) return a;
        if (words <= 12 && (a = facts(f)) != null) return a;
        if ((a = calendar(s, f)) != null) return a;
        if ((a = notes(s, f)) != null) return a;
        if ((a = config(f)) != null) return a;
        Matcher m = Text.re("^(?:consult\\w+|list\\w+|mostr\\w+|ver|veja|quais(?: sao)?|identifi\\w+|organiz\\w+|orden\\w+|quant\\w+|abr\\w+)(?: (?:os|as|meus|minhas|o que|que))* ?(projetos?(?: que)?(?: estao)? ativos|projetos|pendencias|tarefas pendentes|prioridades|tarefas)(?: (?:de hoje|dos projetos|do dia|em aberto|abertas))?$").matcher(f);
        if (m.find()) return new Act("projetos", "ver", m.group(1).startsWith("projeto") ? "ativos" : m.group(1).startsWith("prio") ? "prioridades" : "pendencias");
        m = Text.re("^(?:qual (?:e )?(?:o )?|como (?:esta|vai estar|fica) (?:o )?|previsao |ver |veja |consult\\w+ |diga |me diga |mostr\\w+ )?(?:o |a )?(?:clima|tempo|previsao(?: do tempo)?)(?: hoje| amanha| agora)? (?:em|para|de|no|na) (.{2,40})$").matcher(f);
        if (m.find()) return new Act("clima", "cidade", s.substring(m.start(1), m.end(1)));
        m = Text.re("^(?:desinstal\\w+|(?:remov\\w+|exclu\\w+|apag\\w+|delet\\w+|tir\\w+)(?= (?:o |esse |este )?(?:app|aplicativo|jogo) ))(?: (?:o|a|esse|este))?(?: (?:app|aplicativo|jogo))?(?: (?:do|da|de))? (.{2,40}?)(?: d[eo]ste tablet| do tablet| daqui)?$").matcher(f);
        if (m.find() && !m.group(1).matches("(?:todos|todas|tudo|isso|ele|ela|os|as|jogos|apps|aplicativos)\\b.*")) return new Act("desinstalar_app", "nome", m.group(1));
        m = Text.re("^(?:instal(?:a|e|ar)|baix(?:a|e|ar))(?: (?:o|a))?(?: (?:app|aplicativo|jogo))(?: (?:do|da|de))? (.{2,40})$|^instal(?:a|e|ar) (?:o |a )?(.{2,40})$").matcher(f);
        if (m.find()) return new Act("instalar_app", "nome", m.group(1) != null ? m.group(1) : m.group(2));
        // "apresente", "exiba" and "quero ver" mean "mostre" for the commands NEXUS already had.
        String old = f.replaceFirst("^(?:apresent(?:a|e|ar)|exib(?:a|e|ir)|entr(?:a|e|ar) (?:em|n[ao]))\\b", "mostre").replaceFirst("^(?:me )?mostr(?:a|e|ar)(?:-me| me| ai)? ", "mostre ").replaceFirst("^ver (?:os |as )(recentes|notificacoes)$", "ver $1").replaceFirst("^(?:tir\\w+ o som|sem som|zer\\w+ o (?:som|volume))$", "silenciar");
        old = old.replaceFirst("^(abr(?:a|e|ir)|inici(?:a|e|ar)) (?:o |a |meu )?(?:app|aplicativo|programa|jogo)(?: chamado| d[oae])? (?=\\S)", "$1 "); // "abra o aplicativo Spotify"
        old = old.replaceFirst("^inici(?:a|e|ar) (?=\\S)", "abra "); // "inicia o waze": the old rules only knew "inicie"
        // "bota o YouTube Music", "coloca o Spotify": only for an app that is installed, so "coloca uma música" stays as it was.
        m = Text.re("^(?:bot(?:a|e)|coloc(?:a|ar)|coloque|poe|ponha) (?:o |a |no |na )?([a-z0-9][a-z0-9 ]{1,30})$").matcher(f); if (m.find() && env.app(m.group(1)) != null && Text.key(env.app(m.group(1))).equals(Text.key(m.group(1)))) return new Act("abrir_app", "nome", m.group(1));
        a = env.known(old);
        if (a != null && a.tool.equals("abrir_app") && !old.equals("camera")) { String n = a.arg("nome"); // a name nobody installed is only trusted when it was clearly an order to open
            if (env.app(n) == null && !Text.is(f, "abr\\w+ .*|inici\\w+ .*") && !n.equals("camera")) return null; if (Text.is(n, ".*\\b(?:porta|janela|mao|conta|empresa|negocio|chamado)\\b.*") && env.app(n) == null) return null; }
        return a;
    }

    /** Brightness and volume. */
    private Act adjust(String f) {
        String much = "(?:muito |bem |meio )?", over = "(?: demais)?";
        if (Text.is(f, "(?:a tela )?(?:esta|ta|ficou) " + much + "(?:claro|clara|brilhante|forte)" + over + "(?: a tela)?") && Text.is(f, ".*\\b(?:muito|bem|meio|demais|tela)\\b.*")) return new Act("brilho", "nivel", "-");
        if (Text.is(f, "(?:a tela )?(?:esta|ta|ficou) " + much + "escur[oa]" + over + "(?: a tela)?|nao (?:estou|to) enxergando a tela") && Text.is(f, ".*\\b(?:muito|bem|meio|demais|tela|enxergando)\\b.*")) return new Act("brilho", "nivel", "+");
        if (Text.is(f, "(?:o som |o volume )?(?:esta|ta) " + much + "(?:alto|barulhento)" + over + "(?: o som| o volume)?") && Text.is(f, ".*\\b(?:muito|bem|meio|demais|som|volume)\\b.*")) return new Act("volume", "nivel", "-");
        if (Text.is(f, "(?:o som |o volume )?(?:esta|ta) " + much + "baixo" + over + "(?: o som| o volume)?") && Text.is(f, ".*\\b(?:muito|demais|som|volume)\\b.*")) return new Act("volume", "nivel", "+");
        boolean light = Text.is(f, ".*\\b(?:brilho|luminosidade|claridade|luz da tela)\\b.*") || Text.is(f, ".*\\btela\\b.*") && Text.is(f, ".*(?:\\b(?:clar[ao]|escur[ao]|escurec\\w+|clarei\\w+|clarear|escureca|automatic[ao])\\b|\\d%).*") || Text.is(f, "(?:clarei(?:a|e)|escure(?:ca|ce))(?: um pouco| mais)*"), sound = Text.is(f, ".*\\b(?:volume|som|audio)\\b.*");
        if (light == sound || Text.is(f, ".*\\b(?:como|por que|porque|explic\\w+|texto|escrev\\w+|foto|imagem|video|musica|gravador|gravacao|app|aplicativo|configurac\\w+|ajustes d\\w+|qual|quanto|diferenca|caixa)\\b.*")) return null;
        if (!light && Text.is(f, ".*\\b(?:volume|som) d[aoe]s? (?:notificac\\w+|avisos|alarmes?|despertador|chamadas?|ligac\\w+|toques?|campainha|sistema)\\b.*")) return null; // another sound of Android, not the media (Volumes)
        String tool = light ? "brilho" : "volume";
        boolean up = Text.is(f, "(?:" + UP + ")\\b.*") || Text.is(f, ".*\\bmais (?:clar[ao]|alto|brilho|som|volume)\\b.*"), down = Text.is(f, "(?:" + DOWN + ")\\b.*") || Text.is(f, ".*\\b(?:mais (?:escur[ao]|baixo)|menos (?:brilho|clar[ao]|som|volume))\\b.*"), set = Text.is(f, "(?:" + SET + ")\\b.*") || Text.is(f, "(?:(?:o|a) )?(?:brilho|luminosidade|volume|som|tela)\\b.*");
        if (light && Text.is(f, ".*\\bautomatic[ao]\\b.*")) return new Act(tool, "nivel", Text.is(f, "(?:deslig|desativ|tir)\\w+ .*") ? "manual" : Text.is(f, "(?:deslig|desativ|tir)\\w+ .*|(?:lig|ativ)\\w+ .*") || set ? "auto" : "auto");
        if (!light && Text.is(f, "(?:tir\\w+|deslig\\w+|cort\\w+|zer\\w+|silenci\\w+) (?:o )?(?:som|volume|audio)(?: do tablet)?|(?:deix\\w+|coloc\\w+|coloqu\\w+|fic\\w+) (?:o tablet )?(?:no mudo|sem som)|sem som")) return new Act(tool, "nivel", "0");
        if (!light && Text.is(f, "(?:lig\\w+|ativ\\w+|volt\\w+) (?:o )?som(?: do tablet)?")) return new Act(tool, "nivel", "+");
        if (!up && !down && !set) return null;
        if (Text.is(f, ".*\\b(?:maximo|talo|tudo|total|maxima)\\b.*")) return new Act(tool, "nivel", "100");
        if (Text.is(f, ".*\\b(?:minimo|minima)\\b.*")) return new Act(tool, "nivel", light ? "5" : "0");
        if (Text.is(f, ".*\\b(?:na|pela|a) metade\\b.*|.*\\bmeio\\b.*")) return new Act(tool, "nivel", "50");
        Matcher n = Text.re("(?:\\b(em|para|pra|a|ate|de|no|por) )?(?<![\\d:])(\\d{1,3})(?![\\d:]) ?(%|pontos)?").matcher(f);
        if (n.find()) { int v = Integer.parseInt(n.group(2)); if (n.find()) return null; n.reset(); n.find();
            if (("em".equals(n.group(1)) || n.group(1) == null || "por".equals(n.group(1))) && (up || down) && !Text.is(f, ".*\\bpara\\b.*") && v <= 100) return new Act(tool, "nivel", (down ? "-" : "+") + v);
            return v > 100 ? new Act("?" + tool, "pergunta", (light ? "O brilho" : "O volume") + " vai de 0 a 100. Qual valor você quer?") : new Act(tool, "nivel", String.valueOf(v)); }
        if (up) return new Act(tool, "nivel", "+"); if (down) return new Act(tool, "nivel", "-");
        return null;
    }

    private static final String ASKS = "(?:(?:me )?(?:diga|diz|fal(?:a|e)|cont(?:a|e)|mostr(?:a|e|ar)|inform(?:a|e))|ver|veja|verifi\\w+|consult\\w+|chec\\w+|cheque|qual|quais|quant[oa]s?|como|tem|tenho|estou|to|esta|ha|existe|sobrou|resta)";
    private Act facts(String f) {
        if (Text.is(f, "(?:e )?" + ASKS + "\\b.*\\bbateria\\b.*|(?:nivel (?:da|de) |carga da )?bateria(?: do tablet)?|" + ASKS + " .*\\bcarga\\b.*") && !Text.is(f, ".*\\b(?:app|aplicativo|troc\\w+|econom\\w+|melhor|dur\\w+|abr\\w+)\\b.*")) return new Act("bateria");
        if (Text.is(f, ASKS + "\\b.*\\b(?:internet|wifi|wi-fi|conexao|conectad[oa]|rede|online)\\b.*") && !Text.is(f, ".*\\b(?:senha|pesquis\\w+|na internet .+|sobre|configurac\\w+|vend\\w+|social|neural)\\b.*") || Text.is(f, "(?:status|estado) da (?:internet|conexao|rede)")) return new Act("rede");
        if (Text.is(f, ASKS + "\\b.*\\b(?:espaco|armazenamento|memoria livre|memoria interna)\\b.*") && !Text.is(f, ".*\\b(?:sideral|libera\\w*|abr\\w+|sobre)\\b.*") || Text.is(f, "(?:espaco|armazenamento)(?: livre| do tablet)*")) return new Act("armazenamento");
        if (Text.is(f, "(?:" + ASKS + " )?(?:sao )?(?:as |o |a )?(?:informacoes|dados|modelo|versao|status|estado)(?: do android)? (?:do|deste|desse) (?:tablet|dispositivo|aparelho|android)|que tablet e esse|como esta o tablet|(?:qual (?:e )?)?o (?:brilho|volume)(?: atual)?(?: esta| ta)?(?: em)? quanto|em quanto (?:esta|ta) o (?:brilho|volume)|qual (?:e )?o (?:brilho|volume)(?: atual| agora)?|quanto (?:esta|ta) o (?:brilho|volume)")) return new Act("dispositivo");
        if (Text.is(f, "(?:me )?(?:diga|diz|fala|fale)? ?(?:as |que |quantas )horas(?: sao| tem)?(?: agora)?|(?:que |qual (?:e )?(?:o )?)dia (?:e |de )?hoje|que horas sao")) return new Act("hora");
        if (Text.is(f, "(?:list\\w+|quais|mostr\\w+)(?: (?:os|meus|sao os|sao meus))* (?:aplicativos|apps)(?: (?:instalados|(?:que )?(?:eu )?tenho(?: instalados)?|do tablet|tenho instalados|instalados no tablet))")) return new Act("listar_apps");
        return null;
    }

    private Act config(String f) {
        String what = "(wi-?fi|bluetooth|tela|som|bateria|armazenamento|aplicativos|rede|internet|acessibilidade|notificacoes|data|idioma|teclado|localizacao|seguranca|brilho|modo aviao)";
        Matcher m = Text.re("^(?:abr\\w+|mostr\\w+|entr\\w+ (?:em|n[ao]s?)|va para|ir para|ver)? ?(?:a |as |os |o )?(?:tela de |menu de )?(?:configurac\\w+|ajustes|opcoes)(?: (?:de|do|da|dos|das))? " + what + "$").matcher(f);
        if (m.find()) return new Act("abrir_config", "tela", m.group(1).replace("-", ""));
        if (Text.is(f, "(?:abr\\w+|mostr\\w+|va para|ir para) (?:as |os )?(?:configurac\\w+|ajustes) (?:do|no) (?:tablet|android|sistema)")) return new Act("abrir_config", "tela", "geral");
        m = Text.re("^(?:lig|deslig|ativ|desativ|conect|desconect)\\w+ (?:o |a )?(wi-?fi|bluetooth|localizacao)(?: do tablet)?$").matcher(f); // Android 10+ leaves this switch to the person
        return m.find() ? new Act("abrir_config", "tela", m.group(1).replace("-", "")) : null;
    }

    private static final String EVENTS = "(?:compromissos?|reuni(?:ao|oes)|eventos?|agenda)";
    private Act calendar(String s, String f) {
        // "Minha agenda da semana": the calendar named with its day, without a verb.
        Matcher n = Text.re("^(?:a |minha )?(?:agenda|compromissos) (?:de |da |do |d[ae]sta |d[ae]ssa |para |pra )?(hoje|amanha|depois de amanha|semana|semana que vem|proxima semana)$").matcher(f);
        if (n.find()) { String d = n.group(1); return new Act("agenda_listar", "de", d.contains("vem") || d.contains("proxima") ? "proxima semana" : d); }
        // Reading
        Matcher m = Text.re("^(?:me )?(?:(?:consult|list|le|ver|vej|mostr|diga|diz|fal|cont|verifi)\\w*|quais(?: sao)?|o que(?: eu)? tenho|o que tem|tenho(?: algum| alguma)?|tem(?: algum| alguma)?|qual)(?: (?:os|as|a|o|meus|minhas|minha|meu|na|no|de|sao|para|e|proximo|proximos))* ?(" + EVENTS + ")?((?: (?:de|do|da|para|pra|na|no|em))* ?(?:hoje|amanha|depois de amanha|(?:n?est|n?ess)a semana|da semana|semana que vem|(?:(?:segunda|terca|quarta|quinta|sexta)(?:-feira)?|sabado|domingo)|dia \\d{1,2}(?:/\\d{1,2})?))?(?: marcad[oa]s?| agendad[oa]s?| na agenda)?$").matcher(f);
        if (m.find() && (m.group(1) != null || m.group(2) != null && Text.is(f, "(?:o que|tenho|quais) .*")) && !(m.group(2) == null && Text.is(f, "(?:mostr|ver)\\w* .*"))) {
            String d = m.group(2) == null ? "" : m.group(2);
            if (d.contains("depois de amanha")) return new Act("agenda_listar", "de", "depois de amanha"); if (d.contains("amanha")) return new Act("agenda_listar", "de", "amanha"); if (d.contains("semana")) return new Act("agenda_listar", "de", d.contains("que vem") ? "proxima semana" : "semana");
            if (d.isEmpty() || d.contains("hoje")) return new Act("agenda_listar", "de", "hoje"); When w = new When(d, env.now()); return w.date.isEmpty() ? null : new Act("agenda_listar", "de", w.date);
        }
        m = Text.re("^abr\\w+ (?:a |minha |a minha )?agenda (?:de |do |da |para |no |na )?(amanha|depois de amanha|hoje|semana|dia \\d{1,2}.*|segunda.*|terca.*|quarta.*|quinta.*|sexta.*|sabado|domingo)$").matcher(f);
        if (m.find()) { String d = m.group(1); if (Text.is(d, "hoje|amanha|depois de amanha|semana")) return new Act("agenda_listar", "de", d); When w = new When(d, env.now()); if (!w.date.isEmpty()) return new Act("agenda_listar", "de", w.date); }
        // Creating
        m = Text.re("^(?:" + MAKE + "|coloc(?:a|ar)|coloque|bot(?:a|e)|ponha)(?: (?:um|uma|o|a|novo|nova|na agenda|na minha agenda|ai))* ?(compromisso|evento|reuniao|consulta|encontro|visita|entrevista|aula|call|ligacao|almoco|jantar)?\\b(?:(?<=compromisso|evento)(?: (?:chamado|com titulo|com o titulo|de|para|pra|com nome|:)(?= (?!(?:hoje|amanha|depois|\\d|as|dia|segunda|terca|quarta|quinta|sexta|sabado|domingo))))?)?").matcher(f);
        boolean mark = Text.is(f, "(?:marc|marqu|agend).*"), remind = Text.is(f, "(?:me )?(?:lembr|avis)\\w+ (?:de |para |que )?.*") && !Text.is(f, "(?:lembr\\w+|anot\\w+) que .*");
        if (m.find() && (m.group(1) != null || mark) && !Text.is(f, "\\w+ (?:uma |a |nova )*tarefa.*")) {
            When w = new When(s, env.now()); boolean generic = m.group(1) == null || m.group(1).matches("compromisso|evento"); String wf = Text.fold(w.rest); Matcher t = Pattern.compile(m.pattern().pattern()).matcher(wf); String title = w.rest; if (t.find()) title = w.rest.substring(generic ? t.end() : t.start(1));
            title = title.replaceAll("(?iu)[\\s,]*\\b(?:na|em) minha agenda\\b|[\\s,]*\\bna agenda\\b", "").replaceAll("^[\\s,:.-]+|[\\s,:.-]+$", "").replaceFirst("(?iu)^(?:o|a|um|uma|para|de|chamado) (?=\\S)", "");
            if (title.isEmpty() || title.matches("(?i)e")) return ask("Qual é o compromisso, em que dia e a que horas?");
            if (w.date.isEmpty() && mark && m.group(1) == null && w.time.isEmpty()) return null; // "marque a caixa", "agende uma postagem"
            if (w.date.isEmpty()) return ask("Para que dia é \"" + title + "\"?");
            Act a = new Act("compromisso", "titulo", title, "data", w.date); if (!w.time.isEmpty()) a.args.put("hora", w.time); if (w.remind >= 0) a.args.put("lembrete", String.valueOf(w.remind)); return a;
        }
        m = Text.re("^(?:me )?(?:lembr|avis)\\w+ (?:de |para |que )?(.{3,80}?) (?:daqui a|em) (\\d{1,3}) ?(minutos?|min|horas?|h)$|^(?:me )?(?:lembr|avis)\\w+ (?:daqui a|em) (\\d{1,3}) ?(minutos?|min|horas?|h) (?:de |para |que )(.{3,80})$").matcher(f);
        if (m.find()) { int g = m.start(1) >= 0 ? 2 : 4, t = g == 2 ? 1 : 6, v = Integer.parseInt(m.group(g)) * (m.group(g + 1).startsWith("h") ? 60 : 1); return new Act("temporizador", "minutos", String.valueOf(v), "rotulo", s.substring(m.start(t), m.end(t))); }
        if (Text.is(f, ".*\\bdaqui a\\b.*")) return null; // the old rules know "me avisa daqui a 2 horas"
        if (remind) { When w = new When(s, env.now()); if (w.date.isEmpty() && w.time.isEmpty()) return null; String title = Text.swap(w.rest, "^(?:me )?(?:lembr|avis)\\w+ (?:de |para |que )?", "").trim(); title = Text.swap(title, "^(?:o |um |meu )?(?:compromisso|evento)\\b[ :,-]*", "").trim(); if (title.isEmpty()) return null;
            if (w.time.isEmpty()) return ask("A que horas devo lembrar de \"" + title + "\"?"); String d = w.date; if (d.isEmpty()) d = env.now().toLocalDate().plusDays(java.time.LocalTime.parse(w.time).isAfter(env.now().toLocalTime()) ? 0 : 1).toString();
            return new Act("compromisso", "titulo", title, "data", d, "hora", w.time, "duracao_min", "15", "lembrete", String.valueOf(Math.max(0, w.remind))); }
        return null;
    }
    private static Act ask(String q) { return new Act("?compromisso", "pergunta", q); }

    private static Act notes(String s, String f) {
        if (Text.is(f, "(?:" + MAKE + "|fac\\w+|faz\\w*|abr\\w+|escrev\\w+)(?: (?:uma|a|nova|outra))* (?:nova )?anotacao(?: nova)?|anot(?:a|e|ar)(?: (?:uma coisa|algo|isso|ai))?")) return new Act("?lembrar", "pergunta", "O que devo anotar? Diga assim: anote que preciso comprar velas.");
        Matcher m = Text.re("^(?:anot(?:a|e|ar)|lembr(?:a|e|ar)(?:-se)?|guard(?:a|e|ar)|memoriz(?:a|e|ar)|registr(?:a|e|ar))(?: ai| isso| na memoria)*(?: (?:que|de que|o seguinte|de))?\\s*:? (.{3,})$").matcher(f);
        if (m.find() && !Text.is(f, "guard\\w+ (?:o |a |os |as )?(?:arquivo|pasta|foto|imagem).*")) return new Act("lembrar", "texto", s.substring(m.start(1), m.end(1)));
        m = Text.re("^(?:" + MAKE + "|coloc\\w+|coloque|anot\\w+)(?: (?:uma|a|nova))* tarefa(?: (?:de|para|chamada|que))?\\s*:? (.{3,})$").matcher(f);
        return m.find() ? new Act("tarefa_criar", "titulo", s.substring(m.start(1), m.end(1))) : null;
    }

    /** Fixes only command words and app names heard wrong. Numbers, dates and names of people are never touched. */
    private String correct(String s, Reading r) {
        for (String[] h : HEARD) { String n = Text.swap(s, "\\b" + Pattern.quote(h[0]) + "\\b", h[1]); if (!n.equals(s)) { r.fixed.put(h[0], h[1]); s = n; } }
        Matcher m = Pattern.compile("[\\p{L}]{4,}").matcher(s); StringBuilder o = new StringBuilder(); int at = 0;
        while (m.find()) {
            String w = m.group(), f = Text.fold(w), to = heard.apply(f);
            if (to == null && f.length() >= 5 && !WORDS.contains(f) && !VERB.matcher(f).matches() && env.app(f) == null) { int hits = 0; for (String k : FIXABLE) if (Text.distance(f, k, 1) == 1) { hits++; if (to == null) to = k; } if (hits > 1 && !sameRoot(f, to)) to = null; }
            if (to == null || to.equals(f)) continue; r.fixed.put(w, to); o.append(s, at, m.start()).append(to); at = m.end();
        }
        return o.append(s.substring(at)).toString();
    }
    private static boolean sameRoot(String f, String to) { int hits = 0; for (String k : FIXABLE) if (Text.distance(f, k, 1) == 1 && !k.substring(0, k.length() - 1).equals(to.substring(0, to.length() - 1))) hits++; return hits == 0; }
}
