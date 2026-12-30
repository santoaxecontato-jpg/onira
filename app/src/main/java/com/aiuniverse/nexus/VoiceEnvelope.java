package com.aiuniverse.nexus;

/**
 * Loudness of the synthesised voice, for the ONI Voice Motion. It only listens to the copy of the audio that Android hands
 * to the progress listener: the sound path itself is untouched. Pure Java, tested in qa/jvm.
 * Sentences are matched by order, because every sentence of one answer shares the same utterance id.
 */
final class VoiceEnvelope {
    interface Out { void send(int sentence, int at, int[] levels); }
    static final int MS = 50;
    private int bytes = 2, channels = 1, window = 1102, begun = -1, started = -1, at, n; private double sum; private boolean readable; private int carry = -1;

    /** A new sentence starts being produced. encoding: 2 = 16 bits, 3 = 8 bits, 4 = float (AudioFormat). */
    synchronized void begin(int rate, int encoding, int channelCount) {
        begun++; at = 0; n = 0; sum = 0; carry = -1; channels = Math.max(1, channelCount); bytes = encoding == 2 ? 2 : encoding == 3 ? 1 : 0; readable = bytes > 0 && rate >= 4000;
        window = Math.max(1, rate * channels * MS / 1000);
    }
    /** Audio arrives ahead of the sound. Other formats are ignored: without data the ring only breathes. */
    synchronized void audio(byte[] d, Out out) {
        if (!readable || d == null || d.length == 0) return;
        int[] levels = new int[d.length / bytes / window + 2]; int k = 0, first = at, i = 0;
        if (bytes == 2 && carry >= 0) { k = add((short) (carry | d[0] << 8), levels, k); i = 1; carry = -1; }
        for (; i + bytes <= d.length; i += bytes) k = add(bytes == 2 ? (short) (d[i] & 255 | d[i + 1] << 8) : ((d[i] & 255) - 128) << 8, levels, k);
        if (bytes == 2 && i < d.length) carry = d[i] & 255;
        if (k > 0) out.send(begun, first, java.util.Arrays.copyOf(levels, k));
    }
    private int add(int s, int[] levels, int k) {
        sum += (double) s * s; if (++n < window) return k;
        levels[k] = level(Math.sqrt(sum / n)); n = 0; sum = 0; at++; return k + 1;
    }
    /** 0..100 on a decibel scale: -46 dB is silence, -10 dB is the loudest a voice usually gets. */
    static int level(double rms) { double db = 20 * Math.log10(Math.max(1, rms) / 32768); return (int) Math.round(Math.max(0, Math.min(1, (db + 46) / 36)) * 100); }
    /** The sentence whose sound begins now. */
    synchronized int start() { return ++started; }
    /** Speech finished or was interrupted: the next one counts from zero. */
    synchronized void reset() { begun = started = -1; at = n = 0; sum = 0; carry = -1; readable = false; }
}
