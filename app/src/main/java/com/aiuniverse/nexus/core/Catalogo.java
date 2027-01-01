package com.aiuniverse.nexus.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The one list of what OFOM can call: the extra columns of manual/ferramentas.tsv, the same file the Manual reads.
 *  What each tool does, what it costs, if it works offline or needs the PC, where it was checked. The live state (key, quota, rest) comes from whoever asks. */
public final class Catalogo implements Specialty {
    /** Order of choice: what is cheapest and closest first. Paid ones only with the person's yes; a new paid service is never contracted. */
    public enum Classe {
        NATIVA("nativa", 0), APRENDIDA("aprendida", 1), LOCAL("local", 2), MODELO_LOCAL("modelo local", 3), GRATIS("grátis", 4), TESTE("grátis de teste", 4),
        ASSINATURA("assinatura", 6), PAGA_USO("paga por uso", 6), PAGA_NOVA("paga nova", 7);
        public final String nome; public final int ordem;
        Classe(String n, int o) { nome = n; ordem = o; }
        public boolean paga() { return ordem >= 6; }
        static Classe de(String s) { for (Classe c : values()) if (c.nome.equalsIgnoreCase(s.trim())) return c; return null; }
    }
    public static final class Item {
        public String id = "", nome = "", tipo = "", situacao = "", serve = "", porque = "", termos = "", formatos = "", parametros = "", cuidados = "", cota = "", fonte = "";
        public final Set<String> caps = new LinkedHashSet<>(); public Classe classe; public boolean semInternet, pc;
        /** Linked, but OFOM cannot call it yet. */ public boolean incompleta() { return situacao.equals("integração incompleta"); }
        /** Known, not implemented (paid or format not checked). */ public boolean possibilidade() { return situacao.equals("possibilidade"); }
        public boolean chamavel() { return !incompleta() && !possibilidade() && classe != Classe.PAGA_NOVA; }
        public boolean verificado() { return !fonte.isEmpty() && !fonte.startsWith("não verificado"); }
    }
    public static final List<String> CAPACIDADES = Collections.unmodifiableList(Arrays.asList("texto", "imagem-gerar", "imagem-ler", "video-gerar", "video-ler", "audio-ouvir", "audio-falar", "busca", "codigo", "ferramentas", "ocr"));

    private static volatile List<Item> all;
    /** Rows of ferramentas.tsv that have the catalogue columns. Read once. Without the file (or with a broken one) the list is empty and the requests go on. */
    public static List<Item> todos() { List<Item> l = all; if (l != null) return l; try { return all = ler(); } catch (IllegalStateException e) { return Collections.emptyList(); } }
    /** Reads and checks the file; the tests call it to see each error. */
    public static List<Item> ler() {
        List<Item> out = new ArrayList<>();
        try (InputStream in = Catalogo.class.getResourceAsStream("/onira/manual/ferramentas.tsv")) {
            if (in == null) throw new IllegalStateException("Falta o arquivo ferramentas.tsv");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)); Set<String> ids = new LinkedHashSet<>();
            for (String s; (s = r.readLine()) != null; ) {
                if (s.trim().isEmpty() || s.startsWith("#")) continue; String[] p = s.split("\t", -1); if (p.length < 17) continue;
                Item i = new Item(); i.nome = p[0].trim(); i.tipo = p[2]; i.situacao = p[3].trim(); i.serve = p[4]; i.porque = p[5]; i.termos = p[6];
                for (String c : p[7].split(";")) { String k = c.trim(); if (k.isEmpty()) continue; if (!CAPACIDADES.contains(k)) throw new IllegalStateException("Capacidade desconhecida em " + i.nome + ": " + k); i.caps.add(k); }
                i.classe = Classe.de(p[8]); if (i.classe == null) throw new IllegalStateException("Classe desconhecida em " + i.nome + ": " + p[8]);
                i.semInternet = p[9].trim().equals("sim"); i.pc = p[10].trim().equals("sim"); i.formatos = p[11]; i.parametros = p[12]; i.cuidados = p[13]; i.cota = p[14]; i.fonte = p[15].trim(); i.id = p[16].trim();
                if (i.id.isEmpty() || !ids.add(i.id)) throw new IllegalStateException("Id interno vazio ou repetido: " + i.nome);
                out.add(i);
            }
        } catch (IOException e) { throw new IllegalStateException("Não consegui ler o catálogo."); }
        return Collections.unmodifiableList(out);
    }
    public static Item get(String id) { for (Item i : todos()) if (i.id.equals(id)) return i; return null; }
    /** Every row that has this capacity, callable or not, in file order. */
    public static List<Item> com(String cap) { List<Item> l = new ArrayList<>(); for (Item i : todos()) if (i.caps.contains(cap)) l.add(i); return l; }

    /* ---- what she says about it ---- */
    private static final Map<String,String> NOMES = new LinkedHashMap<>();
    static { NOMES.put("imagem-gerar", "criar imagem"); NOMES.put("imagem-ler", "entender foto"); NOMES.put("video-gerar", "criar vídeo"); NOMES.put("video-ler", "entender vídeo"); NOMES.put("audio-ouvir", "transcrever voz"); NOMES.put("audio-falar", "falar"); NOMES.put("busca", "pesquisar na internet"); NOMES.put("codigo", "código"); NOMES.put("ferramentas", "usar ferramentas"); NOMES.put("ocr", "ler texto em foto e documento"); NOMES.put("texto", "conversa e texto"); }
    public static String nomeDa(String cap) { return NOMES.getOrDefault(cap, cap); }

    /** @param estado live state of an id: "pronta", "falta conectar", "desligada", "descansando até 21h"; "" when unknown. */
    public static String quais(String cap, Function<String,String> estado) {
        List<Item> l = com(cap); if (l.isEmpty()) return "Não tenho nenhuma ferramenta para " + nomeDa(cap) + ".";
        List<String> uso = new ArrayList<>(), outras = new ArrayList<>();
        for (Item i : l) {
            if (!i.chamavel()) { outras.add(i.nome + (i.incompleta() ? " (ligada, mas ainda não consigo chamar)" : i.classe == Classe.PAGA_NOVA ? " (é paga e você não tem; não contrato sem você pedir)" : " (conheço, não está ligada)")); continue; }
            String e = estado == null ? "" : estado.apply(i.id); String q = i.classe == Classe.ASSINATURA ? "usa a sua assinatura" : i.classe == Classe.PAGA_USO ? "cobra por uso, só com o seu sim" : i.classe == Classe.TESTE ? "teste grátis" : i.classe.ordem <= 3 ? "dentro do tablet" : "grátis";
            uso.add(i.nome + " (" + q + (e == null || e.isEmpty() ? "" : ", " + e) + ")");
        }
        StringBuilder b = new StringBuilder("Para " + nomeDa(cap) + " eu tenho, nesta ordem: ").append(uso.isEmpty() ? "nenhuma ligada" : String.join("; ", uso)).append('.');
        if (!outras.isEmpty()) b.append(" Também conheço: ").append(String.join("; ", outras)).append('.');
        if (!"texto".equals(cap)) b.append(" Modelo só de texto não recebe esse pedido.");
        return b.toString();
    }
    public static String incompletas() { List<String> l = new ArrayList<>(); for (Item i : todos()) if (i.incompleta()) l.add(i.nome + " (" + nomeDa(i.caps.iterator().next()) + ")"); return l.isEmpty() ? "Nenhuma: tudo o que está ligado eu consigo chamar." : "Ligadas, mas ainda não consigo chamar: " + String.join("; ", l) + "."; }

    /* ---- the tool, for questions ---- */
    private static final String[] TOOLS = {"catalogo|NEXUS|Diz que ferramentas tenho para cada tipo de tarefa e por que troquei de ferramenta|Autoconhecimento|quais ferramentas você tem para imagem; por que trocou de ferramenta|assunto|||nenhuma|nenhum|0|nunca|catálogo e histórico lidos agora|leitura|repete fala"};
    private static final Pattern QUAIS = Pattern.compile("(?:quais|que|qual) (?:sao (?:as )?)?(?:ferramentas|ias|inteligencias|servicos|opcoes|modelos) (?:voce )?(?:tem|usa|conhece|existem|ha|estao ligadas|consegue usar)?\\s*(?:para|pra|de) (.{3,40})");
    private static final Pattern TROCA = Pattern.compile("por ?que (?:voce )?(?:trocou|mudou|usou outra|nao usou)(?: (?:de|a|o))? ?(?:ferramenta|ia|inteligencia|provedor|servico|modelo)?.*|o que (?:aconteceu|deu errado) (?:com|na) (?:a )?(?:ultima )?(?:imagem|tarefa|troca)");
    private static final Pattern INCOMPLETA = Pattern.compile("(?:quais|que) ferramentas (?:estao )?(?:com )?integracao incompleta|o que (?:esta )?ligado (?:mas|e) (?:voce )?nao (?:consegue|sabe) (?:chamar|usar)");
    private static final Pattern COMO_VIDEO = Pattern.compile("(?:como|com que|de que (?:jeito|forma)) (?:foi que )?(?:voce )?(?:fez|criou|gerou|conseguiu fazer) (?:o |esse |aquele )?(?:meu )?(?:ultimo )?video(?: (?:da ultima vez|passado|de antes))?"
            + "|(?:qual|que) (?:caminho|ferramenta) (?:voce )?usou (?:no|para (?:fazer |criar )?o) (?:ultimo )?video(?: da ultima vez)?");
    static String cap(String s) {
        if (s.matches(".*\\b(?:cri\\w+|ger\\w+|faz\\w*|desenh\\w+)\\b.*\\b(?:imagem|imagens|foto|desenho|arte)s?\\b.*|(?:imagem|imagens|desenho|arte)s?")) return "imagem-gerar";
        if (s.matches(".*\\b(?:le\\w*|ver|entend\\w+|analis\\w+)\\b.*\\b(?:foto|fotos|imagem|imagens)\\b.*")) return "imagem-ler";
        if (s.matches(".*\\b(?:video|videos)\\b.*")) return s.matches(".*\\b(?:cri\\w+|ger\\w+|faz\\w*)\\b.*") || s.matches("videos?") ? "video-gerar" : "video-ler";
        if (s.matches(".*\\b(?:pesquis\\w+|busca\\w*|internet)\\b.*")) return "busca";
        if (s.matches(".*\\b(?:transcre\\w+|audio|voz|ouvir)\\b.*")) return "audio-ouvir";
        if (s.matches(".*\\b(?:ocr|documento|ler texto|escanead\\w+)\\b.*")) return "ocr";
        if (s.matches(".*\\b(?:codigo|programa\\w*)\\b.*")) return "codigo";
        if (s.matches(".*\\b(?:texto|conversa\\w*|responder|escrever)\\b.*")) return "texto";
        return "";
    }
    private final Function<String,String> estado; private final Supplier<String> historico;
    /** @param estado live state by id (see {@link #quais}); @param historico the learning log of {@link Fallback.Historico}, as JSON */
    public Catalogo(Function<String,String> estado, Supplier<String> historico) { this.estado = estado; this.historico = historico; }
    @Override public String[] tools() { return TOOLS; }
    @Override public Act read(String said, boolean whole) {
        if (!whole) return null; String k = Text.key(said).replaceFirst("^(?:ei |oi |ok )?(?:fom|fon|ofom|oni|onira|nexus) ", ""); if (k.length() > 140) return null;
        if (COMO_VIDEO.matcher(k).matches()) return new Act("catalogo", "assunto", "video-como");
        if (INCOMPLETA.matcher(k).matches()) return new Act("catalogo", "assunto", "incompletas");
        if (TROCA.matcher(k).matches()) return new Act("catalogo", "assunto", "troca");
        Matcher m = QUAIS.matcher(k); if (m.matches()) { String c = cap(m.group(1)); if (!c.isEmpty()) return new Act("catalogo", "assunto", c); }
        return null;
    }
    @Override public String run(Act a) {
        String s = a.arg("assunto");
        if (s.equals("video-como")) { String u = Fallback.Historico.de(historico == null ? "" : historico.get()).ultimo(Filme.CAPACIDADE); return u.isEmpty() ? "SEM_DADOS: Ainda não tenho registro de um vídeo feito por mim." : "No último vídeo: " + u; }
        if (s.equals("troca")) { String t = Fallback.Historico.de(historico == null ? "" : historico.get()).ultimaTroca(); return t.isEmpty() ? "SEM_DADOS: Não troquei de ferramenta nas últimas tarefas." : t; }
        if (s.equals("incompletas")) return incompletas();
        return CAPACIDADES.contains(s) ? quais(s, estado) : "SEM_DADOS: Não conheço esse tipo de tarefa.";
    }
    @Override public boolean owns(Map<String,Object> g) { return false; }
    @Override public boolean solved(Map<String,Object> g) { return false; }
    @Override public String lesson(Map<String,Object> g) { return ""; }
    @Override public String study(Map<String,Object> g, String a) { return ""; }
}
