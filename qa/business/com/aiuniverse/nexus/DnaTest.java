package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import com.aiuniverse.nexus.core.business.*;
import java.util.*;

/** DNA of the company: what is stored, what OFOM concludes, and what may leave with a request. Invented companies. */
public final class DnaTest {
    private static int n; private static void ok(boolean b, String m) { if (!b) throw new AssertionError(m); n++; }
    private static Business z; private static final Bench b = new Bench(new TestEnv());
    private static void fresh() { Store.Ram s = new Store.Ram(); Core c = new Core(b, s); z = new Business(b, c.memory, s); c.learnField(z); }
    private static List<Object> part(String id, String k) { return Json.list(Json.object(z.panel(id)).get(k)); }
    private static boolean has(String id, String kind, String text) { for (Object o : part(id, "leitura")) { Map<String,Object> m = Json.map(o); if (kind.equals(m.get("tipo")) && Json.str(m.get("texto")).contains(text)) return true; } return false; }
    private static void put(String id, String... kv) { for (int i = 0; i < kv.length; i += 2) { String no = z.dna(id, kv[i], kv[i + 1]); ok(no.isEmpty(), kv[i] + ": " + no); } }
    /** The companies that come written from the private repository. Invented ones. */
    private static void ficha() {
        fresh(); java.util.Set<String> done = new java.util.HashSet<>(); java.time.LocalDate d = java.time.LocalDate.of(2027, 1, 1);
        String f = "{\"formato\":\"ofom-empresas-1\",\"fonte\":\"base\",\"empresas\":[{\"nome\":\"Velas Solar Distribuidora\",\"apelidos\":[\"Velas Solar\"],\"dna\":{\"canais_venda\":{\"valor\":\"Nuvemshop, Loja física\",\"estado\":\"confirmado\"},\"nicho\":{\"valor\":\"velas\",\"estado\":\"estimado\"},\"senha\":{\"valor\":\"1\"},\"uf\":{\"valor\":\"SP\",\"estado\":\"inventado\"}}},{\"nome\":\"SolarDrop\",\"dna\":{\"canais_venda\":{\"valor\":\"Kiwify\",\"estado\":\"confirmado\"}}}]}";
        ok(Ficha.trazer(z.books, f, done, d).toString().equals("[Velas Solar Distribuidora (3), SolarDrop (1)]"), "cria as duas"); Company c = z.books.get("velassolardistribuidora"); ok(c.canais().toString().equals("[Nuvemshop, Loja física]") && c.certainty("uf").equals("a validar") && c.dna("senha").isEmpty(), "canais, certeza e campo desconhecido"); ok(z.books.named("quanto vendeu a velas solar").id.equals(c.id), "apelido entendido");
        put(c.id, "nicho", "velas de mel"); ok(Ficha.trazer(z.books, f, done, d).isEmpty() && c.dna("nicho").equals("velas de mel"), "o que a pessoa escreveu não muda"); z.books.remove("solardrop"); ok(Ficha.trazer(z.books, f, done, d).isEmpty() && z.books.get("solardrop") == null, "empresa apagada não volta"); ok(Ficha.trazer(z.books, "{}", done, d) == null, "outro arquivo é recusado");
        ok(c.canal("Shopee", d).isEmpty() && c.canais().size() == 3 && !c.canal("shopee", d).isEmpty() && !c.canal("a, b", d).isEmpty(), "mais um canal");
        fresh(); String old = z.books.add("Velas Solar").id; ok(Ficha.trazer(z.books, f, new java.util.HashSet<>(), d).get(0).startsWith("Velas Solar (") && z.books.all().size() == 2 && z.books.get(old).dna("nicho").equals("velas"), "a que já existia com o nome curto é preenchida, sem duplicar");
    }
    public static void main(String[] a) {
        ficha();
        fresh(); String id = z.books.add("Padaria Sol").id; ok(part(id, "dna").size() == 35 || part(id, "dna").size() > 30, "campos " + part(id, "dna").size()); ok(has(id, "passo", "custo fixo") && has(id, "correcao", "regime") && !has(id, "perigo", ""), "sem resposta só pede, não acusa perigo");
        put(id, "segmento", "padaria", "publico", "todo mundo", "canais_venda", "Shopee", "fornecedores", "Moinho Exemplo", "diferencial", "preço baixo", "metas", "crescer bastante", "regime", "MEI", "funcionarios", "3", "riscos", "forno velho", "custos_fixos_mes", "4000");
        for (String p : new String[]{"um canal só", "marketplace", "fornecedor só", "só preço", "MEI com mais", "forno velho"}) ok(has(id, "perigo", p), "perigo: " + p); ok(has(id, "correcao", "aberto demais") && has(id, "correcao", "não tem número"), "correções");
        put(id, "canais_venda", "loja, Instagram, WhatsApp", "fornecedores", "A1, B2, C3", "diferencial", "pão sem conservante", "metas", "vender 500 pães por dia até junho", "publico", "famílias do bairro", "funcionarios", "1", "riscos", "");
        ok(!has(id, "perigo", "canal só") && !has(id, "perigo", "fornecedor") && !has(id, "perigo", "MEI") && !has(id, "perigo", "forno") && has(id, "forca", "vários canais") && has(id, "forca", "meta com número"), "a leitura muda com a resposta");
        String said = z.run(new Act("dna_analise", "empresa", id)); ok(said.startsWith("Sobre a Padaria Sol.") && said.contains("%") && !said.contains("4000"), said);
        for (String q : new String[]{"analise o DNA da Padaria Sol", "quais os pontos de perigo da Padaria Sol", "analise a minha empresa", "faça um raio x da Padaria Sol"}) { Act x = z.read(q, true); ok(x != null && x.tool.equals("dna_analise"), q + " → " + (x == null ? "nada" : x.tool)); }
        for (String q : new String[]{"analise esta imagem", "qual o DNA do ser humano", "perigos do sol"}) { Act x = z.read(q, true); ok(x == null || !x.tool.equals("dna_analise"), "não é da empresa: " + q); }
        // o que pode acompanhar um pedido a uma IA
        put(id, "localizacao", "Cidade Exemplo", "equipe", "Fulana no caixa", "problemas", "falta de caixa", "orcamento_autorizado", "300 reais"); String t = z.publicProfile("escreva uma legenda para o post da promoção"); ok(t.contains("Padaria Sol") && t.contains("pão sem conservante") && t.contains("Cidade Exemplo"), t);
        for (String s : new String[]{"4000", "MEI", "Fulana", "falta de caixa", "300", "A1", "500 pães"}) ok(!t.contains(s), "saiu do tablet: " + s); ok(z.publicProfile("que horas são em Tóquio").isEmpty() && z.publicProfile("me conte uma piada").isEmpty(), "pedido sem empresa não leva nada");
        z.dnaToAi(id, false); ok(z.publicProfile("escreva uma legenda da Padaria Sol").isEmpty(), "desligado não sai"); z.dnaToAi(id, true);
        String other = z.books.add("Oficina Lua").id; put(other, "diferencial", "conserto no dia"); ok(z.publicProfile("escreva uma legenda para o post").isEmpty(), "duas empresas e nenhuma citada: nada vai"); t = z.publicProfile("escreva um post da Oficina Lua"); ok(t.contains("conserto no dia") && !t.contains("pão"), "uma nunca leva a outra: " + t);
        // editar
        ok(!z.dna(id, "nome", "Oficina Lua").isEmpty() && !z.dna(id, "nome", "x").isEmpty() && !z.dna(id, "senha", "1").isEmpty(), "nome repetido, curto e campo inventado"); put(id, "nome", "Padaria Estrela"); ok(z.books.named("padaria estrela").id.equals(id) && z.books.named("padaria sol").id.equals(id), "nome novo, e o antigo ainda é entendido");
        ok(z.dna(id, "nicho", new String(new char[601]).replace('\0', 'a')).contains("longo"), "limite"); System.out.println("PASS " + n + " conferências do DNA da empresa");
    }
}
