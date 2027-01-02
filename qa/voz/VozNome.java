package com.aiuniverse.nexus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Recognizes the name said alone, in the voice of whoever taught it: compares the shape of the sound with a few examples (MFCC and time warping).
 *  The small offline model writes "fom" alone as anything; the owner's own examples do not depend on any dictionary. Pure code: runs and is measured outside the tablet too. */
final class VozNome {
    private VozNome() {}
    static final int RATE = 16000, STEP = 160, WIN = 400, FFT = 512, MEL = 26, CEP = 13; private static final double[] HAM = new double[WIN]; private static final double[][] BANK = new double[MEL][FFT / 2 + 1];
    static { for (int i = 0; i < WIN; i++) HAM[i] = .54 - .46 * Math.cos(2 * Math.PI * i / (WIN - 1)); double lo = mel(90), hi = mel(7000); double[] p = new double[MEL + 2]; for (int i = 0; i < p.length; i++) p[i] = (700 * (Math.pow(10, (lo + (hi - lo) * i / (MEL + 1)) / 2595) - 1)) * FFT / RATE;
        for (int m = 0; m < MEL; m++) for (int k = 0; k <= FFT / 2; k++) BANK[m][k] = k <= p[m] || k >= p[m + 2] ? 0 : k <= p[m + 1] ? (k - p[m]) / (p[m + 1] - p[m]) : (p[m + 2] - k) / (p[m + 2] - p[m + 1]); }
    private static double mel(double f) { return 2595 * Math.log10(1 + f / 700); }

    /** One short word: null when it is too short, too long or silence. */
    static float[][] marca(short[] pcm) {
        int n = (pcm.length - WIN) / STEP + 1; if (n < 12) return null; double[] e = new double[n]; double top = -200; for (int i = 0; i < n; i++) { double s = 1; for (int k = 0; k < WIN; k++) { double v = pcm[i * STEP + k]; s += v * v; } e[i] = 10 * Math.log10(s / WIN); top = Math.max(top, e[i]); }
        double[] o = e.clone(); Arrays.sort(o); double floor = o[n / 8], cut = Math.max(floor + 7, top - 28); if (top - floor < 12) return null; int a = 0, b = n - 1; while (a < n && e[a] < cut) a++; while (b > a && e[b] < cut) b--;
        // The loudest stretch only: a click before or after the word is not the word.
        int at = a; for (int i = a; i <= b; i++) if (e[i] > e[at]) at = i; int l = at, r = at, hole = 0; for (int i = at; i >= a && hole < 12; i--) if (e[i] >= cut) { l = i; hole = 0; } else hole++; hole = 0; for (int i = at; i <= b && hole < 12; i++) if (e[i] >= cut) { r = i; hole = 0; } else hole++;
        l = Math.max(0, l - 2); r = Math.min(n - 1, r + 2); int len = r - l + 1; if (len < 14 || len > 110) return null; double[][] c = new double[len][]; for (int i = 0; i < len; i++) c[i] = cep(pcm, (l + i) * STEP);
        double[] mean = new double[CEP], dev = new double[CEP]; for (double[] x : c) for (int k = 0; k < CEP; k++) mean[k] += x[k] / len; for (double[] x : c) for (int k = 0; k < CEP; k++) dev[k] += (x[k] - mean[k]) * (x[k] - mean[k]) / len;
        // Half of the mean stays: in so short a word it is part of what was said, not only of the room.
        float[][] f = new float[len][CEP * 2]; for (int i = 0; i < len; i++) for (int k = 0; k < CEP; k++) f[i][k] = (float) ((c[i][k] - .5 * mean[k]) * (k == 0 ? .35 : 1)); for (int i = 0; i < len; i++) for (int k = 0; k < CEP; k++) f[i][CEP + k] = (float) (1.4 * (f[Math.min(len - 1, i + 2)][k] - f[Math.max(0, i - 2)][k]) / 2); return f;
    }
    private static double[] cep(short[] x, int at) {
        double[] re = new double[FFT], im = new double[FFT]; for (int i = 0; i < WIN; i++) { double v = x[at + i], w = at + i == 0 ? v : v - .97 * x[at + i - 1]; re[i] = w * HAM[i]; } fft(re, im); double[] m = new double[MEL]; for (int b = 0; b < MEL; b++) { double s = 1; for (int k = 0; k <= FFT / 2; k++) if (BANK[b][k] > 0) s += BANK[b][k] * (re[k] * re[k] + im[k] * im[k]); m[b] = Math.log(s); }
        double[] c = new double[CEP]; for (int k = 0; k < CEP; k++) for (int b = 0; b < MEL; b++) c[k] += m[b] * Math.cos(Math.PI * k * (b + .5) / MEL) * Math.sqrt(2.0 / MEL); return c;
    }
    private static void fft(double[] re, double[] im) { int n = re.length; for (int i = 1, j = 0; i < n; i++) { int b = n >> 1; for (; (j & b) != 0; b >>= 1) j ^= b; j ^= b; if (i < j) { double t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; } }
        for (int len = 2; len <= n; len <<= 1) { double ang = -2 * Math.PI / len; for (int i = 0; i < n; i += len) for (int k = 0; k < len / 2; k++) { double wr = Math.cos(ang * k), wi = Math.sin(ang * k); int p = i + k, q = p + len / 2; double xr = re[q] * wr - im[q] * wi, xi = re[q] * wi + im[q] * wr; re[q] = re[p] - xr; im[q] = im[p] - xi; re[p] += xr; im[p] += xi; } } }
    static double distancia(float[][] a, float[][] b) {
        int n = a.length, m = b.length; if (Math.max(n, m) > 2.2 * Math.min(n, m)) return 99; int band = Math.max(Math.abs(n - m), Math.max(n, m) / 3) + 2; double[] p = new double[m + 1], q = new double[m + 1]; Arrays.fill(p, 1e9); p[0] = 0;
        for (int i = 1; i <= n; i++) { Arrays.fill(q, 1e9); int c = i * m / n; for (int j = Math.max(1, c - band); j <= Math.min(m, c + band); j++) { double d = 0; float[] x = a[i - 1], y = b[j - 1]; for (int k = 0; k < x.length; k++) { double z = x[k] - y[k]; d += z * z; } d = Math.sqrt(d); q[j] = Math.min(Math.min(p[j] + d, q[j - 1] + d), p[j - 1] + 2 * d); } double[] t = p; p = q; q = t; }
        return p[m] / (n + m);
    }
    /** The two nearest examples, averaged: one odd example does not decide. */
    static double nota(float[][] x, List<float[][]> ex) { if (x == null || ex.isEmpty()) return 99; double a = 99, b = 99; for (float[][] e : ex) { double d = distancia(x, e); if (d < a) { b = a; a = d; } else if (d < b) b = d; } return ex.size() == 1 ? a : (a + b) / 2; }
    /** How far the examples are from each other says how strict to be. */
    static double limite(List<float[][]> ex, double folga) { double s = 0; int n = 0; for (int i = 0; i < ex.size(); i++) { List<float[][]> o = new ArrayList<>(ex); float[][] x = o.remove(i); s += nota(x, o); n++; } return n == 0 ? 0 : s / n * folga; }
}
