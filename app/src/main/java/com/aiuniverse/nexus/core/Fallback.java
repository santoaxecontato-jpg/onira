package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Smart Fallback: which tool tries next, and what each kind of failure means. Only rules; the calls are made by whoever asks (AiRouter, Media).
 *  Order: native, learned, local tool, local model, specialised free, other compatible free, a paid account already linked (only with a yes),
 *  never a new paid service. A tool without the capacity is never asked: a text model does not receive an image request. */
public final class Fallback {
    /** One tool that could do the task, with its live state. */
    public static final class Opcao {
        public final String id, nome; public final Catalogo.Classe classe; public final Set<String> caps = new LinkedHashSet<>();
        public boolean internet = true, pc, pronta = true, autorizada, preferida; public long descansaAte; public String falta = "";
        public Opcao(String id, String nome, Catalogo.Classe classe, String... caps) { this.id = id; this.nome = nome; this.classe = classe; this.caps.addAll(Arrays.asList(caps)); }
        public static Opcao de(Catalogo.Item i) { Opcao o = new Opcao(i.id, i.nome, i.classe, i.caps.toArray(new String[0])); o.internet = !i.semInternet; o.pc = i.pc; if (!i.chamavel()) { o.pronta = false; o.falta = i.incompleta() ? "ligada, mas ainda não sei chamar" : ""; } return o; }
        boolean paga() { return classe.paga(); }
    }
    /** A failure whose kind is known by whoever called. {@code talvezFeito}: the request may have reached the service (sending, publishing, ordering). */
    public static final class Falhou extends Exception {
        private static final long serialVersionUID = 1L;
        public final Etapa.Falha tipo; public final boolean talvezFeito; public final long ate;
        public Falhou(Etapa.Falha tipo, String texto, boolean talvezFeito, long ate) { super(texto); this.tipo = tipo; this.talvezFeito = talvezFeito; this.ate = ate; }
        public Falhou(Etapa.Falha tipo, String texto) { this(tipo, texto, false, 0); }
    }
    public interface Tentativa<T> { /** @param ajuste second try after an incompatible format: use a simpler one. */ T tentar(Opcao o, boolean ajuste) throws Exception; }
    public interface Sono { void dormir(long ms) throws InterruptedException; }

    public static final class Pedido {
        public final String tarefa, capacidade, verbo; public String texto = "";
        /** Sending, publishing, ordering: never repeated without checking the previous one. */ public boolean naoIdempotente;
        public boolean internet = true; public int maxTentativas = 6, maxPagas = 1; public long prazo = 120_000, espera = 1_500;
        /** A passing failure is tried again only when it came back this fast: a video that took minutes is not asked twice. */ public long repetirSeAte = Long.MAX_VALUE;
        /** @param verbo what is being done, for the sentences: "gerar a imagem", "responder". */
        public Pedido(String tarefa, String capacidade, String verbo) { this.tarefa = tarefa == null ? "" : tarefa; this.capacidade = capacidade; this.verbo = verbo; }
    }
    public enum Fim { FEITO, AUTORIZAR, CONFERIR, DESISTIU }
    public static final class Resultado<T> {
        public Fim fim = Fim.DESISTIU; public T valor; public Opcao usada, pedir; public String texto = ""; public int tentativas;
        public final List<String> motivos = new ArrayList<>(), falta = new ArrayList<>(), trocas = new ArrayList<>();
    }

    public volatile Etapa.Ouvinte ouvinte; public final Historico historico; public LongSupplier relogio = System::currentTimeMillis; public Sono sono = Thread::sleep;
    public Fallback(Historico h) { historico = h == null ? new Historico() : h; }

    /* ---- the kind of a failure ---- */
    /** Reads the kind from the exception: the type when it was said, otherwise the class and the words of the message. */
    public static Etapa.Falha tipo(Throwable e) {
        if (e instanceof Falhou) return ((Falhou) e).tipo;
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.NoRouteToHostException) return Etapa.Falha.SEM_INTERNET;
        if (e instanceof java.net.SocketTimeoutException || e instanceof java.net.ConnectException) return Etapa.Falha.TEMPORARIA;
        String m = Text.fold(String.valueOf(e.getMessage()));
        if (m.matches(".*\\b(?:sem conexao com a internet|sem internet)\\b.*")) return Etapa.Falha.SEM_INTERNET;
        if (m.matches(".*\\b(?:permissao|permissoes)\\b.*")) return Etapa.Falha.SEM_PERMISSAO;
        if (m.matches(".*\\b(?:limite|cota|quota|429|402)\\b.*")) return Etapa.Falha.LIMITE;
        if (m.matches(".*\\b(?:chave recusada|falta conectar|falta o account id|falta o api token|nao tem acesso|aceite o uso|token recusado|account id nao encontrado|recusou o acesso)\\b.*")) return Etapa.Falha.CONFIGURACAO;
        if (m.matches(".*\\b(?:filtro de conteudo|formato|nao aceitou)\\b.*")) return Etapa.Falha.FORMATO;
        if (m.matches(".*\\b(?:nao esta disponivel|nenhum modelo compativel|exige plano pago|erro 404|erro 410)\\b.*")) return Etapa.Falha.INDISPONIVEL;
        if (m.matches(".*\\b(?:resposta vazia|nao devolveu)\\b.*")) return Etapa.Falha.BAIXA_QUALIDADE;
        if (m.matches(".*\\b(?:demorou|sem capacidade agora|erro 5\\d\\d|falha de conexao|tente mais tarde|tente em alguns minutos|interrompida)\\b.*")) return Etapa.Falha.TEMPORARIA;
        return Etapa.Falha.INDISPONIVEL;
    }
    private static boolean leve(Etapa.Falha f) { return f == Etapa.Falha.TEMPORARIA || f == Etapa.Falha.LIMITE || f == Etapa.Falha.SEM_INTERNET || f == Etapa.Falha.SEM_PERMISSAO || f == Etapa.Falha.CONFIGURACAO; }

    /* ---- the order ---- */
    private static int degrau(Opcao o, String cap) {
        int c = o.classe.ordem;
        // Free: the one made for this capacity first, then any other free one that can do it.
        if (c == 4) return o.caps.iterator().next().equals(cap) ? 4 : 5;
        return c == 7 ? 8 : c == 6 ? 7 : c;
    }
    /** Only options with the capacity. Inside each step the caller's order stays (speed, preference); learning only moves with enough evidence. */
    public List<Opcao> ordenar(Pedido p, List<Opcao> todas) {
        List<Opcao> l = new ArrayList<>(); for (Opcao o : todas) if (o.caps.contains(p.capacidade)) l.add(o);
        List<Opcao> base = new ArrayList<>(l); long now = relogio.getAsLong(); String caminho = historico.caminho(p.capacidade, now);
        l.sort((a, b) -> {
            boolean pa = a.preferida && (!a.paga() || a.autorizada), pb = b.preferida && (!b.paga() || b.autorizada); if (pa != pb) return pa ? -1 : 1;
            // The way learned to work for this task goes before the others (never a paid one).
            boolean ca = !a.paga() && a.id.equals(caminho), cb = !b.paga() && b.id.equals(caminho); if (ca != cb) return ca ? -1 : 1;
            int x = Integer.compare(degrau(a, p.capacidade), degrau(b, p.capacidade)); if (x != 0) return x;
            x = Integer.compare(historico.grupo(a.id, p.capacidade, now), historico.grupo(b.id, p.capacidade, now)); if (x != 0) return x;
            return Integer.compare(base.indexOf(a), base.indexOf(b));
        });
        return l;
    }

    private void diz(Pedido p, Etapa.Tipo t, String texto, Opcao o, int vez, int restantes, Etapa.Falha f) {
        Etapa.Ouvinte v = ouvinte; if (v == null) return; try { v.etapa(new Etapa(p.tarefa, t, texto, o == null ? "" : o.nome, vez, restantes, f, relogio.getAsLong())); } catch (RuntimeException ignored) { /* whoever shows must not stop the task */ }
    }
    static String artigo(String nome) { return nome.matches("(?i)(?:a |o |as |os ).*") ? nome : (nome.matches("(?i)(?:cerebras|nvidia|groq|cloudflare|mistral|busca|voz).*") ? "a " : "o ") + nome; }
    static String por(String nome) { String a = artigo(nome); return a.startsWith("a ") ? "pela " + a.substring(2) : a.startsWith("o ") ? "pelo " + a.substring(2) : "por " + a; }
    private static String frase(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    /** Tries one option after another, by the order above and the rules of each failure. Never spends on a paid one without {@link Opcao#autorizada}. */
    public <T> Resultado<T> executar(Pedido p, List<Opcao> todas, Tentativa<T> t) throws InterruptedException {
        if (SoBase.fechado()) { Resultado<T> n = new Resultado<>(); n.texto = "Modo só base: não consulto nada de fora."; return n; }
        Resultado<T> r = new Resultado<>(); List<Opcao> fila = ordenar(p, todas), descansando = new ArrayList<>(); long t0 = relogio.getAsLong();
        Corrida c = new Corrida(); c.semNet = !p.internet; Historico.Tarefa h = historico.comecar(p, t0);
        diz(p, Etapa.Tipo.INICIO, frase(p.verbo), null, 0, fila.size(), null);
        try {
            for (int i = 0; i < fila.size() && !c.parar; i++) {
                Opcao o = fila.get(i);
                if (!o.pronta) { if (!o.falta.isEmpty()) r.falta.add(o.nome + ": " + o.falta); continue; }
                if (o.descansaAte > relogio.getAsLong()) { if (!o.paga()) descansando.add(o); continue; }
                if (uma(p, o, fila.size() - i - 1, t, r, c, h, t0)) return r;
            }
            // Only resting ones were left: a short rest may be over, and the caller's own lock (quota) still decides.
            if (r.tentativas == 0) for (int i = 0; i < descansando.size() && !c.parar; i++) if (uma(p, descansando.get(i), descansando.size() - i - 1, t, r, c, h, t0)) return r;
        } catch (InterruptedException e) { h.fechar("", relogio.getAsLong() - t0, false); historico.salvar(); throw e; }
        if (r.fim == Fim.CONFERIR) return r;
        h.fechar("", relogio.getAsLong() - t0, false);
        StringBuilder b = new StringBuilder("Não consegui " + p.verbo + " pelas ferramentas gratuitas disponíveis.");
        if (r.pedir != null) {
            r.fim = Fim.AUTORIZAR; b.append(" Posso consultar ").append(artigo(r.pedir.nome)).append(r.pedir.classe == Catalogo.Classe.ASSINATURA ? " utilizando sua franquia?" : ", que cobra por uso na sua conta?");
            r.texto = b.toString(); h.pediu(r.pedir.id); historico.salvar(); diz(p, Etapa.Tipo.AUTORIZACAO, r.texto, r.pedir, 0, 0, null); return r;
        }
        if (!r.motivos.isEmpty()) b.append(" ").append(frase(String.join("; ", r.motivos))).append('.');
        if (c.semNet) b.append(" Estou sem internet; o que funciona sem ela continua funcionando.");
        if (r.tentativas == 0 && !r.falta.isEmpty()) b.append(" Falta: ").append(String.join("; ", r.falta)).append('.');
        for (Opcao o : todas) if (o.caps.contains(p.capacidade) && o.classe == Catalogo.Classe.PAGA_NOVA) { b.append(" ").append(frase(artigo(o.nome))).append(" faz isso, mas é pago e você não tem; não contrato nada sem você pedir."); break; }
        r.fim = Fim.DESISTIU; r.texto = b.toString(); historico.salvar(); diz(p, Etapa.Tipo.DESISTENCIA, r.texto, null, 0, 0, c.porque); return r;
    }
    private static final class Corrida { boolean semNet, parar, provou; int pagas; Opcao antes; Etapa.Falha porque; }
    /** One option, with its own retry and adjustment. True when the task ended here (done or must be checked). */
    private <T> boolean uma(Pedido p, Opcao o, int restantes, Tentativa<T> t, Resultado<T> r, Corrida c, Historico.Tarefa h, long t0) throws InterruptedException {
        if (c.semNet && o.internet) return false;
        if (o.classe == Catalogo.Classe.PAGA_NOVA) return false;
        if (o.paga() && !o.autorizada) { if (r.pedir == null) r.pedir = o; return false; }
        if (o.paga() && c.pagas >= p.maxPagas) return false;
        if (r.tentativas >= p.maxTentativas || relogio.getAsLong() - t0 > p.prazo) { r.motivos.add("parei no limite de " + (r.tentativas >= p.maxTentativas ? p.maxTentativas + " tentativas" : p.prazo / 1000 + " segundos")); c.parar = true; return false; }
        if (c.antes != null) { String m = "Troquei " + artigo(c.antes.nome) + " " + por(o.nome) + " (" + Historico.explica(Text.fold(c.porque.name()).replace('_', ' ')) + ")"; r.trocas.add(m); h.troca(c.antes.id, o.id, c.porque); diz(p, Etapa.Tipo.TROCA, m, o, 0, restantes, c.porque); }
        if (o.paga()) c.pagas++;
        boolean ajuste = false;
        for (int vez = 1; ; vez++) {
            r.tentativas++; diz(p, Etapa.Tipo.FERRAMENTA, "Tentando " + artigo(o.nome), o, vez, restantes, null); long a = relogio.getAsLong();
            try {
                T v = t.tentar(o, ajuste); historico.registrar(o.id, p.capacidade, null, relogio.getAsLong()); h.tentou(o.id, null, relogio.getAsLong() - a);
                if (Filme.CAPACIDADE.equals(p.capacidade)) historico.aprender(p.capacidade, o.id, c.provou, relogio.getAsLong());
                r.fim = Fim.FEITO; r.valor = v; r.usada = o; r.texto = r.trocas.isEmpty() ? "" : String.join(". ", r.trocas) + ".";
                h.fechar(o.id, relogio.getAsLong() - t0, o.paga()); historico.salvar(); diz(p, Etapa.Tipo.CONCLUIDO, frase(p.verbo) + ": pronto", o, vez, 0, null); return true;
            } catch (InterruptedException e) { throw e; }
            catch (Exception e) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                Etapa.Falha f = tipo(e); Falhou fe = e instanceof Falhou ? (Falhou) e : null; String msg = e.getMessage() == null ? "falhou" : e.getMessage();
                historico.registrar(o.id, p.capacidade, f, relogio.getAsLong()); h.tentou(o.id, f, relogio.getAsLong() - a);
                diz(p, Etapa.Tipo.FALHA, frase(artigo(o.nome)) + ": " + msg, o, vez, restantes, f);
                if (p.naoIdempotente && fe != null && fe.talvezFeito) {
                    r.fim = Fim.CONFERIR; r.usada = o; r.texto = "Não sei se deu para " + p.verbo + " " + por(o.nome) + " (" + msg + "). Confira antes: não tentei de novo para não fazer duas vezes.";
                    h.fechar("", relogio.getAsLong() - t0, false); historico.salvar(); diz(p, Etapa.Tipo.DESISTENCIA, r.texto, o, vez, 0, f); return true;
                }
                if (f == Etapa.Falha.TEMPORARIA && vez == 1 && relogio.getAsLong() - a <= p.repetirSeAte) { sono.dormir(p.espera); continue; }
                if ((f == Etapa.Falha.INCOMPATIVEL || f == Etapa.Falha.FORMATO) && !ajuste) { ajuste = true; continue; }
                if (f == Etapa.Falha.LIMITE) { o.descansaAte = fe != null && fe.ate > 0 ? fe.ate : relogio.getAsLong() + 3_600_000L; historico.descansar(o.id, o.descansaAte); }
                if (f == Etapa.Falha.SEM_INTERNET) c.semNet = true;
                if (f == Etapa.Falha.SEM_PERMISSAO || f == Etapa.Falha.CONFIGURACAO) r.falta.add(o.nome + ": " + msg);
                if (!leve(f)) { c.provou = true; historico.desaprender(p.capacidade, o.id); }
                r.motivos.add(o.nome + ": " + msg); c.antes = o; c.porque = f; return false;
            }
        }
    }

    /* ---- learning ---- */
    /** What happened in each task and how each tool has been doing, with caution: a temporary failure is not incapacity, one success is not a rule,
     *  old evidence weighs less (half after {@link #MEIA_VIDA}), and nothing moves before {@link #MINIMO} cases. Small JSON, kept by whoever calls. */
    public static final class Historico {
        public static final int TAREFAS = 40, MINIMO = 3, MAX = 16_000; public static final long MEIA_VIDA = 7L * 86_400_000L;
        private final List<Map<String,Object>> tarefas = new ArrayList<>(); private final Map<String,Map<String,Object>> notas = new LinkedHashMap<>(); private final Map<String,Object> descanso = new LinkedHashMap<>(), caminhos = new LinkedHashMap<>(), ultimos = new LinkedHashMap<>();
        /** Saves the JSON; set by whoever keeps it. */ public volatile Consumer<String> guardar;
        /** Told once when a tool is judged unable to do a capacity: {tool, capacity, cause}. Core Evolution listens. */ public volatile Consumer<String[]> aviso;
        public Historico() {}
        public static Historico de(String json) {
            Historico h = new Historico(); Map<String,Object> m = json == null || json.isEmpty() ? null : Json.object(json); if (m == null) return h;
            for (Object o : Json.list(m.get("tarefas"))) { Map<String,Object> t = Json.map(o); if (t != null) h.tarefas.add(t); }
            Map<String,Object> n = Json.map(m.get("notas")); if (n != null) for (Map.Entry<String,Object> e : n.entrySet()) { Map<String,Object> x = Json.map(e.getValue()); if (x != null) h.notas.put(e.getKey(), x); }
            Map<String,Object> d = Json.map(m.get("descanso")); if (d != null) h.descanso.putAll(d);
            Map<String,Object> c = Json.map(m.get("caminhos")); if (c != null) h.caminhos.putAll(c); Map<String,Object> u = Json.map(m.get("ultimos")); if (u != null) h.ultimos.putAll(u); return h;
        }
        public synchronized String json() {
            Map<String,Object> o = new LinkedHashMap<>(); o.put("tarefas", tarefas); o.put("notas", notas); o.put("descanso", descanso); o.put("caminhos", caminhos); o.put("ultimos", ultimos); String s = Json.write(o);
            while (s.length() > MAX && !tarefas.isEmpty()) { tarefas.remove(0); s = Json.write(o); }
            return s;
        }
        void salvar() { Consumer<String> g = guardar; if (g != null) try { g.accept(json()); } catch (RuntimeException ignored) {} }

        private static double peso(long dt) { return Math.pow(0.5, Math.max(0, dt) / (double) MEIA_VIDA); }
        private static double d(Object o) { return o instanceof Number ? ((Number) o).doubleValue() : 0; }
        /** Brings the weights of one tool to now. */
        private Map<String,Object> nota(String id, String cap, long now) {
            Map<String,Object> n = notas.computeIfAbsent(id + "|" + cap, k -> new LinkedHashMap<>()); double w = peso(now - (long) d(n.get("em")));
            for (String k : new String[]{"ok", "erro", "leve"}) n.put(k, d(n.get(k)) * w); n.put("em", now); return n;
        }
        /** One try. {@code f} null when it worked. Temporary, limit, offline, permission and setup failures never count as incapacity. */
        public synchronized void registrar(String id, String cap, Etapa.Falha f, long now) {
            boolean era = incapaz(id, cap, now); Map<String,Object> n = nota(id, cap, now);
            if (f == null) n.put("ok", d(n.get("ok")) + 1); else if (leve(f)) n.put("leve", d(n.get("leve")) + 1); else { n.put("erro", d(n.get("erro")) + 1); n.put("motivo", Text.fold(f.name()).replace('_', ' ')); }
            while (notas.size() > 60) notas.remove(notas.keySet().iterator().next());
            Consumer<String[]> a = aviso; if (!era && incapaz(id, cap, now) && a != null) try { a.accept(new String[]{id, cap, String.valueOf(n.get("motivo"))}); } catch (RuntimeException ignored) {}
        }
        private double[] pesos(String id, String cap, long now) { Map<String,Object> n = notas.get(id + "|" + cap); if (n == null) return new double[3]; double w = peso(now - (long) d(n.get("em"))); return new double[]{d(n.get("ok")) * w, d(n.get("erro")) * w, d(n.get("leve")) * w}; }
        /** At least {@link #MINIMO} real failures, recent enough, and almost no success. */
        public synchronized boolean incapaz(String id, String cap, long now) { double[] p = pesos(id, cap, now); return p[1] >= MINIMO && p[0] < 0.5; }
        /** 0 proven good, 1 not enough evidence, 2 proven unable. Only these move a tool inside its own step. */
        public synchronized int grupo(String id, String cap, long now) { double[] p = pesos(id, cap, now); if (incapaz(id, cap, now)) return 2; return p[0] >= MINIMO && p[0] >= 3 * p[1] ? 0 : 1; }
        /** A way is learned only with evidence: in the same task another failed for real (not a passing failure, limit, no internet or setup)
         *  and this one delivered. It holds for {@link #MEIA_VIDA}; then the usual order is tried again. */
        synchronized void aprender(String cap, String id, boolean provado, long now) {
            if (provado) { Map<String,Object> x = new LinkedHashMap<>(); x.put("id", id); x.put("em", now); caminhos.put(cap, x); }
            else { Map<String,Object> x = Json.map(caminhos.get(cap)); if (x != null && !id.equals(Json.str(x.get("id")))) caminhos.remove(cap); }
        }
        synchronized void desaprender(String cap, String id) { Map<String,Object> x = Json.map(caminhos.get(cap)); if (x != null && id.equals(Json.str(x.get("id")))) caminhos.remove(cap); }
        /** The learned way for this capacity, or "". */
        public synchronized String caminho(String cap, long now) { Map<String,Object> x = Json.map(caminhos.get(cap)); return x == null || now - (long) d(x.get("em")) >= MEIA_VIDA ? "" : Json.str(x.get("id")); }
        /** How the last task of this capacity ended, in the words said to the person (never the request). Kept apart from the short log. */
        public void anotar(String cap, String frase, long now) { synchronized (this) { Map<String,Object> x = new LinkedHashMap<>(); x.put("texto", frase.length() > 600 ? frase.substring(0, 600) : frase); x.put("em", now); ultimos.put(cap, x); } salvar(); }
        public synchronized String ultimo(String cap) { Map<String,Object> x = Json.map(ultimos.get(cap)); return x == null ? "" : Json.str(x.get("texto")); }
        synchronized void descansar(String id, long ate) { descanso.put(id, ate); }
        /** Until when a tool said its limit was reached; 0 when it did not or the time is over. */
        public synchronized long descansaAte(String id, long now) { long t = (long) d(descanso.get(id)); return t > now ? t : 0; }

        /** One task in the log. */
        public final class Tarefa {
            final Map<String,Object> m = new LinkedHashMap<>(); final List<Object> tentativas = new ArrayList<>(), trocas = new ArrayList<>();
            void tentou(String id, Etapa.Falha f, long ms) { Map<String,Object> x = new LinkedHashMap<>(); x.put("id", id); x.put("falha", f == null ? "" : Text.fold(f.name()).replace('_', ' ')); x.put("ms", ms); synchronized (Historico.this) { tentativas.add(x); } }
            void troca(String de, String para, Etapa.Falha f) { Map<String,Object> x = new LinkedHashMap<>(); x.put("de", de); x.put("para", para); x.put("porque", f == null ? "" : Text.fold(f.name()).replace('_', ' ')); synchronized (Historico.this) { trocas.add(x); } }
            void pediu(String id) { synchronized (Historico.this) { m.put("pediu_autorizacao", id); } }
            void fechar(String usada, long ms, boolean paga) { synchronized (Historico.this) { m.put("usada", usada); m.put("ms", ms); m.put("consumo", paga ? "conta paga" : "grátis"); } }
        }
        synchronized Tarefa comecar(Pedido p, long now) {
            Tarefa t = new Tarefa(); t.m.put("tarefa", p.tarefa); t.m.put("capacidade", p.capacidade); String s = p.texto == null ? "" : p.texto.trim();
            // Only a short, impersonal request is kept, and only on the tablet.
            t.m.put("pedido", s.isEmpty() ? "" : Evolution.personal(s) ? "(pedido com dado pessoal)" : s.length() > 60 ? s.substring(0, 60) : s);
            t.m.put("quando", now); t.m.put("internet", p.internet); t.m.put("tentativas", t.tentativas); t.m.put("trocas", t.trocas);
            tarefas.add(t.m); while (tarefas.size() > TAREFAS) tarefas.remove(0); return t;
        }
        public synchronized List<Map<String,Object>> tarefas() { return Collections.unmodifiableList(new ArrayList<>(tarefas)); }
        /** "Por que trocou de ferramenta?": the newest task where a tool was swapped or a yes was asked. */
        public synchronized String ultimaTroca() {
            for (int i = tarefas.size() - 1; i >= 0; i--) {
                Map<String,Object> t = tarefas.get(i); List<Object> tr = Json.list(t.get("trocas")); String pediu = Json.str(t.get("pediu_autorizacao")); if (tr.isEmpty() && pediu.isEmpty()) continue;
                StringBuilder b = new StringBuilder("Na última vez que troquei, para " + Catalogo.nomeDa(Json.str(t.get("capacidade"))) + ":");
                for (Object o : tr) { Map<String,Object> x = Json.map(o); b.append(' ').append(frase(artigo(nome(Json.str(x.get("de")))))).append(" falhou (").append(explica(Json.str(x.get("porque")))).append("), então passei para ").append(artigo(nome(Json.str(x.get("para"))))).append('.'); }
                String usada = Json.str(t.get("usada"));
                b.append(usada.isEmpty() ? pediu.isEmpty() ? " Nenhuma conseguiu." : " As gratuitas não conseguiram, e eu pedi a sua autorização para " + artigo(nome(pediu)) + "." : " Quem fez foi " + artigo(nome(usada)) + ".");
                return b.toString();
            }
            return "";
        }
        private static String nome(String id) { Catalogo.Item i = Catalogo.get(id); return i == null ? id : i.nome; }
        static String explica(String f) {
            switch (f) { case "limite": return "limite de uso atingido"; case "temporaria": return "falha passageira, tentei de novo uma vez"; case "sem internet": return "sem internet"; case "sem permissao": return "falta permissão"; case "configuracao": return "falta configurar"; case "formato": case "incompativel": return "não aceitou o formato"; case "baixa qualidade": return "resultado ruim"; case "indisponivel": return "fora do ar ou retirado"; default: return f; }
        }
        /** For Core Evolution: tools judged unable, with the cause. */
        public synchronized List<String> incapazes(long now) { List<String> l = new ArrayList<>(); for (String k : notas.keySet()) { String[] p = k.split("\\|", 2); if (p.length == 2 && incapaz(p[0], p[1], now)) l.add(nome(p[0]) + " para " + Catalogo.nomeDa(p[1]) + ": " + notas.get(k).get("motivo")); } return l; }
    }
}
