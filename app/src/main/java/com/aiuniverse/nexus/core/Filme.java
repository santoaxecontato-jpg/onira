package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.List;

/** Making a video by more than one way (core/Fallback, capacity "video-gerar"): a video service first and, when it does not deliver,
 *  3 to 6 free pictures put together on the tablet with slow movement. Here are the chain, the scenes, the timing of each frame and the colours;
 *  the calls and the MP4 (MontaVideo, MediaCodec) are made by whoever asks. No network, no Android. */
public final class Filme {
    private Filme() {}
    public static final String CAPACIDADE = "video-gerar", NVIDIA = "nvidia/video", QUADROS = "tablet/video-quadros";
    public static final int FPS = 24;

    /** What only the tablet can do. Every call may throw; the reason goes to the person. */
    public interface Maos {
        /** A ready MP4 made by the video service. */ byte[] servico() throws Exception;
        /** One picture by the free image chain. {@code quem[0]} receives the name of who made it. */ byte[] imagem(String descricao, String[] quem) throws Exception;
        /** Writes the MP4 of these pictures. */ byte[] montar(List<byte[]> imagens, Plano plano) throws Exception;
    }
    public static final class Feito {
        public boolean ok; public byte[] mp4; public String frase = "", caminho = "";
        /** Pictures used; 0 when the video service made it. */ public int imagens;
        /** Names of who made the pictures. */ public final List<String> autores = new ArrayList<>();
    }

    /** @param foto a picture of the person to animate, or null: with it, no picture is asked to anyone. */
    public static Feito fazer(Fallback f, Fallback.Pedido p, List<Fallback.Opcao> opcoes, String descricao, int segundos, boolean vertical, byte[] foto, Maos maos) throws InterruptedException {
        Feito r = new Feito(); Etapa.Ouvinte fora = f.ouvinte; String[] parcial = {""}; long agora = f.relogio.getAsLong();
        // The end is told here, with the way really used; the executor's own "pronto" and "desisti" are not shown.
        f.ouvinte = e -> { if (fora != null && e.tipo != Etapa.Tipo.CONCLUIDO && e.tipo != Etapa.Tipo.DESISTENCIA) fora.etapa(e); };
        String lembrado = f.historico.caminho(CAPACIDADE, agora);
        try {
            Fallback.Resultado<byte[]> x = f.executar(p, opcoes, (o, ajuste) -> {
                if (o.id.equals(NVIDIA)) { byte[] v = maos.servico(); if (v == null || v.length == 0) throw new Fallback.Falhou(Etapa.Falha.BAIXA_QUALIDADE, "a NVIDIA não devolveu o vídeo"); return v; }
                if (!o.id.equals(QUADROS)) throw new Fallback.Falhou(Etapa.Falha.SEM_CAPACIDADE, "ainda não sei chamar " + o.nome);
                List<byte[]> imagens = new ArrayList<>(); r.autores.clear(); parcial[0] = "";
                if (foto != null) imagens.add(foto);
                else {
                    int n = quantas(segundos);
                    for (int i = 0; i < n; i++) {
                        parar(); passo(fora, p, "Criando a imagem " + (i + 1) + " de " + n, o, f.relogio.getAsLong()); String[] quem = {""};
                        try { imagens.add(maos.imagem(cena(descricao, i, n), quem)); if (!quem[0].isEmpty() && !r.autores.contains(quem[0])) r.autores.add(quem[0]); }
                        catch (InterruptedException e) { throw e; }
                        catch (Exception e) {
                            // Two pictures or more already make a video; with less, this way failed.
                            if (imagens.size() < 2) throw e; parcial[0] = " Saíram " + imagens.size() + " das " + n + " imagens (" + Criacao.motivo(e) + ")."; break;
                        }
                    }
                }
                parar(); passo(fora, p, "Montando o vídeo no tablet", o, f.relogio.getAsLong());
                byte[] v = maos.montar(imagens, Plano.de(imagens.size(), segundos, vertical)); if (v == null || v.length == 0) throw new Fallback.Falhou(Etapa.Falha.INDISPONIVEL, "o tablet não conseguiu montar o vídeo");
                r.imagens = imagens.size(); return v;
            });
            if (x.fim != Fallback.Fim.FEITO) r.frase = x.texto + (x.motivos.isEmpty() || x.falta.isEmpty() || x.tentativas == 0 ? "" : " Também falta: " + String.join("; ", x.falta) + ".");
            else {
                r.ok = true; r.mp4 = x.valor; r.caminho = x.usada.id;
                String antes = x.motivos.isEmpty() ? "" : "Não consegui na NVIDIA (" + String.join("; ", x.motivos).replaceFirst("^[^:]*: ", "") + "); ";
                if (r.caminho.equals(NVIDIA)) { r.imagens = 0; r.frase = "Fiz o vídeo na NVIDIA."; }
                else {
                    String como = foto != null ? "fiz com a sua foto em movimento, montada no tablet." : "fiz com " + (r.imagens == 1 ? "1 imagem" : r.imagens + " imagens") + (r.autores.isEmpty() ? "" : " (" + String.join(" e ", r.autores) + ")") + " montadas em vídeo no tablet.";
                    if (antes.isEmpty()) antes = QUADROS.equals(lembrado) ? "Fui direto ao caminho que funcionou da última vez: " : x.falta.isEmpty() ? "" : "Sem a NVIDIA (" + String.join("; ", x.falta).replaceFirst("^[^:]*: ", "") + "), ";
                    r.frase = antes + como + parcial[0] + " É animação de imagens paradas, não um vídeo filmado.";
                }
                r.frase = Character.toUpperCase(r.frase.charAt(0)) + r.frase.substring(1);
            }
        } finally { f.ouvinte = fora; }
        f.historico.anotar(CAPACIDADE, r.frase, f.relogio.getAsLong());
        if (fora != null) fora.etapa(new Etapa(p.tarefa, r.ok ? Etapa.Tipo.CONCLUIDO : Etapa.Tipo.DESISTENCIA, r.frase, "", 0, 0, r.ok ? null : Etapa.Falha.INDISPONIVEL, f.relogio.getAsLong()));
        return r;
    }
    private static void parar() throws InterruptedException { if (Thread.currentThread().isInterrupted()) throw new InterruptedException(); }
    private static void passo(Etapa.Ouvinte o, Fallback.Pedido p, String texto, Fallback.Opcao op, long quando) { if (o != null) o.etapa(new Etapa(p.tarefa, Etapa.Tipo.ETAPA, texto, op.nome, 0, -1, null, quando)); }

    /* ---- the scenes ---- */
    public static int quantas(int segundos) { return segundos <= 4 ? 3 : segundos <= 6 ? 4 : segundos == 7 ? 5 : 6; }
    private static final String[] PLANOS = {"wide establishing shot", "medium shot, a moment later", "close-up detail", "view from a slightly different angle", "low angle view, a moment later", "final wide view"};
    /** The same subject and style in every picture; only the framing and the moment change. */
    public static String cena(String descricao, int i, int n) {
        String d = descricao.length() > 1500 ? descricao.substring(0, 1500) : descricao;
        return d + ". Frame " + (i + 1) + " of " + n + " of one short film: " + PLANOS[i == n - 1 && n > 1 ? PLANOS.length - 1 : i % (PLANOS.length - 1)] + ". Same subject, same place, same colors, same lighting and same art style in all frames. No text.";
    }

    /* ---- the timing ---- */
    /** One moment of the video: picture {@code a} with its movement and, during a transition, picture {@code b} over it with {@code alfa} 0..1. */
    public static final class Quadro {
        public final int a, b; public final float ta, tb, alfa;
        Quadro(int a, float ta, int b, float tb, float alfa) { this.a = a; this.ta = ta; this.b = b; this.tb = tb; this.alfa = alfa; }
    }
    public static final class Plano {
        public final int imagens, largura, altura, porImagem, transicao, total;
        private Plano(int n, int w, int h, int porImagem, int transicao) { imagens = n; largura = w; altura = h; this.porImagem = porImagem; this.transicao = transicao; total = porImagem * n; }
        /** 720p, at least one and a half second per picture. */
        public static Plano de(int imagens, int segundos, boolean vertical) {
            if (imagens < 1) throw new IllegalArgumentException("sem imagem");
            int quadros = Math.max(Math.max(2, Math.min(8, segundos)) * FPS, imagens * FPS * 3 / 2), cada = (quadros + imagens - 1) / imagens;
            return new Plano(imagens, vertical ? 720 : 1280, vertical ? 1280 : 720, cada, imagens > 1 ? FPS / 2 : 0);
        }
        public long micros(int i) { return i * 1_000_000L / FPS; }
        /** Each picture moves from the start of its turn (and of the fade before it) to its end, without jumping. */
        public Quadro quadro(int i) {
            int k = Math.min(imagens - 1, i / porImagem), dentro = i - k * porImagem, resta = porImagem - dentro;
            float vida = porImagem + transicao, ta = Math.min(1f, (dentro + (k > 0 ? transicao : 0)) / vida);
            if (k == imagens - 1 || resta > transicao) return new Quadro(k, ta, -1, 0, 0);
            int passou = transicao - resta; return new Quadro(k, ta, k + 1, passou / vida, (passou + 1f) / (transicao + 1f));
        }
    }
    /** Zoom and pan of picture number {@code k} at {@code t} 0..1: {scale, x, y} to draw it; it always covers the whole frame. */
    public static float[] movimento(int k, float t, int lado, int alto, int largura, int altura) {
        float s = t * t * (3 - 2 * t), cobre = Math.max((float) largura / lado, (float) altura / alto);
        float zoom = k % 2 == 0 ? 1.04f + 0.14f * s : 1.18f - 0.14f * s, escala = cobre * zoom, sobraX = lado * escala - largura, sobraY = alto * escala - altura;
        float de = k % 4 < 2 ? 0.25f : 0.75f, fx = de + (1 - 2 * de) * s, fy = k % 3 == 0 ? 0.5f : k % 3 == 1 ? 0.35f + 0.3f * s : 0.65f - 0.3f * s;
        return new float[]{escala, -sobraX * fx, -sobraY * fy};
    }

    /* ---- colours, BT.601 limited range, what the H.264 encoder expects ---- */
    public static int y(int argb) { return ((66 * (argb >> 16 & 255) + 129 * (argb >> 8 & 255) + 25 * (argb & 255) + 128) >> 8) + 16; }
    public static int u(int argb) { return ((-38 * (argb >> 16 & 255) - 74 * (argb >> 8 & 255) + 112 * (argb & 255) + 128) >> 8) + 128; }
    public static int v(int argb) { return ((112 * (argb >> 16 & 255) - 94 * (argb >> 8 & 255) - 18 * (argb & 255) + 128) >> 8) + 128; }
}
