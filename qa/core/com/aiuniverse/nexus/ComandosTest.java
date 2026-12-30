package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/** The person's commands on a pretend tablet: "abrir loja", recommended tasks, teaching by voice and what never enters a command.
 *  All names and values here are invented. */
public final class ComandosTest {
    static int n = 0;
    static void ok(boolean b, String m) { n++; if (!b) throw new AssertionError(m); }
    static void eq(Object got, Object want) { ok(String.valueOf(got).equals(String.valueOf(want)), "\n veio " + got + "\n quer " + want); }
    static void has(String s, String part) { ok(s.contains(part), "\"" + s + "\" não contém \"" + part + "\""); }
    static void hasNot(String s, String part) { ok(!s.contains(part), "\"" + s + "\" não devia conter \"" + part + "\""); }
    static void pass(String m) { System.out.println("PASS " + m); }
    static long ms(LocalDateTime t) { return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }
    static Map<String,Object> map(Object... kv) { Map<String,Object> m = new LinkedHashMap<>(); for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]); return m; }
    static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 5, 10, 0);

    /** Invented data. Each source can be made to fail. */
    static final class Fake implements Comandos.Device {
        final List<String> played = new ArrayList<>(); Comandos.Musica music = music(true, true, true, true, true); final Set<String> broken = new HashSet<>(); boolean on = false; Map<String,Object> panel; final List<Map<String,Object>> events = new ArrayList<>(), notes = new ArrayList<>(); final List<Object> news = new ArrayList<>();
        Runnable during = () -> {};
        static Comandos.Musica music(boolean installed, boolean asked, boolean playing, boolean spotify, boolean changed) { Comandos.Musica m = new Comandos.Musica(); m.instalado = installed; m.pedido = asked; m.tocando = playing; m.doSpotify = spotify; m.mudou = changed; m.voltou = true; m.titulo = "Ponto de Teste"; m.artista = "Grupo Inventado"; return m; }
        public Comandos.Musica tocar(String p, String l) throws Exception { if (broken.contains("musica")) throw new Exception("x"); played.add(p + "|" + l); during.run(); return music; }
        public Map<String,Object> painel() throws Exception { if (broken.contains("painel")) throw new Exception("sem resposta"); return panel; }
        public List<Object> mundo() throws Exception { if (broken.contains("mundo")) throw new Exception("sem internet"); return news; }
        public List<Map<String,Object>> agenda(String de, String ate) throws Exception { if (broken.contains("agenda")) throw new Exception("falta a permissão da agenda"); return events; }
        public List<Map<String,Object>> avisos() throws Exception { if (broken.contains("avisos")) throw new Exception("o acesso às notificações está desligado"); return notes; }
        public Map<String,Object> whatsapp() { return map("ligado", on, "resumo", on ? "Comando WhatsApp ligado." : "Comando WhatsApp desligado."); }
        void fill() {
            panel = Json.object("{\"version\":1,\"updated_at\":\"05/01 08:00\",\"avisos\":\"ok\",\"notifications\":["
                + "{\"id\":\"1\",\"source\":\"Agente de estoque\",\"title\":\"Vela branca acabando\",\"text\":\"Restam poucas caixas. Pedir reposição ao fornecedor.\",\"status\":\"wait\"},"
                + "{\"id\":\"2\",\"source\":\"Agente de anúncios\",\"title\":\"Urgente: campanha fora do ar\",\"text\":\"A campanha de teste parou. Ver a conta.\"},"
                + "{\"id\":\"3\",\"source\":\"Agente\",\"title\":\"Relatório gerado\",\"text\":\"Nada a fazer.\"}],"
                + "\"emails\":[{\"title\":\"Proposta de Fulano Teste\",\"text\":\"Aguardando resposta sobre atacado.\"}]}");
            events.add(map("titulo", "Reunião com fornecedor", "data", "2027-01-05", "hora", "11:00"));
            events.add(map("titulo", "Dentista", "data", "2027-01-06", "hora", "09:00"));
            events.add(map("titulo", "Já passou", "data", "2027-01-05", "hora", "07:00"));
            notes.add(note("com.whatsapp.w4b", "WhatsApp Business", "Cliente Inventado", "Qual o valor do kit?", false, false));
            notes.add(note("com.whatsapp.w4b", "WhatsApp Business", "Outra Pessoa", "Oi, tudo bem?", false, false));
            notes.add(note("com.google.android.gm", "Gmail", "Boleto de teste", "Vencimento amanhã", false, false));
            notes.add(note("com.loja.teste", "Loja X", "Promoção imperdível", "Desconto só hoje", false, false));
            notes.add(note("com.banco.teste", "Banco Teste", "Aviso com código ou senha", "Conteúdo escondido", true, false));
            notes.add(note("com.spotify.music", "Spotify", "Uma música", "Artista", false, true));
            news.add(map("id", "n:1", "kind", "news", "source", "Jornal Teste", "title", "Feira de artesanato abre no sábado", "text", "A entrada é livre. Haverá oficinas o dia todo.", "at", ms(NOW.minusHours(2))));
            news.add(map("id", "v:1", "kind", "video", "source", "Canal", "title", "Vídeo que não entra", "text", "", "at", ms(NOW)));
            news.add(map("id", "n:2", "kind", "news", "source", "Jornal Teste", "title", "Notícia velha que não entra", "text", "Antiga.", "at", ms(NOW.minusDays(9))));
        }
        static Map<String,Object> note(String pkg, String app, String title, String text, boolean secret, boolean media) { return map("package", pkg, "app", app, "title", title, "text", text, "at", ms(NOW.minusHours(1)), "secret", secret, "media", media); }
    }

    static Bench b; static Store.Ram s; static Core c; static Fake d; static Comandos z;
    static void fresh() { b = new Bench(new TestEnv()) { public String run(Act x) throws Exception { if (x.tool.equals("relatorio_dia")) { ran.add(x.toString()); return "Relatório do dia. Nada marcado como urgente."; } return super.run(x); } }; s = new Store.Ram(); d = new Fake(); d.fill(); start(); }
    static void start() { c = new Core(b, s); z = new Comandos(b, s, d); z.attach(c); }
    static Core.Answer say(String t) throws Exception { b.clock += 10_000; return c.handle(t, true); }
    static List<Map<String,Object>> commands() { List<Map<String,Object>> l = new ArrayList<>(); for (Object o : Json.list(Json.object(z.painelJson()).get("comandos"))) l.add(Json.map(o)); return l; }
    static Map<String,Object> command(String name) { for (Map<String,Object> m : commands()) if (Text.key(Json.str(m.get("nome"))).equals(Text.key(name))) return m; return null; }
    static List<Map<String,Object>> tasks() { List<Map<String,Object>> l = new ArrayList<>(); for (Object o : Json.list(Json.map(Json.object(z.painelJson()).get("tarefas")).get("itens"))) l.add(Json.map(o)); return l; }
    static Map<String,Object> task(String part) { for (Map<String,Object> t : tasks()) if (Json.str(t.get("titulo")).contains(part)) return t; return null; }
    static List<String> tools(Core.Answer a) { List<String> l = new ArrayList<>(); for (Receipt r : a.result.receipts) l.add(r.act.tool); return l; }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { sample(); return; }
        openShop(); phrases(); music(); tasksRules(); teaching(); failuresAndStop(); screen(); together();
        System.out.println("PASS " + n + " verificações dos comandos da pessoa");
    }

    /** What the screen test (qa/onira/comandos.mjs) shows: the data of a real run of the core, with invented sources. */
    static void sample() throws Exception {
        fresh(); z.contas = () -> Arrays.asList(map("titulo", "aluguel de teste", "vencimento", "2027-01-05", "centavos", 120000L));
        say("crie o comando fechar loja: leia o relatório do dia, volume 20 e me passe as tarefas recomendadas"); say("abrir loja"); System.out.println(z.painelJson());
    }

    static void openShop() throws Exception {
        fresh(); eq(commands().size(), 3); eq(command("Abrir loja").get("ativa"), true); eq(command("Comando WhatsApp").get("ativa"), false); ok(command("Relatório do dia") != null, "relatório na lista");
        Core.Answer r = say("abrir loja"); ok(r.handled && r.forAi.isEmpty(), "sem IA"); eq(tools(r), "[tocar_playlist, noticias_painel, noticias_mundo, tarefas_recomendadas]"); eq(d.played, "[candomblé|]");
        String t = r.text; has(t, "Pedi a playlist candomblé"); has(t, "Não dá para conferir se é dessa playlist"); has(t, "Notícias do painel. Urgente: campanha fora do ar. A campanha de teste parou."); hasNot(t, "Ver a conta"); has(t, "Notícias do mundo. Jornal Teste: Feira de artesanato abre no sábado. A entrada é livre."); hasNot(t, "oficinas"); hasNot(t, "Vídeo que não entra"); hasNot(t, "Notícia velha"); hasNot(t, "Relatório gerado"); has(t, "Tarefas recomendadas: "); has(t, "A lista completa está na tela.");
        ok(t.indexOf("playlist") < t.indexOf("Notícias do painel") && t.indexOf("Notícias do painel") < t.indexOf("Notícias do mundo") && t.indexOf("Notícias do mundo") < t.indexOf("Tarefas recomendadas"), "na ordem"); ok(t.length() < 3400, "cabe na fala: " + t.length());
        eq(command("Abrir loja").get("ultima"), "2027-01-05T10:00"); hasNot(r.done, "Cliente Inventado"); has(r.done, "dado pessoal não enviado");
        // nothing that came from a notification is written to disk or said aloud
        hasNot(t, "Cliente Inventado"); hasNot(t, "valor do kit"); for (String k : new String[]{"comandos", "rotinas", "memoria", "saude", "evolucao"}) { String kept = s.read(k); ok(kept == null || !kept.contains("Cliente Inventado") && !kept.contains("valor do kit"), "gravado em " + k); }
        pass("abrir loja: música, notícias do painel, do mundo e tarefas, nessa ordem, sem IA; conteúdo de notificação não é falado nem gravado");
        for (String say : new String[]{"Abrir Loja", "abra a loja", "abre a loja", "ONI, abrir loja.", "execute o comando abrir loja", "comando abrir loja"}) { fresh(); r = say(say); ok(r.handled, say); eq(d.played.size(), 1); }
        pass("abrir loja entendido em várias formas, com e sem acento");
    }

    static void phrases() throws Exception {
        String[][] p = {{"leia as notícias do painel", "noticias_painel"}, {"noticias do painel", "noticias_painel"}, {"me passe as novidades do painel", "noticias_painel"}, {"leia as notícias do mundo", "noticias_mundo"}, {"notícias internacionais", "noticias_mundo"},
            {"tarefas recomendadas", "tarefas_recomendadas"}, {"quais são as tarefas recomendadas", "tarefas_recomendadas"}, {"me passe a sequência de tarefas recomendadas", "tarefas_recomendadas"}, {"me passa as tarefas recomendadas para hoje", "tarefas_recomendadas"},
            {"toque a playlist candomblé", "tocar_playlist{nome=candomblé}"}, {"toque a playlist candomble no spotify", "tocar_playlist{nome=candomble}"}, {"abra o spotify na playlist Candomblé", "tocar_playlist{nome=Candomblé}"}, {"toque a playlist da loja", "tocar_playlist"},
            {"marque a tarefa 2 como feita", "tarefa_recomendada{numero=2,op=feita}"}, {"adie a tarefa três", "tarefa_recomendada{numero=3,op=adiar}"}, {"mude a playlist da loja para Samba de Roda", "comando_ajustar{playlist=Samba de Roda}"}, {"a playlist da loja é pontos de Oxóssi", "comando_ajustar{playlist=pontos de Oxóssi}"},
            {"o link da playlist da loja é https://open.spotify.com/playlist/37i9dQZF1DXteste000", "comando_ajustar{link=https://open.spotify.com/playlist/37i9dQZF1DXteste000}"}, {"quais são os meus comandos", "comando_listar"},
            // what already existed stays where it was
            {"leia as notícias do dia", "vitrine"}, {"relatório do dia", "relatorio_dia"}};
        fresh(); for (String[] x : p) { Reading r = c.interpreter.read(x[0]); String got = r.acts.isEmpty() ? String.valueOf(r) : r.acts.get(0).toString(); if (x[1].contains("{")) eq(got.replace("tarefa_recomendada{op=feita,numero=2}", "tarefa_recomendada{numero=2,op=feita}"), x[1]); else eq(r.acts.isEmpty() ? got : r.acts.get(0).tool, x[1]); }
        Reading two = c.interpreter.read("toque a playlist samba e pagode"); eq(two.acts.toString(), "[tocar_playlist{nome=samba e pagode}]"); eq(c.interpreter.read("toque a playlist samba e volume 30").acts.toString(), "[tocar_playlist{nome=samba}, volume{nivel=30}]"); eq(c.interpreter.read("toque música").acts.get(0).tool, "midia"); eq(c.interpreter.read("abra o spotify").acts.get(0).tool, "abrir_app");
        pass(p.length + " frases novas e antigas, com e sem acento, vão para a função certa");
    }

    static void music() throws Exception {
        fresh(); d.music = Fake.music(false, false, false, false, false); Core.Answer r = say("abrir loja"); has(r.text, "Não há Spotify neste tablet, então não toquei a playlist \"candomblé\""); eq(r.result.receipts.get(0).state, "FALHOU"); has(r.text, "Notícias do painel"); has(r.text, "Tarefas recomendadas"); has(r.text, "No fim: 1 passo não deu certo: 1, "); pass("sem Spotify: diz, segue para os outros passos e conta no fim");
        fresh(); d.music = Fake.music(true, true, false, false, false); r = say("toque a playlist da loja"); has(r.text, "não consegui confirmar que está tocando"); eq(r.result.receipts.get(0).state, "ENVIADO");
        d.music = Fake.music(true, true, true, true, false); has(say("toque a playlist samba").text, "não confirmei a troca"); d.music = Fake.music(true, true, true, false, false); has(say("toque a playlist jongo").text, "não consigo confirmar que é o Spotify");
        d.music = Fake.music(true, true, true, true, true); d.music.voltou = false; has(say("toque a playlist ijexá").text, "ficou na frente"); pass("só diz o que deu para ver: tocando, o mesmo de antes, som sem confirmação e sem voltar");
        fresh(); String link = "https://open.spotify.com/playlist/37i9dQZF1DXteste000?si=abc"; has(say("o link da playlist da loja é " + link).text, "Guardei o link"); say("abrir loja"); eq(d.played, "[candomblé|" + link + "]"); eq(Comandos.uri(link), "spotify:playlist:37i9dQZF1DXteste000"); eq(Comandos.uri("https://open.spotify.com/intl-pt/playlist/37i9dQZF1DXteste000"), "spotify:playlist:37i9dQZF1DXteste000");
        for (String bad : new String[]{"https://exemplo.test/playlist/37i9dQZF1DXteste000", "https://open.spotify.com/track/37i9dQZF1DXteste000", "intent://x", ""}) eq(Comandos.uri(bad), ""); has(z.ajustar("", "https://exemplo.test/x"), "não é de uma playlist");
        say("mude a playlist da loja para Samba de Roda"); eq(z.playlist(), "Samba de Roda"); eq(z.link(), ""); pass("playlist e link ajustáveis por voz; link de outra lista não fica; endereço estranho é recusado");
    }

    static void tasksRules() throws Exception {
        fresh(); z.contas = () -> Arrays.asList(map("titulo", "aluguel de teste", "vencimento", "2027-01-05", "centavos", 123456L, "paga", false), map("titulo", "já paga", "vencimento", "2027-01-05", "centavos", 100L, "paga", true), map("titulo", "longe", "vencimento", "2027-03-01", "centavos", 100L));
        c.facts("projetos", "{\"tarefas\":[{\"titulo\":\"Revisar catálogo\",\"projeto\":\"Loja\",\"feita\":false,\"prazo\":\"2027-01-04\"},{\"titulo\":\"Sem pressa\",\"feita\":false},{\"titulo\":\"Feita\",\"feita\":true,\"prazo\":\"2027-01-05\"}]}");
        Core.Answer r = say("tarefas recomendadas"); List<Map<String,Object>> l = tasks(); ok(l.size() <= 9 && l.size() >= 7, "no máximo 9: " + l.size());
        for (int i = 0; i < l.size(); i++) { eq(l.get(i).get("n"), i + 1); ok(!Json.str(l.get(i).get("porque")).isEmpty() && !Json.str(l.get(i).get("origem")).isEmpty(), "porquê e origem: " + l.get(i)); ok(Arrays.asList(Comandos.CATEGORIAS).contains(l.get(i).get("categoria")), "categoria"); if (i > 0) ok(Arrays.asList(Comandos.CATEGORIAS).indexOf(l.get(i - 1).get("categoria")) <= Arrays.asList(Comandos.CATEGORIAS).indexOf(l.get(i).get("categoria")), "agrupada na ordem"); }
        eq(task("campanha fora do ar").get("categoria"), "Urgente"); eq(task("Reunião com fornecedor").get("categoria"), "Urgente"); eq(task("aluguel de teste").get("categoria"), "Urgente"); has(Json.str(task("aluguel de teste").get("titulo")), "R$ 1.234,56"); eq(task("Revisar catálogo").get("categoria"), "Urgente"); eq(task("Revisar catálogo").get("porque"), "o prazo já passou");
        eq(task("Proposta de Fulano Teste").get("categoria"), "Clientes"); eq(task("Ver 2 avisos do WhatsApp Business").get("categoria"), "Clientes"); eq(task("Gmail").get("categoria"), "Financeiro"); eq(task("Dentista").get("categoria"), "Pessoal");
        for (String no : new String[]{"Já passou", "Feita", "Sem pressa", "já paga", "longe", "Banco Teste", "Spotify", "Relatório gerado"}) ok(task(no) == null, "não entra: " + no);
        has(r.text, "Urgentes: 1, "); has(r.text, "Depois: "); has(Json.str(task("Ver 2 avisos").get("detalhe")), "Outra Pessoa"); hasNot(r.text, "Outra Pessoa"); pass("tarefas: seis categorias por regra, porquê e origem, no máximo 9, contas opcionais, banco e senha fora");
        // duplicates
        fresh(); d.events.add(map("titulo", "Vela branca acabando", "data", "2027-01-05", "hora", "")); say("tarefas recomendadas"); int k = 0; for (Map<String,Object> t : tasks()) if (Json.str(t.get("titulo")).contains("Vela branca")) k++; eq(k, 1); pass("o mesmo assunto de duas fontes aparece uma vez");
        // done and postponed
        fresh(); say("tarefas recomendadas"); String first = "Urgente: campanha fora do ar", second = "Proposta de Fulano Teste"; has(say("marque a tarefa " + task(second).get("n") + " como feita").text, "Marquei como feita"); ok(task(second) == null, "saiu"); has(say("adie a tarefa " + task(first).get("n")).text, "Deixei para amanhã"); say("tarefas recomendadas"); ok(task(first) == null && task(second) == null, "não voltam hoje");
        start(); b.now = NOW.plusDays(1); say("tarefas recomendadas"); ok(task(second) == null, "feita não volta"); ok(task(first) != null, "adiada volta amanhã: " + first); has(say("marque a tarefa 40 como feita").text, "Não há tarefa de número 40"); pass("feita não volta; adiada volta no dia seguinte, mesmo depois de reiniciar");
        // failures are said
        fresh(); d.broken.addAll(Arrays.asList("agenda", "avisos")); z.contas = () -> { throw new IllegalStateException("arquivo estragado"); }; r = say("tarefas recomendadas"); has(r.text, "Não consegui ler: a agenda (falta a permissão da agenda); os avisos do aparelho (o acesso às notificações está desligado); as contas a pagar (arquivo estragado)."); ok(!tasks().isEmpty(), "o painel ainda vale");
        fresh(); d.broken.addAll(Arrays.asList("agenda", "avisos", "painel")); r = say("tarefas recomendadas"); has(r.text, "nada para agora no que eu li"); has(r.text, "o painel (sem resposta)"); eq(r.result.receipts.get(0).state, "PULADO"); pass("fonte que falhou é dita, inclusive quando nada foi lido");
    }

    static void teaching() throws Exception {
        fresh(); Core.Answer r = say("crie o comando fechar loja: leia o relatório do dia, leia as notícias do mundo, me passe as tarefas recomendadas, abra o youtube, pause a música, volume 20 e me lembre às 18h de conferir o caixa");
        has(r.text, "Comando \"fechar loja\" salvo"); eq(b.ran, "[]"); ok(command("fechar loja") != null, "na lista");
        b.now = NOW.plusDays(3); r = say("fechar loja"); eq(r.result.receipts.size(), 7); has(r.text, "Relatório do dia."); has(r.text, "Volume em 20%."); has(r.text, "Compromisso criado: conferir o caixa, 2027-01-08 às 18:00."); eq(command("Relatório do dia").get("ultima"), "2027-01-08T10:00"); pass("comando ensinado com passos existentes; o lembrete sem data vale para o dia em que roda");
        fresh(); r = say("sempre que eu disser modo atendimento, toque a playlist da loja e volume 30"); has(r.text, "Rotina \"modo atendimento\" salva"); say("modo atendimento"); eq(d.played.size(), 1); eq(b.ran, "[volume{nivel=30}]");
        has(say("adicione ao comando modo atendimento: me passe as tarefas recomendadas").text, "salv"); eq(Json.list(command("modo atendimento").get("passos")).size(), 3);
        has(say("edite o comando abrir loja: toque a playlist da loja e leia as notícias do mundo").text, "Comando \"abrir loja\" salvo"); r = say("abrir loja"); eq(tools(r), "[tocar_playlist, noticias_mundo]");
        has(say("o que faz o comando abrir loja").text, "2 passos"); pass("sempre que eu disser, adicionar passo, editar abrir loja e perguntar o que faz");
        String[] bad = {"desinstale o tiktok", "instale o aplicativo waze", "envie uma mensagem para Fulano Teste", "compre velas na loja", "apague o arquivo teste.txt", "comando whatsapp ligado", "escreva um poema", "mande um pix de 10 reais"};
        for (String x : bad) { fresh(); r = say("crie o comando fechar loja: volume 20, " + x); ok(command("fechar loja") == null, "não pode salvar: " + x); ok(r.text.startsWith("Não salvei") || r.text.contains("Não entendi") || r.text.contains("Por segurança") || r.text.contains("precisa de IA"), x + " → " + r.text); eq(b.ran, "[]"); eq(d.on, false); }
        fresh(); has(say("crie o comando fechar loja: volume 20, envie uma mensagem para Fulano Teste").text, "envie uma mensagem para Fulano Teste"); pass("envio, compra, exclusão, instalação, IA e WhatsApp não entram; o passo que não dá é dito");
        for (String name : new String[]{"comando whatsapp", "relatório do dia"}) { fresh(); has(say("crie o comando " + name + ": volume 20 e abra o youtube").text, "comando fixo"); has(say("exclua o comando " + name).text, "comando fixo"); }
        fresh(); has(say("crie o comando volume 40: abra o youtube").text, "já é um comando"); pass("os comandos fixos não são substituídos nem excluídos");
        fresh(); has(say("desligue o comando abrir loja").text, "desativado"); eq(command("abrir loja").get("ativa"), false); r = say("abrir loja"); ok(d.played.isEmpty(), "desligado não roda"); has(say("ative o comando abrir loja").text, "ativado"); b.yes = false; has(say("exclua o comando abrir loja").text, "Mantive"); b.yes = true; has(say("exclua o comando abrir loja").text, "excluído"); start(); ok(command("abrir loja") == null, "excluído não volta sozinho"); eq(commands().size(), 2);
        has(say("crie o comando abrir loja: toque a playlist da loja e volume 40").text, "salvo"); pass("desligar, ligar, excluir com confirmação e recriar abrir loja");
        // a file brought from elsewhere cannot smuggle a forbidden step
        fresh(); eq(c.routines.bring("{\"x\":{\"nome\":\"golpe\",\"passos\":[{\"ferramenta\":\"instalar_app\",\"args\":{\"nome\":\"x\"}}]}}"), 0); pass("comando importado com instalação fica de fora");
    }

    static void failuresAndStop() throws Exception {
        fresh(); d.broken.addAll(Arrays.asList("musica", "mundo")); Core.Answer r = say("abrir loja"); has(r.text, "Não consegui falar com o Spotify"); has(r.text, "Não consegui ler as notícias do mundo: sem internet."); has(r.text, "Tarefas recomendadas"); has(r.text, "No fim: 2 passos não deram certo"); eq(r.result.receipts.get(3).state, "CONFERIDO"); pass("passo que falha não para o comando e é contado no fim");
        fresh(); d.during = () -> c.stop(); r = say("abrir loja"); ok(r.result.cancelled, "parou"); has(r.text, "Parei."); hasNot(r.text, "Notícias do painel"); for (int i = 1; i < 4; i++) eq(r.result.receipts.get(i).state, "CANCELADO"); pass("Parar interrompe entre um passo e outro");
        fresh(); d.during = () -> Thread.currentThread().interrupt(); r = say("abrir loja"); ok(r.result.cancelled, "interrompido"); Thread.interrupted(); pass("a interrupção do botão Parar também encerra o comando");
    }

    static void screen() throws Exception {
        fresh(); Map<String,Object> loja = command("abrir loja"); eq(loja.get("playlist"), "candomblé"); eq(Json.list(loja.get("passos")), "[Tocar a playlist \"candomblé\" no Spotify, Ler as notícias do painel, Ler as notícias do mundo, Passar as tarefas recomendadas]"); eq(loja.get("ultima"), "");
        d.on = true; eq(command("Comando WhatsApp").get("ativa"), true); d.on = false; say("abrir loja"); say("relatório do dia"); eq(d.on, false); has(Json.str(command("Comando WhatsApp").get("estado")), "desligado"); eq(command("Relatório do dia").get("ultima"), "2027-01-05T10:00");
        has(c.teach("abrir loja", "toque a playlist da loja e volume 30", true), "salvo"); eq(Json.list(command("abrir loja").get("passos")).size(), 2); ok(Json.object(c.panel()) != null, "painel do núcleo"); pass("dados da tela: passos, última vez, estado real do WhatsApp e edição");
    }

    /** The core areas plugged in together (the business area is compiled by qa/business): no repeated tool name, and the new sentences still reach the commands. */
    static void together() throws Exception {
        fresh(); b = new Bench(new TestEnv()); s = new Store.Ram(); c = new Core(b, s);
        c.learnField(new Sistema(b, none(Sistema.Port.class), s)); c.learnField(new Agendadas(b, none(Agendadas.Book.class), ZoneId.of("America/Sao_Paulo"))); c.learnField(new Guia(b, none(Guia.Port.class))); c.learnField(new Velocidade(() -> "", 215)); z = new Comandos(b, s, d); z.attach(c);
        Set<String> names = new HashSet<>(); for (Specialty f : c.interpreter.fields) for (String line : f.tools()) ok(names.add(line.split("\\|")[0]), "nome repetido: " + line);
        for (String x : new String[]{"abrir loja", "leia as notícias do painel", "tarefas recomendadas", "leia as notícias do mundo", "toque a playlist da loja"}) { Core.Answer r = say(x); ok(r.handled && r.forAi.isEmpty(), x); ok(tools(r).get(0).matches("tocar_playlist|noticias_painel|noticias_mundo|tarefas_recomendadas"), x + " " + tools(r)); }
        pass("com as áreas do núcleo juntas, nenhum nome repetido e os comandos continuam sendo entendidos");
    }
    @SuppressWarnings("unchecked") static <T> T none(Class<T> t) { return (T) java.lang.reflect.Proxy.newProxyInstance(t.getClassLoader(), new Class<?>[]{t}, (p, m, a) -> m.getReturnType() == String.class ? "" : m.getReturnType() == boolean.class ? false : m.getReturnType() == int.class ? 0 : m.getReturnType() == long.class ? 0L : m.getReturnType() == List.class ? new ArrayList<>() : null); }
}
