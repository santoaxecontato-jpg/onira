package com.aiuniverse.nexus.core;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

/** Book-keeping of one scheduled action, so a time that passes is either run once or told, never lost in silence. No Android here.
 *  Fields kept in the action, all optional, so what was saved by older versions still works:
 *  due = moment being waited for · armed = when that was decided · tries = refusals because ONIRA was busy · slot = last moment already used ·
 *  running = moment whose request started and did not end · ran = last end · bad = its error · missed, lost, why = last loss, how many, and the reason. */
public final class Missed {
    private Missed() {}
    /** Android itself may deliver an alarm up to an hour late to save battery. Later than that it is a loss, never a late run. */
    public static final long LATE = 60 * 60_000L;
    /** Waiting for ONIRA to be free. */ public static final int TRIES = 5; public static final long WAIT = 120_000L;
    private static final long REAL = 1_735_689_600_000L; // 2025-01-01: a clock before this was not set yet
    public static final String OFF = "o tablet estava desligado ou reiniciando", BUSY = "eu estava ocupada com outro pedido", ASLEEP = "o Android não me chamou na hora; pode ter sido economia de bateria ou o aplicativo fechado à força", CUT = "comecei, mas fui interrompida antes de terminar", UNKNOWN = "não tenho registro do motivo";

    /** What the tablet must do with the action now. */
    public static final class Step {
        /** Moment for the alarm; 0 = no alarm. */ public long alarm;
        /** The time has come and is still being waited for: keep the alarm that exists and look again later. */ public boolean waiting;
        /** Only from {@link #fire}: run the request now. */ public boolean run;
        /** Text of a loss to tell, or "". */ public String notice = "";
    }
    static long millis(LocalDateTime t, ZoneId z) { return t.atZone(z).toInstant().toEpochMilli(); }
    static LocalDateTime local(long ms, ZoneId z) { return LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), z); }
    private static long n(Map<String,Object> it, String k) { return Json.num(it.get(k)); }
    private static boolean once(Map<String,Object> it) { return Repeat.parse(Json.str(it.get("repeat"))).equals("once"); }
    public static boolean enabled(Map<String,Object> it) { return !Boolean.FALSE.equals(it.get("enabled")); }
    /** Next moment after now, or 0. A moment already used is not used again when the clock goes back a little. */
    public static long next(Map<String,Object> it, long now, ZoneId z) {
        if (!enabled(it)) return 0; long slot = n(it, "slot"), from = slot > now && slot - now < 86_400_000L ? slot : now;
        LocalDateTime t = Repeat.next(Json.str(it.get("repeat")), Json.str(it.get("date")), Json.str(it.get("time")), local(from, z)); return t == null ? 0 : millis(t, z);
    }
    private static void wait(Map<String,Object> it, long now, ZoneId z) { it.put("due", next(it, now, z)); it.put("armed", now); it.put("tries", 0L); }

    /** Looks at the action when the tablet starts, the application opens or something changes.
     *  @param boot when this tablet was switched on. @param alive the request that started is still being worked on. */
    public static Step look(Map<String,Object> it, long now, long boot, boolean alive, ZoneId z) {
        Step s = new Step(); long run = n(it, "running");
        if (run > 0 && !alive) { it.put("running", 0L); s.notice = lose(it, run, 1, CUT, now, z); }
        if (!enabled(it)) { it.put("due", 0L); return s; }
        long due = n(it, "due"), armed = n(it, "armed");
        if (due > 0 && due <= now && armed >= REAL && armed <= now + 86_400_000L) {
            if (due >= boot && now - due <= LATE) { s.waiting = true; s.alarm = n(it, "tries") == 0 && now - due <= WAIT * TRIES ? due : 0; return s; }
            s.notice = join(s.notice, lost(it, due, due < boot ? OFF : ASLEEP, now, z)); return again(it, s, now, z);
        }
        wait(it, now, z);
        // A "once" whose moment is gone and that nobody ran: older versions left it switched on for ever.
        if (n(it, "due") == 0 && once(it)) { LocalDateTime t = moment(it); it.put("enabled", false); if (t != null) s.notice = join(s.notice, lose(it, millis(t, z), 1, UNKNOWN, now, z)); return s; }
        if (n(it, "due") == 0) { it.put("enabled", false); it.put("why", "não entendo a repetição que está guardada"); it.put("missed", now); it.put("lost", 1L); s.notice = join(s.notice, "Pausei esta ação: não entendo a repetição que está guardada. Abra a estrela dela e escolha de novo."); return s; }
        s.alarm = n(it, "due"); return s;
    }
    /** The alarm rang. Too early or repeated: nothing. Too late: a loss. Otherwise: run. */
    public static Step fire(Map<String,Object> it, long now, long boot, ZoneId z) {
        long due = n(it, "due"); Step s = new Step(); if (!enabled(it)) return s;
        if (due == 0 || due > now || due < boot || now - due > LATE) return look(it, now, boot, true, z);
        s.run = true; return s;
    }
    /** The request started: this moment is used and the next one is set, so nothing can run it twice. */
    public static Step started(Map<String,Object> it, long now, ZoneId z) {
        long due = n(it, "due"); it.put("slot", due); it.put("running", due); if (once(it)) it.put("enabled", false); wait(it, now, z); Step s = new Step(); s.alarm = n(it, "due"); return s;
    }
    /** ONIRA was busy: try again a little later, and after the last time tell the loss and go on to the next moment. */
    public static Step busy(Map<String,Object> it, long now, ZoneId z) {
        Step s = new Step(); long t = n(it, "tries") + 1; if (t <= TRIES) { it.put("tries", t); s.waiting = true; s.alarm = now + WAIT; return s; }
        s.notice = lost(it, n(it, "due"), BUSY, now, z); return again(it, s, now, z);
    }
    /** The request ended, by the alarm or by hand. */
    public static void ended(Map<String,Object> it, long now, boolean ok, String text) { it.put("running", 0L); it.put("ran", now); it.put("bad", ok ? "" : text.length() > 200 ? text.substring(0, 200) + "…" : text); }

    private static Step again(Map<String,Object> it, Step s, long now, ZoneId z) { if (once(it)) it.put("enabled", false); wait(it, now, z); s.alarm = n(it, "due"); return s; }
    private static LocalDateTime moment(Map<String,Object> it) { try { return LocalDate.parse(Json.str(it.get("date"))).atTime(java.time.LocalTime.parse(Json.str(it.get("time")))); } catch (java.time.DateTimeException e) { return null; } }
    /** Counts every moment from the first one lost until now; the notice is one, however many days the tablet was off. */
    private static String lost(Map<String,Object> it, long due, String why, long now, ZoneId z) {
        long last = due; int k = 1; if (!once(it)) for (; k < 400; k++) { LocalDateTime t = Repeat.next(Json.str(it.get("repeat")), "", Json.str(it.get("time")), local(last, z)); if (t == null || millis(t, z) > now) break; last = millis(t, z); }
        it.put("slot", last); return lose(it, last, k, why, now, z);
    }
    private static String lose(Map<String,Object> it, long slot, int count, String why, long now, ZoneId z) { it.put("missed", slot); it.put("lost", (long) count); it.put("why", why); return tell(it, now, z); }
    private static String join(String a, String b) { return a.isEmpty() ? b : a + " " + b; }
    static String at(long ms, long now, ZoneId z) { LocalDateTime t = local(ms, z); long d = local(now, z).toLocalDate().toEpochDay() - t.toLocalDate().toEpochDay(); return (d == 0 ? "hoje" : d == 1 ? "ontem" : String.format(java.util.Locale.ROOT, "em %02d/%02d", t.getDayOfMonth(), t.getMonthValue())) + " às " + Repeat.hour(t.toLocalTime().toString().substring(0, 5)); }
    /** "Não rodou hoje às 7h: o tablet estava desligado." */
    static String tell(Map<String,Object> it, long now, ZoneId z) { long k = n(it, "lost"); String why = Json.str(it.get("why")); return why.equals(CUT) ? "Não terminou " + at(n(it, "missed"), now, z) + ": " + why + "." : k > 1 ? "Não rodou " + (k > 398 ? "muitas" : k) + " vezes, a última " + at(n(it, "missed"), now, z) + ": " + why + "." : "Não rodou " + at(n(it, "missed"), now, z) + ": " + why + "."; }
    /** Why it did not run, from what was really recorded. */
    static String why(Map<String,Object> it, long now, ZoneId z) {
        long lost = n(it, "missed"), ran = n(it, "ran"); String bad = Json.str(it.get("bad")); if (n(it, "running") > 0) return "Está rodando agora.";
        if (lost > 0 && lost >= ran) return tell(it, now, z); if (ran > 0) return bad.isEmpty() ? "Rodou " + at(ran, now, z) + ", sem erro." + (lost > 0 ? " Antes disso: " + tell(it, now, z) : "") : "Rodou " + at(ran, now, z) + ", mas deu erro: " + bad;
        if (!enabled(it)) return "Está pausada."; long due = n(it, "due"); return due == 0 || due > now ? "Ainda não chegou a hora desde que foi agendada." : "A hora chegou agora há pouco e ainda estou tentando.";
    }
}
