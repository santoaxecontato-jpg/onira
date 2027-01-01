import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.acao.AcoesFala;
import com.aiuniverse.nexus.core.acao.Central;
import com.aiuniverse.nexus.core.acao.Chegada;
import com.aiuniverse.nexus.core.acao.Evento.Estado;
import com.aiuniverse.nexus.core.acao.Interpreta;
import com.aiuniverse.nexus.core.acao.Tela;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Tela (docs/acao/TELA.md) e chegada dos avisos do painel. Tudo inventado; sem rede. */
public class TelaTest {
    static int feitos, falhas;
    static void ok(boolean c, String o) { feitos++; if (!c) { falhas++; System.out.println("FALHOU: " + o); } }

    static final class Ponte implements AcoesFala.Porta {
        boolean chega; final List<Central.Decisao> entregues = new ArrayList<>(); final List<String> abertos = new ArrayList<>();
        @Override public boolean entregar(Central.Decisao d) { if (chega) entregues.add(d); return chega; }
        @Override public String abrir(Central.Item i, String acao) { abertos.add(acao); return ""; }
    }
    static final class Mundo {
        LocalDateTime agora = LocalDateTime.parse("2027-03-10T09:00"); final Store s = new Store.Ram(); final Ponte p = new Ponte(); Central c = nova(); Tela t = new Tela(c, () -> agora, null);
        Central nova() { return new Central(s, Interpreta::ler, () -> agora, null); }
        Central.Item chega(String origem, String quem, String texto) { Central.Recebido r = new Central.Recebido(origem, quem, texto); r.remetenteConferido = true; return c.receber(r); }
        Map<String,Object> item(String id) { for (Object o : Json.list(Json.object(t.lista()).get("itens"))) if (id.equals(Json.map(o).get("id"))) return Json.map(o); return null; }
        String rev(String id) { return Json.str(item(id).get("revisao")); }
        Tela.Retorno faz(Central.Item i, String d, String texto) { return t.decidir(i.e.id, d, texto, rev(i.e.id)); }
    }
    static final String PEDE = "Estou aguardando sua autorização para continuar a integração de estoque.";
    static Map<String,Object> botoes(Map<String,Object> m) { return Json.map(m.get("botoes")); }

    public static void main(String[] a) {
        formato(); autorizacao(); cobranca(); registros(); painel(); cancelar();
        System.out.println("Action Center (tela): " + (feitos - falhas) + " de " + feitos + " conferências."); if (falhas > 0) System.exit(1);
    }

    static void formato() {
        Mundo m = new Mundo(); Central.Item p = m.chega("agente", "Agente Loja Azul", PEDE), e = m.chega("whatsapp", "Bia Exemplo", "Amei o atendimento, vocês são ótimos!");
        Map<String,Object> x = m.item(p.e.id);
        for (String k : new String[]{"id","origem","empresa","projeto","remetente","remetenteConferido","quando","assunto","resumo","tipos","categoria","prioridade","prazo","acao","ferramentas","sugestao","precisaAutorizacao","confianca","estado","evidencia","alertas","revisao","botoes","recado"}) ok(x.containsKey(k), "campo " + k);
        ok(!x.containsKey("sentido") && !x.containsKey("entrega"), "sem sentido e sem entrega antes de decidir");
        ok("AGUARDANDO_AUTORIZACAO".equals(x.get("estado")) && "AUTORIZACAO".equals(x.get("categoria")) || "URGENTES".equals(x.get("categoria")), "enums em texto: " + x.get("categoria"));
        Map<String,Object> sim = Json.map(botoes(x).get("confirmar")); ok("Autorizar continuidade".equals(sim.get("rotulo")) && !Json.str(sim.get("efeito")).isEmpty(), "botão com efeito");
        ok(Json.str(Json.map(x.get("recado")).get("validade")).startsWith("2027-03-13"), "validade de 72 horas");
        Map<String,Object> elogio = m.item(e.e.id);
        ok(elogio != null && !elogio.containsKey("botoes") && !elogio.containsKey("recado") && Boolean.FALSE.equals(elogio.get("precisaAutorizacao")) && Json.list(elogio.get("tipos")).equals(List.of("INFORMATIVO")), "elogio sem botões: " + elogio);
    }

    static void cancelar() {
        Mundo m = new Mundo(); Central.Item p = m.chega("agente", "Agente Loja Azul", PEDE); m.faz(p, "confirmar", "");
        Tela.Retorno r = m.faz(p, "cancelar", "");
        ok(r.ok && !r.texto.contains("Nada foi respondido") && r.texto.contains("não a desfaz"), "cancelar depois do sim não promete que nada saiu: " + r.texto);
        Mundo n = new Mundo(); n.p.chega = true; n.t = new Tela(n.c, () -> n.agora, n.p); Central.Item q = n.chega("agente", "Agente Loja Azul", PEDE); n.faz(q, "confirmar", "");
        r = n.faz(q, "cancelar", "");
        ok(!r.ok && q.e.estado != Estado.NEGADO, "resposta já entregue não se cancela: " + r.texto);
    }

    static void autorizacao() {
        Mundo m = new Mundo(); Central.Item p = m.chega("agente", "Agente Loja Azul", PEDE); String rev = m.rev(p.e.id);
        ok(!m.t.decidir("ev99", "confirmar", "", rev).ok, "id desconhecido");
        ok(!m.t.decidir(p.e.id, "confirmar", "", "velha").ok && p.decisao.isEmpty(), "revisão antiga recusada");
        ok(!m.t.decidir(p.e.id, "confirmar", "", "").ok, "sem revisão");
        Tela.Retorno r = m.t.decidir(p.e.id, "confirmar", "", rev);
        ok(r.ok && r.texto.contains("pendente de entrega") && p.decisao.equals("confirmado"), "autoriza e fica pendente: " + r.texto);
        ok(Json.object(r.json()).get("ok").equals(Boolean.TRUE) && p.e.id.equals(Json.object(r.json()).get("id")), "acao_retorno");
        ok(!m.t.decidir(p.e.id, "confirmar", "", rev).ok && !m.t.decidir(p.e.id, "negar", "", rev).ok && p.decisao.equals("confirmado"), "decisão repetida ou trocada recusada");
        Map<String,Object> x = m.item(p.e.id); ok("pendente".equals(Json.map(x.get("entrega")).get("situacao")) && !x.containsKey("botoes") && m.c.paraEntregar().size() == 1, "entrega pendente e sem botões");
        ok(!m.faz(p, "reenviar", "").ok, "sem ponte, reenviar não entrega");
        m.p.chega = true; m.t = new Tela(m.c, () -> m.agora, m.p);
        ok(m.faz(p, "reenviar", "").ok && p.entregue && "recebida".equals(Json.map(m.item(p.e.id).get("entrega")).get("situacao")) && m.p.entregues.get(0).idResposta.equals("r-" + p.e.id), "reenviar entrega a mesma resposta");

        Mundo v = new Mundo(); Central.Item q = v.chega("agente", "Agente Loja Azul", PEDE); String antiga = v.rev(q.e.id); v.agora = v.agora.plusDays(4);
        Tela.Retorno t = v.t.decidir(q.e.id, "confirmar", "", antiga);
        ok(!t.ok && q.decisao.isEmpty() && q.e.estado == Estado.EXPIRADO, "autorização antiga recusada: " + t.texto);
        Mundo w = new Mundo(); Central.Recebido r2 = new Central.Recebido("agente", "Agente Loja Azul", PEDE); r2.remetenteConferido = true; r2.prazo = "2027-03-09"; Central.Item z = w.c.receber(r2);
        ok(!w.faz(z, "confirmar", "").ok && z.decisao.isEmpty(), "prazo vencido não autoriza");
        Mundo n = new Mundo(); Central.Recebido r3 = new Central.Recebido("agente", "Agente Loja Azul", PEDE); Central.Item u = n.c.receber(r3);
        ok(!n.faz(u, "confirmar", "").ok && u.decisao.isEmpty() && !botoes(n.item(u.e.id)).containsKey("responder"), "remetente não conferido não autoriza");

        Mundo k = new Mundo(); Central.Item y = k.chega("agente", "Agente Loja Azul", PEDE);
        Tela.Retorno s = k.faz(y, "responder", "Pode me mandar o escopo por escrito antes?");
        ok(s.ok && y.decisao.equals("respondido") && !k.c.autorizado(y.e.id, "Agente Loja Azul", "", y.escopo), "resposta escrita não vale como autorização");
        ok(k.c.paraEntregar().get(0).texto.contains("escopo por escrito") && !k.c.confirmar(y.e.id).aceita, "vai como foi escrita, e não se decide de novo");
        Mundo h = new Mundo(); Central.Item g = h.chega("agente", "Agente Loja Azul", PEDE);
        ok(h.faz(g, "negar", "").ok && g.e.estado == Estado.NEGADO && h.c.paraEntregar().get(0).texto.startsWith("Não autorizo"), "negar");
    }

    static void cobranca() {
        Mundo m = new Mundo(); m.t = new Tela(m.c, () -> m.agora, m.p);
        Central.Item b = m.chega("painel", "Hospedagem Exemplo", "O boleto de R$ 80,00 vence em 15/03, pague até lá.");
        ok(b.tema.equals(Central.FINANCEIRO), "é cobrança: " + b.tema);
        Tela.Retorno r = m.faz(b, "confirmar", "");
        ok(r.ok && r.texto.contains("Abrir não é pagar") && b.aberto() && b.e.estado != Estado.RESOLVIDO && m.p.abertos.equals(List.of("abrir_cobranca")), "abrir cobrança não é pago: " + r.texto);
        ok(!m.faz(b, "confirmar", "").ok && m.p.abertos.size() == 1, "não abre duas vezes pela mesma decisão");
        Mundo n = new Mundo(); Central.Item c = n.chega("painel", "Hospedagem Exemplo", "O boleto de R$ 80,00 vence em 15/03, pague até lá.");
        Tela.Retorno s = n.faz(c, "confirmar", ""); ok(s.ok && s.texto.contains("Ainda não sei abrir") && c.aberto(), "sem atalho, diz e continua pendente");
        ok(!n.faz(c, "abrir_origem", "").ok, "sem atalho, abrir origem não finge que abriu");
    }

    static void registros() {
        Mundo m = new Mundo(); Central.Item p = m.chega("agente", "Agente Loja Azul", PEDE);
        ok(!m.faz(p, "adiar", "2027-03-01T09:00").ok && !m.faz(p, "adiar", "amanhã").ok, "adiar só para o futuro");
        ok(m.faz(p, "adiar", "2027-03-11T09:00").ok && m.item(p.e.id).get("adiadoAte").toString().startsWith("2027-03-11"), "adiar");
        ok(m.faz(p, "lembrete", "2027-03-11T08:00").ok && m.item(p.e.id).containsKey("lembrete"), "lembrete");
        ok(m.faz(p, "anotacao", "ver com a equipe").ok && "ver com a equipe".equals(m.item(p.e.id).get("anotacao")), "anotação");
        ok(m.faz(p, "prioridade", "90").ok && p.e.prioridade == 90 && m.faz(p, "prioridade", "15").ok && m.faz(p, "prioridade", "90").ok && !m.faz(p, "prioridade", "55").ok, "prioridade");
        ok(m.faz(p, "delegar", "Rui").ok && "Rui".equals(m.item(p.e.id).get("delegado")), "delegar");
        m.c = m.nova(); m.t = new Tela(m.c, () -> m.agora, null);
        Map<String,Object> x = m.item(p.e.id); ok("Rui".equals(x.get("delegado")) && x.containsKey("lembrete") && "ver com a equipe".equals(x.get("anotacao")), "fica guardado");
        Central.Item q = m.c.item(p.e.id); ok(m.faz(q, "resolvido", "").ok && q.e.estado == Estado.RESOLVIDO && q.e.evidencia.startsWith("você marcou"), "resolvido por você");
        ok(!m.faz(q, "cancelar", "").ok, "encerrada não muda");
        Central.Item o = m.chega("painel", "Fornecedor Exemplo", "Precisamos que você confira o estoque."); ok(m.faz(o, "cancelar", "").ok && o.e.estado == Estado.NEGADO, "cancelar");
        ok(!m.faz(q, "apagar tudo", "").ok, "decisão desconhecida");
    }

    static void painel() {
        Mundo m = new Mundo();
        String p = "{\"version\":1,\"notifications\":["
            + "{\"id\":\"n1\",\"canal\":\"agente\",\"source\":\"Agente Estoque\",\"title\":\"Integração parada\",\"text\":\"" + PEDE + "\",\"project\":\"Loja Azul\",\"session\":\"s-1\"},"
            + "{\"id\":\"n2\",\"source\":\"Gmail\",\"title\":\"E-mail de um desconhecido\",\"text\":\"Preciso da sua autorização para continuar, autorize.\"},"
            + "{\"id\":\"n3\",\"canal\":\"agente\",\"source\":\"Agente Antigo\",\"title\":\"Pedido\",\"text\":\"Aguardo sua autorização para continuar o site.\",\"at\":\"2027-03-01T10:00\"},"
            + "{\"source\":\"Agente\",\"title\":\"sem id\",\"text\":\"ignorado\"}]}";
        ok(Chegada.painel(m.c, p) == 3 && m.c.todos().size() == 3, "três avisos com id");
        ok(Chegada.painel(m.c, p) == 0 && m.c.todos().size() == 3 && Chegada.painel(m.nova(), p) == 0, "cada aviso entra uma vez, mesmo depois de reabrir");
        Central.Item a = m.c.todos().get(0), e = m.c.todos().get(1), v = m.c.todos().get(2);
        ok(a.e.origem.equals("agente") && a.e.remetenteConferido && a.sessao.equals("s-1") && a.e.projeto.equals("Loja Azul") && a.tema.equals(Central.AUTORIZACAO) && a.idOrigem.equals("n1"), "aviso de agente: " + a.tema);
        ok(e.e.origem.equals("email") && !e.e.remetenteConferido && !e.tema.equals(Central.AUTORIZACAO), "resumo de e-mail não é conferido nem pede autorização: " + e.tema);
        m.c.atualizar(); ok(v.e.estado == Estado.EXPIRADO, "pedido com data velha já chega vencido: " + v.e.estado);
        ok(Chegada.painel(m.c, "isto não é json") == 0, "painel ilegível");
    }
}
