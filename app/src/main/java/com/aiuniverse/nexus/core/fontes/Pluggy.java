package com.aiuniverse.nexus.core.fontes;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.business.link.Net;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The person's own bank statement by Open Finance (Pluggy Passport, once called Meu Pluggy). Read only: the one POST that exists asks for the two-hour key,
 *  and {@link Net#WEB} refuses any other address of Pluggy. Official pages, read on 30/12/2026: docs.pluggy.ai, "personal use", "authentication", "transactions". */
public final class Pluggy {
    static final String API = "https://api.pluggy.ai", UUID = "[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"; private static final ZoneId HERE = ZoneId.of("America/Sao_Paulo"); private static final int PAGES = 20;
    /** A secret is valid for 180 days; the person is told before that. */ public static final int SECRET_DAYS = 180;
    /** One bank account as an OFX text, the format Finanças already reads, with the bank's own number for each movement. */
    public static final class Statement { public String name = "", ofx = ""; public int count, pending, foreign, unsure; }
    public static final class Result { public final List<Statement> list = new ArrayList<>(); public final List<String> notes = new ArrayList<>(); }
    private final Net net; private final Net.Keys keys;
    public Pluggy(Net n, Net.Keys k) { net = n; keys = k; }
    public boolean connected() { return keys.get("pluggy:id").matches(UUID) && !keys.get("pluggy:segredo").isEmpty() && !keys.get("pluggy:itens").isEmpty(); }
    public void forget() { for (String k : new String[]{"id", "segredo", "itens", "desde", "ultima"}) keys.put("pluggy:" + k, ""); }
    /** Checks what was typed. Empty when it is well formed; never repeats what was typed. */
    public static String problem(String id, String secret, String items) {
        if (!id.trim().matches(UUID)) return "O Client ID não está completo. Ele tem 36 letras, números e traços."; if (!secret.trim().matches("pluggy_sk_\\S{20,120}|" + UUID)) return "O Client Secret não está completo. Copie inteiro."; if (id.trim().equals(secret.trim())) return "O Client ID e o Client Secret estão iguais. São dois códigos diferentes.";
        String[] p = items.trim().split("[\\s,;]+"); if (items.trim().isEmpty()) return "Falta o Item ID da conexão do banco."; for (String x : p) if (!x.matches(UUID)) return "Um Item ID não está completo. Se forem vários bancos, separe por vírgula."; return p.length > 10 ? "São no máximo 10 bancos." : "";
    }
    public void save(String id, String secret, String items, LocalDate today) { keys.put("pluggy:id", id.trim()); keys.put("pluggy:segredo", secret.trim()); keys.put("pluggy:itens", String.join(",", items.trim().split("[\\s,;]+"))); keys.put("pluggy:desde", today.toString()); keys.put("pluggy:ultima", ""); }
    /** Days left before the secret expires, counted from the day it was typed here; the real date is in the site of Pluggy. */
    public long left(LocalDate today) { try { return SECRET_DAYS - ChronoUnit.DAYS.between(LocalDate.parse(keys.get("pluggy:desde")), today); } catch (RuntimeException e) { return SECRET_DAYS; } }

    private String key() throws IOException {
        Map<String,Object> b = new LinkedHashMap<>(); b.put("clientId", keys.get("pluggy:id")); b.put("clientSecret", keys.get("pluggy:segredo")); Map<String,String> h = new LinkedHashMap<>(); h.put("Content-Type", "application/json"); h.put("Accept", "application/json");
        Net.Reply r = net.call(API + "/auth", h, Json.write(b)); if (r.code == 401 && r.text.contains("CLIENT_SECRET_EXPIRED")) throw new Net.Stop("O segredo da Pluggy venceu. Ele vale 180 dias. Gere outro no site da Pluggy e conecte o banco de novo.");
        if (r.code == 400 || r.code == 401 || r.code == 403) throw new Net.Stop("A Pluggy recusou os códigos. Confira o Client ID e o Client Secret."); Map<String,Object> m = r.code == 200 ? Json.object(r.text) : null; String k = m == null ? "" : Json.str(m.get("apiKey")); if (k.isEmpty()) throw new Net.Stop(busy(r)); return k;
    }
    private static String busy(Net.Reply r) { return r.code == 429 ? "A Pluggy pediu para esperar um pouco. Tente de novo daqui a alguns minutos." : "A Pluggy não respondeu agora (código " + r.code + "). Tente de novo mais tarde."; }
    private Map<String,Object> get(String path, String key) throws IOException {
        Map<String,String> h = new LinkedHashMap<>(); h.put("X-API-KEY", key); h.put("Accept", "application/json"); Net.Reply r = net.call(API + path, h, null); if (r.code == 404) throw new Net.Stop("A Pluggy não encontrou esta conexão. Confira o Item ID no site da Pluggy."); if (r.code == 401 || r.code == 403) throw new Net.Stop("A Pluggy não liberou esta conexão. No site da Pluggy, em Acesso via API, marque o banco."); Map<String,Object> m = r.code == 200 ? Json.object(r.text) : null; if (m == null) throw new Net.Stop(busy(r)); return m;
    }
    /** Movements since the last reading, with a few days of overlap; the first time, 90 days. */
    public LocalDate from(LocalDate today) { try { LocalDate l = LocalDate.parse(keys.get("pluggy:ultima")).minusDays(10); return l.isBefore(today.minusDays(365)) ? today.minusDays(365) : l; } catch (RuntimeException e) { return today.minusDays(90); } }
    public void read(LocalDate today) { keys.put("pluggy:ultima", today.toString()); }

    public Result statements(LocalDate from, LocalDate to) throws IOException {
        if (!connected()) throw new Net.Stop("Nenhum banco conectado. Em Finanças, Importar extrato, toque em Conectar banco."); String key = key(); Result out = new Result();
        for (String item : keys.get("pluggy:itens").split(",")) {
            Map<String,Object> i = get("/items/" + item, key); String bank = Json.str(Json.map(i.get("connector")).get("name")); if (bank.isEmpty()) bank = "banco"; String state = Json.str(i.get("status")), code = Json.str(Json.map(i.get("error")).get("code"));
            // An expired authorization answers with empty lists: said here, or it would look like a month without movement.
            if (code.equals("USER_AUTHORIZATION_EXPIRED") || state.equals("LOGIN_ERROR")) { out.notes.add("A autorização de " + bank + " venceu. Renove no site da Pluggy."); continue; }
            if (state.equals("OUTDATED") || state.equals("WAITING_USER_INPUT")) out.notes.add(bank + " não atualizou da última vez; os dados podem estar atrasados.");
            for (Object o : Json.list(get("/accounts?itemId=" + item, key).get("results"))) {
                Map<String,Object> a = Json.map(o); String id = Json.str(a.get("id")); if (!id.matches(UUID)) continue;
                // The card's bill already leaves the bank account: reading both would count the same money twice.
                if (!"BANK".equals(Json.str(a.get("type")))) { String n = "Cartão de " + bank + " ficou de fora, porque a fatura já aparece na conta."; if (!out.notes.contains(n)) out.notes.add(n); continue; }
                Statement s = account(id, bank, from, to, key); out.list.add(s);
            }
        }
        return out;
    }
    private Statement account(String id, String bank, LocalDate from, LocalDate to, String key) throws IOException {
        Statement s = new Statement(); s.name = bank + ", Open Finance"; StringBuilder b = new StringBuilder("<OFX><ORG>" + safe(bank) + "\n<CURDEF>BRL\n<BANKID>pluggy\n<ACCTID>" + id + "\n"); String path = "/v2/transactions?accountId=" + id + "&dateFrom=" + from + "&dateTo=" + to; java.util.Set<String> had = new java.util.HashSet<>(); int page = 0;
        while (true) {
            Map<String,Object> m = get(path, key);
            for (Object o : Json.list(m.get("results"))) {
                Map<String,Object> t = Json.map(o); String n = Json.str(t.get("id")), cur = Json.str(t.get("currencyCode")), kind = Json.str(t.get("type")); if (!had.add(n)) continue; if (Json.str(t.get("status")).equals("PENDING")) { s.pending++; continue; } if (!cur.isEmpty() && !cur.equals("BRL")) { s.foreign++; continue; }
                LocalDate d = day(Json.str(t.get("date"))); Object v = t.get("amount"); if (d == null || n.isEmpty() || !(v instanceof Number) || !kind.matches("DEBIT|CREDIT")) { s.unsure++; continue; } long c = Math.abs(new java.math.BigDecimal(v.toString()).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValue()); if (c == 0) continue; if (kind.equals("DEBIT")) c = -c;
                String what = Json.str(t.get("descriptionRaw")); if (what.isEmpty()) what = Json.str(t.get("description"));
                b.append("<STMTTRN><DTPOSTED>").append(d.toString().replace("-", "")).append("\n<TRNAMT>").append(java.math.BigDecimal.valueOf(c, 2).toPlainString()).append("\n<FITID>").append(safe(n)).append("\n<MEMO>").append(safe(what)).append("\n</STMTTRN>\n"); s.count++;
            }
            String next = Json.str(m.get("next")); int at = next.indexOf("after="); if (next.isEmpty() || at < 0) break; String after = next.substring(at + 6).split("&")[0]; if (!after.matches("[A-Za-z0-9%._~+/=-]{1,600}")) throw new Net.Stop("A Pluggy respondeu de um jeito que não reconheci. Nada foi lançado.");
            // Never a statement by halves that looks whole.
            if (++page >= PAGES) throw new Net.Stop("São movimentos demais de uma vez. Peça um período menor."); path = "/v2/transactions?accountId=" + id + "&dateFrom=" + from + "&dateTo=" + to + "&after=" + after;
        }
        s.ofx = b.append("</OFX>").toString(); return s;
    }
    /** The day in Brazil. Midnight in UTC is how a date without time is written, so it is not moved to the day before. */
    static LocalDate day(String s) { try { if (s.length() == 10) return LocalDate.parse(s); if (s.contains("T00:00:00")) return LocalDate.parse(s.substring(0, 10)); return Instant.parse(s).atZone(HERE).toLocalDate(); } catch (RuntimeException e) { return null; } }
    private static String safe(String s) { return s.replaceAll("[<>\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim(); }
}
