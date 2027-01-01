package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Memory;
import com.aiuniverse.nexus.core.Sigilo;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.acao.Evento.Categoria;
import com.aiuniverse.nexus.core.acao.Evento.Estado;
import com.aiuniverse.nexus.core.acao.Evento.Tipo;
import com.aiuniverse.nexus.core.acao.Sentido.Intencao;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** A Central de Ações: recebe o que chega, entende, classifica, prioriza, junta o repetido e acompanha até o fim.
 *  Não envia, não paga e não abre nada sozinha: diz o que cabe fazer e registra o que a pessoa decidiu.
 *  Texto recebido é dado: nenhuma frase dele vira decisão, permissão ou estado sem a regra daqui. */
public final class Central {
    public static final String INFO = "informativo", AUTORIZACAO = "autorizacao", RECLAMACAO = "reclamacao", ORCAMENTO = "orcamento", FINANCEIRO = "financeiro",
        ATENDIMENTO = "atendimento", COMPROMISSO = "compromisso", OPERACIONAL = "operacional", OPORTUNIDADE = "oportunidade", ACOMPANHAR = "acompanhamento";
    /** De onde vem a prova de uma mudança. Abrir uma página ou enviar algo não prova que terminou. */
    public enum Prova { PESSOA, SISTEMA, ENVIO, ABERTURA }

    /** O evento cru, como a origem o entrega. {@code remetenteConferido} é a origem que afirma, nunca o texto. */
    public static final class Recebido {
        public String origem = "", remetente = "", texto = "", empresa = "", projeto = "", assunto = "", prazo = "", idOrigem = "", sessao = "", escopo = "", validade = "", link = "";
        public long quando; public boolean remetenteConferido;
        public Recebido() {}
        public Recebido(String origem, String remetente, String texto) { this.origem = origem; this.remetente = remetente; this.texto = texto; }
    }
    /** Um card: o evento e o que foi acontecendo com ele. */
    public static final class Item {
        public final Evento e = new Evento();
        public String tema = INFO, idOrigem = "", sessao = "", escopo = "", validade = "", criado = "", atualizado = "", adiadoAte = "", etapa = "", decisao = "", resposta = "";
        public int vezes = 1, piso; public boolean urgente, entregue, usada; public Integer fixada;
        /** Veio de uma notificação do tablet (só na memória; depois de reiniciar o resumo já não existe). */
        boolean doTablet;
        /** Preenchido quando o card nasceu de um pedido estruturado (arquivo do agente ou missão do PC). */
        public Pedido pedido;
        /** O que a pessoa registrou; {@code area} é a categoria que o próprio aplicativo deu (alertas das empresas). */
        public String delegado = "", lembrete = "", area = "";
        public final List<String> notas = new ArrayList<>(), historico = new ArrayList<>();
        public boolean aberto() { return e.estado != Estado.RESOLVIDO && e.estado != Estado.NEGADO && e.estado != Estado.EXPIRADO; }
        /** Card é o que pede alguma coisa: elogio e aviso informativo ficam registrados, sem card. */
        public boolean card() { return aberto() && !tema.equals(INFO); }
        /** Espera um passo da pessoa (e não de um terceiro). */
        public boolean comPessoa() { return card() && (e.estado == Estado.NOVO || e.estado == Estado.PENDENTE || e.estado == Estado.AGUARDANDO_AUTORIZACAO || e.estado == Estado.FALHOU); }
    }
    /** O que o pedido estruturado diz ao card. {@code marca} amarra a decisão ao que a pessoa viu. */
    public static final class Pedido {
        public String chave = "", marca = "", contexto = "", consequencia = "", rotuloSim = "", rotuloNao = "", efeitoSim = "", efeitoNao = "", respostaSim = "", respostaNao = "";
        /** Aceita resposta escrita. */
        public boolean responde; public long decidido;
    }
    /** O resultado de um Confirmar ou Negar. {@code acao} é o que outra parte do aplicativo faz; a Central não faz. */
    public static final class Decisao {
        public boolean aceita, repetida; public String motivo = "", acao = "", texto = "", destino = "", sessao = "", idResposta = "", evento = "";
    }

    private static final int MAXIMO = 200, BYTES = 200_000;
    /* Avisos do aparelho (docs/SEGURANCA.md): teto próprio dentro do teto geral, para nunca tomarem o lugar dos agentes e das empresas. */
    public static final int AVISOS = 150, AVISOS_BYTES = 64 * 1024, AVISOS_DIAS = 30, AVISOS_DIAS_ABERTOS = 90;
    private static final int AVISOS_VISTOS = 300;
    /** O que se lê no lugar do texto depois que o aplicativo reinicia. */
    public static final String SEM_TEXTO = "(o texto do aviso não é guardado)";
    private final Store store; private final BiFunction<String,LocalDateTime,Sentido> leitor; private final Supplier<LocalDateTime> relogio; private final Memory memoria;
    private final LinkedHashMap<String,Item> itens = new LinkedHashMap<>(); private final LinkedHashMap<String,String> vistos = new LinkedHashMap<>();
    private final List<String> dominios = new ArrayList<>(); private long proximo;

    /** @param leitor o intérprete (Interpreta::ler). @param memoria a do Core, para aprender com as correções; pode ser nula. */
    public Central(Store store, BiFunction<String,LocalDateTime,Sentido> leitor, Supplier<LocalDateTime> relogio, Memory memoria) {
        this.store = store; this.leitor = leitor; this.relogio = relogio; this.memoria = memoria; carregar(); if (limparAvisos(agora())) salvar();
    }
    private LocalDateTime agora() { return relogio.get().withNano(0); }
    /** Domínio oficial que a pessoa cadastrou: serve para desconfiar de imitações dele. */
    public synchronized void dominioConhecido(String d) { String h = Seguranca.host(d == null ? "" : d.trim()); if (h.contains(".") && !dominios.contains(h) && dominios.size() < 50) { dominios.add(h); salvar(); } }

    /* ---------------- receber ---------------- */
    /** Nulo só quando é a repetição de algo que já saiu da Central. */
    public synchronized Item receber(Recebido r) { return receber(r, false); }
    /** Uma notificação do aparelho ({@link Aparelho}): o que não pede nada não é guardado, e o controle de repetição não leva nome nem texto. Nulo quando nada entrou. */
    public synchronized Item receberAviso(Recebido r) { return receber(r, true); }
    private Item receber(Recebido r, boolean aviso) {
        LocalDateTime now = agora(); String texto = r.texto == null ? "" : r.texto.length() > 4000 ? r.texto.substring(0, 4000) : r.texto;
        String origem = Text.key(r.origem), chave = Text.key(texto), quem = Text.key(r.remetente), emp = Text.key(r.empresa);
        String visto = r.idOrigem.isEmpty() ? "" : aviso ? "d|" + r.idOrigem : emp + "|" + origem + "|" + quem + "|" + r.idOrigem + "|" + (chave + "|" + Text.key(r.escopo)).hashCode();
        if (!visto.isEmpty() && vistos.containsKey(visto)) { Item ja = itens.get(vistos.get(visto)); String l = Origem.link(r.link); if (ja != null && !l.isEmpty() && !l.equals(ja.e.link)) { ja.e.link = l; salvar(); } return ja; }
        Item n = montar(r, texto, origem, now);
        Item alvo = continuacao(n, chave, now);
        if (alvo == null) alvo = repetido(n, now);
        if (alvo == null) {
            if (aviso && n.tema.equals(INFO)) return null;
            n.doTablet = aviso;
            n.e.id = "ev" + (++proximo); itens.put(n.e.id, n); historico(n, "chegou de " + (n.e.remetente.isEmpty() ? n.e.origem : n.e.remetente));
            if (n.tema.equals(AUTORIZACAO)) substituir(n);
            alvo = n;
        }
        if (!visto.isEmpty()) { vistos.put(visto, alvo.e.id); while (vistos.size() > 400) vistos.remove(vistos.keySet().iterator().next()); }
        pontuar(alvo, now); podar(); salvar(); return alvo;
    }

    /* ---------------- pedidos estruturados ---------------- */
    /**
     * Um pedido que o próprio aplicativo leu do repositório privado ou do computador pareado. Repetir o mesmo não muda nada;
     * o mesmo pedido com outra marca encerra o card antigo, com a decisão dele, e abre um novo.
     */
    public synchronized Item pedido(Pedido p, Evento de, String sessao, String escopo, String validade) {
        Item velho = pedido(p.chave); LocalDateTime now = agora();
        if (velho != null) {
            if (velho.pedido.marca.equals(p.marca)) return velho;
            if (velho.e.estado != Estado.RESOLVIDO) { velho.e.estado = Estado.EXPIRADO; velho.e.evidencia = "o pedido mudou: preciso de uma nova decisão"; historico(velho, velho.e.evidencia); }
            velho.pedido.chave = "";
        }
        Item n = new Item(); Evento e = n.e; n.pedido = p; n.tema = AUTORIZACAO; n.sessao = sessao; n.escopo = escopo; n.validade = validade; n.criado = now.toString(); n.atualizado = n.criado; n.piso = de.prioridade;
        e.id = "ev" + (++proximo); e.origem = "agente"; e.remetente = de.remetente; e.remetenteConferido = true; e.projeto = de.projeto; e.empresa = de.empresa; e.quando = de.quando > 0 ? de.quando : now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        e.alertas.addAll(Seguranca.alertas(de.assunto + " " + de.resumo + " " + p.consequencia, de.remetente, true, true, dominios)); boolean suspeito = Seguranca.suspeito(e.alertas);
        for (String a : de.alertas) if (!e.alertas.contains(a)) e.alertas.add(a);
        e.assunto = Seguranca.limpar(de.assunto, suspeito); e.resumo = Seguranca.limpar(de.resumo, suspeito); // nada é cortado: a pessoa vê o escopo inteiro
        e.prazo = validade.length() > 16 ? validade.substring(0, 16) : validade; e.confianca = 1;
        e.tipos.addAll(de.tipos); e.precisaAutorizacao = de.precisaAutorizacao; e.acao = de.acao; e.sugestao = "Leia o escopo e responda."; e.ferramentas.add("responder ao agente"); e.estado = Estado.AGUARDANDO_AUTORIZACAO;
        itens.put(e.id, n); historico(n, "pedido de " + e.remetente); pontuar(n, now); podar(); salvar(); return n;
    }
    public synchronized Item pedido(String chave) { if (chave != null && !chave.isEmpty()) for (Item i : itens.values()) if (i.pedido != null && chave.equals(i.pedido.chave)) return i; return null; }
    /** Quem pediu retirou o pedido: o que ainda não tem decisão sai da lista. */
    public synchronized void pedidoEncerrado(String chave, String motivo) {
        Item i = pedido(chave); if (i == null || !i.aberto() || !i.decisao.isEmpty()) return;
        i.e.estado = Estado.EXPIRADO; i.e.evidencia = corte(motivo, 160); i.atualizado = agora().toString(); historico(i, motivo); salvar();
    }
    /** Decisões de pedidos estruturados que ainda não têm recibo. Cancelar depois de autorizar segura o envio. */
    public synchronized List<Item> pedidosAEntregar() {
        List<Item> l = new ArrayList<>(); for (Item i : itens.values()) if (i.pedido != null && !i.pedido.chave.isEmpty() && !i.decisao.isEmpty() && !i.entregue && !desistiu(i)) l.add(i);
        return l;
    }
    /** A pessoa cancelou o card depois de decidir, ou ele venceu. */
    public static boolean desistiu(Item i) { return i.e.estado == Estado.EXPIRADO || i.e.estado == Estado.NEGADO && !i.decisao.equals("negado"); }

    private static final Pattern PEDE_SIM = Pattern.compile("\\b(?:autorizacao|autorize|autoriza|autorizar|aprovacao|aprove|aprova|aprovar|confirmacao|confirme|confirma|liberacao|libera|liberar|posso (?:continuar|prosseguir|seguir|fazer|aplicar|publicar|apagar|enviar))\\b"),
        SEM_PEDIR = Pattern.compile("\\b(?:nao (?:precisa|preciso|necessita) (?:\\S+ ){0,2}?(?:autoriz|aprova|confirm)\\w*|ja (?:foi )?(?:autorizad|aprovad)\\w*)"),
        TERCEIRO = Pattern.compile("\\b(?:aguardando|esperando|depende\\w*) (?:\\S+ ){0,3}?(?:fornecedor\\w*|transportadora|banco|cliente|terceiros?|correios|contador|equipe|resposta d\\w+)\\b"),
        DOMINIO = Pattern.compile("\\b(?:dominio|hospedagem|certificado ssl)\\b"),
        CONCLUIU = Pattern.compile("\\b(?:conclui|concluida|concluido|terminei|finalizei|finalizada|finalizado|entreguei a tarefa)\\b"),
        PAGO = Pattern.compile("\\b(?:pagamento (?:confirmado|recebido|compensado|aprovado|efetuado)|boleto (?:pago|compensado)|fatura paga)\\b"),
        SOBRE_ORCAMENTO = Pattern.compile("\\b(?:orcamento|proposta|pode fazer|pode produzir|fechado|vamos fechar)\\b");
    private static boolean canalAgente(String origem) { return origem.matches("agente|claude|masterbrain|painel|onira"); }
    private static boolean mensagem(String origem) { return origem.matches("whatsapp|email|e mail|sms|instagram|android|notificacao"); }
    public static boolean doAparelho(Item i) { return soMemoria(i.e.origem); }
    /** O texto deste card não pode ser repetido em resposta: a conversa fica guardada e pode ir para uma IA. */
    static boolean reservado(Item i) { return i.doTablet || i.e.resumo.equals(SEM_TEXTO); }
    /** O texto de um aviso do aparelho não vai para o disco (docs/SEGURANCA.md). */
    private static boolean soMemoria(String origem) { return Text.key(origem).matches("whatsapp|sms|instagram|android|notificacao"); }

    private Item montar(Recebido r, String texto, String origem, LocalDateTime now) {
        Item n = new Item(); Evento e = n.e; String k = Text.key(texto); boolean agente = canalAgente(origem);
        e.origem = origem; e.remetente = corte(r.remetente, 60); e.empresa = corte(r.empresa, 60); e.projeto = corte(r.projeto, 60); e.remetenteConferido = r.remetenteConferido; e.link = Origem.link(r.link);
        LocalDateTime quando = r.quando > 0 ? LocalDateTime.ofInstant(Instant.ofEpochMilli(r.quando), ZoneId.systemDefault()) : now;
        e.quando = r.quando > 0 ? r.quando : now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        Sentido s; try { s = leitor.apply(texto, quando); } catch (RuntimeException x) { s = null; } if (s == null) s = new Sentido(texto);
        e.sentido = s; e.confianca = s.confianca;
        e.alertas.addAll(Seguranca.alertas(texto, r.remetente, r.remetenteConferido, agente, dominios)); boolean suspeito = Seguranca.suspeito(e.alertas);
        e.resumo = Sigilo.code(texto) ? "Aviso com código ou senha (texto oculto)" : corte(Seguranca.limpar(texto, suspeito), 180);
        e.assunto = corte(Seguranca.limpar(r.assunto, suspeito), 80);
        e.prazo = r.prazo; if (e.prazo.isEmpty()) for (Sentido.Parte p : s.partes) if (!p.negada && Prioridade.data(p.quando) != null) { e.prazo = p.quando; break; }
        n.idOrigem = r.idOrigem; n.sessao = r.sessao; n.escopo = corte(r.escopo.isEmpty() ? Seguranca.limpar(texto, true) : r.escopo, 300);
        n.validade = r.validade; n.criado = now.toString(); n.atualizado = n.criado; n.urgente = s.tem(Intencao.URGENCIA);

        boolean entregaNegada = false; for (Sentido.Parte p : s.partes) if (p.intencao == Intencao.ENTREGA && p.negada) entregaNegada = true;
        boolean pede = s.tem(Intencao.PEDIDO) || s.tem(Intencao.PERGUNTA), cliente = mensagem(origem);
        if (agente && PEDE_SIM.matcher(k).find() && !SEM_PEDIR.matcher(k).find() && (pede || s.tem(Intencao.AGUARDA))) n.tema = AUTORIZACAO;
        else if (s.tem(Intencao.RECLAMACAO) || cliente && entregaNegada) n.tema = RECLAMACAO;
        else if (s.tem(Intencao.ORCAMENTO) && (pede || !s.tem(Intencao.AUTORIZA) && !s.tem(Intencao.NEGA))) n.tema = ORCAMENTO;
        else if (s.tem(Intencao.PAGAMENTO) && !PAGO.matcher(k).find()) n.tema = DOMINIO.matcher(k).find() ? OPERACIONAL : FINANCEIRO;
        else if (s.tem(Intencao.REUNIAO) || s.tem(Intencao.COMPROMISSO)) n.tema = COMPROMISSO;
        else if (TERCEIRO.matcher(k).find() && !cliente) n.tema = ACOMPANHAR;
        else if (cliente && (pede || s.tem(Intencao.AGUARDA) || s.tem(Intencao.URGENCIA))) n.tema = ATENDIMENTO;
        else if (pede || s.tem(Intencao.OBRIGACAO) || s.tem(Intencao.PRAZO) && DOMINIO.matcher(k).find()) n.tema = OPERACIONAL;
        else if (s.tem(Intencao.AGUARDA) || s.tem(Intencao.PRAZO) || s.tem(Intencao.ADIA) || s.tem(Intencao.URGENCIA) || s.tem(Intencao.NEGA) && !s.tem(Intencao.ELOGIO)) n.tema = ACOMPANHAR;
        else n.tema = INFO; // elogio, opinião, sugestão, recado: aprende-se, mas não vira tarefa
        if (suspeito && n.tema.equals(INFO)) n.tema = OPERACIONAL;
        // Pedido de autorização por mensagem comum dizendo ser um agente: nunca vira botão de autorizar.
        classificar(n, TERCEIRO.matcher(k).find() && !cliente);
        e.estado = n.tema.equals(AUTORIZACAO) ? Estado.AGUARDANDO_AUTORIZACAO : e.tipos.contains(Tipo.AGUARDANDO_OUTRO) ? Estado.AGUARDANDO_TERCEIROS : Estado.NOVO;
        if (n.tema.equals(ORCAMENTO)) n.etapa = "solicitado";
        return n;
    }
    private void classificar(Item n, boolean terceiro) {
        Evento e = n.e; boolean suspeito = Seguranca.suspeito(e.alertas); e.tipos.clear(); e.ferramentas.clear(); e.precisaAutorizacao = n.tema.equals(AUTORIZACAO);
        switch (n.tema) {
            case AUTORIZACAO: e.tipos.add(Tipo.AUTORIZAR); e.acao = "Decidir se autoriza"; e.sugestao = "Leia o escopo e autorize ou não."; e.ferramentas.add("responder ao agente"); break;
            case RECLAMACAO: e.tipos.add(Tipo.RESPONDER); e.tipos.add(Tipo.RISCO); e.acao = "Responder a reclamação"; e.sugestao = "Confira o pedido antes e prepare uma resposta."; e.ferramentas.add("preparar resposta"); break;
            case ORCAMENTO: e.tipos.add(Tipo.OPORTUNIDADE); e.tipos.add(Tipo.RESPONDER); e.acao = "Preparar orçamento"; e.sugestao = "Confirme produto e quantidade e use só preços cadastrados."; e.ferramentas.add("preparar orçamento"); break;
            case ATENDIMENTO: e.tipos.add(Tipo.RESPONDER); e.acao = "Responder o cliente"; e.sugestao = "Prepare uma resposta."; e.ferramentas.add("preparar resposta"); break;
            case FINANCEIRO: e.tipos.add(Tipo.ACAO_EXTERNA); e.acao = "Conferir a cobrança"; e.sugestao = "Confira quem cobra, o valor e o vencimento antes de pagar."; e.precisaAutorizacao = true; break;
            case COMPROMISSO: e.tipos.add(Tipo.ACAO_EXTERNA); e.acao = "Registrar o compromisso"; e.sugestao = "Confira data e hora na agenda."; break;
            case OPERACIONAL: e.tipos.add(Tipo.ACAO_EXTERNA); e.acao = DOMINIO.matcher(Text.key(e.resumo)).find() ? "Conferir a renovação" : "Resolver a pendência"; e.sugestao = "Abra pelo endereço oficial."; break;
            case ACOMPANHAR: e.tipos.add(Tipo.ACOMPANHAR); if (terceiro) e.tipos.add(Tipo.AGUARDANDO_OUTRO); e.acao = "Acompanhar"; e.sugestao = "Veja de novo depois."; break;
            default: e.tipos.add(Tipo.INFORMATIVO); e.acao = ""; e.sugestao = "";
        }
        if (n.urgente && !suspeito && !n.tema.equals(INFO)) e.tipos.add(Tipo.URGENCIA);
        if (suspeito) { e.tipos.remove(Tipo.ACAO_EXTERNA); e.tipos.remove(Tipo.RESPONDER); e.tipos.remove(Tipo.OPORTUNIDADE); if (!e.tipos.contains(Tipo.RISCO)) e.tipos.add(Tipo.RISCO);
            e.acao = "Não clique nem responda"; e.sugestao = "Confira pelo canal oficial, sem usar o que veio na mensagem."; e.ferramentas.clear(); }
    }

    /** A mensagem que continua um assunto aberto: aprovação ou recusa de orçamento, agente que terminou, pagamento confirmado pelo sistema. */
    private Item continuacao(Item n, String k, LocalDateTime now) {
        Sentido s = n.e.sentido; if (Seguranca.suspeito(n.e.alertas)) return null;
        if (mensagem(n.e.origem)) {
            boolean sim = s.tem(Intencao.AUTORIZA), nao = s.tem(Intencao.NEGA), fala = SOBRE_ORCAMENTO.matcher(k).find() || s.tem(Intencao.ORCAMENTO);
            boolean novo = s.tem(Intencao.ORCAMENTO) && (s.tem(Intencao.PEDIDO) || s.tem(Intencao.PERGUNTA));
            if ((sim || nao) && fala && !novo) for (Item o : mesmos(n, ORCAMENTO)) {
                if (!n.e.remetenteConferido) { historico(o, "resposta sem remetente conferido; não mudei nada"); if (!o.e.alertas.contains("há uma resposta que não dá para conferir")) o.e.alertas.add("há uma resposta que não dá para conferir"); return o; }
                o.etapa = sim && !nao ? "aprovado" : "recusado"; o.e.estado = o.etapa.equals("aprovado") ? Estado.PENDENTE : Estado.NEGADO;
                o.e.evidencia = "o cliente respondeu: " + n.e.resumo; o.atualizado = now.toString(); historico(o, "orçamento " + o.etapa);
                if (o.etapa.equals("aprovado")) { o.e.acao = "Registrar o pedido aprovado"; o.e.sugestao = "O cliente aprovou: registre o pedido e confirme o prazo."; }
                return o;
            }
        }
        if (canalAgente(n.e.origem) && n.e.remetenteConferido && CONCLUIU.matcher(k).find() && !k.matches(".*\\b(?:nao|ainda|quase) (?:\\S+ )?(?:conclui|terminei|finalizei)\\w*.*"))
        {
            List<Item> l = new ArrayList<>(); for (Item o : itens.values()) if (o.aberto() && o.tema.equals(AUTORIZACAO) && o.decisao.equals("confirmado") && Text.key(o.e.empresa).equals(Text.key(n.e.empresa)) && Text.key(o.e.remetente).equals(Text.key(n.e.remetente))
                    && (n.e.projeto.isEmpty() || Text.key(o.e.projeto).equals(Text.key(n.e.projeto))) && (n.sessao.isEmpty() || n.sessao.equals(o.sessao))) l.add(o);
            if (l.size() == 1) { mudar(l.get(0), Estado.RESOLVIDO, Prova.SISTEMA, "o agente informou que concluiu: " + n.e.resumo, now); return l.get(0); } // com duas tarefas em curso, não adivinha qual
        }
        if (n.e.origem.matches("sistema|banco|financas|erp") && n.e.remetenteConferido && PAGO.matcher(k).find()) {
            List<Item> l = new ArrayList<>(); for (Item o : itens.values()) if (o.aberto() && o.tema.equals(FINANCEIRO) && Text.key(o.e.empresa).equals(Text.key(n.e.empresa)) && (Text.key(o.e.remetente).equals(Text.key(n.e.remetente)) || !o.e.remetente.isEmpty() && k.contains(Text.key(o.e.remetente)))) l.add(o);
            if (l.size() == 1) { mudar(l.get(0), Estado.RESOLVIDO, Prova.SISTEMA, "pagamento confirmado pelo sistema: " + n.e.resumo, now); return l.get(0); } // com duas cobranças iguais, não adivinha
        }
        return null;
    }
    private List<Item> mesmos(Item n, String tema) {
        List<Item> l = new ArrayList<>(); for (Item o : itens.values()) if (o.aberto() && o.tema.equals(tema) && Text.key(o.e.empresa).equals(Text.key(n.e.empresa)) && Text.key(o.e.remetente).equals(Text.key(n.e.remetente))) l.add(0, o);
        return l.size() > 1 ? l.subList(0, 1) : l;
    }
    /** O mesmo aviso de novo, ou a mesma conversa: um card só. Nunca junta empresas diferentes nem autorizações com escopo diferente. */
    private Item repetido(Item n, LocalDateTime now) {
        Item[] l = itens.values().toArray(new Item[0]);
        for (int i = l.length - 1; i >= 0; i--) {
            Item o = l[i]; if (o.pedido != null) continue;
            if (!Text.key(o.e.empresa).equals(Text.key(n.e.empresa)) || !o.e.origem.equals(n.e.origem) || !Text.key(o.e.remetente).equals(Text.key(n.e.remetente)) || !Text.key(o.e.projeto).equals(Text.key(n.e.projeto))) continue;
            boolean igual = Text.key(o.e.resumo).equals(Text.key(n.e.resumo)) && Text.key(o.escopo).equals(Text.key(n.escopo)) && o.sessao.equals(n.sessao) && o.e.prazo.equals(n.e.prazo);
            long horas = ChronoUnit.HOURS.between(LocalDateTime.parse(o.atualizado), now);
            // Um id novo da origem é um pedido novo, mesmo com as mesmas palavras, quando o anterior já foi decidido.
            if (igual && (o.aberto() && o.decisao.isEmpty() || n.idOrigem.isEmpty() && horas < 24)) { o.vezes++; o.atualizado = now.toString(); return o; }
            boolean conversa = n.tema.equals(o.tema) && Arrays.asList(ATENDIMENTO, RECLAMACAO, ORCAMENTO).contains(n.tema) && o.aberto() && horas < 48 && Seguranca.suspeito(n.e.alertas) == Seguranca.suspeito(o.e.alertas);
            if (conversa) { o.vezes++; o.atualizado = now.toString(); o.e.resumo = n.e.resumo; o.urgente |= n.urgente; if (!n.e.prazo.isEmpty()) o.e.prazo = n.e.prazo; for (String a : n.e.alertas) if (!o.e.alertas.contains(a)) o.e.alertas.add(a); if (n.urgente && !o.e.tipos.contains(Tipo.URGENCIA)) o.e.tipos.add(Tipo.URGENCIA); historico(o, "nova mensagem"); return o; }
        }
        return null;
    }
    /** Pedido novo do mesmo agente sobre a mesma coisa, com escopo diferente: o antigo expira sem herdar nada. */
    private void substituir(Item n) {
        for (Item o : itens.values()) if (o != n && o.pedido == null && o.tema.equals(AUTORIZACAO) && o.e.estado == Estado.AGUARDANDO_AUTORIZACAO && Text.key(o.e.empresa).equals(Text.key(n.e.empresa)) && Text.key(o.e.remetente).equals(Text.key(n.e.remetente))
                && Text.key(o.e.projeto).equals(Text.key(n.e.projeto)) && o.sessao.equals(n.sessao) && n.e.remetenteConferido && mesmoAssunto(o, n)) {
            o.e.estado = Estado.EXPIRADO; o.e.evidencia = "substituído por um pedido com escopo novo (" + n.e.id + ")"; historico(o, o.e.evidencia);
        }
    }
    private static boolean mesmoAssunto(Item a, Item b) {
        if (!a.e.assunto.isEmpty() || !b.e.assunto.isEmpty()) return Text.key(a.e.assunto).equals(Text.key(b.e.assunto));
        List<String> x = Arrays.asList(Text.key(a.escopo).split(" ")), y = Arrays.asList(Text.key(b.escopo).split(" ")); int iguais = 0; for (String w : x) if (y.contains(w)) iguais++; return 2.0 * iguais / (x.size() + y.size()) >= 0.6;
    }

    /* ---------------- tempo ---------------- */
    private void pontuar(Item i, LocalDateTime now) {
        long horas = ChronoUnit.HOURS.between(LocalDateTime.parse(i.criado), now);
        i.e.prioridade = i.fixada != null ? i.fixada : Math.max(i.piso, Prioridade.calcular(i.e, i.tema, i.urgente, horas, now.toLocalDate(), aprendido(i.tema)));
        boolean urgente = i.e.prioridade >= Prioridade.URGENTE;
        i.e.categoria = urgente ? Categoria.URGENTES : i.area.isEmpty() ? categoria(i) : Categoria.valueOf(i.area);
    }
    private static Categoria categoria(Item i) {
        switch (i.tema) {
            case AUTORIZACAO: return Categoria.AUTORIZACAO; case RECLAMACAO: case ATENDIMENTO: return Categoria.ATENDIMENTO; case ORCAMENTO: return Categoria.ORCAMENTOS;
            case FINANCEIRO: return Categoria.FINANCEIRO; case COMPROMISSO: return Categoria.COMPROMISSOS; case OPORTUNIDADE: return Categoria.OPORTUNIDADES;
            case OPERACIONAL: return i.e.prioridade >= Prioridade.IMPORTANTE ? Categoria.IMPORTANTES : Categoria.OPERACIONAIS; default: return Categoria.ACOMPANHAMENTO;
        }
    }
    /** Recalcula o que o tempo muda: adiados voltam, autorizações vencem, orçamentos sem resposta. Não contata ninguém. */
    public synchronized void atualizar() {
        LocalDateTime now = agora(); boolean mudou = false;
        for (Item i : itens.values()) {
            if (i.e.estado == Estado.ADIADO && !i.adiadoAte.isEmpty() && !LocalDateTime.parse(i.adiadoAte).isAfter(now)) { i.e.estado = i.tema.equals(AUTORIZACAO) ? Estado.AGUARDANDO_AUTORIZACAO : Estado.PENDENTE; i.adiadoAte = ""; historico(i, "voltou do adiamento"); mudou = true; }
            if (i.tema.equals(AUTORIZACAO) && i.decisao.isEmpty() && i.aberto() && !validade(i).isAfter(now)) { i.e.estado = Estado.EXPIRADO; i.e.evidencia = "o prazo da autorização acabou em " + validade(i); historico(i, "expirou"); mudou = true; }
            if (i.tema.equals(ORCAMENTO) && i.aberto() && i.etapa.equals("enviado")) {
                long dias = ChronoUnit.DAYS.between(LocalDateTime.parse(i.atualizado), now);
                if (dias >= 15) { i.etapa = "expirado"; i.e.estado = Estado.EXPIRADO; i.e.evidencia = "15 dias sem resposta depois do envio"; historico(i, "orçamento expirou"); mudou = true; }
                else if (dias >= 3) { i.e.estado = Estado.PENDENTE; i.e.acao = "Acompanhar o orçamento"; i.e.sugestao = "Sem resposta há " + dias + " dias. Posso ajudar a preparar um lembrete; eu não envio nada sozinha."; mudou = true; }
            }
            if (i.card()) pontuar(i, now);
        }
        if (mudou) salvar();
    }
    /** Até quando vale um pedido de autorização (o que veio na origem ou 72 horas depois de chegar). */
    public String venceEm(Item i) { return validade(i).toString(); }
    private static LocalDateTime validade(Item i) {
        try { if (i.validade.length() >= 16) return LocalDateTime.parse(i.validade.substring(0, 16)); if (i.validade.length() == 10) return java.time.LocalDate.parse(i.validade).plusDays(1).atStartOfDay(); } catch (java.time.DateTimeException e) { return LocalDateTime.parse(i.criado); }
        return LocalDateTime.parse(i.criado).plusHours(72);
    }

    /* ---------------- consulta ---------------- */
    public synchronized Item item(String id) { return itens.get(id); }
    public synchronized List<Item> todos() { return new ArrayList<>(itens.values()); }
    /** Os cards abertos, do mais pesado ao mais leve. Os adiados só voltam na hora. */
    public synchronized List<Item> cards() {
        atualizar(); List<Item> l = new ArrayList<>(); for (Item i : itens.values()) if (i.card() && i.e.estado != Estado.ADIADO) l.add(i);
        l.sort((a, b) -> a.e.prioridade != b.e.prioridade ? b.e.prioridade - a.e.prioridade : a.criado.compareTo(b.criado)); return l;
    }
    /** O que fazer primeiro: a maior prioridade, ou uma autorização quase tão pesada, que se decide rápido e destrava o trabalho. */
    public static Item primeiro(List<Item> l) {
        Item top = null; for (Item i : l) if (i.comPessoa() && !Seguranca.suspeito(i.e.alertas)) { top = i; break; }
        if (top == null) return l.isEmpty() ? null : l.get(0);
        if (!top.tema.equals(AUTORIZACAO)) for (Item i : l) if (i.tema.equals(AUTORIZACAO) && i.comPessoa() && !Seguranca.suspeito(i.e.alertas) && i.e.prioridade >= top.e.prioridade - 10) return i;
        return top;
    }
    public synchronized String porque(Item i) {
        LocalDateTime now = agora(); java.time.LocalDate p = Prioridade.data(i.e.prazo); long d = p == null ? 99 : ChronoUnit.DAYS.between(now.toLocalDate(), p), h = ChronoUnit.HOURS.between(LocalDateTime.parse(i.criado), now);
        if (Seguranca.suspeito(i.e.alertas)) return "o aviso é suspeito e precisa ser conferido";
        if (i.tema.equals(AUTORIZACAO)) return "é uma decisão rápida que " + (i.e.projeto.isEmpty() ? "destrava o agente" : "desbloqueia o projeto " + i.e.projeto);
        if (d < 0) return "o prazo já passou"; if (d == 0) return "o prazo é hoje"; if (d == 1) return "o prazo é amanhã";
        if (i.tema.equals(RECLAMACAO)) return "há um cliente com problema esperando" + (h >= 2 ? " há " + h + " horas" : "");
        if (i.urgente) return "foi marcada como urgente"; if (i.fixada != null) return "você mudou a prioridade dela";
        return "é a de maior prioridade agora";
    }
    /** Os dados dos cards para a tela, com os rótulos dos botões e o efeito de cada um antes de tocar. */
    public synchronized String painel() {
        List<Object> l = new ArrayList<>();
        for (Item i : cards()) { Map<String,Object> m = gravar(i, false); m.put("titulo", titulo(i)); m.put("prioridadeNome", Prioridade.palavra(i.e.prioridade)); m.put("botaoSim", botao(i, true)); m.put("botaoNao", botao(i, false)); m.put("efeitoSim", efeito(i.e.id, true)); m.put("efeitoNao", efeito(i.e.id, false)); l.add(m); }
        Map<String,Object> o = new LinkedHashMap<>(); o.put("cards", l); return Json.write(o);
    }
    public static String titulo(Item i) {
        if (i.e.origem.equals("onira") && !i.e.assunto.isEmpty()) return i.e.assunto + (i.e.empresa.isEmpty() ? "" : " (" + i.e.empresa + ")");
        String t = i.tema.equals(AUTORIZACAO) ? "Autorização" : i.tema.equals(RECLAMACAO) ? "Reclamação" : i.tema.equals(ORCAMENTO) ? "Orçamento" : i.tema.equals(FINANCEIRO) ? "Cobrança" : i.tema.equals(ATENDIMENTO) ? "Cliente" : i.tema.equals(COMPROMISSO) ? "Compromisso" : i.tema.equals(OPERACIONAL) ? "Pendência" : "Acompanhamento";
        if (Seguranca.suspeito(i.e.alertas)) t = "Aviso suspeito";
        return t + (i.e.remetente.isEmpty() ? "" : (i.tema.equals(AUTORIZACAO) ? " do " : " de ") + i.e.remetente) + (i.e.projeto.isEmpty() ? "" : ", projeto " + i.e.projeto) + (i.e.empresa.isEmpty() ? "" : " (" + i.e.empresa + ")");
    }
    /** Rótulo do botão; vazio quando não há o que confirmar. */
    public static String botao(Item i, boolean sim) {
        if (Seguranca.suspeito(i.e.alertas)) return sim ? "" : "Descartar";
        if (i.e.origem.equals("onira")) return sim ? "" : "Dispensar"; // alerta de empresa: não há o que confirmar
        if (i.pedido != null) return sim ? i.pedido.rotuloSim : i.pedido.rotuloNao;
        switch (i.tema) {
            case AUTORIZACAO: return sim ? "Autorizar continuidade" : "Não autorizar";
            case FINANCEIRO: return sim ? "Conferir cobrança" : "Dispensar"; case ORCAMENTO: return sim ? "Preparar orçamento" : "Recusar";
            case RECLAMACAO: case ATENDIMENTO: return sim ? "Responder cliente" : "Dispensar"; case COMPROMISSO: return sim ? "Agendar reunião" : "Recusar";
            default: return sim ? "Confirmar" : "Dispensar";
        }
    }
    public synchronized String efeito(String id, boolean sim) {
        Item i = itens.get(id); if (i == null) return "";
        if (i.pedido != null) return sim ? i.pedido.efeitoSim : i.pedido.efeitoNao;
        if (i.tema.equals(AUTORIZACAO)) return sim ? "Respondo a " + i.e.remetente + " que pode continuar, só neste escopo: " + corte(i.escopo, 120) : "Respondo a " + i.e.remetente + " para não fazer e manter a tarefa suspensa.";
        if (!sim) return "Tiro da lista. Não envio nada a ninguém.";
        if (i.tema.equals(FINANCEIRO)) return "Só abre o caminho da cobrança. Não paga nada.";
        if (i.tema.equals(ORCAMENTO) || i.tema.equals(RECLAMACAO) || i.tema.equals(ATENDIMENTO)) return "Só prepara o texto. Nada é enviado sem a sua confirmação.";
        return "Só abre o caminho. A pendência continua até haver prova de que terminou.";
    }

    /* ---------------- decidir ---------------- */
    public synchronized Decisao confirmar(String id) { return decidir(id, true); }
    public synchronized Decisao negar(String id) { return decidir(id, false); }
    private Decisao decidir(String id, boolean sim) {
        atualizar(); Decisao d = new Decisao(); d.evento = id; Item i = itens.get(id);
        if (i == null) { d.motivo = "Não achei essa pendência."; return d; }
        if (!i.decisao.isEmpty()) { d.repetida = true; d.motivo = "Isso já foi " + (i.decisao.equals("confirmado") ? "autorizado" : i.decisao.equals("respondido") ? "respondido" : "negado") + (i.entregue ? " e entregue." : "; a entrega está pendente."); return d; }
        if (!i.aberto()) { d.motivo = "Essa pendência já está " + nome(i.e.estado) + "; não fiz nada."; return d; }
        LocalDateTime now = agora(); boolean suspeito = Seguranca.suspeito(i.e.alertas);
        if (sim && suspeito) { d.motivo = "Não faço isso pelo card: " + String.join("; ", i.e.alertas) + "."; return d; }
        if (i.tema.equals(AUTORIZACAO)) {
            if (sim && !i.e.remetenteConferido) { d.motivo = "Não consigo conferir que o pedido veio de " + i.e.remetente + ". Abra a origem antes."; return d; }
            i.decisao = sim ? "confirmado" : "negado"; String que = i.e.assunto.isEmpty() ? corte(i.escopo, 160) : i.e.assunto, onde = i.e.projeto.isEmpty() ? "" : " do projeto " + i.e.projeto;
            i.resposta = sim ? "Autorizo a continuidade" + onde + ", somente conforme o escopo apresentado: \"" + que + "\". Qualquer mudança de escopo precisa de nova autorização." : "Não autorizo a continuidade" + onde + " neste momento: \"" + que + "\". Mantenha a tarefa suspensa.";
            if (i.pedido != null) { i.resposta = sim ? i.pedido.respostaSim : i.pedido.respostaNao; i.pedido.decidido = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }
            i.e.estado = sim ? Estado.EM_EXECUCAO : Estado.NEGADO; i.e.evidencia = "sua decisão em " + now + "; entrega pendente"; i.entregue = false;
            d.acao = "responder_agente"; d.texto = i.resposta; d.destino = i.e.remetente; d.sessao = i.sessao; d.idResposta = "r-" + i.e.id;
        } else if (!sim) { i.decisao = "negado"; i.entregue = true; i.e.estado = Estado.NEGADO; i.e.evidencia = "você dispensou em " + now; }
        else if (i.tema.equals(FINANCEIRO)) { d.acao = "abrir_cobranca"; }
        else if (i.tema.equals(ORCAMENTO)) { d.acao = "preparar_orcamento"; i.e.estado = Estado.PENDENTE; if (i.etapa.equals("solicitado")) i.etapa = "preparando"; }
        else if (i.tema.equals(RECLAMACAO) || i.tema.equals(ATENDIMENTO)) { d.acao = "preparar_resposta"; i.e.estado = Estado.PENDENTE; d.texto = rascunho(i); }
        else if (i.tema.equals(COMPROMISSO)) { d.acao = "registrar_compromisso"; i.e.estado = Estado.PENDENTE; }
        else { d.acao = DOMINIO.matcher(Text.key(i.e.resumo)).find() ? "abrir_renovacao" : "abrir_caminho"; i.e.estado = Estado.PENDENTE; }
        d.aceita = true; i.atualizado = now.toString(); historico(i, sim ? "você confirmou: " + botao(i, true) : "você negou"); contar(i.tema, sim); salvar(); return d;
    }
    /** Resposta escrita pela pessoa a um pedido de agente. Vai como está e nunca conta como autorização. */
    public synchronized Decisao responder(String id, String texto) {
        atualizar(); Decisao d = new Decisao(); d.evento = id; Item i = itens.get(id); String t = texto == null ? "" : texto.trim();
        if (i == null || !i.tema.equals(AUTORIZACAO)) { d.motivo = "Só dá para responder por aqui a um pedido de agente."; return d; }
        if (!i.decisao.isEmpty()) { d.repetida = true; d.motivo = "Esse pedido já teve resposta."; return d; }
        if (!i.aberto()) { d.motivo = "Essa pendência já está " + nome(i.e.estado) + "; não fiz nada."; return d; }
        if (t.isEmpty()) { d.motivo = "Escreva a resposta."; return d; }
        if (!i.e.remetenteConferido || Seguranca.suspeito(i.e.alertas)) { d.motivo = "Não consigo conferir quem pediu; abra a origem antes."; return d; }
        if (i.pedido != null && !i.pedido.responde) { d.motivo = "Este pedido só aceita sim ou não."; return d; }
        LocalDateTime now = agora(); if (i.pedido != null) i.pedido.decidido = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); i.decisao = "respondido"; i.resposta = corte(t, 1000); i.entregue = false; i.atualizado = now.toString();
        i.e.estado = Estado.EM_EXECUCAO; i.e.evidencia = "sua resposta em " + now + "; entrega pendente"; historico(i, "você respondeu");
        d.aceita = true; d.acao = "responder_agente"; d.texto = i.resposta; d.destino = i.e.remetente; d.sessao = i.sessao; d.idResposta = "r-" + i.e.id; salvar(); return d;
    }

    /** Rascunho sem prometer prazo, troca ou desconto: a pessoa completa e manda. */
    public static String rascunho(Item i) {
        String ola = i.e.remetente.isEmpty() || i.e.remetente.matches("[+(\\d].*") ? "Olá!" : "Olá, " + i.e.remetente.split(" ")[0] + "!";
        return i.tema.equals(RECLAMACAO) ? ola + " Sinto muito pelo transtorno. Vou conferir o seu caso agora e já retorno com uma posição." : ola + " Recebi a sua mensagem. Vou conferir e já retorno.";
    }
    /** Respostas decididas que o agente ainda não confirmou ter recebido. */
    public synchronized List<Decisao> paraEntregar() {
        List<Decisao> l = new ArrayList<>(); for (Item i : itens.values()) if (i.tema.equals(AUTORIZACAO) && !i.decisao.isEmpty() && !i.entregue) { Decisao d = new Decisao(); d.aceita = true; d.evento = i.e.id; d.acao = "responder_agente"; d.texto = i.resposta; d.destino = i.e.remetente; d.sessao = i.sessao; d.idResposta = "r-" + i.e.id; l.add(d); } return l;
    }
    /** O canal confirmou o recebimento na sessão certa. Sem essa confirmação a resposta continua pendente. */
    public synchronized boolean entregue(String id, String sessao, String evidencia) {
        Item i = itens.get(id); if (i == null || i.decisao.isEmpty() || i.entregue || evidencia == null || evidencia.trim().isEmpty() || !i.sessao.equals(sessao == null ? "" : sessao)) return false;
        i.entregue = true; i.e.evidencia = corte(evidencia, 160); if (i.e.estado == Estado.EM_EXECUCAO) i.e.estado = Estado.AGUARDANDO_TERCEIROS; i.atualizado = agora().toString(); historico(i, "entrega confirmada"); salvar(); return true;
    }
    /** Antes de executar algo em nome da autorização: mesma pergunta, mesmo agente, mesma sessão, mesmo escopo, dentro do prazo e uma vez só. */
    public synchronized boolean autorizado(String id, String agente, String sessao, String escopo) {
        Item i = itens.get(id); if (i == null || !i.decisao.equals("confirmado") || i.usada || i.e.estado == Estado.RESOLVIDO || i.e.estado == Estado.EXPIRADO) return false;
        if (!Text.key(i.e.remetente).equals(Text.key(agente)) || !i.sessao.equals(sessao == null ? "" : sessao) || !Text.key(i.escopo).equals(Text.key(corte(escopo, 300))) || !validade(i).isAfter(agora())) return false;
        i.usada = true; historico(i, "autorização usada"); salvar(); return true;
    }

    /* ---------------- acompanhar ---------------- */
    private boolean mudar(Item i, Estado novo, Prova prova, String evidencia, LocalDateTime now) {
        if (evidencia == null || evidencia.trim().isEmpty() || !i.aberto()) return false;
        if (novo == Estado.RESOLVIDO && prova != Prova.PESSOA && prova != Prova.SISTEMA) return false;
        if (prova == Prova.ABERTURA) { historico(i, "aberto: " + corte(evidencia, 100)); return false; }
        i.e.estado = novo; i.e.evidencia = corte(evidencia, 200); i.atualizado = now.toString(); historico(i, nome(novo)); return true;
    }
    /** Falso quando não houve mudança: sem evidência, ou a evidência não basta (abrir a página não paga; enviar não conclui). */
    public synchronized boolean transicionar(String id, Estado novo, Prova prova, String evidencia) { Item i = itens.get(id); if (i == null) return false; boolean ok = mudar(i, novo, prova, evidencia, agora()); salvar(); return ok; }
    public synchronized boolean resolver(String id) { return transicionar(id, Estado.RESOLVIDO, Prova.PESSOA, "você marcou como resolvido em " + agora()); }
    public synchronized boolean adiar(String id, LocalDateTime ate) { Item i = itens.get(id); if (i == null || !i.card() || ate == null || !ate.isAfter(agora())) return false; i.e.estado = Estado.ADIADO; i.adiadoAte = ate.withNano(0).toString(); i.atualizado = agora().toString(); historico(i, "adiado até " + i.adiadoAte); salvar(); return true; }
    public synchronized boolean anotar(String id, String nota) { Item i = itens.get(id); if (i == null || nota == null || nota.trim().isEmpty()) return false; if (i.notas.size() >= 10) i.notas.remove(0); i.notas.add(corte(Seguranca.limpar(nota, false), 200)); salvar(); return true; }
    /** Só registra: nada é enviado à pessoa delegada. */
    public synchronized boolean delegar(String id, String para) { if (para == null || para.trim().isEmpty() || !transicionar(id, Estado.AGUARDANDO_TERCEIROS, Prova.PESSOA, "você delegou a " + corte(para, 60))) return false; itens.get(id).delegado = corte(para, 60); salvar(); return true; }
    /** Fica escrito no card; a Central não toca alarme. */
    public synchronized boolean lembrar(String id, LocalDateTime quando) { Item i = itens.get(id); if (i == null || !i.aberto() || quando == null || !quando.isAfter(agora())) return false; i.lembrete = quando.withNano(0).toString(); historico(i, "lembrete em " + i.lembrete); salvar(); return true; }
    public synchronized boolean cancelar(String id) { return transicionar(id, Estado.NEGADO, Prova.PESSOA, "você cancelou em " + agora()); }
    /** Etapas do orçamento: preparado, autorizado, enviado, respondido, aprovado, recusado, venda. */
    public synchronized boolean etapa(String id, String etapa, Prova prova, String evidencia) {
        Item i = itens.get(id); if (i == null || !i.aberto() || !i.tema.equals(ORCAMENTO) || evidencia == null || evidencia.trim().isEmpty() || !Arrays.asList("preparado", "autorizado", "enviado", "respondido", "aprovado", "recusado", "venda").contains(etapa)) return false;
        if (prova == Prova.ABERTURA || etapa.equals("venda") && prova != Prova.PESSOA && prova != Prova.SISTEMA) return false;
        i.etapa = etapa; i.atualizado = agora().toString(); i.e.evidencia = corte(evidencia, 200);
        i.e.estado = etapa.equals("venda") ? Estado.RESOLVIDO : etapa.equals("recusado") ? Estado.NEGADO : etapa.equals("enviado") ? Estado.AGUARDANDO_TERCEIROS : Estado.PENDENTE;
        historico(i, "orçamento " + etapa); salvar(); return true;
    }
    /** Lembretes sugeridos. São só texto: quem decide e quem envia é a pessoa. */
    public synchronized List<String> lembretes() {
        LocalDateTime now = agora(); List<String> l = new ArrayList<>();
        for (Item i : cards()) { java.time.LocalDate p = Prioridade.data(i.e.prazo);
            if (p != null && ChronoUnit.DAYS.between(now.toLocalDate(), p) <= 1) l.add("Lembrar de " + titulo(i) + ": prazo " + dia(i.e.prazo) + ".");
            else if (i.tema.equals(ORCAMENTO) && i.etapa.equals("enviado") && ChronoUnit.DAYS.between(LocalDateTime.parse(i.atualizado), now) >= 2) l.add("Acompanhar " + titulo(i) + ", sem resposta.");
            if (l.size() >= 5) break; }
        return l;
    }

    /* ---------------- alertas das empresas (feitos pelo próprio aplicativo, nunca por texto recebido) ---------------- */
    /** @param chave o assunto do alerta @param nivel 0 é o mais grave. Um card por assunto e empresa: o dispensado só volta se piorar. */
    public synchronized Item alerta(String empresa, String chave, int nivel, String titulo, String resumo, String sugestao, Categoria area, int piso, boolean tarefa, boolean oportunidade) {
        LocalDateTime now = agora(); String id = "alerta:" + chave, emp = corte(empresa, 60); Item i = null;
        for (Item o : itens.values()) if (o.e.origem.equals("onira") && o.idOrigem.equals(id) && Text.key(o.e.empresa).equals(Text.key(emp))) i = o;
        if (i != null && !i.aberto()) { if (nivel >= (int) Json.num(i.escopo)) return i; i.idOrigem = ""; i = null; }
        if (i == null) {
            i = new Item(); i.e.id = "ev" + (++proximo); i.idOrigem = id; i.criado = now.toString(); i.e.origem = "onira"; i.e.remetente = "OFOM"; i.e.remetenteConferido = true; i.e.empresa = emp; i.e.confianca = 1;
            i.e.quando = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); itens.put(i.e.id, i); historico(i, "alerta calculado pela OFOM");
        }
        i.atualizado = now.toString(); i.escopo = String.valueOf(nivel); i.tema = !tarefa ? INFO : oportunidade ? OPORTUNIDADE : OPERACIONAL; i.area = tarefa ? area.name() : ""; i.piso = tarefa ? piso : 0;
        Evento e = i.e; e.assunto = corte(titulo, 80); e.resumo = corte(Seguranca.limpar(resumo, false), 180); e.sugestao = corte(sugestao, 180); e.acao = tarefa ? "Conferir e decidir o que fazer" : "";
        e.tipos.clear(); e.tipos.add(!tarefa ? Tipo.INFORMATIVO : oportunidade ? Tipo.OPORTUNIDADE : Tipo.RISCO);
        pontuar(i, now); podar(); salvar(); return i;
    }
    /** O que deixou de aparecer nos números sai da lista, e será novidade se voltar. */
    public synchronized void alertasSumiram(String empresa, java.util.Collection<String> presentes) {
        boolean mudou = false;
        for (Item i : itens.values()) if (i.e.origem.equals("onira") && i.idOrigem.startsWith("alerta:") && Text.key(i.e.empresa).equals(Text.key(empresa)) && !presentes.contains(i.idOrigem.substring(7))) {
            if (i.aberto()) { i.e.estado = Estado.EXPIRADO; i.e.evidencia = "a condição não aparece mais nos números"; historico(i, i.e.evidencia); }
            i.idOrigem = ""; mudou = true;
        }
        if (mudou) salvar();
    }

    /* ---------------- aprender com as correções ---------------- */
    /** A correção vale para este card e, aos poucos, para os próximos do mesmo assunto. Só mexe na ordem, nunca em permissão. */
    public synchronized boolean alterarPrioridade(String id, int nova) {
        Item i = itens.get(id); if (i == null || !i.aberto()) return false; nova = Math.max(0, Math.min(100, nova)); int antes = i.e.prioridade; i.fixada = nova;
        if (memoria != null && nova != antes) { Map<String,Object> m = preferencia("prioridade de " + i.tema, "correções de prioridade em " + i.tema); if (m != null) memoria.change(Json.str(m.get("id")), "ajuste_soma", Json.num(m.get("ajuste_soma")) + Math.max(-40, Math.min(40, nova - antes)), "ajuste_n", Json.num(m.get("ajuste_n")) + 1); }
        pontuar(i, agora()); historico(i, "prioridade mudada por você"); salvar(); return true;
    }
    private int aprendido(String tema) {
        if (memoria == null) return 0; String p = "prioridade de " + tema;
        for (Map<String,Object> m : memoria.in("preferencia", "disponivel")) if (p.equals(m.get("problema"))) { long n = Json.num(m.get("ajuste_n")); return n == 0 ? 0 : (int) Math.max(-20, Math.min(20, Json.num(m.get("ajuste_soma")) / (n + 1))); }
        return 0;
    }
    private Map<String,Object> preferencia(String problema, String descricao) {
        Map<String,Object> m = new LinkedHashMap<>(); m.put("objetivo", "experiencia"); m.put("estado", "disponivel"); m.put("pessoal", true); m.put("origem", "Central de ações"); m.put("descricao", descricao);
        return memoria.add("preferencia", problema, m, agora().toString());
    }
    /** Só a contagem do que ela aceita e recusa por assunto. Decisão antiga nunca autoriza pedido novo. */
    private void contar(String tema, boolean sim) {
        if (memoria == null) return; Map<String,Object> m = preferencia("decisoes em " + tema, "quantas vezes aceitou e recusou em " + tema); if (m == null) return;
        String c = sim ? "aceitas" : "recusadas"; memoria.change(Json.str(m.get("id")), c, Json.num(m.get(c)) + 1);
    }

    /* ---------------- guardar ---------------- */
    static String nome(Estado s) { switch (s) { case AGUARDANDO_AUTORIZACAO: return "aguardando autorização"; case EM_EXECUCAO: return "em execução"; case AGUARDANDO_TERCEIROS: return "aguardando terceiros"; default: return s.name().toLowerCase(java.util.Locale.ROOT); } }
    static String dia(String iso) { return iso.length() < 10 ? iso : iso.substring(8, 10) + "/" + iso.substring(5, 7) + (iso.length() >= 16 ? " às " + iso.substring(11, 16) : ""); }
    private static String corte(String s, int n) { s = s == null ? "" : s.trim(); return s.length() > n ? s.substring(0, n) + "…" : s; }
    private void historico(Item i, String o) { if (i.historico.size() >= 12) i.historico.remove(0); i.historico.add(agora() + " " + o); }
    /** Saem primeiro os encerrados, depois os informativos, por último os de menor prioridade sem decisão a entregar. */
    private void podar() {
        while (itens.size() > MAXIMO && tirar()) { }
    }
    private boolean tirar() {
        Item pior = null; int grau = 9;
        for (Item i : itens.values()) { if (!i.decisao.isEmpty() && !i.entregue && i.e.estado != Estado.EXPIRADO) continue; int g = !i.aberto() ? 0 : i.tema.equals(INFO) ? 1 : 2; if (g < grau || g == grau && g == 2 && i.e.prioridade < pior.e.prioridade) { pior = i; grau = g; } }
        if (pior == null) return false; itens.remove(pior.e.id); return true;
    }
    private Map<String,Object> gravar(Item i, boolean disco) {
        Evento e = i.e; Map<String,Object> m = new LinkedHashMap<>(); boolean oculto = disco && soMemoria(e.origem);
        m.put("id", e.id); m.put("origem", e.origem); m.put("empresa", e.empresa); m.put("projeto", e.projeto); m.put("remetente", e.remetente); m.put("conferido", e.remetenteConferido); m.put("quando", e.quando); if (!e.link.isEmpty()) m.put("link", e.link);
        m.put("assunto", oculto ? "" : e.assunto); m.put("resumo", oculto ? SEM_TEXTO : e.resumo); m.put("tema", i.tema); m.put("categoria", e.categoria.name()); m.put("prioridade", e.prioridade); m.put("prazo", e.prazo);
        m.put("acao", e.acao); m.put("sugestao", e.sugestao); m.put("autorizacao", e.precisaAutorizacao); m.put("confianca", e.confianca); m.put("estado", e.estado.name()); m.put("evidencia", oculto ? e.evidencia.replaceFirst(":.*", "") : e.evidencia);
        List<Object> t = new ArrayList<>(); for (Tipo x : e.tipos) t.add(x.name()); m.put("tipos", t); m.put("alertas", new ArrayList<Object>(e.alertas)); m.put("ferramentas", new ArrayList<Object>(e.ferramentas));
        m.put("idOrigem", i.idOrigem); m.put("sessao", i.sessao); m.put("escopo", i.escopo); m.put("validade", i.validade); m.put("criado", i.criado); m.put("atualizado", i.atualizado); m.put("adiadoAte", i.adiadoAte); m.put("etapa", i.etapa);
        m.put("decisao", i.decisao); m.put("resposta", i.resposta); m.put("entregue", i.entregue); m.put("usada", i.usada); m.put("vezes", i.vezes); m.put("urgente", i.urgente); if (i.fixada != null) m.put("fixada", i.fixada); m.put("delegado", i.delegado); m.put("lembrete", i.lembrete); m.put("area", i.area); m.put("piso", i.piso);
        if (i.pedido != null) { Pedido p = i.pedido; Map<String,Object> x = new LinkedHashMap<>(); x.put("chave", p.chave); x.put("marca", p.marca); x.put("contexto", p.contexto); x.put("consequencia", p.consequencia); x.put("rotuloSim", p.rotuloSim); x.put("rotuloNao", p.rotuloNao); x.put("efeitoSim", p.efeitoSim); x.put("efeitoNao", p.efeitoNao); x.put("respostaSim", p.respostaSim); x.put("respostaNao", p.respostaNao); x.put("responde", p.responde); x.put("decidido", p.decidido); m.put("pedido", x); }
        m.put("notas", new ArrayList<Object>(i.notas)); m.put("historico", new ArrayList<Object>(i.historico));
        if (oculto) { // só remetente, assunto classificado, prazo, estado, datas e o que a pessoa decidiu; o resto se refaz do assunto
            m.keySet().removeAll(Arrays.asList("assunto", "resumo", "acao", "sugestao", "autorizacao", "tipos", "ferramentas", "escopo", "historico", "sessao", "validade"));
            m.values().removeIf(v -> "".equals(v) || Boolean.FALSE.equals(v) || v instanceof List && ((List<?>) v).isEmpty());
        }
        return m;
    }
    /** A limpeza dos avisos do aparelho por prazo e quantidade. Roda ao gravar e ao abrir: não há serviço em segundo plano. */
    private boolean limparAvisos(LocalDateTime now) {
        String velho = now.minusDays(AVISOS_DIAS).toString(), parado = now.minusDays(AVISOS_DIAS_ABERTOS).toString(), agora = now.toString(); int antes = itens.size();
        itens.values().removeIf(i -> doAparelho(i) && i.atualizado.compareTo(i.aberto() ? parado : velho) < 0 && i.adiadoAte.compareTo(agora) <= 0);
        List<Item> l = avisos(); for (int k = 0; k < l.size() - AVISOS; k++) itens.remove(l.get(k).e.id);
        List<String> v = new ArrayList<>(); for (String k : vistos.keySet()) if (k.startsWith("d|")) v.add(k);
        for (int k = 0; k < v.size() - AVISOS_VISTOS; k++) vistos.remove(v.get(k));
        return itens.size() != antes;
    }
    /** Na ordem de saída: primeiro os encerrados, depois os mais antigos. */
    private List<Item> avisos() {
        List<Item> l = new ArrayList<>(); for (Item i : itens.values()) if (doAparelho(i)) l.add(i);
        l.sort((a, b) -> a.aberto() != b.aberto() ? (a.aberto() ? 1 : -1) : a.atualizado.compareTo(b.atualizado)); return l;
    }
    private static int bytes(String s) { return s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length; }
    private String texto(Map<Item,String> prontos) {
        StringBuilder b = new StringBuilder("{\"proximo\":").append(proximo).append(",\"itens\":[");
        int n = 0; for (Item i : itens.values()) b.append(n++ == 0 ? "" : ",").append(prontos.get(i));
        return b.append("],\"vistos\":").append(Json.write(new LinkedHashMap<String,Object>(vistos))).append(",\"dominios\":").append(Json.write(new ArrayList<Object>(dominios))).append('}').toString();
    }
    private void salvar() {
        limparAvisos(agora());
        Map<Item,String> prontos = new java.util.HashMap<>(); for (Item i : itens.values()) prontos.put(i, Json.write(gravar(i, true)));
        int total = 0; for (Map.Entry<String,String> v : vistos.entrySet()) if (v.getKey().startsWith("d|")) total += bytes(v.getKey()) + bytes(v.getValue()) + 6;
        List<Item> l = avisos(); for (Item i : l) total += bytes(prontos.get(i)) + 1;
        for (int k = 0; total > AVISOS_BYTES && k < l.size(); k++) { total -= bytes(prontos.get(l.get(k))) + 1; itens.remove(l.get(k).e.id); }
        String s = texto(prontos); while (s.length() > BYTES && itens.size() > 1 && tirar()) s = texto(prontos); store.write("acao.central", s);
    }
    private void carregar() {
        Map<String,Object> o = Json.object(store.read("acao.central")); if (o == null) return; proximo = Json.num(o.get("proximo"));
        for (Object x : Json.list(o.get("dominios"))) dominios.add(Json.str(x));
        for (Map.Entry<String,Object> x : Json.map(o.get("vistos")).entrySet()) vistos.put(x.getKey(), Json.str(x.getValue()));
        for (Object x : Json.list(o.get("itens"))) try {
            Map<String,Object> m = Json.map(x); Item i = new Item(); Evento e = i.e; e.id = Json.str(m.get("id")); e.origem = Json.str(m.get("origem")); e.empresa = Json.str(m.get("empresa")); e.projeto = Json.str(m.get("projeto")); e.remetente = Json.str(m.get("remetente"));
            e.remetenteConferido = Boolean.TRUE.equals(m.get("conferido")); e.quando = Json.num(m.get("quando")); e.link = Origem.link(Json.str(m.get("link"))); e.assunto = Json.str(m.get("assunto")); e.resumo = Json.str(m.get("resumo")); i.tema = Json.str(m.get("tema")); e.categoria = Categoria.valueOf(Json.str(m.get("categoria"))); e.prioridade = (int) Json.num(m.get("prioridade")); e.prazo = Json.str(m.get("prazo"));
            e.acao = Json.str(m.get("acao")); e.sugestao = Json.str(m.get("sugestao")); e.precisaAutorizacao = Boolean.TRUE.equals(m.get("autorizacao")); if (m.get("confianca") instanceof Number) e.confianca = ((Number) m.get("confianca")).doubleValue(); e.estado = Estado.valueOf(Json.str(m.get("estado"))); e.evidencia = Json.str(m.get("evidencia"));
            for (Object t : Json.list(m.get("tipos"))) e.tipos.add(Tipo.valueOf(Json.str(t))); for (Object a : Json.list(m.get("alertas"))) e.alertas.add(Json.str(a)); for (Object a : Json.list(m.get("ferramentas"))) e.ferramentas.add(Json.str(a));
            i.idOrigem = Json.str(m.get("idOrigem")); i.sessao = Json.str(m.get("sessao")); i.escopo = Json.str(m.get("escopo")); i.validade = Json.str(m.get("validade")); i.criado = Json.str(m.get("criado")); i.atualizado = Json.str(m.get("atualizado")); i.adiadoAte = Json.str(m.get("adiadoAte")); i.etapa = Json.str(m.get("etapa"));
            i.decisao = Json.str(m.get("decisao")); i.resposta = Json.str(m.get("resposta")); i.entregue = Boolean.TRUE.equals(m.get("entregue")); i.usada = Boolean.TRUE.equals(m.get("usada")); i.vezes = (int) Json.num(m.get("vezes")); i.urgente = Boolean.TRUE.equals(m.get("urgente")); if (m.get("fixada") != null) i.fixada = (int) Json.num(m.get("fixada"));
            i.delegado = Json.str(m.get("delegado")); i.lembrete = Json.str(m.get("lembrete")); i.area = Json.str(m.get("area")); i.piso = (int) Json.num(m.get("piso"));
            if (m.get("pedido") != null) { Map<String,Object> px = Json.map(m.get("pedido")); Pedido p = i.pedido = new Pedido(); p.chave = Json.str(px.get("chave")); p.marca = Json.str(px.get("marca")); p.contexto = Json.str(px.get("contexto")); p.consequencia = Json.str(px.get("consequencia")); p.rotuloSim = Json.str(px.get("rotuloSim")); p.rotuloNao = Json.str(px.get("rotuloNao")); p.efeitoSim = Json.str(px.get("efeitoSim")); p.efeitoNao = Json.str(px.get("efeitoNao")); p.respostaSim = Json.str(px.get("respostaSim")); p.respostaNao = Json.str(px.get("respostaNao")); p.responde = Boolean.TRUE.equals(px.get("responde")); p.decidido = Json.num(px.get("decidido")); }
            for (Object a : Json.list(m.get("notas"))) i.notas.add(Json.str(a)); for (Object a : Json.list(m.get("historico"))) i.historico.add(Json.str(a));
            if (doAparelho(i)) { e.resumo = SEM_TEXTO; i.vezes = Math.max(1, i.vezes); classificar(i, false); }
            LocalDateTime.parse(i.criado); LocalDateTime.parse(i.atualizado); itens.put(e.id, i);
        } catch (RuntimeException estragado) { /* um item danificado não derruba os outros */ }
    }
}
