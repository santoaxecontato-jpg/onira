package com.aiuniverse.nexus.core.business.link;

import com.aiuniverse.nexus.core.Json;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bling API v3. Limits checked in developer.bling.com.br/limites on 2026-12-29: 3 calls a second and 120,000 a day per account. There is no method here that writes. */
public final class Bling extends Link {
    static final String API = "https://api.bling.com.br/Api/v3", AUTH = "https://www.bling.com.br/Api/v3/oauth"; private final String who;
    /** @param company each company has its own keys */
    public Bling(Net n, Net.Keys k, Net.Clock c, String company) { super(n, k, c, 380); who = "bling:" + company + ":"; }
    public boolean connected() { return !keys.get(who + "refresh").isEmpty(); }
    private static String enc(String s) { try { return URLEncoder.encode(s, "UTF-8"); } catch (UnsupportedEncodingException e) { throw new IllegalStateException(e); } }
    public String loginUrl(String state) { return AUTH + "/authorize?response_type=code&client_id=" + enc(keys.get(who + "id")) + "&state=" + enc(state); }
    /** The code lives 30 seconds. */
    public void enter(String code) throws IOException, InterruptedException { token("grant_type=authorization_code&code=" + enc(code)); }
    public void forget() { for (String k : new String[]{"id", "secret", "access", "refresh", "until"}) keys.put(who + k, ""); }
    private void token(String form) throws IOException, InterruptedException {
        String id = keys.get(who + "id"), secret = keys.get(who + "secret"); if (id.isEmpty() || secret.isEmpty()) throw new Net.Stop("Faltam o Client ID e o Client Secret do aplicativo do Bling."); Map<String,String> h = new LinkedHashMap<>(); h.put("Authorization", "Basic " + base64((id + ":" + secret).getBytes(StandardCharsets.UTF_8))); h.put("Accept", "application/json"); h.put("enable-jwt", "1"); Net.Reply r = paced(AUTH + "/token", h, form);
        Map<String,Object> o = Json.object(r.text); if (r.code >= 500 || r.code == 429) throw new Net.Stop("O Bling não respondeu à renovação. Tento de novo mais tarde."); if (r.code != 200 || o == null || Json.str(o.get("access_token")).isEmpty() || Json.str(o.get("refresh_token")).isEmpty()) { keys.put(who + "access", ""); if (form.startsWith("grant_type=refresh")) keys.put(who + "refresh", ""); throw new Net.Stop("O Bling não aceitou a conexão. Conecte de novo."); }
        keys.put(who + "refresh", Json.str(o.get("refresh_token"))); keys.put(who + "access", Json.str(o.get("access_token"))); long s = Json.num(o.get("expires_in")); keys.put(who + "until", "" + (clock.now() + (s > 0 ? s : 3600) * 1000)); }
    @Override boolean renew() throws IOException, InterruptedException { String r = keys.get(who + "refresh"); if (r.isEmpty()) throw new Net.Stop("O Bling não está conectado."); token("grant_type=refresh_token&refresh_token=" + enc(r)); return true; }
    @Override Map<String,String> headers() throws IOException, InterruptedException { String until = keys.get(who + "until"); if (keys.get(who + "access").isEmpty() || until.isEmpty() || Long.parseLong(until) - 300_000 < clock.now()) renew(); Map<String,String> h = new LinkedHashMap<>(); h.put("Authorization", "Bearer " + keys.get(who + "access")); h.put("Accept", "application/json"); h.put("enable-jwt", "1"); return h; }
    @Override Net.Stop refused(Net.Reply r) { return new Net.Stop(r.code == 403 ? "O aplicativo do Bling não tem permissão para esta leitura. Marque só os escopos de leitura pedidos e conecte de novo." : "O Bling recusou a chave. Conecte de novo."); }

    private List<Object> data(Object o) { return o == null ? new ArrayList<>() : Json.list(Json.map(o).get("data")); }
    /** Every page until one comes incomplete. */
    private List<Object> pages(String path, int max) throws IOException, InterruptedException { List<Object> all = new ArrayList<>(); for (int p = 1; p <= max; p++) { List<Object> l = data(get(API + path + (path.contains("?") ? "&" : "?") + "pagina=" + p + "&limite=100")); all.addAll(l); if (l.size() < 100) break; } return all; }
    private Map<String,String> names; private final Map<String,String> situations = new HashMap<>();
    private String channel(Map<String,Object> order) throws IOException, InterruptedException { long id = Json.num(Json.map(order.get("loja")).get("id")); if (id == 0) return "Direto (sem loja virtual)"; if (names == null) { names = new HashMap<>(); try { for (Object x : pages("/canais-venda", 3)) names.put("" + Json.num(Json.map(x).get("id")), Json.str(Json.map(x).get("descricao"))); } catch (Net.Stop e) { if (e.getMessage().contains("limite")) throw e; } } String n = names.get("" + id); return n == null || n.isEmpty() ? "Canal " + id : n; }
    /** Names come from the account itself, because each one can create its own situations. */
    private String situation(Map<String,Object> order) throws IOException, InterruptedException { Map<String,Object> s = Json.map(order.get("situacao")); String id = "" + Json.num(s.get("id")); if (!situations.containsKey(id)) { String n = ""; try { n = Json.str(Json.map(Json.map(get(API + "/situacoes/" + id)).get("data")).get("nome")); } catch (Net.Stop e) { if (e.getMessage().contains("limite")) throw e; } situations.put(id, n.isEmpty() ? Json.num(s.get("valor")) == 2 ? "Cancelado" : "" : n); } return situations.get(id); }

    /** {id, dia, total, canal, situacao}. The customer that comes along is dropped here. */
    public List<Map<String,Object>> orders(String from, String to) throws IOException, InterruptedException { List<Map<String,Object>> l = new ArrayList<>(); for (Object x : pages("/pedidos/vendas?dataInicial=" + from + "&dataFinal=" + to, 120)) { Map<String,Object> o = Json.map(x), r = new LinkedHashMap<>(); r.put("id", "" + Json.num(o.get("id"))); r.put("dia", Json.str(o.get("data"))); r.put("total", o.get("total")); r.put("canal", channel(o)); r.put("situacao", situation(o)); l.add(r); } return l; }
    /** Items of one order: {sku, nome, qtd, preco}. */
    public List<Map<String,Object>> items(String id) throws IOException, InterruptedException { List<Map<String,Object>> l = new ArrayList<>(); Object r = get(API + "/pedidos/vendas/" + id); for (Object x : Json.list(Json.map(r == null ? null : Json.map(r).get("data")).get("itens"))) { Map<String,Object> i = Json.map(x), m = new LinkedHashMap<>(); String sku = Json.str(i.get("codigo")); m.put("sku", sku.isEmpty() ? "bling" + Json.num(Json.map(i.get("produto")).get("id")) : sku); m.put("nome", Json.str(i.get("descricao"))); m.put("qtd", i.get("quantidade")); m.put("preco", i.get("valor")); l.add(m); } return l; }
    /** Active products: {sku, nome, preco, custo, estoque}. criterio=2 is "ativos". */
    public List<Map<String,Object>> products() throws IOException, InterruptedException { List<Map<String,Object>> l = new ArrayList<>(); for (Object x : pages("/produtos?criterio=2", 160)) { Map<String,Object> p = Json.map(x), m = new LinkedHashMap<>(); if (Json.str(p.get("codigo")).isEmpty()) continue; m.put("sku", Json.str(p.get("codigo"))); m.put("nome", Json.str(p.get("nome"))); m.put("preco", p.get("preco")); m.put("custo", p.get("precoCusto")); m.put("estoque", Json.map(p.get("estoque")).get("saldoVirtualTotal")); l.add(m); } return l; }
    /** Open bills due in this interval: {dia, valor}, negative when it is to be paid. No names. */
    public List<Map<String,Object>> bills(String from, String to) throws IOException, InterruptedException { List<Map<String,Object>> l = new ArrayList<>(); for (Object x : pages("/contas/receber?situacoes[]=1&tipoFiltroData=V&dataInicial=" + from + "&dataFinal=" + to, 20)) bill(l, x, 1); for (Object x : pages("/contas/pagar?situacao=1&dataVencimentoInicial=" + from + "&dataVencimentoFinal=" + to, 20)) bill(l, x, -1); return l; }
    private static void bill(List<Map<String,Object>> l, Object x, int sign) { Map<String,Object> o = Json.map(x), m = new LinkedHashMap<>(); if (Json.num(o.get("situacao")) != 1 || !(o.get("valor") instanceof Number)) return; m.put("dia", Json.str(o.get("vencimento"))); m.put("valor", sign * ((Number) o.get("valor")).doubleValue()); l.add(m); }

    static String base64(byte[] b) { String A = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"; StringBuilder o = new StringBuilder(); for (int i = 0; i < b.length; i += 3) { int n = (b[i] & 255) << 16 | (i + 1 < b.length ? (b[i + 1] & 255) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 255 : 0); o.append(A.charAt(n >> 18)).append(A.charAt(n >> 12 & 63)).append(i + 1 < b.length ? A.charAt(n >> 6 & 63) : '=').append(i + 2 < b.length ? A.charAt(n & 63) : '='); } return o.toString(); }
}
