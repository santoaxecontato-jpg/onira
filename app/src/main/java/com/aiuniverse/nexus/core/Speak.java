package com.aiuniverse.nexus.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Turns raw data into short sentences without a model, and pure conversions the tablet needs. */
public final class Speak {
    private Speak() {}
    private static final String[] DAYS = {"segunda","terça","quarta","quinta","sexta","sábado","domingo"};

    /** The brightness bar of Android is not linear. Same curve as the system, so "40%" is the 40% the person sees on the bar. */
    public static int brightnessToRaw(int percent) { double v = Math.max(0, Math.min(100, percent)) / 100.0, r = v <= 0.5 ? v / 0.5 * (v / 0.5) : Math.exp((v - 0.55991073) / 0.17883277) + 0.28466892; return (int) Math.max(1, Math.min(255, Math.round(1 + 254 * Math.max(0, Math.min(12, r)) / 12))); }
    public static int brightnessToPercent(int raw) { double n = Math.max(0, Math.min(255, raw) - 1) / 254.0 * 12, v = n <= 1 ? Math.sqrt(n) * 0.5 : 0.17883277 * Math.log(n - 0.28466892) + 0.55991073; return (int) Math.max(0, Math.min(100, Math.round(v * 100))); }

    /** Day words of an agenda request → {from, to}. */
    public static String[] days(String d, LocalDate today) {
        d = Text.fold(d); if (d.matches("\\d{4}-\\d{2}-\\d{2}")) return new String[]{d, d};
        if (d.equals("amanha")) return new String[]{today.plusDays(1).toString(), today.plusDays(1).toString()}; if (d.equals("depois de amanha")) return new String[]{today.plusDays(2).toString(), today.plusDays(2).toString()};
        LocalDate mon = today.minusDays(today.getDayOfWeek().getValue() - 1); if (d.equals("semana")) return new String[]{today.toString(), mon.plusDays(6).toString()}; if (d.equals("proxima semana")) return new String[]{mon.plusDays(7).toString(), mon.plusDays(13).toString()};
        return new String[]{today.toString(), today.toString()};
    }
    static String day(LocalDate d, LocalDate today) { long k = d.toEpochDay() - today.toEpochDay(); return k == 0 ? "hoje" : k == 1 ? "amanhã" : DAYS[d.getDayOfWeek().getValue() - 1] + ", dia " + d.getDayOfMonth(); }
    /** Lines "2027-01-05 15:00 - Dentista" of the agenda tool. */
    public static String agenda(String raw, String from, String to, LocalDate today) {
        String when = from.equals(to) ? day(LocalDate.parse(from), today) : "nesse período"; if (raw.startsWith("Nenhum")) return "Você não tem compromissos " + (when.contains("dia ") ? "na " : "") + when + "."; StringBuilder b = new StringBuilder(); String last = ""; int n = 0;
        for (String l : raw.split("\n")) { if (!l.matches("\\d{4}-\\d{2}-\\d{2} .* - .*")) continue; String d = l.substring(0, 10), rest = l.substring(11); int at = rest.indexOf(" - "); if (!d.equals(last)) { String x = day(LocalDate.parse(d), today); b.append(b.length() == 0 ? "" : ". ").append(Character.toUpperCase(x.charAt(0))).append(x.substring(1)).append(": "); last = d; } else b.append("; "); String t = rest.substring(0, at); b.append(t.equals("dia inteiro") ? "o dia todo" : "às " + t.replace(":00", "h")).append(", ").append(rest.substring(at + 3)); n++; }
        return n == 0 ? raw : b.append('.').toString();
    }
    /** Open-Meteo reply of the weather tool. */
    public static String weather(String raw, boolean tomorrow) {
        int a = raw.indexOf("Agora: "), z = raw.indexOf(". Próximos dias: "); if (a < 0 || z < 0) return raw; Map<String,Object> now = Json.object(raw.substring(a + 7, z)), days = Json.object(raw.substring(z + 17, Math.max(z + 17, raw.lastIndexOf('}') + 1))); if (now == null || days == null) return raw;
        List<Object> hi = Json.list(days.get("temperature_2m_max")), lo = Json.list(days.get("temperature_2m_min")), rain = Json.list(days.get("precipitation_probability_max")); String city = raw.substring(0, a).replaceAll("[ .,]+$", ""); if (hi.size() < 2 || lo.size() < 2 || rain.size() < 2) return raw;
        return city + ": " + (tomorrow ? "amanhã" : r(now.get("temperature_2m")) + " graus agora, sensação de " + r(now.get("apparent_temperature")) + ". Hoje") + " entre " + r(lo.get(tomorrow ? 1 : 0)) + " e " + r(hi.get(tomorrow ? 1 : 0)) + ", " + r(rain.get(tomorrow ? 1 : 0)) + "% de chance de chuva.";
    }
    private static String r(Object o) { return o instanceof Number ? String.valueOf(Math.round(((Number) o).doubleValue())) : "?"; }

    /** Projects and tasks as the NEXUS screen keeps them: {"projetos":[{nome}],"tarefas":[{titulo,projeto,feita,prazo,prioridade}],"missoes":[{titulo,projeto,estado}],"em":"…"}. */
    public static String projects(String json, String see, LocalDate today) {
        Map<String,Object> o = json == null ? null : Json.object(json); if (o == null) return "Não consegui ler os projetos: a tela do NEXUS ainda não enviou os dados."; List<Map<String,Object>> open = new ArrayList<>(); for (Object t : Json.list(o.get("tarefas"))) { Map<String,Object> m = Json.map(t); if (!Boolean.TRUE.equals(m.get("feita"))) open.add(m); }
        if (see.equals("ativos")) { java.util.LinkedHashMap<String,Integer> by = new java.util.LinkedHashMap<>(); for (Map<String,Object> t : open) if (!Json.str(t.get("projeto")).isEmpty()) by.merge(Json.str(t.get("projeto")), 1, Integer::sum); List<String> run = new ArrayList<>(); for (Object x : Json.list(o.get("missoes"))) { Map<String,Object> m = Json.map(x); if (Json.str(m.get("estado")).matches("running|waiting|queued")) { run.add(Json.str(m.get("titulo"))); by.merge(Json.str(m.get("projeto")), 0, Integer::sum); } }
            if (by.isEmpty()) return "Nenhum projeto com tarefa aberta agora."; List<String> l = new ArrayList<>(); for (Map.Entry<String,Integer> e : by.entrySet()) l.add(e.getKey() + (e.getValue() == 0 ? "" : e.getValue() == 1 ? ", 1 tarefa aberta" : ", " + e.getValue() + " tarefas abertas")); return "Projetos ativos: " + String.join("; ", l) + "." + (run.isEmpty() ? "" : " Em andamento no computador: " + String.join("; ", run) + "."); }
        if (open.isEmpty()) return "Nenhuma tarefa pendente."; if (see.equals("prioridades")) open.sort((a, b) -> { int x = rank(a, today) - rank(b, today); return x != 0 ? x : due(a).compareTo(due(b)); }); List<String> l = new ArrayList<>(); for (Map<String,Object> t : open) { if (l.size() == 5) break; String d = Json.str(t.get("prazo")); l.add(Json.str(t.get("titulo")) + (d.matches("\\d{4}-\\d{2}-\\d{2}") ? LocalDate.parse(d).isBefore(today) ? " (atrasada)" : " (" + day(LocalDate.parse(d), today) + ")" : "")); }
        return (see.equals("prioridades") ? "Eu começaria por: " : open.size() + (open.size() == 1 ? " pendência: " : " pendências: ")) + String.join("; ", l) + (open.size() > l.size() ? "; e mais " + (open.size() - l.size()) : "") + ".";
    }
    private static String due(Map<String,Object> t) { String d = Json.str(t.get("prazo")); return d.isEmpty() ? "9999" : d; }
    private static int rank(Map<String,Object> t, LocalDate today) { String d = Json.str(t.get("prazo")); boolean late = d.matches("\\d{4}-\\d{2}-\\d{2}") && !LocalDate.parse(d).isAfter(today); return late ? 0 : Text.fold(Json.str(t.get("prioridade"))).startsWith("alta") ? 1 : d.isEmpty() ? 3 : 2; }
}
