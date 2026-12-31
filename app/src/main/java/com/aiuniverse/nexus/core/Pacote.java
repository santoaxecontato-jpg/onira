package com.aiuniverse.nexus.core;

import java.util.Collection;

/** What a downloaded version has to prove before it is offered for installation. Android checks the signature again and has the last word. */
public final class Pacote {
    private Pacote() {}
    /** Why this file is not accepted, or "". Without a published SHA-256 there is nothing to compare, so it is refused. */
    public static String digest(String expected, String actual) {
        String e = expected == null ? "" : expected.trim().toLowerCase(java.util.Locale.ROOT); if (!e.matches("sha256:[0-9a-f]{64}")) return "a versão foi publicada sem o resumo que comprova o arquivo";
        return e.equals(actual) ? "" : "arquivo corrompido";
    }
    /** Whether the published version has to be fetched, given the installed one and the one already downloaded (0 = none). */
    public static boolean baixar(long instalado, long baixado, long publicado) { return publicado > Math.max(instalado, baixado); }
    /** @param mine signing certificates of the installed app @param theirs those of the file, with its history; empty when Android could not tell */
    public static String signature(Collection<String> mine, Collection<String> theirs) {
        if (mine.isEmpty() || theirs.isEmpty()) return ""; // the installer of Android refuses another signature anyway
        return theirs.containsAll(mine) ? "" : "o arquivo não tem a assinatura da OFOM";
    }
}
