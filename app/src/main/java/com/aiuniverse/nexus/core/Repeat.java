package com.aiuniverse.nexus.core;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** When a scheduled action repeats. Saved values: once, daily, weekdays (as always), week:1,4 (1 = Monday) and month:5,20.
 *  Words nobody understands give "", never "every day". */
public final class Repeat {
    private Repeat() {}
    private static final List<String> DAYS = Arrays.asList("segunda", "terca", "quarta", "quinta", "sexta", "sabado", "domingo");
    private static final String[] SAY = {"segunda", "terça", "quarta", "quinta", "sexta", "sábado", "domingo"};
    private static final String DAY = "(?:(?:segunda|terca|quarta|quinta|sexta)s?(?:[- ]feiras?)?|sabados?|domingos?)", JOIN = "(?:\\s*,\\s*(?:e )?|\\s+e\\s+)", ART = "(?:(?:tod[oa]s? )?(?:as |os |a |o )?|n?[ao]s |aos )";
    /** Folded words, without spaces around, that mean a repetition. Used to find it inside a sentence too. */
    static final String SOME = DAY + "(?:" + JOIN + ART + DAY + ")*", WEEK = "(?:toda semana,? (?:n[ao] |de |as |aos )?|tod[oa]s? (?:as |os )?|n?as |[na]?os )" + DAY + "(?:" + JOIN + ART + DAY + ")*",
        WEEKEND = "(?:(?:tod[oa]s? (?:os )?|nos |aos |no )?(?:fins|fim|finais|final) de semana)",
        MONTH = "(?:(?:todo|cada) (?:mes,? )?(?:no )?dia \\d{1,2}(?:" + JOIN + "(?:dia )?\\d{1,2})*(?: d[oe] (?:cada )?mes)?|(?:todo mes,? )?(?:no |todo )?(?:dias? )\\d{1,2}(?:" + JOIN + "(?:dia )?\\d{1,2})* de (?:cada|todo) mes|(?:todo mes,? )(?:no )?dias? \\d{1,2}(?:" + JOIN + "\\d{1,2})*|(?:todo|no) ultimo dia d[oe] (?:cada )?mes)",
        DAILY = "(?:todo(?:s os)? dias?|diariamente|diario|toda (?:manha|noite|tarde)|cada dia)", WORKDAYS = "(?:(?:todos os |nos |em )?dias? ute(?:is|l)|todo dia util|(?:de )?segunda(?:-feira)? a sexta(?:-feira)?)";

    /** The saved value for these words, for a saved value itself, or "" when they are not understood. */
    public static String parse(String words) {
        String w = Text.fold(Text.tidy(words)).replaceAll("^[\\s,]+|[\\s,.]+$", "");
        if (Text.is(w, "once|daily|weekdays")) return w;
        if (Text.is(w, "(?:week|month):[\\d, ]+")) return list(w.substring(0, w.indexOf(':') + 1), w.substring(w.indexOf(':') + 1));
        if (Text.is(w, "(?:so )?(?:uma|1) (?:so )?vez|nao repetir|nunca|sem repeticao")) return "once";
        if (Text.is(w, DAILY)) return "daily";
        if (Text.is(w, WORKDAYS)) return "weekdays";
        if (Text.is(w, WEEKEND)) return "week:6,7";
        if (Text.is(w, "(?:mensal(?:mente)?|todo mes),? (?:no )?dias? \\d{1,2}|" + MONTH)) return Text.is(w, ".*\\bultimo dia\\b.*") ? "month:31" : list("month:", w.replaceAll("\\D+", ","));
        if (Text.is(w, "(?:semanal(?:mente)?,? (?:n?[ao]s? |de )?)?" + DAY + "|" + WEEK + "|" + DAY + "(?:" + JOIN + ART + DAY + ")+")) {
            StringBuilder b = new StringBuilder(); Matcher m = Text.re("segunda|terca|quarta|quinta|sexta|sabado|domingo").matcher(w); while (m.find()) b.append(DAYS.indexOf(m.group()) + 1).append(','); return list("week:", b.toString()); }
        return "";
    }
    private static String list(String kind, String numbers) {
        int max = kind.equals("week:") ? 7 : 31; TreeSet<Integer> n = new TreeSet<>();
        for (String x : numbers.split("[, ]+")) if (!x.isEmpty()) { if (x.length() > 2) return ""; int v = Integer.parseInt(x); if (v < 1 || v > max) return ""; n.add(v); }
        if (n.isEmpty()) return ""; if (kind.equals("week:") && n.size() == 7) return "daily"; if (n.toString().equals("[1, 2, 3, 4, 5]") && kind.equals("week:")) return "weekdays";
        StringBuilder b = new StringBuilder(kind); for (int v : n) b.append(b.length() == kind.length() ? "" : ",").append(v); return b.toString();
    }
    private static TreeSet<Integer> numbers(String value) { TreeSet<Integer> n = new TreeSet<>(); for (String x : value.substring(value.indexOf(':') + 1).split(",")) n.add(Integer.parseInt(x)); return n; }
    /** Does it happen on this day? A month without the day uses its last day. */
    static boolean on(String value, String date, LocalDate d) {
        if (value.equals("once")) return d.toString().equals(date); if (value.equals("daily")) return true; if (value.equals("weekdays")) return !When.weekend(d);
        if (value.startsWith("week:")) return numbers(value).contains(d.getDayOfWeek().getValue());
        if (value.startsWith("month:")) { for (int n : numbers(value)) if (Math.min(n, d.lengthOfMonth()) == d.getDayOfMonth()) return true; }
        return false;
    }
    /** First moment after this one, or null when there is none. */
    public static LocalDateTime next(String value, String date, String time, LocalDateTime after) {
        String v = parse(value); if (v.isEmpty()) return null; LocalTime t;
        try { t = LocalTime.parse(time); if (v.equals("once")) { LocalDateTime x = LocalDate.parse(date).atTime(t); return x.isAfter(after) ? x : null; } } catch (java.time.DateTimeException e) { return null; }
        LocalDate d = after.toLocalDate(); for (int i = 0; i < 40; i++, d = d.plusDays(1)) if (on(v, date, d) && d.atTime(t).isAfter(after)) return d.atTime(t);
        return null;
    }
    /** "toda segunda e quinta". Reading these words again gives the same value. */
    public static String words(String value) {
        String v = parse(value); if (v.equals("once")) return "uma vez"; if (v.equals("daily")) return "todo dia"; if (v.equals("weekdays")) return "dias úteis"; if (v.equals("week:6,7")) return "fins de semana";
        if (v.startsWith("week:")) { List<String> l = new ArrayList<>(); int first = 0; for (int n : numbers(v)) { if (first == 0) first = n; l.add(SAY[n - 1]); } return (first > 5 ? "todo " : "toda ") + and(l); }
        if (v.startsWith("month:")) { List<String> l = new ArrayList<>(); for (int n : numbers(v)) l.add(String.valueOf(n)); return l.size() == 1 ? "todo dia " + l.get(0) + " do mês" : "todo dia " + and(l) + " do mês"; }
        return "repetição desconhecida";
    }
    /** What the person should know before saying yes. */
    public static String note(String value) { String v = parse(value); if (!v.startsWith("month:") || numbers(v).last() < 29) return ""; return " Em mês sem o dia " + numbers(v).last() + ", uso o último dia do mês."; }
    static String and(List<String> l) { return l.size() < 2 ? String.join("", l) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1); }
    /** "09:30" → "9h30", for the ear. */
    static String hour(String time) { Matcher m = Pattern.compile("(\\d{1,2}):(\\d{2})").matcher(time); return m.matches() ? Integer.parseInt(m.group(1)) + "h" + (m.group(2).equals("00") ? "" : m.group(2)) : time; }
}
