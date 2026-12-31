package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.Criacao;
import java.util.Arrays;
/** A retired model in the list answers 404 last and hides the real reason (the daily limit, for one). */
public final class VisaoTest {
    static int n = 0;
    static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    public static void main(String[] a) {
        ok(Criacao.VISAO_GROQ.length > 0, "há um modelo de visão");
        // https://console.groq.com/docs/deprecations — shut down on 14/09/2026
        ok(!Arrays.asList(Criacao.VISAO_GROQ).contains("qwen/qwen3.6-27b"), "qwen3.6-27b foi desligado pela Groq");
        System.out.println("PASS " + n + " verificações dos modelos de visão");
    }
}
