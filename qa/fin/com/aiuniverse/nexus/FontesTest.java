package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import com.aiuniverse.nexus.core.business.link.Net;
import com.aiuniverse.nexus.core.fin.Fin;
import com.aiuniverse.nexus.core.fontes.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
/** Bank by Open Finance and bills of Gmail and Drive, with a pretend Pluggy and a pretend script. Every name, value and code is invented. */
public final class FontesTest {
    static int n = 0; static void ok(boolean x, String m) { n++; if (!x) throw new AssertionError(m); }
    static final String ID = "11111111-1111-4111-8111-111111111111", SEC = "pluggy_sk_" + "a".repeat(46), IT = "22222222-2222-4222-8222-222222222222", AC = "33333333-3333-4333-8333-333333333333", CC = "44444444-4444-4444-8444-444444444444";
    static final class Keys implements Net.Keys { final Map<String,String> m = new HashMap<>(); public String get(String k) { return m.getOrDefault(k, ""); } public void put(String k, String v) { m.put(k, v); } }
    static final class Web implements Net {
        final List<String> asked = new ArrayList<>(); String status = "UPDATED", error = "null"; boolean expired, refuse, down; int pages = 1; final Map<String,String> files = new LinkedHashMap<>(); String wrong = "";
        static String tx(int i, String day, String type, String amount, String what, String more) { return "{\"id\":\"t" + i + "\",\"date\":\"" + day + "\",\"type\":\"" + type + "\",\"amount\":" + amount + ",\"descriptionRaw\":\"" + what + "\",\"currencyCode\":\"BRL\",\"status\":\"POSTED\"" + more + "}"; }
        public Reply call(String url, Map<String,String> h, String form) throws IOException {
            asked.add((form == null ? "GET " : "POST ") + url); if (down) throw new IOException("sem rede");
            if (url.startsWith("https://script.google.com/")) { Map<String,Object> b = Json.object(form); if (!"k".repeat(64).equals(b.get("chave"))) return new Reply(302, "https://script.googleusercontent.com/r?x=no", 0); return new Reply(302, "https://script.googleusercontent.com/r?x=" + b.get("acao") + "&id=" + b.get("id"), 0); }
            if (url.contains("googleusercontent")) { ok(form == null, "a segunda parte não leva a chave"); String x = url.replaceAll(".*x=(\\w+).*", "$1"); if (x.equals("no")) return new Reply(200, "{\"formato\":\"onira-pessoal-1\",\"erro\":\"recusado\"}", 0);
                if (x.equals("lista")) { StringBuilder s = new StringBuilder(); for (String k : files.keySet()) s.append(s.length() == 0 ? "" : ",").append("{\"id\":\"").append(k).append("\",\"nome\":\"").append(k.substring(2)).append(".pdf\",\"de\":\"Fornecedor Exemplo\",\"dia\":\"2027-01-04\"}"); return new Reply(200, "{\"formato\":\"onira-pessoal-1\",\"itens\":[" + s + "]}", 0); }
                String t = files.get(url.replaceAll(".*&id=", "")); return new Reply(200, "{\"formato\":\"onira-pessoal-1\",\"dados\":\"" + Base64.getEncoder().encodeToString(("%PDF" + t).getBytes(StandardCharsets.UTF_8)) + "\"}", 0); }
            ok(url.startsWith("https://api.pluggy.ai/"), "endereço: " + url); String p = url.substring(21);
            if (p.equals("/auth")) { ok("application/json".equals(h.get("Content-Type")), "tipo do pedido"); return expired ? new Reply(401, "{\"code\":\"CLIENT_SECRET_EXPIRED\"}", 0) : refuse ? new Reply(401, "{}", 0) : new Reply(200, "{\"apiKey\":\"K\"}", 0); }
            ok(form == null && "K".equals(h.get("X-API-KEY")), "só leitura, com a chave de duas horas");
            if (p.startsWith("/items/")) return new Reply(200, "{\"connector\":{\"name\":\"Nubank\"},\"status\":\"" + status + "\",\"error\":" + error + "}", 0);
            if (p.startsWith("/accounts")) return new Reply(200, "{\"results\":[{\"id\":\"" + AC + "\",\"type\":\"BANK\"},{\"id\":\"" + CC + "\",\"type\":\"CREDIT\"}]}", 0);
            if (!p.contains("after=")) return new Reply(200, "{\"results\":[" + tx(1, "2027-01-04T00:00:00.000Z", "CREDIT", "150.5", "Pix recebido <b> Fulana Exemplo", "") + "," + tx(2, "2027-01-03T01:30:00.000Z", "DEBIT", "-40", "Conta de luz", "") + "," + tx(3, "2027-01-04T12:00:00.000Z", "DEBIT", "-9", "Compra pendente", "").replace("POSTED", "PENDING") + "," + tx(4, "2027-01-04T12:00:00.000Z", "DEBIT", "-5", "Compra fora", "").replace("BRL", "USD") + "," + tx(5, "2027-01-04T12:00:00.000Z", "TALVEZ", "-5", "Sem tipo", "") + "],\"next\":" + (pages > 1 ? "\"?accountId=" + AC + "&after=abc%3D\"" : "null") + "}", 0);
            return new Reply(200, "{\"results\":[" + tx(1, "2027-01-04T00:00:00.000Z", "CREDIT", "150.5", "repetido entre páginas", "") + "," + tx(6, "2027-01-02T12:00:00.000Z", "DEBIT", "20", "Mercado Exemplo", "") + "],\"next\":" + (pages > 2 ? "\"?after=abc\"" : "null") + "}", 0);
        }
    }
    static Bench env; static Web web; static Keys keys; static Fin fin; static Store.Ram store; static Core core; static Fontes f; static boolean agree, here; static final List<String> questions = new ArrayList<>(), entered = new ArrayList<>(); static String twin = "";
    static void fresh() {
        env = new Bench(new TestEnv()) { @Override public boolean confirm(String t) { questions.add(t); return agree; } }; web = new Web(); keys = new Keys(); store = new Store.Ram(); agree = here = true; questions.clear(); entered.clear(); twin = "";
        fin = new Fin(new Store.Ram(), new Fin.Port() { public LocalDateTime now() { return env.now(); } public String remind(String a, String b, LocalDate c, LocalTime d) { return ""; } public void forget(String i) {} public List<Object> orders(LocalDate a, LocalDate b) { return new ArrayList<>(); } });
        f = new Fontes(env, new Fontes.Port() {
            public String statement(String name, String ofx) { Map<String,Object> p = fin.preview(name, ofx); List<Object> pick = new ArrayList<>(); for (Object o : Json.list(p.get("linhas"))) { Map<String,Object> r = Json.map(o); if (!Boolean.TRUE.equals(r.get("ja_importada")) && r.get("possivel_repetida") == null) pick.add(r.get("i")); } if (pick.isEmpty()) return "nada novo."; if (!agree) return "não lancei."; return "lancei " + fin.commit(Json.str(p.get("id")), pick).get("gravadas") + "."; }
            public String pdf(byte[] b) { String t = new String(b, StandardCharsets.UTF_8).substring(4); return t.equals("SENHA") ? null : t; } public String twin(Anexo.Facts x) { return twin; } public String enter(Anexo.Facts x) { entered.add(x.kind + " " + x.value + " " + x.day); return ""; } public boolean present() { return here; }
        }, store, web, keys); core = new Core(env, new Store.Ram()); core.learnField(f);
    }
    static String say(String t) throws Exception { env.clock += 10_000; Core.Answer r = core.handle(t, true); ok(r.handled && r.forAi.isEmpty(), t + " não ficou no tablet"); for (Receipt c : r.result.receipts) ok(c.act.tool.startsWith("fin_"), "resposta com dinheiro fica privada"); return r.text; }
    static List<Object> lines() { return Json.list(fin.handle(new HashMap<>(Map.of("op", "view"))).get("linhas")); }
    public static void main(String[] a) throws Exception {
        ok(Pluggy.problem(ID, SEC, IT + ", " + AC).isEmpty(), "códigos certos"); ok(!Pluggy.problem("x", SEC, IT).isEmpty() && !Pluggy.problem(ID, "senha123", IT).isEmpty() && !Pluggy.problem(ID, SEC, "").isEmpty() && !Pluggy.problem(ID, ID, IT).isEmpty(), "códigos errados"); ok(!Pluggy.problem(ID, "senha123", IT).contains("senha123"), "não repete o que foi digitado");
        fresh(); ok(say("atualize meu extrato do banco").contains("Conectar banco"), "sem conectar, diz como"); ok(web.asked.isEmpty(), "sem conectar não chama ninguém");
        f.bank.save(ID, SEC, IT, LocalDate.of(2027, 1, 1)); String r = say("puxe o extrato do banco"); ok(r.contains("lancei 2.") && r.contains("Cartão de Nubank ficou de fora") && r.contains("1 movimento ainda está pendente") && r.contains("2 em outra moeda"), r);
        ok(web.asked.get(3).contains("dateFrom=2026-10-07&dateTo=2027-01-05"), "90 dias na primeira vez: " + web.asked.get(3)); for (String u : web.asked) ok(u.startsWith("GET ") || u.equals("POST https://api.pluggy.ai/auth"), u);
        String l = Json.write(lines()); ok(lines().size() == 2 && l.contains("15050") && l.contains("4000") && l.contains("\"2027-01-02\"") && l.contains("\"2027-01-04\""), "valor, sinal e dia do Brasil: " + l); ok(!l.contains("<b>") && !l.contains("Compra pendente"), "texto limpo e pendente fora");
        web.asked.clear(); r = say("atualize meu extrato do banco"); ok(r.contains("nada novo") && lines().size() == 2, "ler de novo não repete: " + r); ok(web.asked.get(3).contains("dateFrom=2026-12-26"), "depois, só o que falta com folga de 10 dias: " + web.asked.get(3));
        web.pages = 2; r = say("sincronize o open finance"); ok(r.contains("lancei 1.") && lines().size() == 3, "segunda página entra e o repetido entre páginas não: " + r); web.pages = 3; ok(say("atualize meu extrato do banco").contains("período menor") && lines().size() == 3, "extrato sem fim não entra pela metade"); System.out.println("PASS extrato do banco: sinal, dia, páginas, pendente, moeda, cartão e repetição");
        web.pages = 1; web.status = "LOGIN_ERROR"; web.error = "{\"code\":\"USER_AUTHORIZATION_EXPIRED\"}"; r = say("atualize meu extrato do banco"); ok(r.contains("venceu") && !r.contains("nenhum movimento"), "autorização vencida é dita: " + r); web.expired = true; r = say("atualize meu extrato do banco"); ok(r.contains("180 dias"), r); web.expired = false; web.refuse = true; r = say("atualize meu extrato do banco"); ok(r.contains("recusou") && !r.contains(SEC) && !r.contains(ID), r); web.down = true; ok(say("atualize meu extrato do banco").contains("Sem resposta da internet"), "sem rede");
        fresh(); f.bank.save(ID, SEC, IT, LocalDate.of(2026, 7, 20)); ok(say("atualize meu extrato do banco").contains("vence em cerca de 11 dias"), "aviso antes de vencer"); f.bank.forget(); ok(!f.bank.connected() && keys.m.values().stream().allMatch(String::isEmpty), "desligar apaga tudo");
        // what was typed by hand or came from a file is pointed out, never doubled in silence
        fresh(); fin.commit(Json.str(fin.preview("arquivo", "<OFX><BANKID>1\n<ACCTID>9\n<STMTTRN><DTPOSTED>20270104\n<TRNAMT>150.50\n<FITID>z\n<MEMO>Pix recebido Fulana Exemplo\n</STMTTRN></OFX>").get("id")), null); f.bank.save(ID, SEC, IT, env.now().toLocalDate()); r = say("atualize meu extrato do banco"); ok(r.contains("lancei 1.") && lines().size() == 2, "o mesmo Pix, vindo de arquivo, não entra de novo: " + r); System.out.println("PASS vencimento, recusa, sem internet, desligar e o que já veio por arquivo");

        String bill = "Boleto\nBeneficiário: Fornecedor Exemplo Ltda\nVencimento: 20/01/2027\nValor do documento R$ 320,45\n", note = "Texto qualquer sem valor";
        fresh(); ok(say("procure boletos no meu e-mail").contains("Conectar Google"), "sem conectar, diz como"); ok(Google.code("ONIRA1|https://script.google.com/macros/s/" + "A".repeat(30) + "/exec|" + "k".repeat(64), "").length == 1 && Google.code("ONIRA2||" + "k".repeat(64), "").length == 1 && Google.code("ONIRA2|https://mau.example/exec|" + "k".repeat(64), "").length == 1, "códigos errados");
        String[] c = Google.code(" ONIRA2|https://script.google.com/macros/s/" + "A".repeat(30) + "/exec|" + "k".repeat(64) + "\n", ""); ok(c.length == 2, "código certo"); f.google.save(c[0], c[1]); web.files.put("g:abc12:1", bill); web.files.put("d:arquivo9", note); web.files.put("g:abc13:1", "SENHA");
        r = say("procure boletos no meu gmail e no drive"); ok(questions.size() == 1 && questions.get(0).contains("R$ 320,45") && questions.get(0).contains("20/01/2027"), "pergunta com valor e vencimento: " + questions + r); ok(r.contains("Lancei 1 conta") && r.contains("arquivo9") && entered.toString().equals("[BOLETO 32045 2027-01-20]"), r + entered); questions.clear(); ok(say("tem algum boleto novo no gmail").contains("Não achei") && questions.isEmpty(), "o que já foi visto não volta");
        fresh(); f.google.save(c[0], c[1]); web.files.put("g:abc12:1", bill); agree = here = false; say("procure boletos no meu gmail"); ok(entered.isEmpty(), "sem sim não lança"); agree = here = true; twin = "conta, R$ 320,45"; r = say("procure boletos no meu gmail"); ok(questions.size() == 2 && questions.get(1).startsWith("Atenção: já existe") && entered.size() == 1, "sem ninguém na tela não vale como não: " + questions);
        f.google.save(c[0], "z".repeat(64)); r = say("procure boletos no meu gmail"); ok(r.contains("recusou") && !r.contains("zzz"), r); System.out.println("PASS boletos do Gmail e do Drive: um sim por conta, repetido avisado, senha e dúvida ditas, visto não volta");
        // the only way out refuses everything that is not reading
        for (String u : new String[]{"https://api.pluggy.ai/items/" + IT, "https://api.pluggy.ai/payments/requests", "https://api.pluggy.ai/connect_token"}) try { Net.WEB.call(u, new HashMap<>(), "{}"); ok(false, u); } catch (Net.Stop e) { ok(true, u); }
        for (String u : new String[]{"https://api.pluggy.ai/payments/requests", "http://api.pluggy.ai/accounts", "https://api.pluggy.ai.mau.example/accounts", "https://api.pluggy.ai:444/accounts"}) try { Net.WEB.call(u, new HashMap<>(), null); ok(false, u); } catch (Net.Stop e) { ok(true, u); }
        ok(!Sigilo.personal("meu segredo é " + SEC).contains("pluggy_sk_"), "segredo escrito na conversa não segue"); for (String t : new String[]{"abra o extrato", "como é um boleto", "quanto gastei no banco", "me manda um email", "pague o boleto do banco"}) { Act x = f.read(t, true); ok(x == null, t + " → " + x); }
        System.out.println("PASS FontesTest: " + n + " verificações");
    }
}
