package com.aiuniverse.nexus;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A conversation with Claude that also acts on the tablet. The thinking is done by the official Claude program on the paired PC, signed in with the person's own plan;
 *  every action comes back here and goes through the same tools, limits and confirmations ONIRA uses for any model. */
final class ClaudeMode {
    interface Hands { /** Runs one tool and tells what really happened. */ String run(String tool, JSONObject args) throws Exception; boolean confirm(String text) throws Exception; void step(String text); void partial(String text); /** A free model, for simple text. */ String free(String text) throws Exception; }
    /** Where the bridge is; the tests take its place. */ interface Line { JSONObject send(JSONObject body) throws Exception; }
    static final class Off extends Exception { Off(String m) { super(m); } }

    private static final long LIMIT = 9 * 60_000L; private static final java.util.Map<String,String> OPEN = new java.util.concurrent.ConcurrentHashMap<>();
    private final Line line; private final Hands hands;
    ClaudeMode(Line l, Hands h) { line = l; hands = h; }
    static Line bridge(Context c) { return b -> BridgeClient.claude(c, b); }

    private JSONObject ask(JSONObject b) throws Exception { JSONObject r = line.send(b); if (!r.optBoolean("ok")) { if (r.optBoolean("offline") || r.has("paired")) throw new Off(r.optString("error")); throw new IllegalStateException(r.optString("error", "O computador recusou o pedido.")); } return r; }
    /** @param chat the conversation on the screen: the same one goes on with what Claude already knows. */
    String talk(String chat, boolean follow, String earlier, String text, String guide) throws Exception {
        com.aiuniverse.nexus.core.SoBase.exigir("Claude");
        String key = "t" + UUID.randomUUID(), before = follow && OPEN.containsKey(chat) ? OPEN.get(chat) : ""; JSONObject start = new JSONObject().put("op", "start").put("kind", "tablet").put("text", earlier.isEmpty() ? text : "Conversa até aqui, só para contexto:\n" + earlier + "\n\nPedido de agora:\n" + text).put("guide", guide).put("rid", key).put("model", "sonnet"); JSONObject m;
        try { m = ask(before.isEmpty() ? start : new JSONObject(start.toString()).put("mission", before).put("text", text)).getJSONObject("mission"); }
        catch (IllegalStateException e) { if (before.isEmpty() || !String.valueOf(e.getMessage()).contains("não encontrada")) throw e; m = ask(start).getJSONObject("mission"); }
        String id = m.getString("id"); if (!chat.isEmpty()) OPEN.put(chat, id); int seen = m.optInt("seq"), lost = 0; Set<String> done = new HashSet<>(); long end = System.currentTimeMillis() + LIMIT; boolean over = false; hands.step("O Claude está pensando");
        try {
            while (System.currentTimeMillis() < end) {
                Thread.sleep(done.isEmpty() ? 450 : 250); JSONObject d;
                try { d = ask(new JSONObject().put("op", "detail").put("mission", id).put("since", seen)).getJSONObject("mission"); lost = 0; } catch (Off e) { if (++lost > 5) throw new Off("O computador parou de responder no meio da conversa."); continue; }
                JSONArray ev = d.optJSONArray("events"); for (int i = 0; ev != null && i < ev.length(); i++) { JSONObject e = ev.getJSONObject(i); seen = Math.max(seen, e.optInt("n")); if ("claude".equals(e.optString("kind"))) hands.partial(e.optString("text")); }
                JSONArray calls = d.optJSONArray("calls"); for (int i = 0; calls != null && i < calls.length(); i++) {
                    JSONObject c = calls.getJSONObject(i); if (!done.add(c.getString("id"))) continue; String tool = c.optString("tool"), said; JSONObject args = c.optJSONObject("args") == null ? new JSONObject() : c.getJSONObject("args"); args.remove("direto");
                    // An order runs once here even if the answer is lost on the way.
                    try { said = tool.equals("delegar") ? hands.free(args.optString("texto")) : hands.run(tool, args); } catch (InterruptedException e) { throw e; } catch (Exception e) { said = "Falhou: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()); }
                    JSONObject back = new JSONObject().put("op", "tool_result").put("mission", id).put("item", c.getString("id")).put("text", said.length() > 20_000 ? said.substring(0, 20_000) : said);
                    for (int k = 0; ; k++) try { ask(back); break; } catch (Off e) { if (k == 4) throw e; Thread.sleep(700); } catch (IllegalStateException e) { break; }
                    end = System.currentTimeMillis() + LIMIT; hands.step("O Claude está pensando");
                }
                JSONArray asks = d.optJSONArray("pending"); for (int i = 0; asks != null && i < asks.length(); i++) { JSONObject q = asks.getJSONObject(i); if (!done.add(q.getString("id"))) continue; boolean yes = hands.confirm("O Claude quer: " + q.optString("text")); try { ask(new JSONObject().put("op", "answer").put("mission", id).put("item", q.getString("id")).put("allow", yes)); } catch (IllegalStateException ignored) {} end = System.currentTimeMillis() + LIMIT; }
                String st = d.optString("status"); if (st.matches("done|failed|paused|cancelled|interrupted")) { over = true; String r = d.optString("result").trim(); if (st.equals("done")) return r.isEmpty() ? "Pronto." : r; throw new IllegalStateException(d.optString("note").isEmpty() ? "O Claude parou sem responder." : d.optString("note")); }
            }
            throw new IllegalStateException("O Claude demorou demais e eu parei de esperar.");
        } finally { if (!over) { boolean stop = Thread.interrupted(); new Thread(() -> { try { line.send(new JSONObject().put("op", "cancel").put("mission", id)); } catch (Exception ignored) {} }).start(); if (stop) Thread.currentThread().interrupt(); } }
    }
}
