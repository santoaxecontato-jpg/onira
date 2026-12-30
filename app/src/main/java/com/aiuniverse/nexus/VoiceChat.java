package com.aiuniverse.nexus;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import com.aiuniverse.nexus.core.Cues.Cue;
import org.json.JSONArray;
import org.json.JSONObject;

/** Voice chat that goes on outside ONIRA: a small floating button over any app.
 *  It has no ear, voice or mind of its own: it uses the same Ear, Mouth and AgentEngine as the screen, and only decides what the button shows.
 *  Android only lets an app use the microphone from the background if a microphone service was started while the app was on screen,
 *  so this service starts when the person turns the button on inside ONIRA and then waits, silent, until the button is touched. */
public final class VoiceChat extends Service implements Mouth.Owner {
    /** The order matters: ScreenService paints by it. OPENING: touched, the microphone is not open yet, so nothing says it is listening. */
    enum State { OFF, LISTEN, THINK, SPEAK, ERROR, OPENING }
    static volatile VoiceChat live; private static final String ON = "voice_bubble"; static final String BUBBLE = "bolha-";
    /** The microphone gave only silence out here: the service has to be started again from the screen. */
    static volatile boolean renew;
    private final Handler ui = new Handler(Looper.getMainLooper()); private Ear ear; private Mouth mouth; private AgentEngine agent; private volatile State state = State.OFF;
    private String pending = ""; private int quiet, seq; private final JSONArray history = new JSONArray(); private long lastUse; private boolean closing;

    static boolean wanted(Context c) { return c.getSharedPreferences("nexus_voice", MODE_PRIVATE).getBoolean(ON, true); }
    /** Called from ONIRA on screen only: that is what allows the microphone later. */
    static void enable(Context c, boolean on) {
        c.getSharedPreferences("nexus_voice", MODE_PRIVATE).edit().putBoolean(ON, on).apply(); Intent i = new Intent(c, VoiceChat.class);
        if (on) { try { c.startForegroundService(i); } catch (Exception e) { ErrLog.add("botão de voz", e); } } else c.stopService(i);
    }
    /** Who answers: the same choice of the ONIRA screen, so the floating button and the 3D symbol never talk to different minds. */
    static volatile boolean moved;
    static String mind(Context c) { return c.getSharedPreferences("nexus_voice", MODE_PRIVATE).getString("mind", ""); }
    static void mind(Context c, String to) { c.getSharedPreferences("nexus_voice", MODE_PRIVATE).edit().putString("mind", "claude".equals(to) ? "claude" : "").apply(); }
    static void appShown(boolean shown) { VoiceChat v = live; if (v != null) v.ui.post(() -> { if (shown) { v.off(null); v.bubble(false); } else v.bubble(true); }); }

    @Override public void onCreate() {
        super.onCreate(); live = this; if (!front()) return;
        agent = AgentEngine.get(this); ear = Ear.get(this, agent.router()); mouth = Mouth.get(this);
        agent.side = (id, out) -> ui.post(() -> { if (id.equals(pending)) answered(out); }); agent.sidePartial = (id, t) -> ui.post(() -> { if (id.equals(pending) && state != State.OFF) mouth.progress(this, t); });
        bubble(!MainActivity.resumed);
    }
    /** Asked again on every start: Android gives the microphone to who called from the screen, and forgets it if the service is recycled. */
    private boolean front() {
        NotificationManager nm = getSystemService(NotificationManager.class); nm.createNotificationChannel(new NotificationChannel("voz", "Conversa por voz", NotificationManager.IMPORTANCE_LOW));
        PendingIntent tap = PendingIntent.getService(this, 1, new Intent(this, VoiceChat.class).setAction("toggle"), PendingIntent.FLAG_IMMUTABLE), open = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "voz").setSmallIcon(R.drawable.ic_oni_mark).setContentTitle("ONI pronta para conversar").setContentText("Toque no botão flutuante para falar.").setContentIntent(open).setOngoing(true)
            .addAction(new Notification.Action.Builder(null, "Falar / parar", tap).build()).build();
        try { startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); return true; } catch (Exception e) { ErrLog.add("botão de voz", e); stopSelf(); return false; }
    }
    @Override public int onStartCommand(Intent i, int flags, int id) { if (i != null && "toggle".equals(i.getAction())) toggle(); else front(); return START_NOT_STICKY; }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onDestroy() { live = null; if (agent != null) { off(null); agent.side = null; agent.sidePartial = null; } ScreenService s = ScreenService.get(); if (s != null) s.bubbleHide(); super.onDestroy(); }

    /* The button: touch to talk, touch while talking to send, touch while ONI speaks to interrupt her. Long touch opens ONIRA. */
    private void bubble(boolean show) { ScreenService s = ScreenService.get(); if (s == null) return; if (show && !MainActivity.resumed) s.bubble(state.ordinal(), this::toggle, this::openApp); else s.bubbleHide(); }
    private void openApp() { off(null); startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    private void to(State s) { state = s; ScreenService x = ScreenService.get(); if (x != null && !MainActivity.resumed) x.bubbleState(s.ordinal()); }
    State state() { return state; }

    void toggle() {
        if (MainActivity.resumed || ear == null) { ErrLog.add("botão de voz", "toque ignorado: " + (ear == null ? "serviço ainda abrindo" : "a ONIRA está na tela")); return; } lastUse = System.currentTimeMillis();
        switch (state) {
            case OFF: case ERROR: quiet = 0; listen(); break;
            case OPENING: off(Cue.CANCEL); break;
            case LISTEN: ear.finish(); break; // what was said is kept and sent; with nothing said the ear answers voice_cancel
            case SPEAK: closing = false; if (!pending.isEmpty()) { pending = ""; agent.stop(); } state = State.OPENING; mouth.stop(true); quiet = 0; listen(); break;
            case THINK: off(Cue.CANCEL); break;
        }
    }
    private void off(Cue sound) {
        State was = state; to(State.OFF); if (was == State.OFF) return; closing = false; if (was == State.LISTEN || was == State.OPENING) ear.stop(false); if (was == State.THINK) agent.stop(); if (was == State.SPEAK || was == State.THINK) mouth.stop(false); pending = ""; Sons.play(sound);
    }
    private void listen() {
        if (MainActivity.resumed) { off(null); return; } if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { trouble("Falta autorizar o microfone. Abra a ONIRA e toque no microfone uma vez."); return; }
        if (mouth.speaking()) mouth.stop(false); to(State.OPENING); ear.to(this::heard); ear.start(Ear.Mode.CONT, null);
    }
    /** Something failed: the sound, the colour and the words say so. It never goes back to rest in silence. */
    private void trouble(String why) { ErrLog.add("botão de voz", why); Sons.play(Cue.FAIL); to(State.ERROR); ScreenService s = ScreenService.get(); if (s != null && !MainActivity.resumed) s.note(why, "Abrir ONIRA", this::openApp); ui.postDelayed(() -> { if (state == State.ERROR) to(State.OFF); }, 9000); }

    private void heard(String type, Object v) {
        switch (type) {
            case "voice_start": to(State.LISTEN); return;
            case "voice_level": { ScreenService s = ScreenService.get(); if (s != null && state == State.LISTEN) s.bubbleLevel(((JSONObject) v).optInt("v")); return; }
            case "voice_processing": to(State.THINK); return;
            case "voice_more": to(State.LISTEN); return;
            case "voice_result": { JSONObject r = (JSONObject) v; String t = r.optString("text").trim(); if (t.isEmpty()) { listen(); return; } if (t.matches("(?i)^(?:oni,? )?(parar|pare|para|tchau|encerrar|encerra|desligar|chega)[.!]*$")) { off(Cue.BYE); return; }
                String to = VoiceLogic.mind(t); if (to != null) { mind(this, to); moved = true; quiet = 0; say(to.isEmpty() ? "Pronto. Voltei, aqui é a ONI." : "Pronto. Agora quem responde é o Claude.", false); return; }
                quiet = 0; to(State.THINK); pending = BUBBLE + (++seq); push("user", t); mouth.begin(this);
                if (agent.run(pending, t, history, "", false, mind(this).isEmpty() ? "" : "claude+", r, BUBBLE, null)) Sons.play(Cue.SENT); else say("Ainda estou terminando o pedido anterior.", false); return; }
            case "voice_silence": if (++quiet >= 3 || System.currentTimeMillis() - lastUse > 180_000) off(Cue.CLOSE); else listen(); return; // nobody talks: the microphone turns off by itself
            case "voice_cancel": state = State.OFF; to(State.OFF); return;
            case "voice_error": { String w = String.valueOf(v); state = State.OFF; if (w.contains("não está entregando")) { renew = true; w = "O Android bloqueou o microfone fora da ONIRA. Abra a ONIRA uma vez e o botão volta a ouvir."; } ErrLog.add("botão de voz", w); to(State.ERROR); ScreenService s = ScreenService.get(); if (s != null && !MainActivity.resumed) s.note(w, "Abrir ONIRA", this::openApp); return; } // the ear already gave the sound of failure
            default:
        }
    }
    private void answered(JSONObject out) { pending = ""; if (state == State.OFF) return; String t = out.optString("text"); if (!out.optBoolean("private")) push("assistant", t); else if (history.length() > 0) history.remove(history.length() - 1); /* money stays on the tablet */ lastUse = System.currentTimeMillis(); closing = false; written(t); mouth.finish(this, t); }
    private void say(String t, boolean end) { closing = end; written(t); mouth.speak(this, t); }
    /** Without a voice installed the answer is still read on the screen. */
    private void written(String t) { ScreenService s = ScreenService.get(); if (!mouth.ready() && s != null && !MainActivity.resumed && !t.isEmpty()) s.note(t.length() > 420 ? t.substring(0, 420) + "…" : t, "", null); }

    public void talking() { if (state != State.OFF) to(State.SPEAK); }
    public void quiet() { if (state != State.SPEAK && state != State.THINK || !pending.isEmpty()) return; if (closing) { closing = false; off(Cue.BYE); return; } listen(); }
    /** "ONI" over the answer: stop, and listen again. The rest of a request still being thought about is dropped too. */
    public void called() { if (!pending.isEmpty()) { pending = ""; agent.stop(); } quiet = 0; lastUse = System.currentTimeMillis(); listen(); }
    private void push(String role, String t) { try { history.put(new JSONObject().put("role", role).put("text", t.length() > 1500 ? t.substring(0, 1500) : t)); while (history.length() > 10) history.remove(0); } catch (Exception ignored) {} }
}
