package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Install, remove, open and close applications, said in any everyday way. These are hers: no model is asked what "quero que você feche o YouTube" means.
 *  Lucca, 31/12/2026: her own intelligence first, always; another AI only for what she really cannot do. */
public final class Aplicativos {
    private Aplicativos() {}
    /** What was understood: actions, or a question when the name is missing (then {@link #falta} is the tool waiting for it). */
    public static final class Lido { public final List<Act> acts = new ArrayList<>(); public String falta = ""; public String pergunta() { return "Qual aplicativo você quer " + (falta.equals("instalar_app") ? "instalar" : falta.equals("desinstalar_app") ? "desinstalar" : "abrir") + "? Diga só o nome."; } }

    private static final Pattern FRENTE = Pattern.compile("^(?:(?:fom|fon|fone|fome|fons|ofom|oni|onira|nexus|ok|ei|oi|ola|hey|por favor|por gentileza|agora|entao|ai|e)[,.!: ]+|(?:eu )?(?:quero|queria|preciso|gostaria|gostava|desejo)(?: de)?(?: (?:que|pra|para))?(?: (?:voce|vc|a fom|a ofom|a onira))? |(?:voce |vc )?(?:pode|consegue|poderia|conseguiria|tem que|precisa|vai(?! pr[oa] | para | n[oa] ))(?: me)? |(?:sera que )?(?:da|daria) (?:pra|para)(?: voce| vc)? |tem como(?: voce| vc)? |(?:e|eh) (?:pra|para)(?: voce| vc)? |me ajud\\w+ a |vamos |trate de |(?:pede|peca) (?:pra|para) )");
    private static final String APP = "(?:apps?|aplicativos?|aplicac(?:ao|oes)|programas?|jogos?|joguinhos?)";
    private static final Pattern
        TIRA_CERTO = Pattern.compile("^(?:desinstal\\w*|desistal\\w*|(?:faz|faca|fazer|fazendo)(?: a| uma)? (?:desinstalacao|remocao|exclusao)(?= d))\\b *"),
        TIRA = Pattern.compile("^(?:remov\\w+|exclu\\w+|apag\\w+|delet\\w+|tir\\w+|elimin\\w+)\\b *"),
        INSTALA = Pattern.compile("^(?:instal(?:a|e|ar|ando|o|em)|instal(?:a|e)r|(?:faz|faca|fazer)(?: a| uma)? instalacao(?= d))\\b *"),
        BAIXA = Pattern.compile("^(?:baix(?:a|e|ar|o)|(?:faz|faca|fazer)(?: o)? download(?= d)|atualiz(?:a|e|ar))\\b *"),
        ABRE = Pattern.compile("^(?:abr(?:a|e|ir|i|indo)|inici(?:a|e|ar)|abra-me)\\b *"),
        ABRE_TALVEZ = Pattern.compile("^(?:entr(?:a|e|ar)(?: (?:em|n[oa]))?|v(?:ai|a|amos)(?: (?:pr[oa]|para(?: [oa])?|n[oa]))|ir (?:pr[oa]|para(?: [oa])?)|acess(?:a|e|ar)|execut(?:a|e|ar)|rod(?:a|e|ar)|lanc(?:a|ar)|lance|cham(?:a|e|ar)|mostr(?:a|e|ar)|volt(?:a|e|ar) (?:pr[oa]|para(?: [oa])?)|troc(?:a|ar|que)(?: d[oa] .{2,25}?)? (?:pr[oa]|para(?: [oa])?|pel[oa])|mud(?:a|e|ar)(?: d[oa] .{2,25}?)? (?:pr[oa]|para(?: [oa])?))\\b *"),
        FECHA = Pattern.compile("^(?:fech(?:a|e|ar|ando|em)|encerr(?:a|e|ar)|finaliz(?:a|e|ar)|mat(?:a|e|ar)|minimiz(?:a|e|ar)|sai(?:a|r)?(?= d[oae])|par(?:a|e|ar)(?: de usar)?(?= (?:o |a )?" + APP + "))\\b *");
    private static final Pattern OUTRA_ORDEM = Pattern.compile("(?:,| e| depois) (?:(?:e|depois|entao|me) )*(?:tir[ae]|faz|faca|bat[ae]|mostr[ae]|coloc[ao]|coloque|bot[ae]|deix[ae]|pesquis[ae]|procur[ae]|busque|toqu?[ec]a?|cli(?:ca|que)|mand[ae]|envi[ae]|escrev[ae]|digit[ae]|rol[ae]|desca|desce|aument[ae]|diminu[ai]|abaix[ae]|paus[ae]|ligu?[ea]|deslig(?:a|ue)|leia|le|compartilh[ae]|captur[ae]|grav[ae]|bloque(?:ia|ie)|trav[ae]|limp[ae]|copi[ae]|volt[ae]|diga|cri[ae]|anot[ae]|adicion[ae]|registr[ae]|public[ae]|post[ae]|edit[ae]|salv[ae]|selecion[ae]|escolh[ae]|va|vai|vej?a|ve|respond[ae]|segue|siga|curt[ae]|coment[ae]|marqu?[ec]a?|agend[ae]|calcul[ae]|traduz[a]?|pergunt[ae]|fal[ae]|us[ae]|mud[ae]|troqu?[ec]a?|ativ[ae]|configur[ae])\\b");
    private static final Pattern NOUN = Pattern.compile("(?:^| )" + APP + "(?= |$)");
    private static final Pattern INICIO = Pattern.compile("^(?:(?:ai|la|aqui|logo|pra mim|para mim|por favor|agora|[oa]s?|um|uma|uns|umas|esse|este|esses|estes|essa|aquele|aquela|d[oae]s?|n[oa]|" + APP + "|chamad[oa]s?|de nome|com (?:o )?nome(?: de)?|(?:que )?se chama|do tipo)(?:[, ]+|$))"),
        FIM = Pattern.compile("(?:^|[, ]+)(?:(?:d[oe]|n[oe]|deste|desse|neste|nesse|em|para o|pro)(?: meu| nosso)? (?:tablet|aparelho|celular|android|dispositivo)|(?:n[ao]|d[ao]|pel[ao]) (?:play ?store|google play|loja(?: de aplicativos)?|loja do google)|pra mim|para mim|pra gente|por favor|por gentileza|agora(?: mesmo)?|daqui|aqui|ai|hoje|de novo|novamente|rapid\\w+|logo|ta|ok|fom|fon|oni|onira|que esta(?: aberto| aberta| na tela| rodando)?|aberto|obrigad[oa])$");
    /** Names people ask for before having them; written without spaces. Only helps to be sure that the word is an application. */
    private static final Set<String> FAMOSOS = new HashSet<>(Arrays.asList(("capcut canva telegram whatsapp whatsappbusiness instagram facebook messenger tiktok kwai pinterest snapchat twitter x threads linkedin youtube youtubemusic youtubekids spotify deezer netflix primevideo disney disneyplus globoplay hbomax max twitch discord zoom googlemeet meet teams skype slack notion trello evernote"
        + " chrome firefox opera brave edge gmail outlook drive googledrive dropbox onedrive waze googlemaps uber 99 ifood rappi shopee mercadolivre amazon shein aliexpress temu magalu olx enjoei bling nuvemshop shopify kiwify hotmart buffer metabusinesssuite claude chatgpt gemini copilot perplexity vlc mxplayer picsart lightroom photoshop inshot kinemaster vn snapseed remini candycrush freefire roblox minecraft duolingo"
        + " word excel powerpoint adobeacrobat wps wpsoffice camscanner govbr meugov figma github").split(" ")));

    /** Is this name plainly an application, installed or famous? */
    public static boolean famoso(String nome) { return FAMOSOS.contains(Text.fold(nome == null ? "" : nome).replaceAll("[^a-z0-9]", "")); }
    /** The sentence speaks of an application, so "not installed" is the whole answer and nobody else is asked. */
    public static boolean certo(String said, String nome) { return famoso(nome) || NOUN.matcher(Text.fold(said)).find(); }

    /** The name without what surrounds it: "aí o aplicativo chamado CapCut no tablet pra mim" is "capcut". */
    static String nome(String s) {
        for (int i = 0; i < 12; i++) { String was = s; s = FIM.matcher(s).replaceFirst(""); Matcher m = INICIO.matcher(s); if (m.find()) s = s.substring(m.end()); s = s.replaceAll("^[\\s,.:;\"']+|[\\s,.!?:;\"']+$", ""); if (s.equals(was)) break; }
        return s;
    }
    static String abre(String s) { for (int i = 0; i < 8; i++) { Matcher m = FRENTE.matcher(s); if (!m.find() || m.end() >= s.length()) break; s = s.substring(m.end()); } return s; }

    /** Null when this is not plainly about an application. @param app the installed application with this name, or null; @param painel her own panel with this name, or null */
    public static Lido ler(String said, Function<String,String> app, Function<String,String> painel) {
        // "Abra a agenda" is her own panel; "abra o aplicativo Agenda" is the application.
        boolean noun = NOUN.matcher(Text.fold(said == null ? "" : said)).find();
        String f = Text.fold(Text.tidy(said == null ? "" : said)).replaceAll("[\\s.!?]+$", "").trim(); if (f.isEmpty() || f.length() > 220) return null;
        Lido r = new Lido(); return parte(abre(f), app, r, "", 0) && (noun || r.acts.stream().noneMatch(a -> a.tool.equals("abrir_app") && painel.apply(Text.fold(a.arg("nome"))) != null)) ? r : null;
    }
    private static boolean parte(String f, Function<String,String> app, Lido r, String antes, int depth) {
        f = abre(f); if (depth > 5 || f.isEmpty() || f.matches("(?:nao|nunca|jamais|como|quando|se|por que|porque|quem|onde)\\b.*")) return false;
        String tool = ""; int end = 0; boolean sure = false, vague = false; Matcher m;
        if ((m = TIRA_CERTO.matcher(f)).find()) { tool = "desinstalar_app"; sure = true; end = m.end(); }
        else if ((m = INSTALA.matcher(f)).find()) { tool = "instalar_app"; sure = true; end = m.end(); }
        else if ((m = FECHA.matcher(f)).find()) { tool = "fechar_app"; end = m.end(); }
        else if ((m = TIRA.matcher(f)).find()) { tool = "desinstalar_app"; end = m.end(); }
        else if ((m = BAIXA.matcher(f)).find()) { tool = "instalar_app"; end = m.end(); }
        else if ((m = ABRE.matcher(f)).find()) { tool = "abrir_app"; end = m.end(); }
        else if ((m = ABRE_TALVEZ.matcher(f)).find()) { tool = "abrir_app"; vague = true; end = m.end(); }
        else if (!antes.isEmpty()) tool = antes; // "desinstale TikTok e Waze"
        else return false;
        String rest = f.substring(end).trim();
        // "Instale o Canva e abra": opening comes by itself in the store.
        if (tool.equals("instalar_app")) rest = rest.replaceFirst("[, ]+(?:e |depois |e depois |e ja )(?:abr\\w+|inici\\w+)(?: (?:ele|ela|o app|o aplicativo))?$", "");
        // "Abra o Spotify e tire um print": the second part is another order, not the end of the name. The reader of several orders takes it.
        if (app.apply(nome(rest)) == null && OUTRA_ORDEM.matcher(rest).find()) return false;
        String nome = nome(rest); String achado = nome.isEmpty() ? null : app.apply(nome);
        if (achado == null && !nome.isEmpty()) { // several, or more than one order
            Matcher c = Pattern.compile("(?:\\s*,\\s*(?:e )?|\\s+e (?:depois |tambem |entao )?|\\s+depois )").matcher(rest);
            while (c.find()) { String a = rest.substring(0, c.start()), b = rest.substring(c.end()); if (nome(a).isEmpty() && !tool.equals("fechar_app") || b.isEmpty()) continue; int had = r.acts.size();
                if (um(tool, sure, vague, a, app, r) && r.falta.isEmpty() && parte(b, app, r, tool, depth + 1) && r.falta.isEmpty()) return true;
                while (r.acts.size() > had) r.acts.remove(r.acts.size() - 1); r.falta = ""; } }
        return um(tool, sure, vague, rest, app, r);
    }
    private static boolean um(String tool, boolean sure, boolean vague, String rest, Function<String,String> app, Lido r) {
        boolean noun = NOUN.matcher(rest).find(), loja = Pattern.compile("\\b(?:play ?store|google play|loja de aplicativos)\\b").matcher(rest).find(); String nome = nome(rest);
        if (tool.equals("fechar_app") && (rest.matches("(?:tudo|todos)(?: (?:os|o que).*)?") || noun && nome.matches("(?:todos|tudo)?(?: os)?(?: abert\\w+)?"))) { Act a = new Act(tool); if (rest.matches(".*\\b(?:tudo|todos|apps|aplicativos|jogos)\\b.*")) a.args.put("nome", "todos"); r.acts.add(a); return true; }
        // "Abra a Play Store": the store itself, when nothing is left as a name.
        if (nome.isEmpty()) { if (loja && tool.equals("abrir_app")) { r.acts.add(new Act(tool, "nome", "Play Store")); return true; } if (tool.equals("fechar_app") || vague || !sure && rest.matches(".*\\b(?:apps|aplicativos|programas|jogos|aplicacoes|joguinhos)\\b.*") || !noun && !(sure && rest.isEmpty())) return false; r.falta = tool; return true; }
        // "Meu Instagram" is Instagram, but "Meu Ônibus" is the whole name.
        if (app.apply(nome) == null && nome.matches("(?:meu|minha|nov[oa]) .+")) { String c = nome(nome.substring(nome.indexOf(' ') + 1)); if (app.apply(c) != null || famoso(c)) nome = c; }
        String achado = app.apply(nome); boolean conhecido = achado != null && parecido(nome, achado) || famoso(nome);
        if (nome.matches("(?:todos|todas|tudo|isso|ele|ela|eles|elas|mais|menos|jogos|coisas)\\b.*") || nome.split(" ").length > 5 || nome.matches(".*\\b(?:que|quando|depois|computador|pc|notebook|amanha|porque)\\b.*")) return false;
        if (!conhecido) {
            if (vague || tool.equals("fechar_app") && !noun || !sure && !noun && !loja) return false; // the other rules know panels, files, volume…
            if (nome.matches("(?:atualizac\\w+|versao|nova versao|certificado|driver|extens\\w+).*")) return false;
        }
        r.acts.add(new Act(tool, "nome", nome)); return true;
    }
    /** "Loja" may match "Play Store": only a name that really looks like the application's counts. */
    private static boolean parecido(String nome, String achado) { String a = Text.fold(nome).replaceAll("[^a-z0-9]", ""), b = Text.fold(achado).replaceAll("[^a-z0-9]", ""); return a.equals(b) || a.length() >= 4 && (b.startsWith(a) || b.contains(a) && a.length() * 2 >= b.length()) || b.length() >= 4 && a.startsWith(b) || a.length() > 5 && Text.distance(a, b, 2) <= 1; }
}
