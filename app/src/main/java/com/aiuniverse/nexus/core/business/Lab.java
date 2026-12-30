package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import java.util.Map;

/** Experiments: how many cases are needed, and what the result allows one to say. */
public final class Lab {
    private Lab() {}
    static final String[] NEEDS = {"problema","hipotese","objetivo","indicador","protecao","comparacao","dias","orcamento","sucesso","parada"};
    static String missing(Map<String,Object> e) { StringBuilder b = new StringBuilder(); for (String k : NEEDS) if (Json.str(e.get(k)).isEmpty()) b.append(b.length() == 0 ? "" : ", ").append(k); return b.toString(); }
    /** Cases per side to notice a relative change of {@code lift} over rate {@code base}, 95% confidence and 80% power. */
    public static long sample(double base, double lift) { double p2 = base * (1 + lift), z = 1.96 + 0.84, v = base * (1 - base) + p2 * (1 - p2); return base <= 0 || p2 >= 1 || lift == 0 ? -1 : (long) Math.ceil(z * z * v / Math.pow(p2 - base, 2)); }
    /** Compares two rates. The wording never goes beyond what the numbers support. @param guard protection indicator got worse */
    public static String verdict(long n1, long c1, long n2, long c2, boolean guard, boolean random) {
        if (n1 <= 0 || n2 <= 0 || c1 > n1 || c2 > n2 || c1 < 0 || c2 < 0) return "inválido: os números não fecham"; double p1 = (double) c1 / n1, p2 = (double) c2 / n2; if (Math.min(c1, c2) < 5 || Math.min(n1 - c1, n2 - c2) < 5) return "inconclusivo: poucos resultados de um dos lados"; double p = (double) (c1 + c2) / (n1 + n2), z = (p2 - p1) / Math.sqrt(p * (1 - p) * (1.0 / n1 + 1.0 / n2));
        if (Math.abs(z) < 1.96) return "inconclusivo: a diferença cabe no acaso"; if (guard) return "não adotar: o indicador principal mudou, mas o de proteção piorou"; if (z < 0) return "piorou: a versão nova rendeu menos"; return random ? "melhorou: diferença difícil de explicar pelo acaso" : "sinal positivo: sem divisão ao acaso, outra causa pode explicar"; }
}
