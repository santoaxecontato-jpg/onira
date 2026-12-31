package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "O que eu anotei sobre velas?": what ONIRA saved with "anote que…", read back without a model.
 *  The notes live on the screen; they arrive with each request ({@link Core#notes}) and are kept only in memory.
 *  Before the first list arrives nothing here answers, so the request goes on as it always did. */
public final class Anotacoes implements Specialty {
    private volatile List<String> notes;
    /** Lines as the screen sends them: "- título: texto". Null or never set: unknown. */
    void set(String text) { if (text == null) return; List<String> l = new ArrayList<>(); for (String x : text.split("\n")) { String t = x.replaceFirst("^\\s*-\\s*", "").replaceFirst("^(?:Lembrete|Nota|Anotação|Anotacao):\\s*", "").trim(); if (!t.isEmpty() && l.size() < 60) l.add(t.length() > 400 ? t.substring(0, 400) + "…" : t); } notes = l; }
    boolean known() { return notes != null; }

    private static final Pattern ALL = Pattern.compile("^(?:(?:quais (?:sao )?|me (?:diga|diz|fala|fale|leia|le) |le(?:ia)? |ver |mostr\\w+ )?(?:as |minhas |as minhas )?anotacoes(?: (?:que (?:eu )?(?:fiz|tenho)|guardadas))?|(?:o que|que coisas?) (?:eu )?(?:anotei|guardei|te pedi (?:pra|para) (?:anotar|guardar|lembrar)|pedi (?:pra|para) (?:voce )?(?:anotar|guardar|lembrar))|o que (?:voce|vc) (?:anotou|guardou)(?: pra mim| para mim)?)$"),
        ABOUT = Pattern.compile("^(?:(?:o que|que coisas?) (?:eu )?(?:anotei|guardei|salvei)|o que (?:voce |vc )?(?:anotou|guardou|tem anotado|tem guardado)|(?:quais (?:sao )?|me (?:diga|leia) )?(?:as |minhas )?anotacoes|o que (?:eu )?(?:te )?(?:disse|falei|pedi (?:pra|para) (?:anotar|guardar))) (?:sobre|de|do|da|dos|das|com|a respeito d[eoa]s?) (?:o |a |os |as )?(.{2,60})$"),
        WHICH = Pattern.compile("^(?:qual (?:e|era|foi) |quais (?:sao|eram) )(?:a |o |as |os )?(.{2,60}?) (?:que )?(?:eu )?(?:guardei|anotei|salvei|te (?:disse|falei|passei|pedi (?:pra|para) (?:anotar|guardar)))$");

    @Override public String[] tools() { return new String[]{"anotacoes|NEXUS|Lê o que você pediu para anotar|Memória|o que eu anotei; o que eu anotei sobre velas|sobre?|||nenhuma|nenhum|0|nunca|as anotações que chegaram da tela agora|leitura|repete paralelo fala"}; }
    @Override public Act read(String said, boolean whole) {
        if (!whole || notes == null) return null; String k = Text.key(said); if (k.length() < 8 || k.length() > 120) return null; Matcher m;
        if (ALL.matcher(k).matches()) return new Act("anotacoes");
        if ((m = ABOUT.matcher(k)).matches() || (m = WHICH.matcher(k)).matches()) return new Act("anotacoes", "sobre", m.group(1));
        return null;
    }
    @Override public String run(Act a) {
        List<String> l = notes; if (l == null) return "SEM_DADOS: As anotações não chegaram da tela. Abra a Memória e pergunte de novo.";
        String about = a.arg("sobre"); if (l.isEmpty()) return "SEM_DADOS: Você ainda não pediu para eu anotar nada.";
        if (about.isEmpty()) { List<String> s = l.subList(0, Math.min(5, l.size())); return (l.size() == 1 ? "Tenho uma anotação: " : "Tenho " + l.size() + " anotações" + (l.size() > 5 ? ". As 5 mais recentes: " : ": ")) + String.join("; ", s) + "."; }
        List<String> hit = match(l, about); if (hit.isEmpty()) return "SEM_DADOS: Não achei nada anotado sobre " + about + ".";
        return (hit.size() == 1 ? "Anotei: " : "Achei " + hit.size() + ": ") + String.join("; ", hit.subList(0, Math.min(3, hit.size()))) + ".";
    }
    /** Notes that hold every strong word of the subject (roots, so "velas" finds "vela"). */
    static List<String> match(List<String> l, String about) {
        Set<String> want = new HashSet<>(); for (String w : Text.key(about).split(" ")) if (w.length() > 2 && !w.matches("que|uma|umas|uns|para|pra|com|dos|das|meu|minha|meus|minhas|sobre|cliente|coisa")) want.add(Manual.root(w));
        if (want.isEmpty()) for (String w : Text.key(about).split(" ")) if (w.length() > 2) want.add(Manual.root(w));
        List<String> o = new ArrayList<>(); for (String n : l) { Set<String> has = new HashSet<>(); for (String w : Text.key(n).split(" ")) has.add(Manual.root(w)); if (has.containsAll(want)) o.add(n); } return o;
    }
    @Override public boolean owns(Map<String,Object> gap) { return false; }
    @Override public boolean solved(Map<String,Object> gap) { return false; }
    @Override public String lesson(Map<String,Object> gap) { return ""; }
    @Override public String study(Map<String,Object> gap, String answer) { return ""; }
}
