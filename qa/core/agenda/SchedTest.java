package com.aiuniverse.nexus;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import java.time.*;
import java.util.*;
import org.json.*;

/** The real Sched.java over a pretend Android: alarms, reboot, busy agent, notices. The real AlarmManager is only proved on the tablet. */
public final class SchedTest {
    static int n = 0; static long now; static Context c; static final AgentEngine E = AgentEngine.ONE; static final ZoneId Z = ZoneId.systemDefault();
    static void ok(boolean b, String m) { n++; if (!b) throw new AssertionError(m); }
    static void eq(Object a, Object b) { ok(String.valueOf(a).equals(String.valueOf(b)), "veio " + a + ", quer " + b); }
    static long at(String t) { return LocalDateTime.parse(t).atZone(Z).toInstant().toEpochMilli(); }
    static void fresh(String t) { c = new Context(); E.busy = false; E.ran.clear(); SystemClock.up = 100L * 86_400_000L; now = at(t); }
    static AlarmManager am() { return c.getSystemService(AlarmManager.class); }
    static NotificationManager nm() { return c.getSystemService(NotificationManager.class); }
    static String add(String text, String time, String repeat, String date) throws Exception { return Sched.save(c, new JSONObject().put("text", text).put("time", time).put("repeat", repeat).put("date", date)); }
    static JSONObject item(int i) { return Sched.list(c).optJSONObject(i); }
    /** Alarms of actions only, soonest first. */
    static List<Long> alarms() { List<Long> l = new ArrayList<>(); for (Map.Entry<String,Long> e : am().at.entrySet()) if (!e.getKey().endsWith("check")) l.add(e.getValue()); Collections.sort(l); return l; }
    /** Lets the time pass and rings what is due, as Android would. */
    static void until(String t) { long end = at(t); while (true) { String k = null; for (Map.Entry<String,Long> e : am().at.entrySet()) if (e.getValue() <= end && (k == null || e.getValue() < am().at.get(k))) k = e.getKey(); if (k == null) break; long w = am().at.get(k); if (w > now) pass(w); PendingIntent p = am().who.get(k); am().cancel(p); new Sched.Fire().onReceive(c, p.intent); } if (end > now) pass(end); }
    static void pass(long t) { SystemClock.up += t - now; now = t; }
    /** Off from now until t. Alarms do not survive. */
    static void off(String t) { now = at(t); SystemClock.up = 30_000; c.reboot(); new Sched.Fire().onReceive(c, new Intent().setAction(Intent.ACTION_BOOT_COMPLETED)); }
    static void end(boolean good, String text) throws Exception { Sched.finished(c, new JSONObject().put("request_id", E.ran.get(E.ran.size() - 1)).put("ok", good).put("text", text)); }
    static int lost() { int k = 0; JSONArray a = Sched.results(c); for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i).optBoolean("missed")) k++; return k; }
    static String last() { return Sched.results(c).optJSONObject(0).optString("text"); }

    public static void main(String[] a) throws Exception {
        Sched.clock = () -> now;
        // busy six times
        fresh("2027-01-05T06:00:00"); eq(add("leia os recados", "07:00", "daily", ""), ""); E.busy = true; until("2027-01-05T07:30:00"); eq(E.ran.size(), 0); eq(alarms(), "[" + at("2027-01-06T07:00:00") + "]"); eq(lost(), 1); eq(last(), "Não rodou hoje às 7h: eu estava ocupada com outro pedido."); E.busy = false; until("2027-01-06T07:01:00"); eq(E.ran.size(), 1); System.out.println("PASS ocupada seis vezes: avisa e o próximo dia continua marcado");
        // busy, the application opened in the middle of the attempts
        fresh("2027-01-05T06:00:00"); add("leia os recados", "07:00", "daily", ""); E.busy = true; until("2027-01-05T07:03:00"); Sched.armAll(c); E.busy = false; until("2027-01-05T07:10:00"); eq(E.ran.size(), 1); eq(lost(), 0); System.out.println("PASS abrir o aplicativo durante a espera não perde a tentativa");
        // off for three days: one notice, nothing late, next one set
        fresh("2027-01-05T06:00:00"); add("leia os recados", "07:00", "daily", ""); off("2027-01-08T12:00:00"); eq(E.ran.size(), 0); eq(lost(), 1); eq(last(), "Não rodou 4 vezes, a última hoje às 7h: o tablet estava desligado ou reiniciando."); Sched.armAll(c); Sched.armAll(c); eq(lost(), 1); eq(alarms(), "[" + at("2027-01-09T07:00:00") + "]"); Notification k = nm().shown.values().iterator().next(); eq(k.actions.get(0).label, "Fazer agora");
        new Sched.Fire().onReceive(c, k.actions.get(0).go.intent); eq(E.ran.size(), 1); eq(nm().shown.size(), 0); eq(alarms(), "[" + at("2027-01-09T07:00:00") + "]"); end(true, "Lido."); until("2027-01-09T07:05:00"); eq(E.ran.size(), 2); System.out.println("PASS desligado três dias: um aviso só, nada atrasado, \"Fazer agora\" funciona e não mexe no próximo");
        fresh("2027-01-05T06:00:00"); add("leia os recados", "07:00", "daily", ""); off("2027-01-05T07:05:00"); until("2027-01-05T12:00:00"); eq(E.ran.size(), 0); eq(lost(), 1); System.out.println("PASS desligado na hora e ligado cinco minutos depois: não executa sozinha");
        // the tablet comes back before the time but the notice of boot arrives after it
        fresh("2027-01-05T06:00:00"); add("leia os recados", "07:00", "daily", ""); now = at("2027-01-05T07:02:00"); SystemClock.up = 180_000; c.reboot(); new Sched.Fire().onReceive(c, new Intent().setAction(Intent.ACTION_BOOT_COMPLETED)); until("2027-01-05T07:03:00"); eq(E.ran.size(), 1); eq(lost(), 0); System.out.println("PASS ligado antes da hora: roda, mesmo com o aviso de início atrasado");
        // once
        fresh("2027-01-05T06:00:00"); add("ligue o som", "07:00", "once", "2027-01-05"); off("2027-01-06T08:00:00"); eq(lost(), 1); eq(item(0).optBoolean("enabled"), false); eq(alarms(), "[]"); fresh("2027-01-05T06:00:00"); add("ligue o som", "07:00", "once", "2027-01-05"); until("2027-01-05T07:01:00"); eq(E.ran.size(), 1); eq(item(0).optBoolean("enabled"), false); end(true, "ok"); until("2027-02-05T07:01:00"); eq(E.ran.size(), 1); eq(lost(), 0);
        fresh("2027-01-05T06:00:00"); add("ligue o som", "07:00", "once", "2027-01-05"); Sched.run(c, item(0).optString("id")); end(true, "ok"); eq(item(0).optBoolean("enabled"), true); until("2027-01-05T07:01:00"); eq(E.ran.size(), 2); ok(!add("x", "05:00", "once", "2027-01-05").isEmpty(), "passado"); System.out.println("PASS uma vez: perdida é avisada e desligada, testar antes não gasta a vez, data passada é recusada");
        // twice
        fresh("2027-01-05T06:00:00"); add("leia", "07:00", "daily", ""); PendingIntent p = am().who.values().iterator().next(); until("2027-01-05T07:00:30"); eq(E.ran.size(), 1); end(true, "ok"); for (int i = 0; i < 3; i++) new Sched.Fire().onReceive(c, p.intent); eq(E.ran.size(), 1); now = at("2027-01-05T06:50:00"); Sched.armAll(c); until("2027-01-05T07:10:00"); eq(E.ran.size(), 1); until("2027-01-06T07:10:00"); eq(E.ran.size(), 2); System.out.println("PASS alarme repetido e relógio atrasado não executam duas vezes");
        // cut in the middle: another process cannot know, so LIVE is emptied by reflection
        fresh("2027-01-05T06:00:00"); add("leia", "07:00", "daily", ""); until("2027-01-05T07:00:30"); java.lang.reflect.Field f = Sched.class.getDeclaredField("LIVE"); f.setAccessible(true); ((Set<?>) f.get(null)).clear(); off("2027-01-05T07:04:00"); eq(lost(), 1); ok(last().startsWith("Não terminou hoje às 7h"), last()); eq(E.ran.size(), 1); System.out.println("PASS interrompida no meio: avisa, não repete");
        // too late from Android
        fresh("2027-01-05T06:00:00"); add("leia", "07:00", "daily", ""); PendingIntent q = am().who.values().iterator().next(); pass(at("2027-01-05T09:30:00")); new Sched.Fire().onReceive(c, q.intent); eq(E.ran.size(), 0); eq(lost(), 1); eq(alarms(), "[" + at("2027-01-06T07:00:00") + "]"); fresh("2027-01-05T06:00:00"); add("leia", "07:00", "daily", ""); q = am().who.values().iterator().next(); pass(at("2027-01-05T07:40:00")); new Sched.Fire().onReceive(c, q.intent); eq(E.ran.size(), 1);
        fresh("2027-01-05T06:00:00"); add("leia", "07:00", "daily", ""); am().at.clear(); am().who.clear(); pass(at("2027-01-05T07:30:00")); Sched.armAll(c); until("2027-01-05T09:00:00"); eq(E.ran.size(), 0); eq(lost(), 1); System.out.println("PASS atraso do Android de até uma hora roda; acima disso, ou com o alarme apagado, vira aviso");
        // clock not set at boot, then corrected
        fresh("1970-01-01T00:01:00"); c.disk.put("nexus_sched.items", "[{\"id\":\"s1\",\"text\":\"leia\",\"time\":\"07:00\",\"repeat\":\"daily\",\"date\":\"\",\"enabled\":true}]"); Sched.armAll(c); now = at("2027-01-05T06:00:00"); Sched.armAll(c); eq(lost(), 0); eq(alarms(), "[" + at("2027-01-05T07:00:00") + "]"); until("2027-01-05T07:01:00"); eq(E.ran.size(), 1); System.out.println("PASS ação salva por versão antiga continua, e relógio sem data não inventa perda");
        fresh("2027-01-05T06:00:00"); c.disk.put("nexus_sched.items", "[{\"id\":\"s1\",\"text\":\"leia\",\"time\":\"07:00\",\"repeat\":\"once\",\"date\":\"2027-01-02\",\"enabled\":true},{\"id\":\"s2\",\"text\":\"b\",\"time\":\"09:00\",\"repeat\":\"weekdays\",\"date\":\"\",\"enabled\":true},{\"id\":\"s3\",\"text\":\"c\",\"time\":\"torto\",\"repeat\":\"nada\",\"date\":\"\",\"enabled\":true}]"); Sched.armAll(c); eq(lost(), 2); eq(alarms(), "[" + at("2027-01-05T09:00:00") + "]"); System.out.println("PASS uma vez esquecida ligada pela versão antiga e ação estragada são ditas; as outras seguem");
        // weekly, editing and the voice book
        fresh("2027-01-05T06:00:00"); eq(add("relatório", "09:00", "week:1,4", ""), ""); eq(alarms(), "[" + at("2027-01-07T09:00:00") + "]"); until("2027-01-07T09:01:00"); end(true, "ok"); eq(alarms(), "[" + at("2027-01-11T09:00:00") + "]"); JSONObject o = item(0); eq(Sched.save(c, new JSONObject().put("id", o.optString("id")).put("text", "outro").put("time", "09:00").put("repeat", "week:1,4").put("enabled", true)), ""); eq(item(0).optString("repeat"), "week:1,4"); ok(item(0).optLong("ran") > 0, "editar não apaga o histórico"); ok(!add("x", "09:00", "a cada lua cheia", "").isEmpty() && Sched.list(c).length() == 1, "repetição desconhecida nunca é salva");
        com.aiuniverse.nexus.core.Agendadas.Book b = Sched.book(c, () -> n++); String id = o.optString("id"); eq(b.enable(id, false), ""); eq(alarms(), "[]"); until("2027-01-12T00:00:00"); eq(E.ran.size(), 1); eq(lost(), 0); eq(b.enable(id, true), ""); eq(alarms(), "[" + at("2027-01-14T09:00:00") + "]"); eq(b.delete(id), ""); eq(alarms(), "[]"); eq(Sched.list(c).length(), 0); System.out.println("PASS semana, edição, pausar, retomar e cancelar");
        System.out.println("PASS SchedTest: " + n + " verificações (Android simulado)");
    }
}
