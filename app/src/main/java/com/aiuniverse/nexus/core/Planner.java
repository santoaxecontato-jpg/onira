package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Puts the actions in an order that works on the tablet and points out what is missing before anything runs. */
public final class Planner {
    private Planner() {}
    public static List<Act> plan(List<Act> in) {
        List<Act> a = new ArrayList<>(); Set<String> seen = new HashSet<>(); boolean ordered = false, sameCond = true;
        for (Act x : in) {
            Act y = x; if (x.tool.equals("painel") && !seen.add(x.key())) { if (!Text.fold(x.said).contains("compromisso")) continue; y = new Act("agenda_listar", "de", "hoje"); y.said = x.said; y.when = x.when; } // "abra a agenda … e mostre meus compromissos"
            else if (!x.tool.equals("painel") && !seen.add(x.key())) continue; // said twice, done once
            else if (x.tool.equals("painel")) seen.add(x.key());
            ordered |= x.after; a.add(y); if (!String.valueOf(y.when).equals(String.valueOf(in.get(0).when))) sameCond = false;
        }
        if (ordered || !sameCond) return a;
        // Once another app is in front, NEXUS is in the background: do what does not change the screen first.
        List<Act> quiet = new ArrayList<>(), screen = new ArrayList<>(), ai = new ArrayList<>();
        for (Act x : a) { ToolBook.Tool t = ToolBook.get(x.tool); (x.tool.equals(Act.AI) ? ai : t != null && t.screen ? screen : quiet).add(x); }
        quiet.addAll(screen); quiet.addAll(ai); return quiet;
    }
    /** Permissions this plan needs and the tablet has not given. */
    public static Set<String> missing(List<Act> plan, Env e) {
        Set<String> m = new java.util.LinkedHashSet<>(); for (Act a : plan) { ToolBook.Tool t = ToolBook.get(a.tool); if (t != null) for (String p : t.needs) if (!e.allowed(p)) m.add(p); } return m;
    }
}
