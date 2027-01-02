package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Cues.Cue;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebMessage;
import android.webkit.WebMessagePort;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Local-first launcher. Only exact packaged content may use the limited message channel. */
public final class MainActivity extends Activity {
    private static final String ORIGIN = "https://nexus.local";
    private static final String PAGE = ORIGIN + "/assets/index.html";
    private static final int HOME_REQUEST = 31, MIC_REQUEST = 32, FILE_REQUEST = 33, EXPORT_REQUEST = 34, BRIDGE_PAIR_REQUEST = 35, CALENDAR_REQUEST = 36, MIC_ONLY_REQUEST = 37;
    static volatile boolean resumed;
    interface Feedback { void got(JSONObject panel); }
    static volatile Feedback onFeed;
    /** Waits until another app really covers NEXUS; slow tablets can take seconds. True if NEXUS stayed in front. */
    static boolean staysInFront(int maxMs) throws InterruptedException {
        for (int t = 0; resumed && t < maxMs; t += 100) Thread.sleep(100);
        return resumed;
    }
    private static final int MAX_MESSAGE = 6_000_000;
    private static final Locale PT = new Locale("pt", "BR");
    private WebView web;
    /** Asset scripts the page actually loaded; the device test checks the interface modules arrived. */
    static final java.util.Set<String> SERVED = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private BridgeClient bridge;
    private AgentEngine agent;
    private final java.util.concurrent.ExecutorService notesWork = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.ExecutorService aux = java.util.concurrent.Executors.newSingleThreadExecutor();
    private WebMessagePort port;
    private SharedPreferences prefs;
    private final Map<String, ResolveInfo> launchable = new java.util.concurrent.ConcurrentHashMap<>();
    private Ear ear;
    /** One voice for the whole app; the page is told what it does. */
    private Mouth mouth;
    private final Mouth.Owner screen = new Mouth.Owner() {
        public void talking() { send("speak_start", ""); }
        public void quiet() { send("speak_done", ""); }
        public void called() { VoiceChat v = VoiceChat.live; if (!resumed) { if (v != null) v.called(); return; } if (agent.isBusy()) agent.stop(); send("speak_cut", "nome"); }
        public void envelope(String type, JSONObject o) { send(type, o); }
    };
    private final java.util.function.BiConsumer<String,Object> words = (type, value) -> send(type, value, ear.turn);
    private ValueCallback<Uri[]> fileCallback;
    private String pendingExport;

    private boolean greeted;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); greeted = state != null; // Android rebuilding the screen is not the interface opening
        live = this; prefs = getSharedPreferences("nexus_launcher", MODE_PRIVATE);
        bridge = new BridgeClient(this, this::send);
        agent = AgentEngine.get(this);
        agent.sink = (type, value) -> runOnUiThread(() -> { if (type.equals("agent_reply") && value instanceof JSONObject) lastReply = (JSONObject) value; send(type, value); });
        ZapLink.screen = (type, value) -> runOnUiThread(() -> send(type, value));
        Avisos.sink = o -> notesWork.execute(() -> { try { o.put("icon", icon(o.optString("package"))); } catch (Exception ignored) {} runOnUiThread(() -> send("tablet_note", o)); }); onFeed = o -> runOnUiThread(() -> send("bridge_dashboard", o));
        agent.onReply = (text, voice) -> runOnUiThread(() -> { if (voice) mouth.finish(screen, text); });
        agent.onPartial = (text, voice) -> runOnUiThread(() -> { if (voice) mouth.progress(screen, text); });
        agent.onAviso = a -> runOnUiThread(() -> mouth.notice(screen, a, ear.active()));
        Vigia.start(this); ErrLog.init(this); { Thread.UncaughtExceptionHandler was = Thread.getDefaultUncaughtExceptionHandler(); Thread.setDefaultUncaughtExceptionHandler((t, e) -> { ErrLog.add("falha geral em " + t.getName(), e); if (was != null) was.uncaughtException(t, e); }); }
        Lat.init(this); Usage.init(this); ear = Ear.get(this, agent.router()); ear.to(words); mouth = Mouth.get(this);
        agent.router().pc = new AiRouter.PcModel() {
            public AiRouter.Reply chat(JSONArray messages, String kind) throws Exception { return bridge.agent(messages, kind); }
            public boolean available() { return bridge.paired(); }
        };
        FinLink.screen = (t, v) -> runOnUiThread(() -> send(t, v)); aux.execute(() -> { try { FinLink.get(this); } catch (Throwable e) { ErrLog.add("finanças", e); } });
        Anexos.screen = (t, v) -> runOnUiThread(() -> send(t, v));
        AcaoLink.screen = (t, v) -> runOnUiThread(() -> send(t, v));
        BusinessLink.screen = (t, v) -> runOnUiThread(() -> send(t, v)); aux.execute(() -> { try { BusinessLink.get(this); } catch (Throwable e) { ErrLog.add("empresas", e); } });
        Updater.schedule(this); Feed.schedule(this); Sched.armAll(this);
        web = new WebView(this);
        web.setBackgroundColor(0xff02040d);
        setContentView(web);
        WebSettings w = web.getSettings();
        w.setJavaScriptEnabled(true);
        w.setDomStorageEnabled(true);
        w.setAllowFileAccess(false);
        w.setMediaPlaybackRequiresUserGesture(false); // the soft sound of a notification plays without a touch
        // The only content URIs exposed to the page are those picked explicitly via Android's document UI.
        w.setAllowContentAccess(true);
        w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        w.setJavaScriptCanOpenWindowsAutomatically(false);
        w.setSupportMultipleWindows(false);
        w.setGeolocationEnabled(false);
        w.setSafeBrowsingEnabled(true);
        WebView.setWebContentsDebuggingEnabled(false);

        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                if (req.isForMainFrame() && PAGE.equals(req.getUrl().toString())) {
                    try {
                        Map<String,String> headers = new HashMap<>();
                        headers.put("Content-Security-Policy", "default-src 'none'; script-src 'unsafe-inline' 'self'; style-src 'unsafe-inline' 'self'; media-src 'self' blob: https:; img-src data: blob:; font-src data:; frame-src 'none'; connect-src https:; object-src 'none'; base-uri 'none'; form-action 'none'");
                        headers.put("X-Content-Type-Options", "nosniff");
                        headers.put("Referrer-Policy", "no-referrer");
                        return new WebResourceResponse("text/html", "UTF-8", 200, "OK",
                                headers, getAssets().open("index.html"));
                    } catch (Exception ignored) { return blocked(); }
                }
                // The page's own scripts, packaged in the APK. Any other path is refused.
                String url = req.getUrl().toString();
                if (!req.isForMainFrame() && url.startsWith(ORIGIN + "/assets/")) {
                    String name = url.substring((ORIGIN + "/assets/").length());
                    if (name.matches("[a-z0-9-]+\\.js")) {
                        try { WebResourceResponse r = new WebResourceResponse("application/javascript", "UTF-8", getAssets().open(name)); SERVED.add(name); return r; }
                        catch (Exception ignored) { return blocked(); }
                    }
                }
                // The player's libraries, unchanged copies packaged in the APK (docs/onira/TERCEIROS.md).
                if (!req.isForMainFrame() && url.startsWith(ORIGIN + "/assets/vendor/")) {
                    String name = url.substring((ORIGIN + "/assets/").length());
                    if (name.matches("vendor/[a-z0-9][a-z0-9.-]*/[a-z0-9][a-z0-9.-]*\\.(js|css)")) {
                        try { return new WebResourceResponse(name.endsWith(".css") ? "text/css" : "application/javascript", "UTF-8", getAssets().open(name)); }
                        catch (Exception ignored) { return blocked(); }
                    }
                }
                // A file the person chose to watch, and the one server of the link on screen (Videos).
                if (!req.isForMainFrame() && url.startsWith(ORIGIN + "/video/")) { WebResourceResponse r = Videos.serve(req); return r != null ? r : blocked(); }
                if (!req.isForMainFrame() && Videos.allows(req)) return null;
                // Data/blob images are confined by the local CSP.
                String scheme = req.getUrl().getScheme();
                if (!req.isForMainFrame() && ("data".equals(scheme) || "blob".equals(scheme))) return null;
                // No network subresources or arbitrary file paths.
                return blocked();
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String u = req.getUrl().toString();
                if (PAGE.equals(u) && req.isForMainFrame()) return false;
                if (req.isForMainFrame() && req.hasGesture()) openUrl(u);
                return true;
            }
            /** The part of Android that draws the page ended. Without this answer Android closes the whole app, which looks like the tablet going dark. */
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                Vigia.mark("desenho", d.didCrash() ? "falhou" : "encerrado pelo Android por memória"); ErrLog.add("tela", "o motor que desenha a página " + (d.didCrash() ? "falhou" : "foi encerrado por falta de memória") + "; reaberto"); closePort(); if (web != null) { web.removeCallbacks(pulse); setContentView(new android.view.View(MainActivity.this)); web.destroy(); }
                web = new WebView(MainActivity.this); new android.os.Handler(getMainLooper()).post(MainActivity.this::recreate); return true;
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (!PAGE.equals(url)) return; connect(); if (!greeted) { greeted = true; Sons.welcome(MainActivity.this); }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                String[] types = params.getAcceptTypes();
                if (types != null && types.length == 1 && types[0] != null && types[0].contains("/")) i.setType(types[0]);
                if (!startForResultSafe(i, FILE_REQUEST)) { fileCallback.onReceiveValue(null); fileCallback = null; }
                return true;
            }
            @Override public void onPermissionRequest(android.webkit.PermissionRequest req) { req.deny(); }
        });

        web.loadUrl(PAGE); if (state == null) touched(getIntent());
    }

    private static WebResourceResponse blocked() {
        return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", new HashMap<>(),
                new ByteArrayInputStream(new byte[0]));
    }
    private void connect() {
        if (!PAGE.equals(web.getUrl())) return;
        closePort();
        WebMessagePort[] channel = web.createWebMessageChannel();
        port = channel[0];
        port.setWebMessageCallback(new WebMessagePort.WebMessageCallback() {
            @Override public void onMessage(WebMessagePort p, WebMessage m) {
                if (p != port || !PAGE.equals(web.getUrl())) return;
                String json = m.getData();
                if (json == null || json.length() > MAX_MESSAGE) return;
                try { handle(new JSONObject(json)); }
                catch (Exception e) { send("notice", "Não foi possível executar esse comando."); }
            }
        });
        // This port is delivered to exactly the local origin, not third-party frames.
        web.postWebMessage(new WebMessage("NEXUS_CONNECT", new WebMessagePort[]{channel[1]}), Uri.parse(ORIGIN));
    }
    private void closePort() {
        Videos.close();
        if (port != null) { try { port.close(); } catch (Exception ignored) {} port = null; }
    }
    /** Used by the device test only: the same screen the person sees, inside this process. */
    static volatile MainActivity live; void js(String code) { js(code, x -> {}); } void js(String code, java.util.function.Consumer<String> back) { web.evaluateJavascript(code, back::accept); }
    void tell(String type, Object v) { send(type, v); }
    private String cut;
    private void touched(Intent i) { String t = SystemLink.touched(this, i); if (t == null) return; i.removeExtra("atalho"); cut = t; if (port != null) { send("atalho", cut); cut = null; } }
    private String lastAsk = ""; private JSONObject lastReply;
    private void send(String type, Object payload) { send(type, payload, 0); }
    private void send(String type, Object payload, int turn) {
        if (port == null || !PAGE.equals(web.getUrl())) return;
        try {
            JSONObject e = new JSONObject();
            e.put("type",type); e.put("payload",payload == null ? JSONObject.NULL : payload); if (turn > 0) e.put("turn", turn);
            port.postMessage(new WebMessage(e.toString()));
        } catch (Exception ignored) {}
    }
    private void handle(JSONObject m) throws Exception {
        String action = m.optString("action");
        if (action.equals("fin")) { aux.execute(() -> { try { FinLink.get(this).ui(this, m); } catch (Throwable e) { ErrLog.add("finanças", e); } }); return; }
        if (action.startsWith("anexo_")) { Anexos.get(this).ui(this, action, m); return; }
        if (action.startsWith("biz_")) { aux.execute(() -> { try { BusinessLink.get(this).ui(this, action, m); } catch (Throwable e) { ErrLog.add("empresas " + action, e); } }); return; }
        if (action.startsWith("acao_") || action.equals("painel_origem")) { aux.execute(() -> { try { AcaoLink.get(this).ui(this, action, m); } catch (Throwable e) { ErrLog.add("ações " + action, e); } }); return; }
        if (action.startsWith("core_")) { boolean busy = agent.isBusy(); aux.execute(() -> { try { CoreDevice.get(this, agent.tools, agent).ui(action, m, busy, (t, v) -> runOnUiThread(() -> send(t, v))); } catch (Throwable e) { ErrLog.add("núcleo " + action, e); } }); return; }
        if (action.equals("sys_catalog")) { SystemLink.catalog(new JSONObject().put("itens", m.optJSONArray("items")).toString()); return; }
        if (action.equals("sys_set_done")) { SystemLink.changed(m.optString("req"), m.optString("value")); return; }
        if (action.startsWith("sys_")) { aux.execute(() -> { try { com.aiuniverse.nexus.core.Sistema z = CoreDevice.get(this, agent.tools, agent).system; String said = action.equals("sys_item") ? z.decide(m.optString("id"), m.optString("op")) : ""; String panel = com.aiuniverse.nexus.core.Json.write(z.panel()), alert = action.equals("sys_panel") && m.optBoolean("health") ? com.aiuniverse.nexus.core.Sistema.alert(new SystemLink(this, agent.tools).facts()) : ""; runOnUiThread(() -> { if (!said.isEmpty()) send("notice", said); if (!alert.isEmpty()) send("sys_alert", alert); send("sys_panel", panel); }); } catch (Throwable e) { ErrLog.add("sistema " + action, e); } }); return; }
        if (action.equals("js_error")) { ErrLog.add("tela", m.optString("text").substring(0, Math.min(600, m.optString("text").length()))); return; }
        if (action.equals("errors")) { send("errors", ErrLog.read()); return; }
        if (action.equals("errors_clear")) { ErrLog.clear(); send("errors", ""); return; }
        switch (action) {
            case "status": Anexos.get(this).given(this, getIntent()); if (cut != null) { send("atalho", cut); cut = null; } if (FinLink.wanted(getIntent())) send("fin_go", ""); sendStatus(); feed(true); break;
            case "feed_refresh": feed(false); break;
            case "tts_list": sendVoices(); break;
            case "sched_list": sendSched(); break;
            case "shelf_get": Vitrine.get(this, false, this::shelf); break;
            case "shelf_channel": Vitrine.channel(this, m.optString("add"), m.optString("remove"), s -> runOnUiThread(() -> send("notice", s)), this::shelf); break;
            case "notes_waiting": { ZapLink.showAll(); JSONArray w = Avisos.waiting(); if (w.length() > 0) { for (int i = 0; i < w.length(); i++) w.getJSONObject(i).put("icon", icon(w.getJSONObject(i).optString("package"))); send("tablet_notes", w); } break; }
            case "zap_acao": { String op = m.optString("op"), id = m.optString("id"), text = m.optString("texto"), teach = m.optString("ensinar"); aux.execute(() -> { String r = ZapLink.act(this, op, id, text, teach); if (!r.isEmpty()) runOnUiThread(() -> send("zap_dito", r)); }); break; }
            case "zap_lista": aux.execute(() -> ZapLink.list(this)); break;
            case "zap_mudar": { String q = m.optString("q"), text = m.optString("texto"), v = m.optString("ensinar"); aux.execute(() -> { String r = ZapLink.change(this, q, text, v); runOnUiThread(() -> send("zap_dito", r)); }); break; }
            case "note_open": if (!Avisos.open(m.optString("key"))) openApp(m.optString("package")); break;
            case "note_media": Avisos.media(m.optString("key"), m.optString("op")); break;
            case "sched_save": { String err = Sched.save(this, m.optJSONObject("item") == null ? new JSONObject() : m.optJSONObject("item")); if (!err.isEmpty()) send("notice", err); sendSched(); break; }
            case "sched_delete": Sched.delete(this, m.optString("id")); sendSched(); break;
            case "sched_run": if (!Sched.run(this, m.optString("id"))) send("notice", "Ainda estou no pedido anterior."); break;
            case "sched_seen": Sched.clearResults(this); break;
            case "ai_models": { String id = m.optString("id"); aux.execute(() -> { Object r; try { r = agent.router().models(id); } catch (Exception e) { r = AiRouter.safe(e); } Object x = r; runOnUiThread(() -> send("ai_models", x)); }); break; }
            case "ai_pin": agent.router().pin(m.optString("id"), m.optString("kind"), m.optString("model")); sendAi(); break;
            case "tts_set": mouth.choose(m.optString("id")); mouth.speak(screen, "Olá! Essa é a minha nova voz."); sendVoices(); break;
            case "tts_engine": startSafe(new Intent("com.android.settings.TTS_SETTINGS")); break;
            case "inventory": sendInventory(); break;
            case "request_home": requestHome(); break;
            case "home_settings": startSafe(new Intent(Settings.ACTION_HOME_SETTINGS)); break;
            case "settings": startSafe(new Intent(Settings.ACTION_SETTINGS)); break;
            case "camera": startSafe(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); break;
            case "wifi": startSafe(new Intent(Settings.ACTION_WIFI_SETTINGS)); break;
            case "browser": openUrl("https://www.google.com/"); break;
            case "open_url": { String u = m.optString("url"); JSONObject v = com.aiuniverse.nexus.core.VideoLink.video(com.aiuniverse.nexus.core.VideoLink.path(u)) ? Videos.link(u) : null; if (v != null) send("video_open", v); else openUrl(u); break; }
            case "video_close": Videos.close(); break;
            case "video_fora": { Videos.One v = Videos.one(m.optString("id")); if (v == null) { openUrl(m.optString("url")); break; } Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(FileShare.share(v.file), v.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); try { startActivity(i); } catch (ActivityNotFoundException | SecurityException e) { send("notice", "Nenhum app instalado abre esse tipo de arquivo."); } break; }
            case "set_visible": setVisible(m.optString("package"), m.optBoolean("visible")); break;
            case "open_app": openApp(m.optString("package")); break;
            case "claude": { String id = m.optString("id"); JSONObject body = m.optJSONObject("body"); if (body == null) break;
                pcWork.execute(() -> { JSONObject r = BridgeClient.claude(getApplicationContext(), body); runOnUiThread(() -> { try { send("claude", new JSONObject().put("id", id).put("result", r)); } catch (Exception ignored) {} }); }); break; }
            case "perf": { String q = m.optString("quadros"); JSONObject p = perf(); if ("ler".equals(q)) { p.put("quadros", frames.read()); frames.stop(); } else if ("medir".equals(q)) frames.start(this); send("perf", p); break; }
            case "perf_log": lastPerf = m.optString("text"); android.util.Log.i("NEXUS_PERF", lastPerf); break;
            case "running_list": { aux.execute(() -> { JSONObject r = Running.list(this); runOnUiThread(() -> send("running", r)); }); break; }
            case "app_close": { String p = m.optString("package"); aux.execute(() -> { String r = Running.close(this, p); runOnUiThread(() -> { send("notice", r); send("running", Running.list(this)); }); }); break; }
            // The screen asks again when nothing came back: the same request never runs twice, and a lost answer is delivered once more.
            case "agent_sync": { String id = m.optString("request_id"); web.postDelayed(() -> { try { if (lastReply != null && id.equals(lastReply.optString("request_id"))) send("agent_reply", lastReply); else if (!agent.isBusy()) { ErrLog.add("pedido perdido", "a tela esperava e nada estava em andamento"); send("agent_reply", new JSONObject().put("request_id", id).put("ok", false).put("refused", true).put("text", "Esse pedido se perdeu no caminho. O texto voltou para o campo.").put("provider", "NEXUS")); } } catch (Exception ignored) {} }, 1500); break; }
            case "agent_run":
                if (!m.optString("request_id").isEmpty() && m.optString("request_id").equals(lastAsk)) { send("agent_ack", lastAsk); break; }
                if (!m.optBoolean("voice")) Lat.drop("asked"); else Lat.markOnce("asked"); mouth.begin(screen);
                if (agent.run(m.optString("request_id"), m.optString("text"), m.optJSONArray("history"), m.optString("notes"), m.optBoolean("voice"), m.optString("target"), m.optJSONObject("heard"), m.optString("chat"), m.optJSONArray("anexos"))) { lastAsk = m.optString("request_id"); send("agent_ack", lastAsk); if (m.optBoolean("voice")) Sons.play(Cue.SENT); } else { ErrLog.add("pedido recusado", "ainda ocupado com o anterior"); try { send("agent_reply", new JSONObject().put("request_id", m.optString("request_id")).put("ok", false).put("refused", true).put("text", "Ainda estou terminando o pedido anterior. Toque em Parar ou espere um pouco.").put("provider", "NEXUS")); } catch (Exception ignored) {} }
                break;
            case "progress_mode": agent.modo(m.optString("value")); break;
            case "late_sync": agent.entregarPendentes(); break;
            case "late_ack": agent.entregue(m.optString("id")); break;
            case "agent_stop": if (agent.isBusy() && !mouth.speaking()) Sons.play(Cue.CUT); agent.stop(); mouth.mine(screen); mouth.stop(true); break;
            case "agent_confirm_reply": agent.answer(m.optString("id"), m.optBoolean("yes")); break;
            case "speak_stop": mouth.mine(screen); mouth.stop(!m.optBoolean("end")); break;
            case "ai_list": sendAi(); break;
            case "ai_on": agent.router().set(m.optString("id"), m.optBoolean("on")); sendAi(); break;
            case "ai_first": agent.router().prefer(m.optString("id")); sendAi(); break;
            case "ai_paid": agent.router().allowPaid(m.optBoolean("on")); sendAi(); break;
            case "lat_clear": Lat.clear(); sendAi(); break;
            case "lat_marca": Lat.marca(m.optString("etapa"), m.optLong("v")); break;
            case "media_list": Media.interrupted(this); send("media_jobs", Media.jobs()); break;
            case "media_cancel": Media.cancelVideo(); break;
            case "ai_bench": aux.execute(() -> { for (String id : new String[]{"groq","cerebras","gemini","nvidia","openrouter","mistral","cloudflare","outro"}) if (agent.router().on(id) && !agent.router().keyOf(id).isEmpty()) { runOnUiThread(() -> send("ai_bench", "Medindo " + AiRouter.title(id) + "…")); try { agent.router().benchmark(id); } catch (Exception ignored) {} runOnUiThread(this::sendAi); } runOnUiThread(() -> send("ai_bench", "")); }); break;
            case "ai_key": askKey(m.optString("id")); break;
            case "ai_remove": if (AiRouter.known(m.optString("id"))) agent.router().save(m.optString("id"),"","",""); else if ("tavily".equals(m.optString("id"))) agent.vault().put("ai:tavily",""); sendAi(); break;
            case "ai_test": { String id = m.optString("id"); aux.execute(() -> { String r = agent.router().test(id); runOnUiThread(() -> { send("ai_test", r); sendAi(); }); }); break; }
            case "permission": permission(m.optString("which")); break;
            case "files": files(m.optString("path"), m.optString("query")); break;
            case "file_open": { String f = m.optString("path"); aux.execute(() -> { String r; try { java.io.File file = agent.tools.path(f); if (file.isFile() && com.aiuniverse.nexus.core.VideoLink.video(file.getName())) { JSONObject v = Videos.offer(file, file.getName(), ""); runOnUiThread(() -> send("video_open", v)); return; } r = agent.tools.openFile(file); } catch (Exception e) { r = e.getMessage(); } String x = r; runOnUiThread(() -> send("notice", x)); }); break; }
            case "calendar": calendar(m.optLong("from"), m.optLong("to")); break;
            case "calendar_add": { JSONObject a = new JSONObject().put("titulo", m.optString("title")).put("data", m.optString("date")).put("hora", m.optString("time")); aux.execute(() -> { String r; try { r = agent.tools.run("agenda_criar", a); } catch (Exception e) { r = e.getMessage(); } String x = r; runOnUiThread(() -> send("notice", x)); }); break; }
            case "update_check": Updater.check(getApplicationContext(), true, null); break;
            case "update_install": if (getPackageManager().canRequestPackageInstalls()) Updater.installNow(getApplicationContext()); else permission("install"); break;
            case "update_token": askKey("github"); break;
            case "resp_repo": askRepo(); break;
            case "resp_key": askAnswerKey(); break;
            case "app_details": appDetails(m.optString("package")); break;
            case "voice_start": requestVoice(m.optString("mode", "cmd"), m); break;
            case "voice_finish": ear.finish(); break;
            case "voice_bubble": VoiceChat.enable(this, m.optBoolean("on")); if (m.optBoolean("on") && ScreenService.get() == null) send("notice", "Para o botão aparecer sobre outros apps, ative o Controle de tela em Permissões."); sendVoiceCfg(); break;
            case "voice_retry": ear.turn = m.optInt("turn"); ear.retry(); break;
            case "voice_cfg": sendVoiceCfg(); break;
            case "voice_set": ear.set(m.optString("key"), m.opt("value")); sendVoiceCfg(); break;
            case "voice_word": { Vocab v = Vocab.get(this); String r = ""; switch (m.optString("op")) { case "add": r = v.add(m.optString("word")); break; case "remove": v.remove(m.optString("word")); break; case "learn": r = v.learn(m.optString("wrong"), m.optString("right")); break; case "forget": v.forget(m.optString("wrong")); break; default: } if (!r.isEmpty()) send("notice", r); sendVoiceCfg(); break; }
            case "voice_learn": { JSONArray pairs = new JSONArray(); for (Map.Entry<String,String> e : VoiceLogic.learn(m.optString("heard"), m.optString("edited")).entrySet()) pairs.put(new JSONObject().put("wrong", e.getKey()).put("right", e.getValue())); if (pairs.length() > 0) send("voice_learn", pairs); break; }
            case "voice_forget": ear.drop(); sendVoiceCfg(); break;
            case "wake_install": ear.install(r -> { if (!r.isEmpty()) send("notice", r); sendVoiceCfg(); }); break;
            case "voice_nome_esquecer": ear.esquecerNome(); sendVoiceCfg(); break;
            case "wake_remove": ear.uninstall(); sendVoiceCfg(); break;
            case "usage": aux.execute(() -> { JSONObject o = usage(); runOnUiThread(() -> send("usage", o)); }); break;
            case "usage_clear": Usage.clear(); break;
            case "voice_stop": if (m.optBoolean("end")) ear.stop(true, Cue.BYE); else if (m.optBoolean("quiet")) ear.stop(false, Cue.CANCEL); else stopVoice(true); break; // quiet: the name detector gives way to a request; an "off" here would arrive over the new listening
            case "speak": mouth.speak(screen, m.optString("text")); break;
            case "sound_set": Sons.set(m.optString("key"), m.opt("value")); sendVoiceCfg(); break;
            case "sound_try": Sons.sample(m.optString("id")); break;
            case "awake": prefs.edit().putBoolean("awake", m.optBoolean("on")).apply(); awake(); sendStatus(); break;
            case "vigia": { aux.execute(() -> { JSONObject r = Vigia.report(this); runOnUiThread(() -> send("vigia", r)); }); break; }
            case "vigia_mark": Vigia.mark("webgl", m.optString("text")); break;
            case "export_json": exportJson(m.optString("name"), m.optString("text")); break;
            case "bridge_pair_file": {
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");startForResultSafe(i,BRIDGE_PAIR_REQUEST);break;
            }
            case "mind": VoiceChat.mind(this, m.optString("to")); break;
            case "bridge_pair_paste": bridge.paste(); break;
            case "bridge_status": bridge.status(m.optBoolean("procurar")); break;
            case "bridge_forget": bridge.forget(); break;
            case "bridge_ask": bridge.ask(m); break;
            case "bridge_dashboard": bridge.dashboard(); break;
            case "bridge_action": bridge.action(m); break;
            default: send("notice","Comando não permitido.");
        }
    }
    private final java.util.concurrent.ExecutorService pcWork = java.util.concurrent.Executors.newFixedThreadPool(2);
    /** Counts kept on the tablet plus what the Claude on the PC reports about its own work. */
    private JSONObject usage() {
        JSONObject o = new JSONObject(); try { o.put("days", Usage.days(30)); JSONArray on = new JSONArray(); JSONArray d = agent.router().describe(); for (int i = 0; i < d.length(); i++) { JSONObject x = d.getJSONObject(i); if (x.optBoolean("ready")) on.put(new JSONObject().put("id", x.optString("id")).put("name", x.optString("name")).put("on", x.optBoolean("on")).put("resting", x.optBoolean("resting")).put("paid", x.optBoolean("paid"))); } o.put("providers", on).put("paid_ok", getSharedPreferences("nexus_ai", MODE_PRIVATE).getBoolean("paid_ok", false)); if (bridge.paired()) o.put("pc", BridgeClient.claude(getApplicationContext(), new JSONObject().put("op", "summary"))); } catch (Exception ignored) {} return o;
    }
    private final FrameLog frames = new FrameLog();
    static volatile String lastPerf = "";
    /** Real readings from the system for the performance card; anything Android does not report stays out. */
    private JSONObject perf() throws org.json.JSONException {
        JSONObject r = new JSONObject();
        android.os.Debug.MemoryInfo mi = new android.os.Debug.MemoryInfo(); android.os.Debug.getMemoryInfo(mi); r.put("pss_mb", mi.getTotalPss() / 1024);
        android.app.ActivityManager.MemoryInfo am = new android.app.ActivityManager.MemoryInfo(); getSystemService(android.app.ActivityManager.class).getMemoryInfo(am); r.put("free_mb", am.availMem / 1048576);
        android.os.BatteryManager bm = getSystemService(android.os.BatteryManager.class);
        int now = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        if (now != Integer.MIN_VALUE && now != 0 && !bm.isCharging()) { int ma = Math.abs(now); r.put("current_ma", ma > 20000 ? ma / 1000 : ma); }
        return r;
    }
    private void sendStatus() {
        try {
            RoleManager rm = getSystemService(RoleManager.class);
            JSONObject s = new JSONObject();
            s.put("model", Build.MANUFACTURER + " " + Build.MODEL);
            s.put("android", Build.VERSION.RELEASE);
            s.put("api", Build.VERSION.SDK_INT);
            s.put("home", rm != null && rm.isRoleHeld(RoleManager.ROLE_HOME));
            s.put("voice", SpeechRecognizer.isRecognitionAvailable(this));
            s.put("offlineVoice", Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this));
            s.put("tts", mouth.ready()); s.put("awake", prefs.getBoolean("awake", true)); s.put("awakeNow", awakeNow);
            s.put("version", Updater.name(this));
            s.put("perms", new JSONObject().put("screen", ScreenService.get() != null).put("files", AgentTools.filesAllowed()).put("calendar", agent.tools.calendarAllowed())
                .put("mic", checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED).put("install", getPackageManager().canRequestPackageInstalls())
                .put("home", rm != null && rm.isRoleHeld(RoleManager.ROLE_HOME)).put("notify", getSystemService(android.app.NotificationManager.class).areNotificationsEnabled()).put("notes", Avisos.allowed(this)).put("pix", FinLink.pixReady(this)).put("usage", Running.allowed(this)).put("brilho", Settings.System.canWrite(this)));
            s.put("updateToken", agent.vault().has("github"));
            s.put("respRepo", RespostaLink.repo(this)); s.put("respKey", agent.vault().has(RespostaLink.CHAVE));
            send("status", s);
        } catch (Exception ignored) {}
    }
    private void requestHome() {
        RoleManager role = getSystemService(RoleManager.class);
        if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME)) {
            if (role.isRoleHeld(RoleManager.ROLE_HOME)) sendStatus();
            else startForResultSafe(role.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME_REQUEST);
        } else startSafe(new Intent(Settings.ACTION_HOME_SETTINGS));
    }
    private synchronized void refreshInventory() {
        launchable.clear();
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : getPackageManager().queryIntentActivities(i, 0)) {
            if (ri.activityInfo == null || ri.activityInfo.packageName.equals(getPackageName())) continue;
            launchable.putIfAbsent(ri.activityInfo.packageName,ri);
        }
    }
    private boolean visible(String pkg) { return !prefs.getBoolean("hidden:"+pkg, false); }
    private static final Map<String,String> ICONS = new java.util.concurrent.ConcurrentHashMap<>();
    private String icon(String pkg) {
        String known = ICONS.get(pkg); if (known != null) return known;
        try {
            android.graphics.drawable.Drawable d = getPackageManager().getApplicationIcon(pkg);
            android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, 96, 96); d.draw(new android.graphics.Canvas(b));
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); b.recycle();
            known = "data:image/png;base64," + android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (Exception e) { known = ""; }
        ICONS.put(pkg, known); return known;
    }
    private void sendAi() {
        try { send("ai_list", new JSONObject().put("providers", agent.router().describe()).put("tavily", agent.vault().has("ai:tavily")).put("github", agent.vault().has("github")).put("caps", Media.describe(this, agent.router())).put("lat", Lat.summary()).put("paid_ok", getSharedPreferences("nexus_ai", MODE_PRIVATE).getBoolean("paid_ok", false))); } catch (Exception ignored) {}
    }
    /** Keys are typed in a native field and stored encrypted; the page never receives them. */
    private void askKey(String id) {
        boolean known = AiRouter.known(id), custom = "outro".equals(id);
        if (!known && !"tavily".equals(id) && !"github".equals(id)) return;
        if ("cloudflare".equals(id)) { askCloudflare(); return; }
        android.widget.LinearLayout box = new android.widget.LinearLayout(this); box.setOrientation(android.widget.LinearLayout.VERTICAL); int pad = (int)(20*getResources().getDisplayMetrics().density); box.setPadding(pad,0,pad,0);
        android.widget.EditText base = new android.widget.EditText(this), model = new android.widget.EditText(this), key = new android.widget.EditText(this);
        base.setHint("Endereço https da API (…/v1)"); model.setHint("Nome do modelo"); key.setHint("Cole a chave aqui"); key.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        android.widget.CheckBox free = new android.widget.CheckBox(this); free.setText("Este serviço é grátis para mim. Sem marcar, a OFOM pergunta antes de usar."); if (custom) { box.addView(base); box.addView(model); } box.addView(key); if (custom) box.addView(free);
        String title = known ? AiRouter.title(id) : "github".equals(id) ? "Chave de leitura do GitHub" : "Tavily (busca na internet)";
        String page = known ? AiRouter.keyPage(id) : "github".equals(id) ? "https://github.com/settings/personal-access-tokens/new" : "https://app.tavily.com/home";
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(title).setMessage("github".equals(id) ? "Use uma chave com acesso somente leitura (Contents) ao repositório nexus-android. Ela fica criptografada neste tablet." : "A chave fica criptografada neste tablet e só é enviada ao próprio provedor.")
            .setView(box).setNegativeButton("Cancelar", null).setPositiveButton("Salvar", (d,w) -> {
                String k = key.getText().toString().trim(); if (k.isEmpty()) return;
                try {
                    if (custom) agent.router().otherIsFree(free.isChecked());
                    if (known) { agent.router().save(id, k, base.getText().toString().trim(), model.getText().toString().trim()); String x = id; aux.execute(() -> { String r = agent.router().test(x); runOnUiThread(() -> { send("ai_test", r); sendAi(); }); }); }
                    else { agent.vault().put("github".equals(id) ? "github" : "ai:tavily", k); if ("github".equals(id)) { Updater.check(getApplicationContext(), true, null); feed(false); } else send("notice","Chave salva."); }
                } catch (Exception e) { send("notice", e.getMessage() == null ? "Não foi possível salvar a chave." : e.getMessage()); }
                sendAi(); sendStatus();
            });
        if (!page.isEmpty()) b.setNeutralButton("Criar chave", (d,w) -> openUrl(page));
        b.show();
    }
    /** The repository where the answers to the agents are written. Not a secret; the suggestion is only saved on "Salvar". */
    private void askRepo() {
        android.widget.EditText name = new android.widget.EditText(this); String now = RespostaLink.repo(this); name.setSingleLine(true);
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); name.setText(now.isEmpty() ? com.aiuniverse.nexus.core.acao.Respostas.SUGERIDO : now);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Repositório das respostas").setMessage("Um repositório privado só para as respostas, no formato dono/nome.")
            .setView(name).setNegativeButton("Cancelar", null).setPositiveButton("Salvar", null).create(); d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String r = name.getText().toString().trim();
            if (!r.isEmpty() && !com.aiuniverse.nexus.core.acao.Respostas.repoValido(r)) { name.setError("Use dono/nome. O repositório do aplicativo não serve."); return; }
            RespostaLink.repo(this, r); d.dismiss(); sendStatus(); Feed.ciclo(getApplicationContext());
        });
    }
    /** Same vault as the other keys; the field starts empty and the stored key is never shown. */
    private void askAnswerKey() {
        android.widget.EditText key = new android.widget.EditText(this); boolean stored = agent.vault().has(RespostaLink.CHAVE); key.setSingleLine(true);
        key.setHint(stored ? "Guardada. Cole só para trocar" : "Cole a chave aqui"); key.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Chave das respostas")
            .setMessage("Chave \"fine-grained\" do GitHub, só para o repositório das respostas, com Contents: Read and write. Fica criptografada neste tablet e só é enviada ao GitHub.")
            .setView(key).setNegativeButton("Cancelar", null).setPositiveButton("Salvar", null);
        b.setNeutralButton(stored ? "Apagar a chave" : "Criar chave", null);
        AlertDialog d = b.create(); d.show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (!stored) { openUrl("https://github.com/settings/personal-access-tokens/new"); return; }
            try { agent.vault().put(RespostaLink.CHAVE, ""); } catch (Exception e) { send("notice", "Não foi possível apagar a chave."); }
            d.dismiss(); sendStatus();
        });
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String k = key.getText().toString().trim(); if (k.isEmpty()) return;
            String bad = com.aiuniverse.nexus.core.acao.Respostas.chaveRecusada(k); if (bad.isEmpty() && k.equals(agent.vault().get("github"))) bad = "Essa é a chave de leitura do aplicativo. Crie outra, só para as respostas.";
            if (!bad.isEmpty()) { key.setError(bad); return; }
            try { agent.vault().put(RespostaLink.CHAVE, k); } catch (Exception e) { send("notice", "Não foi possível guardar com segurança neste tablet."); return; }
            d.dismiss(); send("notice", "Chave salva."); sendStatus(); Feed.ciclo(getApplicationContext());
        });
    }
    /** Two fields. The dialog stays open while something is wrong and while the person copies each one from the Cloudflare page. */
    private void askCloudflare() {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this); box.setOrientation(android.widget.LinearLayout.VERTICAL); int pad = (int)(20*getResources().getDisplayMetrics().density); box.setPadding(pad,0,pad,0);
        android.widget.EditText account = new android.widget.EditText(this), token = new android.widget.EditText(this); String tail = agent.router().accountTail(); boolean stored = agent.router().has("cloudflare");
        int plain = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS; String[] names = {"Account ID", "API Token"}; android.widget.EditText[] fields = {account, token};
        account.setHint(tail.isEmpty() ? "32 letras e números" : "Guardado: termina em " + tail); account.setInputType(plain); token.setHint(stored ? "Guardado. Preencha só para trocar" : "Cole o token aqui"); token.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        for (int i = 0; i < 2; i++) { android.widget.TextView t = new android.widget.TextView(this); t.setText(names[i]); t.setPadding(0, pad / 2, 0, 0); fields[i].setId(android.view.View.generateViewId()); t.setLabelFor(fields[i].getId()); fields[i].setSingleLine(true); fields[i].setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO); box.addView(t); box.addView(fields[i]); }
        token.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance()); android.widget.ScrollView scroll = new android.widget.ScrollView(this); scroll.addView(box);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Cloudflare Workers AI").setMessage("Na Cloudflare, em Workers AI, toque em “Use REST API”: lá estão o Account ID e o botão para criar o token. Fique no plano Free. Os dois ficam criptografados neste tablet e só são enviados à Cloudflare. Ao salvar, faço um pedido curto de teste, dentro da cota grátis.")
            .setView(scroll).setNegativeButton("Cancelar", null).setNeutralButton("Abrir a Cloudflare", null).setPositiveButton("Salvar e testar", null).create(); d.show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> openUrl(AiRouter.keyPage("cloudflare")));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String a = account.getText().toString(), t = token.getText().toString();
            String badA = a.trim().isEmpty() && !tail.isEmpty() ? "" : com.aiuniverse.nexus.core.Nuvem.badAccount(a), badT = t.trim().isEmpty() && stored ? "" : com.aiuniverse.nexus.core.Nuvem.badToken(t, com.aiuniverse.nexus.core.Nuvem.account(a));
            account.setError(badA.isEmpty() ? null : badA); token.setError(badT.isEmpty() ? null : badT); if (!badA.isEmpty()) { account.requestFocus(); return; } if (!badT.isEmpty()) { token.requestFocus(); return; }
            try { agent.router().saveCloud(a, t); } catch (IllegalArgumentException e) { token.setError(e.getMessage()); return; } catch (Exception e) { send("notice", "Não foi possível guardar com segurança neste tablet."); return; }
            d.dismiss(); send("ai_test", "Testando a Cloudflare…"); sendAi(); sendStatus(); aux.execute(() -> { String r = agent.router().test("cloudflare"); runOnUiThread(() -> { send("ai_test", r); sendAi(); }); });
        });
    }
    private void permission(String which) {
        Uri self = Uri.parse("package:" + getPackageName());
        switch (which) {
            case "screen": startSafe(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); break;
            case "restricted": startSafe(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, self)); break;
            case "files": if (Build.VERSION.SDK_INT >= 30) startSafe(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, self)); break;
            case "calendar": requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, CALENDAR_REQUEST); break;
            case "mic": requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_ONLY_REQUEST); break;
            case "install": startSafe(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, self)); break;
            case "home": requestHome(); break;
            case "notes": startSafe(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); break;
            case "pix": FinLink.get(this).askPix(this, this::sendStatus); break;
            case "usage": startSafe(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); break;
            case "brilho": startSafe(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, self)); break;
            case "notify": if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, CALENDAR_REQUEST); break;
            default: break;
        }
    }
    private void files(String path, String query) {
        aux.execute(() -> {
            JSONObject o = new JSONObject();
            try {
                o.put("path", path); JSONArray items;
                if (query.isEmpty()) items = AgentTools.entries(agent.tools.path(path), 400);
                else { items = new JSONArray(); o.put("query", query); for (java.io.File f : agent.tools.find(query, 60)) items.put(AgentTools.item(f)); }
                o.put("ok", true).put("items", items);
            } catch (Exception e) { try { o.put("ok", false).put("error", e.getMessage()); } catch (Exception ignored) {} }
            runOnUiThread(() -> send("files", o));
        });
    }
    private void calendar(long from, long to) {
        aux.execute(() -> {
            JSONObject o = new JSONObject();
            try { o.put("ok", true).put("items", agent.tools.calendar(from, Math.min(to, from + 70L * 86_400_000L), 300)); }
            catch (Exception e) { try { o.put("ok", false).put("error", e.getMessage()); } catch (Exception ignored) {} }
            runOnUiThread(() -> send("calendar", o));
        });
    }
    private void sendInventory() { aux.execute(this::buildInventory); }
    private void buildInventory() {
        refreshInventory();
        JSONArray a = new JSONArray();
        ArrayList<String> keys = new ArrayList<>(launchable.keySet());
        keys.sort(Comparator.comparing(p -> launchable.get(p).loadLabel(getPackageManager()).toString().toLowerCase(PT)));
        for (String pkg: keys) {
            try {
                JSONObject item = new JSONObject();
                item.put("package", pkg);
                item.put("label", launchable.get(pkg).loadLabel(getPackageManager()).toString());
                item.put("visible", visible(pkg));
                item.put("icon", icon(pkg));
                item.put("system", (launchable.get(pkg).activityInfo.applicationInfo.flags &
                    (android.content.pm.ApplicationInfo.FLAG_SYSTEM | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0);
                a.put(item);
            } catch (Exception ignored) {}
        }
        runOnUiThread(() -> send("inventory",a));
    }
    private void setVisible(String pkg, boolean v) {
        refreshInventory();
        if (!launchable.containsKey(pkg)) { send("notice","Aplicativo não encontrado."); return; }
        prefs.edit().putBoolean("hidden:"+pkg,!v).apply();
        sendInventory();
    }
    private void openApp(String pkg) {
        refreshInventory();
        if (!launchable.containsKey(pkg)) { send("notice","Aplicativo não encontrado."); return; }
        ResolveInfo ri = launchable.get(pkg);
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(pkg,ri.activityInfo.name);
        startSafe(i);
    }
    private void appDetails(String pkg) {
        refreshInventory();
        if (!launchable.containsKey(pkg)) return;
        ResolveInfo ri = launchable.get(pkg);
        String label = ri.loadLabel(getPackageManager()).toString();
        new AlertDialog.Builder(this).setTitle(label)
            .setMessage("Abrir informações do aplicativo no Android? O NEXUS não remove nem altera o pacote. Componentes de sistema devem ser preservados.")
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Abrir configurações",(d,w) -> startSafe(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:"+pkg))))
            .show();
    }
    private void shelf(JSONObject o) { runOnUiThread(() -> send("shelf", o)); }
    private void openUrl(String url) {
        if (url == null || url.length() > 2048) return;
        Uri u = Uri.parse(url);
        if (!"https".equalsIgnoreCase(u.getScheme()) || u.getUserInfo()!=null || u.getHost()==null ||
                (u.getPort()!=-1 && u.getPort()!=443)) {
            send("notice","Link externo não permitido."); return;
        }
        startSafe(new Intent(Intent.ACTION_VIEW,u).addCategory(Intent.CATEGORY_BROWSABLE));
    }
    private boolean startSafe(Intent i) {
        try { startActivity(i); return true; }
        catch (ActivityNotFoundException | SecurityException e) { send("notice","Recurso indisponível neste aparelho."); return false; }
    }
    private boolean startForResultSafe(Intent i,int code) {
        try { startActivityForResult(i,code); return true; }
        catch (ActivityNotFoundException | SecurityException e) { send("notice","Recurso indisponível neste aparelho."); return false; }
    }
    private Ear.Mode wanted = Ear.Mode.CMD; private JSONObject wantedWith;
    private void requestVoice(String mode, JSONObject with) {
        try { wanted = Ear.Mode.valueOf(mode.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { wanted = Ear.Mode.CMD; } wantedWith = with;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { if (wanted == Ear.Mode.WAKE) { send("voice_error", "Microfone não autorizado."); return; } requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_REQUEST); return; }
        if (wanted != Ear.Mode.WAKE && mouth.speaking()) mouth.stop(false); ear.to(words); ear.start(wanted, with);
    }
    private void stopVoice(boolean notify) { if (ear != null) ear.stop(notify); }
    private void sendVoiceCfg() { aux.execute(() -> { JSONObject o = ear.config(); runOnUiThread(() -> send("voice_cfg", o)); }); }
    private void sendVoices() { send("tts_voices", mouth.list()); }
    private void sendSched() {
        try { send("sched", new JSONObject().put("items", Sched.list(this)).put("results", Sched.results(this))); } catch (Exception ignored) {}
    }
    private void feed(boolean show) {
        Feed.check(getApplicationContext(), result -> runOnUiThread(() -> send("bridge_dashboard", result)));
        if (show) { JSONObject cached = Feed.cached(this); if (cached != null) send("bridge_dashboard", cached); }
    }
    /* ---- The screen stays on while OFOM is in front ---- */
    private boolean awakeNow; private android.os.PowerManager.OnThermalStatusChangedListener heat; private volatile int heatNow;
    /** Android's own flag: it lives with this window, so leaving OFOM, the power button and a shutdown work as always. It lets go when the tablet is hot or nearly out of battery. */
    private void awake() {
        boolean on = prefs.getBoolean("awake", true) && heatNow < android.os.PowerManager.THERMAL_STATUS_SEVERE && !Vigia.lowBattery(this); if (on == awakeNow) return; awakeNow = on;
        if (on) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); Vigia.awake = on; Vigia.mark("tela_ativa", on ? "sim" : "não");
    }
    private final Runnable pulse = new Runnable() { public void run() { if (!resumed) return; awake(); Vigia.sample(MainActivity.this); web.postDelayed(this, 120_000); } };
    @Override public void onUserInteraction() { super.onUserInteraction(); Vigia.touchedAt = System.currentTimeMillis(); }
    private void exportJson(String name,String text) {
        if (pendingExport != null || text == null || text.length()>5_000_000 || text.isEmpty()) return;
        name = name.replaceAll("[^A-Za-z0-9._-]","_");
        if (name.isEmpty() || !name.endsWith(".json")) name="NEXUS_BACKUP.json";
        pendingExport=text;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE,name);
        if (!startForResultSafe(i,EXPORT_REQUEST)) pendingExport=null;
    }
    @Override public void onRequestPermissionsResult(int code,String[] perm,int[] result) {
        super.onRequestPermissionsResult(code,perm,result);
        if (code==MIC_REQUEST) {
            if (result.length>0 && result[0]==PackageManager.PERMISSION_GRANTED) requestVoice(wanted.name(), wantedWith);
            else send("voice_error","Microfone não autorizado.");
        }
        sendStatus();
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==HOME_REQUEST) sendStatus();
        if (request==Anexos.PICK || request==Anexos.CAMERA) Anexos.get(this).result(this, request, result==RESULT_OK, data);
        if (request==BusinessLink.FILE && result==RESULT_OK && data!=null && data.getData()!=null) BusinessLink.get(this).file(data.getData());
        if ((request==FinLink.PICK || request==FinLink.EXPORT) && result==RESULT_OK && data!=null && data.getData()!=null) FinLink.get(this).result(this, request, data.getData());
        if (request==BRIDGE_PAIR_REQUEST && result==RESULT_OK && data!=null && data.getData()!=null) {
            try (java.io.InputStream in=getContentResolver().openInputStream(data.getData())) {
                if(in==null)throw new IllegalStateException();byte[] bytes=BridgeClient.readLimited(in,4096);
                if(bytes.length>4096)throw new IllegalArgumentException();bridge.pair(new String(bytes,StandardCharsets.UTF_8));
            }catch(Exception e){send("bridge_notice","Não foi possível ler o arquivo de pareamento.");}
        }
        if (request==FILE_REQUEST && fileCallback!=null) {
            Uri uri=result==RESULT_OK && data!=null?data.getData():null;
            fileCallback.onReceiveValue(uri==null?null:new Uri[]{uri}); fileCallback=null;
        }
        if (request==EXPORT_REQUEST) {
            String content=pendingExport; pendingExport=null;
            if (result==RESULT_OK && data!=null && data.getData()!=null && content!=null) {
                try (OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")) {
                    if(out==null) throw new IllegalStateException();
                    out.write(content.getBytes(StandardCharsets.UTF_8));
                    send("notice","Backup exportado.");
                } catch(Exception e) { send("notice","Não foi possível exportar o backup."); }
            }
        }
    }
    @Override public void onWindowFocusChanged(boolean focus) { super.onWindowFocusChanged(focus); if (focus) immersive(); }
    /** Hides Android's navigation bar and taskbar while NEXUS is in front; a swipe from the edge shows them for a moment. */
    @SuppressWarnings("deprecation") private void immersive() {
        if (Build.VERSION.SDK_INT < 30) { getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE); return; }
        android.view.WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(android.view.WindowInsets.Type.navigationBars());
    }
    @Override protected void onResume() {
        super.onResume(); immersive(); resumed = true; Vigia.mark("frente", ""); ear.to(words); Avisos.front(true); VoiceChat.appShown(true); if (VoiceChat.wanted(this)) { if (VoiceChat.renew) { VoiceChat.renew = false; VoiceChat.enable(this, false); } VoiceChat.enable(this, true); } ScreenService s = ScreenService.get(); if (s != null) s.hide(); new Thread(() -> { try { Thread.sleep(9000); /* after the screen is up */ if (resumed) CoreDevice.get(this, agent.tools, agent).apps.olhar(); } catch (Throwable e) { ErrLog.add("aplicativos novos", e); } }, "olhar").start();
        { android.os.PowerManager pm = getSystemService(android.os.PowerManager.class); heatNow = pm.getCurrentThermalStatus(); if (heat == null) { heat = st -> { heatNow = st; if (st >= android.os.PowerManager.THERMAL_STATUS_MODERATE) Vigia.mark("calor", String.valueOf(st)); awake(); }; pm.addThermalStatusListener(heat); } } web.removeCallbacks(pulse); web.post(pulse);
        if (web!=null) { sendStatus(); sendAi(); bridge.dashboard(); feed(false); send("resumed",""); if (VoiceChat.moved) { VoiceChat.moved = false; send("mind", VoiceChat.mind(this)); } }
        Intent ask = Updater.pendingScreen; if (ask != null) { Updater.pendingScreen = null; startSafe(ask); }
    }
    @Override protected void onPause() { resumed = false; send("video_pause", ""); frames.stop(); Vigia.mark("fundo", ""); web.removeCallbacks(pulse); Avisos.front(false); VoiceChat.appShown(false); stopVoice(true); super.onPause(); }
    @Override protected void onStop() { super.onStop(); Updater.installIfIdle(getApplicationContext()); }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); touched(intent);
        if (intent.getStringExtra("biz") != null) send("biz_go", intent.getStringExtra("biz"));
        if (FinLink.wanted(intent)) send("fin_go", "");
        Anexos.get(this).given(this, intent);
        setIntent(intent);
        if (Intent.ACTION_MAIN.equals(intent.getAction()) && intent.hasCategory(Intent.CATEGORY_HOME)) send("home", "");
    }
    @Override public void onBackPressed() {
        if (port!=null) send("back",""); else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if (heat != null) getSystemService(android.os.PowerManager.class).removeThermalStatusListener(heat); ear.stop(false); mouth.stop(false); closePort(); if(bridge!=null)bridge.close(); aux.shutdown(); pcWork.shutdown();
        ZapLink.screen = null; Avisos.sink = null; onFeed = null; notesWork.shutdown(); if (agent != null) { agent.sink = null; BusinessLink.screen = null; AcaoLink.screen = null; FinLink.screen = null; Anexos.screen = null; agent.onReply = null; agent.router().pc = null; }
        if (fileCallback!=null) { fileCallback.onReceiveValue(null); fileCallback=null; }
        if (web!=null) { web.destroy(); web=null; }
        if (live == this) live = null; super.onDestroy();
    }
}
