package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Sigilo;
import com.aiuniverse.nexus.core.Text;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumSet;

/** Uma notificação do Android virando um recebido da Central. Só mensagem comercial que pede algo passa;
 *  o remetente nunca é conferido (quem escreve o título é o outro lado). O texto serve para entender na memória e não é guardado. */
public final class Aparelho {
    private Aparelho() {}

    /** Nulo para aplicativo que não é de mensagem: em notícia ou propaganda o título é o próprio conteúdo. */
    public static String origem(String pacote) {
        switch (pacote == null ? "" : pacote) {
            case "com.whatsapp": case "com.whatsapp.w4b": return "whatsapp";
            case "com.instagram.android": return "instagram";
            case "com.google.android.apps.messaging": case "com.android.messaging": case "com.android.mms": case "com.samsung.android.messaging": return "sms";
            case "com.google.android.gm": case "com.microsoft.office.outlook": case "org.telegram.messenger": case "com.facebook.orca": return "android";
            default: return null;
        }
    }

    /** @param chave a da notificação (a mesma para a conversa toda) @param quando a hora da mensagem, que junto com a chave a identifica.
     *  @return nulo quando não é para a Central: conversa pessoal, elogio, código ou senha, aplicativo que não é de mensagem. */
    public static Central.Recebido ler(String pacote, String chave, long quando, String titulo, String texto, boolean secreto, LocalDateTime agora) {
        String origem = origem(pacote), t = texto == null ? "" : texto.trim(), de = titulo == null ? "" : titulo.trim();
        if (origem == null || secreto || t.isEmpty() || Sigilo.code(de + " " + t)) return null;
        Atendimento a = Atendimento.ler(t, agora);
        if (!a.comercial || !a.tarefa) return null;
        if (a.pessoal && Collections.disjoint(a.tipos, EnumSet.of(Atendimento.Tipo.ORCAMENTO, Atendimento.Tipo.PEDIDO, Atendimento.Tipo.RECLAMACAO, Atendimento.Tipo.COBRANCA))) return null;
        Central.Recebido r = new Central.Recebido(origem, remetente(de, t), t); r.quando = quando; r.idOrigem = id(chave + "|" + quando); return r;
    }

    /** O nome do título, sem a contagem de mensagens e sem o que vier depois de dois pontos. Na dúvida de ser texto da mensagem, vazio. */
    static String remetente(String titulo, String texto) {
        String s = titulo.replaceAll("\\s*\\(\\d+[^)]*\\)", ""); int p = s.indexOf(':'); if (p >= 0) s = s.substring(0, p); s = s.trim();
        String k = Text.key(s), t = Text.key(texto); int palavras = k.split(" ").length;
        if (s.contains("http") || s.length() > 60 || palavras > 6 || k.equals(t) || palavras >= 3 && t.contains(k)) return "";
        return s;
    }
    /** A identidade do aviso, a mesma que fica no card. */
    public static String identidade(String chave, long quando) { return id(chave + "|" + quando); }
    private static String id(String s) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder(); for (int i = 0; i < 8; i++) b.append(String.format("%02x", h[i])); return b.toString();
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
