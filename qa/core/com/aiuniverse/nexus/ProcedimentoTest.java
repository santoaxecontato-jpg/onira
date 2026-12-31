package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.util.*;

/** Registrar uma habilidade aprendida: a model solved a request with native tools, every step worked, and ONIRA keeps the steps
 *  for that same sentence. First reuse asks the person; after the yes it runs alone; dangerous, personal or failed runs are never kept. */
public final class ProcedimentoTest {
    static int n; static void ok(boolean x, String m) { n++; if (!x) throw new AssertionError(m); }
    static Act act(String tool, String... kv) { return new Act(tool, kv); }
    public static void main(String[] x) throws Exception {
        Bench b = new Bench(new TestEnv()); Store.Ram s = new Store.Ram(); Core c = new Core(b, s);
        String said = "deixa o tablet no jeito de ver filme";
        // before: no rule reads it, so it goes to a model
        ok(!c.handle(said, true).handled, "antes vai à IA");
        // the model used two native tools and both worked
        String r = c.learnProcedure(said, Arrays.asList(act("brilho", "nivel", "30"), act("volume", "nivel", "70")), true);
        ok(r.startsWith("Procedimento guardado"), r);
        Map<String,Object> e = null; for (Map<String,Object> m : c.memory.in("habilidade")) if (Json.list(m.get("passos")).size() == 2) e = m; ok(e != null && "experimental".equals(e.get("estado")), "guardado como experimental: " + e);
        ok(c.panel().contains("deixa o tablet no jeito de ver filme"), "aparece no painel do Evolution");
        // first reuse: asks, and a no keeps it from ever running
        b.yes = false; b.asked.clear(); b.clock += 10_000; Core.Answer a = c.handle(said, true); ok(a.handled && b.asked.size() == 1 && b.asked.get(0).contains("É isso?"), "primeiro uso pergunta: " + b.asked);
        ok(!b.ran.contains("brilho{nivel=30}") && "desativada".equals(c.memory.get(Json.str(e.get("id"))).get("estado")), "um não desativa e nada roda");
        ok(c.learnProcedure(said, Arrays.asList(act("brilho", "nivel", "30"), act("volume", "nivel", "70")), true).contains("já disse"), "recusado não volta a ser aprendido");
        System.out.println("PASS um caso só não vira hábito: o primeiro uso pergunta e o não desativa");
        // a second sentence, confirmed this time
        String other = "modo leitura caprichado"; ok(c.learnProcedure(other, Arrays.asList(act("brilho", "nivel", "40")), true).startsWith("Procedimento"), "segundo");
        b.yes = true; b.asked.clear(); b.ran.clear(); b.clock += 10_000; a = c.handle(other, true); ok(a.handled && b.asked.size() == 1 && b.ran.contains("brilho{nivel=40}") && a.forAi.isEmpty(), "confirma e faz: " + b.ran + " " + b.asked);
        String id = ""; for (Map<String,Object> m : c.memory.in("habilidade")) if (Text.key(Json.str(m.get("problema"))).equals("modo leitura caprichado")) id = Json.str(m.get("id"));
        ok("disponivel".equals(c.memory.get(id).get("estado")), "validada depois do sim: " + c.memory.get(id));
        b.asked.clear(); b.ran.clear(); b.clock += 400_000; a = c.handle("ONI, modo leitura caprichado, por favor", true); ok(a.handled && b.asked.isEmpty() && b.ran.contains("brilho{nivel=40}"), "depois roda sem perguntar, com cortesia em volta: " + b.asked + b.ran);
        ok(c.learnProcedure(other, Arrays.asList(act("brilho", "nivel", "40")), true).startsWith("Já sabia"), "não duplica");
        System.out.println("PASS confirmado vira procedimento validado e é reaproveitado sem IA");
        // only exact sentences: a neighbour is not captured, and what already worked is not taken
        b.ran.clear(); b.clock += 400_000; ok(!c.handle("modo leitura", true).handled || !b.ran.contains("brilho{nivel=40}"), "frase vizinha não é capturada");
        b.ran.clear(); b.clock += 400_000; c.learnProcedure("abaixe o brilho", Arrays.asList(act("volume", "nivel", "0")), true); a = c.handle("abaixe o brilho", true); ok(b.ran.size() == 1 && b.ran.get(0).startsWith("brilho"), "regra nativa vence procedimento: " + b.ran);
        // never kept
        ok(c.learnProcedure("mude tudo para o modo noturno agora", Arrays.asList(act("brilho", "nivel", "10")), false).contains("falhou"), "passo falhou");
        ok(c.learnProcedure("apaga os arquivos velhos do tablet", Arrays.asList(act("excluir_arquivo", "caminho", "/x")), true).startsWith("Não guardei"), "perigoso");
        ok(c.learnProcedure("pesquisa o preço da cera hoje", Arrays.asList(act("pesquisar_web", "consulta", "cera")), true).startsWith("Não guardei"), "precisa de internet e de IA para ler");
        ok(c.learnProcedure("manda meu cpf 12345678900 pro contador", Arrays.asList(act("volume", "nivel", "10")), true).startsWith("Não guardei"), "pessoal");
        ok(c.learnProcedure("toca na tela no botão azul", Arrays.asList(act("tocar", "texto", "azul")), true).startsWith("Não guardei"), "controle de tela");
        ok(c.learnProcedure("deixa tudo pronto pra live", Arrays.asList(act(Act.AI, "texto", "x")), true).startsWith("Não guardei"), "parte de IA");
        ok(c.learnProcedure("faz aquilo de novo com o volume", Arrays.asList(act("volume", "nivel", "20")), true).contains("conversa de antes"), "depende da conversa");
        System.out.println("PASS perigoso, pessoal, com falha, de internet ou de tela não vira procedimento (" + n + " verificações)");
    }
}
