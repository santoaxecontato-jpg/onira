package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** What carries the company's figures stays on the tablet, and a yes to send a file is for one request (docs/SEGURANCA.md). Invented company. */
public final class ReservadoTest {
    static int n = 0; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    public static void main(String[] x) throws Exception {
        NativaTest.start();
        // What BusinessLink plugs in on the tablet: the academy reads the company's registration.
        com.aiuniverse.nexus.core.academia.Academia.empresas = (said, day) -> com.aiuniverse.nexus.core.academia.Contexto.em(day).com("custos_fixos", "1234").com("margem_contribuicao_pct", "40");
        NativaTest.core.learnField(new com.aiuniverse.nexus.core.acao.AcoesFala(NativaTest.b, new com.aiuniverse.nexus.core.acao.Central(NativaTest.s, com.aiuniverse.nexus.core.acao.Interpreta::ler, NativaTest.b::now, NativaTest.core.memory), null));
        for (String[] p : new String[][]{{"relatório do mês da Exemplo Velas", "empresa"}, {"o que preciso resolver?", "ações"}, {"calcule meu ponto de equilíbrio", "academia"}}) {
            NativaTest.b.clock += 400_000; Core.Answer a = NativaTest.core.handle(p[0], true);
            ok(a.handled && Core.soNoTablet(a), p[1] + " tem de ficar no tablet: " + p[0] + " → " + a.text);
        }
        NativaTest.b.clock += 400_000; ok(!Core.soNoTablet(NativaTest.core.handle("que horas são", true)), "a hora não é reservada");
        // E-mails, appointments and notes do not go back to a model as conversation.
        for (String p : new String[]{"relatório do dia", "leia minhas anotações", "o que tenho na agenda hoje"}) {
            NativaTest.b.clock += 400_000; Core.Answer a = NativaTest.core.handle(p, true);
            ok(a.handled && Core.soNoTablet(a), "tem de ficar no tablet: " + p + " → " + a.text);
        }
        // AgentEngine and AgentTools need Android: the two lines that hold the rule are checked where they are written.
        String engine = read("AgentEngine"), tools = read("AgentTools");
        ok(engine.contains("return kept(a) || com.aiuniverse.nexus.core.Core.soNoTablet(a)") && !engine.contains("\"private\", kept("), "o agente usa a regra do que fica no tablet");
        ok(tools.matches("(?s).*void reset\\(\\) \\{[^}]*released\\.clear\\(\\);.*"), "o sim para mandar um arquivo vale só para o pedido");
        ok(engine.contains(".put(\"private\", com.aiuniverse.nexus.core.Core.pessoal(direct.tool))"), "o caminho direto também marca o que é pessoal");
        ok(tools.contains("guardNetwork(\"Perguntar ao Gemini sobre o vídeo: \" + q)") && tools.contains("guardNetwork(\"Consultar o tempo de: \" + city)"), "texto que sai para vídeo e tempo pede o sim depois de ler algo privado");
        ok(read("Anexos").contains("Sigilo.secretContent(i.text)"), "anexo com chave ou senha não vai para IA");
        String page = new String(Files.readAllBytes(Paths.get("app/src/main/assets/index.html")), StandardCharsets.UTF_8);
        ok(page.contains("!!(v.efemero||v.private));lastSaid") && page.contains("priv:m.priv?1:undefined,source:'Backup importado"), "resposta privada não vai ao histórico de avisos nem perde a marca no backup");
        String tablet = read("TabletLink"); ok(tablet.contains("case \"contato\": if (model(a)") && tablet.contains("case \"copiado\": { if (model && !host.confirm("), "contato e texto copiado pedidos por uma IA precisam do sim");
        ok(engine.split("ZapLink\\.voice", -1).length - 1 == 2 && !engine.matches("(?s).*put\\(\"text\", zap\\)(?:\\.put\\(\"provider\", \"NEXUS\"\\)\\.put\\(\"model\", \"\"\\))?;.*"), "nome de cliente do WhatsApp não volta à IA como conversa");
        System.out.println("PASS reservado no tablet: " + n + " conferências");
    }
    static String read(String c) throws Exception { return new String(Files.readAllBytes(Paths.get("app/src/main/java/com/aiuniverse/nexus/" + c + ".java")), StandardCharsets.UTF_8); }
}
