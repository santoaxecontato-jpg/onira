package com.aiuniverse.nexus.core;

import java.util.Map;

/** A field of knowledge plugged into the same mind: it adds tools, phrases and things to learn. It has no planner, memory or model of its own. */
public interface Specialty {
    /** Contracts of its tools, in the format of {@link ToolBook}. */
    String[] tools();
    /** The action this sentence asks for, or null. {@code whole} is true for the complete request, false for one of its clauses. */
    Act read(String said, boolean whole);
    /** Looks at the whole request before the general rules; {@code ler} reads another sentence by them. Null for almost everything. */
    default Reading antes(String said, java.util.function.Function<String,Reading> ler) { return null; }
    /** Answer of one of its tools. Text starting with "SEM_DADOS: " means there was nothing to work with. */
    String run(Act a) throws Exception;

    /** Learning: is this queue item from this field? */
    boolean owns(Map<String,Object> gap);
    /** True when the item is already solved. */
    boolean solved(Map<String,Object> gap);
    /** What to ask the teacher. Never with the person's data. */
    String lesson(Map<String,Object> gap);
    /** Tests the teacher's answer and records it when it passes. Returns the report. */
    String study(Map<String,Object> gap, String answer);
}
