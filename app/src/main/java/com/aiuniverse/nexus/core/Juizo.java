package com.aiuniverse.nexus.core;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** How OFOM judges an answer before giving it: did it happen, was it tried, does it begin with what was asked. Rules only, no model and no wait. */
public final class Juizo {
    private Juizo() {}
    /** The way of thinking every model receives. Short on purpose: small free models follow few clear rules better than many. */
    public static final String METODO = "Como pensar antes de responder:\n"
        + "1. Entenda o objetivo por trás da frase. Resolva o que a pessoa quer, não só o que ela escreveu.\n"
        + "2. Olhe antes de supor: se uma ferramenta mostra o estado real, consulte e só então conclua. Não confunda o que você viu com o que você acha.\n"
        + "3. Tarefa com várias etapas: decida a ordem, faça uma por vez e confira cada RESULTADO antes da próxima. No fim, diga o que ficou pronto e o que não ficou.\n"
        + "4. Se um caminho falhar, leia o motivo e tente outro diferente. Depois de duas falhas, pare e diga o que impediu e qual é a saída.\n"
        + "5. Nunca diga que fez sem um RESULTADO que confirme. Se não sabe, diga que não sabe e como descobrir.\n"
        + "6. Só pergunte quando a resposta mudar o que você vai fazer; uma pergunta por vez. Detalhe pequeno: escolha o mais seguro e diga qual foi.\n"
        + "7. Apagar, enviar, comprar, publicar: só o que foi pedido, nada além.\n"
        + "8. Resposta: o resultado na primeira frase; não repita a pergunta, não elogie a pergunta, não anuncie o que vai dizer. Tamanho igual ao do pedido.\n"
        + "9. Se a pessoa está enganada, diga com respeito e mostre por quê. Se você errou, corrija direto, sem se desculpar demais.\n";

    static String flat(String s) { return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim(); }

    private static final Pattern CLAIM = Pattern.compile("^(?:(?:pronto|feito|certo|ok|prontinho) )*(?:ja |eu )*(?:acabei de (?:abrir|fechar|ligar|desligar|ativar|desativar|enviar|mandar|criar|apagar|excluir|mover|copiar|salvar|mudar|alterar)|abri|fechei|liguei|desliguei|ativei|desativei|enviei|mandei|criei|apaguei|exclui|movi|copiei|renomeei|agendei|marquei|salvei|instalei|desinstalei|aumentei|abaixei|diminui|coloquei|configurei|alterei|mudei|toquei|pausei|gravei)\\b.*");
    private static final Pattern GAVE_UP = Pattern.compile("^(?:(?:desculpe|infelizmente|sinto muito|lamento|mas) )*(?:eu )?(?:(?:ainda )?nao (?:consigo|posso|tenho (?:acesso|permissao|como|a capacidade)|e possivel|sou capaz)|como (?:uma )?(?:ia|inteligencia artificial|assistente)).*");
    private static final Pattern NAO_SEI = Pattern.compile("^(?:(?:desculpe|infelizmente|sinto muito|lamento|hum) )*(?:eu )?(?:ainda )?nao (?:sei|conheco|tenho (?:essa |nenhuma )?informac\\w+|tenho conhecimento|encontrei informac\\w+|estou familiarizad\\w)\\b.*");
    /** "Não sei o que é isso": nothing is given. */ public static boolean naoSabe(String answer) { return NAO_SEI.matcher(flat(answer)).matches(); }
    /** Says it was done, but nothing was run in this request. */ public static boolean claims(String answer) { return CLAIM.matcher(flat(answer)).matches(); }
    /** Gives up without having tried anything. */ public static boolean gaveUp(String answer) { return GAVE_UP.matcher(flat(answer)).matches(); }
    private static final Pattern FALTOU = Pattern.compile(".*\\b(?:nao (?:consegui|encontrei|achei|foi possivel|deu|terminei|conclui)|voce precisa|precisa que voce|faca login|entre na sua conta|falta (?:voce|so)|parei|quer que eu|deseja)\\b.*");
    /** The words of an ending where the job was really finished. */ public static boolean conseguiu(String answer) { String f = flat(answer); return !f.isEmpty() && !FALTOU.matcher(f).matches(); }
    /** What to tell the model when its answer to an order cannot be accepted, or empty when it can. @param ran tools that really ran in this request */
    public static String objection(boolean order, int ran, String answer) {
        if (!order || ran > 0) return "";
        if (claims(answer)) return "Você disse que fez, mas nenhuma ferramenta foi usada neste pedido: nada aconteceu no tablet. Use a ferramenta certa agora ou diga claramente que não foi feito e por quê.";
        if (gaveUp(answer)) return "Você desistiu sem tentar. Veja a lista de ferramentas e use a que serve; se nenhuma parecer servir, use descobrir_ferramenta com o objetivo da pessoa. Só depois do RESULTADO diga o que falta.";
        return "";
    }

    private static final Pattern FILLER = Pattern.compile("^(?:(?:claro|com certeza|certamente|otima pergunta|boa pergunta|excelente pergunta|entendi|perfeito|com prazer|sem problemas?)(?: que sim)?)$");
    /** The answer without the echo: leading courtesy and the repeated question leave, everything else stays exactly as written. */
    public static String clean(String question, String answer) {
        String a = answer == null ? "" : answer.trim(), q = flat(question);
        for (int k = 0; k < 3; k++) {
            int end = -1; for (int i = 0; i < a.length() && i < 400; i++) { char c = a.charAt(i); if (c == '!' || c == '?' || c == '\n' || c == '.' && (i + 1 >= a.length() || Character.isWhitespace(a.charAt(i + 1)))) { end = i; break; } }
            if (end < 0 || end + 1 >= a.length()) break; String first = a.substring(0, end), rest = a.substring(end + 1).trim(), f = flat(first.replaceFirst("(?i)^\\W*(?:você perguntou|sua pergunta|pergunta|pedido)\\s*:?", "")); if (rest.isEmpty() || !rest.matches("(?s).*[\\p{L}\\p{N}].*")) break;
            if (FILLER.matcher(flat(first)).matches() || f.length() > 7 && f.equals(q)) a = rest; else break;
        }
        return a;
    }
}
