package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** "Vou fazer, aguarde" with nothing running is not an answer: after the final text nothing else happens. Rules only, no model.
 *  The engine sends such a text back to be done now and, if it still is not, says honestly that it was not done. */
public final class Promessa {
    private Promessa() {}
    /** How many times the model is told to act before the honest answer. */
    public static final int VEZES = 2;

    private static final String FAZER = "(?:pesquisar|procurar|buscar|verificar|conferir|checar|consultar|olhar|analisar|levantar|investigar|fazer|criar|gerar|preparar|montar|produzir|abrir|executar|processar|baixar|enviar|mandar|tentar|comecar|iniciar|continuar|trabalhar|cuidar|resolver|providenciar|separar|calcular|organizar|avisar|retornar|voltar|trazer|responder|dar uma (?:olhada|pesquisada|conferida|verificada)|ver (?:isso|aqui|agora|o que|para voce|pra voce))";
    private static final String FAZENDO = "(?:pesquisando|procurando|buscando|verificando|conferindo|checando|consultando|analisando|investigando|fazendo|criando|gerando|preparando|montando|produzindo|processando|executando|trabalhando|providenciando|separando)";
    private static final Pattern PROMETE = Pattern.compile("\\b(?:"
        + "(?:vou|irei|vamos) (?:(?:agora|ja|so|entao|tambem|te|lhe|me|primeiro|rapidinho|agorinha) )*" + FAZER
        + "|(?:estou|to|ja estou|sigo|continuo) " + FAZENDO
        + "|deixa comigo|deixe comigo|deixa eu (?:ver|pesquisar|procurar|verificar|conferir|checar|olhar|buscar)|deixe me (?:ver|pesquisar|procurar|verificar|conferir)"
        + "|(?:so )?(?:um|1) (?:momento|momentinho|instante|minuto|minutinho|segundo|segundinho)"
        + "|aguarde|aguarda (?:um|so|ai|que)|espere (?:um|so|ai)|espera (?:um|so|ai)"
        + "|(?:ja|logo) (?:(?:te|lhe) )?(?:volto|retorno|aviso|respondo|trago|mostro|envio|mando)"
        + "|(?:te|lhe) (?:aviso|retorno|respondo|trago|mando|envio) (?:quando|assim que|depois|mais tarde|em breve|em instantes|logo|amanha|ja ja)"
        + "|(?:eu )?(?:aviso|retorno|volto) (?:quando|assim que|em breve|em instantes|daqui a pouco)"
        + "|em (?:breve|instantes) (?:eu )?(?:te )?(?:trago|mando|envio|aviso|respondo|retorno)"
        + ")\\b");
    /** An offer, a condition or a refusal is not a promise. */
    private static final Pattern NAO_E = Pattern.compile("^(?:se |caso |quando voce |assim que voce |depois que voce |para |pra )|\\bse (?:voce )?(?:quiser|preferir|desejar|autorizar|confirmar|me (?:disser|mandar|passar))\\b|\\b(?:nao vou|nunca vou|nao irei|posso|quer que|gostaria que|voce (?:pode|precisa|deve))\\b|\\bassim que voce\\b|\\bquando voce (?:quiser|mandar|disser|me)\\b");
    private static final Pattern CORTESIA = Pattern.compile("^(?:(?:claro|certo|ok|okay|beleza|perfeito|entendi|combinado|com certeza|pode deixar|sem problemas?|com prazer|otimo|esta bem|ta bom|tudo bem|sim|agora|entao|isso|por favor|pode ser|vamos la)(?: |$))+$");
    /** A request for a written text: a promise inside it is the text itself. */
    private static final Pattern PEDE_TEXTO = Pattern.compile("\\b(?:escrev\\w+|redij\\w+|redig\\w+|traduz\\w*|como (?:eu )?(?:digo|falo|respondo)"
        + "|(?:cri[ae]|criar|fac?a|faz|fazer|gere|gera|monte|monta|sugira|sugere|de|da|quero|preciso de) (?:me )?(?:um |uma |o |a |outro |outra |algumas? |umas? )?(?:\\w+ )?(?:mensagem|texto|legenda|recado|e ?mail|roteiro|frase|poema|historia|resposta))\\b");

    private static List<String> frases(String s) {
        List<String> l = new ArrayList<>(); for (String f : (s == null ? "" : s.trim()).split("(?<=[.!?…])\\s+|\\n+")) if (!f.trim().isEmpty()) l.add(f.trim()); return l;
    }
    private static boolean promete(String frase) {
        if (frase.endsWith("?")) return false;
        int dois = frase.indexOf(':'); if (dois >= 0 && frase.length() - dois > 30) return false; // "Vou resumir: ..." already delivers
        String f = Juizo.flat(frase); return PROMETE.matcher(f).find() && !NAO_E.matcher(f).find();
    }
    /** The answer only announces, or ends announcing, something still to be done. */
    public static boolean anuncia(String answer) {
        List<String> l = frases(answer); if (l.isEmpty()) return false;
        for (int i = l.size() - 1; i >= 0; i--) { String f = Juizo.flat(l.get(i)); if (promete(l.get(i))) return true; if (!f.isEmpty() && !CORTESIA.matcher(f).matches()) return false; }
        return false;
    }
    /** Same, knowing what was asked: a message or a text the person asked to have written may speak of the future. */
    public static boolean vazia(String pedido, String answer) { return !PEDE_TEXTO.matcher(Juizo.flat(pedido)).find() && anuncia(answer); }

    /** What goes back to the model. */
    public static String instrucao(int vez) {
        return "Você anunciou que vai fazer, mas nada está sendo feito: quando você responde em texto, a tarefa termina e a pessoa não recebe mais nada. "
            + "Execute AGORA com as ferramentas (para buscar, use pesquisar_web) ou entregue já a resposta completa. Não peça para aguardar nem prometa avisar depois."
            + (vez >= VEZES ? " Última chance: se não conseguir, diga o que impediu." : "");
    }
    /** The honest end: what had something to say stays, the promises leave, and it is said that it was not done and why. @param motivo a tool failure, or empty */
    public static String honesta(String pedido, String answer, String motivo) { return honesta(pedido, answer, motivo, ""); }
    /** @param feito what really ran and worked in this request, or empty: it is never told as not done. */
    public static String honesta(String pedido, String answer, String motivo, String feito) {
        StringBuilder fica = new StringBuilder(); for (String f : frases(answer)) if (!promete(f) && !CORTESIA.matcher(Juizo.flat(f)).matches()) fica.append(f).append(' ');
        String x = pedido == null ? "" : pedido.split("\n", 2)[0].trim().replaceFirst("[.!?]+$", "");
        String porque = motivo == null || motivo.trim().isEmpty() ? "a inteligência que respondeu só anunciou e não executou" : motivo.trim().replaceFirst("^(?:PERMISSAO|Falhou|Bloqueado|NAO_ENCONTRADO):? *", "").replaceFirst("[.!?]+$", "");
        boolean parte = feito != null && !feito.isEmpty();
        return (fica.toString().trim() + (fica.length() > 0 ? "\n" : "") + (parte ? "Fiz até aqui: " + Progresso.curta(feito, 120) + ". Mas não consegui concluir" : "Não consegui " + (fica.length() > 0 ? "concluir o resto de" : "fazer")) + " \"" + Progresso.curta(x, 90) + "\" porque " + Progresso.curta(porque, 160)
            + ". Nada ficou rodando em segundo plano. Peça de novo ou troque a inteligência em Ajustes.").trim();
    }
}
