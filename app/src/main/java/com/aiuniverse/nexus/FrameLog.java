package com.aiuniverse.nexus;

import android.app.Activity;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.FrameMetrics;
import android.view.Window;
import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;

/** What Android itself measured of the frames that reached the screen, video card included. The page only sees when it was called,
    so it can say 54 frames per second while the card is late. Runs only during "Medir desempenho". */
final class FrameLog implements Window.OnFrameMetricsAvailableListener {
    private static final int MAX = 1800; private final long[] total = new long[MAX], gpu = new long[MAX]; private int n, late, lost; private HandlerThread thread; private Window window;
    synchronized void start(Activity a) { stop(); n = late = lost = 0; thread = new HandlerThread("quadros"); thread.start(); window = a.getWindow(); try { window.addOnFrameMetricsAvailableListener(this, new Handler(thread.getLooper())); } catch (RuntimeException e) { window = null; stop(); } }
    synchronized void stop() { if (window != null) try { window.removeOnFrameMetricsAvailableListener(this); } catch (RuntimeException ignored) {} window = null; if (thread != null) thread.quitSafely(); thread = null; }
    @Override public synchronized void onFrameMetricsAvailable(Window w, FrameMetrics m, int dropped) {
        if (w != window || m.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1) return; lost += dropped; if (n >= MAX) return;
        long t = m.getMetric(FrameMetrics.TOTAL_DURATION), limit = Build.VERSION.SDK_INT >= 31 ? m.getMetric(FrameMetrics.DEADLINE) : 16_666_667L; gpu[n] = Build.VERSION.SDK_INT >= 31 ? m.getMetric(FrameMetrics.GPU_DURATION) : 0; total[n++] = t; if (limit > 0 && t > limit) late++;
    }
    /** Milliseconds; null when Android reported too few frames to say anything. */
    synchronized JSONObject read() throws JSONException {
        if (n < 20) return null; long[] t = Arrays.copyOf(total, n), g = Arrays.copyOf(gpu, n); Arrays.sort(t); Arrays.sort(g);
        JSONObject o = new JSONObject().put("n", n).put("atraso", Math.round(late * 100f / n)).put("tipico", ms(t[n / 2])).put("p95", ms(t[(int) (n * .95)])).put("pior", ms(t[n - 1])); if (g[n / 2] > 0) o.put("placa", ms(g[n / 2])); return o;
    }
    private static double ms(long ns) { return Math.round(ns / 100_000d) / 10d; }
}
