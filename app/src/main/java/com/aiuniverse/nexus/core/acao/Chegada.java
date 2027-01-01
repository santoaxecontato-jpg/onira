package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** Os avisos do painel (dashboard.json e novidades/*.json do repositório privado) entrando na Central.
 *  O remetente vale como conferido porque o arquivo veio do repositório privado, nunca pelo que o texto diz.
 *  Aviso que é resumo de e-mail leva palavras de terceiro: entra como e-mail, sem conferência. */
public final class Chegada {
    private Chegada() {}

    /** @param painel o painel já juntado ({"notifications":[{id, source, title, text, canal?}]}).
     *  @return quantos cards ou registros novos apareceram. A Central não repete o mesmo aviso. */
    public static int painel(Central central, String painel) {
        Map<String,Object> o = Json.object(painel); if (o == null) return 0;
        int antes = central.todos().size(), novos = 0;
        for (Object x : Json.list(o.get("notifications"))) {
            Map<String,Object> n = Json.map(x); String id = texto(n, "id"), titulo = texto(n, "title"), corpo = texto(n, "text"), de = texto(n, "source");
            if (id.isEmpty() || titulo.isEmpty() && corpo.isEmpty()) continue;
            if (!texto(n, "recado").isEmpty()) continue; // o pedido estruturado já tem o card dele (Respostas)
            boolean agente = "agente".equals(texto(n, "canal")), correio = Text.key(de).matches(".*\\b(?:gmail|e ?mails?|outlook)\\b.*");
            Central.Recebido r = new Central.Recebido(correio ? "email" : agente ? "agente" : "painel", de, titulo.isEmpty() ? corpo : corpo.isEmpty() ? titulo : titulo + (titulo.matches(".*[.!?…:]$") ? " " : ". ") + corpo);
            r.idOrigem = id; r.remetenteConferido = !correio; r.link = texto(n, "link");
            r.empresa = texto(n, "empresa", "company"); r.projeto = texto(n, "projeto", "project"); r.sessao = texto(n, "sessao", "session"); r.escopo = texto(n, "escopo", "scope"); r.validade = texto(n, "validade");
            String prazo = texto(n, "prazo"); if (prazo.matches("\\d{4}-\\d\\d-\\d\\d(?:T\\d\\d:\\d\\d)?")) r.prazo = prazo;
            r.quando = quando(texto(n, "at", "time", "date"));
            // Pedido com data própria vale 72 horas a partir dela, não a partir de quando o tablet leu.
            if (r.quando > 0 && r.validade.isEmpty()) r.validade = LocalDateTime.ofInstant(Instant.ofEpochMilli(r.quando), ZoneId.systemDefault()).plusHours(72).withNano(0).toString();
            Central.Item i = central.receber(r); if (i != null && central.todos().size() > antes + novos) novos++;
        }
        return novos;
    }
    private static String texto(Map<String,Object> m, String... chaves) { for (String k : chaves) { String v = Json.str(m.get(k)).trim(); if (!v.isEmpty()) return v; } return ""; }
    private static long quando(String s) {
        try {
            if (s.matches("\\d{12,14}")) return Long.parseLong(s);
            if (s.length() < 16) return 0;
            if (s.matches(".*(?:Z|[+-]\\d\\d:\\d\\d)$")) return OffsetDateTime.parse(s).toInstant().toEpochMilli();
            return LocalDateTime.parse(s.replace(' ', 'T')).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (DateTimeParseException | NumberFormatException e) { return 0; }
    }
}
