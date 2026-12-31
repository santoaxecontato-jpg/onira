package com.aiuniverse.nexus.core;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Web search without Android: Tavily, then Gemini with Google Search, then keyless news and Wikipedia.
 * Every failure is classified ({@link Etapa.Falha}); the next source is tried only when it can help
 * (no internet stops everything), and the answer always says which source was used and why others were skipped.
 * Request and answer formats follow docs.tavily.com (search endpoint, 2026-12) and ai.google.dev (generateContent, groundingMetadata).
 */
public final class Pesquisa {
    /** The only way out. {@code json} null means GET. Throws IOException when there is no answer at all. */
    public interface Rede { Resposta chamar(String url, Map<String,String> cabecalhos, String json) throws IOException; }
    public static final class Resposta {
        public final int codigo; public final String texto; public final String espera;
        public Resposta(int codigo, String texto, String espera) { this.codigo = codigo; this.texto = texto == null ? "" : texto; this.espera = espera; }
    }
    /** One result: always with the address it came from. */
    public static final class Item {
        public String titulo = "", url = "", trecho = "", data = "", fonte = ""; public double nota = -1;
        public Map<String,Object> json() { Map<String,Object> m = new LinkedHashMap<>(); m.put("titulo", titulo); m.put("url", url); m.put("trecho", trecho); if (!data.isEmpty()) m.put("data", data); m.put("fonte", fonte); return m; }
    }
    /** What to look for. Defaults cost one Tavily credit (search_depth basic). */
    public static final class Pedido {
        public String consulta = "", topico = "general", periodo = "", pais = "", profundidade = "basic"; public int maximo = 8; /** false: no keyless headlines and encyclopedia, for searches where they cannot help */ public boolean basica = true; public final List<String> dominios = new ArrayList<>(), fora = new ArrayList<>(); public boolean resumo = true;
        public Pedido(String consulta) { this.consulta = consulta == null ? "" : consulta.trim(); }
    }
    public static final class Resultado {
        public final List<Item> itens = new ArrayList<>(); public String resumo = "", fonte = ""; public final List<String> avisos = new ArrayList<>(); public Etapa.Falha parou;
        public boolean vazio() { return itens.isEmpty() && resumo.isEmpty(); }
        /** Ready to be read by the model or said: what was found, from where, and what did not work. */
        public String texto() {
            StringBuilder b = new StringBuilder();
            if (vazio()) b.append(parou == Etapa.Falha.SEM_INTERNET ? "A pesquisa não aconteceu: o tablet está sem internet." : "A pesquisa não retornou resultados.");
            else { b.append("Fonte usada: ").append(fonte).append(".\n"); if (!resumo.isEmpty()) b.append("Resumo: ").append(resumo).append('\n');
                for (Item i : itens) b.append("- ").append(i.data.isEmpty() ? "" : "[" + i.data + "] ").append(i.titulo).append(" | ").append(i.url).append(i.trecho.isEmpty() ? "" : " | " + i.trecho).append('\n'); }
            for (String a : avisos) b.append("(").append(a).append(")\n");
            return b.toString().trim();
        }
    }

    public static final String TAVILY = "https://api.tavily.com/search", GEMINI = "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent";
    private final Rede rede; private final Etapa.Ouvinte ouvinte; private final String tarefa; private final java.util.function.LongSupplier relogio;
    /** @param relogio milliseconds since 1970, for the steps; null uses the system clock */
    public Pesquisa(Rede rede, Etapa.Ouvinte ouvinte, String tarefa, java.util.function.LongSupplier relogio) { this.rede = rede; this.ouvinte = ouvinte; this.tarefa = tarefa == null ? "" : tarefa; this.relogio = relogio; }
    private void conta(Etapa.Tipo t, String texto, String ferramenta, int tentativa, int restantes, Etapa.Falha f) {
        if (ouvinte == null) return; try { ouvinte.etapa(new Etapa(tarefa, t, texto, ferramenta, tentativa, restantes, f, relogio == null ? System.currentTimeMillis() : relogio.getAsLong())); } catch (RuntimeException e) { /* whoever shows the steps never stops the search */ }
    }

    /* ---------------- classification ---------------- */
    /** Tavily: 400/422 request, 401 key, 429 rate, 432 plan, 433 pay-as-you-go, 434 capacity, 5xx server (docs.tavily.com, search endpoint). */
    public static Etapa.Falha falhaTavily(int codigo) {
        switch (codigo) { case 401: case 403: return Etapa.Falha.CONFIGURACAO; case 429: case 432: case 433: return Etapa.Falha.LIMITE; case 400: case 422: return Etapa.Falha.FORMATO; case 434: return Etapa.Falha.INDISPONIVEL; default: return codigo >= 500 ? Etapa.Falha.TEMPORARIA : Etapa.Falha.INCOMPATIVEL; }
    }
    /** Gemini: 400 bad request or key, 403 permission, 429 quota (RESOURCE_EXHAUSTED), 5xx server. */
    public static Etapa.Falha falhaGemini(int codigo, String corpo) {
        if (codigo == 429) return Etapa.Falha.LIMITE; if (codigo == 401 || codigo == 403 || codigo == 400 && corpo.contains("API_KEY")) return Etapa.Falha.CONFIGURACAO; if (codigo == 400) return Etapa.Falha.FORMATO; if (codigo == 404) return Etapa.Falha.INCOMPATIVEL; return codigo >= 500 ? Etapa.Falha.TEMPORARIA : Etapa.Falha.INCOMPATIVEL;
    }
    /** No answer at all: the name did not resolve or nothing connected means this tablet is offline; a slow answer is temporary. */
    public static Etapa.Falha falhaRede(IOException e) {
        return e instanceof java.net.UnknownHostException || e instanceof java.net.NoRouteToHostException || e instanceof java.net.ConnectException && String.valueOf(e.getMessage()).contains("unreachable") ? Etapa.Falha.SEM_INTERNET : Etapa.Falha.TEMPORARIA;
    }
    /** Another source only helps when the problem was this source. Without internet, every other one fails the same way. */
    public static boolean outraAjuda(Etapa.Falha f) { return f != Etapa.Falha.SEM_INTERNET; }
    /** The error text of Tavily, {"detail":{"error":"…"}}, cut short. Never contains the key: Tavily does not echo it. */
    public static String detalhe(String corpo) {
        Map<String,Object> o = Json.object(corpo); if (o == null) return ""; Object d = o.get("detail"); String t = d instanceof Map ? Json.str(Json.map(d).get("error")) : d instanceof List && !Json.list(d).isEmpty() ? Json.str(Json.map(Json.list(d).get(0)).get("msg")) : Json.str(d);
        if (t.isEmpty()) { Map<String,Object> e = Json.map(o.get("error")); t = Json.str(e.get("message")); }
        t = t.replaceAll("tvly-[A-Za-z0-9_-]+", "tvly-…").replaceAll("AIza[0-9A-Za-z_-]+", "AIza…"); return t.length() > 160 ? t.substring(0, 160) + "…" : t;
    }
    /** What to tell the person, in plain words. */
    public static String explica(String fonte, Etapa.Falha f, int codigo, String detalhe) {
        String d = detalhe == null || detalhe.isEmpty() ? "" : ": " + detalhe;
        switch (f) {
            case CONFIGURACAO: return fonte + " recusou a chave (" + codigo + ")" + d + ". Confira a chave em Ajustes";
            case LIMITE: return codigo == 432 ? fonte + " avisa que o limite do plano acabou (432); o plano grátis renova todo mês" : codigo == 433 ? fonte + " avisa que o limite do pagamento por uso acabou (433)" : fonte + " pediu para esperar (" + codigo + ", muitas consultas seguidas)";
            case FORMATO: return fonte + " não aceitou o pedido (" + codigo + ")" + d;
            case INDISPONIVEL: return fonte + " está sem capacidade agora (" + codigo + ")";
            case TEMPORARIA: return codigo > 0 ? fonte + " teve um erro do lado dele (" + codigo + ")" : fonte + " demorou demais para responder";
            case SEM_INTERNET: return "sem internet";
            case BAIXA_QUALIDADE: return fonte + " respondeu sem nenhum resultado";
            default: return fonte + " respondeu de um jeito inesperado (" + codigo + ")";
        }
    }

    /* ---------------- formats ---------------- */
    /** Request body of Tavily. country only goes with topic general, as the documentation says. */
    public static String corpoTavily(Pedido p) {
        Map<String,Object> m = new LinkedHashMap<>(); m.put("query", p.consulta); m.put("topic", p.topico); m.put("search_depth", p.profundidade); m.put("max_results", (long) Math.max(1, Math.min(20, p.maximo)));
        if (p.resumo) m.put("include_answer", "basic"); if (!p.periodo.isEmpty()) m.put("time_range", p.periodo); if (!p.pais.isEmpty() && p.topico.equals("general")) m.put("country", p.pais);
        if (!p.dominios.isEmpty()) m.put("include_domains", new ArrayList<Object>(p.dominios)); if (!p.fora.isEmpty()) m.put("exclude_domains", new ArrayList<Object>(p.fora)); if (p.topico.equals("news")) m.put("include_published_date", true);
        return Json.write(m);
    }
    /** All results of a 200 answer of Tavily, in the order given (score, highest first). */
    public static Resultado lerTavily(String corpo) {
        Resultado r = new Resultado(); r.fonte = "Tavily"; Map<String,Object> o = Json.object(corpo); if (o == null) { r.parou = Etapa.Falha.FORMATO; return r; }
        r.resumo = limpa(Json.str(o.get("answer")), 700);
        for (Object x : Json.list(o.get("results"))) { Map<String,Object> m = Json.map(x); Item i = new Item(); i.titulo = limpa(Json.str(m.get("title")), 200); i.url = Json.str(m.get("url")); i.trecho = limpa(Json.str(m.get("content")), 420); i.data = Json.str(m.get("published_date")); if (i.data.equals("null")) i.data = ""; i.fonte = "Tavily"; i.nota = m.get("score") instanceof Number ? ((Number) m.get("score")).doubleValue() : -1; if (i.url.startsWith("https://") || i.url.startsWith("http://")) r.itens.add(i); }
        return r;
    }
    public static String corpoGemini(String consulta) {
        Map<String,Object> part = new LinkedHashMap<>(); part.put("text", "Pesquise e responda em português com fatos, datas e as páginas de onde vieram: " + consulta);
        Map<String,Object> content = new LinkedHashMap<>(); List<Object> parts = new ArrayList<>(); parts.add(part); content.put("parts", parts); List<Object> contents = new ArrayList<>(); contents.add(content);
        Map<String,Object> tool = new LinkedHashMap<>(); tool.put("google_search", new LinkedHashMap<>()); List<Object> tools = new ArrayList<>(); tools.add(tool);
        Map<String,Object> m = new LinkedHashMap<>(); m.put("contents", contents); m.put("tools", tools); return Json.write(m);
    }
    /** A plain question to Gemini, with no search: only for writing a summary from data already collected. */
    public static String corpoTexto(String pedido) {
        Map<String,Object> part = new LinkedHashMap<>(); part.put("text", pedido); List<Object> parts = new ArrayList<>(); parts.add(part); Map<String,Object> content = new LinkedHashMap<>(); content.put("parts", parts); List<Object> contents = new ArrayList<>(); contents.add(content);
        Map<String,Object> m = new LinkedHashMap<>(); m.put("contents", contents); return Json.write(m);
    }
    /** Text and grounding sources of a generateContent answer. Text with no source is kept, and marked as such. */
    public static Resultado lerGemini(String corpo) {
        Resultado r = new Resultado(); r.fonte = "Gemini com Google Search"; Map<String,Object> o = Json.object(corpo); if (o == null) { r.parou = Etapa.Falha.FORMATO; return r; }
        List<Object> cs = Json.list(o.get("candidates")); if (cs.isEmpty()) { r.parou = Etapa.Falha.BAIXA_QUALIDADE; return r; } Map<String,Object> c = Json.map(cs.get(0)); StringBuilder t = new StringBuilder();
        for (Object p : Json.list(Json.map(c.get("content")).get("parts"))) t.append(Json.str(Json.map(p).get("text"))); r.resumo = limpa(t.toString(), 4000);
        for (Object x : Json.list(Json.map(c.get("groundingMetadata")).get("groundingChunks"))) { Map<String,Object> w = Json.map(Json.map(x).get("web")); if (Json.str(w.get("uri")).isEmpty()) continue; Item i = new Item(); i.titulo = limpa(Json.str(w.get("title")), 200); i.url = Json.str(w.get("uri")); i.fonte = "Gemini com Google Search"; r.itens.add(i); if (r.itens.size() >= 8) break; }
        if (!r.resumo.isEmpty() && r.itens.isEmpty()) r.avisos.add("o Gemini respondeu sem apontar páginas; trate como não verificado");
        return r;
    }
    /** Google News RSS: up to six headlines with date. */
    public static List<Item> lerNoticias(String xml) {
        List<Item> l = new ArrayList<>(); Matcher m = Pattern.compile("(?s)<item>.*?<title>(.*?)</title>.*?<link>(.*?)</link>.*?<pubDate>(.*?)</pubDate>").matcher(xml);
        while (l.size() < 6 && m.find()) { Item i = new Item(); i.titulo = limpa(html(m.group(1)), 200); i.url = m.group(2).trim(); i.data = m.group(3).trim(); i.fonte = "Google Notícias"; l.add(i); } return l;
    }
    public static List<Item> lerWikipedia(String json) {
        List<Item> l = new ArrayList<>(); Map<String,Object> o = Json.object(json); if (o == null) return l;
        for (Object x : Json.list(Json.map(o.get("query")).get("search"))) { Map<String,Object> m = Json.map(x); Item i = new Item(); i.titulo = Json.str(m.get("title")); i.url = "https://pt.wikipedia.org/wiki/" + enc(i.titulo.replace(' ', '_')); i.trecho = limpa(html(Json.str(m.get("snippet"))), 260); i.fonte = "Wikipédia"; l.add(i); } return l;
    }

    /* ---------------- the search ---------------- */
    /** @param tavily key or "" · @param gemini key or "" */
    public Resultado buscar(Pedido p, String tavily, String gemini) {
        if (SoBase.fechado()) { Resultado n = new Resultado(); n.fonte = "nenhuma"; n.avisos.add("modo só base: não pesquisei nada de fora"); return n; }
        List<String> avisos = new ArrayList<>(); int sobra = (tavily.isEmpty() ? 0 : 1) + (gemini.isEmpty() ? 0 : 1) + 1;
        conta(Etapa.Tipo.INICIO, "Pesquisando: " + limpa(p.consulta, 80), "", 0, sobra, null);
        if (tavily.isEmpty()) avisos.add("sem chave da Tavily em Ajustes");
        else { sobra--; Resultado r = tentaTavily(p, tavily, avisos, sobra); if (r != null) return fim(r, avisos); if (avisos.contains("sem internet")) return semRede(avisos); }
        if (gemini.isEmpty()) avisos.add("sem chave do Gemini em Ajustes");
        else { sobra--; Resultado r = tentaGemini(p, gemini, avisos, sobra); if (r != null) return fim(r, avisos); if (avisos.contains("sem internet")) return semRede(avisos); }
        if (!p.basica) { Resultado r = new Resultado(); r.fonte = "nenhuma"; return fim(r, avisos); }
        Resultado r = basica(p, avisos); return fim(r, avisos);
    }
    private Resultado fim(Resultado r, List<String> avisos) { r.avisos.addAll(0, avisos); conta(r.vazio() ? Etapa.Tipo.DESISTENCIA : Etapa.Tipo.CONCLUIDO, r.vazio() ? "Nenhuma fonte trouxe resultado." : r.itens.size() + " resultados, fonte: " + r.fonte + ".", r.fonte, 0, 0, r.vazio() ? Etapa.Falha.BAIXA_QUALIDADE : null); return r; }
    private Resultado semRede(List<String> avisos) { Resultado r = new Resultado(); r.parou = Etapa.Falha.SEM_INTERNET; avisos.remove("sem internet"); r.avisos.addAll(avisos); conta(Etapa.Tipo.DESISTENCIA, "Sem internet: nenhuma outra fonte resolve isso.", "", 0, 0, Etapa.Falha.SEM_INTERNET); return r; }
    private void falhou(String fonte, Etapa.Falha f, int codigo, String det, List<String> avisos, int sobra) {
        String t = explica(fonte, f, codigo, det); avisos.add(t); conta(Etapa.Tipo.FALHA, cap(t) + ".", fonte, 1, sobra, f);
        if (outraAjuda(f) && sobra > 0) conta(Etapa.Tipo.TROCA, "Vou tentar outra fonte.", fonte, 0, sobra, f);
    }
    private Resultado tentaTavily(Pedido p, String chave, List<String> avisos, int sobra) {
        conta(Etapa.Tipo.FERRAMENTA, "Buscando na Tavily.", "Tavily", 1, sobra, null);
        Map<String,String> h = new LinkedHashMap<>(); h.put("Authorization", "Bearer " + chave);
        try {
            Resposta r = rede.chamar(TAVILY, h, corpoTavily(p));
            if (r.codigo != 200) { falhou("A Tavily", falhaTavily(r.codigo), r.codigo, detalhe(r.texto), avisos, sobra); return null; }
            Resultado x = lerTavily(r.texto); if (x.parou != null) { falhou("A Tavily", x.parou, 200, "", avisos, sobra); return null; }
            if (x.itens.isEmpty()) { falhou("A Tavily", Etapa.Falha.BAIXA_QUALIDADE, 200, "", avisos, sobra); return null; } return x;
        } catch (IOException e) { Etapa.Falha f = falhaRede(e); falhou("A Tavily", f, 0, "", avisos, sobra); if (f == Etapa.Falha.SEM_INTERNET) avisos.set(avisos.size() - 1, "sem internet"); return null; }
    }
    private Resultado tentaGemini(Pedido p, String chave, List<String> avisos, int sobra) {
        conta(Etapa.Tipo.FERRAMENTA, "Buscando com o Gemini e o Google.", "Gemini", 1, sobra, null);
        Map<String,String> h = new LinkedHashMap<>(); h.put("x-goog-api-key", chave);
        try {
            Resposta r = rede.chamar(GEMINI, h, corpoGemini(p.consulta));
            if (r.codigo != 200) { falhou("O Gemini", falhaGemini(r.codigo, r.texto), r.codigo, detalhe(r.texto), avisos, sobra); return null; }
            Resultado x = lerGemini(r.texto); if (x.parou != null || x.vazio()) { falhou("O Gemini", x.parou == null ? Etapa.Falha.BAIXA_QUALIDADE : x.parou, 200, "", avisos, sobra); return null; } return x;
        } catch (IOException e) { Etapa.Falha f = falhaRede(e); falhou("O Gemini", f, 0, "", avisos, sobra); if (f == Etapa.Falha.SEM_INTERNET) avisos.set(avisos.size() - 1, "sem internet"); return null; }
    }
    /** Keyless public sources. News only for questions about news; the encyclopedia for the rest too. */
    private Resultado basica(Pedido p, List<String> avisos) {
        Resultado r = new Resultado(); r.fonte = "Google Notícias e Wikipédia (busca básica, sem chave)"; conta(Etapa.Tipo.FERRAMENTA, "Buscando nas notícias e na Wikipédia.", "busca básica", 1, 0, null);
        try { Resposta x = rede.chamar("https://news.google.com/rss/search?hl=pt-BR&gl=BR&ceid=BR:pt-419&q=" + enc(p.consulta), null, null); if (x.codigo == 200) r.itens.addAll(lerNoticias(x.texto)); else avisos.add("Google Notícias respondeu " + x.codigo); }
        catch (IOException e) { if (falhaRede(e) == Etapa.Falha.SEM_INTERNET) { r.parou = Etapa.Falha.SEM_INTERNET; return r; } avisos.add("Google Notícias não respondeu"); }
        try { Resposta x = rede.chamar("https://pt.wikipedia.org/w/api.php?action=query&list=search&format=json&srlimit=4&srsearch=" + enc(p.consulta), null, null); if (x.codigo == 200) r.itens.addAll(lerWikipedia(x.texto)); else avisos.add("Wikipédia respondeu " + x.codigo); }
        catch (IOException e) { avisos.add("Wikipédia não respondeu"); }
        if (!r.itens.isEmpty()) r.avisos.add("busca básica: só manchetes e enciclopédia; para busca completa, adicione a chave da Tavily ou do Gemini em Ajustes");
        return r;
    }

    /* ---------------- helpers ---------------- */
    /** Questions about what is happening now go to the news topic of the last week. */
    public static Pedido pedido(String consulta) {
        Pedido p = new Pedido(consulta); String k = Text.key(consulta);
        if (k.matches(".*\\b(?:noticias?|ultimas|hoje|ontem|esta semana|aconteceu|lancamento|lancou|anunciou)\\b.*")) { p.topico = "news"; p.periodo = "week"; } else p.pais = "brazil";
        return p;
    }
    public static String enc(String s) { try { return URLEncoder.encode(s, "UTF-8"); } catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); } }
    public static String limpa(String s, int max) { s = s == null ? "" : s.replaceAll("\\s+", " ").trim(); return s.length() > max ? s.substring(0, max) + "…" : s; }
    /** Plain text of a small piece of HTML: tags out, the common entities back. */
    public static String html(String s) {
        s = s.replace("<![CDATA[", "").replace("]]>", "").replaceAll("<[^>]{0,400}>", "");
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]{1,6});").matcher(s); StringBuffer b = new StringBuffer(); while (m.find()) { int c; try { c = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16); } catch (NumberFormatException e) { c = '?'; } m.appendReplacement(b, Matcher.quoteReplacement(Character.isValidCodePoint(c) ? new String(Character.toChars(c)) : "?")); } m.appendTail(b);
        return b.toString().replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&apos;", "'").replace("&amp;", "&").trim();
    }
    static String cap(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1); }
}
