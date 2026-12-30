package com.aiuniverse.nexus.core.business.link;

import com.aiuniverse.nexus.core.Json;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** The owner's own connector "Santo Axé Revenda" (Apps Script). One question, read only; the key goes in the body, never in the address. */
public final class Revenda {
    private final Net net; private final Net.Keys keys; private final String who;
    public Revenda(Net n, Net.Keys k, String company) { net = n; keys = k; who = "revenda:" + company + ":"; }
    static final String EXEC = "https://script\\.google\\.com/macros/s/[A-Za-z0-9_-]{20,200}/exec", KEY = "[A-Za-z0-9]{32,128}";
    public boolean connected() { return keys.get(who + "url").matches(EXEC) && keys.get(who + "chave").matches(KEY); }
    public void forget() { keys.put(who + "url", ""); keys.put(who + "chave", ""); }
    public void save(String url, String key) { keys.put(who + "url", url); keys.put(who + "chave", key); }

    /** What was pasted: {address, key}, or {problem}. Never repeats the key. */
    public static String[] code(String pasted, String address) {
        String c = pasted == null ? "" : pasted.replaceAll("\\s", ""), a = address == null ? "" : address.trim();
        if (c.isEmpty()) return new String[]{"Falta o código."};
        if (c.startsWith("http")) return new String[]{"Você colou um endereço, não o código. O código começa com ONIRA1 e aparece no registro quando você executa gerarCodigoOnira."};
        String[] p = c.split("\\|", -1); if (p.length != 3 || !p[0].equals("ONIRA1") || !p[2].matches(KEY)) return new String[]{"O código está incompleto ou não é o da ONIRA. Copie inteiro, começando em ONIRA1."};
        String url = a.isEmpty() ? p[1] : a; if (url.isEmpty()) return new String[]{"Este código veio sem o endereço. Cole no segundo campo a URL do app da Web, que termina em /exec."};
        if (!url.matches(EXEC)) return new String[]{"O endereço precisa começar com https://script.google.com/macros/s/ e terminar em /exec."};
        return new String[]{url, p[2]};
    }
    /** The answer of the connector, already checked. The problem, in plain words, comes as Net.Stop. */
    public Map<String,Object> read() throws IOException {
        if (!connected()) throw new Net.Stop("O app Santo Axé Revenda não está conectado.");
        Map<String,Object> body = new LinkedHashMap<>(); body.put("acao", "onira"); body.put("chave", keys.get(who + "chave"));
        Net.Reply r = net.call(keys.get(who + "url"), new LinkedHashMap<>(), Json.write(body));
        /* Apps Script answers by sending to another address of Google: a plain read there, without the key */
        if (r.code == 302) { if (!r.text.startsWith("https://script.googleusercontent.com/")) throw new Net.Stop("O conector não está aberto para o tablet. Na implantação, em Quem pode acessar, escolha Qualquer pessoa."); r = net.call(r.text, new LinkedHashMap<>(), null); }
        if (r.code != 200) throw new Net.Stop("O conector não respondeu (código " + r.code + "). Confira o endereço e a implantação.");
        Map<String,Object> m = Json.object(r.text);
        if (m != null && "recusado".equals(m.get("erro"))) throw new Net.Stop("O conector recusou o código. Execute gerarCodigoOnira de novo e cole o código novo.");
        if (m == null || !"onira-revenda-1".equals(m.get("formato"))) throw new Net.Stop("O conector ainda não tem a parte da ONIRA. Confira a linha no doPost e publique uma Nova versão.");
        if (m.get("erro") != null) throw new Net.Stop("O conector não conseguiu ler agora. Tente de novo em alguns minutos.");
        return m;
    }
}
