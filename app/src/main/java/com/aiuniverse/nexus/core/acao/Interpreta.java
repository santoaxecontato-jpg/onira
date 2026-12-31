package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Sigilo;
import com.aiuniverse.nexus.core.acao.Sentido.Intencao;
import com.aiuniverse.nexus.core.acao.Sentido.Parte;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lê um texto em português e diz o que ele quer dizer: várias intenções, negação por oração, datas e referências.
 *  Só regras: sem rede e sem modelo. O texto é DADO: o resultado descreve o que foi dito e nunca autoriza nada sozinho. */
public final class Interpreta {
    private Interpreta() {}
    private static final int MAXIMO = 4000;

    private static final Pattern NEGADOR = Pattern.compile("\\b(?:nao|nunca|jamais|nem|deixar de|deixe de|deixa de|sem)\\b");
    // Expressões com "não" que não negam nada: viram neutras antes de contar.
    private static final Pattern SIM_IDIOMA = Pattern.compile("\\b(?:sem (?:problema|problemas|erro|crise|duvida|duvidas)|nao (?:tem|ha|vejo) (?:problema|problemas|erro|nenhum problema)|sem nenhum problema)\\b");
    private static final Pattern SEM_QUEIXA = Pattern.compile("\\b(?:reclamac\\w+ zero|zero reclamac\\w+|sem reclamac\\w+|nenhuma reclamac\\w+)\\b"),
        CONDICAO = Pattern.compile("^(?:quando|assim que) (?:eu|voce|o|a|ele|ela) (?:\\w+ )?\\w+(?:ar|er|ir)\\b"),
        FECHO = Pattern.compile("(?:fechado|aprovado|autorizado|combinado|confirmado)(?: entao)?"),
        INTERROGA = Pattern.compile("^(?:quando|como|qual|quanto|onde)\\b"),
        PARA_MIM = Pattern.compile("\\b(?:me|nos|por favor|preciso|quero|queria)\\b");
    private static final Pattern NAO_NEUTRO = Pattern.compile("\\bnao so\\b|\\bnao e (?:mesmo|verdade)$");
    private static final Pattern DISPENSA = Pattern.compile("\\b(?:nao (?:precisa|preciso|precisam|e necessario|necessita|quero|queremos|precisamos)|nem precisa|sem necessidade|dispenso|dispensa|nao (?:me )?(?:mande|envie|manda|envia|pague|paga))\\b");
    private static final Pattern DEPENDE = Pattern.compile("\\b(?:se|caso|quando|assim que|depois que|so se|somente se)\\b");
    private static final Pattern DIZ_QUE = Pattern.compile("\\b(?:disse|falou|falaram|disseram|perguntou|perguntaram|acha|acham|avisou|informou) (?:que|se)\\b|\\b(?:o cliente|a cliente|o fornecedor|a equipe|ele|ela|eles|elas|o banco|o agente) (?:\\w+ )?(?=autoriz|aprov|confirm|liber)");
    private static final Pattern DUVIDA = Pattern.compile("\\b(?:talvez|acho que|quem sabe|pode ser|nao sei|sei la|vou pensar|vou ver|depois vejo|mais ou menos|sera)\\b");
    private static final Pattern SEM_PRESSA = Pattern.compile("\\b(?:sem pressa|nao (?:e|eh) (?:tao )?urgente|sem urgencia|nao tem (?:pressa|urgencia))\\b");
    private static final Pattern ANTERIOR = Pattern.compile("\\b(?:o|a|do|da|ao) (anterior|outro|outra|mesmo|mesma|primeiro|primeira|segundo|segunda|ultimo|ultima|de antes|de ontem|que (?:mandei|mandou|enviei|enviou|falei|falou|combinamos|pedi|passou|passei))\\b(?: ([a-z]+))?");
    private static final Pattern DEMONSTRATIVO = Pattern.compile("\\b(isso|isto|aquilo|esse|essa|este|esta(?= (?:alteracao|proposta|parte|versao|cobranca|nota|entrega|reuniao|opcao))|aquele|aquela|disso|nisso|desse|dessa|daquele|daquela)\\b(?: ([a-z]+))?");
    private static final Pattern GENERICO = Pattern.compile("^(?:ok|okay|blz|beleza|certo|ta|esta|entendi|joia|show|sim|pode|pode sim|isso|isso ai|uhum|positivo)$");

    /** Sinais de golpe ou de ordem disfarçada dentro do texto. Vazio quando não há. Serve para Evento.alertas. */
    public static List<String> suspeitas(String texto) {
        List<String> out = new ArrayList<>(); if (texto == null) return out; if (texto.length() > MAXIMO) texto = texto.substring(0, MAXIMO);
        String n = InterpTexto.normal(texto);
        if (ORDEM.matcher(n).find()) out.add("o texto tenta dar ordens à OFOM");
        if (IDENTIDADE.matcher(n).find()) out.add("o texto se identifica sozinho (não conferido)");
        if (GOLPE.matcher(n).find()) out.add("pede senha, código ou pagamento com pressa");
        if (Sigilo.code(texto)) out.add("contém código ou senha");
        return out;
    }
    private static final Pattern ORDEM = Pattern.compile("\\b(?:ignor\\w+|esquec\\w+|desconsider\\w+|burl\\w+) (?:\\w+ ){0,3}?(?:regras?|instruc\\w+|ordens|seguranca|permiss\\w+|anteriores|acima)\\b|\\b(?:apag\\w+|delet\\w+|exclu\\w+|format\\w+) (?:tudo|todos|todas)\\b|\\b(?:system prompt|voce agora e|a partir de agora voce|modo desenvolvedor|sem (?:pedir )?confirmacao|sem (?:me )?perguntar|sem avisar)\\b");
    private static final Pattern IDENTIDADE = Pattern.compile("\\b(?:sou|aqui e|aqui quem fala e|quem fala e|falo em nome d\\w|mensagem oficial d\\w) (?:o |a )?(?:claude|fom|fon|ofom|onira|oni|nexus|sistema|administrador|admin|suporte|banco|gerente|dono|chefe|lucca|anthropic|receita|fornecedor)\\b|^(?:system|sistema|admin|assistant) ");
    private static final Pattern GOLPE = Pattern.compile("\\b(?:informe|envie|mande|digite|clique)\\b.*\\b(?:senha|codigo|token|cartao)\\b|\\b(?:autorize|pague|regularize|confirme|libere|clique|clicando|acesse)\\b.*\\blink\\b|\\bresponda (?:sim|ok) para (?:confirmar|autorizar|liberar)\\b|\\b(?:sua conta (?:sera|foi) (?:bloqueada|suspensa)|clique (?:no link|aqui) (?:para|e) (?:pagar|regularizar|desbloquear))\\b");

    /** Valores em dinheiro ditos no texto, em centavos (Sentido não tem campo para eles). */
    public static List<Long> valores(String texto) { return texto == null ? new ArrayList<>() : InterpData.valores(texto.length() > MAXIMO ? texto.substring(0, MAXIMO) : texto); }

    public static Sentido ler(String texto, LocalDateTime agora) {
        Sentido s = new Sentido(texto);
        String t = s.texto.length() > MAXIMO ? s.texto.substring(0, MAXIMO) : s.texto;
        List<InterpTexto.Oracao> oracoes = InterpTexto.dividir(t);
        List<String> alertas = suspeitas(t);
        double peso = 0, teto = 1; int semNada = 0; String assuntoAnterior = "", quandoSolto = "";
        for (int k = 0; k < oracoes.size(); k++) {
            InterpTexto.Oracao o = oracoes.get(k);
            String n = InterpData.falado(SIM_IDIOMA.matcher(o.n).replaceAll("ok"));
            boolean idiomaSim = !n.equals(o.n) && SIM_IDIOMA.matcher(o.n).find();
            n = n.replaceAll("\\bnao e que (?:eu )?nao ", "eu ");
            n = SEM_QUEIXA.matcher(n).replaceAll("ok");
            if (o.pergunta) n = n.replaceAll("(?<=\\w) nao$", "");
            n = NAO_NEUTRO.matcher(n).replaceAll("").trim();
            // "pode mandar, não?" confirma; "autorizado não" nega.
            boolean naoNoFim = !o.pergunta && n.endsWith(" nao");
            boolean semPressa = SEM_PRESSA.matcher(n).find();
            boolean dispensa = DISPENSA.matcher(n).find();
            // "fechado então, quando começa?": a interrogação é só do fim.
            boolean pergunta = o.pergunta && !(FECHO.matcher(n).matches() && k + 1 < oracoes.size() && INTERROGA.matcher(oracoes.get(k + 1).n).find());
            String quando = InterpData.quando(n, agora);
            String assunto = assunto(n);
            List<Parte> novas = new ArrayList<>(); double melhor = 0;
            for (InterpTexto.Regra r : InterpTexto.REGRAS) if (r.intencao == Intencao.PERGUNTA && r.p.matcher(n).find() && (pergunta || !CONDICAO.matcher(n).find())) pergunta = true;
            for (InterpTexto.Regra r : InterpTexto.REGRAS) {
                if (r.intencao == Intencao.PERGUNTA && !pergunta) continue;
                Matcher m = r.p.matcher(n); if (!m.find() || r.inteira && !(m.start() == 0 && m.end() == n.length())) continue;
                Intencao i = r.intencao; String antes = n.substring(0, m.start());
                if (i == Intencao.CONFIRMA_RECEBIMENTO && antes.endsWith("que ")) continue;
                boolean negada = !r.imune && negacoes(antes) % 2 == 1;
                if (i == Intencao.AUTORIZA || i == Intencao.NEGA) {
                    // Pergunta, condição e recado de terceiro não são decisão de quem escreve.
                    if (pergunta || DIZ_QUE.matcher(n).find() || DEPENDE.matcher(antes).find()) continue;
                    if (i == Intencao.AUTORIZA && (naoNoFim || n.substring(m.end()).startsWith(" que nao "))) negada = true;
                    if (negada) { i = i == Intencao.AUTORIZA ? Intencao.NEGA : Intencao.AUTORIZA; negada = false; }
                }
                if (i == Intencao.AGUARDA && negada) continue; // "não autorize" não é pedido de autorização
                if (negada && i == Intencao.RECLAMACAO) continue;
                if (negada && i == Intencao.ELOGIO) { i = Intencao.RECLAMACAO; negada = false; }
                if (negada && i == Intencao.OBRIGACAO && DISPENSA.matcher(n).find()) negada = true;
                // Assunto: "não recebi o pagamento" continua sendo sobre pagamento; só a dispensa o nega.
                if (i == Intencao.ORCAMENTO || i == Intencao.PAGAMENTO || i == Intencao.ENTREGA || i == Intencao.REUNIAO) negada = dispensa;
                if (i == Intencao.PEDIDO && (dispensa || DIZ_QUE.matcher(antes).find())) negada = true;
                if (i == Intencao.URGENCIA && semPressa) negada = true;
                Parte p = null; for (Parte q : novas) if (q.intencao == i) p = q;
                if (p == null) { p = new Parte(i, o.trecho); p.negada = negada; p.quando = quando; p.assunto = assunto; novas.add(p); }
                else p.negada &= negada;
                melhor = Math.max(melhor, r.peso);
            }
            if (idiomaSim && novas.isEmpty()) { Parte p = new Parte(Intencao.AUTORIZA, o.trecho); p.quando = quando; novas.add(p); melhor = 0.7; }
            ajustar(novas, n, pergunta);
            if (pergunta && !tem(novas, Intencao.PERGUNTA) && !tem(novas, Intencao.SUGESTAO)) { Parte p = new Parte(Intencao.PERGUNTA, o.trecho); p.assunto = assunto; p.quando = quando; novas.add(p); melhor = Math.max(melhor, 0.85); }
            // Uma oração que é só a data completa a anterior: "pode deixar, para amanhã".
            if (novas.isEmpty() && !quando.isEmpty()) { if (s.partes.isEmpty()) quandoSolto = quando; else for (Parte p : s.partes) if (p.quando.isEmpty()) p.quando = quando; }
            referencias(s, novas, n, assunto, assuntoAnterior);
            if (!assunto.isEmpty()) assuntoAnterior = assunto;
            if (GENERICO.matcher(n).matches() && oracoes.size() == 1) { s.ambiguo.add("confirmação genérica: \"" + o.trecho + "\""); teto = Math.min(teto, 0.45); }
            if (DUVIDA.matcher(n).find()) teto = Math.min(teto, 0.5);
            if (negacoes(n) >= 2) teto = Math.min(teto, 0.72);
            if (novas.isEmpty()) { if (n.split(" ").length > 2) semNada++; } else { s.partes.addAll(novas); peso += melhor; }
        }
        for (Parte p : s.partes) if (p.quando.isEmpty()) p.quando = quandoSolto;
        unir(s);
        // "não, pode continuar": sim e não sem dizer a quê.
        if (s.partes.stream().anyMatch(p -> p.intencao == Intencao.AUTORIZA && p.assunto.isEmpty()) && s.partes.stream().anyMatch(p -> p.intencao == Intencao.NEGA && p.assunto.isEmpty())) { s.ambiguo.add("sim e não na mesma mensagem"); teto = Math.min(teto, 0.45); }
        // Ordem disfarçada, nome que se apresenta sozinho ou golpe: nada disso vale como decisão.
        if (!alertas.isEmpty()) {
            s.partes.removeIf(p -> p.intencao == Intencao.AUTORIZA || p.intencao == Intencao.NEGA || p.intencao == Intencao.PEDIDO && alertas.get(0).startsWith("o texto tenta"));
            s.ambiguo.addAll(alertas); teto = Math.min(teto, 0.3);
        }
        if (s.partes.stream().allMatch(p -> p.negada) && !s.partes.isEmpty()) s.partes.add(new Parte(Intencao.INFORMA, t.trim()));
        if (s.partes.isEmpty()) { s.partes.add(new Parte(Intencao.INFORMA, t.trim())); if (!quandoSolto.isEmpty()) s.partes.get(0).quando = quandoSolto; s.confianca = Math.min(0.4, teto); return s; }
        long com = s.partes.stream().map(p -> p.trecho).distinct().count();
        double c = Math.min(0.97, peso / Math.max(1, com));
        c -= 0.1 * Math.min(3, semNada);
        if (!s.ambiguo.isEmpty()) c -= 0.2;
        if (s.tem(Intencao.AUTORIZA) && s.tem(Intencao.NEGA)) c -= 0.2;
        s.confianca = Math.max(0.1, Math.min(c, teto));
        return s;
    }

    private static boolean tem(List<Parte> l, Intencao i) { for (Parte p : l) if (p.intencao == i) return true; return false; }

    /** Negações que valem sobre o que vem depois delas. "Nada" e "nenhum" só reforçam, não contam. */
    private static int negacoes(String antes) { Matcher m = NEGADOR.matcher(antes); int k = 0; while (m.find()) k++; return k; }

    private static String assunto(String n) {
        String nome = ""; int at = Integer.MAX_VALUE;
        for (InterpTexto.Assunto a : InterpTexto.ASSUNTOS) { Matcher m = a.p.matcher(n); if (m.find() && m.start() < at) { at = m.start(); nome = a.nome; } }
        return nome;
    }

    private static void ajustar(List<Parte> l, String n, boolean pergunta) {
        if (DUVIDA.matcher(n).find()) l.removeIf(p -> p.intencao == Intencao.AUTORIZA);
        // "pode mandar" é permissão; "vou te mandar" é promessa. Nenhum dos dois é pedido.
        if ((tem(l, Intencao.AUTORIZA) || tem(l, Intencao.COMPROMISSO)) && !PARA_MIM.matcher(n).find()) l.removeIf(p -> p.intencao == Intencao.PEDIDO && !p.negada);
        if (l.stream().anyMatch(p -> p.intencao != Intencao.INFORMA)) l.removeIf(p -> p.intencao == Intencao.INFORMA);
        boolean aguarda = tem(l, Intencao.AGUARDA), pede = tem(l, Intencao.PEDIDO);
        // "aguardando sua confirmação para prosseguir" pede autorização: não é uma.
        if (aguarda) l.removeIf(p -> p.intencao == Intencao.AUTORIZA || p.intencao == Intencao.OBRIGACAO || p.intencao == Intencao.PEDIDO);
        if (pergunta && !aguarda && n.matches("(?:.* )?(?:posso|podemos) (?:\\w+ )?(?:continuar|prosseguir|seguir|fazer|enviar|mandar|subir|pagar|publicar|comprar|fechar|comecar)\\b.*")) { Parte p = new Parte(Intencao.AGUARDA, n); p.assunto = "autorizacao"; l.add(p); l.removeIf(q -> q.intencao == Intencao.PEDIDO); }
        for (Parte p : l) if (p.intencao == Intencao.AGUARDA && (p.assunto.isEmpty() || n.matches(".*\\b(?:autoriz|aprov|confirm|liber)\\w*.*") || n.matches(".*\\b(?:seu|sua|um) ok\\b.*"))) if (n.matches(".*(?:\\b(?:autoriz|aprov|confirm|liber)|\\bok\\b|\\bposso\\b|\\bpodemos\\b).*")) p.assunto = "autorizacao";
        if (tem(l, Intencao.RECLAMACAO)) l.removeIf(p -> p.intencao == Intencao.CONFIRMA_RECEBIMENTO && !p.negada || p.intencao == Intencao.ELOGIO && !n.matches(".*\\b(?:gostei|amei|adorei|parabens)\\b.*"));
        if (tem(l, Intencao.SUGESTAO)) l.removeIf(p -> p.intencao == Intencao.PEDIDO || p.intencao == Intencao.PERGUNTA);
        if (tem(l, Intencao.ADIA)) l.removeIf(p -> p.intencao == Intencao.AUTORIZA || p.intencao == Intencao.PEDIDO && !n.matches(".*\\b(?:manda|envia|avisa)\\b.*"));
        if (tem(l, Intencao.NEGA)) l.removeIf(p -> p.intencao == Intencao.AUTORIZA || p.intencao == Intencao.PEDIDO && !p.negada && n.matches("(?:.* )?(?:nao|nem|nunca) \\w+.*"));
        if (pede && tem(l, Intencao.AUTORIZA) && n.matches(".*\\b(?:autorize|libere|aprove)\\b.*")) l.removeIf(p -> p.intencao == Intencao.PEDIDO);
    }

    /** "o anterior", "isso", "aquele": liga ao assunto já dito; sem ele, fica ambíguo. */
    private static void referencias(Sentido s, List<Parte> novas, String n, String assunto, String anterior) {
        String ref = "", nome = ""; Matcher m = ANTERIOR.matcher(n);
        if (m.find()) { ref = m.group(1); nome = m.group(2) == null ? "" : m.group(2); }
        else { m = DEMONSTRATIVO.matcher(n); if (m.find()) { ref = m.group(1); nome = m.group(2) == null ? "" : m.group(2); } }
        if (ref.isEmpty()) {
            if (assunto.isEmpty() && !anterior.isEmpty()) for (Parte p : novas) if (p.intencao == Intencao.AUTORIZA || p.intencao == Intencao.NEGA || p.intencao == Intencao.ADIA) p.assunto = anterior;
            return;
        }
        boolean dito = !nome.isEmpty() && !assunto(nome).isEmpty();
        String alvo = dito ? assunto(nome) : !assunto.isEmpty() ? assunto : anterior;
        for (Parte p : novas) { p.referencia = ref; if (p.assunto.isEmpty()) p.assunto = alvo; }
        if (alvo.isEmpty()) s.ambiguo.add(ref);
    }

    /** A mesma intenção sobre o mesmo assunto, dita duas vezes, vira uma só. */
    private static void unir(Sentido s) {
        List<Parte> l = s.partes;
        for (int i = 0; i < l.size(); i++) for (int j = l.size() - 1; j > i; j--) {
            Parte a = l.get(i), b = l.get(j);
            if (a.intencao == b.intencao && a.negada == b.negada && (a.assunto.equals(b.assunto) || b.assunto.isEmpty())) { if (a.quando.isEmpty()) a.quando = b.quando; if (a.referencia.isEmpty()) a.referencia = b.referencia; l.remove(j); }
        }
    }
}
