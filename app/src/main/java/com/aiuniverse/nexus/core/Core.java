package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** NEXUS Core: reads, plans, runs, reviews and remembers. Answers alone when it can and says clearly when a model is needed. */
public final class Core {
    /** What the core did with a request. */
    public static final class Answer {
        /** False: nothing was done here, send the whole request to a model. */ public boolean handled;
        public String text = ""; /** Part still to be answered by a model, after the native steps. */ public String forAi = ""; /** Facts for that model: what was already done. */ public String done = "";
        public Reading reading; public Runner.Result result; public long readMicros;
        /** Answered only with what she has inside ({@link SoBase}). */ public boolean soBase;
        /** In that mode: she did not know, and said so. */ public boolean naoSabe;
        /** Made with a company's own figures: it stays on the tablet (docs/SEGURANCA.md). */ public boolean reservado;
    }
    public static final int VERSION = 1;
    /** The person's commands, when that area is plugged in. */ Comandos comandos;
    private final Env env; private final Store store; public final Interpreter interpreter; public final Memory memory; public final Routines routines; public final Evolution evolution; public final Abilities abilities; public final Health health; private final Runner runner; private List<Receipt> last = new ArrayList<>();

    public Core(Env e, Store s) {
        env = e; store = s; health = new Health(s); memory = new Memory(s); routines = new Routines(s); evolution = new Evolution(e, memory, s, health); interpreter = new Interpreter(e); runner = new Runner(e, new Guardian(e), health); abilities = new Abilities(e, health, memory, routines); runner.self = abilities; manual = new Manual(e, interpreter::read); ToolBook.add(manual.tools()); interpreter.last = manual; runner.fields.add(manual);
        interpreter.routine = routines::find; interpreter.learned = evolution::use; interpreter.procedure = said -> evolution.steps(said, interpreter);
        learnField(anotacoes);
        interpreter.heard = w -> { for (Map<String,Object> m : memory.in("preferencia", "disponivel")) if (w.equals(m.get("errado"))) return Json.str(m.get("certo")); return null; };
    }
    /** Plugs a field of knowledge into this same mind. */
    public void learnField(Specialty f) { ToolBook.add(f.tools()); interpreter.fields.add(f); runner.fields.add(f); evolution.fields.add(f); }
    /** What the person asked OFOM to write down, read back without a model. */
    private final Anotacoes anotacoes = new Anotacoes();
    /** The notes the screen sends with each request ("- título: texto" per line). Kept in memory only; null leaves the last ones. */
    public void notes(String text) { anotacoes.set(text); }
    /** What she knows about herself: the last to be asked, before any model. */
    public final Manual manual;
    public void stop() { runner.stop(); }
    /** Business areas answered by rules and formulas; each one is loaded at its first request. */
    private final java.util.function.BiFunction<String,java.time.LocalDate,String> academia = academy();
    /** Found by name, so the core also builds and runs without that folder. */
    @SuppressWarnings("unchecked") private static java.util.function.BiFunction<String,java.time.LocalDate,String> academy() {
        try { return (java.util.function.BiFunction<String,java.time.LocalDate,String>) Class.forName("com.aiuniverse.nexus.core.academia.Academia").getDeclaredConstructor().newInstance(); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e) { return null; }
    }
    /** Facts the NEXUS screen sends to the core (today: "projetos"). Data only; it is never read as an order. */
    public void facts(String name, String json) { if (name.matches("projetos") && json != null && json.length() < 400_000 && Json.object(json) != null) store.write("tela." + name, json); }
    public String memoryText(String name) { return store.read("tela." + name); }

    /** @param canAsk a model is available for what is left. Only the person's own words may come in here, never text from a page, file or model. */
    public Answer handle(String said, boolean canAsk) throws InterruptedException { return handle(said, canAsk, new ArrayList<>()); }
    /** @param doubts words the voice module was not sure about: what writes to the agenda is then read back to the person first. */
    public Answer handle(String said, boolean canAsk, List<String> doubts) throws InterruptedException {
        runner.doubts.clear(); for (String d : doubts) if (!Text.key(d).isEmpty()) runner.doubts.add(Text.key(d));
        return decide(said, canAsk);
    }
    /** A request that was scheduled before never enters "só base" just because the person is testing now. */
    public Answer handle(String said, boolean canAsk, List<String> doubts, boolean agendado) throws InterruptedException {
        if (!agendado || SoBase.ler(said).pede) return handle(said, canAsk, doubts);
        runner.doubts.clear(); for (String d : doubts) if (!Text.key(d).isEmpty()) runner.doubts.add(Text.key(d));
        return geral(new Answer(), said, canAsk);
    }

    /* ---- "só a minha base" (core/SoBase) ---- */
    private String anterior = ""; private java.time.LocalDateTime quandoAnterior;
    private java.time.LocalDateTime ate(String chave) { String s = store.read(chave); try { return s == null || s.isEmpty() ? null : java.time.LocalDateTime.parse(s); } catch (java.time.format.DateTimeParseException e) { return null; } }
    private boolean vale(String chave) { java.time.LocalDateTime t = ate(chave); return t != null && env.now().isBefore(t) && !env.now().plusMinutes(SoBase.MINUTOS + 1).isBefore(t); }
    /** Seconds the mode still stays on; 0 when it is off. */
    public long soBaseSegundos() { return vale("sobase.ate") ? Math.max(1, java.time.Duration.between(env.now(), ate("sobase.ate")).getSeconds()) : 0; }
    /** Will this sentence be answered by the mode (or change it)? Asked before anything else looks at the request. */
    public boolean soBaseVale(String said) { SoBase.Pedido p = SoBase.ler(said); if (p.academia && routines.find("academia") != null && soBaseSegundos() == 0) return false; return p.pede || p.desligar && (soBaseSegundos() > 0 || Text.key(said).contains("modo")) || soBaseSegundos() > 0 || vale("sobase.proxima"); }

    @SuppressWarnings("try") // the lock only has to stay closed while the block runs
    private Answer decide(String said, boolean canAsk) throws InterruptedException {
        if (!soBaseVale(said)) { anterior = said; quandoAnterior = env.now(); return geral(new Answer(), said, canAsk); }
        try (SoBase.Janela j = SoBase.fechar()) { return soBase(said); }
    }
    private Answer soBase(String said) throws InterruptedException {
        SoBase.Pedido p = SoBase.ler(said); Answer o = new Answer(); o.soBase = true; o.handled = true;
        if (p.desligar) { boolean estava = soBaseSegundos() > 0 || vale("sobase.proxima"); store.write("sobase.ate", ""); store.write("sobase.proxima", "");
            o.text = estava ? "Modo só base desligado. Voltei a poder consultar de fora quando precisar." : "O modo só base já está desligado.";
            if (!p.resto.isEmpty()) o.text += " Peça de novo o resto, se ainda quiser."; o.soBase = false; return o; }
        if (p.ligar) { store.write("sobase.ate", env.now().plusMinutes(SoBase.MINUTOS).toString()); store.write("sobase.proxima", "");
            if (p.resto.isEmpty() && !p.opiniao && !p.capacidade) { o.text = p.academia ? "Academia ligada por " + SoBase.MINUTOS + " minutos: respondo só com o que está em mim, sem IA de fora e sem internet. Pode perguntar. Para voltar, diga \"desligue a academia\"." : "Modo só base ligado por " + SoBase.MINUTOS + " minutos: respondo só com o que está em mim, sem IA de fora e sem internet. Para voltar, diga \"desligue o modo só base\"."; return o; } }
        String resto = p.pede ? p.resto : Text.tidy(said);
        if (p.pede && resto.isEmpty()) {
            boolean antes = !anterior.isEmpty() && quandoAnterior != null && env.now().isBefore(quandoAnterior.plusMinutes(5));
            if ((p.opiniao || p.capacidade) && antes) resto = anterior;
            else { if (soBaseSegundos() == 0) store.write("sobase.proxima", env.now().plusMinutes(5).toString());
                o.text = p.opiniao || p.capacidade ? "Só base. Sobre o quê? Diga o assunto, que eu respondo só com o que está em mim." : "Só base. Pode perguntar: a próxima eu respondo só com o que está em mim."; return o; }
        }
        ligadoAntes = !p.pede && soBaseSegundos() > 0;
        store.write("sobase.proxima", ""); anterior = resto; quandoAnterior = env.now();
        // Undoing is her own, in this mode too.
        if (Text.key(resto).matches("(?:desfaz|desfaca|desfazer)(?: isso| tudo| o que fez)?")) { Answer u = undo(o); u.text = "Só base. " + u.text; return u; }
        return p.capacidade && !p.opiniao ? consigo(o, resto) : sabendo(o, resto, p.opiniao, p.capacidade);
    }
    /** "Consegue fazer isso?": says whether there is a tool or knowledge of her own for it. Nothing runs. */
    private Answer consigo(Answer o, String pedido) throws InterruptedException {
        Reading r = interpreter.read(pedido); o.reading = r; List<Act> acts = r.routine.isEmpty() ? r.acts : routines.steps(r.routine, env.now());
        List<String> sim = new ArrayList<>(); boolean fora = r.toAi;
        for (Act a : acts) { if (externa(a)) { fora = true; continue; } if (a.tool.equals("manual") || Conversa.is(a)) continue; ToolBook.Tool t = ToolBook.get(a.tool); if (t != null) sim.add(t.about); }
        if (!sim.isEmpty() && !fora) { o.text = "Só base. Consigo, com as minhas próprias ferramentas: " + String.join("; ", sim) + ". É só pedir; não fiz nada agora."; return o; }
        return sabendo(o, pedido, true, true);
    }
    private static boolean externa(Act a) { ToolBook.Tool t = ToolBook.get(a.tool); return SoBase.externa(a.tool) || t != null && t.network; }
    /** Answers with what is inside, saying from which part; otherwise says it does not know and keeps the gap. */
    private Answer sabendo(Answer o, String pedido, boolean soPerguntou, boolean tambemConsegue) throws InterruptedException {
        Reading r = interpreter.read(pedido); o.reading = r; o.readMicros = r.micros;
        if (!r.question.isEmpty()) { o.text = "Só base. " + r.question; return o; }
        if (!r.teach.isEmpty() && !soPerguntou) { o.text = "Só base. " + teach(r.teach, r.teachBody, Text.key(pedido).matches(".*\\bcomando\\b.*")); return o; }
        List<Act> acts = r.routine.isEmpty() ? r.acts : routines.steps(r.routine, env.now());
        // "O que você acha": only what reads may run; an opinion never changes anything.
        List<Act> podem = new ArrayList<>(); boolean faltou = false;
        for (Act a : acts) { ToolBook.Tool t = ToolBook.get(a.tool); if (externa(a) || soPerguntou && (t == null || t.risk > 0)) faltou = true; else podem.add(a); }
        if (academia != null && (r.toAi || podem.isEmpty())) { String own = academia.apply(pedido, env.now().toLocalDate()); if (own != null) { o.reservado = usouCadastro(); o.text = "Só base. " + daArea() + ": " + own; health.count("nativas", 1); health.count("consultas_evitadas", 1); health.save(true); return o; } }
        if (r.toAi || podem.isEmpty()) return naoSei(o, pedido, tambemConsegue);
        if (!r.skill.isEmpty() && evolution.needsYes(r.skill) && !env.confirm("Entendi \"" + pedido.trim() + "\" como algo que aprendi. É isso?")) { evolution.used(r.skill, false, false); o.text = "Só base. Certo, não fiz nada e não vou mais entender assim."; return o; }
        List<Act> plan = r.routine.isEmpty() ? Planner.plan(podem) : podem; Runner.Result x = runner.run(plan); o.result = x; last = x.receipts;
        List<Act> did = new ArrayList<>(); for (Receipt c : x.receipts) if (c.state.done()) did.add(c.act); if (!did.isEmpty()) interpreter.remember(did);
        if (!r.skill.isEmpty()) evolution.used(r.skill, true, x.ok());
        boolean conversa = plan.size() == 1 && Conversa.is(plan.get(0));
        o.text = "Só base. " + (conversa ? "" : (r.skill.isEmpty() ? origem(plan) : "Do que aprendi com você") + ": ") + x.text;
        if (faltou || !x.forAi.isEmpty()) { o.text += " O resto" + (x.forAi.isEmpty() ? "" : ", \"" + x.forAi + "\",") + " eu não sei responder só com a minha base."; o.naoSabe = true; evolution.lacuna(x.forAi.isEmpty() ? pedido : x.forAi); }
        health.count("nativas", 1); health.save(true); return o;
    }
    private volatile boolean ligadoAntes; private static final java.util.regex.Pattern ORDEM = java.util.regex.Pattern.compile("^(?:(?:fom|ofom|por favor|voce|vc|pode|quero que|me) )*(?:abr|entr|toc|toqu|cri|faz|fac|mand|envi|instal|baix|post|public|edit|pesquis|procur|escrev|coloc|coloqu|mostr|mud|troc|lig|deslig|ativ|agend|marc|marqu|us|apert|cliqu|clic|grav|tir|compr|respond|aprend|pergunt)\\w*\\b.*");
    private Answer naoSei(Answer o, String pedido, boolean tambemConsegue) throws InterruptedException {
        // The mode was left on and this is an order, not a test of knowledge: she offers the way out instead of refusing (Lucca, 02/01/2027).
        if (ligadoAntes && ORDEM.matcher(Text.key(pedido)).matches() && env.confirm("O modo só base está ligado e isso eu ainda não sei fazer sozinha. Desligo o modo e faço com ajuda?")) { store.write("sobase.ate", ""); store.write("sobase.proxima", ""); o.handled = false; o.soBase = false; return o; }
        o.naoSabe = true; evolution.lacuna(pedido);
        String perto = academia instanceof Conhecido ? ((Conhecido) academia).perto(pedido) : "";
        if (perto.isEmpty()) { String t = manual.perto(pedido); if (!t.isEmpty()) perto = "o assunto \"" + t + "\" do meu manual"; }
        o.text = "Só base. Isso eu não sei responder só com a minha base" + (tambemConsegue ? ", nem tenho ferramenta própria para fazer" : "") + ". "
            + (perto.isEmpty() ? "O que eu tenho em mim: tributos, trabalho e RH, finanças, gestão, o tablet e como eu funciono." : "O mais perto que sei é " + perto + ".")
            + " Anotei como lacuna para aprender." + (ligadoAntes ? " O modo só base está ligado por mais " + Math.max(1, soBaseSegundos() / 60) + " minutos; para desligar, diga: desligue o modo só base." : "");
        return o;
    }
    private String daArea() {
        switch (academia instanceof Conhecido ? ((Conhecido) academia).area() : "") { case "tributario": return "Da minha área tributária"; case "trabalhista": return "Da minha área de trabalho e RH"; case "cfo": return "Da minha área de finanças"; case "conhecimento": return "Do meu conhecimento de gestão"; case "academia": return "Dos meus limites"; default: return "Da minha academia de negócios"; }
    }
    /** The only answer of hers that still goes on to a model: something asked to be opened that is not an application here ("abra a planilha de vendas").
     *  An application is hers, installed or not, and so is everything else she did, tried or explained. */
    public static boolean talvezIa(String said, Answer a) {
        if (a.soBase || a.result == null || a.result.receipts.size() != 1) return false; Receipt r = a.result.receipts.get(0);
        return r.text.startsWith("NAO_ENCONTRADO") && r.act.tool.equals("abrir_app") && !Aplicativos.certo(said, r.act.arg("nome"));
    }
    private static String origem(List<Act> plan) {
        String t = plan.get(0).tool; ToolBook.Tool c = ToolBook.get(t);
        if (t.equals("manual") || t.equals("capacidades")) return "Do meu manual";
        if (t.startsWith("fin_")) return "Das suas finanças guardadas no tablet";
        if (c != null && c.area.equals("Negócios")) return "Da minha parte de empresas";
        if (t.startsWith("acoes_")) return "Das suas ações recomendadas";
        if (t.startsWith("android_")) return "Do meu guia do Android";
        if (t.startsWith("anotac")) return "Das suas anotações";
        if (t.equals("conta")) return "Conta que eu mesma fiz";
        if (t.startsWith("agenda") || t.equals("compromisso")) return "Da sua agenda no tablet";
        return "Com as minhas próprias ferramentas";
    }

    private Answer geral(Answer o, String said, boolean canAsk) throws InterruptedException {
        String k = Text.key(Interpreter.strip(Text.tidy(said)));
        if (k.matches("(?:desfaz|desfaca|desfazer)(?: isso| tudo| o que fez)?|volt(?:a|e|ar) (?:como|ao que) (?:estava|era)(?: antes)?")) return undo(o);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(apag|exclu|remov|delet|desativ|ativ|reativ|deslig)\\w* (?:a |o |minha |meu )?(rotina|comando) (.{3,40})$").matcher(k);
        if (m.find()) { String what = m.group(2), n = m.group(3); boolean cmd = what.equals("comando"), off = m.group(1).matches("desativ|deslig"), kill = m.group(1).matches("apag|exclu|remov|delet"), ok;
            if (reserved(n)) { o.handled = true; o.text = "\"" + n + "\" é um comando fixo da OFOM: não dá para excluir nem desligar por aqui. O Comando WhatsApp se desliga dizendo \"parar comando WhatsApp\"."; return o; }
            if (!kill && !off && routines.find(n) != null) ok = false; else { if (kill && !env.confirm("Excluir " + (cmd ? "o comando" : "a rotina") + " \"" + n + "\"?")) { o.handled = true; o.text = cmd ? "Mantive o comando." : "Mantive a rotina."; return o; } ok = kill ? routines.remove(n) : routines.enable(n, !off); if (!ok) { o.handled = true; o.text = "Não achei " + (cmd ? "o comando" : "a rotina") + " \"" + n + "\"."; return o; } }
            if (ok) { o.handled = true; o.text = (cmd ? "Comando " : "Rotina ") + (kill ? "excluíd" : off ? "desativad" : "ativad") + (cmd ? "o" : "a") + ": " + n + "."; return o; } }
        String tell = explain(k); if (tell != null) { o.handled = true; o.text = tell; return o; }
        Reading r = interpreter.read(said); o.reading = r; o.readMicros = r.micros; health.time(r.micros);
        if (!r.question.isEmpty()) { o.handled = true; o.text = r.question; return o; }
        if (!r.teach.isEmpty()) { o.handled = true; o.text = teach(r.teach, r.teachBody, k.matches(".*\\bcomando\\b.*")); return o; }
        List<Act> acts = r.routine.isEmpty() ? r.acts : routines.steps(r.routine, env.now());
        // Business Academy (core/academia): only what no native rule understood, and always before an outside model.
        if (academia != null && (r.toAi || acts.isEmpty() || acts.size() == 1 && acts.get(0).tool.equals(Act.AI))) { String own = academia.apply(said, env.now().toLocalDate()); if (own != null) { o.handled = true; o.reservado = usouCadastro(); o.text = own; health.count("nativas", 1); health.count("consultas_evitadas", 1); health.save(true); return o; } }
        if (r.toAi || acts.isEmpty()) { evolution.missed(said); return offline(o, said); }
        boolean ai = false; for (Act a : acts) ai |= a.tool.equals(Act.AI); if (ai && !canAsk && acts.size() == 1) return o;
        if (!r.skill.isEmpty() && evolution.needsYes(r.skill)) { StringBuilder b = new StringBuilder(); for (Act a : acts) b.append(b.length() == 0 ? "" : " e ").append(a.meaning.isEmpty() ? a.said : a.meaning); if (!env.confirm("Entendi \"" + said.trim() + "\" como: " + b + ". É isso?")) { evolution.used(r.skill, false, false); o.handled = true; o.text = "Certo, não fiz nada e não vou mais entender assim."; return o; } }
        List<Act> plan = r.routine.isEmpty() ? Planner.plan(acts) : acts; Runner.Result x = runner.run(plan); o.result = x; o.handled = true; o.text = r.routine.isEmpty() ? x.text : x.text + failures(x); o.forAi = x.forAi; o.done = x.done();
        if (!o.forAi.isEmpty() && "0".equals(env.probe("rede")) && !"1".equals(env.probe("ia_sem_internet"))) { o.text = (o.text + " O resto, \"" + o.forAi + "\", precisa de internet, e o tablet está sem conexão.").trim(); o.forAi = ""; } // the native part is done; nothing waits for a network that is not there
        if (x.receipts.isEmpty() && x.forAi.isEmpty()) return o;
        // "Obrigado" is not work: it does not enter the autonomy number, and "desfaz" and "de novo" still mean what was done before it.
        if (plan.size() == 1 && Conversa.is(plan.get(0))) { health.count("consultas_evitadas", 1); health.save(true); return o; }
        last = x.receipts; List<Act> did = new ArrayList<>(); for (Receipt c : x.receipts) { if (c.state.done() && comandos != null && c.act.tool.equals("relatorio_dia")) comandos.rodou(c.act.tool); if (c.state.done()) did.add(c.act); else if (c.state == Receipt.State.FALHOU || c.state == Receipt.State.SEM_PERMISSAO) evolution.failed(c); } if (!did.isEmpty()) interpreter.remember(did);
        if (!x.cancelled) { health.count("nativas", 1); if (x.ok()) health.count("nativas_certas", 1); if (x.forAi.isEmpty()) health.count("consultas_evitadas", 1); } if (!r.skill.isEmpty()) evolution.used(r.skill, true, x.ok()); health.save(true); return o;
    }
    /** Without internet a model cannot answer: say so at once instead of waiting for every provider to time out. A computer bridge on the same network still counts. */
    private Answer offline(Answer o, String said) {
        if (!"0".equals(env.probe("rede")) || "1".equals(env.probe("ia_sem_internet"))) return o;
        o.handled = true; o.text = "Estou sem internet, e isso precisa de uma inteligência de fora. Sem internet eu faço volume, brilho, aplicativos, anotações, agenda, contas, finanças, empresas, comandos e perguntas sobre mim."; health.count("sem_internet", 1); return o;
    }
    /** A model solved this request using only native tools, every one of them worked, and nothing was said against it.
     *  It is kept as a procedure for this same sentence; the first time it is reused the person confirms what it does. Dangerous steps, personal words and failures are never learned. */
    public String learnProcedure(String said, List<Act> steps, boolean allWorked) { return evolution.procedure(said, steps, allWorked); }
    /** Says at the end which steps of a command did not work: the others went on. */
    private static String failures(Runner.Result x) {
        if (x.cancelled) return ""; List<String> bad = new ArrayList<>(); for (int i = 0; i < x.receipts.size(); i++) { Receipt c = x.receipts.get(i); if (!c.state.done() && c.state != Receipt.State.PULADO) bad.add((i + 1) + ", " + Runner.label(c.act)); }
        return bad.isEmpty() ? "" : " No fim: " + bad.size() + (bad.size() == 1 ? " passo não deu certo: " : " passos não deram certo: ") + String.join("; ", bad) + ".";
    }
    /** An area of knowledge that can also say which part answered and what it knows nearby. */
    public interface Conhecido { String area(); String perto(String said); /** The last answer had a company's registration in hand. */ default boolean reservado() { return false; }
        /** What is known about the subject named in the request, or "". */ default String trecho(String said) { return ""; } }
    /** What her own Academy knows about the subject of this request, to go along with it to a model that may not know it. */
    public String sabe(String said) { return academia instanceof Conhecido ? ((Conhecido) academia).trecho(said) : ""; }
    private boolean usouCadastro() { return academia instanceof Conhecido && ((Conhecido) academia).reservado(); }
    /** Tools whose answer brings e-mail subjects, appointments, notes or what the person asked to do later. */
    public static boolean pessoal(String tool) { return tool.matches("relatorio_dia|ler_painel|agenda_listar|anotacoes|app_fazer|agendadas|claude_status|projetos|comando_listar|compromisso|agendada_mudar"); }
    /** True when the answer carries something personal, the company's figures or the recommended actions: it never goes to a model, not even later as conversation. */
    public static boolean soNoTablet(Answer a) {
        if (a == null) return false; if (a.reservado) return true; if (a.result == null) return false;
        for (Receipt r : a.result.receipts) { String t = r.act.tool; ToolBook.Tool b = ToolBook.get(t); if (t.startsWith("acoes_") || pessoal(t) || b != null && b.area.equals("Negócios") && !t.matches("saber_negocio|buscar_concorrentes|concorrentes_ver")) return true; }
        return false;
    }
    private static boolean reserved(String name) { return Routines.name(name).matches("(?:do )?whats ?app|(?:do )?whats|relatorio do dia"); }

    /** Saves a command from the person's own sentence, spoken or typed on the screen. A name starting with "+" adds steps to an existing one. */
    public String teach(String name, String body, boolean command) throws InterruptedException {
        boolean add = name.startsWith("+"); if (add) name = name.substring(1); String what = command ? "Comando" : "Rotina";
        if (reserved(name)) return "\"" + name + "\" é um comando fixo da OFOM. Escolha outro nome.";
        if (add) { String old = routines.sentence(name); if (old == null) return "Não achei o comando \"" + name + "\"."; body = old + ", " + body; }
        if (Text.key(body).matches(".*\\bcomando (?:do )?whats.*")) return "Não salvei: o Comando WhatsApp só liga quando você manda, nunca dentro de outro comando.";
        Reading steps = interpreter.read(body), alone = interpreter.read(name);
        // "abrir loja" reads as "open the app called loja": with no such app it is free to be a command's name.
        boolean free = alone.acts.size() > 0; for (Act a : alone.acts) free &= Conversa.is(a) || a.tool.equals("manual") || a.tool.equals("abrir_app") && env.app(a.arg("nome")) == null; if (free || Routines.name(name).equals(Comandos.ABRIR_LOJA)) alone = new Reading(); // the person asked for this name, even where "loja" is also an app
        if (!steps.operational() && steps.teach.isEmpty()) {
            List<String> no = new ArrayList<>(); for (String p : body.split("\\s*[,;]\\s*|\\s+e\\s+|\\s+depois\\s+")) if (!p.trim().isEmpty() && !interpreter.read(p).operational()) no.add(p.trim());
            boolean risky = Text.key(String.join(" ", no)).matches(".*\\b(?:envi\\w+|mand\\w+|compr\\w+|pag\\w+|pix|apag\\w+|exclu\\w+|delet\\w+|instal\\w+|desinstal\\w+|whats\\w*)\\b.*");
            return "Não salvei: nem todos os passos dão para colocar em um comando." + (no.isEmpty() ? "" : " Não deu: " + String.join("; ", no) + ".") + (risky ? " Exclusão, envio, compra, instalação e o Comando WhatsApp ficam de fora." : "");
        }
        String err = routines.save(name, body, steps, alone, env.now().withNano(0).toString(), env.now().toLocalDate()); if (!err.isEmpty()) return err;
        StringBuilder b = new StringBuilder(); for (Act a : Planner.plan(steps.acts)) b.append(b.length() == 0 ? "" : ", ").append(a.said); health.count("rotinas_criadas", 1);
        return what + " \"" + name + "\" salv" + (command ? "o" : "a") + ": " + b + ". É só dizer o nome.";
    }
    private static final String ROUTINE = "(?:(?:a |o |minha |meu |da |do |de )*(?:(?:rotina|comando) )?(?:chamada |de nome )?)(.{3,40}?)";
    private static final java.util.regex.Pattern TELLS = java.util.regex.Pattern.compile("^(?:me )?(?:(?:diga |conte |fale |mostre )?o que (?:e que )?(?:faz|tem n|acontece n|contem) ?" + ROUTINE + "|(?:diga |conte )?o que " + ROUTINE + " faz|(?:explique|explica|descreva|descreve|detalhe|como funciona|como e) " + ROUTINE + "|(?:quais (?:sao )?|mostre |diga |leia )?(?:os )?passos d" + ROUTINE + ")$"),
        TRIES = java.util.regex.Pattern.compile("^(?:me )?(?:(?:ensai(?:e|a|ar)|simul(?:e|a|ar)|fac?a (?:um |o )?ensaio d) ?" + ROUTINE + "|(?:test(?:e|a|ar)|rod(?:e|a|ar)|pass(?:e|a|ar)) " + ROUTINE + " (?:sem (?:executar|fazer|rodar|mudar|mexer)(?: (?:nada|em nada))?|so para (?:ver|testar)))$");
    /** "O que faz a rotina X" and "ensaie a rotina X". Only reads: no tool runs and the count of uses stays the same. Null when it is not about a routine. */
    private String explain(String k) {
        boolean dry = false; java.util.regex.Matcher m = TELLS.matcher(k); if (!m.matches()) { m = TRIES.matcher(k); dry = true; if (!m.matches()) return null; }
        String n = ""; for (int i = 1; i <= m.groupCount(); i++) if (m.group(i) != null) n = m.group(i); String text = routines.describe(n, env, dry);
        return text != null || !k.matches(".*\\b(?:rotina|comando)\\b.*") ? text : "Não achei a rotina \"" + n + "\"." + (routines.names().isEmpty() ? " Você ainda não criou rotinas." : " Suas rotinas: " + String.join("; ", routines.names()) + ".");
    }
    /** One tool a model asked for, among those only the core has. Same contract and review; anything above risk 1 needs the person's yes. */
    public String fromModel(Act a) throws InterruptedException {
        String bad = ToolBook.check(a); if (!bad.isEmpty()) return "Bloqueado: " + bad; ToolBook.Tool t = ToolBook.get(a.tool); a.direct = false; a.said = t.about;
        if ((t.risk > 1 || Guardian.lasting(a.tool)) && !(a.tool.equals("agendada_mudar") && a.arg("op").equals("cancelar")) /* asks by itself, naming the action */ && !env.confirm(t.about + ": " + String.join(", ", a.args.values()) + "?")) return "A pessoa não autorizou. Não tente de novo; siga sem isso ou encerre.";
        runner.doubts.clear(); Runner.Result r = runner.run(java.util.Collections.singletonList(a)); last = r.receipts; return r.text + (r.ok() ? "" : " (não foi feito)");
    }
    /** The engine tells when a request that asks for action had to go to a model, so the autonomy number stays honest. */
    public void wentToAi(String said) { if (!Text.key(said).matches("(?:o que|quem|qual|quais|quando|onde|por que|porque|como|quanto|conte|conta|explique|explica|me (?:conte|conta|explica|explique)|escreva|escreve) .*")) health.count("operacionais_ia", 1); else health.count("conversas_ia", 1); }

    private Answer undo(Answer o) throws InterruptedException {
        // A sale or a bill is undone by the ledger itself, which also drops its reminder.
        for (int i = last.size() - 1; i >= 0; i--) { Receipt r = last.get(i); if (r.state.done() && r.act.tool.matches("fin_lancar|fin_baixa|fin_regra")) { Act a = new Act("fin_desfazer"); a.said = "desfazer o lançamento"; o.handled = true; o.result = runner.run(java.util.Collections.singletonList(a)); last = new ArrayList<>(); o.text = o.result.text; return o; } }
        o.handled = true; List<Act> back = new ArrayList<>(); List<String> no = new ArrayList<>();
        for (int i = last.size() - 1; i >= 0; i--) { Receipt r = last.get(i); if (!r.state.done()) continue; ToolBook.Tool t = ToolBook.get(r.act.tool); if (!t.undo.isEmpty() && !r.before.isEmpty()) { Act a = new Act(r.act.tool, "nivel", r.before); a.said = "voltar " + (r.act.tool.equals("brilho") ? "o brilho" : "o volume"); back.add(a); } else if (t.risk > 0 && !t.screen) no.add(r.act.said); }
        if (back.isEmpty()) { o.text = "Não há nada recente que eu consiga desfazer."; return o; } o.result = runner.run(back); last = new ArrayList<>(); o.text = "Desfiz. " + o.result.text + (no.isEmpty() ? "" : " Isto eu não consigo desfazer: " + String.join("; ", no) + "."); return o;
    }
    /** Teaches the right spelling of a word heard wrong. Numbers are never accepted. */
    public boolean teachWord(String wrong, String right) { String a = Text.key(wrong), b = Text.key(right); if (!a.matches("[a-z]{3,30}") || !b.matches("[a-z ]{2,40}")) return false; Map<String,Object> m = new LinkedHashMap<>(); m.put("objetivo", "experiencia"); m.put("estado", "disponivel"); m.put("errado", a); m.put("certo", b); m.put("pessoal", true); m.put("origem", "correção da pessoa"); m.put("descricao", "\"" + a + "\" quer dizer \"" + b + "\""); return memory.add("preferencia", "palavra " + a, m, env.now().withNano(0).toString()) != null; }

    /** Numbers for the NEXUS Evolution panel. Only counted facts; what has no data yet comes as -1 or empty. */
    public String panel() {
        Map<String,Object> o = new LinkedHashMap<>(); o.put("versao", VERSION); o.put("autonomia", health.autonomy()); o.put("pedidos_nativos", health.get("nativas")); o.put("nativos_certos", health.get("nativas_certas")); o.put("pedidos_ia", health.get("operacionais_ia")); o.put("consultas_evitadas", health.get("consultas_evitadas")); o.put("consultas_aprendizagem", health.get("consultas_aprendizagem")); o.put("tokens_aprendizagem_estimados", health.get("tokens_aprendizagem_estimados")); o.put("leitura_us_p50", health.percentile(50)); o.put("leitura_us_p95", health.percentile(95));
        Map<String,Object> s = new LinkedHashMap<>(); for (String x : Memory.STATES) s.put(x, memory.in("habilidade", x).size()); o.put("habilidades", s); o.put("fila", evolution.queue()); o.put("aguardando", evolution.waiting()); List<Object> g = new ArrayList<>(memory.in("habilidade", "disponivel", "experimental")); o.put("aprendidas", g); o.put("falhas", memory.in("falha")); o.put("rotinas", Json.object(routines.export())); o.put("memoria_bytes", memory.bytes()); o.put("memoria_limite", memory.limit()); o.put("capacidades", abilities.table()); return Json.write(o);
    }
}
