package com.aiuniverse.nexus.core;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sums, percentages and days between dates, worked out here instead of by a model. A sentence that could mean something else is left alone. */
public final class Conta {
    private Conta() {}
    private static final String N = "(?:r\\$ ?)?(?:\\d{1,3}(?:\\.\\d{3})+(?:,\\d+)?|\\d+,\\d+|\\d+\\.\\d{1,2}(?!\\d)|\\d+)(?: (?:mil(?:hao|hoes)?))?(?: reais| real)?", P = "(\\d+(?:[.,]\\d+)?) ?%",
        OP = "(?: ?[+×÷*/] ?| [-−x] |(?<=\\d)[-x](?=\\d)| (?:mais|menos|vezes|multiplicad[oa]s? por|dividid[oa]s? (?:por|entre)) )",
        ASK = "(?:(?:me )?(?:diga|diz|fala|fale) |calcul(?:a|e|ar) |faca a conta(?: de)? |quero saber |som(?:a|e|ar) )?(?:quanto (?:e que )?(?:e|da|dao|sao|fica|ficam|seria|vale) |qual (?:e )?(?:o )?(?:resultado|valor) (?:de |d[ao] )?|quanto )?(?:a conta(?: de)? )?";
    private static final Pattern PART = Pattern.compile("^(" + ASK + ")" + P + " (?:de|do|da|sobre) (" + N + ")$"),
        CHANGE = Pattern.compile("^(" + ASK + ")(" + N + ") (?:(menos|mais) " + P + "(?: de (?:desconto|acrescimo|aumento|reducao|abatimento|juros))?|(?:com|tendo) (?:um |uma )?(desconto|acrescimo|aumento|reducao|abatimento|juros) de " + P + "|com " + P + " de (desconto|acrescimo|aumento|reducao|abatimento|juros))$"),
        SHARE = Pattern.compile("^(?:me diga |calcul(?:a|e|ar) )?(?:(?:quantos porcento|quantos %|que porcentagem|qual (?:a )?porcentagem|quanto porcento) (?:e |sao |representa(?:m)? )?(" + N + ")(?: e| sao| representa(?:m)?)? (?:de|em) (" + N + ")|(" + N + ") (?:e|sao|representa(?:m)?|equivale(?:m)? a) (?:quantos porcento|quantos %|que porcentagem|quanto porcento) (?:de|em) (" + N + "))$"),
        PIECE = Pattern.compile("^(" + ASK + ")(?:a |o )?(metade|dobro|triplo) de (" + N + ")$"),
        CHAIN = Pattern.compile("^(" + ASK + ")(" + N + "(?:" + OP + N + ")+)$");
    private static final List<String> MONTHS = Arrays.asList("janeiro", "fevereiro", "marco", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro");
    private static final String D = "(?:o |a )?((?:dia )?(?:\\d{1,2}|primeiro)(?:/| de )(?:\\d{1,2}|" + String.join("|", MONTHS) + ")(?:(?:/| de )\\d{4})?|dia (?:\\d{1,2}|primeiro)|natal|ano novo|(?:fim|final) d[eo] (?:ano|mes)|hoje|amanha)";
    private static final Pattern UNTIL = Pattern.compile("^(?:me diga |calcul(?:a|e|ar) )?(?:quantos dias|quanto tempo) (?:ainda )?(?:falta(?:m)?|tem|ha)(?: de hoje)? (?:para|pra|ate|pro) (?:chegar (?:em |n?[ao] )?)?" + D + "$"),
        SINCE = Pattern.compile("^(?:me diga |calcul(?:a|e|ar) )?(?:quantos dias|quanto tempo) (?:ja )?(?:faz(?:em)?|se passaram|passaram|passou|tem|ha)(?: que passou)? (?:desde|de) " + D + "(?: (?:ate|para) (?:ca|hoje))?$"),
        BETWEEN = Pattern.compile("^(?:me diga |calcul(?:a|e|ar) )?(?:quantos dias|quanto tempo|a diferenca)(?: (?:tem|ha|sao|existe(?:m)?|de diferenca))*(?: entre| de| do) " + D + " (?:e|ate|a|ao) " + D + "$"),
        AHEAD = Pattern.compile("^(?:me diga )?(?:que dia|qual (?:o )?dia|que data|qual (?:a )?data)(?: da semana)?(?: e| sera| vai ser| cai)? (?:daqui a|em|daqui) (\\d{1,4}) (dias?|semanas?)$");

    /** The question to answer here, or null when this is not surely a sum. */
    private static final Pattern HINT = Pattern.compile("%|cento|porcent|\\d ?[-+×÷*/x] ?\\d|\\b(?:mais|menos|vezes|multiplicad\\w+|dividid\\w+|metade|dobro|triplo|dias?|data|tempo|diferenca)\\b");
    static Act read(String said) {
        if (said.length() > 160 || !HINT.matcher(Text.fold(said)).find()) return null;
        String s = clean(said); if (s.length() > 160 || s.isEmpty()) return null;
        for (Pattern p : new Pattern[]{PART, CHANGE, SHARE, PIECE, UNTIL, SINCE, BETWEEN, AHEAD}) if (p.matcher(s).matches()) return new Act("conta", "pedido", s);
        Matcher m = CHAIN.matcher(s); if (!m.matches()) return null; String x = m.group(2);
        if (!Text.is(m.group(1), ".*(?:quant|calcul|conta|resultado|valor).*") && !Text.is(x, ".* (?:mais|menos|vezes|multiplicad\\w+ por|dividid\\w+ (?:por|entre)) .*")) return null; // "10 / 3" alone may be a date, "24x7" a name
        boolean sum = false, times = false; Matcher o = Pattern.compile(OP).matcher(x); int at = 0, k = 0; while (o.find(at)) { char c = sign(o.group()); if (c == '+' || c == '-') sum = true; else { times = true; if (c == '/') k++; } at = o.end(); }
        return sum && times || k > 1 ? null : new Act("conta", "pedido", s); // which one goes first is not said by the voice
    }
    static String clean(String t) { String s = words(Text.fold(Text.tidy(t)).replace("por cento", "porcento")).replaceAll("(\\d) ?porcento\\b", "$1%").replaceAll("[?!;:]+(?=\\s|$)", "").replaceAll("[\\s.,]+$", "").replaceAll("\\b1[ºo°]\\b", "primeiro").replace(" e igual a", "").replaceAll("\\s+", " ").trim(); return s; }

    /** Answer in one sentence, repeating the sum that was understood. */
    static String answer(String ask, LocalDate today) {
        String s = clean(ask); Matcher m; try {
            if ((m = PART.matcher(s)).matches()) { BigDecimal p = num(m.group(2)), n = num(m.group(3)); return show(p, false) + "% de " + show(n, cash(m.group(3))) + " é " + show(n.multiply(p).movePointLeft(2), cash(m.group(3))) + "."; }
            if ((m = CHANGE.matcher(s)).matches()) { String how = m.group(3) != null ? m.group(3) : m.group(5) != null ? m.group(5) : m.group(8), pc = m.group(4) != null ? m.group(4) : m.group(6) != null ? m.group(6) : m.group(7); boolean less = Text.is(how, "menos|desconto|reducao|abatimento"), c = cash(m.group(2)); BigDecimal n = num(m.group(2)), p = num(pc), d = n.multiply(p).movePointLeft(2); return show(n, c) + (less ? " menos " : " mais ") + show(p, false) + "% é " + show(less ? n.subtract(d) : n.add(d), c) + ". A diferença é " + show(d, c) + "."; }
            if ((m = SHARE.matcher(s)).matches()) { String a = m.group(1) != null ? m.group(1) : m.group(3), b = m.group(2) != null ? m.group(2) : m.group(4); if (num(b).signum() == 0) return "Não dá para calcular a porcentagem de zero."; boolean c = cash(a) || cash(b); BigDecimal v = num(a).movePointRight(2).divide(num(b), MathContext.DECIMAL64); return show(num(a), c) + " é " + about(v) + show(v, false) + "% de " + show(num(b), c) + "."; }
            if ((m = PIECE.matcher(s)).matches()) { BigDecimal n = num(m.group(3)); boolean c = cash(m.group(3)); String w = m.group(2); BigDecimal v = w.equals("metade") ? n.divide(new BigDecimal(2)) : n.multiply(new BigDecimal(w.equals("dobro") ? 2 : 3)); return (w.equals("metade") ? "A metade" : "O " + w) + " de " + show(n, c) + " é " + show(v, c) + "."; }
            if ((m = UNTIL.matcher(s)).matches()) { LocalDate d = date(m.group(1), today, 1); long k = d.toEpochDay() - today.toEpochDay(); return k < 0 ? full(d) + " já passou, há " + days(-k) + "." : k == 0 ? "É hoje." : (k == 1 ? "Falta 1 dia" : "Faltam " + days(k)) + " para " + full(d) + "."; }
            if ((m = SINCE.matcher(s)).matches()) { LocalDate d = date(m.group(1), today, -1); long k = today.toEpochDay() - d.toEpochDay(); return k < 0 ? full(d) + " ainda não chegou: " + (k == -1 ? "falta 1 dia." : "faltam " + days(-k) + ".") : "Desde " + full(d) + (k == 1 ? " passou 1 dia." : " passaram " + days(k) + "."); }
            if ((m = BETWEEN.matcher(s)).matches()) { boolean y1 = m.group(1).matches(".*\\d{4}"), y2 = m.group(2).matches(".*\\d{4}"); LocalDate b = date(m.group(2), today, 1), a = date(m.group(1), today, 1); if (!y1 && !y2) { a = date(m.group(1), today, 1); b = date(m.group(2), a, 1); } else if (!y1) a = date(m.group(1), b, -1); else if (!y2) b = date(m.group(2), a, 1); long k = Math.abs(b.toEpochDay() - a.toEpochDay()); return "De " + full(a) + " a " + full(b) + (k == 1 ? " é 1 dia." : " são " + days(k) + ", sem contar o primeiro."); }
            if ((m = AHEAD.matcher(s)).matches()) { long k = Long.parseLong(m.group(1)) * (m.group(2).startsWith("s") ? 7 : 1); return "Daqui a " + m.group(1) + " " + m.group(2) + " é " + full(today.plusDays(k)) + "."; }
            if ((m = CHAIN.matcher(s)).matches()) return chain(m.group(2));
        } catch (DateTimeException e) { return "SEM_DADOS: Essa data não existe no calendário. Qual é a data certa?"; } catch (ArithmeticException e) { return "SEM_DADOS: Não consegui fechar essa conta."; }
        return "SEM_DADOS: Não entendi a conta.";
    }
    private static String chain(String x) {
        boolean c = false; Matcher o = Pattern.compile(OP).matcher(x); int at = 0; char op = 0; BigDecimal v = null; StringBuilder say = new StringBuilder(); boolean round = false, more = true;
        while (more) { more = o.find(at); String t = x.substring(at, more ? o.start() : x.length()); c |= cash(t); BigDecimal n = num(t); say.append(show(n, cash(t)));
            if (v == null) v = n; else if (op == '+') v = v.add(n); else if (op == '-') v = v.subtract(n); else if (op == '*') v = v.multiply(n); else { if (n.signum() == 0) return "Não dá para dividir por zero."; v = v.divide(n, MathContext.DECIMAL64); round = true; }
            if (more) { op = sign(o.group()); say.append(op == '+' ? " mais " : op == '-' ? " menos " : op == '*' ? " vezes " : " dividido por "); at = o.end(); } }
        return say + " é " + (round ? about(v) : "") + show(v, c) + ".";
    }
    private static char sign(String o) { String t = o.trim(); return t.equals("+") || t.equals("mais") ? '+' : t.equals("-") || t.equals("−") || t.equals("menos") ? '-' : t.equals("/") || t.equals("÷") || t.startsWith("divid") ? '/' : '*'; }
    private static boolean cash(String t) { return t.contains("r$") || t.contains("rea"); }
    /** Brazilian numbers: 1.200,50. A single point with one or two digits is a decimal, as some dictations write it. */
    static BigDecimal num(String t) {
        String s = t.replaceAll("r\\$ ?| reais| real", "").trim(); int up = 0; if (s.matches(".* mil(?:hao|hoes)?")) { up = s.endsWith("mil") ? 3 : 6; s = s.substring(0, s.indexOf(' ')); }
        s = s.contains(",") || s.matches("\\d{1,3}(?:\\.\\d{3})+") ? s.replace(".", "").replace(',', '.') : s; return new BigDecimal(s).movePointRight(up);
    }
    private static BigDecimal shown(BigDecimal v) { BigDecimal two = v.setScale(2, RoundingMode.HALF_UP); return two.signum() == 0 && v.signum() != 0 ? v.round(new MathContext(3, RoundingMode.HALF_UP)) : two; }
    static String about(BigDecimal v) { return shown(v).compareTo(v) == 0 ? "" : "aproximadamente "; }
    static String show(BigDecimal v, boolean cash) {
        BigDecimal r = shown(v); boolean whole = r.stripTrailingZeros().scale() <= 0; String s = r.abs().setScale(whole ? 0 : Math.max(2, r.scale()), RoundingMode.HALF_UP).toPlainString(); int dot = s.indexOf('.'); String i = dot < 0 ? s : s.substring(0, dot), d = dot < 0 ? "" : "," + s.substring(dot + 1);
        return (r.signum() < 0 ? cash ? "menos " : "-" : "") + (cash ? "R$ " : "") + i.replaceAll("(?<=\\d)(?=(?:\\d{3})+$)", ".") + (cash && d.isEmpty() ? ",00" : d);
    }
    /** @param way 1: the next one, 0 or later; -1: the last one. Only used when the year was not said. */
    private static LocalDate date(String t, LocalDate from, int way) {
        String s = t.replace("primeiro", "1").replaceFirst("^dia ", ""); if (s.equals("hoje")) return from; if (s.equals("amanha")) return from.plusDays(1); if (s.equals("natal")) s = "25/12"; if (s.equals("ano novo")) s = "1/1"; if (s.matches("fi\\w+ d[eo] ano")) s = "31/12"; if (s.matches("fi\\w+ d[eo] mes")) return from.withDayOfMonth(from.lengthOfMonth());
        String[] p = s.split("/| de "); int day = Integer.parseInt(p[0]);
        if (p.length == 1) { if (day < 1 || day > 31) throw new DateTimeException("dia"); LocalDate m = from.withDayOfMonth(1); for (int i = 0; i < 4; i++, m = m.plusMonths(way)) if (day <= m.lengthOfMonth()) { LocalDate d = m.withDayOfMonth(day); if (way > 0 ? !d.isBefore(from) : !d.isAfter(from)) return d; } throw new DateTimeException("dia"); }
        int month = p[1].matches("\\d+") ? Integer.parseInt(p[1]) : MONTHS.indexOf(p[1]) + 1; if (p.length > 2) return LocalDate.of(Integer.parseInt(p[2]), month, day);
        LocalDate.of(2028, month, day); for (int i = 0; i < 9; i++) try { LocalDate d = LocalDate.of(from.getYear() + way * i, month, day); if (way > 0 ? !d.isBefore(from) : !d.isAfter(from)) return d; } catch (DateTimeException e) { /* 29 February waits for its year */ } throw new DateTimeException("data");
    }
    private static String days(long k) { return show(new BigDecimal(k), false) + (k == 1 ? " dia" : " dias"); }
    private static final String[] MONTH = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"}, WEEK = {"segunda", "terça", "quarta", "quinta", "sexta", "sábado", "domingo"};
    private static String full(LocalDate d) { return (d.getDayOfMonth() == 1 ? "1º" : String.valueOf(d.getDayOfMonth())) + " de " + MONTH[d.getMonthValue() - 1] + " de " + d.getYear() + " (" + WEEK[d.getDayOfWeek().getValue() - 1] + ")"; }

    private static final Map<String,Integer> W = new HashMap<>();
    static { String[] u = "zero um dois tres quatro cinco seis sete oito nove dez onze doze treze quatorze quinze dezesseis dezessete dezoito dezenove".split(" "); for (int i = 0; i < u.length; i++) W.put(u[i], i); W.put("uma", 1); W.put("duas", 2); W.put("catorze", 14); String[] t = "vinte trinta quarenta cinquenta sessenta setenta oitenta noventa".split(" "); for (int i = 0; i < t.length; i++) W.put(t[i], 20 + 10 * i); String[] c = "cento duzentos trezentos quatrocentos quinhentos seiscentos setecentos oitocentos novecentos".split(" "); for (int i = 0; i < c.length; i++) W.put(c[i], 100 * (i + 1)); W.put("cem", 100); }
    private static final String WN = "(?:" + String.join("|", W.keySet()) + ")";
    private static final Pattern SPOKEN = Pattern.compile("\\b" + WN + "(?: e " + WN + ")*(?: mil(?: e? ?" + WN + "(?: e " + WN + ")*)?)?\\b|\\bmil(?: e? ?" + WN + "(?: e " + WN + ")*)?\\b");
    /** "quarenta e oito vezes doze" → "48 vezes 12". Words that do not make one number ("dois e três") stay as they are. */
    private static String words(String f) { Matcher m = SPOKEN.matcher(f); StringBuilder o = new StringBuilder(); int at = 0; while (m.find()) { if (m.start() > 1 && Character.isDigit(f.charAt(m.start() - 2)) && m.group().startsWith("mil")) continue; int v = value(m.group()); if (v < 0) continue; o.append(f, at, m.start()).append(v); at = m.end(); } return o.append(f.substring(at)).toString(); }
    private static int value(String w) {
        int k = (" " + w + " ").indexOf(" mil "); if (k >= 0) { String a = w.substring(0, Math.max(0, k - 1)).trim(), b = w.substring(Math.min(w.length(), k + 3)).trim().replaceFirst("^e ", ""); int x = a.isEmpty() ? 1 : value(a), y = b.isEmpty() ? 0 : value(b); return x < 1 || y < 0 ? -1 : x * 1000 + y; }
        int v = 0, floor = 1000; for (String p : w.split(" e ")) { Integer n = W.get(p.trim()); if (n == null) return -1; int size = n >= 100 ? 100 : n >= 20 ? 10 : 1; if (size >= floor || v > 0 && n == 0 || n == 100 && v == 0 && w.startsWith("cem ")) return -1; v += n; floor = size; if (n >= 10 && n < 20) floor = 1; } return v;
    }
}
