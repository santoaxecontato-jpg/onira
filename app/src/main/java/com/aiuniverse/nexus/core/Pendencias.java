package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Work that goes on after the answer (a video, a mission on the PC): registered when it starts, so its end always reaches the person,
 *  with success or with the reason, even if the screen was away or the app was closed in the middle. An entry leaves only when the screen says it was shown. */
public final class Pendencias {
    private static final String NOME = "pendencias";
    private static final int MAX = 12;
    private final Store store;
    public Pendencias(Store s) { store = s; }

    public static final class Item {
        public final String id, tipo, chat, titulo, texto; public final boolean voz, pronto, ok;
        Item(Map<String,Object> m) { id = Json.str(m.get("id")); tipo = Json.str(m.get("tipo")); chat = Json.str(m.get("chat")); titulo = Json.str(m.get("titulo")); texto = Json.str(m.get("texto"));
            voz = Boolean.TRUE.equals(m.get("voz")); pronto = Boolean.TRUE.equals(m.get("pronto")); ok = Boolean.TRUE.equals(m.get("ok")); }
    }
    private List<Map<String,Object>> ler() {
        List<Map<String,Object>> l = new ArrayList<>(); String s = store.read(NOME); if (s == null || s.isEmpty()) return l;
        try { for (Object o : Json.list(Json.parse(s))) l.add(Json.map(o)); } catch (RuntimeException e) { return new ArrayList<>(); }
        return l;
    }
    private void gravar(List<Map<String,Object>> l) { while (l.size() > MAX) l.remove(0); store.write(NOME, Json.write(l)); }
    private static Map<String,Object> achar(List<Map<String,Object>> l, String id) { for (Map<String,Object> m : l) if (id.equals(Json.str(m.get("id")))) return m; return null; }

    /** @return false when it was already registered. */
    public synchronized boolean abrir(String id, String tipo, String chat, boolean voz, String titulo) {
        List<Map<String,Object>> l = ler(); if (achar(l, id) != null) return false;
        Map<String,Object> m = new LinkedHashMap<>(); m.put("id", id); m.put("tipo", tipo); m.put("chat", chat == null ? "" : chat); m.put("voz", voz); m.put("titulo", Progresso.curta(titulo, 90)); m.put("pronto", false);
        l.add(m); gravar(l); return true;
    }
    /** The end of it. @return the entry to deliver, or null when unknown or already ended. */
    public synchronized Item fechar(String id, boolean ok, String texto) {
        List<Map<String,Object>> l = ler(); Map<String,Object> m = achar(l, id); if (m == null || Boolean.TRUE.equals(m.get("pronto"))) return null;
        m.put("pronto", true); m.put("ok", ok); m.put("texto", texto); gravar(l); return new Item(m);
    }
    public synchronized void entregue(String id) { List<Map<String,Object>> l = ler(); if (l.removeIf(m -> id.equals(Json.str(m.get("id"))) && Boolean.TRUE.equals(m.get("pronto")))) gravar(l); }
    private List<Item> itens(boolean pronto) { List<Item> r = new ArrayList<>(); for (Map<String,Object> m : ler()) { Item i = new Item(m); if (i.pronto == pronto) r.add(i); } return r; }
    public synchronized List<Item> abertas() { return itens(false); }
    public synchronized List<Item> prontas() { return itens(true); }
}
