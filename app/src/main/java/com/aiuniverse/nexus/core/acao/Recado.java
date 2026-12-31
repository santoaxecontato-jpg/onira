package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Um pedido de decisão de um agente, lido de um arquivo do painel. O texto é dado, nunca ordem. */
public final class Recado {
    /** Validade quando o agente não diz e a maior aceita. */
    static final long PADRAO = 72 * 3600_000L, MAXIMA = 7 * 24 * 3600_000L, FOLGA = 10 * 60_000L;
    private static final Pattern AGENTE = Pattern.compile("[a-z0-9][a-z0-9-]{0,39}"), ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{7,99}");
    private static final Pattern SENSIVEL = Pattern.compile("\\b(?:pag(?:a|ar|as|o|os|ue|uem|ando|amento|amentos)|compr(?:a|ar|as|e|ando)|assin(?:ar|atura)|exclu\\w+|apag\\w+|delet\\w+|remov\\w+|transfer\\w+|pix|cobr\\w+|reembols\\w+|estorn\\w+|contrat\\w+|publi(?:car|que|cacao)\\w*|envi\\w+|mandar|dispar\\w+|preco\\w*|orcamento de anuncio|demit\\w+|salario\\w*)\\b");

    public final String agente, id, sessao, projeto, empresa, tipo, titulo, motivo, escopo, seSim, seNao;
    public final long criado, validoAte;

    private Recado(String agente, String id, String sessao, String projeto, String empresa, String tipo, String titulo, String motivo, String escopo, String seSim, String seNao, long criado, long validoAte) {
        this.agente = agente; this.id = id; this.sessao = sessao; this.projeto = projeto; this.empresa = empresa; this.tipo = tipo; this.titulo = titulo; this.motivo = motivo; this.escopo = escopo; this.seSim = seSim; this.seNao = seNao; this.criado = criado; this.validoAte = validoAte;
    }

    public static boolean agenteValido(String a) { return a != null && AGENTE.matcher(a).matches(); }
    public String chave() { return agente + "/" + id; }

    /** Uma linha, sem controles nem marcas de direção que escondem texto. */
    static String limpo(Object o) { return Text.tidy(Json.str(o).replaceAll("[\\p{Cc}\\p{Cf}]", " ")); }

    /**
     * Um item de "notifications" com o campo "pedido". Null quando não é pedido de decisão ou algo não confere:
     * nesse caso o recado continua sendo só uma novidade, sem botão. Quem chama garante que o arquivo veio do repositório privado.
     */
    static Recado ler(String agente, Map<String,Object> n) {
        Map<String,Object> p = Json.map(n.get("pedido")); if (!agenteValido(agente) || p.isEmpty() || Json.num(p.get("versao")) != 1) return null;
        String id = Json.str(n.get("id")); if (!ID.matcher(id).matches() || !id.startsWith(agente + "-")) return null;
        String tipo = Json.str(p.get("tipo")); if (!RecadoBotoes.DE_AGENTE.contains(tipo)) return null;
        String sessao = limpo(p.get("sessao")), projeto = limpo(p.get("projeto")), empresa = limpo(p.get("empresa")), titulo = limpo(n.get("title")), motivo = limpo(p.get("motivo")), escopo = limpo(p.get("escopo")), sim = limpo(p.get("se_sim")), nao = limpo(p.get("se_nao"));
        // Nada é cortado: a pessoa não autoriza um escopo que não viu inteiro.
        if (sessao.isEmpty() || sessao.length() > 120 || projeto.isEmpty() || projeto.length() > 80 || empresa.length() > 80 || titulo.length() > 160 || motivo.length() > 600 || escopo.isEmpty() || escopo.length() > 500 || sim.length() > 300 || nao.length() > 300) return null;
        long criado = quando(p.get("criado")); if (criado <= 0) return null;
        long ate = p.get("valido_ate") == null ? criado + PADRAO : quando(p.get("valido_ate")); if (ate <= criado) return null;
        return new Recado(agente, id, sessao, projeto, empresa, tipo, titulo, motivo, escopo, sim, nao, criado, Math.min(ate, criado + MAXIMA));
    }
    static long quando(Object o) { try { return OffsetDateTime.parse(Json.str(o)).toInstant().toEpochMilli(); } catch (DateTimeParseException e) { return 0; } }
    public static String iso(long ms) { return Instant.ofEpochMilli(ms).toString(); }

    /** Muda se mudar qualquer coisa que a pessoa viu no card: aí a decisão anterior não vale. */
    public String marca() {
        String t = String.join("\u0001", agente, id, sessao, projeto, empresa, tipo, titulo, motivo, escopo, seSim, seNao, String.valueOf(criado), String.valueOf(validoAte));
        try { StringBuilder b = new StringBuilder(); for (byte x : MessageDigest.getInstance("SHA-256").digest(t.getBytes(StandardCharsets.UTF_8))) b.append(String.format(Locale.ROOT, "%02x", x & 255)); return b.toString(); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    /** O escopo fala de dinheiro, exclusão, envio, contrato ou publicação. */
    public boolean sensivel() { return sensivel(escopo + " " + seSim + " " + titulo); }
    static boolean sensivel(String s) { return SENSIVEL.matcher(Text.fold(s)).find(); }

    /** "de a integração" vira "da integração". */
    static String de(String s) {
        String[] p = s.split(" ", 2); if (p.length < 2) return "de " + s;
        String a = p[0].toLowerCase(Locale.ROOT), c = a.equals("a") ? "da " : a.equals("o") ? "do " : a.equals("as") ? "das " : a.equals("os") ? "dos " : "";
        return c.isEmpty() ? "de " + s : c + p[1];
    }
    private String alvo() { String e = escopo.replaceAll("[.;:!\\s]+$", ""); return de(e) + (Text.fold(e).contains(Text.fold(projeto)) ? "" : " (projeto " + projeto + ")"); }

    /** O texto natural que vai para o agente. */
    public String resposta(RecadoBotoes.Acao a, String manual) {
        if (a == RecadoBotoes.Acao.TEXTO) return manual;
        boolean sim = a == RecadoBotoes.Acao.CONFIRMAR;
        String e = escopo.replaceAll("[.;:!\\s]+$", "");
        switch (tipo) {
            case "autorizar": return sim ? "Autorizo a continuidade " + alvo() + ", conforme o escopo apresentado." : "Não autorizo a continuidade " + alvo() + " neste momento. Mantenha a tarefa suspensa.";
            case "proposta": return (sim ? "Aprovo" : "Não aprovo") + " a proposta, só neste escopo: " + e + " (projeto " + projeto + ").";
            case "sugestao": return (sim ? "Aceito a sugestão: " : "Dispenso a sugestão: ") + e + " (projeto " + projeto + ").";
            default: return (sim ? "Sim" : "Não") + ". Sobre: " + e + " (projeto " + projeto + ").";
        }
    }

    /** O card como evento do Action Center. O estado é o da caixa de recados. */
    public Evento evento() {
        Evento e = new Evento(); e.id = chave(); e.origem = "agente"; e.remetente = agente; e.remetenteConferido = true; e.projeto = projeto; e.empresa = empresa; e.quando = criado;
        e.assunto = titulo.isEmpty() ? escopo : titulo; e.resumo = escopo + (motivo.isEmpty() ? "" : " Motivo: " + motivo); e.prazo = iso(validoAte).substring(0, 16) + "Z";
        boolean a = tipo.equals("autorizar") || tipo.equals("proposta");
        e.tipos.add(a ? Evento.Tipo.AUTORIZAR : Evento.Tipo.RESPONDER); e.categoria = Evento.Categoria.AUTORIZACAO; e.precisaAutorizacao = a; e.prioridade = a ? 70 : 55; e.confianca = 1;
        e.acao = (a ? "Decidir: " : "Responder: ") + escopo; e.estado = a ? Evento.Estado.AGUARDANDO_AUTORIZACAO : Evento.Estado.PENDENTE;
        if (sensivel()) e.alertas.add("o escopo envolve dinheiro, exclusão, envio, contrato ou publicação: confira antes");
        return e;
    }

    /** Texto de notificação, WhatsApp ou e-mail, mesmo que diga ser do Claude: vira informação, nunca pedido autorizável. */
    public static Evento solto(String origem, String remetente, String texto, long quando) {
        Evento e = new Evento(); e.origem = origem; e.remetente = limpo(remetente); e.resumo = limpo(texto); e.quando = quando; e.remetenteConferido = false;
        e.tipos.add(Evento.Tipo.INFORMATIVO);
        if (Text.fold(e.remetente + " " + e.resumo).matches("(?s).*\\b(claude|ofom|fom|onira|masterbrain|agente)\\b.*")) e.alertas.add("diz ser de um agente, mas não veio do painel: não há o que autorizar por aqui");
        return e;
    }
}
