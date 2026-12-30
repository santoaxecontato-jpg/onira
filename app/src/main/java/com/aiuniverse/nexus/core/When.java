package com.aiuniverse.nexus.core;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the day, the time and the reminder in a sentence and hands back what is left of it. */
final class When {
    String date = "", time = "", rest; int remind = -1; boolean relative;

    private static final String[] MONTHS = {"janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro"};
    private static final Pattern REMIND = Pattern.compile("[, ]*\\b(?:e |com )?(?:(?:me )?(?:lembr\\w+|avis\\w+)|(?:(?:configur|coloc|coloqu|cri|adicion|ponh|poe)\\w* )?(?:um |o )?(?:lembrete|aviso|alerta))(?: (?:de|em|com|para|pra|disso|dele|dela))*(?: (\\d{1,3}) ?(minutos?|min|horas?|h|dias?)(?: antes| de antecedencia)?| (?:antes|na hora))?$");
    private static final Pattern DATE = Pattern.compile("[, ]*\\b(?:(?:para |pra |na |no |em |de |do |da |n?esta |n?essa |ness[ea] )*(?:(depois de amanha)|(amanha)|(hoje)|(?:(?:proxim[ao]|que vem) )?(segunda|terca|quarta|quinta|sexta|sabado|domingo)(?:[- ]feira)?(?: que vem| proxim[ao])?|(?:dia )?(\\d{1,2})(?:/| de )(\\d{1,2}|" + String.join("|", MONTHS) + ")(?:(?:/| de )(\\d{4}|\\d{2}(?!\\d|:|h)))?|dia (\\d{1,2})(?![\\d:/h])))\\b");
    private static final Pattern TIME = Pattern.compile("[, ]*\\b(?:(?:para |pra )?(?:as|a|das|pelas) (\\d{1,2})(?:(?::|h)(\\d{2})|h\\b| horas?\\b|(?=\\s|,|$))|(\\d{1,2})(?::|h)(\\d{2})\\b|(\\d{1,2}) ?(?:h|horas?)\\b)(?: em ponto)?(?: (?:da |de )?(manha|tarde|noite|madrugada)\\b)?");

    private static final Pattern REMIND_AT = Pattern.compile("[, ]*\\b(?:e )?(?:me )?(?:lembr|avis)\\w+ (?:as|a) ([01]?\\d|2[0-3])(?:[:h]([0-5]\\d)|h| horas)?$");
    When(String s, LocalDateTime now) {
        Matcher at = REMIND_AT.matcher(Text.fold(s)); String when = "";
        if (at.find() && TIME.matcher(Text.fold(s.substring(0, at.start()))).find()) { when = String.format("%02d:%s", Integer.parseInt(at.group(1)), at.group(2) == null ? "00" : at.group(2)); s = s.substring(0, at.start()); }
        s = Text.swap(s, "\\bmeia hora\\b", "30 minutos");
        rest = s; Matcher m = REMIND.matcher(Text.fold(rest));
        if (m.find()) { remind = m.group(1) == null ? 30 : Integer.parseInt(m.group(1)) * (m.group(2).startsWith("h") ? 60 : m.group(2).startsWith("d") ? 1440 : 1); if (m.group().endsWith("na hora")) remind = 0; rest = cut(rest, m); }
        String f = Text.fold(rest); m = DATE.matcher(f); LocalDate d = null, t = now.toLocalDate();
        while (d == null && m.find()) {
            if (m.group(1) != null) d = t.plusDays(2); else if (m.group(2) != null) d = t.plusDays(1); else if (m.group(3) != null) d = t;
            else if (m.group(4) != null) { int k = java.util.Arrays.asList("segunda","terca","quarta","quinta","sexta","sabado","domingo").indexOf(m.group(4)) + 1; int gap = (k - t.getDayOfWeek().getValue() + 7) % 7; d = t.plusDays(gap == 0 ? 7 : gap); }
            else try {
                if (m.group(5) != null) { int mo = m.group(6).matches("\\d+") ? Integer.parseInt(m.group(6)) : java.util.Arrays.asList(MONTHS).indexOf(m.group(6)) + 1, y = m.group(7) == null ? t.getYear() : Integer.parseInt(m.group(7)) % 2000 + 2000; d = LocalDate.of(y, mo, Integer.parseInt(m.group(5))); if (m.group(7) == null && d.isBefore(t)) d = d.plusYears(1); }
                else { int day = Integer.parseInt(m.group(8)); d = t.withDayOfMonth(1); for (int i = 0; i < 4; i++, d = d.plusMonths(1)) if (day <= d.lengthOfMonth() && !d.withDayOfMonth(day).isBefore(t)) break; d = d.withDayOfMonth(day); }
            } catch (java.time.DateTimeException e) { d = null; continue; }
            relative = m.group(5) == null || m.group(7) == null; rest = cut(rest, m);
        }
        if (d != null) date = d.toString();
        m = TIME.matcher(Text.fold(rest));
        if (m.find()) {
            String h = m.group(1) != null ? m.group(1) : m.group(3) != null ? m.group(3) : m.group(5), mi = m.group(2) != null ? m.group(2) : m.group(4); int hh = Integer.parseInt(h); String p = m.group(6);
            if (p != null && (p.equals("tarde") || p.equals("noite")) && hh < 12) hh += 12;
            if (hh < 24 && (mi == null || Integer.parseInt(mi) < 60)) { time = String.format("%02d:%s", hh, mi == null ? "00" : mi); rest = cut(rest, m); }
        }
        if (!when.isEmpty() && !time.isEmpty()) { int gap = (Integer.parseInt(time.substring(0, 2)) - Integer.parseInt(when.substring(0, 2))) * 60 + Integer.parseInt(time.substring(3)) - Integer.parseInt(when.substring(3)); if (gap >= 0) remind = gap; }
        rest = rest.replaceAll("\\s+", " ").replaceAll("^[\\s,:.-]+|[\\s,:.-]+$", "");
    }
    private static String cut(String s, Matcher m) { return (s.substring(0, m.start()) + " " + s.substring(m.end())).trim(); }
    static boolean weekend(LocalDate d) { return d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY; }
}
