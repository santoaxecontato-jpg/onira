package com.aiuniverse.nexus;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.UUID;

/** Actions the person schedules on the ring of stars: at the chosen time the agent runs the request. */
final class Sched {
    private static final int MAX = 30;
    private Sched() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("nexus_sched", Context.MODE_PRIVATE); }
    static synchronized JSONArray list(Context c) {
        try { return new JSONArray(prefs(c).getString("items", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    static synchronized JSONArray results(Context c) {
        try { return new JSONArray(prefs(c).getString("results", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    private static void store(Context c, JSONArray a) { prefs(c).edit().putString("items", a.toString()).apply(); }

    /** Validates and saves one action, then (re)arms every alarm. Returns an error text or "". */
    static synchronized String save(Context c, JSONObject in) {
        try {
            String text = in.optString("text").trim(), time = in.optString("time").trim(), repeat = in.optString("repeat", "daily"), date = in.optString("date").trim();
            if (text.isEmpty() || text.length() > 600) return "Escreva o que o NEXUS deve fazer.";
            if (!time.matches("([01]\\d|2[0-3]):[0-5]\\d")) return "Horário inválido; use HH:MM.";
            if (!repeat.matches("once|daily|weekdays")) repeat = "daily";
            if ("once".equals(repeat) && !date.matches("\\d{4}-\\d{2}-\\d{2}")) return "Escolha a data.";
            JSONArray a = list(c); String id = in.optString("id"); int at = -1;
            for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optString("id").equals(id)) at = i;
            if (at < 0) { if (a.length() >= MAX) return "Limite de " + MAX + " ações agendadas."; id = "s" + UUID.randomUUID().toString().substring(0, 8); }
            JSONObject o = new JSONObject().put("id", id).put("text", text).put("time", time).put("repeat", repeat)
                    .put("date", "once".equals(repeat) ? date : "").put("enabled", in.optBoolean("enabled", true));
            if (at < 0) a.put(o); else a.put(at, o);
            store(c, a); armAll(c); return "";
        } catch (Exception e) { return "Não foi possível salvar."; }
    }
    static synchronized void delete(Context c, String id) {
        JSONArray a = list(c), b = new JSONArray();
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && !o.optString("id").equals(id)) b.put(o); }
        cancel(c, id); store(c, b); armAll(c);
    }
    static synchronized void clearResults(Context c) { prefs(c).edit().putString("results", "[]").apply(); }

    /** Next moment this action should run, or 0 when it will not run again. */
    static long next(JSONObject o, long now) {
        if (!o.optBoolean("enabled", true)) return 0;
        String[] hm = o.optString("time", "00:00").split(":");
        Calendar k = Calendar.getInstance(); k.setTimeInMillis(now); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        k.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0])); k.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
        String r = o.optString("repeat");
        if ("once".equals(r)) {
            String[] d = o.optString("date").split("-"); if (d.length != 3) return 0;
            k.set(Integer.parseInt(d[0]), Integer.parseInt(d[1]) - 1, Integer.parseInt(d[2]));
            return k.getTimeInMillis() > now ? k.getTimeInMillis() : 0;
        }
        for (int i = 0; i < 8; i++) {
            int dow = k.get(Calendar.DAY_OF_WEEK);
            boolean okDay = !"weekdays".equals(r) || (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY);
            if (okDay && k.getTimeInMillis() > now) return k.getTimeInMillis();
            k.add(Calendar.DAY_OF_YEAR, 1);
        }
        return 0;
    }
    private static PendingIntent intent(Context c, String id) {
        Intent i = new Intent(c, Fire.class).setAction("nexus.sched." + id).putExtra("id", id);
        return PendingIntent.getBroadcast(c, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static void cancel(Context c, String id) { c.getSystemService(AlarmManager.class).cancel(intent(c, id)); }
    static synchronized void armAll(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class); JSONArray a = list(c); long now = System.currentTimeMillis();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i); if (o == null) continue; String id = o.optString("id"); long t = next(o, now);
            if (t == 0) cancel(c, id); else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, intent(c, id));
        }
    }
    private static JSONObject find(Context c, String id) {
        JSONArray a = list(c); for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && o.optString("id").equals(id)) return o; } return null;
    }
    /** Runs one action now (from the alarm or from "Testar agora"). */
    static boolean run(Context c, String id) {
        JSONObject o = find(c, id); if (o == null) return false;
        return AgentEngine.get(c).run("sched-" + id + "-" + System.currentTimeMillis(), o.optString("text"), null, "", false);
    }
    /** Called by the agent when a scheduled request ends: keeps the answer for the screen and posts a notification. */
    static synchronized void finished(Context c, JSONObject out) {
        try {
            String rid = out.optString("request_id"); String id = rid.length() > 6 ? rid.substring(6, rid.lastIndexOf('-')) : "";
            JSONObject o = find(c, id); String title = o == null ? "Ação agendada" : o.optString("text");
            JSONObject r = new JSONObject().put("id", rid).put("title", title.length() > 120 ? title.substring(0, 120) : title)
                    .put("text", out.optString("text")).put("ok", out.optBoolean("ok")).put("at", System.currentTimeMillis());
            JSONArray old = results(c), keep = new JSONArray().put(r);
            for (int i = 0; i < old.length() && keep.length() < 20; i++) keep.put(old.get(i));
            prefs(c).edit().putString("results", keep.toString()).apply();
            if (o != null && "once".equals(o.optString("repeat"))) { o.put("enabled", false); save(c, o); }
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (!nm.areNotificationsEnabled()) return;
            nm.createNotificationChannel(new NotificationChannel("agendadas", "Ações agendadas", NotificationManager.IMPORTANCE_DEFAULT));
            PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            String text = out.optString("text");
            nm.notify(rid.hashCode(), new Notification.Builder(c, "agendadas").setSmallIcon(R.drawable.ic_nexus).setContentTitle("NEXUS · " + r.getString("title"))
                    .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text.length() > 900 ? text.substring(0, 900) + "…" : text))
                    .setContentIntent(open).setAutoCancel(true).build());
        } catch (Exception ignored) {}
    }

    public static final class Fire extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String action = i.getAction() == null ? "" : i.getAction();
            Context app = c.getApplicationContext();
            if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) { armAll(app); Feed.schedule(app); return; }
            String id = i.getStringExtra("id"); if (id == null) return;
            int tries = i.getIntExtra("tries", 0);
            if (!run(app, id)) {
                // The agent is busy with another request: try again in two minutes, a few times.
                if (tries < 5) app.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 120_000,
                        PendingIntent.getBroadcast(app, id.hashCode(), new Intent(app, Fire.class).setAction("nexus.sched." + id).putExtra("id", id).putExtra("tries", tries + 1), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                return;
            }
            armAll(app);
        }
    }
}
