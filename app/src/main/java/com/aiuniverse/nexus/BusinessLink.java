package com.aiuniverse.nexus;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.business.Business;
import com.aiuniverse.nexus.core.business.Company;
import com.aiuniverse.nexus.core.business.Intake;
import com.aiuniverse.nexus.core.business.Rivals;
import com.aiuniverse.nexus.core.business.Sheet;
import com.aiuniverse.nexus.core.business.Sync;
import com.aiuniverse.nexus.core.business.link.Bling;
import com.aiuniverse.nexus.core.business.link.Login;
import com.aiuniverse.nexus.core.business.link.Net;
import com.aiuniverse.nexus.core.business.link.Nuvemshop;
import com.aiuniverse.nexus.core.business.link.Revenda;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;

/** OFOM Business on the tablet: the screen "Empresas", the file the person chooses, the keys typed in Android's own fields and the daily look. */
final class BusinessLink {
    static final int FILE = 7431, JOB = 1741; private static volatile BusinessLink shared; private final Context app; final Business z; private final Vault vault; private final ExecutorService net = Executors.newSingleThreadExecutor(); private volatile Sheet waiting; private volatile Login login; private volatile String running = "";
    static volatile BiConsumer<String,Object> screen;
    static synchronized BusinessLink get(Context c) { if (shared == null) shared = new BusinessLink(c.getApplicationContext()); return shared; }
    /** Only if it is already open: whoever is in the middle of reading a sentence must not start it, because starting adds a field of knowledge to that same reading. */
    static BusinessLink aberto() { return shared; }
    private BusinessLink(Context c) { app = c; AgentEngine e = AgentEngine.get(c); CoreDevice d = CoreDevice.get(c, e.tools, e); vault = e.vault(); z = new Business(d, d.core.memory, new CoreDevice.Files(new java.io.File(c.getFilesDir(), "nexus_core"))); d.core.learnField(z); com.aiuniverse.nexus.core.academia.Academia.empresas = (pedido, hoje) -> com.aiuniverse.nexus.core.business.Cadastro.contexto(z, pedido, hoje); wire(e); schedule(); }
    /** Way out of "buscar concorrentes": the same as the web search, keys read at the moment, and the real steps to the screen. */
    private void wire(AgentEngine e) {
        z.fontes = new Rivals.Fontes() {
            public com.aiuniverse.nexus.core.Pesquisa.Rede rede() { return AgentTools.REDE; }
            public String tavily() { return vault.get("ai:tavily"); }
            public String gemini() { return e.router().keyOf("gemini"); }
            public String escrever(String pedido) throws java.io.IOException { String k = gemini(); if (k.isEmpty()) return ""; Map<String,String> h = new HashMap<>(); h.put("x-goog-api-key", k);
                com.aiuniverse.nexus.core.Pesquisa.Resposta r = AgentTools.REDE.chamar(com.aiuniverse.nexus.core.Pesquisa.GEMINI, h, com.aiuniverse.nexus.core.Pesquisa.corpoTexto(pedido)); if (r.codigo != 200) throw new java.io.IOException("Gemini " + r.codigo); return com.aiuniverse.nexus.core.Pesquisa.lerGemini(r.texto).resumo; }
        };
        z.etapas = x -> { try { tell("task_step", new JSONObject(x.json())); } catch (Exception ex) { ErrLog.add("etapas", ex); } };
    }
    /** The question of a web search with the public profile of the company it is about, and a note saying so; null when it is about none. */
    String[] context(String question) { return z.context(question); }
    private final Net.Keys keys = new Net.Keys() { public String get(String n) { return vault.get("biz:" + n); } public void put(String n, String v) { try { vault.put("biz:" + n, v); } catch (Exception e) { ErrLog.add("cofre", e); } } };
    private void schedule() { JobScheduler js = app.getSystemService(JobScheduler.class); if (js.getPendingJob(JOB) == null) js.schedule(new JobInfo.Builder(JOB, new ComponentName(app, Job.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(60 * 60_000L).setPersisted(true).build()); }
    private static void tell(String type, Object v) { BiConsumer<String,Object> s = screen; if (s != null) s.accept(type, v); }
    private SharedPreferences prefs() { return app.getSharedPreferences("nexus_biz", Context.MODE_PRIVATE); }

    /* ---- screen ---- */
    /** Runs on a work thread. The activity is only for what Android has to show. */
    void ui(Activity a, String action, JSONObject m) throws Exception {
        String id = m.optString("empresa"); if (!id.matches("[a-z0-9]{0,40}")) return; Company c = z.books.get(id);
        switch (action) {
            case "biz_open": show(id, m.optJSONObject("filtro")); if (System.currentTimeMillis() - lastRepo > 10 * 60_000L) { lastRepo = System.currentTimeMillis(); net.execute(this::repository); } break;
            case "biz_deck": { JSONObject f = m.optJSONObject("filtro"); tell("biz_deck", new JSONObject(z.deck(id, m.optString("modelo"), m.optString("publico"), f == null ? null : Json.object(f.toString())))); break; }
            case "biz_pdf": { String html = m.optString("html"), name = m.optString("nome").replaceAll("[^\\p{L}\\p{N} ._-]", " ").trim(); if (c != null && !html.isEmpty()) a.runOnUiThread(() -> print(a, name.isEmpty() ? c.name() : name, html)); break; }
            case "biz_new": { Company n = z.books.add(m.optString("nome").trim()); if (n == null) tell("notice", "Escreva o nome da empresa."); else show(n.id, null); break; }
            case "biz_campaign": { if (c == null) break; com.aiuniverse.nexus.core.Act x = new com.aiuniverse.nexus.core.Act("campanha_dona", "campanha", m.optString("campanha"), "empresa", id); tell("notice", z.run(x)); show(id, null); break; }
            case "biz_file": a.runOnUiThread(() -> { Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*"); try { a.startActivityForResult(i, FILE); } catch (android.content.ActivityNotFoundException e) { tell("notice", "Este tablet não tem um seletor de arquivos."); } }); break;
            case "biz_file_save": { Sheet s = waiting; waiting = null; if (s == null || c == null) { tell("biz_file", new JSONObject().put("erro", c == null ? "Escolha a empresa." : "Escolha o arquivo de novo.")); break; } String r; synchronized (z) { r = s.save(c, LocalDate.now()); z.books.save(c); } tell("notice", "Guardado em " + c.name() + ". " + r.replace("SEM_DADOS: ", "")); show(id, null); break; }
            case "biz_file_drop": waiting = null; break;
            case "biz_category": { if (c == null) break; String r; synchronized (z) { r = com.aiuniverse.nexus.core.business.Cash.classify(c, m.optString("id"), m.optString("categoria"), LocalDate.now()); z.books.save(c); } tell("notice", r.replace("SEM_DADOS: ", "")); show(id, m.optJSONObject("filtro")); break; }
            case "biz_alert": { String no = z.watch.set(m.optString("ajuste"), m.optString("valor")); if (!no.isEmpty()) tell("notice", no); show(id, null); break; }
            case "biz_key": if (c != null) a.runOnUiThread(() -> { if (m.optString("sistema").equals("revenda")) askRevenda(a, c, "", ""); else if (m.optString("sistema").equals("nuvemshop")) askStore(a, c, "", "", "", ""); else ask(a, c); }); break;
            case "biz_web": a.runOnUiThread(() -> web(a, m.optString("pagina"))); break;
            case "biz_login": if (c != null) enter(a, c); break;
            case "biz_login_paste": if (c != null) a.runOnUiThread(() -> paste(a, c)); break;
            case "biz_forget": if (c != null) a.runOnUiThread(() -> new AlertDialog.Builder(a).setTitle("Desconectar").setMessage("A chave é apagada deste tablet. Os números já lidos continuam aqui.").setNegativeButton("Cancelar", null).setPositiveButton("Desconectar", (d, w) -> net.execute(() -> { if (m.optString("sistema").equals("bling")) bling(id).forget(); else if (m.optString("sistema").equals("revenda")) revenda(id).forget(); else store(id).forget(); showSafe(id); })).show()); break;
            case "biz_sync": if (c != null) sync(id, m.optString("sistema")); break;
            case "biz_dna": { if (c == null) break; String field = m.optString("campo"), value = m.optString("valor").trim(), no; if (!value.isEmpty() && field.matches("custos_fixos_mes|capacidade_dia")) no = z.run(new com.aiuniverse.nexus.core.Act("cadastro_gravar", "empresa", id, "campo", field, "valor", value)).startsWith("SEM_DADOS") ? "Não consegui guardar esse dado." : ""; else no = z.dna(id, field, value); tell("notice", no.isEmpty() ? value.isEmpty() ? "Resposta apagada." : "Guardado no DNA." : no); show(id, null); break; }
            case "biz_dna_ia": { if (c == null) break; z.dnaToAi(id, m.optBoolean("on")); show(id, null); break; }
            case "biz_rivals": { if (c == null) break; String raio = m.optString("raio").replaceAll("[^0-9]", ""); if (raio.length() > 3) raio = ""; String rr = raio; java.util.List<String> miss = Rivals.falta(c); if (!miss.isEmpty()) { tell("notice", String.join(" ", miss)); break; } tell("notice", "Buscando concorrentes de " + c.name() + ". Pode levar um minuto."); net.execute(() -> { try { String r = z.run(rr.isEmpty() ? new com.aiuniverse.nexus.core.Act("buscar_concorrentes", "empresa", id) : new com.aiuniverse.nexus.core.Act("buscar_concorrentes", "empresa", id, "raio", rr)); tell("notice", r.replace("SEM_DADOS: ", "")); showSafe(id); } catch (Exception e) { ErrLog.add("concorrentes", e); tell("notice", "A busca de concorrentes falhou."); } }); break; }
            case "biz_link": { String url = m.optString("url"); boolean ok; synchronized (z) { ok = c != null && url.startsWith("https://") && Rivals.known(c, url); } if (!ok) { tell("notice", "Esse endereço não é do benchmark salvo."); break; } a.runOnUiThread(() -> { try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)); } catch (android.content.ActivityNotFoundException e) { tell("notice", "Não encontrei um navegador."); } }); break; }
            default: tell("notice", "Comando não permitido.");
        }
    }
    /** Kept while Android prints: without a reference the page could be collected before the PDF is ready. */
    private WebView paper;
    /** Hands the presentation to Android's own print window, where the person picks "Salvar como PDF" and the folder. This page has no script, no network and no file access, and nothing is sent by the app. */
    private void print(Activity a, String name, String html) {
        if (a.isFinishing() || a.isDestroyed()) return; PrintManager pm = (PrintManager) a.getSystemService(Context.PRINT_SERVICE); if (pm == null) { tell("notice", "Este tablet não tem o serviço de impressão do Android."); return; }
        try {
            WebView w = new WebView(a); w.getSettings().setJavaScriptEnabled(false); w.getSettings().setBlockNetworkLoads(true); w.getSettings().setAllowFileAccess(false); w.getSettings().setAllowContentAccess(false); paper = w;
            w.setWebViewClient(new WebViewClient() { private boolean done; @Override public void onPageFinished(WebView v, String url) { if (done || a.isFinishing() || a.isDestroyed()) return; done = true; try { pm.print(name, v.createPrintDocumentAdapter(name), new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape()).build()); } catch (RuntimeException e) { ErrLog.add("pdf", e); tell("notice", "Não consegui abrir a janela de impressão."); } } });
            w.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
        } catch (RuntimeException e) { ErrLog.add("pdf", e); tell("notice", "Não consegui montar o PDF."); }
    }
    private void showSafe(String id) { try { show(id, null); } catch (Exception e) { ErrLog.add("empresas", e); } }
    private void show(String id, JSONObject f) throws Exception {
        Map<String,Object> q = f == null ? new HashMap<>() : Json.object(f.toString()); JSONObject o = new JSONObject(z.panel(id, q)); String e = o.optString("empresa"); JSONArray l = new JSONArray(); if (!e.isEmpty()) { l.put(link("bling", "Bling", bling(e).connected(), !keys.get("bling:" + e + ":id").isEmpty(), e, Sync.BLING)); l.put(link("revenda", "Meu app Santo Axé Revenda", revenda(e).connected(), false, e, Sync.STORE)); Company shown = z.books.get(e); if (shown != null) o.put("revenda", new JSONObject(Json.write(shown.part("revenda")))); l.put(link("nuvemshop", "Nuvemshop (aplicativo sob medida)", store(e).connected(), false, e, Sync.STORE)); } o.put("conexoes", l).put("avisos", new JSONObject(Json.write(z.watch.settings()))).put("notificar", app.getSystemService(NotificationManager.class).areNotificationsEnabled()); tell("biz_panel", o);
    }
    private JSONObject link(String k, String name, boolean on, boolean half, String id, String source) throws Exception { return new JSONObject().put("id", k).put("nome", name).put("ligado", on).put("meio", half && !on).put("lendo", running.equals(id + k)).put("ultimo", prefs().getString("last:" + id + ":" + k, "")); }

    /* ---- the chosen file ---- */
    /** The company named in the sentence; with {@code only}, the single one there is. */
    Company named(String said, boolean only) { synchronized (z) { Company c = z.books.named(com.aiuniverse.nexus.core.Text.key(said)); java.util.List<Company> l = z.books.all(); return c != null ? c : only && l.size() == 1 ? l.get(0) : null; } }
    String names() { synchronized (z) { StringBuilder b = new StringBuilder(); for (Company c : z.books.all()) b.append(b.length() == 0 ? "" : ", ").append(c.name()); return b.toString(); } }
    String keep(Sheet s, Company c) { synchronized (z) { String r = s.save(c, LocalDate.now()); z.books.save(c); return r; } }
    void file(Uri u) { net.execute(() -> { try { String name = "arquivo"; try (Cursor q = app.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (q != null && q.moveToFirst() && q.getString(0) != null) name = q.getString(0); } byte[] b; try (InputStream in = app.getContentResolver().openInputStream(u)) { if (in == null) throw new IllegalStateException(); b = BridgeClient.readLimited(in, Sheet.LIMIT + 1); } Sheet s = Sheet.open(name, b, LocalDate.now()); waiting = s.problem.isEmpty() ? s : null; tell("biz_file", new JSONObject().put("nome", name).put("tipo", s.kind).put("resumo", s.summary).put("erro", s.problem)); } catch (Exception e) { try { tell("biz_file", new JSONObject().put("erro", "Não consegui abrir o arquivo. Ele passa de 15 MB ou não está mais disponível.")); } catch (Exception ignored) {} } }); }

    private Revenda revenda(String id) { return new Revenda(Net.WEB, keys, id); }
    /* ---- keys: only Android's own fields, never the web page ---- */
    private Bling bling(String id) { return new Bling(Net.WEB, keys, Net.REAL, id); }
    private Nuvemshop store(String id) { return new Nuvemshop(Net.WEB, keys, Net.REAL, id); }
    private void ask(Activity a, Company c) {
        String at = "bling:" + c.id + ":"; String[][] f = {{"id", "Client ID"}, {"secret", "Client Secret"}}; LinearLayout box = box(a); EditText[] in = new EditText[f.length];
        box.addView(say(a, "Crie um aplicativo novo no Bling, só para a OFOM, com escopos de leitura. No campo Link de redirecionamento, use:\n" + Login.RETURN + "\nNão use o aplicativo de outro robô: um desconecta o outro."));
        for (int i = 0; i < f.length; i++) { boolean secret = f[i][0].equals("secret"); in[i] = field(a, f[i][1], secret, secret ? "" : keys.get(at + f[i][0])); box.addView(in[i]); }
        new AlertDialog.Builder(a).setTitle("Bling de " + c.name()).setView(box).setNegativeButton("Cancelar", null).setPositiveButton("Salvar", (d, w) -> { for (EditText e : in) if (e.getText().toString().trim().isEmpty()) { tell("notice", "Preencha todos os campos."); return; } String[] v = new String[in.length]; for (int i = 0; i < v.length; i++) v[i] = in[i].getText().toString().trim(); net.execute(() -> { for (int i = 0; i < f.length; i++) keys.put(at + f[i][0], v[i]); showSafe(c.id); tell("notice", "Salvo. Agora toque em Autorizar."); }); }).show();
    }
    private static LinearLayout box(Activity a) { LinearLayout b = new LinearLayout(a); b.setOrientation(LinearLayout.VERTICAL); int pad = (int) (20 * a.getResources().getDisplayMetrics().density); b.setPadding(pad, 0, pad, 0); return b; }
    private static TextView say(Activity a, String text) { TextView t = new TextView(a); t.setTextIsSelectable(true); t.setText(text); return t; }
    private static EditText field(Activity a, String hint, boolean secret, String value) { EditText e = new EditText(a); e.setHint(hint); e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_TEXT | (secret ? InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)); e.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO); e.setText(value); return e; }

    /** Store, key and contact in Android's own fields. Nothing is kept before the test passes; the key never goes to the web page or to a log. */
    private void askStore(Activity a, Company c, String problem, String shop, String key, String contact) {
        if (a.isFinishing() || a.isDestroyed()) { tell("notice", problem.isEmpty() ? "Abra Empresas e toque em Conectar." : problem); return; }
        String at = "nuvemshop:" + c.id + ":"; LinearLayout box = box(a);
        if (!problem.isEmpty()) { TextView p = say(a, "Não conectou: " + problem); p.setTextColor(0xFFFF9F9F); box.addView(p); }
        box.addView(say(a, "1. Loja: o endereço que o cliente abre (ex.: www.sualoja.com.br) ou o número da loja."));
        EditText s = field(a, "Endereço ou número da loja", false, shop.isEmpty() ? keys.get(at + "loja") : shop); box.addView(s);
        box.addView(say(a, "2. Chave de acesso: o token do aplicativo sob medida (Revelar, depois Copiar token). Não é link nem senha."));
        EditText t = field(a, "Chave de acesso (token)", true, key); box.addView(t);
        box.addView(say(a, "3. Contato: seu e-mail ou site. A Nuvemshop exige saber com quem falar; vai junto de cada leitura."));
        EditText m = field(a, "Seu e-mail ou site", false, contact.isEmpty() ? keys.get(at + "contato") : contact); box.addView(m);
        box.addView(say(a, "A OFOM só lê pedidos e produtos. Não muda nada na loja."));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a); scroll.addView(box);
        new AlertDialog.Builder(a).setTitle("Nuvemshop de " + c.name()).setView(scroll).setNegativeButton("Cancelar", null).setPositiveButton("Testar e salvar", (d, w) -> {
            String sv = s.getText().toString().trim(), tv = Nuvemshop.cleanKey(t.getText().toString()), mv = m.getText().toString().trim();
            String no = ""; if (sv.isEmpty()) no = "Falta o endereço ou o número da loja."; else if (Nuvemshop.host(sv).isEmpty() && Nuvemshop.number(sv).isEmpty()) no = Nuvemshop.keyProblem(sv).isEmpty() ? "Você colou a chave no campo da loja. A chave vai no segundo campo." : "No campo da loja, escreva o endereço (www.sualoja.com.br) ou o número da loja.";
            boolean badKey = false; if (no.isEmpty()) { no = Nuvemshop.keyProblem(tv); badKey = !no.isEmpty(); } if (no.isEmpty()) no = Nuvemshop.contactProblem(mv);
            if (!no.isEmpty()) { askStore(a, c, no, sv, badKey ? "" : tv, mv); return; }
            tell("notice", "Testando a conexão com a Nuvemshop…"); net.execute(() -> test(a, c, sv, tv, mv)); }).show();
    }
    private void test(Activity a, Company c, String shop, String key, String contact) {
        try {
            String id = Nuvemshop.number(shop), why = "";
            if (id.isEmpty()) { try { id = Nuvemshop.numberInPage(Net.publicPage(Nuvemshop.host(shop))); } catch (java.io.IOException e) { id = ""; } if (id.isEmpty()) why = "Não consegui descobrir o número da loja por esse endereço. Confira o endereço ou escreva o número da loja."; }
            if (why.isEmpty()) { Map<String,String> t = new HashMap<>(); String at = "nuvemshop:" + c.id + ":"; t.put(at + "loja", id); t.put(at + "token", key); t.put(at + "contato", contact); Net.Keys temp = new Net.Keys() { public String get(String n) { return t.getOrDefault(n, ""); } public void put(String n, String v) { t.put(n, v); } };
                Nuvemshop.Check r = new Nuvemshop(Net.WEB, temp, Net.REAL, c.id).check();
                if (r.ok) { for (Map.Entry<String,String> e : t.entrySet()) keys.put(e.getKey(), e.getValue()); if (!store(c.id).connected()) why = "Não consegui guardar a chave neste tablet."; else { tell("notice", r.text + " Lendo os pedidos."); showSafe(c.id); sync(c.id, "nuvemshop"); return; } } else why = r.text; }
            String problem = why; a.runOnUiThread(() -> askStore(a, c, problem, shop, key, contact));
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    /** The code of the owner's connector, typed in Android's own window. Kept only after the connector answered. */
    private void askRevenda(Activity a, Company c, String problem, String address) {
        if (a.isFinishing() || a.isDestroyed()) { tell("notice", problem.isEmpty() ? "Abra Empresas e toque em Conectar." : problem); return; }
        LinearLayout box = box(a); if (!problem.isEmpty()) { TextView p = say(a, "Não conectou: " + problem); p.setTextColor(0xFFFF9F9F); box.addView(p); }
        box.addView(say(a, "1. Código: no Apps Script, execute gerarCodigoOnira e copie o código que começa com ONIRA1."));
        EditText code = field(a, "Código ONIRA1", true, ""); box.addView(code);
        box.addView(say(a, "2. Endereço: deixe vazio. Só preencha se o registro pedir a URL que termina em /exec."));
        EditText url = field(a, "Endereço /exec (opcional)", false, address); box.addView(url);
        box.addView(say(a, "Só leitura. Nenhuma chave de loja e nenhum dado de cliente vem para o tablet."));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a); scroll.addView(box);
        new AlertDialog.Builder(a).setTitle("Santo Axé Revenda em " + c.name()).setView(scroll).setNegativeButton("Cancelar", null).setPositiveButton("Testar e salvar", (d, w) -> { String at = url.getText().toString().trim(); String[] v = Revenda.code(code.getText().toString(), at); if (v.length == 1) { askRevenda(a, c, v[0], at); return; } tell("notice", "Lendo o seu app. A primeira vez pode levar alguns minutos."); net.execute(() -> {
            Map<String,String> t = new HashMap<>(); Net.Keys temp = new Net.Keys() { public String get(String n) { return t.getOrDefault(n, ""); } public void put(String n, String x) { t.put(n, x); } }; new Revenda(Net.WEB, temp, c.id).save(v[0], v[1]);
            String r = Sync.revenda(z, c.id, Net.WEB, temp, LocalDate.now());
            if (r.startsWith("SEM_DADOS: ")) a.runOnUiThread(() -> askRevenda(a, c, r.substring(11), at)); else { revenda(c.id).save(v[0], v[1]); prefs().edit().putString("last:" + c.id + ":revenda", r).putLong("at:" + c.id + ":revenda", System.currentTimeMillis()).apply(); tell("notice", revenda(c.id).connected() ? r : "Não consegui guardar o código neste tablet."); showSafe(c.id); } }); }).show();
    }
    /** Only these fixed pages: the web screen asks by name and never sends an address. */
    private void web(Activity a, String page) {
        String url = page.equals("criar") ? "https://atendimento.nuvemshop.com.br/pt_BR/aplicativos/como-criar-aplicativos-sob-medida-e-gerar-tokens-para-minha-loja-nuvemshop" : page.equals("painel") ? "https://www.nuvemshop.com.br/login" : page.equals("gerenciar") ? "https://atendimento.nuvemshop.com.br/pt_BR/aplicativos/como-gerenciar-os-tokens-e-permissoes-de-aplicativos-sob-medida-na-nuvemshop" : "";
        if (url.isEmpty()) return; try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (android.content.ActivityNotFoundException e) { tell("notice", "Não encontrei um navegador."); }
    }
    /** Opens the page of Bling in the browser and waits for the answer that comes back to this tablet. */
    private void enter(Activity a, Company c) {
        net.execute(() -> { try (Login l = new Login()) { login = l; Bling b = bling(c.id); Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(b.loginUrl(l.state))); a.runOnUiThread(() -> { try { a.startActivity(i); } catch (android.content.ActivityNotFoundException e) { tell("notice", "Não encontrei um navegador."); } }); String code = l.await(5 * 60_000); if (code.isEmpty()) { if (!b.connected()) tell("notice", "A autorização não chegou. Tente de novo."); return; } b.enter(code); tell("notice", "Bling conectado. Lendo os pedidos."); } catch (Exception e) { tell("notice", e instanceof Net.Stop ? e.getMessage() : "Não consegui conectar ao Bling."); return; } finally { login = null; } showSafe(c.id); sync(c.id, "bling"); });
    }
    /** Way out when the browser does not come back by itself: the address of the last page, within 30 seconds. */
    private void paste(Activity a, Company c) { Login l = login; if (l == null) { tell("notice", "Toque primeiro em Autorizar."); return; } EditText e = new EditText(a); e.setHint("Cole aqui o endereço da última página"); new AlertDialog.Builder(a).setTitle("Terminar a autorização").setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Conectar", (d, w) -> { String code = l.code(e.getText().toString()); if (code.isEmpty()) { tell("notice", "Esse endereço não é o da autorização."); return; } new Thread(() -> { try { bling(c.id).enter(code); l.close(); tell("notice", "Bling conectado."); showSafe(c.id); sync(c.id, "bling"); } catch (Exception x) { tell("notice", x instanceof Net.Stop ? x.getMessage() : "Não consegui conectar ao Bling."); } }).start(); }).show(); }

    /* ---- reading ---- */
    void sync(String id, String system) { if (!system.matches("bling|nuvemshop|revenda")) return; net.execute(() -> { read(id, system); showSafe(id); }); }
    private String read(String id, String system) { running = id + system; try { String r = system.equals("revenda") ? Sync.revenda(z, id, Net.WEB, keys, LocalDate.now()) : Sync.run(z, id, system, Net.WEB, keys, Net.REAL, LocalDate.now()); prefs().edit().putString("last:" + id + ":" + system, r.replace("SEM_DADOS: ", "")).putLong("at:" + id + ":" + system, System.currentTimeMillis()).apply(); return r; } catch (InterruptedException e) { Thread.currentThread().interrupt(); return ""; } catch (Exception e) { ErrLog.add("empresas " + system, e); return ""; } finally { running = ""; } }
    /** The companies written for him in the private repository: created once, filling only what is empty. */
    private void ficha(String api, Map<String,String> h) throws Exception {
        Http.Response r = Http.request(api + "empresas/cadastro.json?ref=painel", h, null, 20000, 200_000); if (r.code != 200 || r.text().hashCode() == prefs().getInt("ficha", 0)) return;
        java.util.Set<String> done = new java.util.LinkedHashSet<>(prefs().getStringSet("fichas", new java.util.HashSet<>())); List<String> l; synchronized (z) { l = com.aiuniverse.nexus.core.business.Ficha.trazer(z.books, r.text(), done, LocalDate.now()); } if (l == null) return;
        prefs().edit().putInt("ficha", r.text().hashCode()).putStringSet("fichas", done).apply(); if (!l.isEmpty()) { tell("notice", "Empresas preenchidas: " + String.join(", ", l) + ". Confira em Empresas, DNA."); showSafe(""); }
    }
    /** What the cloud agents and the robot left in the private repository. */
    private volatile long lastRepo;
    private void repository() { try { String token = vault.get("github"); if (token.isEmpty()) return; Map<String,String> h = new HashMap<>(); h.put("Accept", "application/vnd.github.raw+json"); h.put("Authorization", "Bearer " + token); String api = "https://api.github.com/repos/" + Updater.REPO + "/contents/"; Http.Response r = Http.request(api + "dashboard.json?ref=painel", h, null, 20000, 180_000); if (r.code == 200) synchronized (z) { Intake.panel(z.books, r.text(), LocalDate.now()); } ficha(api, h); for (Company c : z.books.all()) { r = Http.request(api + "negocios/" + c.id + ".json?ref=painel", h, null, 30000, 6_000_000); if (r.code == 200 && r.text().hashCode() != prefs().getInt("robot:" + c.id, 0)) synchronized (z) { String s = Sync.unpack(z.books, r.text(), LocalDate.now()); if (!s.startsWith("SEM_DADOS")) prefs().edit().putInt("robot:" + c.id, r.text().hashCode()).putString("last:" + c.id + ":nuvemshop", s).apply(); } } } catch (Exception e) { /* offline: the last copy stays */ } }

    /* ---- once an hour, quickly: is there something to read, is it time to warn? ---- */
    void tick() { repository(); for (Company c : z.books.all()) for (String s : new String[]{"bling", "revenda", "nuvemshop"}) if ((s.equals("bling") ? bling(c.id).connected() : s.equals("revenda") ? revenda(c.id).connected() : store(c.id).connected()) && System.currentTimeMillis() - prefs().getLong("at:" + c.id + ":" + s, 0) > 6 * 3600_000L) read(c.id, s); List<Map<String,Object>> l = z.watch.run(LocalDateTime.now()); if (!l.isEmpty()) warn(l); try { AcaoLink.get(app).empresas(z); } catch (Throwable e) { ErrLog.add("ações", e); } }
    private void warn(List<Map<String,Object>> l) {
        if (MainActivity.resumed && screen != null) { tell("biz_alerts", new JSONArray(l)); return; } NotificationManager nm = app.getSystemService(NotificationManager.class); if (!nm.areNotificationsEnabled()) return; nm.createNotificationChannel(new NotificationChannel("empresas", "Alertas das empresas", NotificationManager.IMPORTANCE_DEFAULT)); int n = 0;
        for (Map<String,Object> m : l) { Intent i = new Intent(app, MainActivity.class).putExtra("biz", String.valueOf(m.get("empresa"))); PendingIntent open = PendingIntent.getActivity(app, JOB + n, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); String t = String.valueOf(m.get("texto")); Notification hidden = new Notification.Builder(app, "empresas").setSmallIcon(R.drawable.ic_nexus).setContentTitle("Aviso de empresa").build(); nm.notify("empresas", n++, new Notification.Builder(app, "empresas").setSmallIcon(R.drawable.ic_nexus).setContentTitle(String.valueOf(m.get("titulo"))).setContentText(t).setStyle(new Notification.BigTextStyle().bigText(t)).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(hidden).setContentIntent(open).setAutoCancel(true).build()); } }

    public static final class Job extends JobService {
        @Override public boolean onStartJob(JobParameters p) { Context c = getApplicationContext(); new Thread(() -> { try { BusinessLink b = get(c); b.net.execute(() -> { try { b.tick(); } catch (Throwable e) { ErrLog.add("empresas", e); } finally { jobFinished(p, false); } }); } catch (Throwable e) { ErrLog.add("empresas", e); jobFinished(p, false); } }).start(); return true; }
        @Override public boolean onStopJob(JobParameters p) { return false; }
    }
}
