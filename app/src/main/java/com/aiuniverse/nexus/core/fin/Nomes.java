package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Text;

/** When two written names may be the same person. It only suggests; with two candidates the person is asked. */
final class Nomes {
    private Nomes() {}
    static String key(String s) { return Text.key(s == null ? "" : s).replaceAll("\\b(?:seu|sr|sra|dona|senhor|senhora|cliente|fornecedora?|da|de|do|das|dos|ltda|me|eireli|sa)\\b", " ").replaceAll("\\s+", " ").trim(); }
    /** 2 the same, 1 alike, 0 different. Takes keys made by {@link #key}. */
    static int like(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0; if (a.equals(b)) return 2;
        String[] x = a.split(" "), y = b.split(" "); String[] small = x.length <= y.length ? x : y, big = small == x ? y : x;
        for (String w : small) { boolean found = false; for (String z : big) found |= word(w, z); if (!found) return 0; }
        return 1;
    }
    private static boolean word(String a, String b) { if (a.equals(b)) return true; int n = Math.min(a.length(), b.length()); return n >= 4 && Text.distance(a, b, 1) <= 1; }
    /** A name of the list appears inside a longer text, like the description of a bank line. */
    static boolean inside(String nameKey, String text) { if (nameKey.isEmpty()) return false; String t = " " + Text.key(text) + " "; for (String w : nameKey.split(" ")) if (w.length() >= 4 && t.contains(" " + w)) return true; return false; }
}
