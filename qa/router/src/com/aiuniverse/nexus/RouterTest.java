package com.aiuniverse.nexus;
import org.json.*;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.*;
import com.sun.net.httpserver.*;

/** The real router and network code against stand-in providers on this machine (names point to 127.0.0.1). */
public class RouterTest {
    static final List<String> hits = Collections.synchronizedList(new ArrayList<>()); static volatile String mode = "", seenCf = ""; static final Set<Integer> ports = ConcurrentHashMap.newKeySet();
    static void is(boolean b, String m) { if (!b) throw new AssertionError(m + " · " + hits); System.out.println("PASS " + m); }
    static JSONArray ask(String t) throws Exception { return new JSONArray().put(new JSONObject().put("role", "user").put("content", t)); }
    static void send(HttpExchange x, int code, String type, String body) throws Exception { byte[] b = body.getBytes("UTF-8"); x.getResponseHeaders().set("Content-Type", type); x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close(); }
    static volatile int cfHttp = 0, cfCode = 0; static volatile String cfOnly = "", cfUser = "active", cfAccount = ""; static volatile boolean cfUsage = true;
    static JSONObject cf(AiRouter r) throws Exception { JSONArray p = r.describe(); for (int i = 0; i < p.length(); i++) if (p.getJSONObject(i).getString("id").equals("cloudflare")) return p.getJSONObject(i); return null; }
    static void cloudflare(android.content.Context ctx, Vault v) throws Exception {
        String acc = "0123456789abcdef0123456789abcdef", tok = "token_de_teste_123456789012345678901", big = "@cf/openai/gpt-oss-120b", small = "@cf/openai/gpt-oss-20b"; AiRouter r = new AiRouter(ctx, v); AiRouter.Reply x;
        for (String[] b : new String[][]{{"", tok}, {acc, ""}, {"curto", tok}, {acc, acc}, {acc, "curto"}}) try { r.saveCloud(b[0], b[1]); is(false, "x"); } catch (IllegalArgumentException e) { if (v.has("ai:cloudflare") || v.has("ai:cloudflare:conta")) is(false, "guardou pela metade"); } System.out.println("PASS Cloudflare: campo faltando ou trocado é recusado e nada é guardado");
        is(!cf(r).getBoolean("ready") && !r.any(), "sem os dois campos não conta como pronta");
        r.saveCloud(acc, tok); is(v.get("ai:cloudflare:conta").equals(acc) && v.get("ai:cloudflare").equals(tok) && cf(r).getBoolean("ready"), "conta e token em dois segredos do cofre"); r.saveCloud("", tok + "9"); is(v.get("ai:cloudflare:conta").equals(acc) && v.get("ai:cloudflare").endsWith("9"), "trocar só o token mantém a conta"); r.saveCloud("", tok);
        hits.clear(); x = r.chat(ask("oi"), "rapida"); is(hits.equals(Arrays.asList("cloudflare:" + small)) && seenCf.equals("/client/v4/accounts/" + acc + "/ai/v1/chat/completions Bearer " + tok), "endereço com a conta e só o token no cabeçalho");
        is(cf(r).getJSONObject("quota").getInt("used") == 21, "consumo pelos tokens informados: 1000 e 100 = 21 neurons");
        String t = r.test("cloudflare"); is(t.contains("aprovados") && cf(r).getJSONObject("diag").getBoolean("ok") && !hits.toString().contains("verify"), "teste real aprova conexão, conta e token com um só pedido");
        // cada recusa vira um diagnóstico, sem repetir o segredo
        cfHttp = 401; cfCode = 10000; hits.clear(); t = r.test("cloudflare"); is(t.contains("válido") && t.contains("mesma conta") && hits.contains("verify:pessoa") && !t.contains(tok) && !t.contains(acc), "token bom com conta errada ou sem permissão");
        cfUser = ""; t = r.test("cloudflare"); is(t.contains("não reconhecido") && hits.contains("verify:conta"), "token errado"); cfAccount = "expired"; t = r.test("cloudflare"); is(t.contains("venceu"), "token vencido"); cfAccount = ""; cfUser = "active";
        cfHttp = 404; cfCode = 7003; t = r.test("cloudflare"); is(t.contains("Account ID não encontrado") && t.contains("404/7003") && !cf(r).getJSONObject("diag").getBoolean("ok"), "conta inexistente");
        // modelo pago ou retirado: troca por outro gratuito, nunca pela versão paga
        r.saveCloud("", ""); cfHttp = 403; cfCode = 5035; cfOnly = "-20b"; hits.clear(); x = r.chat(ask("oi"), "rapida"); is(x.model.equals(big) && hits.equals(Arrays.asList("cloudflare:" + small, "cloudflare:" + big)), "modelo que exige plano pago é trocado por outro grátis"); hits.clear(); r.chat(ask("oi"), "rapida"); is(hits.equals(Arrays.asList("cloudflare:" + big)), "e não volta a ser pedido");
        r.allowPaid(true); r.pin("cloudflare", "rapida", "@cf/moonshotai/kimi-k2.6"); ctx.getSharedPreferences("nexus_ai", 0).edit().putString("pin:cloudflare:rapida", "@cf/zai-org/glm-5.2").apply(); hits.clear(); r.chat(ask("oi"), "rapida"); is(hits.stream().allMatch(h -> h.contains("gpt-oss")) && r.models("cloudflare").getJSONArray("models").toString().indexOf("kimi") < 0, "modelo pago não entra nem escolhido à mão"); r.pin("cloudflare", "rapida", ""); r.allowPaid(false);
        // cota
        cfCode = 0; cfOnly = ""; r.saveCloud("", ""); cfUsage = false; int before = cf(r).getJSONObject("quota").getInt("used"); r.chat(ask("oi"), "rapida"); is(cf(r).getJSONObject("quota").getInt("used") >= before + 40, "sem contagem de tokens, vale o máximo reservado"); cfUsage = true;
        cfHttp = 429; cfCode = 3040; before = cf(r).getJSONObject("quota").getInt("used"); try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (IllegalStateException e) { is(e.getMessage().contains("sem capacidade") && cf(r).getJSONObject("quota").getInt("used") == before, "falta de capacidade não gasta cota"); }
        cfCode = 3036; r.saveCloud("", ""); try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (IllegalStateException e) { is(e.getMessage().contains("21h"), "cota encerrada diz quando volta"); }
        cfCode = 0; r = new AiRouter(ctx, v); hits.clear(); try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (IllegalStateException e) { is(hits.isEmpty() && cf(r).getBoolean("resting"), "cota encerrada: nenhum pedido sai, nem depois de reiniciar"); } t = r.test("cloudflare"); is(hits.isEmpty() && t.contains("cobrança"), "o teste também respeita a trava");
        v.put("ai:gemini", "k"); hits.clear(); x = r.chat(ask("oi"), "rapida"); is(x.provider.equals("Gemini") && hits.stream().noneMatch(h -> h.startsWith("cloudflare")), "outra IA assume"); v.put("ai:gemini", "");
        ctx.getSharedPreferences("nexus_ai", 0).edit().putString("cf:cdef:day", com.aiuniverse.nexus.core.Nuvem.day(System.currentTimeMillis())).putLong("cf:cdef:used", 8_990_000L).apply(); hits.clear(); try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (IllegalStateException e) { is(hits.isEmpty(), "pedido que poderia passar do limite não sai"); }
        ctx.getSharedPreferences("nexus_ai", 0).edit().putString("cf:cdef:day", "2020-01-01").apply(); r.chat(ask("oi"), "rapida"); is(cf(r).getJSONObject("quota").getInt("used") == 21, "dia novo, cota nova");
        r.save("cloudflare", "", "", ""); is(!v.has("ai:cloudflare") && !v.has("ai:cloudflare:conta") && !cf(r).has("quota"), "remover apaga os dois");
        v.put("ai:cloudflare", acc + ":" + tok); r = new AiRouter(ctx, v); is(v.get("ai:cloudflare").equals(tok) && v.get("ai:cloudflare:conta").equals(acc) && cf(r).getBoolean("ready"), "chave antiga, conta:token, é separada sozinha"); r.save("cloudflare", "", "", "");
        v.put("ai:cloudflare", tok); r = new AiRouter(ctx, v); is(!cf(r).getBoolean("ready") && cf(r).getBoolean("missing"), "só o token guardado avisa que falta a conta"); v.put("ai:cloudflare", "");
    }
    /** Smart Fallback inside the real router: the Claude plan and charged APIs only with a yes, steps told, learning kept, and the second image tool. */
    static void fallback(android.content.Context ctx, Vault v) throws Exception {
        for (String id : new String[]{"groq","gemini","nvidia","openrouter","deepseek","cerebras","mistral","cloudflare"}) v.put("ai:" + id, ""); v.put("ai:cloudflare:conta", "");
        v.put("ai:groq", "k"); AiRouter r = new AiRouter(ctx, v); int[] pc = {0}; AiRouter.PcModel claude = new AiRouter.PcModel() { public AiRouter.Reply chat(JSONArray m, String k) { pc[0]++; return new AiRouter.Reply("do Claude", "Claude", "pc"); } public boolean available() { return true; } }; r.pc = claude;
        String frase = "Não consegui responder pelas ferramentas gratuitas disponíveis. Posso consultar o Claude utilizando sua franquia?";
        mode = "caiu"; hits.clear(); try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (AiRouter.Autorizar e) { is(e.getMessage().equals(frase) && pc[0] == 0, "grátis esgotado: pergunta antes de usar a franquia do Claude e não usa sozinha · " + e.getMessage()); }
        is(hits.stream().filter(h -> h.startsWith("groq:")).count() == 2, "erro 500 rápido: a mesma IA tenta mais uma vez, só uma");
        String[] asked = {""}; r.perguntar = q -> { asked[0] = q; return true; }; AiRouter.Reply x = r.chat(ask("oi"), "rapida"); is(x.text.equals("do Claude") && pc[0] == 1 && asked[0].equals(frase), "com o sim, o Claude responde uma vez");
        r.perguntar = q -> { throw new AssertionError("perguntou de novo"); }; r.chat(ask("oi"), "rapida"); is(pc[0] == 2, "o sim vale por meia hora, para aquela conta");
        r = new AiRouter(ctx, v); r.pc = claude; r.perguntar = q -> false; try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (AiRouter.Autorizar e) { is(pc[0] == 2, "um não não gasta nada"); }
        r.prefer("pc"); mode = ""; hits.clear(); r.chat(ask("oi"), "rapida"); is(pc[0] == 3 && hits.isEmpty(), "Claude escolhido como preferido vem primeiro, sem pergunta"); r.prefer("pc");
        v.put("ai:groq", ""); r = new AiRouter(ctx, v); r.pc = claude; r.chat(ask("oi"), "rapida"); is(pc[0] == 4, "Claude como única IA ligada responde sem pergunta");
        v.put("ai:groq", "k"); v.put("ai:deepseek", "k"); r = new AiRouter(ctx, v); mode = "caiu"; hits.clear();
        try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (AiRouter.Autorizar e) { is(e.getMessage().endsWith("Posso consultar o DeepSeek, que cobra por uso na sua conta?") && hits.stream().noneMatch(h -> h.startsWith("deepseek")), "API cobrada: diz que cobra e não chama · " + e.getMessage()); }
        v.put("ai:deepseek", ""); mode = ""; List<com.aiuniverse.nexus.core.Etapa> passos = new CopyOnWriteArrayList<>(); r.ouvinte = passos::add; r.tarefa = "t-1"; r.chat(ask("um pedido pessoal qualquer"), "rapida");
        is(passos.size() == 3 && passos.get(1).tipo == com.aiuniverse.nexus.core.Etapa.Tipo.FERRAMENTA && passos.get(1).ferramenta.equals("Groq") && passos.get(2).tipo == com.aiuniverse.nexus.core.Etapa.Tipo.CONCLUIDO && passos.get(2).tarefa.equals("t-1"), "etapas reais vão para o ouvinte");
        String log = ctx.getSharedPreferences("nexus_ai", 0).getString("aprendizado", ""); is(log.contains("\"tarefas\"") && !log.contains("pedido pessoal"), "aprendizado guardado sem a conversa");
        // Image: Cloudflare as the second tool, inside the same quota and lock.
        String acc = "0123456789abcdef0123456789abcdef", tok = "token_de_teste_123456789012345678901"; r.saveCloud(acc, tok); hits.clear(); cfCode = 0; cfOnly = "";
        List<com.aiuniverse.nexus.core.Fallback.Opcao> ops = r.opcoesImagem(); StringBuilder pr = new StringBuilder(); for (com.aiuniverse.nexus.core.Fallback.Opcao o : ops) pr.append(o.id).append('=').append(o.pronta).append(' ');
        is(pr.toString().contains("nvidia/imagem=false") && pr.toString().contains("cloudflare/imagem=true") && pr.toString().contains("gemini/imagem=false") && pr.toString().contains("cloudflare/imagem2=false"), "opções de imagem com o estado real: " + pr);
        int before = cf(r).getJSONObject("quota").getInt("used"); byte[] img = r.cloudImage("um gato de chapéu");
        is(new String(img, "UTF-8").equals("JPEGTESTE") && hits.equals(Arrays.asList("cloudflare:imagem:@cf/black-forest-labs/flux-1-schnell:4:um gato de chapéu")) && cf(r).getJSONObject("quota").getInt("used") == before + 173, "imagem da Cloudflare: modelo grátis, 4 passos, 173 neurons reservados");
        cfCode = 3036; cfHttp = 429; cfOnly = "imagem"; try { r.cloudImage("outro"); is(false, "x"); } catch (com.aiuniverse.nexus.core.Fallback.Falhou e) { is(e.tipo == com.aiuniverse.nexus.core.Etapa.Falha.LIMITE && e.ate > System.currentTimeMillis(), "cota da Cloudflare acabou: limite com hora de volta"); }
        hits.clear(); try { r.cloudImage("mais um"); is(false, "x"); } catch (com.aiuniverse.nexus.core.Fallback.Falhou e) { is(hits.isEmpty() && e.tipo == com.aiuniverse.nexus.core.Etapa.Falha.LIMITE, "e nenhum pedido sai depois"); }
        cfCode = 0; cfOnly = ""; r.save("cloudflare", "", "", ""); v.put("ai:groq", "");
    }
    /** "Só a minha base" (core/SoBase): with the lock closed, the real router and network code send nothing, not even to the computer. */
    static void soBase(android.content.Context ctx, Vault v) throws Exception {
        for (String id : new String[]{"groq","gemini","nvidia","openrouter","deepseek","cerebras","mistral","cloudflare"}) v.put("ai:" + id, "");
        v.put("ai:groq", "k"); v.put("ai:gemini", "k"); mode = ""; AiRouter r = new AiRouter(ctx, v); int[] pc = {0};
        r.pc = new AiRouter.PcModel() { public AiRouter.Reply chat(JSONArray m, String k) { pc[0]++; return new AiRouter.Reply("do Claude", "Claude", "pc"); } public boolean available() { return true; } };
        r.prefer("pc"); hits.clear(); int antes = com.aiuniverse.nexus.core.SoBase.barradas();
        try (com.aiuniverse.nexus.core.SoBase.Janela j = com.aiuniverse.nexus.core.SoBase.fechar()) {
            try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (com.aiuniverse.nexus.core.SoBase.Bloqueado e) { is(pc[0] == 0 && hits.isEmpty(), "só base: nem IA na internet nem o Claude do computador"); }
            try { Http.request("https://api.groq.com/openai/v1/models", null, null, 3000, 1000); is(false, "x"); } catch (com.aiuniverse.nexus.core.SoBase.Bloqueado e) { is(hits.isEmpty(), "só base: pedido https não sai"); }
            try { Http.page("https://api.groq.com/openai/v1/models", 1000); is(false, "x"); } catch (com.aiuniverse.nexus.core.SoBase.Bloqueado e) { is(hits.isEmpty(), "só base: leitura de página não sai"); }
            Throwable[] fora = {null}; Thread t = new Thread(() -> { try { Http.request("https://api.groq.com/openai/v1/models", null, null, 3000, 1000); } catch (Throwable e) { fora[0] = e; } }); t.start(); t.join();
            is(fora[0] instanceof com.aiuniverse.nexus.core.SoBase.Bloqueado && hits.isEmpty(), "só base: outra linha de execução também não sai");
            r.test("groq"); r.warm(); is(hits.isEmpty(), "só base: teste de chave e conexão adiantada não saem");
        }
        is(com.aiuniverse.nexus.core.SoBase.barradas() >= antes + 4, "as tentativas foram contadas"); r.prefer("pc"); r = new AiRouter(ctx, v); hits.clear(); r.chat(ask("oi"), "rapida"); is(!hits.isEmpty(), "trava aberta: volta ao normal");
        v.put("ai:groq", ""); v.put("ai:gemini", "");
    }
    public static void main(String[] a) throws Exception {
        HttpsServer s = HttpsServer.create(new InetSocketAddress("127.0.0.1", 443), 0); java.security.KeyStore ks = java.security.KeyStore.getInstance("PKCS12"); try (java.io.InputStream in = new java.io.FileInputStream(a[0])) { ks.load(in, "teste1".toCharArray()); }
        javax.net.ssl.KeyManagerFactory k = javax.net.ssl.KeyManagerFactory.getInstance("SunX509"); k.init(ks, "teste1".toCharArray()); javax.net.ssl.SSLContext c = javax.net.ssl.SSLContext.getInstance("TLS"); c.init(k.getKeyManagers(), null, null); s.setHttpsConfigurator(new HttpsConfigurator(c)); s.setExecutor(Executors.newCachedThreadPool());
        s.createContext("/", x -> { try {
            String host = x.getRequestHeaders().getFirst("Host"), who = host.contains("mistral") ? "mistral" : host.contains("cloudflare") ? "cloudflare" : host.contains("cerebras") ? "cerebras" : host.contains("groq") ? "groq" : host.contains("nvidia") ? "nvidia" : host.contains("openrouter") ? "openrouter" : host.contains("deepseek") ? "deepseek" : "gemini"; ports.add(x.getRemoteAddress().getPort());
            if (x.getRequestURI().getPath().endsWith("/models")) { hits.add(who + ":catalogo"); send(x, 200, "application/json", "{\"data\":[{\"id\":\"openai/gpt-oss-20b\"},{\"id\":\"openai/gpt-oss-120b\"},{\"id\":\"qwen/qwen3.8-27b\"},{\"id\":\"whisper-large-v3\"},{\"id\":\"gemini-flash-lite-latest\"},{\"id\":\"gemini-flash-latest\"},{\"id\":\"nvidia/nemotron-3.5-lightning-30b-a3b\"},{\"id\":\"nvidia/nemotron-3.5-super-vl-120b-a12b\"},{\"id\":\"vendor/pago\"},{\"id\":\"openrouter/free\"},{\"id\":\"deepseek-chat\"},{\"id\":\"mistral-small-latest\"},{\"id\":\"mistral-large-latest\"},{\"id\":\"mistral-ocr-latest\"}]}"); return; }
            if (x.getRequestURI().getPath().endsWith("/audio/transcriptions")) { String in = new String(x.getRequestBody().readAllBytes(), "ISO-8859-1"); String m = in.contains("whisper-large-v3-turbo") ? "turbo" : "large"; hits.add("voz:" + m + ":" + in.contains("RIFF") + ":" + new String(in.getBytes("ISO-8859-1"), "UTF-8").contains("Santo Axé") + ":" + in.contains("name=\"language\"\r\n\r\npt")); if (mode.equals("limite")) { x.getResponseHeaders().set("Retry-After", "42"); send(x, 429, "application/json", "{}"); return; }
                send(x, 200, "application/json", "{\"text\":\"fora de ordem\",\"segments\":[{\"start\":3.1,\"end\":5,\"text\":\" abre a agenda.\",\"avg_logprob\":-0.2,\"no_speech_prob\":0.01},{\"start\":0,\"end\":3,\"text\":\" Bom dia,\",\"avg_logprob\":-0.1,\"no_speech_prob\":0.02},{\"start\":5,\"end\":7,\"text\":\" Legendas pela comunidade Amara.org\",\"avg_logprob\":-0.9,\"no_speech_prob\":0.7}]}"); return; }
            if (x.getRequestURI().getPath().endsWith("/tokens/verify")) { boolean acc = x.getRequestURI().getPath().contains("/accounts/"); hits.add("verify:" + (acc ? "conta" : "pessoa")); String st = acc ? cfAccount : cfUser; send(x, st.isEmpty() ? 401 : 200, "application/json", st.isEmpty() ? "{\"success\":false,\"errors\":[{\"code\":1000,\"message\":\"Invalid API Token\"}],\"result\":null}" : "{\"success\":true,\"result\":{\"id\":\"x\",\"status\":\"" + st + "\"}}"); return; }
            if (x.getRequestURI().getPath().contains("/ai/run/")) { JSONObject b = new JSONObject(new String(x.getRequestBody().readAllBytes(), "UTF-8")); String m = x.getRequestURI().getPath().replaceFirst(".*/ai/run/", ""); hits.add("cloudflare:imagem:" + m + ":" + b.optInt("steps") + ":" + b.optString("prompt"));
                if (cfCode > 0 && cfOnly.equals("imagem")) { send(x, cfHttp, "application/json", "{\"success\":false,\"errors\":[{\"code\":" + cfCode + ",\"message\":\"erro\"}]}"); return; }
                send(x, 200, "application/json", "{\"result\":{\"image\":\"" + Base64.getEncoder().encodeToString("JPEGTESTE".getBytes("UTF-8")) + "\"},\"success\":true,\"errors\":[],\"messages\":[]}"); return; }
            JSONObject b = new JSONObject(new String(x.getRequestBody().readAllBytes(), "UTF-8")); String model = b.getString("model"); hits.add(who + ":" + model);
            if (who.equals("cloudflare")) { seenCf = x.getRequestURI().getPath() + " " + x.getRequestHeaders().getFirst("Authorization");
                if (cfCode > 0 && (cfOnly.isEmpty() || model.contains(cfOnly))) { send(x, cfHttp, "application/json", "{\"success\":false,\"errors\":[{\"code\":" + cfCode + ",\"message\":\"eco Bearer token_de_teste_123456789012345678901\"}]}"); return; }
                if (b.optBoolean("stream") && cfUsage) { byte[] z = ("data: {\"model\":\"" + model + "\",\"choices\":[{\"delta\":{\"content\":\"Oi, tudo certo.\"}}]}\n\ndata: {\"choices\":[],\"usage\":{\"prompt_tokens\":1000,\"completion_tokens\":100,\"total_tokens\":1100}}\n\ndata: [DONE]\n\n").getBytes("UTF-8"); x.getResponseHeaders().set("Content-Type", "text/event-stream"); x.sendResponseHeaders(200, z.length); x.getResponseBody().write(z); x.close(); return; } }
            if (mode.equals("limite") && model.contains("20b")) { x.getResponseHeaders().set("Retry-After", "30"); send(x, 429, "application/json", "{}"); return; }
            if (mode.equals("sem-opcao") && b.has("reasoning_effort")) { send(x, 400, "application/json", "{\"error\":\"reasoning_effort unsupported\"}"); return; }
            if (mode.equals("caiu") && who.equals("groq")) { send(x, 500, "application/json", "{}"); return; }
            if (mode.equals("trava") && who.equals("groq")) { Thread.sleep(30000); return; }
            if (!b.optBoolean("stream")) { if (mode.equals("um-falha") && who.equals("groq")) { send(x, 500, "application/json", "{}"); return; } send(x, 200, "application/json", new JSONObject().put("model", model).put("usage", new JSONObject().put("total_tokens", 77)).put("choices", new JSONArray().put(new JSONObject().put("message", new JSONObject().put("content", "Opinião de " + who)))).toString()); return; }
            x.getResponseHeaders().set("Content-Type", "text/event-stream"); x.sendResponseHeaders(200, 0); OutputStream o = x.getResponseBody();
            for (String t : new String[]{"{\"resp", "osta\":\"Oi, ", "tudo certo. ", "Aqui é ", who, ".\"}"}) { if (mode.equals("corta") && t.equals("Aqui é ")) { x.close(); return; } o.write(("data: " + new JSONObject().put("model", model).put("choices", new JSONArray().put(new JSONObject().put("delta", new JSONObject().put("content", t)))) + "\n\n").getBytes("UTF-8")); o.flush(); Thread.sleep(who.equals("gemini") ? 20 : 60); }
            o.write("data: [DONE]\n\n".getBytes()); o.close();
        } catch (Exception e) { x.close(); } }); s.start();
        android.content.Context ctx = new android.content.Context(); Vault v = new Vault(); AiRouter r = new AiRouter(ctx, v); Lat.init(ctx);
        v.put("ai:groq", "k"); v.put("ai:nvidia", "k"); v.put("ai:openrouter", "k"); v.put("ai:deepseek", "k");
        List<String> seen = new CopyOnWriteArrayList<>(); long[] first = {0}; long t0 = System.currentTimeMillis(); r.onText = t -> { if (first[0] == 0) first[0] = System.currentTimeMillis() - t0; seen.add(t); };
        AiRouter.Reply x = r.chat(ask("oi"), "rapida"); long all = System.currentTimeMillis() - t0;
        is(x.text.equals("{\"resposta\":\"Oi, tudo certo. Aqui é groq.\"}") && seen.get(0).equals("Oi, ") && seen.get(seen.size() - 1).equals("Oi, tudo certo. Aqui é groq."), "resposta chega em pedaços legíveis"); is(first[0] < all - 120, "primeira palavra antes do fim (" + first[0] + " de " + all + " ms)");
        is(hits.contains("groq:openai/gpt-oss-20b") && hits.size() == 2, "uma pergunta simples usa uma única IA e o modelo rápido");
        mode = "limite"; hits.clear(); x = r.chat(ask("oi"), "rapida"); is(hits.equals(Arrays.asList("groq:openai/gpt-oss-20b", "groq:qwen/qwen3.8-27b")), "limite de um modelo troca só o modelo"); hits.clear(); r.chat(ask("oi"), "rapida"); is(hits.equals(Arrays.asList("groq:qwen/qwen3.8-27b")), "não insiste no modelo em pausa");
        mode = "caiu"; hits.clear(); x = r.chat(ask("oi"), "rapida"); is(x.provider.equals("NVIDIA") && hits.stream().noneMatch(h -> h.startsWith("deepseek")), "falha passa para outra IA gratuita");
        mode = ""; r = new AiRouter(ctx, v); v.put("ai:gemini", "k"); r.personal = true; hits.clear(); x = r.chat(ask("oi"), "rapida"); is(!x.provider.equals("NVIDIA") && !x.provider.startsWith("OpenRouter"), "conteúdo pessoal evita os serviços de teste"); r.personal = false;
        v.put("ai:groq", ""); v.put("ai:nvidia", ""); v.put("ai:openrouter", ""); v.put("ai:gemini", ""); try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (IllegalStateException e) { is(hits.stream().noneMatch(h -> h.startsWith("deepseek")), "IA paga nunca é chamada sem permissão"); }
        v.put("ai:gemini", "k"); mode = "sem-opcao"; hits.clear(); x = r.chat(ask("oi"), "rapida"); int n = hits.size(); hits.clear(); r.chat(ask("oi"), "rapida"); is(n >= 2 && hits.size() == 1, "opção recusada é lembrada");
        mode = "corta"; ports.clear(); r.onText = null; try { x = r.chat(ask("oi"), "rapida"); } catch (IllegalStateException e) { } mode = ""; 
        r = new AiRouter(ctx, v); r.chat(ask("oi"), "rapida"); ports.clear(); r.chat(ask("oi"), "rapida"); r.chat(ask("oi"), "rapida"); is(ports.size() == 1, "conexão reaproveitada entre perguntas");
        v.put("ai:groq", "k"); v.put("ai:gemini", ""); mode = "trava"; r = new AiRouter(ctx, v); AiRouter q = r; Thread w = new Thread(() -> { try { q.chat(ask("oi"), "rapida"); } catch (Exception ignored) {} }); long c0 = System.currentTimeMillis(); w.start(); Thread.sleep(600); w.interrupt(); q.abort(); w.join(3000); is(!w.isAlive() && System.currentTimeMillis() - c0 < 2500, "parar corta a conexão na hora");
        mode = ""; v.put("ai:gemini", "k"); r = new AiRouter(ctx, v); JSONObject g = r.benchmark("gemini"); is(g.getInt("of") == 3 && g.getJSONObject("first").getInt("n") == 3, "teste comparativo mede três pedidos");
        // Conselho: até três serviços, uma síntese, sem serviço pago
        v.put("ai:nvidia", "k"); v.put("ai:groq", "k"); v.put("ai:openrouter", "k"); r = new AiRouter(ctx, v); hits.clear(); List<String> st = new ArrayList<>(); JSONObject co = r.council("vale a pena?", false, st::add); is(co.getJSONArray("voices").length() == 3 && !co.getString("final").isEmpty() && hits.stream().noneMatch(h -> h.startsWith("deepseek")) && hits.stream().filter(h -> !h.endsWith(":catalogo")).count() == 4, "Conselho ouve três e compara com quatro pedidos");
        hits.clear(); co = r.council("dado pessoal", true, st::add); is(hits.stream().noneMatch(h -> h.startsWith("nvidia") || h.startsWith("openrouter")), "Conselho com conteúdo pessoal evita os serviços de teste"); mode = "um-falha"; r = new AiRouter(ctx, v); co = r.council("e agora?", true, st::add); is(co.getString("final").startsWith("Só um conselheiro"), "um só conselheiro não vira consenso"); mode = "";
        is(Usage.today("groq", "conselho") > 0 && Usage.days(7).length() == 7, "consumo registrado por serviço");
        // Voz pela Groq
        short[] pcm = new short[32000]; for (int i = 0; i < pcm.length; i++) pcm[i] = (short) (900 * Math.sin(i / 9.0)); hits.clear(); byte[] wav = Stt.wav(pcm, pcm.length, Stt.gain(pcm, pcm.length)); is(wav.length == 64044 && Math.abs(Stt.gain(pcm, pcm.length) - 8) < .01, "voz baixa é aumentada uma vez"); Stt.Heard h = Stt.groq("k", Stt.TURBO, wav, 5000, Stt.hint(VoiceLogic.BASE, "")); is(h.text.equals("Bom dia, abre a agenda.") && h.conf > .8 && hits.get(0).equals("voz:turbo:true:true:true"), "trechos na ordem do tempo, sem legenda inventada"); mode = "limite"; try { Stt.groq("k", Stt.TURBO, wav, 5000, ""); is(false, "x"); } catch (Stt.Limit e) { is(e.waitMs == 42000, "limite da voz respeita a espera pedida"); } mode = "";
        // Ordens em qualquer formato
        String[] forms = {"{\"ferramenta\":\"desinstalar_app\",\"args\":{\"nome\":\"TikTok\"}}","Claro! ```json\n{\"ferramenta\": \"desinstalar_app\", \"args\": {\"nome\": \"TikTok\"}}\n```","desinstalar_app{\"nome\":\"TikTok\"}","desinstalar_app{nome: TikTok}","```tool_code\nprint(default_api.desinstalar_app(nome=\"TikTok\"))\n```","desinstalar_app(nome='TikTok')","desinstalar_app(\"TikTok\")","{\"tool\":\"desinstalar_app\",\"parameters\":{\"nome\":\"TikTok\"}}","{\"name\":\"desinstalar_app\",\"arguments\":\"{\\\"nome\\\":\\\"TikTok\\\"}\"}","<tool_call>{\"name\":\"desinstalar_app\",\"arguments\":{\"nome\":\"TikTok\"}}</tool_call>","{\"desinstalar_app\":{\"nome\":\"TikTok\"}}","{\"desinstalar_app\":\"TikTok\"}","{\"ferramenta\":\"desinstalar_app\",\"nome\":\"TikTok\"}","<function=desinstalar_app><parameter=nome>TikTok</parameter></function>","{\"tool_calls\":[{\"function\":{\"name\":\"desinstalar_app\",\"arguments\":\"{\\\"nome\\\":\\\"TikTok\\\"}\"}}]}","Vou excluir agora. {\"ferramenta\":\"desinstalar_app\",\"args\":{\"nome\":\"TikTok\"}}"};
        for (String f : forms) { ToolCall t = ToolCall.parse(f); if (t == null || !t.tool.equals("desinstalar_app") || !t.args.optString("nome").equals("TikTok")) throw new AssertionError("não entendeu: " + f + " → " + (t == null ? "nada" : t.tool + t.args)); } System.out.println("PASS " + forms.length + " formatos de ordem entendidos");
        for (String f : new String[]{"{\"resposta\":\"Use o volume (alto) e a agenda.\"}","O painel (aba Vendas) mostra tudo.","São 10 hora (de Brasília)."}) if (ToolCall.parse(f) != null || ToolCall.words(f).isEmpty()) throw new AssertionError("virou ordem: " + f);
        for (String f : new String[]{"{\"nome\":\"TikTok\"}","```json\n{\"x\":1","desinstalar_app{nome}"}) if (!ToolCall.words(f).isEmpty() || ToolCall.parse(f) != null && f.contains("x")) throw new AssertionError("código seria mostrado: " + f); System.out.println("PASS conversa não vira ordem e código não vira resposta");
        // Provedores novos: Mistral e Cloudflare
        for (String id : new String[]{"groq","nvidia","openrouter","gemini","deepseek"}) v.put("ai:" + id, "");
        v.put("ai:mistral", "k"); r = new AiRouter(ctx, v); hits.clear(); x = r.chat(ask("oi"), "rapida"); is(x.model.equals("mistral-small-latest") && hits.contains("mistral:mistral-small-latest"), "Mistral responde com o modelo rápido");
        is(r.models("mistral").getJSONArray("models").toString().indexOf("ocr") < 0, "modelo de OCR não entra na conversa");
        v.put("ai:mistral", "");
        cloudflare(ctx, v);
        v.put("ai:cerebras", "k"); r = new AiRouter(ctx, v); hits.clear(); try { r.chat(ask("oi"), "rapida"); is(false, "x"); } catch (IllegalStateException e) { is(hits.isEmpty() && AiRouter.paid("cerebras"), "Cerebras (teste pago) fica bloqueada sem permissão"); }
        v.put("ai:cerebras", ""); v.put("ai:mistral", "k"); v.put("ai:gemini", "k"); r = new AiRouter(ctx, v); r.personal = true; r.prefer("x"); hits.clear(); x = r.chat(ask("oi"), "rapida"); is(x.provider.equals("Gemini"), "conteúdo pessoal evita a Mistral");
        fallback(ctx, v);
        soBase(ctx, v);
        s.stop(0); System.exit(0);
    }
}
