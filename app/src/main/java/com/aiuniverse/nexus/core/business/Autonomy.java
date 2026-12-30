package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Being able to do something is not being allowed to. Five levels, and standing permissions with limit, end and record. */
public final class Autonomy {
    static final List<String> SENSITIVE = Arrays.asList("orcamento", "despesa", "preco", "publicar", "mensagem", "configuracao", "excluir", "compartilhar", "contratar", "financeiro");
    private Autonomy() {}
    /** Only from the person's own words or button. An open-ended permission is refused. */
    public static String grant(Company c, String action, String scope, double limit, int uses, LocalDate until, LocalDate today) { if (!SENSITIVE.contains(action)) return "Ação desconhecida."; if (until == null || until.isBefore(today) || until.isAfter(today.plusDays(90))) return "Diga até quando vale, em até 90 dias."; if (uses < 1 || uses > 100) return "Diga quantas vezes pode."; if (action.matches("orcamento|despesa|preco|financeiro|contratar") && !(limit > 0)) return "Diga o limite em valor."; if (action.matches("excluir|compartilhar|configuracao")) return "Isso eu pergunto sempre, uma por uma."; Map<String,Object> g = new LinkedHashMap<>(); g.put("acao", action); g.put("escopo", scope); g.put("limite", limit); g.put("usos", uses); g.put("ate", until.toString()); g.put("dada_em", today.toString()); c.part("permissoes").put(action + "|" + scope, g); return ""; }
    /** "" when allowed and recorded; otherwise why it must be asked. */
    public static String use(Company c, String action, String scope, double value, LocalDate today) { if (!SENSITIVE.contains(action)) return ""; Map<String,Object> g = Json.map(c.part("permissoes").get(action + "|" + scope)); String no = null; if (g.isEmpty()) no = "precisa da sua autorização"; else if (LocalDate.parse(Json.str(g.get("ate"))).isBefore(today)) no = "a autorização venceu"; else if (Json.num(g.get("usos")) < 1) no = "a autorização já foi usada"; else if (Calc.d(g.get("limite")) > 0 && !(value <= Calc.d(g.get("limite")))) no = "passa do limite autorizado"; if (no == null) g.put("usos", Json.num(g.get("usos")) - 1); Map<String,Object> r = new LinkedHashMap<>(); r.put("em", today.toString()); r.put("acao", action); r.put("escopo", scope); r.put("valor", value); r.put("resultado", no == null ? "permitida" : no); List<Object> l = c.list("registro_acoes"); l.add(r); while (l.size() > 300) l.remove(0); return no == null ? "" : no; }
    public static boolean revoke(Company c, String action, String scope) { return c.part("permissoes").remove(action + "|" + scope) != null; }
}
