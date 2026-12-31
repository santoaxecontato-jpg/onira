package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** "Ela não conseguiu fazer imagem nem vídeo" (31/12/2026): the request reaches the tool without depending on a model, and the real reason is said.
 *  Providers are simulated; nothing here proves that a real key or a real model works. */
public final class CriacaoTest {
    static void is(boolean b, String m) { if (!b) throw new AssertionError(m); }
    static Fallback.Opcao op(String id, String nome, Catalogo.Classe c, boolean ready) { Fallback.Opcao o = new Fallback.Opcao(id, nome, c, "imagem-gerar"); o.pronta = ready; if (!ready) o.falta = "falta conectar " + nome + " em Ajustes"; return o; }
    public static void main(String[] x) throws Exception {
        // The request: none of these depends on a model finding the tool.
        String[][] yes = {{"faça uma imagem de um gato de chapéu", "criar_imagem", "um gato de chapéu"}, {"ONIRA, gere uma imagem de uma vela aromática.", "criar_imagem", "uma vela aromática"},
            {"me faz um desenho de uma casa na praia", "criar_imagem", "desenho: uma casa na praia"}, {"desenhe um dragão azul", "criar_imagem", "um dragão azul"},
            {"quero uma imagem de um pôr do sol horizontal", "criar_imagem", "um pôr do sol"}, {"você pode criar uma arte para a Santo Axé?", "criar_imagem", "arte: para a Santo Axé"},
            {"crie um vídeo de ondas no mar", "criar_video", "ondas no mar"}, {"faça um vídeo de 6 segundos vertical de uma vela acesa", "criar_video", "uma vela acesa"}};
        for (String[] p : yes) { Criacao.Pedido c = Criacao.ler(p[0]); is(c != null && c.ferramenta.equals(p[1]) && c.descricao.equals(p[2]), p[0] + " → " + (c == null ? "nada" : c.ferramenta + " \"" + c.descricao + "\"")); }
        Criacao.Pedido v = Criacao.ler("faça um vídeo de 6 segundos vertical de uma vela acesa"); is(v.segundos == 6 && v.formato.equals("vertical"), "segundos e formato");
        is(Criacao.ler("quero uma imagem de um pôr do sol horizontal").formato.equals("horizontal"), "formato da imagem");
        // What needs the conversation, another step or is not about creating stays where it was.
        for (String s : new String[]{"crie uma imagem disso", "faça uma imagem para o meu post", "gere uma imagem de um bolo e mande para a Ana", "crie um logo para minha loja", "você consegue criar imagens?",
                "faça uma imagem", "quero um vídeo de gatinhos", "faça uma foto de mim", "tire uma foto", "como faço uma imagem de capa?", "crie um comando chamado foto", "faça um resumo da imagem", "crie um vídeo a partir da última foto", "abra o vídeo do casamento", "crie uma rotina de imagem", ""})
            is(Criacao.ler(s) == null, "não devia tomar: " + s);
        System.out.println("PASS pedido claro de imagem ou vídeo não depende da IA escolher a ferramenta");

        // The reason, as it was not said before: "a NVIDIA respondeu com erro 404".
        for (int code : new int[]{404, 410}) { String m = Criacao.erroNvidia(code, "imagem"); is(m.contains("não está disponível") && m.contains(String.valueOf(code)), m); is(Fallback.tipo(new IllegalStateException(m)) == Etapa.Falha.INDISPONIVEL, "tipo de " + code); }
        is(Fallback.tipo(new IllegalStateException(Criacao.erroNvidia(401, "vídeo"))) == Etapa.Falha.CONFIGURACAO, "chave sem acesso");
        is(Fallback.tipo(new IllegalStateException(Criacao.erroNvidia(429, "imagem"))) == Etapa.Falha.LIMITE, "limite");
        System.out.println("PASS cada erro da NVIDIA diz o motivo");

        Fallback f = new Fallback(null); f.sono = ms -> {}; List<String> asked = new ArrayList<>();
        Fallback.Resultado<String> r = f.executar(new Fallback.Pedido("t1", "imagem-gerar", "gerar a imagem"), Arrays.asList(op("nvidia/imagem", "NVIDIA", Catalogo.Classe.TESTE, true), op("cloudflare/imagem", "Cloudflare", Catalogo.Classe.GRATIS, true)),
                (o, a) -> { asked.add(o.id); if (o.id.startsWith("nvidia")) throw new IllegalStateException(Criacao.erroNvidia(404, "imagem")); return "jpg"; });
        is(r.fim == Fallback.Fim.FEITO && asked.equals(Arrays.asList("nvidia/imagem", "cloudflare/imagem")), "modelo fora do ar na NVIDIA passa à Cloudflare: " + asked);
        System.out.println("PASS modelo fora do ar na NVIDIA passa à Cloudflare");

        r = f.executar(new Fallback.Pedido("t2", "imagem-gerar", "gerar a imagem"), Arrays.asList(op("nvidia/imagem", "NVIDIA", Catalogo.Classe.TESTE, true), op("cloudflare/imagem", "Cloudflare", Catalogo.Classe.GRATIS, false)),
                (o, a) -> { throw new IllegalStateException(Criacao.erroNvidia(404, "imagem")); });
        String said = Criacao.comSaida(r.texto, false), shown = Criacao.motivo(new IllegalStateException(said));
        is(r.fim == Fallback.Fim.DESISTIU && shown.contains("erro 404") && shown.endsWith("adicione a Cloudflare Workers AI em Ajustes."), "sem Cloudflare diz o motivo e a saída: " + shown);
        is(shown.length() > 180 && shown.equals(said), "o motivo chega inteiro (antes cortava em 180 letras)");
        is(Criacao.comSaida("x", true).equals("x"), "com Cloudflare ligada não sugere ligar");
        is(Criacao.motivo(new IllegalStateException("PERMISSAO: ative o acesso aos arquivos")).equals("Ative o acesso aos arquivos"), "permissão sem a marca interna");
        System.out.println("PASS sem segunda ferramenta, ela diz o motivo inteiro e o que ligar");
    }
}
