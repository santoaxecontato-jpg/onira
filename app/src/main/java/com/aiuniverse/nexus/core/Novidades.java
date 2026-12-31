package com.aiuniverse.nexus.core;

import java.util.LinkedHashSet;
import java.util.Set;

/** Which notices of the agents were already announced by a notification. */
public final class Novidades {
    private Novidades() {}
    /** What to remember after a round. @param now ids read in this round @param incompleto some agent file could not be read */
    public static Set<String> avisadas(Set<String> before, Set<String> now, boolean incompleto) {
        Set<String> keep = new LinkedHashSet<>();
        if (incompleto) for (String id : before) if (keep.size() + now.size() < 400 && !now.contains(id)) keep.add(id);
        keep.addAll(now); return keep;
    }
}
