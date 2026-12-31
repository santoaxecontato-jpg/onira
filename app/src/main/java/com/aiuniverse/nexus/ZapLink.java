package com.aiuniverse.nexus;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.RemoteInput;
import android.content.ContentProviderOperation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Parcelable;
import android.os.SystemClock;
import android.provider.ContactsContract;
import android.service.notification.StatusBarNotification;
import com.aiuniverse.nexus.core.Pendente;
import com.aiuniverse.nexus.core.Sigilo;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.Zap;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** "Comando WhatsApp" on the tablet. It reads only the WhatsApp notifications that reach the tablet and answers through the notification's own
 *  Reply button, the same one a person taps. The decision is the core's (Zap), without any model. What the base does not know goes to Claude,
 *  on the paired PC, with the owner's plan; what he does not know, and every complaint, goes to the owner as a notification. Nothing is paid. */
final class ZapLink {
    static final String[] PACKAGES = {"com.whatsapp.w4b", "com.whatsapp"};
    /** Time for the owner to take over before an answer goes out. */ static final long HOLD = 45_000L;
    /** Deciding and sending take an instant and never wait inside: each conversation has its own appointment, so ten customers do not make a queue of 45 seconds each. */
    private static final ScheduledExecutorService WORK = Executors.newSingleThreadScheduledExecutor();
    /** What depends on the network or on Claude, which can take minutes, stays out of the way of the answers from the base. */
    private static final ExecutorService SLOW = Executors.newSingleThreadExecutor(), CLAUDE = Executors.newSingleThreadExecutor();
    private static final Pendente WAITING = new Pendente(); private static final Set<String> SAVED = new HashSet<>();
    private static volatile Zap zap;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("zap", Context.MODE_PRIVATE); }
    static boolean on(Context c) { return prefs(c).getBoolean("on", false); }
    private static Store store(Context c) { SharedPreferences p = prefs(c); return new Store() { public String read(String k) { return p.getString("s_" + k, null); } public void write(String k, String v) { p.edit().putString("s_" + k, v).apply(); } }; }
    static Zap zap(Context c) { Zap z = zap; if (z == null) zap = z = new Zap(store(c), prefs(c).getString("base", "")); return z; }

    /** Spoken orders. Null when the sentence is not about this. */
    static String voice(Context c, String said) {
        String k = Text.key(said).replaceFirst("^(?:fom|fon|ofom|oni|onira|nexus) ", "");
        boolean stop = k.matches("(?:parar?|pare|desliga\\w*|desativ\\w*|encerr\\w*) (?:o )?comando (?:do )?whats\\w*|comando (?:do )?whats\\w* (?:desligado|parar|off)");
        boolean start = !stop && k.matches("(?:liga\\w* |ativ\\w* |inicia\\w* |comecar? )?(?:o )?comando (?:do )?whats\\w*(?: ligado| on)?");
        boolean how = k.matches("(?:como (?:esta|ta) (?:o )?)?comando (?:do )?whats\\w* (?:como esta|status|resumo)|resumo do comando (?:do )?whats\\w*");
        if (how) return status(c);
        if (stop) { prefs(c).edit().putBoolean("on", false).apply(); WAITING.clear(); return "Comando WhatsApp desligado. Eu paro de responder os clientes."; }
        if (!start) return null;
        if (!Avisos.allowed(c)) return "Para o Comando WhatsApp, eu preciso ler as notificações. Ligue \"Acesso às notificações\" para a OFOM nos ajustes do Android e diga de novo.";
        prefs(c).edit().putBoolean("on", true).apply(); refresh(c);
        String contacts = c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED ? "" : " Para eu salvar contatos novos, permita Contatos para a OFOM em Ajustes, Aplicativos, OFOM, Permissões.";
        return "Comando WhatsApp ligado. Respondo sozinha só o que está na base da empresa, depois de " + HOLD / 1000 + " segundos para você poder assumir. O que eu não souber vai para o Claude, e reclamações e pagamentos ficam com você." + contacts;
    }
    static String status(Context c) {
        SharedPreferences p = prefs(c); String day = java.time.LocalDate.now().toString(); if (!day.equals(p.getString("dia", ""))) return (on(c) ? "Comando WhatsApp ligado" : "Comando WhatsApp desligado") + ", sem atividade hoje.";
        return (on(c) ? "Comando WhatsApp ligado." : "Comando WhatsApp desligado.") + " Hoje: " + p.getInt("respondidas", 0) + " respondidas pela base, " + p.getInt("claude", 0) + " pelo Claude, " + p.getInt("lucca", 0) + " esperando você, " + p.getInt("contatos", 0) + " contatos salvos. Respostas aprendidas: " + zap(c).learnedCount() + ".";
    }
    private static synchronized void count(Context c, String what) { SharedPreferences p = prefs(c); String day = java.time.LocalDate.now().toString(); SharedPreferences.Editor e = p.edit(); if (!day.equals(p.getString("dia", ""))) { e.putString("dia", day).putInt("respondidas", 0).putInt("claude", 0).putInt("lucca", 0).putInt("contatos", 0); e.apply(); } p.edit().putInt(what, p.getInt(what, 0) + 1).apply(); }

    /** A newer base written by the scheduled task in the panel (whatsapp/base.txt). A broken file never replaces a good one. */
    static void refresh(Context c) {
        SLOW.execute(() -> {
            try {
                String token = AgentEngine.get(c).vault().get("github"); if (token.isEmpty()) return; Map<String,String> h = new HashMap<>(); h.put("Accept", "application/vnd.github.raw+json"); h.put("Authorization", "Bearer " + token);
                Http.Response r = Http.request("https://api.github.com/repos/" + Updater.REPO + "/contents/whatsapp/base.txt?ref=painel", h, null, 20000, 200_000); if (r.code != 200) return;
                Zap test = new Zap(store(c), r.text()); if (test.size() < 10) return;
                prefs(c).edit().putString("base", r.text()).putLong("base_em", System.currentTimeMillis()).apply(); zap = test;
            } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
        });
    }

    /** The newest message of one conversation and the way to answer it. */
    private static final class Talk {
        final String chat, title, text, mark; final boolean group, customerLast; final Notification.Action reply; final long at = SystemClock.elapsedRealtime();
        Talk(String c, String t, String x, String m, boolean g, boolean l, Notification.Action r) { chat = c; title = t; text = x; mark = m; group = g; customerLast = l; reply = r; }
    }
    private static boolean whatsapp(StatusBarNotification s) { for (String p : PACKAGES) if (p.equals(s.getPackageName())) return true; return false; }
    /** Null when the notification is not a conversation. */
    private static Talk read(StatusBarNotification s) {
        Notification n = s.getNotification(); if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return null; Bundle x = n.extras;
        Parcelable[] msgs = x.getParcelableArray(Notification.EXTRA_MESSAGES); if (msgs == null || msgs.length == 0) return null;
        Bundle last = (Bundle) msgs[msgs.length - 1]; CharSequence body = last.getCharSequence("text"); if (body == null) return null;
        boolean mine = last.getCharSequence("sender") == null && last.getParcelable("sender_person") == null;
        CharSequence ct = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE); String title = String.valueOf(ct != null ? ct : x.getCharSequence(Notification.EXTRA_TITLE, ""));
        boolean group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) || ct != null; String text = body.toString();
        return new Talk(s.getKey(), title, text, text + "|" + last.getLong("time") + (mine ? "|eu" : ""), group, !mine, replyAction(n));
    }
    /** Called by Avisos for every notification. Does nothing unless the command is on and the notification is a WhatsApp chat. */
    static void seen(Context c, StatusBarNotification s) {
        try {
            if (!on(c) || !whatsapp(s)) return; Talk t = read(s); if (t == null || !WAITING.posted(t.chat, t.mark) || t.reply == null) return;
            if (System.currentTimeMillis() - prefs(c).getLong("base_em", 0) > 6 * 3_600_000L) refresh(c);
            WORK.execute(() -> decide(c, t));
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    /** Called by Avisos when a notification leaves: the owner read or answered it on some device. What was waiting for that conversation is not sent any more.
     *  An update that removes and posts again brings the same message back within {@link Pendente#GRACE}; after our own answer there is nothing left to cancel. */
    static void gone(StatusBarNotification s) { if (whatsapp(s)) WAITING.removed(s.getKey(), SystemClock.elapsedRealtime()); }
    private static Notification.Action replyAction(Notification n) {
        if (n.actions == null) return null;
        for (Notification.Action a : n.actions) { RemoteInput[] r = a.getRemoteInputs(); if (r != null && r.length > 0 && (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_REPLY || String.valueOf(a.title).toLowerCase(java.util.Locale.ROOT).matches(".*(respond|reply).*"))) return a; }
        return null;
    }

    private static boolean stale(Context c, Talk t) { return !on(c) || WAITING.look(t.chat, t.mark, SystemClock.elapsedRealtime()) == Pendente.Now.DROP; }
    private static void decide(Context c, Talk t) {
        try {
            if (stale(c, t)) return; Zap z = zap(c); Zap.Decision d = z.decide(t.chat, t.text, t.group, t.customerLast, System.currentTimeMillis());
            if (d.kind == Zap.Kind.SKIP) return;
            save(c, t.title, t.text, d.label);
            if (d.kind == Zap.Kind.LUCCA) owner(c, t, d.why); else if (d.kind == Zap.Kind.CLAUDE) CLAUDE.execute(() -> ask(c, z, t, d.label)); else later(c, z, t, d.text, "", false);
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    private static void ask(Context c, Zap z, Talk t, String label) {
        try {
            if (stale(c, t)) return; String no = z.ask(t.chat, System.currentTimeMillis()), answer = "";
            if (no.isEmpty()) { try { answer = claude(c, t.text, z.guide()).trim(); } catch (ClaudeMode.Off e) { answer = ""; } catch (InterruptedException e) { throw e; } catch (Exception e) { ErrLog.add("comando whatsapp", e); answer = ""; } if (stale(c, t)) return; no = z.problem(t.text, answer); }
            if (!no.isEmpty()) owner(c, t, no); else later(c, z, t, answer, label, true);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    /** The answer goes out {@link #HOLD} after the message arrived, whatever Claude took. */
    private static void later(Context c, Zap z, Talk t, String answer, String label, boolean fromClaude) { WORK.schedule(() -> deliver(c, z, t, answer, label, fromClaude), Math.max(0, HOLD - (SystemClock.elapsedRealtime() - t.at)), TimeUnit.MILLISECONDS); }
    private static void deliver(Context c, Zap z, Talk t, String answer, String label, boolean fromClaude) {
        try {
            Pendente.Now now = WAITING.look(t.chat, t.mark, SystemClock.elapsedRealtime()); if (!on(c) || now == Pendente.Now.DROP) return;
            if (now == Pendente.Now.WAIT) { WORK.schedule(() -> deliver(c, z, t, answer, label, fromClaude), Pendente.GRACE, TimeUnit.MILLISECONDS); return; }
            if (!z.pace(t.chat, System.currentTimeMillis()).isEmpty()) return;
            // The last look is at Android's own list, not at what we remember: no notification, or another last message, means somebody dealt with it.
            if (!Avisos.listening()) { owner(c, t, "perdi o acesso às notificações enquanto esperava"); return; }
            StatusBarNotification s = Avisos.find(t.chat); Talk live = s == null ? null : read(s); if (live == null || !live.mark.equals(t.mark)) return;
            if (!send(c, live.reply == null ? t.reply : live.reply, answer)) { owner(c, t, "não consegui responder pela notificação"); return; }
            z.sent(t.chat, System.currentTimeMillis()); count(c, fromClaude ? "claude" : "respondidas"); if (fromClaude) z.learn(t.text, answer, label);
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    private static void owner(Context c, Talk t, String why) { count(c, "lucca"); tell(c, t.title, Sigilo.code(t.text) ? "Conteúdo escondido por segurança." : t.text, why); }

    /** Same as typing in the notification's reply box and tapping send. */
    static boolean send(Context c, Notification.Action a, String text) {
        try {
            RemoteInput[] r = a.getRemoteInputs(); Intent fill = new Intent(); Bundle b = new Bundle(); for (RemoteInput i : r) b.putCharSequence(i.getResultKey(), text);
            RemoteInput.addResultsToIntent(r, fill, b); a.actionIntent.send(c, 0, fill); return true;
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); return false; }
    }

    /** Only the customer's message goes to Claude, without documents, phones or e-mails: never the name or the number. No tool of the tablet or of the PC is reachable from here. */
    private static String claude(Context c, String text, String guide) throws Exception {
        ClaudeMode m = new ClaudeMode(ClaudeMode.bridge(c), new ClaudeMode.Hands() {
            public String run(String tool, JSONObject args) { return "Nesta tarefa não há ferramentas do tablet. Responda só com o texto para o cliente, ou LUCCA."; }
            public boolean confirm(String t) { return false; } public void step(String t) {} public void partial(String t) {} public String free(String t) { return ""; } });
        return m.talk("", false, "", Zap.forClaude(text), guide);
    }

    /** Saves a new customer as "Name - Label" in the tablet's contacts, which WhatsApp shows. Only with a real name and a label. */
    private static void save(Context c, String title, String text, String label) {
        try {
            if (label.isEmpty() || !Zap.unsaved(title) || c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) return;
            String name = Zap.name(title, text); if (name.isEmpty()) return; String phone = title.replaceAll("[^+0-9]", ""); if (!SAVED.add(phone)) return;
            ArrayList<ContentProviderOperation> ops = new ArrayList<>();
            ops.add(ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI).withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null).withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null).build());
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI).withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE).withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name + " - " + label).build());
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI).withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE).withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone).withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE).build());
            c.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops); count(c, "contatos");
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }

    /** The conversation the owner has to answer. Stays on the tablet; nothing is sent anywhere. */
    private static void tell(Context c, String title, String text, String why) {
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class); nm.createNotificationChannel(new NotificationChannel("whatsapp_dono", "Comando WhatsApp: com você", NotificationManager.IMPORTANCE_HIGH));
            String t = text.length() > 160 ? text.substring(0, 159) + "…" : text;
            Notification.Builder b = new Notification.Builder(c, "whatsapp_dono").setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("Responda você: " + title).setContentText(t).setStyle(new Notification.BigTextStyle().bigText(t + "\n(" + why + ")")).setAutoCancel(true);
            Intent open = c.getPackageManager().getLaunchIntentForPackage(PACKAGES[0]); if (open == null) open = c.getPackageManager().getLaunchIntentForPackage(PACKAGES[1]);
            if (open != null) b.setContentIntent(android.app.PendingIntent.getActivity(c, title.hashCode(), open, android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT));
            nm.notify("zap:" + title, 1, b.build());
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
}
