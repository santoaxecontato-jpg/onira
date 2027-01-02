package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import com.aiuniverse.nexus.core.business.*;
import com.aiuniverse.nexus.core.fin.Fin;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/** NATIVO PRIMEIRO: every phrase of qa/core/nativa/frases.tsv goes through the same core the tablet builds (all the specialties,
 *  in the tablet's order) and the same rule CoreDevice.handle and AgentEngine.work apply before calling an outside model.
 *  Counts what reaches an outside model without need, what was taken from a model that needed it, and does it again with the
 *  network marked as missing. args: [-v] [--sem-limite] */
public final class NativaTest {
    @SuppressWarnings("unchecked") static <T> T none(Class<T> c) { return (T) Proxy.newProxyInstance(c.getClassLoader(), new Class<?>[]{c}, (p, m, a) -> { Class<?> r = m.getReturnType(); return r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : r == long.class ? (Object) 0L : r == List.class ? new ArrayList<>() : r == Map.class ? new HashMap<>() : r == String.class ? "" : null; }); }
    static Fin finances(Store s) { return new Fin(s, new Fin.Port() { public java.time.LocalDateTime now() { return java.time.LocalDateTime.of(2027, 1, 5, 10, 0); } public String remind(String t, String d, LocalDate day, java.time.LocalTime at) { return ""; } public void forget(String id) {} public List<Object> orders(LocalDate from, LocalDate to) { return new ArrayList<>(); } }); }
    /** The tablet's commands, with nothing playing and an empty calendar. */
    static final class Loja implements Comandos.Device {
        public Comandos.Musica tocar(String p, String l) { Comandos.Musica m = new Comandos.Musica(); m.instalado = m.pedido = m.tocando = m.voltou = true; return m; }
        public Map<String,Object> painel() { return null; } public List<Object> mundo() { return new ArrayList<>(); }
        public List<Map<String,Object>> agenda(String a, String b) { return new ArrayList<>(); } public List<Map<String,Object>> avisos() { return new ArrayList<>(); }
        public Map<String,Object> whatsapp() { return null; }
    }
    /** A tablet whose network can be taken away: tools that need the internet are recorded, so the test sees whether they were tried. */
    static final class Mesa extends Bench { boolean fica; @Override public boolean confirm(String t) { boolean y = super.confirm(t); return y && !(fica && t.startsWith("O modo só base está ligado")); }
        boolean offline; final List<String> net = new ArrayList<>();
        Mesa() { super(new TestEnv()); }
        @Override public String probe(String w) { if (w.equals("rede")) return offline ? "0" : "1"; return super.probe(w); }
        @Override public String run(Act a) throws Exception { ToolBook.Tool t = ToolBook.get(a.tool); if (t != null && t.network) net.add(a.tool); return super.run(a); }
    }
    static Core core; static Mesa b; static Store.Ram s;
    static void start() {
        b = new Mesa(); s = new Store.Ram(); core = new Core(b, s);
        core.learnField(new Sistema(b, none(Sistema.Port.class), s)); core.learnField(new Agendadas(b, none(Agendadas.Book.class), java.time.ZoneId.of("America/Sao_Paulo")));
        core.learnField(new Guia(b, none(Guia.Port.class))); core.learnField(new Velocidade(() -> "", 215)); Fin fin = finances(s); core.learnField(fin);
        core.learnField(new com.aiuniverse.nexus.core.fontes.Fontes(b, none(com.aiuniverse.nexus.core.fontes.Fontes.Port.class), s, none(com.aiuniverse.nexus.core.business.link.Net.class), none(com.aiuniverse.nexus.core.business.link.Net.Keys.class)));
        core.learnField(new Volumes(none(Volumes.Port.class))); core.learnField(new AcoesTablet(a -> "Feito.")); new Comandos(b, s, new Loja()).attach(core);
        Business z = new Business(b, core.memory, s); core.learnField(z); // BusinessLink plugs it in as the screen starts
        Company c = z.books.add("Exemplo Velas"); LocalDate a = LocalDate.of(2026, 12, 1); c.put("receita_liquida", 1000, a, a.plusDays(30), "sistema de vendas", "confirmado", LocalDate.of(2027, 1, 5), "BRL"); c.put("receita_liquida", 2000, a.minusMonths(1), a.minusDays(1), "sistema de vendas", "confirmado", LocalDate.of(2027, 1, 5), "BRL"); z.books.save(c);
        core.notes("- Lembrete: preciso comprar velas\n- Lembrete: a senha do cadeado é a data do aniversário\n- Lembrete: a cliente Marta prefere entrega à tarde");
    }
    /** What happened to one request, in the words of AgentEngine.work: "IA" when an outside model gets it (whole or a part). */
    static String outcome(String said, Core.Answer a, boolean canAsk) {
        if (!a.handled) return "IA"; if (!a.forAi.isEmpty()) return "IA(parte)";
        if (canAsk && Core.talvezIa(said, a)) return "IA"; // CoreDevice.handle
        if (a.result == null || a.result.receipts.isEmpty()) return a.reading != null && !a.reading.question.isEmpty() ? "?" : "*";
        StringBuilder t = new StringBuilder(); for (Receipt r : a.result.receipts) t.append(t.length() == 0 ? "" : ",").append(r.act.tool); return t.toString();
    }
    static boolean fits(String want, String got) {
        if (want.equals("IA")) return got.startsWith("IA"); if (got.startsWith("IA")) return false; if (want.equals("*")) return true;
        String first = got.split(",")[0]; for (String w : want.split("\\|")) if (w.equals(first) || w.equals("?") && got.equals("?") || w.equals("*")) return true; return false;
    }

    public static void main(String[] x) throws Exception {
        set("frases.tsv", x, true); set("reserva.tsv", x, false);
        System.out.println("PASS nativo primeiro e sem internet");
    }
    /** @param strict the set the rules were corrected against: any defect fails. The reserve only fails when it takes a sentence from a model. */
    static void set(String file, String[] x, boolean strict) throws Exception {
        boolean v = Arrays.asList(x).contains("-v"); System.out.println("== " + file);
        List<String[]> all = new ArrayList<>(); for (String l : Files.readAllLines(Paths.get("qa/core/nativa/" + file), StandardCharsets.UTF_8)) { if (l.trim().isEmpty() || l.startsWith("#")) continue; String[] p = l.split("\t"); if (p.length != 3) throw new AssertionError("linha mal formada: " + l); all.add(p); }
        int nativas = 0, ia = 0; for (String[] p : all) if (p[1].startsWith("IA")) ia++; else nativas++;
        int[] off = new int[2];
        for (boolean offline : new boolean[]{false, true}) {
            start(); b.offline = offline; int sem = 0, errada = 0, tomada = 0, claro = 0, outros = 0; Map<String,int[]> cat = new TreeMap<>(); long worst = 0; List<String> bad = new ArrayList<>();
            for (String[] p : all) {
                b.clock += 400_000; b.net.clear(); long t0 = System.nanoTime(); Core.Answer a = core.handle(p[2], true); long ms = (System.nanoTime() - t0) / 1_000_000; worst = Math.max(worst, ms);
                boolean known = p[1].endsWith("!"); String want = known ? p[1].substring(0, p[1].length() - 1) : p[1];
                String got = outcome(p[2], a, true); boolean good = fits(want, got); int[] c = cat.computeIfAbsent(p[0], k -> new int[3]); c[0]++;
                if (known && !good) { if (!offline) { outros++; bad.add("· defeito conhecido de outra frente [" + p[0] + "] " + p[2] + " → " + got); } else if (want.equals("IA")) claro++; c[1]++; }
                else if (!offline) {
                    if (good) c[1]++; else if (got.startsWith("IA")) { sem++; c[2]++; bad.add("✗ vai à IA sem precisar [" + p[0] + "] " + p[2] + "  (queria " + p[1] + ")"); } else if (want.equals("IA")) { tomada++; bad.add("✗ tomou frase da IA [" + p[0] + "] " + p[2] + " → " + got); } else { errada++; bad.add("✗ ferramenta errada [" + p[0] + "] " + p[2] + " → " + got + "  (queria " + p[1] + ")"); }
                } else {
                    // without the internet, native answers still come; the rest says it needs the internet, at once, and nothing that needs the network is tried
                    if (want.equals("IA")) { boolean says = a.handled && Text.key(a.text).contains("internet"); if (says) claro++; else bad.add("✗ sem internet e não disse [" + p[0] + "] " + p[2] + " → " + got + " " + a.text); }
                    else if (good) c[1]++; else if (got.startsWith("IA")) { sem++; bad.add("✗ sem internet foi à IA [" + p[0] + "] " + p[2]); } else if (!b.net.isEmpty()) { bad.add("✗ sem internet tentou a rede [" + p[0] + "] " + p[2] + " → " + b.net); errada++; }
                    else if (!a.text.isEmpty() && Text.key(a.text).contains("internet")) { c[1]++; } else { errada++; bad.add("✗ sem internet [" + p[0] + "] " + p[2] + " → " + got + " " + a.text); }
                    if (!b.net.isEmpty()) bad.add("✗ sem internet chamou ferramenta de rede: " + p[2] + " → " + b.net);
                }
                if (v) System.out.println((good ? "  ok " : "  -- ") + (offline ? "[sem rede] " : "") + p[2] + " → " + got + (a.text.isEmpty() ? "" : "  | " + a.text.replace('\n', ' ').substring(0, Math.min(110, a.text.length()))));
            }
            for (String l : bad) System.out.println(l);
            StringBuilder k = new StringBuilder(); for (Map.Entry<String,int[]> e : cat.entrySet()) if (!e.getKey().equals("fora")) k.append(k.length() == 0 ? "" : ", ").append(e.getKey()).append(' ').append(e.getValue()[1]).append('/').append(e.getValue()[0]);
            if (!offline) System.out.println("NATIVO PRIMEIRO: " + all.size() + " frases (" + nativas + " nativas, " + ia + " que precisam de IA). Foram à IA sem precisar: " + sem + " de " + nativas + "; ferramenta nativa errada: " + errada + "; tomadas da IA: " + tomada + " de " + ia + "; defeitos conhecidos de outras frentes: " + outros + ". Por área: " + k + ". Pior leitura: " + worst + " ms.");
            else System.out.println("SEM INTERNET: nativas que responderam: " + (nativas - sem - errada) + " de " + nativas + "; das " + ia + " que precisam de IA, " + claro + " disseram na hora que precisam de internet. Pior tempo: " + worst + " ms.");
            if (!Arrays.asList(x).contains("--sem-limite")) { if (offline) { off[0] = sem + errada; off[1] = ia - claro; } else if ((strict ? sem + errada : 0) + tomada > 0) throw new AssertionError("NATIVO PRIMEIRO reprovado em " + file + ": " + sem + " à IA sem precisar, " + errada + " erradas, " + tomada + " tomadas"); }
        }
        if (off[1] > 0 || strict && off[0] > 0) throw new AssertionError("SEM INTERNET reprovado em " + file + ": " + off[0] + " nativas falharam, " + off[1] + " sem aviso claro");
    }
}
