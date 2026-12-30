package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Store;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Automatic alerts. One look a day at the data already on the tablet: no model, no network. Says a thing once, and again only if it got worse or came back. */
public final class Watch {
    private final Store store; private final Business z; private Map<String,Object> cfg;
    Watch(Business b, Store s) { z = b; store = s; cfg = Json.object(s.read("negocios.avisos")); if (cfg == null) { cfg = new LinkedHashMap<>(); cfg.put("ligado", true); cfg.put("hora", 9L); cfg.put("gravidade", 2L); cfg.put("maximo", 3L); cfg.put("fora", new LinkedHashMap<String,Object>()); } }
    public Map<String,Object> settings() { return cfg; }
    private void save() { store.write("negocios.avisos", Json.write(cfg)); }
    /** Empty when accepted; otherwise what is wrong. */
    public String set(String key, String value) { synchronized (z) { return change(key, value); } }
    private String change(String key, String value) { switch (key) { case "ligado": cfg.put("ligado", value.equals("true") || value.equals("sim")); break; case "hora": { long h = num(value); if (h < 7 || h > 20) return "Escolha um horário entre 7 e 20 horas."; cfg.put("hora", h); cfg.remove("ultima"); break; } case "gravidade": { long g = num(value); if (g < 1 || g > 3) return "Nível inválido."; cfg.put("gravidade", g); break; } case "maximo": { long g = num(value); if (g < 1 || g > 5) return "De 1 a 5 avisos por dia."; cfg.put("maximo", g); break; } default: if (!key.startsWith("empresa:")) return "Ajuste desconhecido."; Map<String,Object> f = Json.map(cfg.get("fora")); if (value.equals("true")) f.remove(key.substring(8)); else f.put(key.substring(8), true); cfg.put("fora", f); } save(); return ""; }
    private static long num(String v) { try { return Long.parseLong(v.trim()); } catch (NumberFormatException e) { return -1; } }
    /** Is it time? Late is fine (the tablet was off), at night it waits for the next morning. */
    public boolean due(LocalDateTime now) { return Boolean.TRUE.equals(cfg.get("ligado")) && now.getHour() >= Json.num(cfg.get("hora")) && now.getHour() < 21 && !now.toLocalDate().toString().equals(cfg.get("ultima")); }
    /** Notices of today: {empresa, id, titulo, texto, detalhes}. One per company, the worst first. */
    public List<Map<String,Object>> run(LocalDateTime now) { synchronized (z) { return look(now); } }
    private List<Map<String,Object>> look(LocalDateTime now) {
        List<Map<String,Object>> out = new ArrayList<>(); if (!due(now)) return out; cfg.put("ultima", now.toLocalDate().toString()); save(); List<Object[]> l = new ArrayList<>(); for (Company c : z.books.all()) { if (Json.map(cfg.get("fora")).containsKey(c.id)) continue; try { List<Map<String,Object>> a = z.fresh(c, (int) Json.num(cfg.get("gravidade")), now.toLocalDate()); if (!a.isEmpty()) l.add(new Object[]{c, a}); } catch (RuntimeException e) { /* damaged data of one company never silences the others */ } }
        l.sort((p, q) -> (int) (worst(q) - worst(p))); for (Object[] x : l) { if (out.size() >= Json.num(cfg.get("maximo"))) break; Company c = (Company) x[0]; List<Map<String,Object>> a = cast(x[1]); z.told(c, a, now.toLocalDate()); Map<String,Object> m = new LinkedHashMap<>(); m.put("empresa", c.id); m.put("titulo", c.name() + (a.size() == 1 ? ": 1 aviso" : ": " + a.size() + " avisos")); m.put("texto", Json.str(a.get(0).get("o_que")) + ". Sugestão: " + a.get(0).get("acao") + "."); List<Object> d = new ArrayList<>(); for (Map<String,Object> y : a) if (d.size() < 6) d.add(y.get("o_que")); m.put("detalhes", d); out.add(m); } return out; }
    @SuppressWarnings("unchecked") private static List<Map<String,Object>> cast(Object o) { return (List<Map<String,Object>>) o; }
    private static long worst(Object[] x) { return Json.num(cast(x[1]).get(0).get("gravidade")); }
}
