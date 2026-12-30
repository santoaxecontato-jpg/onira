package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Store;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The book: tables of records under one name, written whole at once (the Store replaces the file, so it is never half written).
 * Every change goes through an {@link Op}, which keeps what was there before: that is the undo and the history.
 */
final class Livro {
    static final int FORMAT = 1, UNDO = 20, HISTORY = 500, MAX_LINES = 60_000;
    static final String STORE = "financas", LINHAS = "linhas", PESSOAS = "pessoas", LIXEIRA = "lixeira", REGRAS = "regras", CONFIG = "config", DISTINTOS = "distintos";
    private static final String[] TABLES = {LINHAS, PESSOAS, LIXEIRA, REGRAS, CONFIG, DISTINTOS};
    private final Store store; private final Fin.Port port;
    private final Map<String,Map<String,Object>> t = new HashMap<>(); private final Map<String,String> json = new HashMap<>();
    private List<Object> undo = new ArrayList<>(), hist = new ArrayList<>(), pix = new ArrayList<>(); private long seqL, seqC, seqF;
    /** Not empty when the saved book could not be read: nothing is written over it. */
    String broken = ""; long revision;

    Livro(Store s, Fin.Port p) {
        store = s; port = p; for (String n : TABLES) t.put(n, new LinkedHashMap<>());
        String saved = s.read(STORE); if (saved == null) return; Map<String,Object> o = Json.object(saved);
        if (o == null) { broken = "Não consegui ler o livro de finanças guardado. Não vou gravar por cima dele."; return; }
        if (Json.num(o.get("v")) > FORMAT) { broken = "O livro de finanças foi gravado por uma versão mais nova do aplicativo. Atualize antes de lançar."; return; }
        // Format 1 is the first one. A later format converts here, before anything is read.
        for (String n : TABLES) t.get(n).putAll(Json.map(o.get(n))); undo = Json.list(o.get("undo")); hist = Json.list(o.get("historico")); pix = Json.list(o.get("pix")); seqL = Json.num(o.get("seq_l")); seqC = Json.num(o.get("seq_c")); seqF = Json.num(o.get("seq_f"));
    }
    Map<String,Object> table(String name) { return t.get(name); }
    Map<String,Object> line(String id) { Object o = t.get(LINHAS).get(id); return o == null ? null : Json.map(o); }
    Map<String,Object> person(String id) { Object o = t.get(PESSOAS).get(id); return o == null ? null : Json.map(o); }
    String newLine() { return String.format("L-%06d", ++seqL); }
    String newPerson(boolean supplier) { return String.format(supplier ? "F-%04d" : "C-%04d", supplier ? ++seqF : ++seqC); }
    List<Object> history() { return hist; }
    List<Object> pixSeen() { return pix; }

    static Object copy(Object o) {
        if (o instanceof Map) { Map<String,Object> m = new LinkedHashMap<>(); for (Map.Entry<?,?> e : ((Map<?,?>) o).entrySet()) m.put(String.valueOf(e.getKey()), copy(e.getValue())); return m; }
        if (o instanceof List) { List<Object> l = new ArrayList<>(); for (Object x : (List<?>) o) l.add(copy(x)); return l; }
        return o;
    }

    /** One change the person asked for, possibly over several records. */
    final class Op {
        final String what; final Map<String,Object[]> before = new LinkedHashMap<>(); Op(String what) { this.what = what; }
        void put(String table, String key, Object value) {
            Object old = t.get(table).get(key); before.putIfAbsent(table + "\u0001" + key, new Object[]{table, key, old});
            if (value == null) t.get(table).remove(key); else t.get(table).put(key, value); if (table.equals(LINHAS)) json.remove(key);
        }
        void line(Map<String,Object> l) { put(LINHAS, Json.str(l.get("id")), l); }
        /** A copy of the record, to be changed and put back. */
        Map<String,Object> edit(String table, String key) { Object o = t.get(table).get(key); return o == null ? null : Json.map(copy(o)); }
        boolean empty() { return before.isEmpty(); }
    }
    Op op(String what) { return new Op(what); }

    /** Writes the change. @return false when a reminder could not be created. */
    boolean commit(Op op) { return commit(op, true); }
    boolean commit(Op op, boolean undoable) {
        if (op.empty()) return true; boolean reminded = reminders(op);
        String now = port.now().withNano(0).toString(); List<Object> u = new ArrayList<>();
        for (Object[] b : op.before.values()) { Map<String,Object> m = new LinkedHashMap<>(); m.put("t", b[0]); m.put("k", b[1]); m.put("a", b[2]); u.add(m);
            if (b[0].equals(LINHAS) || b[0].equals(PESSOAS)) { Map<String,Object> h = new LinkedHashMap<>(); h.put("em", now); h.put("acao", op.what); h.put("id", b[1]); h.put("antes", b[2]); hist.add(h); } }
        while (hist.size() > HISTORY) hist.remove(0);
        if (undoable) { Map<String,Object> m = new LinkedHashMap<>(); m.put("acao", op.what); m.put("mudancas", u); undo.add(m); while (undo.size() > UNDO) undo.remove(0); }
        save(); return reminded;
    }
    /** Takes the last change back, reminders included. Returns what it was, or "" when there is nothing. */
    String undo() {
        if (undo.isEmpty()) return ""; Map<String,Object> last = Json.map(undo.remove(undo.size() - 1)); Op op = op("desfazer"); List<Object> l = Json.list(last.get("mudancas"));
        for (int i = l.size() - 1; i >= 0; i--) { Map<String,Object> m = Json.map(l.get(i)); Object a = copy(m.get("a")); if (Json.str(m.get("t")).equals(LINHAS) && a != null) for (Object p : Json.list(Json.map(a).get("parcelas"))) Json.map(p).put("lembrete", ""); op.put(Json.str(m.get("t")), Json.str(m.get("k")), a); }
        commit(op, false); return Json.str(last.get("acao"));
    }

    /** Keeps one reminder for each open installment from today on, and none for what is paid, removed or linked. */
    private boolean reminders(Op op) {
        LocalDate today = port.now().toLocalDate(); boolean ok = true;
        for (Object[] b : op.before.values()) {
            if (!b[0].equals(LINHAS)) continue; Map<String,Object> old = b[2] == null ? null : Json.map(b[2]), now = line((String) b[1]);
            Map<String,List<String>> have = new HashMap<>(); if (old != null) for (Object x : Json.list(old.get("parcelas"))) { Map<String,Object> p = Json.map(x); String id = Json.str(p.get("lembrete")); if (!id.isEmpty()) have.computeIfAbsent(sign(old, p), k -> new ArrayList<>()).add(id); }
            if (now != null) { List<Object> parts = Json.list(now.get("parcelas")); for (int i = 0; i < parts.size(); i++) {
                    Map<String,Object> p = Json.map(parts.get(i)); p.put("lembrete", ""); LocalDate due = Valor.iso(Json.str(p.get("vence")));
                    if (!Json.str(p.get("paga_em")).isEmpty() || due == null || due.isBefore(today) || !Json.str(now.get("ligado")).isEmpty()) continue;
                    List<String> same = have.get(sign(now, p)); if (same != null && !same.isEmpty()) { p.put("lembrete", same.remove(0)); continue; }
                    boolean in = "entrada".equals(now.get("tipo")); String who = Json.str(now.get("pessoa")), value = Valor.money(Json.num(p.get("valor")));
                    String title = (in ? "Receber " : "Pagar ") + value + (who.isEmpty() ? "" : (in ? " de " : " para ") + who);
                    String detail = Json.str(now.get("descricao")) + " · " + (parts.size() > 1 ? "parcela " + (i + 1) + " de " + parts.size() + " · " : "") + "total " + Valor.money(Json.num(now.get("valor")));
                    String id = port.remind(title, detail, due, LocalTime.of(9, 0)); if (id == null || id.isEmpty()) ok = false; else p.put("lembrete", id);
                }
                json.remove((String) b[1]); }
            for (List<String> l : have.values()) for (String id : l) port.forget(id);
        }
        return ok;
    }
    private static String sign(Map<String,Object> l, Map<String,Object> p) { return l.get("tipo") + "|" + p.get("valor") + "|" + p.get("vence") + "|" + l.get("pessoa") + "|" + l.get("descricao"); }

    void save() {
        revision++; if (!broken.isEmpty()) return;
        StringBuilder b = new StringBuilder(1 << 16); b.append("{\"v\":").append(FORMAT).append(",\"seq_l\":").append(seqL).append(",\"seq_c\":").append(seqC).append(",\"seq_f\":").append(seqF).append(",\"linhas\":{");
        boolean first = true; for (Map.Entry<String,Object> e : t.get(LINHAS).entrySet()) { String j = json.get(e.getKey()); if (j == null) json.put(e.getKey(), j = Json.write(e.getKey()) + ":" + Json.write(e.getValue())); if (!first) b.append(','); first = false; b.append(j); }
        b.append('}'); for (String n : TABLES) if (!n.equals(LINHAS)) b.append(",\"").append(n).append("\":").append(Json.write(t.get(n)));
        b.append(",\"undo\":").append(Json.write(undo)).append(",\"historico\":").append(Json.write(hist)).append(",\"pix\":").append(Json.write(pix)).append('}'); store.write(STORE, b.toString());
    }
}
