package com.aiuniverse.nexus.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Operational memory: short, consolidated knowledge with a size limit. Conversations are never stored here. */
public final class Memory {
    public static final List<String> KINDS = Arrays.asList("preferencia","rotina","projeto","ferramenta","falha","solucao","tecnica","estrategica","habilidade","temporaria");
    public static final List<String> STATES = Arrays.asList("incapacidade","investigacao","candidata","experimental","validada","disponivel","obsoleta","desativada");
    /** Each piece of knowledge must serve at least one of these. */
    public static final List<String> GOALS = Arrays.asList("administracao","execucao","autonomia","independencia","velocidade","consumo","estabilidade","seguranca","experiencia","valor");
    private static final String[] FIELDS = {"id","categoria","descricao","problema","causa","solucao","ferramentas","dependencias","permissoes","restricoes","origem","versao","exemplos","testes","validado_em","usos","estado","objetivo","essencial","criado_em","usado_em","vezes"};

    private final Store store; private final LinkedHashMap<String,Map<String,Object>> all = new LinkedHashMap<>(); private final Map<String,Set<String>> index = new HashMap<>(); private long limit, bytes, next;
    Memory(Store s) {
        store = s; Map<String,Object> m = Json.object(s.read("memoria")); if (m == null) m = Json.object(s.read("memoria.copia")); if (m == null) m = new LinkedHashMap<>();
        limit = m.get("limite") == null ? 512 * 1024 : Json.num(m.get("limite")); next = Json.num(m.get("proximo")); for (Object o : Json.list(m.get("itens"))) { Map<String,Object> e = Json.map(o); put(e); }
    }
    private static Set<String> words(String s) { Set<String> w = new HashSet<>(); for (String x : Text.key(s).split("[ :/%]+")) if (x.length() > 2) w.add(x.length() > 5 ? x.substring(0, 5) : x); return w; }
    private static long weight(Map<String,Object> e) { return Json.write(e).getBytes(StandardCharsets.UTF_8).length + 1; }
    private void put(Map<String,Object> e) { String id = Json.str(e.get("id")); drop(id); all.put(id, e); bytes += weight(e); for (String w : words(Json.str(e.get("problema")) + " " + Json.str(e.get("descricao")) + " " + Json.str(e.get("molde")))) index.computeIfAbsent(w, k -> new HashSet<>()).add(id); }
    private void drop(String id) { Map<String,Object> e = all.remove(id); if (e == null) return; bytes = 0; for (Map<String,Object> x : all.values()) bytes += weight(x); for (Set<String> s : index.values()) s.remove(id); }
    private void save() { Map<String,Object> m = new LinkedHashMap<>(); m.put("limite", limit); m.put("proximo", next); m.put("itens", all.values()); String old = store.read("memoria"); if (old != null) store.write("memoria.copia", old); store.write("memoria", Json.write(m)); }

    /** Adds knowledge, or joins it with an equal one already known. Returns the entry, or null when it serves no goal. */
    public synchronized Map<String,Object> add(String kind, String problem, Map<String,?> more, String now) {
        Object goal = more.get("objetivo"); if (!KINDS.contains(kind) || goal == null || !GOALS.contains(goal.toString())) return null; String k = kind + "|" + Text.key(problem);
        for (Map<String,Object> e : all.values()) if ((e.get("categoria") + "|" + Text.key(Json.str(e.get("problema")))).equals(k)) { e.put("vezes", Json.num(e.get("vezes")) + 1); e.put("usado_em", now); for (Map.Entry<String,?> x : more.entrySet()) if (Json.str(e.get(x.getKey())).isEmpty()) e.put(x.getKey(), x.getValue()); put(e); save(); return e; }
        Map<String,Object> e = new LinkedHashMap<>(); for (String f : FIELDS) e.put(f, ""); e.put("id", "c" + (++next)); e.put("categoria", kind); e.put("problema", cut(problem)); e.put("versao", 1L); e.put("usos", 0L); e.put("vezes", 1L); e.put("essencial", false); e.put("criado_em", now); e.put("usado_em", now); e.put("estado", "incapacidade");
        for (Map.Entry<String,?> x : more.entrySet()) e.put(x.getKey(), x.getValue() instanceof String ? cut((String) x.getValue()) : x.getValue()); put(e); shrink(); save(); return all.get(Json.str(e.get("id")));
    }
    private static String cut(String s) { return s.length() > 600 ? s.substring(0, 600) + "…" : s; }
    public synchronized Map<String,Object> get(String id) { return all.get(id); }
    public synchronized void change(String id, Object... kv) { Map<String,Object> e = all.get(id); if (e == null) return; for (int i = 0; i < kv.length; i += 2) e.put((String) kv[i], kv[i + 1]); put(e); save(); }
    public synchronized boolean remove(String id) { Map<String,Object> e = all.get(id); if (e == null || Boolean.TRUE.equals(e.get("essencial"))) return false; drop(id); save(); return true; }
    public synchronized List<Map<String,Object>> in(String kind, String... states) { List<Map<String,Object>> l = new ArrayList<>(); List<String> s = Arrays.asList(states); for (Map<String,Object> e : all.values()) if ((kind.isEmpty() || kind.equals(e.get("categoria"))) && (s.isEmpty() || s.contains(e.get("estado")))) l.add(e); return l; }
    /** Best matches by shared words, through the index. */
    public synchronized List<Map<String,Object>> search(String text, int max) {
        Map<String,Integer> hit = new HashMap<>(); for (String w : words(text)) for (String id : index.getOrDefault(w, java.util.Collections.emptySet())) hit.merge(id, 1, Integer::sum);
        List<String> ids = new ArrayList<>(hit.keySet()); ids.sort((a, b) -> hit.get(b) - hit.get(a)); List<Map<String,Object>> l = new ArrayList<>(); for (String id : ids) { if (l.size() >= max) break; l.add(all.get(id)); } return l;
    }
    synchronized List<String> skills(int max) { List<String> l = new ArrayList<>(); for (Map<String,Object> e : in("habilidade", "validada", "disponivel")) l.add(Json.str(e.get("descricao"))); return l.size() > max ? l.subList(l.size() - max, l.size()) : l; }
    public synchronized long bytes() { return bytes; }
    public synchronized long limit() { return limit; }
    public synchronized int count() { return all.size(); }
    public synchronized void limit(long b) { limit = Math.max(32 * 1024, Math.min(20L * 1024 * 1024, b)); shrink(); save(); }

    /** Above the limit, what is least useful goes compressed to the archive. Essential knowledge and working skills stay. */
    private void shrink() {
        if (bytes <= limit) return; List<Map<String,Object>> l = new ArrayList<>(); for (Map<String,Object> e : all.values()) if (!Boolean.TRUE.equals(e.get("essencial")) && !(e.get("categoria").equals("habilidade") && ToolBook.oneOf(Json.str(e.get("estado")), "validada", "disponivel"))) l.add(e);
        l.sort((a, b) -> { int x = Long.compare(worth(a), worth(b)); return x != 0 ? x : Json.str(a.get("usado_em")).compareTo(Json.str(b.get("usado_em"))); }); List<Object> gone = new ArrayList<>(); long left = bytes;
        for (Map<String,Object> e : l) { if (left <= limit * 8 / 10) break; left -= weight(e); if (!"temporaria".equals(e.get("categoria"))) gone.add(e); all.remove(Json.str(e.get("id"))); }
        index.clear(); bytes = 0; List<Map<String,Object>> keep = new ArrayList<>(all.values()); all.clear(); for (Map<String,Object> e : keep) put(e);
        if (gone.isEmpty()) return; List<Object> old = archived(); old.addAll(gone); while (old.size() > 1000) old.remove(0); store.write("memoria.arquivo", pack(Json.write(old)));
    }
    private static long worth(Map<String,Object> e) { return ToolBook.oneOf(Json.str(e.get("estado")), "obsoleta", "desativada") || "temporaria".equals(e.get("categoria")) ? 0 : 1 + Json.num(e.get("usos")) * 3 + Json.num(e.get("vezes")); }
    synchronized List<Object> archived() { String s = store.read("memoria.arquivo"); try { return s == null ? new ArrayList<>() : new ArrayList<>(Json.list(Json.parse(unpack(s)))); } catch (RuntimeException e) { return new ArrayList<>(); } }
    static String pack(String s) { try { ByteArrayOutputStream b = new ByteArrayOutputStream(); try (GZIPOutputStream z = new GZIPOutputStream(b)) { z.write(s.getBytes(StandardCharsets.UTF_8)); } return Base64.getEncoder().encodeToString(b.toByteArray()); } catch (java.io.IOException e) { throw new IllegalStateException(e); } }
    static String unpack(String s) { try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(s)))) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[8192]; int n; while ((n = z.read(x)) > 0) { b.write(x, 0, n); if (b.size() > 40_000_000) throw new IllegalStateException("arquivo grande demais"); } return new String(b.toByteArray(), StandardCharsets.UTF_8); } catch (java.io.IOException e) { throw new IllegalStateException(e); } }

    /** @param shareable leaves out everything personal: only generic, validated skills go. */
    public synchronized String export(boolean shareable) { Map<String,Object> m = new LinkedHashMap<>(); m.put("formato", "nexus-memoria-1"); List<Object> l = new ArrayList<>(); for (Map<String,Object> e : all.values()) if (!shareable || e.get("categoria").equals("habilidade") && ToolBook.oneOf(Json.str(e.get("estado")), "validada", "disponivel") && !Boolean.TRUE.equals(e.get("pessoal"))) { if (!shareable) { l.add(e); continue; } Map<String,Object> c = new LinkedHashMap<>(); for (String k : new String[]{"categoria","descricao","solucao","ferramentas","permissoes","versao","molde","comando","objetivo"}) c.put(k, e.get(k)); if (e.get("formula") != null) for (String k : new String[]{"dominio","termo","nome","formula","unidade","melhor","restricoes","exemplos"}) c.put(k, e.get(k)); l.add(c); } m.put("itens", l); return Json.write(m); }
    /** Full copy for backup; {@link #restore} replaces everything with it. */
    public synchronized boolean restore(String json) { Map<String,Object> m = Json.object(json); if (m == null || !"nexus-memoria-1".equals(m.get("formato"))) return false; List<Object> l = Json.list(m.get("itens")); for (Object o : l) { Map<String,Object> e = Json.map(o); if (Json.str(e.get("id")).isEmpty() || !KINDS.contains(e.get("categoria")) || !STATES.contains(e.get("estado"))) return false; } all.clear(); index.clear(); bytes = 0; next = 0; for (Object o : l) { Map<String,Object> e = Json.map(o); put(e); try { next = Math.max(next, Long.parseLong(Json.str(e.get("id")).substring(1))); } catch (NumberFormatException x) { next += 1000; } } shrink(); save(); return true; }
}
