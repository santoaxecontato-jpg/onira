package com.aiuniverse.nexus.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/** What OFOM knows about herself, asked in many ways. The knowledge is in resources/onira/manual: how she works, the tools she knows, other ways of asking.
 *  Read only after every other rule gave up and before a model is called, so it never takes a sentence that already worked. How to add a subject: docs/MANUAL.md. */
public final class Manual implements Specialty {
    static final class Topic { String id, title, answer, needs = "", tool = ""; final List<Set<String>> asks = new ArrayList<>(); }
    static final class Way { String tool; final Map<String,String> args = new LinkedHashMap<>(); final List<Set<String>> asks = new ArrayList<>(); }
    private final Env env; private final Function<String,Reading> reader; private volatile Base base;
    /** @param r reads a sentence with the rules, so "você consegue…" is answered by what the tools really accept */
    public Manual(Env e, Function<String,Reading> r) { env = e; reader = r; }

    /* ---- the files, read once and only when first needed ---- */
    static final class Base { final Map<String,Topic> topics = new LinkedHashMap<>(), tools = new LinkedHashMap<>(); final Map<String,Topic> names = new HashMap<>(); final List<Way> ways = new ArrayList<>(); final Map<String,Integer> seen = new HashMap<>(); int phrases; }
    private Base base() { Base b = base; if (b == null) synchronized (this) { if ((b = base) == null) { try { b = load(); } catch (IllegalStateException e) { b = new Base(); /* without the files she only knows less; the request goes on */ } base = b; } } return b; }
    private static List<String[]> file(String name, int columns) {
        List<String[]> out = new ArrayList<>();
        try (InputStream in = Manual.class.getResourceAsStream("/onira/manual/" + name + ".tsv")) {
            if (in == null) throw new IllegalStateException("Falta o arquivo do manual: " + name); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String l; (l = r.readLine()) != null; ) { if (l.trim().isEmpty() || l.startsWith("#")) continue; String[] p = l.split("\t", -1); if (p.length < columns) throw new IllegalStateException("Linha incompleta em " + name + ": " + p[0]); out.add(p); }
        } catch (IOException e) { throw new IllegalStateException("Não consegui ler o manual."); }
        return out;
    }
    static Base load() {
        Base b = new Base();
        for (String[] p : file("saber", 5)) { Topic t = new Topic(); t.id = p[0]; t.title = p[1]; t.answer = p[3]; t.needs = p[4].trim(); t.tool = p.length > 5 ? p[5].trim() : ""; for (String q : (p[2] + ";" + p[1]).split(";")) t.asks.add(words(q)); if (b.topics.put(t.id, t) != null) throw new IllegalStateException("Assunto repetido: " + t.id); }
        for (String[] p : file("ferramentas", 6)) { Topic t = new Topic(); t.id = p[0]; t.title = p[0]; t.answer = p[0] + ": " + p[2] + ". Serve para " + p[4] + ". " + STATE.getOrDefault(p[3], p[3]) + ": " + p[5] + ". Licença: " + (p.length > 6 ? p[6] : "não conferida") + "."; b.tools.put(t.id, t); for (String n : (p[0] + ";" + p[1]).split(";")) { String k = Text.key(n); if (!k.isEmpty()) b.names.put(k, t); } }
        for (String[] p : file("jeitos", 2)) { Way w = new Way(); w.tool = p[1].trim(); for (String a : (p.length > 2 ? p[2] : "").split(";")) { int i = a.indexOf('='); if (i > 0) w.args.put(a.substring(0, i).trim(), a.substring(i + 1).trim()); } for (String q : p[0].split(";")) w.asks.add(words(q)); b.ways.add(w); }
        for (Topic t : b.topics.values()) { Set<String> all = new HashSet<>(); for (Set<String> a : t.asks) { all.addAll(a); b.phrases++; } for (String w : all) b.seen.merge(w, 1, Integer::sum); }
        for (Way w : b.ways) { Set<String> all = new HashSet<>(); for (Set<String> a : w.asks) { all.addAll(a); b.phrases++; } for (String x : all) b.seen.merge(x, 1, Integer::sum); }
        return b;
    }
    private static final Map<String,String> STATE = new HashMap<>();
    static { STATE.put("em uso", "Já uso"); STATE.put("pronta", "Já está pronta em mim"); STATE.put("vale instalar", "Vale instalar no computador"); STATE.put("reserva", "Conheço, mas não está instalada"); STATE.put("não cabe", "Não cabe no seu computador"); STATE.put("fora", "Decidi não usar"); }

    /* ---- words ---- */
    private static final Set<String> EMPTY = new HashSet<>(Arrays.asList(("a o as os um uma uns umas de do da dos das em no na nos nas por para pra pro pelo pela e ou que se com ao aos eu voce vc te me mim meu minha meus minhas seu sua seus suas isso isto esse essa este esta esses essas ele ela eles elas la aqui ai ja so muito mais demais tudo todo toda algum alguma como qual quais quando onde quem quanto quantos quantas porque "
        + "conte contar e eh ser sou ta esta estao estou tem tenho ter ha faz faco fazer faca pode posso poder consegue consigo conseguir da dar quero queria gostaria preciso precisa saber sabe sei explique explica explicar diga fale mostre mostra serve servem funciona funcionam significa jeito forma coisa coisas favor onira oni nexus entao agora hoje pouco vai vou ir bem ficar fica deixar deixo deixa").split(" ")));
    /** Words that mean the same for these questions, written as {@link #root} leaves them. */
    private static final Map<String,String> SAME = new HashMap<>();
    static {
        String[] groups = {"computador pc notebook laptop micro", "whatsapp zap whats zapzap", "letra fonte texto letr", "email emails e-mail gmail correio", "ativar ligar habilitar acionar ligo ativo ligado", "desligar desativar desabilitar desligo", "mudar trocar alterar editar mudo troco", "apagar excluir deletar remover tirar apago", "criar gerar montar fazer crio gero", "instalar baixar instalo", "conectar parear vincular conecto integrar",
            "internet wifi rede conexao online", "imagem foto figura desenho", "comando rotina atalho", "banco bancario nubank itau", "extrato extratos", "dinheiro grana", "pagar pago pagamento", "boleto boletos fatura faturas conta contas", "celular tablet aparelho", "loja lojas", "venda vendas vender", "cliente clientes", "aprender aprende estudar", "guardar salvar guarda salva", "notificacao notificacoes aviso avisos", "microfone mic", "offline desconectado", "empresa empresas negocio negocios",
            "interromper parar calar interrompo paro cancelar", "ouvir escutar ouve escuta", "configuracao configuracoes ajuste ajustes opcao opcoes", "inteligencia ia ias", "documento documentos doc", "registrar lancar anotar lanco registro anoto", "novo nova novos novas novidade", "demorar demora lento lenta devagar", "falar conversar converso falo", "enviar mandar mando envio", "dado dados", "colocar adicionar acrescentar coloco inserir incluir", "passo etapa parte", "trazer trago puxar puxo buscar procurar achar pegar", "aumentar aumento maior crescer", "botao botoes", "automatico automaticamente sozinho sozinha", "gasto despesa gastos despesas"};
        for (String g : groups) { String[] w = g.split(" "); String to = root(w[0]); for (String x : w) SAME.put(root(x), to); }
    }
    /** A light cut of plural and of the end of verbs: enough to join "ativo", "ativar" and "ativa". */
    static String root(String w) {
        String s = w; if (s.length() > 4) s = s.replaceFirst("(?:coes)$", "cao").replaceFirst("(?:oes)$", "ao").replaceFirst("(?<=[aeiou])s$", "").replaceFirst("(?<=r)es$", "").replaceFirst("ns$", "m");
        if (s.length() > 4) s = s.replaceFirst("(?:ando|endo|indo|aram|eram|iram)$", "").replaceFirst("(?<=.{3})(?:ar|er|ir|ou|ei|am|em)$", ""); if (s.length() > 3) s = s.replaceFirst("[aeo]$", ""); return s;
    }
    static Set<String> words(String s) { Set<String> o = new LinkedHashSet<>(); for (String w : Text.key(s).replaceAll("[:/%]", " ").split(" ")) { if (w.isEmpty() || EMPTY.contains(w)) continue; String r = root(w); o.add(SAME.getOrDefault(r, r)); } return o; }
    private double weight(String w) { Integer n = base().seen.get(w); return n == null ? 2.2 : 1 + 1.2 / n; }
    /** 0 to 1: how much of the question and of the known phrase is the same. Words close in spelling count a little less. */
    private double like(Set<String> q, Set<String> a) {
        if (q.isEmpty() || a.isEmpty()) return 0; double hit = 0, all = 0, had = 0, want = 0; for (String w : a) want += weight(w);
        for (String w : q) { double v = weight(w); all += v; if (a.contains(w)) { hit += v; had += v; } else for (String x : a) if (w.length() > 5 && x.length() > 5 && Text.distance(w, x, 1) <= 1) { hit += v * .85; had += weight(x) * .85; break; } }
        double c = hit / all, d = had / want; return c + d == 0 ? 0 : 2 * c * d / (c + d);
    }
    private double best(Set<String> q, Collection<Set<String>> asks) { double b = 0; for (Set<String> a : asks) b = Math.max(b, like(q, a)); return b; }
    static final class Hit { Topic topic; Way way; double score, second; }
    private Hit find(Set<String> q) {
        Hit h = new Hit(); for (Topic t : base().topics.values()) { double s = best(q, t.asks); if (s > h.score) { h.second = h.score; h.score = s; h.topic = t; } else if (s > h.second) h.second = s; }
        for (Way w : base().ways) { double s = best(q, w.asks); if (s > h.score) { h.second = h.score; h.score = s; h.way = w; h.topic = null; } else if (s > h.second) h.second = s; } return h;
    }

    /* ---- the question ---- */
    private static final Pattern ASKS = Pattern.compile("(?:e )?(?:me )?(?:como|o que|oq|qual|quais|quando|onde|quem|quanto|quantos|quantas|por que|porque|pra que|para que|de que|explique|explica|explicar|ensine|ensina|ensinar|diga|fala|fale|conte|mostre|tem como|da para|da pra|e possivel|existe|posso|consigo|voce|vc|sera que|quero saber|quero entender|nao sei|queria saber|ha como|tem jeito|preciso saber)\\b.*"),
        CAN = Pattern.compile("(?:(?:sera que )?(?:voce|vc) (?:consegue|pode|sabe|e capaz de)|(?:tem como|da para|da pra|e possivel)(?: voce)?) (.{4,90})"),
        ABOUT = Pattern.compile("(?:(?:me )?(?:explique|explica|fale|fala|diga|conte)(?: sobre| o que e)?|o que (?:e|sao|voce (?:sabe|acha)(?: fazer com| sobre| d[eoa])?)|(?:pra|para) que serve|(?:voce |vc )?(?:conhece|usa|tem|consegue usar|sabe usar)|(?:da|vale a pena) (?:para |pra )?(?:usar|instalar)|vale a pena|(?:qual (?:e )?a |que )licenca (?:tem|d[aoe])|como (?:uso|instalo|funciona)|por que (?:voce )?nao usa) (?:o |a |os |as |um |uma )?(.{2,40})");
    /** Talk about the world, other people or a text to be written is not about her. */
    private static final Pattern NOT_ME = Pattern.compile(".*\\b(?:escreva|escreve|poema|legenda|traduz\\w*|receita|capital|presidente|historia|orixa\\w*|candomble|umbanda|namorad\\w+|futebol|filme|serie|iphone|windows|mac)\\b.*");
    /** "Não abra esse aplicativo": an order not to do something is not a question about her. */
    private static final Pattern NOT = Pattern.compile("(?:(?:por favor|agora) )?(?:nao|nunca|jamais) (?:abr|aument|diminu|abaix|baix|sub|mud|alter|toqu|toc|mex|lig|deslig|apag|exclu|delet|envi|mand|fac|faz|instal|desinstal|coloqu|bot|tir|fech|grav|respond|escrev)\\w*\\b.*");
    /** One word is only about her when it is the name of one of her parts: "como funciona o Pix" is a question about the world. */
    private static final Pattern SOLO = Pattern.compile(".*\\b(?:business|evolution|core|nucleo|conselho|mcps?|skills?|plugins?|anexos|backup|sons|missao|missoes|versao|modulos|rotinas?|comandos?|ajustes|financas|atualizacao|me devendo|me cobrar)\\b.*");
    private static final Pattern ME = Pattern.compile("(?:.* )?(?:voce|vc|sua|suas|te|fom|fon|ofom|onira|oni|nexus|aqui|meu extrato|meu email|meu gmail)(?: .*)?");
    private Topic named(String k) { Topic t = base().names.get(k); return t != null ? t : base().names.get(k.replaceFirst(" (?:no|na|do|da|para|pra|em) .*$", "")); }

    @Override public Act read(String said, boolean whole) {
        if (!whole) return null; String k = Text.key(said); if (k.length() < 5 || k.length() > 160 || NOT.matcher(k).matches()) return null; java.util.regex.Matcher m = ABOUT.matcher(k);
        if (m.matches()) { Topic t = named(m.group(1)); if (t != null) return act("ferramenta:" + t.id); }
        { Topic t = named(k); if (t != null) return act("ferramenta:" + t.id); }
        if (NOT_ME.matcher(k).matches()) return null; Set<String> q = words(said); if (q.isEmpty()) return null; boolean asks = ASKS.matcher(k).matches() || said.trim().endsWith("?") || k.matches(".* (?:como|o que) (?:eu )?\\w+(?: \\w+){0,3}"), me = ME.matcher(k).matches(); int odd = 0; for (String w : q) if (!base().seen.containsKey(w)) odd++; Hit h = find(q);
        // About her ("você", "sua", "aqui") it may be looser. Otherwise a word the manual never uses, or a very short question, says it is probably about something else.
        double need = !asks || q.size() == 1 ? .8 : me ? odd > 1 ? .62 : .52 : odd > 0 ? .8 : q.size() <= 2 ? .84 : .62;
        // A question may be looser than a bare sentence; two subjects too close to each other are not guessed.
        if ((q.size() > 1 || asks && (me || SOLO.matcher(k).matches())) && h.score >= need && h.score - h.second >= (h.score > .9 ? 0 : .04)) {
            if (h.way != null) { Act a = new Act(h.way.tool); a.args.putAll(h.way.args); return a; } return act(h.topic.id);
        }
        // "Você consegue…": the rules themselves say if a tool takes the request. Nothing runs, it only answers.
        if ((m = CAN.matcher(k)).matches() && reader != null) { Reading r = reader.apply(said.substring(Math.max(0, said.length() - m.group(1).length())).trim()); if (r != null && r.operational() && r.acts.size() == 1 && !Conversa.is(r.acts.get(0)) && ToolBook.get(r.acts.get(0).tool) != null) return new Act("manual", "assunto", "consigo:" + r.acts.get(0).tool); }
        return null;
    }
    private static Act act(String id) { return new Act("manual", "assunto", id); }

    /* ---- the answer ---- */
    @Override public String[] tools() { return new String[]{"manual|NEXUS|Explica como a OFOM funciona, como usar cada parte e que ferramentas ela conhece|Autoconhecimento|como ativo a conversa contínua; o que é o Ollama|assunto|||nenhuma|nenhum|0|nunca|texto do manual com o estado lido agora|leitura|repete fala"}; }
    @Override public String run(Act a) {
        String id = a.arg("assunto"); Base b = base();
        if (id.startsWith("ferramenta:")) { Topic t = b.tools.get(id.substring(11)); return t == null ? "SEM_DADOS: Não conheço essa ferramenta." : t.answer; }
        if (id.startsWith("consigo:")) { ToolBook.Tool t = ToolBook.get(id.substring(8)); if (t == null) return "SEM_DADOS: Não tenho essa ferramenta."; String no = missing(t); return "Consigo. " + t.about + "." + (no.isEmpty() ? t.risk > 1 ? " É só pedir, e eu confirmo com você antes de fazer." : " É só pedir." : no); }
        Topic t = b.topics.get(id); if (t == null) { Hit h = find(words(id)); t = h.score >= .5 ? h.topic : null; } if (t == null) return "SEM_DADOS: Não tenho esse assunto no manual.";
        String no = t.tool.isEmpty() || ToolBook.get(t.tool) == null ? "" : missing(ToolBook.get(t.tool)); return t.answer.replace("{conhecimento}", size()) + no;
    }
    /** What is really missing now, read from the tablet; nothing when it cannot be known. */
    private String missing(ToolBook.Tool t) {
        for (String p : t.needs) if (!env.allowed(p)) return p.equals("computador") ? " Agora o computador não está conectado." : " Falta ativar " + Runner.PERMISSION.getOrDefault(p, p) + ".";
        for (String d : t.depends) if (!d.equals("internet") && "0".equals(env.probe("depende:" + d))) return " Agora falta conectar: " + d + "."; if (t.network && "0".equals(env.probe("rede"))) return " Agora o tablet está sem internet."; return "";
    }
    private String size() { Base b = base(); int tools = 0; for (ToolBook.Tool t : ToolBook.all()) if (!"0".equals(env.probe("tem:" + t.id))) tools++; return "No tablet eu tenho hoje " + tools + " capacidades que executo, " + Guia.count() + " funções do Android, " + b.topics.size() + " assuntos sobre mim, com " + b.phrases + " jeitos de perguntar, e " + b.tools.size() + " ferramentas de fora que conheço. O que aprendi com você aparece em Ajustes, Inteligência."; }

    /* ---- the right piece for another intelligence ---- */
    /** What she already knows about this request, to go with it when a model has to answer. Only this manual: never the person's data. Empty when nothing is close. */
    public String excerpt(String said, int max) {
        Set<String> q = words(said); if (q.isEmpty() || NOT_ME.matcher(Text.key(said)).matches()) return ""; List<Object[]> l = new ArrayList<>();
        for (Topic t : base().topics.values()) { double s = best(q, t.asks); for (Set<String> a : t.asks) if (a.size() > 1 && q.containsAll(a)) s = Math.max(s, .9); if (s >= .4) l.add(new Object[]{s, t}); } l.sort((x, y) -> Double.compare((Double) y[0], (Double) x[0]));
        String k = " " + Text.key(said) + " "; for (Map.Entry<String,Topic> e : base().names.entrySet()) if (e.getKey().length() > 3 && k.contains(" " + e.getKey() + " ")) l.add(0, new Object[]{1.0, e.getValue()});
        StringBuilder b = new StringBuilder(); Set<String> had = new HashSet<>(); for (Object[] o : l) { Topic t = (Topic) o[1]; if (!had.add(t.title) || had.size() > 3) continue; String x = "- " + t.title + ": " + t.answer.replace("{conhecimento}", ""); if (b.length() + x.length() > max) break; b.append(x).append('\n'); } return b.toString();
    }

    /** Title of the subject closest to a request she could not answer; empty when nothing is near. */
    public String perto(String said) {
        Set<String> q = words(said); if (q.isEmpty() || NOT_ME.matcher(Text.key(said)).matches()) return ""; Hit h = new Hit();
        for (Topic t : base().topics.values()) { double s = best(q, t.asks); if (s > h.score) { h.score = s; h.topic = t; } } return h.score >= .34 ? h.topic.title : "";
    }

    @Override public boolean owns(Map<String,Object> gap) { return false; }
    @Override public boolean solved(Map<String,Object> gap) { return false; }
    @Override public String lesson(Map<String,Object> gap) { return ""; }
    @Override public String study(Map<String,Object> gap, String answer) { return ""; }
}
