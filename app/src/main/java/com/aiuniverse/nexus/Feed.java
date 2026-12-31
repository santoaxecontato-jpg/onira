package com.aiuniverse.nexus;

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
import com.aiuniverse.nexus.core.Briefing;
import com.aiuniverse.nexus.core.Json;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Reads the panel file that the cloud agent writes to the private repository, and announces what is new. */
final class Feed {
    private static final int JOB = 1208;
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private Feed() {}

    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(JOB) == null) js.schedule(new JobInfo.Builder(JOB, new ComponentName(c, Job.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15 * 60_000L).setPersisted(true).build());
    }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("nexus_feed", Context.MODE_PRIVATE); }
    static JSONObject cached(Context c) {
        try { String s = prefs(c).getString("last", ""); return s.isEmpty() ? null : wrap(new JSONObject(s)); } catch (Exception e) { return null; }
    }
    /** The panel as plain sentences, so the agent can answer and read the messages aloud. */
    static String speakable(Context c) {
        JSONObject w = cached(c); JSONObject s = w == null ? null : w.optJSONObject("snapshot");
        StringBuilder b = new StringBuilder();
        if (s == null) b.append("O painel ainda não recebeu dados dos agentes. ");
        else {
            b.append("Painel atualizado em ").append(s.optString("updated_at")).append(". ");
            JSONObject m = s.optJSONObject("metrics"); if (m == null) m = new JSONObject();
            if (m.has("sales_today")) b.append("Vendas atribuídas aos anúncios hoje: R$ ").append(String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.2f", m.optDouble("sales_today"))).append(". ");
            if (m.has("orders_7d")) b.append("Pedidos em 7 dias: ").append(m.optInt("orders_7d")).append(". ");
            if (m.has("important_emails")) b.append("E-mails importantes: ").append(m.optInt("important_emails")).append(". ");
            JSONArray camp = s.optJSONArray("campaigns");
            for (int i = 0; camp != null && i < camp.length() && i < 4; i++) { JSONObject k = camp.optJSONObject(i); if (k == null) continue;
                b.append("Campanha ").append(k.optString("name")).append(": gasto R$ ").append(k.optDouble("spend", 0)).append(k.has("roas") ? ", ROAS " + k.optDouble("roas") : "").append(". "); }
            JSONArray n = s.optJSONArray("notifications");
            if (n == null || n.length() == 0) b.append(Briefing.silence(s.optString("avisos")));
            else { b.append(n.length() == 1 ? "Um recado: " : n.length() + " recados: ");
                for (int i = 0; i < n.length() && i < 10; i++) { JSONObject x = n.optJSONObject(i); if (x == null) continue;
                    b.append(x.optString("source")).append(", ").append(x.optString("title")).append(". ").append(x.optString("text")).append(" "); } }
            for (String k : new String[]{"actions","emails","posts"}) { JSONArray a = s.optJSONArray(k);
                for (int i = 0; a != null && i < a.length() && i < 4; i++) { JSONObject x = a.optJSONObject(i); if (x != null) b.append(x.optString("title")).append(": ").append(x.optString("text")).append(". "); } }
        }
        JSONArray it = Sched.list(c); int on = 0; for (int i = 0; i < it.length(); i++) if (it.optJSONObject(i) != null && it.optJSONObject(i).optBoolean("enabled", true)) on++;
        if (on > 0) b.append(on == 1 ? "Há uma ação agendada ativa." : "Há " + on + " ações agendadas ativas.");
        String t = b.toString().replaceAll("\\s+", " ").trim(); return t.length() > 3500 ? t.substring(0, 3500) : t;
    }
    /** Asks the repository for the newest files and waits a little; without internet the last good copy answers. */
    private static void fresh(Context c) { check(c, x -> { MainActivity.Feedback f = MainActivity.onFeed; if (f != null) f.got(x); }); try { WORK.submit(() -> {}).get(8, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } catch (Exception ignored) {} }
    private static Map<String,Object> stored(Context c, String key) { return Json.object(prefs(c).getString(key, "")); }
    static String report(Context c) { fresh(c); return Briefing.report(stored(c, "last")); }
    static String tips(Context c, String about) { fresh(c); int turn = prefs(c).getInt("tips_turn:" + about, 0); prefs(c).edit().putInt("tips_turn:" + about, turn + 1).apply(); return Briefing.tips(stored(c, "tips"), stored(c, "last"), about, turn); }
    private static JSONObject wrap(JSONObject snapshot) throws Exception { return new JSONObject().put("ok", true).put("snapshot", snapshot); }
    /** Accepts contract version 1 only and guarantees the lists the screen iterates over. */
    static JSONObject clean(String text) throws Exception {
        JSONObject o = new JSONObject(text);
        if (o.optInt("version") != 1 || o.optString("updated_at").isEmpty()) throw new IllegalArgumentException("painel em formato desconhecido");
        for (String k : new String[]{"notifications","campaigns","sales","visits","calendar","emails","instagram","costs","posts","actions"}) if (o.optJSONArray(k) == null) o.put(k, new JSONArray());
        if (o.optJSONObject("metrics") == null) o.put("metrics", new JSONObject());
        return o;
    }
    static void check(Context c, Consumer<JSONObject> after) {
        WORK.execute(() -> {
            try {
                String token = AgentEngine.get(c).vault().get("github"); if (token.isEmpty()) return; // as missões do PC seguem no ciclo, abaixo
                Map<String,String> h = new HashMap<>(); h.put("Accept", "application/vnd.github.raw+json"); h.put("Authorization", "Bearer " + token);
                String api = "https://api.github.com/repos/" + Updater.REPO + "/contents/";
                Http.Response r = Http.request(api + "dashboard.json?ref=painel", h, null, 20000, 180_000);
                String old = prefs(c).getString("last", ""); JSONObject s = clean(r.code == 200 ? r.text() : old.isEmpty() ? "{\"version\":1,\"updated_at\":\"—\"}" : old); // a panel that did not come never erases the last good one
                // The analysis of the companies, written by Claude outside the tablet. Kept as it is; an unreadable file never replaces a good one.
                try { Http.Response t = Http.request(api + "dicas.json?ref=painel", h, null, 20000, 60_000); Map<String,Object> m = t.code == 200 ? Json.object(t.text()) : null; if (m != null && Json.num(m.get("version")) == 1 && !Json.list(m.get("empresas")).isEmpty()) prefs(c).edit().putString("tips", t.text()).apply(); } catch (Exception ignored) {}
                // Each scheduled agent keeps its own file in novidades/, so they never overwrite one another.
                Map<String,String> list = new HashMap<>(h); list.put("Accept", "application/vnd.github+json");
                Http.Response d = Http.request(api + "novidades?ref=painel", list, null, 20000, 200_000);
                JSONArray merged = new JSONArray(); Set<String> ids = new LinkedHashSet<>(), deAgentes = new LinkedHashSet<>(); int found = 0; boolean missing = d.code != 200 && d.code != 404;
                if (d.code == 200) {
                    JSONArray files = new JSONArray(d.text());
                    for (int i = 0; i < files.length() && i < 25; i++) {
                        JSONObject f = files.getJSONObject(i); if (!f.optString("name").endsWith(".json")) continue;
                        Http.Response x = Http.request(api + f.getString("path") + "?ref=painel", h, null, 20000, 60_000); if (x.code != 200) { missing = true; continue; }
                        try { JSONObject o = new JSONObject(x.text()); JSONArray n = o.optJSONArray("notifications"); found++;
                            // Who asks is the name of the file; a request for a decision gets its own card, never one read from the text.
                            String file = f.getString("name"), agent = file.substring(0, file.length() - 5); Set<String> asks = new LinkedHashSet<>();
                            try { asks = AcaoLink.get(c).pedidos(file, x.text()); } catch (Throwable e) { ErrLog.add("respostas", e); }
                            for (int k = 0; n != null && k < n.length() && k < 10; k++) { JSONObject e = n.optJSONObject(k); if (e == null || e.optString("id").isEmpty() || !ids.add(agent + "\n" + e.optString("id"))) continue;
                                deAgentes.add(e.optString("id")); e.remove("recado"); if (asks.contains(agent + "/" + e.optString("id"))) e.put("recado", agent + "/" + e.optString("id"));
                                if (e.optString("source").isEmpty()) e.put("source", o.optString("agente", "Agente")); e.put("canal", "agente"); merged.put(e); } } catch (Exception e) { missing = true; }
                    }
                }
                JSONArray base = s.getJSONArray("notifications");
                for (int k = 0; k < base.length(); k++) { JSONObject e = base.optJSONObject(k); if (e == null) continue; e.remove("recado"); if (!deAgentes.contains(e.optString("id")) && ids.add(e.optString("id"))) merged.put(e); }
                if (r.code != 200 && found == 0) return;
                s.put("notifications", merged).put("avisos", missing ? "erro" : found > 0 ? "ok" : "ausente");
                prefs(c).edit().putString("last", s.toString()).apply();
                announce(c, s.getJSONArray("notifications"), missing);
                if (after != null) after.accept(wrap(s));
                try { AcaoLink.get(c).painel(s.toString()); } catch (Throwable e) { ErrLog.add("ações", e); }
            } catch (Exception ignored) {
                // Offline or unreadable: keep the last good panel.
            } finally {
                // Answers to the agents and their receipts, in the same round that reads the panel. With the screen open it
                // runs after the panel was handed over; for the background job, before the job is released.
                if (after == null) { respond(c); synchronized (Feed.class) { Feed.class.notifyAll(); } } else ciclo(c);
            }
        });
    }
    /** Delivers what was decided, on the same single thread that reads the files. */
    static void ciclo(Context c) { WORK.execute(() -> respond(c)); }
    private static void respond(Context c) { try { AcaoLink.get(c).ciclo(); } catch (Throwable e) { ErrLog.add("respostas", e); } }
    private static void announce(Context c, JSONArray list, boolean missing) throws Exception {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (!nm.areNotificationsEnabled()) return;
        Set<String> seen = new LinkedHashSet<>(prefs(c).getStringSet("notified", new LinkedHashSet<>())), now = new LinkedHashSet<>();
        int fresh = 0; String title = "";
        for (int i = 0; i < list.length(); i++) {
            JSONObject n = list.optJSONObject(i); if (n == null || n.optString("id").isEmpty()) continue;
            now.add(n.optString("id"));
            if (!seen.contains(n.optString("id"))) { if (fresh == 0) title = n.optString("title"); fresh++; }
        }
        prefs(c).edit().putStringSet("notified", com.aiuniverse.nexus.core.Novidades.avisadas(seen, now, missing)).apply();
        if (fresh == 0 || MainActivity.resumed) return; // on screen OFOM already shows it
        nm.createNotificationChannel(new NotificationChannel("novidades", "Novidades do painel", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(JOB, new Notification.Builder(c, "novidades").setSmallIcon(R.drawable.ic_nexus).setContentTitle(fresh == 1 ? "FOM · novidade" : "FOM · " + fresh + " novidades")
                .setContentText(title).setContentIntent(open).setAutoCancel(true).build());
    }

    /** Missions on the PC keep going with the tablet asleep; this tells when one ended or needs an answer. */
    private static void missions(Context c) {
        try {
            if (MainActivity.resumed) return;
            JSONObject r = BridgeClient.claude(c, new JSONObject().put("op", "summary")); JSONArray m = r.optJSONArray("missions"); if (m == null) return;
            Set<String> seen = new LinkedHashSet<>(prefs(c).getStringSet("missions", new LinkedHashSet<>())), now = new LinkedHashSet<>(); String line = ""; boolean first = seen.isEmpty();
            for (int i = 0; i < m.length(); i++) { JSONObject x = m.getJSONObject(i); String st = x.optString("status"); if (!st.matches("waiting|done|failed|paused")) continue;
                JSONArray q = x.optJSONArray("pending"); String key = x.optString("id") + st + x.optInt("turns") + (q != null && q.length() > 0 ? q.getJSONObject(0).optString("id") : ""); now.add(key);
                if (!first && !seen.contains(key) && line.isEmpty()) line = (st.equals("waiting") ? "Claude espera sua resposta: " : st.equals("done") ? "Claude terminou: " : "Claude parou: ") + x.optString("title"); }
            if (now.isEmpty()) now.add("-"); prefs(c).edit().putStringSet("missions", now).apply();
            NotificationManager nm = c.getSystemService(NotificationManager.class); if (line.isEmpty() || !nm.areNotificationsEnabled()) return;
            nm.createNotificationChannel(new NotificationChannel("missoes", "Missões do Claude", NotificationManager.IMPORTANCE_HIGH));
            nm.notify(JOB + 1, new Notification.Builder(c, "missoes").setSmallIcon(R.drawable.ic_nexus).setContentTitle("FOM · missão").setContentText(line).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
        } catch (Exception ignored) {}
    }

    public static final class Job extends JobService {
        @Override public boolean onStartJob(JobParameters p) {
            Context c = getApplicationContext();
            new Thread(() -> {
                synchronized (Feed.class) { check(c, null); try { Feed.class.wait(30000); } catch (InterruptedException ignored) {} }
                missions(c);
                jobFinished(p, false);
            }).start();
            return true;
        }
        @Override public boolean onStopJob(JobParameters p) { return false; }
    }
}
