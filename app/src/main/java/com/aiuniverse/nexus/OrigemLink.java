package com.aiuniverse.nexus;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import com.aiuniverse.nexus.core.acao.Aparelho;
import com.aiuniverse.nexus.core.acao.Central;
import com.aiuniverse.nexus.core.acao.Origem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** "Abrir origem" on the tablet: the same place a touch on the notification would open. The touch of each notification stays in memory after the notification
 *  leaves the bar, until OFOM closes; nothing of it is written. Opening sends, answers and pays nothing. */
final class OrigemLink {
    private OrigemLink() {}
    private static final String GMAIL = "com.google.android.gm", CLAUDE = "com.anthropic.claude", CHROME = "com.android.chrome";
    private static final class Toque { String key, pkg, face; PendingIntent go; }
    private static final Map<String,Toque> TOQUES = new LinkedHashMap<String,Toque>() { @Override protected boolean removeEldestEntry(Map.Entry<String,Toque> e) { return size() > 120; } };
    /** identity of the card → key of the notification. */
    private static final Map<String,String> CARDS = new LinkedHashMap<String,String>() { @Override protected boolean removeEldestEntry(Map.Entry<String,String> e) { return size() > 300; } };

    /** Called for what is shown in OFOM: banks, password apps and codes never get here. */
    static void guardar(StatusBarNotification s, String title, String text) {
        PendingIntent p = s.getNotification().contentIntent; if (p == null) return; long when = s.getNotification().when > 0 ? s.getNotification().when : s.getPostTime(); Toque t = new Toque(); t.key = s.getKey(); t.pkg = s.getPackageName(); t.face = title + " " + text; t.go = p;
        // Gmail uses one notification per e-mail, WhatsApp one per conversation: the newest touch of each key is the one that is worth.
        synchronized (TOQUES) { TOQUES.remove(t.key); TOQUES.put(t.key, t); CARDS.put(Aparelho.identidade(t.key, when), t.key); }
    }
    private static boolean tocar(Context c, Toque t) {
        if (t == null) return false; if (Avisos.open(t.key)) return true;
        try { if (Build.VERSION.SDK_INT >= 34) { ActivityOptions o = ActivityOptions.makeBasic(); o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED); t.go.send(c, 0, null, null, null, null, o.toBundle()); } else t.go.send(); return true; } catch (PendingIntent.CanceledException | RuntimeException e) { return false; }
    }
    private static boolean tem(Context c, String pkg) { return c.getPackageManager().getLaunchIntentForPackage(pkg) != null; }
    private static boolean ir(Context c, Intent i) { try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { return false; } }
    private static boolean app(Context c, String... pkgs) { for (String p : pkgs) { Intent i = c.getPackageManager().getLaunchIntentForPackage(p); if (i != null && ir(c, i)) return true; } return false; }
    private static boolean pagina(Context c, String url, String pkg) { Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE); if (!pkg.isEmpty() && tem(c, pkg) && ir(c, new Intent(i).setPackage(pkg))) return true; return ir(c, i); }

    /** @return what was opened, or "" when there is no way there (exata) or not even an application for it. */
    static String abrir(Context c, Central.Item i, boolean exata) { return abrir(c, i.idOrigem, i.e.origem, i.e.remetente, i.e.link, i.e.assunto + " " + i.e.resumo, i.sessao, i.e.empresa, exata); }
    static String abrir(Context c, String id, String origem, String remetente, String link, String texto, String sessao, String empresa, boolean exata) {
        String app = Origem.aplicativo(origem, remetente), quem = remetente.isEmpty() ? "" : " com " + remetente;
        if (exata) {
            Toque t; synchronized (TOQUES) { String k = CARDS.get(id); t = k == null ? null : TOQUES.get(k); } if (tocar(c, t)) return app.equals("whatsapp") ? "Abri a conversa" + quem + " no WhatsApp." : "Abri a mensagem no aplicativo de onde ela veio.";
            if (app.equals("whatsapp") && origem.equals("whatsapp")) { String n = ZapLink.phone(c, remetente); for (String p : ZapLink.PACKAGES) if (!n.isEmpty() && tem(c, p) && ir(c, new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + n)).setPackage(p))) return "Abri a conversa" + quem + " no WhatsApp."; return ""; }
            if (origem.equals("onira") && !empresa.isEmpty()) { java.util.function.BiConsumer<String,Object> s = AcaoLink.screen; com.aiuniverse.nexus.core.business.Business z = BusinessLink.get(c).z; com.aiuniverse.nexus.core.business.Company e; synchronized (z) { e = z.books.named(com.aiuniverse.nexus.core.Text.key(empresa)); } if (s == null || e == null) return ""; s.accept("biz_go", e.id); return "Abri o painel da " + e.name() + "."; }
            if (sessao.startsWith("pc:")) { java.util.function.BiConsumer<String,Object> s = AcaoLink.screen; if (s != null) s.accept("claude_open", sessao.substring(3)); return "Abri Missões, onde o Claude do computador espera a sua resposta."; }
            String[] from = app.equals("gmail") ? new String[]{GMAIL} : app.equals("claude") ? new String[]{CLAUDE} : new String[0];
            for (String p : from) { List<Toque> l = new ArrayList<>(); List<String> faces = new ArrayList<>(); synchronized (TOQUES) { for (Toque x : TOQUES.values()) if (x.pkg.equals(p)) { l.add(x); faces.add(x.face); } } int at = Origem.mesma(texto, faces); if (at >= 0 && tocar(c, l.get(at))) return app.equals("gmail") ? "Abri esse e-mail no Gmail." : "Abri essa conversa no Claude."; }
            String u = Origem.link(link); if (u.isEmpty()) return "";
            // The Gmail app does not understand the address of one message and stops at the inbox: the browser goes to the message.
            if (u.startsWith("https://mail.google.com/")) return pagina(c, u, CHROME) ? "Abri esse e-mail no navegador. Se pedir, entre com a conta da loja." : "";
            if (u.startsWith("https://claude.ai/")) return pagina(c, u, CLAUDE) ? "Abri essa conversa no Claude." : ""; return pagina(c, u, "") ? "Abri a página desse aviso." : "";
        }
        switch (app) {
            case "whatsapp": return app(c, ZapLink.PACKAGES) ? "Abri o WhatsApp. Não achei o número dessa pessoa para ir direto à conversa." : "";
            case "gmail": return app(c, GMAIL) || pagina(c, Origem.pagina(app), "") ? "Abri o Gmail. Este aviso não trouxe o endereço do e-mail; procure por: " + resumo(texto) : "";
            case "claude": return app(c, CLAUDE) || pagina(c, Origem.pagina(app), "") ? "Abri o Claude. Este aviso não trouxe o endereço da conversa; procure por: " + resumo(texto) : "";
            case "instagram": return app(c, "com.instagram.android") ? "Abri o Instagram." : pagina(c, "https://www.instagram.com/", "") ? "Abri o Instagram no navegador." : "";
            case "sms": { String p = android.provider.Telephony.Sms.getDefaultSmsPackage(c); return p != null && app(c, p) ? "Abri as mensagens." : ""; }
            default: { String u = Origem.pagina(app); return !u.isEmpty() && pagina(c, u, "") ? "Abri a página do serviço." : ""; }
        }
    }
    private static String resumo(String t) { String s = t.trim().replaceAll("\\s+", " "); int p = s.indexOf(". "); if (p > 12) s = s.substring(0, p); return s.length() > 80 ? s.substring(0, 79) + "…" : s; }
}
