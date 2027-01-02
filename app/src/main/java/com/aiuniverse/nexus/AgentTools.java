package com.aiuniverse.nexus;

import android.Manifest;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.text.Html;
import android.view.KeyEvent;
import org.json.JSONArray;
import org.json.JSONObject;
import com.aiuniverse.nexus.core.Assistir;
import com.aiuniverse.nexus.core.VideoLink;
import java.io.File;
import java.io.FileInputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Everything the agent can do on the tablet. Rules about confirmation live here, not in the model. */
final class AgentTools {
    interface Host {
        boolean confirm(String text) throws InterruptedException;
        void ui(String type, Object payload);
        AiRouter router();
        Vault vault();
    }
    static final class Denied extends Exception { Denied() { super("A pessoa não autorizou. Não tente de novo; siga sem isso ou encerre."); } }

    static final String GUIDE =
        "painel{nome:agenda|painel|missoes|apps|arquivos|conversa|memoria|ajustes|marte} mostra um painel do NEXUS\n" +
        "abrir_app{nome} abre qualquer aplicativo instalado\nfechar_app{nome?:todos} sai do aplicativo e volta para a OFOM\nlistar_apps{}\ninstalar_app{nome} procura, pede o sim, instala pela Play Store e estuda o aplicativo; serve também para uma necessidade, ex. bloco de notas\ndesinstalar_app{nome} exclui um aplicativo (o próprio NEXUS pede confirmação)\nabrir_link{url} abre endereço https no app certo (YouTube: https://www.youtube.com/results?search_query=..., Maps: https://www.google.com/maps/search/...)\n" +
        "pesquisar_web{consulta}\nler_pagina{url} lê o texto de uma página\nclima{cidade}\n" +
        "ler_tela{} lista os elementos numerados do app aberto\ntocar{id,segurar?:true}\ndigitar{id,texto,enter?:true}\nrolar{direcao:baixo|cima}\ntecla{nome:voltar|inicio|recentes|notificacoes}\ntocar_centro{} toca no meio da página, para abrir uma caixa de texto em folha em branco\nesperar{segundos}\n" +
        "listar_arquivos{pasta} pasta relativa ao armazenamento, ex. Download\nbuscar_arquivos{nome}\nler_arquivo{caminho} texto, csv, docx, xlsx, pptx\nescrever_arquivo{caminho,texto}\nmover_arquivo{de,para} também renomeia\ncopiar_arquivo{de,para}\narquivos_grandes{} os maiores do tablet\narquivos_repetidos{} cópias iguais\nexcluir_arquivo{caminho} vai para a lixeira do NEXUS\nabrir_arquivo{caminho}\nreproduzir_video{nome?,onde?:camera|tela|baixados|criados,ultimo?:sim,url?} toca na tela da OFOM um vídeo do tablet, ou um link https direto de vídeo; sem nada, lista os vídeos. Você consegue reproduzir vídeos: use isto. YouTube continua em abrir_link\n" +
        "agenda_listar{de,ate} datas AAAA-MM-DD\nagenda_criar{titulo,data,hora?,duracao_min?,local?}\nalarme{hora,rotulo?}\ntemporizador{minutos,rotulo?}\nvolume{nivel:0-100|+|-}\nmidia{acao:pausar|tocar|proxima|anterior}\n" +
        "ler_painel{} lê o painel: vendas, tráfego, novidades e recados dos agentes, ações agendadas\nrelatorio_dia{} e-mails e avisos dos agentes, prontos para ler em voz alta\ndiario_tablet{} por que a tela apagou, o aplicativo fechou ou o tablet reiniciou\nvitrine{tipo?:noticias|videos} notícias do dia e vídeos dos canais que a pessoa segue\ndicas{sobre?:santoaxe|santodrop|onira} estágio das empresas e dicas para vender mais\nlembrar{titulo,texto} guarda na memória\ntarefa_criar{titulo}\nagendar{texto,hora,repetir:uma vez|todo dia|dias uteis|toda segunda e quinta|todo dia 5 do mes,data?} o NEXUS faz o pedido sozinho no horário (texto = o pedido completo)\n" +
        "claude_app{pergunta} pergunta ao Claude do app do tablet, que conhece TODAS as conversas antigas da pessoa (resumos, projetos, chats); devolve a resposta dele\n" +
        "claude_missao{texto,projeto?,modelo?:sonnet|haiku|opus,continuar?:true} manda um trabalho grande (programar, site, documentos, arquivos do computador) para o Claude no PC; só quando pedirem o Claude ou o computador\nclaude_status{} como estão as missões do Claude\n" +
        "conselho{pergunta} várias inteligências respondem à mesma pergunta e o NEXUS compara; só para decisão importante ou quando pedirem o conselho\ncorrigir_palavra{errado?,certo} aprende a grafia certa de um nome que a voz entendeu errado";

    private static final Locale PT = new Locale("pt", "BR");
    private final Context app; private final Host host;
    /** Set once private content entered the conversation: later network addresses need a yes. */
    private boolean sawPrivate, sawOutside;

    AgentTools(Context c, Host h) { app = c.getApplicationContext(); host = h; }
    void reset() { sawPrivate = sawOutside = false; released.clear(); /* the yes to send a file is for one request */ synchronized (trilha) { trilha.clear(); } }
    boolean personal() { return sawPrivate; }
    /** The content of something the person attached is in the conversation. */
    void sawFile() { sawPrivate = sawOutside = true; }
    /** What came in with this tool counts for every step after it, whoever ran it. */
    void mark(String tool) { sawPrivate |= com.aiuniverse.nexus.core.Guardian.bringsPrivate(tool); sawOutside |= com.aiuniverse.nexus.core.Guardian.bringsOutside(tool); }
    private static final Map<String,Object[]> FRESH = new HashMap<>();
    private interface Ask { String get() throws Exception; }
    /** Repeated questions about public things reuse the answer for a few minutes. */
    private static String recent(String key, long ms, Ask a) throws Exception {
        synchronized (FRESH) { Object[] v = FRESH.get(key); if (v != null && System.currentTimeMillis() - (Long) v[0] < ms) return (String) v[1]; }
        String r = a.get(); synchronized (FRESH) { if (FRESH.size() > 40) FRESH.clear(); FRESH.put(key, new Object[]{System.currentTimeMillis(), r}); } return r;
    }

    static boolean changesScreen(String tool) { return Arrays.asList("abrir_app","instalar_app","abrir_link","tocar","tocar_centro","digitar","rolar","tecla","abrir_arquivo").contains(tool); }

    static String describe(String tool, JSONObject a) {
        switch (tool) {
            case "painel": return "Abrindo " + a.optString("nome");
            case "abrir_app": return "Abrindo " + a.optString("nome");
            case "fechar_app": return "Fechando " + (a.optString("nome").isEmpty() ? "o aplicativo" : a.optString("nome"));
            case "ler_painel": return "Lendo o painel";
            case "relatorio_dia": return "Buscando e-mails e avisos";
            case "diario_tablet": return "Lendo o diário do tablet";
            case "vitrine": return "Vendo as notícias e os vídeos";
            case "dicas": return "Analisando as empresas";
            case "claude_missao": return "Falando com o Claude no computador";
            case "claude_app": return "Perguntando ao Claude";
            case "conselho": return "Reunindo o Conselho";
            case "corrigir_palavra": return "Aprendendo a palavra";
            case "claude_status": return "Consultando as missões";
            case "instalar_app": return "Instalando " + a.optString("nome");
            case "desinstalar_app": return "Excluindo aplicativo";
            case "abrir_link": return "Abrindo endereço";
            case "pesquisar_web": return "Pesquisando: " + a.optString("consulta");
            case "ler_pagina": return "Lendo página";
            case "clima": return "Consultando o tempo";
            case "ler_tela": return "Lendo a tela";
            case "tocar": return "Tocando na tela";
            case "digitar": return "Digitando";
            case "rolar": return "Rolando a tela";
            case "listar_arquivos": case "buscar_arquivos": return "Procurando arquivos";
            case "reproduzir_video": return "Procurando o vídeo";
            case "ler_arquivo": return "Lendo arquivo";
            case "escrever_arquivo": return "Preparando arquivo";
            case "abrir_arquivo": return "Abrindo arquivo";
            case "agenda_listar": return "Consultando a agenda";
            case "agenda_criar": return "Criando compromisso";
            case "agendar": return "Agendando ação";
            case "criar_imagem": return "Criando a imagem";
            case "criar_video": return "Preparando o vídeo";
            case "analisar_arquivo": return "Analisando o arquivo";
            case "analisar_youtube": return "Assistindo ao vídeo";
            default: return "Trabalhando";
        }
    }

    String run(String tool, JSONObject a) throws Exception {
        if (com.aiuniverse.nexus.core.SoBase.externa(tool)) com.aiuniverse.nexus.core.SoBase.exigir(tool); // inclui as que abrem outro aplicativo para perguntar, sem passar por Http
        mark(tool);
        switch (tool) {
            case "painel": return panel(a.optString("nome"));
            case "abrir_app": return openApp(a.optString("nome"));
            case "fechar_app": return closeApp(a.optString("nome").trim());
            case "ler_painel": return Feed.speakable(app);
            case "relatorio_dia": return Feed.report(app);
            case "diario_tablet": return Vigia.speak(app);
            case "vitrine": return Vitrine.speak(app, a.optString("tipo").startsWith("not") ? "news" : a.optString("tipo").startsWith("v") ? "video" : "");
            case "dicas": return Feed.tips(app, a.optString("sobre"));
            case "claude_status": return missions();
            case "claude_app": return claudeApp(need(a, "pergunta", 3800), a.optBoolean("direto"), a.optBoolean("continuar"));
            case "conselho": { String t = need(a, "pergunta", 3600); JSONObject r = host.router().council(t, sawPrivate, x -> host.ui("agent_step", x)); host.ui("council", r); return r.optString("final"); }
            case "corrigir_palavra": { Vocab v = Vocab.get(app); String bad = a.optString("errado").trim(), good = need(a, "certo", 60); if (sawOutside && !host.confirm("Trocar para sempre o que eu ouço: \"" + bad + "\" vira \"" + good + "\"?")) throw new Denied(); return bad.isEmpty() ? v.add(good) : v.learn(bad, good); }
            case "claude_missao": { String t = need(a, "texto", 7800), p = a.optString("projeto");
                // Spoken directly by the person it goes straight on; decided by a model, it needs a yes because it uses the plan's limits.
                if (!a.optBoolean("direto") && !host.confirm("Mandar para o Claude no computador" + (p.isEmpty() ? "" : ", projeto " + p) + ": " + t)) throw new Denied();
                String model = AgentLogic.norm(a.optString("modelo")); if (!model.matches("sonnet|haiku|opus")) model = "sonnet";
                JSONObject r = BridgeClient.claude(app, new JSONObject().put("op", "start").put("project", p).put("text", t).put("model", model).put("follow", a.optBoolean("continuar")).put("rid", "v" + java.util.UUID.randomUUID()));
                if (!r.optBoolean("ok")) return "Não consegui começar a missão. " + r.optString("error") + (r.optBoolean("offline") ? " Confira se o PC está ligado e com a janela do NEXUS aberta. Se preferir, peça de novo sem citar o Claude e eu uso as inteligências gratuitas." : "");
                JSONObject m = r.getJSONObject("mission"); host.ui("claude_open", m.optString("id"));
                return "Missão enviada ao Claude, no projeto " + m.optString("project") + ". Eu aviso quando ele terminar ou precisar de você."; }
            case "desinstalar_app": return uninstall(need(a, "nome", 80));
            case "instalar_app": return install(need(a, "nome", 80));
            case "listar_apps": return "Aplicativos: " + String.join(", ", new java.util.TreeSet<>(apps().values()));
            case "abrir_link": return openLink(a.optString("url"));
            case "pesquisar_web": { String q = need(a, "consulta", 300); guardNetwork("Pesquisar na internet: " + q); sawOutside = true; return recent("p:" + AgentLogic.norm(q), 300_000, () -> search(q)); }
            case "ler_pagina": { String u = need(a, "url", 2000); guardNetwork("Acessar a página: " + u); sawOutside = true; return readPage(u); }
            case "clima": { String city = need(a, "cidade", 80); guardNetwork("Consultar o tempo de: " + city); return recent("c:" + AgentLogic.norm(city), 600_000, () -> weather(city)); }
            case "criar_imagem": { String t = need(a, "descricao", 1900); if (!filesAllowed()) throw new IllegalStateException("PERMISSAO: ative o acesso aos arquivos em Ajustes para guardar e ler imagens e vídeos."); if (!Media.canImage(host.router())) throw new IllegalStateException(com.aiuniverse.nexus.core.Criacao.SEM_IMAGEM); if (sawPrivate && !host.confirm("Criar imagem por IA (NVIDIA ou, se ela falhar, Cloudflare) com esta descrição: " + t)) throw new Denied(); return Media.image(app, host.router(), host, t, a.optString("formato")); }
            case "criar_video": { String t = need(a, "descricao", 1900), im = a.optString("imagem"); if (!filesAllowed()) throw new IllegalStateException("PERMISSAO: ative o acesso aos arquivos em Ajustes para guardar e ler imagens e vídeos."); File from = im.isEmpty() ? null : path(im); if (from == null && !Media.canImage(host.router()) && (host.router().keyOf("nvidia").isEmpty() || !host.router().on("nvidia"))) throw new IllegalStateException(com.aiuniverse.nexus.core.Criacao.SEM_VIDEO); if ((sawPrivate || from != null) && !host.confirm("Criar vídeo" + (from == null ? "" : " a partir de " + from.getName()) + " (NVIDIA ou, se ela falhar, " + (from == null ? "imagens grátis da Cloudflare ou da NVIDIA" : "a foto em movimento, montada no tablet") + "): " + t)) throw new Denied(); return Media.video(app, host.router(), host, t, a.optInt("segundos", 4), a.optString("formato"), from); }
            case "analisar_arquivo": { needs("gemini"); String w = need(a, "caminho", 500); File f = AgentLogic.norm(w).matches("(a )?ultima (foto|imagem)") ? Media.newestPhoto() : path(w); if (f == null || !f.isFile()) return "Arquivo não encontrado.";
                if (!host.confirm("Enviar \"" + f.getName() + "\" ao Gemini para analisar? No plano grátis o Google pode usar o conteúdo.")) throw new Denied(); sawPrivate = sawOutside = true; return Media.understand(app, host.router(), f, need(a, "pergunta", 1500)); }
            case "analisar_youtube": { needs("gemini"); String u = need(a, "url", 300), q = need(a, "pergunta", 1500); guardNetwork("Perguntar ao Gemini sobre o vídeo: " + q); sawOutside = true; return Media.youtube(app, host.router(), u, q); }
            case "ler_tela": return readScreen();
            case "tocar_centro": { ScreenService s = screen(); if (Protegido.is(app, s.currentPackage())) return "Tela protegida."; if (!s.center()) return "O toque não funcionou: há um botão no meio da tela; use tocar com o número dele."; fez("centro", "", "", ""); return "Toquei no meio da página."; }
            case "tocar": return tap(a.optInt("id"), a.optBoolean("segurar"));
            case "digitar": return type(a.optInt("id"), a.optString("texto"), a.optBoolean("enter"));
            case "rolar": if (Protegido.is(app, screen().currentPackage())) return "Tela protegida."; { boolean down = !"cima".equals(a.optString("direcao")), did = screen().scroll(down); if (did) fez(down ? "rolar" : "?", "", "", ""); return ok(did, "Rolei a tela.", "Não há o que rolar."); }
            case "tecla": return key(AgentLogic.norm(a.optString("nome")));
            case "esperar": Thread.sleep(Math.max(1, Math.min(10, a.optInt("segundos", 2))) * 1000L); return "Pronto.";
            case "listar_arquivos": return listFiles(a.optString("pasta"));
            case "buscar_arquivos": return findFiles(need(a, "nome", 120));
            case "ler_arquivo": sawPrivate = true; sawOutside = true; return toModel(path(need(a, "caminho", 500)));
            case "escrever_arquivo": return writeFile(path(need(a, "caminho", 500)), a.optString("texto"));
            case "copiar_arquivo": return copy(path(need(a, "de", 500)), path(need(a, "para", 500)));
            case "arquivos_grandes": return big();
            case "arquivos_repetidos": return twins();
            case "mover_arquivo": return move(path(need(a, "de", 500)), path(need(a, "para", 500)));
            case "excluir_arquivo": return trash(path(need(a, "caminho", 500)));
            case "reproduzir_video": return video(a);
            case "abrir_arquivo": return openFile(path(need(a, "caminho", 500)));
            case "agenda_listar": return events(a.optString("de"), a.optString("ate"));
            case "agenda_criar": return createEvent(a);
            case "alarme": return alarm(a);
            case "temporizador": return start(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, Math.max(1, Math.min(1440, a.optInt("minutos", 5))) * 60)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("rotulo", "NEXUS")).putExtra(AlarmClock.EXTRA_SKIP_UI, true)) ? "Temporizador enviado ao relógio." : "Não encontrei um app de relógio.";
            case "volume": return volume(a.optString("nivel"));
            case "midia": return media(AgentLogic.norm(a.optString("acao")));
            case "hora": return new SimpleDateFormat("'São' HH:mm 'de' EEEE, d 'de' MMMM.", PT).format(new Date());
            case "lembrar": { String t = need(a, "texto", 1500);
                if (sawOutside && !host.confirm("Guardar na memória: " + t)) throw new Denied();
                host.ui("agent_memory", new JSONObject().put("title", a.optString("titulo", "Lembrete")).put("text", t)); return "Guardado na memória."; }
            case "agendar": { String t = need(a, "texto", 600), h = a.optString("hora").trim(), day = a.optString("data").trim(), said = a.optString("repetir").trim(); if (h.matches("\\d:\\d{2}")) h = "0" + h;
                // Without a word about repeating, a date means once. Anything not understood is asked, never turned into "every day".
                String rep = said.isEmpty() ? day.isEmpty() ? "" : "once" : com.aiuniverse.nexus.core.Repeat.parse(said); if (rep.isEmpty()) return "Falta saber quando repetir" + (said.isEmpty() ? "" : ": não entendi \"" + said + "\"") + ". Pergunte à pessoa. Valem: uma vez (com a data), todo dia, dias úteis, toda segunda e quinta, todo dia 5 do mês.";
                JSONObject item = new JSONObject().put("text", t).put("time", h).put("repeat", rep).put("date", day); String no = Sched.check(item); if (!no.isEmpty()) return no;
                java.time.LocalDateTime first = com.aiuniverse.nexus.core.Repeat.next(rep, day, h, java.time.LocalDateTime.now());
                if (!host.confirm("Agendar: \"" + t + "\", às " + h + ", " + com.aiuniverse.nexus.core.Repeat.words(rep) + "? Primeira vez: " + first.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, dd/MM", PT)) + "." + com.aiuniverse.nexus.core.Repeat.note(rep))) throw new Denied();
                String err = Sched.save(app, item); host.ui("sched_changed", ""); return err.isEmpty() ? "Agendado. Aparece como estrela no anel do planeta." : err; }
            case "tarefa_criar": { String t = need(a, "titulo", 160); if (sawOutside && !host.confirm("Criar a tarefa: " + t)) throw new Denied(); host.ui("agent_task", t); return "Tarefa criada."; }
            default: return "Ferramenta desconhecida: " + tool + ". Use apenas as listadas.";
        }
    }
    static final String CLAUDE = "com.anthropic.claude";
    /** Asks the Claude app installed on this tablet, signed in with the person's own account, and reads the answer on screen.
     *  It only types and taps what anyone would; nothing is read from the app's storage or sign-in. */
    private static String lastAsk = ""; private volatile boolean showApp;
    private String claudeApp(String ask, boolean direct, boolean follow) throws Exception {
        if (ScreenService.get() == null) return "PERMISSAO: para falar com o Claude por aqui, ative o controle de tela do NEXUS em Ajustes.";
        Intent go = app.getPackageManager().getLaunchIntentForPackage(CLAUDE); if (go == null) return "O app do Claude não está instalado neste tablet.";
        if (!direct && !host.confirm("Perguntar ao Claude no app: " + ask)) throw new Denied();
        ScreenService s = screen(); showApp = false; Thread me = Thread.currentThread(); boolean ok = false;
        try {
            // The person stays on a NEXUS page; the Claude app works underneath it.
            s.cover("Claude", ask, me::interrupt, () -> showApp = true); step(s, "Abrindo a conversa"); Thread.sleep(120); start(go);
            String screen = waitFor(s, 12, x -> x.startsWith("App: " + CLAUDE) && x.contains("[campo]"));
            if (screen == null) return "O app do Claude abriu, mas não encontrei onde escrever. Se ele pediu login, entre na sua conta e me peça de novo.";
            // Continuing only makes sense while the same conversation is still open there.
            if (follow && (lastAsk.isEmpty() || !AgentLogic.norm(s.read(true)).contains(lastAsk))) follow = false;
            if (!follow) { int fresh = AgentLogic.find(screen, "botão", "(new chat|nova conversa|novo chat|start new chat|iniciar nova conversa|new conversation)"); if (fresh > 0) { s.tap(fresh, false); Thread.sleep(1200); screen = waitFor(s, 8, x -> x.contains("[campo]")); if (screen == null) return "Não encontrei o campo de mensagem do Claude."; } } else screen = s.read();
            int field = AgentLogic.last(screen, "campo"); if (field < 0) return "Não encontrei o campo de mensagem do Claude."; step(s, "Enviando a pergunta"); String old = follow ? AgentLogic.body(s.read(true)) : ""; screen = s.read(); field = AgentLogic.last(screen, "campo");
            if (field < 0 || !s.type(field, ask, false)) return "O campo do Claude não aceitou o texto."; Thread.sleep(600); screen = s.read();
            int send = AgentLogic.find(screen, "botão", "(send|enviar|send message|enviar mensagem)");
            if (send < 0 || !s.tap(send, false)) { field = AgentLogic.last(screen, "campo"); if (field < 0 || !s.type(field, ask, true)) return "Escrevi a pergunta, mas não achei o botão de enviar do Claude. Toque em enviar no app."; }
            Usage.add("claude_app", "conversa", 0, 0, true); step(s, "O Claude está pensando"); String n = AgentLogic.norm(ask), head = n.substring(0, Math.min(40, n.length())), all = "", prev = ""; lastAsk = head; int same = 0; long end = System.currentTimeMillis() + 280_000; boolean seen = false; Thread.sleep(1800);
            while (System.currentTimeMillis() < end) {
                if (Thread.interrupted()) throw new InterruptedException(); String now = s.read(true); if (!now.startsWith("App: " + CLAUDE)) { if (showApp) break; Thread.sleep(700); continue; }
                boolean busy = AgentLogic.find(now, "botão", "(stop|parar|stop response|interromper|stop generating|parar resposta)") > 0; String part = AgentLogic.reply(now, head, 20000); if (!part.isEmpty()) seen = true; else if (seen) part = AgentLogic.body(now);
                if (!part.isEmpty()) { all = AgentLogic.stitch(all, part.replace('\u2028', '\n')); s.coverText(all); step(s, busy ? "O Claude está respondendo" : "Conferindo a resposta"); }
                if (!busy && !part.isEmpty() && part.equals(prev)) { if (++same >= 3) break; } else same = 0; prev = part; Thread.sleep(800);
            }
            // A long answer continues below the fold.
            for (int i = 0; i < 14 && !showApp && !all.isEmpty(); i++) { if (!s.scroll(true)) break; Thread.sleep(420); String more = AgentLogic.stitch(all, AgentLogic.body(s.read(true)).replace('\u2028', '\n')); if (more.equals(all)) break; all = more; s.coverText(all); }
            all = all.trim(); if (!old.isEmpty() && all.startsWith(old)) all = all.substring(old.length()).trim(); ok = true;
            if (all.isEmpty()) return showApp ? "A pergunta está aberta no app do Claude." : "Mandei a pergunta, mas não consegui ler a resposta na tela do Claude. Ela está aberta no app.";
            return all.length() > 16000 ? all.substring(0, 16000) + "\n(A resposta continua no app do Claude.)" : all;
        } finally {
            if (!showApp) { try { start(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); for (int i = 0; i < 25 && !MainActivity.resumed; i++) Thread.sleep(100); if (ok) Thread.sleep(250); } catch (InterruptedException e) { me.interrupt(); } } s.uncover();
        }
    }
    private void step(ScreenService s, String t) { s.coverStep(t); host.ui("agent_step", t); }
    /** Android's own "viewing full screen" tip may lie over the window that matters; it is dismissed like a person would. */
    static String clear(ScreenService s, String now) throws InterruptedException {
        if (!now.startsWith("App: android\n") || !now.matches("(?is).*(full screen|tela cheia|tela inteira).*")) return now; int b = AgentLogic.find(now, "botão", "(got it|entendi|ok)"); if (b < 0) return now; try { s.tap(b, false); } catch (IllegalStateException ignored) {} Thread.sleep(400); return s.read();
    }
    private interface Test { boolean ok(String screen); }
    private String waitFor(ScreenService s, int seconds, Test t) throws InterruptedException {
        for (int i = 0; i < seconds * 2; i++) { String x = clear(s, s.read()); if (t.ok(x)) return x; Thread.sleep(500); } return null;
    }
    private String missions() throws Exception {
        JSONObject r = BridgeClient.claude(app, new JSONObject().put("op", "summary"));
        if (!r.optBoolean("ok")) return r.optString("error") + (r.optBoolean("offline") ? " Confira se o PC está ligado e com a janela do NEXUS aberta." : "");
        JSONArray m = r.optJSONArray("missions"); if (m == null || m.length() == 0) return "Nenhuma missão do Claude até agora.";
        StringBuilder b = new StringBuilder(); Map<String,String> pt = new HashMap<>(); String[] k = {"queued","na fila","running","trabalhando","waiting","esperando você","done","concluída","failed","falhou","cancelled","cancelada","paused","pausada","interrupted","interrompida"};
        for (int i = 0; i < k.length; i += 2) pt.put(k[i], k[i + 1]);
        for (int i = 0; i < m.length() && i < 5; i++) { JSONObject x = m.getJSONObject(i); b.append(x.optString("project")).append(", ").append(pt.getOrDefault(x.optString("status"), x.optString("status"))).append(": ").append(x.optString("title")).append(". ");
            JSONArray q = x.optJSONArray("pending"); if (q != null && q.length() > 0) b.append("Ele pede: ").append(q.getJSONObject(0).optString("text")).append(". "); }
        return b.toString().trim();
    }
    private static String need(JSONObject a, String k, int max) {
        String v = a.optString(k).trim(); if (v.isEmpty()) throw new IllegalArgumentException("Faltou informar \"" + k + "\".");
        return v.length() > max ? v.substring(0, max) : v;
    }
    private void needs(String provider) { if (!filesAllowed()) throw new IllegalStateException("PERMISSAO: ative o acesso aos arquivos em Ajustes para guardar e ler imagens e vídeos."); if (host.router().keyOf(provider).isEmpty() || !host.router().on(provider)) throw new IllegalStateException("Falta conectar " + AiRouter.title(provider) + " em Ajustes."); }
    private long uninstallUntil;
    private boolean present(String pkg) { try { app.getPackageManager().getApplicationInfo(pkg, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; } }
    /** One yes from the person, then the whole removal: opens Android's screen, taps its button and checks that the app is really gone. */
    private String uninstall(String name) throws Exception {
        Map<String,String> all = apps(); List<String> pkgs = new ArrayList<>(all.keySet()), names = new ArrayList<>(); for (String p : pkgs) names.add(all.get(p));
        int i = AgentLogic.matchApp(name, names); if (i < 0) i = AgentLogic.matchApp(name, packageWords(pkgs)); if (i < 0) return "NAO_ENCONTRADO: não há aplicativo chamado \"" + name + "\" neste tablet.";
        String pkg = pkgs.get(i), label = names.get(i); if (AgentLogic.blocked(pkg, label)) return "Aplicativo de banco ou senhas: a pessoa precisa excluir por conta própria.";
        if ((app.getPackageManager().getApplicationInfo(pkg, 0).flags & (android.content.pm.ApplicationInfo.FLAG_SYSTEM | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0) return label + " veio de fábrica no tablet. O Android não deixa excluir; dá para esconder em Aplicativos ou desativar nas Configurações.";
        if (!host.confirm("Excluir o aplicativo " + label + " do tablet? Os dados dele serão apagados.")) throw new Denied();
        uninstallUntil = System.currentTimeMillis() + 60_000; if (!start(new Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:" + pkg)))) return "O Android não abriu a exclusão de " + label + ".";
        ScreenService s = ScreenService.get(); boolean tapped = false; host.ui("agent_step", s == null ? "Toque em OK na janela do Android" : "Excluindo " + label);
        for (int k = 0; k < 120; k++) { Thread.sleep(250); if (!present(pkg)) { host.ui("apps_changed", ""); return "Pronto. " + label + " foi excluído do tablet."; } if (s == null || tapped && k % 8 != 0) continue; String now = clear(s, s.read()); if (!now.matches("(?s)App: \\S*packageinstaller.*")) continue;
            int ok = AgentLogic.find(now, "botão", "(ok|desinstalar|uninstall|excluir|remover|sim|yes)"); if (ok > 0) try { tapped = s.tap(ok, false); } catch (IllegalStateException ignored) {} }
        return tapped || s == null ? label + " ainda está instalado: o Android não concluiu a exclusão. Veja se há uma janela dele pedindo confirmação." : "A janela do Android para excluir " + label + " não apareceu ou não pôde ser tocada.";
    }
    private String install(String name) throws Exception { return CoreDevice.get(app, this, host).aprende.instalar(name); }

    /* ---- The way a request went inside an application, so it can be learned (core/Aprende) ---- */
    private final List<Map<String,Object>> trilha = new ArrayList<>();
    List<Map<String,Object>> trilha() { synchronized (trilha) { return new ArrayList<>(trilha); } }
    private void fez(String op, String rotulo, String tipo, String texto) { ScreenService s = ScreenService.get(); Map<String,Object> m = new java.util.LinkedHashMap<>(); m.put("app", s == null ? "" : s.screenPackage()); m.put("op", op); if (!tipo.isEmpty()) { m.put("rotulo", rotulo); m.put("tipo", tipo); } if (!texto.isEmpty()) m.put("texto", texto); synchronized (trilha) { trilha.add(m); } }
    private static String tipo(ScreenService s, int id) { return s.kind(id); }
    /** A touch that belongs to a job the person gave inside this application: saving and creating are part of it. What reaches others, costs, removes or accepts terms still asks. */
    boolean tapTask(int id, String pkg) throws Exception {
        ScreenService s = screen(); String label = s.label(id); if (!pkg.equals(s.screenPackage()) || Protegido.is(app, pkg)) return false;
        if (!AgentLogic.alwaysAsk(pkg) && !pkg.contains("settings") && !label.isEmpty() && (AgentLogic.justSave(label) || !AgentLogic.sensitive(label) && (!label.startsWith("(") || AgentLogic.plainId(label)))) return s.tap(id, false);
        return tap(id, false).startsWith("Toquei");
    }
    private static String ok(boolean b, String yes, String no) { return b ? yes : no; }
    private void guardNetwork(String what) throws Exception { if (sawPrivate && !host.confirm(what)) throw new Denied(); }

    private String panel(String name) {
        String p = AgentLogic.panel(AgentLogic.norm(name)); if (p == null) return "Painel inexistente.";
        if (!MainActivity.resumed) start(new Intent(app, MainActivity.class));
        host.ui("panel", p); return "marte".equals(p) ? "De volta ao Nexus." : "Painel " + ("financas".equals(p) ? "finanças" : p) + " aberto.";
    }

    /* Applications */
    Map<String,String> apps() {
        Map<String,String> m = new HashMap<>(); PackageManager pm = app.getPackageManager();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (r.activityInfo != null && !r.activityInfo.packageName.equals(app.getPackageName())) m.putIfAbsent(r.activityInfo.packageName, r.loadLabel(pm).toString());
        return m;
    }
    /** Android gives no application the power to end another: this leaves it, comes back here and stops what it was playing. */
    private String closeApp(String name) throws Exception {
        boolean all = name.isEmpty() || AgentLogic.norm(name).equals("todos"); String pkg = "", label = "";
        if (!all) {
            Map<String,String> m = apps(); List<String> pkgs = new ArrayList<>(m.keySet()), names = new ArrayList<>(); for (String p : pkgs) names.add(m.get(p));
            int i = AgentLogic.matchApp(name, names); if (i < 0) i = AgentLogic.matchApp(name, packageWords(pkgs)); if (i < 0) return "NAO_ENCONTRADO: não há aplicativo chamado \"" + name + "\" neste tablet.";
            pkg = pkgs.get(i); label = names.get(i);
        }
        if (name.isEmpty()) { ScreenService s = ScreenService.get(); if (s != null) pkg = String.valueOf(s.currentPackage()); }
        CoreDevice.quiet(app, pkg); boolean away = !MainActivity.resumed;
        if (away) { start(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); for (int t = 0; t < 4000 && !MainActivity.resumed; t += 100) Thread.sleep(100); if (!MainActivity.resumed && ScreenService.get() != null && ScreenService.get().key("inicio")) return "Fechei " + (label.isEmpty() ? "o aplicativo" : label) + " e voltei para a tela inicial."; if (!MainActivity.resumed) return "O Android não me deixou voltar para a frente. Deslize de baixo para cima para sair" + (label.isEmpty() ? "." : " do " + label + "."); }
        return label.isEmpty() ? "Pronto, saí dos aplicativos. Só a OFOM está na tela." : "Fechei " + label + (away ? " e voltei para a OFOM." : ". Ele não está mais na tela nem tocando.");
    }
    static volatile long openedAt = -10_000;
    String openApp(String name) {
        Map<String,String> all = apps(); List<String> pkgs = new ArrayList<>(all.keySet()), names = new ArrayList<>();
        for (String p : pkgs) names.add(all.get(p));
        int i = AgentLogic.matchApp(name, names);
        if (i < 0) i = AgentLogic.matchApp(name, packageWords(pkgs));
        if (i < 0) return "NAO_ENCONTRADO: não há aplicativo chamado \"" + name + "\" neste tablet. Para instalar, diga: instale " + name + ".";
        Intent go = app.getPackageManager().getLaunchIntentForPackage(pkgs.get(i));
        if (go != null) openedAt = SystemClock.uptimeMillis(); return go != null && start(go) ? "Abri " + names.get(i) + "." : "O Android não permitiu abrir " + names.get(i) + ".";
    }
    private static List<String> packageWords(List<String> p) { List<String> o = new ArrayList<>(); for (String s : p) o.add(s.replace('.', ' ')); return o; }
    private boolean start(Intent i) {
        try { app.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { return false; }
    }
    private String openLink(String url) throws Exception {
        Uri u = Uri.parse(url);
        if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null) return "Só abro endereços https.";
        guardNetwork("Abrir o endereço: " + url);
        return ok(start(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)), "Abri o endereço.", "Nenhum app abriu esse endereço.");
    }

    /* Internet */
    private static String enc(String s) throws Exception { return URLEncoder.encode(s, "UTF-8"); }
    private static String clean(String s, int max) { s = s.replaceAll("\\s+", " ").trim(); return s.length() > max ? s.substring(0, max) + "…" : s; }
    /** Search: the logic and the reading of each source live in core/Pesquisa, tested on the JVM. Here only the keys and the way out.
     *  When the question is about a registered company, its public profile (segment, niche, city) goes with it, never its numbers. */
    private String search(String q) throws Exception {
        String tavily = host.vault().get("ai:tavily"), gemini = host.router().keyOf("gemini"), note = "";
        try { String[] dna = BusinessLink.get(app).context(q); if (dna != null) { q = dna[0]; note = dna[1]; } } catch (RuntimeException e) { ErrLog.add("pesquisa", e); }
        com.aiuniverse.nexus.core.Pesquisa.Resultado r = new com.aiuniverse.nexus.core.Pesquisa(REDE, null, "", null).buscar(com.aiuniverse.nexus.core.Pesquisa.pedido(q), tavily, gemini);
        return clean4((note.isEmpty() ? "" : "(" + note + ")\n") + r.texto());
    }
    /** The way out of the searches. POST only to the two search services; reading through Http.page, which refuses the home network. */
    static final com.aiuniverse.nexus.core.Pesquisa.Rede REDE = (url, headers, json) -> {
        try {
            if (json != null) { if (!url.equals(com.aiuniverse.nexus.core.Pesquisa.TAVILY) && !url.startsWith("https://generativelanguage.googleapis.com/")) throw new java.io.IOException("endereço não permitido");
                Http.Response r = Http.request(url, headers, json, 45000, 2_000_000); return new com.aiuniverse.nexus.core.Pesquisa.Resposta(r.code, r.text(), r.retryAfter); }
            Http.Response r = Http.page(url, 2_000_000); return new com.aiuniverse.nexus.core.Pesquisa.Resposta(r.code, r.text(), r.retryAfter);
        } catch (java.io.IOException e) { throw e; } catch (Exception e) { throw new java.io.IOException(String.valueOf(e.getMessage()), e); }
    };
    private static String clean4(String s) { return s.length() > 5000 ? s.substring(0, 5000) + "…" : s; }
    private static String plain(String html) { return Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString().trim(); }
    private String readPage(String url) throws Exception {
        Http.Response r = Http.page(url, 900_000);
        if (r.code >= 400) return "A página respondeu com erro " + r.code + ".";
        if (!r.type.contains("html") && !r.type.contains("text") && !r.type.contains("json") && !r.type.contains("xml")) return "Esse endereço não é uma página de texto (" + r.type + ").";
        String t = r.text(); if (r.type.contains("html")) t = plain(t.replaceAll("(?is)<(script|style|noscript|svg|nav|footer|header)\\b.*?</\\1>", " "));
        return clean4(t.replaceAll("[ \\t]+", " ").replaceAll("\\n\\s*\\n+", "\n"));
    }
    private String weather(String city) throws Exception {
        JSONArray g = new JSONObject(Http.request("https://geocoding-api.open-meteo.com/v1/search?count=1&language=pt&name=" + enc(city), null, null, 12000, 200_000).text()).optJSONArray("results");
        if (g == null || g.length() == 0) return "Cidade não encontrada.";
        JSONObject p = g.getJSONObject(0);
        String f = Http.request("https://api.open-meteo.com/v1/forecast?timezone=auto&forecast_days=3&current=temperature_2m,apparent_temperature,precipitation,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&latitude=" + p.getDouble("latitude") + "&longitude=" + p.getDouble("longitude"), null, null, 12000, 200_000).text();
        JSONObject o = new JSONObject(f);
        return p.optString("name") + ", " + p.optString("admin1") + ". Agora: " + o.getJSONObject("current") + ". Próximos dias: " + o.getJSONObject("daily") + " (Open-Meteo)";
    }

    /* Screen */
    private ScreenService screen() {
        ScreenService s = ScreenService.get();
        if (s == null) throw new IllegalStateException("PERMISSAO: o controle de tela está desligado. Peça para ativar em Ajustes > Permissões > Controlar a tela.");
        return s;
    }
    String readScreen() { sawPrivate = true; sawOutside = true; return screen().read(); }
    String tap(int id, boolean hold) throws Exception { return tap(id, hold, false); }
    /** @param told the person said this very label: that is the yes, except for what is sensitive, changes a switch of Android or belongs to an application that always asks. */
    String tap(int id, boolean hold, boolean told) throws Exception {
        ScreenService s = screen(); String label = s.label(id), pkg = s.screenPackage();
        if (Protegido.is(app, s.currentPackage())) return "Tela protegida.";
        boolean approved = pkg.contains("packageinstaller") && System.currentTimeMillis() < uninstallUntil;
        boolean ask = !approved && (hold || label.isEmpty() || label.startsWith("(") && !AgentLogic.plainId(label) || AgentLogic.sensitive(label) || pkg.contains("settings") || AgentLogic.alwaysAsk(pkg));
        if (told && !approved) ask = label.isEmpty() || AgentLogic.sensitive(label) || AgentLogic.alwaysAsk(pkg) || pkg.contains("packageinstaller") || pkg.contains("permissioncontroller") || pkg.contains("settings") && s.toggles(id);
        if (ask && !host.confirm((hold ? "Segurar" : "Tocar em") + " \"" + (label.isEmpty() ? "botão sem nome" : label) + "\" no app " + appName(pkg) + "?")) throw new Denied();
        String kind = tipo(s, id); boolean did = s.tap(id, hold); if (did) fez(hold ? "?" : "tocar", label, kind, "");
        return ok(did, "Toquei em \"" + label + "\".", "O toque não funcionou.");
    }
    String type(int id, String text, boolean enter) throws Exception {
        ScreenService s = screen(); if (text.length() > 4000) text = text.substring(0, 4000);
        String label = s.label(id); if (Protegido.is(app, s.currentPackage())) return "Tela protegida.";
        // A browser's search field opens an address: there, typing is leaving the tablet.
        if ((enter && !s.isSearch(id) || com.aiuniverse.nexus.core.Guardian.address(text)) && !host.confirm("Digitar" + (enter ? " e enviar" : "") + " no app " + appName(s.screenPackage()) + ":\n" + text)) throw new Denied();
        boolean did = s.type(id, text, enter); if (did) fez(enter ? "?" : "digitar", label, "campo", text);
        return ok(did, "Digitei o texto" + (enter ? " e confirmei." : "."), "O campo não aceitou o texto.");
    }
    private String appName(String pkg) { String n = apps().get(pkg); return n == null ? pkg : n; }
    private String key(String k) throws InterruptedException {
        if ("inicio".equals(k) && ScreenService.get() == null) return ok(start(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)), "Tela inicial.", "Não consegui ir ao início.");
        if ("voltar".equals(k) && MainActivity.resumed) { host.ui("panel", "marte"); return "De volta ao Nexus."; }
        ScreenService s = screen(); boolean was = MainActivity.resumed, done = s.key(k);
        if (done && was && "recentes".equals(k)) { for (int i = 0; i < 40 && MainActivity.resumed; i++) { Thread.sleep(100); if (i == 20) s.key(k); } if (MainActivity.resumed) return "O Android não abriu os aplicativos recentes."; }
        if (done && !was) fez("voltar".equals(k) ? "voltar" : "?", "", "", "");
        return ok(done, "Feito.", "Tecla desconhecida.");
    }

    /* Files */
    static boolean filesAllowed() { return Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager(); }
    private static File root() { return Environment.getExternalStorageDirectory(); }
    File path(String p) throws Exception {
        if (!filesAllowed()) throw new IllegalStateException("PERMISSAO: o acesso aos arquivos está desligado. Peça para ativar em Ajustes > Permissões > Arquivos.");
        p = p.trim(); File f = (p.startsWith("/storage/") || p.startsWith("/sdcard") ? new File(p) : new File(root(), p)).getCanonicalFile();
        String c = f.getPath();
        if (!c.startsWith("/storage/") || c.contains("/Android/data") || c.contains("/Android/obb")) throw new SecurityException("Pasta fora do armazenamento do usuário.");
        return f;
    }
    private static String rel(File f) { String r = root().getPath(), p = f.getPath(); return p.equals(r) ? "Armazenamento" : p.startsWith(r + "/") ? p.substring(r.length() + 1) : p; }
    static JSONArray entries(File dir, int limit) {
        File[] fs = dir.listFiles(); JSONArray a = new JSONArray(); if (fs == null) return a;
        Arrays.sort(fs, Comparator.comparing((File f) -> !f.isDirectory()).thenComparing(f -> f.getName().toLowerCase(PT)));
        for (File f : fs) { if (f.getName().startsWith(".")) continue; if (a.length() >= limit) break; try { a.put(item(f)); } catch (Exception ignored) {} }
        return a;
    }
    static JSONObject item(File f) throws Exception { return new JSONObject().put("name", f.getName()).put("path", rel(f)).put("dir", f.isDirectory()).put("size", f.length()).put("at", f.lastModified()); }
    private static String line(File f) { return (f.isDirectory() ? "[pasta] " : "") + rel(f) + (f.isDirectory() ? "" : " (" + Math.max(1, f.length() / 1024) + " KB, " + new SimpleDateFormat("dd/MM/yyyy", PT).format(new Date(f.lastModified())) + ")"); }
    private String listFiles(String p) throws Exception {
        File d = path(p); sawPrivate = true; File[] fs = d.listFiles(); if (fs == null) return "Pasta não encontrada: " + p;
        Arrays.sort(fs, Comparator.comparingLong(File::lastModified).reversed()); StringBuilder s = new StringBuilder();
        for (File f : fs) if (!f.getName().startsWith(".") && s.length() < 4000) s.append(line(f)).append('\n');
        return s.length() == 0 ? "Pasta vazia." : s.toString();
    }
    List<File> find(String name, int max) throws Exception {
        String[] words = AgentLogic.norm(name).split(" "); List<File> hits = new ArrayList<>(); ArrayDeque<File> q = new ArrayDeque<>(); q.add(path("")); int seen = 0;
        while (!q.isEmpty() && hits.size() < max && seen < 60000 && !Thread.currentThread().isInterrupted()) {
            File[] fs = q.poll().listFiles(); if (fs == null) continue;
            for (File f : fs) { seen++; String n = f.getName(); if (n.startsWith(".") || f.getPath().endsWith("/Android/data") || f.getPath().endsWith("/Android/obb")) continue;
                if (f.isDirectory()) q.add(f); boolean all = true; String x = AgentLogic.norm(n); for (String w : words) all &= x.contains(w); if (all && hits.size() < max) hits.add(f); }
        }
        hits.sort(Comparator.comparingLong(File::lastModified).reversed()); return hits;
    }
    private String findFiles(String name) throws Exception {
        List<File> h = find(name, 25); sawPrivate = true; if (h.isEmpty()) return "Nenhum arquivo com esse nome.";
        StringBuilder s = new StringBuilder(); for (File f : h) s.append(line(f)).append('\n'); return s.toString();
    }
    private final java.util.Set<String> released = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    /** What this returns goes to a cloud AI: a bank statement never, any other file only with the person's yes (docs/SEGURANCA.md). */
    private String toModel(File f) throws Exception {
        String t = readFile(f); if (!f.isFile() || t.equals(SECRET) || t.startsWith("Não leio") || t.equals("Arquivo vazio.") || t.equals("Documento sem texto.")) return t;
        if (com.aiuniverse.nexus.core.Anexo.statement(f.getName(), t, FinLink.get(app).moves(f.getName(), t))) return "Isso é um extrato de banco. Extrato não vai para uma IA. Diga à pessoa para anexar o arquivo pelo clipe: a OFOM lê no próprio tablet e lança em Finanças.";
        String mark = f.getPath() + ":" + f.lastModified(); if (!released.contains(mark)) { if (!host.confirm("Mandar o conteúdo de " + rel(f) + " para a IA em nuvem ler?")) throw new Denied(); released.add(mark); } return t;
    }
    private String readFile(File f) throws Exception {
        if (!f.isFile()) return "Arquivo não encontrado."; String n = f.getName().toLowerCase(Locale.ROOT); if (com.aiuniverse.nexus.core.Sigilo.secretFile(f.getName())) return SECRET;
        if (n.matches(".*\\.(docx|xlsx|pptx)")) {
            StringBuilder s = new StringBuilder();
            try (ZipInputStream z = new ZipInputStream(new FileInputStream(f))) { ZipEntry e;
                while ((e = z.getNextEntry()) != null && s.length() < 9000) if (e.getName().matches("word/document\\.xml|xl/sharedStrings\\.xml|ppt/slides/slide\\d+\\.xml"))
                    s.append(new String(BridgeClient.readLimited(z, 6_000_000), StandardCharsets.UTF_8).replaceAll("</(w:p|a:p|si)>", "\n").replaceAll("<[^>]+>", "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")).append('\n'); }
            return s.length() == 0 ? "Documento sem texto." : (n.endsWith("xlsx") ? "(Somente os textos da planilha; números não aparecem aqui.)\n" : "") + cut(s.toString());
        }
        if (n.matches(".*\\.(pdf|jpe?g|png|webp|mp4|mp3|zip|apk|doc|xls)")) return "Não leio o conteúdo desse formato, mas posso abrir o arquivo.";
        try (FileInputStream in = new FileInputStream(f)) { byte[] b = new byte[20000]; int k = in.read(b); String t = k <= 0 ? "" : new String(b, 0, k, StandardCharsets.UTF_8); return t.isEmpty() ? "Arquivo vazio." : com.aiuniverse.nexus.core.Sigilo.secretContent(t) ? SECRET : cut(t); }
    }
    private static final String SECRET = "Esse arquivo guarda chave ou senha. Não leio nem mando para uma IA.";
    private static String cut(String s) { return s.length() > 6000 ? s.substring(0, 6000) + "\n…(continua)" : s; }
    private String writeFile(File f, String text) throws Exception {
        boolean exists = f.exists(); if (f.isDirectory()) return "Isso é uma pasta.";
        if (f.getName().toLowerCase(Locale.ROOT).matches(".*\\.(docx|xlsx|pptx|pdf|jpe?g|png|zip|apk)")) return "Só crio arquivos de texto (.txt, .md, .csv, .html).";
        if ((exists || sawOutside) && !host.confirm((exists ? "Substituir" : "Criar") + " o arquivo " + rel(f) + "?")) throw new Denied();
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        if (exists) Files.copy(f.toPath(), trashPath(f).toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8)); return "Arquivo salvo em " + rel(f) + "." + (exists ? " A versão anterior ficou na lixeira do NEXUS." : "");
    }
    String move(File a, File b) throws Exception {
        if (!a.exists()) return "Arquivo não encontrado."; if (b.isDirectory()) b = new File(b, a.getName()); if (b.exists()) return "Já existe um arquivo com esse nome no destino.";
        if (!host.confirm("Mover " + rel(a) + " para " + rel(b) + "?")) throw new Denied();
        if (b.getParentFile() != null) b.getParentFile().mkdirs(); Files.move(a.toPath(), b.toPath()); return "Movido para " + rel(b) + ".";
    }
    String copy(File a, File b) throws Exception {
        if (!a.isFile()) return "Arquivo não encontrado."; if (b.isDirectory()) b = new File(b, a.getName()); if (b.exists()) return "Já existe um arquivo com esse nome no destino. Não substituí.";
        if (a.length() * 1.05 > root().getUsableSpace()) return "Não há espaço livre para a cópia."; if (!host.confirm("Copiar " + rel(a) + " para " + rel(b) + "?")) throw new Denied();
        if (b.getParentFile() != null) b.getParentFile().mkdirs(); Files.copy(a.toPath(), b.toPath()); return b.length() == a.length() ? "Copiado para " + rel(b) + " e conferido." : "A cópia ficou incompleta. O original não mudou.";
    }
    /** Every file of the shared storage, except system folders. Reads names and sizes only. */
    private List<File> all() { List<File> l = new ArrayList<>(); java.util.ArrayDeque<File> d = new java.util.ArrayDeque<>(); d.add(root()); while (!d.isEmpty() && l.size() < 40_000) { File[] k = d.poll().listFiles(); if (k == null) continue; for (File f : k) if (f.getName().startsWith(".") || f.equals(new File(root(), "Android"))) continue; else if (f.isDirectory()) d.add(f); else l.add(f); } return l; }
    private static String mb(long b) { return b >= 1L << 30 ? String.format(PT, "%.1f GB", b / (double) (1L << 30)) : Math.max(1, b >> 20) + " MB"; }
    private String big() { if (!filesAllowed()) return "PERMISSAO: ative \"Arquivos\" para eu procurar."; List<File> l = all(); l.sort((x, y) -> Long.compare(y.length(), x.length())); StringBuilder b = new StringBuilder(); int n = 0; for (File f : l) { if (n >= 10 || f.length() < 5L << 20) break; b.append(++n).append(". ").append(rel(f)).append(", ").append(mb(f.length())).append('\n'); } return n == 0 ? "Nenhum arquivo com mais de 5 MB." : "Os maiores arquivos:\n" + b + "Não apaguei nada."; }
    /** Same size first, then the same content: only real copies are reported. */
    private String twins() throws Exception {
        if (!filesAllowed()) return "PERMISSAO: ative \"Arquivos\" para eu procurar."; Map<Long,List<File>> by = new HashMap<>(); for (File f : all()) if (f.length() > 200_000) by.computeIfAbsent(f.length(), k -> new ArrayList<>()).add(f); long waste = 0, read = 0; int n = 0; StringBuilder b = new StringBuilder();
        for (List<File> g : by.values()) { if (g.size() < 2) continue; Map<String,List<File>> same = new HashMap<>(); for (File f : g) { if (Thread.interrupted()) throw new InterruptedException(); if (read > 3L << 30) break; read += f.length(); java.security.MessageDigest m = java.security.MessageDigest.getInstance("SHA-256"); try (java.io.InputStream in = new java.io.FileInputStream(f)) { byte[] k = new byte[65536]; int r; while ((r = in.read(k)) > 0) m.update(k, 0, r); } catch (java.io.IOException e) { continue; } same.computeIfAbsent(new java.math.BigInteger(1, m.digest()).toString(16), k -> new ArrayList<>()).add(f); }
            for (List<File> s : same.values()) if (s.size() > 1) { waste += s.get(0).length() * (s.size() - 1); if (n++ < 8) { List<String> w = new ArrayList<>(); for (File f : s) w.add(rel(f)); b.append("- ").append(String.join(" = ", w)).append('\n'); } } }
        return n == 0 ? "Não encontrei arquivos repetidos." : n + (n == 1 ? " arquivo repetido" : " grupos de arquivos repetidos") + ", " + mb(waste) + " a mais:\n" + b + "Não apaguei nada. Diga quais posso mandar para a lixeira.";
    }
    private static File trashPath(File f) { File d = new File(root(), "NEXUS_Lixeira"); d.mkdirs(); return new File(d, new SimpleDateFormat("yyyyMMdd-HHmmss-", Locale.ROOT).format(new Date()) + f.getName()); }
    String trash(File f) throws Exception {
        if (!f.exists()) return "Arquivo não encontrado."; if (f.equals(root()) || f.getParentFile().equals(root()) && f.isDirectory()) return "Não removo pastas principais do tablet.";
        if (!host.confirm("Mover para a lixeira do NEXUS: " + rel(f) + "?")) throw new Denied();
        File t = trashPath(f); Files.move(f.toPath(), t.toPath()); return "Está na lixeira do NEXUS (" + rel(t) + "); dá para recuperar.";
    }
    String openFile(File f) throws Exception {
        if (!f.isFile()) return "Arquivo não encontrado."; if (VideoLink.video(f.getName())) return play(f, ""); return outside(f);
    }
    /** In another application. */
    String outside(File f) throws Exception {
        Uri u = FileShare.share(f); String type = FileShare.mime(f.getName());
        if (type.contains("package-archive")) return "Instalações são feitas somente por você.";
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        return ok(start(i), "Abri " + f.getName() + ".", "Nenhum app instalado abre esse tipo de arquivo.");
    }

    /* Videos: the built-in player (onira-video.js) */
    private void player(JSONObject v) throws Exception {
        if (!MainActivity.resumed) { start(new Intent(app, MainActivity.class)); for (int t = 0; t < 4000 && !MainActivity.resumed; t += 100) Thread.sleep(100); }
        host.ui("video_open", v.put("pedido", true));
    }
    private String play(File f, String more) throws Exception { player(Videos.offer(f, f.getName(), "")); return "Tocando " + f.getName() + "." + more; }
    /** The videos of the tablet, most recent first. */
    private List<File> videos(String where) throws Exception {
        List<File> hits = new ArrayList<>(); ArrayDeque<File> q = new ArrayDeque<>(); q.add(path("")); int seen = 0;
        while (!q.isEmpty() && hits.size() < 3000 && seen < 60000 && !Thread.currentThread().isInterrupted()) {
            File[] fs = q.poll().listFiles(); if (fs == null) continue;
            for (File f : fs) { seen++; if (f.getName().startsWith(".") || f.getPath().endsWith("/Android/data") || f.getPath().endsWith("/Android/obb")) continue;
                if (f.isDirectory()) q.add(f); else if (VideoLink.video(f.getName()) && Assistir.lugar(where, rel(f))) hits.add(f); }
        }
        hits.sort(Comparator.comparingLong(File::lastModified).reversed()); return hits;
    }
    private static String some(List<File> l) { StringBuilder b = new StringBuilder(); for (int i = 0; i < Math.min(5, l.size()); i++) b.append('\n').append(i + 1).append(". ").append(l.get(i).getName()).append(", ").append(new SimpleDateFormat("dd/MM/yyyy", PT).format(new Date(l.get(i).lastModified()))); return b.toString(); }
    private String video(JSONObject a) throws Exception {
        String url = a.optString("url").trim(), name = a.optString("nome", a.optString("caminho")).trim(), where = AgentLogic.norm(a.optString("onde"));
        if ("fechar".equals(a.optString("acao"))) { host.ui("video_sair", ""); return "Fechei o vídeo."; }
        if (!url.isEmpty()) {
            if (!VideoLink.video(VideoLink.path(url)) || VideoLink.host(url).isEmpty()) return openLink(url);
            com.aiuniverse.nexus.core.SoBase.exigir("vídeo da internet"); guardNetwork("Abrir o vídeo do endereço: " + url); player(Videos.link(url)); return "Abri o vídeo do link.";
        }
        if (name.contains("/")) { File f = path(name); if (f.isFile() && VideoLink.video(f.getName())) return play(f, ""); }
        List<File> all = videos(where); sawPrivate = true;
        if (all.isEmpty()) return where.isEmpty() ? "Consigo tocar vídeos aqui dentro, mas não achei nenhum guardado no tablet. Você também pode me passar um link https de vídeo." : "Não achei nenhum vídeo nesse lugar. Diga \"que vídeos eu tenho\" para ver todos.";
        if (a.optString("listar").isEmpty() && !name.isEmpty()) {
            List<String> names = new ArrayList<>(); for (File f : all) names.add(f.getName()); List<Integer> hit = Assistir.escolher(name, names);
            if (hit.isEmpty()) return "Não achei no tablet um vídeo chamado \"" + name + "\". Os mais recentes:" + some(all) + "\nSe for do YouTube, diga: assista " + name + " no YouTube.";
            return play(all.get(hit.get(0)), hit.size() > 1 ? " Achei " + hit.size() + " com esse nome e abri o mais recente." : "");
        }
        if (a.optString("listar").isEmpty() && (!a.optString("ultimo").isEmpty() || !where.isEmpty())) return play(all.get(0), "");
        return "Toco vídeos aqui dentro. Achei " + all.size() + (all.size() == 1 ? " vídeo" : " vídeos") + " no tablet" + (all.size() > 5 ? "; os mais recentes:" : ":") + some(all) + "\nDiga: reproduza o último vídeo, ou reproduza o vídeo e o nome dele.";
    }

    /* Calendar synced on the tablet */
    boolean calendarAllowed() { return app.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED && app.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED; }
    private void needCalendar() { if (!calendarAllowed()) throw new IllegalStateException("PERMISSAO: a agenda não foi liberada. Peça para ativar em Ajustes > Permissões > Agenda."); }
    private static SimpleDateFormat day() { SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT); f.setLenient(false); return f; }
    JSONArray calendar(long from, long to, int limit) throws Exception {
        needCalendar(); JSONArray out = new JSONArray(); Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon(); ContentUris.appendId(b, from); ContentUris.appendId(b, to);
        String[] cols = {CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.OWNER_ACCOUNT};
        try (Cursor c = app.getContentResolver().query(b.build(), cols, CalendarContract.Instances.VISIBLE + "=1", null, CalendarContract.Instances.BEGIN + " ASC")) {
            while (c != null && c.moveToNext() && out.length() < limit) {
                boolean all = c.getInt(2) == 1; SimpleDateFormat d = day(); if (all) d.setTimeZone(TimeZone.getTimeZone("UTC")); Date at = new Date(c.getLong(1));
                out.put(new JSONObject().put("title", c.isNull(0) ? "(sem título)" : c.getString(0)).put("date", d.format(at)).put("time", all ? "" : new SimpleDateFormat("HH:mm", Locale.ROOT).format(at)).put("place", c.isNull(3) ? "" : c.getString(3)).put("source", c.isNull(4) ? "Tablet" : c.getString(4)));
            }
        }
        return out;
    }
    private String events(String a, String b) throws Exception {
        SimpleDateFormat f = day(); String today = f.format(new Date()); sawPrivate = true; sawOutside = true;
        Date from = f.parse(a.isEmpty() ? today : a), to = f.parse(b.isEmpty() ? (a.isEmpty() ? today : a) : b); JSONArray e = calendar(from.getTime(), to.getTime() + 86_399_000L, 60);
        if (e.length() == 0) return "Nenhum compromisso nesse período."; StringBuilder s = new StringBuilder();
        for (int i = 0; i < e.length(); i++) { JSONObject x = e.getJSONObject(i); s.append(x.optString("date")).append(' ').append(x.optString("time").isEmpty() ? "dia inteiro" : x.optString("time")).append(" - ").append(x.optString("title")).append(x.optString("place").isEmpty() ? "" : " (" + x.optString("place") + ")").append('\n'); }
        return s.toString();
    }
    private String createEvent(JSONObject a) throws Exception {
        needCalendar(); String title = need(a, "titulo", 160), date = need(a, "data", 10), time = a.optString("hora").trim(); long id = -1; String name = "";
        try (Cursor c = app.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI, new String[]{CalendarContract.Calendars._ID, CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.IS_PRIMARY, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME},
                CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL + ">=" + CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR + " AND " + CalendarContract.Calendars.VISIBLE + "=1", null, null)) {
            int best = -1; while (c != null && c.moveToNext()) { int score = ("santoaxe.contato@gmail.com".equalsIgnoreCase(c.getString(1)) ? 2 : 0) + (c.getInt(2) == 1 ? 1 : 0); if (score > best) { best = score; id = c.getLong(0); name = c.getString(1); } }
        }
        if (id < 0) return "Nenhuma agenda com permissão de escrita neste tablet. Adicione a conta Google no Android.";
        ContentValues v = new ContentValues(); boolean all = time.isEmpty(); long begin;
        if (all) { SimpleDateFormat f = day(); f.setTimeZone(TimeZone.getTimeZone("UTC")); begin = f.parse(date).getTime(); v.put(CalendarContract.Events.ALL_DAY, 1); v.put(CalendarContract.Events.EVENT_TIMEZONE, "UTC"); }
        else { SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT); f.setLenient(false); begin = f.parse(date + " " + time).getTime(); v.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID()); }
        if (sawOutside && !host.confirm("Criar na agenda " + name + ": " + title + ", " + date + " " + time + "?")) throw new Denied();
        v.put(CalendarContract.Events.CALENDAR_ID, id); v.put(CalendarContract.Events.TITLE, title); v.put(CalendarContract.Events.DTSTART, begin);
        v.put(CalendarContract.Events.DTEND, begin + (all ? 86_400_000L : Math.max(5, Math.min(1440, a.optInt("duracao_min", 60))) * 60_000L)); if (!a.optString("local").isEmpty()) v.put(CalendarContract.Events.EVENT_LOCATION, a.optString("local"));
        Uri made = app.getContentResolver().insert(CalendarContract.Events.CONTENT_URI, v); host.ui("calendar_changed", "");
        return made == null ? "O Android recusou o compromisso." : "Compromisso criado na agenda " + name + ": " + title + ", " + date + (all ? "" : " às " + time) + ".";
    }

    /* Device */
    private String alarm(JSONObject a) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})[:h](\\d{2})").matcher(a.optString("hora"));
        if (!m.find() || Integer.parseInt(m.group(1)) > 23 || Integer.parseInt(m.group(2)) > 59) return "Horário inválido; use HH:MM.";
        return ok(start(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, Integer.parseInt(m.group(1))).putExtra(AlarmClock.EXTRA_MINUTES, Integer.parseInt(m.group(2))).putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("rotulo", "NEXUS")).putExtra(AlarmClock.EXTRA_SKIP_UI, true)), "Alarme enviado ao relógio.", "Não encontrei um app de relógio.");
    }
    private String volume(String level) {
        AudioManager m = app.getSystemService(AudioManager.class); int max = m.getStreamMaxVolume(AudioManager.STREAM_MUSIC), now = m.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (level.matches("[+-]\\d{1,3}")) level = String.valueOf(Math.max(0, Math.min(100, Math.round(now * 100f / max) + Integer.parseInt(level)))); // "+10" from a model means ten more
        try { int to = "+".equals(level) ? now + Math.max(1, max / 7) : "-".equals(level) ? now - Math.max(1, max / 7) : Math.round(Integer.parseInt(level.replace("%", "").trim()) * max / 100f);
            to = Math.max(0, Math.min(max, to)); m.setStreamVolume(AudioManager.STREAM_MUSIC, to, AudioManager.FLAG_SHOW_UI); return "Volume em " + Math.round(to * 100f / max) + "%."; }
        catch (NumberFormatException e) { return "Diga um volume de 0 a 100."; } catch (SecurityException e) { return "O Android bloqueou o volume (modo Não perturbe)."; }
    }
    private String media(String action) {
        int k = "pausar".equals(action) ? KeyEvent.KEYCODE_MEDIA_PAUSE : "tocar".equals(action) ? KeyEvent.KEYCODE_MEDIA_PLAY : "proxima".equals(action) ? KeyEvent.KEYCODE_MEDIA_NEXT : "anterior".equals(action) ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : 0;
        if (k == 0) return "Ação de mídia desconhecida."; if (k == KeyEvent.KEYCODE_MEDIA_PAUSE) host.ui("video_pause", ""); if (k == KeyEvent.KEYCODE_MEDIA_PLAY) host.ui("video_play", "");
        AudioManager m = app.getSystemService(AudioManager.class); long t = SystemClock.uptimeMillis();
        m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0)); m.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, k, 0)); return "Feito.";
    }
}
