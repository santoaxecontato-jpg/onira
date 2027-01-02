package com.aiuniverse.nexus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import com.aiuniverse.nexus.core.Aprende;
import com.aiuniverse.nexus.core.Operador;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/** The tablet side of {@link Aprende}: the official store, its Instalar button, handing a text over and the eyes and hands inside an application. */
final class AppsLink implements Aprende.Port {
    static final String LOJA = "com.android.vending";
    private final Context app; private final AgentTools tools; private final AgentTools.Host host; /** The list of applications changed. */ Runnable mudou = () -> {};
    AppsLink(Context c, AgentTools t, AgentTools.Host h) { app = c; tools = t; host = h; }

    @Override public Map<String,String> instalados() { return tools.apps(); }
    @Override public boolean sistema(String p) { try { ApplicationInfo i = app.getPackageManager().getApplicationInfo(p, 0); return (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0; } catch (PackageManager.NameNotFoundException e) { return true; } }
    @Override public boolean bloqueado(String p, String n) { return Protegido.is(app, p) || AgentLogic.blocked(p, n); }
    /** The device test answers for the store here. */ static volatile java.util.function.Function<String,Map<String,Object>> paginaTeste; static volatile String lojaTeste = "";
    @Override public Map<String,Object> pagina(String p) {
        if (paginaTeste != null) return paginaTeste.apply(p); if (!p.matches("[A-Za-z]\\w*(?:\\.\\w+){1,12}")) return null;
        try { Http.Response r = Http.page("https://play.google.com/store/apps/details?id=" + p + "&hl=pt_BR&gl=BR", 3_000_000); return r.code == 200 ? SystemLink.page(r.text()) : null; } catch (Exception e) { return null; }
    }
    private static final Pattern ID = Pattern.compile("/store/apps/details\\?id=([A-Za-z]\\w*(?:\\.\\w+)+)");
    static List<String> ids(String html) { LinkedHashSet<String> s = new LinkedHashSet<>(); Matcher m = ID.matcher(html); while (m.find() && s.size() < 10) s.add(m.group(1)); return new ArrayList<>(s); }
    @Override public List<String> procurar(String q) {
        try { Http.Response r = Http.page("https://play.google.com/store/search?q=" + Uri.encode(q) + "&c=apps&hl=pt_BR&gl=BR", 4_000_000); return r.code == 200 ? ids(r.text()) : Collections.emptyList(); } catch (Exception e) { return Collections.emptyList(); }
    }
    private boolean start(Intent i) { try { app.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { return false; } }
    @Override public boolean abrirBusca(String q) { String s = "search?q=" + Uri.encode(q) + "&c=apps"; return start(new Intent(Intent.ACTION_VIEW, Uri.parse("market://" + s)).setPackage(LOJA)) || start(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/" + s))); }
    private boolean tem(String p) { try { app.getPackageManager().getApplicationInfo(p, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; } }

    /** The person already said yes to this very application. Only the exact word Instalar is touched, only on the store's page that names it: never a price. */
    @Override public String instalar(String p, String nome) throws Exception {
        String loja = lojaTeste.isEmpty() ? LOJA : lojaTeste; ScreenService s = ScreenService.get();
        if (lojaTeste.isEmpty() ? !start(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + Uri.encode(p))).setPackage(loja)) : !abrir(lojaTeste)) return "a Play Store não abriu.";
        host.ui("agent_step", s == null ? "Toque em Instalar na Play Store" : "Instalando o " + nome); boolean tocou = false; String vi = ""; long t0 = System.currentTimeMillis();
        try {
            while (System.currentTimeMillis() - t0 < 140_000) {
                Thread.sleep(600); if (tem(p)) { mudou.run(); host.ui("apps_changed", ""); return ""; } if (s == null) continue;
                String now = AgentTools.clear(s, s.read()); if (!Operador.pacote(now).equals(loja)) continue; vi = now; boolean pagina = AgentLogic.norm(now).contains(AgentLogic.norm(nome));
                if (!tocou) { int b = pagina ? AgentLogic.find(now, "botão", "(instalar|install)") : -1; if (b > 0) { try { tocou = s.tap(b, false); } catch (IllegalStateException e) { continue; } if (tocou) host.ui("agent_step", "Baixando o " + nome); } else if (System.currentTimeMillis() - t0 > 25_000) break; continue; }
                // "Complete a configuração da conta" offers a card: it is always skipped.
                int no = AgentLogic.find(now, "botão", "(pular|skip|agora não|not now|não, obrigado|no thanks)"); if (no > 0) try { s.tap(no, false); } catch (IllegalStateException ignored) {}
            }
        } finally { if (!Thread.currentThread().isInterrupted()) casa(); }
        if (tocou) return "baixando"; if (s == null) return "sem \"Controlar a tela\" ligado eu não toco em Instalar. Abri a página dele; toque em Instalar que eu percebo quando terminar.";
        return AgentLogic.norm(vi).matches("(?s).*(?:fazer login|sign in|escolha uma conta|adicionar conta).*") ? "a Play Store está pedindo para entrar na conta Google. Essa parte é com você." : vi.isEmpty() ? "a página da Play Store não apareceu." : "a página abriu, mas sem o botão Instalar. O aplicativo pode não servir neste tablet.";
    }
    @Override public boolean abrir(String p) { Intent go = app.getPackageManager().getLaunchIntentForPackage(p); if (go == null) return false; AgentTools.openedAt = android.os.SystemClock.uptimeMillis(); return start(go); }
    @Override public boolean reabrir(String p) { Intent go = app.getPackageManager().getLaunchIntentForPackage(p); if (go == null) return false; AgentTools.openedAt = android.os.SystemClock.uptimeMillis(); return start(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); }
    @Override public boolean entregar(String p, String texto) {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto); List<ResolveInfo> l = app.getPackageManager().queryIntentActivities(new Intent(i).setPackage(p), 0);
        for (ResolveInfo r : l) if (r.activityInfo != null && r.activityInfo.exported) { AgentTools.openedAt = android.os.SystemClock.uptimeMillis(); return start(i.setClassName(p, r.activityInfo.name)); } return false;
    }
    @Override public List<String> recentes() {
        PackageManager pm = app.getPackageManager(); java.util.Map<String,Long> at = new java.util.HashMap<>(); for (String p : instalados().keySet()) if (!sistema(p)) try { at.put(p, pm.getPackageInfo(p, 0).firstInstallTime); } catch (PackageManager.NameNotFoundException ignored) {}
        List<String> l = new ArrayList<>(at.keySet()); l.sort((a, b) -> Long.compare(at.get(b), at.get(a))); return l;
    }
    private android.media.session.MediaController player(String p) { try { for (android.media.session.MediaController c : app.getSystemService(android.media.session.MediaSessionManager.class).getActiveSessions(new android.content.ComponentName(app, Avisos.class))) if (p.equals(c.getPackageName())) return c; } catch (SecurityException ignored) {} return null; }
    @Override public boolean tocando(String p) { android.media.session.MediaController c = player(p); if (c != null) { android.media.session.PlaybackState s = c.getPlaybackState(); return s != null && s.getState() == android.media.session.PlaybackState.STATE_PLAYING; } return false; }
    @Override public void tocar(String p) {
        android.media.session.MediaController c = player(p); if (c != null) { c.getTransportControls().play(); return; }
        // Official way of asking a player that is not awake yet: "play anything".
        Intent any = new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*").putExtra(android.app.SearchManager.QUERY, "").setPackage(p); if (start(any)) return;
        android.media.AudioManager a = app.getSystemService(android.media.AudioManager.class); for (int k : new int[]{android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP}) a.dispatchMediaKeyEvent(new android.view.KeyEvent(k, android.view.KeyEvent.KEYCODE_MEDIA_PLAY));
    }
    @Override public void ajustesTela() { start(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
    /** Claude on the paired PC first; without him, one of the free AIs. Only the name of the task goes out. */
    @Override public String ensinar(String pergunta) throws Exception {
        com.aiuniverse.nexus.core.SoBase.exigir("professor"); AgentEngine e = AgentEngine.get(app);
        if (ClaudeMode.bridge(app) != null) try { ClaudeMode m = new ClaudeMode(ClaudeMode.bridge(app), new ClaudeMode.Hands() { public String run(String t, JSONObject a) { return "Sem ferramentas nesta tarefa. Responda só com os passos."; } public boolean confirm(String t) { return false; } public void step(String t) {} public void partial(String t) {} public String free(String t) { return ""; } }); String r = m.talk("", false, "", pergunta, "Responda só com os passos pedidos."); if (r != null && !com.aiuniverse.nexus.core.Passos.ler(r).isEmpty()) return r; } catch (ClaudeMode.Off x) { /* the PC is off */ } catch (InterruptedException x) { throw x; } catch (Exception x) { ErrLog.add("professor", x); }
        AiRouter.Reply r = e.llm.chat(new org.json.JSONArray().put(new JSONObject().put("role", "user").put("content", pergunta)), "profunda"); return r.text == null ? "" : r.text.replaceAll("(?s)<think>.*?</think>", "");
    }
    @Override public void casa() throws InterruptedException { if (MainActivity.resumed) return; start(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); for (int i = 0; i < 40 && !MainActivity.resumed; i++) Thread.sleep(100); }
    @Override public void guardar(String t) { try { host.ui("agent_memory", new JSONObject().put("title", "Anotação").put("text", t)); } catch (org.json.JSONException ignored) {} }

    @Override public Operador.Tela tela(String pkg) {
        if (ScreenService.get() == null) return null;
        return new Operador.Tela() {
            private ScreenService s() { ScreenService s = ScreenService.get(); if (s == null) throw new IllegalStateException("o controle de tela foi desligado"); return s; }
            private boolean aqui() { return pkg.equals(s().currentPackage()); }
            public String ler() throws Exception { return AgentTools.clear(s(), s().read()); }
            public boolean tocar(int id) throws Exception { try { return aqui() && tools.tapTask(id, pkg); } catch (IllegalStateException e) { return false; } }
            public boolean digitar(int id, String t) throws Exception { try { return aqui() && s().type(id, t, false); } catch (IllegalStateException e) { return false; } }
            public boolean procurar(int id, String t) throws Exception { try { return aqui() && s().type(id, t, true); } catch (IllegalStateException e) { return false; } }
            public boolean centro() { return aqui() && s().center(); }
            public boolean rolar() { return aqui() && s().scroll(true); }
            public boolean voltar() { return aqui() && s().key("voltar"); }
            public void espera(long ms) throws InterruptedException { Thread.sleep(ms); }
            public void diga(String t) { host.ui("agent_step", t); }
        };
    }

    /* ---- Applications that arrive by any way: noticed, studied and told in the chat ---- */
    private Aprende quem; private volatile long olhou; private final java.util.concurrent.ExecutorService fundo = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "apps"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t; });
    private void nomes() { List<String> l = new ArrayList<>(); java.util.Set<String> c = Vocab.get(app).common(); for (String p : recentes()) { String n = instalados().get(p).split("\\s*[:|(–—]\\s*|\\s+-\\s+", 2)[0].trim(); if (n.length() >= 3 && n.length() <= 24 && !c.contains(AgentLogic.norm(n)) && !bloqueado(p, n) && l.size() < 20) l.add(n); } Vocab.APPS = l; }
    void acompanhar(Aprende a) {
        quem = a; IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED); f.addDataScheme("package");
        // A broadcast of Android itself: nothing outside the system can send it.
        app.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { if (i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return; mudou.run(); fundo.execute(() -> { try { nomes(); Thread.sleep(4000); ver(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }); } }, f);
        olhar();
    }
    /** Called when the screen comes back: what was installed meanwhile, then a few that were never studied. */
    void olhar() { long now = System.currentTimeMillis(); if (now - olhou < 60_000) return; olhou = now; fundo.execute(() -> { try { nomes(); Thread.sleep(6000); ver(); for (String p : quem.faltam(4)) { quem.estudar(p, null); Thread.sleep(2500); } } catch (InterruptedException e) { Thread.currentThread().interrupt(); } catch (RuntimeException e) { ErrLog.add("estudo dos aplicativos", e); } }); }
    private void ver() {
        List<String> l = quem.novos(); if (l.isEmpty()) return; host.ui("apps_changed", "");
        for (String p : l.subList(0, Math.min(3, l.size()))) try { String r = quem.estudar(p, null), n = instalados().get(p); host.ui("tarefa_aviso", new JSONObject().put("voz", false).put("text", "Vi que o " + n + " foi instalado e estudei o que ele faz. " + r)); } catch (Exception e) { ErrLog.add("aplicativo novo", e); }
    }
}
