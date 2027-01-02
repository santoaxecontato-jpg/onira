package com.aiuniverse.nexus;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Debug;
import android.os.PowerManager;
import android.os.StatFs;
import android.provider.Settings;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Sistema;
import com.aiuniverse.nexus.core.Aprende;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The tablet side of {@link Sistema}: real readings, the screen's own settings, OFOM's shortcuts and the store page. */
final class SystemLink implements Sistema.Port {
    private final Context app; private final AgentTools tools; SystemLink(Context c, AgentTools t) { app = c; tools = t; }

    /* ---- Settings: the screen describes them and the screen changes them, with the function of each button ---- */
    private static volatile List<Map<String,Object>> catalog = Collections.emptyList(); private static final Map<String,CompletableFuture<String>> ASKED = new java.util.concurrent.ConcurrentHashMap<>();
    static void catalog(String json) { List<Map<String,Object>> l = new ArrayList<>(); Map<String,Object> o = json.length() > 60_000 ? null : Json.object(json); if (o != null) for (Object x : Json.list(o.get("itens"))) l.add(Json.map(x)); if (!l.isEmpty()) catalog = l; }
    static void changed(String req, String value) { CompletableFuture<String> f = ASKED.remove(req); if (f != null) f.complete(value); }
    @Override public List<Map<String,Object>> settings() { return catalog; }
    @Override public String change(String id, String value) throws Exception {
        MainActivity a = MainActivity.live; if (a == null) return null; String req = UUID.randomUUID().toString(); CompletableFuture<String> f = new CompletableFuture<>(); ASKED.put(req, f);
        a.runOnUiThread(() -> { try { a.tell("sys_set", new JSONObject().put("req", req).put("id", id).put("value", value)); } catch (Exception ignored) {} });
        try { return f.get(5, TimeUnit.SECONDS); } catch (java.util.concurrent.TimeoutException e) { return null; } finally { ASKED.remove(req); }
    }

    /* ---- Health ---- */
    @Override public Map<String,Double> facts() {
        Map<String,Double> f = new HashMap<>();
        try { ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo(); app.getSystemService(ActivityManager.class).getMemoryInfo(m); f.put("ram_livre", m.availMem / 1048576d); f.put("ram_total", m.totalMem / 1048576d); f.put("ram_baixa", m.lowMemory ? 1d : 0d); } catch (Exception ignored) {}
        try { Debug.MemoryInfo m = new Debug.MemoryInfo(); Debug.getMemoryInfo(m); f.put("eu_mb", m.getTotalPss() / 1024d); } catch (Exception ignored) {}
        try { StatFs s = new StatFs(app.getFilesDir().getPath()); f.put("disco_livre", s.getAvailableBytes() / 1048576d); f.put("disco_total", s.getTotalBytes() / 1048576d); } catch (Exception ignored) {}
        try { Intent b = app.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); int t = b == null ? 0 : b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0); if (t > 0) f.put("temperatura", t / 10d); } catch (Exception ignored) {}
        try { PowerManager p = app.getSystemService(PowerManager.class); f.put("calor", (double) p.getCurrentThermalStatus()); f.put("economia", p.isPowerSaveMode() ? 1d : 0d); } catch (Exception ignored) {}
        try { android.net.ConnectivityManager c = app.getSystemService(android.net.ConnectivityManager.class); android.net.NetworkCapabilities n = c.getNetworkCapabilities(c.getActiveNetwork()); f.put("rede", n != null && n.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) ? 1d : 0d); } catch (Exception ignored) {}
        JSONArray first = Lat.values("primeira"); if (first.length() >= 3) f.put("primeira_ms", (double) Lat.values(first, 50)); return f;
    }
    @Override public List<String> risks() {
        List<String> r = new ArrayList<>(); PackageManager pm = app.getPackageManager();
        List<String> loose = new ArrayList<>(); for (Map.Entry<String,String> e : installed().entrySet()) try { ApplicationInfo i = pm.getApplicationInfo(e.getKey(), 0); if ((i.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue; String by = android.os.Build.VERSION.SDK_INT >= 30 ? pm.getInstallSourceInfo(e.getKey()).getInstallingPackageName() : null; if (!"com.android.vending".equals(by)) loose.add(e.getValue()); } catch (Exception ignored) {}
        if (!loose.isEmpty()) r.add((loose.size() == 1 ? "um aplicativo não veio da Play Store (" : loose.size() + " aplicativos não vieram da Play Store (") + String.join(", ", loose.subList(0, Math.min(6, loose.size()))) + "); se você não reconhece algum, investigue antes de usar");
        try { String on = Settings.Secure.getString(app.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES); List<String> who = new ArrayList<>(); if (on != null) for (String s : on.split(":")) { String p = s.split("/")[0]; if (!p.isEmpty() && !p.equals(app.getPackageName())) who.add(label(p)); } if (!who.isEmpty()) r.add("além de mim, também enxerga e toca na tela: " + String.join(", ", who)); } catch (Exception ignored) {}
        try { if (Settings.Global.getInt(app.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1) r.add("a depuração USB está ligada; desligue nas opções do desenvolvedor quando não estiver usando"); } catch (Exception ignored) {}
        try { java.time.LocalDate p = java.time.LocalDate.parse(android.os.Build.VERSION.SECURITY_PATCH); long months = java.time.temporal.ChronoUnit.MONTHS.between(p, java.time.LocalDate.now()); if (months >= 6) r.add("a última correção de segurança do Android é de " + months + " meses atrás; veja se há atualização do sistema"); } catch (Exception ignored) {}
        return r;
    }
    private String label(String p) { try { PackageManager m = app.getPackageManager(); return m.getApplicationInfo(p, 0).loadLabel(m).toString(); } catch (Exception e) { return p; } }
    @Override public Map<String,String> installed() { return tools.apps(); }

    /* ---- Store: only the official page counts ---- */
    @Override public Map<String,Object> store(String pkg) { try { Http.Response r = Http.page("https://play.google.com/store/apps/details?id=" + pkg + "&hl=pt_BR&gl=BR", 3_000_000); if (r.code != 200) return null; Map<String,Object> m = page(r.text()); if (m != null && Boolean.TRUE.equals(m.get("gratis"))) m.put("privacidade", safety(pkg)); return m; } catch (Exception e) { return null; } }
    private Map<String,Object> safety(String pkg) { try { Http.Response r = Http.page("https://play.google.com/store/apps/datasafety?id=" + pkg + "&hl=pt_BR&gl=BR", 3_000_000); return r.code == 200 ? Sistema.safety(r.text()) : null; } catch (Exception e) { return null; } }

    /* ---- One installed application, as the package manager describes it ---- */
    @Override public Map<String,Object> appInfo(String name) {
        Map<String,String> all = installed(); List<String> pkgs = new ArrayList<>(all.keySet()), names = new ArrayList<>(); for (String p : pkgs) names.add(all.get(p));
        int i = AgentLogic.matchApp(name, names); if (i < 0) return null; String pkg = pkgs.get(i); Map<String,Object> m = new LinkedHashMap<>(); if (Protegido.is(app, pkg)) { m.put("bloqueado", true); return m; }
        PackageManager pm = app.getPackageManager(); m.put("nome", names.get(i)); m.put("pacote", pkg); java.text.SimpleDateFormat day = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.forLanguageTag("pt-BR"));
        try {
            android.content.pm.PackageInfo p = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS); ApplicationInfo a = p.applicationInfo;
            m.put("versao", p.versionName == null ? "" : clean(p.versionName, 30)); m.put("alvo", a.targetSdkVersion); m.put("instalado", day.format(new java.util.Date(p.firstInstallTime))); m.put("atualizado", day.format(new java.util.Date(p.lastUpdateTime))); m.put("sistema", (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0);
            List<String> granted = new ArrayList<>(), asked = new ArrayList<>(); if (p.requestedPermissions != null) for (int k = 0; k < p.requestedPermissions.length; k++) { asked.add(p.requestedPermissions[k]); if (p.requestedPermissionsFlags != null && (p.requestedPermissionsFlags[k] & android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) granted.add(p.requestedPermissions[k]); }
            m.put("permissoes", granted); m.put("boot", asked.contains("android.permission.RECEIVE_BOOT_COMPLETED")); m.put("segundo_plano", asked.contains("android.permission.FOREGROUND_SERVICE"));
            long size = new java.io.File(a.sourceDir).length(); if (a.splitSourceDirs != null) for (String s : a.splitSourceDirs) size += new java.io.File(s).length(); if (size > 0) m.put("tamanho_mb", size / 1048576d);
        } catch (Exception ignored) {}
        try { if (android.os.Build.VERSION.SDK_INT >= 30) { String by = pm.getInstallSourceInfo(pkg).getInstallingPackageName(); m.put("origem", by == null ? "" : by); } } catch (Exception ignored) {}
        List<String> extras = new ArrayList<>(); if (enabled("enabled_accessibility_services", pkg)) extras.add("enxergar e tocar na tela (acessibilidade)"); if (enabled("enabled_notification_listeners", pkg)) extras.add("ler as notificações"); m.put("extras", extras);
        try { m.put("sem_economia", app.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(pkg)); } catch (Exception ignored) {}
        try { boolean may = Running.allowed(app); m.put("uso_acesso", may); if (may) { long now = System.currentTimeMillis(); android.app.usage.UsageStats u = app.getSystemService(android.app.usage.UsageStatsManager.class).queryAndAggregateUsageStats(now - 86_400_000L, now).get(pkg); m.put("uso_min", u == null ? 0d : u.getTotalTimeInForeground() / 60000d); } } catch (Exception ignored) {}
        return m;
    }
    private boolean enabled(String list, String pkg) { try { String on = Settings.Secure.getString(app.getContentResolver(), list); if (on != null) for (String s : on.split(":")) if (s.startsWith(pkg + "/")) return true; } catch (Exception ignored) {} return false; }
    private static final Pattern LD = Pattern.compile("<script[^>]*application/ld\\+json[^>]*>(.*?)</script>", Pattern.DOTALL);
    /** The page describes itself in a small standard block (schema.org). Without a price in it, the app is not called free. */
    static Map<String,Object> page(String html) {
        Matcher m = LD.matcher(html); while (m.find()) try { JSONObject o = new JSONObject(m.group(1).trim()); if (!o.has("name")) continue; Map<String,Object> f = new LinkedHashMap<>(); f.put("nome", clean(o.optString("name"), 60)); JSONObject a = o.optJSONObject("author"); f.put("autor", a == null ? "não informado" : clean(a.optString("name"), 60));
            JSONArray of = o.optJSONArray("offers"); JSONObject one = of == null ? o.optJSONObject("offers") : of.optJSONObject(0); String price = one == null ? "" : one.optString("price"); f.put("gratis", price.matches("0(?:[.,]0+)?")); JSONObject n = o.optJSONObject("aggregateRating"); double v = n == null ? 0 : n.optDouble("ratingValue", 0); if (v > 0) f.put("nota", v);
            f.put("anuncios", html.contains("Contém anúncios")); f.put("compras", html.contains("Compras no app")); f.put("descricao", about(html, o.optString("description"))); return f; } catch (Exception ignored) {} return null;
    }
    private static final Pattern ABOUT = Pattern.compile("data-g-id=\"description\"[^>]*>(.*?)</div>", Pattern.DOTALL);
    /** The long text of the page when it is there, otherwise the short one. Words only. */
    static String about(String html, String curta) {
        Matcher m = ABOUT.matcher(html); String t = m.find() ? m.group(1).replaceAll("(?i)<br\\s*/?>|</p>", "\n").replaceAll("<[^>]*>", " ") : "";
        t = t.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "'").replace("&nbsp;", " ").replace("&lt;", " ").replace("&gt;", " ").trim(); if (t.length() < 40) t = curta; return t.length() > 5000 ? t.substring(0, 5000) : t;
    }
    private static String clean(String s, int max) { s = s.replaceAll("[\\p{Cntrl}<>\"]", " ").replaceAll("\\s+", " ").trim(); return s.length() > max ? s.substring(0, max) : s; }
    /** Set by CoreDevice once the way of installing exists. */ volatile Aprende aprende;
    @Override public boolean installs() { return aprende != null; }
    @Override public String install(String pkg, String nome) throws Exception { return aprende == null ? null : aprende.instalarJa(pkg, nome); }
    @Override public boolean openStore(String pkg, String search) { String q = pkg.isEmpty() ? "search?q=" + Uri.encode(search) + "&c=apps" : "details?id=" + Uri.encode(pkg); try { app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://" + q)).setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { try { app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/" + (pkg.isEmpty() ? q : "apps/" + q))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception x) { return false; } } }

    @Override public String record(boolean on) throws Exception { return on ? Recorder.start(app) : Recorder.stop(); }

    /* ---- Shortcuts that OFOM herself makes. What another app or the launcher made is not hers to remove. ---- */
    private android.content.SharedPreferences cuts() { return app.getSharedPreferences("onira_atalhos", Context.MODE_PRIVATE); }
    @Override public String shortcut(String op, String name, String request) throws Exception {
        ShortcutManager sm = app.getSystemService(ShortcutManager.class); android.content.SharedPreferences p = cuts(); String k = AgentLogic.norm(name).trim();
        if (op.equals("listar")) { List<String> l = new ArrayList<>(); for (Object v : p.getAll().values()) try { JSONObject o = new JSONObject(String.valueOf(v)); l.add(o.optString("nome") + (o.optBoolean("ligado") ? "" : " (desligado)") + ", que pede \"" + o.optString("pedido") + "\""); } catch (Exception ignored) {} return l.isEmpty() ? "Eu não criei nenhum atalho. Os que estão na tela inicial são do sistema ou de outros aplicativos; esses, só você remove, segurando o ícone." : "Atalhos que eu criei: " + String.join("; ", l) + "."; }
        if (op.equals("criar")) {
            if (k.isEmpty() || p.contains(k)) return "SEM_DADOS: Já existe um atalho com esse nome."; String token = UUID.randomUUID().toString(); JSONObject o = new JSONObject().put("nome", name.trim()).put("pedido", request.trim()).put("ligado", true).put("token", token);
            ShortcutInfo s = new ShortcutInfo.Builder(app, "oni-" + k).setShortLabel(name.trim()).setIcon(Icon.createWithResource(app, R.drawable.ic_nexus)).setIntent(new Intent(Intent.ACTION_VIEW, null, app, MainActivity.class).putExtra("atalho", k).putExtra("token", token)).build(); p.edit().putString(k, o.toString()).apply();
            if (sm.getDynamicShortcuts().size() < sm.getMaxShortcutCountPerActivity()) sm.addDynamicShortcuts(Collections.singletonList(s)); boolean pin = false; try { pin = sm.isRequestPinShortcutSupported() && sm.requestPinShortcut(s, null); } catch (IllegalStateException ignored) {}
            return "Criei o atalho " + name.trim() + ". " + (pin ? "Confirme na janela do Android para ele ir à tela inicial." : "Ele aparece ao segurar o ícone da OFOM."); }
        String raw = p.getString(k, null); if (raw == null) return "SEM_DADOS: Esse atalho não fui eu que criei, então o Android não me deixa desligar. Se está na tela inicial, segure o ícone e arraste para Remover; se está no painel que desce do topo, toque no lápis e arraste para fora."; JSONObject o = new JSONObject(raw).put("ligado", false); p.edit().putString(k, o.toString()).apply(); List<String> id = Collections.singletonList("oni-" + k); sm.removeDynamicShortcuts(id); sm.disableShortcuts(id, "Você desligou este atalho.");
        boolean still = false; for (ShortcutInfo s : sm.getDynamicShortcuts()) still |= s.getId().equals("oni-" + k); return still ? "SEM_DADOS: O Android manteve o atalho." : "Desliguei o atalho " + o.optString("nome") + " e conferi. Se o ícone ainda estiver na tela inicial, ele não faz mais nada: segure e arraste para Remover."; }
    /** The request behind a touched shortcut, or null. Only an icon made here carries the right token, so other apps cannot send orders this way. */
    static String touched(Context c, Intent i) { String k = i == null ? null : i.getStringExtra("atalho"); if (k == null) return null; try { JSONObject o = new JSONObject(c.getSharedPreferences("onira_atalhos", Context.MODE_PRIVATE).getString(k, "{}")); return o.optBoolean("ligado") && o.optString("token").length() > 20 && o.optString("token").equals(i.getStringExtra("token")) ? o.optString("pedido") : null; } catch (Exception e) { return null; } }
}
