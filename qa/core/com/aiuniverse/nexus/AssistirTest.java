package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.util.*;

/** Which video was asked for, and which file it is. */
public final class AssistirTest {
    static void eq(Object a, Object b, String w) { if (!Objects.equals(a, b)) throw new AssertionError(w + ": esperado " + b + ", veio " + a); }
    static String v(String s) { Act a = Assistir.ler(s); return a == null ? "-" : a.tool + a.args; }
    public static void main(String[] x) {
        String[][] t = {{"reproduza o último vídeo", "reproduzir_video{ultimo=sim}"}, {"abra o vídeo mais recente da câmera", "reproduzir_video{onde=camera, ultimo=sim}"}, {"reproduza o vídeo chamado Aniversário da Ana", "reproduzir_video{nome=Aniversário da Ana}"},
            {"toca o vídeo que eu gravei", "reproduzir_video{onde=camera}"}, {"mostra o vídeo que você criou", "reproduzir_video{onde=criados}"}, {"abra o vídeo que baixei", "reproduzir_video{onde=baixados}"}, {"quero ver a gravação da tela", "reproduzir_video{onde=tela}"},
            {"reproduza um vídeo", "reproduzir_video{}"}, {"meus vídeos", "reproduzir_video{listar=sim}"}, {"feche o vídeo", "reproduzir_video{acao=fechar}"}, {"pause o vídeo", "midia{acao=pausar}"},
            {"assista https://exemplo.com.br/a.mp4", "reproduzir_video{url=https://exemplo.com.br/a.mp4}"}, {"quero ver o vídeo de samba no YouTube", "abrir_link{url=https://www.youtube.com/results?search_query=samba}"},
            {"crie um vídeo de um gato", "-"}, {"faça um vídeo", "-"}, {"grave um vídeo da tela", "-"}, {"mostre os vídeos recomendados", "-"}, {"abra o editor de vídeo", "-"}, {"abra o vídeo e resuma", "-"}, {"aumente o volume do vídeo", "-"}, {"http://exemplo.com/a.mp4", "-"}, {"apague o vídeo da festa", "-"}, {"abra uma chamada de vídeo", "-"}, {"leia https://exemplo.com.br/noticia", "-"}};
        for (String[] p : t) eq(v(p[0]), p[1], p[0]);
        List<String> f = Arrays.asList("VID_2026.mp4", "Aniversário_Ana_2025.mp4", "aniversario-ana.mov", "Entrega do pedido.mp4");
        eq(Assistir.escolher("aniversário da Ana", f), Arrays.asList(1, 2), "nome"); eq(Assistir.escolher("entrega pedido janeiro", f), Arrays.asList(3), "quase"); eq(Assistir.escolher("praia", f), Collections.emptyList(), "nenhum");
        eq(Assistir.lugar("camera", "DCIM/Camera/a.mp4"), true, "câmera"); eq(Assistir.lugar("camera", "Movies/a.mp4"), false, "não câmera"); eq(Assistir.lugar("criados", "NEXUS/Videos/a.mp4"), true, "criados"); eq(Assistir.lugar("tela", "Movies/ONIRA/a.mp4"), true, "tela"); eq(Assistir.lugar("baixados", "Download/a.mp4"), true, "baixados");
        System.out.println("PASS assistir: " + t.length + " pedidos de vídeo");
    }
}
