package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A way through an application, in five words she can carry out alone: TOCAR, DIGITAR, PROCURAR, ROLAR, VOLTAR. It comes from her catalogue, from the order itself
 *  or from a teacher (Claude, another AI) asked once. {@link #seguir} walks it on the real screen: touches only what it finds there and never invents. */
public final class Passos {
    private Passos() {}
    public static Map<String,Object> passo(String op, String alvo) { Map<String,Object> m = new LinkedHashMap<>(); m.put("op", op); if (!alvo.isEmpty()) m.put("alvo", alvo); return m; }
    private static final Pattern LINHA = Pattern.compile("(?iu)^[\\s\\d.)*•-]*(TOCAR|DIGITAR|PROCURAR|ROLAR|VOLTAR)\\b\\s*:?\\s*(.*?)\\s*$");
    /** One step for each line (or piece between ">"). Anything else a teacher writes is not a step. */
    public static List<Map<String,Object>> ler(String texto) {
        List<Map<String,Object>> l = new ArrayList<>();
        for (String x : texto.split("\\n| > ")) { Matcher m = LINHA.matcher(x); if (!m.matches()) continue; String op = m.group(1).toLowerCase(java.util.Locale.ROOT), a = m.group(2).replaceAll("[\"“”*`]", "").replaceAll("[.;]$", "").trim(); if (a.length() > 90 || a.isEmpty() && op.matches("tocar|procurar")) continue; l.add(passo(op, op.equals("digitar") && a.isEmpty() ? "{texto}" : a)); if (l.size() >= 14) break; }
        return l;
    }
    public static String dizer(List<Map<String,Object>> l) { List<String> o = new ArrayList<>(); for (Map<String,Object> p : l) { String op = Json.str(p.get("op")), a = Json.str(p.get("alvo")).split("\\|")[0].replace("{texto}", "o texto"); o.add(op.equals("tocar") ? "toque em " + a : op.equals("digitar") ? "digite " + a : op.equals("procurar") ? "pesquise " + a : op.equals("rolar") ? "role a tela" : "volte"); } return String.join("; ", o); }

    /* ---- The order itself, when it is plain ---- */
    /** "crie uma playlist chamada Atabaque": {"criar playlist", "Atabaque"}. */
    public static String[] separa(String ordem) {
        String s = Text.tidy(ordem).replaceAll("[\\s.!?]+$", ""), f = Text.fold(s); Matcher m = Pattern.compile("^(?:me )?(?:pesquis\\w+|procur\\w+|busc\\w+|busqu\\w+)(?: (?:por|pel[oa]|sobre|o|a|um|uma|ai|la))*[ ,:]+(.+)$").matcher(f); if (m.matches()) return new String[]{"pesquisar", s.substring(m.start(1), m.end(1)).trim()};
        m = Pattern.compile("^(?:traduz\\w*)(?: (?:a palavra|a frase|isso))?[ ,:]+(.+)$").matcher(f); if (m.matches()) return new String[]{"traduzir", s.substring(m.start(1), m.end(1)).trim()};
        m = Pattern.compile("(?: chamad[oa]s?(?: de)?| com (?:o )?(?:nome|titulo)(?: de)?| de nome| intitulad[oa]| dizendo(?: que)?| escrito| com o texto|:) *(?=\\S)").matcher(f); String t = "", cab = f; if (m.find()) { t = s.substring(m.end()).trim(); cab = f.substring(0, m.start()); }
        String k = Text.key(cab).replaceFirst("^(?:me )?(?:cri(?:a|e|ar)|faz|faca|fazer|adicion\\w+|mont\\w+|nov[oa]|inici\\w+|comec\\w+|abr\\w+ (?=nov))\\b", "criar").replaceFirst("^(?:me )?(?:mostr\\w+|ver|veja|ve|abr\\w+|entr\\w+|acess\\w+|v(?:a|ai)|olh\\w+|confer\\w+)\\b", "ver").replaceAll(" (?:n[oa]s?|em|um|uma|[oa]s?|nov[oa]s?|meus?|minhas?|para|pra|pr[oa]|d[aeo]s?|ai|la)(?= )", "").trim();
        return new String[]{k, t};
    }
    /** Steps for an order that says by itself what to touch. Empty when it does not: what publishes, sends, pays or removes is never guessed. */
    public static List<Map<String,Object>> daOrdem(String ordem) {
        List<Map<String,Object>> l = new ArrayList<>(); String[] q = separa(ordem); String k = q[0]; if (k.equals("pesquisar")) { l.add(passo("procurar", "{texto}")); return l; }
        for (String c : Text.tidy(ordem).replaceAll("[\\s.!?]+$", "").split("(?iu)\\s*,\\s*(?:e\\s+|depois\\s+)?|\\s+e\\s+(?:depois\\s+)?|\\s+depois\\s+")) {
            String f = Text.fold(c).trim(); Matcher m;
            if ((m = Pattern.compile("^(?:me )?(?:toc|toqu|clic|cliqu|apert|pression|selecion|escolh|abr|entr|acess|mostr|v(?:a|ai|er|eja|e)\\b|olh)\\w*(?: (?:em|n[oa]s?|[oa]s?|a[ioe]|la|para|pr[oa]|meus?|minhas?|botao|aba|opcao|menu|tela|pagina|de|d[oa]s?))* (.{2,50})$").matcher(f)).matches()) { Matcher de = Pattern.compile("^(?:perfil|pagina|canal|loja|musica|playlist|video|videos) d[aeo]s? (.+)$").matcher(m.group(1)); if (de.matches()) l.add(passo("procurar", c.trim().substring(m.start(1) + de.start(1)))); else l.add(passo("tocar", c.trim().substring(m.start(1)))); }
            else if ((m = Pattern.compile("^(?:escrev|digit)\\w*(?: (?:ai|la|que|assim))*[ :]+(.+)$").matcher(f)).matches()) l.add(passo("digitar", c.trim().substring(m.start(1))));
            else if (f.matches("(?:rol|desc|desliz)\\w*(?: .*)?")) l.add(passo("rolar", "")); else if (f.matches("volt\\w*(?: .*)?")) l.add(passo("voltar", ""));
            else if ((m = Pattern.compile("^(?:me )?(?:cri|faz|fac|adicion|inici|comec)\\w*(?: (?:um|uma|nov[oa]|outr[oa]|[oa]))* ([a-z]{3,20}(?: [a-z]{3,20})?)(?: .*)?$").matcher(f)).matches()) { String o = m.group(1).replaceAll(" (?:chamad[oa]|com|sobre|para|pra|escrito|dizendo|de)$", ""); l.add(passo("tocar", "criar " + o + "|nova " + o + "|novo " + o + "|criar|novo|nova|adicionar|" + o)); if (!q[1].isEmpty()) { l.add(passo("digitar", "{texto}")); l.add(passo("tocar", "criar|salvar|concluir|ok|pronto")); } }
            else return new ArrayList<>();
        }
        return l;
    }

    /* ---- On the screen ---- */
    private static final String[][] IGUAIS = {{"perfil", "profile", "voce", "sua conta"}, {"configuracoes", "ajustes", "settings", "preferencias"}, {"pesquisar", "buscar", "search", "pesquisa", "busca", "procurar"}, {"biblioteca", "library", "sua biblioteca"}, {"inicio", "home", "pagina inicial"}, {"criar", "create", "novo", "nova", "new", "adicionar", "add"}, {"salvar", "save"}, {"concluir", "concluido", "done", "pronto"}, {"mensagens", "direct", "conversas", "chats"}, {"notificacoes", "notifications", "atividade"}, {"pedidos", "vendas", "orders"}, {"menu", "mais", "mais opcoes", "more", "more options", "abrir menu"}, {"favoritos", "curtidas", "salvos"}};
    private static List<String> iguais(String k) { List<String> o = new ArrayList<>(); o.add(k); for (String[] g : IGUAIS) if (Arrays.asList(g).contains(k)) for (String x : g) if (!x.equals(k)) o.add(x); return o; }
    /** The element an instruction means. Exact words first, then the same meaning, then a label that contains them all. */
    public static Operador.Item acha(List<Operador.Item> l, String alvo) {
        for (int nivel = 0; nivel < 4; nivel++) for (String opcao : alvo.split("\\|")) { String k = Text.key(opcao); if (k.isEmpty() || nivel > 1 && GENERICO.matcher(k).matches()) continue;
            for (String q : nivel == 1 ? iguais(k) : java.util.Collections.singletonList(k)) { Operador.Item best = null; for (Operador.Item i : l) { if (i.tipo.matches("senha|campo") || i.chave.isEmpty()) continue; if (i.tipo.equals("texto") && nivel > 1) continue;
                boolean yes = nivel < 2 ? i.chave.equals(q) : nivel == 2 ? q.length() >= 4 && i.chave.startsWith(q + " ") && i.chave.length() < q.length() + 40 : contem(i.chave, q); if (yes && (best == null || best.tipo.equals("texto") && !i.tipo.equals("texto") || best.tipo.equals(i.tipo) && i.chave.length() < best.chave.length())) best = i; } if (best != null) return best; } }
        return null;
    }
    /** Words that are on many buttons: alone they only count when they are the whole label. "Nova" is not "Nova nota" when the order was a folder. */
    private static final Pattern GENERICO = Pattern.compile("criar|cria|novo|nova|new|create|add|adicionar|salvar|concluir|pronto|ok|continuar|menu|mais");
    private static boolean contem(String chave, String q) { if (q.length() < 4 || chave.length() > 60) return false; String c = " " + chave + " "; int n = 0; for (String w : q.split(" ")) { if (w.length() < 3) continue; if (!c.contains(" " + w + " ")) return false; n++; } return n > 0; }
    private static final Pattern LUPA = Pattern.compile("(?:.*\\b)?(?:pesquis\\w*|busca\\w*|buscar|search|procur\\w*|explor\\w*)\\b.*"), FECHA = Pattern.compile("pular|skip|agora nao|not now|mais tarde|talvez mais tarde|entendi|got it|dispensar|dismiss|nao,? obrigad[oa]|no thanks");

    /** @return what was really touched, in {@link Operador.Fim#passos}; feito only when every step was found and, if something was typed, it shows. */
    public static Operador.Fim seguir(Operador.Tela tela, String pkg, List<Map<String,Object>> passos, String texto) throws Exception {
        Operador.Fim f = new Operador.Fim(); String escrito = ""; boolean viu = true;
        for (int i = 0; i < passos.size(); i++) {
            Map<String,Object> p = passos.get(i); String op = Json.str(p.get("op")), alvo = Json.str(p.get("alvo")).replace("{texto}", texto).trim(); boolean ok = false; int rolou = 0, lupa = 0;
            if (alvo.isEmpty() && op.matches("digitar|procurar")) { if (op.equals("digitar")) continue; f.motivo = "faltou dizer o que pesquisar"; return f; }
            for (int k = 0; k < 11 && !ok; k++) {
                String s = tela.ler(); f.tela = s; if (!Operador.pacote(s).equals(pkg)) { tela.espera(700); continue; } List<Operador.Item> l = Operador.itens(s); Operador.Item x = null;
                if (!escrito.isEmpty()) viu |= Operador.mostra(s, escrito);
                switch (op) {
                    case "tocar": x = acha(l, alvo); if (x == null && i + 1 < passos.size() && k >= 2 && "tocar".equals(Json.str(passos.get(i + 1).get("op"))) && acha(l, Json.str(passos.get(i + 1).get("alvo"))) != null) { ok = true; break; /* already past this one */ }
                        if (x != null) { tela.diga("Tocando em " + x.rotulo); ok = tela.tocar(x.id); if (ok) anota(f, "tocar", x, ""); } break;
                    case "digitar": x = Operador.campo(l); if (x != null) { tela.diga("Escrevendo"); ok = tela.digitar(x.id, alvo); if (ok) { escrito = alvo; viu = false; anota(f, "digitar", x, alvo); } } break;
                    case "procurar": { Operador.Item campo = null, botao = null; for (Operador.Item y : l) { if (y.tipo.equals("campo") && (campo == null || LUPA.matcher(y.chave).matches())) campo = y; if (y.tipo.equals("botão") && LUPA.matcher(y.chave).matches() && (botao == null || y.chave.length() < botao.chave.length())) botao = y; }
                        if (campo != null && (lupa > 0 || botao == null || LUPA.matcher(campo.chave).matches())) { tela.diga("Pesquisando " + alvo); ok = tela.procurar(campo.id, alvo); if (ok) { escrito = alvo; viu = false; anota(f, "procurar", campo, alvo); } } else if (botao != null && lupa < 2) { lupa++; if (tela.tocar(botao.id)) { anota(f, "tocar", botao, ""); k = 0; } } break; }
                    case "rolar": ok = tela.rolar(); if (k >= 1) ok = true; break; case "voltar": ok = tela.voltar(); break; default: ok = true;
                }
                if (!ok && x == null) { Operador.Item no = null; for (Operador.Item y : l) if (y.tipo.equals("botão") && FECHA.matcher(y.chave).matches()) no = y; if (no != null && k < 6) tela.tocar(no.id); else if (k >= 3 && op.equals("tocar") && rolou < 3 && tela.rolar()) rolou++; }
                tela.espera(ok ? 1100 : 600);
            }
            if (!ok) { f.motivo = op.equals("tocar") ? "não achei \"" + alvo.split("\\|")[0] + "\" na tela" : op.equals("digitar") ? "não achei onde escrever" : "não achei a pesquisa do aplicativo"; return f; }
        }
        if (!escrito.isEmpty() && !viu) for (int k = 0; k < 4 && !viu; k++) { f.tela = tela.ler(); viu = Operador.mostra(f.tela, escrito); if (!viu) tela.espera(600); }
        f.feito = !f.passos.isEmpty() && (escrito.isEmpty() || viu); if (!f.feito && f.motivo.isEmpty()) f.motivo = f.passos.isEmpty() ? "não toquei em nada" : "segui os passos, mas não vi o resultado na tela"; return f;
    }
    private static void anota(Operador.Fim f, String op, Operador.Item i, String texto) { Map<String,Object> m = new LinkedHashMap<>(); m.put("op", op); m.put("rotulo", i.rotulo); m.put("tipo", i.tipo); if (!texto.isEmpty()) m.put("texto", texto); f.passos.add(m); }
}
