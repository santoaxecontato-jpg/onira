package com.aiuniverse.nexus;
import java.util.*;
public class EnvelopeTest {
    static void ok(boolean c, String m) { if (!c) { System.out.println("FAIL " + m); System.exit(1); } System.out.println("PASS " + m); }
    static byte[] tone(int n, double amp) { byte[] b = new byte[n * 2]; for (int i = 0; i < n; i++) { int v = (int) (amp * 32767 * Math.sin(i * .3)); b[2 * i] = (byte) v; b[2 * i + 1] = (byte) (v >> 8); } return b; }
    public static void main(String[] a) {
        VoiceEnvelope e = new VoiceEnvelope(); List<int[]> got = new ArrayList<>(); List<Integer> at = new ArrayList<>(), no = new ArrayList<>(); VoiceEnvelope.Out out = (n, p, v) -> { no.add(n); at.add(p); got.add(v); };
        e.begin(16000, 2, 1); e.audio(tone(1600, .3), out); ok(got.size() == 1 && got.get(0).length == 2 && got.get(0)[0] > 70, "dois trechos de 50 ms com voz alta"); 
        e.audio(new byte[3200], out); ok(got.get(1)[1] == 0 && at.get(1) == 2, "pausa vira zero e a posição continua");
        byte[] t = tone(1600, .3); e.audio(Arrays.copyOf(t, 1601), out); e.audio(Arrays.copyOfRange(t, 1601, 3200), out); int k = got.size(); ok(got.get(k - 1)[got.get(k - 1).length - 1] > 70, "amostra partida entre dois pedaços não vira ruído");
        ok(VoiceEnvelope.level(32768 * .05) < VoiceEnvelope.level(32768 * .2), "mais volume, nível maior");
        e.begin(16000, 2, 1); e.audio(tone(800, .1), out); ok(no.get(no.size() - 1) == 1 && at.get(at.size() - 1) == 0, "segunda frase conta do zero"); ok(e.start() == 0 && e.start() == 1, "início do som casa com a ordem das frases");
        int c = got.size(); e.begin(16000, 4, 1); e.audio(new byte[6400], out); ok(got.size() == c, "formato desconhecido não inventa volume"); e.reset(); e.begin(22050, 2, 1); ok(e.start() == 0, "interrupção recomeça a contagem");
    }
}
