package com.aiuniverse.nexus;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import com.aiuniverse.nexus.core.Anexo;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Letters inside a photo or a scanned PDF, read on the tablet itself (ML Kit, model inside the application): no internet, no AI service. Never on the screen thread. */
final class Ocr {
    static final int PAGES = 10;
    private Ocr() {}
    static String read(Bitmap b) throws Exception { try (TextRecognizer r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)) { return read(r, b); } }
    private static String read(TextRecognizer r, Bitmap b) throws Exception {
        com.google.mlkit.vision.text.Text t = Tasks.await(r.process(InputImage.fromBitmap(b, 0)), 40, TimeUnit.SECONDS); List<Anexo.Piece> l = new ArrayList<>();
        for (com.google.mlkit.vision.text.Text.TextBlock k : t.getTextBlocks()) for (com.google.mlkit.vision.text.Text.Line x : k.getLines()) { Rect o = x.getBoundingBox(); if (o != null) l.add(new Anexo.Piece(o.left, o.top, o.height(), x.getText())); }
        return Anexo.lines(l);
    }
    /** @param pages receives how many pages the file has */
    static String pdf(File f, int[] pages) throws Exception {
        StringBuilder s = new StringBuilder();
        try (ParcelFileDescriptor d = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY); PdfRenderer p = new PdfRenderer(d); TextRecognizer r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)) {
            pages[0] = p.getPageCount();
            for (int i = 0; i < Math.min(PAGES, p.getPageCount()); i++) {
                if (Thread.interrupted()) throw new InterruptedException(); Bitmap b = page(p, i, 1800);
                try { s.append(read(r, b)).append('\n'); } finally { b.recycle(); }
            }
        } return s.toString();
    }
    static Bitmap page(PdfRenderer p, int i, int wide) {
        try (PdfRenderer.Page g = p.openPage(i)) { double k = Math.min(wide / (double) g.getWidth(), 2600.0 / g.getHeight()); Bitmap b = Bitmap.createBitmap(Math.max(1, (int) (g.getWidth() * k)), Math.max(1, (int) (g.getHeight() * k)), Bitmap.Config.ARGB_8888); new Canvas(b).drawColor(Color.WHITE); g.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); return b; }
    }
}
