package com.aiuniverse.nexus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.aiuniverse.nexus.core.Anexo;
import com.aiuniverse.nexus.core.business.link.Net;
import com.aiuniverse.nexus.core.fontes.Fontes;
import com.aiuniverse.nexus.core.fontes.Google;
import com.aiuniverse.nexus.core.fontes.Pluggy;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** The bank and the Google account of the person, connected on the tablet. The codes are typed in Android's own window, tried, and only then kept in the Keystore. */
final class FontesLink {
    private static final ExecutorService NET = Executors.newSingleThreadExecutor();
    private FontesLink() {}
    static Net.Keys keys(Vault v) { return new Net.Keys() { public String get(String n) { return v.get("fonte:" + n); } public void put(String n, String x) { try { v.put("fonte:" + n, x); } catch (Exception e) { ErrLog.add("cofre", e); } } }; }
    private static Net.Keys temp(Map<String,String> t) { return new Net.Keys() { public String get(String n) { return t.getOrDefault(n, ""); } public void put(String n, String x) { t.put(n, x); } }; }

    static Fontes.Port port(Context app) {
        return new Fontes.Port() {
            private AgentEngine engine() { return AgentEngine.get(app); }
            public String statement(String name, String ofx) throws Exception { return FinLink.get(app).statement(name, ofx, engine()); }
            public String pdf(byte[] b) { try { PdfText.Result r = PdfText.read(app, b, ""); return r.ok() ? r.text : null; } catch (Exception e) { return null; } }
            public String twin(Anexo.Facts f) { return FinLink.get(app).twin(f.type, f.value, f.day); }
            public String enter(Anexo.Facts f) { return FinLink.get(app).enter(f); }
            public boolean present() { return MainActivity.resumed; }
        };
    }
    static JSONObject state(Context c) throws Exception { AgentEngine e = AgentEngine.get(c); Fontes f = CoreDevice.get(c, e.tools, e).fontes; return new JSONObject().put("op", "fontes").put("banco", f.bank.connected()).put("google", f.google.connected()).put("dias", f.bank.connected() ? f.bank.left(LocalDate.now()) : 0); }

    /** @return true when it was one of its actions. {@code tell} shows the new state on the screen. */
    static boolean ui(Activity a, String op, String which, java.util.function.Consumer<JSONObject> tell) throws Exception {
        AgentEngine e = AgentEngine.get(a); Fontes f = CoreDevice.get(a, e.tools, e).fontes; boolean bank = which.equals("banco");
        switch (op) {
            case "fontes": tell.accept(state(a)); return true;
            case "fonte_conectar": a.runOnUiThread(() -> { if (bank) askBank(a, f, "", tell); else askGoogle(a, f, "", "", tell); }); return true;
            case "fonte_desligar": if (bank) f.bank.forget(); else f.google.forget(); e.ui("notice", bank ? "Banco desligado do tablet. Para retirar a autorização, entre também no site da Pluggy." : "Google desligado do tablet. Para retirar de vez, apague o script na sua conta."); tell.accept(state(a)); return true;
            // Only these fixed pages: the web screen asks by name and never sends an address.
            case "fonte_site": { String url = bank ? "https://passport.pluggy.ai" : "https://script.google.com"; a.runOnUiThread(() -> { try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (android.content.ActivityNotFoundException x) { e.ui("notice", "Não encontrei um navegador."); } }); return true; }
            default: return false;
        }
    }
    private static TextView say(Activity a, String t) { TextView v = new TextView(a); v.setText(t); int p = (int) (8 * a.getResources().getDisplayMetrics().density); v.setPadding(0, p, 0, p / 2); return v; }
    private static EditText field(Activity a, String hint, boolean secret) { EditText e = new EditText(a); e.setHint(hint); e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_TEXT | (secret ? InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)); e.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO); return e; }
    private static LinearLayout box(Activity a, String problem) { LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); int p = (int) (20 * a.getResources().getDisplayMetrics().density); l.setPadding(p, 0, p, 0); if (!problem.isEmpty()) { TextView t = say(a, "Não conectou: " + problem); t.setTextColor(0xFFFF9F9F); l.addView(t); } return l; }
    private static boolean gone(Activity a) { return a.isFinishing() || a.isDestroyed(); }

    private static void askBank(Activity a, Fontes f, String problem, java.util.function.Consumer<JSONObject> tell) {
        if (gone(a)) return; LinearLayout l = box(a, problem); l.addView(say(a, "No site passport.pluggy.ai: autorize o seu banco, abra Acesso via API, ligue e escolha o banco. Copie os três códigos de lá."));
        EditText id = field(a, "Client ID", false), secret = field(a, "Client Secret", true), items = field(a, "Item ID (vários: separe por vírgula)", false); l.addView(id); l.addView(secret); l.addView(items); l.addView(say(a, "Só leitura do extrato. Os dados do banco passam pela Pluggy. Nunca escreva aqui a senha do banco."));
        ScrollView s = new ScrollView(a); s.addView(l);
        new AlertDialog.Builder(a).setTitle("Conectar banco (Open Finance)").setView(s).setNegativeButton("Cancelar", null).setPositiveButton("Testar e salvar", (d, w) -> {
            String i = id.getText().toString(), k = secret.getText().toString(), t = items.getText().toString(), bad = Pluggy.problem(i, k, t); secret.setText(""); if (!bad.isEmpty()) { askBank(a, f, bad, tell); return; } AgentEngine.get(a).ui("notice", "Conferindo com a Pluggy…");
            NET.execute(() -> { Map<String,String> m = new HashMap<>(); Pluggy p = new Pluggy(Net.WEB, temp(m)); LocalDate now = LocalDate.now(); p.save(i, k, t, now); String no = "", done = "Banco conectado. Diga: atualize meu extrato do banco.";
                try { Pluggy.Result r = p.statements(now.minusDays(7), now); if (r.list.isEmpty()) { no = r.notes.isEmpty() ? "não achei conta corrente nesta conexão." : String.join(" ", r.notes); } } catch (Net.Stop e) { no = e.getMessage(); } catch (Exception e) { no = "sem resposta da internet."; }
                if (no.isEmpty()) { f.bank.save(i, k, t, now); if (!f.bank.connected()) no = "não consegui guardar os códigos neste tablet."; } String why = no; if (!why.isEmpty()) a.runOnUiThread(() -> askBank(a, f, why, tell)); else after(a, done, tell); });
        }).show();
    }
    private static void askGoogle(Activity a, Fontes f, String problem, String address, java.util.function.Consumer<JSONObject> tell) {
        if (gone(a)) return; LinearLayout l = box(a, problem); l.addView(say(a, "No computador, siga o passo a passo do script da ONIRA e execute gerarCodigoGoogle. Copie o código que começa com ONIRA2."));
        EditText code = field(a, "Código ONIRA2", true), url = field(a, "Endereço /exec (só se o registro pedir)", false); url.setText(address); l.addView(code); l.addView(url); l.addView(say(a, "Só leitura de PDFs do seu Gmail e Drive. A senha do Google nunca é pedida aqui."));
        ScrollView s = new ScrollView(a); s.addView(l);
        new AlertDialog.Builder(a).setTitle("Conectar Google").setView(s).setNegativeButton("Cancelar", null).setPositiveButton("Testar e salvar", (d, w) -> {
            String at = url.getText().toString().trim(); String[] v = Google.code(code.getText().toString(), at); if (v.length == 1) { askGoogle(a, f, v[0], at, tell); return; } AgentEngine.get(a).ui("notice", "Conferindo com o Google…");
            NET.execute(() -> { Google g = new Google(Net.WEB, temp(new HashMap<>())); g.save(v[0], v[1]); String no = ""; int n = 0; try { n = g.list(45).size(); } catch (Net.Stop e) { no = e.getMessage(); } catch (Exception e) { no = "sem resposta da internet."; }
                if (no.isEmpty()) { f.google.save(v[0], v[1]); if (!f.google.connected()) no = "não consegui guardar o código neste tablet."; } String why = no; if (!why.isEmpty()) a.runOnUiThread(() -> askGoogle(a, f, why, at, tell)); else after(a, "Google conectado. " + (n == 0 ? "Não há boleto nos últimos 45 dias." : "Vi " + n + (n == 1 ? " arquivo" : " arquivos") + ". Diga: procure boletos no meu e-mail."), tell); });
        }).show();
    }
    private static void after(Activity a, String words, java.util.function.Consumer<JSONObject> tell) { AgentEngine.get(a).ui("notice", words); try { tell.accept(state(a)); } catch (Exception e) { ErrLog.add("fontes", e); } }
}
