package com.aiuniverse.nexus.core;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The person's own commands ("abrir loja" and whatever he teaches), the Spotify playlist, the two news readings and the
 *  recommended tasks. Rules only: no model. What needs Android comes through {@link Device}, so all of this is tested without it. */
public final class Comandos implements Specialty {
    /** What the tablet has to give. A source that cannot be read throws, and the message is told to the person. */
    public interface Device {
        /** Asks Spotify for the playlist and reports only what could be seen. */
        Musica tocar(String playlist, String link) throws Exception;
        /** The agents' panel, or null when it never arrived. */
        Map<String,Object> painel() throws Exception;
        /** Cards of the news wheel: {id, kind, source, title, text, at}. */
        List<Object> mundo() throws Exception;
        /** Calendar between two days (AAAA-MM-DD, both included): {titulo, data, hora}. Empty hora means the whole day. */
        List<Map<String,Object>> agenda(String de, String ate) throws Exception;
        /** Notifications the tablet already shows: {app, package, title, text, at, secret, media}. Kept in memory only. */
        List<Map<String,Object>> avisos() throws Exception;
        /** {ligado: Boolean, resumo: String} of the "Comando WhatsApp", or null when it cannot be known. Reading only. */
        Map<String,Object> whatsapp();
    }
    public static final class Musica {
        public boolean instalado, pedido, tocando, doSpotify, mudou, voltou; public String titulo = "", artista = "";
    }

    public static final String ABRIR_LOJA = "abrir loja";
    static final String FRASE_LOJA = "toque a playlist da loja, leia as notícias do painel, leia as notícias do mundo e me passe as tarefas recomendadas";
    static final String PLAYLIST = "candomblé";
    public static final String[] CATEGORIAS = {"Urgente", "Trabalho", "Clientes", "Financeiro", "Pessoal", "Pode esperar"};
    /** Who stays when there are more than nine: a customer and a bill come before the rest of the work. */
    private static final List<String> PESO = Arrays.asList("Urgente", "Clientes", "Financeiro", "Trabalho", "Pessoal", "Pode esperar");
    static final int MAXIMO = 9;

    /** Bills to pay, from the finance area when it exists: {titulo, vencimento: AAAA-MM-DD, centavos: long, paga: Boolean}. */
    public volatile Supplier<List<Map<String,Object>>> contas;

    private final Env env; private final Store store; private final Device device; private Core core;
    private List<Map<String,Object>> lista = new ArrayList<>(); private List<String> falhas = new ArrayList<>(); private String feitaEm = "";

    public Comandos(Env e, Store s, Device d) { env = e; store = s; device = d; }

    /** Plugs into the core and writes "abrir loja" the first time only: if the person deletes it, it stays deleted. */
    public void attach(Core c) {
        core = c; c.comandos = this; c.learnField(this);
        Map<String,Object> m = estado(); if (Boolean.TRUE.equals(m.get("semeado"))) return;
        if (c.routines.sentence(ABRIR_LOJA) == null) c.routines.save(ABRIR_LOJA, FRASE_LOJA, c.interpreter.read(FRASE_LOJA), new Reading(), agora(), env.now().toLocalDate());
        if (c.routines.sentence(ABRIR_LOJA) != null) { m = estado(); m.put("semeado", true); guardar(m); }
    }

    private synchronized Map<String,Object> estado() { Map<String,Object> m = Json.object(store.read("comandos")); return m == null ? new LinkedHashMap<>() : m; }
    private synchronized void guardar(Map<String,Object> m) { store.write("comandos", Json.write(m)); }
    private String agora() { return env.now().withNano(0).toString(); }

    public String playlist() { String s = Json.str(estado().get("playlist")); return s.isEmpty() ? PLAYLIST : s; }
    public String link() { return Json.str(estado().get("link")); }

    /** "https://open.spotify.com/playlist/ID?si=…" or "spotify:playlist:ID" as the address Spotify understands; empty when it is not a playlist. */
    public static String uri(String link) {
        Matcher m = Pattern.compile("^(?:https://open\\.spotify\\.com/(?:intl-[a-z-]+/)?playlist/|spotify:playlist:)([A-Za-z0-9]{10,40})(?:[/?#:].*)?$").matcher(link == null ? "" : link.trim());
        return m.matches() ? "spotify:playlist:" + m.group(1) : "";
    }
    /** Changes what "a playlist da loja" means. An empty value keeps what there was; "-" erases the link. Returns what to say. */
    public synchronized String ajustar(String nome, String link) {
        Map<String,Object> m = estado(); nome = nome == null ? "" : nome.trim(); link = link == null ? "" : link.trim();
        if (!link.isEmpty() && !link.equals("-") && uri(link).isEmpty()) return "Esse link não é de uma playlist do Spotify. Copie o link em Compartilhar, na própria playlist.";
        if (nome.length() > 80) return "Esse nome de playlist é longo demais.";
        if (!nome.isEmpty()) { m.put("playlist", nome); if (link.isEmpty() && !nome.equalsIgnoreCase(playlist())) m.put("link", ""); } // the old link belongs to the old list
        if (!link.isEmpty()) m.put("link", link.equals("-") ? "" : link);
        guardar(m); return link.equals("-") ? "Tirei o link. Vou procurar pelo nome \"" + playlist() + "\"." : !link.isEmpty() ? "Guardei o link da playlist \"" + playlist() + "\"." : "A playlist da loja agora é \"" + playlist() + "\".";
    }

    /** When a fixed command last ran ("relatorio_dia"). */
    synchronized void rodou(String tool) { Map<String,Object> m = estado(), u = new LinkedHashMap<>(Json.map(m.get("ultima"))); u.put(tool, agora()); m.put("ultima", u); guardar(m); }

    // ---- sentences ----
    private static final String LER = "(?:(?:me )?(?:leia|le|ler|fale|fala|diga|diz|conte|conta|mostre|mostra|passe|passa|de|quero|quais sao|quais) )?(?:(?:ouvir|saber) )?(?:as |os )?";
    private static final String NUM = "\\d{1,2}|uma?|dois|duas|tres|quatro|cinco|seis|sete|oito|nove";
    private static final Pattern PAINEL = Pattern.compile("^" + LER + "(?:ultimas )?(?:noticias|novidades) d[oe] painel$"),
        MUNDO = Pattern.compile("^" + LER + "(?:ultimas )?noticias (?:do mundo|mundiais|internacionais)$"),
        TAREFAS = Pattern.compile("^(?:" + LER + "(?:minhas )?(?:sequencia (?:de )?)?(?:minhas )?tarefas (?:recomendadas|do momento)(?: (?:de|para) hoje)?|(?:me )?(?:passe|passa|de|diga|monte|monta) (?:a |uma )?sequencia de tarefas(?: recomendadas)?(?: (?:de|para) hoje)?)$"),
        FEITA = Pattern.compile("^(?:(?:marque|marca|marcar|de|da|dar) )?(?:a )?tarefa (?:numero )?("+ NUM +") (?:como )?(?:por )?(?:feita|concluida|pronta)$|^(?:ja )?(?:conclui|fiz|terminei) a tarefa (?:numero )?("+ NUM +")$"),
        ADIAR = Pattern.compile("^(?:adie|adia|adiar|deixe|deixa) a tarefa (?:numero )?("+ NUM +")(?: (?:para|pra) (?:depois|amanha))?$"),
        TOCA = Pattern.compile("^(?:toque|toca|tocar|ponha|poe|coloque|coloca|bote|bota) (?:para tocar |pra tocar )?(?:a )?(?:minha )?playlist (.{2,60}?)(?: (?:no|do) spotify)?$|^(?:abra|abre|abrir) (?:o )?spotify na playlist (.{2,60})$"),
        TROCA = Pattern.compile("^(?:mude|muda|mudar|troque|troca|trocar|altere|altera|alterar|defina|define) a playlist (?:do comando |do |da )?(?:abrir )?loja (?:para|pra|por) (.{2,60})$|^a playlist da loja (?:e|agora e|vai ser|passa a ser) (.{2,60})$"),
        LINK = Pattern.compile("^(?:.*?\\b(?:link|endereco)\\b.*?\\bplaylist\\b.*?|.*?\\bplaylist\\b.*?\\b(?:link|endereco)\\b.*?)((?:https://open\\.spotify\\.com/|spotify:)\\S+)$", Pattern.CASE_INSENSITIVE),
        LISTA = Pattern.compile("^(?:(?:me )?(?:mostre|mostra|liste|lista|diga|quais sao|quais) )?(?:os |meus |os meus )?comandos(?: (?:eu )?(?:tenho|criei|salvos|d[ao] (?:ofom|fom|onira)))?$");

    @Override public Act read(String said, boolean whole) {
        if (said.length() > 300) return null;
        Matcher l = LINK.matcher(said.trim()); if (whole && l.matches()) return new Act("comando_ajustar", "link", l.group(1));
        String k = Text.key(Text.numbers(said)); if (k.isEmpty()) return null;
        if (PAINEL.matcher(k).matches()) return new Act("noticias_painel");
        if (MUNDO.matcher(k).matches()) return new Act("noticias_mundo");
        if (TAREFAS.matcher(k).matches()) return new Act("tarefas_recomendadas");
        Matcher m = FEITA.matcher(k); if (m.matches()) return new Act("tarefa_recomendada", "numero", String.valueOf(numero(m.group(1) != null ? m.group(1) : m.group(2))), "op", "feita");
        m = ADIAR.matcher(k); if (m.matches()) return new Act("tarefa_recomendada", "numero", String.valueOf(numero(m.group(1))), "op", "adiar");
        m = TROCA.matcher(Text.fold(said.trim())); if (whole && m.matches() && !nome(said.trim(), m).matches(".*[,;].*")) return new Act("comando_ajustar", "playlist", nome(said.trim(), m));
        m = TOCA.matcher(Text.fold(said.trim()));
        if (m.matches()) { String n = nome(said.trim(), m); if (whole && n.matches("(?s).*(?:[,;]| e | depois ).*")) return null; /* the parts are read one by one; a list called "samba e pagode" is joined back there */
            return Text.key(n).matches("(?:da )?(?:minha )?loja|do comando(?: abrir loja)?") ? new Act("tocar_playlist") : new Act("tocar_playlist", "nome", n); }
        return whole && LISTA.matcher(k).matches() ? new Act("comando_listar") : null;
    }
    /** The name as the person wrote it, accents included. */
    private static String nome(String said, Matcher m) { int g = m.start(1) >= 0 ? 1 : 2; return Text.fold(said).length() == said.length() ? said.substring(m.start(g), m.end(g)).trim() : m.group(g).trim(); }

    @Override public String[] tools() {
        return new String[]{
            "tocar_playlist|Comandos|Toca uma playlist no Spotify|Música|toque a playlist da loja|nome?|||Spotify instalado|abre o Spotify e toca música|1|nunca|o Spotify está tocando|envio|repete",
            "noticias_painel|Comandos|Lê as novidades do painel, título e uma frase|Informação|leia as notícias do painel||||painel sincronizado|nenhum|0|nunca|texto das novidades|leitura|repete fala",
            "noticias_mundo|Comandos|Lê as notícias do mundo, título e uma frase|Informação|leia as notícias do mundo||||feeds públicos|nenhum|0|nunca|texto das notícias|leitura|repete fala",
            "tarefas_recomendadas|Comandos|Junta agenda, painel, avisos e contas na ordem do que fazer|Organização|tarefas recomendadas||||nenhuma|nenhum|0|nunca|lista montada agora|leitura|repete fala",
            "tarefa_recomendada|Comandos|Marca uma tarefa recomendada como feita ou adia para amanhã|Organização|marque a tarefa 2 como feita|numero,op|||lista de tarefas já montada|some da lista|1|nunca|a marca foi guardada|envio|",
            "comando_ajustar|Comandos|Muda a playlist da loja|Comandos|mude a playlist da loja para samba|playlist?,link?|||nenhuma|muda o comando abrir loja|1|nunca|o ajuste foi guardado|envio|repete",
            "comando_listar|Comandos|Diz os seus comandos|Comandos|quais são os meus comandos||||nenhuma|nenhum|0|nunca|lista guardada|leitura|repete fala"
        };
    }

    @Override public String run(Act a) throws Exception {
        switch (a.tool) {
            case "tocar_playlist": return tocar(a.arg("nome"));
            case "noticias_painel": return noticiasPainel();
            case "noticias_mundo": return noticiasMundo();
            case "tarefas_recomendadas": return falar(montar());
            case "tarefa_recomendada": return marcar(numero(a.arg("numero")), a.arg("op"));
            case "comando_ajustar": return ajustar(a.arg("playlist"), a.arg("link"));
            case "comando_listar": { List<String> n = core == null ? new ArrayList<>() : core.routines.names(); return "Seus comandos: Comando WhatsApp, Relatório do dia" + (n.isEmpty() ? "." : ", " + String.join(", ", n) + "."); }
            default: return "SEM_DADOS: Não conheço esse comando.";
        }
    }
    @Override public boolean owns(Map<String,Object> gap) { return false; }
    @Override public boolean solved(Map<String,Object> gap) { return false; }
    @Override public String lesson(Map<String,Object> gap) { return ""; }
    @Override public String study(Map<String,Object> gap, String answer) { return ""; }

    // ---- music ----
    private String tocar(String pedido) throws InterruptedException {
        String nome = pedido.isEmpty() ? playlist() : pedido, link = pedido.isEmpty() || pedido.equalsIgnoreCase(playlist()) ? link() : "";
        Musica m; try { m = device.tocar(nome, link); } catch (InterruptedException e) { throw e; } catch (Exception e) { return "FALHOU: Não consegui falar com o Spotify, então não sei se a playlist \"" + nome + "\" tocou."; }
        if (!m.instalado) return "FALHOU: Não há Spotify neste tablet, então não toquei a playlist \"" + nome + "\".";
        if (!m.pedido) return "FALHOU: O Android não deixou abrir o Spotify, então não toquei a playlist \"" + nome + "\".";
        String s;
        if (m.tocando && m.doSpotify && m.mudou) s = "Pedi a playlist " + nome + " e o Spotify está tocando" + (m.titulo.isEmpty() ? "" : " " + m.titulo + (m.artista.isEmpty() ? "" : ", de " + m.artista)) + ". Não dá para conferir se é dessa playlist.";
        else if (m.tocando && m.doSpotify) s = "Pedi a playlist " + nome + ", mas o Spotify continua tocando o mesmo de antes, então não confirmei a troca.";
        else if (m.tocando) s = "Pedi a playlist " + nome + ". Há som tocando, mas não consigo confirmar que é o Spotify com ela.";
        else s = "Pedi a playlist " + nome + " ao Spotify, mas não consegui confirmar que está tocando. Se não tocou, aperte o play lá.";
        return "ENVIADO: " + s + (m.voltou ? "" : " O Spotify ficou na frente; toque na OFOM para voltar.");
    }

    // ---- news ----
    /** The title and one sentence: enough to know whether it is worth opening. */
    private static String linha(String titulo, String texto) {
        titulo = titulo.trim(); if (titulo.isEmpty()) return ""; if (!titulo.matches("(?s).*[.!?…]")) titulo += ".";
        String f = Briefing.clip(texto.replace("…", "."), 400); Matcher m = Pattern.compile("^.{15,}?[.!?](?=\\s|$)").matcher(f); if (m.find()) f = m.group(); f = Briefing.clip(f, 140);
        return Briefing.clip(titulo, 150) + (f.isEmpty() || Text.key(f).equals(Text.key(titulo)) ? "" : " " + f) + " ";
    }
    private String noticiasPainel() throws InterruptedException {
        Map<String,Object> p; try { p = device.painel(); } catch (InterruptedException e) { throw e; } catch (Exception e) { return "FALHOU: Não consegui ler o painel: " + motivo(e) + "."; }
        if (p == null) return "SEM_DADOS: Notícias do painel: o painel ainda não chegou neste tablet.";
        List<Map<String,Object>> l = new ArrayList<>();
        for (String k : new String[]{"notifications", "emails"}) for (Object o : Json.list(p.get(k))) { Map<String,Object> x = Json.map(o); if (!Json.str(x.get("title")).trim().isEmpty() && Briefing.weight(x) < 3) l.add(x); }
        l.sort((x, y) -> Briefing.weight(x) - Briefing.weight(y)); tirarRepetidos(l, "title");
        String aviso = Json.str(p.get("avisos")).equals("erro") ? "Não consegui ler todos os avisos dos agentes, então pode faltar coisa. " : "";
        if (l.isEmpty()) return "Notícias do painel: " + (Json.str(p.get("avisos")).equals("ausente") ? "os agentes ainda não enviaram avisos." : "nenhuma novidade.") + (aviso.isEmpty() ? "" : " " + aviso.trim());
        StringBuilder b = new StringBuilder("Notícias do painel. "); int n = Math.min(4, l.size()); for (int i = 0; i < n; i++) b.append(linha(Json.str(l.get(i).get("title")), Json.str(l.get(i).get("text"))));
        if (l.size() > n) b.append("Mais ").append(l.size() - n).append(" no Painel. ");
        return b.append(aviso).toString().trim();
    }
    private String noticiasMundo() throws InterruptedException {
        List<Object> all; try { all = device.mundo(); } catch (InterruptedException e) { throw e; } catch (Exception e) { return "FALHOU: Não consegui ler as notícias do mundo: " + motivo(e) + "."; }
        long now = env.now().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(); StringBuilder b = new StringBuilder("Notícias do mundo. "); int n = 0;
        for (Object o : all == null ? new ArrayList<>() : all) { Map<String,Object> x = Json.map(o); long at = Json.num(x.get("at"));
            if (n >= 4 || !"news".equals(Json.str(x.get("kind"))) || Json.str(x.get("id")).startsWith("h:") || at > 0 && now - at > 72 * 3_600_000L) continue;
            String s = linha(Json.str(x.get("title")), Json.str(x.get("text"))); if (s.isEmpty()) continue; b.append(Json.str(x.get("source"))).append(": ").append(s); n++; }
        return n == 0 ? "SEM_DADOS: Notícias do mundo: não tenho nenhuma recente. Confira a internet." : b.toString().trim();
    }
    private static String motivo(Exception e) { String m = e.getMessage(); return m == null || m.trim().isEmpty() ? "erro no tablet" : m.replaceAll("[.\\s]+$", ""); }
    private static void tirarRepetidos(List<Map<String,Object>> l, String k) {
        List<Map<String,Object>> fica = new ArrayList<>(); for (Map<String,Object> x : l) { boolean igual = false; for (Map<String,Object> y : fica) if (mesmo(Json.str(x.get(k)), Json.str(y.get(k)))) igual = true; if (!igual) fica.add(x); }
        l.clear(); l.addAll(fica);
    }
    private static boolean mesmo(String a, String b) {
        Map<String,Object> x = new LinkedHashMap<>(), y = new LinkedHashMap<>(); x.put("title", a); y.put("title", b); return Text.key(a).equals(Text.key(b)) || Briefing.same(x, y);
    }

    // ---- recommended tasks ----
    private static final Pattern DINHEIRO = Pattern.compile("\\b(?:boletos?|faturas?|pagamentos?|pagar|vencimentos?|vence\\w*|impostos?|das|guia|nota fiscal|cobranca\\w*|contador\\w*|contabil\\w*|aluguel|parcelas?|divida)\\b"),
        CLIENTE = Pattern.compile("\\b(?:clientes?|pedidos?|orcamentos?|propostas?|atacado|lojistas?|revend\\w*|entregas?|reclamac\\w*|trocas?|encomendas?)\\b"),
        PESSOAL = Pattern.compile("\\b(?:medic[oa]|dentista|consulta|exames?|academia|aniversario|famil\\w*|escola|filh[oa]s?|mae|pai|terapia|pilates|viagem|almoco em casa)\\b"),
        PROPAGANDA = Pattern.compile("\\b(?:promocao|promocoes|oferta\\w*|desconto\\w*|cupom|aproveite|newsletter|novidades? da semana|inscreva|assista|curtiu|comecou a seguir)\\b");

    private static Map<String,Object> tarefa(String id, String titulo, String falado, String categoria, String porque, String origem, String quando) {
        Map<String,Object> t = new LinkedHashMap<>(); t.put("id", id); t.put("titulo", titulo); t.put("falado", falado); t.put("categoria", categoria); t.put("porque", porque); t.put("origem", origem); t.put("quando", quando); return t;
    }
    private static String id(String origem, String titulo) { return Integer.toHexString((origem + "|" + Text.key(titulo)).hashCode()); }
    private static String porTexto(String chave, String padrao) { return DINHEIRO.matcher(chave).find() ? "Financeiro" : CLIENTE.matcher(chave).find() ? "Clientes" : PESSOAL.matcher(chave).find() ? "Pessoal" : padrao; }
    private static String curto(String s) { s = s.replaceAll("\\s+", " ").trim(); return s.length() > 90 ? s.substring(0, s.lastIndexOf(' ', 88) > 40 ? s.lastIndexOf(' ', 88) : 88) + "…" : s; }
    private static String reais(long centavos) { return String.format(Locale.forLanguageTag("pt-BR"), "R$ %,d,%02d", centavos / 100, Math.abs(centavos % 100)); }

    /** The list, built now from every source. Also remembered for the screen and for "tarefa 2". Nothing from a notification is written to disk. */
    synchronized List<Map<String,Object>> montar() throws InterruptedException {
        LocalDateTime now = env.now(); LocalDate hoje = now.toLocalDate(), amanha = hoje.plusDays(1); List<Map<String,Object>> all = new ArrayList<>(); falhas = new ArrayList<>();
        try {
            for (Map<String,Object> e : device.agenda(hoje.toString(), amanha.toString())) {
                String t = Json.str(e.get("titulo")).trim(), d = Json.str(e.get("data")), h = Json.str(e.get("hora")); if (t.isEmpty() || !d.equals(hoje.toString()) && !d.equals(amanha.toString())) continue;
                boolean h0 = d.equals(hoje.toString()); LocalTime hora = h.isEmpty() ? null : LocalTime.parse(h.length() == 4 ? "0" + h : h);
                long falta = h0 && hora != null ? java.time.Duration.between(now.toLocalTime(), hora).toMinutes() : Long.MAX_VALUE; if (falta < -60) continue;
                String k = Text.key(t), cat = falta <= 120 ? "Urgente" : porTexto(k, "Trabalho");
                all.add(tarefa(id("agenda" + d, t), t, t, cat, (h0 ? "é hoje" : "é amanhã") + (h.isEmpty() ? "" : " às " + h) + (falta <= 120 ? ", falta pouco" : ""), "Agenda", d + " " + (h.isEmpty() ? "23:59" : h)));
            }
        } catch (InterruptedException e) { throw e; } catch (Exception e) { falhas.add("a agenda (" + motivo(e) + ")"); }
        try {
            Map<String,Object> p = device.painel();
            if (p == null) falhas.add("o painel (ainda não chegou)");
            else {
                if (Json.str(p.get("avisos")).equals("erro")) falhas.add("parte dos avisos dos agentes");
                for (String k : new String[]{"notifications", "emails", "actions", "costs"}) for (Object o : Json.list(p.get(k))) {
                    Map<String,Object> x = Json.map(o); String t = Json.str(x.get("title")).trim(); int w = Briefing.weight(x); if (t.isEmpty() || w == 3) continue;
                    String chave = Text.key(t + " " + Json.str(x.get("text"))), fonte = Json.str(x.get("source")).trim(), origem = "Painel" + (fonte.isEmpty() ? "" : " · " + fonte);
                    String cat = w == 0 ? "Urgente" : PROPAGANDA.matcher(chave).find() ? "Pode esperar" : porTexto(chave, w == 1 ? "Trabalho" : "Pode esperar");
                    all.add(tarefa(id("painel", t), t, t, cat, w == 0 ? "o aviso diz que é urgente" : w == 1 ? "alguém espera ou algo deu errado" : "aviso dos agentes", origem, "9"));
                }
            }
        } catch (InterruptedException e) { throw e; } catch (Exception e) { falhas.add("o painel (" + motivo(e) + ")"); }
        pendencias(all, hoje);
        try { notificacoes(all, now); } catch (InterruptedException e) { throw e; } catch (Exception e) { falhas.add("os avisos do aparelho (" + motivo(e) + ")"); }
        Supplier<List<Map<String,Object>>> f = contas;
        if (f != null) try {
            for (Map<String,Object> x : f.get()) {
                if (Boolean.TRUE.equals(x.get("paga"))) continue; String t = Json.str(x.get("titulo")).trim(); if (t.isEmpty()) continue; LocalDate v = LocalDate.parse(Json.str(x.get("vencimento"))); long dias = java.time.temporal.ChronoUnit.DAYS.between(hoje, v); if (dias > 3) continue;
                Object c = x.get("centavos"); String nome = "Pagar " + t + (c instanceof Number ? " (" + reais(((Number) c).longValue()) + ")" : "");
                all.add(tarefa(id("conta" + v, t), nome, nome, dias <= 0 ? "Urgente" : "Financeiro", dias < 0 ? "venceu há " + -dias + (dias == -1 ? " dia" : " dias") : dias == 0 ? "vence hoje" : dias == 1 ? "vence amanhã" : "vence em " + dias + " dias", "Finanças", v + " 00:00"));
            }
        } catch (Exception e) { falhas.add("as contas a pagar (" + motivo(e) + ")"); }
        // Done and postponed leave; the same matter from two places stays once, the most pressing one.
        Map<String,Object> marcas = Json.map(estado().get("tarefas"));
        all.removeIf(t -> { Map<String,Object> m = Json.map(marcas.get(Json.str(t.get("id")))); return "feita".equals(m.get("s")) || "adiada".equals(m.get("s")) && hoje.toString().equals(m.get("d")); });
        all.sort((x, y) -> { int a = PESO.indexOf(Json.str(x.get("categoria"))) - PESO.indexOf(Json.str(y.get("categoria"))); return a != 0 ? a : Json.str(x.get("quando")).compareTo(Json.str(y.get("quando"))); });
        tirarRepetidos(all, "titulo"); if (all.size() > MAXIMO) all = new ArrayList<>(all.subList(0, MAXIMO));
        all.sort((x, y) -> Arrays.asList(CATEGORIAS).indexOf(Json.str(x.get("categoria"))) - Arrays.asList(CATEGORIAS).indexOf(Json.str(y.get("categoria"))));
        for (int i = 0; i < all.size(); i++) all.get(i).put("n", i + 1);
        lista = all; feitaEm = now.withNano(0).toString() + "#" + env.clock(); return all;
    }
    private void pendencias(List<Map<String,Object>> all, LocalDate hoje) {
        Map<String,Object> m = core == null ? null : Json.object(core.memoryText("projetos")); if (m == null) return; // the screen never sent its tasks: there is nothing to read
        for (Object o : Json.list(m.get("tarefas"))) {
            Map<String,Object> x = Json.map(o); String t = Json.str(x.get("titulo")).trim(); if (t.isEmpty() || Boolean.TRUE.equals(x.get("feita"))) continue;
            LocalDate prazo = null; try { String s = Json.str(x.get("prazo")); if (s.length() >= 10) prazo = LocalDate.parse(s.substring(0, 10)); } catch (java.time.DateTimeException e) { prazo = null; }
            boolean alta = Text.key(Json.str(x.get("prioridade"))).matches("alta|high|urgente"); if (!alta && (prazo == null || prazo.isAfter(hoje.plusDays(1)))) continue;
            boolean vence = prazo != null && !prazo.isAfter(hoje); String k = Text.key(t + " " + Json.str(x.get("projeto")));
            all.add(tarefa(id("tarefa", t), t, t, vence ? "Urgente" : porTexto(k, "Trabalho"), prazo == null ? "prioridade alta" : prazo.isBefore(hoje) ? "o prazo já passou" : prazo.equals(hoje) ? "o prazo é hoje" : prazo.equals(hoje.plusDays(1)) ? "o prazo é amanhã" : "prioridade alta", "Painel · pendências", prazo == null ? "9" : prazo + " 00:00"));
        }
    }
    /** One task per application and subject. Spoken and written in the conversation, only the application's name: the content stays on the screen list. */
    private void notificacoes(List<Map<String,Object>> all, LocalDateTime now) throws Exception {
        long agora = now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(); Map<String,List<String>> grupos = new LinkedHashMap<>();
        for (Map<String,Object> a : device.avisos()) {
            String pkg = Json.str(a.get("package")), app = Json.str(a.get("app")).trim(), t = Json.str(a.get("title")).trim(), x = Json.str(a.get("text")).trim(); long at = Json.num(a.get("at"));
            if (app.isEmpty() || t.isEmpty() || Boolean.TRUE.equals(a.get("secret")) || Boolean.TRUE.equals(a.get("media")) || Sigilo.code(t + " " + x) || at > 0 && agora - at > 24 * 3_600_000L) continue;
            if (pkg.matches("com\\.google\\.android\\.(?:youtube|googlequicksearchbox|apps\\.magazines)")) continue;
            String k = Text.key(t + " " + x), p = Text.key(pkg.replace('.', ' ') + " " + app); boolean zap = p.contains("whatsapp"), mail = p.matches(".*\\b(?:gmail|email|e mail|outlook|android gm)\\b.*");
            String cat = PROPAGANDA.matcher(k).find() ? "Pode esperar" : k.matches(".*\\b(?:urgente|vence hoje|bloquead\\w+|suspens\\w+)\\b.*") ? "Urgente" : DINHEIRO.matcher(k).find() ? "Financeiro" : CLIENTE.matcher(k).find() || zap ? "Clientes" : mail ? "Trabalho" : "Pode esperar";
            grupos.computeIfAbsent(cat + "\n" + app, q -> new ArrayList<>()).add(t + (x.isEmpty() ? "" : " — " + x));
        }
        for (Map.Entry<String,List<String>> g : grupos.entrySet()) {
            String[] k = g.getKey().split("\n", 2); int n = g.getValue().size(); String falado = n == 1 ? "Ver um aviso do " + k[1] : "Ver " + n + " avisos do " + k[1];
            Map<String,Object> t = tarefa(id("aviso" + k[1] + k[0], g.getValue().get(n - 1)), falado, falado, k[0], k[1].toLowerCase(Locale.ROOT).contains("whatsapp") ? "mensagem que chegou nas últimas 24 horas" : "aviso das últimas 24 horas", "Notificação · " + k[1], "8");
            t.put("detalhe", curto(g.getValue().get(n - 1))); all.add(t);
        }
    }
    private String falar(List<Map<String,Object>> l) {
        String erro = falhas.isEmpty() ? "" : " Não consegui ler: " + String.join("; ", falhas) + ".";
        if (l.isEmpty()) return (falhas.isEmpty() ? "" : "SEM_DADOS: ") + "Tarefas recomendadas: nada para agora no que eu li." + erro;
        StringBuilder b = new StringBuilder("Tarefas recomendadas: ").append(l.size()).append(". "); Map<String,Integer> resto = new LinkedHashMap<>(); int urg = 0;
        for (Map<String,Object> t : l) if ("Urgente".equals(t.get("categoria"))) urg++; else resto.merge(Json.str(t.get("categoria")), 1, Integer::sum);
        if (urg > 0) { b.append(urg == 1 ? "Urgente: " : "Urgentes: "); int ditas = 0; for (Map<String,Object> t : l) if ("Urgente".equals(t.get("categoria")) && ditas++ < 4) b.append(t.get("n")).append(", ").append(curto(Json.str(t.get("falado")))).append(", ").append(t.get("porque")).append(". "); if (urg > 4) b.append("Mais ").append(urg - 4).append(" urgentes na tela. "); }
        else b.append("Nada urgente. Comece pela ").append(l.get(0).get("n")).append(": ").append(curto(Json.str(l.get(0).get("falado")))).append(". ");
        if (!resto.isEmpty()) { List<String> r = new ArrayList<>(); for (Map.Entry<String,Integer> e : resto.entrySet()) r.add(e.getValue() + " em " + e.getKey()); b.append("Depois: ").append(String.join(", ", r)).append(". "); }
        return b.append("A lista completa está na tela.").append(erro).toString();
    }
    private static final List<String> EXTENSO = Arrays.asList("um", "dois", "tres", "quatro", "cinco", "seis", "sete", "oito", "nove");
    private static int numero(String s) { int i = EXTENSO.indexOf(s.equals("uma") ? "um" : s.equals("duas") ? "dois" : s); if (i >= 0) return i + 1; try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return 0; } }
    private synchronized String marcar(int n, String op) {
        for (Map<String,Object> t : lista) if (Integer.valueOf(n).equals(t.get("n"))) return marcar(Json.str(t.get("id")), op);
        return "SEM_DADOS: " + (lista.isEmpty() ? "Ainda não montei a lista. Diga \"tarefas recomendadas\" primeiro." : "Não há tarefa de número " + n + " na lista.");
    }
    /** "feita" leaves for good; "adiar" comes back tomorrow. */
    public synchronized String marcar(String id, String op) {
        Map<String,Object> alvo = null; for (Map<String,Object> t : lista) if (id.equals(t.get("id"))) alvo = t;
        if (alvo == null || !op.matches("feita|adiar")) return "SEM_DADOS: Essa tarefa não está mais na lista.";
        Map<String,Object> m = estado(), marcas = new LinkedHashMap<>(Json.map(m.get("tarefas"))); LocalDate hoje = env.now().toLocalDate();
        marcas.entrySet().removeIf(e -> { String d = Json.str(Json.map(e.getValue()).get("d")); return d.isEmpty() || LocalDate.parse(d).isBefore(hoje.minusDays(30)); });
        Map<String,Object> x = new LinkedHashMap<>(); x.put("s", op.equals("feita") ? "feita" : "adiada"); x.put("d", hoje.toString()); marcas.put(id, x); m.put("tarefas", marcas); guardar(m); lista.remove(alvo);
        return (op.equals("feita") ? "Marquei como feita: " : "Deixei para amanhã: ") + curto(Json.str(alvo.get("falado"))) + ".";
    }

    // ---- the screen ----
    private Map<String,Object> item(String id, String nome, String tipo, boolean ativa, String ultima, String descricao, List<String> passos) {
        Map<String,Object> o = new LinkedHashMap<>(); o.put("id", id); o.put("nome", nome); o.put("tipo", tipo); o.put("ativa", ativa); o.put("ultima", ultima); o.put("descricao", descricao); o.put("passos", passos); return o;
    }
    /** Everything the screen shows: the two commands that already existed, what the person taught, and the last task list. */
    public synchronized String painelJson() {
        Map<String,Object> m = estado(), ultima = Json.map(m.get("ultima")), out = new LinkedHashMap<>(); List<Object> l = new ArrayList<>();
        Map<String,Object> z = device.whatsapp(); boolean on = z != null && Boolean.TRUE.equals(z.get("ligado"));
        Map<String,Object> w = item("whatsapp", "Comando WhatsApp", "whatsapp", on, "", "A cada mensagem de cliente que chega, prepara a resposta e deixa o botão Enviar para você. Usa a base da empresa; assunto geral, pergunta à IA; assunto da empresa que não sabe, pergunta a você. Só liga quando você manda.",
            Arrays.asList("Lê a mensagem quando o aviso chega", "Prepara a resposta com a base da empresa", "Assunto geral: pergunta à IA, sem nome nem telefone", "Assunto da empresa que não sabe: pergunta a você", "Você confere e toca em Enviar"));
        w.put("estado", z == null ? "Não consegui ler o estado." : Json.str(z.get("resumo"))); l.add(w);
        l.add(item("relatorio", "Relatório do dia", "relatorio", true, Json.str(ultima.get("relatorio_dia")), "Lê em voz alta os e-mails e os avisos dos agentes. Sem inteligência artificial.", Arrays.asList("Ler os e-mails importantes", "Ler os avisos dos agentes", "Dizer as vendas vindas dos anúncios")));
        if (core != null) for (Map<String,Object> r : core.routines.details(env.now().toLocalDate())) {
            String nome = Json.str(r.get("nome")); boolean loja = Text.key(nome).equals(ABRIR_LOJA); List<String> passos = new ArrayList<>();
            for (Object o : Json.list(r.get("passos"))) { Map<String,Object> s = Json.map(o); passos.add(passo(Json.str(s.get("ferramenta")), Json.map(s.get("args")), Json.str(s.get("frase")))); }
            Map<String,Object> i = item("r:" + Routines.name(nome), loja || nome.isEmpty() ? "Abrir loja" : Character.toUpperCase(nome.charAt(0)) + nome.substring(1), "rotina", Boolean.TRUE.equals(r.get("ativa")), Json.str(r.get("ultima")), loja ? "Abre a loja: música, novidades e o que fazer primeiro." : "Sequência que você ensinou.", passos);
            i.put("chave", Routines.name(nome)); i.put("frase", Json.str(r.get("frase"))); boolean toca = false; for (Object o : Json.list(r.get("passos"))) toca |= "tocar_playlist".equals(Json.map(o).get("ferramenta")); if (toca) { i.put("playlist", playlist()); i.put("link", link()); }
            l.add(i);
        }
        out.put("comandos", l); Map<String,Object> t = new LinkedHashMap<>(); t.put("stamp", feitaEm); t.put("itens", lista); t.put("falhas", falhas); t.put("categorias", Arrays.asList(CATEGORIAS)); out.put("tarefas", t); return Json.write(out);
    }
    private String passo(String tool, Map<String,Object> args, String frase) {
        String s = tool.equals("tocar_playlist") ? "Tocar a playlist \"" + (Json.str(args.get("nome")).isEmpty() ? playlist() : Json.str(args.get("nome"))) + "\" no Spotify"
            : tool.equals("noticias_painel") ? "Ler as notícias do painel" : tool.equals("noticias_mundo") ? "Ler as notícias do mundo" : tool.equals("tarefas_recomendadas") ? "Passar as tarefas recomendadas" : frase;
        return s.isEmpty() ? tool : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
