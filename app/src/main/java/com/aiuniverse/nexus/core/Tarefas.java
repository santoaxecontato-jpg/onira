package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/** What people ask an application for, and which kind of application does it. Rules only: the same table says "this request needs a notes app",
 *  "this description is of a notes app" and "these free ones are worth checking on the store". */
public final class Tarefas {
    private Tarefas() {}
    public static final class Tarefa {
        public final String id, nome; final Pattern pedido, descricao; public final String busca; public final List<String> pacotes;
        Tarefa(String id, String nome, String pedido, String descricao, String busca, String... pacotes) { this.id = id; this.nome = nome; this.pedido = Pattern.compile(pedido); this.descricao = Pattern.compile(descricao); this.busca = busca; this.pacotes = Arrays.asList(pacotes); }
    }
    public static final String ANOTAR = "anotar";
    private static final List<Tarefa> TODAS = Arrays.asList(
        new Tarefa(ANOTAR, "fazer anotações", "\\b(?:anot\\w+|notas?|bloco de notas|caderno|apontamentos?)\\b", "\\b(?:anotac\\w+|anotar|bloco de notas|notas|notes?|note taking|notepad|caderno|notebook)\\b", "bloco de notas", "com.google.android.keep"),
        new Tarefa("lista", "fazer listas", "\\blistas? (?:de )?(?:compras?|mercado|tarefas|afazeres)\\b", "\\b(?:listas? de (?:compras|tarefas)|to ?do|checklist|afazeres)\\b", "lista de tarefas", "com.google.android.keep", "com.google.android.apps.tasks"),
        new Tarefa("desenhar", "desenhar", "\\b(?:desenh\\w+|rabisc\\w+|esboc\\w+)\\b", "\\b(?:desenh\\w+|draw\\w*|sketch\\w*|pintura)\\b", "desenhar"),
        new Tarefa("editar_foto", "editar fotos", "\\b(?:edit|retoc|recort|melhor)\\w* .*\\b(?:foto|imagem)|edic\\w+ (?:de )?(?:fotos|imagens)", "\\b(?:editor de fotos|photo editor|editar fotos|retocar)\\b", "editor de fotos", "com.niksoftware.snapseed"),
        new Tarefa("editar_video", "editar vídeos", "\\b(?:edit|cort|mont)\\w* .*\\bvideos?|edic\\w+ (?:de )?videos?", "\\b(?:editor de videos?|video editor|editar videos?)\\b", "editor de vídeo", "com.lemon.lvoverseas", "com.camerasideas.instashot"),
        new Tarefa("design", "criar artes", "\\b(?:artes?|cartaz|convite|logotipo|banner|design)\\b", "\\b(?:design grafico|graphic design|modelos prontos|convites|logotipos?)\\b", "criar artes e convites", "com.canva.editor"),
        new Tarefa("digitalizar", "digitalizar documentos", "\\b(?:digitaliz|escane|scan)\\w*", "\\b(?:digitalizar|scanner|escanear|scan)\\b", "digitalizar documentos", "com.adobe.scan.android"),
        new Tarefa("traduzir", "traduzir", "\\btradu\\w+", "\\b(?:tradutor|traducao|translate|translator)\\b", "tradutor", "com.google.android.apps.translate"),
        new Tarefa("idioma", "aprender idiomas", "\\b(?:aprender|estudar|treinar) (?:ingles|espanhol|frances|italiano|alemao|idiomas?)\\b", "\\b(?:aprender? idiomas?|learn languages?|aprenda ingles)\\b", "aprender idiomas", "com.duolingo"),
        new Tarefa("treino", "acompanhar treinos", "\\b(?:treinos?|academia de ginastica|musculacao|corridas? de rua)\\b", "\\b(?:treinos?|workout|fitness|exercicios)\\b", "treino em casa"),
        new Tarefa("planilha", "fazer planilhas", "\\bplanilhas?\\b", "\\b(?:planilhas?|spreadsheets?)\\b", "planilhas", "com.google.android.apps.docs.editors.sheets"),
        new Tarefa("documento", "escrever documentos", "\\b(?:documento|redacao|curriculo)\\b", "\\b(?:editor de texto|word processor|documentos de texto)\\b", "editor de documentos", "com.google.android.apps.docs.editors.docs"),
        new Tarefa("musica", "ouvir música", "\\bmusicas?\\b", "\\b(?:musicas?|music player|playlists?)\\b", "ouvir música grátis"),
        new Tarefa("ler", "ler livros", "\\b(?:livros?|ebooks?)\\b", "\\b(?:ebooks?|leitor de livros|audiobooks?)\\b", "ler livros", "com.google.android.apps.books"));

    public static Tarefa get(String id) { for (Tarefa t : TODAS) if (t.id.equals(id)) return t; return null; }
    /** The need behind a name given to the store: "um aplicativo de anotações" names a need, not an application. */
    public static Tarefa necessidade(String nome) {
        String k = Text.key(nome).replaceFirst("^(?:(?:um|uma|de|para|pra|que|fazer|faz|faca|eu|possa|apps?|aplicativos?|bom|gratis) )+", "");
        for (Tarefa t : TODAS) if (k.equals(Text.key(t.nome)) || k.equals(Text.key(t.busca)) || t.pedido.matcher(k).matches() || t.pedido.matcher(k).lookingAt() && k.split(" ").length <= 3) return t; return null;
    }
    /** What an application is good for, from its own words (name and description of the store). */
    public static List<String> de(String nome, String descricao) {
        String n = Text.key(nome), d = Text.key(descricao.length() > 2500 ? descricao.substring(0, 2500) : descricao); List<String> o = new ArrayList<>();
        // One passing word is not a purpose: it is in the name, or it comes up more than once.
        for (Tarefa t : TODAS) { java.util.regex.Matcher m = t.descricao.matcher(d); int c = 0; while (m.find()) c++; if (t.descricao.matcher(n).find() || c >= 2) o.add(t.id); } return o;
    }

    private static final Pattern RUIDO = Pattern.compile("(?iu).*(?:https?:|www\\.|@|termos de (?:uso|servi)|pol[ií]tica de privacidade|privacy policy|terms of|assinatura|subscription|premium|contate|contact us|siga-nos|follow us|fale conosco|r\\$ ?\\d).*");
    /** The functions a description tells, one short line each, without advertising, prices or addresses. */
    public static List<String> funcoes(String descricao, int max) {
        List<String> o = new ArrayList<>(), resto = new ArrayList<>();
        for (String raw : (descricao == null ? "" : descricao).split("\\n|(?<=[.!?])\\s+(?=\\p{Lu})|(?=[•●▪✓✔★►])")) {
            boolean item = raw.trim().matches("^[•●▪✓✔★►*–—\\-✏📝🎨].*"); String l = raw.replaceAll("[\\p{Cntrl}<>{}\"]", " ").replaceAll("^[^\\p{L}\\p{N}]+", "").replaceAll("\\s+", " ").trim();
            if (l.length() < 12 || RUIDO.matcher(l).matches()) continue; if (l.length() > 110) { int c = l.lastIndexOf(' ', 110); l = l.substring(0, c < 60 ? 110 : c) + "…"; } (item ? o : resto).add(l);
        }
        for (String l : resto) if (o.size() < max && !o.contains(l)) o.add(l); return new ArrayList<>(o.subList(0, Math.min(max, o.size())));
    }
}
