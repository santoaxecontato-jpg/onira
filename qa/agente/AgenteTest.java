package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Promessa;
import android.content.Context;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Cada caminho em que a OFOM dizia que ia fazer e não voltava mais. Modelo, ferramentas e computador são simulados; o motor é o do aplicativo. */
public final class AgenteTest {
    static int fails; static AgentEngine e; static Context ctx;
    static final List<String> TELA = Collections.synchronizedList(new ArrayList<>()); static final List<JSONObject> FIM = Collections.synchronizedList(new ArrayList<>());
    static final LinkedBlockingQueue<JSONObject> REPLIES = new LinkedBlockingQueue<>(); static final List<String> PEDIDOS = new ArrayList<>(), FALADO = Collections.synchronizedList(new ArrayList<>());
    static void is(boolean b, String m) { System.out.println((b ? "PASS " : "FALHOU ") + m); if (!b) fails++; }
    /** The model says these, one per call; the last one repeats. */
    static void modelo(String... says) { PEDIDOS.clear(); int[] i = {0}; e.llm = (m, k) -> { PEDIDOS.add(m.getJSONObject(m.length() - 1).getString("content")); String s = says[Math.min(i[0]++, says.length - 1)]; if (e.router().onText != null && !s.startsWith("{")) e.router().onText.accept(s); return new AiRouter.Reply(s, "Modelo", "m"); }; }
    static String dizer(String t) { return "{\"resposta\":\"" + t + "\"}"; }
    static JSONObject pedir(String text) throws Exception { return pedir(text, ""); }
    static JSONObject pedir(String text, String target) throws Exception {
        TELA.clear(); FALADO.clear(); AgentTools.RAN.clear(); String id = "p" + System.nanoTime();
        while (!e.run(id, text, null, "", false, target, null, "chat-1")) Thread.sleep(20);
        for (;;) { JSONObject r = REPLIES.poll(20, TimeUnit.SECONDS); if (r == null) throw new AssertionError("sem resposta: " + text); if (id.equals(r.optString("request_id"))) { Thread.sleep(50); return r; } }
    }
    static JSONObject fim() throws Exception { for (int i = 0; i < 200 && FIM.isEmpty(); i++) Thread.sleep(20); return FIM.isEmpty() ? new JSONObject() : FIM.remove(0); }

    public static void main(String[] a) throws Exception {
        NativaTest.start(); CoreDevice.real = NativaTest.core; ctx = new Context(); e = AgentEngine.get(ctx);
        e.sink = (type, v) -> { TELA.add(type + " " + v); if (type.equals("agent_reply")) REPLIES.add((JSONObject) v); if (type.equals("tarefa_fim")) FIM.add((JSONObject) v); };
        e.onPartial = (t, v) -> FALADO.add(t);
        String pede = "descubra quem ganhou o campeonato de xadrez de ontem";

        // 1. "Vou pesquisar, aguarde" e nada mais: volta ao modelo, que agora pesquisa.
        AgentTools.ANSWERS.put("pesquisar_web", x -> "Fulano Inventado venceu.");
        modelo(dizer("Claro! Vou pesquisar isso para você, aguarde um momento."), "{\"ferramenta\":\"pesquisar_web\",\"args\":{\"consulta\":\"xadrez\"}}", dizer("Fulano Inventado venceu."));
        JSONObject r = pedir(pede);
        is(AgentTools.RAN.contains("pesquisar_web") && r.getString("text").equals("Fulano Inventado venceu."), "promessa sem ação volta ao modelo e é executada: " + r.getString("text"));
        is(PEDIDOS.size() > 1 && PEDIDOS.get(1).contains("Execute AGORA"), "a instrução curta de executar foi enviada");

        // 2. O modelo só promete: no máximo 2 voltas, depois a verdade, sem "aguarde".
        modelo("Deixa comigo, um momento."); r = pedir(pede); String t = r.getString("text");
        is(PEDIDOS.size() == 3, "no máximo 2 voltas: " + PEDIDOS.size() + " chamadas");
        is(t.startsWith("Não consegui fazer \"") && t.contains(" porque ") && !t.contains("momento") && !t.contains("comigo") && !r.getBoolean("ok"), "resposta honesta: " + t);
        is(TELA.stream().anyMatch(x -> x.startsWith("task_step") && x.contains("desistencia")), "o card termina em não concluído");

        // 3. Ferramenta falhou e o modelo diz que vai continuar procurando: o motivo aparece.
        AgentTools.ANSWERS.remove("pesquisar_web");
        modelo("{\"ferramenta\":\"pesquisar_web\",\"args\":{\"consulta\":\"x\"}}", dizer("Não achei ainda. Vou continuar procurando e já te aviso."));
        r = pedir(pede); t = r.getString("text");
        is(t.contains("sem internet") && t.contains("Não achei ainda.") && !t.contains("já te aviso") && !t.contains("Vou continuar"), "promessa depois de ferramenta: " + t);

        AgentTools.ANSWERS.put("abrir_app", x -> "Abri.");
        modelo("{\"ferramenta\":\"abrir_app\",\"args\":{\"nome\":\"x\"}}", dizer("Um momento, vou pesquisar."));
        r = pedir(pede); is(r.getString("text").startsWith("Fiz até aqui: Usando abrir_app."), "o que foi feito não é negado: " + r.getString("text"));
        modelo(dizer("Vou enviar agora, aguarde.")); r = pedir("mande uma mensagem para o João"); is(!r.getString("text").contains("aguarde"), "mandar mensagem não é escrever texto: " + r.getString("text"));

        // 4. O modelo cai na segunda volta: a tarefa ainda termina dizendo o motivo.
        int[] n = {0}; e.llm = (m, k) -> { if (n[0]++ > 0) throw new IllegalStateException("o limite grátis acabou"); return new AiRouter.Reply(dizer("Vou verificar agora."), "Modelo", "m"); };
        r = pedir(pede); is(r.getString("text").contains("Não consegui") && r.getString("text").contains("limite grátis"), "falha depois da promessa: " + r.getString("text"));

        // 5. Respostas que não são promessa passam como estão.
        for (String ok : new String[]{"Posso pesquisar se você quiser.", "Vou explicar: o xeque-mate acontece quando o rei está atacado e não tem saída nenhuma.", "Quer que eu vá pesquisar?", "Se você mandar o arquivo, vou analisar."}) {
            modelo(dizer(ok)); r = pedir(pede); is(r.getString("text").equals(ok) && PEDIDOS.size() == 1, "não é promessa: " + ok); }
        modelo(dizer("Vou chegar mais tarde, te aviso quando sair.")); r = pedir("escreva uma mensagem para o João avisando que vou atrasar"); is(r.getString("text").startsWith("Vou chegar") && PEDIDOS.size() == 1, "texto pedido pela pessoa não é mexido");
        modelo("Vou pesquisar, aguarde um momento."); pedir(pede); is(FALADO.isEmpty(), "a promessa não é falada nem mostrada enquanto chega: " + FALADO);

        // 6. Vídeo em segundo plano: é registrado, o card diz o que está sendo feito e o resultado chega, com sucesso ou com o motivo.
        for (boolean certo : new boolean[]{true, false}) {
            String job = certo ? "v1" : "v2"; FIM.clear();
            AgentTools.ANSWERS.put("criar_video", x -> { try { AgentTools.host.ui("media_jobs", new JSONArray().put(new JSONObject().put("id", job).put("kind", "video").put("prompt", "um farol").put("state", "run"))); } catch (Exception z) { throw new AssertionError(z); } return "Comecei o vídeo."; });
            modelo("{\"ferramenta\":\"criar_video\",\"args\":{\"descricao\":\"um farol\"}}", dizer("Comecei o vídeo e te aviso quando ficar pronto."));
            r = pedir("produza aquele clipe do farol que combinamos"); is(r.getString("text").contains("te aviso"), "com trabalho registrado a promessa vale: " + r.getString("text"));
            is(TELA.stream().anyMatch(x -> x.startsWith("task_step") && x.contains("Criando o vídeo")), "o card diz o que está sendo feito");
            e.ui("media_jobs", new JSONArray().put(new JSONObject().put("id", job).put("kind", "video").put("prompt", "um farol").put("state", certo ? "done" : "fail").put("error", "o limite grátis da NVIDIA acabou")));
            JSONObject f = fim(); is(f.optString("chat").equals("chat-1") && f.optBoolean("ok") == certo && f.optString("text").contains(certo ? "ficou pronto" : "porque o limite grátis"), "o fim chega na conversa: " + f.optString("text"));
            e.entregarPendentes(); is(fim().optString("id").equals(job), "sem o recibo da tela, é mostrado de novo"); e.entregue(job); FIM.clear(); e.entregarPendentes(); Thread.sleep(60); is(FIM.isEmpty(), "depois do recibo não repete");
        }

        // 7. Missão no computador: acompanhada até o fim, inclusive quando falha ou o computador some.
        e.esperaMissao = 10; e.perdasMissao = 5;
        for (String caso : new String[]{"done", "failed", "some"}) {
            FIM.clear(); e.line = b -> caso.equals("some") ? new JSONObject().put("ok", false).put("offline", true) : new JSONObject().put("ok", true).put("mission", new JSONObject().put("status", caso).put("result", "Site pronto.").put("note", "o teste do site não passou"));
            AgentTools.ANSWERS.put("claude_missao", x -> { AgentTools.host.ui("claude_open", "m-" + caso); return "Missão enviada ao Claude. Eu aviso quando ele terminar."; });
            modelo("{\"ferramenta\":\"claude_missao\",\"args\":{\"texto\":\"site\"}}", dizer("Enviei. Te aviso quando terminar."));
            pedir("peça ao meu computador para montar o site"); JSONObject f = fim();
            is(f.optString("text").contains(caso.equals("done") ? "Site pronto." : caso.equals("failed") ? "porque o teste do site" : "perdi o contato"), "missão " + caso + ": " + f.optString("text"));
            if (f.has("id")) e.entregue(f.getString("id"));
        }
        e.line = null;

        // 8. Conversa com o Claude do computador: a mesma regra.
        MainActivity.resumed = true; int[] starts = {0};
        e.line = b -> { if (b.getString("op").equals("start")) starts[0]++; return new JSONObject().put("ok", true).put("mission", new JSONObject().put("id", "c1").put("seq", 0).put("status", "done").put("result", "Um momento, vou verificar.")); };
        r = pedir(pede, "claude"); is(starts[0] == 3 && r.getString("text").startsWith("Não consegui fazer") && !r.getString("text").contains("momento"), "Claude só anunciou: " + starts[0] + " voltas, " + r.getString("text"));
        e.line = null;

        // 9. Resposta vazia nunca encerra calada.
        e.line = b -> new JSONObject().put("ok", true).put("mission", new JSONObject().put("id", "c2").put("seq", 0).put("status", "done").put("result", "   "));
        r = pedir(pede, "claude"); is(!r.getString("text").trim().isEmpty(), "nunca termina sem texto: " + r.getString("text")); e.line = null;

        // 10. Split payment e reforma chegam a quem responde, mesmo com a escuta torta; e o "não sei" do modelo não é a última palavra.
        modelo(dizer("Não sei o que é isso.")); r = pedir("meu primo perguntou se split dá problema");
        is(r.getString("text").contains("CBS") && r.getString("provider").equals("NEXUS"), "modelo não sabe, a Academia responde: " + r.getString("text"));
        String[] sys = {""}; e.llm = (m, k) -> { sys[0] = m.getJSONObject(0).getString("content"); return new AiRouter.Reply(dizer("É o recolhimento na hora do pagamento."), "Modelo", "m"); };
        pedir("e o tal do split, o que eu faço com isso");

        // 11. Trabalho dentro de um aplicativo: pesquisa o passo a passo, leva o que sabe ao modelo, não aceita "fiz" sem fazer e aprende o caminho.
        CoreDevice.TEM.put("com.google.android.youtube", "YouTube"); AgentTools.ANSWERS.put("pesquisar_web", x -> "No YouTube, toque na foto do perfil, depois em Seu canal e em Criar canal, escolha o nome e confirme o pedido.");
        AgentTools.ANSWERS.put("abrir_app", x -> "Abri YouTube."); AgentTools.ANSWERS.put("tocar", x -> "Toquei em \"Seu canal\"."); java.util.Map<String,Object> passo = new java.util.LinkedHashMap<>(); passo.put("app", "com.google.android.youtube"); passo.put("op", "tocar"); passo.put("rotulo", "Seu canal"); passo.put("tipo", "botão"); AgentTools.TRILHA.add(passo);
        String[] diz = {dizer("Criei o canal."), "{\"ferramenta\":\"abrir_app\",\"args\":{\"nome\":\"YouTube\"}}", "{\"ferramenta\":\"tocar\",\"args\":{\"id\":3}}", dizer("O canal está criado e aparece na tela.")}; int[] q = {0}; e.llm = (m, k) -> { sys[0] = m.getJSONObject(0).getString("content") + "|" + k; return new AiRouter.Reply(diz[Math.min(q[0]++, diz.length - 1)], "Modelo", "m"); };
        r = pedir("crie um canal no YouTube"); is(AgentTools.RAN.toString().equals("[pesquisar_web, abrir_app, tocar]") && r.getString("text").contains("aparece na tela"), "pesquisa antes, não aceita promessa e faz: " + AgentTools.RAN + r);
        is(sys[0].contains("TAREFA DENTRO DO APLICATIVO YouTube") && sys[0].contains("Seu canal") && sys[0].endsWith("|profunda"), "o modelo recebe o que ela estudou"); is(CoreDevice.get(null, null, null).aprende.contexto("crie um canal no YouTube").contains("Seu canal") && org.json.JSONObject.NULL != null && CoreDevice.get(null, null, null).aprende.read("crie um canal no YouTube", true) != null, "o caminho ficou aprendido");
        System.out.println(fails == 0 ? "PASS agente: nenhum caminho silencioso" : fails + " FALHA(S)"); System.exit(fails == 0 ? 0 : 1);
    }
}
