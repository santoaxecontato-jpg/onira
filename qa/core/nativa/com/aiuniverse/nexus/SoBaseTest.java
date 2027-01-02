package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;

/** "Só a minha base": the same core the tablet builds (see NativaTest) answering with what is inside, and nothing else. */
public final class SoBaseTest {
    static void is(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    /** What AgentEngine would do: anything not handled, or with a part left over, goes to a model. */
    static int foraDoCore = 0;
    static Core.Answer ask(String said) throws Exception {
        NativaTest.b.clock += 400_000; Core.Answer a = NativaTest.core.handle(said, true); is(!SoBase.fechado(), "a trava ficou fechada: " + said); return a;
    }
    /** Here the person never chooses to leave the mode: that way out is in AprendeTest. */
    static Core.Answer so(String said) throws Exception {
        NativaTest.b.net.clear(); NativaTest.b.fica = true; Core.Answer a = ask(said);
        if (!a.handled || !a.forAi.isEmpty()) { foraDoCore++; System.out.println("✗ iria à IA: " + said); }
        is(NativaTest.b.net.isEmpty(), "chamou ferramenta de internet: " + said + " → " + NativaTest.b.net);
        if (a.result != null) for (Receipt r : a.result.receipts) is(!SoBase.externa(r.act.tool), "ferramenta de fora: " + said + " → " + r.act.tool);
        is(!a.text.isEmpty(), "sem resposta: " + said); return a;
    }
    static List<String[]> frases(String file) throws Exception {
        List<String[]> l = new ArrayList<>(); for (String s : Files.readAllLines(Paths.get(file), StandardCharsets.UTF_8)) if (!s.trim().isEmpty() && !s.startsWith("#")) l.add(s.split("\t")); return l;
    }
    static final class Relogio extends TestEnv { LocalDateTime t = LocalDateTime.of(2027, 1, 5, 10, 0); @Override public LocalDateTime now() { return t; } }

    public static void main(String[] x) throws Exception {
        boolean v = Arrays.asList(x).contains("-v");
        deteccao();

        // 1. With the mode on, every phrase of the native set and of the reserve: nothing goes out.
        NativaTest.start(); Core.Answer on = ask("ligue o modo só base"); is(on.soBase && on.text.contains("30 minutos") && NativaTest.core.soBaseSegundos() == 1800, "ligar: " + on.text);
        int n = 0, ia = 0, naoSei = 0; List<String> outras = new ArrayList<>();
        for (String f : new String[]{"qa/core/nativa/frases.tsv", "qa/core/nativa/reserva.tsv"}) for (String[] p : frases(f)) {
            if (SoBase.ler(p[2]).desligar) continue; Core.Answer a = so(p[2]); n++; is(a.soBase && a.text.startsWith("Só base") , "sem a marca do modo: " + p[2] + " → " + a.text);
            if (p[1].startsWith("IA")) { ia++; if (a.naoSabe && a.text.contains("não sei responder só com a minha base")) naoSei++; else outras.add(p[2] + " → " + a.text.replace('\n', ' ')); }
            if (v) System.out.println(p[2] + " → " + a.text.replace('\n', ' '));
        }
        System.out.println("só base, frases: " + n + "; das " + ia + " que precisavam de IA, " + naoSei + " disseram que não sabem; as outras:"); for (String s : outras) System.out.println("  " + s.substring(0, Math.min(200, s.length())));

        // 2. Thirty exam questions of the Academy, said with the request in the same sentence, without the mode on.
        NativaTest.start(); List<String> exame = new ArrayList<>();
        for (String f : new String[]{"tributario", "trabalho", "cfo", "saber"}) { int k = 0; for (String[] p : frases("qa/academia/exame/" + f + ".tsv")) if (p.length > 4 && !p[0].equals("id") && p[4].equals("normal") && !p[2].startsWith("ROTA") && !p[2].equals("NULO") && k < 8) { exame.add(p[1]); k++; } }
        is(exame.size() >= 30, "perguntas de exame: " + exame.size()); int daBase = 0; String[] jeitos = {"Onira, sem outras IAs, %s", "dentro da sua base de dados, %s", "só com o que você sabe: %s", "%s, sem IA"};
        for (int i = 0; i < exame.size(); i++) { Core.Answer a = so(String.format(jeitos[i % 4], exame.get(i).replaceFirst("[.?!]+$", ""))); is(a.soBase && NativaTest.core.soBaseSegundos() == 0, "pedido na mesma frase não liga o modo: " + exame.get(i)); if (!a.naoSabe) daBase++; else System.out.println("  exame sem resposta: " + exame.get(i)); if (v) System.out.println(exame.get(i) + " → " + a.text.replace('\n', ' ')); }
        System.out.println("só base, exame: " + exame.size() + " perguntas, " + daBase + " respondidas pela base"); is(daBase >= exame.size() * 9 / 10, "a base respondeu pouco");

        // 3. Says from where; says honestly when it does not know, what is near, and keeps the gap.
        NativaTest.start();
        Core.Answer a = so("sem outras IAs, o que é o fator R do Simples Nacional"); is(a.text.startsWith("Só base. Da minha área tributária: "), a.text);
        a = so("sem outras IAs, quanto preciso vender para pagar minhas despesas fixas de R$ 6.000 se vendo a R$ 50 e custa R$ 30"); is(a.text.startsWith("Só base. Da minha área de finanças: ") && a.text.contains("15.000"), a.text);
        a = so("sem outras IAs, a escala 6x1 ainda pode"); is(a.text.startsWith("Só base. Da minha área de trabalho e RH: "), a.text);
        a = so("dentro da sua base, como você aprende"); is(a.text.startsWith("Só base. Do meu manual: "), a.text);
        a = so("sem IA, quanto é 15% de 230"); is(a.text.startsWith("Só base. Conta que eu mesma fiz: "), a.text);
        so("sem IA, gastei 50 reais no mercado"); a = so("sem IA, quanto eu gastei esse mês"); is(a.text.startsWith("Só base. Das suas finanças"), a.text);
        a = so("sem IA, o que eu anotei sobre velas"); is(a.text.contains("velas") && !a.naoSabe, a.text);
        for (String s : new String[]{"quem descobriu o Brasil", "me conte uma piada sobre gatos", "escreva um poema sobre o mar", "qual a previsão do tempo em Salvador", "pesquise o preço da parafina na internet", "qual a capital da Austrália"}) {
            a = so("sem outras IAs, " + s); is(a.naoSabe && a.text.contains("Isso eu não sei responder só com a minha base") && a.text.contains("lacuna"), s + " → " + a.text); if (v) System.out.println(s + " → " + a.text); }
        is(NativaTest.core.evolution.queue().stream().anyMatch(e -> Json.str(e.get("problema")).contains("capital da Austr") && Json.str(e.get("origem")).equals("modo só base")), "lacuna registrada: " + NativaTest.core.evolution.queue());
        a = so("sem IA, qual o meu CPF 123456789 no cadastro do governo"); is(NativaTest.core.evolution.queue().stream().noneMatch(e -> Json.str(e.get("problema")).contains("123456789")), "dado pessoal não vira lacuna");
        a = so("sem outras IAs, qual o melhor anúncio para vender coisas no marketplace lunar de Marte"); if (v) System.out.println(a.text);

        // 4. "O que você acha" and "consegue fazer isso" never change anything.
        NativaTest.start(); NativaTest.b.ran.clear(); a = so("Onira, dentro da sua base, consegue fazer isso: aumentar o volume"); is(a.text.contains("Consigo") && NativaTest.b.ran.isEmpty(), a.text + NativaTest.b.ran);
        a = so("Onira, dentro da sua base de dados, sem outras IAS, o que você acha disso, ou consegue fazer isso: abrir o youtube"); is(NativaTest.b.ran.isEmpty(), "opinião não executa: " + NativaTest.b.ran + a.text);
        NativaTest.start(); a = so("Onira, dentro da sua base de dados, sem outras IAS, o que você acha disso, ou consegue fazer isso"); is(a.text.contains("Sobre o quê"), a.text);
        a = so("o que é capital de giro"); is(a.soBase && !a.naoSabe, "a próxima pergunta vale: " + a.text);
        Core.Answer depois = ask("qual a capital da Bahia"); is(!depois.soBase && !depois.handled, "e só a próxima: " + depois.text);
        NativaTest.start(); ask("o que é markup"); a = so("e dentro da sua base, o que você acha disso"); is(a.soBase && a.text.contains("markup") || a.text.contains("Markup") || a.text.contains("finanças"), "disso = o pedido de antes: " + a.text);
        NativaTest.start(); NativaTest.b.ran.clear(); a = so("sem outras IAs, aumente o volume"); is(!NativaTest.b.ran.isEmpty() && a.text.startsWith("Só base. Com as minhas próprias ferramentas: "), "ordem própria continua: " + a.text);
        a = so("sem IA, abra o youtube e me conte uma piada sobre gatos"); is(a.text.contains("YouTube"), a.text);

        // 5. Turning on and off, the 30 minutes, and without the mode everything as before.
        Relogio r = new Relogio(); Core c = new Core(new Bench(r), new Store.Ram()); Bench bench = new Bench(r); Store.Ram s = new Store.Ram(); c = new Core(bench, s);
        Core.Answer z = c.handle("qual a capital da Bahia", true); is(!z.handled && !z.soBase, "sem o modo, vai à IA como antes");
        c.handle("a partir de agora responda só com o que você sabe", true); is(c.soBaseSegundos() > 0, "ligou");
        bench.now = bench.now.plusMinutes(29); z = c.handle("qual a capital da Bahia", true); is(z.soBase && z.naoSabe, "29 minutos: ligado");
        is(new Core(bench, s).soBaseSegundos() > 0, "fechar o aplicativo não desliga sozinho");
        bench.now = bench.now.plusMinutes(2); z = c.handle("qual a capital da Bahia", true); is(!z.handled && c.soBaseSegundos() == 0, "31 minutos: desligou");
        c.handle("modo só base", true); is(c.soBaseSegundos() > 0, "modo só base liga"); z = c.handle("desligue o modo só base", true); is(z.text.contains("desligado") && c.soBaseSegundos() == 0, z.text);
        z = c.handle("qual a capital da Bahia", true); is(!z.handled, "desligado: como antes");
        c.handle("ligue o modo só base", true); c.handle("volte ao modo normal", true); is(c.soBaseSegundos() == 0, "voltar ao normal");
        c.handle("ligue o modo só base", true); z = c.handle("qual a capital da Bahia", true, new ArrayList<>(), true); is(!z.soBase && !z.handled, "ação agendada não entra no modo");
        z = c.handle("como desligo o modo só base", true); is(z.soBase && z.text.contains("desligue o modo só base"), "explica o modo: " + z.text);
        // The command "Academia" is this mode, by its name.
        for (String l : new String[]{"academia", "comando academia", "modo academia", "ONI, ligue a academia", "execute o comando academia", "abra a academia", "ative o modo academia"}) { z = c.handle(l, true); is(z.soBase && z.text.startsWith("Academia ligada") && c.soBaseSegundos() > 0, l + " → " + z.text); z = c.handle("qual a capital da Bahia", true); is(z.soBase && z.naoSabe, "só a base depois de: " + l); z = c.handle("desligue a academia", true); is(c.soBaseSegundos() == 0 && z.text.contains("desligado"), z.text); }
        z = c.handle("academia: o que é markup", true); is(z.soBase && !z.naoSabe && c.soBaseSegundos() == 0, "uma pergunta só: " + z.text);
        z = c.handle("comando academia, qual a capital da Bahia", true); is(z.naoSabe && c.soBaseSegundos() == 0, z.text);
        for (String l : new String[]{"vou à academia às 18h", "marque academia amanhã às 7h", "quanto gasto com academia", "o que é o comando academia", "apague o comando academia", "crie o comando academia: abra o Spotify", "academia perto de mim", "desligue o som da academia"}) is(!SoBase.ler(l).pede && !SoBase.ler(l).desligar, "não é o comando: " + l);
        z = c.handle("o que é o comando academia", true); is(z.handled && z.text.contains("sem outras IAs"), "o manual explica: " + z.text);
        c.handle("crie o comando academia: abra o Spotify e coloque o volume em 40", true); is(!c.soBaseVale("academia"), "um comando da pessoa com esse nome vale mais");
        is(foraDoCore == 0, foraDoCore + " pedidos sairiam para uma IA");
        System.out.println("PASS só base: 0 pedidos a IA, Fallback ou internet");
    }
    /** Heard well or badly, and what must not turn it on. */
    static void deteccao() {
        for (String s : new String[]{"dentro da sua base", "Onira, dentro da sua base de dados, o que é DAS", "dentro da sua baze o que é fator R", "na sua própria base, o que é markup", "com a sua base de conhecimento me diga o que é CAC",
            "só com o que você sabe, o que é LTV", "somente o que você já sabe: o que é ROI", "usando só o seu conhecimento, o que é DRE", "sem outras IAs o que é margem", "sem outras i.a. o que é margem", "sem as outras inteligências, o que é margem",
            "sem outra ia o que é margem", "o que é margem sem IA", "sem inteligência artificial, o que é margem", "sem internet, o que é markup", "o que é markup, sem usar a internet", "me responda sem consultar nada: o que é DAS", "o que é DAS sem consultar",
            "sem consultar o Claude, o que é DAS", "modo só base", "modo só a base", "modo sobase", "onira modo so bases", "teste seu conhecimento", "vamos testar o seu conhecimento: o que é TAM", "quero testar o que você sabe"})
            is(SoBase.ler(s).pede, "devia pedir o modo: " + s);
        for (String s : new String[]{"o que você faz sem internet", "você funciona sem internet?", "estou sem internet", "o tablet está sem internet", "quais funções funcionam sem internet", "qual a base de cálculo do ICMS", "como está a base de clientes",
            "calcule com base no faturamento", "anote que preciso testar seu conhecimento", "adicione na sua base de contatos o João", "como calcular isso sem consultar o contador", "sem ir ao banco consigo pagar?", "o que é o modo só base", "como ligo o modo só base",
            "abra o youtube", "o que você sabe fazer", "coloque o modo escuro", "quero aprender sobre inteligência artificial", "como ativo a conversa contínua"})
            is(!SoBase.ler(s).pede && !SoBase.ler(s).desligar, "não devia pedir o modo: " + s);
        for (String s : new String[]{"modo só base", "ligue o modo só base", "ative o modo só a base", "entre no modo base", "a partir de agora, sem outras IAs"}) is(SoBase.ler(s).ligar, "devia ligar: " + s);
        for (String s : new String[]{"desligue o modo só base", "desliga o modo base", "desativar o modo só base", "sai do modo só base", "volte ao modo normal", "pode usar a internet de novo", "pode consultar as outras IAs"}) is(SoBase.ler(s).desligar, "devia desligar: " + s);
        is(SoBase.ler("Onira, sem outras IAs, o que é margem de contribuição?").resto.equals("o que é margem de contribuição?"), SoBase.ler("Onira, sem outras IAs, o que é margem de contribuição?").resto);
    }
}
