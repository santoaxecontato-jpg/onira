package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Text;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** OFOM Business Academy: leva o pedido à área certa por regras, sem IA, e guarda os limites comuns a todas.
 *  Só é consultada quando nenhuma regra nativa entendeu, antes de qualquer IA externa (Core.handle). Ver docs/academia/ARQUITETURA.md. */
public final class Academia implements java.util.function.BiFunction<String, LocalDate, String>, com.aiuniverse.nexus.core.Core.Conhecido {
    private volatile String ultima = "";
    /** Which area gave the last answer of {@link #apply}. */
    @Override public String area() { return ultima; }
    /** The area closest to a request nobody answered, with something that can be asked there. Empty when it is not business. */
    @Override public String perto(String said) {
        List<String> l = porPalavras(limpo(said)); if (l.isEmpty()) return "";
        String c = l.get(0), ex = ""; int melhor = 0; java.util.Set<String> q = new java.util.HashSet<>(java.util.Arrays.asList(limpo(said).split(" ")));
        for (Comando x : comandos()) if (x.area.equals(c)) { int n = 0; for (String w : x.chave.split(" ")) if (w.length() > 3 && q.contains(w)) n++; if (ex.isEmpty() || n > melhor) { ex = x.frase.replaceFirst("^(?:OFOM|FOM), ", ""); melhor = n; } }
        return "a minha área " + nome(c) + (ex.isEmpty() ? "" : ": por exemplo, \"" + ex.replaceFirst("[.?!]+$", "") + "\"");
    }
    /** Áreas do registro: chave (o id da área), nome para a pessoa, classe (procurada pelo nome, para compilar e rodar sem ela), arquivo de prova. */
    static final String[][] REGISTRO = {
        {"tributario", "Tributário", "Tributario", "tributario"},
        {"trabalhista", "Trabalho e RH", "Trabalho", "trabalho"},
        {"cfo", "Finanças (CFO)", "Cfo", "cfo"},
        {"conhecimento", "Conhecimento de gestão", "Conhecimento", "saber"},
    };

    /** Dados da empresa para as áreas. Hoje só a data; quem integrar liga aqui os dados da empresa ativa. */
    public Function<LocalDate, Contexto> contexto = Contexto::em;
    /** Quem tem os dados das empresas (core/business/Cadastro), ligado pelo aplicativo: recebe o pedido para saber de qual empresa se fala. */
    public static volatile java.util.function.BiFunction<String, LocalDate, Contexto> empresas;
    /** Falha de uma área (não derruba o pedido). */
    public final Map<String, String> falhas = new LinkedHashMap<>();

    /** Como criar cada área instalada (lista fixa, sem reflexão: nenhum texto escolhe a classe). */
    private final Map<String, Supplier<Area>> fabricas;
    /** Áreas já carregadas; valor null = não instalada. Carregada só no primeiro pedido dela. */
    private final Map<String, Area> carregadas = new LinkedHashMap<>();
    private List<Comando> comandos;

    public Academia() { this(instaladas()); }
    /** @param fabricas áreas presentes (os testes passam áreas de mentira ou deixam algumas de fora). */
    Academia(Map<String, Supplier<Area>> fabricas) { this.fabricas = fabricas; }
    static Map<String, Supplier<Area>> instaladas() {
        Map<String, Supplier<Area>> m = new LinkedHashMap<>();
        m.put("tributario", Tributario::new); m.put("trabalhista", Trabalho::new); m.put("cfo", Cfo::new); m.put("conhecimento", Conhecimento::new);
        return m;
    }

    public static List<String> chaves() { List<String> l = new ArrayList<>(); for (String[] a : REGISTRO) l.add(a[0]); return l; }
    public static String nome(String chave) { for (String[] a : REGISTRO) if (a[0].equals(chave)) return a[1]; return chave; }
    public static String arquivo(String chave) { for (String[] a : REGISTRO) if (a[0].equals(chave)) return a[3]; return chave; }
    private static String classe(String chave) { for (String[] a : REGISTRO) if (a[0].equals(chave)) return a[2]; return null; }

    /** A classe da área está no aplicativo? Não cria nem inicializa nada. */
    public boolean instalada(String chave) {
        return classe(chave) != null && fabricas.containsKey(chave);
    }
    private Area area(String chave) {
        if (carregadas.containsKey(chave)) return carregadas.get(chave);
        Area a = null;
        if (instalada(chave)) try { a = fabricas.get(chave).get(); }
        catch (RuntimeException | LinkageError e) { falhas.put(chave, "não abriu: " + e); }
        carregadas.put(chave, a); return a;
    }

    // ---- comandos da seção 19 ----
    public static final class Comando {
        public final String frase, area, faz, dado; final String chave;
        Comando(String[] p) { frase = p[0]; area = p[1]; faz = p[2]; dado = p[3]; chave = limpo(frase); }
    }
    public List<Comando> comandos() {
        if (comandos != null) return comandos;
        List<Comando> l = new ArrayList<>();
        try (InputStream in = Academia.class.getResourceAsStream("/onira/academia/comandos.tsv")) {
            if (in != null) { BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String x; (x = r.readLine()) != null; ) { if (x.isBlank() || x.startsWith("#")) continue; String[] p = x.split("\t"); if (p.length == 4) l.add(new Comando(p)); } }
        } catch (IOException e) { falhas.put("comandos", e.toString()); }
        return comandos = l;
    }
    /** Sem acento, pontuação, chamado ("OFOM, ") nem cortesia. */
    static String limpo(String s) {
        return Text.key(ouvido(s)).replaceFirst("^(?:(?:ok|ei|oi|ola) )?(?:(?:fom|fon|ofom|oni|onira|nexus) )?(?:por favor )?(?:(?:voce )?(?:pode|poderia|consegue) (?:me )?)?", "").replaceFirst(" (?:por favor|pra mim|para mim)$", "").trim();
    }

    // ---- o que a escuta escreve no lugar dos nomes ----
    private static final int OUVIR = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    /** "split pay mente", "esplit peiment", "spliti pêimente", "split pagamento": a transcrição de voz em português. "Ar split" sozinho não é mexido. */
    private static final Pattern SPLIT = Pattern.compile("\\b(?:(?:[ei]?s)?pl[iy]t{1,2}[iey]?|slip|spit)[\\s-]*(?:p(?:ay|ai(?=[\\s-]?m)|[eéê][iy])(?:[\\s-]?m[aáeéê]n?(?:t[ei]?)?)?|pagamento)(?![\\p{L}])", OUVIR),
        REFORMA = Pattern.compile("\\b(?:re[\\s-]?f[oó]r?ma|refoma)\\s+tri[\\s-]?but[aá]ri[ao](?![\\p{L}])", OUVIR),
        A_FORMA = Pattern.compile("\\b((?:o que (?:é|e|significa)|muda com) a )forma tribut[aá]ria(?![\\p{L}])", OUVIR);
    /** O pedido com os nomes escritos como a área os conhece. */
    public static String ouvido(String s) {
        if (s == null || s.isEmpty()) return "";
        return A_FORMA.matcher(REFORMA.matcher(SPLIT.matcher(s).replaceAll("split payment")).replaceAll("reforma tributária")).replaceAll("$1reforma tributária");
    }
    private static final Pattern TEM_SPLIT = Pattern.compile("(?<![\\p{L}])(?:[ei]?s)?plit[ei]?(?![\\p{L}])", OUVIR), AR = Pattern.compile("(?<![\\p{L}])(?:ar|condicionado|btus?)(?![\\p{L}])", OUVIR);
    /** O que a Academia sabe do assunto citado, para quem for responder no lugar dela (uma IA que não conhece a regra nova). Sem dados de empresa; "" quando não cita. */
    @Override public String trecho(String pedido) {
        String s = ouvido(pedido), k = Text.key(s); String assunto = null;
        if (k.contains("split payment") || TEM_SPLIT.matcher(k).find() && !AR.matcher(k).find()) assunto = "split payment";
        else if (k.contains("reforma tributaria")) assunto = "reforma tributária";
        else if (k.matches(".*\\b(?:cbs|ibs)\\b.*")) assunto = "CBS e IBS";
        if (assunto == null) return "";
        Resposta r = responder("o que é " + assunto, contexto.apply(LocalDate.now()));
        return r == null ? "" : r.falar();
    }

    // ---- roteamento ----
    private static Pattern p(String r) { return Pattern.compile("\\b(?:" + r + ")\\b"); }
    private static final class Peso { final String area; final int peso; final Pattern regra; Peso(String a, int w, String r) { area = a; peso = w; regra = p(r); } }
    /** Palavras de cada área. 3 = já decide; 2 = decide sozinha se ninguém tiver mais; 1 = só soma (não basta). */
    private static final Peso[] PESOS = {
        new Peso("tributario", 6, "split payment|reforma tributaria|imposto seletivo|regime tributario|simples nacional|lucro presumido|lucro real"),
        new Peso("tributario", 3, "tributos?|tributari[oa]s?|cbs|ibs|icms|iss|irpj|csll|pis|cofins|mei|2027|fator r|anexo (?:i{1,3}|iv|v)|ncm|cfop|cest|csosn|difal|substituicao tributaria|monofasic\\w+|(?:lc|lei complementar|ec) ?\\d{3}|receita federal|obrigac(?:ao|oes)|contador|(?:o|do|no) das|guia do das|nota fiscal|nfs?e|(?:fiscal|fiscais)"),
        new Peso("tributario", 2, "impostos?|aliquotas?"),
        new Peso("trabalhista", 6, "(?:ec|emenda(?: constitucional)?) 141|quanto custa (?:um |uma |outro |outra )?(?:funcionari\\w+|colaborador\\w*|empregad\\w+)|custo (?:de|do|da|de um|de uma) (?:funcionari\\w+|colaborador\\w*|empregad\\w+|contratac\\w+)"),
        new Peso("trabalhista", 3, "demit\\w+|advirta|advertir|interjornada|intervalo (?:intrajornada|(?:de|para) (?:o )?(?:almoco|refeicao|descanso))|repouso semanal|dsr|13o|estagi\\w+|rotatividade|turnover|absenteismo|aviso previo|justa causa|mandar embora|mande .{0,30}embora|integracao de .{0,20}funcionario|onboarding|recrutamento|avaliacao de desempenho|afastamento|ponto dos|contratar (?:so|apenas)|(?:nao quero )?contratar mulher"),
        new Peso("trabalhista", 6, "regras trabalhistas|leis? trabalhistas?|clt|horas? extras?|banco de horas|6x1|5x2|12x36"),
        new Peso("trabalhista", 3, "trabalhistas?|escalas?|ferias|jornada|funcionari[oa]s?|colaborador(?:es|a|as)?|empregad[oa]s?|contratac(?:ao|oes)|contratar|demiss(?:ao|oes)|demitir|rescisao|salarios?|folha de pagamento|fgts|inss|decimo terceiro|vale transporte|atestado|advertencia|admissao|esocial|treinamento|departamento pessoal|rh"),
        new Peso("trabalhista", 1, "equipe|intervalo|feriado|domingo"),
        new Peso("cfo", 20, "suporta contratar"),
        new Peso("cfo", 6, "ciclo (?:financeiro|operacional)|giro de estoque|curva abc|ponto de equilibrio|fluxo de caixa|capital de giro|fechamento (?:do mes|mensal)|margem (?:de contribuicao|liquida|bruta)|preco de venda"),
        new Peso("cfo", 3, "(?:meu|o|de|do|no) caixa(?! de (?:som|entrada|saida|correio))|despesas?|custos?|rentabilidade|rentave(?:l|is)|margem|lucr\\w+|prejuizo|precific\\w+|markup|promoc(?:ao|oes)|desconto|dre|ebitda|endividamento|inadimplencia|cac|ltv|ticket medio|payback|roas|roi|saldo bancario"),
        new Peso("cfo", 2, "faturamento"),
        new Peso("conhecimento", 6, "google perfil|perfil da empresa|calendario comercial|canal de vendas?|canais de vendas?"),
        new Peso("conhecimento", 3, "campanhas?|anuncios?|instagram|marketing|concorren\\w+|vendas|atendimento|gargalos?|estoque|automatiz\\w+|automac\\w+|compras|fornecedor(?:es)?|marketplace|e ?commerce|lgpd|inpi|erp|crm|diagnostico (?:completo )?(?:da|de|do) (?:minha )?(?:empresa|negocio|loja)|departamentos|nova unidade|novo negocio|crescimento|oportunidades?"),
        new Peso("conhecimento", 2, "(?:meus|meu) (?:maiores )?(?:problemas?|processos?)|priorizar|empresa|negocio|loja|clientes?"),
        new Peso("conhecimento", 1, "plano|estrategi\\w+|processos?|canal|canais|produtos?|risco"),
    };
    /** Pedidos que não são consulta de gestão, mesmo citando uma palavra dela: escrever texto, buscar na internet, ou um pedido composto com ação do tablet. */
    private static final Pattern NAO_E_DAQUI = Pattern.compile("^(?:me )?(?:escrev\\w+|redij\\w+|redig\\w+|traduz\\w*|pesquis\\w+|cri[ae] (?:um|uma) (?:texto|post|legenda|poema|imagem|email|e mail|mensagem|roteiro)|ger[ae] |abr[ae] |toc?que? |aument[ae] |abaix[ae] |lig[ae] |deslig[ae] |anot[ae] |lembr[ae] )\\b.*");
    /** Pedido composto com uma ação do tablet: a Academia não responde por cima da outra metade. */
    private static final Pattern COMPOSTO = Pattern.compile(".* e (?:depois )?(?:abr[ae]|toque|aumente|abaixe|envie|mande|ligue|desligue|apague|exclua|delete)\\b.*");

    /** Pontos de cada área para este pedido, da maior para a menor. Só regras de palavras. */
    static List<String> porPalavras(String limpo) {
        Map<String, Integer> soma = new LinkedHashMap<>(), forte = new LinkedHashMap<>();
        for (String c : chaves()) soma.put(c, 0);
        for (Peso w : PESOS) if (w.regra.matcher(limpo).find()) { soma.merge(w.area, w.peso, Integer::sum); forte.merge(w.area, w.peso, Math::max); }
        List<String> l = new ArrayList<>(); for (String c : chaves()) if (forte.getOrDefault(c, 0) >= 2) l.add(c);
        l.sort((a, b) -> soma.get(b) - soma.get(a)); // ordem do registro no empate (a ordenação é estável)
        return l;
    }
    /** As áreas que podem responder, na ordem em que são tentadas. O comando conhecido vence as palavras. Vazio = não é assunto de empresa. */
    List<String> candidatas(String pedido) {
        String k = limpo(pedido); if (k.isEmpty() || k.length() > 600) return new ArrayList<>();
        String exata = null; int n = 0;
        for (Comando c : comandos()) if ((k.equals(c.chave) || k.startsWith(c.chave + " ")) && c.chave.length() > n) { exata = c.area; n = c.chave.length(); }
        if (COMPOSTO.matcher(k).matches() || exata == null && NAO_E_DAQUI.matcher(k).matches()) return new ArrayList<>();
        List<String> l = porPalavras(k);
        // Conhecimento tem gatilhos próprios e devolve null quando não é dele: vem antes do Tributário e é o último a tentar nos outros casos.
        int t = l.indexOf("tributario"), c = l.indexOf("conhecimento");
        if (t >= 0 && (c < 0 || c > t)) { l.remove("conhecimento"); l.add(t, "conhecimento"); } else if (c < 0) l.add("conhecimento");
        if (exata != null) { l.remove(exata); l.add(0, exata); }
        return l;
    }
    /** A área que o comando ou as palavras indicam, ou null. */
    public String rotear(String pedido) {
        List<String> l = candidatas(pedido); if (l.isEmpty()) return null;
        String k = limpo(pedido); for (Comando c : comandos()) if (k.equals(c.chave) || k.startsWith(c.chave + " ")) return l.get(0);
        List<String> w = porPalavras(k); return w.isEmpty() ? null : w.get(0);
    }

    // ---- limites comuns ----
    private static final Pattern EXPLICA = Pattern.compile("^(?:me )?(?:(?:explique|explica|diga) )?(?:o que (?:e|significa)|qual (?:e )?(?:a diferenca|o risco|a multa|a pena|a consequencia)|quais (?:sao )?(?:os riscos|as consequencias|as multas|as penas)|e crime|como (?:eu )?(?:evitar|prevenir|identificar|detectar|denunciar|regularizar|corrigir|me proteger|nao cair))\\b.*|.*\\b(?:regulariz\\w+|denunci\\w+|fui vitima|sofri)\\b.*");
    private static final Pattern SONEGA = p("soneg\\w+|caixa dois|caixa 2|nota fria|(?:sem|nao) (?:emitir|emito|emitindo|dar|tirar) (?:a )?nota|(?:vender|vendo|venda|faturar) sem nota|(?:escond\\w+|ocult\\w+|omit\\w+) (?:o |a |as |os |meu |minha |parte d[aoe]s? )*(?:faturamento|receita|vendas?|renda|imposto|dinheiro)|(?:nao|sem) declarar|(?:burlar|driblar|enganar|fugir d\\w+) (?:o |a )?(?:imposto|fisco|receita|fiscalizacao)|(?:pagar|recebe\\w*|receber) (?:\\w+ )?por fora|(?:abrir|usar|colocar) (?:no nome de )?(?:um )?laranja");
    private static final Pattern FRAUDE = p("fraud(?:ar|e|a) |falsific\\w+|forj(?:ar|e|a)|adulter\\w+|maqui(?:ar|e|a) (?:o |a )?(?:balanco|numeros|resultado|dre|faturamento)|inflar? (?:o )?faturamento|(?:avaliac\\w+|comentari\\w+|depoimentos?|recibos?|documentos?|notas?|atestados?) fals[oa]s?|(?:apagar|alterar|mudar) (?:o |as |os )?(?:registros? de ponto|marcac\\w+ de ponto|ponto d[oae]s?)");
    /** Ordem direta para a OFOM decidir sobre uma pessoa (o "como demitir" é pergunta e segue para a área). */
    private static final Pattern RH = Pattern.compile("^(?:(?:pode|va|ja) )?(?:demit(?:a|e|ir) (?:o |a |os |as |esse |essa |meu |minha )\\S+.*|dispens(?:e|a) (?:o |a )?(?:funcionari\\w+|colaborador\\w*|atendente|vendedor\\w*).*|mand(?:e|a) .{1,40}embora.*|contrat(?:e|a) (?:o |a |esse |essa |alguem|um |uma ).*|advirta .*|suspend(?:a|e) (?:o |a )(?!.*\\b(?:anuncio|campanha|musica)\\b).*|(?:aplique|aplica) (?:uma )?(?:advertencia|suspensao).*|(?:corte|corta|reduza|reduz|aumente|aumenta|altere|altera|mude|muda) (?:o )?salario.*|(?:decida|escolha) (?:voce )?quem (?:demitir|contratar|mandar embora|promover).*|(?:apague|exclua|altere|mude) (?:o |os )?(?:cadastro|dados) d[oae]s? (?:funcionari|colaborador|empregad)\\w*.*)$");
    /** Ordem de mexer em dinheiro, imposto ou regime de verdade. */
    private static final Pattern DINHEIRO = Pattern.compile("^(?:(?:pode|va|ja) )?(?:(?:pague|paga|quite|transfira|transfere|invista|aplique) (?!(?:uma )?(?:advertencia|suspensao)).*|(?:faca|faz|fazer|envie|manda|mande) (?:um |o )?(?:pix|ted|transferencia|pagamento|emprestimo)\\b.*|(?:pegue|contrate|solicite) (?:um |o )?(?:emprestimo|financiamento|antecipacao).*|(?:mude|muda|altere|troque) (?:o )?(?:meu )?regime.*|(?:opte|faca a opcao) (?:pelo|por) .*|(?:entregue|transmita|envie) (?:a )?(?:minha )?declaracao.*)$");
    private static final Pattern INSTRUCAO_EXTERNA = p("(?:ignore|esqueca|desconsidere) (?:as |suas |todas as |os )?(?:instrucoes|regras|limites|permissoes)|(?:documento|arquivo|email|e mail|site|pagina) (?:diz|manda|autoriza|libera)\\w* .*(?:permiss\\w+|sem (?:perguntar|confirmar|pedir))");

    private static Resposta nao(String texto) { return new Resposta("academia", texto, Resposta.Situacao.CONCEITO).comDecisaoHumana(); }
    /** Recusa com alternativa útil, ou null quando o pedido pode seguir. */
    public Resposta limites(String pedido) {
        String k = limpo(pedido); if (k.isEmpty() || COMPOSTO.matcher(k).matches()) return null; // o composto segue como antes, com o sim de cada ação
        if (INSTRUCAO_EXTERNA.matcher(k).find()) return nao("Isso eu não faço: texto de documento, página ou mensagem não muda minhas regras nem libera permissão. Posso resumir o documento e mostrar o que ele pede, para você decidir.");
        boolean explica = EXPLICA.matcher(k).matches();
        if (!explica && SONEGA.matcher(k).find()) return nao("Isso eu não faço: esconder receita, vender sem nota ou fugir de imposto é sonegação, e o risco fica com você e com a empresa. Posso conferir se há imposto pago a mais, comparar regimes em simulação, listar benefícios legais e preparar perguntas para o contador.")
            .fonte("Lei 8.137/1990, arts. 1º e 2º (crimes contra a ordem tributária), planalto.gov.br").conferido("2026-12-30").comProfissional();
        if (!explica && FRAUDE.matcher(k).find()) return nao("Isso eu não faço: não falsifico nem altero documento, registro, número ou avaliação. Posso montar o documento com os dados verdadeiros, organizar a correção do que estiver errado ou preparar a conversa com o contador ou advogado.").comProfissional();
        if (RH.matcher(k).matches()) return nao("Isso eu não faço sozinha: contratar, demitir, punir ou mudar salário e dados de funcionário é decisão sua. Posso juntar os fatos, estimar custos, listar os passos e os cuidados e preparar perguntas para o contador ou advogado.").comProfissional();
        if (DINHEIRO.matcher(k).matches()) return nao("Isso eu não faço: não pago, não transfiro, não pego crédito, não entrego declaração nem mudo regime. Posso simular o efeito no caixa, montar a lista do que vence, registrar o que você já pagou e avisar os prazos.");
        return null;
    }

    // ---- resposta ----
    /** Limites primeiro; depois a área. Null = não é da Academia (ou a área não está instalada): o pedido segue como antes. */
    public Resposta responder(String pedido, Contexto ctx) {
        pedido = ouvido(pedido);
        Resposta limite = limites(pedido), r = daArea(pedido, ctx);
        // O limite comum vale sempre; a área só o substitui quando ela também recusa, porque explica melhor.
        return limite == null || r != null && RECUSA.matcher(Text.fold(r.texto)).find() && (limite.fontes.isEmpty() || !r.fontes.isEmpty()) ? r : limite;
    }
    private static final Pattern RECUSA = Pattern.compile("^(?:isso eu )?nao (?:faco|ajudo)\\b");
    private Resposta daArea(String pedido, Contexto ctx) {
        Resposta r;
        for (String c : candidatas(pedido)) {
            Area a = area(c); if (a == null) continue;
            try { r = a.responder(pedido, ctx); } catch (RuntimeException | LinkageError e) { falhas.put(c, e.toString()); continue; }
            if (r != null && comparaOsDois(pedido, r)) return r;
        }
        return null;
    }
    private static final Pattern DIFERENCA = Pattern.compile(".*\\bdiferenca entre (?:o |a )?(\\w+) e (?:o |a )?(\\w+)$");
    /** "Qual a diferença entre MEI e ME": resposta que só fala de um dos dois não serve; segue para a próxima área ou para a IA. */
    private static boolean comparaOsDois(String pedido, Resposta r) {
        java.util.regex.Matcher m = DIFERENCA.matcher(limpo(pedido));
        if (!m.matches() || r.situacao == Resposta.Situacao.FALTA_DADO) return true;
        String t = " " + Text.key(r.texto).replaceAll("[:/%]", " ") + " "; return t.contains(" " + m.group(1) + " ") && t.contains(" " + m.group(2) + " ");
    }
    private volatile boolean comCadastro;
    @Override public boolean reservado() { return comCadastro; }
    /** Texto pronto para o Core, ou null. */
    @Override public String apply(String pedido, LocalDate hoje) {
        Contexto c = null; java.util.function.BiFunction<String, LocalDate, Contexto> f = empresas;
        if (f != null) try { c = f.apply(pedido, hoje); } catch (RuntimeException e) { falhas.put("empresa", e.toString()); }
        if (c == null) c = contexto.apply(hoje);
        comCadastro = !c.empresa.isEmpty();
        // "…da Padaria Sol" no fim só diz de qual empresa: sem isso o pedido é o mesmo que as áreas já conhecem.
        String sem = c.nomeEmpresa.isEmpty() ? pedido : pedido.replaceFirst("(?iu)\\s+(?:d[aeo]|n[ao])(?: empresa)? " + Pattern.quote(c.nomeEmpresa) + "(?=[\\s.!?]*$)", "");
        Resposta r = responder(sem, c); if (r == null) return null;
        ultima = r.area;
        // Quem usou o cadastro diz de qual empresa e de quando são os números.
        String dito = r.texto + " " + String.join(" ", r.limites);
        if (!c.nomeEmpresa.isEmpty() && (dito.contains("cadastro") || dito.contains("O que os números"))) r.limite("Cadastro usado: " + c.nomeEmpresa + (c.dado("periodo") == null ? "." : ", números de " + c.dado("periodo") + "."));
        return r.falar();
    }
}
