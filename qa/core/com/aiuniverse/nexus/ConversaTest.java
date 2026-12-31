package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.util.*;
/** OFOM's own intelligence comes first: everyday talk never leaves the tablet, and what is not surely that still goes on to a model. */
public final class ConversaTest {
    static int n = 0; static Bench b; static Core c;
    static void ok(boolean x, String m) { n++; if (!x) throw new AssertionError(m); }
    static void fresh() { b = new Bench(new TestEnv()); c = new Core(b, new Store.Ram()); }
    static Core.Answer say(String t) throws Exception { b.clock += 10_000; return c.handle(t, true); }
    static void own(String t, String want) throws Exception { Core.Answer r = say(t); ok(r.handled && r.forAi.isEmpty() && r.text.contains(want), t + " → " + (r.handled ? r.text : "IA") + "; quer " + want); }
    static void out(String... all) throws Exception { for (String t : all) { Core.Answer r = say(t); ok(!r.handled, t + " devia seguir para a IA, veio: " + r.text); } }
    public static void main(String[] a) throws Exception {
        fresh();
        for (String t : new String[]{"oi", "Olá!", "Oi, OFOM", "opa"}) own(t, "No que posso ajudar");
        for (String t : new String[]{"bom dia", "Fom, bom dia", "oi fom boa tarde", "Oni, bom dia", "Boa noite, Onira", "Boa noite, OFOM", "oi onira bom dia", "FOM, boa tarde"}) own(t, "Bom dia! No que"); // it is 10:00 in the test
        for (String t : new String[]{"oi onira tudo bem", "Tudo bem com você?", "como você está", "bom dia, tudo bem?"}) own(t, "Tudo certo por aqui");
        for (String t : new String[]{"obrigado", "Muito obrigada, OFOM", "valeu demais"}) own(t, "Por nada"); own("até amanhã", "Até logo"); own("você está aí?", "Estou aqui"); own("parabéns", "Obrigada");
        own("quem é você", "Sou a FOM"); own("qual é o seu nome?", "Sou a FOM"); own("o que é a OFOM", "Sou a FOM"); own("quem te criou", "Lucca"); own("você é uma inteligência artificial?", "não uma pessoa"); own("você é o ChatGPT?", "Não. Sou a FOM");
        b.state.put("provedores", "Ligadas: NVIDIA."); for (String t : new String[]{"você tem inteligência própria?", "você usa a NVIDIA?", "qual inteligência você está usando", "quem está respondendo"}) { own(t, "Primeiro uso a minha própria"); own(t, "Ligadas: NVIDIA."); }
        ok(b.ran.isEmpty(), "conversa não mexe em nada: " + b.ran); System.out.println("PASS conversa e identidade respondidas sem IA externa");
        own("que dia da semana é hoje", "terça-feira, 5 de janeiro de 2027"); own("amanhã é que dia", "quarta-feira, 6 de janeiro"); own("ontem foi que dia", "segunda-feira, 4 de janeiro"); own("em que ano estamos", "2027"); own("em que mês estamos", "janeiro de 2027");
        String[][] m = {{"converta 10 milhas em quilômetros", "10 milhas são aproximadamente 16,09 quilômetros."}, {"quantos centímetros tem um metro", "1 metro tem 100 centímetros."}, {"quantos gramas tem 2 quilos", "2 quilos são 2.000 gramas."}, {"quantos gramas tem dois quilos", "2 quilos são 2.000 gramas."}, {"30 graus celsius em fahrenheit", "30 graus Celsius são 86 graus Fahrenheit."}, {"212 fahrenheit em celsius", "212 graus Fahrenheit são 100 graus Celsius."}, {"menos 40 graus celsius em fahrenheit", "-40 graus Celsius são -40 graus Fahrenheit."}, {"1,5 litro em ml", "1,50 litros são 1.500 mililitros."}, {"quantos minutos tem 2 horas", "2 horas são 120 minutos."}, {"500 g em kg", "500 gramas são 0,50 quilo."}, {"quantos dias tem 2 semanas", "2 semanas são 14 dias."}};
        for (String[] p : m) own(p[0], p[1]); System.out.println("PASS datas e medidas calculadas no tablet");
        Set<String> seen = new HashSet<>(); for (int i = 0; i < 300; i++) { String t = say("jogue um dado").text; ok(t.matches("Deu [1-6]\\."), t); seen.add(t); t = say("cara ou coroa").text; ok(t.matches("Deu (?:cara|coroa)\\."), t); seen.add(t); int v = Integer.parseInt(say(i % 2 == 0 ? "sorteie um número de um a dez" : "sorteie um número entre 10 e 1").text.replaceAll("\\D", "")); ok(v >= 1 && v <= 10, "" + v); } ok(seen.size() == 8, "todas as faces saem: " + seen); System.out.println("PASS moeda, dado e sorteio dentro dos limites");
        // not surely talk: it goes on as before
        out("tudo bem", "sim", "beleza", "bom", "não gostei da resposta", "qual a capital da França", "quem foi Machado de Assis", "me conte uma piada", "escreva bom dia para um cliente", "quem é o presidente", "você usa óculos?", "100 libras em reais", "quantos metros tem 2 quilos", "quantos dias tem fevereiro", "o que é inteligência artificial", "quem criou o ChatGPT", "obrigado, e agora escreva um poema"); System.out.println("PASS o que não é conversa simples segue para a IA externa");
        // courtesy around an order never hides the order
        fresh(); own("oi onira, abaixe o brilho", "Brilho em 40%"); own("obrigado", "Por nada"); own("desfaz", "Brilho em 60%"); own("bom dia, abra o youtube", "Abri YouTube"); own("valeu", "Por nada"); String before = b.ran.toString(); say("de novo"); ok(b.ran.toString().startsWith(before.substring(0, before.length() - 1)) && b.ran.size() > 3, "de novo repete a ação, não a cortesia: " + b.ran); long k = c.health.get("nativas"); say("oi"); ok(c.health.get("nativas") == k, "conversa não infla a autonomia"); System.out.println("PASS cortesia não esconde ordem, não atrapalha desfazer e não infla os números");
        // a routine with a greeting's name keeps working
        fresh(); own("sempre que eu disser boa noite, abaixe o brilho", "salva"); own("boa noite", "Brilho em"); own("Boa noite, OFOM", "Brilho em"); System.out.println("PASS rotina chamada \"boa noite\" vale mais que o cumprimento");
        System.out.println("PASS ConversaTest: " + n + " verificações");
    }
}
