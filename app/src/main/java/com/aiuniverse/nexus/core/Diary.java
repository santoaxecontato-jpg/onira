package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads the tablet's own diary and says what probably happened when the screen went dark. Pure Java: what is certain and what is only a hypothesis are never mixed. */
public final class Diary {
    /** One line: time|kind|text|k=v;k=v */
    public static final class Line { public final long at; public final String kind, text; public final Map<String,Double> n = new HashMap<>(); public Line(long a, String k, String t) { at = a; kind = k; text = t; }
        double get(String k, double or) { Double d = n.get(k); return d == null ? or : d; } }
    public static final class Event { public final long at; public final String title, why, evidence; public final boolean sure, bad; Event(long a, String t, String w, String e, boolean s, boolean b) { at = a; title = t; why = w; evidence = e; sure = s; bad = b; } }
    /** How Android itself recorded the end of the app: reason code of ApplicationExitInfo. */
    public static final class Exit { public final long at; public final int reason; public final String text; public Exit(long a, int r, String t) { at = a; reason = r; text = t == null ? "" : t; } }

    public static String write(long at, String kind, String text, Map<String,Double> n) { StringBuilder b = new StringBuilder().append(at).append('|').append(clean(kind)).append('|').append(clean(text)).append('|'); if (n != null) for (Map.Entry<String,Double> e : n.entrySet()) b.append(e.getKey()).append('=').append(Math.round(e.getValue() * 10) / 10.0).append(';'); return b.toString(); }
    private static String clean(String s) { return s == null ? "" : s.replaceAll("[|\\r\\n]+", " ").trim(); }
    public static Line read(String s) { try { String[] p = s.split("\\|", 4); Line l = new Line(Long.parseLong(p[0]), p[1], p[2]); if (p.length > 3) for (String x : p[3].split(";")) { int i = x.indexOf('='); if (i > 0) l.n.put(x.substring(0, i), Double.parseDouble(x.substring(i + 1))); } return l; } catch (RuntimeException e) { return null; } }
    public static List<Line> readAll(List<String> raw) { List<Line> out = new ArrayList<>(); for (String s : raw) { Line l = read(s); if (l != null) out.add(l); } return out; }

    private static String state(Line s) { if (s == null) return "sem medição por perto"; List<String> p = new ArrayList<>(); if (s.n.containsKey("bat")) p.add("bateria " + Math.round(s.get("bat", 0)) + "%" + (s.get("carga", 0) > 0 ? " carregando" : "")); if (s.n.containsKey("temp")) p.add(String.format(java.util.Locale.ROOT, "%.1f", s.get("temp", 0)).replace('.', ',') + " °C"); if (s.n.containsKey("livre")) p.add(Math.round(s.get("livre", 0)) + " MB livres"); if (s.get("calor", 0) > 0) p.add("alerta de calor nível " + Math.round(s.get("calor", 0))); return "Última medição: " + String.join(", ", p); }

    public static List<Event> explain(List<Line> all, List<Exit> exits) {
        List<Event> out = new ArrayList<>(); Line sample = null; boolean front = false;
        for (int i = 0; i < all.size(); i++) {
            Line l = all.get(i); switch (l.kind) {
                case "amostra": sample = l; break; case "frente": front = true; break; case "fundo": front = false; break;
                case "tela_apagou": {
                    double idle = l.get("parado", -1), limit = l.get("limite", -1); boolean held = l.get("presa", 0) > 0; String had = state(sample) + (idle >= 0 ? ". Último toque " + span(idle) + " antes" : "") + (limit > 0 ? ". O Android apaga após " + span(limit) + " sem uso" : "") + ".";
                    if (sample != null && sample.get("bat", 100) <= 3 && sample.get("carga", 0) == 0) { out.add(new Event(l.at, "Tela apagou com a bateria no fim", "Economia extrema do Android.", had, false, true)); break; }
                    if (l.get("calor", 0) >= 3 || sample != null && sample.get("calor", 0) >= 3) { out.add(new Event(l.at, "Tela apagou com o tablet muito quente", "Proteção térmica do Android.", had, false, true)); break; }
                    if (!held && limit > 0 && idle >= 0 && Math.abs(idle - limit) <= Math.max(12, limit * .1)) { out.add(new Event(l.at, "Tela apagou por falta de uso", "Suspensão normal do Android.", had, true, false)); break; }
                    if (held) out.add(new Event(l.at, "Tela apagou com a ONIRA segurando a tela ativa", "Só o botão lateral, a capa magnética ou o próprio sistema fazem isso. O Android não informa qual deles.", had, false, false));
                    else out.add(new Event(l.at, "Tela apagada", front ? "Provável botão lateral ou capa: o tempo sem uso não bate com o limite do Android." : "Fora da ONIRA. Provável botão lateral.", had, false, false)); break; }
                case "desenho": out.add(new Event(l.at, "O motor que desenha a interface parou", l.text.contains("mem") ? "O Android encerrou para liberar memória. A tela some por instantes e volta sozinha." : "Falha interna do motor de páginas do Android. A interface foi reaberta.", state(sample) + ".", true, true)); break;
                case "webgl": out.add(new Event(l.at, "A placa de vídeo reiniciou o desenho do símbolo", "O contexto gráfico foi perdido e refeito.", state(sample) + ".", true, true)); break;
                case "calor": if (l.text.matches("[3-9]")) out.add(new Event(l.at, "Aviso de calor do Android", "Nível " + l.text + " de 6.", state(sample) + ".", true, true)); break;
                case "ligou": { // the tablet itself was started again
                    boolean told = false; for (int k = i - 1; k >= 0 && k >= i - 4; k--) if (all.get(k).kind.equals("desligando")) told = true; long gap = sample == null ? -1 : l.at - sample.at;
                    if (told) out.add(new Event(l.at, "O tablet foi desligado ou reiniciado", "Desligamento pedido por alguém ou por uma atualização; o Android avisou antes.", state(sample) + ".", true, false));
                    else { double bat = sample == null ? 100 : sample.get("bat", 100), temp = sample == null ? 0 : sample.get("temp", 0); String why = bat <= 6 ? "Hipótese mais provável: a bateria acabou." : temp >= 47 ? "Hipótese mais provável: proteção por calor." : "Hipóteses: travamento do sistema, botão segurado por vários segundos ou falha de energia. Se repetir com bateria cheia e tablet frio, é caso para assistência."; out.add(new Event(l.at, "O tablet desligou sem aviso", why, state(sample) + (gap > 0 ? ", " + span(gap / 1000.0) + " antes de ligar de novo" : "") + ".", false, true)); } break; }
                default: }
        }
        for (Exit e : exits) { String[] r = reason(e.reason); if (r == null) continue; Line near = null; for (Line l : all) if (l.kind.equals("amostra") && l.at <= e.at) near = l; out.add(new Event(e.at, r[0], r[1], (e.text.isEmpty() ? "" : "Registro do Android: " + e.text + ". ") + state(near) + ".", true, !r[2].isEmpty())); }
        out.sort((a, b) -> Long.compare(b.at, a.at)); return out;
    }
    /** title, meaning, mark when it is a problem. Ends that are part of normal life return null. */
    static String[] reason(int r) { switch (r) {
        case 2: return new String[]{"A ONIRA foi encerrada pelo sistema", "Um sinal do Android encerrou o aplicativo; costuma ser falta de memória.", "!"}; case 3: return new String[]{"A ONIRA foi encerrada por falta de memória", "O Android precisou da memória para outro aplicativo.", "!"};
        case 4: return new String[]{"A ONIRA falhou", "Erro no próprio aplicativo.", "!"}; case 5: return new String[]{"A ONIRA falhou em uma parte interna", "Erro em biblioteca nativa, como vídeo ou voz.", "!"}; case 6: return new String[]{"A ONIRA parou de responder", "Ficou travada e o Android fechou.", "!"}; case 7: return new String[]{"A ONIRA não conseguiu iniciar", "Falha ao abrir.", "!"};
        case 9: return new String[]{"A ONIRA foi encerrada por uso excessivo de recursos", "O Android limitou o aplicativo.", "!"}; case 12: return new String[]{"A ONIRA foi encerrada junto com outra parte do Android", "Um componente de que ela depende parou, como o motor de páginas.", "!"}; default: return null; } }
    public static String span(double s) { return s < 90 ? Math.round(s) + " s" : s < 5400 ? Math.round(s / 60) + " min" : Math.round(s / 3600) + " h"; }
    /** What is said aloud: the problems first, and never a cause that was not proved. */
    public static String speak(List<Event> l, long now) {
        Event worst = null; int bad = 0, normal = 0; for (Event e : l) { if (now - e.at > 3 * 86_400_000L) continue; if (e.bad) { bad++; if (worst == null) worst = e; } else normal++; }
        if (worst != null) return "Nos últimos três dias encontrei " + (bad == 1 ? "um problema" : bad + " problemas") + ". O mais recente foi " + span((now - worst.at) / 1000.0) + " atrás: " + low(worst.title) + ". " + (worst.sure ? "Causa registrada: " : "Ainda não é certeza. ") + worst.why; 
        if (normal > 0) { Event e = l.get(0); return "Não encontrei falha nos últimos três dias. A última vez que a tela apagou foi " + span((now - e.at) / 1000.0) + " atrás. " + e.why; } return "Ainda não registrei nenhum apagão. Quando acontecer, me pergunte de novo, que eu leio o diário do tablet."; }
    private static String low(String s) { return s.startsWith("A ONIRA") ? "a" + s.substring(1) : s.substring(0, 1).toLowerCase(java.util.Locale.ROOT) + s.substring(1); }
}
