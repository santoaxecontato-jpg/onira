package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.util.Map;
/** The report of the day and the tips: order, repetition, size for the voice and honesty when data is missing. */
public final class BriefingTest {
    static int n = 0;
    static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static void has(String t, String w) { ok(t.contains(w), "falta \"" + w + "\" em: " + t); }
    static void not(String t, String w) { ok(!t.contains(w), "sobra \"" + w + "\" em: " + t); }
    public static void main(String[] a) {
        String q = "{'version':1,'updated_at':'29/12 11:30 (horário de São Paulo)','metrics':{'sales_today':0},'sales':[" + "{'date':'d','value':10.0},".repeat(7) + "{'date':'d','value':5.5},".repeat(6) + "{'date':'d','value':0}],'campaigns':[{'name':'CAMPANHA CATÁLOGO','spend':124.32,'roas':0.59,'results':1},{'name':'CBO - SANTODROP SITE','spend':120.92,'roas':0,'results':0}],"
            + "'emails':[{'id':'1','title':'Google: novo login no tablet','text':'Se foi você, nada a fazer.','source':'Gmail'},{'id':'2','title':'Interessado no programa espera resposta','text':'Pergunta sobre prazo.','source':'Gmail'},{'id':'3','title':'URGENTE: domínio da página expirou em 28/12','text':'Renove pela Central. Veja https://exemplo.com/x agora.','source':'Gmail'}],"
            + "'actions':[{'id':'4','title':'Tarefa de preços falhou','text':'Sem acesso.','source':'Agentes'}],'notifications':[{'id':'5','title':'Domínio da página expirou em 28/12','text':'Outro agente, mesmo fato.','source':'E-mails'},{'id':'6','title':'Post publicado','text':'Tudo certo.','source':'Buffer'}]}";
        Map<String,Object> p = Json.object(q.replace('\'', '"')); ok(p != null, "json"); String r = Briefing.report(p); System.out.println(r);
        has(r, "29 de dezembro, às 11h30"); has(r, "um assunto urgente"); ok(r.indexOf("expirou") < r.indexOf("Interessado"), "urgente primeiro"); ok(r.indexOf("expirou") == r.lastIndexOf("expirou"), "mesmo fato uma vez"); not(r, "http"); has(r, "sem nada a fazer"); not(r, "novo login"); has(r, "Tarefa de preços falhou"); has(r, "33 reais"); has(r, "70 reais");
        has(Briefing.report(null), "Ainda não recebi"); has(Briefing.report(Json.object("{\"updated_at\":\"—\"}")), "Nenhum e-mail importante");
        StringBuilder many = new StringBuilder("{\"updated_at\":\"29/12 11:30\",\"emails\":["); for (int i = 0; i < 20; i++) many.append(i == 0 ? "" : ",").append("{\"title\":\"Assunto número").append(i).append(" alfa").append(i).append(" beta").append(i).append("\",\"text\":\"").append("palavra ".repeat(45)).append("\"}"); String big = Briefing.report(Json.object(many + "]}")); ok(big.length() <= 3400, "cabe na fala: " + big.length()); has(big, "estão no Painel");
        String t = "{'version':1,'updated_at':'29/12 12:00','empresas':[{'id':'santoaxe','nome':'Santo Axé','estagio':'Loja em validação.','dicas':[{'titulo':'A1','texto':'x.'},{'titulo':'A2','texto':'x.'},{'titulo':'A3','texto':'x.'}]},{'id':'santodrop','nome':'SantoDrop','estagio':'Primeiras vendas.','dicas':[{'titulo':'D1','texto':'x.'},{'titulo':'D2','texto':'x.'}]},{'id':'onira','nome':'ONIRA','estagio':'Em uso.','dicas':[{'titulo':'O1','texto':'x.'}]}]}";
        Map<String,Object> f = Json.object(t.replace('\'', '"')); String d0 = Briefing.tips(f, p, "", 0), d1 = Briefing.tips(f, p, "", 1); System.out.println(d0);
        has(d0, "A1"); has(d0, "D2"); has(d0, "O1"); has(d1, "A3"); not(d1, "A2"); has(d0, "campanha catálogo gastou 124 reais e 32 centavos"); has(d0, "não registrou compra"); has(d0, "53% abaixo");
        String only = Briefing.tips(f, p, "santodrop", 0); not(only, "Loja em validação"); not(only, "catálogo"); has(only, "Primeiras vendas"); String none = Briefing.tips(null, p, "", 0); has(none, "Ainda não recebi a análise"); has(none, "números de agora");
        System.out.println("PASS " + n + " verificações do relatório e das dicas");
    }
}
