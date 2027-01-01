package com.aiuniverse.nexus;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import com.aiuniverse.nexus.core.Filme;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.List;

/** Pictures into an MP4 (H.264, 720p) with Android's own MediaCodec and MediaMuxer; what moves and when is core/Filme.
 *  Little memory: one drawing of the frame, two lines of pixels, and at most two of the pictures open at a time. */
final class MontaVideo {
    private MontaVideo() {}

    static void montar(List<byte[]> imagens, Filme.Plano p, File saida) throws Exception {
        final int w = p.largura, h = p.altura;
        MediaFormat f = MediaFormat.createVideoFormat("video/avc", w, h);
        f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        f.setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000); f.setInteger(MediaFormat.KEY_FRAME_RATE, Filme.FPS); f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        MediaCodec codec = null; MediaMuxer muxer = null; Bitmap quadro = null; Bitmap[] abertas = new Bitmap[p.imagens]; boolean gravando = false, pronto = false;
        try {
            codec = MediaCodec.createEncoderByType("video/avc"); codec.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); codec.start();
            muxer = new MediaMuxer(saida.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            quadro = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas tela = new Canvas(quadro); Paint tinta = new Paint(Paint.FILTER_BITMAP_FLAG); Matrix m = new Matrix(); int[] linhas = new int[w * 2];
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo(); int trilha = -1, enviados = 0; long prazo = System.currentTimeMillis() + 240_000;
            while (true) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                if (System.currentTimeMillis() > prazo) throw new IllegalStateException("o tablet demorou demais para montar o vídeo");
                if (enviados <= p.total) {
                    int in = codec.dequeueInputBuffer(10_000);
                    if (in >= 0) {
                        if (enviados == p.total) codec.queueInputBuffer(in, 0, 0, p.micros(enviados), MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        else {
                            Filme.Quadro q = p.quadro(enviados);
                            for (int k = 0; k < p.imagens; k++) if (k != q.a && k != q.b && abertas[k] != null) { abertas[k].recycle(); abertas[k] = null; }
                            desenha(tela, tinta, m, abrir(imagens, abertas, q.a), q.a, q.ta, 255, w, h);
                            if (q.b >= 0) desenha(tela, tinta, m, abrir(imagens, abertas, q.b), q.b, q.tb, Math.round(q.alfa * 255), w, h);
                            Image img = codec.getInputImage(in); if (img == null) throw new IllegalStateException("o codificador de vídeo do tablet não aceitou as imagens");
                            preenche(img, quadro, linhas, w, h);
                            codec.queueInputBuffer(in, 0, w * h * 3 / 2, p.micros(enviados), 0);
                        }
                        enviados++;
                    }
                }
                int out = codec.dequeueOutputBuffer(info, 10_000);
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { trilha = muxer.addTrack(codec.getOutputFormat()); muxer.start(); gravando = true; }
                else if (out >= 0) {
                    ByteBuffer b = codec.getOutputBuffer(out);
                    if (gravando && info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) { b.position(info.offset); b.limit(info.offset + info.size); muxer.writeSampleData(trilha, b, info); }
                    codec.releaseOutputBuffer(out, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                }
            }
            muxer.stop(); gravando = false; pronto = true;
        } finally {
            if (codec != null) { try { codec.stop(); } catch (RuntimeException ignored) {} codec.release(); }
            if (muxer != null) { if (gravando) try { muxer.stop(); } catch (RuntimeException ignored) {} muxer.release(); }
            if (quadro != null) quadro.recycle(); for (Bitmap b : abertas) if (b != null) b.recycle();
            if (!pronto) saida.delete();
        }
    }
    /** Opened no bigger than about the frame needs. */
    private static Bitmap abrir(List<byte[]> imagens, Bitmap[] abertas, int k) {
        if (abertas[k] != null) return abertas[k];
        byte[] b = imagens.get(k); BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.length, o);
        int n = 1; while (Math.max(o.outWidth, o.outHeight) / (n * 2) >= 1280) n *= 2;
        o = new BitmapFactory.Options(); o.inSampleSize = n; abertas[k] = BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (abertas[k] == null) throw new IllegalStateException("não consegui abrir uma das imagens"); return abertas[k];
    }
    private static void desenha(Canvas tela, Paint tinta, Matrix m, Bitmap b, int k, float t, int alfa, int w, int h) {
        float[] v = Filme.movimento(k, t, b.getWidth(), b.getHeight(), w, h); m.setScale(v[0], v[0]); m.postTranslate(v[1], v[2]); tinta.setAlpha(alfa); tela.drawBitmap(b, m, tinta);
    }
    /** The frame into the planes of the encoder, whatever their spacing is on this tablet. */
    private static void preenche(Image img, Bitmap quadro, int[] linhas, int w, int h) {
        Image.Plane[] pl = img.getPlanes(); ByteBuffer y = pl[0].getBuffer(), u = pl[1].getBuffer(), v = pl[2].getBuffer();
        int yl = pl[0].getRowStride(), yp = pl[0].getPixelStride(), ul = pl[1].getRowStride(), up = pl[1].getPixelStride(), vl = pl[2].getRowStride(), vp = pl[2].getPixelStride();
        for (int r = 0; r < h; r += 2) {
            quadro.getPixels(linhas, 0, w, 0, r, w, 2);
            for (int c = 0; c < w; c++) { y.put(r * yl + c * yp, (byte) Filme.y(linhas[c])); y.put((r + 1) * yl + c * yp, (byte) Filme.y(linhas[w + c])); }
            for (int c = 0; c < w; c += 2) { u.put(r / 2 * ul + c / 2 * up, (byte) Filme.u(linhas[c])); v.put(r / 2 * vl + c / 2 * vp, (byte) Filme.v(linhas[c])); }
        }
    }
}
