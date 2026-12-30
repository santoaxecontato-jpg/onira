package com.aiuniverse.nexus;

import android.content.Context;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import java.io.IOException;

/** Text of a PDF statement, taken out on the tablet itself (pdfbox-android, Apache 2.0): no internet, no AI.
 *  Loaded only when a PDF is chosen; call it outside the screen thread. A password is used in memory and never kept.
 *  A scanned PDF has no text: it is said, never guessed. */
final class PdfText {
    static final int MAX_BYTES = 20_000_000, MAX_PAGES = 80, MAX_CHARS = 2_000_000;
    static final String SCANNED = "Este PDF é uma foto (escaneado): não tem texto para ler. Baixe o extrato em OFX ou CSV no site ou aplicativo do banco.";
    static final class Result {
        final String text, problem; final boolean password; final int pages;
        private Result(String t, String p, boolean w, int n) { text = t; problem = p; password = w; pages = n; }
        boolean ok() { return problem.isEmpty(); }
    }
    private static Result no(String why) { return new Result("", why, false, 0); }
    private static boolean loaded;
    private PdfText() {}

    static synchronized Result read(Context c, byte[] pdf, String password) {
        if (!loaded) { PDFBoxResourceLoader.init(c.getApplicationContext()); loaded = true; }
        return extract(pdf, password);
    }
    /** Without Android, so it can be tried on a computer. */
    static Result extract(byte[] pdf, String password) {
        if (pdf == null || pdf.length == 0) return no("O arquivo está vazio.");
        if (pdf.length > MAX_BYTES) return no("O PDF passa de 20 MB. Baixe um período menor.");
        boolean tried = password != null && !password.isEmpty();
        try (PDDocument d = PDDocument.load(pdf, tried ? password : "")) {
            int n = d.getNumberOfPages();
            if (n == 0) return no("O PDF não tem páginas.");
            if (n > MAX_PAGES) return no("O PDF tem " + n + " páginas; o limite é " + MAX_PAGES + ". Baixe um período menor.");
            PDFTextStripper s = new PDFTextStripper(); s.setSortByPosition(true); StringBuilder all = new StringBuilder();
            // Page by page, so a huge file stops at the limit instead of filling the memory first.
            for (int i = 1; i <= n; i++) { s.setStartPage(i); s.setEndPage(i); all.append(s.getText(d)); if (all.length() > MAX_CHARS) return no("O PDF tem texto demais. Baixe um período menor."); }
            int letters = 0, digits = 0; for (int i = 0; i < all.length() && (letters < 30 || digits < 3); i++) { char x = all.charAt(i); if (Character.isLetter(x)) letters++; else if (Character.isDigit(x)) digits++; }
            if (letters < 30 || digits < 3) return no(SCANNED);
            return new Result(all.toString(), "", false, n);
        } catch (InvalidPasswordException e) {
            return new Result("", tried ? "Senha errada. Tente de novo." : "Este PDF tem senha.", true, 0);
        } catch (IOException | RuntimeException e) {
            return no("Não consegui ler o PDF. Baixe o extrato de novo, ou em OFX ou CSV.");
        } catch (OutOfMemoryError e) {
            return no("O PDF é grande demais para este tablet. Baixe um período menor.");
        }
    }
}
