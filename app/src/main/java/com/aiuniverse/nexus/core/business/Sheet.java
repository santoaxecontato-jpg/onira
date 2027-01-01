package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** A file the person chose. It is read, described and only then saved. Kinds: vendas, produtos, extrato (.ofx, or a sheet with date, description and value). */
public final class Sheet {
    public static final int LIMIT = 15_000_000; private static final int OPEN = 80_000_000;
    public final String kind, source, summary, problem; private final List<String[]> rows; private final String text;
    private Sheet(String k, String s, String sum, String no, List<String[]> r, String t) { kind = k; source = s; summary = sum; problem = no; rows = r; text = t; }
    private static Sheet no(String why) { return new Sheet("", "", "", why, null, null); }

    public static Sheet open(String name, byte[] b, LocalDate today) {
        if (b.length == 0) return no("O arquivo está vazio."); if (b.length > LIMIT) return no("O arquivo passa de 15 MB. Exporte um período menor.");
        try {
            if (b.length > 8 && (b[0] & 0xff) == 0xD0 && (b[1] & 0xff) == 0xCF) return no("Esse é o formato antigo do Excel (.xls). Abra e salve como .xlsx ou .csv."); String t = null; List<String[]> r;
            if (b[0] == 'P' && b[1] == 'K') r = xlsx(b); else { t = decode(b); if (t.contains("<OFX>") || t.startsWith("OFXHEADER")) { Cash.Read x = Cash.ofx(t, today); return x.problem.isEmpty() ? new Sheet("extrato", "banco, extrato", Cash.preview(x), "", null, t) : no(x.problem); } if (t.trim().startsWith("<") || t.indexOf('\0') >= 0) return no("Não reconheci esse arquivo. Use .xlsx, .csv ou o extrato .ofx."); r = Intake.csv(t); }
            while (r.size() > 1 && filled(r.get(0)) < 3) r = r.subList(1, r.size()); // title lines above the table
            if (r.size() < 2) return no("Não encontrei uma tabela com linhas nesse arquivo."); if (Cash.looks(r.get(0))) { Cash.Read x = Cash.rows(r, today); return x.problem.isEmpty() ? new Sheet("extrato", "banco, extrato", Cash.preview(x), "", r, null) : no(x.problem); } String h = " " + Text.key(String.join(" | ", r.get(0))) + " "; String src = h.contains("status do pagamento") || h.contains("identificador do pedido") ? "arquivo do site (Nuvemshop)" : "arquivo de vendas"; Company probe = Company.fresh("x"); String s = Intake.orders(probe, new ArrayList<>(r), src, today); if (!s.startsWith("SEM_DADOS")) return new Sheet("vendas", src, s, "", r, null);
            String p = Intake.products(probe, new ArrayList<>(r), today); if (!p.startsWith("SEM_DADOS")) return new Sheet("produtos", "produtos", p, "", r, null); return no("Não encontrei as colunas de que preciso. Para vendas: pedido, data e valor. Para produtos: código, nome e preço. Para extrato: data, descrição e valor. Colunas do arquivo: " + String.join(", ", java.util.Arrays.asList(r.get(0)).subList(0, Math.min(8, r.get(0).length))) + ".");
        } catch (RuntimeException | java.io.IOException e) { return no("Não consegui ler o arquivo: " + (e.getMessage() == null ? "formato inesperado" : e.getMessage()) + "."); }
    }
    /** Saves in the company the person chose. */
    public String save(Company c, LocalDate today) { switch (kind) { case "vendas": return Intake.orders(c, new ArrayList<>(rows), source, today); case "produtos": return Intake.products(c, new ArrayList<>(rows), today); case "extrato": return Cash.save(c, text != null ? Cash.ofx(text, today) : Cash.rows(rows, today), today); default: return "SEM_DADOS: " + problem; } }
    private static int filled(String[] r) { int n = 0; for (String x : r) if (!x.isEmpty()) n++; return n; }
    /** Brazilian systems still export in the old Windows encoding. */
    static String decode(byte[] b) { try { return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString(); } catch (CharacterCodingException e) { return new String(b, Charset.forName("windows-1252")); } }

    // ---- .xlsx: a zip of xml. Only text and numbers are read; formulas, links and macros are ignored. ----
    private static final Pattern ROW = Pattern.compile("<row\\b([^<>]*?)(/?)>"), CELL = Pattern.compile("<c\\b([^<>]*?)(/?)>"), REF = Pattern.compile("\\br=\"([A-Z]{1,3})\\d+\""), VAL = Pattern.compile("<v[^>]*>(.*?)</v>", Pattern.DOTALL), TXT = Pattern.compile("<t(?:\\s[^>]*)?>(.*?)</t>", Pattern.DOTALL), SI = Pattern.compile("<si>");
    static List<String[]> xlsx(byte[] b) throws java.io.IOException {
        String strings = "", sheet = null; String at = null; long total = 0; try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(b))) { ZipEntry e; int files = 0; while ((e = z.getNextEntry()) != null) { if (++files > 2000) throw new IllegalArgumentException("arquivo compactado estranho"); String n = e.getName(); boolean s = n.equals("xl/sharedStrings.xml"), w = n.matches("xl/worksheets/sheet\\d+\\.xml"); if (!s && !w) continue; ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] q = new byte[16384]; int k; while ((k = z.read(q)) > 0) { total += k; if (total > OPEN) throw new IllegalArgumentException("a planilha é grande demais por dentro"); o.write(q, 0, k); } String x = new String(o.toByteArray(), StandardCharsets.UTF_8); if (x.contains("<!DOCTYPE")) throw new IllegalArgumentException("conteúdo não permitido"); if (s) strings = x; else if (at == null || n.length() < at.length() || n.length() == at.length() && n.compareTo(at) < 0) { at = n; sheet = x; } } }
        if (sheet == null) throw new IllegalArgumentException("não há planilha dentro do arquivo"); List<String> shared = new ArrayList<>(); Matcher m = SI.matcher(strings); while (m.find()) shared.add(join(body(strings, m, "</si>")));
        List<String[]> out = new ArrayList<>(); long cells = 0; m = ROW.matcher(sheet); while (m.find()) { if (!m.group(2).isEmpty()) continue; String line = body(sheet, m, "</row>"); List<String> r = new ArrayList<>(); Matcher c = CELL.matcher(line); while (c.find()) { String attrs = c.group(1), inside = c.group(2).isEmpty() ? body(line, c, "</c>") : ""; Matcher f = REF.matcher(attrs); int i = r.size(); if (f.find()) { i = 0; for (char ch : f.group(1).toCharArray()) i = i * 26 + ch - 'A' + 1; i--; } if (i > 400) continue; while (r.size() <= i) r.add(""); String v = ""; if (attrs.contains("t=\"inlineStr\"")) v = join(inside); else { Matcher g = VAL.matcher(inside); if (g.find()) v = plain(g.group(1)); if (attrs.contains("t=\"s\"") && !v.isEmpty()) { int k = Integer.parseInt(v); v = k < shared.size() ? shared.get(k) : ""; } } r.set(i, v.trim()); } if ((cells += r.size()) > CELLS) throw new IllegalArgumentException("células demais"); if (filled(r.toArray(new String[0])) > 0) out.add(r.toArray(new String[0])); if (out.size() > 200_000) throw new IllegalArgumentException("linhas demais"); } return out;
    }
    /** An .xlsx of a few KB can ask for tens of millions of empty cells: the tablet would run out of memory. */
    private static final long CELLS = 2_000_000;
    /** What is between a tag and its closing one; the matcher moves past it. A tag that never closes stops the reading at once, instead of being searched for again from every other tag. */
    private static String body(String x, Matcher open, String close) {
        int to = x.indexOf(close, open.end()); if (to < 0) throw new IllegalArgumentException("planilha incompleta");
        String in = x.substring(open.end(), to); open.region(to + close.length(), x.length()); return in;
    }
    private static String join(String x) { StringBuilder b = new StringBuilder(); Matcher m = TXT.matcher(x); while (m.find()) b.append(plain(m.group(1))); return b.toString(); }
    private static String plain(String x) { return x.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&#10;", " ").replace("&amp;", "&"); }

}
