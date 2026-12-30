package com.aiuniverse.nexus.core;

import java.time.LocalDateTime;
import java.util.List;

/** Everything the core needs from the outside. The tablet, a test bench and, later, another system each give their own. */
public interface Env {
    LocalDateTime now();
    /** Names of the installed applications. */
    List<String> apps();
    /** Installed application that answers to this name, or null. */
    String app(String name);
    /** NEXUS panel that answers to this folded name, or null. */
    String panel(String foldedName);
    /** The instant commands NEXUS already had, for one clause. Null when it is not one of them. */
    Act known(String clause);

    /** Runs one tool and returns what the tool said. */
    String run(Act a) throws Exception;
    /** Reads a real state: brilho, volume, bateria, carregando, rede, app, conflito:…, evento:…. Null when it cannot be read. */
    String probe(String what);
    boolean allowed(String permission);
    boolean confirm(String text) throws InterruptedException;
    void progress(String text);
    /** Milliseconds clock used for receipts; tests move it by hand. */
    default long clock() { return System.nanoTime() / 1_000_000L; }
    default void pause(long ms) throws InterruptedException { Thread.sleep(ms); }
}
