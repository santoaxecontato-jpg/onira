package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Works inside an application by what its screen says, without any model: looks, touches, looks again. Every touch goes through {@link Tela},
 *  which keeps the rules (what is sensitive asks; banks are never touched). It only says it is done when the screen shows it. */
public final class Operador {
    public interface Tela {
        /** "App: pacote" and one line per element: "3 [botão] Nova nota". */ String ler() throws Exception;
        /** False when the touch did nothing. Throws when the person said no. */ boolean tocar(int id) throws Exception;
        boolean digitar(int id, String texto) throws Exception;
        /** A touch on the empty middle of the page. Refused (false) where there is a button. */ boolean centro() throws Exception;
        boolean voltar() throws Exception;
        /** Types and asks to search. */ default boolean procurar(int id, String t) throws Exception { return digitar(id, t); }
        default boolean rolar() throws Exception { return false; }
        void espera(long ms) throws InterruptedException;
        void diga(String passo);
    }
    public static final class Item { public final int id; public final String tipo, rotulo, chave; Item(int id, String tipo, String rotulo) { this.id = id; this.tipo = tipo; this.rotulo = rotulo; chave = Text.key(rotulo.replace('_', ' ').replaceAll("(?<=[a-z])(?=[A-Z])", " ")); } }
    private static final Pattern LINHA = Pattern.compile("(?m)^(\\d+) \\[([^\\]]+)\\] ?(.*)$");
    public static List<Item> itens(String tela) { List<Item> l = new ArrayList<>(); Matcher m = LINHA.matcher(tela == null ? "" : tela); while (m.find()) l.add(new Item(Integer.parseInt(m.group(1)), m.group(2), m.group(3).trim())); return l; }
    public static String pacote(String tela) { Matcher m = Pattern.compile("^App: (\\S+)").matcher(tela == null ? "" : tela); return m.find() ? m.group(1) : ""; }

    /** How a run ended. {@code feito} only with the proof on the screen. */
    public static final class Fim { public boolean feito; public String motivo = "", tela = ""; public final List<Map<String,Object>> passos = new ArrayList<>(); }

    /* ---- Creating a note, whatever the application calls it ---- */
    private static final Pattern
        NOVA = Pattern.compile("(?:(?:criar|adicionar|escrever|comecar) |(?:nov[ao]|new|create|add) ).*|(?:compose|escrever|add|adicionar)|.*\\b(?:fab|add|create|new|compose|nov[ao])\\b.*"),
        NOVA_CERTA = Pattern.compile("(?:(?:criar|adicionar|escrever|fazer|comecar)(?: uma?)? )?(?:nov[ao]|new|create|add|criar|adicionar)(?: a| an| uma?)? ?(?:notas?|notes?|anotac(?:ao|oes)|cadernos?|notebook|memo)(?: (?:de )?textos?)?|nota de texto|text note|criar|create|nova|novo|new"),
        PASSA = Pattern.compile("pular|skip|agora nao|not now|mais tarde|later|talvez depois|maybe later|entendi|got it|fechar|close|dispensar|dismiss|nao,? obrigad[oa]|no thanks"),
        SEGUE = Pattern.compile("continuar|continue|proximo|next|comecar|iniciar|start|get started|vamos la|ok|criar|create|concluir|confirmar|done|em branco|blank"),
        TEXTO = Pattern.compile("(?:caixa de |ferramenta de |inserir |adicionar |add |insert )?(?:textos?|text)(?: (?:box|tool|ferramenta))?|teclado|keyboard|digitar|type|.*\\b(?:text|texto)\\b(?: (?:btn|button|tool|icon))?"),
        SALVA = Pattern.compile("salvar|save|concluido|concluir|done|ok|pronto|feito|guardar|salvar nota|save note"),
        TITULO = Pattern.compile("(?:titulo|title|nome|name)\\b.*"), PROCURA = Pattern.compile(".*\\b(?:pesquis\\w*|busca\\w*|buscar|search|procur\\w*)\\b.*"),
        PROIBIDO = Pattern.compile(".*\\b(?:compr\\w+|assin\\w+|premium|pro|upgrade|subscribe|pagar|buy|excluir|apagar|delete|compartilhar|share|enviar|send|conta|login|entrar|sign|publicar)\\b.*");
    private static Item acha(List<Item> l, Pattern p, String... tipos) { for (String t : tipos) for (Item i : l) if (i.tipo.equals(t) && !i.chave.isEmpty() && i.chave.split(" ").length <= 6 && p.matcher(i.chave).matches() && !PROIBIDO.matcher(i.chave).matches()) return i; return null; }
    /** The field for the body: the last one that is not for a search or a title; a title alone also serves. */
    static Item campo(List<Item> l) { Item corpo = null, titulo = null; for (Item i : l) { if (!i.tipo.equals("campo") || PROCURA.matcher(i.chave).matches()) continue; if (TITULO.matcher(i.chave).matches()) titulo = i; else corpo = i; } return corpo != null ? corpo : titulo; }
    static boolean mostra(String tela, String texto) { String t = Text.key(texto); t = t.length() > 40 ? t.substring(0, 40).trim() : t; return !t.isEmpty() && Text.key(tela).contains(t); }

    /** @param pkg the only application this may work in. The text is already on screen when the application received it by "compartilhar". */
    public static Fim anotar(Tela tela, String pkg, String texto) throws Exception {
        Fim f = new Fim(); Map<String,Integer> usados = new HashMap<>(); boolean nova = false, escrito = false, ferramenta = false; int parado = 0; String antes = "";
        for (int passo = 0; passo < 16; passo++) {
            String s = tela.ler(); f.tela = s; String p = pacote(s); List<Item> l = itens(s);
            if (!p.equals(pkg)) { if (++parado > 12) { f.motivo = p.isEmpty() ? "a tela não pôde ser lida" : "outra janela ficou na frente"; return f; } tela.espera(700); passo--; continue; }
            if (mostra(s, texto)) {
                Item ok = acha(l, SALVA, "botão"); if (ok != null) { tela.diga("Salvando a anotação"); if (tela.tocar(ok.id)) passou(f, "tocar", ok, ""); tela.espera(900); }
                f.feito = true; return f; }
            if (escrito) { f.motivo = "escrevi, mas o texto não apareceu na tela para eu conferir"; if (++parado > 2) return f; tela.espera(700); continue; }
            Item c = campo(l);
            // A field on the first screen may be a quick note; a search field never is.
            if (c != null && (nova || acha(l, NOVA_CERTA, "botão") == null)) { tela.diga("Escrevendo a anotação"); if (tela.digitar(c.id, texto)) { passou(f, "digitar", c, "{texto}"); escrito = true; tela.espera(700); continue; } }
            Item t = null; String como = "";
            if (!nova) { t = nao(usados, acha(l, NOVA_CERTA, "botão")); if (t == null) t = nao(usados, acha(l, PASSA, "botão")); if (t == null) t = nao(usados, acha(l, NOVA, "botão")); if (t == null) t = nao(usados, acha(l, SEGUE, "botão")); como = t != null && !PASSA.matcher(t.chave).matches() && NOVA.matcher(t.chave).matches() ? "nova" : ""; }
            else { t = nao(usados, acha(l, PASSA, "botão")); if (t == null) { t = nao(usados, acha(l, NOVA_CERTA, "botão")); if (t != null && t.chave.matches("novo|nova|new")) t = null; } if (t == null) { t = nao(usados, acha(l, TEXTO, "botão", "desmarcado")); if (t != null) ferramenta = true; } if (t == null) t = nao(usados, acha(l, SEGUE, "botão")); }
            if (t != null) { usados.merge(t.chave, 1, Integer::sum); tela.diga(como.equals("nova") ? "Abrindo uma nota nova" : "Tocando em " + t.rotulo); if (tela.tocar(t.id)) { passou(f, "tocar", t, ""); if (como.equals("nova")) nova = true; } tela.espera(1100); parado = 0; continue; }
            // A page to write by hand: with the text tool on, a touch on the page opens the box.
            if (nova && ferramenta && usados.merge("centro", 1, Integer::sum) <= 2) { tela.diga("Tocando na página"); if (tela.centro()) { Map<String,Object> m = new java.util.LinkedHashMap<>(); m.put("op", "centro"); f.passos.add(m); } tela.espera(900); continue; }
            if (s.equals(antes) && ++parado > 2) break; if (!s.equals(antes)) parado = 0; antes = s; tela.espera(800);
        }
        f.motivo = nova ? "abri a nota, mas não encontrei onde escrever" : "não encontrei o botão de nota nova"; return f;
    }
    private static Item nao(Map<String,Integer> usados, Item i) { return i == null || usados.getOrDefault(i.chave, 0) >= 2 ? null : i; }
    private static void passou(Fim f, String op, Item i, String texto) { Map<String,Object> m = new java.util.LinkedHashMap<>(); m.put("op", op); m.put("rotulo", i.rotulo); m.put("tipo", i.tipo); if (!texto.isEmpty()) m.put("texto", texto); f.passos.add(m); }

    /** The element of a learned step on the screen of now: the same words; a field may have changed its hint. */
    public static Item mesmo(List<Item> l, Map<String,Object> passo) {
        String want = Text.key(Json.str(passo.get("rotulo")).replace('_', ' ').replaceAll("(?<=[a-z])(?=[A-Z])", " ")), tipo = Json.str(passo.get("tipo")); Item um = null; int campos = 0;
        for (Item i : l) { if (i.tipo.equals("senha")) continue; boolean igual = i.tipo.equals(tipo) || tipo.matches("marcado|desmarcado") && i.tipo.matches("marcado|desmarcado"); if (igual && !want.isEmpty() && i.chave.equals(want)) return i; if (i.tipo.equals("campo") && !PROCURA.matcher(i.chave).matches()) { um = i; campos++; } }
        return tipo.equals("campo") && campos == 1 && !PROCURA.matcher(want).matches() ? um : null;
    }
    /** Repeats a way that already worked. Stops at the first step the screen does not show, and says which. */
    public static Fim repetir(Tela tela, String pkg, List<Object> passos, String texto) throws Exception {
        Fim f = new Fim(); boolean escreveu = false, viu = false;
        for (Object o : passos) {
            Map<String,Object> p = Json.map(o); String op = Json.str(p.get("op")); boolean ok = false;
            for (int k = 0; k < 10 && !ok; k++) {
                String s = tela.ler(); f.tela = s; if (!pacote(s).equals(pkg)) { tela.espera(700); continue; }
                if (escreveu) viu |= mostra(s, texto);
                switch (op) {
                    case "centro": ok = tela.centro(); break; case "voltar": ok = tela.voltar(); break; case "rolar": ok = tela.rolar(); break;
                    case "procurar": case "tocar": case "digitar": { Item i = mesmo(itens(s), p); if (i == null) break; tela.diga(op.equals("tocar") ? "Tocando em " + i.rotulo : "Escrevendo"); if (op.equals("tocar")) ok = tela.tocar(i.id); else { String t = Json.str(p.get("texto")).replace("{texto}", texto); ok = op.equals("procurar") ? tela.procurar(i.id, t) : tela.digitar(i.id, t); escreveu |= ok && t.contains(texto) && !texto.isEmpty(); } break; }
                    default: ok = true;
                }
                tela.espera(ok ? 900 : 600);
            }
            if (!ok) { f.motivo = "a tela mudou: não achei \"" + Json.str(p.get("rotulo")) + "\""; return f; } f.passos.add(p);
        }
        if (escreveu && !viu) { f.tela = tela.ler(); viu = mostra(f.tela, texto); }
        f.feito = !escreveu || viu; if (!f.feito) f.motivo = "refiz o caminho, mas o texto não apareceu na tela para eu conferir"; return f;
    }
}
