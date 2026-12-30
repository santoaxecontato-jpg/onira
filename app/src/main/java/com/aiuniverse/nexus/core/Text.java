package com.aiuniverse.nexus.core;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Portuguese text helpers. {@link #fold} keeps the length, so a match on the folded text can be cut from the original words. */
public final class Text {
    private Text() {}
    private static final Map<String,Pattern> CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    /** Each rule is compiled once; on the tablet compiling costs more than matching. Only for fixed rules, never for text that came from outside. */
    static Pattern re(String rule) { Pattern p = CACHE.get(rule); if (p == null) CACHE.put(rule, p = Pattern.compile(rule)); return p; }
    static boolean is(String s, String rule) { return re(rule).matcher(s).matches(); }

    /** Lower case without accents, one char for one char. */
    public static String fold(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 128) { b.append(Character.toLowerCase(c)); continue; }
            String d = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).toLowerCase(Locale.ROOT);
            b.append(d.isEmpty() ? c : d.charAt(0));
        }
        return b.toString();
    }
    /** One line, single spaces, composed accents. */
    public static String tidy(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFC).replaceAll("[“”\"«»]", "\"").replaceAll("\\s+", " ").trim();
    }
    /** Key for comparing sentences: folded, without punctuation. */
    public static String key(String s) { return fold(tidy(s)).replaceAll("[^a-z0-9%:/ ]+", " ").replaceAll("\\s+", " ").trim(); }

    /** Edits between two words, a swap of neighbours counting as one. Gives up above {@code max}. */
    public static int distance(String a, String b, int max) {
        int n = a.length(), m = b.length(); if (Math.abs(n - m) > max) return max + 1;
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) for (int j = 1; j <= m; j++) {
            int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
            d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + c);
            if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
        }
        return d[n][m];
    }

    private static final Map<String,Integer> NUM = new HashMap<>();
    static {
        String[] u = {"zero","um","dois","tres","quatro","cinco","seis","sete","oito","nove","dez","onze","doze","treze","quatorze","quinze","dezesseis","dezessete","dezoito","dezenove"};
        for (int i = 0; i < u.length; i++) NUM.put(u[i], i);
        NUM.put("uma", 1); NUM.put("duas", 2); NUM.put("catorze", 14);
        String[] t = {"vinte","trinta","quarenta","cinquenta","sessenta","setenta","oitenta","noventa"};
        for (int i = 0; i < t.length; i++) NUM.put(t[i], 20 + i * 10);
        NUM.put("cem", 100); NUM.put("cento", 100);
    }
    private static final String NW = "(?:" + String.join("|", NUM.keySet()) + ")";
    private static final Pattern NUMBER = Pattern.compile("\\b(" + NW + "(?: e " + NW + "){0,2})\\b");
    private static final Pattern UNIT_AFTER = Pattern.compile("^ ?(?:%|por ?cento|porcento|minutos?|min\\b|horas?|h\\b|segundos?|da manha|da tarde|da noite|e meia|em ponto)");
    private static final Pattern NAME_BEFORE = Pattern.compile("(?:volume|brilho|som|as|dia)(?: em| para| pra| a| no)? $");
    private static final Pattern PREP_BEFORE = Pattern.compile("(?:\\bem|para|pra) $");
    private static final Pattern END_AFTER = Pattern.compile("^(?:\\s*$|\\s*[,;.!?]| e )");

    /** Number words become digits only where a number is expected, so "reunião dos três sócios" stays as it was said. */
    public static String numbers(String s) {
        String f = fold(s); Matcher m = NUMBER.matcher(f); StringBuilder o = new StringBuilder(); int at = 0;
        while (m.find()) {
            String before = f.substring(0, m.start()), after = f.substring(m.end()), w = m.group(1);
            boolean one = w.equals("um") || w.equals("uma"), unit = UNIT_AFTER.matcher(after).find();
            if (!(unit || !one && (NAME_BEFORE.matcher(before).find() || PREP_BEFORE.matcher(before).find() && END_AFTER.matcher(after).find()))) continue;
            String v = value(w.split(" e "), before); if (v == null) continue;
            o.append(s, at, m.start()).append(v); at = m.end();
        }
        String r = o.append(s.substring(at)).toString();
        r = swap(r, "(\\d) ?(?:por ?cento|porcento)\\b", "$1%");
        r = swap(r, "\\bao? ?meio[ -]dia e meia\\b|\\bmeio[ -]dia e meia\\b", "às 12:30"); r = swap(r, "\\bao meio[ -]dia\\b", "às 12:00"); r = swap(r, "\\b(?:a|à) meia[ -]noite\\b", "às 00:00");
        r = swap(r, "\\b(\\d{1,2})(?: horas| h|h)? e meia\\b", "$1:30");
        r = swap(r, "\\b(as|às) (\\d{1,2})(?: horas)? e (\\d{2})\\b", "$1 $2:$3");
        return r;
    }
    private static String value(String[] p, String before) {
        int a = NUM.get(p[0]);
        if (p.length == 1) return String.valueOf(a);
        int b = NUM.get(p[1]);
        if (a >= 20 && a < 100 && b > 0 && b < 10 && p.length == 2) return String.valueOf(a + b);
        if (a == 100) { int c = p.length == 3 ? b + NUM.get(p[2]) : b; return c < 100 ? String.valueOf(100 + c) : null; }
        if (a < 24 && b >= 10 && p.length == 2 && before.matches("(?s).*\\bas $")) return a + ":" + b; // "às sete e quinze"
        return null;
    }
    /** Replace on the original using a pattern written for folded text. */
    static String swap(String s, String folded, String with) {
        Matcher m = Pattern.compile(folded).matcher(fold(s)); StringBuilder o = new StringBuilder(); int at = 0;
        while (m.find()) {
            String w = with; for (int g = 1; g <= m.groupCount(); g++) w = w.replace("$" + g, m.start(g) < 0 ? "" : s.substring(m.start(g), m.end(g)));
            o.append(s, at, m.start()).append(w); at = m.end();
        }
        return o.append(s.substring(at)).toString();
    }
}
