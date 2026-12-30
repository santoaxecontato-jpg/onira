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
import android.provider.ContactsContract;
import android.service.notification.StatusBarNotification;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.Zap;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** "Comando WhatsApp" on the tablet. It reads only the WhatsApp notifications that reach the tablet and answers through the notification's own
 *  Reply button, the same one a person taps. The decision is the core's (Zap), without any model. What the base does not know goes to Claude,
 *  on the paired PC, with the owner's plan; what he does not know, and every complaint, goes to the owner as a notification. Nothing is paid. */
final class ZapLink {
    static final String[] PACKAGES = {"com.whatsapp.w4b", "com.whatsapp"};
    /** Time for the owner to take over before an answer goes out. */ static final long HOLD = 45_000L;
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private static final Map<String,String> SEEN = new LinkedHashMap<String,String>() { @Override protected boolean removeEldestEntry(Map.Entry<String,String> e) { return size() > 300; } };
    private static volatile Zap zap;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("zap", Context.MODE_PRIVATE); }
    static boolean on(Context c) { return prefs(c).getBoolean("on", false); }
    private static Store store(Context c) { SharedPreferences p = prefs(c); return new Store() { public String read(String k) { return p.getString("s_" + k, null); } public void write(String k, String v) { p.edit().putString("s_" + k, v).apply(); } }; }
    static Zap zap(Context c) { Zap z = zap; if (z == null) zap = z = new Zap(store(c), prefs(c).getString("base", "")); return z; }

    /** Spoken orders. Null when the sentence is not about this. */
    static String voice(Context c, String said) {
        String k = Text.key(said).replaceFirst("^(?:oni|onira|nexus) ", "");
        boolean stop = k.matches("(?:parar?|pare|desliga\\w*|desativ\\w*|encerr\\w*) (?:o )?comando (?:do )?whats\\w*|comando (?:do )?whats\\w* (?:desligado|parar|off)");
        boolean start = !stop && k.matches("(?:liga\\w* |ativ\\w* |inicia\\w* |comecar? )?(?:o )?comando (?:do )?whats\\w*(?: ligado| on)?");
        boolean how = k.matches("(?:como (?:esta|ta) (?:o )?)?comando (?:do )?whats\\w* (?:como esta|status|resumo)|resumo do comando (?:do )?whats\\w*");
        if (how) return status(c);
        if (stop) { prefs(c).edit().putBoolean("on", false).apply(); return "Comando WhatsApp desligado. Eu paro de responder os clientes."; }
        if (!start) return null;
        if (!Avisos.allowed(c)) return "Para o Comando WhatsApp, eu preciso ler as notificações. Ligue \"Acesso às notificações\" para a ONIRA nos ajustes do Android e diga de novo.";
        prefs(c).edit().putBoolean("on", true).apply(); refresh(c);
        String contacts = c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED ? "" : " Para eu salvar contatos novos, permita Contatos para a ONIRA em Ajustes, Aplicativos, ONIRA, Permissões.";
        return "Comando WhatsApp ligado. Respondo sozinha só o que está na base da empresa, depois de " + HOLD / 1000 + " segundos para você poder assumir. O que eu não souber vai para o Claude, e reclamações e pagamentos ficam com você." + contacts;
    }
    static String status(Context c) {
        SharedPreferences p = prefs(c); String day = java.time.LocalDate.now().toString(); if (!day.equals(p.getString("dia", ""))) return (on(c) ? "Comando WhatsApp ligado" : "Comando WhatsApp desligado") + ", sem atividade hoje.";
        return (on(c) ? "Comando WhatsApp ligado." : "Comando WhatsApp desligado.") + " Hoje: " + p.getInt("respondidas", 0) + " respondidas pela base, " + p.getInt("claude", 0) + " pelo Claude, " + p.getInt("lucca", 0) + " esperando você, " + p.getInt("contatos", 0) + " contatos salvos. Respostas aprendidas: " + zap(c).learnedCount() + ".";
    }
    private static void count(Context c, String what) { SharedPreferences p = prefs(c); String day = java.time.LocalDate.now().toString(); SharedPreferences.Editor e = p.edit(); if (!day.equals(p.getString("dia", ""))) { e.putString("dia", day).putInt("respondidas", 0).putInt("claude", 0).putInt("lucca", 0).putInt("contatos", 0); e.apply(); } p.edit().putInt(what, p.getInt(what, 0) + 1).apply(); }

    /** A newer base written by the scheduled task in the panel (whatsapp/base.txt). A broken file never replaces a good one. */
    static void refresh(Context c) {
        WORK.execute(() -> {
            try {
                String token = AgentEngine.get(c).vault().get("github"); if (token.isEmpty()) return; Map<String,String> h = new HashMap<>(); h.put("Accept", "application/vnd.github.raw+json"); h.put("Authorization", "Bearer " + token);
                Http.Response r = Http.request("https://api.github.com/repos/" + Updater.REPO + "/contents/whatsapp/base.txt?ref=painel", h, null, 20000, 200_000); if (r.code != 200) return;
                Zap test = new Zap(store(c), r.text()); if (test.size() < 10) return;
                prefs(c).edit().putString("base", r.text()).putLong("base_em", System.currentTimeMillis()).apply(); zap = test;
            } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
        });
    }

    /** Called by Avisos for every notification. Does nothing unless the command is on and the notification is a WhatsApp chat. */
    static void seen(Context c, StatusBarNotification s) {
        try {
            if (!on(c)) return; String pkg = s.getPackageName(); boolean wa = false; for (String p : PACKAGES) wa |= p.equals(pkg); if (!wa) return;
            Notification n = s.getNotification(); if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return; Bundle x = n.extras;
            Parcelable[] msgs = x.getParcelableArray(Notification.EXTRA_MESSAGES); if (msgs == null || msgs.length == 0) return;
            Bundle last = (Bundle) msgs[msgs.length - 1]; CharSequence body = last.getCharSequence("text"); if (body == null) return;
            boolean mine = last.getCharSequence("sender") == null && last.getParcelable("sender_person") == null;
            CharSequence ct = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE); String title = String.valueOf(ct != null ? ct : x.getCharSequence(Notification.EXTRA_TITLE, ""));
            boolean group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) || ct != null;
            String text = body.toString(), chat = s.getKey(), mark = text + "|" + last.getLong("time");
            synchronized (SEEN) { if (mark.equals(SEEN.get(chat))) return; SEEN.put(chat, mark); }
            Notification.Action reply = replyAction(n); if (reply == null) return;
            if (System.currentTimeMillis() - prefs(c).getLong("base_em", 0) > 6 * 3_600_000L) refresh(c);
            WORK.execute(() -> handle(c, chat, title, text, group, !mine, reply, mark));
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    private static Notification.Action replyAction(Notification n) {
        if (n.actions == null) return null;
        for (Notification.Action a : n.actions) { RemoteInput[] r = a.getRemoteInputs(); if (r != null && r.length > 0 && (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_REPLY || String.valueOf(a.title).toLowerCase().matches(".*(respond|reply).*"))) return a; }
        return null;
    }

    private static void handle(Context c, String chat, String title, String text, boolean group, boolean customerLast, Notification.Action reply, String mark) {
        try {
            Zap z = zap(c); Zap.Decision d = z.decide(chat, text, group, customerLast, System.currentTimeMillis());
            if (d.kind == Zap.Kind.SKIP) return;
            save(c, title, text, d.label);
            if (d.kind == Zap.Kind.LUCCA) { count(c, "lucca"); tell(c, title, text, d.why); return; }
            String answer = d.text; boolean fromClaude = false;
            if (d.kind == Zap.Kind.CLAUDE) {
                try { answer = claude(c, text, z.guide()).trim(); } catch (ClaudeMode.Off e) { answer = ""; } catch (Exception e) { ErrLog.add("comando whatsapp", e); answer = ""; }
                if (answer.isEmpty() || answer.toUpperCase().startsWith("LUCCA") || answer.length() > 1200) { count(c, "lucca"); tell(c, title, text, answer.isEmpty() ? "o Claude não respondeu" : "o Claude não tinha certeza"); return; }
                fromClaude = true;
            }
            Thread.sleep(HOLD);
            // The owner answered, or a newer message came, while it waited: then this answer is no longer the right one.
            synchronized (SEEN) { if (!mark.equals(SEEN.get(chat))) return; }
            if (!on(c) || !z.pace(chat, System.currentTimeMillis()).isEmpty()) return;
            if (!send(c, reply, answer)) { count(c, "lucca"); tell(c, title, text, "não consegui responder pela notificação"); return; }
            z.sent(chat, System.currentTimeMillis()); count(c, fromClaude ? "claude" : "respondidas"); if (fromClaude) z.learn(text, answer, d.label);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }

    /** Same as typing in the notification's reply box and tapping send. */
    static boolean send(Context c, Notification.Action a, String text) {
        try {
            RemoteInput[] r = a.getRemoteInputs(); Intent fill = new Intent(); Bundle b = new Bundle(); for (RemoteInput i : r) b.putCharSequence(i.getResultKey(), text);
            RemoteInput.addResultsToIntent(r, fill, b); a.actionIntent.send(c, 0, fill); return true;
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); return false; }
    }

    /** Only the customer's message goes to Claude: never the name or the number. */
    private static String claude(Context c, String text, String guide) throws Exception {
        ClaudeMode m = new ClaudeMode(ClaudeMode.bridge(c), new ClaudeMode.Hands() {
            public String run(String tool, JSONObject args) { return "Nesta tarefa não há ferramentas do tablet. Responda só com o texto para o cliente, ou LUCCA."; }
            public boolean confirm(String t) { return false; } public void step(String t) {} public void partial(String t) {} public String free(String t) { return ""; } });
        return m.talk("", false, "", "Mensagem do cliente:\n" + text, guide);
    }

    /** Saves a new customer as "Name - Label" in the tablet's contacts, which WhatsApp shows. Only with a real name and a label. */
    private static void save(Context c, String title, String text, String label) {
        try {
            if (label.isEmpty() || !Zap.unsaved(title) || c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) return;
            String name = Zap.name(title, text); if (name.isEmpty()) return; String phone = title.replaceAll("[^+0-9]", "");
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
