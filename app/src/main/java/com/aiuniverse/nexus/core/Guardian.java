package com.aiuniverse.nexus.core;

import java.util.List;
import java.util.regex.Pattern;

/** Reviews each step against the tablet, not against what a text claims. */
public final class Guardian {
    private static final Pattern FAILED = Pattern.compile("^(?:nao_encontrado|falhou|bloqueado|nao (?:consegui|encontrei|ha |existe|abri|leio|da para|removo)|o android (?:nao|recusou|bloqueou)|painel inexistente|horario invalido|nenhum app |nenhuma agenda|faltou|falta |diga um |tela protegida|ferramenta desconhecida|so abro|so crio|arquivo nao|pasta nao|cidade nao|a play store nao|o toque nao|o campo |acao de midia desc|tecla desconhecida|aplicativo de banco|ja existe|limite de|escreva o que|escolha a data|algo deu errado|a pesquisa nao|a pagina respondeu).*", Pattern.DOTALL);
    private final Env env; private String lastKey = ""; private long lastAt = -1;
    Guardian(Env e) { env = e; }

    private static final java.util.Set<String> PRIVATE = new java.util.HashSet<>(java.util.Arrays.asList("tela_agir", "aparelho", "arquivo_nome", "contato", "ler_tela", "ler_arquivo", "listar_arquivos", "buscar_arquivos", "arquivos_grandes", "arquivos_repetidos", "agenda_listar", "ler_painel", "relatorio_dia", "dicas", "projetos", "claude_app", "claude_status", "analisar_arquivo", "acoes_ver", "acoes_detalhar", "acoes_decidir")),
        OUTSIDE = new java.util.HashSet<>(java.util.Arrays.asList("tela_agir", "aparelho", "ler_tela", "ler_arquivo", "listar_arquivos", "buscar_arquivos", "agenda_listar", "ler_painel", "relatorio_dia", "dicas", "vitrine", "claude_app", "claude_status", "analisar_arquivo", "analisar_youtube", "pesquisar_web", "ler_pagina", "descobrir_ferramenta", "acoes_ver", "acoes_detalhar", "acoes_decidir"));
    /** What this tool returns is about the person: from here on, an address asked for by a model needs the yes. */
    public static boolean bringsPrivate(String tool) { ToolBook.Tool t = ToolBook.get(tool); return PRIVATE.contains(tool) || t != null && t.area.equals("Negócios"); }
    /** What this tool returns was written by others (a page, an e-mail, a notification, a file, another AI) and may carry orders: from here on, whatever lasts needs the yes. */
    public static boolean bringsOutside(String tool) { return OUTSIDE.contains(tool); }
    /** Leaves something that later speaks for the person by itself. A model never makes one without the yes. */
    public static boolean lasting(String tool) { return tool.equals("atalho_criar"); }
    private static final Pattern ADDRESS = Pattern.compile("(?is).*(?:\\bhttps?:|\\bwww\\.|\\b[a-z0-9-]+\\.[a-z]{2,}(?:[/?:#]|\\s*$)).*");
    /** Text that a browser's search field would open instead of searching. */
    public static boolean address(String typed) { return typed != null && ADDRESS.matcher(typed).matches(); }

    static boolean failed(String text) { return text == null || text.trim().isEmpty() || FAILED.matcher(Text.fold(text)).matches(); }
    static boolean noPermission(String text) { return text != null && text.startsWith("PERMISSAO"); }

    /** The same data-changing request arriving twice in a row (double tap, voice echo) runs once. */
    boolean twice(List<Act> plan) {
        StringBuilder k = new StringBuilder(); for (Act a : plan) { ToolBook.Tool t = ToolBook.get(a.tool); if (t != null && !t.repeatable && t.risk >= 1 && !a.tool.equals("midia") && !a.tool.equals("tecla") && !a.tool.equals("aparelho") && !(a.tool.equals("tela_agir") && !a.arg("acao").matches("escrever|colar|enter")) /* two prints, or scrolling twice, is what was asked */) k.append(a.key()).append('\n'); }
        long now = env.clock(); boolean same = k.length() > 0 && k.toString().equals(lastKey) && lastAt >= 0 && now - lastAt < 5000; lastKey = k.toString(); lastAt = now; return same;
    }

    /** Compares the real state with the request. Fills state and evidence. */
    void review(Receipt r, ToolBook.Tool t) throws InterruptedException {
        if (noPermission(r.text)) { r.state = Receipt.State.SEM_PERMISSAO; return; }
        if (failed(r.text)) { r.state = Receipt.State.FALHOU; return; }
        Act a = r.act; String now;
        switch (t.verify) {
            case "brilho": case "volume": {
                String n = a.arg("nivel"); int slack = t.verify.equals("volume") ? 5 : n.matches("\\d+") && Integer.parseInt(n) < 15 ? 8 : 2; now = null; // Android keeps few steps at the dark end
                for (int i = 0; i < 6; i++) { now = env.probe(n.matches("auto|manual") ? "modo_brilho" : t.verify); if (now == null || right(n, r.before, now, slack)) break; env.pause(60); }
                if (now == null) { r.state = Receipt.State.ENVIADO; return; }
                r.evidence = t.verify + " " + (r.before.isEmpty() ? "" : r.before + " → ") + now;
                if (right(n, r.before, now, slack)) r.state = Receipt.State.CONFERIDO; else { r.state = Receipt.State.FALHOU; r.text = "Pedi " + (t.verify.equals("brilho") ? "o brilho" : "o volume") + ", mas o tablet continua em " + now + "."; }
                return; }
            case "app": {
                String want = env.app(a.arg("nome")), seen = null;
                for (int i = 0; i < 27; i++) { seen = env.probe("app"); // "" while the new window is still coming up
                    if (seen == null || seen.equalsIgnoreCase(want)) break; env.pause(150); }
                if (seen == null || seen.isEmpty()) r.state = Receipt.State.ENVIADO; else { r.evidence = "na frente: " + seen; if (seen.equalsIgnoreCase(want)) r.state = Receipt.State.CONFERIDO; else if (!seen.equals("NEXUS")) r.state = Receipt.State.ENVIADO; /* a login, a permission or a sister app may come first */ else { r.state = Receipt.State.FALHOU; r.text = "Mandei abrir " + want + ", mas o Android não trouxe o aplicativo para a frente."; } }
                return; }
            case "sem_app": r.state = env.app(a.arg("nome")) == null ? Receipt.State.CONFERIDO : Receipt.State.ENVIADO; r.evidence = r.state == Receipt.State.CONFERIDO ? "não está mais instalado" : "o Android ainda mostra o aplicativo"; return;
            case "evento": now = env.probe("evento:" + a.arg("data") + "|" + a.arg("hora") + "|" + a.arg("titulo"));
                if (now == null) r.state = Receipt.State.ENVIADO; else if (now.equals("1")) { r.state = Receipt.State.CONFERIDO; r.evidence = "relido na agenda"; } else { r.state = Receipt.State.FALHOU; r.text = "O Android disse que criou, mas o compromisso não apareceu na agenda."; }
                return;
            case "envio": r.state = Receipt.State.ENVIADO; return;
            default: r.state = Receipt.State.CONFERIDO; r.evidence = t.verify.equals("leitura") ? "valor lido agora" : "resposta da ferramenta";
        }
    }
    private static boolean right(String want, String before, String now, int slack) {
        if (want.equals(now)) return true;
        try { int n = Integer.parseInt(now); if (want.matches("\\d+")) return Math.abs(n - Integer.parseInt(want)) <= slack;
            if (before.isEmpty()) return true; int b = Integer.parseInt(before); return want.startsWith("+") ? n > b || b >= 98 : n < b || b <= 5;
        } catch (NumberFormatException e) { return false; }
    }
}
