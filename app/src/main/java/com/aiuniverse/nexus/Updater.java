package com.aiuniverse.nexus;

import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Installs releases published in this project's own repository: published SHA-256, then our signature, then Android, which rejects any APK with another one. */
final class Updater {
    static final String REPO = "santoaxecontato-jpg/nexus-android";
    private static final int JOB = 1207;
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    static volatile Intent pendingScreen;
    private Updater() {}

    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(JOB) == null) js.schedule(new JobInfo.Builder(JOB, new ComponentName(c, Job.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(4 * 3600_000L).build());
    }
    static long current(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); } catch (Exception e) { return 0; } }
    static String name(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return ""; } }
    private static File apk(Context c) { return new File(c.getCacheDir(), "nexus-update.apk"); }
    private static long ready(Context c) {
        File f = apk(c); if (!f.isFile()) return 0;
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (p == null || !c.getPackageName().equals(p.packageName) || p.getLongVersionCode() <= current(c)) return 0;
        String no = com.aiuniverse.nexus.core.Pacote.signature(mine(c), signers(p.signingInfo, true)); if (!no.isEmpty()) { ErrLog.add("atualização", no); f.delete(); return 0; }
        return p.getLongVersionCode();
    }
    private static Set<String> mine(Context c) { try { return signers(c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES).signingInfo, false); } catch (Exception e) { return new HashSet<>(); } }
    /** @param past with the earlier keys the file declares, so a change of key by its owner still counts as ours */
    private static Set<String> signers(SigningInfo s, boolean past) {
        Set<String> r = new HashSet<>(); if (s == null) return r; if (s.getApkContentsSigners() != null) for (Signature x : s.getApkContentsSigners()) r.add(x.toCharsString());
        if (past && !s.hasMultipleSigners() && s.getSigningCertificateHistory() != null) for (Signature x : s.getSigningCertificateHistory()) r.add(x.toCharsString()); return r;
    }
    private static void tell(Context c, String state, String text) {
        try { AgentEngine.get(c).ui("update", new JSONObject().put("state", state).put("text", text)); } catch (Exception ignored) {}
    }
    static void check(Context c, boolean asked, Runnable after) {
        WORK.execute(() -> {
            try {
                // An update that is waiting to be installed does not stop the search: a newer one may have been published since.
                long waiting = ready(c);
                String token = AgentEngine.get(c).vault().get("github");
                Map<String,String> h = new HashMap<>(); h.put("Accept", "application/vnd.github+json"); if (!token.isEmpty()) h.put("Authorization", "Bearer " + token);
                String api = "https://api.github.com/repos/" + REPO; long code; String tag; JSONObject asset = null;
                Map<String,String> raw = new HashMap<>(h); raw.put("Accept", "application/vnd.github.raw+json");
                // Builds signed outside GitHub are kept in the "versoes" branch: versao.json + NEXUS.apk.
                Http.Response v = Http.request(api + "/contents/versao.json?ref=versoes", raw, null, 20000, 20_000);
                if (v.code == 200) {
                    JSONObject o = new JSONObject(v.text()); code = o.getLong("code"); tag = o.optString("name", String.valueOf(code));
                    asset = new JSONObject().put("url", api + "/contents/NEXUS.apk?ref=versoes").put("accept", "application/vnd.github.raw+json").put("digest", "sha256:" + o.getString("sha256").toLowerCase(Locale.ROOT));
                } else {
                    Http.Response r = Http.request(api + "/releases/latest", h, null, 20000, 1_000_000);
                    if (r.code != 200 && waiting > 0) { tell(c, "ready", "Nova versão pronta para instalar."); return; }
                    if (r.code == 401 || r.code == 403 || r.code == 404) { tell(c, "blocked", token.isEmpty() ? "Falta a chave de leitura do GitHub para receber atualizações." : "O GitHub não liberou as atualizações com esta chave."); return; }
                    if (r.code != 200) throw new IllegalStateException("GitHub respondeu " + r.code);
                    JSONObject rel = new JSONObject(r.text()); tag = rel.optString("tag_name"); code = Long.parseLong(tag.substring(tag.lastIndexOf('.') + 1));
                    JSONArray a = rel.getJSONArray("assets"); for (int i = 0; i < a.length(); i++) if ("NEXUS.apk".equals(a.getJSONObject(i).optString("name"))) asset = a.getJSONObject(i);
                }
                if (com.aiuniverse.nexus.core.Pacote.baixar(current(c), waiting, code)) {
                    if (asset == null) throw new IllegalStateException("versão publicada sem APK");
                    tell(c, "downloading", "Baixando a versão " + tag + "…"); download(asset, token, apk(c));
                    if (ready(c) != code) { apk(c).delete(); throw new IllegalStateException("arquivo da versão não confere"); }
                } else if (waiting == 0) { tell(c, "current", "Você está na versão mais recente (" + name(c) + ")."); return; }
                tell(c, "ready", "Nova versão pronta para instalar.");
            } catch (Exception e) { if (ready(c) > 0) tell(c, "ready", "Nova versão pronta para instalar."); else if (asked) tell(c, "error", "Não consegui atualizar: " + AiRouter.safe(e)); }
            finally { if (after != null) after.run(); }
        });
    }
    private static void download(JSONObject asset, String token, File to) throws Exception {
        // Under another name until it is whole and checked: a download cut in the middle is never offered.
        String url = asset.getString("url"); boolean own = true; File part = new File(to.getPath() + ".parte");
        for (int hop = 0; hop < 5; hop++) {
            HttpURLConnection c = Http.open(url); c.setConnectTimeout(10000); c.setReadTimeout(60000); c.setRequestProperty("Accept", asset.optString("accept", "application/octet-stream"));
            if (own && !token.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + token);
            try {
                int code = c.getResponseCode(); if (code >= 300 && code < 400) { url = c.getHeaderField("Location"); own = false; continue; }
                if (code != 200) throw new IllegalStateException("download respondeu " + code);
                MessageDigest d = MessageDigest.getInstance("SHA-256"); long total = 0;
                try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) { byte[] b = new byte[65536]; int n; while ((n = in.read(b)) != -1) { total += n; if (total > 200_000_000L) throw new IllegalStateException("arquivo grande demais"); d.update(b, 0, n); out.write(b, 0, n); } }
                StringBuilder hex = new StringBuilder("sha256:"); for (byte x : d.digest()) hex.append(String.format(Locale.ROOT, "%02x", x & 255));
                String no = com.aiuniverse.nexus.core.Pacote.digest(asset.isNull("digest") ? "" : asset.optString("digest"), hex.toString()); if (!no.isEmpty()) throw new IllegalStateException(no);
                if (!part.renameTo(to)) throw new IllegalStateException("não consegui guardar o arquivo"); return;
            } finally { c.disconnect(); part.delete(); }
        }
        throw new IllegalStateException("redirecionamentos demais");
    }
    /** Unattended only while the agent is idle and NEXUS is not on screen. */
    static void installIfIdle(Context c) { if (!MainActivity.resumed && !AgentEngine.get(c).isBusy()) WORK.execute(() -> { if (ready(c) > 0 && !MainActivity.resumed && c.getPackageManager().canRequestPackageInstalls()) install(c); }); }
    static void installNow(Context c) { WORK.execute(() -> { if (ready(c) > 0) install(c); else tell(c, "error", "Nenhuma versão pronta."); }); }
    private static void install(Context c) {
        try {
            PackageInstaller pi = c.getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(c.getPackageName()); if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            int id = pi.createSession(p); File f = apk(c);
            try (PackageInstaller.Session s = pi.openSession(id)) {
                try (InputStream in = new FileInputStream(f); OutputStream out = s.openWrite("nexus", 0, f.length())) { byte[] b = new byte[65536]; int n; while ((n = in.read(b)) != -1) out.write(b, 0, n); s.fsync(out); }
                int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Result.class), flags).getIntentSender());
            }
        } catch (Exception e) { tell(c, "error", "Instalação não concluída: " + AiRouter.safe(e)); }
    }
    public static final class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT); if (ask == null) return; ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (MainActivity.resumed) try { c.startActivity(ask); } catch (Exception ignored) {} else pendingScreen = ask;
            } else if (st == PackageInstaller.STATUS_SUCCESS) apk(c).delete();
            else { apk(c).delete(); tell(c, "error", "O Android recusou a atualização: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)); }
        }
    }
    public static final class Job extends JobService {
        @Override public boolean onStartJob(JobParameters p) { Context c = getApplicationContext(); check(c, false, () -> { installIfIdle(c); jobFinished(p, false); }); return true; }
        @Override public boolean onStopJob(JobParameters p) { return false; }
    }
}
