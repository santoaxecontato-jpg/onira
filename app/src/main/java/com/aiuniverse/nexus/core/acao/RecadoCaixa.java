package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pedidos dos agentes, decisões e entrega. A resposta só é "entregue" quando o agente grava o recibo;
 * entregue não é trabalho feito. Quem guarda o texto de {@link #salvar} é o aplicativo.
 */
public final class RecadoCaixa {
    private static final int GUARDAR = 300;
    private static final Pattern ARQUIVO = Pattern.compile("(?:novidades/)?([a-z0-9][a-z0-9-]{0,39})\\.json");

    public enum Fase { ABERTO, DECIDIDO, ENVIADO, ENTREGUE, CONCLUIDO, RECUSADO_PELO_AGENTE, EXPIRADO, RETIRADO }

    public static final class Item {
        public Recado recado; public Fase fase = Fase.ABERTO; public RecadoBotoes.Acao decisao; public String texto = "", nota = ""; public long decididoEm, recebidoEm;
        public boolean mudou;
        private Map<String,Object> cru;
        /** A frase que o card mostra. */
        public String situacao() {
            switch (fase) {
                case ABERTO: return mudou ? "O escopo mudou: preciso de uma nova decisão." : "Esperando sua decisão.";
                case DECIDIDO: return "Resposta pendente de entrega: ainda não foi gravada.";
                case ENVIADO: return "Resposta pendente de entrega: o agente lê na próxima execução.";
                case ENTREGUE: return "O agente confirmou o recebimento. Isso não quer dizer que o trabalho terminou.";
                case CONCLUIDO: return "O agente informou que concluiu.";
                case RECUSADO_PELO_AGENTE: return "O agente não usou a resposta: " + (nota.isEmpty() ? "sem motivo informado." : nota);
                case EXPIRADO: return decisao == null ? "O prazo passou sem decisão." : "O prazo passou sem confirmação de recebimento.";
                default: return "O agente retirou o pedido.";
            }
        }
        public Evento evento() {
            Evento e = recado.evento();
            if (decisao == RecadoBotoes.Acao.NEGAR && fase != Fase.RECUSADO_PELO_AGENTE) e.estado = Evento.Estado.NEGADO;
            else if (fase == Fase.EXPIRADO) e.estado = Evento.Estado.EXPIRADO;
            else if (fase == Fase.RETIRADO) e.estado = Evento.Estado.AGUARDANDO_TERCEIROS;
            else if (fase == Fase.RECUSADO_PELO_AGENTE) e.estado = Evento.Estado.FALHOU;
            else if (fase == Fase.CONCLUIDO) e.estado = Evento.Estado.RESOLVIDO;
            else if (decisao != null) e.estado = fase == Fase.ENTREGUE ? Evento.Estado.EM_EXECUCAO : Evento.Estado.AGUARDANDO_TERCEIROS;
            if (fase != Fase.ABERTO) e.evidencia = situacao();
            if (mudou) e.alertas.add("o agente mudou o pedido depois da sua resposta anterior");
            return e;
        }
    }

    /** O arquivo de resposta a gravar. */
    public static final class Envio {
        public final String chave, caminho, conteudo;
        Envio(String chave, String caminho, String conteudo) { this.chave = chave; this.caminho = caminho; this.conteudo = conteudo; }
    }

    private final Map<String,Item> itens = new LinkedHashMap<>();
    public Item item(String chave) { return itens.get(chave); }
    public List<Item> itens() { return new ArrayList<>(itens.values()); }
    public List<Recado> abertos(long agora) { vencer(agora); List<Recado> l = new ArrayList<>(); for (Item i : itens.values()) if (i.fase == Fase.ABERTO) l.add(i.recado); return l; }

    /**
     * Um arquivo novidades/&lt;agente&gt;.json lido do repositório privado. Só chame com conteúdo que o próprio aplicativo baixou de lá.
     * O nome do arquivo diz quem é o agente; o campo "agente" tem de bater. Devolve os pedidos novos ou mudados.
     */
    public List<Item> receber(String arquivo, String conteudo, long agora) {
        List<Item> novos = new ArrayList<>(); Matcher m = ARQUIVO.matcher(arquivo); Map<String,Object> o = Json.object(conteudo);
        if (!m.matches() || o == null || Json.num(o.get("version")) != 1 || !m.group(1).equals(Json.str(o.get("agente")))) return novos;
        String agente = m.group(1); Set<String> vistos = new HashSet<>();
        for (Object x : Json.list(o.get("notifications"))) {
            Map<String,Object> n = Json.map(x); Recado r = Recado.ler(agente, n); if (r == null || !vistos.add(r.chave())) continue;
            Item velho = itens.get(r.chave()); if (velho != null && velho.recado.marca().equals(r.marca())) { if (velho.fase == Fase.RETIRADO) velho.fase = Fase.ABERTO; continue; }
            if (r.criado > agora + Recado.FOLGA) continue;
            Item i = new Item(); i.recado = r; i.cru = n; i.mudou = velho != null && (velho.decisao != null || velho.mudou);
            itens.put(r.chave(), i); novos.add(i);
        }
        for (Item i : itens.values()) if (i.recado.agente.equals(agente) && i.fase == Fase.ABERTO && !vistos.contains(i.recado.chave())) i.fase = Fase.RETIRADO;
        vencer(agora); aparar(); return novos;
    }

    /** {@code marcaVista} é a do card que a pessoa tocou. Devolve "" quando a decisão foi registrada, ou o motivo da recusa. */
    public String decidir(String chave, String marcaVista, RecadoBotoes.Acao acao, String texto, long agora) {
        vencer(agora); Item i = itens.get(chave);
        if (i == null) return "Não encontrei esse pedido.";
        if (!i.recado.marca().equals(marcaVista)) return "O pedido mudou desde que você o viu. Confira o novo escopo.";
        if (i.fase != Fase.ABERTO) return i.fase == Fase.EXPIRADO ? "Esse pedido venceu. Peça ao agente um novo." : "Esse pedido já não está aberto.";
        if (acao != RecadoBotoes.Acao.CONFIRMAR && acao != RecadoBotoes.Acao.NEGAR && acao != RecadoBotoes.Acao.TEXTO) return "Esse botão não responde ao agente.";
        String t = Recado.limpo(texto); if (acao == RecadoBotoes.Acao.TEXTO && (t.isEmpty() || t.length() > 1000)) return "Escreva uma resposta de até mil letras.";
        i.decisao = acao; i.texto = i.recado.resposta(acao, t); i.decididoEm = agora; i.fase = Fase.DECIDIDO; return "";
    }

    /** O que falta gravar. Repetir é seguro: o conteúdo é sempre o mesmo para a mesma decisão. */
    public List<Envio> envios(long agora) {
        vencer(agora); List<Envio> l = new ArrayList<>();
        for (Item i : itens.values()) if (i.fase == Fase.DECIDIDO) {
            Recado r = i.recado; Map<String,Object> o = new LinkedHashMap<>(); o.put("version", 1); o.put("id", r.id); o.put("agente", r.agente); o.put("sessao", r.sessao); o.put("projeto", r.projeto); o.put("empresa", r.empresa); o.put("tipo", r.tipo); o.put("escopo", r.escopo);
            o.put("decisao", i.decisao == RecadoBotoes.Acao.CONFIRMAR ? "confirmado" : i.decisao == RecadoBotoes.Acao.NEGAR ? "negado" : "texto");
            o.put("texto", i.texto); o.put("decidido_em", Recado.iso(i.decididoEm)); o.put("valido_ate", Recado.iso(r.validoAte)); o.put("uso", "unico");
            l.add(new Envio(r.chave(), "respostas/" + r.agente + "/" + r.id + ".json", Json.write(o)));
        }
        return l;
    }
    /** A gravação deu certo. Ainda não é entrega. */
    public void enviado(String chave) { Item i = itens.get(chave); if (i != null && i.fase == Fase.DECIDIDO) i.fase = Fase.ENVIADO; }
    /** A pessoa cancelou antes de a resposta ser gravada: ela não sai mais. */
    public void desistir(String chave) { Item i = itens.get(chave); if (i != null && i.fase == Fase.DECIDIDO) i.fase = Fase.RETIRADO; }
    /** Os recibos que vale procurar. */
    public List<String> aguardando() { List<String> l = new ArrayList<>(); for (Item i : itens.values()) if (i.fase == Fase.ENVIADO || i.fase == Fase.ENTREGUE) l.add("recebido/" + i.recado.id + ".json"); return l; }

    /**
     * recebido/&lt;id&gt;.json. Só vale se repetir o id, o agente e o "decidido_em" daquela resposta.
     * Estados: recebido, concluido, escopo_mudou, expirado, recusado.
     */
    public boolean recibo(String conteudo, long agora) {
        Map<String,Object> o = Json.object(conteudo); if (o == null || Json.num(o.get("version")) != 1) return false;
        Item i = itens.get(Json.str(o.get("agente")) + "/" + Json.str(o.get("id")));
        if (i == null || i.decisao == null || (i.fase != Fase.DECIDIDO && i.fase != Fase.ENVIADO && i.fase != Fase.ENTREGUE && i.fase != Fase.EXPIRADO) || !Recado.iso(i.decididoEm).equals(Json.str(o.get("decidido_em")))) return false;
        String s = Json.str(o.get("estado")); Fase f = s.equals("recebido") ? Fase.ENTREGUE : s.equals("concluido") ? Fase.CONCLUIDO : s.equals("escopo_mudou") || s.equals("expirado") || s.equals("recusado") ? Fase.RECUSADO_PELO_AGENTE : null;
        if (f == null || f == i.fase) return false;
        i.fase = f; i.recebidoEm = agora; i.nota = Recado.limpo(o.get("nota")); if (i.nota.length() > 200) i.nota = i.nota.substring(0, 200);
        if (i.nota.isEmpty() && f == Fase.RECUSADO_PELO_AGENTE) i.nota = s.equals("escopo_mudou") ? "o escopo mudou." : s.equals("expirado") ? "venceu." : "recusada.";
        return true;
    }

    private void vencer(long agora) { for (Item i : itens.values()) if ((i.fase == Fase.ABERTO || i.fase == Fase.DECIDIDO || i.fase == Fase.ENVIADO) && agora > i.recado.validoAte) i.fase = Fase.EXPIRADO; }
    /** Sai o mais antigo que já terminou. Um pedido que voltar depois de sair já passou da validade. */
    private void aparar() { for (java.util.Iterator<Item> it = itens.values().iterator(); itens.size() > GUARDAR && it.hasNext();) { Fase f = it.next().fase; if (f != Fase.ABERTO && f != Fase.DECIDIDO && f != Fase.ENVIADO) it.remove(); } }

    public String salvar() {
        List<Object> l = new ArrayList<>();
        for (Item i : itens.values()) {
            Map<String,Object> o = new LinkedHashMap<>(); o.put("agente", i.recado.agente); o.put("pedido", i.cru); o.put("fase", i.fase.name()); o.put("decisao", i.decisao == null ? "" : i.decisao.name());
            o.put("texto", i.texto); o.put("nota", i.nota); o.put("decidido", i.decididoEm); o.put("recebido", i.recebidoEm); o.put("mudou", i.mudou); l.add(o);
        }
        Map<String,Object> m = new LinkedHashMap<>(); m.put("version", 1); m.put("itens", l); return Json.write(m);
    }
    public static RecadoCaixa carregar(String s) {
        RecadoCaixa c = new RecadoCaixa(); Map<String,Object> m = s == null ? null : Json.object(s); if (m == null) return c;
        for (Object x : Json.list(m.get("itens"))) try {
            Map<String,Object> o = Json.map(x), cru = Json.map(o.get("pedido")); Recado r = Recado.ler(Json.str(o.get("agente")), cru); if (r == null) continue;
            Item i = new Item(); i.recado = r; i.cru = cru; i.fase = Fase.valueOf(Json.str(o.get("fase"))); String d = Json.str(o.get("decisao")); i.decisao = d.isEmpty() ? null : RecadoBotoes.Acao.valueOf(d);
            i.texto = Json.str(o.get("texto")); i.nota = Json.str(o.get("nota")); i.decididoEm = Json.num(o.get("decidido")); i.recebidoEm = Json.num(o.get("recebido")); i.mudou = Boolean.TRUE.equals(o.get("mudou")); c.itens.put(r.chave(), i);
        } catch (IllegalArgumentException e) { /* um item estragado não apaga os outros */ }
        return c;
    }
}
