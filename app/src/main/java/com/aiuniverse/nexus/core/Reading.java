package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the interpreter understood. */
public final class Reading {
    public final List<Act> acts = new ArrayList<>();
    /** The request goes whole to a model: nothing here may run by halves. */ public boolean toAi;
    /** Clauses nobody recognised, for the evolution queue. */ public final List<String> unknown = new ArrayList<>();
    /** Something essential is missing: ask this instead of guessing. */ public String question = "";
    /** Words corrected before reading, original → used. The original request is never changed. */ public final Map<String,String> fixed = new LinkedHashMap<>();
    /** The person is teaching a routine: name and what it does. */ public String teach = "", teachBody = "";
    /** Name of the routine that answered, if any. */ public String routine = "";
    /** Skill (learned pattern) that made the reading possible, if any. */ public String skill = "";
    public String original = ""; public long micros;
    public boolean operational() { return !acts.isEmpty() && !toAi; }
    @Override public String toString() {
        if (!question.isEmpty()) return "PERGUNTA"; if (!teach.isEmpty()) return "ENSINAR{" + teach + "}"; if (toAi || acts.isEmpty()) return "IA";
        StringBuilder b = new StringBuilder(); for (Act a : acts) { if (b.length() > 0) b.append(" ; "); b.append(a); } return b.toString();
    }
}
