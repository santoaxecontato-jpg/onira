package com.aiuniverse.nexus;

import android.content.Context;
import com.aiuniverse.nexus.core.acao.Central;
import com.aiuniverse.nexus.core.acao.Chegada;
import com.aiuniverse.nexus.core.acao.Tela;
import com.aiuniverse.nexus.core.business.Business;
import com.aiuniverse.nexus.core.business.Cadastro;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.function.BiConsumer;

/** Action Center no tablet: a tela "Ações recomendadas", os avisos do painel e os alertas das empresas. A regra está em core/acao.
 *  A resposta vai pela caixa de respostas ou pela ponte do PC (RespostaLink); sem recibo, fica "pendente de entrega". */
final class AcaoLink {
    private static AcaoLink shared;
    private final CoreDevice device; private final Central central; private final Tela tela;
    static volatile BiConsumer<String,Object> screen;
    static synchronized AcaoLink get(Context c) { if (shared == null) shared = new AcaoLink(c.getApplicationContext()); return shared; }
    private AcaoLink(Context c) {
        AgentEngine e = AgentEngine.get(c); device = CoreDevice.get(c, e.tools, e); central = device.central;
        tela = new Tela(central, device::now, device.respostas);
    }
    private static void tell(String type, String json) {
        BiConsumer<String,Object> s = screen; if (s == null) return;
        try { s.accept(type, new JSONObject(json)); } catch (JSONException e) { ErrLog.add("ações", e); }
    }
    /** Runs on a work thread. */
    void ui(MainActivity a, String action, JSONObject m) throws Exception {
        if (action.equals("acao_listar")) { tell("acoes", tela.lista()); return; }
        if (action.equals("painel_origem")) { // a card of the panel that is not a recommended action
            String from = m.optString("fonte"), text = m.optString("titulo") + ". " + m.optString("texto"), origem = com.aiuniverse.nexus.core.Text.key(from).matches(".*\\b(?:gmail|e ?mails?|outlook)\\b.*") ? "email" : "painel", r = ""; for (boolean exata : new boolean[]{true, false}) if (r.isEmpty()) r = OrigemLink.abrir(a, "", origem, from, m.optString("link"), text, "", "", exata);
            BiConsumer<String,Object> s = screen; if (s != null) s.accept("notice", r.isEmpty() ? "Este aviso não tem para onde abrir." : r); return; }
        if (!action.equals("acao_decidir")) return;
        Tela.Retorno r = tela.decidir(m.optString("id"), m.optString("decisao"), m.optString("texto"), m.optString("revisao"));
        tell("acoes", tela.lista()); tell("acao_retorno", r.json());
    }
    /** A file of novidades/ just downloaded from the private repository. Feed thread. */
    java.util.Set<String> pedidos(String arquivo, String conteudo) { return device.respostas.receber(arquivo, conteudo, System.currentTimeMillis()); }
    /** Sends what was decided and reads the receipts. Feed thread. */
    void ciclo() { String antes = tela.lista(); device.respostas.ciclo(System.currentTimeMillis()); String agora = tela.lista(); if (!agora.equals(antes)) tell("acoes", agora); }
    /** The panel that just arrived from the private repository. */
    void painel(String snapshot) { Chegada.painel(central, snapshot); tell("acoes", tela.lista()); }
    /** The alerts of the companies, once an hour. */
    void empresas(Business z) { if (Cadastro.avisar(z, central, device.now().toLocalDate()) > 0) tell("acoes", tela.lista()); }
}
