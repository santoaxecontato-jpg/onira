package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Which company and which sales channel a sentence names. The names come from the companies the person registered (DNA page); nothing is made up.
 *  The sentence comes back without those words, so the rest is read as before. */
final class Canal {
    /** id of the company and name of the channel, as registered; "" when not said. */
    String empresa = "", canal = "", resto = "";
    /** The company was not said: it is the only one with this channel. Good for a new line, not for a question about the channel. */ boolean deduzida;
    boolean vazio() { return empresa.isEmpty() && canal.isEmpty(); }

    /** Ways the speech service writes, or people say, the channels that exist. Only used for a channel that is registered. */
    private static final String[][] JEITOS = {{"nuvemshop", "nuvem ?shops?|nuven ?shop|nuvem chop|(?:meu |nosso )?site|loja virtual|loja online"}, {"loja fisica", "loja fisica|balcao"}, {"kiwify", "kiwi ?fy|kiwi ?fai|quiui ?fai|qui ?wi ?fy|kiuify"}, {"whatsapp", "whats ?app|whats|zap|zap ?zap|uatsap"}, {"instagram", "instagram|insta|direct"}, {"shopee", "shopee|shopi|chopi|xopi"}, {"mercado livre", "mercado livre|meli"}, {"tiktok shop", "tik ?tok(?: shop)?"}};
    private static String nome(String n) { return Pattern.quote(Text.fold(n).trim()).replace(" ", "\\E[ -]+\\Q"); }
    private static String jeitos(String canal) { String k = Text.key(canal), r = nome(canal); for (String[] j : JEITOS) if (k.equals(j[0]) || k.replace(" ", "").equals(j[0].replace(" ", ""))) r += "|" + j[1]; return "(?:" + r + ")"; }
    private static String chamam(Map<String,Object> e) { List<String> l = new ArrayList<>(); l.add(Json.str(e.get("nome"))); for (Object a : Json.list(e.get("apelidos"))) l.add(Json.str(a)); l.sort((a, b) -> b.length() - a.length()); StringBuilder b = new StringBuilder(); for (String n : l) if (Text.key(n).length() >= 3) b.append(b.length() == 0 ? "" : "|").append(nome(n)); return b.length() == 0 ? null : "(?:" + b + ")"; }

    static Set<String> canais(List<Object> empresas) { Map<String,String> m = new LinkedHashMap<>(); for (Object o : empresas) for (Object c : Json.list(Json.map(o).get("canais"))) m.putIfAbsent(Text.key(Json.str(c)), Json.str(c)); return new LinkedHashSet<>(m.values()); }
    /** The only company that sells through this channel, or "". */
    static String dona(List<Object> empresas, String canal) {
        String k = Text.key(canal), id = ""; if (k.isEmpty()) return ""; for (Object o : empresas) for (Object c : Json.list(Json.map(o).get("canais"))) if (Text.key(Json.str(c)).equals(k)) { if (!id.isEmpty() && !id.equals(Json.str(Json.map(o).get("id")))) return ""; id = Json.str(Json.map(o).get("id")); } return id;
    }

    /** @param venda a channel is where a sale came from: in "gastei 50 na Nuvemshop" it is who was paid, and stays in the sentence.
     *  @param solto the sentence is only the answer to "which one?": the names need no "pela", "na"... */
    static Canal ler(String said, List<Object> empresas, boolean venda, boolean solto) {
        Canal c = new Canal(); String s = said == null ? "" : said; if (empresas == null || empresas.isEmpty()) { c.resto = s; return c; }
        int best = 0; int[] cut = null; String[] found = {""};
        for (Object o : empresas) {
            Map<String,Object> e = Json.map(o); String names = chamam(e); if (names == null) continue;
            Matcher m = Pattern.compile("(?:,\\s*)?\\b(" + (solto ? "(?:(?:d[aeo]|n[ao]|pel[ao]|para a|pra|para|e|a|o) )?(?:empresa )?" : "(?:d[aeo]|n[ao]|pel[ao]|(?:para|pra) (?=(?:a )?empresa)|empresa)(?: a)?(?: empresa)? ") + ")" + names + "(?![\\p{L}\\d])").matcher(Text.fold(s));
            while (m.find()) if (m.end() - m.end(1) > best) { best = m.end() - m.end(1); cut = new int[]{m.start(), m.end()}; c.empresa = Json.str(e.get("id")); }
        }
        if (cut != null) s = tirar(s, cut);
        best = 0; cut = null;
        for (String n : canais(empresas)) {
            Matcher m = Pattern.compile("(?:,\\s*)?\\b((?:" + (solto ? "(?:(?:d[aeo]|n[ao]|pel[ao]|via|por|e|a|o) )?(?:canal (?:de vendas? )?)?" : venda ? "(?:pel[oa]|via|por|atraves d[aeo]|n[oa]|d[aeo]|em|canal)(?: canal)?(?: de vendas?)?(?: d[aeo])? " : "(?:pelo |no |do )?canal(?: de vendas?)?(?: d[aeo])? ") + "))" + jeitos(n) + "(?![\\p{L}\\d])").matcher(Text.fold(s));
            while (m.find()) if (m.end() - m.end(1) > best) { best = m.end() - m.end(1); cut = new int[]{m.start(), m.end()}; found[0] = n; }
        }
        if (cut != null) { s = tirar(s, cut); c.canal = found[0]; }
        if (c.empresa.isEmpty()) { c.empresa = dona(empresas, c.canal); c.deduzida = !c.empresa.isEmpty(); }
        c.resto = s.replaceAll("\\s+", " ").replaceAll("\\s+([,.?!])", "$1").trim(); return c;
    }
    private static String tirar(String s, int[] at) { return s.substring(0, at[0]) + " " + s.substring(at[1]); }
}
