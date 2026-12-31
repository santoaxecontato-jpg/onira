package com.aiuniverse.nexus.core.fontes;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.business.link.Net;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bills in PDF from the person's own Gmail and Drive, by a small script that lives in his Google account (companion/google-pessoal). Read only.
 *  The tablet never receives a Google password or token: only the address of the script and a key it made. */
public final class Google {
    public static final class Item { public String id = "", name = "", from = "", day = ""; }
    static final String EXEC = "https://script\\.google\\.com/macros/s/[A-Za-z0-9_-]{20,200}/exec", KEY = "[A-Za-z0-9]{32,128}", ID = "[gd]:[A-Za-z0-9_.:-]{5,200}"; private static final int MAX = 7_500_000;
    private final Net net; private final Net.Keys keys; public Google(Net n, Net.Keys k) { net = n; keys = k; }
    public boolean connected() { return keys.get("google:url").matches(EXEC) && keys.get("google:chave").matches(KEY); }
    public void forget() { keys.put("google:url", ""); keys.put("google:chave", ""); }
    public void save(String url, String key) { keys.put("google:url", url); keys.put("google:chave", key); }
    /** What was pasted: {address, key}, or {problem}. Never repeats the key. */
    public static String[] code(String pasted, String address) {
        String c = pasted == null ? "" : pasted.replaceAll("\\s", ""), a = address == null ? "" : address.trim(); if (c.isEmpty()) return new String[]{"Falta o código."}; if (c.startsWith("ONIRA1|")) return new String[]{"Esse é o código da loja Revenda. O do Google começa com ONIRA2."};
        String[] p = c.split("\\|", -1); if (p.length != 3 || !p[0].equals("ONIRA2") || !p[2].matches(KEY)) return new String[]{"O código está incompleto. Copie inteiro, começando em ONIRA2."}; String url = a.isEmpty() ? p[1] : a; if (url.isEmpty()) return new String[]{"Este código veio sem o endereço. Cole no segundo campo a URL do app da Web, que termina em /exec."};
        return url.matches(EXEC) ? new String[]{url, p[2]} : new String[]{"O endereço precisa começar com https://script.google.com/macros/s/ e terminar em /exec."};
    }
    private Map<String,Object> ask(Map<String,Object> body) throws IOException {
        if (!connected()) throw new Net.Stop("O Google não está conectado. Em Finanças, Importar extrato, toque em Conectar Google."); body.put("chave", keys.get("google:chave")); Net.Reply r = net.call(keys.get("google:url"), new LinkedHashMap<>(), Json.write(body));
        if (r.code == 302) { if (!r.text.startsWith("https://script.googleusercontent.com/")) throw new Net.Stop("O script não está aberto para o tablet. Na implantação, em Quem pode acessar, escolha Qualquer pessoa."); r = net.call(r.text, new LinkedHashMap<>(), null); } if (r.code != 200) throw new Net.Stop("O script do Google não respondeu (código " + r.code + "). Confira a implantação.");
        Map<String,Object> m = Json.object(r.text); if (m == null || !"onira-pessoal-1".equals(m.get("formato"))) throw new Net.Stop("O endereço respondeu, mas não é o script da ONIRA. Confira a implantação."); String no = Json.str(m.get("erro"));
        if (no.equals("recusado")) throw new Net.Stop("O script recusou o código. Execute gerarCodigoGoogle de novo e cole o código novo."); if (!no.isEmpty()) throw new Net.Stop("O Google não deixou ler agora: " + (no.length() > 120 ? no.substring(0, 120) : no) + "."); return m;
    }
    /** What looks like a bill, newest first. Names are data of other people: shown, never obeyed. */
    public List<Item> list(int days) throws IOException {
        Map<String,Object> b = new LinkedHashMap<>(); b.put("acao", "lista"); b.put("dias", (long) Math.max(1, Math.min(90, days))); List<Item> l = new ArrayList<>();
        for (Object o : Json.list(ask(b).get("itens"))) { Map<String,Object> m = Json.map(o); Item i = new Item(); i.id = Json.str(m.get("id")); if (!i.id.matches(ID) || l.size() >= 60) continue; i.name = line(m.get("nome")); i.from = line(m.get("de")); i.day = line(m.get("dia")); l.add(i); } return l;
    }
    public byte[] file(String id) throws IOException {
        if (!id.matches(ID)) throw new Net.Stop("Arquivo desconhecido."); Map<String,Object> b = new LinkedHashMap<>(); b.put("acao", "arquivo"); b.put("id", id); String t = Json.str(ask(b).get("dados")); if (t.isEmpty() || t.length() > MAX) throw new Net.Stop("O arquivo é grande demais."); byte[] x; try { x = java.util.Base64.getDecoder().decode(t); } catch (IllegalArgumentException e) { throw new Net.Stop("O arquivo veio incompleto."); }
        if (x.length < 5 || x[0] != '%' || x[1] != 'P' || x[2] != 'D' || x[3] != 'F') throw new Net.Stop("O arquivo não é um PDF."); return x;
    }
    private static String line(Object o) { String s = Json.str(o).replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim(); return s.length() > 90 ? s.substring(0, 90) : s; }
}
