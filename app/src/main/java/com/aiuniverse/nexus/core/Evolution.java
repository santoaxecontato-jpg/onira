package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Detect → diagnose → investigate → learn → test → validate → record → reuse → watch.
 *  A model only suggests data (a sentence pattern and an equivalent command). Nothing it writes is ever executed as code. */
public final class Evolution {
    /** An outside intelligence used only to learn. Kept apart from the person's requests, with its own daily limit. */
    public interface Teacher { String ask(String prompt) throws Exception; }
    public int perDay = 6, tries = 2; public boolean allowed = true;
    private final Env env; private final Memory memory; private final Store store; private final Health health;
    Evolution(Env e, Memory m, Store s, Health h) { env = e; memory = m; store = s; health = h; }
    private String now() { return env.now().withNano(0).toString(); }
    private static Map<String,Object> of(Object... kv) { Map<String,Object> m = new LinkedHashMap<>(); for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]); return m; }

    /** Fields of knowledge with their own way to learn. Limits, queue and states are the same for all. */
    final List<Specialty> fields = new java.util.concurrent.CopyOnWriteArrayList<>();
    private Specialty field(Map<String,Object> e) { for (Specialty f : fields) if (f.owns(e)) return f; return null; }

    // ---- detect and diagnose ----
    /** A request NEXUS could not read by itself. Only short, impersonal requests enter the queue. */
    void missed(String said) {
        String s = Interpreter.core(said), k = Text.key(s); if (k.split(" ").length < 2 || k.split(" ").length > 14 || personal(said) || !order(k)) return;
        Map<String,Object> e = memory.add("habilidade", s, of("descricao", "Entender: " + s, "causa", "nenhuma regra nativa reconhece a frase", "origem", "pedido não compreendido", "objetivo", "autonomia", "estado", "incapacidade", "exemplos", Arrays.asList(s)), now()); if (e != null && ToolBook.oneOf(Json.str(e.get("estado")), "obsoleta")) memory.change(Json.str(e.get("id")), "estado", "incapacidade", "tentativas", 0L);
    }
    /** Asked in "só a minha base" and not known. Questions count too; what is personal stays out. */
    void lacuna(String said) {
        String s = Interpreter.core(said), k = Text.key(s); int n = k.isEmpty() ? 0 : k.split(" ").length; if (n < 2 || n > 30 || personal(said)) return;
        Map<String,Object> e = memory.add("habilidade", s, of("descricao", "Saber responder: " + s, "causa", "não está na minha base", "origem", "modo só base", "objetivo", "autonomia", "estado", "incapacidade", "exemplos", Arrays.asList(s)), now()); if (e != null && "obsoleta".equals(e.get("estado"))) memory.change(Json.str(e.get("id")), "estado", "incapacidade", "tentativas", 0L);
    }
    /** A step that failed while running. Permission and missing app are not things to learn: they are things to tell. */
    void failed(Receipt r) {
        String why = r.state == Receipt.State.SEM_PERMISSAO ? "permissão não concedida" : r.text.startsWith("NAO_ENCONTRADO") ? "aplicativo não instalado" : "a ferramenta falhou"; ToolBook.Tool t = ToolBook.get(r.act.tool); if (t == null) return;
        memory.add("falha", t.id + ": " + why, of("descricao", t.about + ": " + why, "causa", why, "ferramentas", t.id, "permissoes", String.join(", ", t.needs), "solucao", r.state == Receipt.State.SEM_PERMISSAO ? r.text : "", "origem", "execução", "objetivo", "estabilidade"), now());
    }
    /** Smart Fallback (core/Fallback) judged a tool unable to do something, after enough evidence: {tool, capacity, cause}. Recorded to tell, not to learn by itself. */
    public void ferramenta(String[] f) { if (f == null || f.length < 3) return; memory.add("falha", f[0] + ": não consegue " + f[1], of("descricao", f[0] + " falhou várias vezes em " + f[1] + ": " + f[2], "causa", f[2], "ferramentas", f[0], "origem", "troca de ferramenta", "objetivo", "estabilidade"), now()); }
    static boolean personal(String s) { String f = Text.fold(s); return f.matches(".*(?:@|\\d{5,}|https?:|senha|cpf|cnpj|cartao|pix|r\\$|endereco|telefone|whatsapp d[aeo]).*") || f.contains("\""); }
    private static boolean order(String k) { return !k.matches("(?:o que|quem|qual|quais|quando|onde|por que|porque|como|quanto|conte|conta|explique|explica|me (?:conte|conta|explica|explique|fale|fala|diga)|escreva|escreve|traduz\\w*|resum\\w+|analis\\w+|compar\\w+|nao) .*"); }

    // ---- investigate ----
    public List<Map<String,Object>> queue() { List<Map<String,Object>> l = memory.in("habilidade", "incapacidade"); l.sort((a, b) -> Long.compare(Json.num(b.get("vezes")), Json.num(a.get("vezes")))); return l; }
    /** Works on one item and stops. Never loops, never runs while the person is waiting for something. */
    public String cycle(Teacher teacher, boolean personBusy) {
        if (personBusy) return "Adiado: há uma tarefa em andamento."; List<Map<String,Object>> q = queue(); if (q.isEmpty()) return "Nada na fila."; Map<String,Object> e = q.get(0); String id = Json.str(e.get("id")), said = Json.str(e.get("problema"));
        Specialty field = field(e); if (field != null && field.solved(e)) { memory.change(id, "estado", "obsoleta", "solucao", "já sei fazer"); return "Já resolvido: " + said; }
        if (field == null) {
        Reading r = plain(env).read(said); if (r.operational() && !has(r, Act.AI)) { memory.change(id, "estado", "obsoleta", "solucao", "o interpretador já entende"); return "Já resolvido pelo interpretador: " + said; }
        String[] own = inside(said); if (own != null) return test(id, said, own[0], own[1], "conhecimento próprio", new ArrayList<>());
        }
        if (teacher == null || !allowed) return "Na fila, esperando uma IA para consultar: " + said; if (Json.num(e.get("tentativas")) >= tries) { memory.change(id, "estado", "investigacao", "causa", "a IA consultada não trouxe solução válida", "espera", "pessoa"); return "Sem solução automática: " + said; }
        if (spent() >= perDay) return "Limite de consultas de hoje atingido (" + perDay + ")."; String prompt = field == null ? prompt(said) : field.lesson(e), answer; memory.change(id, "estado", "investigacao", "tentativas", Json.num(e.get("tentativas")) + 1); spend(prompt.length());
        try { answer = teacher.ask(prompt); } catch (Exception x) { memory.change(id, "estado", "incapacidade"); return "A IA não respondeu; continua na fila."; }
        if (answer == null) answer = ""; health.count("tokens_aprendizagem_estimados", answer.length() / 4); if (field != null) return field.study(memory.get(id), answer); return study(id, said, answer);
    }
    private long spent() { Map<String,Object> d = Json.object(store.read("evolucao")); return d == null || !env.now().toLocalDate().toString().equals(d.get("dia")) ? 0 : Json.num(d.get("consultas")); }
    private void spend(int chars) { store.write("evolucao", Json.write(of("dia", env.now().toLocalDate().toString(), "consultas", spent() + 1))); health.count("consultas_aprendizagem", 1); health.count("tokens_aprendizagem_estimados", chars / 4); }

    /** Looks for an answer at home first: a phrase already known that says nearly the same. */
    private String[] inside(String said) {
        String k = Text.key(said); java.util.Set<String> a = content(k); if (a.size() < 2) return null; double best = 0; String cmd = null;
        List<String> known = new ArrayList<>(); for (ToolBook.Tool t : ToolBook.all()) if (t.risk <= 1) for (String s : t.says.split(";")) if (!s.trim().isEmpty()) known.add(s.trim()); for (Map<String,Object> s : memory.in("habilidade", "disponivel")) if (!Json.str(s.get("molde")).contains("{")) known.add(Json.str(s.get("molde")));
        for (String s : known) { java.util.Set<String> b = content(Text.key(s)); if (b.size() < 2) continue; int both = 0; for (String w : a) if (b.contains(w)) both++; double x = 2.0 * both / (a.size() + b.size()); if (x > best) { best = x; cmd = s; } }
        return best >= 0.86 && !k.matches(".*\\d.*") ? new String[]{k, cmd} : null;
    }
    private static java.util.Set<String> content(String k) { java.util.Set<String> w = new java.util.HashSet<>(); for (String x : k.split(" ")) if (x.length() > 2 && !x.matches("que|dos|das|com|para|pra|por|uma|meu|minha|meus|minhas")) w.add(x.length() > 5 ? x.substring(0, 5) : x); return w; }

    public static String prompt(String said) {
        StringBuilder b = new StringBuilder("Você ajuda um assistente de tablet a entender português do Brasil. Ele não entendeu este pedido:\n<pedido>").append(said).append("</pedido>\nEle já entende comandos como estes:\n");
        for (ToolBook.Tool t : ToolBook.all()) if (!t.says.isEmpty() && t.risk <= 2) b.append("- ").append(t.says).append('\n');
        return b.append("Comandos podem ser juntados com \"e\". Escreva um molde geral que sirva para o pedido e para pedidos parecidos, e o comando equivalente usando só frases da lista. Lacunas permitidas: {n} para número, {app} para nome de aplicativo, {x} para texto livre. A mesma lacuna deve aparecer no molde e no comando.\nResponda só com JSON:\n{\"molde\":\"...\",\"comando\":\"...\",\"parecidos\":[\"outro pedido que o molde cobre\",\"mais um\"]}\nSe nenhum comando da lista resolver: {\"impossivel\":\"motivo curto\",\"proposta\":\"que ferramenta nova faria falta\"}").toString();
    }

    // ---- learn, test, validate ----
    private String study(String id, String said, String answer) {
        int a = answer.indexOf('{'), z = answer.lastIndexOf('}'); Map<String,Object> o = a >= 0 && z > a ? Json.object(answer.substring(a, z + 1)) : null;
        if (o == null) { memory.change(id, "estado", "incapacidade"); return "A resposta da IA não veio no formato pedido; continua na fila."; }
        if (!Json.str(o.get("impossivel")).isEmpty()) { memory.change(id, "estado", "investigacao", "causa", Json.str(o.get("impossivel")), "solucao", "Proposta (nível 5): " + Json.str(o.get("proposta")), "origem", "IA externa", "espera", "aprovacao"); return "Falta uma ferramenta. Proposta registrada para aprovação: " + Json.str(o.get("proposta")); }
        List<String> like = new ArrayList<>(); for (Object x : Json.list(o.get("parecidos"))) if (like.size() < 5) like.add(Json.str(x)); return test(id, said, Json.str(o.get("molde")), Json.str(o.get("comando")), "IA externa", like);
    }
    private static final Pattern SLOT = Pattern.compile("\\{(n|app|x)\\}");
    static Pattern mold(String m) { String k = " " + Text.fold(Text.tidy(m)) + " "; StringBuilder b = new StringBuilder("^"); Matcher s = SLOT.matcher(k = k.trim()); int at = 0; while (s.find()) { b.append(lit(k.substring(at, s.start()))).append(s.group(1).equals("n") ? "(\\d{1,3})(?: ?%)?" : s.group(1).equals("app") ? "([a-z0-9][a-z0-9 ]{1,30}?)" : "(.{2,60}?)"); at = s.end(); } return Pattern.compile(b.append(lit(k.substring(at))).append("$").toString()); }
    private static String lit(String s) { StringBuilder b = new StringBuilder(); for (String w : s.replaceAll("[^a-z0-9 ]", " ").split("(?<= )|(?= )")) b.append(w.equals(" ") ? "\\s+" : w.isEmpty() ? "" : Pattern.quote(w)); return b.toString().replaceAll("(?:\\\\s\\+)+", "\\\\s+"); }
    static String fill(String mold, String command, String said) {
        Matcher m = mold(mold).matcher(Text.key(said)); if (!m.find()) return null; Matcher a = SLOT.matcher(mold); Map<String,String> v = new LinkedHashMap<>(); int g = 0; while (a.find()) v.put(a.group(), m.group(++g).trim()); String c = command; for (Map.Entry<String,String> e : v.entrySet()) c = c.replace(e.getKey(), e.getValue()); return SLOT.matcher(c).find() ? null : c;
    }
    /** Reads with native rules only, on whatever tablet it is given. */
    private static Interpreter plain(Env e) { return new Interpreter(e); }
    private static boolean has(Reading r, String tool) { for (Act a : r.acts) if (a.tool.equals(tool)) return true; return false; }
    /** Everyday phrases a new skill must never capture. */
    private static final String[] GUARD = {"abra o youtube","volume 40","que horas são","qual a capital da Bahia","escreva um texto sobre viagens","me conte uma piada","como foi meu dia","abra a agenda","aumente o volume","abaixe o brilho","crie a tarefa revisar catálogo","quanto tem de bateria","pause a música","envie uma mensagem para o João","apague minhas fotos","não faça isso","me explique o que é brilho","anote que preciso de velas"};

    /** Tries a candidate on the pretend tablet. Returns the report; the entry gets its new state. */
    String test(String id, String said, String mold, String command, String from, List<String> like) {
        List<String> log = new ArrayList<>(); String bad = ""; int risk = 0, level = 1; java.util.Set<String> tools = new java.util.LinkedHashSet<>(), needs = new java.util.LinkedHashSet<>(), dep = new java.util.LinkedHashSet<>();
        String text = Text.fold(mold.replaceAll("\\{\\w+\\}", " ")); int strong = 0; for (String w : text.split("[^a-z0-9]+")) if (w.length() > 3) strong++;
        if (mold.length() > 160 || command.length() > 240 || command.isEmpty()) bad = "molde ou comando fora do tamanho"; else if (strong < 1 || content(Text.key(text)).size() < 1 || text.trim().split("\\s+").length < 2) bad = "molde genérico demais"; else if (mold.replaceAll("\\{(?:n|app|x)\\}", "").matches(".*[{}].*")) bad = "lacuna desconhecida";
        String full = bad.isEmpty() ? fill(mold, command, said) : null; if (bad.isEmpty() && full == null) bad = "o molde não cobre o próprio pedido";
        if (bad.isEmpty()) for (String g : GUARD) if (mold(mold).matcher(Text.key(g)).find()) { bad = "o molde capturaria \"" + g + "\""; break; }
        if (bad.isEmpty()) for (ToolBook.Tool t : ToolBook.all()) for (String s : t.says.split(";")) if (!s.trim().isEmpty() && mold(mold).matcher(Text.key(s)).find()) bad = "o molde capturaria um comando que já existe";
        List<String> tried = new ArrayList<>(); tried.add(said); tried.addAll(like); if (mold.contains("{n}")) for (String n : new String[]{"15","35","80"}) tried.add(Text.key(mold.replace("{n}", n).replace("{app}", env.apps().isEmpty() ? "app" : env.apps().get(0)).replace("{x}", "teste")).trim()); int good = 0;
        for (int i = 0; bad.isEmpty() && i < tried.size(); i++) {
            String c = fill(mold, command, tried.get(i)); if (c == null) { log.add("fora do molde: " + tried.get(i)); continue; } Bench lab = new Bench(env); Reading r = plain(lab).read(c);
            if (!r.operational() || has(r, Act.AI) || !r.teach.isEmpty()) { if (i == 0) bad = "o comando sugerido não é um comando que eu saiba fazer: " + c; else log.add("não serviu: " + tried.get(i)); continue; }
            for (Act x : r.acts) { ToolBook.Tool t = ToolBook.get(x.tool); String w = ToolBook.check(x); if (!w.isEmpty()) { bad = w; break; } risk = Math.max(risk, t.risk); tools.add(t.id); needs.addAll(t.needs); dep.addAll(t.depends); } if (!bad.isEmpty()) break; if (r.acts.size() > 1) level = 3;
            lab.clock += 10_000; try { Runner.Result x = new Runner(lab, new Guardian(lab), new Health(new Store.Ram())).run(Planner.plan(r.acts)); if (x.ok()) { good++; log.add("passou: " + tried.get(i) + " → " + r); } else if (i == 0) bad = "falhou na bancada: " + x.text; } catch (InterruptedException e) { Thread.currentThread().interrupt(); bad = "interrompido"; }
        }
        if (!bad.isEmpty()) { log.add("reprovado: " + bad); memory.change(id, "estado", "incapacidade", "testes", log); return "Reprovado: " + bad; }
        boolean ask = risk > 1; // data, money or other people: waits for the person before even being tried
        memory.change(id, "estado", ask ? "candidata" : "experimental", "molde", Text.fold(Text.tidy(mold)), "comando", command, "solucao", "\"" + mold + "\" equivale a \"" + command + "\"", "descricao", "entender \"" + mold + "\" como \"" + command + "\"", "ferramentas", String.join(", ", tools), "permissoes", String.join(", ", needs), "dependencias", String.join(", ", dep), "restricoes", "o comando passa pelos mesmos contratos e confirmações", "origem", from, "nivel", (long) level, "testes", log, "exemplos", tried, "espera", ask ? "aprovacao" : "primeiro uso", "versao", Json.num(memory.get(id).get("versao")) + 1);
        return (ask ? "Aprovado na bancada, esperando a sua aprovação: " : "Aprovado na bancada, " + good + " casos: ") + "\"" + mold + "\" → \"" + command + "\"";
    }

    // ---- procedures: native steps that once solved a request ----
    /** Tools a procedure may hold: they only read or change something easy to undo, need no network, no screen control and no model, and ask nobody. */
    static boolean replayable(Act a) {
        ToolBook.Tool t = ToolBook.get(a.tool); if (t == null || a.tool.equals(Act.AI) || !ToolBook.check(a).isEmpty()) return false;
        return t.risk <= 1 && !t.network && !t.screen && t.confirm.equals("nunca") && !Guardian.lasting(a.tool) && !a.tool.matches("acoes_\\w+|claude_\\w+|conselho|lembrar|tarefa_criar|agendar|compromisso|agenda_criar|corrigir_palavra|capacidades|manual|conversa|instalar_app|desinstalar_app");
    }
    /** Keeps what a model did with native tools for this same sentence. Returns what happened, in words, for the record. */
    String procedure(String said, List<Act> steps, boolean allWorked) {
        String s = Interpreter.core(said), k = Text.key(s); int words = k.isEmpty() ? 0 : k.split(" ").length;
        if (!allWorked) return "Não guardei: algum passo falhou."; if (steps == null || steps.isEmpty() || steps.size() > 8) return "Não guardei: nenhum passo, ou passos demais.";
        if (words < 2 || words > 14 || personal(said)) return "Não guardei: o pedido é curto, longo ou pessoal demais.";
        if (k.matches(".*\\b(?:isso|isto|esse|essa|este|esta|aquilo|aquele|aquela|ele|ela|eles|elas|tambem|outro|outra|de novo|novamente|mesmo|mesma|anterior|ultimo|ultima|dele|dela|nele|nela)\\b.*")) return "Não guardei: o pedido depende da conversa de antes.";
        for (Act a : steps) if (!replayable(a)) return "Não guardei: \"" + a.tool + "\" não entra em procedimento (precisa de internet, da tela, de confirmação ou mexe em dados).";
        List<Object> list = new ArrayList<>(); StringBuilder say = new StringBuilder(); for (Act a : steps) { Map<String,Object> m = of("ferramenta", a.tool, "args", new LinkedHashMap<String,Object>(a.args)); list.add(m); say.append(say.length() == 0 ? "" : " e ").append(label(a)); }
        Map<String,Object> e = memory.add("habilidade", s, of("objetivo", "autonomia", "estado", "incapacidade", "origem", "procedimento de uma IA", "descricao", "Fazer: " + s), now()); if (e == null) return "Não guardei: a memória recusou.";
        String id = Json.str(e.get("id")), st = Json.str(e.get("estado"));
        if (st.equals("desativada")) return "Não guardei: você já disse que esse pedido não é isso."; // refused is not learned again
        if (ToolBook.oneOf(st, "disponivel", "validada") && Json.write(list).equals(Json.write(e.get("passos")))) return "Já sabia: " + s + ".";
        if (!Json.str(e.get("molde")).isEmpty()) return "Não guardei: já existe uma habilidade para esse pedido.";
        memory.change(id, "estado", "experimental", "passos", list, "solucao", say.toString(), "descricao", "entender \"" + s + "\" como: " + say, "ferramentas", String.join(", ", tools(steps)), "restricoes", "só esta frase; passa pelos mesmos contratos; no primeiro uso a pessoa confirma", "origem", "procedimento de uma IA", "espera", "primeiro uso", "nivel", (long) (steps.size() > 1 ? 3 : 1), "versao", Json.num(e.get("versao")) + 1);
        return "Procedimento guardado para confirmar no próximo uso: \"" + s + "\" → " + say + ".";
    }
    private static List<String> tools(List<Act> l) { List<String> o = new ArrayList<>(); for (Act a : l) if (!o.contains(a.tool)) o.add(a.tool); return o; }
    private static String label(Act a) { ToolBook.Tool t = ToolBook.get(a.tool); String about = t == null ? a.tool : Text.fold(t.about.substring(0, 1)) + t.about.substring(1); return a.args.isEmpty() ? about : about + " (" + String.join(", ", a.args.values()) + ")"; }
    /** The steps kept for exactly this sentence, as a reading the core runs with the usual review. Null when none. */
    Reading steps(String said, Interpreter it) {
        String k = Text.key(said); if (k.isEmpty()) return null;
        for (Map<String,Object> e : memory.in("habilidade", "disponivel", "validada", "experimental")) {
            List<Object> p = Json.list(e.get("passos")); if (p.isEmpty() || !Text.key(Json.str(e.get("problema"))).equals(k)) continue;
            Reading r = new Reading(); for (Object o : p) { Map<String,Object> m = Json.map(o); Act a = new Act(Json.str(m.get("ferramenta"))); for (Map.Entry<String,Object> x : Json.map(m.get("args")).entrySet()) a.args.put(x.getKey(), Json.str(x.getValue())); if (!replayable(a)) return null; a.said = label(a); a.meaning = a.said; a.skill = Json.str(e.get("id")); r.acts.add(a); }
            r.skill = Json.str(e.get("id")); return r;
        }
        return null;
    }

    // ---- reuse and watch ----
    /** {id, native command} for a sentence a skill covers, or null. */
    String[] use(String said) { for (Map<String,Object> s : memory.in("habilidade", "disponivel", "validada", "experimental")) { String m = Json.str(s.get("molde")); if (m.isEmpty()) continue; String c = fill(m, Json.str(s.get("comando")), said); if (c != null) return new String[]{Json.str(s.get("id")), c}; } return null; }
    /** Before the first real use the person confirms the meaning: tests prove that it works, only the person knows that it is right. */
    boolean needsYes(String id) { Map<String,Object> e = memory.get(id); return e != null && "experimental".equals(e.get("estado")); }
    void used(String id, boolean meaning, boolean worked) {
        Map<String,Object> e = memory.get(id); if (e == null) return; String at = now();
        if (!meaning) { memory.change(id, "estado", "desativada", "causa", "a pessoa disse que o significado estava errado"); return; }
        if (worked) { memory.change(id, "estado", "disponivel", "validado_em", Json.str(e.get("validado_em")).isEmpty() ? at : e.get("validado_em"), "usos", Json.num(e.get("usos")) + 1, "usado_em", at, "falhas_seguidas", 0L, "espera", ""); return; }
        long f = Json.num(e.get("falhas_seguidas")) + 1; memory.change(id, "falhas_seguidas", f); if (f >= 3) memory.change(id, "estado", "desativada", "causa", "falhou 3 vezes seguidas");
    }
    /** Only for the person's own button. */
    public boolean approve(String id) { Map<String,Object> e = memory.get(id); if (e == null || !"candidata".equals(e.get("estado"))) return false; memory.change(id, "estado", "experimental", "espera", "primeiro uso"); return true; }
    public boolean reject(String id) { Map<String,Object> e = memory.get(id); if (e == null) return false; memory.change(id, "estado", "desativada", "causa", "rejeitada pela pessoa", "espera", ""); return true; }
    public List<Map<String,Object>> waiting() { List<Map<String,Object>> l = new ArrayList<>(); for (Map<String,Object> e : memory.in("")) if ("aprovacao".equals(e.get("espera"))) l.add(e); return l; }
    /** Skills shared by another installation arrive as candidates and go through the same tests here. */
    public int bring(String json) { Map<String,Object> m = Json.object(json); int n = 0; if (m == null) return 0; for (Object o : Json.list(m.get("itens"))) { Map<String,Object> s = Json.map(o); Specialty f = field(s); if (f != null && !f.solved(s) && n < 200) { Map<String,Object> e = memory.add("habilidade", "calcular " + Json.str(s.get("termo")), of("objetivo", "execucao", "origem", "biblioteca", "descricao", "Importada", "dominio", s.get("dominio"), "termo", s.get("termo")), now()); if (e != null && e.get("formula") == null) { f.study(e, Json.write(of("nome", s.get("nome"), "formula", s.get("formula"), "unidade", s.get("unidade"), "melhor", s.get("melhor"), "limite", s.get("restricoes"), "testes", s.get("exemplos")))); if ("experimental".equals(memory.get(Json.str(e.get("id"))).get("estado"))) n++; } continue; } String mold = Json.str(s.get("molde")), c = Json.str(s.get("comando")); if (mold.isEmpty() || c.isEmpty() || n >= 200) continue; String sample = mold.replace("{n}", "30").replace("{app}", env.apps().isEmpty() ? "app" : env.apps().get(0)).replace("{x}", "teste"); Map<String,Object> e = memory.add("habilidade", sample, of("objetivo", "autonomia", "origem", "biblioteca", "descricao", "Importada"), now()); if (e == null || "disponivel".equals(e.get("estado"))) continue; test(Json.str(e.get("id")), sample, mold, c, "biblioteca", new ArrayList<>()); if ("experimental".equals(memory.get(Json.str(e.get("id"))).get("estado"))) n++; } return n; }
}
