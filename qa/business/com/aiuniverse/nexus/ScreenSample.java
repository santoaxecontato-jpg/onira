package com.aiuniverse.nexus;

import static com.aiuniverse.nexus.BusinessTest.*;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.business.*;
import java.util.*;

/** Panels and presentations of invented companies, for the screen test: java ScreenSample > onira-business/prototipo/telas-ficticias.json */
public class ScreenSample {
    public static void main(String[] x) {
        fresh(); Company a = BoardTest.full(new String[]{"Exemplo Velas", "Aurora", "11"}), e = BoardTest.full(new String[]{"Exemplo Cursos", "Bruma", "22"}); a.entity("produtos", "SAurora", m("estoque", 3.0)); z.books.add("Exemplo Vazio"); z.books.add("Exemplo Beleza");
        Map<String,Object> o = new LinkedHashMap<>(), p = new LinkedHashMap<>(), d = new LinkedHashMap<>(); o.put("aviso", "Dados inventados. Nenhum número aqui é real."); o.put("paineis", p); o.put("telas", d);
        for (String id : new String[]{a.id, e.id, "exemplovazio", "exemplobeleza"}) { Map<String,Object> q = Json.object(z.panel(id, m("periodo", "30d"))); q.put("conexoes", new ArrayList<>()); q.put("avisos", z.watch.settings()); q.put("notificar", true); p.put(id, q); for (String mo : id.equals(a.id) ? BoardTest.MODELS : new String[]{"executivo"}) for (String w : mo.equals("mensal") || mo.equals("financeiro") ? BoardTest.WHO : new String[]{"dono"}) d.put(id + "|" + mo + "|" + w, Json.object(z.deck(id, mo, w, m("periodo", "30d")))); }
        System.out.print(Json.write(o));
    }
}
