package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A porta do Action Center: leva a decisão ao agente (repositório das respostas) ou à missão do PC (ponte pareada) e abre
 * atalhos oficiais. Sem Android: quem chama dá a rede, o cofre e o aparelho. {@link #receber} e {@link #ciclo} são da thread
 * do Feed; a decisão fica guardada na Central, então tocar num botão só pede um novo ciclo e nada se perde se o app fechar.
 */
public final class Respostas implements AcoesFala.Porta {
    public interface Guarda { String ler(); void gravar(String s); }
    /** O que a pessoa digitou nos Ajustes. A chave vem do cofre e só vai no cabeçalho do pedido ao GitHub. */
    public interface Ajustes { String repo(); String chave(); }
    public interface Ponte { boolean pareado(); String chamar(Map<String,Object> corpo) throws IOException; }
    public interface Aparelho { boolean pagina(String url); boolean calendario(String titulo, long inicio);
        /** Abre onde o aviso nasceu. {@code exata}: só a conversa, o e-mail ou a página daquele aviso; senão, também o aplicativo. Devolve o que abriu, ou vazio. */
        default String origem(Central.Item item, boolean exata) { return ""; } }

    public static final String FALTA = "falta ligar a caixa de respostas em Ajustes", SUGERIDO = "santoaxecontato-jpg/onira-respostas";
    private static final String RECEBEU = "o agente confirmou o recebimento", PC = "pc/";

    private final Central central; private final Guarda guarda; private final Ajustes ajustes; private final RecadoGitHub.Rede rede; private final Ponte ponte; private final Aparelho aparelho;
    private final AtalhoRegistro atalhos; private final Runnable acordar; private final RecadoCaixa caixa;
    private volatile String aviso = "", avisoPc = "";

    public Respostas(Central central, Guarda guarda, Ajustes ajustes, RecadoGitHub.Rede rede, Ponte ponte, Aparelho aparelho, AtalhoRegistro atalhos, Runnable acordar) {
        this.central = central; this.guarda = guarda; this.ajustes = ajustes; this.rede = rede; this.ponte = ponte; this.aparelho = aparelho; this.atalhos = atalhos; this.acordar = acordar; this.caixa = RecadoCaixa.carregar(guarda.ler());
    }

    /** "dono/nome", e nunca o repositório do aplicativo (público ou de versões). */
    public static boolean repoValido(String r) {
        return r != null && r.matches("[A-Za-z0-9-]{1,39}/[A-Za-z0-9._-]{1,100}") && !r.matches(".*/\\.{1,2}") && !r.toLowerCase(Locale.ROOT).matches("santoaxecontato-jpg/(?:onira|nexus-android)(?:\\.git)?");
    }
    /** Vazio quando serve; senão o motivo. A frase nunca repete a chave. */
    public static String chaveRecusada(String k) {
        if (k.startsWith("ghp_") || k.startsWith("gho_")) return "Essa é uma chave clássica, que alcança todos os seus repositórios. Crie uma \"fine-grained\", só para o repositório das respostas.";
        return k.matches("github_pat_[A-Za-z0-9_]{20,250}") ? "" : "Isso não parece uma chave \"fine-grained\" do GitHub: ela começa com github_pat_.";
    }
    public boolean configurado() { return repoValido(ajustes.repo()) && !ajustes.chave().isEmpty(); }

    /* ---------------- chegada ---------------- */
    /**
     * Um novidades/&lt;agente&gt;.json que o aplicativo acabou de baixar do repositório privado. Devolve as chaves "agente/id"
     * que são pedidos de decisão: esses não viram card pela leitura do texto.
     */
    public synchronized Set<String> receber(String arquivo, String conteudo, long agora) {
        caixa.receber(arquivo, conteudo, agora); Set<String> chaves = new HashSet<>();
        String agente = arquivo.replaceFirst("^novidades/", "").replaceFirst("\\.json$", "");
        for (RecadoCaixa.Item i : caixa.itens()) {
            Recado r = i.recado; if (!r.agente.equals(agente)) continue;
            if (i.fase == RecadoCaixa.Fase.RETIRADO) { central.pedidoEncerrado(r.chave(), "o agente retirou o pedido"); continue; }
            chaves.add(r.chave()); if (i.fase == RecadoCaixa.Fase.ABERTO) central.pedido(card(r), r.evento(), r.sessao, r.escopo, local(r.validoAte));
        }
        guarda.gravar(caixa.salvar()); return chaves;
    }
    private static Central.Pedido card(Recado r) {
        Central.Pedido p = new Central.Pedido(); p.chave = r.chave(); p.marca = r.marca(); p.contexto = r.motivo; p.responde = true;
        p.consequencia = (r.seSim.isEmpty() ? "" : "Se sim: " + r.seSim + " ") + (r.seNao.isEmpty() ? "" : "Se não: " + r.seNao);
        p.consequencia = p.consequencia.trim();
        List<RecadoBotoes.Botao> b = RecadoBotoes.de(r); p.rotuloSim = b.get(0).rotulo; p.efeitoSim = b.get(0).efeito; p.rotuloNao = b.get(1).rotulo; p.efeitoNao = b.get(1).efeito;
        p.respostaSim = r.resposta(RecadoBotoes.Acao.CONFIRMAR, ""); p.respostaNao = r.resposta(RecadoBotoes.Acao.NEGAR, ""); return p;
    }
    private static String local(long ms) { return LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault()).withNano(0).toString(); }

    /* ---------------- ciclo ---------------- */
    /** Missões do PC, respostas que faltam gravar e recibos. Sem configuração ou sem rede, tudo continua pendente. */
    public synchronized void ciclo(long agora) {
        try { if (ponte.pareado()) computador(agora); } catch (IOException | RuntimeException e) { avisoPc = "o computador não respondeu"; }
        if (!configurado()) { aviso = ""; return; }
        for (Central.Item i : central.pedidosAEntregar()) {
            RecadoCaixa.Item c = caixa.item(i.pedido.chave); if (c == null || c.fase != RecadoCaixa.Fase.ABERTO) continue;
            RecadoBotoes.Acao a = i.decisao.equals("confirmado") ? RecadoBotoes.Acao.CONFIRMAR : i.decisao.equals("negado") ? RecadoBotoes.Acao.NEGAR : RecadoBotoes.Acao.TEXTO;
            caixa.decidir(i.pedido.chave, i.pedido.marca, a, i.resposta, i.pedido.decidido); // recusa (venceu, mudou) não grava nada
        }
        for (RecadoCaixa.Item c : caixa.itens()) if (c.fase == RecadoCaixa.Fase.DECIDIDO) { Central.Item i = central.pedido(c.recado.chave()); if (i == null || Central.desistiu(i)) caixa.desistir(c.recado.chave()); }
        try { aviso = new RecadoGitHub(rede, ajustes.repo(), "main", ajustes.chave()).sincronizar(caixa, agora); }
        catch (RuntimeException e) { aviso = "Não consegui falar com o GitHub"; }
        for (RecadoCaixa.Item c : caixa.itens()) recibo(c);
        guarda.gravar(caixa.salvar());
    }
    /** O que o recibo mudou aparece no card. Entregue não é feito; só "concluido" resolve. */
    private void recibo(RecadoCaixa.Item c) {
        if (c.fase != RecadoCaixa.Fase.ENTREGUE && c.fase != RecadoCaixa.Fase.CONCLUIDO && c.fase != RecadoCaixa.Fase.RECUSADO_PELO_AGENTE) return;
        Central.Item i = central.pedido(c.recado.chave()); if (i == null || i.decisao.isEmpty()) return;
        central.entregue(i.e.id, i.sessao, RECEBEU);
        if (c.fase == RecadoCaixa.Fase.CONCLUIDO) central.transicionar(i.e.id, Evento.Estado.RESOLVIDO, Central.Prova.SISTEMA, "o agente informou que concluiu");
        else if (c.fase == RecadoCaixa.Fase.RECUSADO_PELO_AGENTE && i.e.estado != Evento.Estado.FALHOU) central.transicionar(i.e.id, Evento.Estado.FALHOU, Central.Prova.SISTEMA, c.situacao());
    }
    private void computador(long agora) throws IOException {
        String resumo = ponte.chamar(java.util.Collections.singletonMap("op", "summary")); Map<String,Object> o = resumo == null ? null : Json.object(resumo);
        if (o == null || !Boolean.TRUE.equals(o.get("ok"))) { avisoPc = "o computador não respondeu"; return; }
        avisoPc = ""; Set<String> vivos = new HashSet<>();
        for (RecadoPonte.Pedido x : RecadoPonte.pedidos(resumo)) {
            if (x.pergunta) continue; // pergunta aberta se responde na tela de Missões
            Central.Pedido p = new Central.Pedido(); p.chave = PC + x.missao + "/" + x.item; p.marca = x.texto; p.rotuloSim = "Permitir no PC"; p.rotuloNao = "Não permitir";
            p.efeitoSim = "Diz ao Claude no seu computador que pode fazer isto, uma vez."; p.efeitoNao = "Diz ao Claude no seu computador para não fazer.";
            p.respostaSim = "Permitido."; p.respostaNao = "Não permitido."; vivos.add(p.chave);
            central.pedido(p, x.evento(), "pc:" + x.missao, x.texto, local(agora + Recado.PADRAO));
        }
        for (Central.Item i : central.todos()) if (i.pedido != null && i.pedido.chave.startsWith(PC) && !vivos.contains(i.pedido.chave)) central.pedidoEncerrado(i.pedido.chave, "o computador já não está esperando");
        for (Central.Item i : central.pedidosAEntregar()) {
            if (!i.pedido.chave.startsWith(PC) || !vivos.contains(i.pedido.chave) || vencido(i, agora) || !i.decisao.matches("confirmado|negado")) continue;
            String[] c = i.pedido.chave.split("/", 3); Map<String,Object> corpo = new java.util.LinkedHashMap<>();
            corpo.put("op", "answer"); corpo.put("mission", c[1]); corpo.put("item", c[2]); corpo.put("allow", i.decisao.equals("confirmado"));
            String volta = ponte.chamar(corpo), s = RecadoPonte.situacao(volta);
            if (s.equals("O computador recebeu a resposta.")) central.entregue(i.e.id, i.sessao, s); else avisoPc = s.replaceAll("[.]$", "");
        }
    }
    private boolean vencido(Central.Item i, long agora) { try { return !LocalDateTime.parse(central.venceEm(i)).isAfter(LocalDateTime.ofInstant(Instant.ofEpochMilli(agora), ZoneId.systemDefault())); } catch (DateTimeParseException e) { return true; } }

    /* ---------------- porta ---------------- */
    /** Sempre pendente na hora: a entrega só vale com o recibo, que chega num ciclo depois. */
    @Override public boolean entregar(Central.Decisao d) { acordar.run(); return false; }
    @Override public String motivo(Central.Item i) {
        if (i.pedido != null && i.pedido.chave.startsWith(PC)) return !ponte.pareado() ? "o computador não está pareado" : avisoPc;
        if (!configurado()) return FALTA;
        if (i.pedido == null) return "este aviso não veio como pedido de decisão; responda na conversa do agente";
        return aviso.replaceAll("[.]$", "");
    }

    /** Primeiro o lugar exato; sem ele, a página oficial do assunto; por último, o aplicativo de onde veio. */
    @Override public String origem(Central.Item i) {
        String foi = aparelho.origem(i, true); if (!foi.isEmpty()) return foi; String no = abrir(i, "abrir_origem"); if (no.isEmpty()) return "Abri a página oficial. Nada foi marcado como resolvido.";
        return aparelho.origem(i, false);
    }
    /** Vazio quando abriu; senão o caminho. Abrir não paga, não compra e não resolve. O endereço nunca vem do aviso. */
    @Override public String abrir(Central.Item i, String acao) {
        if (acao.equals("registrar_compromisso")) return aparelho.calendario(Central.titulo(i), inicio(i.e.prazo)) ? "" : "O Android não abriu o calendário.";
        String texto = i.e.remetente + " " + i.e.assunto + " " + i.e.resumo, tipo = tipo(i, acao, Text.fold(texto));
        AtalhoRegistro.Plano p = tipo == null ? null : atalhos.plano(tipo, texto);
        if (p == null) return "Não tenho página oficial para isto; abra pelo aplicativo de origem.";
        if (p.atalho.url.isEmpty()) return "Caminho: " + p.atalho.caminho + ". " + p.atalho.passos;
        if (!atalhos.permitido(p.atalho.url)) return "Esse endereço não está na lista conferida; não abri.";
        return aparelho.pagina(p.atalho.url) ? "" : "O tablet não abriu a página.";
    }
    private static String tipo(Central.Item i, String acao, String texto) {
        if (i.tema.equals(Central.AUTORIZACAO)) return null;
        if (acao.equals("abrir_renovacao") || texto.matches("(?s).*\\bdominio\\b.*")) return "dominio";
        if (acao.equals("abrir_cobranca") || i.tema.equals(Central.FINANCEIRO)) return "boleto";
        if (acao.equals("preparar_orcamento") || i.tema.equals(Central.ORCAMENTO)) return "orcamento";
        if (i.tema.equals(Central.RECLAMACAO)) return "reclamacao";
        if (i.tema.equals(Central.COMPROMISSO)) return "reuniao";
        return texto.matches("(?s).*\\bpedido\\b.*") ? "pedido" : null;
    }
    /** Milissegundos do prazo; 0 quando não há data. */
    private static long inicio(String prazo) {
        try { if (prazo.length() >= 10) return (prazo.length() >= 16 ? LocalDateTime.parse(prazo.substring(0, 16)) : java.time.LocalDate.parse(prazo.substring(0, 10)).atTime(9, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }
        catch (DateTimeParseException e) { return 0; }
        return 0;
    }
}
