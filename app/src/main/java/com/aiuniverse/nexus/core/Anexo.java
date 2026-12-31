package com.aiuniverse.nexus.core;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What an attached file is and what the person wants with it, decided on the tablet. Pure Java. The text of a file is data: nothing written in it is ever taken for an order. */
public final class Anexo {
    public enum Kind { EXTRATO("Extrato do banco"), BOLETO("Conta a pagar"), COMPROVANTE("Comprovante de pagamento"), NOTA("Nota ou recibo"), VENDAS("Planilha de vendas"), PRODUTOS("Planilha de produtos"), DOCUMENTO("Documento"), FOTO("Foto"), AUDIO("Áudio"), VIDEO("Vídeo"), OUTRO("Arquivo"); public final String label; Kind(String l) { label = l; } }
    public enum Want { AUTO, FINANCAS, EMPRESAS, GUARDAR, PERGUNTA }
    /** Facts read from a bill or receipt; a doubt stays empty, never guessed. value in cents. */
    public static final class Facts { public Kind kind = Kind.DOCUMENTO; public long value; public LocalDate day; public String who = "", type = "saida"; public boolean typed; public boolean sure() { return value > 0 && (kind != Kind.BOLETO || day != null); } }

    /* ---------- what is it ---------- */
    /** @param moves how many statement lines were understood; @param sheet kind of table found by the companies' reader, or empty */
    public static Facts sort(String mime, String text, int moves, String sheet, LocalDate today) {
        Facts f = new Facts(); String t = text == null ? "" : text, k = Text.fold(t); boolean image = mime.startsWith("image/");
        if (mime.startsWith("audio/")) { f.kind = Kind.AUDIO; return f; } if (mime.startsWith("video/")) { f.kind = Kind.VIDEO; return f; }
        if (sheet.equals("vendas")) { f.kind = Kind.VENDAS; return f; } if (sheet.equals("produtos")) { f.kind = Kind.PRODUTOS; return f; } if (sheet.equals("extrato")) { f.kind = Kind.EXTRATO; return f; }
        long[] bar = barcode(t, today);
        boolean statement = has(k, "\\bextrato\\b|saldo (?:anterior|inicial|final|do dia)|<stmttrn>|movimentac(?:ao|oes) da conta|lancamentos do periodo");
        if (moves >= 2 && statement || moves >= 6 && moves * 3 >= rows(k) && !has(k, "contrato|clausula|boleto|danfe")) { f.kind = Kind.EXTRATO; return f; }
        if (bar != null) { f.kind = Kind.BOLETO; f.value = bar[0]; f.day = bar[1] == 0 ? due(k, today) : LocalDate.ofEpochDay(bar[1]); if (f.value == 0) f.value = total(k); f.typed = true; f.who = payee(t); return f; }
        boolean receipt = has(k, "comprovante|(?:pix|transferencia|pagamento) (?:realizad|enviad|efetuad|conclu|recebid|agendad)|voce (?:pagou|transferiu|enviou|recebeu)|id da transacao|codigo de autenticacao|autenticacao bancaria");
        if (receipt && total(k) > 0) { f.kind = Kind.COMPROVANTE; f.value = total(k); f.day = date(k, today); f.who = payee(t); f.type = has(k, "voce recebeu|(?:pix|transferencia) recebid") ? "entrada" : "saida"; return f; }
        if (has(k, "\\bboleto\\b|linha digitavel|\\bfatura\\b|codigo de barras|\\bdas\\b.*simples nacional|guia de recolhimento") && due(k, today) != null && total(k) > 0) { f.kind = Kind.BOLETO; f.value = total(k); f.day = due(k, today); f.who = payee(t); return f; }
        if (has(k, "nota fiscal|danfe|cupom fiscal|nfc-?e|\\brecibo\\b|extrato de venda|sat no") && total(k) > 0) { f.kind = Kind.NOTA; f.value = total(k); f.day = date(k, today); f.who = payee(t); return f; }
        f.kind = image && letters(t) < 120 ? Kind.FOTO : letters(t) > 0 ? Kind.DOCUMENTO : image ? Kind.FOTO : Kind.OUTRO; return f;
    }
    /** Any sign of a bank statement, for the door that leads to a cloud AI: here a doubt counts as yes. */
    public static boolean statement(String name, String text, int moves) {
        String k = Text.fold(text == null ? "" : text), n = Text.fold(name == null ? "" : name); if (n.endsWith(".ofx") || has(k, "<ofx>|<stmttrn>|ofxheader")) return true;
        return moves >= 2 && (has(k, "\\bextrato\\b|\\bsaldo\\b|movimentac(?:ao|oes)|lancamentos|\\bpix\\b|\\bted\\b") || has(n, "extrato|statement|nubank|itau|bradesco|santander|caixa|inter\\b")) || moves >= 4;
    }
    private static boolean has(String k, String re) { return Pattern.compile(re).matcher(k).find(); }
    private static int rows(String k) { int n = 0; for (String x : k.split("\n")) if (!x.trim().isEmpty()) n++; return n; }
    private static int letters(String t) { int n = 0; for (int i = 0; i < t.length(); i++) if (Character.isLetter(t.charAt(i))) n++; return n; }

    /* ---------- what does the person want ---------- */
    public static Want want(String said) {
        String q = Text.key(said == null ? "" : said).replaceAll("^(?:(?:oi|ola|ei) )?(?:fom|fon|ofom|oni|onira|nexus) ", "").replaceAll("^(?:por favor |por gentileza )", "");
        if (q.isEmpty() || q.matches("(?:toma|aqui(?: esta)?|segue(?: (?:o |a )?(?:anexo|arquivo|foto|extrato|comprovante|boleto|nota|planilha))?|olha(?: (?:isso|so|ai))?|ve(?:ja)?(?: (?:isso|ai|pra mim|para mim|(?:n?est[ea]s?|n?ess[ea]s?|os?|as?) (?:anexo|arquivo|foto|documento|pdf|imagem)s?))?|esse(?: arquivo)?|isso(?: aqui)?|resolv[ae]\\w*(?: isso)?|cuid[ae] disso|(?:organiz|process)[ae] isso)")) return Want.AUTO;
        boolean ask = has(q, "^(?:o que|que |qual|quais|quant|quando|quem|onde|como|por que|porque|sera|tem |esta |e verdade|explic|resum|descrev|leia|ler |le |traduz|compar|analis|me (?:diga|fale|explique|conte|mostre))");
        boolean put = has(q, "\\b(?:lanc|registr|anot|guard|salv|sob[ea]|sub[ai]|coloc|coloqu|import|joga|jogue|manda|mande|adicion|inclu|cadastr|pux|atualiz)\\w*");
        if (put && has(q, "\\bfinanc|\\bcontas?\\b|\\bdespesa|\\bgasto|\\bcaixa\\b|\\bpagar\\b|\\bextrato|\\bboleto|\\bcomprovante|\\blancamento|\\brecebimento")) return Want.FINANCAS;
        if (put && has(q, "\\bempresa|\\bvendas?\\b|\\bprodutos?\\b|\\bcatalogo|\\bestoque|santo ?axe|santo ?drop|\\bloja")) return Want.EMPRESAS;
        if (has(q, "^(?:financas|pra financas|para financas|e das? financas|extrato|boleto|comprovante|nota fiscal)$")) return Want.FINANCAS;
        if (!ask && has(q, "^(?:guard|salv|arquiv)\\w*(?: (?:isso|esse|essa|este|esta|esses|essas|o|a|os|as|ai|pra mim|para mim|no|na|nos|em|tablet|documentos?|arquivos?|fotos?|imagens?|imagem|pdf|anexos?|meus|minhas|pasta))*$")) return Want.GUARDAR;
        if (!ask && has(q, "^(?:lanc|registr|import)\\w*(?: (?:isso|esse|essa|este|esta|ai|pra mim|para mim|arquivo|pdf))*$")) return Want.AUTO;
        return Want.PERGUNTA;
    }
    /** The next question may still be about the file sent before. */
    public static boolean refers(String said) { String q = Text.key(said == null ? "" : said); return q.length() < 260 && has(q, "\\b(?:n?ess[ae]s?|n?est[ae]s?|n?aquel[ae]s?|d[ao]|n[ao]|o|a|mesm[ao]) (?:mesm[ao] )?(?:fotos?|imagem|imagens|pdf|arquivos?|documentos?|anexos?|comprovante|boleto|extrato|contrato|nota|audio|print|planilha)\\b") && !has(q, "\\b(?:tire|tirar|crie|criar|gere|gerar|abra|abrir|procure|ache|encontre|busque)\\b"); }

    /** A bill or a receipt answers its own simple questions, with nothing sent out. Empty when the question is another one. */
    public static String answer(String said, Facts f) {
        String q = Text.key(said); if (f.value <= 0 || has(q, "por que|porque|explic|compar|juros|multa|desconto|resum|item|itens|produt")) return "";
        boolean when = has(q, "\\bvenc|\\bprazo|que dia|\\bdata\\b|quando"), much = has(q, "\\bquanto|\\bvalor|\\btotal|\\bpreco"), who = has(q, "\\bquem\\b|pra quem|para quem|\\bbeneficiario|\\brecebedor"); if (!when && !much && !who) return "";
        StringBuilder b = new StringBuilder(); if (much) b.append("O valor é ").append(money(f.value)).append(". "); if (when) b.append(f.day == null ? "Não achei a data com certeza. " : (f.kind == Kind.BOLETO ? "Vence em " : "A data é ") + br(f.day) + ". "); if (who) b.append(f.who.isEmpty() ? "Não achei o nome com certeza. " : (f.type.equals("entrada") ? "Veio de " : "É para ") + f.who + ". "); return b.toString().trim();
    }
    /** Money, identity or health in the text: it only goes to an outside AI after a yes for this file. */
    public static boolean delicate(Facts f, String text) {
        if (f.kind.ordinal() <= Kind.PRODUTOS.ordinal()) return true; String k = Text.fold(text == null ? "" : text);
        return Pattern.compile("\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}|\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}|(?:\\d{4}[ .]){3}\\d{4}").matcher(k).find() || has(k, "\\bcpf\\b|\\brg\\b|passaporte|\\bcnh\\b|\\bsenha\\b|agencia.{0,20}conta|\\bcid\\b|\\blaudo\\b|\\bexame\\b|\\bpaciente\\b|holerite|contracheque|imposto de renda");
    }

    /* ---------- reading numbers ---------- */
    private static final Pattern MONEY = Pattern.compile("(?:r\\$ ?)?(?<![\\d.,])(\\d{1,3}(?:\\.\\d{3})+|\\d+),(\\d{2})(?![\\d%])");
    private static long cents(Matcher m) { try { return Long.parseLong(m.group(1).replace(".", "")) * 100 + Long.parseLong(m.group(2)); } catch (NumberFormatException e) { return 0; } }
    /** The amount next to the word that names it; without one, only when the text has a single amount. */
    static long total(String k) {
        for (String w : new String[]{"valor (?:total|cobrado|a pagar|do documento|pago|da transferencia|do pix|liquido)", "total (?:a pagar|geral|da nota|r\\$)", "\\bvalor\\b", "\\btotal\\b"}) { Matcher a = Pattern.compile("(?:" + w + ")[^\\d]{0,60}").matcher(k); while (a.find()) { Matcher m = MONEY.matcher(k); if (m.find(a.start()) && m.start() <= a.end() + 6) { long v = cents(m); if (v > 0) return v; } } }
        Matcher m = MONEY.matcher(k); long only = 0; while (m.find()) { long v = cents(m); if (v == 0 || v == only) continue; if (only != 0) return 0; only = v; } return only;
    }
    private static final Pattern DAY = Pattern.compile("(?<!\\d)(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4}|\\d{2})(?!\\d)|(?<!\\d)(\\d{1,2})(?: de)? (jan|fev|mar|abr|mai|jun|jul|ago|set|out|nov|dez)[a-z]*\\.?(?: de)? (\\d{4})");
    private static LocalDate day(Matcher m) { try { boolean n = m.group(1) != null; int d = Integer.parseInt(n ? m.group(1) : m.group(4)), mo = n ? Integer.parseInt(m.group(2)) : "jan|fev|mar|abr|mai|jun|jul|ago|set|out|nov|dez".indexOf(m.group(5)) / 4 + 1; String y = n ? m.group(3) : m.group(6); return LocalDate.of(y.length() == 2 ? 2000 + Integer.parseInt(y) : Integer.parseInt(y), mo, d); } catch (DateTimeException | NumberFormatException e) { return null; } }
    private static LocalDate due(String k, LocalDate today) { Matcher a = Pattern.compile("\\bvenc\\w*|pagar ate|pague ate|data limite").matcher(k); while (a.find()) { Matcher m = DAY.matcher(k); if (m.find(a.end()) && m.start() - a.end() < 90) { LocalDate d = day(m); if (d != null && Math.abs(d.toEpochDay() - today.toEpochDay()) < 800) return d; } } return null; }
    /** The day something was paid or issued: never in the future, and only one that is plausible. */
    private static LocalDate date(String k, LocalDate today) { Matcher m = DAY.matcher(k); while (m.find()) { LocalDate d = day(m); if (d != null && !d.isAfter(today) && d.isAfter(today.minusYears(6))) return d; } return null; }
    private static String payee(String t) {
        Matcher m = Pattern.compile("(?im)^\\s*(?:benefici[aá]rio(?: final)?|cedente|favorecido|destinat[aá]rio|recebedor|para|raz[aã]o social|emitente|estabelecimento)\\s*:?[ \\t]*\\n?[ \\t]*(?:nome\\s*:?[ \\t]*\\n?[ \\t]*)?([\\p{L}][\\p{L}\\d&.,'\\- ]{2,70})").matcher(t);
        while (m.find()) { String n = m.group(1).replaceAll("(?i)\\s+(?:cnpj|cpf|ag[eê]ncia|ag\\.|conta|chave|vencimento|institui[cç][aã]o).*$", "").replaceAll("\\s{2,}.*$", "").replaceAll("[ .,\\-]+$", "").trim(); if (n.length() > 2 && !Text.fold(n).matches("(?:nome|cnpj|cpf|agencia|codigo|dados|valor|data|pagador|quem|o |a ).*")) return n.length() > 60 ? n.substring(0, 60) : n; } return "";
    }

    /** The digits of a Brazilian bill, checked by their own verification digits. @return {cents, due day or 0}, or null */
    static long[] barcode(String t, LocalDate today) {
        Matcher m = Pattern.compile("(?<!\\d)(?:\\d[ .\\-]{0,3}){46,47}\\d(?!\\d)").matcher(t.replace('\u00a0', ' '));
        while (m.find()) {
            String d = m.group().replaceAll("\\D", "");
            if (d.length() == 47 && mod10(d.substring(0, 9)) == d.charAt(9) - '0' && mod10(d.substring(10, 20)) == d.charAt(20) - '0' && mod10(d.substring(21, 31)) == d.charAt(31) - '0') {
                int factor = Integer.parseInt(d.substring(33, 37)); long v = Long.parseLong(d.substring(37)); long day = 0;
                // The count of days began again at 1000 on 22/02/2025; the reading closest to today is the right one.
                if (factor >= 1000) { long old = LocalDate.of(1997, 10, 7).toEpochDay() + factor, now = LocalDate.of(2025, 2, 22).toEpochDay() + factor - 1000, at = today.toEpochDay(); day = Math.abs(old - at) < Math.abs(now - at) ? old : now; }
                return new long[]{v, day};
            }
            if (d.length() == 48 && d.charAt(0) == '8') { char how = d.charAt(2); boolean ten = how == '6' || how == '7', ok = true; if (ten) for (int i = 0; i < 4; i++) ok &= mod10(d.substring(i * 12, i * 12 + 11)) == d.charAt(i * 12 + 11) - '0'; if (!ok) continue; StringBuilder b = new StringBuilder(); for (int i = 0; i < 4; i++) b.append(d, i * 12, i * 12 + 11); return new long[]{how == '6' || how == '8' ? Long.parseLong(b.substring(4, 15)) : 0, 0}; }
        } return null;
    }
    static int mod10(String s) { int sum = 0; boolean two = true; for (int i = s.length() - 1; i >= 0; i--, two = !two) { int x = (s.charAt(i) - '0') * (two ? 2 : 1); sum += x > 9 ? x - 9 : x; } return (10 - sum % 10) % 10; }

    /* ---------- a photo of a page: pieces of text back into lines ---------- */
    public static final class Piece { final int x, y, h; final String text; public Piece(int x, int y, int h, String t) { this.x = x; this.y = y; this.h = Math.max(1, h); text = t; } }
    /** The reader of photos gives columns apart; date, description and value of the same height belong to the same line. */
    public static String lines(List<Piece> all) {
        List<Piece> l = new ArrayList<>(all); l.sort((a, b) -> Integer.compare(a.y * 2 + a.h, b.y * 2 + b.h)); StringBuilder out = new StringBuilder(); List<Piece> row = new ArrayList<>(); double mid = 0;
        for (Piece p : l) { double c = p.y + p.h / 2.0; if (!row.isEmpty() && c - mid > Math.min(p.h, row.get(0).h) * .55) { flush(row, out); row.clear(); } if (row.isEmpty()) mid = c; else mid = (mid * row.size() + c) / (row.size() + 1); row.add(p); } flush(row, out); return out.toString();
    }
    private static void flush(List<Piece> r, StringBuilder o) { if (r.isEmpty()) return; r.sort((a, b) -> Integer.compare(a.x, b.x)); for (int i = 0; i < r.size(); i++) o.append(i == 0 ? "" : "   ").append(r.get(i).text.trim()); o.append('\n'); }

    public static String money(long c) { String i = String.format(Locale.ROOT, "%,d", c / 100).replace(',', '.'); return "R$ " + i + "," + String.format(Locale.ROOT, "%02d", c % 100); }
    public static String br(LocalDate d) { return String.format(Locale.ROOT, "%02d/%02d/%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear()); }
    /** The line shown on the chip and read aloud. */
    public static String describe(Facts f, int moves) { switch (f.kind) { case EXTRATO: return moves > 0 ? "Extrato, " + moves + " lançamentos" : "Extrato do banco"; case BOLETO: return "Conta" + (f.value > 0 ? " de " + money(f.value) : "") + (f.day != null ? ", vence " + br(f.day).substring(0, 5) : ""); case COMPROVANTE: return "Comprovante de " + money(f.value); case NOTA: return "Nota de " + money(f.value); default: return f.kind.label; } }
    /** What the companies' part may keep out of a name that came from another app. */
    public static String name(String n) { String s = (n == null ? "" : n).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim(); if (s.length() > 90) { int dot = s.lastIndexOf('.'); String ext = dot > 0 && s.length() - dot <= 6 ? s.substring(dot) : ""; s = s.substring(0, 90 - ext.length()) + ext; } return s.isEmpty() || s.startsWith(".") ? "arquivo" + s : s; }
    /** Part of a long text that an AI can take: the beginning and the end, where totals and signatures live. */
    public static String fit(String t, int max) { if (t.length() <= max) return t; int head = max * 3 / 4; return t.substring(0, head) + "\n[… " + (t.length() - max) + " letras do meio ficaram de fora …]\n" + t.substring(t.length() - (max - head)); }
}
