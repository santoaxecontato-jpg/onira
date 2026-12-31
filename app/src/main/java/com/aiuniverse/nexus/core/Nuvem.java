package com.aiuniverse.nexus.core;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cloudflare Workers AI: what identifies the account, what each free model spends, and what each refusal means. Only rules, no network.
    Sources read on 30/12/2026: developers.cloudflare.com/workers-ai — platform/pricing, platform/errors, configuration/open-ai-compatibility. */
public final class Nuvem {
    private Nuvem() {}
    /** Free allocation of the account per day, renewed at 00:00 UTC, and where this tablet stops by itself. */
    public static final int FREE = 10_000, CAP = 9_000;
    private static final String HOST = "https://api.cloudflare.com/client/v4/";
    private static final Pattern HEX = Pattern.compile("(?<![0-9a-fA-F])[0-9a-fA-F]{32}(?![0-9a-fA-F])"), TOKEN = Pattern.compile("[A-Za-z0-9_\\-]{30,250}"), OLD = Pattern.compile("([0-9a-fA-F]{32})\\s*[:\\s]\\s*([A-Za-z0-9_\\-]{20,})");

    /** Neurons per million tokens, in and out. A model that is not here is never called: that is what keeps paid models out. */
    private static final Map<String,int[]> RATES;
    static {
        Map<String,int[]> m = new LinkedHashMap<>();
        m.put("@cf/openai/gpt-oss-120b", new int[]{31_818, 68_182}); m.put("@cf/openai/gpt-oss-20b", new int[]{18_182, 27_273});
        m.put("@cf/meta/llama-3.3-70b-instruct-fp8-fast", new int[]{26_668, 204_805}); m.put("@cf/meta/llama-3.1-8b-instruct-fp8-fast", new int[]{4_119, 34_868});
        m.put("@cf/google/gemma-4-26b-a4b-it", new int[]{9_091, 27_273}); m.put("@cf/mistralai/mistral-small-3.1-24b-instruct", new int[]{31_876, 50_488});
        RATES = Collections.unmodifiableMap(m);
    }
    public static String[] models() { return RATES.keySet().toArray(new String[0]); }
    public static boolean free(String model) { return RATES.containsKey(model); }
    /** Cost in thousandths of a neuron, rounded up. */
    public static long cost(String model, long in, long out) { int[] r = RATES.get(model); if (r == null) throw new IllegalArgumentException("modelo fora da lista gratuita"); return (Math.max(0, in) * r[0] + Math.max(0, out) * r[1] + 999) / 1000; }
    /** High on purpose: Portuguese takes about four letters per token. */
    public static long tokens(int chars) { return (chars + 1) / 2; }

    /** Image models of the free allocation, with their price: neurons per 512x512 tile and per step. Source: platform/pricing and models/flux-1-schnell, read on 30/12/2026.
     *  The API takes only the description and the steps (1 to 8); the picture comes square. */
    public static final String IMAGEM = "@cf/black-forest-labs/flux-1-schnell"; public static final int PASSOS = 4, LADO = 1024;
    private static final Map<String,int[]> IMAGES = Collections.singletonMap(IMAGEM, new int[]{4_800, 9_600});
    public static boolean freeImage(String model) { return IMAGES.containsKey(model); }
    /** Thousandths of a neuron, high on purpose: the price of a step is counted once for each tile. */
    public static long imageCost(String model, int width, int height, int steps) {
        int[] r = IMAGES.get(model); if (r == null) throw new IllegalArgumentException("modelo de imagem fora da lista gratuita");
        long tiles = (long) Math.ceil(Math.max(1, width) / 512.0) * (long) Math.ceil(Math.max(1, height) / 512.0); return tiles * r[0] + tiles * Math.max(1, steps) * r[1];
    }
    /** Address of a model run by the REST API (not the OpenAI-compatible one). */
    public static String run(String account, String model) { if (!account.matches("[0-9a-f]{32}")) throw new IllegalArgumentException("Account ID inválido"); return HOST + "accounts/" + account + "/ai/run/" + model; }

    /** The number of the account, also from a pasted dashboard address. Empty when there is none or more than one. */
    public static String account(String s) { if (s == null) return ""; Matcher m = HEX.matcher(s.trim()); if (!m.find()) return ""; String a = m.group().toLowerCase(java.util.Locale.ROOT); while (m.find()) if (!m.group().equalsIgnoreCase(a)) return ""; return a; }
    public static String token(String s) { return s == null ? "" : s.trim().replaceFirst("(?i)^(?:authorization:\\s*)?bearer\\s+", "").trim(); }
    /** Until version 12.0.320 both went in one field, as "conta:token". */
    public static String[] old(String s) { Matcher m = OLD.matcher(s == null ? "" : s.trim()); return m.matches() ? new String[]{m.group(1).toLowerCase(java.util.Locale.ROOT), m.group(2)} : null; }
    /** What is wrong with the field, or empty. */
    public static String badAccount(String s) { String t = s == null ? "" : s.trim(); if (t.isEmpty()) return "Informe o Account ID."; if (!account(t).isEmpty()) return ""; return t.contains("@") ? "Isso é um e-mail. O Account ID tem 32 letras e números." : "O Account ID tem 32 caracteres: números e letras de A a F."; }
    public static String badToken(String s, String account) {
        String t = token(s); if (t.isEmpty()) return "Informe o API Token.";
        if (t.matches("[0-9a-fA-F]{32}")) return t.equalsIgnoreCase(account) ? "Aqui vai o API Token, não o Account ID." : "Isso parece um ID, não o API Token.";
        if (t.matches("[0-9a-f]{37}")) return "Essa é a Global API Key, que dá acesso à conta inteira. Crie um API Token só do Workers AI.";
        return TOKEN.matcher(t).matches() ? "" : "O API Token não está completo ou tem espaço no meio.";
    }
    public static String base(String account) { if (!account.matches("[0-9a-f]{32}")) throw new IllegalArgumentException("Account ID inválido"); return HOST + "accounts/" + account + "/ai/v1"; }
    /** Where a token says if it is active: the person's own and the account's. */
    public static String[] verify(String account) { return new String[]{HOST + "user/tokens/verify", HOST + "accounts/" + account + "/tokens/verify"}; }

    public static String day(long now) { return Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().toString(); }
    public static long untilReset(long now) { Instant i = Instant.ofEpochMilli(now); return Duration.between(i, i.truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS)).toMillis(); }

    public enum Why { TOKEN, ACCOUNT, ACCESS, MODEL, PAID, QUOTA, BUSY, REQUEST, SERVER }
    /** @param code first internal number of the answer, 0 when absent. @param text only looked at, never shown: it may repeat what was sent. */
    public static Why why(int http, int code, String text) {
        String t = text == null ? "" : text.toLowerCase(java.util.Locale.ROOT);
        switch (code) {
            case 3036: case 4006: return Why.QUOTA; case 3040: return Why.BUSY; case 5035: return Why.PAID;
            case 5007: case 3042: case 5028: case 5018: case 3041: case 5016: return Why.MODEL;
            case 7000: case 7003: return Why.ACCOUNT; case 1000: case 1001: case 6003: case 6111: case 9106: return Why.TOKEN;
            case 3023: case 9109: case 10000: case 10001: return Why.ACCESS; case 3003: case 3006: case 5004: case 5006: return Why.REQUEST; case 3007: case 3008: return Why.BUSY; default:
        }
        if (http == 429) return t.contains("daily free allocation") || t.contains("neurons") ? Why.QUOTA : Why.BUSY;
        if (http == 402 || t.contains("workers paid")) return Why.PAID; if (http == 401 || http == 403) return Why.ACCESS;
        if (http == 404 && t.contains("route")) return Why.ACCOUNT; if (http == 404 || http == 410) return Why.MODEL; if (http == 408) return Why.BUSY; return http >= 500 ? Why.SERVER : Why.REQUEST;
    }
    public static String say(Why w) {
        switch (w) {
            case TOKEN: return "API Token recusado. Copie de novo ou crie outro na Cloudflare";
            case ACCOUNT: return "Account ID não encontrado. Confira os 32 caracteres";
            case ACCESS: return "a Cloudflare recusou o acesso. Confira se o Account ID e o API Token são da mesma conta e se o token tem Workers AI: Read e Edit";
            case MODEL: return "este modelo não está disponível nesta conta";
            case PAID: return "este modelo exige plano pago e foi bloqueado; nada foi cobrado";
            case QUOTA: return "a cota grátis de hoje acabou; volta às 21h de Brasília";
            case BUSY: return "a Cloudflare está sem capacidade agora; tente em alguns minutos";
            case REQUEST: return "a Cloudflare não aceitou o formato do pedido";
            default: return "a Cloudflare está com falha; tente mais tarde";
        }
    }
    /** After a refusal: what the token itself says. @param states answers of verify(): active, disabled, expired, "" when refused, null when it could not be asked. */
    public static String token(String... states) {
        boolean asked = false; for (String s : states) { if ("active".equals(s)) return "O API Token é válido, mas não abre o Workers AI desta conta. Confira se o Account ID é da mesma conta do token e se ele tem as permissões Workers AI: Read e Edit"; if ("disabled".equals(s)) return "O API Token está desativado na Cloudflare. Ative ou crie outro"; if ("expired".equals(s)) return "O API Token venceu. Crie outro na Cloudflare"; if (s != null) asked = true; }
        return asked ? "API Token não reconhecido. Confira se copiou inteiro. Se for um token criado dentro da conta, confira também o Account ID" : "";
    }
}
