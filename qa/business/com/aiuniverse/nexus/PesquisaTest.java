package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** The web search of ONIRA with recorded answers, faithful to the official formats (see qa/business/respostas/LEIAME.txt). No network. */
public class PesquisaTest {
    static int n; static void ok(boolean x, String m) { n++; if (!x) throw new AssertionError(m); }
    static void has(String t, String... p) { for (String x : p) ok(t.contains(x), "\"" + t + "\"\n não contém \"" + x + "\""); }
    static void not(String t, String... p) { for (String x : p) ok(!t.contains(x), "\"" + t + "\"\n não devia conter \"" + x + "\""); }
    static void pass(String m) { System.out.println("PASS " + m); }
    static String rec(String name) throws IOException { return new String(Files.readAllBytes(Paths.get("qa/business/respostas", name)), "UTF-8"); }

    /** Answers by the beginning of the address; an exception stands for "no answer at all". Every call is recorded. */
    static class Fake implements Pesquisa.Rede {
        final Map<String,Object> by = new LinkedHashMap<>(); final List<String> calls = new ArrayList<>(), bodies = new ArrayList<>(); final List<Map<String,String>> heads = new ArrayList<>();
        Fake on(String prefix, int code, String body) { by.put(prefix, new Pesquisa.Resposta(code, body, null)); return this; }
        Fake fail(String prefix, IOException e) { by.put(prefix, e); return this; }
        public Pesquisa.Resposta chamar(String url, Map<String,String> h, String json) throws IOException {
            calls.add(url); bodies.add(json == null ? "" : json); heads.add(h == null ? new HashMap<>() : h);
            for (Map.Entry<String,Object> e : by.entrySet()) if (url.startsWith(e.getKey())) { if (e.getValue() instanceof IOException) throw (IOException) e.getValue(); return (Pesquisa.Resposta) e.getValue(); }
            return new Pesquisa.Resposta(404, "", null);
        }
    }
    /** The Tavily part of AgentTools.search before this change (5adfdf1), written with core/Json instead of org.json, same control flow. */
    static String antiga(Pesquisa.Rede rede, String tavily, String q) {
        StringBuilder out = new StringBuilder();
        if (!tavily.isEmpty()) try {
            Pesquisa.Resposta r = rede.chamar("https://api.tavily.com/search", Collections.singletonMap("Authorization", "Bearer " + tavily), "{\"query\":" + Json.write(q) + ",\"max_results\":5,\"include_answer\":true}");
            if (r.codigo == 200) {
                Map<String,Object> o = Json.object(r.texto); if (o.get("answer") != null) out.append("Resumo: ").append(o.get("answer")).append('\n');
                List<Object> a = Json.list(o.get("results"));
                for (int i = 0; i < a.size(); i++) { Map<String,Object> x = Json.map(a.get(i)); out.append("- ").append(x.get("title")).append(" | ").append(x.get("url")).append('\n'); }
                if (out.length() > 0) return out.toString();
            }
        } catch (Exception ignored) {}
        return "A pesquisa não retornou resultados. Verifique a internet.";
    }

    public static void main(String[] a) throws Exception {
        List<Etapa> steps = new ArrayList<>(); Etapa.Ouvinte ear = steps::add;

        // the suspicion: with 200, does only the first result come back? No: the return is after the loop, in the old code and in the new one.
        Fake f = new Fake().on(Pesquisa.TAVILY, 200, rec("tavily-200.json")); String old = antiga(f, "tvly-teste", "artigos religiosos");
        ok(old.split("\n").length == 5, "a busca antiga devolvia " + old.split("\n").length + " linhas: " + old); f.calls.clear(); f.heads.clear(); f.bodies.clear();
        Pesquisa.Resultado r = new Pesquisa(f, ear, "t1", () -> 1L).buscar(Pesquisa.pedido("artigos religiosos"), "tvly-teste", "");
        ok(r.itens.size() == 5, "todos os resultados: " + r.itens.size()); has(r.texto(), "Fonte usada: Tavily.", "casaestreladomar", "shopee", "emporiodosorixas"); ok(f.calls.size() == 1, "uma chamada só");
        has(f.heads.get(0).get("Authorization"), "Bearer tvly-teste"); has(f.bodies.get(0), "\"country\":\"brazil\"", "\"search_depth\":\"basic\"", "\"topic\":\"general\""); not(f.bodies.get(0), "tvly-teste");
        ok(steps.get(0).tipo == Etapa.Tipo.INICIO && steps.get(steps.size() - 1).tipo == Etapa.Tipo.CONCLUIDO, "etapas de começo e fim"); has(steps.get(steps.size() - 1).texto, "fonte: Tavily");
        pass("suspeita conferida: com 200 a Tavily já devolvia os 5 resultados, antes e agora; agora a resposta diz a fonte");

        // wrong key: before, silent; now classified, said, and the next source is used
        f = new Fake().on(Pesquisa.TAVILY, 401, rec("tavily-401.json")).on("https://generativelanguage", 200, rec("gemini-200.json")); steps.clear();
        old = antiga(f, "tvly-errada", "artigos religiosos"); not(old, "401", "chave"); f.calls.clear(); f.heads.clear(); f.bodies.clear();
        r = new Pesquisa(f, ear, "t2", () -> 1L).buscar(Pesquisa.pedido("lojas de artigos religiosos"), "tvly-errada", "AIza-teste");
        has(r.texto(), "Fonte usada: Gemini com Google Search", "A Tavily recusou a chave (401): Unauthorized", "Confira a chave em Ajustes", "lojaluzdearuanda.com.br"); not(r.texto(), "tvly-errada", "AIza-teste");
        ok(f.calls.size() == 2, "Tavily e depois Gemini"); has(f.heads.get(1).get("x-goog-api-key"), "AIza-teste"); has(f.bodies.get(1), "google_search");
        boolean falha = false, troca = false; for (Etapa e : steps) { falha |= e.tipo == Etapa.Tipo.FALHA && e.falha == Etapa.Falha.CONFIGURACAO && e.ferramenta.equals("A Tavily"); troca |= e.tipo == Etapa.Tipo.TROCA; } ok(falha && troca, "falha classificada e troca de fonte nas etapas");
        pass("chave errada da Tavily: antes engolida em silêncio, agora dita (401, Configuração) e a pesquisa segue no Gemini");

        // limits: plan (432), rate (429), pay as you go (433)
        for (Object[] x : new Object[][]{{432, "limite do plano acabou (432)"}, {429, "pediu para esperar (429"}, {433, "pagamento por uso acabou (433)"}}) {
            f = new Fake().on(Pesquisa.TAVILY, (Integer) x[0], rec("tavily-432.json")).on("https://news.google.com", 200, "<rss><channel><item><title>Feira de artesanato</title><link>https://exemplo.com.br/n1</link><pubDate>Tue, 29 Dec 2026 10:00:00 GMT</pubDate></item></channel></rss>").on("https://pt.wikipedia.org", 200, "{\"query\":{\"search\":[{\"title\":\"Vela\",\"snippet\":\"A <span class=\\\"searchmatch\\\">vela</span> &amp; o pavio\"}]}}");
            r = new Pesquisa(f, null, "", null).buscar(Pesquisa.pedido("velas"), "tvly-x", ""); has(r.texto(), (String) x[1], "sem chave do Gemini", "Fonte usada: Google Notícias e Wikipédia", "A vela & o pavio", "https://pt.wikipedia.org/wiki/Vela");
            ok(Pesquisa.falhaTavily((Integer) x[0]) == Etapa.Falha.LIMITE, "limite"); }
        ok(Pesquisa.falhaTavily(400) == Etapa.Falha.FORMATO && Pesquisa.falhaTavily(422) == Etapa.Falha.FORMATO && Pesquisa.falhaTavily(500) == Etapa.Falha.TEMPORARIA && Pesquisa.falhaTavily(434) == Etapa.Falha.INDISPONIVEL, "demais códigos da documentação");
        pass("cotas da Tavily (429, 432, 433) e erros 400, 422, 434, 500 classificados; sem chave do Gemini, notícias e Wikipédia");

        // no internet: no point in trying the other sources
        f = new Fake().fail(Pesquisa.TAVILY, new java.net.UnknownHostException("api.tavily.com")).on("https://generativelanguage", 200, rec("gemini-200.json")); steps.clear();
        r = new Pesquisa(f, ear, "t3", () -> 1L).buscar(Pesquisa.pedido("velas"), "tvly-x", "AIza-x"); ok(f.calls.size() == 1, "sem internet não tenta o Gemini: " + f.calls); ok(r.parou == Etapa.Falha.SEM_INTERNET, "parou por falta de internet"); has(r.texto(), "sem internet");
        ok(steps.get(steps.size() - 1).tipo == Etapa.Tipo.DESISTENCIA && steps.get(steps.size() - 1).falha == Etapa.Falha.SEM_INTERNET, "desistência dita");
        f = new Fake().fail(Pesquisa.TAVILY, new java.net.SocketTimeoutException("lento")).on("https://generativelanguage", 200, rec("gemini-200.json"));
        r = new Pesquisa(f, null, "", null).buscar(Pesquisa.pedido("velas"), "tvly-x", "AIza-x"); ok(f.calls.size() == 2, "lentidão é temporária e vale outra fonte"); has(r.texto(), "A Tavily demorou demais", "Gemini");
        pass("sem internet para tudo na primeira falha; demora passa para a próxima fonte");

        // 200 with nothing, Gemini with text and no pages
        f = new Fake().on(Pesquisa.TAVILY, 200, rec("tavily-vazio.json")).on("https://generativelanguage", 200, rec("gemini-sem-fontes.json"));
        r = new Pesquisa(f, null, "", null).buscar(Pesquisa.pedido("velas"), "tvly-x", "AIza-x"); has(r.texto(), "A Tavily respondeu sem nenhum resultado", "Fonte usada: Gemini", "Não encontrei páginas", "sem apontar páginas; trate como não verificado");
        pass("Tavily sem resultado passa adiante; texto do Gemini sem páginas é mantido com aviso (antes era jogado fora)");

        // request formats
        Pesquisa.Pedido p = Pesquisa.pedido("últimas notícias sobre feiras de artesanato"); ok(p.topico.equals("news") && p.periodo.equals("week") && p.pais.isEmpty(), "notícia vai para o tópico news da semana");
        String body = Pesquisa.corpoTavily(p); has(body, "\"topic\":\"news\"", "\"time_range\":\"week\"", "\"include_published_date\":true"); not(body, "country");
        p = new Pesquisa.Pedido("x"); p.pais = "brazil"; p.topico = "news"; not(Pesquisa.corpoTavily(p), "country");
        has(Pesquisa.detalhe("{\"detail\":{\"error\":\"key tvly-ABC123 invalid\"}}"), "tvly-…"); not(Pesquisa.detalhe("{\"detail\":{\"error\":\"key tvly-ABC123 invalid\"}}"), "ABC123");
        has(Pesquisa.detalhe("{\"detail\":[{\"type\":\"enum\",\"loc\":[\"body\",\"topic\"],\"msg\":\"Input should be general, news or finance\"}]}"), "general, news or finance");
        pass("corpo da Tavily conforme a documentação (country só com general) e erro 422 lido; chave nunca aparece no texto");
        System.out.println("PASS " + n + " verificações da pesquisa");
    }
}
