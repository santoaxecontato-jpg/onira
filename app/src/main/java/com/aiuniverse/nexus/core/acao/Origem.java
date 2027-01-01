package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Text;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** De onde veio um aviso e para onde "Abrir origem" leva. O endereço só vale quando veio no campo "link" de um arquivo do repositório particular e é de um lugar
 *  conhecido; nunca é lido do texto do aviso, que pode ter palavras de terceiros. */
public final class Origem {
    private Origem() {}
    /** host e começo do caminho permitidos. */
    private static final String[][] LUGARES = {{"mail.google.com", "/mail/"}, {"claude.ai", "/"}, {"publish.buffer.com", "/"}, {"github.com", "/santoaxecontato-jpg"}, {"github.com", "/notifications"}, {"www.instagram.com", "/"}, {"adsmanager.facebook.com", "/"}, {"business.facebook.com", "/"}, {"www.tiktok.com", "/"}, {"dashboard.kiwify.com.br", "/"}, {"drive.google.com", "/"}, {"docs.google.com", "/"}};
    private static final Pattern FORMA = Pattern.compile("https://([a-z0-9.-]+)(/[A-Za-z0-9_\\-./?=&%#@+~:,]*)");
    /** O endereço, se for de um lugar da lista; senão vazio. */
    public static String link(String s) {
        String u = s == null ? "" : s.trim(); if (u.length() > 500 || u.contains("..") || u.contains("\\")) return ""; java.util.regex.Matcher m = FORMA.matcher(u); if (!m.matches()) return "";
        for (String[] l : LUGARES) if (m.group(1).equals(l[0]) && m.group(2).startsWith(l[1])) return u; return "";
    }
    /** O aplicativo onde esse tipo de aviso nasce, para quando não há endereço: gmail, claude, whatsapp, instagram, sms, ou "". */
    public static String aplicativo(String origem, String remetente) {
        String o = Text.key(origem), r = Text.key(remetente);
        if (o.matches("whatsapp|instagram|sms")) return o; if (o.matches("e ?mail") || r.matches(".*\\b(?:gmail|e ?mails?|outlook)\\b.*")) return "gmail";
        if (r.matches(".*\\bbuffer\\b.*")) return "buffer"; if (r.matches(".*\\b(?:windsor\\w*|meta|anuncios?|facebook)\\b.*")) return "anuncios"; if (r.matches(".*\\bgithub\\b.*")) return "github"; if (r.matches(".*\\binstagram\\b.*")) return "instagram"; if (r.matches(".*\\bwhatsapp\\b.*") && !o.equals("agente")) return "whatsapp";
        return o.matches("agente|claude|painel|masterbrain") ? "claude" : "";
    }
    /** Página geral de cada serviço que não tem aplicativo no tablet. */
    public static String pagina(String app) { switch (app) { case "buffer": return "https://publish.buffer.com/"; case "anuncios": return "https://adsmanager.facebook.com/"; case "github": return "https://github.com/notifications"; case "claude": return "https://claude.ai/recents"; case "gmail": return "https://mail.google.com/mail/"; default: return ""; } }

    private static final Set<String> COMUNS = new HashSet<>(Arrays.asList("para", "com", "sobre", "seu", "sua", "uma", "esta", "esse", "essa", "novo", "nova", "aviso", "email", "conta", "loja", "que", "por", "dos", "das", "foi", "mais", "pelo", "pela", "voce", "google", "claude", "ainda", "tambem"));
    private static Set<String> palavras(String s) { Set<String> r = new HashSet<>(); for (String w : Text.key(s).split(" ")) if (w.length() >= 4 && !COMUNS.contains(w)) r.add(w.length() > 6 ? w.substring(0, 6) : w); return r; }
    /** Qual das notificações guardadas fala do mesmo que este aviso, ou -1. Exige pelo menos três palavras em comum e nenhuma outra empatada: na dúvida, não abre a errada. */
    public static int mesma(String aviso, List<String> textos) {
        Set<String> a = palavras(aviso); int best = -1, top = 0; boolean tie = false; for (int i = 0; i < textos.size(); i++) { Set<String> b = palavras(textos.get(i)); b.retainAll(a); if (b.size() > top) { top = b.size(); best = i; tie = false; } else if (b.size() == top && top > 0) tie = true; }
        return top >= 3 && !tie ? best : -1;
    }
}
