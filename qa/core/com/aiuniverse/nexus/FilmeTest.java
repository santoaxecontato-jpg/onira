package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.util.ArrayList;
import java.util.List;

/** The chain that makes a video (pedido de 01/01/2027): NVIDIA fails, pictures put together on the tablet deliver, the way is learned and told.
 *  Providers and the MP4 writer are simulated; nothing here proves a real key, model or the tablet's encoder. */
public final class FilmeTest {
    static void is(boolean b, String m) { if (!b) throw new AssertionError(m); }
    static long now = 1_767_000_000_000L;
    static class Falso implements Filme.Maos {
        Exception nvidia, imagem, montar; int falhaNaImagem; final List<String> chamadas = new ArrayList<>(), cenas = new ArrayList<>();
        public byte[] servico() throws Exception { chamadas.add("nvidia"); if (nvidia != null) throw nvidia; return new byte[]{1}; }
        public byte[] imagem(String d, String[] quem) throws Exception { chamadas.add("imagem"); cenas.add(d); if (imagem != null && cenas.size() > falhaNaImagem) throw imagem; quem[0] = "Cloudflare"; return new byte[]{2}; }
        public byte[] montar(List<byte[]> i, Filme.Plano p) throws Exception { chamadas.add("montar " + i.size()); if (montar != null) throw montar; return new byte[]{3}; }
    }
    static Fallback novo(Fallback.Historico h) { Fallback f = new Fallback(h); f.relogio = () -> now; f.sono = ms -> now += ms; return f; }
    static List<Fallback.Opcao> opcoes() { List<Fallback.Opcao> l = new ArrayList<>(); for (Catalogo.Item i : Catalogo.com("video-gerar")) l.add(Fallback.Opcao.de(i)); return l; }
    static Filme.Feito fazer(Fallback.Historico h, Falso m, List<Etapa> passos, byte[] foto) throws Exception {
        Fallback f = novo(h); if (passos != null) f.ouvinte = passos::add;
        Fallback.Pedido p = new Fallback.Pedido("video-1", Filme.CAPACIDADE, "gerar o vídeo"); p.prazo = 3_600_000; p.repetirSeAte = 60_000;
        return Filme.fazer(f, p, opcoes(), "ondas no mar", 4, false, foto, m);
    }
    static Exception erro(int code) { return new IllegalStateException(Criacao.erroNvidia(code, "vídeo")); }

    public static void main(String[] x) throws Exception {
        List<String> ids = new ArrayList<>(); for (Fallback.Opcao o : opcoes()) ids.add(o.id);
        is(ids.equals(java.util.Arrays.asList(Filme.NVIDIA, Filme.QUADROS)), "cadeia do catálogo: " + ids);

        Fallback.Historico h = new Fallback.Historico(); Falso m = new Falso(); m.nvidia = erro(404); List<Etapa> passos = new ArrayList<>();
        Filme.Feito r = fazer(h, m, passos, null);
        is(r.ok && r.caminho.equals(Filme.QUADROS) && r.imagens == 3 && m.chamadas.equals(java.util.Arrays.asList("nvidia", "imagem", "imagem", "imagem", "montar 3")), "NVIDIA 404 → imagens → montagem: " + m.chamadas);
        is(r.frase.startsWith("Não consegui na NVIDIA (") && r.frase.contains("erro 404") && r.frase.contains("3 imagens (Cloudflare) montadas em vídeo"), r.frase);
        StringBuilder t = new StringBuilder(); for (Etapa e : passos) t.append(e.tipo).append(' ');
        is(t.toString().trim().equals("INICIO FERRAMENTA FALHA TROCA FERRAMENTA ETAPA ETAPA ETAPA ETAPA CONCLUIDO"), "etapas: " + t);
        is(passos.get(passos.size() - 1).texto.equals(r.frase), "o fim do card diz o caminho");
        Progresso card = new Progresso(); for (Etapa e : passos) is(card.aceita(e), "o card aceita cada passo: " + e.tipo);
        System.out.println("PASS vídeo: NVIDIA 404 passa para imagens montadas no tablet e diz isso");

        // learned: next time the pictures go first, kept across a restart
        h = Fallback.Historico.de(h.json()); m = new Falso(); r = fazer(h, m, null, null);
        is(r.ok && !m.chamadas.contains("nvidia") && r.frase.startsWith("Fui direto ao caminho que funcionou da última vez"), "aprendeu: " + m.chamadas + " " + r.frase);
        Catalogo c = new Catalogo(id -> "", h::json);
        for (String s : new String[]{"como você fez o vídeo da última vez?", "OFOM, como você fez o último vídeo", "que caminho você usou no último vídeo"}) { Act a = c.read(s, true); is(a != null && c.run(a).startsWith("No último vídeo: Fui direto"), s); }
        is(c.read("como você faz um vídeo", true) == null && c.read("crie um vídeo de gatos", true) == null, "não toma outros pedidos");
        // after a week the usual order is tried again; NVIDIA working removes nothing it should not
        now += Fallback.Historico.MEIA_VIDA + 1; m = new Falso(); r = fazer(h, m, null, null);
        is(r.ok && r.caminho.equals(Filme.NVIDIA) && m.chamadas.equals(java.util.Arrays.asList("nvidia")) && r.frase.equals("Fiz o vídeo na NVIDIA."), "passada uma semana a NVIDIA volta: " + m.chamadas);
        System.out.println("PASS vídeo: aprende o caminho, usa primeiro, responde como fez e tenta a NVIDIA de novo depois de uma semana");

        // limit, passing failure, no setup: the next way is used, but nothing is learned
        for (Exception e : new Exception[]{erro(429), erro(500), erro(401)}) {
            h = new Fallback.Historico(); m = new Falso(); m.nvidia = e; r = fazer(h, m, null, null);
            is(r.ok && r.caminho.equals(Filme.QUADROS) && h.caminho(Filme.CAPACIDADE, now).isEmpty(), "não aprende com " + e.getMessage());
        }
        h = new Fallback.Historico(); m = new Falso(); m.nvidia = erro(429); fazer(h, m, null, null); is(h.descansaAte(Filme.NVIDIA, now) > now, "limite lembrado");
        // a slow passing failure is not asked again
        m = new Falso() { @Override public byte[] servico() throws Exception { now += 600_000; chamadas.add("nvidia"); throw new java.net.SocketTimeoutException(); } };
        r = fazer(new Fallback.Historico(), m, null, null); is(r.ok && m.chamadas.indexOf("nvidia") == m.chamadas.lastIndexOf("nvidia"), "não repete o pedido demorado: " + m.chamadas);
        System.out.println("PASS vídeo: limite, falha passageira e falta de permissão passam adiante sem virar aprendizado");

        h = new Fallback.Historico(); m = new Falso(); m.nvidia = erro(404); m.imagem = new IllegalStateException("limite gratuito do dia atingido"); m.falhaNaImagem = 2; r = fazer(h, m, null, null);
        is(r.ok && r.imagens == 2 && r.frase.contains("Saíram 2 das 3 imagens"), "com duas imagens já sai vídeo: " + r.frase);
        h = new Fallback.Historico(); m = new Falso(); m.nvidia = erro(404); m.imagem = new IllegalStateException("limite gratuito do dia atingido"); passos = new ArrayList<>(); r = fazer(h, m, passos, null);
        is(!r.ok && r.mp4 == null && r.frase.contains("Não consegui gerar o vídeo") && r.frase.contains("erro 404") && r.frase.contains("limite gratuito"), "tudo falha, diz os motivos: " + r.frase);
        is(passos.get(passos.size() - 1).tipo == Etapa.Tipo.DESISTENCIA && new Catalogo(id -> "", h::json).run(new Act("catalogo", "assunto", "video-como")).contains("Não consegui"), "o fim é dito e guardado");
        m = new Falso(); m.nvidia = erro(404); m.montar = new IllegalStateException("o codificador de vídeo do tablet não aceitou as imagens"); r = fazer(new Fallback.Historico(), m, null, null);
        is(!r.ok && r.frase.contains("codificador"), r.frase);
        System.out.println("PASS vídeo: quando nada funciona, a resposta diz os motivos");

        m = new Falso(); m.nvidia = erro(404); r = fazer(new Fallback.Historico(), m, null, new byte[]{9});
        is(r.ok && m.chamadas.equals(java.util.Arrays.asList("nvidia", "montar 1")) && r.frase.contains("sua foto em movimento"), "com foto não pede imagem a ninguém: " + m.chamadas);
        List<Fallback.Opcao> semNvidia = opcoes(); semNvidia.get(0).pronta = false; semNvidia.get(0).falta = "falta conectar NVIDIA em Ajustes"; m = new Falso();
        r = Filme.fazer(novo(new Fallback.Historico()), new Fallback.Pedido("v", Filme.CAPACIDADE, "gerar o vídeo"), semNvidia, "um gato", 8, true, null, m);
        is(r.ok && r.imagens == 6 && r.frase.startsWith("Sem a NVIDIA (falta conectar"), r.frase);
        Thread.currentThread().interrupt(); boolean parou = false; try { fazer(new Fallback.Historico(), new Falso() { @Override public byte[] servico() throws Exception { throw erro(404); } }, null, null); } catch (InterruptedException e) { parou = true; }
        is(parou, "cancelar para a cadeia"); Thread.interrupted();
        System.out.println("PASS vídeo: foto própria, sem NVIDIA ligada e cancelamento");

        // ---- frames and time ----
        for (int n = 1; n <= 6; n++) for (int s = 2; s <= 8; s++) for (boolean vert : new boolean[]{false, true}) {
            Filme.Plano p = Filme.Plano.de(n, s, vert); is(p.total >= s * 24 && p.total <= 9 * 24 + 6 && Math.min(p.largura, p.altura) == 720 && p.largura % 2 == 0, "duração " + n + " " + s + " " + p.total);
            int visto = 0; float[] ultimo = new float[n]; java.util.Arrays.fill(ultimo, -1);
            for (int i = 0; i < p.total; i++) {
                Filme.Quadro q = p.quadro(i); is(q.a >= visto && q.a < n && (q.b == -1 || q.b == q.a + 1), "ordem"); visto = q.a;
                is(q.ta >= ultimo[q.a] && q.ta <= 1, "movimento não volta"); ultimo[q.a] = q.ta;
                if (q.b >= 0) { is(q.alfa > 0 && q.alfa < 1 && q.tb >= ultimo[q.b], "transição"); ultimo[q.b] = q.tb; }
                for (int lado : new int[]{512, 1024}) { float[] m2 = Filme.movimento(q.a, q.ta, lado, lado, p.largura, p.altura); is(m2[1] <= 0.01f && m2[2] <= 0.01f && m2[1] + lado * m2[0] >= p.largura - 0.01f && m2[2] + lado * m2[0] >= p.altura - 0.01f, "a imagem cobre a tela toda"); }
            }
            is(visto == n - 1, "todas as imagens aparecem"); is(p.micros(24) == 1_000_000, "tempo");
        }
        is(Filme.y(0xFF000000) == 16 && Filme.y(0xFFFFFFFF) == 235 && Filme.u(0xFFFFFFFF) == 128 && Filme.v(0xFFFFFFFF) == 128 && Filme.v(0xFFFF0000) == 240 && Filme.u(0xFF0000FF) == 240, "cores");
        System.out.println("PASS vídeo: quadros, tempos, movimento e cores");
    }
}
