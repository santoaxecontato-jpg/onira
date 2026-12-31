package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Text;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A Pix notification. Only a clear sentence of a finished Pix counts, and only direction, value and name leave this class. */
final class Aviso {
    boolean in; long value; String name = "";
    private static final Pattern NO = Pattern.compile("\\?|agendad|agendamento|cobranca|codigo|senha|token|ganhe|promoc|oferta|emprestimo|limite|parcel|convite|pendente|aguard|em analise|nao foi|nao conclu|nao efetu|falh|recus|cancelad|devolv|estorn|solicit|aprove|autorize|confirme|pague|para pagar|a pagar|vence|boleto|fatura|qr ?code|copia e cola|clique|toque para pagar|cashback|sorteio|premio|concorra|cadastre|chave pix");
    private static final String VALUE = "r\\$ ?(\\d{1,3}(?:\\.\\d{3})*(?:,\\d{2})|\\d+,\\d{2}|\\d{1,3}(?:\\.\\d{3})+(?![\\d,.]\\d)|\\d+(?![\\d,.]\\d)(?!\\d))";
    private static final Pattern IN = Pattern.compile("(?:voce )?recebeu (?:um |uma )?(?:pix|transferencia)|(?:pix|transferencia) recebid[oa]|recebeu uma transferencia|(?:voce )?recebeu r\\$ ?[\\d.,]+ (?:via|por|pelo|em|no) pix|(?:pix|transferencia) (?:no valor )?de " + VALUE + " (?:foi )?recebid[oa]|(?:te )?(?:enviou|mandou|fez) (?:um )?pix (?:de r\\$ ?[\\d.,]+ )?(?:para|pra) voce|te (?:enviou|mandou|fez) (?:um )?pix|pix (?:de " + VALUE + " )?recebido"),
        OUT = Pattern.compile("voce (?:enviou|fez|mandou|pagou) (?:um |uma )?(?:pix|transferencia)|voce (?:transferiu|enviou|pagou) r\\$ ?[\\d.,]+|(?:pix|transferencia) no valor de " + VALUE + " (?:foi )?(?:enviad[oa]|realizad[oa]|efetuad[oa]|feit[oa])|(?:pix|transferencia) (?:de " + VALUE + " )?(?:enviad[oa]|realizad[oa]|efetuad[oa]|feit[oa])|(?:pix|transferencia) (?:foi )?(?:enviad[oa]|realizad[oa]|efetuad[oa])|pagamento (?:via |por |com )?pix (?:realizado|efetuado|concluido)|pix (?:pago|concluido)");

    /** Null when it is not clearly one finished Pix. */
    static Aviso read(String title, String text) {
        String all = Text.tidy((title == null ? "" : title) + ". " + (text == null ? "" : text)); if (all.length() > 600) return null; String f = Text.fold(all);
        if (!f.contains("pix") && !f.contains("transferencia") && !f.contains("transferiu")) return null; if (NO.matcher(f).find()) return null;
        boolean out = OUT.matcher(f).find(), in = IN.matcher(f).find(); if (in == out) return null;
        Matcher v = Pattern.compile(VALUE).matcher(f); if (!v.find()) return null; Long c = Valor.cents(v.group(1)); if (c == null || c <= 0) return null;
        // A second, different value would be a balance or a list: not sure which one moved.
        while (v.find()) if (!c.equals(Valor.cents(v.group(1))) && !f.substring(Math.max(0, v.start() - 30), v.start()).contains("saldo")) return null;
        Aviso a = new Aviso(); a.in = in; a.value = c; a.name = name(all, f, in); return a;
    }
    private static String name(String all, String f, boolean in) {
        String end = "(?=[.,;!\\n]| - | em | as | no dia | hoje| via | por | com | no valor| de r\\$| e ja | ja esta|$)";
        Pattern[] p = in ? new Pattern[]{Pattern.compile("(?:^|[.!:] )([a-z][a-z' ]{1,50}?) (?:te )?(?:enviou|mandou|fez) (?:um )?(?:pix|r\\$)"), Pattern.compile("(?:\\bde|\\bpor) (?!r\\$)([a-z][a-z' ]{1,50}?)" + end)}
                : new Pattern[]{Pattern.compile("(?:\\bpara|\\bpra|\\ba favor de|\\bdestino:?) (?!voce)([a-z][a-z' ]{1,50}?)" + end)};
        for (Pattern x : p) { Matcher m = x.matcher(f); while (m.find()) { String n = all.substring(m.start(1), m.end(1)).trim(), k = Text.fold(n); if (k.matches("(?:pix|voce|uma?|sua?|seu|transferencia|pagamento|conta|valor|r)\\b.*") || k.matches(".*\\b(?:conta|agencia|banco|saldo|cpf|cnpj)\\b.*")) continue; return Fala.capital(n); } }
        return "";
    }
}
