package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Nuvem;
import com.aiuniverse.nexus.core.Nuvem.Why;

/** Cloudflare rules: fields, address, free models, daily quota and the meaning of each refusal. */
public final class NuvemTest {
    private static int n; private static void is(boolean b, String m) { if (!b) throw new AssertionError(m); n++; }
    public static void main(String[] x) {
        String a = "0123456789abcdef0123456789abcdef", t = "tokenDeTeste_-0123456789012345678901234";
        is(Nuvem.account(" " + a.toUpperCase() + " ").equals(a), "maiúsculas e espaços"); is(Nuvem.account("https://dash.cloudflare.com/" + a + "/ai/workers-ai").equals(a), "endereço colado");
        is(Nuvem.account(a + "0").isEmpty() && Nuvem.account(a.substring(1)).isEmpty() && Nuvem.account(null).isEmpty() && Nuvem.account(a + " " + a.replace('0', '1')).isEmpty(), "ID errado");
        is(Nuvem.badAccount(a).isEmpty() && !Nuvem.badAccount("").isEmpty() && Nuvem.badAccount("eu@teste.com").contains("e-mail"), "aviso do ID");
        is(Nuvem.badToken(t, a).isEmpty() && Nuvem.badToken("Bearer " + t, a).isEmpty() && Nuvem.token(" Bearer " + t + " ").equals(t), "token com Bearer");
        is(Nuvem.badToken(a, a).contains("Account ID") && Nuvem.badToken("0123456789abcdef0123456789abcdef01234", a).contains("Global") && !Nuvem.badToken("curto", a).isEmpty() && !Nuvem.badToken(t + " " + t, a).isEmpty(), "token trocado, global, curto");
        is(Nuvem.base(a).equals("https://api.cloudflare.com/client/v4/accounts/" + a + "/ai/v1"), "endereço"); boolean refused = false; try { Nuvem.base("../../user"); } catch (IllegalArgumentException e) { refused = true; } is(refused, "conta não vira caminho");
        is(Nuvem.old(a + ":" + t)[1].equals(t) && Nuvem.old(t) == null, "formato antigo");
        for (String m : Nuvem.models()) is(Nuvem.free(m) && Nuvem.cost(m, 1000, 1500) < 400_000, "custo de " + m);
        for (String m : new String[]{"@cf/moonshotai/kimi-k2.6", "@cf/zai-org/glm-5.2", "@cf/deepseek-ai/deepseek-v4-pro-0813", "openai/gpt-5", ""}) { is(!Nuvem.free(m), "pago fora: " + m); refused = false; try { Nuvem.cost(m, 1, 1); } catch (IllegalArgumentException e) { refused = true; } is(refused, "sem custo conhecido"); }
        is(Nuvem.cost("@cf/openai/gpt-oss-20b", 1_000_000, 1_000_000) == 45_455_000L && Nuvem.cost("@cf/openai/gpt-oss-20b", 1, 0) == 19, "conta em milésimos, para cima");
        long late = java.time.Instant.parse("2026-12-30T23:59:00Z").toEpochMilli(); is(Nuvem.day(late).equals("2026-12-30") && Nuvem.day(late + 60_000).equals("2026-12-31") && Nuvem.untilReset(late) == 60_000, "dia em UTC");
        Object[][] c = {{429,3036,"",Why.QUOTA},{429,4006,"",Why.QUOTA},{429,0,"used up your daily free allocation of 10,000 neurons",Why.QUOTA},{429,3040,"",Why.BUSY},{429,0,"",Why.BUSY},{403,5035,"",Why.PAID},{403,0,"requires Workers Paid",Why.PAID},{402,0,"",Why.PAID},{401,10000,"",Why.ACCESS},{403,9109,"",Why.ACCESS},{401,0,"",Why.ACCESS},{401,1000,"",Why.TOKEN},{400,6003,"",Why.TOKEN},{404,7003,"",Why.ACCOUNT},{400,7003,"",Why.ACCOUNT},{404,0,"could not route to",Why.ACCOUNT},{400,5007,"",Why.MODEL},{410,5028,"",Why.MODEL},{404,3042,"",Why.MODEL},{403,5018,"",Why.MODEL},{413,3006,"",Why.REQUEST},{400,0,"",Why.REQUEST},{408,3007,"",Why.BUSY},{500,0,"",Why.SERVER},{503,0,null,Why.SERVER}};
        for (Object[] k : c) is(Nuvem.why((Integer) k[0], (Integer) k[1], (String) k[2]) == k[3], k[0] + "/" + k[1] + " → " + k[3]); for (Why w : Why.values()) is(Nuvem.say(w).length() > 20, "texto de " + w);
        is(Nuvem.token("active", null).contains("válido") && Nuvem.token("", "active").contains("válido") && Nuvem.token("expired", "").contains("venceu") && Nuvem.token("disabled", "").contains("desativado") && Nuvem.token("", "").contains("não reconhecido") && Nuvem.token((String) null, null).isEmpty(), "o que o token diz de si");
        System.out.println("PASS " + n + " regras da Cloudflare");
    }
}
