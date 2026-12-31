package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.Pacote;
/** A downloaded update that is still waiting must not hide a newer published one. */
public final class AtualizacaoTest {
    static int n = 0;
    static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    public static void main(String[] a) {
        ok(Pacote.baixar(315, 0, 347), "nada baixado, há versão nova");
        ok(!Pacote.baixar(347, 0, 347), "já está na publicada");
        ok(Pacote.baixar(315, 347, 359), "a 347 esperando instalação não pode esconder a 359");
        ok(!Pacote.baixar(315, 359, 359), "a publicada já está baixada");
        ok(!Pacote.baixar(315, 359, 347), "nunca troca o baixado por um mais antigo");
        System.out.println("PASS " + n + " verificações da atualização");
    }
}
