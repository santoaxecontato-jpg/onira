package com.aiuniverse.nexus.core.acao;

import java.util.ArrayList;
import java.util.List;

/** Uma informação recebida de qualquer origem (agente do Claude, WhatsApp, e-mail, agenda, Android, sistema...), já interpretada. */
public final class Evento {
    public enum Tipo { INFORMATIVO, ACOMPANHAR, RESPONDER, AUTORIZAR, ACAO_EXTERNA, OPORTUNIDADE, RISCO, URGENCIA, RESOLVIDO, AGUARDANDO_OUTRO }
    public enum Estado { NOVO, PENDENTE, AGUARDANDO_AUTORIZACAO, EM_EXECUCAO, AGUARDANDO_TERCEIROS, ADIADO, RESOLVIDO, NEGADO, FALHOU, EXPIRADO }
    public enum Categoria { URGENTES, IMPORTANTES, AUTORIZACAO, ATENDIMENTO, ORCAMENTOS, FINANCEIRO, COMPROMISSOS, OPERACIONAIS, OPORTUNIDADES, ACOMPANHAMENTO }

    public String id = "";
    public String origem = "";      // "agente", "whatsapp", "email", "agenda", "android", "painel", "onira"...
    public String empresa = "";     // nunca misture empresas
    public String projeto = "";
    public String remetente = "";
    /** Remetente conferido pela origem (ex.: arquivo do painel no repositório privado), não pelo que o texto diz. */
    public boolean remetenteConferido;
    public long quando;
    /** Endereço exato de onde o aviso nasceu ({@link Origem#link}); nunca lido do texto. */
    public String link = "";
    public String assunto = "";
    public String resumo = "";
    public Sentido sentido;
    public final List<Tipo> tipos = new ArrayList<>();
    public Categoria categoria = Categoria.ACOMPANHAMENTO;
    /** 0 (nada) a 100 (crítico). Muda com o tempo. */
    public int prioridade;
    public String prazo = "";       // AAAA-MM-DD ou AAAA-MM-DDTHH:MM
    public String acao = "";        // o que precisa ser feito, em português
    public final List<String> ferramentas = new ArrayList<>();
    public String sugestao = "";
    public boolean precisaAutorizacao;
    public double confianca;
    public Estado estado = Estado.NOVO;
    /** Prova de que o estado mudou (ex.: "agente confirmou recebimento 05:12"); sem prova, não é RESOLVIDO. */
    public String evidencia = "";
    public final List<String> alertas = new ArrayList<>(); // link suspeito, remetente não conferido...
}
