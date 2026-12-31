package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Speed of this version against the one before, measured on this tablet. Numbers only, never what was said.
 *  Pure rules: the history is one small JSON text, kept by whoever calls. It concludes only with enough measures. */
public final class Velocidade implements Specialty {
    public static final int AMOSTRA = 10, GUARDA = 200, VERSOES = 4;
    /** key, name the person reads, unit. "q" is frames per second times ten: the only one where more is better. */
    private static final String[][] ETAPAS = {
        {"voz", "Da sua fala até o texto", "ms"}, {"primeira", "Do texto até a primeira palavra", "ms"}, {"total", "Total, até eu começar a falar", "ms"},
        {"comando", "Comandos sem IA", "ms"}, {"abertura", "Abrir o aplicativo", "ms"}, {"quadros", "Quadros por segundo", "q"}};
    public enum Veredito { MELHOR, PIOR, IGUAL, FALTA, SEM_ANTES, ANTES_POUCO }
    /** One stage. {@code antes} is the version code compared with: 0 holds what was measured before versions were noted. */
    public static final class Linha {
        public String etapa, nome, unidade; public long antes = -1, p50Antes, p95Antes, p50Agora, p95Agora; public int nAntes, nAgora; public Veredito veredito; public String texto = "";
    }

    private static boolean known(String stage) { for (String[] e : ETAPAS) if (e[0].equals(stage)) return true; return false; }
    private static List<Map<String,Object>> versions(String history) {
        List<Map<String,Object>> out = new ArrayList<>(); Map<String,Object> all = history == null || history.isEmpty() ? null : Json.object(history); Object l = all == null ? null : all.get("versoes");
        if (l instanceof List) for (Object o : (List<?>) l) { Map<String,Object> v = Json.object(Json.write(o)); if (v != null && v.get("v") instanceof Number) out.add(v); } return out;
    }
    private static List<Object> list(Map<String,Object> version, String stage) { Object o = version == null ? null : version.get(stage); List<Object> out = new ArrayList<>(); if (o instanceof List) for (Object x : (List<?>) o) if (x instanceof Number) out.add(x); return out; }
    private static long[] values(Map<String,Object> version, String stage) { List<Object> l = list(version, stage); long[] v = new long[l.size()]; for (int i = 0; i < v.length; i++) v[i] = ((Number) l.get(i)).longValue(); return v; }
    private static long code(Map<String,Object> version) { return ((Number) version.get("v")).longValue(); }

    /** Adds one measure to a version. Keeps the last {@link #GUARDA} of each stage and the last {@link #VERSOES} versions. Returns the new history. */
    public static String add(String history, long version, String stage, long value) {
        List<Map<String,Object>> all = versions(history); if (!known(stage) || value < 0) return write(all);
        Map<String,Object> mine = null; for (Map<String,Object> v : all) if (code(v) == version) mine = v;
        if (mine == null) { mine = new LinkedHashMap<>(); mine.put("v", version); all.add(mine); while (all.size() > VERSOES) all.remove(0); }
        List<Object> l = list(mine, stage); l.add(value); while (l.size() > GUARDA) l.remove(0); mine.put(stage, l); return write(all);
    }
    private static String write(List<Map<String,Object>> all) { Map<String,Object> o = new LinkedHashMap<>(); o.put("versoes", all); return Json.write(o); }

    private static long median(long[] sorted) { int n = sorted.length; return n == 0 ? 0 : n % 2 == 1 ? sorted[n / 2] : Math.round((sorted[n / 2 - 1] + sorted[n / 2]) / 2.0); }
    private static long p95(long[] sorted) { return sorted.length == 0 ? 0 : sorted[Math.max(0, (int) Math.ceil(0.95 * sorted.length) - 1)]; }

    /** The current version against the newest earlier one that measured enough of each stage. */
    public static List<Linha> compare(String history, long current) {
        List<Map<String,Object>> all = versions(history), before = new ArrayList<>(); Map<String,Object> mine = null;
        for (Map<String,Object> v : all) if (code(v) == current) { mine = v; break; } else before.add(v);
        List<Linha> out = new ArrayList<>();
        for (String[] e : ETAPAS) {
            Linha l = new Linha(); l.etapa = e[0]; l.nome = e[1]; l.unidade = e[2]; Map<String,Object> old = null;
            for (int i = before.size() - 1; i >= 0 && old == null; i--) if (values(before.get(i), e[0]).length >= AMOSTRA) old = before.get(i);
            for (int i = before.size() - 1; i >= 0 && old == null; i--) if (values(before.get(i), e[0]).length > 0) old = before.get(i);
            long[] a = values(old, e[0]), b = values(mine, e[0]); Arrays.sort(a); Arrays.sort(b);
            l.nAntes = a.length; l.nAgora = b.length; if (old != null) l.antes = code(old); l.p50Antes = median(a); l.p95Antes = p95(a); l.p50Agora = median(b); l.p95Agora = p95(b);
            boolean more = e[2].equals("q");
            if (a.length == 0) { l.veredito = Veredito.SEM_ANTES; l.texto = "sem medida anterior para comparar" + (b.length < AMOSTRA ? "" : "; vai valer na próxima versão"); }
            else if (a.length < AMOSTRA) { l.veredito = Veredito.ANTES_POUCO; l.texto = "a versão anterior deixou só " + count(a.length) + "; não dá para comparar"; }
            else if (b.length < AMOSTRA) { l.veredito = Veredito.FALTA; l.texto = "ainda preciso de " + count(AMOSTRA - b.length); }
            else {
                // A difference smaller than one tenth, or too small to notice, is called the same.
                double margin = Math.max(l.p50Antes * 0.1, more ? 20 : e[0].equals("comando") ? 50 : 100), gain = more ? l.p50Agora - l.p50Antes : l.p50Antes - l.p50Agora;
                l.veredito = gain >= margin ? Veredito.MELHOR : -gain >= margin ? Veredito.PIOR : Veredito.IGUAL;
                l.texto = l.veredito == Veredito.IGUAL ? "parecida" : l.veredito == Veredito.MELHOR ? (more ? "mais fluida" : "mais rápida") : (more ? "menos fluida" : "mais lenta");
                if (!more && l.veredito != Veredito.PIOR && l.p95Agora > l.p95Antes * 1.25 && l.p95Agora - l.p95Antes >= margin) l.texto += ", mas o pior caso piorou";
            }
            out.add(l);
        }
        return out;
    }
    private static String count(int n) { return n == 1 ? "1 medida" : n + " medidas"; }
    private static String show(long v, String unit) {
        Locale br = Locale.forLanguageTag("pt-BR");
        if (unit.equals("q")) return String.format(br, "%.1f quadros por segundo", v / 10.0);
        return v >= 950 ? String.format(br, "%.1f s", v / 1000.0) : v + " ms";
    }
    private static String version(long code) { return code <= 0 ? "antes desta contagem" : "12.0." + code; }

    /** What is said: the answer first, then each stage, then what is still missing. */
    public static String say(String history, long current) {
        List<Linha> lines = compare(history, current); int better = 0, worse = 0, same = 0; StringBuilder done = new StringBuilder(), missing = new StringBuilder(), none = new StringBuilder();
        for (Linha l : lines) {
            String name = l.nome.toLowerCase(Locale.ROOT);
            if (l.veredito == Veredito.MELHOR) better++; else if (l.veredito == Veredito.PIOR) worse++; else if (l.veredito == Veredito.IGUAL) same++;
            if (l.veredito == Veredito.MELHOR || l.veredito == Veredito.PIOR || l.veredito == Veredito.IGUAL) done.append(" ").append(l.nome).append(": ").append(l.texto).append(", de ").append(show(l.p50Antes, l.unidade)).append(" para ").append(show(l.p50Agora, l.unidade)).append(l.antes <= 0 ? "" : " (contra a " + version(l.antes) + ")").append(".");
            else if (l.veredito == Veredito.FALTA) missing.append(missing.length() == 0 ? "" : "; ").append(AMOSTRA - l.nAgora).append(" de ").append(name);
            else none.append(none.length() == 0 ? "" : ", ").append(name);
        }
        String head = better + worse + same == 0 ? "Ainda não dá para dizer se fiquei mais rápida." : better > 0 && worse == 0 ? "Sim, no que já dá para comparar fiquei mais rápida." : worse > 0 && better == 0 ? "Não, no que já dá para comparar fiquei mais lenta." : better > 0 ? "Em parte: melhorei em umas etapas e piorei em outras." : "Estou parecida com antes.";
        StringBuilder b = new StringBuilder(head).append(done);
        if (missing.length() > 0) b.append(" Ainda preciso de medidas: ").append(missing).append(".");
        if (none.length() > 0) b.append(" Sem base anterior suficiente: ").append(none).append(".");
        return b.toString();
    }
    /** The table of the screen. */
    public static String table(String history, long current) {
        List<Object> rows = new ArrayList<>();
        for (Linha l : compare(history, current)) {
            Map<String,Object> m = new LinkedHashMap<>(); m.put("etapa", l.etapa); m.put("nome", l.nome); m.put("unidade", l.unidade); m.put("antes", l.nAntes == 0 ? "" : version(l.antes));
            m.put("n_antes", l.nAntes); m.put("p50_antes", l.p50Antes); m.put("p95_antes", l.p95Antes); m.put("n_agora", l.nAgora); m.put("p50_agora", l.p50Agora); m.put("p95_agora", l.p95Agora);
            m.put("veredito", l.veredito.name().toLowerCase(Locale.ROOT)); m.put("texto", l.texto); rows.add(m);
        }
        Map<String,Object> o = new LinkedHashMap<>(); o.put("versao", version(current)); o.put("minimo", AMOSTRA); o.put("linhas", rows); return Json.write(o);
    }

    /* ---- The tool ---- */
    private static final String[] TOOLS = {"comparar_velocidade|Sistema|Compara a velocidade desta versão com a anterior|Saúde|você ficou mais rápida?||||nenhuma|nenhum|0|nunca|medidas guardadas no tablet|leitura|repete fala"};
    private static final Pattern ASK = Pattern.compile(
        "(?:(?:voce|vc|[ao] fom|[ao] ofom|a onira|a oni) )?(?:agora )?(?:ficou|esta|ta) (?:mesmo )?(?:mais (?:rapida|rapido|lenta|lento|veloz|devagar))(?: (?:agora|do que antes|que antes|depois da atualizacao|do que (?:a )?versao anterior|que (?:a )?versao anterior|nessa versao|nesta versao))?"
        + "|(?:a )?(?:nova versao|versao nova|esta versao|essa versao) (?:e|esta|ta|ficou) mais (?:rapida|lenta)(?: (?:do )?que (?:a )?(?:anterior|outra))?"
        + "|(?:compar\\w+|medi\\w*|mostr\\w+) (?:a )?(?:sua |minha )?velocidade(?: (?:d[ao] (?:ofom|fom|onira)|das respostas))?(?: (?:com (?:a )?(?:versao anterior|de antes|anterior)|(?:de )?antes e (?:de )?depois(?: da atualizacao)?|(?:entre )?(?:as )?versoes))"
        + "|compar\\w+ (?:a )?(?:sua |minha )?velocidade(?: (?:d[ao] (?:ofom|fom|onira)|das respostas))?");
    private final Supplier<String> history; private final long current;
    public Velocidade(Supplier<String> history, long current) { this.history = history; this.current = current; }
    @Override public String[] tools() { return TOOLS; }
    @Override public Act read(String said, boolean whole) {
        String k = Text.key(said).replaceFirst("^(?:ei |oi |ok )?(?:fom|fon|ofom|oni|onira) ", "").replaceFirst("^(?:por favor|voce pode|pode) ", "");
        return k.length() < 200 && ASK.matcher(k).matches() ? new Act("comparar_velocidade") : null;
    }
    @Override public String run(Act a) { return say(history.get(), current); }
    @Override public boolean owns(Map<String,Object> g) { return false; }
    @Override public boolean solved(Map<String,Object> g) { return false; }
    @Override public String lesson(Map<String,Object> g) { return ""; }
    @Override public String study(Map<String,Object> g, String a) { return ""; }
}
