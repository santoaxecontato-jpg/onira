package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** The DNA page of one company: every basic answer in one place, what OFOM concludes from it without any AI, and the public part that may go along with a request to write something.
 *  Each conclusion says which answer it came from. What is not written is said as missing, never supposed. */
public final class Dna {
    private Dna() {}
    /** field, label, group. The first group holds the first questions; the last ones never leave the tablet. */
    static final String[][] CAMPOS = {
        {"nome", "Nome da empresa", "Básico"}, {"segmento", "Segmento", "Básico"}, {"nicho", "Nicho", "Básico"}, {"produtos", "Produtos e serviços", "Básico"}, {"publico", "Cliente principal", "Básico"}, {"localizacao", "Cidade e estado", "Básico"}, {"atuacao", "Até onde vende", "Básico"}, {"formato", "Internet, loja física ou os dois", "Básico"}, {"modelo", "Como ganha dinheiro", "Básico"},
        {"diferencial", "Por que escolhem você", "Marca e mensagens"}, {"posicionamento", "Como quer ser vista", "Marca e mensagens"}, {"identidade_visual", "Marca e cores", "Marca e mensagens"}, {"canais_venda", "Canais de venda (separe por vírgula)", "Básico"}, {"canais_atendimento", "Por onde atende", "Marca e mensagens"}, {"datas", "Datas que movimentam", "Marca e mensagens"},
        {"metas", "Meta principal, com número e prazo", "Metas e estratégia"}, {"estrategias", "Estratégia atual", "Metas e estratégia"}, {"concorrentes", "Concorrentes", "Metas e estratégia"}, {"projetos", "Projetos abertos", "Metas e estratégia"}, {"problemas", "Problemas que você já conhece", "Metas e estratégia"}, {"riscos", "O que pode parar a empresa", "Metas e estratégia"},
        {"custos_fixos_mes", "Custo fixo por mês", "Dinheiro e lei"}, {"orcamento_autorizado", "Gasto autorizado por mês", "Dinheiro e lei"}, {"regime", "Regime tributário (MEI, Simples…)", "Dinheiro e lei"}, {"atividade", "Atividade no CNPJ", "Dinheiro e lei"}, {"uf", "Estado do CNPJ", "Dinheiro e lei"}, {"funcionarios", "Quantos funcionários", "Dinheiro e lei"}, {"obrigacoes", "Obrigações com data", "Dinheiro e lei"},
        {"equipe", "Quem trabalha e em quê", "Operação"}, {"responsaveis", "Quem decide preço, anúncio e compra", "Operação"}, {"capacidade_dia", "Pedidos por dia que consegue fazer", "Operação"}, {"fornecedores", "Fornecedores principais", "Operação"}, {"ferramentas", "Sistemas que usa", "Operação"}, {"processos", "Processos escritos", "Operação"}, {"automacoes", "O que já é automático", "Operação"}};
    /** Only what any client could already see. Never costs, budget, taxes, suppliers, people, goals, problems or risks. */
    static final List<String> PUBLICO = Arrays.asList("segmento", "nicho", "produtos", "publico", "localizacao", "atuacao", "formato", "diferencial", "posicionamento", "canais_venda", "canais_atendimento");
    static boolean tem(String campo) { for (String[] c : CAMPOS) if (c[0].equals(campo)) return true; return false; }

    public static List<Object> campos(Company c) {
        List<Object> l = new ArrayList<>(); for (String[] f : CAMPOS) { Map<String,Object> m = new LinkedHashMap<>(); boolean name = f[0].equals("nome"); String ask = ""; for (String[] q : Company.FIELDS) if (q[0].equals(f[0])) ask = q[1]; m.put("campo", f[0]); m.put("rotulo", f[1]); m.put("grupo", f[2]); m.put("pergunta", ask); m.put("valor", name ? c.name() : c.dna(f[0])); m.put("estado", name ? "confirmado" : c.certainty(f[0])); m.put("em", name ? "" : Json.str(Json.map(c.part("dna").get(f[0])).get("em"))); m.put("ia", PUBLICO.contains(f[0]) || name); l.add(m); } return l;
    }
    /** @return what is wrong, or "" */
    static String gravar(Books books, Company c, String campo, String valor, LocalDate hoje) {
        String v = valor == null ? "" : valor.trim(); if (!tem(campo)) return "Campo desconhecido."; if (v.length() > 600) return "Texto longo demais: até 600 letras.";
        if (campo.equals("nome")) { if (v.length() < 2 || v.length() > 40) return "O nome precisa ter de 2 a 40 letras."; for (Company o : books.all()) if (!o.id.equals(c.id) && Text.key(o.name()).equals(Text.key(v))) return "Já existe uma empresa com esse nome."; String old = c.name(); if (!Text.key(old).equals(Text.key(v)) && !c.list("apelidos").contains(old)) c.list("apelidos").add(old); c.all.put("nome", v); return ""; }
        if (v.isEmpty()) { c.part("dna").remove(campo); return ""; } return c.know(campo, v, "confirmado", "dito pelo dono", hoje) ? "" : "Não consegui guardar esse dado.";
    }

    /* ---------------- what goes along with a request to an AI ---------------- */
    private static final Pattern ASSUNTO = Pattern.compile("\\b(?:empresa|negocio|loja|marca|clientes?|posts?|postagens?|legendas?|mensage(?:m|ns)|respostas? para|campanhas?|anuncios?|promoc(?:ao|oes)|produtos?|vendas?|vender|estrategias?|marketing|catalogo|instagram|whatsapp|roteiros?|slogan|descricao|divulg\\w*|conteudos?|publico|concorrentes?|orcamento para)\\b");
    static boolean ligado(Company c) { return !Boolean.FALSE.equals(c.all.get("dna_ia")); }
    /** The public profile of the company this request is about, or "". With more than one company and none named, none goes: data of one never enters the other. */
    static String paraIa(Books books, String pedido) {
        String k = Text.key(pedido == null ? "" : pedido); Company c = books.named(k); List<Company> all = books.all(); if (c == null && all.size() == 1 && ASSUNTO.matcher(k).find()) c = all.get(0); if (c == null || !ligado(c)) return "";
        StringBuilder b = new StringBuilder(); for (String[] f : CAMPOS) if (PUBLICO.contains(f[0])) { String v = c.dna(f[0]).trim(); if (!v.isEmpty()) b.append("- ").append(f[1]).append(": ").append(v.length() > 200 ? v.substring(0, 200) : v).append('\n'); } return b.length() == 0 ? "" : "Empresa: " + c.name() + "\n" + b.toString().trim();
    }

    /* ---------------- what the answers show ---------------- */
    private static int itens(String v) { int n = 0; for (String x : v.split("[;,\\n]| e ")) if (x.trim().length() > 1) n++; return n; }
    private static void junta(List<Map<String,Object>> l, String tipo, String texto, String porque, String base) { Map<String,Object> m = new LinkedHashMap<>(); m.put("tipo", tipo); m.put("texto", texto); m.put("porque", porque); m.put("base", base); l.add(m); }
    /** tipo: perigo, correcao, passo or forca; base: "número" when it was calculated from data, "cadastro" when it reads an answer, "hipótese" when it still has to be checked. */
    static List<Map<String,Object>> leitura(Company c, Doctor d, LocalDate hoje) {
        List<Map<String,Object>> l = new ArrayList<>(); java.util.function.Function<String,String> v = f -> c.dna(f).trim(), k = f -> Text.key(c.dna(f));
        for (Map<String,Object> a : d.radar(true)) if (l.size() < 5) junta(l, "perigo", Json.str(a.get("o_que")), "Sugestão: " + Json.str(a.get("acao")), "número");
        int n = 0; for (Doctor.Todo t : d.todo()) if (n++ < 4) junta(l, t.type.equals("correcao") ? "correcao" : "passo", t.title, "Porque " + t.why, "número");
        String vende = k.apply("canais_venda"), forn = v.apply("fornecedores"), dif = k.apply("diferencial"), pub = k.apply("publico"), meta = v.apply("metas"), regime = k.apply("regime"), lugar = k.apply("formato");
        if (!vende.isEmpty() && itens(c.dna("canais_venda")) == 1) junta(l, "perigo", "A venda depende de um canal só: " + v.apply("canais_venda"), "Se ele cair ou mudar a regra, a venda para. Teste um segundo canal pequeno.", "cadastro");
        if (vende.matches(".*\\b(?:mercado livre|shopee|amazon|magalu|marketplace\\w*)\\b.*") && !vende.matches(".*\\b(?:site|loja propria|nuvemshop|loja fisica|whatsapp|instagram)\\b.*")) junta(l, "perigo", "O cliente é do marketplace, não seu", "Sem canal próprio, você não consegue chamar o cliente de volta.", "hipótese");
        if (!forn.isEmpty() && itens(forn) == 1) junta(l, "perigo", "Um fornecedor só: " + forn, "Um atraso dele para a sua entrega. Tenha um segundo já cotado.", "cadastro");
        if (dif.matches(".*\\b(?:preco|barat\\w+|desconto)\\b.*") && !dif.matches(".*\\b(?:qualidade|atendimento|entrega|exclusiv\\w*|garantia|prazo)\\b.*")) junta(l, "perigo", "O diferencial é só preço", "Outro sempre pode baixar mais. Some um motivo que não seja preço, como prazo, garantia ou atendimento.", "hipótese");
        if (regime.contains("mei")) { String q = v.apply("funcionarios").replaceAll("\\D", ""); if (!q.isEmpty() && q.length() < 5 && Integer.parseInt(q) > 1) junta(l, "perigo", "MEI com mais de um funcionário", "O MEI pode ter no máximo um empregado. Confirme com o contador a mudança de porte.", "cadastro"); }
        if (!v.apply("riscos").isEmpty()) junta(l, "perigo", "Risco que você já apontou: " + curto(v.apply("riscos")), "Escreva em uma linha o que fazer no dia em que acontecer, e quem faz.", "cadastro");
        if (pub.matches("(?:para )?(?:todos|todo mundo|qualquer (?:um|pessoa)|geral|publico geral|todas as pessoas)")) junta(l, "correcao", "O cliente principal está aberto demais", "Mensagem para todo mundo não fala com ninguém. Escolha quem mais compra hoje.", "cadastro");
        if (!meta.isEmpty() && !meta.matches(".*\\d.*")) junta(l, "correcao", "A meta não tem número", "Sem número e prazo não dá para saber se chegou: " + curto(meta), "cadastro");
        if (!v.apply("problemas").isEmpty()) junta(l, "correcao", "Problema que você já conhece: " + curto(v.apply("problemas")), "Peça: diagnóstico da " + c.name() + ". Eu procuro a causa nos números que tiver.", "cadastro");
        if (regime.isEmpty()) junta(l, "correcao", "Falta o regime tributário", "Sem ele eu não calculo imposto nem margem real.", "falta");
        if (v.apply("custos_fixos_mes").isEmpty()) junta(l, "passo", "Informe o custo fixo do mês", "Com ele eu digo quanto a empresa precisa vender para não perder dinheiro.", "falta");
        if (v.apply("diferencial").isEmpty()) junta(l, "passo", "Escreva por que o cliente escolhe você", "É a frase que mais muda anúncio, legenda e atendimento.", "falta");
        if (meta.isEmpty()) junta(l, "passo", "Defina uma meta, com número e prazo", "As prioridades passam a ser medidas por ela.", "falta");
        if (v.apply("obrigacoes").isEmpty()) junta(l, "passo", "Liste as obrigações com data", "Imposto, contrato e aluguel: peça um lembrete e eu aviso antes de vencer.", "falta");
        if (lugar.matches(".*\\b(?:internet|online|digital|virtual)\\b.*") && k.apply("canais_atendimento").isEmpty()) junta(l, "passo", "Diga por onde atende", "Quem compra pela internet costuma perguntar antes de pagar.", "hipótese");
        if (c.part("concorrencia").isEmpty()) junta(l, "passo", "Busque os concorrentes", "Diga: buscar concorrentes. Eu comparo com o que está neste cadastro.", "falta");
        if (itens(c.dna("canais_venda")) >= 3) junta(l, "forca", "Vende por vários canais", v.apply("canais_venda"), "cadastro"); if (itens(forn) >= 3) junta(l, "forca", "Tem mais de um fornecedor", "A entrega não depende de um só.", "cadastro");
        if (!v.apply("diferencial").isEmpty() && !dif.matches(".*\\b(?:preco|barat\\w+)\\b.*")) junta(l, "forca", "Tem um motivo claro para ser escolhida", curto(v.apply("diferencial")), "cadastro"); if (meta.matches(".*\\d.*")) junta(l, "forca", "Tem meta com número", curto(meta), "cadastro");
        int velhos = 0; for (String[] f : CAMPOS) { String em = Json.str(Json.map(c.part("dna").get(f[0])).get("em")); if (em.length() >= 10) try { if (ChronoUnit.DAYS.between(LocalDate.parse(em.substring(0, 10)), hoje) > 180) velhos++; } catch (java.time.DateTimeException e) { /* no date, no age */ } }
        if (velhos > 0) junta(l, "correcao", velhos == 1 ? "1 resposta tem mais de seis meses" : velhos + " respostas têm mais de seis meses", "Confira se ainda valem. Eu decido em cima delas.", "cadastro");
        return l;
    }
    private static String curto(String s) { return s.length() > 110 ? s.substring(0, 109) + "…" : s; }
    /** For the voice: danger first, then what to fix, then the next step. */
    static String falada(Company c, List<Map<String,Object>> l) {
        StringBuilder b = new StringBuilder("Sobre a ").append(c.name()).append(". "); for (String[] t : new String[][]{{"perigo", "Pontos de perigo", "3"}, {"correcao", "Corrigir", "2"}, {"passo", "Próximos passos", "3"}, {"forca", "A favor", "2"}}) { List<String> x = new ArrayList<>(); for (Map<String,Object> m : l) if (t[0].equals(m.get("tipo")) && x.size() < Integer.parseInt(t[2])) x.add(Json.str(m.get("texto"))); if (!x.isEmpty()) b.append(t[1]).append(": ").append(String.join("; ", x)).append(". "); }
        return b.append("O cadastro está ").append(c.complete()).append("% preenchido. Os motivos estão em Empresas, DNA.").toString();
    }
}
