package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.Text;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Which companies exist and where each one is kept. Uses the store of the core. */
public final class Books {
    private final Store store; private final Map<String,Company> open = new LinkedHashMap<>(); private List<String> ids;
    Books(Store s) { store = s; ids = new ArrayList<>(); Map<String,Object> m = load("negocios"); if (m != null) for (Object o : Json.list(m.get("empresas"))) if (Json.str(o).matches("[a-z0-9]{1,40}")) ids.add(Json.str(o)); }
    public synchronized List<Company> all() { List<Company> l = new ArrayList<>(); for (String i : new ArrayList<>(ids)) { Company c = get(i); if (c != null) l.add(c); } return l; }
    public synchronized Company get(String id) { if (!ids.contains(id)) return null; Company c = open.get(id); if (c == null) { Map<String,Object> m = load("negocio." + id); if (m == null) return null; for (String b : Company.BIG) { Map<String,Object> x = load("negocio." + id + "." + b); if (x != null) m.put(b, x); } open.put(id, c = new Company(id, m)); } return c; }
    /** A separate copy to work on while the internet answers slowly. */
    synchronized Company copy(String id) { Company c = get(id); return c == null ? null : new Company(id, Json.object(Json.write(c.all))); }
    public synchronized Company add(String name) { String id = Company.slug(name); if (id.isEmpty() || id.length() > 40 || ids.size() >= 60) return null; Company c = get(id); if (c != null) return c; c = Company.fresh(name); ids.add(id); open.put(id, c); index(); save(c); return c; }
    public synchronized void save(Company c) { if (!ids.contains(c.id)) throw new IllegalStateException("empresa desconhecida"); Map<String,Object> m = new LinkedHashMap<>(c.all); for (String b : Company.BIG) { Object x = m.remove(b); if (c.dirty && x != null) keep("negocio." + c.id + "." + b, Json.write(x)); } c.dirty = false; keep("negocio." + c.id, Json.write(m)); }
    public synchronized boolean remove(String id) { if (!ids.remove(id)) return false; open.remove(id); index(); store.write("negocio." + id, null); store.write("negocio." + id + ".copia", null); for (String b : Company.BIG) { store.write("negocio." + id + "." + b, null); store.write("negocio." + id + "." + b + ".copia", null); } return true; }
    private void index() { Map<String,Object> m = new LinkedHashMap<>(); m.put("empresas", ids); keep("negocios", Json.write(m)); }
    /** The last readable version is kept beside the current one: a damaged file never makes a company disappear. */
    private void keep(String name, String text) { String old = store.read(name); if (Json.object(old) != null) store.write(name + ".copia", old); store.write(name, text); }
    private Map<String,Object> load(String name) { Map<String,Object> m = Json.object(store.read(name)); return m != null ? m : Json.object(store.read(name + ".copia")); }
    /** Company named in this folded sentence, or null. */
    public synchronized Company named(String folded) { Company best = null; int len = 0; String f = " " + folded + " "; for (Company c : all()) { List<Object> n = new ArrayList<>(c.list("apelidos")); n.add(c.name()); for (Object x : n) { String k = Text.key(Json.str(x)); if (k.length() > len && (f.contains(" " + k + " ") || k.length() > 5 && f.replace(" ", "").contains(k.replace(" ", "")))) { best = c; len = k.length(); } } } return best; }
}
