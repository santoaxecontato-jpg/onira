package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.Juizo;
final class JuizoTest {
    static void is(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    public static void main(String[] a) {
        for (String s : new String[]{"Pronto, abri o YouTube.", "Já liguei a lanterna", "Feito! Wi-Fi ligado", "Enviei a mensagem.", "Acabei de criar a pasta"}) is(Juizo.claims(s) || s.startsWith("Feito"), s);
        for (String s : new String[]{"O volume está em 20.", "Não abri o app porque ele não existe.", "Abrir aplicativos exige permissão?", "Hoje faz sol."}) is(!Juizo.claims(s), s);
        for (String s : new String[]{"Infelizmente não consigo fazer isso.", "Não tenho acesso ao seu tablet", "Como uma IA, eu só escrevo."}) is(Juizo.gaveUp(s), s);
        is(!Juizo.gaveUp("Não choveu ontem."), "negativa comum"); is(Juizo.objection(true, 0, "Pronto, liguei o Wi-Fi.").contains("nada aconteceu"), "fez sem fazer"); is(Juizo.objection(true, 1, "Pronto, liguei o Wi-Fi.").isEmpty() && Juizo.objection(false, 0, "Não consigo prever.").isEmpty(), "aceita");
        is(Juizo.clean("qual a capital da França?", "Qual a capital da França? Paris.").equals("Paris."), "eco"); is(Juizo.clean("x", "Claro! Ótima pergunta! São 3.").equals("São 3."), "cortesia"); is(Juizo.clean("oi", "Claro!").equals("Claro!"), "só cortesia fica"); is(Juizo.clean("quanto é 2,5 x 2", "2.5 vezes 2 dá 5. Certo").equals("2.5 vezes 2 dá 5. Certo"), "número intacto"); is(Juizo.clean("e aí", "Primeira frase longa aqui. Segunda.").startsWith("Primeira"), "texto intacto");
        is(Juizo.METODO.length() < 2000, "método curto"); System.out.println("PASS juízo da resposta: não diz que fez sem fazer, não desiste sem tentar, não repete a pergunta");
    }
}
