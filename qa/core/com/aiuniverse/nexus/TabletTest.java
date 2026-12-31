package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.util.*;

/** Actions of the tablet in many ways of speaking, and sentences that only look like one. */
public final class TabletTest {
    static final TestEnv E = new TestEnv(); static int n;
    static String v(String s) { Act a = AcoesTablet.ler(s, E); return a == null ? "-" : a.tool + a.args; }
    static void eq(String s, String want) { n++; String g = v(s); if (!g.equals(want)) throw new AssertionError(s + ": esperado " + want + ", veio " + g); }
    public static void main(String[] x) throws Exception {
        String[] open = {"", "Fom, ", "fon ", "por favor ", "você pode ", "quero que você ", "eu preciso que você "}, end = {"", " por favor", " pra mim", " agora"};
        String[][] t = {{"tire um print", "aparelho{acao=print}"}, {"tira um print da tela", "aparelho{acao=print}"}, {"bloqueie a tela", "aparelho{acao=bloquear}"}, {"acenda a lanterna", "aparelho{acao=lanterna, valor=ligar}"}, {"coloque no silencioso", "aparelho{acao=silencioso}"}, {"role a tela para baixo", "tela_agir{acao=rolar, texto=baixo}"}, {"limpe as notificações", "aparelho{acao=limpar_avisos}"}, {"abra o último print", "arquivo_nome{acao=abrir, nome=ultimo print}"}, {"ligue para a Maria", "contato{acao=ligar, nome=Maria}"}};
        for (String[] p : t) for (String a : open) for (String z : end) eq(a + p[0] + z, p[1]);
        String[][] one = {{"print", "aparelho{acao=print}"}, {"printa a tela", "aparelho{acao=print}"}, {"dá um print aí", "aparelho{acao=print}"}, {"tira um printe", "aparelho{acao=print}"}, {"tira print do Instagram", "aparelho{acao=print, valor=Instagram}"}, {"crie a pasta Notas Fiscais em documentos", "arquivo_nome{acao=pasta, nome=Notas Fiscais, para=documentos}"},
            {"mande um SMS para o João dizendo que chego às 8", "contato{acao=sms, nome=João, texto=chego às 8}"}, {"copie esse texto: Rua Açaí, 10", "aparelho{acao=copiar, valor=Rua Açaí, 10}"}, {"deixe a tela ligada por 30 segundos", "aparelho{acao=tempo_tela, valor=30 segundos}"}, {"toque em \"Salvar e sair\"", "tela_agir{acao=tocar, texto=Salvar e sair}"}, {"desligue o Wi-Fi", "android_ajuste{nome=Wi-Fi, acao=desligar}"}, {"force a parada do TikTok", "app_pagina{acao=parar, nome=TikTok}"}};
        for (String[] p : one) eq(p[0], p[1]);
        // Not an order for the tablet: other tools of hers, or a model, read these.
        for (String s : new String[]{"como tiro um print", "não tire print", "o que é um print", "analise esse print", "imprima esse documento", "compartilhe esse arquivo", "copie a legenda do concorrente", "toque uma música", "toque Djavan", "toque no assunto do preço", "segure o preço", "ligue o som das notificações", "qual o contato do fornecedor", "me leve até as finanças", "limpe o texto que eu mandei", "apague a tarefa de hoje",
            "desligue", "para", "abra a agenda", "mude o preço do produto", "troque o nome da empresa", "crie um contato comercial com a loja", "renove o contrato", "passe para o próximo assunto", "mande mensagem para a Maria no WhatsApp", "diminua o texto do post", "aumente o texto da legenda", "faça uma foto de um gato", "tire a foto do anúncio", "procure uma imagem de vela", "leia a página do site"}) eq(s, "-");
        if (AcoesTablet.semFerramenta("Fom, coloca um widget na tela") == null || AcoesTablet.semFerramenta("crie um widget para o site") != null || AcoesTablet.semFerramenta("me ajude a escolher um tablet") != null) throw new AssertionError("ação sem ferramenta");
        System.out.println("PASS tablet: " + n + " pedidos de ação no Android");
    }
}
