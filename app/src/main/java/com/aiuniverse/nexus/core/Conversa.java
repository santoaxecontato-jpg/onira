package com.aiuniverse.nexus.core;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Everyday talk OFOM answers by itself: greetings, who it is, what day it is, measures and draws. No network and no model.
 *  Only whole sentences that can mean one thing enter here; a sentence with anything else in it goes on as before. */
public final class Conversa {
    private Conversa() {}
    private static final String ME = "(?:fom|fon|ofom|oni|onira|nexus)", HI = "(?:oi+|ola|opa|e ai|ei|hey|salve|alo)", DAY = "(?:bom dia|boa tarde|boa noite)", FINE = "(?:tudo (?:bem|bom|certo|joia)|como (?:voce )?(?:esta|vai)|como vai voce|beleza)";
    /** kind, rule over the folded sentence without punctuation and without the name at either end. The first that matches answers. */
    private static final Map<String,Pattern> RULES = new LinkedHashMap<>();
    private static void rule(String kind, String re) { RULES.put(kind, Pattern.compile(re)); }
    static {
        rule("bem", "(?:" + HI + " )?(?:" + DAY + " )?(?:tudo (?:bem|bom|certo|joia) (?:com voce|contigo|por ai)|como (?:e que )?voce (?:esta|vai)(?: hoje)?|como vai voce)|(?:" + HI + "|" + DAY + "|" + HI + " " + DAY + ") " + FINE + "(?: com voce)?");
        rule("dia", "(?:" + HI + " )?" + DAY + "(?: (?:para|pra) voce)?");
        rule("oi", HI);
        rule("obrigado", "(?:muit[oa] )?obrigad[oa](?: (?:mesmo|demais|por tudo|pela ajuda|viu))?|(?:muito )?agradecid[oa]|valeu(?: (?:mesmo|demais|viu))?|brigad(?:o|a|ao)");
        rule("tchau", "tchau(?: tchau)?|ate (?:logo|mais|amanha|depois|breve|a proxima)|fui|bom descanso");
        rule("aqui", "(?:voce )?(?:esta|ta) (?:ai|aqui|me ouvindo|me escutando|ouvindo|acordada)|(?:voce )?(?:me )?(?:ouve|escuta|ouviu)(?: me)?|testando(?: som)?|teste(?: de (?:voz|som|microfone))?");
        rule("elogio", "parabens|(?:voce (?:e|foi|esta) )(?:muito |demais )?(?:incrivel|otima|excelente|maravilhosa|inteligente|esperta|demais|dez|10)|(?:mandou|foi) (?:muito )?bem|(?:bom|otimo|belo|excelente) trabalho|(?:eu )?(?:gosto|gostei) (?:muito )?de voce");
        rule("quem", "(?:me diga |me fala |diga )?(?:quem (?:e|seria) voce|quem voce e|o que (?:e )?voce(?: e)?|qual (?:e )?(?:o )?(?:seu|teu) nome|como (?:e que )?voce se chama|se apresent[ae]|apresente se)|(?:o que|quem) e a (?:fom|fon|ofom|oni|onira)");
        rule("criador", "(?:quem|por quem) (?:foi que )?(?:te|voce foi|lhe) (?:criou|criada|fez|feita|desenvolveu|desenvolvida|programou|inventou)|quem (?:criou|fez|desenvolveu) (?:voce|a (?:fom|fon|ofom|oni|onira))|quem (?:e|foi) (?:o |a )?(?:seu|sua) (?:criador|criadora|dono|dona|desenvolvedor)");
        rule("humana", "voce e (?:uma |um )?(?:pessoa|humana|humano|gente|robo|maquina|ia|inteligencia artificial|programa|de verdade|real)(?: de verdade| mesmo)?");
        rule("outra", "voce e (?:o |a |um |uma )?(?:chat ?gpt|gpt|gemini|alexa|siri|nvidia|groq|copilot|google assistente|google)");
        rule("propria", "(?:voce )?(?:tem|possui) (?:uma )?(?:inteligencia|ia) propria|voce (?:usa|esta usando|depende d[aeo]|funciona com) (?:a |o )?(?:sua (?:propria )?inteligencia|nvidia|gemini|groq|openrouter|mistral|cloudflare|outras? (?:ias?|inteligencias?))|(?:qual|que) (?:e )?(?:a )?(?:ia|inteligencia|modelo|provedor)(?: que)? (?:voce )?(?:esta usando|esta respondendo|usa|e o seu)(?: agora)?|quem (?:esta|ta) (?:me )?respondendo(?: agora)?|como (?:e que )?voce (?:pensa|funciona)");
        rule("ano", "(?:em )?que ano (?:e (?:hoje|esse|este)|(?:nos )?estamos)|qual (?:e )?(?:o )?ano(?: atual)?");
        rule("mes", "(?:em )?que mes (?:e (?:hoje|esse|este)|(?:nos )?estamos)|qual (?:e )?(?:o )?mes(?: atual)?");
        rule("hoje", "(?:hoje e )?que dia da semana(?: e| e hoje| hoje)?|hoje e (?:que|qual) dia(?: da semana)?|(?:em )?que dia(?: da semana)? (?:nos )?estamos|qual (?:e )?(?:a )?data(?: de hoje)?");
        rule("amanha", "amanha e (?:que|qual) dia(?: da semana)?|(?:que|qual) dia(?: da semana)? (?:e|sera|vai ser) amanha");
        rule("ontem", "ontem foi (?:que|qual) dia(?: da semana)?|(?:que|qual) dia(?: da semana)? foi ontem");
        rule("moeda", "(?:jog(?:a|ue|ar)|lanc(?:a|e|ar)|tir(?:a|e|ar)) (?:uma |a )?(?:moeda|cara ou coroa)(?: (?:para|pra) (?:cima|mim))?|cara ou coroa");
        rule("dado", "(?:jog(?:a|ue|ar)|lanc(?:a|e|ar)|rol(?:a|e|ar)) (?:um |o )?dado(?: (?:para|pra) mim)?");
        rule("sorteio", "(?:sortei(?:a|e)|sortear|escolh(?:a|e)|escolher|me (?:de|diga|da)) (?:um |o )?numero (?:de|entre) (\\d{1,6}) (?:a|ate|e) (\\d{1,6})");
    }
    static String bare(String said) {
        String k = Text.key(Text.fold(said).matches(".*\\bnumero (?:de|entre) .*") ? Conta.clean(said).replaceFirst("\\b1 numero\\b", "um numero") : said).replaceAll("[:/%]+", " ").replaceAll("\\s+", " ").trim(), c = k.replaceFirst("^(" + HI + "|" + DAY + ") " + ME + "(?= \\S)", "$1").replaceFirst("^(?:ok )?" + ME + " (?=\\S)", "").replaceFirst("(?<=\\S) " + ME + "$", "");
        // "O que é a OFOM" is about the name itself, so there it stays.
        return k.matches("(?:o que|quem) (?:e|criou|fez|desenvolveu) a " + ME) ? k : c;
    }
    private static String kind(String said) { if (said == null || said.length() > 90) return ""; String k = bare(said); for (Map.Entry<String,Pattern> r : RULES.entrySet()) if (r.getValue().matcher(k).matches()) return r.getKey(); return ""; }
    /** True for talk about OFOM itself and courtesy: in a conversation with Claude those belong to Claude. */
    public static boolean is(Act a) { return a.tool.equals("conversa"); }

    /** Talk, read from the sentence as it was said: the greeting is the request here, not a courtesy to be cut off. */
    static Act talk(String said) { return kind(said).isEmpty() ? null : act(said); }
    /** Measures, read after the fields of knowledge, like the sums. */
    static Act measure(String said) { return said.length() <= 90 && convert(said) != null ? act(said) : null; }
    private static Act act(String said) { return new Act("conversa", "pedido", Text.tidy(said)); }

    static String answer(String said, Env env, java.util.Random luck) {
        LocalDateTime now = env.now(); LocalDate day = now.toLocalDate(); int h = now.getHour(); String part = h < 5 || h >= 18 ? "Boa noite" : h < 12 ? "Bom dia" : "Boa tarde";
        switch (kind(said)) {
            case "bem": return "Tudo certo por aqui. E com você? Se precisar de algo, é só dizer.";
            case "dia": return part + "! No que posso ajudar?";
            case "oi": return "Oi! " + part + ". No que posso ajudar?";
            case "obrigado": return "Por nada! Estou aqui se precisar.";
            case "tchau": return "Até logo! Quando quiser, é só chamar.";
            case "aqui": return "Estou aqui e recebi a sua mensagem.";
            case "elogio": return "Obrigada! Fico feliz em ajudar.";
            case "quem": return "Sou a FOM, a inteligência da OFOM. Cuido deste tablet com você: aplicativos, agenda, contas, finanças, empresas e avisos. Diga \"o que você sabe fazer\" para ver a lista.";
            case "criador": return "Sou um projeto do Lucca. Ele me criou para cuidar do tablet, da rotina e dos negócios.";
            case "humana": return "Sou uma inteligência artificial, não uma pessoa. Meu nome é FOM.";
            case "outra": return "Não. Sou a FOM, da OFOM. " + mine(env);
            case "propria": return mine(env);
            case "ano": return "Estamos em " + day.getYear() + ".";
            case "mes": return "Estamos em " + MONTH[day.getMonthValue() - 1] + " de " + day.getYear() + ".";
            case "hoje": return "Hoje é " + date(day) + ".";
            case "amanha": return "Amanhã é " + date(day.plusDays(1)) + ".";
            case "ontem": return "Ontem foi " + date(day.minusDays(1)) + ".";
            case "moeda": return luck.nextBoolean() ? "Deu cara." : "Deu coroa.";
            case "dado": return "Deu " + (1 + luck.nextInt(6)) + ".";
            case "sorteio": { Matcher m = RULES.get("sorteio").matcher(bare(said)); if (!m.matches()) break; int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2)), low = Math.min(a, b); return "Deu " + (low + luck.nextInt(Math.abs(b - a) + 1)) + "."; }
            default:
        }
        String c = convert(said); return c == null ? "SEM_DADOS: Não entendi o pedido." : c;
    }
    /** Says plainly what is its own and what is borrowed. */
    private static String mine(Env env) {
        String on = env.probe("provedores"); return "Primeiro uso a minha própria inteligência, que roda no tablet: comandos, contas, datas, agenda, finanças, rotinas e conversa simples. Só o que não sei responder sozinha, como texto livre e conhecimento geral, vai para uma inteligência externa." + (on == null || on.isEmpty() ? "" : " " + on);
    }
    private static final String[] MONTH = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"}, WEEK = {"segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado", "domingo"};
    private static String date(LocalDate d) { return WEEK[d.getDayOfWeek().getValue() - 1] + ", " + (d.getDayOfMonth() == 1 ? "1º" : String.valueOf(d.getDayOfMonth())) + " de " + MONTH[d.getMonthValue() - 1] + " de " + d.getYear(); }

    // ---- measures ----
    /** family, size in the base of the family, one, many, how people say it. */
    private static final String[][] UNITS = {
        {"metro", "1000", "quilômetro", "quilômetros", "km|quilometros?|kilometros?"}, {"metro", "0.01", "centímetro", "centímetros", "cm|centimetros?"}, {"metro", "0.001", "milímetro", "milímetros", "mm|milimetros?"}, {"metro", "1609.344", "milha", "milhas", "milhas?"}, {"metro", "0.3048", "pé", "pés", "pes?"}, {"metro", "0.0254", "polegada", "polegadas", "polegadas?"}, {"metro", "1", "metro", "metros", "m|metros?"},
        {"grama", "1000", "quilo", "quilos", "kg|quilos?|kilos?|quilogramas?"}, {"grama", "0.001", "miligrama", "miligramas", "mg|miligramas?"}, {"grama", "1000000", "tonelada", "toneladas", "toneladas?"}, {"grama", "453.59237", "libra", "libras", "libras?"}, {"grama", "28.349523125", "onça", "onças", "oncas?"}, {"grama", "1", "grama", "gramas", "g|gramas?"},
        {"litro", "0.001", "mililitro", "mililitros", "ml|mililitros?"}, {"litro", "1", "litro", "litros", "l|litros?"},
        {"tempo", "60", "minuto", "minutos", "min|minutos?"}, {"tempo", "3600", "hora", "horas", "h|horas?"}, {"tempo", "86400", "dia", "dias", "dias?"}, {"tempo", "604800", "semana", "semanas", "semanas?"}, {"tempo", "1", "segundo", "segundos", "segundos?"}};
    private static final String U; static { StringBuilder b = new StringBuilder("(?:"); for (String[] u : UNITS) b.append(b.length() == 3 ? "" : "|").append(u[4]); U = b.append(")").toString(); }
    private static final String N = "(\\d{1,3}(?:\\.\\d{3})+(?:,\\d+)?|\\d+(?:[.,]\\d+)?(?: mil(?:hao|hoes)?)?)", GO = "(?:(?:me )?(?:diga|diz|fala) )?(?:convert(?:a|e|er) |transform(?:a|e|ar) |pass(?:a|e|ar) |quanto (?:e|sao|da|dao) )?", DEG = "(?:graus? |° ?)?";
    private static final Pattern TO = Pattern.compile(GO + N + " ?(" + U + ") (?:em|para|pra) (" + U + ")"), HOW = Pattern.compile("(?:me diga |me fala )?quant[oa]s (" + U + ") (?:tem|ha|sao|dao|da|cabem|equivalem a|existem)(?: em)? " + N + " ?(" + U + ")"),
        HEAT = Pattern.compile(GO + "(menos |-)?" + N + " ?" + DEG + "(celsius|centigrados|c|fahrenheit|f) (?:em|para|pra) (?:graus? )?(celsius|centigrados|c|fahrenheit|f)");
    private static String[] unit(String w) { for (String[] u : UNITS) if (w.matches(u[4])) return u; return null; }
    /** The answer, or null when the sentence is not surely a measure: other words, or things that cannot be compared. */
    private static String convert(String said) {
        // "um metro e meio", "meio quilo": the half said in words
        String s = Conta.clean(said).replaceAll("\\b(\\d+) (" + U + ") e meio\\b", "$1,5 $2").replaceAll("\\b(\\d+) e meio (" + U + ")\\b", "$1,5 $2").replaceAll("\\b(?:um |uma )?mei[oa] (" + U + ")\\b", "0,5 $1"); Matcher m = HEAT.matcher(s);
        if (m.matches()) { boolean c = m.group(3).startsWith("c"), to = m.group(4).startsWith("c"); if (c == to) return null; BigDecimal n = Conta.num(m.group(2)); if (m.group(1) != null) n = n.negate(); BigDecimal v = c ? n.multiply(new BigDecimal("1.8")).add(new BigDecimal(32)) : n.subtract(new BigDecimal(32)).divide(new BigDecimal("1.8"), MathContext.DECIMAL64); return Conta.show(n, false) + " graus " + (c ? "Celsius" : "Fahrenheit") + " são " + Conta.show(v, false) + " graus " + (to ? "Celsius" : "Fahrenheit") + "."; }
        String n, a, b; if ((m = TO.matcher(s)).matches()) { n = m.group(1); a = m.group(2); b = m.group(3); } else if ((m = HOW.matcher(s)).matches()) { b = m.group(1); n = m.group(2); a = m.group(3); } else return null;
        String[] x = unit(a), y = unit(b); if (x == null || y == null || x == y || !x[0].equals(y[0])) return null;
        BigDecimal k = Conta.num(n), v = k.multiply(new BigDecimal(x[1])).divide(new BigDecimal(y[1]), MathContext.DECIMAL64); boolean one = k.compareTo(BigDecimal.ONE) <= 0;
        return Conta.show(k, false) + " " + (one ? x[2] : x[3]) + (one ? " tem " : " são ") + Conta.about(v) + Conta.show(v, false) + " " + (v.compareTo(BigDecimal.ONE) <= 0 ? y[2] : y[3]) + ".";
    }
}
