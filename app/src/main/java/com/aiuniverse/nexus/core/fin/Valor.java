package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Text;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Money in centavos, spoken numbers and dates in Portuguese. No rounding outside this file and Das. */
final class Valor {
    private Valor() {}
    static final String NUM = "(?:\\d{1,3}(?:\\.\\d{3})+(?:,\\d{1,2})?(?!\\d)|\\d+(?:[.,]\\d{1,2})?(?!\\d))";
    static final long MAX = 100_000_000_000L; // one billion reais: above this it is a typing mistake

    /** "1.250,90", "1250.9", "R$ 1.200", "-35,90" → centavos; null when it is not money. */
    static Long cents(String s) {
        if (s == null) return null; String t = s.replaceAll("(?i)r\\$|reais|real|\\s|\\u00a0|\\+", ""); if (t.isEmpty()) return null;
        boolean neg = t.startsWith("-") || t.startsWith("−") || t.endsWith("-") || t.startsWith("(") && t.endsWith(")"); t = t.replaceAll("[-−()]", "");
        int c = t.lastIndexOf(','), p = t.lastIndexOf('.'); if (c > p) t = t.replace(".", "").replace(',', '.'); else if (p > c && c >= 0) t = t.replace(",", ""); else if (p >= 0 && t.matches("\\d{1,3}(\\.\\d{3})+")) t = t.replace(".", "");
        if (!t.matches("\\d{1,12}(\\.\\d*)?")) return null; long v = new BigDecimal(t).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue(); return v > MAX ? null : neg ? -v : v;
    }
    static String money(long c) { long a = Math.abs(c); String i = String.valueOf(a / 100).replaceAll("(?<=\\d)(?=(?:\\d{3})+$)", "."); return (c < 0 ? "-" : "") + "R$ " + i + "," + (a % 100 < 10 ? "0" : "") + a % 100; }
    /** Parts of a total by weight; the last one takes what the rounding leaves, so the cents always close. */
    static long[] split(long total, long... weight) {
        long all = 0; for (long w : weight) all += w; long[] out = new long[weight.length]; long used = 0;
        for (int i = 0; i < weight.length - 1; i++) { out[i] = BigDecimal.valueOf(total).multiply(BigDecimal.valueOf(weight[i])).divide(BigDecimal.valueOf(all), 0, RoundingMode.DOWN).longValue(); used += out[i]; }
        out[weight.length - 1] = total - used; return out;
    }

    private static final Map<String,Integer> W = new HashMap<>();
    static {
        String[] u = "zero um dois tres quatro cinco seis sete oito nove dez onze doze treze quatorze quinze dezesseis dezessete dezoito dezenove".split(" "); for (int i = 0; i < u.length; i++) W.put(u[i], i); W.put("uma", 1); W.put("duas", 2); W.put("catorze", 14);
        String[] t = "vinte trinta quarenta cinquenta sessenta setenta oitenta noventa".split(" "); for (int i = 0; i < t.length; i++) W.put(t[i], 20 + 10 * i);
        String[] h = "cento duzentos trezentos quatrocentos quinhentos seiscentos setecentos oitocentos novecentos".split(" "); for (int i = 0; i < h.length; i++) { W.put(h[i], 100 * (i + 1)); if (i > 0) W.put(h[i].substring(0, h[i].length() - 2) + "as", 100 * (i + 1)); } W.put("cem", 100);
    }
    private static final Pattern WORD = Pattern.compile("[a-z]+");
    /** Spoken values become digits, keeping the rest as said: "mil e duzentos" → "1200", "cem reais" → "100 reais", "quarenta por cento" → "40%". */
    static String digits(String s) {
        String f = Text.fold(s); Matcher m = WORD.matcher(f); List<int[]> w = new ArrayList<>(); while (m.find()) w.add(new int[]{m.start(), m.end()});
        StringBuilder out = new StringBuilder(); int copied = 0;
        for (int i = 0; i < w.size(); i++) {
            String first = f.substring(w.get(i)[0], w.get(i)[1]); if (!W.containsKey(first) && !first.equals("mil") || first.equals("cento") && f.substring(0, w.get(i)[0]).endsWith("por ") || first.equals("mil") && f.substring(0, w.get(i)[0]).matches("(?s).*\\d ?")) continue;
            long total = 0, group = 0; int j = i, last = i, words = 0;
            for (; j < w.size(); j++) {
                if (j > i && !f.substring(w.get(j - 1)[1], w.get(j)[0]).matches(" +")) break;
                String x = f.substring(w.get(j)[0], w.get(j)[1]);
                if (x.equals("e") && j > i && j + 1 < w.size() && fits(group, f.substring(w.get(j + 1)[0], w.get(j + 1)[1]), total)) continue;
                if (x.equals("mil") && total == 0) total = Math.max(1, group) * 1000; else if (W.containsKey(x) && (words == 0 || fits(group, x, total) && (f.substring(w.get(j - 1)[0], w.get(j - 1)[1]).equals("e") || f.substring(w.get(j - 1)[0], w.get(j - 1)[1]).equals("mil")))) { group += W.get(x); last = j; words++; continue; } else break;
                group = 0; last = j; words++;
            }
            long v = total + group; String after = f.substring(w.get(last)[1]);
            // "Três Testes" is a town, not a number.
            if (i > 0 && Character.isUpperCase(s.charAt(w.get(i)[0])) && last + 1 < w.size() && Character.isUpperCase(s.charAt(w.get(last + 1)[0])) && !after.matches("(?s) (?:reais|real|conto|mil\\b).*")) continue;
            if (words == 1 && (first.equals("um") || first.equals("uma")) && !after.matches("(?s) (?:reais|real|conto|mil\\b|por ?cento|milhao).*")) continue;
            out.append(s, copied, w.get(i)[0]).append(v); copied = w.get(last)[1]; i = last;
        }
        String r = out.append(s.substring(copied)).toString();
        r = sub(r, "(\\d+(?:,\\d+)?) mil(?:(?: e)? (\\d{1,3})(?![\\d,.%]| dias| vezes))?\\b", x -> { BigDecimal b = new BigDecimal(x.group(1).replace(',', '.')).movePointRight(3); if (x.group(2) != null) b = b.add(new BigDecimal(x.group(2))); return b.stripTrailingZeros().toPlainString(); });
        r = sub(r, "(\\d+(?:,\\d+)?) milh(?:ao|oes)\\b(?: de(?= reais))?", x -> new BigDecimal(x.group(1).replace(',', '.')).movePointRight(6).stripTrailingZeros().toPlainString());
        r = sub(r, "(\\d) ?(?:por ?cento|porcento)\\b", x -> x.group(1) + "%");
        r = sub(r, "\\br\\$ ?(" + NUM + ")", x -> x.group(1) + " reais");
        r = sub(r, "(\\d) ?(?:r\\$|contos?\\b|pilas?\\b|paus?\\b|real\\b|reais\\b)", x -> x.group(1) + " reais");
        r = sub(r, "(" + NUM + ") reais e (\\d{1,2}) centavos", x -> x.group(1) + "," + (x.group(2).length() == 1 ? "0" : "") + x.group(2) + " reais");
        return sub(r, "(" + NUM + ") reais e (meio|cinquenta)\\b(?! ?(?:%|por|reais))", x -> x.group(1) + ",50 reais");
    }
    private static boolean fits(long group, String next, long total) { Integer n = W.get(next); if (n == null) return false; if (group == 0) return true; if (group % 100 == 0) return n < 100; return group % 100 >= 20 && group % 10 == 0 && n < 10; }
    private interface Rep { String of(Matcher m); }
    /** Replaces in the original what the pattern finds in the folded text. */
    private static String sub(String s, String rule, Rep with) {
        Matcher m = Pattern.compile(rule).matcher(Text.fold(s)); StringBuilder o = new StringBuilder(); int at = 0; while (m.find()) { o.append(s, at, m.start()).append(with.of(m)); at = m.end(); } return o.append(s.substring(at)).toString();
    }

    /* ---- dates ---- */
    static final String[] MONTHS = {"janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro"};
    static final String[] MONTH_NAMES = {"janeiro","fevereiro","março","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro"};
    private static final String WEEK = "segunda|terca|quarta|quinta|sexta|sabado|domingo";
    /** A date said as when something is due. */
    static final Pattern DUE = Pattern.compile("\\b(?:daqui (?:a |ha )?(\\d{1,3}) ?(dias?|semanas?|mes(?:es)?)|(?:em|pra|para|com|dentro de) (\\d{1,3}) (dias?|semanas?|mes(?:es)?)|(\\d{1,3}) (dias)|(depois de amanha)|(amanha)|(semana que vem|proxima semana)|(mes que vem|proximo mes)|dia (\\d{1,2})(?:(?:/| de )(\\d{1,2}|" + String.join("|", MONTHS) + ")(?:(?:/| de )(\\d{4}))?)?( do (?:mes que vem|proximo mes))?|(?:proxim[ao] )?(" + WEEK + ")(?:-feira| feira)?(?: que vem)?)\\b");
    /** Date of a match of {@link #DUE}; null when the calendar has no such day. */
    static LocalDate due(Matcher m, LocalDate today) {
        try {
            for (int g = 1; g <= 5; g += 2) if (m.group(g) != null) { int n = Integer.parseInt(m.group(g)); String u = m.group(g + 1); return u.startsWith("dia") ? today.plusDays(n) : u.startsWith("sem") ? today.plusWeeks(n) : today.plusMonths(n); }
            if (m.group(7) != null) return today.plusDays(2); if (m.group(8) != null) return today.plusDays(1); if (m.group(9) != null) return today.plusWeeks(1); if (m.group(10) != null) return today.plusMonths(1);
            if (m.group(11) != null) { int d = Integer.parseInt(m.group(11)); if (m.group(12) != null) { int mo = m.group(12).matches("\\d+") ? Integer.parseInt(m.group(12)) : java.util.Arrays.asList(MONTHS).indexOf(m.group(12)) + 1; LocalDate x = LocalDate.of(m.group(13) == null ? today.getYear() : Integer.parseInt(m.group(13)), mo, d); return m.group(13) == null && x.isBefore(today) ? x.plusYears(1) : x; }
                if (d < 1 || d > 31) return null; if (m.group(14) != null) return onDay(today.plusMonths(1), d); LocalDate x = onDay(today, d); return x.isBefore(today) ? onDay(today.plusMonths(1), d) : x; }
            int k = java.util.Arrays.asList(WEEK.split("\\|")).indexOf(m.group(15)) + 1, gap = (k - today.getDayOfWeek().getValue() + 7) % 7; return today.plusDays(gap == 0 ? 7 : gap);
        } catch (DateTimeException | NumberFormatException e) { return null; }
    }
    /** Day {@code d} of that month, or its last day when the month is shorter. */
    static LocalDate onDay(LocalDate month, int d) { return month.withDayOfMonth(Math.min(d, month.lengthOfMonth())); }
    static LocalDate iso(String s) { try { return s == null || s.length() != 10 ? null : LocalDate.parse(s); } catch (DateTimeException e) { return null; } }
    static String br(String iso) { return iso == null || iso.length() != 10 ? "" : iso.substring(8) + "/" + iso.substring(5, 7); }
}
