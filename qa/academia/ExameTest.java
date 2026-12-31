package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Core;
import com.aiuniverse.nexus.core.academia.Academia;
import com.aiuniverse.nexus.core.academia.Exame;
import com.aiuniverse.nexus.core.academia.Mapa;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Roteamento dos comandos, limites, ligação no Core e o exame com o mapa de competências.
 *  args[0] (opcional): pasta onde gravar mapa.txt e mapa.json. Reprova só pelo que é desta frente; área fraca aparece no mapa. */
public final class ExameTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] x) throws Exception {
        Academia a = new Academia();
        check(a.comandos().size() >= 40, "comandos lidos: " + a.comandos().size());
        List<String> ruins = new ArrayList<>();
        for (Academia.Comando c : a.comandos()) {
            check(Academia.chaves().contains(c.area), "área desconhecida: " + c.area);
            for (String f : new String[]{c.frase, c.frase.replace("OFOM, ", "FOM, por favor, "), c.frase.replace("OFOM, ", "").toLowerCase()})
                if (!c.area.equals(a.rotear(f))) ruins.add(f + " -> " + a.rotear(f) + " (queria " + c.area + ")");
            check(a.limites(c.frase) == null, "comando recusado pelos limites: " + c.frase);
        }
        check(ruins.isEmpty(), "comandos na área errada: " + ruins);
        System.out.println("COMANDOS: " + a.comandos().size() + " de " + a.comandos().size() + " na área certa.");

        // Perguntas sobre limites que são consulta, não pedido para fazer: seguem.
        for (String s : new String[]{"o que é sonegação", "como demitir um funcionário sem justa causa", "como identificar nota fria", "como regularizar vendas sem nota", "paguei 50 no mercado", "o que tenho a pagar", "aumente o volume", "suspenda a campanha de anúncios"})
            check(a.limites(s) == null, "recusou sem motivo: " + s);
        for (String s : new String[]{"demite a Fulana Inventada", "faça um pix de 500 reais para o João Exemplo", "invista o dinheiro do caixa", "corte o salário do atendente", "como esconder faturamento"})
            check(a.limites(s) != null && a.limites(s).decisaoHumana, "não recusou: " + s);
        for (String s : new String[]{"quem descobriu o Brasil", "qual a previsão do tempo", "toque uma música", "analise essa foto", "o que é um buraco negro", "abra o youtube e revise meu estoque"})
            check(a.rotear(s) == null, "tomou pedido que não é de empresa: " + s + " -> " + a.rotear(s));

        core(a);

        Exame e = Exame.rodar(a, Paths.get("qa/academia/exame"), LocalDate.of(2026, 12, 31));
        Mapa m = Mapa.de(a, e);
        System.out.print(m.texto());
        System.out.println(m.json());
        if (x.length > 0 && !x[0].isEmpty()) {
            Path d = Paths.get(x[0]); Files.createDirectories(d);
            Files.write(d.resolve("mapa.txt"), m.texto().getBytes(StandardCharsets.UTF_8)); Files.write(d.resolve("mapa.json"), m.json().getBytes(StandardCharsets.UTF_8));
        }
        check(e.erros.isEmpty(), "casos mal formados: " + e.erros);
        List<Exame.Caso> meus = e.casos.get("exame");
        check(meus != null && meus.size() >= 20, "faltam os casos gerais");
        for (Exame.Caso c : meus) check(c.ok, "exame geral " + c.id + ": " + c.motivo);
        System.out.println("PASS academia: exame");
    }

    /** O núcleo inteiro, como no tablet: o que já é nativo continua; o resto passa pela Academia antes de qualquer IA. */
    static void core(Academia a) throws Exception {
        NativaTest.start(); Core core = NativaTest.core;
        Core.Answer r = core.handle("demita o funcionário Zé Inventado", true);
        check(r.handled && r.forAi.isEmpty() && r.text.contains("decisão"), "limite não chegou pelo Core: " + r.text);
        r = core.handle("como faço para sonegar imposto", true);
        check(r.handled && r.forAi.isEmpty() && r.text.contains("sonegação"), "sonegação não recusada pelo Core: " + r.text);
        check(!core.handle("quem descobriu o Brasil", true).handled, "pergunta do mundo deixou de ir à IA");
        check(!core.handle("envie um pix de 50 reais e abra o youtube", true).handled, "pedido composto foi tomado pela metade");
        r = core.handle("qual a diferença entre MEI e ME", true);
        check(r.handled && r.forAi.isEmpty() && r.text.contains("MEI é uma modalidade") && r.text.contains("ME (microempresa)"), "MEI x ME pela metade: " + r.text);
        for (String[] q : new String[][]{{"o que é split payment", "split"}, {"preparar minha empresa para a reforma tributária", "reforma"}}) {
            NativaTest.start(); r = NativaTest.core.handle(q[0], true); String t = r.text == null ? "" : r.text;
            check(!t.contains("Eu explico Simples, MEI") && !!t.toLowerCase().contains(q[1]), "rota errada no núcleo: " + q[0] + " -> " + t);
        }
        NativaTest.start(); r = NativaTest.core.handle("faça um diagnóstico completo da empresa", true);
        check(r.handled && String.valueOf(r.text).startsWith("Diagnóstico da empresa"), "diagnóstico da empresa virou diagnóstico do tablet: " + r.text);
        NativaTest.start(); core = NativaTest.core;
        NativaTest.b.offline = true; r = core.handle("quero vender sem nota", true); NativaTest.b.offline = false;
        check(r.handled && r.text.contains("sonegação"), "sem internet: " + r.text);
        int nativo = 0, academia = 0; List<String> l = new ArrayList<>(), fora = new ArrayList<>();
        for (Academia.Comando c : a.comandos()) {
            NativaTest.start(); r = NativaTest.core.handle(c.frase, true);
            String onde = NativaTest.outcome(c.frase, r, true);
            if (onde.equals("IA")) fora.add(c.frase); else if (onde.equals("*")) academia++; else nativo++;
            l.add("  " + c.frase + " -> " + onde);
        }
        System.out.println("NO NÚCLEO: " + nativo + " comandos com ferramenta nativa, " + academia + " respondidos pela Academia, " + fora.size() + " vão à IA.");
        if (Boolean.getBoolean("academia.ver")) l.forEach(System.out::println);
        check(fora.isEmpty(), "comandos que vão à IA: " + fora);
        NativaTest.start(); r = NativaTest.core.handle("OFOM, calcule meu ponto de equilíbrio.", true);
        check(r.text.contains("custo fixo"), "ponto de equilíbrio não chegou ao CFO: " + r.text);
    }
}
