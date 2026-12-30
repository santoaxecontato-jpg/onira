package com.aiuniverse.nexus.core.business.link;

import com.aiuniverse.nexus.core.Json;
import java.io.IOException;
import java.util.Map;

/** Reads one system, politely: spaced calls, a ceiling per sync, few retries, stop at repeated errors. */
abstract class Link {
    final Net net; final Net.Keys keys; final Net.Clock clock; private final long gap; private long last; int calls, errors; int ceiling = 400;
    Link(Net n, Net.Keys k, Net.Clock c, long gapMs) { net = n; keys = k; clock = c; gap = gapMs; }
    abstract Map<String,String> headers() throws IOException, InterruptedException;
    /** The key was refused. True when it was renewed and the call is worth repeating. */
    boolean renew() throws IOException, InterruptedException { return false; }
    abstract Net.Stop refused(Net.Reply r);
    final Net.Reply paced(String url, Map<String,String> h, String form) throws IOException, InterruptedException { long w = last + gap - clock.now(); if (w > 0) clock.sleep(w); if (++calls > ceiling) throw new Net.Stop("Parei no limite de " + ceiling + " consultas desta vez; continuo na próxima."); try { return net.call(url, h, form); } finally { last = clock.now(); } }
    /** Null when there is nothing there (404). */
    final Object get(String url) throws IOException, InterruptedException {
        boolean renewed = false; for (int t = 0; ; t++) { Net.Reply r; try { r = paced(url, headers(), null); } catch (Net.Stop e) { throw e; } catch (IOException e) { if (t >= 2) throw new Net.Stop("Sem resposta. Confira a internet; tento de novo mais tarde."); clock.sleep(2000L << t); continue; }
            if (r.code == 200) { try { return Json.parse(r.text); } catch (RuntimeException e) { throw new Net.Stop("A resposta veio num formato que não conheço."); } } if (r.code == 404) return null; if (r.code == 401 && !renewed && renew()) { renewed = true; continue; } if (r.code == 401 || r.code == 403) throw refused(r); if (++errors > 6) throw new Net.Stop("Muitos erros seguidos. Parei para não ser bloqueado."); if (r.code == 429 || r.code >= 500) { if (t >= 3) throw new Net.Stop(r.code == 429 ? "O sistema pediu para esperar. Tento de novo mais tarde." : "O sistema está fora do ar. Tento de novo mais tarde."); clock.sleep(Math.min(60_000, Math.max(r.waitMs, 1500L << t))); continue; } throw new Net.Stop(r.code == 402 ? "O acesso está suspenso nesse sistema. Confira o pagamento do plano." : "O sistema recusou a consulta (código " + r.code + ")."); } }
}
