package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** O caminho que já existe e é direto: aprovações das missões do Claude no PC, pela ponte pareada (docs/CONEXAO.md). */
public final class RecadoPonte {
    private RecadoPonte() {}
    public static final class Pedido {
        public final String missao, item, projeto, texto; public final boolean pergunta;
        Pedido(String missao, String item, String projeto, String texto, boolean pergunta) { this.missao = missao; this.item = item; this.projeto = projeto; this.texto = texto; this.pergunta = pergunta; }
        public Evento evento() {
            Evento e = new Evento(); e.id = "pc/" + missao + "/" + item; e.origem = "agente"; e.remetente = "Claude no PC"; e.remetenteConferido = true; e.projeto = projeto; e.assunto = pergunta ? "Claude tem uma pergunta" : "Claude pede autorização"; e.resumo = texto;
            e.tipos.add(pergunta ? Evento.Tipo.RESPONDER : Evento.Tipo.AUTORIZAR); e.categoria = Evento.Categoria.AUTORIZACAO; e.precisaAutorizacao = !pergunta; e.prioridade = 75; e.confianca = 1; e.estado = Evento.Estado.AGUARDANDO_AUTORIZACAO; return e;
        }
        /** Corpo de /claude para este item exato. Pergunta aberta se responde na tela de Missões. */
        public Map<String,Object> resposta(boolean permitir) {
            if (pergunta) throw new IllegalStateException("pergunta se responde na missão");
            Map<String,Object> m = new LinkedHashMap<>(); m.put("op", "answer"); m.put("mission", missao); m.put("item", item); m.put("allow", permitir); return m;
        }
    }
    /** As missões do resumo da ponte (op "summary"). */
    public static List<Pedido> pedidos(String resumo) {
        List<Pedido> l = new ArrayList<>(); Map<String,Object> o = Json.object(resumo); if (o == null) return l;
        for (Object x : Json.list(o.get("missions"))) { Map<String,Object> m = Json.map(x); if (!"waiting".equals(Json.str(m.get("status")))) continue;
            for (Object y : Json.list(m.get("pending"))) { Map<String,Object> p = Json.map(y); String mi = Json.str(m.get("id")), it = Json.str(p.get("id")); if (mi.isEmpty() || it.isEmpty()) continue;
                l.add(new Pedido(mi, it, Recado.limpo(m.get("project")), Recado.limpo(p.get("text")), !Json.list(p.get("questions")).isEmpty())); } }
        return l;
    }
    /** A volta do /claude: só "ok" é entrega. */
    public static String situacao(String volta) {
        Map<String,Object> o = volta == null ? null : Json.object(volta);
        if (o == null) return "Resposta pendente de entrega: o computador não confirmou.";
        return Boolean.TRUE.equals(o.get("ok")) ? "O computador recebeu a resposta." : "Não entregue: " + Recado.limpo(o.get("error"));
    }
}
