package com.aiuniverse.nexus.core;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Real counts of what ran on this tablet. Keeps numbers and tool names, never what was said. */
public final class Health {
    private final Store store; private final Map<String,Object> all; private int dirty;
    Health(Store s) { store = s; Map<String,Object> m = Json.object(s.read("saude")); all = m == null ? new LinkedHashMap<>() : m; }
    private Map<String,Object> tool(String id) { Map<String,Object> t = part("ferramentas"); Object o = t.get(id); if (!(o instanceof Map)) { o = new LinkedHashMap<String,Object>(); t.put(id, o); } return Json.map(o); }
    private Map<String,Object> part(String k) { Object o = all.get(k); if (!(o instanceof Map)) { o = new LinkedHashMap<String,Object>(); all.put(k, o); } return Json.map(o); }
    synchronized void record(Receipt r, LocalDateTime now) {
        Map<String,Object> t = tool(r.act.tool); String at = now.withNano(0).toString();
        if (r.state == Receipt.State.CONFERIDO) { bump(t, "ok"); t.put("ok_em", at); } else if (r.state == Receipt.State.ENVIADO) { bump(t, "enviado"); t.put("enviado_em", at); }
        else if (r.state == Receipt.State.FALHOU || r.state == Receipt.State.SEM_PERMISSAO) { bump(t, "falha"); t.put("falha_em", at); t.put("motivo", r.text.length() > 160 ? r.text.substring(0, 160) : r.text); all.put("ultima_falha", ToolBook.get(r.act.tool) == null ? r.act.tool : ToolBook.get(r.act.tool).about + ": " + t.get("motivo")); }
        save(false);
    }
    synchronized Map<String,Object> of(String tool) { Object o = part("ferramentas").get(tool); return Json.map(o); }
    synchronized void count(String k, long n) { Map<String,Object> c = part("contagem"); c.put(k, Json.num(c.get(k)) + n); save(false); }
    public synchronized long get(String k) { return Json.num(part("contagem").get(k)); }
    synchronized String lastFailure() { return Json.str(all.get("ultima_falha")); }
    /** Last 200 reading times, in microseconds. */
    synchronized void time(long micros) { List<Object> l = new ArrayList<>(Json.list(all.get("leitura_us"))); l.add(micros); while (l.size() > 200) l.remove(0); all.put("leitura_us", l); }
    synchronized long percentile(int p) { List<Object> l = Json.list(all.get("leitura_us")); if (l.isEmpty()) return 0; long[] v = new long[l.size()]; for (int i = 0; i < v.length; i++) v[i] = Json.num(l.get(i)); java.util.Arrays.sort(v); return v[Math.max(0, (int) Math.ceil(p / 100.0 * v.length) - 1)]; }
    /** Supported operational requests finished right without a model, out of all operational requests. -1 while there is nothing to measure. */
    synchronized int autonomy() { long good = get("nativas_certas"), all = get("nativas") + get("operacionais_ia"); return all == 0 ? -1 : (int) Math.round(100.0 * good / all); }
    private static void bump(Map<String,Object> m, String k) { m.put(k, Json.num(m.get(k)) + 1); }
    synchronized void save(boolean now) { if (now || ++dirty >= 5) { dirty = 0; store.write("saude", Json.write(all)); } }
}
