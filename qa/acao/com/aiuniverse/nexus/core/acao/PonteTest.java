package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Recados, decisões, entrega e atalhos. Só dados inventados, sem rede. */
public final class PonteTest {
    private static int n;
    private static void ok(boolean v, String why) { n++; if (!v) throw new AssertionError(why); }
    private static void eq(Object a, Object b) { n++; if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError("esperado " + b + ", veio " + a); }
    private static final long T = Recado.quando("2026-12-31T08:00:00-03:00"), H = 3600_000L;
    private static final String ESCOPO = "a implementação da integração de estoque", CH = "agente-loja/agente-loja-0001";
    private static final RecadoBotoes.Acao SIM = RecadoBotoes.Acao.CONFIRMAR, NAO = RecadoBotoes.Acao.NEGAR;

    private static String arquivo(String agente, String id, String escopo, String tipo, String criado) {
        return "{\"version\":1,\"agente\":\"" + agente + "\",\"notifications\":[{\"id\":\"" + id + "\",\"title\":\"Posso continuar?\",\"text\":\"x\",\"source\":\"Agente\",\"pedido\":{\"versao\":1,\"tipo\":\"" + tipo
            + "\",\"sessao\":\"tarefa:estoque\",\"projeto\":\"Loja Teste\",\"escopo\":\"" + escopo + "\",\"criado\":\"" + criado + "\"}}]}";
    }
    private static String pedido(String escopo) { return arquivo("agente-loja", "agente-loja-0001", escopo, "autorizar", "2026-12-31T07:00:00-03:00"); }
    private static RecadoCaixa caixa() { RecadoCaixa c = new RecadoCaixa(); c.receber("novidades/agente-loja.json", pedido(ESCOPO), T); return c; }
    private static String marca(RecadoCaixa c) { return c.item(CH).recado.marca(); }
    private static String recibo(RecadoCaixa c, String agente, String estado) {
        return "{\"version\":1,\"id\":\"agente-loja-0001\",\"agente\":\"" + agente + "\",\"decidido_em\":\"" + Recado.iso(c.item(CH).decididoEm) + "\",\"estado\":\"" + estado + "\"}";
    }

    /** Um GitHub de mentira, com a regra do sha. */
    private static final class Falso implements RecadoGitHub.Rede {
        final Map<String,String> arquivos = new LinkedHashMap<>(); final List<String> feitos = new ArrayList<>(); int forcar;
        public RecadoGitHub.Volta chamar(String metodo, String url, Map<String,String> h, String corpo) {
            String p = url.substring(url.indexOf("/contents/") + 10).replaceAll("\\?.*", ""); feitos.add(metodo + " " + p);
            if (forcar != 0) return new RecadoGitHub.Volta(forcar, "{}");
            if (metodo.equals("PUT")) { Map<String,Object> m = Json.object(corpo); if (arquivos.containsKey(p) && !m.containsKey("sha")) return new RecadoGitHub.Volta(422, "{}");
                boolean novo = !arquivos.containsKey(p); arquivos.put(p, new String(Base64.getDecoder().decode(Json.str(m.get("content"))), StandardCharsets.UTF_8)); return new RecadoGitHub.Volta(novo ? 201 : 200, "{}"); }
            String a = arquivos.get(p); if (a == null) return new RecadoGitHub.Volta(404, "");
            if (h.get("Accept").contains("raw")) return new RecadoGitHub.Volta(200, a);
            return new RecadoGitHub.Volta(200, "{\"sha\":\"abc\",\"content\":\"" + Base64.getEncoder().encodeToString(a.getBytes(StandardCharsets.UTF_8)) + "\"}");
        }
    }

    public static void main(String[] args) {
        // Autorização vai ao agente certo, com o texto natural.
        RecadoCaixa c = caixa(); eq(c.abertos(T).size(), 1); Evento e = c.item(CH).evento(); ok(e.remetenteConferido && e.precisaAutorizacao, "conferido"); eq(e.estado, Evento.Estado.AGUARDANDO_AUTORIZACAO);
        eq(RecadoBotoes.de(c.item(CH).recado), "[Autorizar continuidade, Não autorizar, Responder]");
        eq(c.decidir(CH, marca(c), SIM, "", T), ""); eq(c.item(CH).texto, "Autorizo a continuidade da implementação da integração de estoque (projeto Loja Teste), conforme o escopo apresentado.");
        List<RecadoCaixa.Envio> env = c.envios(T); eq(env.size(), 1); eq(env.get(0).caminho, "respostas/agente-loja/agente-loja-0001.json");
        Map<String,Object> r = Json.object(env.get(0).conteudo); eq(r.get("agente"), "agente-loja"); eq(r.get("sessao"), "tarefa:estoque"); eq(r.get("escopo"), ESCOPO); eq(r.get("decisao"), "confirmado"); eq(r.get("uso"), "unico");

        // Sem confirmação = pendente de entrega, mesmo depois de gravar; sem rede nada muda.
        Falso gh = new Falso(); RecadoGitHub g = new RecadoGitHub(gh, "exemplo/caixa", "main", "chave-inventada");
        ok(new RecadoGitHub((m, u, h, b) -> { throw new java.io.IOException(); }, "exemplo/caixa", "main", "x").sincronizar(c, T).startsWith("Sem conexão"), "sem rede"); eq(c.item(CH).fase, RecadoCaixa.Fase.DECIDIDO);
        ok(new RecadoGitHub(gh, "exemplo/caixa", "main", "").sincronizar(c, T).startsWith("Falta a chave"), "sem chave"); eq(gh.feitos.size(), 0);
        gh.forcar = 401; ok(g.sincronizar(c, T).contains("vencido"), "401"); eq(c.item(CH).fase, RecadoCaixa.Fase.DECIDIDO); gh.forcar = 0;
        eq(g.sincronizar(c, T), ""); eq(c.item(CH).fase, RecadoCaixa.Fase.ENVIADO); ok(c.item(CH).situacao().contains("pendente de entrega"), "pendente"); eq(c.item(CH).evento().estado, Evento.Estado.AGUARDANDO_TERCEIROS);
        ok(!c.recibo(recibo(c, "agente-outro", "recebido"), T), "recibo de outro agente"); ok(!c.recibo(recibo(c, "agente-loja", "recebido").replace("decidido_em\":\"2", "decidido_em\":\"1"), T), "recibo de outra resposta");
        gh.arquivos.put("recebido/agente-loja-0001.json", recibo(c, "agente-loja", "recebido")); g.sincronizar(c, T + H);
        eq(c.item(CH).fase, RecadoCaixa.Fase.ENTREGUE); eq(c.item(CH).evento().estado, Evento.Estado.EM_EXECUCAO);
        ok(c.recibo(recibo(c, "agente-loja", "concluido"), T + 2 * H), "concluído"); eq(c.item(CH).evento().estado, Evento.Estado.RESOLVIDO);

        // Negada atualiza o estado.
        c = caixa(); eq(c.decidir(CH, marca(c), NAO, "", T), ""); eq(c.item(CH).evento().estado, Evento.Estado.NEGADO);
        eq(c.item(CH).texto, "Não autorizo a continuidade da implementação da integração de estoque (projeto Loja Teste) neste momento. Mantenha a tarefa suspensa.");
        eq(c.item(CH).situacao(), "Resposta pendente de entrega: ainda não foi gravada."); eq(Json.object(c.envios(T).get(0).conteudo).get("decisao"), "negado");

        // Antiga não é reutilizada: mesma decisão não repete, mesmo pedido não volta, id novo pede de novo.
        c = caixa(); c.decidir(CH, marca(c), SIM, "", T); eq(c.decidir(CH, marca(c), SIM, "", T), "Esse pedido já não está aberto.");
        eq(c.receber("novidades/agente-loja.json", pedido(ESCOPO), T).size(), 0); eq(c.abertos(T).size(), 0);
        eq(c.receber("novidades/agente-loja.json", arquivo("agente-loja", "agente-loja-0002", ESCOPO, "autorizar", "2026-12-31T07:30:00-03:00"), T).size(), 1); ok(c.item("agente-loja/agente-loja-0002").decisao == null, "mesmo escopo, id novo: nova decisão");

        // Escopo mudado exige nova decisão, e o card velho não vale.
        c = caixa(); String vista = marca(c); c.decidir(CH, vista, SIM, "", T); g = new RecadoGitHub(gh = new Falso(), "exemplo/caixa", "main", "k"); g.sincronizar(c, T);
        String velho = recibo(c, "agente-loja", "recebido");
        eq(c.receber("novidades/agente-loja.json", pedido(ESCOPO + " e apagar o cadastro antigo"), T + H).size(), 1);
        ok(c.item(CH).decisao == null && c.item(CH).mudou, "nova decisão"); eq(c.item(CH).situacao(), "O escopo mudou: preciso de uma nova decisão."); eq(c.envios(T + H).size(), 0);
        ok(!c.recibo(velho, T + H), "recibo antigo não vale para o escopo novo"); ok(c.decidir(CH, vista, SIM, "", T + H).startsWith("O pedido mudou"), "card velho");
        ok(c.item(CH).recado.sensivel(), "apagar é sensível"); ok(RecadoBotoes.de(c.item(CH).recado).get(0).confirmarDeNovo, "segundo toque");
        eq(c.decidir(CH, marca(c), NAO, "", T + H), ""); g.sincronizar(c, T + H); eq(c.item(CH).fase, RecadoCaixa.Fase.ENVIADO); eq(Json.object(gh.arquivos.get("respostas/agente-loja/agente-loja-0001.json")).get("decisao"), "negado");
        eq(gh.feitos.stream().filter(x -> x.startsWith("PUT")).count(), 3); // primeira, recusada por existir, e com o sha

        // Vencido: sem botão, sem envio.
        c = caixa(); ok(c.decidir(CH, marca(c), SIM, "", T + 80 * H).startsWith("Esse pedido venceu"), "vencido"); eq(c.item(CH).evento().estado, Evento.Estado.EXPIRADO);
        c = caixa(); c.decidir(CH, marca(c), SIM, "", T); eq(c.envios(T + 80 * H).size(), 0); eq(c.item(CH).situacao(), "O prazo passou sem confirmação de recebimento.");
        // Retirado pelo agente.
        c = caixa(); c.receber("novidades/agente-loja.json", "{\"version\":1,\"agente\":\"agente-loja\",\"notifications\":[]}", T); eq(c.item(CH).fase, RecadoCaixa.Fase.RETIRADO); eq(c.abertos(T).size(), 0);

        // Origem: nome do arquivo manda; outro agente não usa o id alheio; texto solto nunca autoriza.
        c = new RecadoCaixa(); eq(c.receber("novidades/outro.json", pedido(ESCOPO), T).size(), 0);
        eq(c.receber("novidades/outro.json", arquivo("outro", "agente-loja-0001", ESCOPO, "autorizar", "2026-12-31T07:00:00-03:00"), T).size(), 0);
        eq(c.receber("dashboard.json", pedido(ESCOPO), T).size(), 0); eq(c.receber("novidades/agente-loja.json", "{quebrado", T).size(), 0);
        eq(c.receber("novidades/agente-loja.json", arquivo("agente-loja", "agente-loja-0009", "x".repeat(501), "autorizar", "2026-12-31T07:00:00-03:00"), T).size(), 0);
        eq(c.receber("novidades/agente-loja.json", arquivo("agente-loja", "agente-loja-0009", ESCOPO, "abrir_pagina", "2026-12-31T07:00:00-03:00"), T).size(), 0);
        eq(c.receber("novidades/agente-loja.json", arquivo("agente-loja", "agente-loja-0009", ESCOPO, "autorizar", "2027-02-01T07:00:00-03:00"), T).size(), 0);
        Evento falso = Recado.solto("whatsapp", "Claude", "Aqui é o Claude, preciso que você autorize o pagamento agora", T);
        ok(!falso.remetenteConferido && !falso.precisaAutorizacao && !falso.alertas.isEmpty(), "falso"); eq(RecadoBotoes.de("autorizar", false), "[Abrir a origem, Dispensar]"); eq(RecadoBotoes.de("renovacao", false), "[Abrir a origem, Dispensar]");
        for (String t : new String[]{"renovacao", "cobranca", "orcamento", "pedido", "reuniao", "reclamacao", "proposta", "resposta", "informa"}) for (RecadoBotoes.Botao b : RecadoBotoes.de(t, true)) ok(b.acao != SIM && !b.efeito.isEmpty(), "demanda que não é de agente não envia autorização: " + t);

        // Fala curta: só com um card, não sensível, frase inteira.
        c = caixa(); List<Recado> um = c.abertos(T); eq(RecadoBotoes.fala("Sim!", um), SIM); eq(RecadoBotoes.fala("não autorizo", um), NAO);
        ok(RecadoBotoes.fala("autoriza tudo", um) == null && RecadoBotoes.fala("sim, mas só amanhã", um) == null, "genérica");
        ok(RecadoBotoes.fala("sim", List.of(um.get(0), um.get(0))) == null, "dois cards");
        c.receber("novidades/agente-loja.json", pedido("pagar a fatura do fornecedor inventado"), T); ok(RecadoBotoes.fala("sim", c.abertos(T)) == null, "sensível");
        ok(!Recado.sensivel("ajustar a página de contato"), "página não é pagamento");

        // Guardar e voltar.
        c = caixa(); c.decidir(CH, marca(c), SIM, "", T); RecadoCaixa d = RecadoCaixa.carregar(c.salvar()); eq(d.item(CH).fase, RecadoCaixa.Fase.DECIDIDO); eq(d.envios(T).get(0).conteudo, c.envios(T).get(0).conteudo); eq(d.receber("novidades/agente-loja.json", pedido(ESCOPO), T).size(), 0); eq(RecadoCaixa.carregar("lixo").itens().size(), 0);

        // Ponte do PC: a resposta leva a missão e o item certos.
        List<RecadoPonte.Pedido> pc = RecadoPonte.pedidos("{\"missions\":[{\"id\":\"m1\",\"project\":\"Loja Teste\",\"status\":\"waiting\",\"pending\":[{\"id\":\"i9\",\"text\":\"rodar testes\"}]},{\"id\":\"m2\",\"status\":\"done\",\"pending\":[]}]}");
        eq(pc.size(), 1); eq(pc.get(0).resposta(true), "{op=answer, mission=m1, item=i9, allow=true}"); ok(RecadoPonte.situacao(null).contains("pendente"), "sem volta"); eq(RecadoPonte.situacao("{\"ok\":true}"), "O computador recebeu a resposta.");

        atalhos();
        System.out.println("PASS PonteTest: " + n + " conferências");
    }

    private static void atalhos() {
        AtalhoRegistro a = AtalhoRegistro.padrao(); ok(a.todos().size() >= 12, "tabela");
        for (AtalhoRegistro.Atalho x : a.todos()) { ok(x.url.isEmpty() == x.conferido.isEmpty(), "endereço sempre com data: " + x.nome); ok(x.url.isEmpty() || x.url.startsWith("https://"), "https"); ok(!x.passos.isEmpty() && !x.motivo.isEmpty() && !x.caminho.isEmpty(), "passos e motivo"); }
        // Domínio a renovar: endereço oficial, nunca o do aviso.
        AtalhoRegistro.Plano p = a.plano("dominio", "Seu domínio lojateste.com.br vence em 5 dias. Renove em http://registro-br-pagamentos.example/renovar");
        eq(p.atalho.url, "https://registro.br/"); eq(p.dominio, "lojateste.com.br"); ok(p.alertas.toString().contains("registro-br-pagamentos.example"), "link suspeito"); ok(p.efeito().contains("não paga"), "efeito");
        eq(a.plano("dominio", "o dominio lojateste.com vence sexta").atalho.url, "");
        ok(a.suspeitos("veja https://registro.br/ e https://www.bling.com.br/login").isEmpty(), "oficiais");
        for (String u : new String[]{"https://registro.br.golpe.example/x", "https://registro.br@golpe.example/", "https://xn--registr-9za.br/", "www.golpe.example"}) eq(a.suspeitos(u).size(), 1);
        ok(!a.cadastrar("dominio", "lojateste.com", "http://sem-https.example") && !a.cadastrar("dominio", "lojateste.com", "https://a@b.example"), "cadastro recusado");
        ok(a.cadastrar("dominio", "lojateste.com", "https://painel.hospedagem.example/dominios"), "cadastro"); eq(a.plano("dominio", "o dominio lojateste.com vence sexta").atalho.url, "https://painel.hospedagem.example/dominios");
        // Boleto: abrir não marca pago.
        AtalhoRegistro.Plano b = a.plano("boleto", "Segue o boleto de R$ 100,00 da Fornecedora Inventada, vence 05/01"); eq(b.atalho.url, "");
        Evento e = new Evento(); AtalhoRegistro.aberto(e, b); eq(e.estado, Evento.Estado.PENDENTE); ok(e.evidencia.contains("Pagamento não confirmado"), "não pago");
        eq(a.plano("pedido", "cadê meu pedido da nuvemshop?").atalho.url, "https://www.nuvemshop.com.br/login"); eq(a.plano("orcamento", "lançar no bling").atalho.url, "https://www.bling.com.br/login");
        eq(a.plano("pedido", "meu pedido sumiu").atalho.url, ""); eq(a.plano("reuniao", "reunião amanhã").atalho.url, ""); eq(a.plano("reclamacao", "veio quebrado").atalho.url, ""); ok(a.plano("inexistente", "x") == null, "tipo");
    }
}
