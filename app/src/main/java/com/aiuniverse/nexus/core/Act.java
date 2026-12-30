package com.aiuniverse.nexus.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** One thing to do: a tool of the {@link ToolBook} with its arguments, and the words that asked for it. */
public final class Act {
    /** Pseudo tool: a part only an external model can answer. */
    public static final String AI = "ia";
    public final String tool; public final LinkedHashMap<String,String> args = new LinkedHashMap<>();
    public String said = ""; public Cond when;
    /** Set when the person used order words ("primeiro", "depois"): the planner then keeps their order. */
    public boolean after;
    /** Said by the person to that very tool, so the tool does not ask again. Never set from a model's words. */
    public boolean direct;
    /** Learned skill behind this action, and what it will do in plain words. */
    public String skill = "", meaning = "";

    public Act(String tool, String... kv) { this.tool = tool; for (int i = 0; i + 1 < kv.length; i += 2) if (kv[i + 1] != null) args.put(kv[i], kv[i + 1]); }
    public Act(String tool, Map<String,String> a) { this.tool = tool; args.putAll(a); }
    public String arg(String k) { String v = args.get(k); return v == null ? "" : v; }
    public Act copy() { Act a = new Act(tool, args); a.said = said; a.when = when; a.after = after; a.direct = direct; a.skill = skill; a.meaning = meaning; return a; }
    /** Same tool, same arguments, same condition. */
    public String key() { return (when == null ? "" : when + " ") + tool + args; }
    @Override public String toString() { return (when == null ? "" : when + " ") + tool + args.toString().replace(", ", ","); }

    /** A fact of the tablet that decides whether a step runs. */
    public static final class Cond {
        public final String fact, op; public final int value; public final boolean not;
        public Cond(String fact, String op, int value, boolean not) { this.fact = fact; this.op = op; this.value = value; this.not = not; }
        public Cond negate() { return new Cond(fact, op, value, !not); }
        /** True, false, or null when the tablet cannot tell. */
        public Boolean test(Env e) {
            String v = e.probe(fact); if (v == null || v.isEmpty()) return null; boolean r;
            if (op.isEmpty()) r = "1".equals(v);
            else { int n; try { n = Integer.parseInt(v.trim()); } catch (NumberFormatException x) { return null; } r = op.equals("<") ? n < value : op.equals(">") ? n > value : n == value; }
            return not != r;
        }
        public String words() {
            if (fact.equals("bateria")) return "a bateria " + (not ? "não " : "") + "está " + (op.equals("<") ? "abaixo" : "acima") + " de " + value + "%";
            if (fact.equals("rede")) return not ? "o tablet está sem internet" : "o tablet está com internet";
            if (fact.equals("carregando")) return "o tablet " + (not ? "não " : "") + "está carregando";
            return fact + " " + op + " " + value;
        }
        @Override public String toString() { return "?" + (fact.equals("rede") ? not ? "sem_internet" : "com_internet" : (not ? "!" : "") + fact + op + (op.isEmpty() ? "" : value)); }
    }
}
