package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Text;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The universal business library, read from text files. It holds no company data, so it can be revised, sold or updated apart. */
public final class Shelf {
    /** One entry: its fields, and the lines that repeat (causa). */
    public static final class Card { public final String id; public final Map<String,String> f = new LinkedHashMap<>(); public final List<String[]> causes = new ArrayList<>(); Card(String i) { id = i; }
        public String get(String k) { return f.getOrDefault(k, ""); } public List<String> list(String k) { return split(get(k), k.equals("pergunta") || k.equals("risco") || k.equals("causas") || k.equals("melhora") || k.equals("investiga") ? ";" : ","); } }
    static List<String> split(String s, String by) { List<String> l = new ArrayList<>(); for (String x : s.split(by)) if (!x.trim().isEmpty()) l.add(x.trim()); return l; }

    public final Map<String,Card> indicators, problems, segments; /** key → {key, name, unit, where, days} */ public final Map<String,String[]> data; public final List<String[]> methods, processes, strategies, links, sources;
    private static Shelf one;
    /** Read once and kept: the files are small and never change while the app runs. */
    public static synchronized Shelf get() { if (one == null) one = new Shelf(); return one; }
    private Shelf() { indicators = cards("indicadores"); problems = cards("problemas"); segments = cards("segmentos"); data = new LinkedHashMap<>(); for (String[] r : rows("dados", 5)) data.put(r[0], r); methods = rows("metodos", 7); processes = rows("processos", 6); strategies = rows("estrategias", 8); links = rows("integracoes", 8); sources = rows("fontes", 5); }
    private static String text(String n) { try (InputStream in = Shelf.class.getResourceAsStream("/onira/negocios/" + n + ".txt")) { if (in == null) throw new IllegalStateException("Falta a biblioteca " + n); java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); byte[] x = new byte[8192]; int k; while ((k = in.read(x)) > 0) b.write(x, 0, k); return new String(b.toByteArray(), StandardCharsets.UTF_8); } catch (java.io.IOException e) { throw new IllegalStateException(e); } }
    private static List<String[]> rows(String n, int cols) { List<String[]> l = new ArrayList<>(); for (String s : text(n).split("\n")) { if (s.trim().isEmpty() || s.startsWith("#")) continue; String[] c = s.split("\\s*\\|\\s*", -1); if (c.length < cols) throw new IllegalStateException(n + ": linha incompleta: " + s); c[0] = c[0].trim(); l.add(c); } return l; }
    private static Map<String,Card> cards(String n) { Map<String,Card> m = new LinkedHashMap<>(); Card c = null; for (String s : text(n).split("\n")) { if (s.trim().isEmpty() || s.startsWith("#")) continue; if (s.startsWith("@")) { c = new Card(s.substring(1).trim()); if (m.put(c.id, c) != null) throw new IllegalStateException("Repetido: " + c.id); continue; } int i = s.indexOf(':'); String k = s.substring(0, i).trim(), v = s.substring(i + 1).trim(); if (k.equals("causa")) { String[] p = v.split("\\s*\\|\\s*"); if (p.length != 4) throw new IllegalStateException("Causa incompleta: " + s); c.causes.add(p); } else c.f.put(k, v); } return m; }

    /** The entry whose name or nickname appears in this folded sentence; the longest one wins. */
    public static String find(Map<String,Card> in, String folded) { String best = null; int len = 0; for (Card c : in.values()) for (String n : (c.get("nome") + "," + c.get("tambem") + "," + c.get("fala")).split(",")) { String k = Text.key(n); if (k.length() > len && (" " + folded + " ").contains(" " + k + " ")) { best = c.id; len = k.length(); } } return best; }
    String[] method(String folded) { String[] best = null; int len = 0; for (String[] m : methods) for (String n : (m[0] + "," + m[1]).split(",")) { String k = Text.key(n); if (k.length() > len && (" " + folded + " ").contains(" " + k + " ")) { best = m; len = k.length(); } } return best; }
    String[] process(String id) { for (String[] p : processes) if (p[0].equals(id)) return p; return null; }
}
