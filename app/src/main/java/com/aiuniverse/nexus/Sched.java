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
import android.graphics.drawable.Icon;
import android.os.SystemClock;
import com.aiuniverse.nexus.core.Agendadas;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Missed;
import com.aiuniverse.nexus.core.Repeat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Actions the person schedules on the ring of stars: at the chosen time the agent runs the request.
 *  What to do with each moment (run, wait, tell the loss) is decided in {@link Missed}; here is only the Android side. */
final class Sched {
    private static final int MAX = 30, KEEP = 40;
    private static final String CHECK = "nexus.sched.check", NOW = "nexus.sched.agora.";
    /** Requests started by an alarm in this process and not ended yet. */
    private static final Set<String> LIVE = new HashSet<>();
    /** Moved by hand in the tests. */ static java.util.function.LongSupplier clock = System::currentTimeMillis;
    private Sched() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("nexus_sched", Context.MODE_PRIVATE); }
    static synchronized JSONArray list(Context c) {
        try { return new JSONArray(prefs(c).getString("items", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    static synchronized JSONArray results(Context c) {
        try { return new JSONArray(prefs(c).getString("results", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    private static List<Map<String,Object>> load(Context c) {
        List<Map<String,Object>> l = new ArrayList<>(); Object a; try { a = Json.parse(prefs(c).getString("items", "[]")); } catch (RuntimeException e) { return l; }
        for (Object o : Json.list(a)) { Map<String,Object> m = Json.map(o); if (!Json.str(m.get("id")).isEmpty()) l.add(m); } return l;
    }
    private static void store(Context c, List<Map<String,Object>> l) { prefs(c).edit().putString("items", Json.write(l)).apply(); }
    private static Map<String,Object> find(List<Map<String,Object>> l, String id) { for (Map<String,Object> m : l) if (id.equals(m.get("id"))) return m; return null; }

    /** What is wrong with this action, or "". Nothing is saved, so it can be asked before the person says yes. */
    static String check(JSONObject in) {
        String text = in.optString("text").trim(), time = in.optString("time").trim(), date = in.optString("date").trim(), repeat = Repeat.parse(in.optString("repeat"));
        if (text.isEmpty() || text.length() > 600) return "Escreva o que a OFOM deve fazer.";
        if (!time.matches("([01]\\d|2[0-3]):[0-5]\\d")) return "Horário inválido; use HH:MM.";
        if (repeat.isEmpty()) return "Falta escolher quando repetir: uma vez, todo dia, dias úteis, dias da semana ou dia do mês.";
        if ("once".equals(repeat) && !date.matches("\\d{4}-\\d{2}-\\d{2}")) return "Escolha a data.";
        if (in.optBoolean("enabled", true) && Repeat.next(repeat, date, time, LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(clock.getAsLong()), ZoneId.systemDefault())) == null) return "Escolha a data e a hora de novo: esse momento já passou ou não existe.";
        return "";
    }
    /** Validates and saves one action, then (re)arms every alarm. Returns an error text or "". */
    static synchronized String save(Context c, JSONObject in) {
        try {
            String no = check(in); if (!no.isEmpty()) return no;
            String repeat = Repeat.parse(in.optString("repeat")), id = in.optString("id"); List<Map<String,Object>> l = load(c); Map<String,Object> o = find(l, id);
            if (o == null) { if (l.size() >= MAX) return "Limite de " + MAX + " ações agendadas."; o = new LinkedHashMap<>(); o.put("id", "s" + UUID.randomUUID().toString().substring(0, 8)); l.add(o); }
            String was = when(o); o.put("text", in.optString("text").trim()); o.put("time", in.optString("time").trim()); o.put("repeat", repeat); o.put("date", "once".equals(repeat) ? in.optString("date").trim() : ""); o.put("enabled", in.optBoolean("enabled", true));
            // Only a change of moment starts the count again; what is known about the last run stays.
            if (!when(o).equals(was)) { o.put("due", 0L); o.put("tries", 0L); o.put("slot", 0L); }
            store(c, l); armAll(c); return "";
        } catch (Exception e) { return "Não foi possível salvar."; }
    }
    private static String when(Map<String,Object> o) { return o.get("time") + "|" + o.get("repeat") + "|" + o.get("date") + "|" + Missed.enabled(o); }
    static synchronized void delete(Context c, String id) {
        List<Map<String,Object>> l = load(c); l.removeIf(m -> id.equals(m.get("id"))); cancel(c, id); store(c, l); armAll(c);
    }
    static synchronized void clearResults(Context c) { prefs(c).edit().putString("results", "[]").apply(); }
    /** The same actions, for the voice. */
    static Agendadas.Book book(Context c, Runnable changed) {
        return new Agendadas.Book() {
            public List<Map<String,Object>> items() { synchronized (Sched.class) { return load(c); } }
            public String enable(String id, boolean on) { String no; synchronized (Sched.class) { Map<String,Object> m = find(load(c), id); if (m == null) return "essa ação não existe mais"; m.put("enabled", on); try { no = save(c, new JSONObject(Json.write(m))); } catch (org.json.JSONException e) { no = "não consegui ler a ação"; } } changed.run(); return no; }
            public String delete(String id) { boolean gone; synchronized (Sched.class) { Sched.delete(c, id); gone = find(load(c), id) == null; } changed.run(); return gone ? "" : "ela continua na lista"; }
        };
    }

    private static PendingIntent intent(Context c, String action, String id) {
        return PendingIntent.getBroadcast(c, (action + id).hashCode(), new Intent(c, Fire.class).setAction(action + id).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    /** Same identity older versions used, so an alarm already set is replaced and never doubled. */
    private static PendingIntent alarm(Context c, String id) {
        return PendingIntent.getBroadcast(c, id.hashCode(), new Intent(c, Fire.class).setAction("nexus.sched." + id).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static void cancel(Context c, String id) { c.getSystemService(AlarmManager.class).cancel(alarm(c, id)); }
    private static void apply(Context c, Map<String,Object> it, Missed.Step s) {
        String id = Json.str(it.get("id")); if (s.alarm > 0) c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.alarm, alarm(c, id)); else if (!s.waiting) cancel(c, id);
        if (!s.notice.isEmpty()) lost(c, it, s.notice);
    }
    private static long boot() { return clock.getAsLong() - SystemClock.elapsedRealtime(); }
    /** Looks at every action: arms the next moment and tells what was lost while the tablet or the application was off. */
    static synchronized void armAll(Context c) {
        List<Map<String,Object>> l = load(c); if (l.isEmpty()) return; long now = clock.getAsLong(), again = 0; ZoneId z = ZoneId.systemDefault();
        for (Map<String,Object> it : l) {
            Missed.Step s; try { s = Missed.look(it, now, boot(), LIVE.contains(Json.str(it.get("id"))), z); } catch (RuntimeException e) { ErrLog.add("agendadas", e); continue; } // one damaged action never stops the others
            apply(c, it, s); if (s.waiting) { long t = Json.num(it.get("due")) + Missed.LATE + 60_000L; if (again == 0 || t < again) again = t; }
        }
        store(c, l); if (again > 0) c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, again, intent(c, CHECK, ""));
    }
    /** "Testar agora" and "Fazer agora": runs one action by the person's order, without touching its next moment. */
    static boolean run(Context c, String id) {
        Map<String,Object> o; synchronized (Sched.class) { o = find(load(c), id); } return o != null && start(c, o);
    }
    private static boolean start(Context c, Map<String,Object> o) { return AgentEngine.get(c).run("sched-" + o.get("id") + "-" + clock.getAsLong(), Json.str(o.get("text")), null, "", false); }
    /** The alarm of one action. The lock holds until the moment is marked as used, so two alarms never run it twice. */
    private static synchronized void ring(Context c, String id) {
        List<Map<String,Object>> l = load(c); Map<String,Object> it = find(l, id); if (it == null) return; long now = clock.getAsLong(); ZoneId z = ZoneId.systemDefault(); Missed.Step s = Missed.fire(it, now, boot(), z);
        if (s.run) { boolean ok; LIVE.add(id); try { ok = start(c, it); } catch (RuntimeException e) { ErrLog.add("agendadas", e); ok = false; } if (!ok) LIVE.remove(id); s = ok ? Missed.started(it, now, z) : Missed.busy(it, now, z); }
        store(c, l); apply(c, it, s); armAll(c);
    }

    /** Called by the agent when a scheduled request ends: keeps the answer for the screen and posts a notification. */
    static synchronized void finished(Context c, JSONObject out) {
        try {
            String rid = out.optString("request_id"), id = rid.length() > 6 ? rid.substring(6, rid.lastIndexOf('-')) : "", text = out.optBoolean("efemero") ? "Li os avisos em voz alta. O texto não fica guardado." : out.optString("text"); LIVE.remove(id);
            List<Map<String,Object>> l = load(c); Map<String,Object> o = find(l, id); if (o != null) { Missed.ended(o, clock.getAsLong(), out.optBoolean("ok"), text); store(c, l); }
            tell(c, rid, id, o == null ? "Ação agendada" : Json.str(o.get("text")), text, out.optBoolean("ok"), false);
        } catch (Exception e) { ErrLog.add("agendadas", e); }
    }
    /** A moment that passed without running is always told, with the reason and a way to do it now. It never runs late by itself. */
    private static void lost(Context c, Map<String,Object> it, String why) {
        try { String id = Json.str(it.get("id")); tell(c, "perda-" + id, id, Json.str(it.get("text")), why, false, true); } catch (Exception e) { ErrLog.add("agendadas", e); }
    }
    private static void tell(Context c, String rid, String id, String title, String text, boolean ok, boolean missed) throws org.json.JSONException {
        if (title.length() > 120) title = title.substring(0, 120);
        JSONObject r = new JSONObject().put("id", rid).put("action", id).put("title", title).put("text", text).put("ok", ok).put("missed", missed).put("at", clock.getAsLong());
        JSONArray old = results(c), keep = new JSONArray().put(r); for (int i = 0; i < old.length() && keep.length() < KEEP; i++) keep.put(old.get(i));
        prefs(c).edit().putString("results", keep.toString()).apply();
        NotificationManager nm = c.getSystemService(NotificationManager.class); if (!nm.areNotificationsEnabled()) return;
        nm.createNotificationChannel(new NotificationChannel("agendadas", "Ações agendadas", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(c, "agendadas").setSmallIcon(R.drawable.ic_nexus).setContentTitle((missed ? "OFOM · não rodou: " : "OFOM · ") + title)
                .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text.length() > 900 ? text.substring(0, 900) + "…" : text)).setContentIntent(open).setAutoCancel(true);
        if (missed) b.addAction(new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_nexus), "Fazer agora", intent(c, NOW, id)).build());
        nm.notify(rid.hashCode(), b.build());
    }
    /** The button of the notification. While OFOM is busy the notice stays there to be tapped again. */
    private static void doNow(Context c, String id) {
        if (run(c, id)) { c.getSystemService(NotificationManager.class).cancel(("perda-" + id).hashCode()); return; }
        Map<String,Object> o; synchronized (Sched.class) { o = find(load(c), id); if (o == null) c.getSystemService(NotificationManager.class).cancel(("perda-" + id).hashCode()); else lost(c, o, "Ainda não fiz: estou em outro pedido. Toque em Fazer agora daqui a pouco."); }
    }

    public static final class Fire extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String action = i.getAction() == null ? "" : i.getAction(), id = i.getStringExtra("id"); Context app = c.getApplicationContext();
            if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) { armAll(app); Feed.schedule(app); return; }
            if (action.equals(CHECK)) { armAll(app); return; } if (id == null || id.isEmpty()) return;
            if (action.startsWith(NOW)) doNow(app, id); else ring(app, id);
        }
    }
}
