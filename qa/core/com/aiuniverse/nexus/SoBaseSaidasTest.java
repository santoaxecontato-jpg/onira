package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** The way out: what the lock of "só a minha base" covers, and a check that no new way out is written without it. */
public final class SoBaseSaidasTest {
    static void is(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    @SuppressWarnings("try")
    public static void main(String[] x) throws Exception {
        List<Path> src; try (Stream<Path> w = Files.walk(Paths.get("app/src/main/java"))) { src = w.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList()); }
        List<String> abertos = new ArrayList<>(); int n = 0;
        for (Path p : src) { String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8); if (!s.matches("(?s).*(?:\\.openConnection\\(|new Socket\\(|createSocket\\(|DatagramSocket|DownloadManager).*")) continue; n++; if (!s.contains("SoBase.")) abertos.add(p.getFileName().toString()); }
        is(n >= 4 && abertos.isEmpty(), "arquivo que abre conexão sem passar por SoBase: " + abertos);
        // Every way out that the core has, with the lock closed and then open.
        int[] rede = {0}, tentativas = {0};
        Pesquisa.Rede conta = (url, h, json) -> { rede[0]++; return new Pesquisa.Resposta(500, "", null); };
        Fallback f = new Fallback(Fallback.Historico.de("")); Fallback.Opcao o = new Fallback.Opcao("groq", "Groq", Catalogo.Classe.GRATIS, "texto");
        try (SoBase.Janela j = SoBase.fechar()) {
            new Pesquisa(conta, null, "", null).buscar(Pesquisa.pedido("preço do dólar hoje"), "chave", "chave");
            Fallback.Resultado<String> r = f.executar(new Fallback.Pedido("t", "texto", "responder"), Collections.singletonList(o), (op, adj) -> { tentativas[0]++; return "x"; });
            is(rede[0] == 0 && tentativas[0] == 0 && r.valor == null, "com a trava, pesquisa e Fallback não chamam ninguém");
            for (String t : new String[]{"ia", "claude_app", "claude_missao", "conselho", "pesquisar_web", "ler_pagina", "clima", "criar_imagem", "criar_video", "analisar_arquivo", "buscar_concorrentes"}) is(SoBase.externa(t.equals("ia") ? Act.AI : t), "ferramenta de fora: " + t);
            for (String t : new String[]{"volume", "brilho", "abrir_app", "fin_consulta", "manual", "conta", "agenda_listar"}) is(!SoBase.externa(t), "ferramenta própria: " + t);
            try { SoBase.exigir("teste"); is(false, "devia barrar"); } catch (SoBase.Bloqueado e) { is(e.getMessage().contains("só base"), "mensagem"); }
        }
        is(!SoBase.fechado(), "a trava abre ao fim do pedido");
        new Pesquisa(conta, null, "", null).buscar(Pesquisa.pedido("preço do dólar hoje"), "chave", "chave");
        f.executar(new Fallback.Pedido("t2", "texto", "responder"), Collections.singletonList(o), (op, adj) -> { tentativas[0]++; return "x"; });
        is(rede[0] > 0 && tentativas[0] == 1, "sem a trava, tudo como antes: " + rede[0] + " " + tentativas[0]);
        System.out.println("PASS só base: saídas (" + n + " arquivos que abrem conexão, todos com a trava)");
    }
}
