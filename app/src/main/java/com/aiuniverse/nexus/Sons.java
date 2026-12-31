package com.aiuniverse.nexus;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import org.json.JSONArray;
import org.json.JSONObject;
import com.aiuniverse.nexus.core.Cues;
import com.aiuniverse.nexus.core.Cues.Cue;
import java.util.EnumMap;
import java.util.Map;

/** Plays the small sounds of the conversation. Loaded once from the app itself, kept ready, and reused: no network, no AI, no player created per touch. */
final class Sons {
    private static final int[] FILES = {R.raw.som_abre, R.raw.som_volta, R.raw.som_fecha, R.raw.som_nome, R.raw.som_ouvi, R.raw.som_envia, R.raw.som_fala, R.raw.som_corta, R.raw.som_cancela, R.raw.som_falha, R.raw.som_fim};
    private static final Map<Cue,Integer> IDS = new EnumMap<>(Cue.class); private static final java.util.Set<Integer> READY = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final Cues RULES = new Cues(); private static SoundPool pool; private static SharedPreferences p; private static float volume = .6f;
    /** While a sound leaves the speaker, the ear ignores what the microphone brings: it is never taken for speech nor sent to be transcribed. */
    static volatile long deafUntil; static volatile Cue lastPlayed; static volatile int played; private Sons() {}

    /** The opening: once each time the interface starts, never again while it is open. Quiet over music, a call or another sound, and it gives way to any sign of the conversation. */
    private static int welcomeId, welcomeStream; private static long welcomeAsked; private static boolean welcomeOn = true; static volatile int welcomed; static final int WELCOME_MS = 2400;
    static synchronized void welcome(Context c) {
        if (pool == null || !welcomeOn) return; android.media.AudioManager a = c.getSystemService(android.media.AudioManager.class);
        if (a != null && (a.getMode() != android.media.AudioManager.MODE_NORMAL || a.isMusicActive())) return;
        if (READY.contains(welcomeId)) ring(); else welcomeAsked = android.os.SystemClock.elapsedRealtime();
    }
    private static void ring() { welcomeAsked = 0; float v = Math.max(0, Math.min(1, volume * 1.3f)); if (v <= 0) return; welcomeStream = pool.play(welcomeId, v, v, 2, 0, 1f); if (welcomeStream == 0) return; welcomed++; deafUntil = android.os.SystemClock.elapsedRealtime() + 1300; }
    private static synchronized void loaded(int id) { if (id == welcomeId && welcomeAsked > 0 && android.os.SystemClock.elapsedRealtime() - welcomeAsked < 3000) ring(); }
    static synchronized void init(Context c) {
        if (pool != null) return; p = c.getApplicationContext().getSharedPreferences("nexus_sons", Context.MODE_PRIVATE); read();
        pool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool.setOnLoadCompleteListener((s, id, status) -> { if (status == 0) { READY.add(id); loaded(id); } else ErrLog.add("sons", "não carregou " + id); });
        for (Cue q : Cue.values()) IDS.put(q, pool.load(c.getApplicationContext(), FILES[q.ordinal()], 1)); welcomeId = pool.load(c.getApplicationContext(), R.raw.som_inicio, 1);
    }
    private static void read() { welcomeOn = p.getBoolean("abertura", true); RULES.on = p.getBoolean("on", true); RULES.level = p.getString("nivel", "equilibrado"); volume = p.getInt("volume", 60) / 100f; RULES.off.clear(); for (String s : p.getString("sem", "").split(",")) try { if (!s.isEmpty()) RULES.off.add(Cue.valueOf(s)); } catch (IllegalArgumentException ignored) {} }
    static void play(Cue q) { play(q, 1f); }
    static synchronized void play(Cue q, float soft) { if (pool == null || q == null || !RULES.allow(q, android.os.SystemClock.elapsedRealtime())) return; sound(q, soft); }
    private static void sound(Cue q, float soft) { Integer id = IDS.get(q); if (id == null || !READY.contains(id)) return; float v = Math.max(0, Math.min(1, volume * soft)); if (v <= 0) return; if (welcomeStream != 0) { pool.stop(welcomeStream); welcomeStream = 0; } welcomeAsked = 0; deafUntil = android.os.SystemClock.elapsedRealtime() + q.ms + 130; lastPlayed = q; played++; pool.play(id, v, v, 1, 0, 1f); }
    static boolean ringing() { return android.os.SystemClock.elapsedRealtime() < deafUntil; }
    static synchronized void set(String k, Object v) {
        SharedPreferences.Editor e = p.edit(); String s = String.valueOf(v);
        switch (k) { case "on": case "abertura": e.putBoolean(k, "true".equals(s)); break; case "nivel": if (java.util.Arrays.asList(Cues.LEVELS).contains(s)) e.putString(k, s); break; case "volume": try { e.putInt(k, Math.max(0, Math.min(100, Integer.parseInt(s)))); } catch (NumberFormatException ignored) {} break;
            case "um": try { Cue q = Cue.valueOf(s); if (!RULES.off.remove(q)) RULES.off.add(q); StringBuilder b = new StringBuilder(); for (Cue x : RULES.off) b.append(x.name()).append(','); e.putString("sem", b.toString()); } catch (IllegalArgumentException ignored) {} break; default: }
        e.commit(); read();
    }
    static synchronized void sample(String name) { if (name.equals("INICIO")) { if (pool != null && READY.contains(welcomeId)) ring(); return; } try { sound(Cue.valueOf(name), 1f); } catch (IllegalArgumentException ignored) {} }
    static synchronized JSONObject config() { JSONObject o = new JSONObject(); try { JSONArray a = new JSONArray(); for (Cue q : Cue.values()) a.put(new JSONObject().put("id", q.name()).put("name", q.label).put("on", !RULES.off.contains(q))); o.put("on", RULES.on).put("abertura", welcomeOn).put("nivel", RULES.level).put("volume", Math.round(volume * 100)).put("ready", READY.size()).put("list", a); } catch (Exception ignored) {} return o; }
}
