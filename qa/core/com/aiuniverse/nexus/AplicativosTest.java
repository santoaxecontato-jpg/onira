package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.util.*;

/** Install, remove, open and close are hers; and what only looks like it is left alone. */
public final class AplicativosTest {
    static final TestEnv E = new TestEnv(); static int n;
    static void ok(boolean b, String m) { n++; if (!b) throw new AssertionError(m); }
    static String v(String s) { Aplicativos.Lido p = Aplicativos.ler(s, E::app, E::panel); if (p == null) return "-"; if (!p.falta.isEmpty()) return "? " + p.falta; StringBuilder b = new StringBuilder(); for (Act a : p.acts) b.append(b.length() == 0 ? "" : " ").append(a.tool).append(":").append(a.arg("nome")); return b.toString(); }
    public static void main(String[] x) throws Exception {
        String[] open = {"", "Fom, ", "fon ", "quero que você ", "você pode ", "eu preciso que você "}, end = {"", " pra mim", " por favor", " agora", " no tablet"};
        for (String a : open) for (String z : end) { ok(v(a + "instale o CapCut" + z).equals("instalar_app:capcut"), a + z + v(a + "instale o CapCut" + z)); ok(v(a + "desinstale o TikTok" + z).equals("desinstalar_app:tiktok"), a + z); ok(v(a + "abra o Spotify" + z).equals("abrir_app:spotify"), a + z); ok(v(a + "feche o YouTube" + z).equals("fechar_app:youtube"), a + z); }
        String[][] t = {{"feche o caixa", "-"}, {"fecha a janela", "-"}, {"feche o pedido da Ana", "-"}, {"apague a foto da praia", "-"}, {"apague o arquivo relatório", "-"}, {"exclua a tarefa de hoje", "-"}, {"baixe o volume", "-"}, {"baixa o som", "-"}, {"baixe o relatório de vendas", "-"}, {"não instale o CapCut", "-"}, {"como instalo um aplicativo", "-"},
            {"abra a agenda de amanhã", "-"}, {"abra as finanças", "-"}, {"abra o painel de empresas", "-"}, {"vá para o painel", "-"}, {"rode o modo trabalho", "-"}, {"mostre os aplicativos", "-"}, {"quando eu instalar o Waze me avise", "-"}, {"tire uma foto", "-"}, {"remova o produto da vitrine", "-"}, {"mate a saudade", "-"}, {"atualize o painel", "-"}, {"instale o Ollama no computador", "-"}, {"entre em contato com a Ana", "-"}, {"feche o vídeo", "-"},
            {"desinstale TikTok, Waze e Netflix", "desinstalar_app:tiktok desinstalar_app:waze desinstalar_app:netflix"}, {"feche tudo", "fechar_app:todos"}, {"abre meu Instagram", "abrir_app:instagram"}, {"abra a Play Store", "abrir_app:play store"}, {"baixe o aplicativo Meu Ônibus", "instalar_app:meu onibus"}};
        for (String[] p : t) ok(v(p[0]).equals(p[1]), p[0] + " → " + v(p[0]) + "; quer " + p[1]);
        // The name in the next sentence, once and only for a while.
        Bench b = new Bench(new TestEnv()); Core c = new Core(b, new Store.Ram()); Core.Answer r = c.handle("quero instalar um aplicativo", true); ok(r.text.startsWith("Qual aplicativo"), r.text); b.clock += 5000;
        r = c.handle("Meu Ônibus", true); ok(r.handled && r.result.receipts.get(0).act.tool.equals("instalar_app") && r.result.receipts.get(0).act.arg("nome").equals("meu onibus"), "o nome depois da pergunta: " + r.text);
        c.handle("desinstalar um aplicativo", true); b.clock += 5000; r = c.handle("deixa pra lá", true); ok(r.result == null || r.result.receipts.isEmpty() || !r.result.receipts.get(0).act.tool.contains("instalar"), "desistir"); b.clock += 5000; r = c.handle("TikTok", true); ok(r.result == null || r.result.receipts.isEmpty() || !r.result.receipts.get(0).act.tool.equals("desinstalar_app"), "desistiu: não desinstala depois");
        c.handle("desinstalar um aplicativo", true); b.clock += 200_000; r = c.handle("TikTok", true); ok(r.result == null || r.result.receipts.isEmpty() || !r.result.receipts.get(0).act.tool.equals("desinstalar_app"), "passou do tempo");
        ok(Aplicativos.certo("abra o capcut", "capcut") && Aplicativos.certo("abra o aplicativo Fulano", "fulano") && !Aplicativos.certo("abra a planilha de vendas", "planilha de vendas"), "o que é aplicativo com certeza");
        System.out.println("PASS aplicativos: " + n + " pedidos de instalar, desinstalar, abrir e fechar");
    }
}
