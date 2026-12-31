package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.Novidades;
import java.util.*;
/** A round that could not read one agent file must not make its notices look new again. */
public final class NovidadesTest {
    static int n = 0;
    static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static Set<String> of(String... a) { return new LinkedHashSet<>(Arrays.asList(a)); }
    public static void main(String[] a) {
        ok(Novidades.avisadas(of("a", "b"), of("a"), true).equals(of("a", "b")), "leitura falhou: o aviso b não pode ser esquecido");
        ok(Novidades.avisadas(of("a", "b"), of("a"), false).equals(of("a")), "leitura completa: o que saiu do painel é esquecido");
        ok(Novidades.avisadas(of(), of("c"), true).equals(of("c")), "primeira vez");
        Set<String> s = of(); for (int i = 0; i < 1000; i++) s = Novidades.avisadas(s, of("id" + i), true);
        ok(s.size() <= 400 && s.contains("id999"), "com falha que não passa, a lista não cresce sem fim: " + s.size());
        System.out.println("PASS " + n + " verificações dos avisos já dados");
    }
}
