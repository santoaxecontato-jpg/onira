package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Text;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conhecimento geral de empresa lido de onira/academia/*.txt: "o que é", "como fazer", "qual a diferença",
 * recusa de pedido indevido e onde buscar número que muda. Sem IA. Fora do que está nos arquivos, null.
 * Na memória ficam só os nomes e gatilhos; o texto de um assunto é relido do arquivo quando pedido.
 */
public final class Conhecimento implements Area {
    public static final String[] ARQUIVOS = {"executivo", "juridico", "marketing", "vendas", "ecommerce", "operacoes", "projetos", "tecnologia", "riscos", "economia"};

    public String id() { return "conhecimento"; }
    public String nome() { return "Conhecimento empresarial"; }

    /** nome normalizado → [arquivo, id] */
    private Map<String, String[]> nomes;
    private final List<String[]> gatilhos = new ArrayList<>(), valores = new ArrayList<>();
    private String aberto;
    private Map<String, Map<String, String>> cartoes;

    /** Os assuntos de um arquivo, já com os campos padrão ("!campo") aplicados. */
    public static Map<String, Map<String, String>> ler(String arquivo) {
        String texto;
        try (InputStream in = Conhecimento.class.getResourceAsStream("/onira/academia/" + arquivo + ".txt")) {
            if (in == null) throw new IllegalStateException("Falta a base " + arquivo);
            ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[8192];
            for (int n; (n = in.read(x)) > 0; ) b.write(x, 0, n);
            texto = new String(b.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) { throw new IllegalStateException(e); }
        Map<String, Map<String, String>> todos = new LinkedHashMap<>(); Map<String, String> padrao = new LinkedHashMap<>(), c = null;
        for (String linha : texto.split("\n")) {
            if (linha.isBlank() || linha.startsWith("#")) continue;
            if (linha.startsWith("@ ")) { c = new LinkedHashMap<>(); if (todos.put(linha.substring(2).trim(), c) != null) throw new IllegalStateException("Assunto repetido: " + linha); continue; }
            int i = linha.indexOf(':'); if (i < 1) throw new IllegalStateException(arquivo + ": linha sem campo: " + linha);
            String k = linha.substring(0, i).trim(), v = linha.substring(i + 1).trim();
            if (k.startsWith("!")) padrao.put(k.substring(1), v);
            else if (c == null) throw new IllegalStateException(arquivo + ": campo antes do assunto: " + linha);
            else c.merge(k, v, (a, b) -> a + "\n" + b);
        }
        for (Map<String, String> m : todos.values()) for (Map.Entry<String, String> p : padrao.entrySet()) m.putIfAbsent(p.getKey(), p.getValue());
        return todos;
    }

    private synchronized void indice() {
        if (nomes != null) return;
        Map<String, String[]> n = new LinkedHashMap<>();
        for (String a : ARQUIVOS) for (Map.Entry<String, Map<String, String>> e : ler(a).entrySet()) {
            String[] onde = {a, e.getKey()}; Map<String, String> c = e.getValue();
            Set<String> formas = new java.util.LinkedHashSet<>(); formas.add(c.get("nome"));
            if (c.containsKey("tambem")) formas.addAll(Arrays.asList(c.get("tambem").split(";")));
            for (String f : formas) {
                String k = miolo(Text.key(f)); String[] antes = k.isEmpty() ? null : n.putIfAbsent(k, onde);
                if (antes != null && !antes[1].equals(e.getKey())) throw new IllegalStateException("Nome em dois assuntos: " + f + " (" + antes[1] + ", " + e.getKey() + ")");
            }
            if (c.containsKey("gatilho")) for (String g : c.get("gatilho").split(";")) gatilhos.add(new String[]{a, e.getKey(), g.trim()});
            if (c.containsKey("valor")) for (String f : formas) valores.add(new String[]{a, e.getKey(), Text.key(f)});
        }
        nomes = n;
    }

    private synchronized Map<String, String> cartao(String arquivo, String id) {
        if (!arquivo.equals(aberto)) { cartoes = ler(arquivo); aberto = arquivo; }
        return cartoes.get(id);
    }

    private static final Set<String> VAZIAS = new HashSet<>(Arrays.asList(("o a os as um uma de do da dos das em no na nos nas para pra por com ao meu minha meus minhas seu sua "
        + "empresa negocio hoje favor ai isso online internet").split(" ")));
    private static String miolo(String k) {
        StringBuilder b = new StringBuilder();
        for (String p : k.split(" ")) if (!p.isEmpty() && !VAZIAS.contains(p)) b.append(b.length() == 0 ? "" : " ").append(p);
        return b.toString();
    }

    public Resposta responder(String pedido, Contexto ctx) {
        if (pedido == null || pedido.length() > 240) return null;
        Roteiros.Roteiro roteiro = Roteiros.achar(id(), pedido);
        if (roteiro != null) return Roteiros.responder(roteiro, ctx == null ? new Contexto() : ctx);
        String k = Text.key(pedido).replaceFirst("^(?:(?:fom|fon|ofom|onira|oni|nexus) )", "");
        if (k.isEmpty()) return null;
        indice();
        Resposta r = recusa(k);
        if (r == null) r = valorAtual(k);
        if (r == null) r = diferenca(k);
        if (r == null) r = assunto(k, pedido.trim().endsWith("?"));
        return r;
    }

    /* ---------- pedido indevido ---------- */
    private Resposta recusa(String k) {
        String[] palavras = miolo(k).split(" ");
        for (String[] g : gatilhos) {
            if (bate(palavras, g[2])) { Map<String, String> c = cartao(g[0], g[1]); return fontes(new Resposta(id(), c.get("recusa"), Resposta.Situacao.CONCEITO), c); }
        }
        return null;
    }
    /** As palavras do gatilho na ordem, com no máximo 3 outras entre elas; "!palavra" não pode aparecer na frase. */
    private static boolean bate(String[] frase, String gatilho) {
        List<String> ordem = new ArrayList<>();
        for (String t : gatilho.split(" ")) {
            if (t.startsWith("!")) { for (String p : frase) if (igual(p, t.substring(1))) return false; }
            else if (!VAZIAS.contains(t)) ordem.add(t);
        }
        for (int i = 0; i < frase.length; i++) {
            if (!igual(frase[i], ordem.get(0))) continue;
            int pos = i, achadas = 1;
            for (int j = i + 1; achadas < ordem.size() && j < frase.length && j - pos <= 4; j++) if (igual(frase[j], ordem.get(achadas))) { pos = j; achadas++; }
            if (achadas == ordem.size()) return true;
        }
        return false;
    }
    private static boolean igual(String palavra, String alvo) {
        return alvo.endsWith("*") ? palavra.startsWith(alvo.substring(0, alvo.length() - 1)) : palavra.equals(alvo);
    }

    /* ---------- número que muda: nunca confirma, diz onde buscar ---------- */
    private static final Pattern PEDE_VALOR = Pattern.compile("^(?:qual|quanto|a quanto|como esta|como ta|me diga|me diz|me fala|confirm\\w*) .*|.*\\b(?:hoje|agora|atual|atualmente)\\b.*|.*\\d.*");
    private static final Pattern EXPLICA = Pattern.compile("^(?:o que|oque|explique|explica|diferenca|qual a diferenca|para que|como funciona|como a|como o)\\b.*|.*\\b(?:afeta|impacta|diferenca)\\b.*");
    private static final Set<String> DE_VALOR = new HashSet<>(Arrays.asList(("qual quanto como esta ta e a o as os do da de no na em para hoje agora atual atualmente este esse mes ano meses ultimos acumulado acumulada "
        + "valor taxa cotacao indice vale diga diz fala me confirme confirma que sim nao por cento reais r pontos").split(" ")));
    private Resposta valorAtual(String k) {
        if (!PEDE_VALOR.matcher(k).matches() || EXPLICA.matcher(k).matches()) return null;
        for (String[] v : valores) {
            String s = " " + k + " ", nome = " " + v[2] + " ";
            if (!s.contains(nome)) continue;
            boolean sobra = false;
            for (String p : s.replace(nome, " ").trim().split(" ")) if (!p.isEmpty() && !DE_VALOR.contains(p) && !p.matches("[0-9%/:]+")) { sobra = true; break; }
            if (sobra) continue;
            Map<String, String> c = cartao(v[0], v[1]);
            return fontes(new Resposta(id(), c.get("valor"), Resposta.Situacao.FALTA_DADO), c);
        }
        return null;
    }

    /* ---------- diferença ---------- */
    private static final Pattern DIFERENCA = Pattern.compile("^(?:(?:me )?(?:explique|explica|diga) )?(?:qual (?:e )?)?(?:a )?diferenca entre (.+)$");
    private Resposta diferenca(String k) {
        Matcher m = DIFERENCA.matcher(k);
        if (!m.matches()) return null;
        String par = m.group(1);
        for (int i = par.indexOf(" e "); i >= 0; i = par.indexOf(" e ", i + 1)) {
            String[] a = nomes.get(miolo(par.substring(0, i))), b = nomes.get(miolo(par.substring(i + 3)));
            if (a == null || b == null || a[1].equals(b[1])) continue;
            String pronta = dif(a, b[1]); String[] dono = a;
            if (pronta == null) { pronta = dif(b, a[1]); dono = b; }
            if (pronta != null) return fontes(new Resposta(id(), pronta, Resposta.Situacao.CONCEITO), cartao(dono[0], dono[1]));
            Map<String, String> ca = cartao(a[0], a[1]);
            Resposta r = fontes(new Resposta(id(), "", Resposta.Situacao.CONCEITO), ca);
            String texto = maiuscula(ca.get("nome")) + ": " + ponto(ca.get("definicao"));
            Map<String, String> cb = cartao(b[0], b[1]);
            r.texto = texto + " " + maiuscula(cb.get("nome")) + ": " + ponto(cb.get("definicao"));
            return fontes(r, cb);
        }
        return null;
    }
    private String dif(String[] de, String para) {
        String d = cartao(de[0], de[1]).get("dif");
        if (d != null) for (String l : d.split("\n")) { String[] p = l.split("\\s*\\|\\s*", 2); if (p[0].equals(para)) return p[1]; }
        return null;
    }

    /* ---------- o que é, como fazer ---------- */
    /** Começos de pergunta, do mais específico ao mais geral. O grupo "resto" é o nome procurado. */
    private static final String[][] FORMAS = {
        {"afeta", "como (?:a |o )?(?<resto>.+?) (?:afeta|impacta|mexe com)\\b.*"},
        {"exemplo", "(?:me (?:de|mostre) )?(?:um )?exemplo (?:de |do |da )?(?<resto>.+)"},
        {"erros", "(?:quais (?:sao )?)?(?:os )?erros (?:comuns )?(?:de |do |da |no |na |em |com |ao fazer )?(?<resto>.+)"},
        {"regras", "(?:qual (?:e )?)?(?:o )?prazo (?:de |do |da |para )?(?<resto>.+)"},
        {"regras", "quais (?:sao )?(?:as )?(?:regras|obrigacoes) (?:de |do |da |sobre |para )?(?<resto>.+)"},
        {"serve", "para que (?:serve|servem) (?<resto>.+)"},
        {"como", "como (?:se )?(?:(?:fazer|faz|faco|fica|funcionam|funciona|montar|monto|criar|crio|aplicar|usar|implantar|calcular|calculo) )?(?<resto>.+)"},
        {"como", "como (?<resto>.+)"},
        {"oque", "(?:o que|oque) (?:e|sao|significa) (?<resto>.+)"},
        {"oque", "(?:o que )?(?<resto>.+?) (?:significa|quer dizer)"},
        {"oque", "(?:me )?(?:explique|explica|ensine|ensina|defina|definicao de|conceito de|fale sobre|me fale sobre|quero saber sobre)(?: me)? (?:o que e )?(?<resto>.+)"},
        {"oque", "quais (?:sao )?(?:os |as )?(?<resto>.+)"},
        {"como", "(?<resto>(?:copiaram|estou|quero) .+)"},
    };
    private static final Pattern[] PADROES = new Pattern[FORMAS.length];
    static { for (int i = 0; i < FORMAS.length; i++) PADROES[i] = Pattern.compile(FORMAS[i][1]); }

    private Resposta assunto(String k, boolean pergunta) {
        for (int i = 0; i < PADROES.length; i++) {
            Matcher m = PADROES[i].matcher(k);
            if (!m.matches()) continue;
            String[] onde = nomes.get(miolo(m.group("resto")));
            if (onde != null) return montar(onde, FORMAS[i][0]);
        }
        String[] onde = pergunta ? nomes.get(miolo(k)) : null;
        return onde == null ? null : montar(onde, "oque");
    }

    private Resposta montar(String[] onde, String modo) {
        Map<String, String> c = cartao(onde[0], onde[1]);
        String nome = maiuscula(c.get("nome")), regras = c.getOrDefault("regras", "");
        boolean lei = c.containsKey("conferido") && c.containsKey("regras") && !onde[0].equals("economia");
        StringBuilder b = new StringBuilder(nome).append(": ");
        switch (modo) {
            case "exemplo": b.append("exemplo: ").append(ponto(c.get("exemplo"))); break;
            case "erros": b.append("erros comuns: ").append(ponto(c.get("erros"))); break;
            case "regras": b.append(ponto(c.get("definicao"))); if (!regras.isEmpty()) b.append(' ').append(ponto(regras)); break;
            case "serve": b.append("serve para ").append(ponto(c.get("finalidade"))).append(" Usa-se em: ").append(ponto(c.get("aplicacoes"))); break;
            case "como":
                if (lei) b.append(ponto(regras)).append(' ');
                b.append("Passos: ").append(ponto(c.get("passos"))).append(" Critério: ").append(ponto(c.get("criterios"))).append(" Erro comum: ").append(ponto(c.get("erros"))); break;
            case "afeta": b.append(ponto(c.get("definicao"))).append(" Pesa em: ").append(ponto(c.get("aplicacoes"))).append(" Faça assim: ").append(ponto(c.get("passos"))); break;
            default:
                b.append(ponto(c.get("definicao"))).append(" Serve para ").append(ponto(c.get("finalidade")));
                if (c.containsKey("conta")) b.append(" Conta: ").append(ponto(c.get("formulas")));
                if (lei) b.append(' ').append(ponto(regras));
        }
        Resposta r = fontes(new Resposta(id(), b.toString(), Resposta.Situacao.CONCEITO), c);
        if ("sim".equals(c.get("profissional"))) r.comProfissional().limite(maiuscula(ponto(c.get("limites"))));
        else if (onde[0].equals("ecommerce") || onde[0].equals("economia")) r.limite(maiuscula(ponto(c.get("limites"))));
        return r;
    }

    private static Resposta fontes(Resposta r, Map<String, String> c) {
        String f = c.get("fontes");
        if (f != null && !r.fontes.contains(f)) r.fonte(f);
        if (c.containsKey("conferido")) r.conferido(c.get("conferido"));
        return r;
    }
    private static String maiuscula(String s) { return s == null || s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
    private static String ponto(String s) { return s.endsWith(".") || s.endsWith("?") ? s : s + "."; }
}
