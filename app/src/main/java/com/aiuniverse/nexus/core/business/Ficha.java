package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Companies written down by the person's own assistant and left in his private repository (empresas/cadastro.json): the company is created and only the empty
 *  answers of its DNA are filled. What is already there is never changed, and a company the person removed does not come back. */
public final class Ficha {
    private Ficha() {}
    /** @param feitas ids that already came once; the new ones are added. @return names of what was created or filled, or null when the file is not one. */
    public static List<String> trazer(Books books, String json, Set<String> feitas, LocalDate hoje) {
        Map<String,Object> m = Json.object(json); if (m == null || !"ofom-empresas-1".equals(m.get("formato"))) return null; List<String> out = new ArrayList<>(); String fonte = Json.str(m.get("fonte")).isEmpty() ? "cadastro" : Json.str(m.get("fonte"));
        for (Object o : Json.list(m.get("empresas"))) {
            Map<String,Object> e = Json.map(o); String nome = Json.str(e.get("nome")).trim(), id = Company.slug(nome); if (nome.length() < 2 || nome.length() > 40 || id.isEmpty()) continue;
            Company c = books.get(id); if (c == null) c = mesma(books, nome, Json.list(e.get("apelidos"))); if (c == null) { if (feitas.contains(id)) continue; c = books.add(nome); } if (c == null) continue; feitas.add(id); int n = 0;
            List<Object> known = c.list("apelidos"); for (Object a : Json.list(e.get("apelidos"))) { String x = Json.str(a).trim(); if (x.length() >= 3 && x.length() <= 40 && !known.contains(x) && !Text.key(x).equals(Text.key(c.name())) && !deOutra(books, c, x)) known.add(x); }
            for (Map.Entry<String,Object> f : Json.map(e.get("dna")).entrySet()) { Map<String,Object> v = Json.map(f.getValue()); String t = Json.str(v.get("valor")).trim(), s = Json.str(v.get("estado")); if (f.getKey().equals("nome") || !Dna.tem(f.getKey()) || t.isEmpty() || t.length() > 600 || !c.dna(f.getKey()).isEmpty()) continue; if (c.know(f.getKey(), t, Company.CERTAINTY.contains(s) ? s : "a validar", fonte, hoje)) n++; }
            books.save(c); if (n > 0) out.add(c.name() + " (" + n + ")");
        }
        return out;
    }
    /** The same company under another name the person already registered. */
    private static Company mesma(Books books, String nome, List<Object> apelidos) { for (Company c : books.all()) { String k = Text.key(c.name()); if (k.equals(Text.key(nome))) return c; for (Object a : apelidos) if (k.equals(Text.key(Json.str(a)))) return c; } return null; }
    private static boolean deOutra(Books books, Company c, String apelido) { String k = Text.key(apelido); for (Company o : books.all()) if (!o.id.equals(c.id)) { if (Text.key(o.name()).equals(k)) return true; for (Object a : o.list("apelidos")) if (Text.key(Json.str(a)).equals(k)) return true; } return false; }
}
