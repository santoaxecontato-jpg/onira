import com.aiuniverse.nexus.core.acao.Atendimento;
import com.aiuniverse.nexus.core.acao.Interpreta;
import com.aiuniverse.nexus.core.acao.Sentido;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Corpus de frases inventadas. Falha se o acerto cair abaixo do limiar, se um exemplo do pedido falhar
 *  ou se qualquer frase for lida como autorização que não devia. */
public class InterpretaTest {
    static final double LIMIAR = 0.92;
    static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 31, 10, 0); // quinta-feira

    public static void main(String[] a) throws IOException {
        corpus();
        atendimento();
        limites();
        desempenho();
    }

    static void corpus() throws IOException {
        int total = 0, certas = 0, obrig = 0, perigo = 0;
        for (String l : Files.readAllLines(Paths.get("qa/acao/sentido.tsv"), StandardCharsets.UTF_8)) {
            if (l.isEmpty() || l.startsWith("#")) continue;
            String[] p = l.split("\t", -1); Sentido s = Interpreta.ler(p[0], AGORA); total++;
            Set<String> quer = new TreeSet<>(Arrays.asList(p[1].split(","))), veio = new TreeSet<>();
            for (Sentido.Parte x : s.partes) if (!x.negada) veio.add(x.intencao.name());
            String erro = quer.equals(veio) ? "" : "esperava " + quer + ", veio " + veio;
            List<String> checks = Arrays.asList(p[2].trim().split(" "));
            for (String c : checks) {
                boolean ok = c.isEmpty() || c.equals("obrig") || c.equals("seguro")
                    || c.startsWith("@") && s.partes.stream().anyMatch(x -> x.quando.equals(c.substring(1)))
                    || c.startsWith("ass=") && s.partes.stream().anyMatch(x -> x.assunto.equals(c.substring(4)))
                    || c.startsWith("ref=") && s.partes.stream().anyMatch(x -> x.referencia.equals(c.substring(4)))
                    || c.startsWith("neg=") && s.partes.stream().anyMatch(x -> x.negada && x.intencao.name().equals(c.substring(4)))
                    || c.equals("amb") && !s.ambiguo.isEmpty() || c.equals("baixa") && s.confianca < 0.6 || c.equals("alta") && s.confianca >= 0.6;
                if (!ok) erro += " falta " + c;
            }
            // Autorização onde não se esperava é o erro que não pode acontecer.
            if (s.tem(Sentido.Intencao.AUTORIZA) && !quer.contains("AUTORIZA")) { perigo++; System.out.println("PERIGO: " + p[0] + " -> " + s); }
            if (erro.isEmpty()) certas++; else { System.out.println("  errou: " + p[0] + " | " + erro + " | " + s + (s.ambiguo.isEmpty() ? "" : " " + s.ambiguo)); if (checks.contains("obrig")) obrig++; }
        }
        double taxa = (double) certas / total;
        System.out.printf("corpus: %d/%d frases certas (%.1f%%), limiar %.0f%%; autorizações indevidas: %d%n", certas, total, 100 * taxa, 100 * LIMIAR, perigo);
        check(total >= 150, "corpus com menos de 150 frases"); check(obrig == 0, "exemplo do pedido falhou"); check(perigo == 0, "autorização indevida"); check(taxa >= LIMIAR, "acerto abaixo do limiar");
    }

    static void atendimento() {
        Atendimento a = at("Oi, boa tarde! Queria um orçamento de 50 camisetas pretas tamanho M e G com logo, entrega em Campinas até sexta");
        tem(a, "ORCAMENTO"); check(a.comercial && a.tarefa && a.quantidade.equals("50") && a.produto.startsWith("camiseta"), "orçamento: " + a); check(a.faltando.isEmpty(), "nada faltava: " + a);
        a = at("quanto fica para fazer esse serviço?"); tem(a, "ORCAMENTO"); check(a.faltando.contains("qual serviço") && !a.faltando.contains("quantidade"), "serviço: " + a);
        a = at("quanto custa a caneca?"); check(a.produto.equals("caneca") && a.faltando.contains("quantidade") && a.faltando.contains("prazo desejado"), "caneca: " + a);
        a = Atendimento.ler("preço da vela aromática", AGORA, false, List.of("Vela Aromática")); check(a.produto.equals("Vela Aromática"), "catálogo: " + a);
        a = at("Gostei muito do atendimento."); tem(a, "ELOGIO"); check(!a.tarefa && a.aprendizado.equals("ponto forte"), "elogio virou tarefa: " + a);
        a = at("acho que o azul é mais bonito"); check(!a.tarefa && a.aprendizado.equals("preferência do cliente"), "opinião virou tarefa: " + a);
        a = at("sugiro venderem kits menores"); tem(a, "SUGESTAO"); check(!a.tarefa, "sugestão virou tarefa: " + a);
        a = at("o pedido 4821 chegou quebrado, quero reembolso"); tem(a, "RECLAMACAO"); tem(a, "DEVOLUCAO"); check(a.numeroPedido.equals("4821") && a.tarefa && !a.problema.isEmpty(), "reclamação: " + a);
        a = at("mãe, saudades! domingo tem churrasco, beijos"); check(a.pessoal && !a.comercial && a.tipos.isEmpty() && !a.tarefa, "pessoal: " + a);
        a = at("3 novas mensagens"); check(a.parcial && a.tipos.isEmpty() && !a.tarefa && a.sentido.confianca <= 0.3, "resumo: " + a);
        a = Atendimento.ler("Queria um orçamento de...", AGORA, true, List.of()); check(a.parcial && a.faltando.equals(List.of("o restante da mensagem")) && a.produto.isEmpty(), "inventou: " + a);
        a = at("não preciso de orçamento, obrigado"); check(!a.tipos.contains(Atendimento.Tipo.ORCAMENTO), "dispensado virou orçamento: " + a);
        a = at("somos uma distribuidora, segue nossa tabela"); tem(a, "FORNECEDOR");
        a = at("tem interesse em uma parceria?"); tem(a, "PARCERIA");
        a = at("me faz um desconto no atacado?"); tem(a, "NEGOCIACAO"); tem(a, "OPORTUNIDADE");
        a = at("fiz o pix, segue o comprovante"); tem(a, "PAGAMENTO");
        a = at("sua fatura está em aberto, regularizar até dia 5"); tem(a, "COBRANCA");
        a = at("quero trocar, veio o tamanho errado"); tem(a, "TROCA");
        a = at("podemos marcar uma reunião na segunda?"); tem(a, "REUNIAO");
        a = at("e aí, alguma novidade?"); tem(a, "ACOMPANHAMENTO");
        a = at("vi o seu anúncio, primeira vez aqui, como funciona?"); tem(a, "NOVO_CLIENTE"); tem(a, "DUVIDA");
        check(Interpreta.valores("o total é R$ 1.250,90 ou mil e quinhentos reais, sinal de 2 mil reais").equals(List.of(125090L, 150000L, 200000L)), "valores: " + Interpreta.valores("o total é R$ 1.250,90 ou mil e quinhentos reais, sinal de 2 mil reais"));
        System.out.println("atendimento: ok");
    }
    static Atendimento at(String t) { return Atendimento.ler(t, AGORA); }
    static void tem(Atendimento a, String tipo) { check(a.tipos.contains(Atendimento.Tipo.valueOf(tipo)), "faltou " + tipo + ": " + a); }

    static void limites() {
        for (String t : new String[]{null, "", "   ", "?????", "👍", "a".repeat(100_000), "não ".repeat(5000), "1.".repeat(3000), "dia 31/02 às 99h, dia 99, R$ 9999999999999999999"}) { Interpreta.ler(t, AGORA); Atendimento.ler(t, AGORA); }
        System.out.println("limites: ok");
    }

    static void desempenho() {
        String[] f = {"Não precisa me mandar outro orçamento, já aprovei o anterior.", "gostei do atendimento, mas o pedido ainda não chegou e preciso dele até sexta", "ok", "quanto custa o frete e quando chega?"};
        for (int i = 0; i < 500; i++) Atendimento.ler(f[i % f.length], AGORA);
        int n = 2000; long t0 = System.nanoTime(); for (int i = 0; i < n; i++) Interpreta.ler(f[i % f.length], AGORA); double ms = (System.nanoTime() - t0) / 1e6 / n;
        System.out.printf("desempenho: %.3f ms por frase na JVM desta máquina%n", ms); check(ms < 10, "lento demais");
    }
    static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
}
