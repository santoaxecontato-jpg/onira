package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.acao.Evento.Estado;
import com.aiuniverse.nexus.core.acao.Evento.Tipo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/** A ponte entre a Central e a tela "Ações recomendadas" (docs/acao/TELA.md). É aqui que a decisão vinda da tela é conferida:
 *  a tela ajuda, mas não é a trava. Nada é pago nem enviado a cliente; abrir não é concluir. */
public final class Tela {
    /** O que aconteceu com uma decisão: vira a mensagem "acao_retorno". */
    public static final class Retorno {
        public final String id, texto; public final boolean ok;
        Retorno(String id, boolean ok, String texto) { this.id = id; this.ok = ok; this.texto = texto; }
        public String json() { Map<String,Object> m = new LinkedHashMap<>(); m.put("id", id); m.put("ok", ok); m.put("texto", texto); return Json.write(m); }
    }
    private static final String PENDENTE = " A resposta ainda está pendente de entrega.";
    private final Central central; private final Supplier<LocalDateTime> relogio; private final AcoesFala.Porta porta;
    private final Set<String> feitas = new LinkedHashSet<>();

    /** @param porta quem entrega ao agente e abre caminhos; nula enquanto não existir (a entrega fica pendente). */
    public Tela(Central central, Supplier<LocalDateTime> relogio, AcoesFala.Porta porta) { this.central = central; this.relogio = relogio; this.porta = porta; }

    /** A lista inteira, no formato da mensagem "acoes". */
    public synchronized String lista() {
        central.atualizar(); List<Object> l = new ArrayList<>(); for (Central.Item i : central.todos()) l.add(item(i));
        Map<String,Object> o = new LinkedHashMap<>(); o.put("itens", l); return Json.write(o);
    }
    /** Muda sempre que o que está sendo decidido muda. */
    static String revisao(Central.Item i) { return Integer.toHexString(Objects.hash(i.tema, i.escopo, i.e.resumo, i.e.prazo, i.validade, i.sessao, i.e.remetente, i.e.remetenteConferido, i.e.alertas, i.pedido == null ? "" : i.pedido.marca)); }

    private Map<String,Object> item(Central.Item i) {
        Evento e = i.e; Map<String,Object> m = new LinkedHashMap<>(); boolean autorizacao = i.tema.equals(Central.AUTORIZACAO);
        m.put("id", e.id); m.put("origem", e.origem); m.put("empresa", e.empresa); m.put("projeto", e.projeto); m.put("remetente", e.remetente); m.put("remetenteConferido", e.remetenteConferido); m.put("quando", e.quando);
        m.put("assunto", !e.assunto.isEmpty() ? e.assunto : i.tema.equals(Central.INFO) ? "" : Central.titulo(i)); m.put("resumo", e.resumo);
        List<Object> tipos = new ArrayList<>(); for (Tipo t : e.tipos) tipos.add(t.name()); m.put("tipos", tipos);
        m.put("categoria", e.categoria.name()); m.put("prioridade", e.prioridade); m.put("prazo", e.prazo); m.put("acao", e.acao); m.put("ferramentas", new ArrayList<Object>(e.ferramentas)); m.put("sugestao", e.sugestao);
        m.put("precisaAutorizacao", e.precisaAutorizacao); m.put("confianca", e.confianca); m.put("estado", e.estado.name()); m.put("evidencia", e.evidencia); m.put("alertas", new ArrayList<Object>(e.alertas));
        m.put("revisao", revisao(i)); m.put("abreOrigem", porta != null);
        if (i.aberto() && !i.tema.equals(Central.INFO) && i.decisao.isEmpty()) {
            Map<String,Object> b = new LinkedHashMap<>(); botao(b, "confirmar", i, true); botao(b, "negar", i, false);
            if (autorizacao && e.remetenteConferido && !Seguranca.suspeito(e.alertas) && (i.pedido == null || i.pedido.responde)) b.put("responder", true);
            m.put("botoes", b);
        }
        if (autorizacao) {
            Map<String,Object> r = new LinkedHashMap<>(); r.put("sessao", i.sessao); r.put("pedido", i.escopo); r.put("contexto", i.pedido == null || i.pedido.contexto.isEmpty() ? e.assunto : i.pedido.contexto);
            r.put("consequencia", i.pedido == null || i.pedido.consequencia.isEmpty() ? "Autorizando, o agente continua só neste escopo. Negando, a tarefa fica suspensa." : i.pedido.consequencia); r.put("validade", central.venceEm(i)); m.put("recado", r);
            String porque = porta == null || i.entregue || !i.aberto() && i.decisao.isEmpty() ? "" : porta.motivo(i);
            if (!i.decisao.isEmpty()) { Map<String,Object> x = new LinkedHashMap<>(); x.put("situacao", i.entregue ? "recebida" : "pendente"); x.put("quando", i.atualizado); x.put("texto", i.resposta); if (!porque.isEmpty()) x.put("motivo", porque); m.put("entrega", x); }
            else if (!porque.isEmpty()) m.put("aviso", "Pendente de entrega: " + porque);
        }
        if (!i.notas.isEmpty()) m.put("anotacao", i.notas.get(i.notas.size() - 1));
        if (!i.delegado.isEmpty()) m.put("delegado", i.delegado);
        if (!i.lembrete.isEmpty()) m.put("lembrete", i.lembrete);
        if (!i.adiadoAte.isEmpty()) m.put("adiadoAte", i.adiadoAte);
        return m;
    }
    private void botao(Map<String,Object> b, String k, Central.Item i, boolean sim) {
        String rotulo = Central.botao(i, sim); if (rotulo.isEmpty()) return;
        Map<String,Object> o = new LinkedHashMap<>(); o.put("rotulo", rotulo); o.put("efeito", central.efeito(i.e.id, sim)); b.put(k, o);
    }

    /** A decisão da tela ("acao_decidir"). Depois dela, quem chama manda a lista nova e este retorno. */
    public synchronized Retorno decidir(String id, String decisao, String texto, String revisao) {
        String d = decisao == null ? "" : decisao, t = texto == null ? "" : texto.trim(); if (t.length() > 1000) t = t.substring(0, 1000);
        central.atualizar(); Central.Item i = id == null ? null : central.item(id);
        if (i == null) return nao(id == null ? "" : id, "Não achei essa pendência; ela pode ter saído da lista.");
        if (!revisao(i).equals(revisao)) return nao(id, "Esse pedido mudou. Confira de novo antes de decidir.");
        if (d.equals("abrir_origem") && porta != null) { String foi = porta.origem(i); if (!foi.isEmpty()) return sim(id, foi); }
        if (d.equals("abrir_origem")) { String no = abrir(i, "abrir_origem"); return no.isEmpty() ? sim(id, "Abri a página oficial. Nada foi marcado como resolvido.") : nao(id, no); }
        if (d.equals("anotacao")) return central.anotar(id, t) ? sim(id, "Anotação guardada.") : nao(id, "Escreva a anotação.");
        if (d.equals("reenviar")) return reenviar(i);
        // A mesma decisão sobre o mesmo pedido não roda duas vezes (toque repetido, mensagem repetida).
        String chave = d.matches("confirmar|negar|responder|resolvido|cancelar") ? id + "|" + revisao + "|" + d : "";
        if (feitas.contains(chave)) return nao(id, "Isso já foi feito.");
        if (!i.aberto()) return nao(id, "Essa pendência já está " + Central.nome(i.e.estado) + "; não fiz nada.");
        Retorno r = aplicar(i, d, t);
        if (r.ok && !chave.isEmpty()) { feitas.add(chave); while (feitas.size() > 200) feitas.remove(feitas.iterator().next()); }
        return r;
    }
    private Retorno aplicar(Central.Item i, String d, String t) {
        String id = i.e.id; boolean autorizacao = i.tema.equals(Central.AUTORIZACAO);
        switch (d) {
            case "confirmar": case "negar": {
                boolean s = d.equals("confirmar");
                if (s && autorizacao && vencido(i)) return nao(id, "O prazo desta autorização passou. É preciso um pedido novo.");
                if (Central.botao(i, s).isEmpty()) return nao(id, "Não há o que confirmar aqui.");
                Central.Decisao x = s ? central.confirmar(id) : central.negar(id); if (!x.aceita) return nao(id, x.motivo);
                if (autorizacao) return sim(id, (s ? "Autorizado, só no escopo pedido." : "Negado.") + entrega(x));
                if (!s) return sim(id, "Dispensado. Não enviei nada.");
                if (x.acao.equals("preparar_resposta")) return sim(id, "Rascunho: \"" + x.texto + "\" Não enviei nada.");
                String no = abrir(i, x.acao);
                String depois = x.acao.equals("abrir_cobranca") ? " Abrir não é pagar: continua pendente." : x.acao.equals("preparar_orcamento") ? " Nada foi enviado." : " Continua pendente até haver prova de que terminou.";
                return sim(id, (no.isEmpty() ? "Abri o caminho." : no) + depois);
            }
            case "responder": {
                if (vencido(i)) return nao(id, "O prazo deste pedido passou. É preciso um pedido novo.");
                Central.Decisao x = central.responder(id, t); return x.aceita ? sim(id, "Resposta registrada. Ela não vale como autorização." + entrega(x)) : nao(id, x.motivo);
            }
            case "adiar": case "lembrete": {
                LocalDateTime q; try { q = LocalDateTime.parse(t); } catch (DateTimeParseException e) { return nao(id, "Não entendi o horário."); }
                if (!q.isAfter(relogio.get())) return nao(id, "Escolha um horário no futuro.");
                if (d.equals("adiar")) return central.adiar(id, q) ? sim(id, "Adiado até " + Central.dia(q.toString()) + ".") : nao(id, "Não consegui adiar.");
                return central.lembrar(id, q) ? sim(id, "Lembrete anotado no card para " + Central.dia(q.toString()) + ". Ele ainda não toca alarme.") : nao(id, "Não consegui anotar o lembrete.");
            }
            case "prioridade": return t.matches("90|70|45|15") && central.alterarPrioridade(id, Integer.parseInt(t)) ? sim(id, "Prioridade mudada.") : nao(id, "Prioridade inválida.");
            case "delegar": return central.delegar(id, t) ? sim(id, "Registrei quem cuida. Não enviei nada.") : nao(id, "Diga para quem delegar.");
            case "resolvido": return central.resolver(id) ? sim(id, "Marcado por você como resolvido.") : nao(id, "Não consegui marcar.");
            case "cancelar": {
                boolean respondeu = (autorizacao || i.pedido != null) && !i.decisao.isEmpty();
                if (respondeu && i.entregue) return nao(id, "O agente já recebeu a sua resposta; cancelar não a desfaz.");
                return central.cancelar(id) ? sim(id, respondeu ? "Card cancelado. Se a sua resposta já saiu para o agente, isso não a desfaz." : "Ação cancelada. Nada foi respondido nem executado.") : nao(id, "Não consegui cancelar.");
            }
            default: return nao(id, "Decisão desconhecida.");
        }
    }
    private boolean vencido(Central.Item i) {
        LocalDateTime agora = relogio.get(); String p = i.e.prazo;
        try { if (p.length() >= 16 && !LocalDateTime.parse(p.substring(0, 16)).isAfter(agora) || p.length() == 10 && LocalDate.parse(p).isBefore(agora.toLocalDate())) return true; } catch (DateTimeParseException e) { return true; }
        return i.e.estado == Estado.EXPIRADO || !LocalDateTime.parse(central.venceEm(i)).isAfter(agora);
    }
    private String entrega(Central.Decisao x) {
        if (porta == null) return PENDENTE;
        try {
            if (porta.entregar(x) && central.entregue(x.evento, x.sessao, "o agente confirmou o recebimento")) return " O agente confirmou o recebimento.";
            Central.Item i = central.item(x.evento); String porque = i == null ? "" : porta.motivo(i); return porque.isEmpty() ? PENDENTE : " Pendente de entrega: " + porque + ".";
        }
        catch (RuntimeException e) { return PENDENTE; }
    }
    /** Repete a entrega da mesma resposta (mesmo idResposta); nunca cria autorização nova. */
    private Retorno reenviar(Central.Item i) {
        for (Central.Decisao x : central.paraEntregar()) if (x.evento.equals(i.e.id)) { String s = entrega(x); return s.equals(" O agente confirmou o recebimento.") ? sim(i.e.id, s.trim()) : nao(i.e.id, s.trim()); }
        return nao(i.e.id, "Não há resposta esperando entrega.");
    }
    private String abrir(Central.Item i, String acao) { return porta == null ? "Ainda não sei abrir isso daqui; abra pelo aplicativo de origem." : porta.abrir(i, acao); }
    private static Retorno sim(String id, String texto) { return new Retorno(id, true, texto); }
    private static Retorno nao(String id, String texto) { return new Retorno(id, false, texto); }
}
