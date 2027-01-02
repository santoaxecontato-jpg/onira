package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What OFOM knows about herself and the tablet she lives in: her own settings, real health, shortcuts she made, the screen recording, and how to find a tool she does not have yet.
 *  Pure rules. Every number comes from the {@link Port}; what the tablet cannot tell is said to be unknown. */
public final class Sistema implements Specialty {
    public interface Port {
        /** Measured now. Keys used here: ram_livre, ram_total (MB), ram_baixa (0/1), eu_mb, disco_livre, disco_total (MB), temperatura (°C), calor (0 to 6), economia (0/1), rede (0/1), primeira_ms, erros. A key that is missing is unknown. */
        Map<String,Double> facts();
        /** Signals worth a look, each one already with its evidence. */ List<String> risks();
        /** Own settings as the screen described them: id, nome, outros (names split by |), opcoes ({valor: nome}), valor, explica, categoria, onde.
         *  With tipo "lugar" it is only a place of the settings page: id, nome, outros, explica, categoria, onde. */ List<Map<String,Object>> settings();
        /** Changes one setting with the same function its button uses and reads it again. Null when the screen did not answer. */ String change(String id, String value) throws Exception;
        /** Shows a setting or a place on the settings page, without changing anything. Uses the same line of the change, so the tablet needs nothing new. */ default boolean lead(String id) throws Exception { return "aberto".equals(change("abrir:" + id, "aberto")); }
        /** package → name of the installed applications. */ Map<String,String> installed();
        /** An installed application as Android describes it. Null when no application has that name; "bloqueado" for banks and password managers.
         *  Keys: nome, pacote, versao, alvo (API level), origem (installer package), instalado, atualizado (dd/MM/yyyy), tamanho_mb, permissoes (granted, Android names),
         *  extras (already in Portuguese), boot, segundo_plano, sem_economia, sistema, uso_acesso (booleans), uso_min (minutes in front in the last 24 h). A missing key is unknown. */
        Map<String,Object> appInfo(String name);
        /** What the official store page says now: nome, autor, gratis (true/false), anuncios, compras, nota, privacidade (see {@link Sistema#safety}). Null when it is not there or could not be read. */ Map<String,Object> store(String pkg);
        boolean openStore(String pkg, String search);
        /** Installs after the yes and tells how it went; null where that does not exist, and then the page is opened for the person. */ default String install(String pkg, String nome) throws Exception { return null; }
        default boolean installs() { return false; }
        String record(boolean on) throws Exception;
        /** op: criar, desligar, listar. */ String shortcut(String op, String name, String request) throws Exception;
    }
    private static final String AREA = "Sistema";
    private static final String[] TOOLS = {
        "ajustes|"+AREA+"|Diz quais são os ajustes da própria OFOM e como estão|Autoconhecimento|quais são os seus ajustes|nome?|||nenhuma|nenhum|0|nunca|valores lidos da tela|leitura|repete fala",
        "ajuste_mudar|"+AREA+"|Muda um ajuste da própria OFOM|Autoconhecimento|desligue o som das notificações|nome,valor|||OFOM aberta na tela|muda o ajuste com a mesma função do botão|1|ferramenta|o ajuste lido depois é o pedido|leitura|",
        "ajuste_abrir|"+AREA+"|Mostra na tela onde fica um ajuste da OFOM|Autoconhecimento|me leve até o som das notificações|nome|||OFOM aberta na tela|mostra a página de Ajustes no lugar certo|0|nunca|a tela respondeu que abriu|leitura|repete tela",
        "diagnostico|"+AREA+"|Mede o tablet e explica lentidão, memória, espaço e calor|Saúde|por que você está lenta||||nenhuma|nenhum|0|nunca|números lidos do Android|leitura|repete fala",
        "seguranca|"+AREA+"|Procura sinais que merecem atenção|Saúde|tem algum risco no tablet||||nenhuma|nenhum|0|nunca|estado lido do Android|leitura|repete fala",
        "gravar_tela|"+AREA+"|Grava a tela em vídeo, sem som|Gravação|grave a tela; pare de gravar a tela|acao|||o Android pergunta a cada gravação|cria um vídeo em Filmes, OFOM|1|ferramenta|o vídeo existe e não está vazio|texto|",
        "atalho_criar|"+AREA+"|Cria um atalho da OFOM que faz um pedido|Atalhos|crie um atalho chamado Bom dia para relatório do dia|nome,pedido|||tela inicial que aceite atalhos|cria um atalho da própria OFOM|1|ferramenta|o atalho está na lista|texto|",
        "atalho_desligar|"+AREA+"|Desliga um atalho que a OFOM criou|Atalhos|desligue o atalho Bom dia|nome|||o atalho ser da OFOM|o atalho deixa de funcionar|1|ferramenta|o atalho aparece desligado|texto|",
        "avaliar_app|"+AREA+"|Avalia um aplicativo instalado: permissões, origem, atualização e tamanho|Saúde|avalie o aplicativo Canva|nome|||nenhuma|nenhum|0|nunca|dados lidos do Android|leitura|repete fala",
        "atalhos|"+AREA+"|Lista os atalhos que a OFOM criou|Atalhos|quais são os seus atalhos||||nenhuma|nenhum|0|nunca|lista lida do Android|leitura|repete fala",
        "descobrir_ferramenta|"+AREA+"|Procura como fazer algo que a OFOM ainda não faz|Expansão|encontre um aplicativo para editar fotos|objetivo,apps?|||nenhuma|pode abrir a Play Store, depois do seu sim|1|ferramenta|a recomendação ficou registrada|leitura|fala"
    };
    /** The same tools, short, for the models. */
    public static final String GUIDE = "\najustes{nome?} ajustes da própria OFOM, valores, para que servem e onde ficam\najuste_abrir{nome} leva até um ajuste ou categoria dos Ajustes da OFOM, sem mudar nada\najuste_mudar{nome,valor} muda um ajuste da OFOM (pede o sim)\ndiagnostico{} por que está lento, memória, calor, espaço\nseguranca{} sinais de risco no tablet\navaliar_app{nome} permissões, origem, versão, tamanho e segundo plano de um aplicativo instalado\ngravar_tela{acao:iniciar|parar}\natalho_criar{nome,pedido}\natalho_desligar{nome}\natalhos{}\ndescobrir_ferramenta{objetivo,apps?} quando nada acima resolve: confere o que já existe e valida na Play Store até 3 pacotes gratuitos que você sugerir em apps (ex.: com.empresa.app,com.outra.app). Use antes de dizer que não consegue; nunca recomende app sem isto";

    /** Known ways, from the lightest to the heaviest: id | what it is about | words | own tool | what Android already does | names of apps that do it | packages to verify | store search. */
    private static final String[] WAYS = {
        "gravar_tela|gravar a tela|\\bgrav\\w+ .*\\btela\\b|gravar_tela||||",
        "ler_voz|ler documentos em voz alta|\\b(?:ler|leitura|leia)\\b.*\\b(?:document|arquivo|texto|livro)\\w*.*\\bvoz\\b|ler_arquivo||||",
        "texto_imagem|reconhecer texto em imagem|\\b(?:reconhec|extra|ler|copi|ocr)\\w*\\b.*\\btextos?\\b.*\\b(?:imag|foto)|analisar_arquivo||lens|com.google.ar.lens|reconhecer texto em foto",
        "traduzir|traduzir|\\btradu\\w+|||tradutor|translate|com.google.android.apps.translate|tradutor",
        "recursos|acompanhar memória, espaço e calor|\\b(?:monitor|acompanh)\\w+.*\\b(?:recurso|memoria|sistema|desempenho|bateria)|diagnostico||||",
        "downloads|organizar arquivos e downloads|\\b(?:organiz|arrum|limp)\\w+.*\\b(?:download|arquivo|pasta)|listar_arquivos||files|arquivos|com.google.android.apps.nbu.files|gerenciador de arquivos",
        "editar_foto|editar fotos|\\b(?:edit|retoc|recort|melhor)\\w+.*\\b(?:foto|imag)|||snapseed|lightroom|picsart|canva|photoshop|com.niksoftware.snapseed|editor de fotos",
        "editar_video|editar vídeos|\\b(?:edit|cort|mont)\\w+.*\\bvideo|||capcut|inshot|youcut|davinci|com.lemon.lvoverseas,com.camerasideas.instashot|editor de vídeo",
        "compactar|compactar e abrir ZIP|\\b(?:compact|zip|descompact|extrair)\\w*|||files|zarchiver|rar|com.google.android.apps.nbu.files|compactar arquivos zip",
        "converter|converter arquivos|\\bconvert\\w+|||conversor|converter|cloudconvert||conversor de arquivos",
        "digitalizar|digitalizar documentos|\\b(?:digitaliz|escane|scan)\\w*|||drive|scan|com.google.android.apps.docs,com.adobe.scan.android|digitalizar documentos",
        "pdf|criar PDF|\\b(?:cri|ger|faz|salv)\\w+.*\\bpdf||Abra o documento ou a página, toque em Imprimir e escolha Salvar como PDF. O Android faz isso sem instalar nada.|||criar pdf",
        "playlist|criar playlists|\\bplaylist|||spotify|youtube music|deezer|com.google.android.apps.youtube.music|playlist de música",
        "nuvem|guardar arquivos na nuvem|\\bnuvem\\b|||drive|onedrive|dropbox|com.google.android.apps.docs|armazenamento em nuvem",
    };
    private static final class Way { String id, name, tool, tip, search; Pattern words; List<String> labels = new ArrayList<>(), packs = new ArrayList<>(); }
    /** Fields between "tip" and the last are app names, then packages (they have dots). */
    private static Way way(String line) {
        String[] f = line.split("\\|(?![^(]*\\))", -1); Way w = new Way(); w.id = f[0]; w.name = f[1]; w.words = Pattern.compile(f[2]); w.tool = f[3]; w.tip = f[4]; w.search = f[f.length - 1];
        for (int i = 5; i < f.length - 1; i++) for (String x : f[i].split(",")) if (x.contains(".")) w.packs.add(x.trim()); else if (!x.trim().isEmpty()) w.labels.add(x.trim()); return w;
    }
    private static final List<Way> ALL = new ArrayList<>(); static { for (String l : WAYS) ALL.add(way(l)); }

    private final Env env; private final Port port; private final Store store;
    public Sistema(Env e, Port p, Store s) { env = e; port = p; store = s; }
    @Override public String[] tools() { return TOOLS; }

    /* ---- Phrases ---- */
    private static final Pattern RECORD = Pattern.compile("(?:par|encerr|termin|finaliz)\\w* (?:de )?(?:a )?(?:gravar|gravacao)(?: d?a tela)?|(?:grav|film|registr)\\w+ (?:a |minha )?tela(?: .*)?|(?:inici|comec)\\w+ (?:a )?grava(?:r|cao)(?: d?a tela)(?: .*)?");
    private static final Pattern FIND = Pattern.compile("(?:(?:encontr|procur|descubr|descobr|ach|busc|busqu|recomend|suger|sugir|indi[cq]|preciso|existe|tem)\\w*(?: me)?(?: de)? )?(?:um |uma |algum |alguma |outro |outra )?(?:bom |boa |novo |nova )?(?:app|aplicativo|ferramenta|programa)s?(?: gratis| gratuit[ao])? (?:para|pra|que|de) (?:eu )?(.{4,80})");
    private static final Pattern SLOW = Pattern.compile("(?:por ?que|pq) .*\\b(?:lent[ao]|travando|trava|demorand[ao]|demora|devagar|pesad[ao]|quente|esquentando)\\b.*|(?:faca |faz |rode |rodar )?(?:um )?diagnostico(?: (?:geral|completo|rapido|agora|hoje|d[aeo]s? (?:seu |sua |meu |minha )?(?:tablet|aparelho|dispositivo|sistema|android|fom|fon|ofom|onira|oni|nexus|voce|memoria|bateria|internet|rede|conexao|desempenho|velocidade|armazenamento|voz|microfone|aplicativos?)\\b).*)?|(?:o que|quem) (?:esta |ta )?(?:consumindo|gastando|ocupando|pesando).*|como (?:esta|ta) (?:a )?(?:sua )?(?:saude|desempenho|memoria)(?: d.*)?|quanta memoria .*");
    private static final Pattern RISK = Pattern.compile("(?:tem|ha|existe|verifi\\w+|procur\\w+|analis\\w+|chec\\w+) .*\\b(?:risco|virus|seguranca|suspeit[ao]|ameaca|perigo|espionand)\\w*\\b.*|(?:meu |o )?tablet (?:esta )?(?:segur[ao]|protegido)|como esta a seguranca.*");
    private static final Pattern LIST = Pattern.compile("(?:quais|list\\w+|mostr\\w+|diga)(?: sao)?(?: os)?(?: seus| meus| todos os)? ajustes(?: .*)?|(?:quais|list\\w+|mostr\\w+)(?: sao)?(?: as)?(?: suas)? configuracoes(?: d[ao] (?:fom|fon|ofom|onira|oni|nexus))?");
    private static final Pattern CUTS = Pattern.compile("(?:quais|list\\w+|mostr\\w+)(?: sao)?(?: os)?(?: seus| meus)? atalhos(?: .*)?");
    private static final Pattern CUT_ON = Pattern.compile("(?:cri|faz|faca|adicion|coloqu|coloc)\\w* (?:um )?atalho (?:chamado |com o nome |de nome )?(.{2,30}?) (?:para|que|com o pedido) (.{3,200})");
    private static final Pattern CUT_OFF = Pattern.compile("(?:deslig|desativ|desabilit|remov|apag|exclu|tir)\\w* (?:o |esse |este )?atalho(?: rapido)?(?: chamado| de nome)? (.{2,40})");
    private static final Pattern SWITCH = Pattern.compile("(ligue|liga|ligar|ative|ativa|ativar|habilite|habilitar|mostre|mostrar|desligue|desliga|desligar|desative|desativa|desativar|desabilite|desabilitar|esconda|esconder|oculte|ocultar) (?:o |a |os |as )?(?:seu |sua |seus |suas )?(.{3,60})");
    private static final Pattern PUT = Pattern.compile("(?:mud|troc|coloqu|coloc|deix|ajust|defin|configur|alter)\\w* (?:o |a |os |as )?(?:seu |sua |seus |suas )?(.{3,60}?) (?:para|pra|em|como|no|na) (?:o |a )?(.{1,40})");

    /** The way to a place of the settings page. "(seus|da OFOM)" makes it hers for sure; without it, what belongs to Android stays with Android. */
    private static final Pattern LEAD = Pattern.compile("(onde (?:que )?(?:fica|ficam|esta|estao|encontro|acho|vejo|mudo|ajusto|configuro)|(?:me )?(?:lev\\w+|gui\\w+) (?:ate|para|pra)|me mostr\\w+ onde (?:fica|ficam|esta|estao)|v[ao] (?:para|ate|em|ao?s?)|ir (?:para|ate)|abr\\w+|mostr\\w+)(?: (?:o|a|os|as))?(?: (seu|sua|seus|suas))? (?:(ajustes?|configurac\\w+|opco\\w+|categoria)(?: (?:de|do|da|dos|das))?(?: (?:o|a|os|as))? )?(.{3,60}?)( (?:nos|nas|dos|das|em) (?:seus |suas |teus )?(?:ajustes|configuracoes))?( (?:da|do|na|no) (?:fom|fon|ofom|onira|oni|nexus))?");
    private static final Pattern MEAN = Pattern.compile("(?:(?:me )?expli\\w+(?: o que (?:e|faz))?|o que (?:e|faz)|(?:para|pra) que serve)(?: (?:o|a|os|as))? (?:(?:seu |sua )?ajuste(?: (?:de|do|da))? )?(.{3,60}?)(?: (?:nos|dos) (?:seus )?ajustes)?(?: da (?:fom|fon|ofom|onira|oni))?");
    private static final String ANDROID = "wi ?fi|bluetooth|tela|som|bateria|armazenamento|aplicativos|rede|internet|acessibilidade|notificacoes|data|idioma|teclado|localizacao|seguranca|brilho|modo aviao|tablet|android|sistema";
    private static final Pattern RATE = Pattern.compile("(?:(?:avali|analis|examin)\\w+ (?:o |a )?(?:app|aplicativo) (?:do |da )?|quais (?:sao )?(?:as )?permiss\\w+ (?:do|da|tem o|tem a) (?:(?:app|aplicativo) )?|que permiss\\w+ (?:o|a) (?:(?:app|aplicativo) )?(?=.+ tem$))(.{2,40}?)(?: tem)?");

    @Override public Act read(String said, boolean whole) {
        String s = Text.tidy(said).replaceAll("[\\s.!?]+$", "").replaceFirst("(?i)^(?:ei |oi |ok )?(?:fom|fon|ofom|oni|onira)[, ]+", "").replaceFirst("(?i)^(?:por favor|você pode|pode)[, ]+", ""), f = Text.fold(s), k = Text.key(s); if (k.length() < 5 || k.length() > 260) return null; Matcher m;
        Matcher r = RATE.matcher(f); if (r.matches() && !r.group(1).matches("(?:fom|fon|ofom|onira|oni|nexus|tablet|android).*")) return new Act("avaliar_app", "nome", s.substring(r.start(1), r.end(1)));
        if (RECORD.matcher(k).matches()) return new Act("gravar_tela", "acao", k.matches("(?:par|encerr|termin|finaliz).*") ? "parar" : "iniciar");
        if (LIST.matcher(k).matches()) return new Act("ajustes"); if (CUTS.matcher(k).matches()) return new Act("atalhos");
        if (SLOW.matcher(k).matches() && !k.matches(".*\\b(?:loja|site|venda|pedido|entrega|cliente|empresa|negocio|firma|financ|caixa|computador|pc|bateria)\\w*\\b.*")) return new Act("diagnostico"); if (RISK.matcher(k).matches() && !k.matches(".*\\b(?:loja|negocio|empresa|campanha|contrato|investimento)\\w*\\b.*") && !k.matches(".*\\brisco\\w* (?:para |com )?[nd]?[ao] (?!(?:meu |minha |seu |sua )?(?:tablet|aparelho|dispositivo|sistema|android|onira|rede|internet|wifi|celular|app|aplicativo|instala|permiss)).*")) return new Act("seguranca");
        if (k.matches("(?:quais|list\\w+|mostr\\w+|encontr\\w+|ach\\w+)?(?: sao)?(?: os)?(?: meus)? ?(?:maiores arquivos|arquivos (?:maiores|grandes|mais pesados))(?: .*)?")) return new Act("arquivos_grandes"); if (k.matches("(?:tenho|tem|quais|list\\w+|mostr\\w+|encontr\\w+|ach\\w+|procur\\w+)?(?: sao)?(?: os)?(?: meus)? ?arquivos (?:repetidos|duplicados)(?: .*)?")) return new Act("arquivos_repetidos");
        m = CUT_OFF.matcher(f); if (m.matches()) return new Act("atalho_desligar", "nome", s.substring(m.start(1)));
        if (!whole) { return toggle(s, f, k); }
        Act way = lead(k); if (way != null) return way;
        m = CUT_ON.matcher(f); if (m.matches()) return new Act("atalho_criar", "nome", s.substring(m.start(1), m.end(1)), "pedido", s.substring(m.start(2)));
        m = FIND.matcher(f); if (m.matches() && (match(Text.key(m.group(1))) != null)) return new Act("descobrir_ferramenta", "objetivo", s.substring(m.start(1)));
        return toggle(s, f, k);
    }
    /** Only places the page really described. A name that is also a panel, an application or a function of Android is left to its owner, unless the person says it is hers. */
    private Act lead(String k) {
        Matcher m = LEAD.matcher(k); if (m.matches()) { String name = m.group(4); boolean mine = m.group(2) != null || m.group(5) != null && m.group(5).matches(".*(?:seus|suas|teus).*") || m.group(6) != null, word = m.group(3) != null || m.group(5) != null, asks = m.group(1).matches("(?:onde|me mostr|(?:me )?(?:lev|gui)).*"); Map<String,Object> c = place(name);
            if (c != null && (mine && (word || asks) || (word || asks) && !name.matches(ANDROID) && Guia.find(name) == null && (word || env.panel(Text.fold(name)) == null))) return new Act("ajuste_abrir", "nome", Json.str(c.get("nome"))); }
        m = MEAN.matcher(k); if (m.matches()) { Map<String,Object> c = setting(m.group(1)); if (c != null && Guia.find(m.group(1)) == null) return new Act("ajustes", "nome", Json.str(c.get("nome"))); }
        return null;
    }
    /** Only a name that is really one of OFOM's settings is taken; anything else follows the old paths. */
    private Act toggle(String s, String f, String k) {
        Matcher m = SWITCH.matcher(f); if (m.matches()) { Map<String,Object> c = setting(Text.key(m.group(2))); if (c != null) { boolean off = m.group(1).matches("des.*|esc.*|ocu.*"); if (options(c).containsKey(off ? "off" : "on")) return new Act("ajuste_mudar", "nome", Json.str(c.get("nome")), "valor", off ? "off" : "on"); } }
        m = PUT.matcher(f); if (m.matches()) { Map<String,Object> c = setting(Text.key(m.group(1))); if (c != null) { String v = option(c, m.group(2)); if (v != null) return new Act("ajuste_mudar", "nome", Json.str(c.get("nome")), "valor", v); return new Act("?ajuste", "pergunta", "Para " + Json.str(c.get("nome")).toLowerCase(java.util.Locale.ROOT) + ", posso usar: " + String.join(", ", options(c).values()) + ". Qual?"); } }
        return null;
    }
    private static boolean isPlace(Map<String,Object> c) { return "lugar".equals(c.get("tipo")); }
    private List<Map<String,Object>> own() { List<Map<String,Object>> l = new ArrayList<>(); for (Map<String,Object> c : port.settings()) if (!isPlace(c)) l.add(c); return l; }
    private Map<String,Object> setting(String name) { return named(name, own()); }
    /** A setting first, then a place. */
    private Map<String,Object> place(String name) { Map<String,Object> c = setting(name); if (c != null) return c; List<Map<String,Object>> l = new ArrayList<>(); for (Map<String,Object> x : port.settings()) if (isPlace(x)) l.add(x); return named(name, l); }
    private static Map<String,Object> named(String name, List<Map<String,Object>> list) {
        String n = name.replaceFirst("^(?:o|a|os|as) ", ""); for (Map<String,Object> c : list) { if (n.equals(Text.key(Json.str(c.get("nome")))) || n.equals(Json.str(c.get("id")))) return c; for (String x : Json.str(c.get("outros")).split("\\|")) if (!x.trim().isEmpty() && n.equals(Text.key(x))) return c; } return null;
    }
    private static Map<String,String> options(Map<String,Object> c) { Map<String,String> o = new LinkedHashMap<>(); Object v = c.get("opcoes"); if (v instanceof Map) for (Map.Entry<?,?> e : ((Map<?,?>) v).entrySet()) o.put(String.valueOf(e.getKey()), String.valueOf(e.getValue())); return o; }
    private static String option(Map<String,Object> c, String said) { String w = Text.key(said); if (w.isEmpty()) return null; if (w.matches("ligad[oa]|ligar|ligue|sim|ativad[oa]|ativo")) w = "on"; if (w.matches("desligad[oa]|desligar|desligue|nao|desativad[oa]")) w = "off"; for (Map.Entry<String,String> e : options(c).entrySet()) if (w.equals(Text.key(e.getKey())) || w.equals(Text.key(e.getValue()))) return e.getKey(); for (Map.Entry<String,String> e : options(c).entrySet()) if (w.length() > 3 && Text.key(e.getValue()).contains(w)) return e.getKey(); return null; }
    private static Way match(String k) { for (Way w : ALL) if (w.words.matcher(k).find()) return w; return null; }

    /* ---- Answers ---- */
    @Override public String run(Act a) throws Exception {
        switch (a.tool) {
            case "ajustes": return list(a.arg("nome")); case "ajuste_abrir": return show(a.arg("nome")); case "ajuste_mudar": return change(a.arg("nome"), a.arg("valor"));
            case "diagnostico": return diagnosis(port.facts()); case "seguranca": { List<String> r = port.risks(); return r.isEmpty() ? "Não encontrei sinal de risco no que o Android me deixa ver. Isso não substitui o Play Protect, que examina os aplicativos por dentro." : (r.size() == 1 ? "Encontrei um ponto para você olhar: " : "Encontrei " + r.size() + " pontos para você olhar: ") + String.join("; ", r) + ". Não mudei nada."; }
            case "avaliar_app": return rate(a.arg("nome"));
            case "gravar_tela": return port.record(!a.arg("acao").startsWith("par")); case "atalhos": return port.shortcut("listar", "", ""); case "atalho_criar": return port.shortcut("criar", a.arg("nome"), a.arg("pedido"));
            case "atalho_desligar": if (!env.confirm("Desligar o atalho \"" + a.arg("nome") + "\"?")) return NO; return port.shortcut("desligar", a.arg("nome"), "");
            case "descobrir_ferramenta": return discover(a.arg("objetivo"), a.arg("apps"));
            default: return "SEM_DADOS: não sei fazer isso.";
        }
    }
    private static final String NO = "SEM_DADOS: Certo, não mudei nada.";
    private String list(String name) {
        List<Map<String,Object>> all = own(); if (all.isEmpty()) return "SEM_DADOS: Não consegui ler meus ajustes agora. Abra a OFOM na tela e peça de novo.";
        Map<String,Object> one = name.isEmpty() ? null : setting(Text.key(name)); if (one != null) return Json.str(one.get("nome")) + ": " + now(one) + "." + about(one) + " Pode ser: " + String.join(", ", options(one).values()) + "." + spot(one);
        if (!name.isEmpty()) { Map<String,Object> p = place(Text.key(name)); if (p != null) return Json.str(p.get("nome")) + "." + about(p) + spot(p); }
        Map<String,List<String>> by = new LinkedHashMap<>(); for (Map<String,Object> c : all) by.computeIfAbsent(Json.str(c.get("categoria")), k -> new ArrayList<>()).add(Json.str(c.get("nome")) + ": " + now(c));
        StringBuilder b = new StringBuilder("Tenho " + all.size() + " ajustes que você pode mudar falando. "); for (Map.Entry<String,List<String>> e : by.entrySet()) b.append(e.getKey().isEmpty() ? "" : "Em " + e.getKey() + ". ").append(String.join(". ", e.getValue())).append(". "); return b.toString().trim();
    }
    private static String about(Map<String,Object> c) { String x = Json.str(c.get("explica")); return x.isEmpty() ? "" : " " + x + (x.matches(".*[.!?]$") ? "" : "."); }
    private static String spot(Map<String,Object> c) { String x = Json.str(c.get("onde")); return x.isEmpty() ? "" : " Fica em " + x.replace(" › ", ", ") + "."; }
    /** Opens the page and goes to the item. Nothing is changed; the answer says it is there only when the screen confirmed. */
    private String show(String name) throws Exception {
        if (port.settings().isEmpty()) return "SEM_DADOS: Não consegui ler meus ajustes agora. Abra a OFOM na tela e peça de novo."; Map<String,Object> c = place(Text.key(name)); if (c == null) return "SEM_DADOS: Não encontrei " + name + " nos meus ajustes. Peça \"quais são os seus ajustes\" para ver a lista.";
        env.run(new Act("painel", "nome", "ajustes")); String title = Json.str(c.get("nome")); if (!port.lead(Json.str(c.get("id")))) return "SEM_DADOS: Abri os Ajustes, mas a tela não confirmou o lugar." + spot(c);
        return "Aqui está: " + title + "." + spot(c) + (isPlace(c) ? "" : " Agora: " + now(c) + ". Se quiser mudar, é só pedir.");
    }
    private static String now(Map<String,Object> c) { String v = Json.str(c.get("valor")); return options(c).getOrDefault(v, v.isEmpty() ? "não informado" : v).toLowerCase(java.util.Locale.ROOT); }
    private String change(String name, String value) throws Exception {
        Map<String,Object> c = setting(Text.key(name)); if (c == null) return "SEM_DADOS: Não tenho um ajuste chamado " + name + ". Peça \"quais são os seus ajustes\" para ver a lista."; String v = option(c, value), title = Json.str(c.get("nome")); if (v == null) return "SEM_DADOS: " + title + " só aceita: " + String.join(", ", options(c).values()) + ".";
        String to = options(c).get(v).toLowerCase(java.util.Locale.ROOT); if (v.equals(Json.str(c.get("valor")))) return title + " já está assim: " + to + ".";
        if (!env.confirm("Mudar " + title.toLowerCase(java.util.Locale.ROOT) + " de " + now(c) + " para " + to + "?")) return NO;
        String got = port.change(Json.str(c.get("id")), v); if (got == null) return "SEM_DADOS: A tela não confirmou a mudança. Abra a OFOM e peça de novo."; return got.equals(v) ? title + ": " + to + ". Conferi, está valendo." : "SEM_DADOS: Tentei mudar, mas o ajuste continua em " + options(c).getOrDefault(got, got).toLowerCase(java.util.Locale.ROOT) + ".";
    }

    private static String mb(double v) { return v >= 1024 ? String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f GB", v / 1024) : Math.round(v) + " MB"; }
    private static double get(Map<String,Double> f, String k) { Double v = f.get(k); return v == null ? Double.NaN : v; }
    /** Causes with evidence, the strongest first. Without evidence it says so instead of guessing. */
    public static String diagnosis(Map<String,Double> f) {
        List<String> why = causes(f), ok = new ArrayList<>(); double rl = get(f, "ram_livre"), rt = get(f, "ram_total"), dl = get(f, "disco_livre"), t = get(f, "temperatura"), me = get(f, "eu_mb");
        if (!Double.isNaN(rl) && !Double.isNaN(rt)) ok.add("memória livre " + mb(rl) + " de " + mb(rt)); if (!Double.isNaN(me)) ok.add("eu estou usando " + mb(me)); if (!Double.isNaN(dl)) ok.add("espaço livre " + mb(dl)); if (!Double.isNaN(t)) ok.add("bateria a " + Math.round(t) + " graus");
        if (ok.isEmpty() && why.isEmpty()) return "SEM_DADOS: O Android não me deixou medir nada agora.";
        return (why.isEmpty() ? "Não encontrei causa de lentidão agora. " : (why.size() == 1 ? "A causa mais provável: " : "As causas prováveis, da mais forte para a mais fraca: ") + String.join("; ", why) + ". ") + "Medi agora: " + String.join(", ", ok) + ".";
    }
    public static List<String> causes(Map<String,Double> f) {
        List<String> w = new ArrayList<>(); double rl = get(f, "ram_livre"), rt = get(f, "ram_total"), dl = get(f, "disco_livre"), dt = get(f, "disco_total"), first = get(f, "primeira_ms");
        if (get(f, "ram_baixa") == 1 || rl / rt < .1) w.add("o tablet está com pouca memória, só " + mb(rl) + " livres de " + mb(rt) + "; feche aplicativos que não está usando");
        if (get(f, "calor") >= 2 || get(f, "temperatura") >= 43) w.add("o tablet está quente" + (Double.isNaN(get(f, "temperatura")) ? "" : ", " + Math.round(get(f, "temperatura")) + " graus,") + " e o Android reduz a velocidade para esfriar");
        if (get(f, "eu_mb") > 900) w.add("eu mesma estou usando muita memória, " + mb(get(f, "eu_mb")) + "; feche e abra a OFOM");
        if (dl / dt < .08) w.add("o armazenamento está quase cheio, " + mb(dl) + " livres");
        if (get(f, "economia") == 1) w.add("a economia de bateria está ligada e deixa tudo mais lento");
        if (get(f, "rede") == 0) w.add("o tablet está sem internet, então as inteligências externas não respondem"); else if (first > 4000) w.add("as inteligências gratuitas estão levando " + Math.round(first / 1000) + " segundos para começar a responder; essa demora é da internet, não do tablet");
        return w;
    }
    /** What deserves an unasked warning: only what can lose data or hurt the tablet, with its number. */
    public static String alert(Map<String,Double> f) { double dl = get(f, "disco_livre"), dt = get(f, "disco_total"); if (dl / dt < .04 || dl < 600) return "Espaço acabando|Restam " + mb(dl) + " livres. Sem espaço, fotos, conversas e atualizações podem falhar. Peça: \"arquivos grandes\"."; if (get(f, "temperatura") >= 46 || get(f, "calor") >= 4) return "Tablet muito quente|" + (Double.isNaN(get(f, "temperatura")) ? "O Android avisou superaquecimento." : "A bateria está a " + Math.round(get(f, "temperatura")) + " graus.") + " Tire do sol ou do carregador por alguns minutos."; return ""; }

    /* ---- Finding a tool that is missing ---- */
    public static final String LOOKING = "em investigação", SUGGESTED = "recomendado", WAITING = "aguardando instalação", INSTALLED = "instalado, falta testar", READY = "funciona", LATER = "adiado", REFUSED = "rejeitado";
    @SuppressWarnings("unchecked") private synchronized Map<String,Object> book() { Map<String,Object> o = Json.object(store.read("expansao")); return o == null ? new LinkedHashMap<>() : o; }
    private synchronized void keep(String id, Object... kv) { Map<String,Object> b = book(); Map<String,Object> o = Json.object(Json.write(b.getOrDefault(id, new LinkedHashMap<String,Object>()))); if (o == null) o = new LinkedHashMap<>(); for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); o.put("em", env.now().withNano(0).toString()); b.put(id, o); while (b.size() > 60) b.remove(b.keySet().iterator().next()); store.write("expansao", Json.write(b)); }
    private Map<String,Object> item(String id) { Object o = book().get(id); return o == null ? null : Json.object(Json.write(o)); }

    private String discover(String goal, String apps) throws Exception {
        String k = Text.key(goal); Way w = match(k); String id = w != null ? w.id : k.length() > 40 ? k.substring(0, 40) : k, name = w != null ? w.name : goal.trim(); if (k.length() < 3) return "SEM_DADOS: O que você quer fazer?";
        // 1. Her own ability. 2. What Android already does. 3. What is already installed.
        if (w != null && !w.tool.isEmpty() && !"0".equals(env.probe("tem:" + w.tool))) { ToolBook.Tool t = ToolBook.get(w.tool); String miss = ""; for (String p : t.needs) if (!env.allowed(p)) miss = " Só falta ativar " + Runner.PERMISSION.getOrDefault(p, p) + "."; return "Isso eu já faço, sem instalar nada: " + Text.fold(t.about.substring(0, 1)) + t.about.substring(1) + "." + (t.says.isEmpty() ? " É só pedir." : " Diga: \"" + t.says.split(";")[0] + "\".") + miss; }
        if (w != null && !w.tip.isEmpty()) return "Não precisa instalar nada. " + w.tip;
        Map<String,Object> known = item(id); if (known != null && READY.equals(known.get("estado")) && port.installed().containsKey(Json.str(known.get("pacote")))) return "Para " + name + " você já aprovou e testou o " + Json.str(known.get("app")) + ". Diga: \"abra o " + Json.str(known.get("app")) + "\".";
        if (w != null) for (Map.Entry<String,String> e : port.installed().entrySet()) for (String l : w.labels) if ((" " + Text.key(e.getValue()) + " ").contains(" " + Text.key(l))) { keep(id, "objetivo", name, "app", e.getValue(), "pacote", e.getKey(), "estado", known != null && READY.equals(known.get("estado")) ? READY : INSTALLED, "porque", "já estava no tablet"); return "Você já tem o " + e.getValue() + " instalado e ele serve para " + name + ". Consigo abrir o aplicativo; o que acontece dentro dele eu ainda não testei. Diga: \"abra o " + e.getValue() + "\"."; }
        // 4. A new free app, only after its official page confirms it.
        List<String> packs = new ArrayList<>(); for (String p : apps.split("[,;\\s]+")) if (p.matches("[A-Za-z]\\w*(?:\\.\\w+){1,8}") && packs.size() < 3) packs.add(p); if (packs.isEmpty() && w != null) packs.addAll(w.packs);
        if (packs.isEmpty()) { keep(id, "objetivo", name, "estado", LOOKING, "porque", "ainda sem candidato confirmado"); return "SEM_DADOS: Ainda não tenho uma ferramenta para " + name + ". Registrei em Expansão de Capacidades. Sugira até 3 pacotes gratuitos da Play Store em \"apps\" e chame de novo para eu conferir cada um."; }
        if ("0".equals(env.probe("rede"))) return "SEM_DADOS: Ainda não tenho uma ferramenta para " + name + " e estou sem internet para procurar.";
        String best = null; Map<String,Object> page = null; double top = -1; for (String p : packs) { Map<String,Object> s = port.store(p); if (s == null || !Boolean.TRUE.equals(s.get("gratis"))) continue; double n = s.get("nota") instanceof Number ? ((Number) s.get("nota")).doubleValue() : 0; n -= (Boolean.TRUE.equals(s.get("anuncios")) ? .5 : 0) + penalty(Json.map(s.get("privacidade"))); if (n > top) { top = n; best = p; page = s; } }
        if (best == null) { keep(id, "objetivo", name, "estado", LOOKING, "porque", "a Play Store não confirmou nenhum gratuito"); if (w != null && env.confirm("Não consegui confirmar um aplicativo gratuito para " + name + ". Abro a busca da Play Store para você escolher?")) return port.openStore("", w.search) ? "Abri a busca. Confira o desenvolvedor, as permissões e se tem anúncios antes de instalar." : "SEM_DADOS: A Play Store não abriu."; return "SEM_DADOS: A Play Store não confirmou um aplicativo gratuito para " + name + ". Deixei em investigação."; }
        String app = Json.str(page.get("nome")), about = "do desenvolvedor " + Json.str(page.get("autor")) + ", gratuito" + (Boolean.TRUE.equals(page.get("anuncios")) ? ", com anúncios" : "") + (Boolean.TRUE.equals(page.get("compras")) ? ", com compras opcionais" : "") + (page.get("nota") instanceof Number ? ", nota " + String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", ((Number) page.get("nota")).doubleValue()) : "") + ". " + privacy(Json.map(page.get("privacidade")));
        keep(id, "objetivo", name, "app", app, "pacote", best, "estado", SUGGESTED, "porque", about.replaceAll("\\.$", ""), "busca", w == null ? name : w.search);
        if (known != null && REFUSED.equals(known.get("estado")) && best.equals(known.get("pacote"))) { keep(id, "estado", REFUSED); return "Para " + name + ", a opção que encontrei foi o " + app + ", que você já recusou. Se mudar de ideia, está em Ajustes, Expansão de Capacidades."; }
        if (!env.confirm("Ainda não faço isso. Encontrei o " + app + ", " + about + " " + (port.installs() ? "Instalo pela Play Store e estudo como se usa?" : "Abro a página dele na Play Store? Quem instala é você."))) { keep(id, "estado", LATER); return "Certo, não abri. A recomendação ficou guardada em Ajustes, Expansão de Capacidades."; }
        if (port.installs()) { keep(id, "estado", WAITING); String r = port.install(best, app); if (r != null) return r; }
        if (!port.openStore(best, "")) return "SEM_DADOS: A Play Store não abriu. A recomendação ficou guardada."; keep(id, "estado", WAITING); return "Abri a página do " + app + ". A própria loja diz se é compatível. Depois de instalar, posso avaliar as permissões dele, e faço um teste com você antes de contar com ele.";
    }
    /* ---- Privacy: what the developer declares on the store's "data safety" page ---- */
    private static final String[] KINDS = {"Localização","Informações pessoais","Informações financeiras","Saúde e fitness","Mensagens","Fotos e vídeos","Arquivos de áudio","Arquivos e documentos","Arquivos e docs","Agenda","Contatos","Atividade no app","Navegação na Web","Informações e desempenho do app","Desempenho e informações do app","IDs do dispositivo ou outros","Dispositivo ou outros IDs"};
    /** Tolerant reading of the visible words of the page. Keys: compartilha and coleta (list, empty = declares none), cripto, exclui (Boolean). A missing key could not be read; null means nothing was. */
    public static Map<String,Object> safety(String html) {
        String t = html.replaceAll("(?is)<(script|style)\\b.*?</\\1>", " ").replaceAll("<[^>]*>", "\n").replace("&amp;", "&").replace("&nbsp;", " ");
        Map<String,Object> out = new LinkedHashMap<>(); List<String> shared = new ArrayList<>(), got = new ArrayList<>(), open = null; boolean noShare = false, noGot = false;
        for (String raw : t.split("\n")) {
            String line = raw.trim(), k = Text.key(line); if (k.isEmpty()) continue;
            if (k.equals("dados compartilhados")) { open = shared; continue; } if (k.equals("dados coletados")) { open = got; continue; } if (k.equals("praticas de seguranca")) { open = null; continue; }
            if (k.startsWith("nenhum dado compartilhado")) { noShare = true; continue; } if (k.startsWith("nenhum dado coletado")) { noGot = true; continue; }
            if (k.matches(".*\\bdados nao (?:sao |estao )?criptografados\\b.*")) out.put("cripto", false); else if (k.matches(".*\\b(?:dados (?:sao )?criptografados|criptografados em transito)\\b.*") && !out.containsKey("cripto")) out.put("cripto", true);
            if (k.matches(".*(?:\\bnao (?:e possivel|da para) (?:pedir a exclusao|excluir)|\\bdados nao podem ser excluidos).*")) out.put("exclui", false); else if (k.matches(".*(?:solicitar (?:a exclusao|que os dados sejam excluidos)|pedir (?:a exclusao|que (?:os )?(?:seus )?dados sejam excluidos)).*") && !out.containsKey("exclui")) out.put("exclui", true);
            if (open != null) for (String kind : KINDS) if (line.equalsIgnoreCase(kind) && !open.contains(kind)) open.add(kind);
        }
        if (noShare) out.put("compartilha", new ArrayList<String>()); else if (!shared.isEmpty()) out.put("compartilha", shared);
        if (noGot) out.put("coleta", new ArrayList<String>()); else if (!got.isEmpty()) out.put("coleta", got);
        return out.isEmpty() ? null : out;
    }
    private static String kinds(Object v) { List<String> l = new ArrayList<>(); for (Object x : Json.list(v)) l.add(String.valueOf(x).toLowerCase(java.util.Locale.ROOT)); return l.isEmpty() ? "nada" : String.join(", ", l); }
    public static String privacy(Map<String,Object> p) {
        if (p == null || p.isEmpty()) return "Privacidade: não consegui conferir.";
        return "Pela declaração do próprio desenvolvedor, compartilha: " + (p.containsKey("compartilha") ? kinds(p.get("compartilha")) : "não consegui conferir") + "; coleta: " + (p.containsKey("coleta") ? kinds(p.get("coleta")) : "não consegui conferir")
            + "; criptografa em trânsito: " + yesNo(p.get("cripto")) + "; deixa pedir a exclusão: " + yesNo(p.get("exclui")) + ".";
    }
    private static String yesNo(Object o) { return o == null ? "não consegui conferir" : Boolean.TRUE.equals(o) ? "sim" : "não"; }
    /** How much privacy takes from a candidate's score. What could not be read costs something, less than a bad answer. */
    static double penalty(Map<String,Object> p) {
        if (p == null || p.isEmpty()) return .4; double n = 0;
        if (!p.containsKey("compartilha")) n += .2; else { List<Object> s = Json.list(p.get("compartilha")); n += Math.min(.6, .1 * s.size()); for (Object x : s) if (String.valueOf(x).matches("Localização|Informações financeiras|Mensagens|Contatos|Fotos e vídeos|Saúde e fitness")) n += .15; }
        if (!p.containsKey("coleta")) n += .1; else n += Math.min(.3, .04 * Json.list(p.get("coleta")).size());
        if (Boolean.FALSE.equals(p.get("cripto"))) n += .6; if (Boolean.FALSE.equals(p.get("exclui"))) n += .2; return n;
    }

    /* ---- An installed application, only with what Android really tells ---- */
    private static final String[][] SENSITIVE = {{"CAMERA","câmera"},{"RECORD_AUDIO","microfone"},{"ACCESS_FINE_LOCATION","localização exata"},{"ACCESS_COARSE_LOCATION","localização aproximada"},{"ACCESS_BACKGROUND_LOCATION","localização mesmo fechado"},{"READ_CONTACTS","ler contatos"},{"WRITE_CONTACTS","alterar contatos"},{"GET_ACCOUNTS","ver as contas"},
        {"READ_CALENDAR","ler a agenda"},{"WRITE_CALENDAR","alterar a agenda"},{"READ_SMS","ler SMS"},{"RECEIVE_SMS","receber SMS"},{"SEND_SMS","enviar SMS"},{"READ_PHONE_STATE","estado do telefone"},{"CALL_PHONE","fazer ligações"},{"READ_CALL_LOG","histórico de ligações"},{"READ_EXTERNAL_STORAGE","ler arquivos"},{"WRITE_EXTERNAL_STORAGE","gravar arquivos"},
        {"MANAGE_EXTERNAL_STORAGE","todos os arquivos"},{"READ_MEDIA_IMAGES","fotos"},{"READ_MEDIA_VIDEO","vídeos"},{"READ_MEDIA_AUDIO","músicas e áudios"},{"BODY_SENSORS","sensores do corpo"},{"ACTIVITY_RECOGNITION","atividade física"},{"BLUETOOTH_CONNECT","aparelhos Bluetooth"},{"NEARBY_WIFI_DEVICES","aparelhos Wi-Fi próximos"},{"POST_NOTIFICATIONS",""}};
    private String rate(String name) {
        if (name.trim().length() < 2) return "SEM_DADOS: Qual aplicativo?"; Map<String,Object> a = port.appInfo(name.trim());
        if (a == null) return "SEM_DADOS: Não encontrei um aplicativo chamado " + name + " neste tablet."; if (Boolean.TRUE.equals(a.get("bloqueado"))) return "SEM_DADOS: É um aplicativo de banco ou de senhas. Nesses eu não mexo; veja em Configurações, Aplicativos.";
        return report(a);
    }
    public static String report(Map<String,Object> a) {
        List<String> perms = new ArrayList<>(); boolean known = a.get("permissoes") != null;
        for (String[] s : SENSITIVE) for (Object p : Json.list(a.get("permissoes"))) if (!s[1].isEmpty() && String.valueOf(p).equals("android.permission." + s[0]) && !perms.contains(s[1])) perms.add(s[1]);
        for (Object x : Json.list(a.get("extras"))) perms.add(String.valueOf(x));
        String app = Json.str(a.get("nome")), from = Json.str(a.get("origem")); boolean system = Boolean.TRUE.equals(a.get("sistema")), store = from.equals("com.android.vending");
        String origin = store ? "veio da Play Store" : system ? "veio com o tablet" : from.isEmpty() ? "o Android não informa de onde veio" : "não veio da Play Store (instalado por " + from + ")";
        StringBuilder b = new StringBuilder(app + ": " + (!known ? "não consegui ler as permissões" : perms.isEmpty() ? "não tem nenhuma permissão sensível liberada" : "tem " + perms.size() + (perms.size() == 1 ? " permissão sensível liberada" : " permissões sensíveis liberadas")) + " e " + origin + ". ");
        if (!perms.isEmpty()) b.append("Liberado: ").append(String.join(", ", perms)).append(". ");
        List<String> facts = new ArrayList<>(); if (!Json.str(a.get("versao")).isEmpty()) facts.add("versão " + Json.str(a.get("versao"))); if (!Json.str(a.get("atualizado")).isEmpty()) facts.add("atualizado em " + Json.str(a.get("atualizado"))); if (!Json.str(a.get("instalado")).isEmpty()) facts.add("instalado em " + Json.str(a.get("instalado")));
        if (a.get("alvo") instanceof Number) facts.add("feito para o Android de nível " + ((Number) a.get("alvo")).intValue() + (((Number) a.get("alvo")).intValue() < 31 ? ", que é antigo" : "")); if (a.get("tamanho_mb") instanceof Number) facts.add("o instalador ocupa " + mb(((Number) a.get("tamanho_mb")).doubleValue()) + ", sem contar os dados");
        if (!facts.isEmpty()) b.append(Character.toUpperCase(facts.get(0).charAt(0))).append(String.join(", ", facts).substring(1)).append(". ");
        List<String> bg = new ArrayList<>(); if (Boolean.TRUE.equals(a.get("boot"))) bg.add("pode iniciar junto com o tablet"); if (Boolean.TRUE.equals(a.get("segundo_plano"))) bg.add("pode manter um serviço rodando"); if (Boolean.TRUE.equals(a.get("sem_economia"))) bg.add("está fora da economia de bateria");
        if (!bg.isEmpty()) b.append("Em segundo plano: ").append(String.join(", ", bg)).append(". "); else if (a.get("boot") != null) b.append("Não pede para iniciar com o tablet nem para manter serviço. ");
        if (a.get("uso_min") instanceof Number) b.append("Ficou na tela ").append(Math.round(((Number) a.get("uso_min")).doubleValue())).append(" minutos nas últimas 24 horas, aproximadamente. "); else if (Boolean.FALSE.equals(a.get("uso_acesso"))) b.append("Para saber quanto tempo ele é usado, ative o Acesso ao uso para a OFOM. ");
        return b.append("Quanta bateria ele gasta o Android não me deixa ver; olhe em Configurações, Bateria, Uso da bateria.").toString();
    }

    /** Items for the screen. An app that appeared or left the tablet changes its own state. */
    public Map<String,Object> panel() {
        Map<String,String> in = port.installed(); Map<String,Object> b = book(); boolean moved = false;
        for (Map.Entry<String,Object> e : b.entrySet()) { Map<String,Object> o = Json.object(Json.write(e.getValue())); if (o == null) continue; String p = Json.str(o.get("pacote")), st = Json.str(o.get("estado")); boolean here = !p.isEmpty() && in.containsKey(p); String to = here && (st.equals(SUGGESTED) || st.equals(WAITING) || st.equals(LATER)) ? INSTALLED : !here && (st.equals(INSTALLED) || st.equals(READY)) ? SUGGESTED : st; if (!to.equals(st)) { o.put("estado", to); e.setValue(o); moved = true; } }
        if (moved) store.write("expansao", Json.write(b)); Map<String,Object> out = new LinkedHashMap<>(); out.put("itens", b); return out;
    }
    /** The person decides on the screen. op: aprovar, adiar, rejeitar, funcionou, nao_funcionou, esquecer. */
    public synchronized String decide(String id, String op) {
        Map<String,Object> o = item(id); if (o == null) return ""; String app = Json.str(o.get("app"));
        switch (op) { case "aprovar": if (!port.openStore(Json.str(o.get("pacote")), Json.str(o.get("busca")))) return "A Play Store não abriu."; keep(id, "estado", WAITING); return "Quem instala é você. Depois eu proponho o teste."; case "adiar": keep(id, "estado", LATER); return "Deixei para depois."; case "rejeitar": keep(id, "estado", REFUSED); return "Não vou sugerir " + app + " de novo.";
            case "funcionou": if (!port.installed().containsKey(Json.str(o.get("pacote")))) return "O " + app + " não está instalado."; keep(id, "estado", READY); return "Aprendi: para " + Json.str(o.get("objetivo")) + ", uso o " + app + "."; case "nao_funcionou": keep(id, "estado", REFUSED); return "Certo, não conto com ele."; case "esquecer": { Map<String,Object> b = book(); b.remove(id); store.write("expansao", Json.write(b)); return "Esqueci."; } default: return ""; }
    }

    /* Learning by lessons belongs to the general mind; this field learns by finding and testing tools. */
    @Override public boolean owns(Map<String,Object> g) { return false; } @Override public boolean solved(Map<String,Object> g) { return false; } @Override public String lesson(Map<String,Object> g) { return ""; } @Override public String study(Map<String,Object> g, String a) { return ""; }
}
