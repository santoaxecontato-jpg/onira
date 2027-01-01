package com.aiuniverse.nexus;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.CalendarContract;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.acao.AtalhoRegistro;
import com.aiuniverse.nexus.core.acao.Central;
import com.aiuniverse.nexus.core.acao.RecadoGitHub;
import com.aiuniverse.nexus.core.acao.Respostas;
import org.json.JSONObject;
import java.io.IOException;
import java.util.Map;

/** A parte Android da caixa de respostas: cofre, preferências, rede, ponte do PC e abrir páginas. A regra está em core/acao/Respostas. */
final class RespostaLink {
    /** Nome no cofre. Separada da chave de leitura do GitHub. */
    static final String CHAVE = "github:respostas";
    private RespostaLink() {}
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("nexus_respostas", Context.MODE_PRIVATE); }
    static String repo(Context c) { return prefs(c).getString("repo", ""); }
    static void repo(Context c, String r) { prefs(c).edit().putString("repo", r).apply(); }

    static Respostas novo(Context app, Central central) {
        Vault vault = new Vault(app);
        return new Respostas(central, new Respostas.Guarda() {
            @Override public String ler() { return prefs(app).getString("caixa", ""); }
            @Override public void gravar(String s) { prefs(app).edit().putString("caixa", s).apply(); }
        }, new Respostas.Ajustes() {
            @Override public String repo() { return RespostaLink.repo(app); }
            @Override public String chave() { return vault.get(CHAVE); }
        }, RespostaLink::rede, new Respostas.Ponte() {
            @Override public boolean pareado() { SharedPreferences s = app.getSharedPreferences("nexus_bridge", Context.MODE_PRIVATE); return s.contains("host") && s.contains("secret"); }
            @Override public String chamar(Map<String,Object> corpo) throws IOException {
                try { return BridgeClient.claude(app, new JSONObject(Json.write(corpo))).toString(); }
                catch (org.json.JSONException e) { throw new IOException("pedido inválido"); }
            }
        }, new Respostas.Aparelho() {
            @Override public String origem(Central.Item i, boolean exata) { return OrigemLink.abrir(app, i, exata); }
            @Override public boolean pagina(String url) { return abrir(app, new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)); }
            @Override public boolean calendario(String titulo, long inicio) {
                Intent i = new Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, titulo);
                if (inicio > 0) i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, inicio).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, inicio + 3600_000L);
                return abrir(app, i);
            }
        }, AtalhoRegistro.padrao(), () -> Feed.ciclo(app));
    }
    private static boolean abrir(Context c, Intent i) {
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { ErrLog.add("ações", e); return false; }
    }
    private static RecadoGitHub.Volta rede(String metodo, String url, Map<String,String> cabecalhos, String corpo) throws IOException {
        try { Http.Response r = Http.request(metodo, url, cabecalhos, corpo, 20000, 200_000); return new RecadoGitHub.Volta(r.code, r.text()); }
        catch (Exception e) { throw new IOException("sem conexão"); } // sem repetir a mensagem: o pedido leva a chave
    }
}
