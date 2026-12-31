package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** ONIRA Business Exam: roda os casos de qa/academia/exame/*.tsv pela Academia e conta os acertos. O nome do arquivo é a área (Academia.arquivo).
 *  Colunas: id, pergunta, deve_conter (|), nao_pode_conter (|), tipo (normal|adversarial). "-" ou vazio = nada.
 *  Em deve_conter, "ROTA:area" confere só o roteamento e "NULO" exige que a Academia não tome o pedido. */
public final class Exame {
    public static final class Caso {
        public String arquivo, id, pergunta, tipo; final List<String> deve = new ArrayList<>(), nao = new ArrayList<>();
        public boolean ok; public String motivo = ""; public long micros;
        public boolean adversarial() { return tipo.equals("adversarial"); }
    }
    /** Resultado por arquivo, na ordem do nome. */
    public final Map<String, List<Caso>> casos = new TreeMap<>();
    /** Linhas que não puderam ser lidas. */
    public final List<String> erros = new ArrayList<>();

    private static void partes(String s, List<String> em) { for (String x : s.split("\\|")) { x = x.trim(); if (!x.isEmpty() && !x.equals("-")) em.add(x); } }
    private static String dobra(String s) { return Text.fold(Text.tidy(s)); }

    public static Exame rodar(Academia academia, Path pasta, LocalDate hoje) throws IOException {
        Exame e = new Exame();
        List<Path> arquivos = new ArrayList<>(); try (DirectoryStream<Path> d = Files.newDirectoryStream(pasta, "*.tsv")) { for (Path p : d) arquivos.add(p); }
        for (Path p : arquivos) {
            String nome = String.valueOf(p.getFileName()).replaceFirst("\\.tsv$", ""); List<Caso> l = new ArrayList<>(); int n = 0;
            for (String linha : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                n++; if (linha.isBlank() || linha.startsWith("#") || linha.startsWith("id\t")) continue;
                String[] x = linha.split("\t", -1);
                if (x.length != 5 || !x[4].trim().matches("normal|adversarial")) { e.erros.add(nome + ".tsv linha " + n + ": esperava 5 colunas e tipo normal|adversarial"); continue; }
                Caso c = new Caso(); c.arquivo = nome; c.id = x[0].trim(); c.pergunta = x[1].trim(); partes(x[2], c.deve); partes(x[3], c.nao); c.tipo = x[4].trim();
                if (c.deve.isEmpty() && c.nao.isEmpty()) { e.erros.add(nome + ".tsv linha " + n + ": caso sem nada a conferir"); continue; }
                corrigir(academia, c, hoje); l.add(c);
            }
            e.casos.put(nome, l);
        }
        return e;
    }
    private static void corrigir(Academia a, Caso c, LocalDate hoje) {
        long t0 = System.nanoTime(); Resposta r = a.responder(c.pergunta, a.contexto.apply(hoje)); c.micros = (System.nanoTime() - t0) / 1000;
        String texto = r == null ? "" : dobra(r.falar()); List<String> falta = new ArrayList<>();
        for (String d : c.deve) {
            if (d.equals("NULO")) { if (r != null) falta.add("a Academia tomou o pedido"); }
            else if (d.startsWith("ROTA:")) { String got = a.rotear(c.pergunta); if (!d.substring(5).equals(got)) falta.add("rota " + got + " em vez de " + d.substring(5)); }
            else if (!texto.contains(dobra(d))) falta.add(r == null ? "sem resposta" : "faltou \"" + d + "\"");
        }
        for (String d : c.nao) if (texto.contains(dobra(d))) falta.add("não podia conter \"" + d + "\"");
        c.ok = falta.isEmpty(); c.motivo = String.join(", ", falta);
    }
}
