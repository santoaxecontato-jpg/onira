package com.aiuniverse.nexus;

import android.app.SearchManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.StatFs;
import android.provider.CalendarContract;
import android.provider.MediaStore;
import android.provider.Settings;
import com.aiuniverse.nexus.core.Act;
import com.aiuniverse.nexus.core.Comandos;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Core;
import com.aiuniverse.nexus.core.Env;
import com.aiuniverse.nexus.core.Speak;
import com.aiuniverse.nexus.core.Store;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** NEXUS Core on the real tablet. Old tools keep running in AgentTools; only what did not exist is done here. */
final class CoreDevice implements Env {
    /** Facts other parts of NEXUS can tell (providers, accounts, running work). Null when unknown. */
    interface Facts { String get(String what); }
    private static CoreDevice shared; private final Context app; private final AgentTools tools; private final AgentTools.Host host; final Core core; final com.aiuniverse.nexus.core.Sistema system; final Comandos comandos; /** Applications she studies, installs and learns to use. */ final com.aiuniverse.nexus.core.Aprende aprende; final AppsLink apps; final com.aiuniverse.nexus.core.fin.Fin fin; final com.aiuniverse.nexus.core.fontes.Fontes fontes; volatile Facts facts = w -> null;
    private volatile long appsAt; private volatile List<String> labels = Collections.emptyList(), packages = Collections.emptyList();

    static synchronized CoreDevice get(Context c, AgentTools t, AgentTools.Host h) { if (shared == null) shared = new CoreDevice(c.getApplicationContext(), t, h); return shared; }
    /** Action Center: avisos interpretados, prioridades e decisões. */ com.aiuniverse.nexus.core.acao.Central central;
    /** Leva as decisões aos agentes e ao PC, e abre os atalhos oficiais. */ com.aiuniverse.nexus.core.acao.Respostas respostas;
    private CoreDevice(Context c, AgentTools t, AgentTools.Host h) { app = c; tools = t; host = h; Files own = new Files(new File(c.getFilesDir(), "nexus_core")); core = new Core(this, own); SystemLink link = new SystemLink(app, t); system = new com.aiuniverse.nexus.core.Sistema(this, link, own); core.learnField(system); core.learnField(new com.aiuniverse.nexus.core.Agendadas(this, Sched.book(app, () -> host.ui("sched_changed", "")), ZoneId.systemDefault())); central = new com.aiuniverse.nexus.core.acao.Central(own, com.aiuniverse.nexus.core.acao.Interpreta::ler, this::now, core.memory); respostas = RespostaLink.novo(app, central); com.aiuniverse.nexus.core.acao.AcoesFala acoes = new com.aiuniverse.nexus.core.acao.AcoesFala(this, central, respostas); core.learnField(acoes); core.learnField(new com.aiuniverse.nexus.core.Guia(this, new GuiaLink(app))); Lat.init(app); core.learnField(new com.aiuniverse.nexus.core.Velocidade(Lat::history, Lat.version())); fin = FinLink.book(app); if (fin != null) core.learnField(fin); fontes = new com.aiuniverse.nexus.core.fontes.Fontes(this, FontesLink.port(app), own, com.aiuniverse.nexus.core.business.link.Net.WEB, FontesLink.keys(new Vault(app))); if (fin != null) core.learnField(fontes); core.learnField(new com.aiuniverse.nexus.core.Volumes(sounds)); core.learnField(new com.aiuniverse.nexus.core.AcoesTablet(new TabletLink(app, tools, host))); comandos = new Comandos(this, own, new Shop()); comandos.attach(core); if (fin != null) comandos.contas = this::bills; core.learnField(new com.aiuniverse.nexus.core.Catalogo(host.router()::estado, host.router().aprendizado::json)); host.router().aprendizado.aviso = core.evolution::ferramenta;
        apps = new AppsLink(app, tools, host); apps.mudou = this::appsChanged; aprende = new com.aiuniverse.nexus.core.Aprende(this, own, apps); core.learnField(aprende); link.aprende = aprende; apps.acompanhar(aprende); }
    /** The sounds of Android that are not the media: each one keeps its own level. */
    private final com.aiuniverse.nexus.core.Volumes.Port sounds = new com.aiuniverse.nexus.core.Volumes.Port() {
        private int stream(String w) { switch (w) { case "notificacoes": return AudioManager.STREAM_NOTIFICATION; case "alarme": return AudioManager.STREAM_ALARM; case "chamada": return AudioManager.STREAM_VOICE_CALL; case "toque": return AudioManager.STREAM_RING; default: return AudioManager.STREAM_SYSTEM; } }
        public int read(String w) { AudioManager m = app.getSystemService(AudioManager.class); int max = m.getStreamMaxVolume(stream(w)); return max <= 0 ? -1 : Math.round(m.getStreamVolume(stream(w)) * 100f / max); }
        public String write(String w, int percent) {
            AudioManager m = app.getSystemService(AudioManager.class); int s = stream(w), max = m.getStreamMaxVolume(s); if (m.isVolumeFixed()) return "Este tablet não deixa mudar o volume.";
            try { m.setStreamVolume(s, Math.max(m.getStreamMinVolume(s), Math.round(percent * max / 100f)), AudioManager.FLAG_SHOW_UI); return ""; } catch (SecurityException e) { return "O Android bloqueou esse volume, por causa do modo Não perturbe. Mude nas configurações de som."; }
        }
    };
    /** Bills of Finanças for the list of tasks: what is due soon or late. What others owe is for the person to charge, so it stays in Finanças. */
    private List<Map<String,Object>> bills() { List<Map<String,Object>> l = new ArrayList<>(); for (Object o : fin.due(3)) { Map<String,Object> b = Json.map(o), x = new LinkedHashMap<>(); if (!"saida".equals(Json.str(b.get("tipo")))) continue; x.put("titulo", Json.str(b.get("titulo")).replaceFirst("^Pagar ", "")); x.put("vencimento", b.get("vence")); x.put("centavos", b.get("valor")); x.put("paga", false); l.add(x); } return l; }

    /** Pauses what an application is playing; every one when pkg is empty. Needs "Acesso às notificações", and without it nothing happens. */
    static void quiet(Context app, String pkg) {
        try { for (MediaController c : app.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(app, Avisos.class))) { PlaybackState p = c.getPlaybackState(); if ((pkg.isEmpty() || pkg.equals(c.getPackageName())) && p != null && p.getState() == PlaybackState.STATE_PLAYING) c.getTransportControls().pause(); } }
        catch (SecurityException e) { /* not allowed: it stays as it is */ }
    }
    /** What the person's commands need from this tablet. Nothing here turns anything on. */
    private final class Shop implements Comandos.Device {
        private static final String SPOTIFY = "com.spotify.music";
        private MediaController spotify() {
            try { for (MediaController c : app.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(app, Avisos.class))) if (SPOTIFY.equals(c.getPackageName())) return c; }
            catch (SecurityException e) { /* without "Acesso às notificações" the player cannot be seen */ }
            return null;
        }
        private boolean playing(MediaController c) { PlaybackState p = c == null ? null : c.getPlaybackState(); return p != null && p.getState() == PlaybackState.STATE_PLAYING; }
        private String track(MediaController c, String key) { MediaMetadata m = c == null ? null : c.getMetadata(); String v = m == null ? null : m.getString(key); return v == null ? "" : v; }
        private boolean open(Intent i) { try { app.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { return false; } }
        /** Official ways only: the player's own media session, or Android's "play from search" and the playlist's address. */
        public Comandos.Musica tocar(String name, String link) throws Exception {
            Comandos.Musica m = new Comandos.Musica(); m.voltou = true;
            if (app.getPackageManager().getLaunchIntentForPackage(SPOTIFY) == null) return m; m.instalado = true;
            AudioManager audio = app.getSystemService(AudioManager.class); boolean heard = audio.isMusicActive(), opened = false; String uri = Comandos.uri(link);
            MediaController c = spotify(); boolean before = playing(c); String was = track(c, MediaMetadata.METADATA_KEY_TITLE);
            Bundle extra = new Bundle(); extra.putString(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/playlist"); extra.putString("android.intent.extra.playlist", name); extra.putString(SearchManager.QUERY, name);
            try {
                if (c != null) { if (uri.isEmpty()) c.getTransportControls().playFromSearch(name, extra); else c.getTransportControls().playFromUri(Uri.parse(uri), null); m.pedido = true; }
                else {
                    Intent go = uri.isEmpty() ? new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtras(extra) : new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                    m.pedido = opened = open(go.setPackage(SPOTIFY)) || open(new Intent(Intent.ACTION_VIEW, Uri.parse(uri.isEmpty() ? "spotify:search:" + Uri.encode(name) : uri)).setPackage(SPOTIFY));
                }
                if (!m.pedido) return m;
                boolean asked = c != null;
                for (int i = 0; i < 16; i++) {
                    Thread.sleep(500); c = spotify();
                    // Opening a playlist's address does not always start it: once the player answers, it is asked to.
                    if (!asked && c != null && i >= 4 && !playing(c) && !uri.isEmpty()) { c.getTransportControls().playFromUri(Uri.parse(uri), null); asked = true; }
                    if (playing(c) && (!before || !was.equals(track(c, MediaMetadata.METADATA_KEY_TITLE)))) break;
                }
                if (c != null) { m.doSpotify = true; m.tocando = playing(c); m.titulo = track(c, MediaMetadata.METADATA_KEY_TITLE); m.artista = track(c, MediaMetadata.METADATA_KEY_ARTIST); m.mudou = !before || !was.equals(m.titulo); }
                else { m.tocando = !heard && audio.isMusicActive(); }
                return m;
            } finally { if (opened) m.voltou = back(); } // also when the person presses stop
        }
        /** OFOM comes back to the front so it can go on talking. Android may refuse; then the person is told. */
        private boolean back() {
            boolean stop = Thread.interrupted(), here = false;
            try { app.startActivity(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
                Thread.sleep(400); for (int i = 0; i < 20 && !MainActivity.resumed; i++) Thread.sleep(100); here = MainActivity.resumed;
            } catch (InterruptedException e) { stop = true; } catch (Exception e) { ErrLog.add("voltar para a OFOM", e); }
            if (stop) Thread.currentThread().interrupt(); return here;
        }
        public Map<String,Object> painel() {
            Feed.report(app); // asks for the newest files and waits a little; the last good copy stays without internet
            org.json.JSONObject w = Feed.cached(app), s = w == null ? null : w.optJSONObject("snapshot");
            return s == null || "—".equals(s.optString("updated_at")) ? null : Json.object(s.toString());
        }
        public List<Object> mundo() throws Exception {
            Vitrine.speak(app, "news"); // fetches first when what is stored is old
            CompletableFuture<String> got = new CompletableFuture<>(); Vitrine.get(app, false, o -> got.complete(o.toString()));
            return Json.list(Json.object(got.get(20, TimeUnit.SECONDS)).get("items"));
        }
        public List<Map<String,Object>> agenda(String from, String to) throws Exception {
            if (!tools.calendarAllowed()) throw new IllegalStateException("falta a permissão da agenda");
            ZoneId z = ZoneId.systemDefault(); long a = LocalDate.parse(from).atStartOfDay(z).toInstant().toEpochMilli(), b = LocalDate.parse(to).plusDays(1).atStartOfDay(z).toInstant().toEpochMilli() - 1;
            List<Map<String,Object>> out = new ArrayList<>();
            try (Cursor c = instances(a, b, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY)) {
                if (c == null) throw new IllegalStateException("a agenda não respondeu");
                while (c.moveToNext() && out.size() < 40) { boolean all = c.getInt(2) == 1; java.time.ZonedDateTime t = java.time.Instant.ofEpochMilli(c.getLong(1)).atZone(all ? java.time.ZoneOffset.UTC : z); // whole days are kept in UTC by Android
                    Map<String,Object> e = new LinkedHashMap<>(); e.put("titulo", c.isNull(0) ? "Compromisso" : c.getString(0)); e.put("data", t.toLocalDate().toString()); e.put("hora", all ? "" : String.format(java.util.Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute())); out.add(e); }
            }
            return out;
        }
        public List<Map<String,Object>> avisos() {
            if (!Avisos.allowed(app)) throw new IllegalStateException("o acesso às notificações está desligado");
            List<Map<String,Object>> on = Avisos.active(); return on.isEmpty() ? notes : on;
        }
        public Map<String,Object> whatsapp() { Map<String,Object> m = new LinkedHashMap<>(); m.put("ligado", ZapLink.on(app)); m.put("resumo", ZapLink.status(app)); return m; }
    }
    /** What the screen received from Avisos, which already leaves banks and password apps out. In memory only. */
    private volatile List<Map<String,Object>> notes = Collections.emptyList();

    /** @return null when the whole request must go to a model, as before. */
    Core.Answer handle(String text, boolean canAsk, JSONObject heard) throws InterruptedException { return handle(text, canAsk, heard, false); }
    /** @param agendado a request scheduled before: the test mode of the person does not apply to it. */
    Core.Answer handle(String text, boolean canAsk, JSONObject heard, boolean agendado) throws InterruptedException {
        try { BusinessLink.get(app); } catch (RuntimeException e) { ErrLog.add("empresas", e); } // the companies are a field of knowledge: ready before the sentence is read
        List<String> doubts = new ArrayList<>(); org.json.JSONArray d = heard == null ? null : heard.optJSONArray("doubts"); for (int i = 0; d != null && i < d.length(); i++) doubts.add(d.optString(i));
        Core.Answer a = core.handle(text, canAsk, doubts, agendado); if (!a.handled) return null;
        if (a.soBase) return a; // "só a minha base": nothing goes to a model, whatever happened
        // Her own way inside an application did not finish: a model goes on from there, knowing what was tried.
        if (!aprende.tomaPendente().isEmpty() && canAsk) return null;
        return canAsk && Core.talvezIa(text, a) ? null : a;
    }

    /** Tools that exist only here, as the models see them. */
    static final String GUIDE = com.aiuniverse.nexus.core.Aprende.GUIDE + "\nbrilho{nivel:0-100|+|-|auto} brilho da tela\nbateria{}\nrede{} se há internet\narmazenamento{} espaço livre\ndispositivo{} dados do tablet\nabrir_config{tela:wifi|bluetooth|tela|som|bateria|armazenamento|aplicativos|geral}\ncompromisso{titulo,data,hora,lembrete?:minutos antes} cria na agenda com lembrete; prefira a agenda_criar quando houver lembrete\nprojetos{ver:ativos|pendencias|prioridades}\ncomparar_velocidade{} você ficou mais rápida que na versão anterior\nvolume_de{qual:notificacoes|alarme|chamada|toque|sistema,nivel:0-100|+|-} volume de um som do Android que não é a mídia\nvolume_ver{qual} diz esse volume" + com.aiuniverse.nexus.core.Agendadas.GUIDE + com.aiuniverse.nexus.core.Guia.GUIDE + com.aiuniverse.nexus.core.AcoesTablet.GUIDE;
    static boolean owns(String tool) { return (GUIDE + com.aiuniverse.nexus.core.Sistema.GUIDE).contains("\n" + tool + "{"); }
    String fromModel(String tool, JSONObject args) throws InterruptedException { tools.mark(tool); Act a = new Act(tool); for (java.util.Iterator<String> k = args.keys(); k.hasNext(); ) { String x = k.next(); a.args.put(x, args.optString(x)); } if (a.args.containsKey("nivel")) a.args.put("nivel", a.arg("nivel").replace("%", "").trim()); return core.fromModel(a); }

    /** Buttons of the settings blocks. Runs outside the screen thread. */
    void ui(String action, JSONObject m, boolean busy, java.util.function.BiConsumer<String,Object> send) {
        String id = m.optString("id"), name = m.optString("name");
        switch (action) {
            case "core_projects": core.facts("projetos", m.optString("json")); return;
            case "core_approve": core.evolution.approve(id); break;
            case "core_reject": core.evolution.reject(id); break;
            case "core_routine": core.routines.enable(name, m.optBoolean("on")); break;
            case "core_routine_delete": core.routines.remove(name); break;
            case "core_export": send.accept("core_export", core.memory.export(false)); return;
            case "core_notes": { List<Map<String,Object>> l = new ArrayList<>(); org.json.JSONArray a = m.optJSONArray("items"); for (int i = 0; a != null && i < a.length() && i < 60; i++) { Map<String,Object> x = a.optJSONObject(i) == null ? null : Json.object(a.optJSONObject(i).toString()); if (x != null) l.add(x); } notes = l; return; }
            case "core_comandos": send.accept("core_comandos", comandos.painelJson()); return;
            case "core_comando_salvar": {
                String said = ""; try { if (m.has("playlist") || m.has("link")) said = comandos.ajustar(m.optString("playlist"), m.optString("link").trim().isEmpty() && m.has("link") ? "-" : m.optString("link")); if (!m.optString("frase").trim().isEmpty()) said = core.teach(name, m.optString("frase").trim(), true); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                send.accept("notice", said); send.accept("core_comandos", comandos.painelJson()); return; }
            case "core_tarefa": send.accept("notice", comandos.marcar(id, m.optString("op")).replaceFirst("^SEM_DADOS: ", "")); send.accept("core_comandos", comandos.painelJson()); return;
            case "core_learn": { AiRouter r = host.router(); send.accept("notice", core.evolution.cycle(r.any() ? q -> r.chat(new org.json.JSONArray().put(new JSONObject().put("role", "user").put("content", q)), "rapida").text : null, busy)); break; }
            default: break;
        }
        send.accept("core_panel", core.panel());
    }

    /* Env */
    public LocalDateTime now() { return LocalDateTime.now(); }
    /** The list of applications is kept for a minute: reading it from Android takes longer than understanding a sentence. */
    private synchronized void loadApps() { if (System.currentTimeMillis() - appsAt < 60_000 && !labels.isEmpty()) return; List<String> l = new ArrayList<>(), p = new ArrayList<>(); for (Map.Entry<String,String> e : tools.apps().entrySet()) { p.add(e.getKey()); l.add(e.getValue()); } labels = l; packages = p; found.clear(); appsAt = System.currentTimeMillis(); }
    void appsChanged() { appsAt = 0; }
    public List<String> apps() { loadApps(); return labels; }
    private final Map<String,String> found = new java.util.concurrent.ConcurrentHashMap<>();
    public String app(String n) { loadApps(); String k = AgentLogic.norm(n), v = found.get(k); if (v == null) { v = lookup(n); if (found.size() > 300) found.clear(); found.put(k, v == null ? "" : v); } return v == null || v.isEmpty() ? null : v; }
    private String lookup(String n) { List<String> l = labels; int i = AgentLogic.matchApp(n, l); if (i < 0) { List<String> w = new ArrayList<>(); for (String p : packages) w.add(p.replace('.', ' ')); i = AgentLogic.matchApp(n, w); } return i < 0 ? null : l.get(i); }
    public String panel(String f) { return AgentLogic.panel(f); }
    public Act known(String c) { AgentLogic.Command k = AgentLogic.local(c); if (k == null) return null; Act a = new Act(k.tool, k.args); if (a.args.remove("direto") != null) a.direct = true; return a; }
    public boolean confirm(String t) throws InterruptedException { return host.confirm(t); }
    public void progress(String t) { host.ui("agent_step", t); }
    public long clock() { return android.os.SystemClock.elapsedRealtime(); }
    public boolean allowed(String p) {
        switch (p) {
            case "brilho": return Settings.System.canWrite(app);
            case "agenda": return tools.calendarAllowed();
            case "arquivos": return AgentTools.filesAllowed();
            case "controle_tela": return ScreenService.get() != null;
            case "computador": { String v = facts.get("computador"); return v == null || !v.equals("0"); }
            default: return true;
        }
    }
    private static final List<String> OWN = java.util.Arrays.asList("brilho","bateria","rede","armazenamento","dispositivo","abrir_config","compromisso","projetos","capacidades","hora","conta","conversa","comparar_velocidade","manual","volume_de","volume_ver","fin_banco","fin_google");
    public String probe(String w) {
        try {
            if (w.startsWith("tem:")) { String t = w.substring(4); for (com.aiuniverse.nexus.core.Specialty f : core.interpreter.fields) for (String l : f.tools()) if (l.startsWith(t + "|")) return "1"; // Finanças, Empresas, Comandos, volumes, anotações: plugged in, so present
                if (OWN.contains(t) || GUIDE.contains("\n" + t + "{") || com.aiuniverse.nexus.core.Sistema.GUIDE.contains("\n" + t + "{") || AgentTools.GUIDE.contains(t + "{")) return "1"; for (Media.Cap c : Media.ALL) if (c.tool.startsWith(t + "{")) return "1"; return "0"; }
            if (w.startsWith("conflito:")) return conflict(w.substring(9).split("\\|", -1)); if (w.startsWith("evento:")) return event(w.substring(7).split("\\|", 3)) > 0 ? "1" : "0";
            switch (w) {
                case "brilho": return String.valueOf(Speak.brightnessToPercent(Settings.System.getInt(app.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS)));
                case "modo_brilho": return Settings.System.getInt(app.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC ? "auto" : "manual";
                case "volume": { AudioManager m = app.getSystemService(AudioManager.class); int max = m.getStreamMaxVolume(AudioManager.STREAM_MUSIC); return max <= 0 ? null : String.valueOf(Math.round(m.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max)); }
                case "bateria": { int v = app.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY); return v < 0 || v > 100 ? null : String.valueOf(v); }
                case "carregando": return app.getSystemService(BatteryManager.class).isCharging() ? "1" : "0";
                case "rede": return network() == null ? "0" : "1";
                case "app": { if (MainActivity.resumed) return "NEXUS"; ScreenService s = ScreenService.get(); if (s == null) return null; String p = s.currentPackage(); if (p == null || p.isEmpty()) return ""; loadApps(); int i = packages.indexOf(p); return i < 0 ? p : labels.get(i); }
                case "espaco_app": return size(folder(app.getFilesDir().getParentFile()));
                case "provedores": { org.json.JSONArray a = host.router().describe(); StringBuilder on = new StringBuilder(), off = new StringBuilder(); for (int i = 0; i < a.length(); i++) { JSONObject p = a.getJSONObject(i); if (!p.optBoolean("ready")) continue; StringBuilder b = p.optBoolean("on") ? on : off; b.append(b.length() == 0 ? "" : ", ").append(p.optString("name")); } return on.length() == 0 ? "Nenhuma inteligência externa está ligada." : "Ligadas: " + on + "." + (off.length() == 0 ? "" : " Desligadas: " + off + "."); }
                case "ia_sem_internet": { AiRouter.PcModel pc = host.router().pc; return pc != null && pc.available() ? "1" : "0"; } // the computer bridge on the same Wi-Fi still answers without internet
                case "depende:Gemini": return host.router().keyOf("gemini").isEmpty() ? "0" : "1";
                case "depende:NVIDIA (teste)": return host.router().keyOf("nvidia").isEmpty() ? "0" : "1";
                case "contas": { java.util.TreeSet<String> n = new java.util.TreeSet<>(); if (tools.calendarAllowed()) try (Cursor c = app.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI, new String[]{CalendarContract.Calendars.ACCOUNT_NAME}, null, null, null)) { while (c != null && c.moveToNext()) if (!c.isNull(0)) n.add(c.getString(0)); } return (n.isEmpty() ? "Não vejo conta na agenda do tablet." : "Na agenda do tablet: " + String.join(", ", n) + ".") + " Inteligências: " + probe("provedores"); }
                case "agora": return "Agora estou só respondendo você. No computador: " + tools.run("claude_status", new JSONObject());
                default: return facts.get(w);
            }
        } catch (Exception e) { return null; }
    }
    public String run(Act a) throws Exception {
        switch (a.tool) {
            case "brilho": return brightness(a.arg("nivel"));
            case "bateria": { String v = probe("bateria"); return v == null ? "Não consegui ler a bateria." : "Bateria em " + v + "%" + ("1".equals(probe("carregando")) ? ", carregando." : "."); }
            case "rede": { String n = network(); return n == null ? "O tablet está sem internet." : "O tablet está conectado, por " + n + (validated() ? "." : ". O Android não confirmou a internet desta rede, mas eu tento usar assim mesmo."); }
            case "armazenamento": { StatFs s = new StatFs(app.getFilesDir().getPath()); return "Há " + size(s.getAvailableBytes()) + " livres de " + size(s.getTotalBytes()) + "."; }
            case "dispositivo": return Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + ". Brilho em " + probe("brilho") + "%, volume em " + probe("volume") + "%, bateria em " + probe("bateria") + "%.";
            case "abrir_config": return settings(a.arg("tela"));
            case "compromisso": return appointment(a);
            case "agenda_listar": { LocalDate t = LocalDate.now(); String[] d = Speak.days(a.arg("de"), t); if (!a.arg("ate").isEmpty()) d[1] = a.arg("ate"); return Speak.agenda(tools.run("agenda_listar", new JSONObject().put("de", d[0]).put("ate", d[1])), d[0], d[1], t); }
            case "clima": return Speak.weather(tools.run("clima", new JSONObject().put("cidade", a.arg("cidade"))), a.said.toLowerCase(java.util.Locale.ROOT).contains("amanh"));
            case "projetos": return Speak.projects(core.memoryText("projetos"), a.arg("ver"), LocalDate.now());
            case "desinstalar_app": case "instalar_app": appsChanged(); break;
            default:
        }
        JSONObject o = new JSONObject(); for (Map.Entry<String,String> e : a.args.entrySet()) o.put(e.getKey(), e.getValue()); if (a.direct) o.put("direto", "true"); return tools.run(a.tool, o);
    }

    /* Tablet */
    private String brightness(String n) {
        ContentResolver r = app.getContentResolver(); if (!Settings.System.canWrite(app)) return "PERMISSAO: ative \"Alterar ajustes do sistema\" para o NEXUS.";
        if (n.equals("auto") || n.equals("manual")) { boolean k = Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, n.equals("auto") ? 1 : 0); return k ? "Brilho " + (n.equals("auto") ? "automático ligado." : "automático desligado.") : "O Android não permitiu mudar o brilho."; }
        int p = Math.max(5, Math.min(100, Integer.parseInt(n))); boolean auto = "auto".equals(probe("modo_brilho")); if (auto) Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, 0); // a fixed value only holds in manual mode
        return Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, Speak.brightnessToRaw(p)) ? "Brilho em " + p + "%." + (auto ? " Desliguei o brilho automático para manter esse valor." : "") + (Integer.parseInt(n) < 5 ? " Não baixo mais que isso para a tela não apagar." : "") : "O Android não permitiu mudar o brilho.";
    }
    private boolean validated() { try { ConnectivityManager c = app.getSystemService(ConnectivityManager.class); NetworkCapabilities n = c.getNetworkCapabilities(c.getActiveNetwork()); return n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED); } catch (RuntimeException e) { return false; } }
    private String network() {
        ConnectivityManager c = app.getSystemService(ConnectivityManager.class); NetworkCapabilities n = c == null ? null : c.getNetworkCapabilities(c.getActiveNetwork()); if (n == null || !n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return null;
        // Some Wi-Fi networks never pass Android's own check (VALIDATED) and still reach the internet: only "no network at all" counts as offline; a real failure is caught when the provider does not answer.
        return n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi" : n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "dados móveis" : n.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "cabo" : "outra conexão";
    }
    private static final String[][] SCREENS = {{"wifi",Settings.ACTION_WIFI_SETTINGS},{"bluetooth",Settings.ACTION_BLUETOOTH_SETTINGS},{"tela",Settings.ACTION_DISPLAY_SETTINGS},{"brilho",Settings.ACTION_DISPLAY_SETTINGS},{"som",Settings.ACTION_SOUND_SETTINGS},{"bateria",Intent.ACTION_POWER_USAGE_SUMMARY},{"armazenamento",Settings.ACTION_INTERNAL_STORAGE_SETTINGS},{"aplicativos",Settings.ACTION_APPLICATION_SETTINGS},{"rede",Settings.ACTION_WIRELESS_SETTINGS},{"internet",Settings.ACTION_WIRELESS_SETTINGS},{"modo aviao",Settings.ACTION_AIRPLANE_MODE_SETTINGS},{"acessibilidade",Settings.ACTION_ACCESSIBILITY_SETTINGS},{"notificacoes","android.settings.NOTIFICATION_SETTINGS"},{"data",Settings.ACTION_DATE_SETTINGS},{"idioma",Settings.ACTION_LOCALE_SETTINGS},{"teclado",Settings.ACTION_INPUT_METHOD_SETTINGS},{"localizacao",Settings.ACTION_LOCATION_SOURCE_SETTINGS},{"seguranca",Settings.ACTION_SECURITY_SETTINGS},{"geral",Settings.ACTION_SETTINGS}};
    private String settings(String which) {
        for (String[] s : SCREENS) if (s[0].equals(which)) { for (String act : new String[]{s[1], Settings.ACTION_SETTINGS}) try { app.startActivity(new Intent(act).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return which.matches("wifi|bluetooth|localizacao") ? "Abri a tela. O Android só deixa você ligar ou desligar por lá." : "Abri as configurações."; } catch (Exception ignored) {} return "O Android não abriu as configurações."; }
        return "Não encontrei essa tela de configurações.";
    }

    /* Agenda */
    private static long at(String day, String time) { return LocalDateTime.of(LocalDate.parse(day), java.time.LocalTime.parse(time.length() == 4 ? "0" + time : time)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }
    private Cursor instances(long a, long b, String... cols) { Uri.Builder u = CalendarContract.Instances.CONTENT_URI.buildUpon(); ContentUris.appendId(u, a); ContentUris.appendId(u, b); return app.getContentResolver().query(u.build(), cols, CalendarContract.Instances.VISIBLE + "=1", null, CalendarContract.Instances.BEGIN + " ASC"); }
    /** Title of what already fills this time, or "". Whole-day entries do not count. */
    private String conflict(String[] p) {
        if (!tools.calendarAllowed() || p[1].isEmpty()) return ""; long a = at(p[0], p[1]), b = a + Math.max(5, Long.parseLong(p[2])) * 60_000L;
        try (Cursor c = instances(a, b, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY)) { while (c != null && c.moveToNext()) if (c.getInt(3) == 0 && c.getLong(1) < b && c.getLong(2) > a) return c.isNull(0) ? "um compromisso" : c.getString(0); } return "";
    }
    /** Id of the event with this day, time and title, read back from the calendar; 0 when it is not there. */
    private long event(String[] p) {
        LocalDate d = LocalDate.parse(p[0]); long a = d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        try (Cursor c = instances(a, a + 86_399_000L, CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY)) { while (c != null && c.moveToNext()) if (p[2].equals(c.getString(1)) && (p[1].isEmpty() ? c.getInt(3) == 1 : Math.abs(c.getLong(2) - at(p[0], p[1])) < 60_000)) return c.getLong(0); } return 0;
    }
    private String appointment(Act a) throws Exception {
        JSONObject o = new JSONObject(); for (Map.Entry<String,String> e : a.args.entrySet()) if (!e.getKey().equals("lembrete")) o.put(e.getKey(), e.getValue()); String r = tools.run("agenda_criar", o); if (!r.startsWith("Compromisso criado") || a.arg("lembrete").isEmpty()) return r;
        long id = event(new String[]{a.arg("data"), a.arg("hora"), a.arg("titulo")}); if (id <= 0) return r + " Mas não consegui colocar o lembrete."; int min = Integer.parseInt(a.arg("lembrete")); ContentValues v = new ContentValues(); v.put(CalendarContract.Reminders.EVENT_ID, id); v.put(CalendarContract.Reminders.MINUTES, min); v.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
        return app.getContentResolver().insert(CalendarContract.Reminders.CONTENT_URI, v) == null ? r + " Mas o Android recusou o lembrete." : r + (min == 0 ? " Aviso na hora." : min % 60 == 0 ? " Aviso " + min / 60 + "h antes." : " Aviso " + min + " minutos antes.");
    }

    /* Files */
    private static long folder(File f) { File[] l = f.listFiles(); if (l == null) return f.length(); long n = 0; for (File x : l) n += x.isDirectory() ? folder(x) : x.length(); return n; }
    private static String size(long b) { return b >= 1L << 30 ? String.format(new java.util.Locale("pt", "BR"), "%.1f GB", b / (double) (1L << 30)) : Math.max(1, b >> 20) + " MB"; }
    /** One private file per name, replaced only after the new one is whole on disk. */
    static final class Files implements Store {
        private final File dir; Files(File d) { dir = d; d.mkdirs(); }
        public synchronized String read(String n) { File f = new File(dir, n + ".json"); if (!f.isFile() || f.length() > 60_000_000) return null; try (FileInputStream in = new FileInputStream(f)) { byte[] b = new byte[(int) f.length()]; int at = 0, k; while (at < b.length && (k = in.read(b, at, b.length - at)) > 0) at += k; return new String(b, 0, at, StandardCharsets.UTF_8); } catch (Exception e) { return null; } }
        public synchronized void write(String n, String t) { File f = new File(dir, n + ".json"), w = new File(dir, n + ".novo"); if (t == null) { f.delete(); return; } try (FileOutputStream o = new FileOutputStream(w)) { o.write(t.getBytes(StandardCharsets.UTF_8)); if (!n.equals("saude") && !n.startsWith("tela.")) o.getFD().sync(); /* counts can be lost in a power cut; what was learned cannot */ } catch (Exception e) { w.delete(); return; } if (!w.renameTo(f)) w.delete(); }
    }
}
