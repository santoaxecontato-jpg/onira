package com.aiuniverse.nexus.core.business.link;

import com.aiuniverse.nexus.core.Json;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Nuvemshop, with the key of a custom app of the store that has only read permission. Two calls a second. There is no method here that writes. */
public final class Nuvemshop extends Link {
    static final String API = "https://api.nuvemshop.com.br/2025-03/"; private final String who; static final String FIELDS = "id,number,status,payment_status,total,currency,created_at,storefront,products";
    public Nuvemshop(Net n, Net.Keys k, Net.Clock c, String company) { super(n, k, c, 550); who = "nuvemshop:" + company + ":"; }
    public boolean connected() { return !keys.get(who + "token").isEmpty() && keys.get(who + "loja").matches("\\d{3,12}"); }
    public void forget() { for (String k : new String[]{"token", "loja", "contato"}) keys.put(who + k, ""); }
    /** The store asks every program to say how to reach its owner. The person chooses what to tell; without it, no call is made. */
    @Override Map<String,String> headers() throws IOException { if (!connected()) throw new Net.Stop("Faltam o número da loja e a chave da Nuvemshop."); String contact = keys.get(who + "contato").replaceAll("[\\r\\n()]", "").trim(); if (contact.isEmpty()) throw new Net.Stop("Falta o contato que a Nuvemshop pede de quem usa a chave. Escolha qual informar."); Map<String,String> h = new LinkedHashMap<>(); /* The current documentation asks for Authorization; the older one, still used by custom apps, for Authentication. Both go, only to the known host. */ h.put("Authorization", "Bearer " + keys.get(who + "token")); h.put("Authentication", "bearer " + keys.get(who + "token")); h.put("User-Agent", "ONIRA (" + contact + ")"); return h; }
    /** The store may accept only some networks. Then the page that comes back is not the answer of the API. */
    @Override Net.Stop refused(Net.Reply r) { return new Net.Stop(r.code == 403 && r.text.equals(Net.IP_BLOCKED) ? IP : r.code == 403 && Json.object(r.text) == null ? "A Nuvemshop não aceita a rede desta internet. Use o robô, que lê a loja e entrega pronto." : r.code == 403 ? "A chave da Nuvemshop não tem permissão de leitura para isso." : "A Nuvemshop recusou a chave. Gere outra e troque aqui."); }
    private List<Object> pages(String path, int size, int max) throws IOException, InterruptedException { List<Object> all = new ArrayList<>(); String shop = API + keys.get(who + "loja"); for (int p = 1; p <= max; p++) { Object got = get(shop + path + "&page=" + p + "&per_page=" + size); /* 404 is the normal answer of an empty list; on the first page, make sure the store exists */ if (got == null && p == 1 && get(shop + "/store") == null) throw new Net.Stop(NO_STORE); List<Object> l = Json.list(got); all.addAll(l); if (l.size() < size) break; } return all; }

    public List<Map<String,Object>> orders(String from, String to) throws IOException, InterruptedException { List<Map<String,Object>> l = new ArrayList<>(); for (Object x : pages("/orders?fields=" + FIELDS + "&created_at_min=" + from + "T00:00:00-03:00&created_at_max=" + to + "T23:59:59-03:00", 100, 100)) { Map<String,Object> o = Json.map(x), r = new LinkedHashMap<>(); if (!Json.str(o.get("currency")).equals("BRL")) continue; r.put("id", "" + Json.num(o.get("number"))); r.put("dia", day(Json.str(o.get("created_at")))); r.put("total", o.get("total")); String s = Json.str(o.get("storefront")); r.put("canal", s.equals("store") || s.equals("mobile") || s.isEmpty() ? "Site" : s.equals("meli") ? "Mercado Livre" : s.equals("pos") ? "Loja física" : s.equals("form") ? "Pedido manual" : s); String st = Json.str(o.get("status")), pay = Json.str(o.get("payment_status")); r.put("situacao", st.equals("cancelled") ? "cancelled" : pay.equals("paid") ? "paid" : pay); List<Object> items = new ArrayList<>(); for (Object y : Json.list(o.get("products"))) { Map<String,Object> i = Json.map(y), m = new LinkedHashMap<>(); String sku = Json.str(i.get("sku")); m.put("sku", sku.isEmpty() ? "loja" + Json.num(i.get("product_id")) : sku); m.put("nome", Json.str(i.get("name"))); m.put("qtd", i.get("quantity")); m.put("preco", i.get("price")); items.add(m); } r.put("itens", items); l.add(r); } return l; }
    /** "2026-12-29T01:10:00+0000" is still the 28th in Brazil. */
    static String day(String s) { try { String x = s.replaceFirst("([+-]\\d{2})(\\d{2})$", "$1:$2"); return java.time.OffsetDateTime.parse(x).withOffsetSameInstant(java.time.ZoneOffset.ofHours(-3)).toLocalDate().toString(); } catch (java.time.DateTimeException e) { return ""; } }
    public List<Map<String,Object>> products() throws IOException, InterruptedException { List<Map<String,Object>> l = new ArrayList<>(); for (Object x : pages("/products?fields=id,name,variants&published=true", 200, 80)) { Map<String,Object> p = Json.map(x); String name = text(p.get("name")); List<Object> vs = Json.list(p.get("variants")); for (Object y : vs) { Map<String,Object> v = Json.map(y), m = new LinkedHashMap<>(); String sku = Json.str(v.get("sku")); /* same code the order items get when the store has no SKU */ if (sku.isEmpty() && vs.size() == 1 && p.get("id") != null) sku = "loja" + Json.num(p.get("id")); if (sku.isEmpty()) continue; m.put("sku", sku); m.put("nome", name); String promo = Json.str(v.get("promotional_price")); m.put("preco", promo.isEmpty() || promo.startsWith("0") && !promo.matches("0[.,]\\d*[1-9]\\d*") ? v.get("price") : v.get("promotional_price")); if (v.get("stock") != null) m.put("estoque", v.get("stock")); l.add(m); } } return l; }

    static final String NO_STORE = "Não achei essa loja na Nuvemshop. O número ou o endereço da loja está errado.", IP = "A Nuvemshop bloqueou este tablet porque o aplicativo da chave só aceita endereços de internet (IP) cadastrados. Crie a chave em Aplicativos sob medida, dentro da sua loja.";
    private static String text(Object n) { if (!(n instanceof Map)) return Json.str(n); Map<String,Object> m = Json.map(n); String s = Json.str(m.get("pt")); if (s.isEmpty()) for (Object v : m.values()) { s = Json.str(v); if (!s.isEmpty()) break; } return s; }

    /* ---- what the person types, checked before anything is sent ---- */
    /** Spaces, line breaks and a "bearer" pasted together are not part of the key. */
    public static String cleanKey(String s) { return s == null ? "" : s.trim().replaceFirst("(?i)^(?:authorization:|authentication:)?\\s*bearer\\s+", "").trim(); }
    /** Empty when it looks like a key. Never repeats what was typed. */
    public static String keyProblem(String s) { String k = cleanKey(s); if (k.isEmpty()) return "Falta a chave de acesso."; if (k.contains("://") || k.startsWith("www.") || k.contains("/") || k.matches("(?i).*\\.(?:com|br|net)\\b.*")) return "Você colou um link, não a chave. Na Nuvemshop, abra o aplicativo, toque em Revelar e depois em Copiar token."; if (k.contains("@")) return "Isso é um e-mail, não a chave."; if (k.contains("*") || k.contains("•") || k.contains("…")) return "A chave veio escondida (com bolinhas ou asteriscos). Ela só aparece inteira uma vez: gere um token novo e toque em Copiar token."; if (k.matches("\\d{1,12}")) return "Isso parece o número da loja, não a chave."; if (!k.matches("[A-Za-z0-9._-]+")) return "A chave tem espaços ou sinais que não existem numa chave. Copie de novo com o botão Copiar token."; if (k.length() < 20) return "A chave está curta demais: veio só um pedaço. Copie de novo com o botão Copiar token."; if (k.length() > 200) return "Isso é grande demais para ser a chave."; return ""; }
    /** The number typed, or empty when what was typed is not a number. */
    public static String number(String s) { String x = s == null ? "" : s.trim().replaceFirst("^#", ""); return x.matches("\\d{3,12}") ? x : ""; }
    /** The host of the address of the store, or empty when it is not an address. */
    public static String host(String s) { String x = s == null ? "" : s.trim().toLowerCase(java.util.Locale.ROOT).replaceFirst("^https?://", "").replaceFirst("[/?#].*$", ""); return x.length() <= 100 && x.matches("(?:[a-z0-9-]+\\.)+[a-z]{2,}") ? x : ""; }
    /** The public page of a store carries its number. Only a guess until the key opens that number. */
    public static String numberInPage(String html) { java.util.regex.Matcher m = java.util.regex.Pattern.compile("LS\\.store\\s*=\\s*\\{\\s*[\"']?id[\"']?\\s*:\\s*[\"']?(\\d{3,12})\\b").matcher(html == null ? "" : html); return m.find() ? m.group(1) : ""; }
    public static String contactProblem(String s) { String c = s == null ? "" : s.trim(); if (c.isEmpty()) return "Falta o seu e-mail ou site."; if (!c.matches("[\\x21-\\x7e]{5,100}") || c.contains("(") || c.contains(")") || !c.matches(".+(?:@.+)?\\..+")) return "Escreva um e-mail ou um site válido, sem espaços e sem acentos."; return ""; }

    /* ---- the test made at the moment of connecting ---- */
    public static final class Check { public final boolean ok; public final String text; Check(boolean o, String t) { ok = o; text = t; } }
    /** Reads the store, one product and one order, and says in plain words what is wrong. */
    public Check check() throws InterruptedException {
        String shop = API + keys.get(who + "loja"), name = ""; boolean found = false;
        try { Map<String,String> h = headers(); List<String> missing = new ArrayList<>();
            for (String[] q : new String[][]{{"/store", ""}, {"/products?fields=id&page=1&per_page=1", "Produtos"}, {"/orders?fields=id&page=1&per_page=1", "Pedidos"}}) { Net.Reply r = paced(shop + q[0], h, null);
                if (r.code == 200) { if (q[1].isEmpty()) { found = true; Object o; try { o = Json.parse(r.text); } catch (RuntimeException e) { return new Check(false, "A resposta veio num formato que não conheço."); } name = text(Json.map(o).get("name")); } continue; }
                if (r.code == 404) { if (found) continue; return new Check(false, NO_STORE); }
                if (r.code == 401) return new Check(false, "A chave não vale para esta loja. Ou a chave está errada ou foi trocada, ou o número é de outra loja. Confira os dois.");
                if (r.code == 403) { if (r.text.equals(Net.IP_BLOCKED) || Json.object(r.text) == null) return new Check(false, refused(r).getMessage()); if (!q[1].isEmpty()) missing.add(q[1]); continue; }
                if (r.code == 400) return new Check(false, "A Nuvemshop não aceitou o contato informado. Use um e-mail válido.");
                if (r.code == 402) return new Check(false, "A Nuvemshop suspendeu o acesso desta loja. Confira o pagamento do plano.");
                return new Check(false, r.code == 429 ? "A Nuvemshop pediu para esperar. Tente de novo em um minuto." : "A Nuvemshop está com problema agora (código " + r.code + "). Tente mais tarde."); }
            if (!missing.isEmpty()) return new Check(false, "A chave funciona, mas falta a permissão de leitura de " + String.join(" e de ", missing) + ". No aplicativo sob medida, em Perfis de acesso, marque e salve.");
            return new Check(true, name.isEmpty() ? "Loja conectada." : "Loja " + name + " conectada.");
        } catch (Net.Stop e) { return new Check(false, e.getMessage()); } catch (IOException e) { return new Check(false, "Sem resposta da Nuvemshop. Confira a internet e tente de novo."); } catch (RuntimeException e) { /* the message of this one could carry the key: it is not kept */ return new Check(false, "A chave ou o contato têm um sinal que não dá para enviar. Copie de novo."); }
    }
}
