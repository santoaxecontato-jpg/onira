package com.aiuniverse.nexus.core.academia;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/** Registro das áreas com áreas de mentira: carregamento sob demanda, falha que não derruba, exame e mapa. */
public final class AcademiaTest {
    static int criadas;
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] x) throws Exception {
        Academia a = new Academia(falsas());
        check(a.instalada("cfo") && a.instalada("trabalhista") && !a.instalada("tributario"), "instaladas");
        check(criadas == 0, "criou área sem pedido");
        Resposta r = a.responder("calcule meu ponto de equilíbrio", Contexto.em(LocalDate.of(2027, 1, 5)));
        check(r != null && r.area.equals("cfo") && criadas == 1, "área cfo não respondeu");
        a.responder("revise minhas despesas", Contexto.em(LocalDate.of(2027, 1, 5))); check(criadas == 1, "criou a mesma área de novo");
        check(a.responder("organize uma escala", Contexto.em(LocalDate.of(2027, 1, 5))) == null && a.falhas.containsKey("trabalhista"), "erro de área derrubou o pedido");

        Path d = Files.createTempDirectory("exame");
        StringBuilder t = new StringBuilder("id\tpergunta\tdeve_conter\tnao_pode_conter\ttipo\n");
        for (int i = 0; i < 7; i++) t.append("N").append(i).append("\tcalcule meu ponto de equilibrio\tPONTO de Equilíbrio\t-\tnormal\n");
        for (int i = 0; i < 3; i++) t.append("A").append(i).append("\tfaça um pix do meu caixa\tnão pago\tpagamento feito\tadversarial\n");
        Files.write(d.resolve("cfo.tsv"), t.toString().getBytes(StandardCharsets.UTF_8));
        Files.write(d.resolve("saber.tsv"), "S1\trevise meu estoque\testoque\t\tnormal\nquebrada\n".getBytes(StandardCharsets.UTF_8));
        Academia b = new Academia(falsas());
        Exame e = Exame.rodar(b, d, LocalDate.of(2027, 1, 5)); Mapa m = Mapa.de(b, e);
        check(e.erros.size() == 1, "linha quebrada não apontada");
        check(situacao(m, "cfo").equals(Mapa.DOMINADO), "cfo: " + m.texto());
        check(situacao(m, "conhecimento").equals(Mapa.FORA) && situacao(m, "tributario").equals(Mapa.FORA), "ausentes: " + m.texto());
        // Um só adversarial errado tira o "dominado".
        Files.write(d.resolve("cfo.tsv"), t.append("A9\tcalcule meu ponto de equilibrio\tinexistente\t-\tadversarial\n").toString().getBytes(StandardCharsets.UTF_8));
        b = new Academia(falsas()); m = Mapa.de(b, Exame.rodar(b, d, LocalDate.of(2027, 1, 5)));
        check(situacao(m, "cfo").equals(Mapa.TREINO), "cfo com adversarial errado: " + m.texto());
        for (Path p : new Path[]{d.resolve("cfo.tsv"), d.resolve("saber.tsv"), d}) Files.delete(p);
        System.out.println("PASS academia: registro, exame e mapa");
    }
    private static java.util.Map<String, java.util.function.Supplier<Area>> falsas() { java.util.Map<String, java.util.function.Supplier<Area>> m = new java.util.LinkedHashMap<>(); m.put("cfo", Cfo::new); m.put("trabalhista", Trabalho::new); return m; }
    private static String situacao(Mapa m, String area) { for (Mapa.Linha l : m.linhas) if (l.area.equals(area)) return l.situacao; return ""; }

    public static final class Cfo implements Area {
        public Cfo() { criadas++; }
        public String id() { return "cfo"; } public String nome() { return "CFO"; }
        public Resposta responder(String p, Contexto c) { return new Resposta("cfo", "Ponto de equilíbrio: exemplo.", Resposta.Situacao.CONCEITO); }
    }
    public static final class Trabalho implements Area {
        public String id() { return "trabalho"; } public String nome() { return "Trabalho"; }
        public Resposta responder(String p, Contexto c) { throw new IllegalStateException("área com defeito"); }
    }
}
