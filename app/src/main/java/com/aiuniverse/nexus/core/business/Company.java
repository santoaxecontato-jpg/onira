package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Business DNA and numbers of one company. Each company has its own file; no method here can see another one. */
public final class Company {
    public static final List<String> CERTAINTY = Arrays.asList("confirmado", "estimado", "desatualizado", "desconhecido", "a validar");
    /** Profile fields, in the order they are worth asking. */
    public static final String[][] FIELDS = {
        {"segmento","Qual é o segmento? Por exemplo: loja virtual, loja física, agência, aplicativo, serviços."},{"modelo","Como a empresa ganha dinheiro?"},{"produtos","O que ela vende?"},{"publico","Quem é o cliente principal?"},{"diferencial","Por que o cliente escolhe esta empresa e não outra?"},{"metas","Qual é a meta principal, com número e prazo?"},{"canais_venda","Por onde vende hoje?"},{"custos_fixos_mes","Quanto custa manter a empresa por mês, mesmo sem vender?"},{"capacidade_dia","Quantos pedidos ou atendimentos a equipe consegue fazer por dia?"},{"orcamento_autorizado","Quanto está autorizado para gastar por mês, e com quê?"},
        {"canais_atendimento","Por onde atende os clientes?"},{"localizacao","Onde fica?"},{"fornecedores","Quais são os fornecedores principais?"},{"equipe","Quem trabalha nela e em quê?"},{"responsaveis","Quem decide preço, anúncio e compra?"},{"concorrentes","Quais são os concorrentes?"},{"posicionamento","Como quer ser vista?"},{"identidade_visual","Onde estão a marca e as cores?"},{"estrategias","Qual é a estratégia atual?"},{"obrigacoes","Que obrigações têm data, como impostos e contratos?"},{"ferramentas","Que sistemas usa?"},{"integracoes","O que já está conectado?"},{"datas","Quais datas do ano mais movimentam?"},{"automacoes","O que já é automático?"},{"processos","Que processos estão escritos?"},{"projetos","Que projetos estão abertos?"},{"problemas","Quais problemas você já conhece?"},{"riscos","O que pode parar a empresa?"},
        {"nicho","Dentro do segmento, qual é o nicho? Por exemplo: artigos religiosos, pães artesanais, moda praia."},{"formato","Vende só pela internet, só em loja física, ou nos dois?"},{"atuacao","Até onde vende: só na cidade, na região, no Brasil todo ou também fora?"}};
    /** Other names people use for a field when they talk. */
    static final String[][] ALIASES = {{"area_de_atuacao","atuacao"},{"area_atuacao","atuacao"},{"regiao","atuacao"},{"mercado","atuacao"},{"cidade","localizacao"},{"endereco","localizacao"},{"local","localizacao"},{"objetivos","metas"},{"objetivo","metas"},{"canais","canais_venda"},{"canais_de_venda","canais_venda"},{"publico_alvo","publico"},{"cliente","publico"},{"digital_ou_fisico","formato"},{"loja_fisica_ou_online","formato"},{"modelo_de_negocio","modelo"},{"produtos_e_servicos","produtos"},{"servicos","produtos"}};
    public final String id; final Map<String,Object> all;
    Company(String id, Map<String,Object> m) { this.id = id; all = m; }
    public static Company fresh(String name) { Map<String,Object> m = new LinkedHashMap<>(); m.put("nome", name.trim()); m.put("apelidos", new ArrayList<>()); return new Company(slug(name), m); }
    /** A company outside the books, for the robot. */
    public static Company named(String id) { return new Company(id, new LinkedHashMap<>()); }
    static String slug(String n) { return Text.key(n).replaceAll("[^a-z0-9]", ""); }
    public String name() { return Json.str(all.get("nome")); }
    public Map<String,Object> part(String k) { Object o = all.get(k); if (!(o instanceof Map)) { o = new LinkedHashMap<String,Object>(); all.put(k, o); } return Json.map(o); }
    public List<Object> nicknames() { return new ArrayList<>(list("apelidos")); }
    List<Object> list(String k) { Object o = all.get(k); if (!(o instanceof List)) { o = new ArrayList<>(); all.put(k, o); } return Json.list(o); }

    // ---- profile ----
    /** Dados que só as contas e a lei usam: guardados quando ditos, sem entrar nas perguntas do cadastro. */
    static final String[] EXTRA = {"regime", "atividade", "uf", "funcionarios", "anexo"};
    static String field(String said) { String k = Text.key(said).replace(' ', '_'); for (String x : EXTRA) if (x.equals(k)) return x; for (String[] a : ALIASES) if (a[0].equals(k)) return a[1]; for (String[] f : FIELDS) if (f[0].equals(k) || f[0].startsWith(k) && k.length() > 4 || k.startsWith(f[0].substring(0, Math.min(6, f[0].length()))) && k.length() > 4) return f[0]; return null; }
    public boolean know(String field, String value, String certainty, String source, LocalDate at) { if (!CERTAINTY.contains(certainty) || value == null || value.trim().isEmpty() || value.length() > 2000) return false; Map<String,Object> old = Json.map(part("dna").get(field)), f = new LinkedHashMap<>(); // a guess never replaces what was confirmed
        if ("confirmado".equals(old.get("estado")) && !certainty.equals("confirmado")) return false; f.put("valor", value.trim()); f.put("estado", certainty); f.put("fonte", source); f.put("em", at.toString()); if (!old.isEmpty()) f.put("antes", old.get("valor")); part("dna").put(field, f); return true; }
    public String dna(String field) { return Json.str(Json.map(part("dna").get(field)).get("valor")); }
    public String certainty(String field) { Object s = Json.map(part("dna").get(field)).get("estado"); return s == null ? "desconhecido" : s.toString(); }
    /** The sales channels written in the DNA, one by one: "Nuvemshop, Loja física e Kiwify". */
    public List<Object> canais() { List<Object> l = new ArrayList<>(); java.util.Set<String> seen = new TreeSet<>(); for (String c : dna("canais_venda").split("[;,\\n]|\\.(?:\\s|$)| e (?=\\p{Lu})")) { String n = c.trim(); if (n.length() > 1 && n.length() <= 40 && l.size() < 20 && seen.add(Text.key(n))) l.add(n); } return l; }
    /** One more sales channel, kept beside the others. */
    public String canal(String name, LocalDate at) { String n = name == null ? "" : name.trim(); if (n.length() < 2 || n.length() > 40 || n.matches(".*[;,\\n].*")) return "Nome de canal inválido."; for (Object o : canais()) if (Text.key(Json.str(o)).equals(Text.key(n))) return "Esse canal já está cadastrado."; List<Object> l = canais(); if (l.size() >= 20) return "Já há 20 canais nessa empresa."; l.add(n); StringBuilder b = new StringBuilder(); for (Object o : l) b.append(b.length() == 0 ? "" : ", ").append(o); return know("canais_venda", b.toString(), "confirmado", "dito pelo dono", at) ? "" : "Não consegui guardar o canal."; }
    /** Up to two questions at a time: the profile grows in conversation, not in a form. */
    public List<String> ask(int max) { List<String> l = new ArrayList<>(); for (String[] f : FIELDS) { if (l.size() >= max) break; String c = certainty(f[0]); if (c.equals("desconhecido") || c.equals("desatualizado") || c.equals("a validar")) l.add(c.equals("desconhecido") ? f[1] : "Confirma \"" + dna(f[0]) + "\" para " + f[0].replace('_', ' ') + "?"); } return l; }
    public int complete() { int n = 0; for (String[] f : FIELDS) if (!certainty(f[0]).equals("desconhecido")) n++; return n * 100 / FIELDS.length; }

    static final int PRODUCTS = 15_000;
    /** Large parts live in files of their own and are written only when they change. */
    static final String[] BIG = {"produtos", "pedidos", "extrato"}; boolean dirty; void touched() { dirty = true; }

    // ---- numbers ----
    /** Weight of a source when two disagree: the sales system wins over the ad platform. */
    static int trust(String source) { String s = Text.fold(source); if (s.contains("nuvemshop") || s.contains("extrato classificado")) return 3; return s.contains("contador") || s.contains("banco") ? 5 : s.contains("venda") || s.contains("estoque") || s.contains("financeiro") || s.contains("arquivo") ? 4 : s.contains("dono") || s.contains("pessoa") ? 3 : s.contains("site") || s.contains("analise") ? 3 : s.contains("anuncio") || s.contains("plataforma") ? 2 : 1; }
    /** Stores one number of one period. Returns what is wrong with it, or "". Same number, period and source replaces the old one, so syncing twice never doubles. */
    public String put(String key, double v, LocalDate from, LocalDate to, String source, String certainty, LocalDate at, String currency) {
        String[] d = Shelf.get().data.get(key); if (d == null) return "Dado desconhecido: " + key; if (Double.isNaN(v) || Double.isInfinite(v) || Math.abs(v) > 1e12) return "Número inválido em " + d[1]; if (to.isBefore(from)) return "Período invertido"; if (to.isAfter(at.plusDays(1)) && !key.endsWith("previstos")) return "Período no futuro em " + d[1];
        if (v < 0 && !key.matches("lucro_liquido|resultado_do_investimento|saldo_inicial")) return "Valor negativo em " + d[1]; if (d[2].equals("dinheiro") && !currency.equals("BRL")) return "Moeda " + currency + " sem conversão registrada em " + d[1]; if (!CERTAINTY.contains(certainty)) return "Estado inválido";
        List<Object> l = list("numeros"); for (int i = l.size() - 1; i >= 0; i--) { Map<String,Object> o = Json.map(l.get(i)); if (key.equals(o.get("k")) && from.toString().equals(o.get("de")) && to.toString().equals(o.get("ate")) && source.equals(o.get("fonte"))) l.remove(i); }
        Map<String,Object> o = new LinkedHashMap<>(); o.put("k", key); o.put("v", v); o.put("de", from.toString()); o.put("ate", to.toString()); o.put("fonte", source); o.put("estado", certainty); o.put("em", at.toString()); l.add(o); while (l.size() > 3000) l.remove(0); return "";
    }
    static final class Num { double v; String from, to, source, state, at, note = ""; }
    /** The number of this period from the most trustworthy source, with a note when sources disagree. */
    Num num(String key, String from, String to) { Num best = null; double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE; for (Object x : list("numeros")) { Map<String,Object> o = Json.map(x); if (!key.equals(o.get("k")) || !from.equals(o.get("de")) || !to.equals(o.get("ate"))) continue; Num n = new Num(); n.v = ((Number) o.get("v")).doubleValue(); n.from = from; n.to = to; n.source = Json.str(o.get("fonte")); n.state = Json.str(o.get("estado")); n.at = Json.str(o.get("em")); lo = Math.min(lo, n.v); hi = Math.max(hi, n.v); if (best == null || trust(n.source) > trust(best.source) || trust(n.source) == trust(best.source) && n.at.compareTo(best.at) > 0) best = n; }
        if (best != null && hi - lo > 0.05 * Math.abs(hi)) best.note = "as fontes divergem em " + Shelf.get().data.get(key)[1]; return best; }
    /** Periods with any number, newest first. */
    List<String[]> periods() { TreeSet<String> t = new TreeSet<>(); for (Object x : list("numeros")) { Map<String,Object> o = Json.map(x); t.add(o.get("ate") + "|" + o.get("de")); } List<String[]> l = new ArrayList<>(); for (String s : t.descendingSet()) { String[] p = s.split("\\|"); l.add(new String[]{p[1], p[0]}); } return l; }
    public void source(String name, LocalDate at, boolean ok) { Map<String,Object> m = new LinkedHashMap<>(); m.put("em", at.toString()); m.put("ok", ok); part("fontes").put(name, m); }

    // ---- things and how they relate ----
    /** Campaigns, products, calendar entries, experiments. The same id is updated, never repeated. */
    public void entity(String kind, String id, Map<String,Object> v) { if (!kind.matches("campanhas|produtos|calendario|experimentos|metas|projetos|despesas")) throw new IllegalArgumentException(kind); Map<String,Object> old = Json.map(part(kind).get(id)), n = new LinkedHashMap<>(old); n.putAll(v); if (kind.equals("produtos") && old.get("preco") != null && v.get("preco") != null && !old.get("preco").equals(v.get("preco"))) n.put("preco_anterior", old.get("preco")); n.put("id", id); part(kind).put(id, n); if (kind.equals("produtos")) dirty = true; }
    public List<Map<String,Object>> entities(String kind) { List<Map<String,Object>> l = new ArrayList<>(); for (Object o : part(kind).values()) l.add(Json.map(o)); return l; }
    public Map<String,Object> entity(String kind, String id) { Object o = part(kind).get(id); return o == null ? null : Json.map(o); }
    /** Light graph: everything one step away. Products, campaigns, calendar and experiments point to each other by id. */
    public List<String> near(String id) { TreeSet<String> out = new TreeSet<>(); for (String k : new String[]{"campanhas","calendario","experimentos","produtos"}) for (Map<String,Object> e : entities(k)) { boolean self = id.equals(e.get("id")); for (String r : new String[]{"produtos","campanhas","campanha"}) { Object v = e.get(r); List<Object> to = v instanceof List ? Json.list(v) : v == null ? new ArrayList<>() : Arrays.asList(v); if (self) for (Object t : to) out.add(r.substring(0, 8) + ":" + t); else if (to.contains(id)) out.add(k + ":" + e.get("id")); } } return new ArrayList<>(out); }
}
