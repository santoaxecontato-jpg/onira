package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What ONI says for "relatório do dia" and "dicas de melhorias". Pure text work over files the agents already sent: no model, no cost. */
public final class Briefing {
    private Briefing() {}
    /** One utterance of the tablet's voice. */
    static final int MAX = 3300;

    /* ---- Report of the day ---- */
    public static String report(Map<String,Object> panel) {
        if (panel == null) return "Ainda não recebi os dados dos agentes. Confira a internet e a chave do GitHub em Ajustes, Atualização, e peça de novo.";
        StringBuilder b = new StringBuilder("Relatório do dia. Dados de ").append(when(panel)).append(". ");
        List<Map<String,Object>> mail = new ArrayList<>(), rest = new ArrayList<>();
        for (Object o : Json.list(panel.get("notifications"))) { Map<String,Object> x = Json.map(o); (isMail(x) ? mail : rest).add(x); }
        for (Object o : Json.list(panel.get("emails"))) mail.add(Json.map(o));
        for (String k : new String[]{"actions", "costs"}) for (Object o : Json.list(panel.get(k))) rest.add(Json.map(o));
        mail = distinct(mail, new ArrayList<>()); rest = distinct(rest, mail);
        mail.sort((x, y) -> weight(x) - weight(y)); rest.sort((x, y) -> weight(x) - weight(y));
        int urgent = 0; for (Map<String,Object> x : mail) if (weight(x) == 0) urgent++; for (Map<String,Object> x : rest) if (weight(x) == 0) urgent++;
        b.append(urgent == 0 ? "Nada marcado como urgente. " : urgent == 1 ? "Atenção: um assunto urgente. " : "Atenção: " + urgent + " assuntos urgentes. ");
        String money = money(panel); int room = MAX - money.length() - 160, half = b.length() + (room - b.length()) * 3 / 5;
        b.append(section("E-mails", "Nenhum e-mail importante. ", mail, half - b.length()));
        String own = Json.str(panel.get("avisos")); b.append(section("Avisos dos agentes", silence(own), rest, room - b.length())); if (!rest.isEmpty() && own.equals("erro")) b.append("Não consegui ler a pasta de avisos dos agentes agora; pode haver mais. ");
        return b.append(money).toString().replaceAll("\\s+", " ").trim();
    }
    /** Nothing to read is only "no news" when the place where the agents write was really read. @param own "ok", "ausente" (nobody wrote there yet), "erro" or empty when unknown. */
    public static String silence(String own) { return own.equals("ausente") ? "Os agentes ainda não enviaram avisos para o tablet: a pasta deles no painel não existe. Isso não quer dizer que está tudo certo. " : own.equals("erro") ? "Não consegui ler os avisos dos agentes agora, então pode haver aviso que eu não vi. " : "Nenhum aviso novo dos agentes. "; }
    private static boolean isMail(Map<String,Object> x) { return Text.fold(Json.str(x.get("source"))).matches(".*(?:e-?mail|gmail).*"); }
    /** 0 urgent · 1 somebody waits or something is wrong · 2 normal · 3 nothing to do. */
    static int weight(Map<String,Object> x) {
        String t = Text.fold(Json.str(x.get("title"))), all = t + " " + Text.fold(Json.str(x.get("text")));
        all = all.replaceAll("\\bnenhum\\w* \\w+", ""); if (all.matches(".*\\bnada a fazer\\b.*")) return 3;
        if (t.matches(".*\\b(?:urgente|expirou|expirad\\w+|vence hoje|bloque\\w+|suspens\\w+|fora do ar)\\b.*")) return 0;
        return all.matches(".*\\b(?:espera|esperando|aguard\\w+|resposta|falhou|falha|erro|cliente|pedido|proposta|suspeit\\w+|ca[ií]ram|divida)\\b.*") ? 1 : 2;
    }
    private static String section(String name, String none, List<Map<String,Object>> list, int room) {
        List<Map<String,Object>> say = new ArrayList<>(); int calm = 0; for (Map<String,Object> x : list) if (weight(x) == 3) calm++; else say.add(x);
        StringBuilder b = new StringBuilder(); int n = 0;
        for (Map<String,Object> x : say) { String s = sentence(Json.str(x.get("title"))) + clip(Json.str(x.get("text")), 210) + " "; if (b.length() + s.length() > room - 90) break; b.append(s); n++; }
        String head = say.isEmpty() ? none : name + ": " + (say.size() == 1 ? "um para você saber. " : say.size() + " para você saber. ");
        if (n < say.size()) b.append("Os outros ").append(say.size() - n).append(" estão no Painel. ");
        if (calm > 0) b.append(calm == 1 ? "Mais um só informativo, sem nada a fazer. " : "Mais " + calm + " só informativos, sem nada a fazer. ");
        return head + b;
    }
    /** The same fact often comes from two agents with other words: the first one stays. */
    private static List<Map<String,Object>> distinct(List<Map<String,Object>> in, List<Map<String,Object>> had) {
        List<Map<String,Object>> out = new ArrayList<>(); for (Map<String,Object> x : in) { if (Json.str(x.get("title")).trim().isEmpty()) continue; boolean twin = false; for (Map<String,Object> y : had) if (same(x, y)) twin = true; for (Map<String,Object> y : out) if (same(x, y)) twin = true; if (!twin) out.add(x); } return out;
    }
    static boolean same(Map<String,Object> x, Map<String,Object> y) {
        Set<String> a = words(Json.str(x.get("title"))), b = words(Json.str(y.get("title"))); if (a.isEmpty() || b.isEmpty()) return false; int k = 0; for (String w : a) if (b.contains(w)) k++;
        int small = Math.min(a.size(), b.size()); return small < 3 ? k == small && a.size() == b.size() : k >= 3 && k * 10 >= small * 6;
    }
    private static Set<String> words(String s) { Set<String> o = new HashSet<>(Arrays.asList(Text.fold(s).replaceAll("[^a-z0-9 ]", " ").trim().split("\\s+"))); o.removeIf(w -> w.length() < 4 || w.matches("urgente|para|loja|email|emails|gmail|santo")); return o; }

    private static String money(Map<String,Object> panel) {
        Map<String,Object> m = Json.map(panel.get("metrics")); StringBuilder b = new StringBuilder(); double[] w = week(panel);
        if (m.get("sales_today") instanceof Number) b.append("Vendas vindas dos anúncios hoje: ").append(reais(dbl(m.get("sales_today")))).append(". ");
        if (w[2] > 0) b.append("Nos últimos 7 dias: ").append(reais(w[0])).append(w[1] > 0 ? ", contra " + reais(w[1]) + " nos 7 dias anteriores. " : ". ");
        return b.toString();
    }

    /* ---- Tips ---- */
    /** @param about "santoaxe", "santodrop", "onira" or empty for all. @param turn goes up at every request, so the tips change. */
    public static String tips(Map<String,Object> file, Map<String,Object> panel, String about, int turn) {
        List<Object> all = file == null ? new ArrayList<>() : Json.list(file.get("empresas")); List<Map<String,Object>> pick = new ArrayList<>();
        for (Object o : all) { Map<String,Object> e = Json.map(o); if (about.isEmpty() || about.equals(Json.str(e.get("id")))) pick.add(e); }
        if (pick.isEmpty()) { String now = numbers(panel, about); return "Ainda não recebi a análise das empresas feita pelo Claude. " + (now.isEmpty() ? "Tente de novo com internet." : "Pelos números de agora: " + now); }
        StringBuilder b = new StringBuilder("Dicas de melhorias. Análise de ").append(when(file)).append(". "); int each = pick.size() == 1 ? 3 : 2, room = (MAX - b.length() - 60) / pick.size();
        for (Map<String,Object> e : pick) {
            StringBuilder s = new StringBuilder(sentence(Json.str(e.get("nome")))).append(clip(Json.str(e.get("estagio")), 330)).append(' ').append(numbers(panel, Json.str(e.get("id"))));
            List<Object> t = Json.list(e.get("dicas")); int size = t.size();
            for (int i = 0; i < Math.min(each, size); i++) { Map<String,Object> d = Json.map(t.get((int) (((long) turn * each + i) % size))); String x = (i == 0 ? "Primeira dica: " : i == 1 ? "Segunda: " : "Terceira: ") + sentence(Json.str(d.get("titulo"))) + clip(Json.str(d.get("texto")), 330) + " "; if (s.length() + x.length() > room) break; s.append(x); }
            b.append(s);
        }
        return b.append("Peça de novo para ouvir outras.").toString().replaceAll("\\s+", " ").trim();
    }
    /** Facts read from the panel at this moment, so the advice is never only the analysis of another day. */
    static String numbers(Map<String,Object> panel, String id) {
        if (panel == null || id.equals("onira")) return ""; StringBuilder b = new StringBuilder(); double[] w = week(panel);
        if (!id.equals("santodrop") && w[2] > 0) { b.append("Os anúncios trouxeram ").append(reais(w[0])).append(" em vendas nos últimos 7 dias"); if (w[1] > 0) { long p = Math.round((w[0] - w[1]) / w[1] * 100); b.append(p == 0 ? ", igual à semana anterior" : ", " + Math.abs(p) + "% " + (p > 0 ? "acima" : "abaixo") + " da semana anterior"); } b.append(". "); }
        for (Object o : Json.list(panel.get("campaigns"))) { Map<String,Object> c = Json.map(o); boolean drop = Text.fold(Json.str(c.get("name"))).contains("drop"); if (!id.isEmpty() && drop != id.equals("santodrop")) continue; double spend = dbl(c.get("spend")); if (spend <= 0) continue; long buys = Math.round(dbl(c.get("results")));
            b.append("A campanha ").append(spoken(Json.str(c.get("name"))).replaceFirst("(?i)^campanha ", "")).append(" gastou ").append(reais(spend)).append(" em 7 dias e ").append(buys == 0 ? "não registrou compra. " : "registrou " + buys + (buys == 1 ? " compra" : " compras") + (c.get("roas") instanceof Number ? ", com retorno de " + reais(dbl(c.get("roas"))) + " por real investido. " : ". ")); }
        return b.toString();
    }

    /* ---- Small helpers ---- */
    private static double dbl(Object o) { return o instanceof Number ? ((Number) o).doubleValue() : 0; }
    /** Last 7 days, the 7 before, and how many days there are. */
    private static double[] week(Map<String,Object> panel) { List<Object> s = Json.list(panel.get("sales")); double a = 0, b = 0; int n = s.size(); for (int i = 0; i < n; i++) { double v = dbl(Json.map(s.get(i)).get("value")); if (i >= n - 7) a += v; else if (i >= n - 14) b += v; } return new double[]{a, b, n}; }
    static String reais(double v) { long c = Math.round(v * 100); if (c == 0) return "zero reais"; String s = String.valueOf(c / 100) + (c / 100 == 1 ? " real" : " reais"); if (c % 100 != 0) s = c < 100 ? c + " centavos" : s + " e " + c % 100 + (c % 100 == 1 ? " centavo" : " centavos"); return s; }
    private static String when(Map<String,Object> m) { String s = Json.str(m.get("updated_at")).replaceAll("\\s*\\(.*", ""); java.util.regex.Matcher t = java.util.regex.Pattern.compile("(\\d{1,2})/(\\d{1,2})(?:/\\d{4})?(?:,? (\\d{1,2}):(\\d{2}))?.*").matcher(s); if (!t.matches()) return s.isEmpty() ? "data desconhecida" : s;
        String[] mo = {"janeiro","fevereiro","março","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro"}; int k = Integer.parseInt(t.group(2)); if (k < 1 || k > 12) return s; return Integer.parseInt(t.group(1)) + " de " + mo[k - 1] + (t.group(3) == null ? "" : ", às " + Integer.parseInt(t.group(3)) + "h" + (t.group(4).equals("00") ? "" : t.group(4))); }
    /** Links, symbols and capital campaign names are awful to hear. */
    private static String spoken(String s) { s = s.replaceAll("https?://\\S+", "").replaceAll("[*_#`|•→<>]+", " ").replace(" - ", ", ").replaceAll("\\s+", " ").trim(); return s.equals(s.toUpperCase(Locale.ROOT)) && s.length() > 5 ? s.toLowerCase(Locale.ROOT) : s; }
    private static String sentence(String s) { s = spoken(s); return s.isEmpty() ? "" : s.matches(".*[.!?…]") ? s + " " : s + ". "; }
    /** Whole sentences up to the limit; a first sentence longer than that is cut at a word. */
    static String clip(String s, int max) { s = spoken(s); if (s.length() <= max) return s; int end = -1; for (int i = 0; i < max; i++) if (".!?".indexOf(s.charAt(i)) >= 0 && i + 1 < s.length() && s.charAt(i + 1) == ' ' && i > 25) end = i + 1; if (end > 0) return s.substring(0, end); int w = s.lastIndexOf(' ', max - 1); return s.substring(0, w > 0 ? w : max).replaceAll("[,;:]$", "") + "."; }
}
