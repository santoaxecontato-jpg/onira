package com.aiuniverse.nexus;
import org.json.*; import java.nio.file.*; import java.util.*;
/** Scores the lab transcriptions with the same rules the app uses. Usage: Nota <lab folder> */
public class Nota {
    static String pc(double x) { return String.format(Locale.ROOT, "%5.1f%%", 100 * x); }
    public static void main(String[] a) throws Exception {
        Path d = Paths.get(a[0]); JSONArray it = new JSONObject(Files.readString(d.resolve("itens.json"))).getJSONArray("itens"); JSONObject res = new JSONObject(Files.readString(d.resolve("resultados.json"))); Set<String> common = new HashSet<>(Files.readAllLines(Paths.get("app/src/main/assets/palavras-pt.txt")));
        System.out.printf("%-26s | %-22s | %-52s%n%-26s | %7s %6s | %7s %7s %7s %7s %7s %6s%n", "", "vozes reais", "50 frases do NEXUS (cru → corrigido)", "motor", "erro", "ordem", "erro", "corr.", "nomes", "corr.", "ordem", "s/fr");
        for (String m : new TreeSet<>(res.keySet())) { JSONObject r = res.getJSONObject(m); double w = 0, o = 0, x = 0, y = 0, nx = 0, ny = 0, ox = 0, s = 0; int n = 0, k = 0, kn = 0, all = 0, broke = 0, fixed = 0, perfect = 0;
            for (int i = 0; i < it.length(); i++) { JSONObject q = it.getJSONObject(i), g = r.optJSONObject(q.getString("f")); if (g == null) continue; String t = g.getString("t"), ref = q.getString("ref"), f = VoiceLogic.fix(t, VoiceLogic.BASE, new HashMap<>(), common).text; s += g.getDouble("s"); all++; double u = VoiceLogic.wer(ref, t), v = VoiceLogic.wer(ref, f); if (v > u) { broke++; if (a.length > 1) System.out.println("PIOROU " + t + " → " + f); } if (v < u) fixed++;
                if (q.getString("tipo").equals("real")) { w += Math.min(1, u); o += VoiceLogic.order(ref, t); n++; continue; } x += Math.min(1, u); y += Math.min(1, v); ox += VoiceLogic.order(ref, f); if (v == 0) perfect++; k++; double p = VoiceLogic.names(q.optString("nomes"), t); if (p >= 0) { nx += p; ny += VoiceLogic.names(q.optString("nomes"), f); kn++; } if (a.length > 1 && a[1].equals(m) && v > 0) System.out.println(ref + "\n   " + t + "\n   " + f); }
            System.out.printf("%-26s | %7s %6s | %7s %7s %7s %7s %7s %6.1f  consertou %d, piorou %d, perfeitas %d/%d%n", m, n == 0 ? "-" : pc(w / n), n == 0 ? "-" : pc(o / n), pc(x / Math.max(1, k)), pc(y / Math.max(1, k)), pc(nx / Math.max(1, kn)), pc(ny / Math.max(1, kn)), pc(ox / Math.max(1, k)), s / Math.max(1, all), fixed, broke, perfect, k); }
    }
}
