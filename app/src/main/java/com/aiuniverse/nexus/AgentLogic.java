package com.aiuniverse.nexus;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure rules (no Android types) so they can be tested on any JVM. */
final class AgentLogic {
    private AgentLogic() {}
    private static final Map<String,Pattern> RULES = new java.util.concurrent.ConcurrentHashMap<>();
    /** Fixed rules are compiled once: on the tablet compiling takes longer than matching. */
    private static Pattern re(String rule) { Pattern p = RULES.get(rule); if (p == null) RULES.put(rule, p = Pattern.compile(rule)); return p; }
    private static boolean is(String s, String rule) { return re(rule).matcher(s).matches(); }

    static final class Command {
        final String tool; final Map<String,String> args = new LinkedHashMap<>();
        Command(String tool, String... kv) { this.tool = tool; for (int i = 0; i < kv.length; i += 2) args.put(kv[i], kv[i+1]); }
        @Override public String toString() { return tool + args; }
    }

    static String norm(String s) {
        if (s == null) return "";
        s = re("\\p{M}+").matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
        return re("\\s+").matcher(re("[^a-z0-9%:/ ]+").matcher(s).replaceAll(" ")).replaceAll(" ").trim();
    }

    /** First balanced JSON object in a model reply, or null. Reasoning blocks are ignored. */
    static String extractJson(String s) {
        if (s == null) return null;
        s = s.replaceAll("(?s)<think>.*?</think>", "");
        int start = s.indexOf('{');
        while (start >= 0) {
            int depth = 0; boolean str = false, esc = false;
            for (int i = start; i < s.length(); i++) {
                char c = s.charAt(i);
                if (str) { if (esc) esc = false; else if (c == '\\') esc = true; else if (c == '"') str = false; continue; }
                if (c == '"') str = true;
                else if (c == '{') depth++;
                else if (c == '}' && --depth == 0) return s.substring(start, i + 1);
            }
            start = s.indexOf('{', start + 1);
        }
        return null;
    }

    private static final String[][] ALIASES = {
        {"zap","whatsapp"},{"zapzap","whatsapp"},{"whats","whatsapp"},{"insta","instagram"},{"face","facebook"},
        {"navegador","chrome"},{"internet","chrome"},{"configuracoes","settings"},{"configuracao","settings"},
        {"ajustes do tablet","settings"},{"camera","camera"},{"fotos","photos"},{"galeria","gallery"},
        {"email","gmail"},{"e mail","gmail"},{"calculadora","calculator"},{"relogio","clock"},{"mapas","maps"},
        {"loja","play store"},{"arquivos","files"},{"planilhas","sheets"},{"documentos","docs"},{"google agenda","calendar"}
    };

    static int matchApp(String query, List<String> labels) {
        String q = norm(query);
        if (q.isEmpty()) return -1;
        int direct = matchExact(q, labels);
        if (direct >= 0) return direct;
        for (String[] a : ALIASES) if (a[0].equals(q)) { int i = matchExact(a[1], labels); if (i >= 0) return i; }
        return -1;
    }
    private static int matchExact(String q, List<String> labels) {
        int best = -1, bestScore = 0;
        for (int i = 0; i < labels.size(); i++) {
            String l = norm(labels.get(i)); int score = 0;
            if (l.isEmpty()) continue;
            if (l.equals(q)) score = 1000;
            else if (l.replace(" ", "").equals(q.replace(" ", ""))) score = 950;
            else if (l.startsWith(q + " ")) score = 800 - l.length();
            else if ((" " + l + " ").contains(" " + q + " ")) score = 700 - l.length();
            else if (q.length() >= 4 && l.startsWith(q)) score = 600 - l.length();
            else if (q.length() >= 5 && distance(l, q) <= (q.length() >= 8 ? 2 : 1)) score = 400;
            if (score > bestScore) { bestScore = score; best = i; }
        }
        return best;
    }
    private static int distance(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 2) return 9;
        int[] p = new int[b.length() + 1];
        for (int j = 0; j < p.length; j++) p[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int prev = p[0]; p[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int t = p[j];
                p[j] = Math.min(Math.min(p[j] + 1, p[j-1] + 1), prev + (a.charAt(i-1) == b.charAt(j-1) ? 0 : 1));
                prev = t;
            }
        }
        return p[b.length()];
    }

    private static final Pattern SENSITIVE = Pattern.compile("\\b(enviar|envie|send|publicar|publish|postar|post|compartilhar|share|comprar|compre|buy|pagar|pagamento|pay|pix|transferir|transfer|finalizar|checkout|pedido|order|assinar|subscribe|excluir|apagar|deletar|delete|remover|remove|desinstalar|uninstall|limpar|clear|esvaziar|empty|instalar|install|permitir|allow|autorizar|authorize|conceder|grant|aceitar|aceito|accept|agree|concordo|confirmar|confirm|sair|sign out|log out|logout|entrar|sign in|login|responder|reply|comentar|comment|ligar|call|bloquear|block|denunciar|report|cancelar assinatura|salvar|save|aplicar|apply|submit|redefinir|reset)\\b");
    private static final Pattern PUBLIC_ID = Pattern.compile("\\b(?:(?:criar|create|novo|new) (?:um |uma |a |an |o |your |seu |meu )?(?:canal|conta|perfil|channel|account|profile)|continuar como|continue as|comecar teste|free trial|teste gratis)\\b");
    /** Alone on a button, these only keep the work being done. */
    static boolean justSave(String label) { return norm(label).matches("(?:salvar|save|concluir|concluido|done|ok|pronto|guardar|salvar nota|save note|confirmar)"); }
    /** An icon without words, whose technical name still says something harmless: "(fab_add_note)". */
    static boolean plainId(String label) { String n = norm(label); return n.matches("(?:.* )?(?:add|new|create|compose|edit|note|notes|text|menu|more|overflow|back|up|close|search|next|nav|tab|fab|toolbar|drawer|home)(?: .*)?") && !sensitive(label); }
    /** Labels whose tap can affect other people, money, accounts or data. */
    static boolean sensitive(String label) { String n = norm(label); return SENSITIVE.matcher(n).find() || PUBLIC_ID.matcher(n).find(); }

    static boolean searchField(String hints) {
        return Pattern.compile("(search|pesquis|busca|procur|url|endereco)").matcher(norm(hints).replace("_", " ")).find();
    }

    private static final Pattern BLOCKED = Pattern.compile("(bank|banco|itau|bradesco|santander|nubank|nu\\.production|\\.caixa|br\\.com\\.intermedium|picpay|mercadopago|pagbank|pagseguro|paypal|wallet|authenticator|authy|1password|onepassword|lastpass|bitwarden|keepass|dashlane)");
    /** Screens never read or operated by the agent: money and passwords. */
    private static final Pattern ASK = Pattern.compile("(packageinstaller|permissioncontroller|com\\.android\\.vending)");
    /** Install, uninstall and permission screens: every tap there needs the person's yes. */
    static boolean alwaysAsk(String pkg) { return pkg != null && ASK.matcher(pkg.toLowerCase(Locale.ROOT)).find(); }
    /** Names that the pattern above does not give away. The package, or anything under it, counts. */
    private static final String[] MONEY = {
        // Read on Google Play on 30/12/2026.
        "br.com.bb.android", "br.com.sicoobnet", "br.com.neon", "br.com.intermedium", "com.c6bank.app", "br.com.banrisul", "br.com.sicredi", "br.com.sicredimobi",
        // From memory, not checked: a wrong one blocks nothing, and the name of the application is looked at too.
        "br.com.bb", "br.com.gabba.caixa", "br.gov.caixa", "br.com.uol.ps", "br.com.original", "br.com.digio", "br.com.xp", "br.com.rico", "com.btg.pactual", "br.com.btgpactual", "co.stone", "br.com.stone", "br.com.cora", "com.cora", "br.com.asaas", "com.recargapay", "com.transferwise.android", "com.binance.dev", "br.com.mercadobitcoin", "com.samsung.android.spay",
        "proton.android.pass", "com.callpod.android_apps.keeper", "com.nordpass.android", "io.enpass.app", "com.siber.roboform", "com.samsung.android.samsungpass", "com.samsung.android.samsungpassautofill"};
    static boolean blockedPackage(String pkg) {
        if (pkg == null) return false; String p = pkg.toLowerCase(Locale.ROOT); for (String m : MONEY) if (p.equals(m) || p.startsWith(m + ".")) return true; return BLOCKED.matcher(p).find();
    }
    private static final Pattern MONEY_NAME = Pattern.compile("\\b(?:(?<!power )bank|banking|banco(?! (?:de (?!brasilia)|imobiliario))|nubank|itau|bradesco|santander|sicoob|sicredi|banrisul|unicred|cresol|agibank|pagbank|picpay|mercado pago|recargapay|paypal|binance|btg pactual|mercado bitcoin|caixa tem|carteira digital|wallet|authenticator|autenticador|bitwarden|keepass\\w*|lastpass|1password|dashlane|nordpass|gerenciador de senhas|password manager|minhas senhas)\\b"),
        /** Ordinary words that are also banks: alone in the name, and only in a Brazilian package. */ MONEY_ALONE = Pattern.compile("(?:bb|inter|next|neon|original|caixa|will|c6|digio|stone|ton|cora|asaas|xp|rico|btg)(?: (?:empresas|investimentos|conta|pay))?");
    /** The same, also by the name Android shows: a bank that no list knows still says what it is. */
    static boolean blocked(String pkg, String label) { String l = norm(label); return blockedPackage(pkg) || MONEY_NAME.matcher(l).find() || pkg != null && pkg.toLowerCase(Locale.ROOT).startsWith("br.") && MONEY_ALONE.matcher(l).matches(); }

    /** One-time codes and passwords: a notification that carries one is shown without its text. */
    static boolean secretText(String s) { String q = norm(s); return is(q, ".*\\b(?:codigo|code|otp|senha|token|pin|verificacao|verification|autenticacao)\\b.*") && is(s.replace('\n', ' '), ".*(?<!\\d)\\d{3}[ -]?\\d{1,5}(?!\\d).*") || is(q, ".*\\b(?:sua senha|your password|one time code)\\b.*"); }
    /** Which company the tips are about; empty means all, null means something else, which belongs to the models. */
    private static String company(String q) {
        if (q == null || q.trim().isEmpty() || is(q.trim(), "(?:as |das |minhas |para )*(?:empresas?|negocios?|tudo|todas|hoje|dia)")) return "";
        if (is(q, ".*\\b(?:santo ?)?drop\\w*\\b.*")) return "santodrop"; if (is(q, ".*\\b(?:fom|fon|ofom|onira|oni|nexus|interface|tablet|aplicativo|app|sistema)\\b.*")) return "onira"; return is(q, ".*\\b(?:axe|loja|atacado|varejo)\\b.*") ? "santoaxe" : null;
    }
    /** Answers meant for the ear: spoken even when the request was typed. */
    static boolean aloud(String tool) { return tool.equals("relatorio_dia") || tool.equals("vitrine") || tool.equals("dicas") || tool.equals("diario_tablet"); }
    private static final String CALLED = "(?iu)^\\s*(ok |ei |oi |olá )?(?:fom|fon|ofom|oni|ôni|onira|nexus)[\\s,.:!]+";

    static String panel(String q) {
        if (is(q, "(a |o |minha |meu |meus |os |as )?(agenda|calendario|compromissos)")) return "agenda";
        if (is(q, "(a |o |meu |os )?(painel|dashboard|painel executivo|resultados|vendas)")) return "painel";
        if (is(q, "(a |o |meus |os |as )?(apps|aplicativos|programas)")) return "apps";
        if (is(q, "(a |o |meus |os |as |minhas )?(arquivos|pastas|documentos do tablet|gerenciador de arquivos)")) return "arquivos";
        if (is(q, "(as |a |o |minhas |meu )?(?:(?:painel|aba|tela|planilha|area) (?:de |das |do )?)?(financas|financeiro)")) return "financas";
        if (is(q, "(a |o )?(chat|conversa|historico)")) return "conversa";
        if (is(q, "(a |as |minha |minhas )?(memoria|memorias|anotacao|anotacoes)")) return "memoria";
        if (is(q, "(as |minhas )?(missoes|missao)( do claude)?")) return "missoes";
        if (is(q, "(os |as )?(ajustes|conexoes|configuracoes d[oa] (?:nexus|fom|fon|ofom|oni|onira))")) return "ajustes";
        if (is(q, "(o |a )?(marte|planeta|planeta nexus|ofom|onira|rede neural|universo|tela principal|inicio do nexus)")) return "marte";
        return null;
    }

    private static final Pattern OPEN = Pattern.compile("^(?:(?:fom|fon|ofom|oni|onira|nexus) )?(?:por favor )?(?:voce )?(?:pode |consegue )?(?:abrir|abra|abre|inicie|iniciar|mostre|mostrar|mostra|ver|quero ver|va para|ir para|volte para|voltar para)(?: a| o| os| as| meu| minha| meus| minhas)? (.+?)(?: por favor| pra mim| para mim| no tablet| do tablet| do celular| aqui| agora)*$");

    static long percentile(long[] v, int p) {
        if (v.length == 0) return 0; long[] s = v.clone(); java.util.Arrays.sort(s);
        return s[Math.max(0, (int) Math.ceil(p / 100.0 * s.length) - 1)];
    }
    /** Reads an answer while it is still being written: shows only the words meant for the person, never a tool call. */
    static final class Live {
        private final StringBuilder raw = new StringBuilder(); private int from = -1; private boolean plain, tool;
        String add(String delta) {
            raw.append(delta); if (tool) return "";
            if (from < 0) {
                String r = raw.toString(); int think = r.lastIndexOf("<think>"), end = r.lastIndexOf("</think>"); if (think >= 0 && end < think) return ""; int skip = end < 0 ? 0 : end + 8;
                String t = r.substring(skip); if (t.contains("\"ferramenta\"") || t.contains("tool_code") || t.contains("default_api") || t.contains("<tool_call") || t.contains("<function=")) { tool = true; return ""; }
                Matcher m = Pattern.compile("\"resposta\"\\s*:\\s*\"").matcher(t);
                if (m.find()) from = skip + m.end();
                else { String s = t.trim(); if (s.length() < 24 || s.startsWith("{") || s.startsWith("`") || s.startsWith("<") || s.startsWith("print(") || s.matches("(?s)^[a-z]+_[a-z_]+.*") || s.indexOf('{') >= 0) return ""; plain = true; from = skip; }
            }
            return text();
        }
        /** Everything readable so far. */
        String text() {
            if (from < 0) return ""; String s = raw.substring(from); if (plain) return s.trim();
            StringBuilder o = new StringBuilder();
            for (int i = 0; i < s.length(); i++) { char c = s.charAt(i);
                if (c == '"') break; if (c != '\\') { o.append(c); continue; }
                if (++i >= s.length()) break; char e = s.charAt(i);
                if (e == 'n') o.append('\n'); else if (e == 't') o.append(' '); else if (e == 'r') { } else if (e == 'u') { if (i + 4 >= s.length()) break; try { o.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); } catch (NumberFormatException x) { break; } i += 4; } else o.append(e); }
            return o.toString();
        }
        String raw() { return raw.toString(); }
    }
    /** End of the last complete sentence after {@code start}, or -1; the first one may be shorter so the voice starts sooner. */
    static int sentence(String t, int start) {
        int best = -1, min = start == 0 ? 12 : 40;
        for (int i = start; i < t.length() - 1; i++) { char c = t.charAt(i); if ((c == '.' || c == '!' || c == '?' || c == ':' || c == '\n' || c == ';') && Character.isWhitespace(t.charAt(i + 1)) && i + 1 - start >= min && !(c == '.' && i > 0 && Character.isDigit(t.charAt(i - 1)) && i - start < 3)) { best = i + 1; if (start == 0) return best; } }
        return best;
    }

    /** "Abra meu projeto X no Claude e continue o cadastro": goes whole to the PC, which knows the registered projects. */
    static Command claude(String text, String q) {
        if (!is(q, ".*\\b(claude|claudio|cloud code|claud)\\b.*") || is(q, "(abrir|abra|abre|inicie|iniciar)( o| a)? (app )?(do )?claude( code| no tablet)?")) return null;
        if (is(q, "(como (esta|estao|anda|andam|vai|vao)|qual o status|status|o que).{0,40}\\bclaude\\b.{0,30}")) return new Command("claude_status");
        // Files and code on the PC go to Claude Code there; anything about chats, summaries or questions goes to the Claude app on the tablet.
        boolean pc = is(q, ".*\\b(no|do|pelo) (pc|computador|notebook)\\b.*|.*\\b(codigo|programa\\w*|desenvolv\\w*|site|arquivos?|pasta|sistema de|app de|aplicativo de|corrij\\w*|corrig\\w*|implement\\w*|deploy|repositorio|github)\\b.*");
        if (!pc) {
            if (!is(q, ".*\\b(pergunt\\w*|peca|pede|pedir|manda|mande|mandar|diga|fala|fale|use|usa|usar|resum\\w*|o que|qual|quais|como|chat|conversa\\w*|escrev\\w*|faca|faz|crie|cria|ajud\\w*|continu\\w*|explique|analis\\w*)\\b.*") || q.split(" ").length < 4) return null;
            return new Command("claude_app", "pergunta", text.trim().replaceFirst(CALLED, "").replaceFirst("(?i)^(pergunte|pergunta|peça|peca|pede|manda|mande|diga|fala|fale)( isso)?( para| pro| pra| ao| a)?( o)? claude( no app| do tablet)?( que| para| pra|:|,)?\\s*", ""), "direto", "true");
        }
        if (!is(q, ".*\\b(abra|abre|abrir|continue|continua|continuar|retome|retomar|peca|pede|pedir|manda|mande|mandar|diga|fala|fale|use|usa|usar|faca|faz|fazer|crie|cria|criar|desenvolva|desenvolver|corrija|corrige|altere|altera|termine|termina|projeto)\\b.*") || q.split(" ").length < 4) return null;
        Command c = new Command("claude_missao", "texto", text.trim().replaceFirst(CALLED, "")); c.args.put("projeto", text.trim()); c.args.put("direto", "true");
        if (is(q, ".*\\b(continue|continua|continuar|retome|retomar)\\b.*")) c.args.put("continuar", "true");
        if (is(q, ".*\\bopus\\b.*")) c.args.put("modelo", "opus"); else if (is(q, ".*\\bhaiku\\b.*")) c.args.put("modelo", "haiku");
        return c;
    }

    /** Instant commands that need no AI. Anything ambiguous returns null and goes to the agent. */
    static Command local(String text) {
        String q = norm(text).replaceFirst("^(ok |ei |oi |ola )?(?:fom|fon|ofom|oni|onira|nexus) ", "");
        Command c = claude(text, q); if (c != null) return c;
        Matcher co = re("^(?:(?:modo |ao |pergunt\\w* ao |consult\\w* o |chame o |abra o |quero o )?conselho|pergunt\\w* a todas as (?:ias|inteligencias))(?: que| sobre)?:? (.{8,})$").matcher(q); if (co.find()) return new Command("conselho", "pergunta", text.trim().replaceFirst("(?iu)^\\s*(ok |ei |oi |olá )?((?:fom|fon|ofom|oni|ôni|onira|nexus)[\\s,.:!]+)?((modo |ao |pergunt\\w* ao |consult\\w* o |chame o |abra o |quero o )?conselho|pergunt\\w* a todas as (ias|inteligências))[\\s,:]*", ""));
        Matcher le = re("(?iu)^\\s*(?:(?:fom|fon|ofom|oni|ôni|onira|nexus)[\\s,]+)?(?:quando eu (?:disser|falar|digo|falo)|se eu (?:disser|falar)) [\"“]?(.{2,60}?)[\"”]?,? (?:escreva|escreve|entenda|entende|é|quero dizer) [\"“]?(.{2,60}?)[\"”.]?\\s*$").matcher(text); if (le.find()) return new Command("corrigir_palavra", "errado", le.group(1), "certo", le.group(2));
        le = re("(?iu)^\\s*(?:(?:fom|fon|ofom|oni|ôni|onira|nexus)[\\s,]+)?(?:aprenda|aprende|aprender|guarde|grave) (?:a |o )?(?:palavra|nome) [\"“]?(.{2,40}?)[\"”.]?\\s*$").matcher(text); if (le.find()) return new Command("corrigir_palavra", "certo", le.group(1));
        if (q.isEmpty() || q.length() > 80) return null;
        Matcher un = re("^(?:por favor )?(?:voce )?(?:pode |consegue |quero |preciso )?(?:desinstal\\w*|(?:exclu\\w*|remov\\w*|apag\\w*|delet\\w*|tir\\w*)(?= (?:o |os |esse |este )?(?:app|aplicativo|programa|jogo) ))(?: o| a| os| as| esse| este)?(?: app| aplicativo| programa| jogo)?(?: do| da| de| chamado)? (.+?)(?: do tablet| deste tablet| daqui| por favor| pra mim| para mim)*$").matcher(q);
        if (un.find()) { String who = un.group(1).trim(); if (!is(who, ".*( e |,| depois | entao | que | todos).*|todos.*|tudo|isso|ele|ela|jogos|apps|aplicativos") && who.split(" ").length <= 5) return new Command("desinstalar_app", "nome", who); }
        String bare = panel(q);
        if (bare != null) return new Command("painel", "nome", bare);
        if (is(q, "(voltar|volte|volta)( uma tela)?")) return new Command("tecla", "nome", "voltar");
        if (is(q, "(ir para |va para )?(a )?(tela inicial|inicio)")) return new Command("tecla", "nome", "inicio");
        if (is(q, "(mostrar |mostre |ver )?(apps |aplicativos )?recentes")) return new Command("tecla", "nome", "recentes");
        if (is(q, "(mostrar |mostre |abrir |abra |ver )?(as )?notificacoes( do tablet)?")) return new Command("tecla", "nome", "notificacoes");
        if (is(q, "(aumentar|aumente|aumenta|subir|sobe)( o)? (volume|som)")) return new Command("volume", "nivel", "+");
        if (is(q, "(diminuir|diminua|diminui|abaixar|abaixe|baixar|baixe|baixa|abaixa)( o)? (volume|som)")) return new Command("volume", "nivel", "-");
        Matcher v = re("^(?:colocar |coloque |por )?(?:o )?volume (?:em |para |a )?(\\d{1,3}) ?%?$").matcher(q);
        if (v.find()) return new Command("volume", "nivel", v.group(1));
        if (is(q, "(pausar|pause|pausa|parar|pare)( a| o)? (musica|video|som)")) return new Command("midia", "acao", "pausar");
        if (is(q, "(proxima|pular|pule)( a)?( musica| faixa)")) return new Command("midia", "acao", "proxima");
        if (is(q, "(que horas sao|que hora e|me diga as horas|que dia e hoje)")) return new Command("hora");
        if (is(q, "(me )?(leia|ler|le|fale|diga|conte|mostre|quais sao|quais|o que tem|tem|chegou|chegaram)( (os|as|o|a|me|pra mim|para mim|algum|alguma|novos|novas))* ((meus|minhas) (avisos|notificacoes)|(avisos?|notificac(ao|oes)) (do|da|dos|das|de|no) (tablet|celular|aparelho|android|aplicativos?|apps?|bancos?|whatsapp))( de hoje| agora| em voz alta| pra mim| para mim)*")) return new Command("avisos_tablet");
        if (is(q, "(me )?(leia|ler|le|fale|diga|conte|mostre|quais sao|quais|o que tem( de novo)?|tem algum)( (os|as|o|a|me|pra mim|para mim))*( (recados|novidades|avisos|notificacoes|mensagens dos agentes|painel|dashboard|resumo do dia|resumo))( do painel| dos agentes| de hoje| em voz alta| pra mim| para mim)*") || is(q, "(o que tem no|como esta o|resumo do) (painel|dashboard|dia)")) return new Command("ler_painel");
        if (is(q, "(?:(?:me )?(?:leia|ler|le|de|da|fale|fala|diga|conte|conta|mostre|mostra|faca|faz|quero|quero ouvir|gere|passe|passa|manda|mande)(?: me)? )?(?:(?:o|um|meu|o meu) )?relatorio(?: completo| geral)? (?:do dia|de hoje|diario)(?: completo)?(?: em voz alta| por favor| pra mim| para mim| agora)*")) return new Command("relatorio_dia");
        if (is(q, "(?:(?:me )?(?:diga|explique|conte|fale) )?(?:por ?que|porque|por qual motivo)(?: e que)?(?: a| o| foi que a| foi que o)? (?:tela|tablet|ofom|fom|onira|interface|nexus)(?: do tablet| d[ao] (?:ofom|fom|onira))? (?:se )?(?:apagou|desligou|apaga|desliga|fechou|fecha|reiniciou|reinicia|esta apagando|esta desligando|fica apagando|fica desligando|travou|trava)(?: sozinh[ao]| do nada| de novo| agora| hoje)*") || is(q, "(?:(?:leia|ler|abra|abrir|mostre|ver) )?(?:o )?diario do tablet")) return new Command("diario_tablet");
        String ask = "(?:(?:me )?(?:leia|ler|le|diga|fale|fala|conte|conta|mostre|mostra|quero|quero ouvir|quais(?: sao)?|passe|passa|de|da)(?: me)?(?: para mim| pra mim)? )?(?:(?:a|as|o|os|minhas|meus|ultimas|principais) )*", end = "(?: (?:de hoje|do dia|de agora|do momento|em voz alta|por favor|para mim|pra mim|agora))*", tubes = "(?:(?:sugestoes|recomendacoes)(?: d[eo]s?| em)? (?:videos?(?: do youtube)?|youtube)|videos? (?:recomendados?|sugeridos?|novos)(?: (?:do|no) youtube)?)", papers = "(?:noticias|manchetes|jornal)";
        if (is(q, ask + papers + end)) return new Command("vitrine", "tipo", "noticias"); if (is(q, ask + tubes + end)) return new Command("vitrine", "tipo", "videos");
        if (is(q, ask + "(?:sugestoes|vitrine|(?:sugestoes|" + tubes + ") e (?:as )?" + papers + "|" + papers + " e (?:as |os )?(?:sugestoes|" + tubes + "))" + end)) return new Command("vitrine");
        Matcher tip = re("^(?:(?:me )?(?:de|da|diga|fale|fala|leia|quero|quero ouvir|mostre|passe|passa|conte|conta|quais(?: sao)?(?: as)?)(?: me)? )?(?:(?:as|umas|algumas|suas|minhas) )?(?:dicas?|sugestoes|sugestao|ideias)(?: d[ea]| para| pra)? (?:melhorias?|melhorar|melhora|aprimorar|aprimoramento|vender mais)(?: (?:em voz alta|por favor|hoje|agora))*(?: (?:(?:para|pra|pro|do|da|de|no|na|em|sobre|o|a) )*(.{2,40}))?$").matcher(q);
        if (tip.find()) { String who = company(tip.group(1)); if (who != null) return who.isEmpty() ? new Command("dicas") : new Command("dicas", "sobre", who); }
        if (is(q, "(silenciar|silencia|silencie|mudo|tirar o som|tira o som)")) return new Command("volume", "nivel", "0");
        if (is(q, "(tocar|toca|toque|continuar|continua|continue|voltar a tocar)( a)? (musica|video)")) return new Command("midia", "acao", "tocar");
        if (is(q, "(musica|faixa) anterior|voltar( a)? musica")) return new Command("midia", "acao", "anterior");
        if (is(q, "(tirar|tira|tire|bater|bate)( uma)? (foto|selfie)")) return new Command("abrir_app", "nome", "camera");
        Matcher t = re("^(?:(?:iniciar|inicie|liga|ligar|coloca|coloque|colocar|poe|por)(?: um| o)? )?(?:timer|temporizador|cronometro)(?: de| para| por)? (\\d{1,3}) ?(min|minutos?|h|horas?)$|^(?:me )?(?:avisa|avise|chama|chame) (?:daqui a|em) (\\d{1,3}) ?(min|minutos?|h|horas?)$").matcher(q);
        if (t.find()) { int n = Integer.parseInt(t.group(1) != null ? t.group(1) : t.group(3)); String u = t.group(2) != null ? t.group(2) : t.group(4); return new Command("temporizador", "minutos", String.valueOf(u.startsWith("h") ? n * 60 : n)); }
        Matcher a = re("^(?:(?:criar|crie|cria|colocar|coloque|coloca|por|poe|programar|programe|ligar|liga) )?(?:um |o )?(?:alarme|despertador|me (?:acorda|acorde|desperta))(?: para| pra)?(?: as| a)? (\\d{1,2})(?:(?::|h)(\\d{2})?| horas?)?(?: da manha| da tarde| da noite)?$").matcher(q);
        if (a.find()) { int hh = Integer.parseInt(a.group(1)); if (is(q, ".*(da tarde|da noite)$") && hh < 12) hh += 12; if (hh < 24) return new Command("alarme", "hora", String.format(Locale.ROOT, "%02d:%s", hh, a.group(2) == null ? "00" : a.group(2))); }
        Matcher y = re("^(?:pesquisar|pesquise|pesquisa|procurar|procure|procura|buscar|busque|busca)(?: por)? (.{2,60}) no youtube$|^(?:pesquisar|pesquise|pesquisa|procurar|procure|procura|buscar|busque|busca) no youtube(?: por)? (.{2,60})$").matcher(q);
        if (y.find()) { String s = y.group(1) != null ? y.group(1) : y.group(2); return new Command("abrir_link", "url", "https://www.youtube.com/results?search_query=" + s.trim().replace(' ', '+')); }
        Matcher m = OPEN.matcher(q);
        if (!m.find()) return null;
        String target = m.group(1).trim();
        String p = panel(target);
        if (p != null) return new Command("painel", "nome", p);
        // Several steps, files, links or PC requests need the agent (or the PC bridge).
        if (is(target, ".*( e |,| depois | entao | para | com | do pc| no pc| no computador|\\d{1,2}:\\d{2}|arquivo|pasta|foto |documento |site |pagina ).*")) return null;
        if (target.split(" ").length > 4) return null;
        return new Command("abrir_app", "nome", target);
    }

    /** "rapida" for short operational requests, "profunda" for writing and analysis. */
    static String taskKind(String text) {
        String q = norm(text);
        if (q.length() > 420) return "profunda";
        return Pattern.compile("\\b(analis\\w*|estrategi\\w*|planej\\w*|compar\\w*|escrev\\w*|redij\\w*|redig\\w*|cri[ae]r? (um |uma )?(texto|roteiro|plano|legenda|campanha|proposta)|explique|detalh\\w*|resum\\w*|revis\\w*|codigo|programa em|calcul\\w*)\\b").matcher(q).find() ? "profunda" : "rapida";
    }
    private static final java.util.regex.Pattern LINE = java.util.regex.Pattern.compile("(?m)^(\\d+) \\[([^\\]]+)\\] (.*)$");
    /** Number of the first element of this kind whose label matches. */
    static int find(String screen, String kind, String regex) {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("^" + regex + "$", java.util.regex.Pattern.CASE_INSENSITIVE); java.util.regex.Matcher m = LINE.matcher(screen);
        while (m.find()) if (m.group(2).equals(kind) && p.matcher(m.group(3).trim()).find()) return Integer.parseInt(m.group(1)); return -1;
    }
    static int last(String screen, String kind) { int n = -1; java.util.regex.Matcher m = LINE.matcher(screen); while (m.find()) if (m.group(2).equals(kind)) n = Integer.parseInt(m.group(1)); return n; }
    /** The text after the question, without the app's buttons. */
    static String reply(String screen, String head) { return reply(screen, head, 3400); }
    private static final String CHROME = "(?i)(claude|copy|copiar|retry|tentar de novo|edit|editar|share|compartilhar|.*(can make mistakes|pode cometer erros).*|(claude )?(sonnet|opus|haiku|fable).{0,14}|\\d+:\\d+)";
    /** Adds what the screen shows now to what was already read, without repeating lines. */
    static String stitch(String had, String now) {
        if (had.isEmpty()) return now; if (now.isEmpty() || had.contains(now)) return had; if (now.contains(had)) return now;
        String[] a = had.split("\n"), b = now.split("\n");
        for (int i = b.length - 1; i >= 0; i--) for (int j = a.length - 1; j >= Math.max(0, a.length - 40); j--) { String x = a[j], y = b[i]; if (x.length() < 3 || !(y.equals(x) || y.startsWith(x) || x.startsWith(y) && y.length() > 20)) continue; int k = 0; while (k < i && k < j && a[j - k - 1].equals(b[i - k - 1])) k++; if (j + 1 < a.length && i + 1 < b.length && !b[i + 1].startsWith(a[j + 1])) continue; if (j + 1 < a.length && i + 1 >= b.length) return had;
            StringBuilder o = new StringBuilder(); for (int m = 0; m < j; m++) o.append(a[m]).append('\n'); o.append(y.length() >= x.length() ? y : x); for (int m = i + 1; m < b.length; m++) o.append('\n').append(b[m]); return o.toString(); }
        return had + "\n" + now;
    }
    /** What is written below on a screen that no longer shows the question. */
    static String body(String screen) { StringBuilder b = new StringBuilder(); java.util.regex.Matcher m = LINE.matcher(screen); while (m.find()) if (m.group(2).equals("texto")) { String t = m.group(3).trim(); if (t.length() >= 3 && !t.matches(CHROME)) b.append(t).append('\n'); } return b.toString().trim(); }
    static String reply(String screen, String head, int max) {
        java.util.List<String> lines = new java.util.ArrayList<>(); java.util.regex.Matcher m = LINE.matcher(screen); int from = -1;
        while (m.find()) { if (!m.group(2).equals("texto")) continue; String t = m.group(3).trim(); if (!head.isEmpty() && AgentLogic.norm(t).startsWith(head)) from = lines.size() + 1; lines.add(t); }
        StringBuilder b = new StringBuilder();
        for (int i = Math.max(0, from); i < lines.size(); i++) { String t = lines.get(i);
            if (t.length() < 3 || t.matches(CHROME)) continue;
            b.append(t).append('\n'); if (b.length() > max) break; }
        return from < 0 ? "" : b.toString().trim();
    }
}
