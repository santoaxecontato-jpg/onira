package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Etapa;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Progresso;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** core/Progresso against qa/voz/progresso-casos.json (the same cases the page's card is held to) plus the rules of the spoken notices. */
final class ProgressoTest {
    static int n;
    static void is(boolean ok, String what) { if (!ok) throw new AssertionError(what); n++; }
    static Etapa ev(String tarefa, Map<String,Object> m) {
        String f = Json.str(m.get("falha"));
        return new Etapa(m.containsKey("tarefa") ? Json.str(m.get("tarefa")) : tarefa, Etapa.Tipo.valueOf(Json.str(m.get("tipo")).toUpperCase(Locale.ROOT)), Json.str(m.get("texto")), Json.str(m.get("ferramenta")),
            (int) Json.num(m.get("tentativa")), m.containsKey("restantes") ? (int) Json.num(m.get("restantes")) : -1, f.isEmpty() ? null : Etapa.Falha.valueOf(f.toUpperCase(Locale.ROOT)), Json.num(m.get("quando")));
    }

    public static void main(String[] a) throws Exception {
        // --trilha <file>: also writes, per case and mode, what Android says after each event, for the simulated Android of qa/voz/progresso.mjs.
        StringBuilder trilha = new StringBuilder("{");
        Map<String,Object> all = Json.map(Json.parse(new String(Files.readAllBytes(Paths.get("qa/voz/progresso-casos.json")), StandardCharsets.UTF_8)));
        for (Object co : Json.list(all.get("casos"))) {
            Map<String,Object> c = Json.map(co); String nome = Json.str(c.get("nome")), tarefa = Json.str(c.get("tarefa"));
            boolean conversa = Boolean.TRUE.equals(c.get("conversa")), falada = Boolean.TRUE.equals(c.get("respostaFalada"));
            Map<String,Object> falas = Json.map(c.get("falas")); trilha.append(trilha.length() > 1 ? "," : "").append(Json.write(tarefa)).append(":{"); boolean firstMode = true;
            for (String modo : new String[]{"silencioso", "visual", "som", "resumida", "detalhada", "auto"}) {
                Progresso p = new Progresso(); List<String> said = new ArrayList<>(); List<String> each = new ArrayList<>(); List<Object> aceitas = Json.list(c.get("aceitas")), feitas = Json.list(c.get("feitas")); int i = 0;
                for (Object eo : Json.list(c.get("eventos"))) {
                    Map<String,Object> m = Json.map(eo);
                    if (Boolean.TRUE.equals(m.get("cancela"))) { p.cancela(tarefa); continue; }
                    Etapa e = ev(tarefa, m); boolean took = p.aceita(e);
                    is(took == Boolean.TRUE.equals(aceitas.get(i)), nome + ": evento " + i + " (" + e.tipo + ") aceito=" + took);
                    is(p.feitas() == Json.num(feitas.get(i)), nome + ": etapas feitas depois do evento " + i + " = " + p.feitas());
                    Progresso.Aviso av = took ? p.aviso(e, Progresso.Modo.de(modo, conversa), conversa, falada) : null; if (av != null) said.add(av.toString()); each.add(av == null ? null : av.toString());
                    // the card is always valid JSON, with the fields the page reads
                    Map<String,Object> v = Json.map(Json.parse(p.vista())); is(v.containsKey("feitas") && v.containsKey("rotulo") && Json.str(v.get("tarefa")).equals(tarefa), nome + ": vista");
                    i++;
                }
                List<Object> want = Json.list(falas.get(modo)); List<String> w = new ArrayList<>(); for (Object o : want) w.add(Json.str(o));
                is(said.equals(w), nome + " · " + modo + ": falou " + said + ", esperado " + w);
                for (int k = 1; k < said.size(); k++) is(!said.get(k).equals(said.get(k - 1)) || said.get(k).startsWith("♪"), nome + ": duas falas iguais seguidas");
                for (String s : said) is(s.length() <= 61, nome + ": fala curta: " + s);
                Map<String,Object> fim = Json.map(c.get("fim")), v = Json.map(Json.parse(p.vista()));
                for (String k : fim.keySet()) is(Json.str(fim.get(k)).equals(Json.str(v.get(k))), nome + ": no fim, " + k + " = " + v.get(k) + ", esperado " + fim.get(k));
                is(Boolean.TRUE.equals(v.get("fim")) && !p.ativa(), nome + ": terminou");
                trilha.append(firstMode ? "" : ",").append(Json.write(modo)).append(':').append(Json.write(each)); firstMode = false;
            }
            trilha.append('}');
            System.out.println("PASS " + nome);
        }

        // A new task starts clean after a cancelled one, and the old one can never come back.
        Progresso p = new Progresso();
        is(p.aceita(new Etapa("a", Etapa.Tipo.INICIO, "um", "", 0, -1, null, 0)), "início"); p.cancela("a");
        is(p.aceita(new Etapa("a", Etapa.Tipo.CANCELADO, "Parei.", "", 0, -1, null, 10)), "cancelado passa uma vez");
        is(p.aceita(new Etapa("b", Etapa.Tipo.INICIO, "dois", "", 0, -1, null, 20)) && p.ativa() && p.tarefa().equals("b"), "a próxima começa");
        is(!p.aceita(new Etapa("a", Etapa.Tipo.FERRAMENTA, "velho", "x", 1, -1, null, 30)), "a antiga não volta");
        is(p.aceita(new Etapa("b", Etapa.Tipo.FERRAMENTA, "novo", "y", 1, -1, null, 40)), "a nova segue");
        is(!p.aceita(new Etapa("b", Etapa.Tipo.INICIO, "dois de novo", "", 0, -1, null, 50)), "a mesma tarefa não começa duas vezes");
        p.cancela("z"); is(p.aceita(new Etapa("b", Etapa.Tipo.ETAPA, "segue", "", 0, -1, null, 60)), "cancelar outra tarefa não afeta esta");
        System.out.println("PASS cancelar é definitivo, e a próxima tarefa começa limpa");

        // Modes and the default.
        is(Progresso.Modo.de("auto", true) == Progresso.Modo.RESUMIDA && Progresso.Modo.de("auto", false) == Progresso.Modo.VISUAL && Progresso.Modo.de("", false) == Progresso.Modo.VISUAL, "padrão");
        for (Progresso.Modo m : Progresso.Modo.values()) is(Progresso.Modo.de(m.id, true) == m && Progresso.Modo.de(m.id, false) == m, "modo " + m.id);
        System.out.println("PASS cinco modos e o padrão (só visual fora da conversa, resumida na conversa)");

        // When a notice may be said: never while the person is heard, never over an answer; one waits if another is being said.
        is(Progresso.vez(true, false, false) == Progresso.Vez.DESCARTA, "escutando"); is(Progresso.vez(false, true, false) == Progresso.Vez.DESCARTA, "respondendo");
        is(Progresso.vez(true, false, true) == Progresso.Vez.DESCARTA, "escutando vence"); is(Progresso.vez(false, false, true) == Progresso.Vez.ESPERA, "outro aviso"); is(Progresso.vez(false, false, false) == Progresso.Vez.AGORA, "livre");
        Progresso.Fila f = new Progresso.Fila(); f.poe("um", 0); f.poe("dois", 100); is("dois".equals(f.tira(200)) && f.tira(200) == null, "o novo troca o que esperava");
        f.poe("velho", 0); is(f.tira(Progresso.Fila.VALIDADE + 1) == null, "aviso velho descartado"); f.poe("x", 0); f.limpa(); is(f.tira(1) == null, "limpa");
        System.out.println("PASS fila de avisos: nada durante a escuta ou a resposta, o novo troca o velho, o velho é descartado");

        // The words.
        is(Progresso.curta("Abrindo o aplicativo de mensagens para mandar o relatório da semana para o grupo", 40).length() <= 40, "curta");
        is(Progresso.curta("Lendo a tela", 60).equals("Lendo a tela"), "curta intacta");
        is(!Progresso.real("Pensando…") && !Progresso.real("Decidindo o próximo passo…") && Progresso.real("Abrindo o app"), "fases que não são etapa");
        is(Progresso.falhou("Falhou: tempo esgotado") && Progresso.falhou("PERMISSAO: ative o controle de tela") && !Progresso.falhou("Abri o app."), "falhou");
        is(Progresso.motivo("PERMISSAO: ative") == Etapa.Falha.SEM_PERMISSAO && Progresso.motivo("Falhou: sem internet") == Etapa.Falha.SEM_INTERNET && Progresso.motivo("Falhou: 429 limite") == Etapa.Falha.LIMITE && Progresso.motivo("Falhou: x") == Etapa.Falha.TEMPORARIA, "motivo");
        for (Etapa.Tipo t : Etapa.Tipo.values()) is(!Progresso.rotulo(t, -1).isEmpty(), "rótulo de " + t);
        System.out.println("PASS frases curtas, sem IA, e o motivo de cada falha");
        if (a.length > 1 && a[0].equals("--trilha")) Files.write(Paths.get(a[1]), (trilha + "}").getBytes(StandardCharsets.UTF_8));
        System.out.println("PROGRESSO_OK " + n);
    }
}
