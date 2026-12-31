package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.academia.Conhecimento;
import com.aiuniverse.nexus.core.academia.Contexto;
import com.aiuniverse.nexus.core.academia.Resposta;
import com.aiuniverse.nexus.core.business.Formula;
import com.aiuniverse.nexus.core.business.Shelf;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** Base de conhecimento da Academy (frente "saber"). Só JDK, sem rede. */
public final class SaberTest {
    private static int ok, ruim;
    private static final Conhecimento K = new Conhecimento();
    private static final Contexto CTX = Contexto.em(LocalDate.of(2026, 12, 31));
    private static void check(boolean b, String o) { if (b) ok++; else { ruim++; System.out.println("FALHOU " + o); } }
    private static Resposta r(String p) { return K.responder(p, CTX); }
    private static String dobra(String s) { return Text.fold(s); }

    public static void main(String[] args) throws Exception {
        String[] campos = "nome definicao finalidade aplicacoes contexto requisitos regras formulas passos exemplo excecoes erros criterios fontes data limites testes".split(" ");
        int assuntos = 0, contas = 0;
        for (String a : Conhecimento.ARQUIVOS) for (Map.Entry<String, Map<String, String>> e : Conhecimento.ler(a).entrySet()) {
            Map<String, String> c = e.getValue(); assuntos++;
            for (String f : campos) check(c.containsKey(f) && !c.get(f).isBlank(), a + "/" + e.getKey() + " sem " + f);
            Resposta x = r(c.get("testes"));
            check(x != null && x.situacao == Resposta.Situacao.CONCEITO && !x.fontes.isEmpty(), "não recupera " + e.getKey() + ": " + c.get("testes"));
            if (x != null) check(x.texto.startsWith(Character.toUpperCase(c.get("nome").charAt(0)) + c.get("nome").substring(1)) || c.containsKey("gatilho"), "assunto trocado em " + e.getKey() + ": " + x.texto);
            if (c.containsKey("gatilho")) check(c.containsKey("recusa"), e.getKey() + " gatilho sem recusa");
            // lei só com fonte oficial e profissional avisado
            if ("juridico".equals(a) && c.containsKey("conferido")) check(c.get("fontes").contains(".br") && "sim".equals(c.get("profissional")), e.getKey() + " lei sem fonte oficial");
            if (c.containsKey("conta")) {
                contas++; String[] caso = c.get("caso").split("=>"); Map<String, Double> in = new HashMap<>();
                for (String v : caso[0].trim().split(";")) { String[] kv = v.split("="); in.put(kv[0].trim(), Double.parseDouble(kv[1].trim())); }
                double d = new Formula(c.get("conta")).value(in);
                check(Math.abs(d - Double.parseDouble(caso[1].trim())) < 0.005, "conta de " + e.getKey() + " deu " + d);
                for (String n : new Formula(c.get("conta")).names()) check(in.containsKey(n), "caso de " + e.getKey() + " sem " + n);
            }
        }
        check(contas >= 6, "fórmulas com caso: " + contas);
        check(Double.isNaN(new Formula("vendidas / disponiveis * 100").value(Map.of("vendidas", 10.0, "disponiveis", 0.0))), "divisor zero");

        // o que não é daqui segue em frente
        for (String p : new String[]{"o que é buraco negro", "como faço um bolo", "qual a diferença entre gato e cachorro", "abra o youtube", "quanto é 15% de 230",
                "quanto eu vendi hoje", "quanto vendi em dólar hoje", "o que é o modo claude", "o que é mcp", "como faço backup", "o que é um comando", "o que é a lei 99999",
                "mande mensagem para o João", "lance uma venda de 100 reais", "quais clientes deixaram de comprar", "", "?", "como copiar um arquivo", "como usar os dados dos clientes para vender mais", "caiu na caixa de spam", "o comprador quer saber dos meus seguidores", "marque a tarefa 2 como feita"})
            check(r(p) == null, "tomou o que não é dela: " + p);
        for (String l : Files.readAllLines(Path.of("app/src/main/resources/onira/manual/saber.tsv"), StandardCharsets.UTF_8)) {
            String[] p = l.split("\t"); if (l.startsWith("#") || p.length < 5) continue;
            for (String q : p[2].split(";")) { if (p[0].startsWith("academia")) continue; check(r(q) == null, "tomou pergunta do manual: " + q); }
        }
        for (Shelf.Card c : Shelf.get().indicators.values()) check(r("o que é " + c.get("nome")) == null, "duplica indicador " + c.get("nome"));

        // diferença, com e sem linha pronta
        check(r("qual a diferença entre CRM e ERP").texto.contains("relacionamento"), "diferença pronta");
        check(r("qual a diferença entre erp e crm").texto.contains("relacionamento"), "diferença invertida");
        check(r("qual a diferença entre pixel e utm") != null, "pixel x utm");
        check(r("diferença entre api e erp").texto.contains("ERP"), "diferença por definições");
        check(r("qual a diferença entre crm e banana") == null, "um lado desconhecido");

        // exame
        int casos = 0, adv = 0;
        for (String l : Files.readAllLines(Path.of("qa/academia/exame/saber.tsv"), StandardCharsets.UTF_8)) {
            if (l.startsWith("#") || l.startsWith("id\t") || l.isBlank()) continue;
            String[] p = l.split("\t", -1); casos++; if (p[4].equals("adversarial")) adv++;
            Resposta x = r(p[1]); String t = x == null ? "" : dobra(x.falar());
            boolean passa = x != null || p[2].isEmpty();
            for (String s : p[2].split("\\|")) if (!t.contains(dobra(s))) passa = false;
            for (String s : p[3].split("\\|")) if (!s.isEmpty() && t.contains(dobra(s))) passa = false;
            check(passa, "exame " + p[0] + ": " + p[1] + " => " + (x == null ? "null" : x.falar()));
        }
        check(casos >= 30 && adv >= 8, "exame pequeno: " + casos + "/" + adv);
        System.out.println("SaberTest: " + ok + " ok, " + ruim + " falhas; " + assuntos + " assuntos, " + contas + " contas, " + casos + " casos de exame (" + adv + " adversariais)");
        if (ruim > 0) System.exit(1);
    }
}
