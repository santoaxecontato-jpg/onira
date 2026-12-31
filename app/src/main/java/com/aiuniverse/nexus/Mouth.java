package com.aiuniverse.nexus;

import android.content.Context;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import com.aiuniverse.nexus.core.Cues.Cue;
import com.aiuniverse.nexus.core.Progresso;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The one voice of OFOM. The screen and the floating button speak through here, so there is a single queue, a single chosen voice and a single way to be interrupted. */
final class Mouth {
    /** Who asked for the speech. Everything arrives on the main thread. */
    interface Owner { void talking(); void quiet(); /** the person called the name over the answer */ void called(); default void envelope(String type, JSONObject o) {} }
    private static Mouth one; static synchronized Mouth get(Context c) { if (one == null) one = new Mouth(c.getApplicationContext()); return one; }
    private static final Locale PT = new Locale("pt", "BR"); private static final int MAX = 3500;
    private final Context app; private final Handler ui = new Handler(Looper.getMainLooper()); private TextToSpeech tts; private volatile boolean ready; private final VoiceEnvelope envelope = new VoiceEnvelope(); private AudioFocusRequest focus;
    private Owner owner; private boolean answering, talking, muted, last = true; private int said, waiting, turn, seq; private final Map<String,String> lines = new ConcurrentHashMap<>(); private volatile String saying = ""; private volatile int word = -1; private volatile long endedAt = -1; private int fails;

    private Mouth(Context c) { app = c; Sons.init(c); open(); }
    private void open() {
        tts = new TextToSpeech(app, st -> ui.post(() -> {
            if (st != TextToSpeech.SUCCESS || tts == null) { ErrLog.add("fala", "o serviço de fala do tablet não abriu (" + st + ")"); if (++fails < 3) ui.postDelayed(this::open, 4000L * fails); return; }
            int r = tts.setLanguage(PT); ready = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED; if (!ready) ErrLog.add("fala", "sem voz em português instalada"); use(chosen());
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                // The engine is really making sound: the cue leaves in the time it already spends preparing it, so the answer is not delayed.
                public void onBeginSynthesis(String id, int rate, int format, int ch) { envelope.begin(rate, format, ch); ui.post(() -> { if (mine(id) && !talking) Sons.play(Cue.SPEAK); }); }
                // Loudness for the FOM Voice Motion. It is a copy: the sound path is the same as before.
                public void onAudioAvailable(String id, byte[] a) { envelope.audio(a, (n, at, v) -> ui.post(() -> { try { if (owner != null) owner.envelope("voice_env", new JSONObject().put("n", n).put("at", at).put("ms", VoiceEnvelope.MS).put("v", new JSONArray(v))); } catch (Exception ignored) {} })); }
                public void onStart(String id) { int n = envelope.start(); ui.post(() -> { if (!mine(id)) return; try { owner.envelope("voice_env_go", new JSONObject().put("n", n)); } catch (Exception ignored) {} started(id); }); }
                public void onRangeStart(String id, int from, int to, int frame) { word = from; }
                public void onDone(String id) { ui.post(() -> spoken(id)); } public void onError(String id) { ui.post(() -> spoken(id)); }
            });
        }));
    }
    private boolean mine(String id) { return owner != null && id != null && id.startsWith("t" + turn + "."); }
    boolean ready() { return ready; } boolean speaking() { return talking; }
    /** Text leaving the speaker now, so the ear does not take OFOM's own words for a call. */
    String saying() { String s = saying; int w = word; if (w < 0 || w > s.length()) return s; int a = Math.max(0, w - 32), b = Math.min(s.length(), w + 16); while (a > 0 && Character.isLetter(s.charAt(a - 1))) a--; while (b < s.length() && Character.isLetter(s.charAt(b))) b++; return s.substring(a, b); }
    long sinceEnd() { return endedAt < 0 ? -1 : System.currentTimeMillis() - endedAt; }

    private void started(String id) {
        saying = lines.getOrDefault(id, ""); word = -1; if (talking) return; talking = true;
        long t = Lat.since("asked"), f = Lat.since("first"); if (answering) { if (f >= 0) Lat.add("fala", f); if (t >= 0) Lat.add("total", t); Lat.drop("asked"); }
        owner.talking(); Ear.guard(app);
    }
    /** A new request: whatever was being said stops and the next words belong to this owner. */
    void begin(Owner o) { Owner was = owner; boolean cut = talking; hush(); owner = o; muted = false; if (cut && was != null && was != o) was.quiet(); }
    /** The answer is spoken sentence by sentence while the AI is still writing the rest. */
    void progress(Owner o, String text) {
        if (!ready || muted || o != owner) return; if (said == 0) next(); int end = AgentLogic.sentence(text, said); if (end <= said || end > MAX - 100) return; say(text.substring(said, end)); said = end; last = false;
    }
    void finish(Owner o, String text) {
        if (o != owner) begin(o); if (muted) return; if (!ready || text == null || text.trim().isEmpty() && said == 0) { if (noticing) { last = true; return; } done(); return; } // a notice still being said ends the turn itself
        if (said == 0 || said > text.length()) { if (said == 0) { next(); last = true; say(text); if (waiting == 0) done(); } else { last = true; if (waiting == 0) done(); } return; }
        last = true; String rest = text.substring(said, Math.min(text.length(), MAX)); if (rest.trim().isEmpty()) { if (waiting == 0) done(); } else say(rest);
    }
    /** In capitals the voice would spell the names letter by letter. Same length on purpose: the word being said is followed by its position. */
    static String voiced(String t) { return t == null ? null : t.replaceAll("\\bOFOM\\b", "Ofom").replaceAll("\\bFOM\\b", "Fom"); }
    void speak(Owner o, String text) { begin(o); if (!ready || text == null || text.trim().isEmpty()) { done(); return; } next(); last = true; say(text); answering = false; if (waiting == 0) done(); }
    private void next() { if (noticing) cutNotice(); turn++; seq = 0; lines.clear(); focus(); }

    /* ---- Progress notices (core/Progresso): short, local, never in the way ---- */
    private final Progresso.Fila notices = new Progresso.Fila(); private boolean noticing;
    /**
     * A step of the task, told aloud. Dropped while the person is heard or an answer is being said; while another notice is said it waits,
     * replacing one that already waited, and is dropped if it got old. The answer cuts a notice at once, so it never waits for one.
     * A notice is speech like any other: the square, "Parar" and the name FOM stop it the same way.
     */
    void notice(Owner o, Progresso.Aviso a, boolean hearing) {
        if (a == null) return; if (owner == null) owner = o; if (o != owner || muted) return;
        Progresso.Vez v = Progresso.vez(hearing, answering || said > 0 || talking && !noticing, noticing);
        if (v == Progresso.Vez.DESCARTA) return;
        if (a.som != null) { if (v == Progresso.Vez.AGORA) Sons.play(a.som == Progresso.Som.FALHA ? Cue.FAIL : Cue.SENT); return; }
        if (!ready || a.fala == null || a.fala.trim().isEmpty()) return;
        if (v == Progresso.Vez.ESPERA) { notices.poe(a.fala, System.currentTimeMillis()); return; }
        sayNotice(a.fala);
    }
    private void sayNotice(String text) {
        turn++; seq = 0; lines.clear(); focus(); noticing = true; last = true; waiting = 1; String id = "t" + turn + ".a"; lines.put(id, text);
        tts.setPitch(1f); tts.setSpeechRate(1.08f);
        if (tts.speak(voiced(text), TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) { ErrLog.add("fala", "o serviço recusou o aviso"); noticing = false; waiting = 0; if (talking) done(); else unfocus(); }
    }
    /** The answer arrived: the notice being said stops now and the one waiting is dropped. */
    private void cutNotice() { noticing = false; notices.limpa(); turn++; if (tts != null) tts.stop(); waiting = 0; talking = false; saying = ""; envelope.reset(); Ear.unguard(); }
    /** Long texts go sentence by sentence: the first one starts sooner and stopping drops all the others. */
    private void say(String text) {
        if (text.length() > MAX) text = text.substring(0, MAX); int from = 0; while (from < text.length()) { int end = text.length(); if (end - from > 240) { int cut = AgentLogic.sentence(text.substring(from, Math.min(end, from + 900)), 0); if (cut > 0) end = from + cut; } line(text.substring(from, end)); from = end; }
    }
    private void line(String part) {
        if (part.trim().isEmpty()) return; String id = "t" + turn + "." + ++seq; lines.put(id, part); tts.setPitch(1f); tts.setSpeechRate(1.08f); waiting++;
        if (tts.speak(voiced(part), waiting == 1 && !answering ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, null, id) != TextToSpeech.SUCCESS) { waiting--; ErrLog.add("fala", "o serviço recusou a frase"); if (waiting == 0) { ready = false; fails = 0; open(); } } answering = true;
    }
    private void spoken(String id) {
        if (!mine(id)) return;
        if (noticing) { noticing = false; waiting = 0; String n = muted ? null : notices.tira(System.currentTimeMillis()); if (n != null) { sayNotice(n); return; } done(); return; }
        waiting = Math.max(0, waiting - 1); if (waiting > 0 || !last) return; done();
    }
    private void done() { boolean was = talking; clear(); if (was) endedAt = System.currentTimeMillis(); if (owner != null) owner.quiet(); }
    private void clear() { noticing = false; notices.limpa(); answering = false; talking = false; said = 0; waiting = 0; last = true; saying = ""; envelope.reset(); unfocus(); Ear.unguard(); }
    private void hush() { turn++; if (tts != null) tts.stop(); clear(); }
    /** Stops at once and drops the sentences still in line. @param heard whether the person asked for it, which gives the short sound. */
    void stop(boolean heard) { boolean was = talking || waiting > 0; muted = true; hush(); if (was && heard) Sons.play(Cue.CUT); if (owner != null) owner.quiet(); }
    /** The name was heard over the answer: the voice stops, what is left is dropped and the owner goes back to listening. */
    void called() { if (!talking || owner == null) return; Owner o = owner; muted = true; hush(); endedAt = System.currentTimeMillis(); Sons.play(Cue.NAME); o.called(); }
    /** The screen's own buttons act on what the screen said; a talk of the floating button is not theirs. */
    void mine(Owner o) { if (owner == null) owner = o; }

    /** Music lowers while OFOM speaks and comes back after. */
    private void focus() { if (focus != null) return; try { focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).build(); app.getSystemService(AudioManager.class).requestAudioFocus(focus); } catch (Exception ignored) {} }
    private void unfocus() { try { if (focus != null) app.getSystemService(AudioManager.class).abandonAudioFocusRequest(focus); } catch (Exception ignored) {} focus = null; }

    /* ---- Voices ---- */
    private String chosen() { return app.getSharedPreferences("nexus_ui", Context.MODE_PRIVATE).getString("tts_voice", ""); }
    void choose(String id) { app.getSharedPreferences("nexus_ui", Context.MODE_PRIVATE).edit().putString("tts_voice", id).apply(); use(id); }
    /** Portuguese voices installed in the tablet's speech engine. */
    private List<Voice> voices() {
        List<Voice> out = new ArrayList<>(); try { for (Voice v : tts.getVoices()) if ("pt".equals(v.getLocale().getLanguage()) && "BR".equals(v.getLocale().getCountry()) && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) out.add(v); } catch (Exception ignored) {}
        out.sort((a, b) -> a.getName().compareTo(b.getName())); return out;
    }
    private void use(String name) { if (tts != null && !name.isEmpty()) for (Voice v : voices()) if (v.getName().equals(name)) { tts.setVoice(v); return; } }
    JSONArray list() { JSONArray a = new JSONArray(); String c = chosen(); try { int n = 1; for (Voice v : voices()) a.put(new JSONObject().put("id", v.getName()).put("label", "Voz " + n++ + (v.isNetworkConnectionRequired() ? " · usa internet" : "")).put("chosen", v.getName().equals(c))); } catch (Exception ignored) {} return a; }
}
