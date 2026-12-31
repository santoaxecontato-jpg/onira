package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What NEXUS knows about itself. Every answer reads the contracts and the real state; what cannot be read is said to be unknown. */
public final class Abilities {
    private final Env env; private final Health health; private final Memory memory; private final Routines routines;
    Abilities(Env e, Health h, Memory m, Routines r) { env = e; health = h; memory = m; routines = r; }

    private static final String[][] QUESTIONS = {
        {"offline", "(?:o que|quais (?:operacoes|tarefas|coisas|comandos)?).*\\b(?:sem (?:ia|internet|inteligencia|ajuda)|sozinho|offline)\\b.*"},
        {"gratis", ".*\\b(?:gratuit[ao]s?|de graca|gratis)\\b.*(?:\\?|$)"},
        {"apps", "(?:quais|que) (?:aplicativos|apps|programas) (?:voce )?(?:consegue |pode |sabe )?(?:controla\\w*|abr\\w+|oper\\w+|us\\w+).*"},
        {"limites", "(?:quais (?:sao )?|qual )?(?:as )?(?:suas )?(?:limitacoes|limitacao|limites)(?: d[oa] (?:nexus|fom|fon|ofom|oni|onira))?|o que (?:voce )?(?:nao|ainda nao) (?:consegue|sabe|pode)(?: fazer)?"},
        {"permissoes", "(?:quais|que) permiss\\w+ (?:estao |esta )?falta\\w*.*|(?:falta|faltam) (?:alguma |quais )?permiss\\w+.*|quais (?:sao )?(?:as )?(?:suas )?permiss\\w+.*"},
        {"falha", "por ?que (?:a |essa |esta |aquela |sua |o )?(?:ultima |determinada )?(?:tarefa|acao|comando|isso|pedido)?(?: nao)? ?(?:falhou|deu errado|deu certo|funcionou).*|o que deu errado.*"},
        {"provedores", "(?:quais|que) (?:sao )?(?:os |as )?(?:provedores|inteligencias|ias)(?: artificiais)? (?:estao |voce )?(?:disponive\\w+|ligad\\w+|conectad\\w+|usa|tem|funcionando).*"},
        {"contas", "(?:quais|que) (?:sao as )?contas (?:estao )?(?:vinculadas|conectadas|ligadas).*"},
        {"melhor_ia", "qual (?:ia|inteligencia|provedor) (?:e )?(?:a |o )?(?:mais adequad\\w|melhor|ideal|voce usa).*"},
        {"funcionando", "(?:quais|que) ferramentas (?:estao |esta )?(?:funcionando|ativas|disponiveis|ok).*"},
        {"agora", "o que (?:voce )?(?:esta )?(?:executando|fazendo)(?: agora| neste momento)?|(?:quais|que) (?:tarefas|processos) (?:estao )?(?:em segundo plano|rodando|em execucao).*"},
        {"aprendeu", "(?:quais|que|o que)(?: foram)?(?: as)?(?: suas)?(?: novas| ultimas)?(?: habilidades| melhorias| voce)* ?(?:voce )?(?:aprendeu|melhorou|adquiriu)?.*(?:aprendeu|melhorias|habilidades novas|novas habilidades|adquiridas).*"},
        {"espaco", "quanto (?:de )?(?:armazenamento|espaco|memoria) (?:voce|[oa] (?:nexus|fom|fon|ofom|oni|onira)) (?:esta )?(?:usa|usando|utiliza|utilizando|ocupa|ocupando).*"},
        {"consumo", "quanto (?:voce |[oa] (?:nexus|fom|fon|ofom|oni|onira) )(?:esta )?(?:consum\\w+|gast\\w+).*|quanto (?:esta )?(?:consum\\w+|gasta)\\b.*|qual (?:e )?(?:o )?(?:seu )?consumo.*"},
        {"rotinas", "(?:quais|list\\w+|mostr\\w+)(?: sao)?(?: as)?(?: minhas)? rotinas(?: .*)?"},
        {"tudo", "o que (?:e que )?(?:voce )?(?:consegue|sabe|pode|faz)(?: fazer)?(?: por mim| pra mim)?|(?:quais (?:sao )?)?(?:as )?(?:suas )?(?:capacidades|habilidades|funcoes)(?: d[oa] (?:nexus|fom|fon|ofom|oni|onira))?|me ajuda|ajuda"}
    };
    static String topic(String key) { String k = key.replaceFirst("^(?:ok |ei |oi )?(?:fom|fon|ofom|oni|onira|nexus) ", ""); if (k.length() > 110) return ""; for (String[] q : QUESTIONS) if (k.matches(q[1])) { if (q[0].equals("gratis") && !k.matches(".*\\b(?:operacoes|voce|nexus|fom|fon|ofom|oni|onira|tarefas|servicos|ias|inteligencias)\\b.*")) continue; return q[0]; } return ""; }
    static boolean asks(String key) { return !topic(key).isEmpty(); }

    public static final String WORKING = "Funcionando", SENT = "Responde, sem como conferir", FAILING = "Com falha", LOCKED = "Falta permissão", MISSING = "Falta conectar", UNTESTED = "Ainda não testada neste tablet";
    /** A tool written in the book but not present in this version of NEXUS is never shown as an ability. */
    private boolean absent(ToolBook.Tool t) { return "0".equals(env.probe("tem:" + t.id)); }
    private List<ToolBook.Tool> here() { List<ToolBook.Tool> l = new ArrayList<>(); for (ToolBook.Tool t : ToolBook.all()) if (!absent(t)) l.add(t); return l; }
    public String state(ToolBook.Tool t) {
        for (String p : t.needs) if (!env.allowed(p)) return LOCKED;
        for (String d : t.depends) if (!d.equals("internet") && "0".equals(env.probe("depende:" + d))) return MISSING;
        Map<String,Object> h = health.of(t.id); String ok = Json.str(h.get("ok_em")), sent = Json.str(h.get("enviado_em")), bad = Json.str(h.get("falha_em"));
        String good = ok.compareTo(sent) >= 0 ? ok : sent; if (!bad.isEmpty() && bad.compareTo(good) > 0) return FAILING;
        return !ok.isEmpty() ? WORKING : !sent.isEmpty() ? SENT : UNTESTED;
    }
    /** Rows of the screen "Capacidades da OFOM", by area. */
    public Map<String,Object> table() {
        Map<String,List<Object>> by = new LinkedHashMap<>();
        for (ToolBook.Tool t : ToolBook.all()) {
            if (t.id.equals("agenda_criar") || absent(t)) continue; String s = state(t); Map<String,Object> h = health.of(t.id), o = new LinkedHashMap<>(); String ok = Json.str(h.get("ok_em")); if (ok.isEmpty()) ok = Json.str(h.get("enviado_em"));
            List<Object> need = new ArrayList<>(); for (String p : t.needs) { Map<String,Object> x = new LinkedHashMap<>(); x.put("nome", p); x.put("ok", env.allowed(p)); need.add(x); }
            o.put("id", t.id); o.put("nome", t.about); o.put("descricao", t.goal); o.put("exemplo", t.says); o.put("estado", s); o.put("disponivel", !s.equals(LOCKED) && !s.equals(MISSING)); o.put("depende", String.join(", ", t.depends)); o.put("permissoes", need); o.put("validada_em", ok); o.put("falha", s.equals(FAILING) ? Json.str(h.get("motivo")) : ""); o.put("risco", t.risk); o.put("confirma", !t.confirm.equals("nunca"));
            by.computeIfAbsent(t.area, k -> new ArrayList<>()).add(o);
        }
        return new LinkedHashMap<>(by);
    }
    private static String list(List<String> l, int max) { if (l.size() <= max) return String.join(", ", l); return String.join(", ", l.subList(0, max)) + " e mais " + (l.size() - max); }
    private String read(String what, String none) { String v = env.probe(what); return v == null || v.isEmpty() ? none : v; }

    public String answer(String question) {
        List<String> a = new ArrayList<>(), b = new ArrayList<>(); String t = topic(Interpreter.strip(Text.fold(Text.tidy(question))).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim());
        switch (t) {
            case "offline": for (ToolBook.Tool x : here()) if (x.depends.isEmpty() && !x.says.isEmpty()) (state(x).equals(LOCKED) ? b : a).add(low(x.about)); return "Sem internet e sem IA eu faço: " + list(a, 12) + "." + (b.isEmpty() ? "" : " Com permissão, também: " + list(b, 4) + ".");
            case "gratis": { for (ToolBook.Tool x : here()) if (x.depends.isEmpty()) a.add(x.id); return a.size() + " das minhas " + (here().size() - 1) + " ferramentas rodam no próprio tablet, sem custo. As que usam Gemini, Groq ou OpenRouter seguem o limite grátis de cada um, a NVIDIA é só para teste e as missões do Claude usam o limite do seu plano. Serviço pago fica bloqueado até você permitir."; }
            case "apps": { List<String> n = new ArrayList<>(env.apps()); java.util.Collections.sort(n, String.CASE_INSENSITIVE_ORDER); return "Consigo abrir os " + n.size() + " aplicativos instalados: " + list(n, 15) + ". " + (env.allowed("controle_tela") ? "Também leio e toco na tela deles, menos bancos e senhas." : "Para tocar dentro deles, falta ativar \"Controlar a tela\"."); }
            case "permissoes": for (ToolBook.Tool x : here()) for (String p : x.needs) if (!env.allowed(p) && !a.contains(Runner.PERMISSION.getOrDefault(p, p))) a.add(Runner.PERMISSION.getOrDefault(p, p)); return a.isEmpty() ? "Nenhuma. Todas as permissões que uso estão ativas." : "Falta ativar: " + String.join("; ", a) + ".";
            case "falha": { String f = health.lastFailure(); return f.isEmpty() ? "Não tenho nenhuma falha registrada." : "A última falha foi em " + low(f); }
            case "provedores": return read("provedores", "Não consegui ler o estado das inteligências agora.");
            case "contas": return read("contas", "Ainda não consigo ler as contas vinculadas por aqui. Veja em Ajustes.");
            case "melhor_ia": return "Primeiro eu tento resolver sozinho. Para conversa rápida uso a inteligência grátis que está respondendo mais depressa; para foto, PDF, áudio e vídeo, o Gemini; para arquivos e código, o Claude no computador. " + read("provedores", "");
            case "funcionando": for (ToolBook.Tool x : here()) { String s = state(x); if (s.equals(WORKING) || s.equals(SENT)) a.add(low(x.about)); else if (s.equals(FAILING)) b.add(low(x.about)); } return (a.isEmpty() ? "Ainda não tenho ferramentas validadas neste tablet." : "Já funcionaram neste tablet: " + list(a, 12) + ".") + (b.isEmpty() ? "" : " Falharam da última vez: " + list(b, 6) + ".");
            case "agora": return read("agora", "Agora estou só respondendo você. Não consegui ler as tarefas do computador.");
            case "aprendeu": { List<String> s = memory.skills(8); return s.isEmpty() ? "Ainda não adquiri nenhuma habilidade nova validada." : "Aprendi: " + String.join("; ", s) + "."; }
            case "espaco": return "Minha memória operacional ocupa " + size(memory.bytes()) + " de " + size(memory.limit()) + ", com " + memory.count() + " conhecimentos." + (env.probe("espaco_app") == null ? "" : " O aplicativo todo ocupa " + env.probe("espaco_app") + ".");
            case "consumo": return "Resolvi " + health.get("nativas") + " pedidos sozinho e " + health.get("operacionais_ia") + " precisaram de IA externa. Para aprender, fiz " + health.get("consultas_aprendizagem") + " consultas." + (env.probe("consumo") == null ? "" : " " + env.probe("consumo"));
            case "rotinas": { List<String> n = routines.names(); return n.isEmpty() ? "Você ainda não criou rotinas. Diga, por exemplo: sempre que eu disser modo trabalho, diminua o brilho para 40% e abra a agenda." : "Suas rotinas: " + String.join("; ", n) + "."; }
            case "limites": for (ToolBook.Tool x : here()) { String s = state(x); if (s.equals(LOCKED) || s.equals(MISSING)) a.add(low(x.about)); } return "Não ligo o Wi-Fi nem o Bluetooth sozinho, porque o Android não deixa: abro a tela certa. Não leio e-mails por conexão própria, não abro bancos nem digito senhas, e instalar ou excluir depende do seu sim. Conversas abertas e textos ainda dependem de IA externa." + (a.isEmpty() ? "" : " Sem permissão ou conexão agora: " + list(a, 6) + ".");
            default: { Map<String,List<String>> by = new TreeMap<>(); for (ToolBook.Tool x : here()) { String s = state(x); if (!x.says.isEmpty() && !s.equals(LOCKED) && !s.equals(MISSING)) by.computeIfAbsent(x.area, k -> new ArrayList<>()).add(x.says.split(";")[0].trim()); } StringBuilder o = new StringBuilder("Posso cuidar de várias coisas, inclusive juntas no mesmo pedido."); for (Map.Entry<String,List<String>> e : by.entrySet()) o.append(' ').append(e.getKey()).append(": ").append(list(e.getValue(), 3)).append('.'); return o.append(" A lista completa está em Ajustes, Capacidades da OFOM.").toString(); }
        }
    }
    static String size(long b) { return b < 1024 ? b + " bytes" : b < 1024 * 1024 ? Math.round(b / 102.4) / 10.0 + " KB" : Math.round(b / 104857.6) / 10.0 + " MB"; }
    private static String low(String s) { return s.isEmpty() ? s : s.substring(0, 1).toLowerCase(java.util.Locale.ROOT) + s.substring(1); }
}
