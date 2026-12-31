package com.aiuniverse.nexus.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Each sound of Android has its own volume: media stays with the tool "volume"; calls, alarms, notifications and ring come here. No internet, no model. */
public final class Volumes implements Specialty {
    public interface Port {
        /** Level now, 0 to 100, or -1 when this tablet does not have this sound. */ int read(String which);
        /** Asks Android for the level. Empty when it accepted, or the reason. */ String write(String which, int percent);
    }
    private static final Map<String,String> NAMES = new LinkedHashMap<>();
    static { NAMES.put("notificacoes", "das notificações"); NAMES.put("alarme", "do alarme"); NAMES.put("chamada", "das chamadas"); NAMES.put("toque", "do toque"); NAMES.put("sistema", "dos sons do sistema"); }
    private static final String WHICH = "(notificac\\w+|avisos|alarmes?|despertador|chamadas?|ligac\\w+|toques?|campainha|sistema)",
        UP = "(?:aument\\w+|sub(?:a|ir)|sob(?:e|a)|levant\\w+)", DOWN = "(?:diminu\\w*|a?baix\\w+|abaix\\w+|reduz\\w*)", SET = "(?:coloc\\w+|coloqu\\w+|bot(?:a|e|ar)|ponha|poe|deix(?:a|e|ar)|ajust\\w+|mud(?:a|e|ar))", OFF = "(?:silenci\\w+|zer(?:a|e|ar)|tir(?:a|e|ar)|cal(?:a|e|ar)|mut\\w+)";
    private static final Pattern CHANGE = Pattern.compile("(" + UP + "|" + DOWN + "|" + SET + "|" + OFF + ") (?:um pouco |bem |mais )?(?:o )?(?:volume|som)(?: d[aoe]s?| de| para)? (?:as |os |a |o )?" + WHICH + "(?: (?:um pouco|bem|mais))?(?: (?:em|para|pra|ate|a|no|na) (?:o |a )?(\\d{1,3} ?%?|maximo|minimo|metade|zero|mudo))?"),
        ASK = Pattern.compile("(?:qual (?:e )?(?:o )?|quanto (?:esta|ta) (?:o )?|em quanto (?:esta|ta) o )?(?:volume|som) (?:d[aoe]s? )" + WHICH + "(?: agora)?");
    private final Port port; public Volumes(Port p) { port = p; }
    private static String which(String w) { return w.startsWith("notif") || w.equals("avisos") ? "notificacoes" : w.startsWith("alarm") || w.equals("despertador") ? "alarme" : w.startsWith("cham") || w.startsWith("liga") ? "chamada" : w.equals("sistema") ? "sistema" : "toque"; }

    @Override public Act read(String said, boolean whole) {
        String k = Text.key(Text.numbers(said)); Matcher m = CHANGE.matcher(k);
        if (m.matches()) { String verb = m.group(1), to = m.group(3) == null ? "" : m.group(3).replaceAll("[ %]", ""), level;
            if (to.matches("\\d+")) { if (Integer.parseInt(to) > 100) return new Act("?volume_de", "pergunta", "O volume vai de 0 a 100. Qual valor você quer?"); level = to; }
            else if (to.equals("maximo")) level = "100"; else if (to.equals("metade")) level = "50"; else if (!to.isEmpty()) level = "0"; else if (verb.matches(OFF)) level = "0"; else if (verb.matches(UP)) level = "+"; else if (verb.matches(DOWN)) level = "-"; else return new Act("?volume_de", "pergunta", "Em quanto deixo o volume " + NAMES.get(which(m.group(2))) + "? Diga um número de 0 a 100.");
            return new Act("volume_de", "qual", which(m.group(2)), "nivel", level); }
        m = ASK.matcher(k); return m.matches() ? new Act("volume_ver", "qual", which(m.group(1))) : null;
    }
    @Override public String[] tools() { return new String[]{
        "volume_de|Tablet|Ajusta o volume de chamadas, alarmes, notificações ou toque|Som|abaixe o volume do alarme; volume das notificações em 20%|qual,nivel|||nenhuma|muda só esse volume|1|nunca|o volume lido depois é o pedido|leitura|repete",
        "volume_ver|Tablet|Diz o volume de chamadas, alarmes, notificações ou toque|Som|qual o volume do alarme|qual|||nenhuma|nenhum|0|nunca|valor lido do Android|leitura|repete paralelo fala"}; }
    @Override public String run(Act a) {
        String w = a.arg("qual"), name = NAMES.get(w); if (name == null) return "SEM_DADOS: Só conheço o volume de notificações, alarme, chamada, toque e sistema."; int now = port.read(w); if (now < 0) return "SEM_DADOS: Este tablet não tem o volume " + name + ".";
        if (a.tool.equals("volume_ver")) return "O volume " + name + " está em " + now + "%."; String n = a.arg("nivel"); int to; try { to = n.equals("+") ? now + 20 : n.equals("-") ? now - 20 : Integer.parseInt(n); } catch (NumberFormatException e) { return "SEM_DADOS: Diga um volume de 0 a 100."; } to = Math.max(0, Math.min(100, to));
        String no = port.write(w, to); if (!no.isEmpty()) return "SEM_DADOS: " + no; int is = port.read(w); boolean moved = Math.abs(is - to) <= 15 || to > now && is > now || to < now && is < now;
        return moved ? "Volume " + name + " em " + is + "%." + (to == 0 && is > 0 ? " O Android não deixa baixar mais que isso." : "") : "SEM_DADOS: Pedi, mas o volume " + name + " continua em " + is + "%.";
    }
    @Override public boolean owns(Map<String,Object> g) { return false; } @Override public boolean solved(Map<String,Object> g) { return false; } @Override public String lesson(Map<String,Object> g) { return ""; } @Override public String study(Map<String,Object> g, String x) { return ""; }
}
