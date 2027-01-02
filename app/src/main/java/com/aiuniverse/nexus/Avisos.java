package com.aiuniverse.nexus;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import com.aiuniverse.nexus.core.acao.Aparelho;
import com.aiuniverse.nexus.core.acao.Central;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Shows the tablet's notifications (WhatsApp, Spotify, YouTube…) inside OFOM. Works only after the person turns on "Acesso às notificações" in Android.
 *  The text stays in memory: it is never written, sent to an AI or read aloud by itself. Banks and password apps are never read.
 *  Business messages also enter the Action Center, which keeps only sender, subject, deadline and state (docs/SEGURANCA.md). */
public final class Avisos extends NotificationListenerService {
    private static volatile Avisos live; static volatile Consumer<JSONObject> sink;
    /** What came while another app was in front, newest last. */
    private static final Map<String,JSONObject> WAITING = new LinkedHashMap<>();
    private static final Map<String,String> SHOWN = new LinkedHashMap<String,String>() { @Override protected boolean removeEldestEntry(Map.Entry<String,String> e) { return size() > 80; } };

    private static final ExecutorService ACOES = Executors.newSingleThreadExecutor();

    static boolean allowed(Context c) { return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(c, Avisos.class)); }
    @Override public void onListenerConnected() { live = this; front(MainActivity.resumed); again(this);
        try { for (StatusBarNotification n : getActiveNotifications()) { JSONObject o = read(n); if (o != null && Vitrine.hints(n.getPackageName())) Vitrine.hint(o); if (o != null) { action(n, o); synchronized (SHOWN) { SHOWN.put(n.getKey(), o.optString("title") + "\n" + o.optString("text")); } } } } catch (Exception ignored) {} }
    @Override public void onListenerDisconnected() { if (live == this) live = null; }
    @Override public void onDestroy() { if (live == this) live = null; super.onDestroy(); }

    /** While OFOM is in front only its own soft sound plays; the tablet's sounds come back when it leaves. */
    static void front(boolean on) { Avisos a = live; if (a != null) try { a.requestListenerHints(on ? HINT_HOST_DISABLE_NOTIFICATION_EFFECTS : 0); } catch (Exception ignored) {} }

    @Override public void onNotificationPosted(StatusBarNotification n, RankingMap rank) {
        try {
            ZapLink.seen(this, n); // Comando WhatsApp: does nothing while it is off.
            FinLink.pix(this, n); // Finanças: finished Pix of the apps the person marked, only while turned on. It does not change what is shown here.
            if (ZapLink.answered(n)) { synchronized (WAITING) { WAITING.remove(n.getKey()); } return; } // what the owner answered is not news
            JSONObject o = read(n); if (o == null) return; if (Vitrine.hints(n.getPackageName())) Vitrine.hint(o); boolean media = o.optBoolean("media"); Ranking r = new Ranking();
            if (!media && rank != null && rank.getRanking(n.getKey(), r) && r.getImportance() < NotificationManager.IMPORTANCE_DEFAULT) return; // the person silenced it in Android
            String face = o.optString("title") + "\n" + o.optString("text"), key = media ? "media:" + n.getPackageName() : n.getKey();
            synchronized (SHOWN) { if (face.equals(SHOWN.get(key))) return; SHOWN.put(key, face); }
            if (!media) action(n, o);
            Consumer<JSONObject> s = sink;
            if (MainActivity.resumed && s != null) s.accept(o); else if (!media) synchronized (WAITING) { WAITING.remove(n.getKey()); WAITING.put(n.getKey(), o); while (WAITING.size() > 15) WAITING.remove(WAITING.keySet().iterator().next()); }
        } catch (Exception e) { ErrLog.add("notificações", e); }
    }
    /** Hands a business message to the Action Center, off the main thread. The engine is only started when the message passes the filter. */
    private void action(StatusBarNotification s, JSONObject o) {
        if (!o.optBoolean("media") && !o.optBoolean("secret")) OrigemLink.guardar(s, o.optString("title"), o.optString("text"));
        String pkg = s.getPackageName(); if (o.optBoolean("media") || Aparelho.origem(pkg) == null) return;
        String key = s.getKey(), title = o.optString("title"), text = o.optString("text"); boolean secret = o.optBoolean("secret");
        long when = s.getNotification().when > 0 ? s.getNotification().when : s.getPostTime(); Context app = getApplicationContext();
        ACOES.execute(() -> { try {
            Central.Recebido r = Aparelho.ler(pkg, key, when, title, text, secret, java.time.LocalDateTime.now()); if (r == null) return;
            AgentEngine e = AgentEngine.get(app);
            if (CoreDevice.get(app, e.tools, e).central.receberAviso(r) != null && AcaoLink.screen != null) AcaoLink.get(app).ui(null, "acao_listar", null);
        } catch (Throwable x) { ErrLog.add("ações aviso", x); } });
    }
    /** Already dealt with somewhere else: it is not news any more. */
    @Override public void onNotificationRemoved(StatusBarNotification n, RankingMap rank, int why) { ZapLink.gone(getApplicationContext(), n, why); synchronized (WAITING) { WAITING.remove(n.getKey()); } synchronized (SHOWN) { SHOWN.remove(n.getKey()); } Vitrine.forget(n.getKey()); }
    /** What is in the notification shade now, with the same limits of what the screen shows: no bank, no password app, no code. Kept nowhere. */
    static java.util.List<java.util.Map<String,Object>> active() {
        java.util.List<java.util.Map<String,Object>> l = new java.util.ArrayList<>(); Avisos a = live; if (a == null) return l;
        try { StatusBarNotification[] all = a.getActiveNotifications(); for (int i = 0; all != null && i < all.length && l.size() < 40; i++) { JSONObject o = a.read(all[i]); if (o == null || o.optBoolean("media")) continue; o.remove("icon"); java.util.Map<String,Object> m = com.aiuniverse.nexus.core.Json.object(o.toString()); if (m != null) l.add(m); } } catch (Exception e) { ErrLog.add("notificações", e); }
        return l;
    }
    /** The notices that are in the bar now, to be read aloud here. Codes stay out; of a bank, only a finished Pix, already reduced to who, how much and when. Never goes to an AI. */
    static String said(android.content.Context c) {
        if (!allowed(c)) return "Para eu ler os avisos, ative “OFOM · notificações” em Ajustes, Permissões.";
        java.util.List<String> l = new java.util.ArrayList<>(); int hidden = 0; Avisos a = live;
        try { StatusBarNotification[] all = a == null ? null : a.getActiveNotifications(); for (int i = 0; all != null && i < all.length && l.size() < 12; i++) { String pix = FinLink.pixSaid(c, all[i]); if (pix != null) { l.add(pix); continue; } JSONObject o = a.read(all[i]); if (o == null || o.optBoolean("media")) continue; if (o.optBoolean("secret") || com.aiuniverse.nexus.core.Sigilo.code(o.optString("title") + " " + o.optString("text"))) { hidden++; continue; } l.add(o.optString("app") + ": " + o.optString("title") + (o.optString("text").isEmpty() ? "" : ". " + cut(o.optString("text"), 160))); } } catch (Exception e) { ErrLog.add("notificações", e); }
        return (l.isEmpty() ? "Nenhum aviso na barra agora." : (l.size() == 1 ? "1 aviso. " : l.size() + " avisos. ") + String.join(" ", l.stream().map(x -> x.endsWith(".") || x.endsWith("!") || x.endsWith("?") ? x : x + ".").collect(java.util.stream.Collectors.toList()))) + (hidden == 0 ? "" : hidden == 1 ? " Um aviso com código ou senha ficou de fora." : " " + hidden + " avisos com código ou senha ficaram de fora.");
    }
    static JSONArray waiting() { synchronized (WAITING) { JSONArray a = new JSONArray(); for (JSONObject o : WAITING.values()) a.put(o); WAITING.clear(); return a; } }

    /** Null when it is not something to show. */
    private JSONObject read(StatusBarNotification s) throws Exception {
        String pkg = s.getPackageName(); Notification n = s.getNotification(); Bundle x = n.extras; if (pkg.equals(getPackageName()) || Protegido.is(this, pkg)) return null;
        MediaSession.Token token = x.getParcelable(Notification.EXTRA_MEDIA_SESSION); JSONObject o = new JSONObject().put("key", s.getKey()).put("package", pkg).put("at", s.getPostTime());
        if (token != null) {
            MediaController c = new MediaController(this, token); MediaMetadata m = c.getMetadata(); PlaybackState p = c.getPlaybackState(); if (p == null || p.getState() != PlaybackState.STATE_PLAYING) return null;
            String t = m == null ? "" : str(m.getString(MediaMetadata.METADATA_KEY_TITLE)), who = m == null ? "" : str(m.getString(MediaMetadata.METADATA_KEY_ARTIST)); if (t.isEmpty()) t = str(x.getCharSequence(Notification.EXTRA_TITLE)); if (who.isEmpty()) who = str(x.getCharSequence(Notification.EXTRA_TEXT)); if (t.isEmpty()) return null;
            return o.put("app", label(pkg)).put("title", cut(t, 120)).put("text", cut(who, 120)).put("media", true);
        }
        int f = n.flags; if ((f & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE | Notification.FLAG_GROUP_SUMMARY)) != 0 || !s.isClearable()) return null;
        if (x.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 || pkg.equals("android") || pkg.equals("com.android.systemui")) return null;
        String title = str(x.getCharSequence(Notification.EXTRA_TITLE)), text = str(x.getCharSequence(Notification.EXTRA_BIG_TEXT)); if (text.isEmpty()) text = str(x.getCharSequence(Notification.EXTRA_TEXT));
        CharSequence[] lines = x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES); if (lines != null && lines.length > 0) text = str(lines[lines.length - 1]); if (title.isEmpty() && text.isEmpty()) return null;
        boolean secret = n.visibility == Notification.VISIBILITY_SECRET || AgentLogic.secretText(title + " " + text);
        return o.put("app", label(pkg)).put("title", secret ? "Aviso com código ou senha" : cut(title, 120)).put("text", secret ? "Conteúdo escondido por segurança. Toque para abrir no aplicativo." : cut(text, 400)).put("secret", secret).put("open", n.contentIntent != null);
    }
    private static String str(CharSequence c) { return c == null ? "" : c.toString().trim(); }
    private static String cut(String s, int n) { return s.length() > n ? s.substring(0, n - 1) + "…" : s; }
    private String label(String pkg) { PackageManager m = getPackageManager(); try { return m.getApplicationLabel(m.getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { return "Aplicativo"; } }

    /** Clears what the person could clear with a finger. Returns how many were there. */
    static int clear() { Avisos a = live; if (a == null) return 0; int n = 0; StatusBarNotification[] l = a.getActiveNotifications(); for (int i = 0; l != null && i < l.length; i++) if (l[i].isClearable()) n++; if (n > 0) a.cancelAllNotifications(); return n; }
    /** Hands what is already in the bar to the Comando WhatsApp, when it is turned on or after a restart. */
    static void again(Context c) { Avisos a = live; if (a != null) try { StatusBarNotification[] l = a.getActiveNotifications(); for (int i = 0; l != null && i < l.length; i++) ZapLink.seen(c.getApplicationContext(), l[i]); } catch (Exception e) { ErrLog.add("comando whatsapp", e); } }
    static boolean listening() { return live != null; }
    static StatusBarNotification find(String key) { Avisos a = live; if (a == null) return null; try { StatusBarNotification[] l = a.getActiveNotifications(new String[]{key}); return l == null || l.length == 0 ? null : l[0]; } catch (Exception e) { return null; } }
    /** Same as touching it in Android's own list. */
    static boolean open(String key) {
        StatusBarNotification n = find(key); if (n == null || n.getNotification().contentIntent == null) return false;
        try { n.getNotification().contentIntent.send(); if ((n.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0) live.cancelNotification(key); return true; } catch (PendingIntent.CanceledException | RuntimeException e) { return false; }
    }
    static void media(String key, String op) {
        StatusBarNotification n = find(key); MediaSession.Token t = n == null ? null : n.getNotification().extras.getParcelable(Notification.EXTRA_MEDIA_SESSION); if (t == null) return;
        MediaController.TransportControls c = new MediaController(live, t).getTransportControls(); if (op.equals("next")) c.skipToNext(); else if (op.equals("prev")) c.skipToPrevious(); else if (op.equals("pause")) c.pause(); else if (op.equals("play")) c.play();
    }
}
