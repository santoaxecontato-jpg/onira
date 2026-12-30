package com.aiuniverse.nexus.core;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "Comando WhatsApp": answers the company's customers from its own base, without any model and without cost.
 *  It only decides. Sending, asking Claude and saving contacts are done by the tablet (ZapLink), so all of this is tested without Android.
 *  Rules: only individual chats, only when the customer wrote last, complaints and money always go to the owner, at most one answer per chat
 *  every few minutes and a limit per hour. It never says it is a person: whoever asks goes to the owner. */
public final class Zap {
    public enum Kind { SEND, CLAUDE, LUCCA, SKIP }
    public static final class Decision {
        public final Kind kind; public final String text, label, why;
        Decision(Kind k, String t, String l, String w) { kind = k; text = t; label = l; why = w; }
        @Override public String toString() { return kind + (text.isEmpty() ? "" : ": " + text) + (label.isEmpty() ? "" : " [" + label + "]") + (why.isEmpty() ? "" : " (" + why + ")"); }
    }
    static final class Entry {
        final String id, label, answer; final List<String[]> any = new ArrayList<>(); final boolean alone, learned;
        Entry(String id, String label, String answer, boolean alone, boolean learned) { this.id = id; this.label = label; this.answer = answer; this.alone = alone; this.learned = learned; }
    }

    public static final long GAP = 3 * 60_000L; public static final int PER_HOUR = 30; static final int MAX_LEARNED = 300;
    private final List<Entry> base = new ArrayList<>(); private final Store store; private String source = "";
    public Zap(Store s, String text) { store = s; load(text == null || text.trim().isEmpty() ? builtIn() : text); }

    public static String builtIn() {
        try (InputStream in = Zap.class.getResourceAsStream("/onira/whatsapp/base.txt")) { if (in == null) return ""; java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); byte[] buf = new byte[8192]; for (int r; (r = in.read(buf)) > 0; ) b.write(buf, 0, r); return new String(b.toByteArray(), StandardCharsets.UTF_8); } catch (Exception e) { return ""; }
    }
    /** The base as Claude reads it: the same answers the tablet gives, so both say the same thing. */
    public String source() { return source; }
    public int size() { return base.size(); }

    private void load(String text) {
        StringBuilder src = new StringBuilder();
        for (String line : text.split("\n")) {
            String l = line.trim(); if (l.isEmpty() || l.startsWith("#")) continue; String[] p = l.split("\\s*\\|\\s*", 4); if (p.length < 4) continue;
            boolean alone = p[0].startsWith("so:"); Entry e = new Entry(alone ? p[0].substring(3) : p[0], p[1].equals("-") ? "" : p[1], p[3].replace("\\n", "\n"), alone, false);
            for (String g : p[2].split(";")) { String k = Text.key(g); if (!k.isEmpty()) e.any.add(k.split(" ")); }
            if (!e.any.isEmpty()) { base.add(e); if (!e.answer.equals("LUCCA")) src.append("- ").append(e.id).append(": ").append(e.answer.replace("\n", " ")).append('\n'); }
        }
        source = src.toString();
    }

    // ---- reading a message ----
    private static int fits(String[] words, String[] trigger) {
        int i = 0;
        // Every word of the trigger has to start a word of the message, in any order.
        for (String t : trigger) { boolean found = false; for (String w : words) if (w.startsWith(t)) { found = true; break; } if (!found) return 0; i += t.length(); }
        return i;
    }
    private static int score(Entry e, String[] words) { int best = 0; for (String[] t : e.any) best = Math.max(best, fits(words, t)); return best; }
    private static final Pattern LIST = Pattern.compile("(?m)^\\s*(?:\\d+|[-•*]|\\d+\\s*x)\\s*\\S");
    /** A shopping list (several lines with quantities) is a quote: the owner prices it. */
    static boolean list(String msg) { Matcher m = LIST.matcher(msg); int n = 0; while (m.find()) n++; return n >= 4 || msg.split("\n").length >= 6; }
    static boolean media(String msg) { String k = Text.key(msg); return k.isEmpty() || k.matches("(?:foto|imagem|video|audio|mensagem de voz|figurinha|documento|arquivo|localizacao|contato)(?: \\d+:\\d+)?"); }

    /** What the company's base answers for this message. Empty when nothing fits. */
    public Decision fromBase(String msg) {
        if (media(msg)) return new Decision(Kind.LUCCA, "", "", "foto, áudio ou arquivo");
        if (list(msg)) return new Decision(Kind.LUCCA, "", "Orçamento", "lista para orçamento");
        String k = Text.key(msg); String[] words = k.split(" "); String label = label(msg);
        for (Entry e : base) if (e.answer.equals("LUCCA") && score(e, words) > 0) return new Decision(Kind.LUCCA, "", label, "assunto do Lucca");
        List<Entry> hit = new ArrayList<>(); int top = 0;
        for (Entry e : base) { if (e.answer.equals("LUCCA")) continue; int s = score(e, words); if (s == 0) continue; if (e.alone && rest(words, e) > 1) continue; hit.add(e); top = Math.max(top, s); }
        if (hit.isEmpty()) { Entry l = learned(words); return l == null ? new Decision(Kind.CLAUDE, "", label, "a base não tem") : new Decision(Kind.SEND, l.answer, label.isEmpty() ? l.label : label, "aprendida"); }
        // A greeting next to a real question is not answered alone.
        if (hit.size() > 1) hit.removeIf(e -> e.alone);
        Set<String> text = new LinkedHashSet<>(); String lab = ""; for (Entry e : hit) { if (text.size() < 2) text.add(e.answer); if (lab.isEmpty()) lab = e.label; } if (lab.isEmpty()) lab = label;
        return new Decision(Kind.SEND, String.join("\n\n", text), lab, "base: " + hit.get(0).id);
    }
    /** Words left over after a greeting, to tell "oi" from "oi, quanto custa a vela?". */
    private static int rest(String[] words, Entry e) { int left = 0; for (String w : words) { boolean in = false; for (String[] t : e.any) for (String x : t) if (w.startsWith(x)) in = true; if (!in && w.length() > 2) left++; } return left; }

    static String label(String msg) {
        String k = Text.key(msg);
        if (k.matches(".*\\b(?:santo ?drop|dropship|drop shipping|loja pronta|minha loja|sem estoque|ser revendedor)\\w*.*")) return "SantoDrop";
        if (k.matches(".*\\b(?:atacado|lojista|revend|tabela|catalogo|terreiro)\\w*.*")) return "Atacado";
        if (k.matches(".*\\b(?:quanto|valor|preco|orcamento|tem |voces tem|vcs tem|custa)\\w*.*")) return "Orçamento";
        return "";
    }
    private static final Pattern NAME = Pattern.compile("(?i)(?:me chamo|meu nome (?:é|e)|aqui (?:é|e) (?:a |o )?|sou (?:a |o ))([A-ZÁÉÍÓÚÂÊÔÃÕÇ][a-záéíóúâêôãõç]{2,}(?: [A-ZÁÉÍÓÚÂÊÔÃÕÇ][a-záéíóúâêôãõç]{2,})?)");
    static final Set<String> NOT_NAMES = new LinkedHashSet<>(Arrays.asList("Lojista", "Revendedor", "Revendedora", "Cliente", "Mae", "Mãe", "Pai", "Filho", "Filha", "Umbandista", "Candomblecista", "Iniciante"));
    /** The name to save the contact with: the one the person said, or the profile name when the number is not saved. Never a guess. */
    public static String name(String title, String msg) {
        Matcher m = NAME.matcher(msg == null ? "" : msg); if (m.find() && !NOT_NAMES.contains(m.group(1).split(" ")[0])) return m.group(1);
        String t = title == null ? "" : title.trim(); if (t.startsWith("~")) { t = t.substring(1).trim(); return t.matches("[\\p{L} ]{3,40}") ? t : ""; }
        return "";
    }
    /** A chat title that is only a number means the contact is not saved yet. */
    public static boolean unsaved(String title) { return title != null && title.replaceAll("[\\s()+\\-~]", "").matches("\\d{10,14}"); }

    private static Object safe(String s) { try { return s == null ? null : Json.parse(s); } catch (RuntimeException e) { return null; } }
    // ---- learning ----
    private static Set<String> content(String[] words) { Set<String> s = new LinkedHashSet<>(); for (String w : words) if (w.length() >= 4) s.add(w); return s; }
    private Entry learned(String[] words) {
        Set<String> a = content(words); if (a.size() < 2) return null; Entry best = null; double top = 0;
        for (Object o : Json.list(safe(store.read("zap_aprendido")))) {
            Map<String,Object> m = Json.map(o); Set<String> b = content(Json.str(m.get("p")).split(" ")); if (b.isEmpty()) continue;
            Set<String> both = new LinkedHashSet<>(a); both.retainAll(b); Set<String> all = new LinkedHashSet<>(a); all.addAll(b); double j = both.size() / (double) all.size();
            if (j > top) { top = j; best = new Entry("aprendida", Json.str(m.get("e")), Json.str(m.get("r")), false, true); }
        }
        return top >= 0.6 ? best : null;
    }
    /** Keeps an answer Claude gave, so the same question is answered next time without asking anyone.
     *  Only the question's words are kept: never the name or number of whoever asked. */
    public boolean learn(String question, String answer, String label) {
        String k = Text.key(question).replaceAll("\\b\\d{4,}\\b", "").replaceAll("\\s+", " ").trim(); if (content(k.split(" ")).size() < 2 || answer == null || answer.trim().isEmpty() || answer.trim().equals("LUCCA")) return false;
        List<Object> l = new ArrayList<>(Json.list(safe(store.read("zap_aprendido")))); Map<String,Object> m = new LinkedHashMap<>(); m.put("p", k); m.put("r", answer.trim()); m.put("e", label == null ? "" : label);
        l.removeIf(o -> Json.str(Json.map(o).get("p")).equals(k)); l.add(m); while (l.size() > MAX_LEARNED) l.remove(0); store.write("zap_aprendido", Json.write(l)); return true;
    }
    public int learnedCount() { return Json.list(safe(store.read("zap_aprendido"))).size(); }

    // ---- pace ----
    private Map<String,Object> state() { Map<String,Object> m = Json.object(store.read("zap")); return m == null ? new LinkedHashMap<>() : new LinkedHashMap<>(m); }
    /** Why it must not answer this chat now, or empty. */
    public String pace(String chat, long now) {
        Map<String,Object> s = state(); Map<String,Object> last = Json.map(s.get("chats")); long at = Json.num(last.get(chat));
        if (now - at < GAP) return "respondeu essa conversa há pouco";
        int n = 0; for (Object o : Json.list(s.get("hora"))) if (now - ((Number) o).longValue() < 3_600_000L) n++;
        return n >= PER_HOUR ? "limite de " + PER_HOUR + " respostas por hora" : "";
    }
    public void sent(String chat, long now) {
        Map<String,Object> s = state(); Map<String,Object> chats = new LinkedHashMap<>(Json.map(s.get("chats"))); chats.put(chat, now); while (chats.size() > 500) chats.remove(chats.keySet().iterator().next());
        List<Object> h = new ArrayList<>(); for (Object o : Json.list(s.get("hora"))) if (now - ((Number) o).longValue() < 3_600_000L) h.add(o); h.add(now);
        s.put("chats", chats); s.put("hora", h); store.write("zap", Json.write(s));
    }

    /** The whole decision for one new message. */
    public Decision decide(String chat, String msg, boolean group, boolean customerLast, long now) {
        if (group) return new Decision(Kind.SKIP, "", "", "grupo");
        if (!customerLast) return new Decision(Kind.SKIP, "", "", "a última mensagem já é sua");
        Decision d = fromBase(msg); if (d.kind == Kind.LUCCA) return d;
        String wait = pace(chat, now); return wait.isEmpty() ? d : new Decision(Kind.SKIP, "", d.label, wait);
    }

    /** What Claude reads when the base has no answer. He answers with the text to send, or LUCCA. */
    public String guide() {
        return "Você escreve, pelo WhatsApp Business da Santo Axé (distribuidora de artigos de Umbanda e Candomblé em Atibaia/SP) e do SantoDrop, a resposta a uma mensagem de cliente. "
            + "Responda SOMENTE com o texto que será enviado ao cliente, em português, curto e cordial, sem emojis em excesso, sem assinar com nome. "
            + "Use só o que está na base abaixo ou o que conferir agora em https://santoaxeoficial.com.br ou https://drop.santoaxeoficial.com.br. Nunca invente preço, prazo de entrega, estoque, cupom ou condição. "
            + "Itens de tabacaria só existem na loja física, para retirar: não informe preço nem link deles. "
            + "Responda exatamente LUCCA, e nada mais, quando: não tiver certeza; for reclamação, troca, atraso ou pagamento; pedirem uma pessoa ou perguntarem se é robô; for orçamento de vários itens; ou o assunto não for da loja. "
            + "Não use ferramentas do tablet.\n\nBase da empresa:\n" + source;
    }
}
