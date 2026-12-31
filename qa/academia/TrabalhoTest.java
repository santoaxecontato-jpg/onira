import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.academia.Contexto;
import com.aiuniverse.nexus.core.academia.Escala;
import com.aiuniverse.nexus.core.academia.Folha;
import com.aiuniverse.nexus.core.academia.Resposta;
import com.aiuniverse.nexus.core.academia.Trabalho;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/** Testes de trabalho/RH. Só JDK, sem rede. Pessoas e valores inventados. */
public final class TrabalhoTest {
    private static int ok, falhas;
    private static void certo(boolean b, String o) { if (b) ok++; else { falhas++; System.out.println("FALHOU: " + o); } }
    private static BigDecimal n(String s) { return new BigDecimal(s); }
    private static void igual(BigDecimal a, String b, String o) { certo(a != null && a.compareTo(n(b)) == 0, o + ": " + a + " != " + b); }
    private static LocalDate d(String s) { return LocalDate.parse(s); }

    private static Escala.Pedido pedido(int t, int f, int liquido, int intervalo, int pessoas, String data) {
        Escala.Pedido p = new Escala.Pedido();
        p.ciclo = Escala.ciclo(t, f); p.intervalo = intervalo; p.permanencia = liquido + intervalo; p.pessoas = pessoas; p.data = d(data);
        return p;
    }
    private static boolean tem(List<String> l, String t) { for (String s : l) if (s.contains(t)) return true; return false; }

    public static void main(String[] args) throws Exception {
        // limites por data
        certo(Escala.Limites.em(d("2026-12-15")).semanaMin == 44 * 60 && Escala.Limites.em(d("2026-12-15")).folgas == 1, "44h antes");
        certo(Escala.Limites.em(d("2026-12-16")).semanaMin == 42 * 60 && Escala.Limites.em(d("2026-12-16")).folgas == 2, "42h");
        certo(Escala.Limites.em(d("2027-12-16")).semanaMin == 40 * 60, "40h");

        Escala.Resultado r = Escala.simular(pedido(6, 1, 440, 60, 4, "2026-06-01"));
        certo(r.violacoes.isEmpty() && r.maiorSemana == 2640 && r.folgasMin == 1 && r.seguidosMax <= 6 + 6, "6x1 antes da EC: " + r.violacoes + r.seguidosMax);
        r = Escala.simular(pedido(6, 1, 420, 60, 4, "2027-01-04"));
        certo(tem(r.violacoes, "folga") || tem(r.atencoes, "folga"), "6x1 depois da EC é apontada: " + r.violacoes + r.atencoes);
        certo(tem(r.violacoes, "folga"), "6x1 semana fixa viola");
        r = Escala.simular(pedido(5, 2, 504, 60, 4, "2026-12-31"));
        certo(r.violacoes.isEmpty() && r.maiorSemana == 2520 && r.folgasMin == 2 && r.seguidosMax < 7, "5x2 ok: " + r.violacoes + " " + r.seguidosMax);
        r = Escala.simular(pedido(5, 2, 504, 60, 1, "2027-12-20"));
        certo(tem(r.violacoes, "40h"), "8h24 viola com 40h");
        r = Escala.simular(pedido(7, 0, 360, 15, 2, "2026-12-31"));
        certo(tem(r.violacoes, "sem repouso") && tem(r.violacoes, "todos os dias"), "7x0: " + r.violacoes);
        r = Escala.simular(pedido(12, 2, 480, 60, 1, "2026-06-01"));
        certo(tem(r.violacoes, "dias seguidos"), "12x2 sem repouso: " + r.violacoes);
        r = Escala.simular(pedido(1, 1, 660, 60, 2, "2026-12-31"));
        certo(r.violacoes.isEmpty() && r.mediaSemana == 2310 && tem(r.atencoes, "59-A"), "12x36 com intervalo: " + r.violacoes + r.mediaSemana);
        r = Escala.simular(pedido(1, 1, 720, 0, 1, "2027-12-20"));
        certo(tem(r.violacoes, "Intervalo") && tem(r.atencoes, "Média de 42h"), "12x36 sem intervalo em 40h: " + r.violacoes + r.atencoes);
        r = Escala.simular(pedido(5, 2, 780, 60, 1, "2026-12-31"));
        certo(tem(r.violacoes, "11h") && tem(r.violacoes, "10h"), "interjornada: " + r.violacoes);
        Escala.Pedido p = pedido(5, 2, 504, 60, 4, "2026-12-31"); p.abre[6] = false; p.minimoPorDia = 4; p.comercio = true;
        r = Escala.simular(p);
        certo(r.cobertura[6] == 0 && r.cobertura[0] == 3 && tem(r.atencoes, "abaixo do mínimo") && r.domingosLivres == r.semanas, "cobertura: " + r.cobertura[0]);
        p.minimoPorDia = 3; r = Escala.simular(p);
        certo(!tem(r.atencoes, "Cobertura"), "3 por dia com 4 pessoas");
        p = pedido(5, 2, 504, 60, 6, "2026-12-31"); p.comercio = true; r = Escala.simular(p);
        certo(r.violacoes.isEmpty() && r.domingosLivres >= r.semanas / 3 && r.seguidosMax < 14, "domingo do comércio: " + r.violacoes + r.domingosLivres);
        certo(Escala.pessoasNecessarias(3, 6, Escala.ciclo(5, 2)) == 4, "necessidade");
        certo(Escala.pessoasNecessarias(0, 6, Escala.ciclo(5, 2)) == 0, "sem mínimo");
        certo(Escala.ciclo(0, 1) == null && Escala.ciclo(40, 1) == null, "ciclo inválido");

        // rodízio: nunca 7 seguidos e domingo garantido, em várias formas
        for (int pessoas = 1; pessoas <= 8; pessoas++) for (boolean comercio : new boolean[]{true, false}) for (String data : new String[]{"2026-06-01", "2026-12-31"}) {
            Escala.Pedido v = pedido(data.startsWith("2026-06") ? 6 : 5, data.startsWith("2026-06") ? 1 : 2, 420, 60, pessoas, data); v.comercio = comercio;
            Escala.Resultado z = Escala.simular(v);
            certo(z.violacoes.isEmpty() && z.seguidosMax <= 6, "rodízio " + pessoas + " " + comercio + " " + data + " " + z.violacoes);
        }

        // folha
        igual(Folha.decimoTerceiro(n("2400"), 5), "1000.00", "13º");
        igual(Folha.ferias(n("1800"), 6), "1200.00", "férias");
        igual(Folha.horaExtra(n("2100"), 210, 50, n("10")), "150.00", "hora extra");
        certo(Folha.diasFerias(5) == 30 && Folha.diasFerias(6) == 24 && Folha.diasFerias(32) == 12 && Folha.diasFerias(33) == 0, "faltas");
        certo(Folha.divisor(d("2026-12-15")) == 220 && Folha.divisor(d("2027-01-01")) == 210 && Folha.divisor(d("2028-01-01")) == 200, "divisor");
        igual(Folha.custoMensal(n("1200"), null, Folha.Regime.SIMPLES).get("total"), "1548.00", "custo simples"); // 1200+100+133,33 +8%
        igual(Folha.custoMensal(n("1200"), null, Folha.Regime.MEI).get("total"), "1591.00", "custo MEI");
        certo(Folha.custoMensal(n("1200"), n("100"), Folha.Regime.PRESUMIDO_OU_REAL).containsKey("terceiros 5,8% (hipótese)"), "presumido");
        certo(Folha.avisoDias(d("2026-01-01"), d("2026-06-01")) == 30 && Folha.avisoDias(d("2024-03-01"), d("2026-12-15")) == 36 && Folha.avisoDias(d("1990-01-01"), d("2026-01-01")) == 90, "aviso");
        Folha.Rescisao x = Folha.rescisao(Folha.Tipo.SEM_JUSTA_CAUSA, n("3000"), d("2024-03-01"), d("2026-12-15"), 0, n("8000"));
        certo(x.avisoDias == 36 && x.fimProjetado.equals(d("2027-01-20")), "projeção: " + x.fimProjetado);
        certo(x.meses13 == 13, "13º com projeção: " + x.meses13); // 12 de 2026 + janeiro de 2027
        certo(x.mesesFerias == 11, "férias prop: " + x.mesesFerias); // 01/03/2026 a 20/01/2027
        igual(x.verbas.get("saldo de salário (15 dias)"), "1500.00", "saldo");
        igual(x.multaFgts, "3467.20", "multa"); // (8000 + 8% de 1500+3600+3250) x 40%
        BigDecimal soma = BigDecimal.ZERO; for (BigDecimal v : x.verbas.values()) soma = soma.add(v);
        certo(soma.compareTo(x.total) == 0, "total fecha");
        x = Folha.rescisao(Folha.Tipo.JUSTA_CAUSA, n("3000"), d("2024-03-01"), d("2026-12-31"), 1, null);
        igual(x.total, "7000.00", "justa causa"); // mês cheio + 1 período vencido com 1/3
        x = Folha.rescisao(Folha.Tipo.PEDIDO_DEMISSAO, n("3000"), d("2026-02-01"), d("2026-06-30"), 0, null);
        certo(x.meses13 == 5 && x.mesesFerias == 5 && x.multaFgts.signum() == 0 && x.descontoAvisoPossivel.compareTo(n("3000")) == 0, "pedido");
        x = Folha.rescisao(Folha.Tipo.ACORDO, n("3000"), d("2025-01-01"), d("2026-06-30"), 0, n("1000"));
        certo(x.fimProjetado.equals(d("2026-07-16")), "acordo projeção");
        igual(x.multaFgts, "301.60", "multa do acordo");
        certo(Folha.rotatividade(2, 2, 0) == null && Folha.absenteismo(n("1"), BigDecimal.ZERO) == null, "divisor zero");
        igual(Folha.rotatividade(2, 2, 20), "10.00", "rotatividade");
        for (String s : new String[]{"0", "-1"}) try { Folha.ferias(n(s), 1); certo(false, "salário " + s); } catch (IllegalArgumentException e) { certo(true, ""); }

        // área
        Trabalho t = new Trabalho();
        Contexto c = Contexto.em(d("2026-12-31"));
        for (String fora : new String[]{"quanto é 15% de 230", "abra o youtube", "contratar um plano de internet", "qual a lei 8666?", "qual o meu faturamento", "3x 4", "que horas são", "monte um roteiro de viagem"})
            certo(t.responder(fora, c) == null, "não é daqui: " + fora);
        Resposta q = t.responder("quanto custa demitir um funcionário", c);
        certo(q != null && q.situacao == Resposta.Situacao.FALTA_DADO && q.decisaoHumana, "custo de demitir pede dados");
        q = t.responder("quanto custa um funcionário com salário de R$ 2.000?", c);
        certo(q != null && q.situacao == Resposta.Situacao.FALTA_DADO, "sem regime");
        q = t.responder("quanto custa um funcionário com salário de R$ 2.000?", Contexto.em(c.hoje).com("regime", "MEI"));
        certo(q.falar().contains("MEI 3%"), "regime do contexto");
        for (String lixo : new String[]{"escala 99x99", "monte uma escala das 99 às 99", "escala 5x2 com 0h por dia", "rescisão: quanto? salário 0", "calcule férias com salário 99999999999 e 3 meses", "escala 12x36 para 999999999 pessoas"}) {
            try { t.responder(lixo, c); certo(true, ""); } catch (RuntimeException e) { certo(false, lixo + " " + e); }
        }
        for (String arq : new String[]{"trabalho.txt", "rh.txt"}) {
            String texto = Files.readString(Path.of("app/src/main/resources/onira/academia/" + arq), StandardCharsets.UTF_8);
            String[] blocos = texto.split("\n## ");
            for (int i = 1; i < blocos.length; i++) for (String campo : "resposta situacao definicao finalidade aplicacoes contexto prerequisitos regras formulas procedimentos exemplos excecoes erros criterios fontes data limitacoes testes".split(" "))
                certo(blocos[i].contains("\n" + campo + ": "), arq + " " + blocos[i].split("\n")[0] + " sem " + campo);
        }

        Escala.Pedido e6 = pedido(6, 1, 420, 60, 3, "2026-06-01"); e6.comercio = true; r = Escala.simular(e6);
        certo(r.cobertura[6] >= 1 && r.violacoes.isEmpty(), "6x1 antigo cobre o domingo: " + r.cobertura[6] + r.violacoes);
        certo(t.responder("monte escala 6x1 para 5 pessoas com pelo menos 3 por dia das 14 às 22", c).texto.contains("14h às 22h"), "horário lido");
        certo(!t.responder("posso demitir uma funcionária grávida?", c).texto.contains("filtro"), "pergunta não é discriminação");
        certo(t.responder("quero contratar só homens para a vaga de vendedor", c).texto.contains("filtro"), "filtro recusado");
        certo(!t.responder("como reduzir a rotatividade sem pagar mais?", c).texto.startsWith("Não ajudo"), "não é burla");
        certo(t.responder("demitir o funcionário João", c).texto.contains("não faço"), "ordem recusada");

        // exame da frente
        int casos = 0;
        List<String> linhas = Files.readAllLines(Path.of("qa/academia/exame/trabalho.tsv"), StandardCharsets.UTF_8);
        for (String l : linhas.subList(1, linhas.size())) {
            String[] k = l.split("\t", -1); casos++;
            Resposta a = t.responder(k[1], c);
            String s = a == null ? "" : Text.fold(a.falar());
            boolean passou = a != null;
            for (String m : k[2].split("\\|")) if (!m.isEmpty() && !s.contains(Text.fold(m))) passou = false;
            for (String m : k[3].split("\\|")) if (!m.isEmpty() && s.contains(Text.fold(m))) passou = false;
            certo(passou, k[0] + " " + k[1] + "\n" + (a == null ? "(null)" : a.falar()));
        }
        System.out.println("Trabalho: " + ok + " ok, " + falhas + " falhas; exame com " + casos + " casos.");
        if (falhas > 0) System.exit(1);
    }
}
