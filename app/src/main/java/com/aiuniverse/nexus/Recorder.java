package com.aiuniverse.nexus;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Screen recording with Android's own mechanism: the system asks every time, shows its icon while recording and hides protected screens. No sound, no other app. */
public final class Recorder extends Service {
    static volatile Recorder live; private static volatile CompletableFuture<String> started; private static final String DENIED = "negado";
    private MediaProjection projection; private MediaRecorder rec; private VirtualDisplay display; private ParcelFileDescriptor out; private Uri file; private String name = ""; private final Handler ui = new Handler(Looper.getMainLooper());

    /** Waits for the person's answer to Android's question. Called outside the main thread. */
    static String start(Context c) throws Exception {
        if (live != null) return "Já estou gravando a tela. Diga: \"pare de gravar a tela\"."; CompletableFuture<String> f = started = new CompletableFuture<>(); c.startActivity(new Intent(c, Ask.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        String r; try { r = f.get(60, TimeUnit.SECONDS); } catch (java.util.concurrent.TimeoutException e) { r = DENIED; } return r.isEmpty() ? "Gravando a tela, sem som. Para terminar, diga \"pare de gravar a tela\" ou toque em Parar na notificação." : r.equals(DENIED) ? "SEM_DADOS: Não gravei, porque o Android não recebeu a sua autorização." : "SEM_DADOS: Não consegui gravar: " + r;
    }
    static String stop() throws Exception { Recorder r = live; if (r == null) return "SEM_DADOS: Não estou gravando a tela."; CompletableFuture<String> f = new CompletableFuture<>(); r.ui.post(() -> { String t = r.finish(); r.stopSelf(); f.complete(t); }); return f.get(15, TimeUnit.SECONDS); }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "parar".equals(i.getAction())) { finish(); stopSelf(); return START_NOT_STICKY; } if (i == null || live != null) { stopSelf(); return START_NOT_STICKY; } CompletableFuture<String> f = started;
        try {
            NotificationManager nm = getSystemService(NotificationManager.class); nm.createNotificationChannel(new NotificationChannel("gravacao", "Gravação da tela", NotificationManager.IMPORTANCE_LOW)); PendingIntent stop = PendingIntent.getService(this, 9, new Intent(this, Recorder.class).setAction("parar"), PendingIntent.FLAG_IMMUTABLE);
            startForeground(9, new Notification.Builder(this, "gravacao").setSmallIcon(R.drawable.ic_nexus).setContentTitle("Gravando a tela").setContentText("Tudo o que aparecer na tela entra no vídeo, sem som.").setOngoing(true).addAction(new Notification.Action.Builder(null, "Parar", stop).build()).build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            projection = getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("code", 0), i.<Intent>getParcelableExtra("data")); projection.registerCallback(new MediaProjection.Callback() { @Override public void onStop() { if (live == Recorder.this) { finish(); stopSelf(); } } }, ui);
            android.util.DisplayMetrics d = getResources().getDisplayMetrics(); android.graphics.Point p = new android.graphics.Point(); getSystemService(DisplayManager.class).getDisplay(android.view.Display.DEFAULT_DISPLAY).getRealSize(p); double k = Math.min(1, 1280.0 / Math.max(p.x, p.y)); int w = (int) (p.x * k) / 16 * 16, h = (int) (p.y * k) / 16 * 16;
            name = "ONIRA-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date()) + ".mp4"; ContentValues v = new ContentValues(); v.put(MediaStore.Video.Media.DISPLAY_NAME, name); v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4"); v.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ONIRA"); v.put(MediaStore.Video.Media.IS_PENDING, 1);
            file = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v); out = getContentResolver().openFileDescriptor(file, "rw"); rec = new MediaRecorder(); rec.setVideoSource(MediaRecorder.VideoSource.SURFACE); rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264); rec.setVideoSize(w, h); rec.setVideoFrameRate(24); rec.setVideoEncodingBitRate(3_000_000); rec.setOutputFile(out.getFileDescriptor()); rec.prepare();
            display = projection.createVirtualDisplay("onira", w, h, d.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, rec.getSurface(), null, null); rec.start(); live = this; ui.postDelayed(() -> { if (live == this) { finish(); stopSelf(); } }, 30 * 60_000L); if (f != null) f.complete("");
        } catch (Exception e) { ErrLog.add("gravar tela", e); finish(); stopSelf(); if (f != null) f.complete(String.valueOf(e.getMessage())); }
        return START_NOT_STICKY;
    }
    private String finish() {
        boolean was = live == this; live = null; boolean good = false; try { if (was && rec != null) { rec.stop(); good = true; } } catch (RuntimeException e) { ErrLog.add("gravar tela", e); } // stop fails when not one frame arrived
        try { if (display != null) display.release(); } catch (Exception ignored) {} try { if (rec != null) rec.release(); } catch (Exception ignored) {} try { if (projection != null) projection.stop(); } catch (Exception ignored) {} long size = 0; try { if (out != null) { size = out.getStatSize(); out.close(); } } catch (Exception ignored) {} display = null; rec = null; projection = null; out = null;
        if (file == null) return "SEM_DADOS: Não havia gravação."; Uri u = file; file = null; if (!good || size < 1000) { getContentResolver().delete(u, null, null); return "SEM_DADOS: A gravação saiu vazia e eu descartei."; } ContentValues v = new ContentValues(); v.put(MediaStore.Video.Media.IS_PENDING, 0); getContentResolver().update(u, v, null, null);
        return "Gravação salva em Filmes, pasta ONIRA: " + name + ", " + Math.max(1, size / 1048576) + " MB.";
    }
    @Override public void onDestroy() { if (live == this) finish(); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }

    /** Invisible screen that only carries Android's question. */
    public static final class Ask extends Activity {
        @Override protected void onCreate(Bundle b) { super.onCreate(b); if (b == null) try { startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), 1); } catch (Exception e) { CompletableFuture<String> f = started; if (f != null) f.complete("este Android não oferece a gravação"); finish(); } }
        @Override protected void onActivityResult(int r, int code, Intent data) { super.onActivityResult(r, code, data); if (code == RESULT_OK && data != null) startForegroundService(new Intent(this, Recorder.class).putExtra("code", code).putExtra("data", data)); else { CompletableFuture<String> f = started; if (f != null) f.complete(DENIED); } finish(); }
    }
}
