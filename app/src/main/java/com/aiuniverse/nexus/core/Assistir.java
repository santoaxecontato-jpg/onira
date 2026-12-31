package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Asking to watch something: which video, from where. Making one is {@link Criacao}; the suggestions of the channels are the "vitrine". Only rules. */
public final class Assistir {
    private Assistir() {}
    private static final String VER = "(?:reproduz\\w*|toc(?:a|ar|que)|toqu\\w+|assist\\w+|abr(?:a|e|ir)|mostr\\w+|pass(?:a|e|ar)|po(?:e|nha|nho)|por|bot\\w+|coloc\\w+|coloqu\\w+|rod(?:a|e|ar)|exib\\w+|ver|veja|ve|(?:d[ae]r? )?(?:o )?play(?: em| n[ao])?|inici\\w+|comec\\w+)";
    private static final String VIDEO = "(?:videos?|filmes?|clipes?|videoclipes?|gravac(?:ao|oes) (?:da|de) tela)";
    private static final Pattern PEDE = Pattern.compile("^(?:(?:fom|fon|ofom|oni|onira|nexus|ei|oi|ok)[, ]+)*(?:por favor[, ]+)?(?:(?:voce )?(?:pode|consegue|sabe) |eu quero |quero |queria |vamos |da para |tem como |vai )?(?:me )?" + VER
        + "(?: (?:pra|para) mim)?(?: ai| ali| aqui)?(?: (?:o|a|os|as|um|uma|uns|umas|meu|minha|meus|minhas|esse|este|aquele|essa|aquela|qualquer|algum))*(?: (ultimo|ultima|novo|mais recente))?(?: (?:meu|minha))? " + VIDEO + "\\b(.*)$");
    private static final Pattern LISTA = Pattern.compile("^(?:(?:fom|fon|ofom|oni|onira|nexus)[, ]+)?(?:(?:(?:me )?(?:mostr\\w+|list\\w+|diga|fale)(?: me)?|quais(?: sao)?|que|ver|veja|procur\\w+|busc\\w+|busque|tem)(?: (?:os|todos|algum|quais|que|sao))* )?(?:meus videos|videos? (?:que )?(?:(?:eu )?(?:tenho|tem|estao|existem|ha)(?: guardados?| salvos?)?|guardados?|salvos?|d[oe]|n[oe]|neste|nesse|aqui n[oe])(?: (?:aqui|n[oe]|d[oe]|neste|nesse|meu|tablet|aparelho|galeria|arquivos|para (?:ver|assistir)))*)$");
    private static final Pattern NAO = Pattern.compile("\\b(?:recomendad\\w+|sugestoes|sugerid\\w+|editor|edit\\w+|chamadas?|aula de como|cri(?:e|ar|a)|ger(?:e|ar)|grav(?:e|ar) (?:um|a)|ideias?|roteiro|legenda para|dos canais|que eu sigo|volume|som do|resum\\w+|analis\\w+|transcr\\w+|baix(?:e|ar) (?:o|um)|apag\\w+|exclu\\w+|envi\\w+|mand\\w+|compartilh\\w+|publi\\w+|post(?:e|ar))\\b");
    /** Null when the sentence is not plainly this. Arguments: nome, onde (camera, tela, baixados, criados), ultimo, url, listar, acao. */
    public static Act ler(String said) {
        String s = Text.tidy(said == null ? "" : said).replaceAll("[\\s.!?]+$", ""), f = Text.fold(s); if (f.isEmpty() || f.length() > 300) return null;
        Matcher u = Pattern.compile("https://\\S+").matcher(s);
        if (u.find()) {
            String url = u.group().replaceAll("[),.;]+$", ""); boolean tube = VideoLink.host(url).matches("(?:.*\\.)?(?:youtube\\.com|youtu\\.be)"); String before = Text.fold(s.substring(0, u.start())).trim(); if (before.length() > 60 || NAO.matcher(before).find()) return null;
            boolean asked = before.isEmpty() || before.matches("(?:.*\\b)?" + VER + "(?: .*)?"); if (!asked) return null; if (tube && !before.isEmpty()) return new Act("abrir_link", "url", url);
            return VideoLink.video(VideoLink.path(url)) ? new Act("reproduzir_video", "url", url) : null; }
        String todo = controle(s); if (todo.equals("fechar")) return new Act("reproduzir_video", "acao", "fechar"); if (!todo.isEmpty()) return new Act("midia", "acao", todo);
        if (NAO.matcher(f).find()) return null;
        if (LISTA.matcher(f).matches()) return new Act("reproduzir_video", "listar", "sim");
        Matcher yt = Pattern.compile("^(?:(?:fom|fon|ofom|oni|onira|nexus)[, ]+)?(?:eu )?(?:quero |queria |vamos )?(?:assist\\w+|ver|veja|reproduz\\w*)(?: a| ao?s?)? (?!.*\\b(?:videos?|filmes?|clipes?)\\b)(.{2,60}) n[oa] you ?tube$").matcher(f);
        if (yt.find()) return tubo(yt.group(1));
        Matcher m = PEDE.matcher(f); if (!m.matches()) return null;
        String rest = s.substring(m.start(2)).trim(), k = Text.fold(rest), onde = f.substring(0, m.start(2)).matches(".*gravac(?:ao|oes) d[ea] tela$") ? "tela" : ""; boolean last = m.group(1) != null;
        // "abra os vídeos do YouTube": the application, not one video
        if (k.matches("(?:d[oe]|n[oe]) you ?tube") && f.matches(".*\\bvideos\\b.*")) return new Act("abrir_app", "nome", "YouTube");
        String[][] places = {{"youtube", "(?:d[oe]|n[oe]|pelo) you ?tube"}, {"tela", "(?:d[ea]|que gravei d[ea]) (?:minha )?tela"}, {"camera", "(?:(?:d[ae]|n[ae]) (?:minha )?(?:camera|galeria)|que (?:eu )?(?:gravei|filmei|fiz))"}, {"baixados", "(?:que (?:eu )?baixei|(?:d[eo]s?|n[eo]s?|da pasta) downloads?|baixados?)"}, {"criados", "(?:que (?:voce|a (?:fom|ofom|oni|onira)) (?:fez|criou|gerou)|criados?(?: por (?:voce|ia))?)"}, {"", "(?:d[oe]|n[oe]|neste|nesse|que (?:esta|tenho) n[oe]) (?:meu )?(?:tablet|aparelho|arquivos)"}};
        for (String[] p : places) { Matcher x = Pattern.compile("(?:^| )" + p[1] + "(?= |$)").matcher(k); if (x.find()) { if (onde.isEmpty()) onde = p[0]; rest = (rest.substring(0, x.start()) + " " + rest.substring(x.end())).trim(); k = Text.fold(rest); } }
        Matcher l = Pattern.compile("^(?:mais )?(?:recentes?|ultimos?|novos?)\\b").matcher(k); if (l.find()) { last = true; rest = rest.substring(l.end()).trim(); k = Text.fold(rest); }
        Matcher g = Pattern.compile("^(?:(?:chamad[oa]|com (?:o )?nome(?: de)?|de nome|d[aeo]s?|sobre|com|n[ao]|que (?:se )?chama)(?: |$))+").matcher(k); if (g.find()) rest = rest.substring(Math.min(rest.length(), g.end())).trim();
        rest = rest.replaceAll("^[\\s\"“”:,]+|[\\s\"“”,]+$", "").replaceFirst("(?iu)[, ]+(?:por favor|agora|para mim|pra mim)$", "").trim(); if (Text.fold(rest).matches("(?:ai|ali|aqui|agora|por favor|para mim|pra mim|qualquer(?: um)?)")) rest = "";
        if (rest.length() > 80) return null;
        if (onde.equals("youtube")) return rest.isEmpty() ? new Act("abrir_app", "nome", "YouTube") : tubo(rest);
        // "toque o vídeo" alone goes on with whatever is playing, as always
        if (rest.isEmpty() && onde.isEmpty() && !last && f.matches("(?:.*\\b)?(?:toc(?:a|ar)|toque|play)\\b.* video")) return new Act("midia", "acao", "tocar");
        Act a = new Act("reproduzir_video"); if (!rest.isEmpty()) a.args.put("nome", rest); if (!onde.isEmpty()) a.args.put("onde", onde); if (last) a.args.put("ultimo", "sim"); return a;
    }
    private static Act tubo(String o) { return new Act("abrir_link", "url", "https://www.youtube.com/results?search_query=" + Text.fold(o).trim().replaceAll("[^a-z0-9]+", "+")); }
    /** Commands for the player that is already open. */
    public static String controle(String said) {
        String f = Text.fold(Text.tidy(said == null ? "" : said)).replaceAll("[\\s.!?]+$", "").replaceFirst("^(?:(?:fom|fon|ofom|oni|onira|nexus)[, ]+)", ""); String v = "(?: (?:o|esse|este))? (?:video|filme|clipe|reprodutor|player)";
        if (f.matches("(?:fech\\w+|sai[ar]? d|encerr\\w+|tir\\w+)" + v)) return "fechar"; if (f.matches("(?:pausa|pause|pausar|para|pare|parar)" + v)) return "pausar"; if (f.matches("(?:continu\\w+|despaus\\w+|volt\\w+ a (?:tocar|passar)|retom\\w+)" + v)) return "tocar"; return "";
    }
    /** Which of these files the person means, in the order given (most recent first): every word of the name, or else nearly all of them. */
    public static List<Integer> escolher(String nome, List<String> arquivos) {
        List<String> words = new ArrayList<>(); for (String w : Text.fold(nome).split("[^a-z0-9]+")) if (!w.isEmpty() && !w.matches("d[aeo]s?|[aeo]s?|um|uma|n[ao]|com|para|mp4|video")) words.add(w);
        List<Integer> all = new ArrayList<>(), near = new ArrayList<>(); if (words.isEmpty()) return all;
        for (int i = 0; i < arquivos.size(); i++) { String f = Text.fold(arquivos.get(i)); int n = 0; for (String w : words) if (f.contains(w)) n++; if (n == words.size()) all.add(i); else if (words.size() > 2 && n >= words.size() - 1) near.add(i); }
        return all.isEmpty() ? near : all;
    }
    /** Is this file (path from the storage root) in the place that was said? */
    public static boolean lugar(String onde, String caminho) {
        String p = "/" + Text.fold(caminho); switch (onde == null ? "" : onde) { case "": return true; case "camera": return p.contains("/dcim/") && !p.contains("screen"); case "tela": return p.contains("/onira/") || p.contains("screenrec") || p.contains("screen_rec") || p.contains("screen rec"); case "baixados": return p.contains("/download"); case "criados": return p.contains("/nexus/videos/"); default: return true; }
    }
}
