package com.aiuniverse.nexus.core;

/** Where the core keeps its memory. Text under a name; each write replaces the whole text at once. */
public interface Store {
    String read(String name);
    void write(String name, String text);

    /** Memory only, for tests and for trying a skill before it counts. */
    final class Ram implements Store {
        private final java.util.Map<String,String> m = new java.util.HashMap<>();
        public synchronized String read(String n) { return m.get(n); }
        public synchronized void write(String n, String t) { if (t == null) m.remove(n); else m.put(n, t); }
    }
}
