package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Cues;
import com.aiuniverse.nexus.core.Cues.Cue;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.NoiseSuppressor;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

/** The hearing of NEXUS. One session at a time, each with a number: whatever arrives from an older one is thrown away. */
final class Ear {
    enum Mode { CMD, CONT, DICT, WAKE, TEST, BENCH, NOME }
    private final Context app; private final AiRouter router; private volatile BiConsumer<String,Object> out; private final Vocab vocab; private final SharedPreferences p;
    private final Handler ui = new Handler(Looper.getMainLooper()); private final ExecutorService net = Executors.newFixedThreadPool(2);
    private final AtomicInteger ids = new AtomicInteger(); private volatile int live; private volatile boolean finish; private SpeechRecognizer tablet; private volatile Thread mic; private AudioFocusRequest focus;
    /** Closed while a recording holds the microphone. One for the whole app: the screen and the floating button each have an Ear, and Android may give silence to a second capture. */
    private static final Object DOOR = new Object(); private static volatile java.util.concurrent.CountDownLatch busy = new java.util.concurrent.CountDownLatch(0); static volatile int clashes;
    private volatile boolean plain; // the usual source gave no sound: the common one goes first
    private volatile double lastNoise = -90; private volatile short[] kept; private volatile long keptAt; private final Map<String,Long> rest = new java.util.concurrent.ConcurrentHashMap<>(); private volatile Wake wake;

    Ear(Context c, AiRouter r, BiConsumer<String,Object> o) { app = c.getApplicationContext(); router = r; out = o; vocab = Vocab.get(c); p = vocab.prefs(); }
    /** Number the screen gave to the current listening. It goes back with every event, so the screen can refuse what belongs to a listening it has already cancelled. Main thread. */
    int turn; private volatile Runnable rescue;
    private static Ear one;
    /** The one hearing of the app. The screen and the floating button take turns: whoever starts a listening says where the words go. */
    static synchronized Ear get(Context c, AiRouter r) { if (one == null) { Sons.init(c); one = new Ear(c, r, (t, v) -> {}); } return one; }
    void to(BiConsumer<String,Object> o) { out = o; }
    boolean active() { return live != 0; }
    private boolean now(int id) { return live == id; }
    private void send(int id, String type, Object v) { ui.post(() -> { if (now(id)) out.accept(type, v); }); }
    private volatile boolean asleep; // only waiting for the name: a failure here is not a failure of a request
    private static volatile long silentAt = -1;
    private static long since(long t) { return t < 0 ? -1 : System.currentTimeMillis() - t; }
    /** The microphone is really open now. Going back to listen inside a conversation is softer than starting one, and after a silence it says nothing. */
    private void opened(Mode m) { if (m == Mode.WAKE || m == Mode.TEST || m == Mode.BENCH || m == Mode.NOME) return; Cue q = Cues.opening(Mouth.get(app).sinceEnd(), since(silentAt)); if (q != null) Sons.play(q, q == Cue.BACK ? .6f : 1f); }
    private static JSONObject o(Object... kv) { JSONObject j = new JSONObject(); try { for (int i = 0; i < kv.length; i += 2) j.put((String) kv[i], kv[i + 1] == null ? JSONObject.NULL : kv[i + 1]); } catch (Exception ignored) {} return j; }

    /* ---- Which engine ---- */
    private boolean online() { ConnectivityManager m = app.getSystemService(ConnectivityManager.class); NetworkCapabilities n = m == null ? null : m.getNetworkCapabilities(m.getActiveNetwork()); return n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED); } // Wi-Fi without internet is not internet
    /** Can the tablet itself understand speech without internet? Android may say yes with the Portuguese package missing: {@link #deaf} remembers that it failed. */
    private boolean alone() { return Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(app) && System.currentTimeMillis() - deaf > 600_000; }
    private volatile long deaf;
    private boolean resting(String k) { Long t = rest.get(k); return t != null && t > System.currentTimeMillis(); }
    private boolean key(String id) { return router.on(id) && !router.keyOf(id).isEmpty(); }
    private static final int DAY = 100, DAY_SECONDS = 7200;
    boolean groq() { return key("groq") && !(resting(Stt.TURBO) && resting(Stt.LARGE)) && Usage.today("groq", "voz") < DAY * 2 - 4 && Usage.secondsToday("groq", "voz") < DAY_SECONDS * 2 - 60; }
    private boolean gemini() { return key("gemini") && p.getBoolean("gemini_ok", false) && !resting("gemini"); }
    /** Device test only: takes the place of the tablet's speech service and receives the very listener it would talk to. Null in use. */
    static volatile java.util.function.Consumer<RecognitionListener> stand;
    private boolean androidReady() { return stand != null || SpeechRecognizer.isRecognitionAvailable(app) || Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(app); }
    /** "proprio": NEXUS records and sends to a speech service. "android": the tablet's own recognizer listens. */
    private boolean own(Mode m) {
        if (m == Mode.TEST || m == Mode.BENCH || m == Mode.WAKE || m == Mode.NOME) return true; String e = p.getString("engine", "auto"); if (!online()) return stand == null && Wake.installed(app) && !alone();
        if (e.equals("android") && androidReady()) return false; if (e.equals("gemini") && gemini()) return true; return groq() || !androidReady() && (gemini() || Wake.installed(app));
    }

    /* ---- Start and stop ---- */
    void start(Mode m, JSONObject extra) {
        stop(false); turn = extra == null ? 0 : extra.optInt("turn"); int id = ids.incrementAndGet(); live = id; finish = false; asleep = m == Mode.WAKE; if (m != Mode.WAKE) focus();
        // The previous recording (the name detector, or a tap right after another) must release the microphone first. It is asked here, not remembered by stop(), which the screen calls just before.
        if (own(m)) { Thread t = new Thread(() -> { try { record(id, m, extra); } catch (Throwable e) { ErrLog.add("voz", e); fail(id, "O microfone não respondeu. Verifique se outro aplicativo está usando."); } }, "nexus-voz"); t.setPriority(Thread.MAX_PRIORITY); mic = t; t.start(); }
        else if (androidReady()) { Thread t = new Thread(() -> { try { busy.await(1500, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) {} if (now(id)) listen(id, m, online(), new ArrayList<>(), 0, System.currentTimeMillis()); }, "nexus-voz"); mic = t; t.start(); } else fail(id, "Reconhecimento de voz indisponível. Use o teclado.");
    }
    /** Ends a dictation keeping what was said. */
    void finish() { int id = live; if (id == 0) return; finish = true; ui.post(() -> { if (now(id) && tablet != null) { try { tablet.stopListening(); } catch (Exception ignored) {} ui.postDelayed(() -> { Runnable r = rescue; if (now(id) && r != null) r.run(); }, 3000); } }); }
    void stop(boolean tell) { stop(tell, tell ? Cue.CLOSE : null); }
    /** @param sound heard only if a request was really being recorded; the end of the conversation is always heard */
    void stop(boolean tell, Cue sound) { if (live != 0 && !asleep || sound == Cue.BYE) Sons.play(sound); live = 0; finish = false; mic = null; if (Looper.myLooper() == Looper.getMainLooper()) quit(); else ui.post(this::quit); unfocus(); if (tell) { int was = turn; ui.post(() -> { int is = turn; turn = was; out.accept("voice_stop", "Microfone desativado"); turn = is; }); } }
    void close() { stop(false); net.shutdownNow(); Wake w = wake; if (w != null) w.close(); }
    private void quit() { rescue = null; if (tablet != null) { try { tablet.cancel(); tablet.destroy(); } catch (Exception ignored) {} tablet = null; } }
    private void end(int id, String type, Object v) { boolean waiting = asleep; ui.post(() -> { if (!now(id)) return; live = 0; quit(); unfocus(); if (type.equals("voice_silence")) silentAt = System.currentTimeMillis(); if (type.equals("voice_error") && !waiting) Sons.play(Cue.FAIL); else if (type.equals("voice_cancel")) Sons.play(Cue.CANCEL); out.accept(type, v); }); }
    private void fail(int id, String why) { end(id, "voice_error", why); }
    /** Music and videos pause while a request is being spoken, so they do not enter the transcription. */
    private void focus() { try { AudioManager a = app.getSystemService(AudioManager.class); focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE).build(); a.requestAudioFocus(focus); } catch (Exception ignored) {} }
    private void unfocus() { try { if (focus != null) app.getSystemService(AudioManager.class).abandonAudioFocusRequest(focus); } catch (Exception ignored) {} focus = null; }

    /* ---- Recording ---- */
    private AudioRecord open() {
        int min = AudioRecord.getMinBufferSize(VoiceLogic.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT); AudioRecord r = null;
        // VOICE_RECOGNITION asks the tablet for sound without automatic effects, which is what recognizers expect.
        for (int src : plain ? new int[]{MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_RECOGNITION} : new int[]{MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC}) try { r = new AudioRecord(src, VoiceLogic.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 2, VoiceLogic.RATE * 2)); if (r.getState() == AudioRecord.STATE_INITIALIZED) break; r.release(); r = null; } catch (SecurityException | IllegalArgumentException e) { r = null; }
        if (r == null) throw new IllegalStateException("microfone"); int want = p.getInt("input", 0); if (want != 0) for (AudioDeviceInfo d : app.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_INPUTS)) if (d.getId() == want) r.setPreferredDevice(d);
        // One noise filter at most, and only in a noisy room: over clean speech it removes consonants.
        String ns = p.getString("noise", "auto"); if (NoiseSuppressor.isAvailable() && (ns.equals("on") || ns.equals("auto") && lastNoise > -42)) try { NoiseSuppressor n = NoiseSuppressor.create(r.getAudioSessionId()); if (n != null) n.setEnabled(true); } catch (Exception ignored) {} return r;
    }
    private static final class Buf { short[] d = new short[VoiceLogic.RATE * 12]; int n; void add(short[] f, int k) { if (n + k > d.length) d = Arrays.copyOf(d, d.length * 2); System.arraycopy(f, 0, d, n, k); n += k; } short[] cut() { return Arrays.copyOf(d, n); } }

    private void record(int id, Mode mode, JSONObject extra) throws Exception {
        java.util.concurrent.CountDownLatch mine = new java.util.concurrent.CountDownLatch(1); AudioRecord r;
        synchronized (DOOR) { busy.await(1500, TimeUnit.MILLISECONDS); if (!now(id)) return; if (busy.getCount() > 0) clashes++; r = open(); busy = mine; }
        long began = System.currentTimeMillis(); VoiceLogic.Vad vad = new VoiceLogic.Vad(); why = "parado"; heardAt = -1; short[] f = new short[VoiceLogic.FRAME]; java.util.ArrayDeque<short[]> before = new java.util.ArrayDeque<>();
        try {
            r.startRecording(); if (r.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { fail(id, "O microfone está em uso por outro aplicativo."); return; }
            send(id, "voice_start", o("mode", mode.name().toLowerCase(java.util.Locale.ROOT), "engine", mode == Mode.WAKE ? "local" : "proprio", "sid", id)); opened(mode); boolean called = false;
            if (mode == Mode.NOME) { ensinarNome(id, r, vad, f, before); return; }
            if (mode == Mode.WAKE) { if (!waitName(id, r, vad, f, before)) return; called = true; asleep = false; focus(); Lat.mark("asked"); send(id, "voice_awake", ""); mode = Mode.CONT; }
            if (online()) net.execute(() -> { if (groq()) try { java.net.HttpURLConnection c = Http.open("https://api.groq.com/"); c.setRequestMethod("HEAD"); c.setConnectTimeout(4000); c.setReadTimeout(4000); c.getResponseCode(); try (java.io.InputStream in = c.getErrorStream() != null ? c.getErrorStream() : c.getInputStream()) { while (in != null && in.read() != -1) { } } } catch (Exception ignored) {} });
            speech(id, mode, extra, r, vad, f, before, called, began);
        } finally { try { r.stop(); } catch (Exception ignored) {} r.release(); mine.countDown(); lastNoise = vad.noise();
            // One line per listening, so a problem on the tablet can be read in Ajustes, Relatório de erros. Only numbers.
            if (mode != Mode.WAKE || !why.equals("parado")) ErrLog.add("voz", mode.name().toLowerCase(java.util.Locale.ROOT) + " · " + (System.currentTimeMillis() - began) / 100 / 10.0 + " s · ruído " + Math.round(vad.noise()) + " dB · voz " + Math.round(vad.voiceLevel()) + " dB · pico " + Math.round(20 * Math.log10(vad.peak + 1e-9)) + " dB · começou a ouvir " + (heardAt < 0 ? "nunca" : heardAt + " ms") + " · fim: " + why); }
    }
    /* ---- FOM INTERRUPT: the name over OFOM's own answer ---- */
    private volatile int guarding; private static final int LOUD = 3; static volatile int calls; static volatile String guardNote = "";
    /** Starts with the answer and ends with it. Off without the local detector, without the permission, or by choice; then the touch still interrupts. */
    static void guard(Context c) { Ear e = one; if (e == null || !e.p.getBoolean("cut", true) || !Wake.installed(c) || c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED || !MainActivity.resumed && VoiceChat.live == null) return; e.watch(); }
    static void unguard() { Ear e = one; if (e != null) e.guarding = 0; }
    private void watch() {
        if (live != 0 && !asleep || guarding != 0) return; int g = ids.incrementAndGet(); guarding = g;
        Thread t = new Thread(() -> { java.util.concurrent.CountDownLatch mine = new java.util.concurrent.CountDownLatch(1); AudioRecord r = null; AcousticEchoCanceler eco = null; NoiseSuppressor ns = null; boolean open = false;
            try {
                synchronized (DOOR) { busy.await(1500, TimeUnit.MILLISECONDS); if (guarding != g || live != 0 || busy.getCount() > 0) return; r = beside(); busy = mine; open = true; }
                // The tablet subtracts what its own speaker plays. What is left is judged by the text being spoken and by the loudness.
                if (AcousticEchoCanceler.isAvailable() && (eco = AcousticEchoCanceler.create(r.getAudioSessionId())) != null) eco.setEnabled(true); if (NoiseSuppressor.isAvailable() && (ns = NoiseSuppressor.create(r.getAudioSessionId())) != null) ns.setEnabled(true);
                r.startRecording(); Wake w = wake; if (w == null) wake = w = new Wake(app); w.reset(); VoiceLogic.Over over = new VoiceLogic.Over(LOUD); short[] f = new short[VoiceLogic.FRAME]; Mouth m = Mouth.get(app);
                while (guarding == g && live == 0) {
                    int n = r.read(f, 0, f.length); if (n < 0) throw new IllegalStateException("leitura " + n); if (n == 0) continue; over.add(f, n);
                    if (!w.feed(f, n)) continue; w.reset(); if (VoiceLogic.soundsLikeName(m.saying()) || !over.louder()) { guardNote = "ignorado: a própria voz"; continue; }
                    calls++; guardNote = "nome ouvido"; ErrLog.add("voz", "FOM ouvido sobre a resposta · eco " + (eco != null ? "tratado pelo tablet" : "sem tratamento")); guarding = 0; ui.post(m::called); return;
                }
            } catch (Throwable e) { guardNote = String.valueOf(e); ErrLog.add("voz: interrupção pelo nome", e); }
            finally { if (guarding == g) guarding = 0; if (eco != null) eco.release(); if (ns != null) ns.release(); if (r != null) { try { r.stop(); } catch (Exception ignored) {} r.release(); } if (open) mine.countDown(); } }, "nexus-interrupcao"); t.start();
    }
    /** The source for calls asks the tablet for its echo treatment. */
    private AudioRecord beside() {
        int min = AudioRecord.getMinBufferSize(VoiceLogic.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        for (int src : new int[]{MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.VOICE_RECOGNITION}) try { AudioRecord r = new AudioRecord(src, VoiceLogic.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 2, VoiceLogic.RATE)); if (r.getState() == AudioRecord.STATE_INITIALIZED) return r; r.release(); } catch (SecurityException | IllegalArgumentException ignored) {}
        throw new IllegalStateException("microfone");
    }
    /* ---- The name in the owner's voice: only the shape of the sound is kept, on the tablet, never the sound ---- */
    private volatile List<float[][]> nomes; static final int EXEMPLOS = 5;
    private synchronized List<float[][]> nomes() {
        if (nomes == null) { List<float[][]> l = new ArrayList<>(); try { JSONArray a = new JSONArray(p.getString("nome_voz", "[]")); for (int i = 0; i < a.length(); i++) { JSONArray x = a.getJSONArray(i); float[][] m = new float[x.length()][]; for (int j = 0; j < m.length; j++) { JSONArray y = x.getJSONArray(j); m[j] = new float[y.length()]; for (int k = 0; k < m[j].length; k++) m[j][k] = (float) y.getDouble(k); } l.add(m); } } catch (Exception e) { l.clear(); } nomes = l; } return nomes;
    }
    private synchronized void guardaNomes(List<float[][]> l) { JSONArray a = new JSONArray(); try { for (float[][] m : l) { JSONArray x = new JSONArray(); for (float[] v : m) { JSONArray y = new JSONArray(); for (float z : v) y.put(Math.round(z * 1000) / 1000.0); x.put(y); } a.put(x); } } catch (org.json.JSONException e) { return; } p.edit().putString("nome_voz", a.toString()).apply(); nomes = l; }
    void esquecerNome() { guardaNomes(new ArrayList<>()); }
    /** Can wait for the name: with the offline model, with the owner's examples, or both. */
    private boolean sabeNome() { return Wake.installed(app) || nomes().size() >= 3; }
    /** One utterance at a time, with a little of what came before it. */
    private static final class Fala { private final Buf b = new Buf(); private int voz, calado; private boolean aberta;
        /** @return the whole utterance when it has just ended */ short[] ouve(short[] f, int n, boolean v, java.util.ArrayDeque<short[]> before) {
            if (!aberta) { if (!v) return null; aberta = true; voz = calado = 0; b.n = 0; for (short[] x : tail(before, 12)) b.add(x, x.length); }
            b.add(f, n); if (v) { voz++; calado = 0; } else calado++; if (voz > 60) { if (calado >= 12) aberta = false; return null; } if (calado < 12) return null; aberta = false; return voz < 4 ? null : b.cut(); } }
    private void ensinarNome(int id, AudioRecord r, VoiceLogic.Vad vad, short[] f, java.util.ArrayDeque<short[]> before) throws Exception {
        List<float[][]> ex = new ArrayList<>(); Fala fala = new Fala(); long t0 = System.currentTimeMillis(); send(id, "voice_nome", o("n", 0, "of", EXEMPLOS)); why = "ensinar o nome";
        while (now(id) && ex.size() < EXEMPLOS) { int n = r.read(f, 0, f.length); if (n <= 0) { if (n < 0) throw new IllegalStateException("leitura " + n); continue; } if (System.currentTimeMillis() - t0 > 60_000) { end(id, "voice_nome", o("fim", true, "ok", false)); return; }
            before.add(Arrays.copyOf(f, n)); while (before.size() > 90) before.poll(); short[] w = fala.ouve(f, n, vad.add(f, n), before); if (w == null) continue; float[][] m = VozNome.marca(w); if (m == null) { send(id, "voice_nome", o("n", ex.size(), "of", EXEMPLOS, "de_novo", true)); continue; } ex.add(m); send(id, "voice_nome", o("n", ex.size(), "of", EXEMPLOS)); }
        if (!now(id)) return; double media = VozNome.limite(ex, 1); float[][] fora = null; double pior = 0; for (float[][] x : ex) { List<float[][]> o = new ArrayList<>(ex); o.remove(x); double d = VozNome.nota(x, o); if (d > pior) { pior = d; fora = x; } } if (pior > 1.35 * media) ex.remove(fora); // a cough is not an example
        guardaNomes(ex); end(id, "voice_nome", o("fim", true, "ok", true));
    }
    /** Local listening for the name; nothing leaves the tablet before it is heard. */
    private boolean waitName(int id, AudioRecord r, VoiceLogic.Vad vad, short[] f, java.util.ArrayDeque<short[]> before) throws Exception {
        boolean modelo = Wake.installed(app); List<float[][]> meus = nomes(); double limite = VozNome.limite(meus, 1.12); Fala fala = new Fala();
        Wake w = wake; if (w == null) { wake = w = new Wake(app); } if (modelo) w.reset(); int hot = 0; long tick = System.currentTimeMillis(), cpu = 0, heard = 0;
        while (now(id)) { int n = r.read(f, 0, f.length); if (n <= 0) { if (n < 0) throw new IllegalStateException("leitura " + n); continue; } before.add(Arrays.copyOf(f, n)); while (before.size() > 90) before.poll(); // 2.7 s
            boolean v = vad.add(f, n); short[] so = fala.ouve(f, n, v, before);
            // The name alone: the owner's own examples decide; without them, a small vocabulary of short words.
            if (so != null) { long t = System.nanoTime(); boolean sim = meus.size() >= 3 ? VozNome.nota(VozNome.marca(so), meus) <= limite : modelo && so.length < VoiceLogic.RATE * 17 / 10 && w.alone(so); cpu += System.nanoTime() - t; if (sim) return true; }
            if (!modelo) continue;
            if (v) { if (hot == 0) for (short[] x : tail(before, 12)) w.feed(x, x.length); hot = 24; } if (hot == 0) continue; hot--; heard += 30; long t = System.nanoTime(); if (w.feed(f, n)) return true; cpu += System.nanoTime() - t; if (hot == 0) w.reset();
            if (System.currentTimeMillis() - tick > 60_000) { p.edit().putInt("wake_load", (int) (cpu / 600_000)).apply(); tick = System.currentTimeMillis(); cpu = 0; } }
        return false;
    }
    private static List<short[]> tail(java.util.ArrayDeque<short[]> d, int n) { List<short[]> l = new ArrayList<>(d); return l.subList(Math.max(0, l.size() - 1 - n), Math.max(0, l.size() - 1)); }

    private volatile String why = ""; private volatile long heardAt = -1;
    private static final class Part { final int seq; final long from; final CompletableFuture<Stt.Heard> heard = new CompletableFuture<>(); int speech; Part(int s, long f) { seq = s; from = f; } }

    private void speech(int id, Mode mode, JSONObject extra, AudioRecord r, VoiceLogic.Vad vad, short[] f, java.util.ArrayDeque<short[]> before, boolean called, long began) throws Exception {
        boolean dict = mode == Mode.DICT; int pause = p.getInt("pause", 0); int endMs = dict ? 700 : mode == Mode.CONT ? 1150 + pause : 850 + pause, waitMs = mode == Mode.TEST || mode == Mode.BENCH ? 9000 : 7000;
        VoiceLogic.Turn turn = new VoiceLogic.Turn(endMs, dict ? 60_000 : waitMs, dict ? 27_000 : 28_000); Buf a = new Buf(); List<Part> parts = new ArrayList<>(); long ms = 0, lastLevel = 0, from = 0, doneAt = 0; double peakLevel = -90;
        if (called) { for (short[] x : before) a.add(x, x.length); for (int i = 0; i < 6; i++) turn.add(true, 30); before.clear(); }
        int state = 0, still = 0; boolean greet = called; // 0 hearing, 1 sentence closed: waits for the text and accepts more speech meanwhile
        while (now(id)) {
            int n = r.read(f, 0, f.length); if (n <= 0) { if (n < 0) throw new IllegalStateException("leitura " + n); continue; } ms += 30;
            boolean ring = Sons.ringing(); if (ring) Arrays.fill(f, 0, n, (short) 0); boolean v = !ring && vad.add(f, n); if (!ring) peakLevel = Math.max(peakLevel, vad.level); // the app's own sound is not speech
            // The name was heard. Whoever goes straight on with the request is not interrupted by a sound; whoever stops to wait hears that it was understood.
            if (greet) { still = v ? 0 : still + 1; if (ms > 1500 || state != 0) greet = false; else if (still >= 6) { greet = false; Sons.play(Cue.NAME, .8f); } }
            long t = System.currentTimeMillis(); if (t - lastLevel > 140) { lastLevel = t; send(id, "voice_level", o("v", (int) Math.max(0, Math.min(100, (vad.level - vad.noise()) * 3)), "db", (int) vad.level, "noise", (int) vad.noise(), "ms", ms)); }
            if (state == 0) {
                if (!turn.began()) { before.add(Arrays.copyOf(f, n)); while (before.size() > (ms < 1800 ? 34 : 14)) before.poll(); } else a.add(f, n); // at the start the room is still being measured: keeps 1 s, so the first word is whole
                if (ms == 1500 && vad.peak < 2.0 / 32768) { why = "microfone mudo"; if (!plain) { plain = true; ui.post(() -> { if (now(id)) start(mode, extra); }); return; } plain = false; fail(id, "O Android não está entregando o som do microfone ao NEXUS. Feche outros apps que usam o microfone e tente de novo."); return; }
                boolean was = turn.began(); VoiceLogic.Turn.State s = turn.add(v, 30); if (!was && turn.began()) { if (heardAt < 0) heardAt = ms; from = Math.max(0, ms - before.size() * 30L); for (short[] x : before) a.add(x, x.length); before.clear(); }
                if (!turn.began() && was) { a = new Buf(); }
                boolean close = s == VoiceLogic.Turn.State.DONE; if (dict) close = turn.began() && (turn.silence() >= endMs && a.n > VoiceLogic.RATE * 11 || turn.silence() >= 2500 || a.n >= VoiceLogic.RATE * 24 && turn.silence() >= 150 || s == VoiceLogic.Turn.State.DONE && a.n >= VoiceLogic.RATE * 27);
                if (finish) { if (turn.began() && turn.speech() > 120) { close = true; why = "toque"; } else if (parts.isEmpty()) { why = "toque sem fala"; end(id, "voice_cancel", ""); return; } else { commit(id, mode, called, extra, parts, vad, peakLevel, null, r); return; } }
                if (s == VoiceLogic.Turn.State.NOTHING) { why = "não ouviu fala"; if (parts.isEmpty()) { end(id, mode == Mode.TEST ? "voice_error" : "voice_silence", "Não ouvi nada."); return; } commit(id, mode, called, extra, parts, vad, peakLevel, null, r); return; }
                if (dict && ms > 600_000) { finish = true; continue; } if (!close) continue; if (why.equals("parado")) why = s == VoiceLogic.Turn.State.DONE && turn.silence() < endMs ? "limite de tempo" : "silêncio";
                if (mode == Mode.CMD || mode == Mode.CONT) { Lat.mark("asked"); net.execute(router::warm); Sons.play(Cue.HEARD); send(id, "voice_processing", ""); }
                Part q = new Part(parts.size(), from); q.speech = turn.speech(); parts.add(q); short[] pcm = a.cut(); if (mode == Mode.BENCH || mode == Mode.TEST) { commit(id, mode, called, extra, parts, vad, peakLevel, pcm, r); return; }
                if (!dict) { kept = pcm; keptAt = t; } String hintBefore = parts.size() > 1 ? soFar(parts) : ""; net.execute(() -> { try { q.heard.complete(hear(pcm, q.speech, hintBefore, dict)); } catch (Throwable e) { q.heard.completeExceptionally(e); } });
                if (dict) q.heard.whenComplete((h, e) -> send(id, "voice_partial", o("text", soFar(parts), "sid", id, "seq", q.seq))); a = new Buf(); turn = new VoiceLogic.Turn(endMs, dict ? 60_000 : waitMs, dict ? 27_000 : 28_000);
                if (dict) { if (finish) { commit(id, mode, called, extra, parts, vad, peakLevel, null, r); return; } } else { state = 1; doneAt = 0; }
            } else {
                // The sentence closed, but the person may only have paused to think: speech that returns becomes the next piece, in order.
                if (!turn.began()) { before.add(Arrays.copyOf(f, n)); while (before.size() > 14) before.poll(); } if (v) { state = 0; turn.add(true, 30); from = Math.max(0, ms - before.size() * 30L); for (short[] x : before) a.add(x, x.length); before.clear(); send(id, "voice_more", ""); continue; }
                Part q = parts.get(parts.size() - 1); if (!q.heard.isDone()) { if (finish) { commit(id, mode, called, extra, parts, vad, peakLevel, null, r); return; } continue; } if (finish) { commit(id, mode, called, extra, parts, vad, peakLevel, null, r); return; } if (doneAt == 0) { doneAt = t; if (!q.heard.isCompletedExceptionally() && VoiceLogic.unfinished(q.heard.join().text) && parts.size() < 8) send(id, "voice_more", "Pode continuar…"); }
                boolean open = !q.heard.isCompletedExceptionally() && VoiceLogic.unfinished(q.heard.join().text) && parts.size() < 8; if (open && t - doneAt < 2600) continue; commit(id, mode, called, extra, parts, vad, peakLevel, null, r); return;
            }
        }
    }
    private String soFar(List<Part> parts) { List<VoiceLogic.Piece> l = new ArrayList<>(); for (Part q : new ArrayList<>(parts)) if (q.heard.isDone()) { String t; try { t = q.heard.join().text; } catch (Exception e) { t = "[trecho não entendido]"; } l.add(new VoiceLogic.Piece(q.seq, q.from, t)); } return VoiceLogic.join(l); }

    /** The microphone closes first; the text is delivered once, with where it came from. */
    private void commit(int id, Mode mode, boolean called, JSONObject extra, List<Part> parts, VoiceLogic.Vad vad, double peak, short[] pcm, AudioRecord r) {
        try { r.stop(); } catch (Exception ignored) {} if (mode == Mode.BENCH) { compare(id, pcm, extra); return; }
        if (mode == Mode.DICT) { Sons.play(Cue.HEARD); send(id, "voice_processing", ""); } Stt.Heard one = null; Exception bad = null; double conf = 2; long ms = 0;
        if (mode == Mode.TEST) try { one = hear(pcm, parts.get(0).speech, "", false); parts.get(0).heard.complete(one); } catch (Exception e) { bad = e; parts.get(0).heard.completeExceptionally(e); }
        List<Part> good = new ArrayList<>(); for (Part q : parts) try { Stt.Heard h = q.heard.get(60, TimeUnit.SECONDS); one = h; good.add(q); if (h.conf >= 0) conf = Math.min(conf, h.conf); ms += h.ms; } catch (Exception e) { bad = e.getCause() instanceof Exception ? (Exception) e.getCause() : e; }
        if (!now(id)) return; if (called && (good.isEmpty() || soFar(parts).trim().isEmpty())) { end(id, "voice_called", ""); return; } // the name was heard, the request was not: asks for it
        if (good.isEmpty()) { end(id, "voice_error", "Não consegui entender agora: " + AiRouter.safe(bad == null ? new Exception() : bad) + (kept != null ? ". Toque em “Tentar de novo”." : ".")); return; }
        String raw = soFar(parts).trim(); if (conf > 1) conf = -1; if (raw.isEmpty()) { end(id, "voice_silence", "Não ouvi nada."); return; }
        if (mode == Mode.TEST) { VoiceLogic.Fixed x = vocab.fix(raw); end(id, "voice_test", o("raw", raw, "text", x.text, "changes", new JSONArray(x.changes), "engine", one.engine, "ms", ms, "conf", conf < 0 ? null : Math.round(conf * 100), "noise", Math.round(vad.noise()), "voice", Math.round(peak), "saturated", vad.saturated(), "effects", effects())); return; }
        deliver(id, mode, raw, Collections.singletonList(raw), conf, one.engine, ms);
    }
    /** From what was heard to what is sent: raw text, repaired text and doubts travel together. */
    private void deliver(int id, Mode mode, String raw, List<String> hyps, double conf, String engine, long ms) {
        VoiceLogic.Fixed x = vocab.fix(raw); if (x.text.trim().isEmpty()) x.text = raw; if (mode == Mode.DICT) x.text = VoiceLogic.marks(x.text); boolean doubt = mode != Mode.DICT && VoiceLogic.doubtful(x.text, conf, hyps, x.doubts); if (Lat.since("asked") < 9000) Lat.add("voz", Lat.since("asked"));
        JSONArray alts = new JSONArray(); for (String h : hyps) if (!h.equals(raw) && alts.length() < 4) alts.put(h); JSONObject r = o("sid", id, "text", x.text.length() > 12000 ? x.text.substring(0, 12000) : x.text, "raw", raw, "engine", engine, "ms", ms, "conf", conf < 0 ? null : Math.round(conf * 100), "changes", new JSONArray(x.changes), "alts", alts, "doubt", doubt, "doubts", new JSONArray(x.doubts), "mode", mode.name().toLowerCase(java.util.Locale.ROOT));
        vocab.log(o("at", System.currentTimeMillis(), "raw", raw.length() > 600 ? raw.substring(0, 600) : raw, "text", x.text.length() > 600 ? x.text.substring(0, 600) : x.text, "engine", engine, "ms", ms, "conf", conf < 0 ? null : Math.round(conf * 100))); end(id, "voice_result", r);
    }

    /* ---- From sound to text: one service at a time, never a paid one ---- */
    private Stt.Heard hear(short[] pcm, int speechMs, String before, boolean dict) throws Exception {
        byte[] wav = Stt.wav(pcm, pcm.length, Stt.gain(pcm, pcm.length)); String hint = Stt.hint(vocab.all(), before); Exception last = null; String e = p.getString("engine", "auto");
        List<String> order = new ArrayList<>(); if (online()) { if (e.equals("gemini") && gemini()) order.add("gemini"); if (key("groq")) { order.add(Stt.TURBO); order.add(Stt.LARGE); } if (gemini() && !order.contains("gemini")) order.add("gemini"); } if (p.getBoolean("file_ok", true) && androidReady() && (online() || alone())) order.add("android"); if (Wake.installed(app)) order.add("local");
        for (String m : order) { if (resting(m)) continue;
            try { Stt.Heard h = m.equals("gemini") ? Stt.gemini(router.keyOf("gemini"), wav, hint) : m.equals("android") ? fromAndroid(pcm, true) : m.equals("local") ? fromLocal(pcm) : Stt.groq(router.keyOf("groq"), m, wav, speechMs, hint);
                // A weak reading asks the larger Whisper once, on the same service, and keeps the surer one.
                if (m.equals(Stt.TURBO) && !dict && !h.text.isEmpty() && h.conf >= 0 && h.conf < .52 && !resting(Stt.LARGE)) try { Stt.Heard b = Stt.groq(router.keyOf("groq"), Stt.LARGE, wav, speechMs, hint); if (b.conf > h.conf && !b.text.isEmpty()) h = b; } catch (Exception ignored) {} return h; }
            catch (Stt.Limit x) { rest.put(m, System.currentTimeMillis() + x.waitMs); last = x; } catch (InterruptedException x) { throw x; } catch (Exception x) { last = x; if (!m.equals("android") && !m.equals("local")) rest.put(m, System.currentTimeMillis() + 20_000); } }
        throw last == null ? new IllegalStateException("nenhum serviço de voz disponível") : last;
    }
    void retry() { short[] k = kept; if (k == null || System.currentTimeMillis() - keptAt > 120_000) { out.accept("voice_error", "A gravação já foi descartada. Fale de novo."); return; } stop(false); int id = ids.incrementAndGet(); live = id; rest.clear(); send(id, "voice_processing", ""); net.execute(() -> { try { Stt.Heard h = hear(k, k.length / 16, "", false); if (h.text.isEmpty()) end(id, "voice_silence", "Não ouvi nada."); else deliver(id, Mode.CMD, h.text, Collections.singletonList(h.text), h.conf, h.engine, h.ms); } catch (Exception e) { fail(id, "Ainda não consegui: " + AiRouter.safe(e) + "."); } }); }
    /** Recordings live only in memory and are dropped after two minutes at most. */
    void forget() { if (kept != null && System.currentTimeMillis() - keptAt > 120_000) kept = null; }
    void drop() { kept = null; vocab.clearLog(); }
    private Stt.Heard fromLocal(short[] pcm) throws Exception { long t = System.currentTimeMillis(); Wake w = wake; if (w == null) wake = w = new Wake(app); Stt.Heard h = new Stt.Heard(); h.text = w.transcribe(pcm); h.engine = "Local (sem internet)"; h.conf = .45; h.ms = System.currentTimeMillis() - t; Usage.add("tablet", "voz", 0, pcm.length / 16000.0, true); return h; }

    /* ---- The tablet's own recognizer ---- */
    private Intent request(boolean partial, boolean biased, int endMs) {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR").putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.getPackageName()).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, biased ? 5 : 1).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, partial);
        if (endMs > 0) i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, endMs).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, endMs);
        if (Build.VERSION.SDK_INT >= 33 && biased) { List<String> w = vocab.all(); i.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, new ArrayList<>(w.subList(0, Math.min(60, w.size())))); i.putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY); } return i;
    }
    private SpeechRecognizer make(boolean network) { boolean dev = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(app); return (!network || !SpeechRecognizer.isRecognitionAvailable(app)) && dev ? SpeechRecognizer.createOnDeviceSpeechRecognizer(app) : SpeechRecognizer.createSpeechRecognizer(app); }

    /** Live listening. Partial text is only a preview that each update replaces; pieces join in the order of the sessions. */
    private void listen(int id, Mode mode, boolean network, List<VoiceLogic.Piece> had, int seq, long began) {
        ui.post(() -> {
            if (!now(id)) return; quit(); long from = System.currentTimeMillis();
            try {
                SpeechRecognizer s = make(network); tablet = s;
                RecognitionListener ears = new RecognitionListener() {
                    boolean over; private boolean mine() { return now(id) && tablet == s && !over; }
                    // The words already shown. Some recognizers end with an error, an empty final text or silence after giving only previews: what was heard is then used, never thrown away.
                    String shown = ""; int previews; long sign = System.currentTimeMillis();
                    { rescue = () -> { if (mine()) take("sem texto final"); }; ui.postDelayed(new Runnable() { public void run() { if (!mine()) return; if (System.currentTimeMillis() - sign > 12_000) take("reconhecedor parou de responder"); else ui.postDelayed(this, 1500); } }, 1500); }
                    private void note(String how) { ErrLog.add("voz", mode.name().toLowerCase(java.util.Locale.ROOT) + " · android · " + (System.currentTimeMillis() - began) / 100 / 10.0 + " s · prévias " + previews + " · fim: " + how); }
                    private void take(String how) {
                        over = true; List<VoiceLogic.Piece> l = new ArrayList<>(had); if (!shown.trim().isEmpty()) l.add(new VoiceLogic.Piece(seq, from, shown)); note(how + (l.isEmpty() ? "" : "; usei a prévia"));
                        if (l.isEmpty()) { end(id, finish ? "voice_cancel" : "voice_silence", "Não ouvi nada."); return; }
                        if (mode == Mode.DICT && !finish && System.currentTimeMillis() - began < 600_000) { listen(id, mode, network, l, seq + 1, began); return; } done(l, shown, null);
                    }
                    public void onReadyForSpeech(Bundle b) { sign = System.currentTimeMillis(); if (mine() && had.isEmpty()) opened(mode); if (mine()) out.accept("voice_start", o("mode", mode.name().toLowerCase(java.util.Locale.ROOT), "engine", "android", "sid", id)); }
                    public void onBeginningOfSpeech() {} public void onBufferReceived(byte[] x) {} public void onEvent(int t, Bundle b) {}
                    private long last; public void onRmsChanged(float db) { long t = sign = System.currentTimeMillis(); if (mine() && t - last > 140) { last = t; out.accept("voice_level", o("v", (int) Math.max(0, Math.min(100, (db + 2) * 8)), "ms", t - began)); } }
                    public void onEndOfSpeech() { sign = System.currentTimeMillis(); ui.postDelayed(() -> { if (mine()) take("sem texto final"); }, 5000); if (mine() && mode != Mode.DICT) { Lat.mark("asked"); net.execute(router::warm); Sons.play(Cue.HEARD); out.accept("voice_processing", ""); } }
                    public void onPartialResults(Bundle b) { if (!mine()) return; sign = System.currentTimeMillis(); ArrayList<String> h = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); if (h == null || h.isEmpty() || h.get(0) == null || h.get(0).trim().isEmpty()) return; shown = h.get(0); previews++; List<VoiceLogic.Piece> l = new ArrayList<>(had); l.add(new VoiceLogic.Piece(seq, from, h.get(0))); out.accept("voice_partial", o("text", VoiceLogic.join(l), "sid", id, "seq", seq)); }
                    public void onError(int e) {
                        if (!mine()) return; if (!shown.trim().isEmpty()) { take("código " + e); return; } over = true;
                        // A recognizer still busy with the previous listening gets a moment before this becomes an error.
                        if ((e == SpeechRecognizer.ERROR_CLIENT || e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || e == 11) && !finish && had.isEmpty() && System.currentTimeMillis() - began < 4000) { ui.postDelayed(() -> listen(id, mode, network, had, seq, began), 450); return; }
                        note("código " + e); boolean quiet = e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT; boolean net = e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == SpeechRecognizer.ERROR_SERVER || e == 13 || e == 12;
                        if (finish && had.isEmpty()) { end(id, "voice_cancel", ""); return; } if (quiet || finish) { if (mode == Mode.DICT && !finish && System.currentTimeMillis() - began < 600_000 && (had.isEmpty() ? System.currentTimeMillis() - began < 60_000 : System.currentTimeMillis() - had.get(had.size() - 1).fromMs < 90_000)) { listen(id, mode, network, had, seq, began); return; } if (!had.isEmpty()) { done(had, had.get(had.size() - 1).text, null); return; } end(id, "voice_silence", "Não ouvi nada."); return; }
                        // The other service of the tablet gets one chance.
                        if (net && seq == 0 && System.currentTimeMillis() - began < 12_000) { listen(id, mode, !network, had, seq, began - 12_000); return; } if (!had.isEmpty()) { done(had, "", null); return; }
                        // No internet and no Portuguese package: the small recognizer of the name detector takes the request instead of losing it.
                        if (net && !online()) { deaf = System.currentTimeMillis(); if (Wake.installed(app)) { int was = turn; start(mode, o("turn", was)); return; } }
                        fail(id, e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || e == SpeechRecognizer.ERROR_AUDIO ? "O microfone está em uso. Tente de novo em um instante." : net ? "Sem internet eu ainda não consigo ouvir. Pelo teclado, os comandos do tablet funcionam. Para falar sem internet, instale o Detector do nome em Ajustes, Voz e áudio." : "Não consegui reconhecer a fala (código " + e + ").");
                    }
                    public void onResults(Bundle b) {
                        if (!mine()) return; over = true; Usage.add("android", "voz", 0, (System.currentTimeMillis() - from) / 1000.0, true); ArrayList<String> h = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); float[] c = b.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES); if (h == null || h.isEmpty()) { onErrorQuiet(); return; }
                        int k = VoiceLogic.choose(h, c, vocab.all(), vocab.common()); String t = VoiceLogic.fuller(h.get(k), shown); note(t.equals(h.get(k)) ? "ok" : "texto final incompleto; usei a prévia"); List<VoiceLogic.Piece> l = new ArrayList<>(had); if (!t.trim().isEmpty()) l.add(new VoiceLogic.Piece(seq, from, t));
                        if (!finish && (mode == Mode.DICT && System.currentTimeMillis() - began < 600_000 || mode != Mode.DICT && VoiceLogic.unfinished(t) && seq < 6)) { out.accept("voice_partial", o("text", VoiceLogic.join(l), "sid", id, "seq", seq)); out.accept("voice_more", mode == Mode.DICT ? "" : "Pode continuar…"); listen(id, mode, network, l, seq + 1, began); return; }
                        if (l.isEmpty()) { onErrorQuiet(); return; } done(l, t, l.size() == 1 ? new Object[]{h, c, k} : null);
                    }
                    private void onErrorQuiet() { over = false; onError(SpeechRecognizer.ERROR_NO_MATCH); }
                    @SuppressWarnings("unchecked") private void done(List<VoiceLogic.Piece> l, String t, Object[] x) { double cf = -1; List<String> hy = new ArrayList<>(); if (x != null) { hy = (List<String>) x[0]; float[] c = (float[]) x[1]; int k = (Integer) x[2]; if (c != null && k < c.length && c[k] > 0) cf = c[k]; } deliver(id, mode, VoiceLogic.join(l), hy, cf, network ? "Android" : "Android (sem internet)", Math.max(0, Lat.since("asked") < 60_000 ? Lat.since("asked") : 0)); }
                };
                if (stand != null) { stand.accept(ears); return; } s.setRecognitionListener(ears); s.startListening(request(true, true, mode == Mode.CMD ? 1100 : 1800));
            } catch (Exception e) { fail(id, "Reconhecimento indisponível neste aparelho."); }
        });
    }
    /** A recording handed to the tablet's recognizer (Android 13); some speech apps ignore it, and then this path is switched off. */
    private Stt.Heard fromAndroid(short[] pcm, boolean better) throws Exception {
        if (Build.VERSION.SDK_INT < 33) throw new IllegalStateException("sem suporte neste Android"); long t0 = System.currentTimeMillis(); CompletableFuture<Object> got = new CompletableFuture<>(); ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe(); SpeechRecognizer[] s = {null};
        Thread w = new Thread(() -> { byte[] b = Arrays.copyOfRange(Stt.wav(pcm, pcm.length, 1), 44, 44 + pcm.length * 2); try (java.io.OutputStream o = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) { o.write(b); o.write(new byte[32000]); } catch (Exception ignored) {} }, "nexus-voz-envio");
        ui.post(() -> { try { s[0] = make(online()); s[0].setRecognitionListener(new RecognitionListener() { public void onReadyForSpeech(Bundle b) {} public void onBeginningOfSpeech() {} public void onRmsChanged(float f) {} public void onBufferReceived(byte[] b) {} public void onEndOfSpeech() {} public void onPartialResults(Bundle b) {} public void onEvent(int i, Bundle b) {} public void onError(int e) { got.completeExceptionally(new IllegalStateException("código " + e)); } public void onResults(Bundle b) { got.complete(b); } });
            Intent i = request(false, better, 0).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0]).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, VoiceLogic.RATE); s[0].startListening(i); w.start(); } catch (Exception e) { got.completeExceptionally(e); } });
        try { Bundle b = (Bundle) got.get(pcm.length / 16 + 7000L, TimeUnit.MILLISECONDS); ArrayList<String> h = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); float[] c = b.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES); if (h == null || h.isEmpty() || h.get(0).trim().isEmpty()) throw new IllegalStateException("sem texto"); int k = better ? VoiceLogic.choose(h, c, vocab.all(), vocab.common()) : 0; Stt.Heard r = new Stt.Heard(); r.text = h.get(k); r.conf = c != null && k < c.length && c[k] > 0 ? c[k] : -1; r.engine = "Android"; r.ms = System.currentTimeMillis() - t0; p.edit().putBoolean("file_ok", true).apply(); Usage.add("android", "voz", 0, pcm.length / 16000.0, true); return r; }
        catch (Exception e) { p.edit().putBoolean("file_ok", false).apply(); throw e instanceof java.util.concurrent.TimeoutException ? new IllegalStateException("o serviço de fala do tablet não aceita gravação") : e.getCause() instanceof Exception ? (Exception) e.getCause() : e; }
        finally { ui.post(() -> { try { if (s[0] != null) { s[0].cancel(); s[0].destroy(); } } catch (Exception ignored) {} }); try { pipe[0].close(); } catch (Exception ignored) {} }
    }

    /* ---- The same recording through each engine, with the person's own voice ---- */
    private void compare(int id, short[] pcm, JSONObject x) {
        String ref = x.optString("ref"), names = x.optString("names"); JSONArray res = new JSONArray(); String hint = Stt.hint(vocab.all(), ""); byte[] wav = Stt.wav(pcm, pcm.length, Stt.gain(pcm, pcm.length)); send(id, "voice_processing", "");
        JSONArray want = x.optJSONArray("engines"); for (int i = 0; want != null && i < want.length() && now(id); i++) { String e = want.optString(i); Stt.Heard h = null; String err = "";
            try { switch (e) { case "atual": h = fromAndroid(pcm, false); break; case "android": h = fromAndroid(pcm, true); break; case "turbo": h = Stt.groq(router.keyOf("groq"), Stt.TURBO, wav, pcm.length / 16, hint); break; case "large": h = Stt.groq(router.keyOf("groq"), Stt.LARGE, wav, pcm.length / 16, hint); break; case "gemini": if (!p.getBoolean("gemini_ok", false)) throw new IllegalStateException("desligado"); h = Stt.gemini(router.keyOf("gemini"), wav, hint); break; case "local": h = fromLocal(pcm); break; default: continue; } } catch (Exception q) { err = AiRouter.safe(q); }
            if (h == null) { res.put(o("e", e, "err", err)); continue; } String t = e.equals("atual") ? h.text : vocab.fix(h.text).text; res.put(o("e", e, "raw", h.text, "text", t, "wer", VoiceLogic.wer(ref, t), "cer", VoiceLogic.cer(ref, t), "names", VoiceLogic.names(names, t), "order", VoiceLogic.order(ref, t), "ms", h.ms)); }
        end(id, "voice_bench", o("i", x.optInt("i"), "seconds", Math.round(pcm.length / 1600.0) / 10.0, "results", res));
    }

    /* ---- Settings ---- */
    private static JSONObject effects() { return o("eco", AcousticEchoCanceler.isAvailable(), "ruido", NoiseSuppressor.isAvailable(), "ganho", AutomaticGainControl.isAvailable()); }
    private static String kind(AudioDeviceInfo d) { switch (d.getType()) { case AudioDeviceInfo.TYPE_BUILTIN_MIC: return "Microfone do tablet"; case AudioDeviceInfo.TYPE_WIRED_HEADSET: return "Fone com fio"; case AudioDeviceInfo.TYPE_BLUETOOTH_SCO: return "Bluetooth " + d.getProductName(); case AudioDeviceInfo.TYPE_USB_DEVICE: case AudioDeviceInfo.TYPE_USB_HEADSET: return "USB " + d.getProductName(); default: return ""; } }
    JSONObject config() {
        JSONArray in = new JSONArray(); java.util.Set<String> had = new java.util.HashSet<>(); for (AudioDeviceInfo d : app.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_INPUTS)) { String k = kind(d); if (!k.isEmpty() && had.add(k)) in.put(o("id", d.getId(), "name", k)); }
        Map<String,String> l = new TreeMap<>(vocab.learned()); return o("engine", p.getString("engine", "auto"), "review", p.getString("review", "auto"), "noise", p.getString("noise", "auto"), "pause", p.getInt("pause", 0), "gemini_ok", p.getBoolean("gemini_ok", false), "keep_log", p.getBoolean("keep_log", true), "input", p.getInt("input", 0), "inputs", in, "groq", key("groq"), "gemini", key("gemini"), "android", androidReady(), "file_ok", p.getBoolean("file_ok", true) && Build.VERSION.SDK_INT >= 33, "own", own(Mode.CMD), "voiceToday", Usage.today("groq", "voz"), "secondsToday", Usage.secondsToday("groq", "voz"),
            "cut", p.getBoolean("cut", true), "sons", Sons.config(), "bubble", VoiceChat.wanted(app), "screen", ScreenService.get() != null, "wake", o("ready", sabeNome(), "modelo", Wake.installed(app), "voz", nomes().size(), "state", Wake.state, "load", p.getInt("wake_load", -1)), "words", new JSONArray(vocab.all()), "mine", new JSONArray(vocab.mine()), "learned", new JSONObject(l), "log", vocab.log(), "effects", effects(), "bench", p.getString("bench", ""));
    }
    void set(String k, Object v) {
        SharedPreferences.Editor e = p.edit(); String s = String.valueOf(v);
        switch (k) { case "engine": if (s.matches("auto|android|gemini")) e.putString(k, s); break; case "review": if (s.matches("auto|always|never")) e.putString(k, s); break; case "noise": if (s.matches("auto|on|off")) e.putString(k, s); break; case "pause": case "input": try { e.putInt(k, Math.max(0, Integer.parseInt(s))); } catch (NumberFormatException ignored) {} break; case "gemini_ok": case "keep_log": case "cut": e.putBoolean(k, "true".equals(s)); break; case "bench": e.putString(k, s.length() > 20000 ? "" : s); break; case "file_ok": e.putBoolean(k, true); break; default: }
        e.apply();
    }
    void install(java.util.function.Consumer<String> done) { net.execute(() -> { String r; try { Wake.install(app, t -> ui.post(() -> done.accept(""))); r = "Detector do nome pronto. Funciona sem internet."; } catch (Exception e) { Wake.state = ""; r = "Não consegui baixar o detector: " + AiRouter.safe(e) + "."; } String x = r; ui.post(() -> done.accept(x)); }); }
    void uninstall() { Wake w = wake; wake = null; if (w != null) w.close(); Wake.remove(app); }
}
