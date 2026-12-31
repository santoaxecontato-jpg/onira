package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Leva as respostas e busca os recibos pela API de conteúdo do GitHub. A rede é de quem chama. */
public final class RecadoGitHub {
    public static final class Volta { public final int codigo; public final String corpo; public Volta(int codigo, String corpo) { this.codigo = codigo; this.corpo = corpo; } }
    public interface Rede { Volta chamar(String metodo, String url, Map<String,String> cabecalhos, String corpo) throws IOException; }

    private static final Pattern CAMINHO = Pattern.compile("(?:respostas/[a-z0-9-]{1,40}|recebido)/[A-Za-z0-9_-]{8,100}\\.json");
    private final Rede rede; private final String base, ramo, chave;
    /** {@code repo} é "dono/nome", escolhido pela pessoa; nunca vem de um recado. */
    public RecadoGitHub(Rede rede, String repo, String ramo, String chave) {
        if (!repo.matches("[A-Za-z0-9-]+/[A-Za-z0-9._-]+") || !ramo.matches("[A-Za-z0-9._-]+")) throw new IllegalArgumentException("repositório ou ramo inválido");
        this.rede = rede; this.base = "https://api.github.com/repos/" + repo + "/contents/"; this.ramo = ramo; this.chave = chave == null ? "" : chave;
    }

    /** Grava o que falta e lê os recibos. Devolve "" ou o que dizer à pessoa. Sem internet, tudo continua pendente. */
    public String sincronizar(RecadoCaixa caixa, long agora) {
        if (chave.isEmpty()) return "Falta a chave de respostas: elas ficam pendentes de entrega.";
        String aviso = "";
        try {
            for (RecadoCaixa.Envio e : caixa.envios(agora)) {
                int c = gravar(e);
                if (c == 200 || c == 201) caixa.enviado(e.chave);
                else aviso = c == 401 || c == 403 || c == 404 ? "O GitHub não aceitou a chave de respostas. Ela pode ter vencido." : "Não consegui gravar a resposta. Ela continua pendente.";
            }
            for (String p : caixa.aguardando()) { Volta v = ler(p, true); if (v.codigo == 200) caixa.recibo(v.corpo, agora); }
        } catch (IOException e) { aviso = "Sem conexão: a resposta continua pendente de entrega."; }
        return aviso;
    }
    private int gravar(RecadoCaixa.Envio e) throws IOException {
        Map<String,Object> corpo = new LinkedHashMap<>(); corpo.put("message", "resposta " + e.chave); corpo.put("branch", ramo); corpo.put("content", Base64.getEncoder().encodeToString(e.conteudo.getBytes(StandardCharsets.UTF_8)));
        Volta v = rede.chamar("PUT", url(e.caminho), cabecalhos(false), Json.write(corpo));
        if (v.codigo != 422) return v.codigo;
        // O arquivo já existe: gravação repetida cuja volta se perdeu, ou o mesmo id com escopo novo.
        Volta atual = ler(e.caminho, false); Map<String,Object> m = atual.codigo == 200 ? Json.object(atual.corpo) : null; if (m == null) return v.codigo;
        String la = Json.str(m.get("content")).replaceAll("\\s", "");
        if (la.equals(corpo.get("content"))) return 200;
        corpo.put("sha", Json.str(m.get("sha")));
        return rede.chamar("PUT", url(e.caminho), cabecalhos(false), Json.write(corpo)).codigo;
    }
    private Volta ler(String caminho, boolean cru) throws IOException { return rede.chamar("GET", url(caminho) + "?ref=" + ramo, cabecalhos(cru), null); }
    private String url(String caminho) throws IOException { if (!CAMINHO.matcher(caminho).matches()) throw new IOException("caminho não permitido"); return base + caminho; }
    private Map<String,String> cabecalhos(boolean cru) { Map<String,String> h = new LinkedHashMap<>(); h.put("Accept", cru ? "application/vnd.github.raw+json" : "application/vnd.github+json"); h.put("Authorization", "Bearer " + chave); return h; }
}
