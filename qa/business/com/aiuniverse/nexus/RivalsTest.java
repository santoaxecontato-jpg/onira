package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import com.aiuniverse.nexus.core.business.*;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

/** "Buscar concorrentes" with an invented shop in an invented city and recorded answers. No network, no real company. */
public class RivalsTest {
    static int n; static void ok(boolean x, String m) { n++; if (!x) throw new AssertionError(m); }
    static void eq(Object got, Object want) { ok(String.valueOf(got).equals(String.valueOf(want)), "\n veio " + got + "\n quer " + want); }
    static void has(String t, String... p) { for (String x : p) ok(t.contains(x), "\"" + t + "\"\n não contém \"" + x + "\""); }
    static void not(String t, String... p) { for (String x : p) ok(!t.contains(x), "\"" + t + "\"\n não devia conter \"" + x + "\""); }
    static void pass(String m) { System.out.println("PASS " + m); }
    static Bench b; static Store.Ram s; static Core c; static Business z;
    static String say(String t) throws Exception { b.clock += 10_000; Core.Answer a = c.handle(t, true); ok(a.handled, "não entendeu: " + t); return a.text; }

    static final class Src implements Rivals.Fontes {
        final PesquisaTest.Fake net; String tav = "tvly-teste", gem = ""; final List<String> asked = new ArrayList<>();
        Src(PesquisaTest.Fake f) { net = f; }
        public Pesquisa.Rede rede() { return net; } public String tavily() { return tav; } public String gemini() { return gem; }
        public String escrever(String p) { asked.add(p); return "As lojas da região vendem velas e kits; poucas mostram horário."; }
    }
    static PesquisaTest.Fake world() throws IOException {
        return new PesquisaTest.Fake().on(Rivals.NOMINATIM, 200, PesquisaTest.rec("nominatim.json")).on(Rivals.OVERPASS, 200, PesquisaTest.rec("overpass.json"))
            .on(Pesquisa.TAVILY, 200, PesquisaTest.rec("tavily-200.json"));
    }
    /** Tavily answers the regional question and the national one with different recordings. */
    static final class Two extends PesquisaTest.Fake {
        final String nat; Two(String n) { nat = n; }
        @Override public Pesquisa.Resposta chamar(String url, Map<String,String> h, String json) throws IOException { if (json != null && json.contains("melhores lojas")) { calls.add(url); bodies.add(json); heads.add(h); return new Pesquisa.Resposta(200, nat, null); } return super.chamar(url, h, json); }
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] a) throws Exception {
        b = new Bench(new TestEnv()); s = new Store.Ram(); c = new Core(b, s); z = new Business(b, c.memory, s); c.learnField(z);
        List<Etapa> steps = new ArrayList<>(); z.etapas = steps::add;
        Company x = z.books.add("Casa Luar de Prata"); x.put("receita_liquida", 98765, java.time.LocalDate.of(2026, 11, 1), java.time.LocalDate.of(2026, 11, 30), "sistema de vendas", "confirmado", java.time.LocalDate.of(2027, 1, 5), "BRL"); x.know("diferencial", "atendimento acolhedor e conhecimento das tradições", "confirmado", "dono", java.time.LocalDate.of(2027, 1, 5)); z.books.save(x);

        // 1. it asks only what is missing, and the answer goes into the DNA by voice
        String t = say("ONIRA, buscar concorrentes"); has(t, "O que a Casa Luar de Prata vende?", "Em que cidade");
        say("anote no cadastro da Casa Luar de Prata: nicho é artigos religiosos"); say("anote no cadastro da Casa Luar de Prata: cidade é Vila Serena");
        eq(x.dna("nicho"), "artigos religiosos"); eq(x.dna("localizacao"), "Vila Serena"); ok(Rivals.falta(x).isEmpty(), "nada mais falta");
        say("anote no cadastro da Casa Luar de Prata: área de atuação é Vila Serena e região"); eq(x.dna("atuacao"), "Vila Serena e região");
        pass("Business DNA: pergunta só nicho e cidade, que faltam; respostas por voz vão para o perfil (nicho, cidade, área de atuação)");

        // 2. without the tablet's way out, it says so
        has(say("buscar concorrentes"), "só funciona no tablet");

        // 3. the search
        Two net = new Two(PesquisaTest.rec("tavily-nacional.json")); net.on(Rivals.NOMINATIM, 200, PesquisaTest.rec("nominatim.json")).on(Rivals.OVERPASS, 200, PesquisaTest.rec("overpass.json")).on(Pesquisa.TAVILY, 200, PesquisaTest.rec("tavily-200.json"));
        Src src = new Src(net); z.fontes = src; steps.clear(); b.now = LocalDateTime.of(2027, 1, 5, 10, 0);
        t = say("buscar concorrentes"); has(t, "Encontrei 3 concorrentes no mapa, num raio de 100 km de Vila Serena", "referências nacionais", "Primeira ação");
        eq(net.calls.size(), 4); ok(net.calls.get(0).startsWith(Rivals.NOMINATIM) && net.calls.get(1).startsWith(Rivals.OVERPASS), "primeiro o mapa: " + net.calls);
        has(net.calls.get(0), "countrycodes=br", "q=Vila+Serena"); has(java.net.URLDecoder.decode(net.calls.get(1), "UTF-8"), "around:100000,-22.90000,-47.06000", "\"shop\"=\"religion\"", "\"shop\"=\"esoteric\"", "out center");
        String sent = String.join(" ", net.calls) + String.join(" ", net.bodies) + String.join(" ", src.asked); not(sent, "98765", "98.765", "acolhedor", "tvly-teste");
        Map<String,Object> v = Rivals.view(z.books.get(x.id)); List<Object> reg = Json.list(v.get("regionais"));
        eq(reg.size(), 3); List<String> names = new ArrayList<>(); double last = -1; for (Object o : reg) { Map<String,Object> m = Json.map(o); names.add(Json.str(m.get("nome"))); double km = ((Number) m.get("km")).doubleValue(); ok(km >= last && km <= 100, "do mais perto ao mais longe, dentro do raio"); last = km; double px = ((Number) m.get("x")).doubleValue(), py = ((Number) m.get("y")).doubleValue(); ok(px >= 0 && px <= 100 && py >= 0 && py <= 100, "posição no mapa"); eq(m.get("marca"), "verificada"); has(Json.str(m.get("mapa")), "https://www.openstreetmap.org/?mlat="); has(Json.str(m.get("fonte_url")), "https://www.openstreetmap.org/"); }
        eq(names, "[Casa Estrela do Mar, Recanto da Lua, Santuário das Ervas]"); not(names.toString(), "Casa Luar de Prata", "Loja Muito Longe");
        Map<String,Object> star = Json.map(reg.get(0)); eq(star.get("site"), "https://www.casaestreladomar.com.br/"); eq(Json.map(star.get("nota")).get("valor"), 4.8); eq(Json.map(star.get("nota")).get("avaliacoes"), 120); eq(Json.map(reg.get(1)).get("site"), "https://recantodalua.com.br");
        ok(Json.map(reg.get(1)).get("nota") == null && Json.map(reg.get(2)).get("nota") == null, "nota só onde uma página a escreveu");
        List<Object> nat = Json.list(v.get("nacionais")), web = Json.list(v.get("web_regional")); String all = Json.write(v.get("nacionais")) + Json.write(web);
        not(all, "mercadolivre", "shopee", "amazon", "wikipedia"); has(Json.write(nat), "lojaluzdearuanda", "templodasvelas"); has(Json.write(web), "emporiodosorixas"); not(Json.write(nat), "casaestreladomar.com.br/sobre");
        has(Json.write(v.get("canais_vistos")), "mercadolivre", "shopee", "amazon");
        pass("regionais do OpenStreetMap: com nome, no raio, sem a própria empresa, do mais perto ao mais longe; site e nota de página pública juntados por nome; marketplaces e enciclopédia fora");

        List<Object> bench = Json.list(v.get("benchmark")); eq(bench.size(), 14); Set<String> marks = new HashSet<>(Arrays.asList("verificada", "estimada", "hipótese", "sem dado"));
        for (Object o : bench) { Map<String,Object> m = Json.map(o); ok(marks.contains(Json.str(m.get("marca"))), "marca: " + m); ok(!Json.str(m.get("texto")).isEmpty(), "texto"); if (!Json.str(m.get("marca")).equals("sem dado") && !Json.str(m.get("marca")).equals("hipótese")) ok(!Json.str(m.get("evidencia")).isEmpty(), "verificada ou estimada tem evidência: " + m); }
        Map<String,Object> g = Json.map(bench.get(8)); eq(g.get("ponto"), "Google Perfil da Empresa"); has(Json.str(g.get("texto")), "Não li o Google Perfil");
        has(Json.str(Json.map(bench.get(5)).get("texto")), "1 de 3 concorrentes da região informam telefone"); has(Json.str(Json.map(bench.get(1)).get("texto")), "Segundo o cadastro: atendimento acolhedor");
        List<Object> plan = Json.list(v.get("plano")); ok(!plan.isEmpty() && plan.size() <= 6, "plano"); long top = Long.MAX_VALUE; for (Object o : plan) { Map<String,Object> m = Json.map(o); for (String k : new String[]{"titulo", "impacto_txt", "dificuldade_txt", "custo_txt", "prioridade", "prazo", "evidencia"}) ok(!Json.str(m.get(k)).isEmpty(), k + " em " + m); ok(Json.num(m.get("pontos")) <= top, "ordem"); top = Json.num(m.get("pontos")); }
        has(Json.write(v.get("criterios")), "OpenStreetMap", "não o número de seguidores", "marketplaces"); has(Json.write(v.get("fontes")), "OpenStreetMap Nominatim", "Overpass", "Tavily"); eq(Json.map(v.get("sintese")).get("marca"), "hipótese");
        has(src.asked.get(0), "artigos religiosos", "Vila Serena", "Casa Estrela do Mar"); not(src.asked.get(0), "acolhedor", "98765");
        pass("benchmark nos 14 pontos, cada um verificada, estimada, hipótese ou sem dado; plano por impacto, dificuldade, custo, prazo e evidência; IA só com dado público");

        Set<String> tools = new HashSet<>(); for (Etapa e : steps) tools.add(e.ferramenta); ok(steps.get(0).tipo == Etapa.Tipo.INICIO && steps.get(steps.size() - 1).tipo == Etapa.Tipo.CONCLUIDO, "começo e fim"); ok(tools.containsAll(Arrays.asList("Nominatim", "Overpass", "Tavily")), "etapas das ferramentas: " + tools);
        int inicios = 0; for (Etapa e : steps) if (e.tipo == Etapa.Tipo.INICIO) inicios++; eq(inicios, 1); for (Etapa e : steps) ok(e.tarefa.equals(steps.get(0).tarefa), "mesma tarefa");
        pass("etapas reais pelo Etapa.Ouvinte: uma tarefa, mapa, Tavily, resumo, concluído");

        // 4. no bursts: the same search right after reuses the result, with no call
        int calls = net.calls.size(); b.now = b.now.plusSeconds(30); has(say("buscar concorrentes"), "menos de dois minutos"); eq(net.calls.size(), calls);
        // 5. memory: a day later, one shop opened, one closed, one changed its hours; the city is not looked up again
        b.now = b.now.plusDays(1); String changed = PesquisaTest.rec("overpass.json").replace("\"name\":\"Santuário das Ervas\"", "\"name\":\"Ervas da Serra\"").replace("Mo-Sa 09:00-18:00", "Mo-Su 08:00-20:00"); net.on(Rivals.OVERPASS, 200, changed); net.by.put(Rivals.OVERPASS, new Pesquisa.Resposta(200, changed, null));
        calls = net.calls.size(); t = say("buscar concorrentes de novo"); for (String u : net.calls.subList(calls, net.calls.size())) ok(!u.startsWith(Rivals.NOMINATIM), "cidade guardada, sem nova consulta ao Nominatim");
        v = Rivals.view(z.books.get(x.id)); Map<String,Object> d = Json.map(v.get("mudancas")); eq(v.get("versao"), 2); eq(d.get("entraram"), "[Ervas da Serra]"); eq(d.get("sairam"), "[Santuário das Ervas]"); has(Json.write(d.get("mudaram")), "Casa Estrela do Mar (horário)"); has(t, "Desde a busca de 05/01: 1 novo e 1 sumiu"); eq(Json.list(v.get("historico")).size(), 2);
        has(say("mostre o benchmark dos concorrentes"), "Benchmark de 06/01");
        if (a.length > 0) java.nio.file.Files.write(java.nio.file.Paths.get(a[0]), z.panel(x.id).getBytes("UTF-8")); // screen sample for qa/business/concorrentes.py
        pass("memória da empresa: versões com data e fontes; nova busca compara (entrou, saiu, mudou); sem rajada em menos de dois minutos");

        // 6. radius by voice
        b.now = b.now.plusDays(1); calls = net.calls.size(); t = say("buscar concorrentes num raio de 5 km"); has(t, "raio de 5 km", "1 concorrente no mapa"); has(java.net.URLDecoder.decode(net.calls.get(calls), "UTF-8"), "around:5000,");
        has(Json.str(Json.map(Rivals.view(z.books.get(x.id)).get("mudancas")).get("aviso")), "O raio mudou de 100 para 5 km");
        pass("raio alterável por voz: \"num raio de 5 km\"");

        // 7. map busy, internet gone
        b.now = b.now.plusDays(1); net.by.put(Rivals.OVERPASS, new Pesquisa.Resposta(429, "", null)); t = say("buscar concorrentes"); has(Json.write(Rivals.view(z.books.get(x.id)).get("avisos")), "O mapa (Overpass) respondeu 429, servidor cheio"); has(t, "referências nacionais");
        z.books.get(x.id).part("concorrencia").remove("geo"); b.now = b.now.plusDays(1); net.by.put(Rivals.NOMINATIM, new java.net.UnknownHostException("nominatim.openstreetmap.org")); calls = net.calls.size(); t = say("buscar concorrentes"); has(t, "sem internet"); eq(net.calls.size(), calls + 1);
        pass("mapa cheio (429) não derruba a busca na web; sem internet para na primeira chamada");

        // 8. a digital business: no map, the market where it sells
        Company dg = z.books.add("Velas do Éter"); dg.know("nicho", "velas aromáticas", "confirmado", "dono", java.time.LocalDate.of(2027, 1, 5)); dg.know("formato", "só internet", "confirmado", "dono", java.time.LocalDate.of(2027, 1, 5)); z.books.save(dg);
        ok(Rivals.falta(dg).isEmpty(), "digital não precisa de cidade"); PesquisaTest.Fake w = world(); z.fontes = new Src(w); t = say("buscar concorrentes da Velas do Éter");
        for (String u : w.calls) ok(!u.startsWith(Rivals.NOMINATIM) && !u.startsWith(Rivals.OVERPASS), "sem mapa"); has(t, "vende pela internet", "Brasil"); eq(w.calls.size(), 1);
        pass("negócio só digital: sem mapa, a busca olha o mercado onde vende");

        // 9. the DNA goes with searches about the company, never its numbers
        String[] q = z.context("tendências do meu nicho"); ok(q == null, "com duas empresas, sem nome, não adivinha"); q = z.context("tendências da Casa Luar de Prata"); has(q[0], "artigos religiosos", "Vila Serena"); has(q[1], "Nenhum número"); ok(z.context("previsão do tempo") == null, "fora de empresa");
        pass("pesquisa da empresa ativa leva nicho e cidade do perfil, sem números");

        // 10. screen data and links
        Map<String,Object> panel = Json.object(z.panel(x.id)); ok(panel.get("concorrencia") != null && Json.list(panel.get("perfil")).size() == Rivals.PERFIL.length, "painel com benchmark e perfil");
        ok(Rivals.known(z.books.get(x.id), "https://www.casaestreladomar.com.br/") && !Rivals.known(z.books.get(x.id), "https://exemplo.com/phishing"), "a tela só abre endereços do próprio benchmark");
        pass("painel recebe perfil e benchmark; só endereços salvos podem ser abertos");
        // 11. with every specialty of the app, as in CoreDevice: the command reaches the business area, the question about it the manual
        TogetherTest.s = null; TogetherTest.start(); Company y = TogetherTest.z.books.add("Padaria Inventada"); y.know("nicho", "pães artesanais", "confirmado", "dono", java.time.LocalDate.of(2027, 1, 5)); y.know("localizacao", "Vila Serena", "confirmado", "dono", java.time.LocalDate.of(2027, 1, 5)); TogetherTest.z.books.save(y);
        for (String f : new String[]{"buscar concorrentes", "ONIRA, buscar concorrentes num raio de 50 km", "quem são os meus concorrentes"}) { Core.Answer an = TogetherTest.core.handle(f, true); ok(an.handled, f); has(an.text, "só funciona no tablet"); }
        has(TogetherTest.core.handle("como funciona a busca de concorrentes", true).text, "OpenStreetMap"); has(TogetherTest.core.handle("mostre o benchmark dos concorrentes", true).text, "Ainda não busquei");
        pass("com todas as especialidades juntas: o comando chega a Empresas; a pergunta sobre ele, ao manual");
        System.out.println("PASS " + n + " verificações de concorrentes");
    }
}
