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

/** "Comando WhatsApp" on the tablet. Since 01/01/2027 it proposes: each new message gets an answer ready to be sent by the owner's own touch (a card in OFOM and a
 *  notification with "Enviar"); answering alone, only from the base, exists and has to be asked for by voice. It reads only the WhatsApp notifications that reach the tablet and answers through the notification's own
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

    /** Answering without the owner's touch: off, unless he asks for it in these words. */
    static boolean alone(Context c) { return prefs(c).getBoolean("sozinha", false); }
    private static final String CMD = "(?:comando (?:do |de )?)?(?:whats\\w*|zap\\w*)", FULL = "comando (?:do |de )?(?:whats\\w*|zap\\w*)";
    /** Spoken orders. Null when the sentence is not about this. */
    static String voice(Context c, String said) {
        String k = Text.key(said).replaceFirst("^(?:fom|fon|ofom|oni|onira|nexus) ", "");
        boolean stop = k.matches("(?:parar?|pare|deslig\\w*|desativ\\w*|encerr\\w*) (?:o )?" + FULL + "|" + FULL + " (?:desligado|parar|off)");
        boolean start = !stop && k.matches("(?:lig\\w* |ativ\\w* |inici\\w* |comecar? |execut\\w* |abr\\w* )?(?:o )?" + FULL + "(?: ligado| on)?");
        boolean how = k.matches("(?:como (?:esta|ta) (?:o )?)?" + FULL + " (?:como esta|status|resumo)|resumo do " + FULL + "|como (?:esta|ta) (?:o )?" + FULL);
        if (how) return status(c);
        if (stop) { prefs(c).edit().putBoolean("on", false).apply(); WAITING.clear(); for (Draft d : drafts()) forget(c, d); return "Comando WhatsApp desligado. Não leio nem preparo mais respostas."; }
        if (k.matches("(?:no )?" + FULL + " (?:pode )?(?:respond\\w+|envi\\w+) (?:sozinh[oa]|direto|automatic\\w*)|" + FULL + " automatico|pode responder (?:os clientes |o whatsapp )?sozinha(?: no whatsapp)?")) { prefs(c).edit().putBoolean("sozinha", true).apply(); return "Certo. No Comando WhatsApp eu passo a enviar sozinha só o que está na base da empresa, " + HOLD / 1000 + " segundos depois da mensagem. O resto continua como rascunho para você enviar. Para voltar, diga: comando WhatsApp só rascunho."; }
        if (k.matches(FULL + " (?:so|somente|apenas|com|no modo|modo)? ?(?:rascunhos?|propo\\w+|com (?:o )?botao|preparar?)(?: .*)?|nao respond\\w+ (?:o whatsapp |os clientes )?sozinha.*")) { prefs(c).edit().putBoolean("sozinha", false).apply(); return "Certo. Eu preparo a resposta e quem envia é você, no botão."; }
        String order = orders(c, said, k); if (order != null) return order;
        if (!start) return null;
        if (!Avisos.allowed(c)) return "Para o Comando WhatsApp, eu preciso ler as notificações. Ligue \"Acesso às notificações\" para a OFOM nos ajustes do Android e diga de novo.";
        prefs(c).edit().putBoolean("on", true).apply(); refresh(c); Avisos.again(c);
        String contacts = c.checkSelfPermission(Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED ? "" : " Para eu salvar contatos novos, permita Contatos para a OFOM em Ajustes, Aplicativos, OFOM, Permissões.";
        return "Comando WhatsApp ligado. " + (alone(c) ? "Envio sozinha só o que está na base; o resto eu preparo para você enviar." : "A cada mensagem de cliente eu preparo a resposta e deixo o botão Enviar para você.") + " O que for da empresa e eu não souber, eu te pergunto." + blocked(c) + contacts;
    }
    private static final java.util.regex.Pattern TELL = java.util.regex.Pattern.compile("(?iu)^(?:(?:fom|ofom|oni|onira|nexus)[,.!: ]+)?(?:responda|responde|responder|diga|diz|escreva|escreve)(?: no whatsapp)? (?:para |pra |pro |ao |à |a |o )?(?:a |o )?(.{2,40}?)(?: no whatsapp)?(?::| dizendo que | dizendo | falando que | que )\\s*(.{2,1000})$");
    /** "Mostre as respostas do WhatsApp", "envie a resposta da Maria", "responda a Maria que já vou", "descarte a resposta da Maria". Only while there is a draft. */
    private static String orders(Context c, String said, String k) {
        java.util.List<Draft> l = drafts(); String teach = "";
        java.util.regex.Matcher w = java.util.regex.Pattern.compile("(?iu)(?:,| e)? ?(?:(?:e )?(?:aprend[ae]|guard[ae]|ensin[ae]|memoriz[ae]|lembr[ae])(?: (?:isso|essa|essa resposta|a resposta|disso))?(?: (?:para|pra))?(?: (sempre|30 dias|por 30 dias|trinta dias|por trinta dias))?|(?:s[oó]) (desta|dessa) vez|n[aã]o (?:precisa )?(?:aprend[ae]r?|guard[ae]r?|ensin[ae]r?))[.!]?$").matcher(said.trim());
        if (Text.key(said).matches("(?:envi|mand)\\w+ .*") && w.find()) { String e = Text.key(w.group()); teach = e.contains("sempre") ? Zap.SEMPRE : e.contains("vez") || e.contains("nao") ? "nao" : Zap.MES; k = Text.key(said.trim().substring(0, w.start())).replaceFirst("^(?:fom|fon|ofom|oni|onira|nexus) ", ""); }
        if (k.matches("(?:mostr\\w+ |abr\\w+ |ver |lista\\w* |quero ver )?(?:o que|as respostas que|tudo que) (?:voce|vc|a fom|eu) (?:ja )?(?:te )?(?:aprendeu|ensinei|sabe responder)(?: (?:no|do|para o) (?:whats\\w*|zap))|(?:mostr\\w+|abr\\w+|ver|lista\\w*) (?:as )?respostas (?:aprendidas|ensinadas)(?: (?:no|do) (?:whats\\w*|zap))?")) { int n = zap(c).aprendidas().size(); if (n == 0) return "Ainda não aprendi nenhuma resposta do WhatsApp."; list(c); return n == 1 ? "1 resposta aprendida. Está na tela." : n + " respostas aprendidas. Estão na tela."; }
        if (k.matches("(?:mostr\\w+|abr\\w+|ver|veja|quais(?: sao)?|tem) (?:as |os )?(?:respostas|rascunhos|mensagens)(?: prontas?| pendentes?)?(?: (?:do|no) (?:whats\\w*|zap))|quem (?:esta|ta) esperando (?:resposta|no whats\\w*)(?: no whats\\w*)?")) { if (l.isEmpty()) return on(c) ? "Nenhuma resposta esperando você." : "O Comando WhatsApp está desligado. Diga: ligue o comando WhatsApp."; showAll(); return l.size() == 1 ? "1 resposta pronta, para " + l.get(0).t.title + "." : l.size() + " respostas prontas: " + String.join(", ", names(l)) + "."; }
        if (l.isEmpty()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(?:pode )?(envi\\w+|mand\\w+|descart\\w+|apag\\w+|cancel\\w+) (?:a |essa |esta )?resposta(?: pronta)?(?: (?:d[aeo]|para|pra|pro|ao?)(?: [ao])? (.{2,40}?))?(?: no whats\\w*)?$").matcher(k);
        if (m.find()) { String who = m.group(2) == null ? "" : m.group(2); if (who.matches("whats\\w*|zap|cliente")) who = ""; Draft d = pick(l, who); if (d == null) return who.isEmpty() ? "Há mais de uma: " + String.join(", ", names(l)) + ". Diga de quem." : "Não tenho resposta pronta para " + who + "."; if (!m.group(1).matches("envi.*|mand.*")) { forget(c, d); return "Descartei a resposta para " + d.t.title + "."; } return deliver(c, d.id, d.text, teach); }
        m = TELL.matcher(said.trim()); if (m.find()) { Draft d = pick(l, Text.key(m.group(1))); if (d == null) return null; String x = m.group(2).trim(); d.text = Character.toUpperCase(x.charAt(0)) + x.substring(1); d.own = true; show(c, d); return "Escrevi a resposta para " + d.t.title + ". Confira e toque em Enviar, ou diga: envie a resposta."; }
        return null;
    }
    private static java.util.List<String> names(java.util.List<Draft> l) { java.util.List<String> n = new ArrayList<>(); for (Draft d : l) n.add(d.t.title); return n; }
    private static Draft pick(java.util.List<Draft> l, String who) { if (who.isEmpty()) return l.size() == 1 ? l.get(0) : null; Draft one = null; for (Draft d : l) if ((" " + Text.key(d.t.title) + " ").contains(" " + who + " ")) { if (one != null) return null; one = d; } return one; }
    /** Without this permission the ready answer exists only inside OFOM: say it, never fail in silence. */
    private static String blocked(Context c) { NotificationManager nm = c.getSystemService(NotificationManager.class); NotificationChannel ch = nm.getNotificationChannel("whatsapp_resposta"); return nm.areNotificationsEnabled() && (ch == null || ch.getImportance() != NotificationManager.IMPORTANCE_NONE) ? "" : " Atenção: as notificações da OFOM estão desligadas no Android, então a resposta pronta só aparece com a OFOM aberta. Ligue em Ajustes, Aplicativos, OFOM, Notificações."; }
    static String status(Context c) {
        SharedPreferences p = prefs(c); String day = java.time.LocalDate.now().toString(); if (!day.equals(p.getString("dia", ""))) return (on(c) ? "Comando WhatsApp ligado" : "Comando WhatsApp desligado") + ", sem atividade hoje.";
        return (on(c) ? "Comando WhatsApp ligado." : "Comando WhatsApp desligado.") + (alone(c) ? " Envio sozinha o que está na base." : " Eu preparo, você envia.") + " Hoje: " + p.getInt("enviadas", 0) + " enviadas por você, " + (p.getInt("respondidas", 0) + p.getInt("claude", 0)) + " enviadas sozinha, " + p.getInt("lucca", 0) + " perguntas para você, " + drafts().size() + " esperando agora, " + p.getInt("contatos", 0) + " contatos salvos. Respostas aprendidas: " + zap(c).learnedCount() + "." + (on(c) ? blocked(c) : "");
    }
    private static synchronized void count(Context c, String what) { SharedPreferences p = prefs(c); String day = java.time.LocalDate.now().toString(); SharedPreferences.Editor e = p.edit(); if (!day.equals(p.getString("dia", ""))) { e.putString("dia", day).putInt("respondidas", 0).putInt("claude", 0).putInt("lucca", 0).putInt("contatos", 0).putInt("enviadas", 0); e.apply(); } p.edit().putInt(what, p.getInt(what, 0) + 1).apply(); }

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
    static final class Talk {
        final String chat, title, text, mark; final boolean group, customerLast; final Notification.Action reply; final long at = SystemClock.elapsedRealtime();
        Talk(String c, String t, String x, String m, boolean g, boolean l, Notification.Action r) { chat = c; title = t; text = x; mark = m; group = g; customerLast = l; reply = r; }
    }
    private static boolean whatsapp(StatusBarNotification s) { for (String p : PACKAGES) if (p.equals(s.getPackageName())) return true; return false; }
    /* What went out from here or from the WhatsApp button, by conversation: WhatsApp puts the answer back in the same notification, and it is not a message from the customer (Lucca, 02/01/2027). */
    private static final Map<String,java.util.LinkedHashMap<String,Long>> OURS = new HashMap<>();
    private static void ours(String chat, String text) { String k = Zap.igual(text); if (k.isEmpty()) return; synchronized (OURS) { java.util.LinkedHashMap<String,Long> m = OURS.computeIfAbsent(chat, x -> new java.util.LinkedHashMap<>()); m.remove(k); m.put(k, System.currentTimeMillis()); while (m.size() > 12) m.remove(m.keySet().iterator().next()); while (OURS.size() > 60) OURS.remove(OURS.keySet().iterator().next()); } }
    private static boolean isOurs(String chat, CharSequence text, long time) { if (text == null) return false; String k = Zap.igual(text.toString()); synchronized (OURS) { java.util.LinkedHashMap<String,Long> m = OURS.get(chat); Long at = m == null ? null : m.get(k); return at != null && (time <= 0 || time > at - 15_000) && System.currentTimeMillis() - at < (k.length() < 20 ? 90_000L : 12 * 3_600_000L); /* "ok" and "bom dia" the customer also says */ } }
    /** Written by the owner: no sender, a sender that is the owner of the notification, "Você", or what was sent from here. */
    private static boolean mine(StatusBarNotification s, Bundle x, Bundle m) {
        CharSequence who = m.getCharSequence("sender"); Parcelable p = m.getParcelable("sender_person"); android.app.Person person = p instanceof android.app.Person ? (android.app.Person) p : null; if (who == null && p == null) return true;
        Parcelable me = x.getParcelable("android.messagingUser"); android.app.Person self = me instanceof android.app.Person ? (android.app.Person) me : null; CharSequence selfName = self != null ? self.getName() : x.getCharSequence("android.selfDisplayName");
        return Zap.souEu(who != null ? who.toString() : person == null || person.getName() == null ? "" : person.getName().toString(), selfName == null ? "" : selfName.toString(), person != null && self != null && person.getKey() != null && person.getKey().equals(self.getKey())) || isOurs(s.getKey(), m.getCharSequence("text"), m.getLong("time"));
    }
    /** For Avisos: a WhatsApp notification that only shows what the owner has just answered is not news. */
    static boolean answered(StatusBarNotification s) {
        if (!whatsapp(s)) return false; Bundle x = s.getNotification().extras; if (x == null) return false; Parcelable[] l = x.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (l != null && l.length > 0 && l[l.length - 1] instanceof Bundle) return mine(s, x, (Bundle) l[l.length - 1]);
        CharSequence t = x.getCharSequence(Notification.EXTRA_TEXT); return t != null && (isOurs(s.getKey(), t, 0) || Zap.vocePrefixo(t.toString()));
    }
    /** Null when the notification is not a conversation. */
    private static Talk read(StatusBarNotification s) {
        Notification n = s.getNotification(); if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return null; Bundle x = n.extras;
        Parcelable[] msgs = x.getParcelableArray(Notification.EXTRA_MESSAGES); if (msgs == null || msgs.length == 0) return null;
        Bundle last = (Bundle) msgs[msgs.length - 1]; CharSequence body = last.getCharSequence("text"); if (body == null) return null;
        boolean mine = mine(s, x, last);
        CharSequence ct = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE); String title = String.valueOf(ct != null ? ct : x.getCharSequence(Notification.EXTRA_TITLE, ""));
        boolean group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) || ct != null; String text = body.toString();
        // "Oi", "tudo bem?", "tem cupom?" in three messages is one question: what came since the last answer, at most four.
        for (int i = msgs.length - 2, k = 1; !mine && !group && i >= 0 && k < 4; i--, k++) { Bundle b = (Bundle) msgs[i]; CharSequence t = b.getCharSequence("text"); if (t == null || mine(s, x, b) || last.getLong("time") - b.getLong("time") > 20 * 60_000L) break; text = t + "\n" + text; }
        return new Talk(s.getKey(), title, text, body + "|" + last.getLong("time") + (mine ? "|eu" : ""), group, !mine, replyAction(n));
    }
    /** Called by Avisos for every notification. Does nothing unless the command is on and the notification is a WhatsApp chat. */
    static void seen(Context c, StatusBarNotification s) {
        try {
            if (!on(c) || !whatsapp(s) || s.getPackageName().equals(PACKAGES[1]) && installed(c, PACKAGES[0])) return; /* with WhatsApp Business here, the personal one is left alone */ Talk t = read(s); if (t == null || !WAITING.posted(t.chat, t.mark) || t.reply == null) return;
            if (System.currentTimeMillis() - prefs(c).getLong("base_em", 0) > 6 * 3_600_000L) refresh(c);
            WORK.schedule(() -> decide(c, t), alone(c) ? 0 : SETTLE, TimeUnit.MILLISECONDS); // a little time for the customer to finish writing
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    /** Called by Avisos when a notification leaves: the owner read or answered it on some device. What was waiting for that conversation is not sent any more.
     *  An update that removes and posts again brings the same message back within {@link Pendente#GRACE}; after our own answer there is nothing left to cancel. */
    static void gone(Context c, StatusBarNotification s, int why) {
        if (!whatsapp(s) || why == android.service.notification.NotificationListenerService.REASON_CANCEL || why == android.service.notification.NotificationListenerService.REASON_CANCEL_ALL || why == android.service.notification.NotificationListenerService.REASON_LISTENER_CANCEL || why == android.service.notification.NotificationListenerService.REASON_LISTENER_CANCEL_ALL) return; // cleared from the bar here: nobody answered the customer
        gone(s); String chat = s.getKey(); WORK.schedule(() -> { Draft d = DRAFTS.get(chat); if (d != null && WAITING.look(chat, d.t.mark, SystemClock.elapsedRealtime()) == Pendente.Now.DROP) forget(c, d); }, Pendente.GRACE + 500, TimeUnit.MILLISECONDS);
    }
    static void gone(StatusBarNotification s) { if (whatsapp(s)) WAITING.removed(s.getKey(), SystemClock.elapsedRealtime()); }
    private static Notification.Action replyAction(Notification n) {
        if (n.actions == null) return null;
        for (Notification.Action a : n.actions) { RemoteInput[] r = a.getRemoteInputs(); if (r != null && r.length > 0 && (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_REPLY || String.valueOf(a.title).toLowerCase(java.util.Locale.ROOT).matches(".*(respond|reply).*"))) return a; }
        return null;
    }

    private static boolean stale(Context c, Talk t) { return !on(c) || WAITING.look(t.chat, t.mark, SystemClock.elapsedRealtime()) == Pendente.Now.DROP; }
    private static void decide(Context c, Talk t) {
        try {
            if (stale(c, t) || t.group || !t.customerLast) return; Zap z = zap(c); boolean alone = alone(c); Zap.Decision d = z.fromBase(t.text); save(c, t.title, t.text, d.label);
            if (d.kind == Zap.Kind.SEND) {
                // By itself only what the company's base says, word for word, and at the pace of the base.
                if (alone && d.why.startsWith("base: ") && z.pace(t.chat, System.currentTimeMillis()).isEmpty()) { later(c, z, t, d.text, "", false); return; }
                propose(c, new Draft(t, d.text, d.why.equals("aprendida") ? "resposta que você ensinou" : d.why.equals("parecida") ? "uma pergunta parecida que você já respondeu" : "base da empresa", "", d.label)); return;
            }
            if (d.kind == Zap.Kind.LUCCA) { question(c, t, d, d.why.equals("assunto do Lucca") ? "Esse assunto é com você." : "É " + d.why + "."); return; }
            if (Zap.empresa(t.text)) { question(c, t, d, "É sobre a empresa e a base não tem essa informação."); CLAUDE.execute(() -> better(c, z, t, d.label)); }
            else CLAUDE.execute(() -> general(c, z, t, d));
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    /** Claude, on the owner's PC, reads the whole base: when he knows, his answer takes the place of the question. */
    private static void better(Context c, Zap z, Talk t, String label) {
        try {
            if (com.aiuniverse.nexus.core.SoBase.fechado() || stale(c, t) || !z.ask(t.chat, System.currentTimeMillis()).isEmpty()) return; String answer = claude(c, t.text, z.guide()).trim(); Draft now = DRAFTS.get(t.chat);
            if (!z.problem(t.text, answer).isEmpty() || stale(c, t) || now == null || now.own || !now.t.mark.equals(t.mark)) return; propose(c, new Draft(t, answer, "Claude, com a base da empresa", "", label));
        } catch (ClaudeMode.Off e) { /* the PC is off: the question stays */ } catch (InterruptedException e) { Thread.currentThread().interrupt(); } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    /** Not about the company: Claude on the PC, or else one of the free AIs of the tablet. They see the words of the message, never who wrote it. */
    private static void general(Context c, Zap z, Talk t, Zap.Decision d) {
        String answer = "", who = "";
        try {
            if (stale(c, t)) return;
            if (!com.aiuniverse.nexus.core.SoBase.fechado()) {
                try { answer = ClaudeMode.bridge(c) == null ? "" : claude(c, t.text, Zap.geral()).trim(); who = "Claude"; } catch (ClaudeMode.Off e) { answer = ""; } catch (InterruptedException e) { throw e; } catch (Exception e) { answer = ""; }
                if (answer.isEmpty()) { AiRouter.Reply r = AgentEngine.get(c).llm.chat(new org.json.JSONArray().put(new JSONObject().put("role", "system").put("content", Zap.geral())).put(new JSONObject().put("role", "user").put("content", Zap.forClaude(t.text))), "rapida"); answer = r.text == null ? "" : r.text.replaceAll("(?s)<think>.*?</think>", "").trim(); who = "IA"; }
            }
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; } catch (Exception e) { ErrLog.add("comando whatsapp", e); answer = ""; }
        if (stale(c, t)) return; String no = z.problem(t.text, answer);
        if (no.isEmpty()) propose(c, new Draft(t, answer, who, "", d.label)); else question(c, t, d, answer.isEmpty() ? "Não sei responder isso, e nenhuma IA respondeu agora." : "Não tenho certeza da resposta.");
    }

    /* ---- Answers ready for the owner's touch. Only in memory: the customer's words are never written to disk. ---- */
    private static final long SETTLE = 4_000L; static volatile java.util.function.BiConsumer<String,Object> screen;
    static final class Draft { final Talk t; final String id, source, ask, label, first; volatile String text; volatile boolean own; Draft(Talk t, String text, String source, String ask, String label) { this.t = t; this.text = text; this.source = source; this.ask = ask; this.label = label; first = text; id = Integer.toHexString((t.chat + t.mark).hashCode()); } }
    private static final Map<String,Draft> DRAFTS = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>());
    static java.util.List<Draft> drafts() { synchronized (DRAFTS) { return new ArrayList<>(DRAFTS.values()); } }
    private static boolean installed(Context c, String p) { try { c.getPackageManager().getPackageInfo(p, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; } }
    private static void question(Context c, Talk t, Zap.Decision d, String why) { count(c, "lucca"); String find = d.kind == Zap.Kind.LUCCA ? "" : zap(c).procura(t.text); propose(c, new Draft(t, find.isEmpty() ? Zap.espera(t.text, d) : find, "", why + " O que eu respondo?", d.label)); }
    private static void propose(Context c, Draft d) { synchronized (DRAFTS) { DRAFTS.remove(d.t.chat); DRAFTS.put(d.t.chat, d); while (DRAFTS.size() > 20) DRAFTS.remove(DRAFTS.keySet().iterator().next()); } show(c, d); }
    private static JSONObject json(Draft d) throws org.json.JSONException { return new JSONObject().put("id", d.id).put("chat", Integer.toHexString(d.t.chat.hashCode())).put("nome", d.t.title).put("mensagem", Sigilo.code(d.t.text) ? "Conteúdo escondido por segurança." : d.t.text).put("resposta", d.text).put("fonte", d.source).put("pergunta", d.ask).put("ensinar", ensino(d)).put("nao_ensina", Zap.naoEnsina(d.t.text, "")); }
    /** What is marked in "Ensinar a FOM" when the person does not choose: the base already knows its own answers; the rest is worth 30 days. */
    private static String ensino(Draft d) { return d.source.equals("base da empresa") || d.source.equals("resposta que você ensinou") ? "nao" : Zap.MES; }
    /** In OFOM, a card; anywhere else, a notification with the button. */
    private static void show(Context c, Draft d) {
        java.util.function.BiConsumer<String,Object> s = screen; if (s != null && MainActivity.resumed) try { s.accept("zap_resposta", json(d)); return; } catch (org.json.JSONException e) { ErrLog.add("comando whatsapp", e); }
        notice(c, d);
    }
    /** The page asks for what is waiting when it comes back to the front. */
    static void showAll() { java.util.function.BiConsumer<String,Object> s = screen; if (s != null) for (Draft d : drafts()) try { s.accept("zap_resposta", json(d)); } catch (org.json.JSONException e) { ErrLog.add("comando whatsapp", e); } }
    static void forget(Context c, Draft d) { DRAFTS.remove(d.t.chat, d); c.getSystemService(NotificationManager.class).cancel("zap:" + d.t.chat, 1); java.util.function.BiConsumer<String,Object> s = screen; if (s != null) s.accept("zap_fora", Integer.toHexString(d.t.chat.hashCode())); }
    /** Everything learned, on the screen, to be corrected or forgotten. */
    static void list(Context c) { java.util.function.BiConsumer<String,Object> s = screen; if (s != null) s.accept("zap_aprendidas", new org.json.JSONArray(zap(c).aprendidas())); }
    static String change(Context c, String q, String answer, String v) { boolean ok = zap(c).mudar(q, answer, v); list(c); return ok ? answer.trim().isEmpty() ? "Esqueci essa resposta." : "Resposta atualizada." : "Não achei essa resposta."; }
    private static Draft byId(String id) { for (Draft d : drafts()) if (d.id.equals(id)) return d; return null; }
    /** From the card: enviar, abrir or descartar. Returns what to tell, or "". */
    static String act(Context c, String op, String id, String text, String teach) {
        Draft d = byId(id); if (d == null) return "Essa conversa já mudou. Espere a resposta nova.";
        if (op.equals("descartar")) { forget(c, d); return ""; }
        if (op.equals("abrir")) { d.text = text; d.own = true; try { c.startActivity(chat(c, d).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return phone(c, d.t.title).isEmpty() ? "Abri o WhatsApp. Não tenho o número dessa pessoa para já deixar o texto escrito lá." : ""; } catch (RuntimeException e) { return "O WhatsApp não abriu."; } }
        return deliver(c, id, text, teach);
    }
    static String deliver(Context c, String id, String text) { return deliver(c, id, text, ""); }
    /** The owner touched Enviar (or said so). The last look is at Android: if the customer wrote again, the old answer does not go. */
    /** @param teach sempre, 30, nao, or "" for what fits */
    static synchronized String deliver(Context c, String id, String text, String teach) {
        Draft d = byId(id); String x = text == null ? "" : text.trim(); if (d == null) return "Essa conversa já mudou. Espere a resposta nova."; if (x.isEmpty()) return "Escreva a resposta antes de enviar.";
        StatusBarNotification s = Avisos.find(d.t.chat); Talk live = s == null ? null : read(s); if (live != null && !live.mark.equals(d.t.mark)) return live.customerLast ? d.t.title + " escreveu de novo. Estou preparando outra resposta." : "Essa conversa já foi respondida.";
        ours(d.t.chat, x); // before it goes: the notification with it comes back in an instant
        if (!send(c, live != null && live.reply != null ? live.reply : d.t.reply, x)) return "O WhatsApp não aceitou a resposta por aqui. Toque em Abrir no WhatsApp.";
        Zap z = zap(c); z.sent(d.t.chat, System.currentTimeMillis()); count(c, "enviadas");
        // What the owner wrote or approved is worth for the next one who asks the same thing. The safe sentence teaches nothing, nor does a text with someone's data.
        boolean chosen = teach.equals(Zap.SEMPRE) || teach.equals(Zap.MES); String how = chosen ? teach : teach.equals("nao") || ensino(d).equals("nao") || !d.ask.isEmpty() && x.equals(d.first) ? "" : Zap.MES, learned = "";
        if (!how.isEmpty()) { String no = Zap.naoEnsina(d.t.text, x); if (no.isEmpty() && z.learn(d.t.text, x, d.label, how)) learned = how.equals(Zap.SEMPRE) ? " Aprendi, e vale sempre." : " Aprendi, e vale por 30 dias."; else if (chosen) learned = " Essa eu não guardei: " + (no.isEmpty() ? "não consegui gravar" : no) + "."; }
        forget(c, d); return "Enviado para " + d.t.title + "." + learned;
    }
    static String phone(Context c, String title) {
        String n = Zap.unsaved(title) ? title.replaceAll("\\D", "") : "";
        if (n.isEmpty() && c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) try (android.database.Cursor q = c.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, new String[]{"data1"}, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + "=?", new String[]{title}, null)) { Set<String> all = new HashSet<>(); while (q != null && q.moveToNext()) { String v = String.valueOf(q.getString(0)).replaceAll("\\D", ""); if (v.length() >= 10) all.add(v.length() <= 11 ? "55" + v : v); } if (all.size() == 1) n = all.iterator().next(); } catch (RuntimeException e) { ErrLog.add("comando whatsapp", e); }
        return n.length() == 10 || n.length() == 11 ? "55" + n : n.length() >= 12 ? n : "";
    }
    /** The conversation in WhatsApp, with the answer already in its box when the number is known. */
    private static Intent chat(Context c, Draft d) {
        String pkg = d.t.chat.contains("|" + PACKAGES[0] + "|") ? PACKAGES[0] : PACKAGES[1], n = phone(c, d.t.title); if (!n.isEmpty()) return new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/" + n + "?text=" + android.net.Uri.encode(d.text))).setPackage(pkg);
        Intent open = c.getPackageManager().getLaunchIntentForPackage(pkg); return open == null ? new Intent(c, MainActivity.class) : open;
    }
    private static android.app.PendingIntent tap(Context c, Draft d, String op, boolean writes) { return android.app.PendingIntent.getBroadcast(c, (d.id + op).hashCode(), new Intent(c, Toque.class).setAction(op).putExtra("id", d.id), android.app.PendingIntent.FLAG_UPDATE_CURRENT | (writes ? android.app.PendingIntent.FLAG_MUTABLE : android.app.PendingIntent.FLAG_IMMUTABLE)); }
    private static void notice(Context c, Draft d) {
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class); nm.createNotificationChannel(new NotificationChannel("whatsapp_resposta", "Comando WhatsApp: resposta pronta", NotificationManager.IMPORTANCE_HIGH));
            String asked = Sigilo.code(d.t.text) ? "Conteúdo escondido por segurança." : d.t.text, body = "Cliente: " + (asked.length() > 300 ? asked.substring(0, 299) + "…" : asked) + (d.ask.isEmpty() ? "" : "\n\n" + d.ask) + (d.text.isEmpty() ? "" : "\n\nResposta pronta: " + d.text);
            int im = android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT; Notification.Builder b = new Notification.Builder(c, "whatsapp_resposta").setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle((d.ask.isEmpty() ? "Resposta pronta: " : "Me ajuda com ") + d.t.title).setContentText(d.ask.isEmpty() ? d.text : d.ask).setStyle(new Notification.BigTextStyle().bigText(body)).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(android.app.PendingIntent.getActivity(c, d.id.hashCode(), new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), im));
            if (!d.text.isEmpty()) { Notification.Action.Builder go = new Notification.Action.Builder(null, "Enviar", tap(c, d, "enviar", false)); if (android.os.Build.VERSION.SDK_INT >= 31) go.setAuthenticationRequired(true); b.addAction(go.build()); }
            b.addAction(new Notification.Action.Builder(null, "Escrever outra", tap(c, d, "outra", true)).addRemoteInput(new RemoteInput.Builder("texto").setLabel("Resposta para " + d.t.title).build()).build());
            b.addAction(new Notification.Action.Builder(null, "Abrir no WhatsApp", android.app.PendingIntent.getActivity(c, (d.id + "abrir").hashCode(), chat(c, d), im)).build()); nm.notify("zap:" + d.t.chat, 1, b.build());
        } catch (Exception e) { ErrLog.add("comando whatsapp", e); }
    }
    /** The buttons of the notification. */
    public static final class Toque extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String id = String.valueOf(i.getStringExtra("id")); Draft d = byId(id); String text = d == null ? "" : d.text; Bundle r = RemoteInput.getResultsFromIntent(i); if ("outra".equals(i.getAction())) { CharSequence x = r == null ? null : r.getCharSequence("texto"); text = x == null ? "" : x.toString(); }
            String say = deliver(c, id, text), name = d == null ? "" : d.t.chat; if (say.startsWith("Enviado")) return;
            c.getSystemService(NotificationManager.class).notify("zap:" + name, 1, new Notification.Builder(c, "whatsapp_resposta").setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("Não enviei").setContentText(say).setAutoCancel(true).build());
        }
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
            ours(t.chat, answer);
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
