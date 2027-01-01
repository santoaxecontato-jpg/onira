package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Store;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A porta ligada: pedido do arquivo ao card, resposta, recibo, ponte do PC e atalhos. Tudo inventado, sem rede. */
public final class RespostasTest {
    private static int n;
    private static void ok(boolean v, String why) { n++; if (!v) throw new AssertionError(why); }
    private static void eq(Object a, Object b) { n++; if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError("esperado " + b + ", veio " + a); }

    private static final String CHAVE = "github_pat_INVENTADA0000000000000000", ARQUIVO = "agente-loja.json", ID = "agente-loja-0001";

    /** O tablet de mentira: memória, cofre, GitHub, computador e telas que abriram. */
    /** "Abrir origem" goes to the very conversation, e-mail or page; the address is never taken from the words of the notice. */
    private static void origem() {
        for (String u : new String[]{"https://mail.google.com/mail/?authuser=loja@exemplo.com#all/1a2b3c4d5e6f7a8b", "https://claude.ai/chat/1b2c-3d", "https://publish.buffer.com/all-channels", "https://github.com/santoaxecontato-jpg/onira/actions/runs/1"}) eq(Origem.link(u), u);
        for (String u : new String[]{"http://claude.ai/chat/1", "https://claude.ai.golpe.com/x", "https://github.com/outro/x", "javascript:alert(1)", "https://claude.ai/../x", "https://usuario@claude.ai/", "https://banco.exemplo.com/", "intent://x", "https://mail.google.com/outra", ""}) eq(Origem.link(u), "");
        eq(Origem.aplicativo("painel", "Gmail"), "gmail"); eq(Origem.aplicativo("agente", "Base do WhatsApp"), "claude"); eq(Origem.aplicativo("whatsapp", "Ana"), "whatsapp"); eq(Origem.aplicativo("painel", "Tarefas agendadas"), "claude"); eq(Origem.aplicativo("painel", "Buffer"), "buffer"); eq(Origem.aplicativo("onira", "OFOM"), "");
        List<String> avisos = java.util.Arrays.asList("Contabilidade Exemplo Documentos pendentes para o fechamento de dezembro", "Loja Exemplo Pedido novo", "Hospedagem Fatura em aberto");
        eq(Origem.mesma("Contabilidade pede documentos do fechamento do mês", avisos), 0); eq(Origem.mesma("Reunião sobre tráfego", avisos), -1); eq(Origem.mesma("documentos fechamento contabilidade", java.util.Arrays.asList(avisos.get(0), avisos.get(0))), -1);
        Mundo m = new Mundo(); String painel = "{\"notifications\":[{\"id\":\"a1\",\"source\":\"Gmail\",\"title\":\"Contabilidade pede documentos\",\"text\":\"Enviar até 05/01. Veja https://golpe.exemplo.com\",\"link\":\"LINK\"}]}";
        Chegada.painel(m.central, painel.replace("LINK", "https://golpe.exemplo.com/")); Central.Item i = m.central.todos().get(0); eq(i.e.link, ""); m.chega(false); ok(m.tela.decidir(i.e.id, "abrir_origem", "", Tela.revisao(i)).texto.equals("Abri o aplicativo"), "sem endereço, abre o aplicativo");
        Chegada.painel(m.central, painel.replace("LINK", "https://mail.google.com/mail/#all/1a2b3c4d5e6f7a8b")); eq(i.e.link, "https://mail.google.com/mail/#all/1a2b3c4d5e6f7a8b"); m.chega(true); Tela.Retorno r = m.tela.decidir(i.e.id, "abrir_origem", "", Tela.revisao(i)); ok(r.ok && r.texto.equals("Abri esse e-mail") && i.aberto(), "abre o e-mail e não marca como resolvido: " + r.texto);
        m.ligar(); eq(m.central.todos().get(0).e.link, "https://mail.google.com/mail/#all/1a2b3c4d5e6f7a8b");
    }
    private static final class Mundo {
        long agora = Recado.quando("2026-12-31T08:00:00-03:00"); String repo = "", chave = "", caixa = "", resumo = "", respondeuPc = "{\"ok\":true}"; boolean pareado;
        final Map<String,String> arquivos = new LinkedHashMap<>(), disco = new LinkedHashMap<>(); final List<String> abertos = new ArrayList<>(), feitos = new ArrayList<>(), aoPc = new ArrayList<>(); int acordou; Boolean vai; void chega(boolean exato) { vai = exato; }
        Central central; Respostas r; Tela tela;
        Mundo() { ligar(); }
        private LocalDateTime hora() { return LocalDateTime.ofInstant(Instant.ofEpochMilli(agora), ZoneId.systemDefault()); }
        /** Como abrir o aplicativo de novo: só o que foi gravado volta. */
        void ligar() {
            central = new Central(new Store() {
                public String read(String k) { return disco.getOrDefault(k, ""); }
                public void write(String k, String v) { disco.put(k, v); }
            }, Interpreta::ler, this::hora, null);
            r = new Respostas(central, new Respostas.Guarda() { public String ler() { return caixa; } public void gravar(String s) { caixa = s; } },
                new Respostas.Ajustes() { public String repo() { return repo; } public String chave() { return chave; } },
                (metodo, url, h, corpo) -> {
                    String p = url.substring(url.indexOf("/contents/") + 10).replaceAll("\\?.*", ""); feitos.add(metodo + " " + p);
                    if (metodo.equals("PUT")) { arquivos.put(p, new String(Base64.getDecoder().decode(Json.str(Json.object(corpo).get("content"))), StandardCharsets.UTF_8)); return new RecadoGitHub.Volta(201, "{}"); }
                    String a = arquivos.get(p); return a == null ? new RecadoGitHub.Volta(404, "") : new RecadoGitHub.Volta(200, a);
                },
                new Respostas.Ponte() {
                    public boolean pareado() { return pareado; }
                    public String chamar(Map<String,Object> c) { if (c.get("op").equals("summary")) return resumo; aoPc.add(Json.write(c)); return respondeuPc; }
                },
                new Respostas.Aparelho() { public String origem(Central.Item i, boolean exata) { return vai == null ? "" : exata ? vai && !i.e.link.isEmpty() ? "Abri esse e-mail" : "" : "Abri o aplicativo"; } public boolean pagina(String u) { abertos.add(u); return true; } public boolean calendario(String t, long i) { abertos.add("calendario " + t); return true; } },
                AtalhoRegistro.padrao(), () -> acordou++);
            tela = new Tela(central, this::hora, r);
        }
        void configurar() { repo = "exemplo/respostas"; chave = CHAVE; }
        Central.Item card() { return central.pedido("agente-loja/" + ID); }
        Map<String,Object> naTela(Central.Item i) { for (Object x : Json.list(Json.object(tela.lista()).get("itens"))) if (i.e.id.equals(Json.map(x).get("id"))) return Json.map(x); return null; }
        Tela.Retorno tocar(String decisao, String texto) { Central.Item i = card(); return tela.decidir(i.e.id, decisao, texto, Tela.revisao(i)); }
        String recibo(String agente, String decididoEm, String estado) { return "{\"version\":1,\"id\":\"" + ID + "\",\"agente\":\"" + agente + "\",\"decidido_em\":\"" + decididoEm + "\",\"estado\":\"" + estado + "\"}"; }
        String decididoEm() { return Json.str(Json.object(arquivos.get("respostas/agente-loja/" + ID + ".json")).get("decidido_em")); }
    }
    private static String arquivo(String escopo, String tipo) {
        return "{\"version\":1,\"agente\":\"agente-loja\",\"notifications\":[{\"id\":\"" + ID + "\",\"title\":\"Posso continuar?\",\"text\":\"x\",\"source\":\"Agente\",\"pedido\":{\"versao\":1,\"tipo\":\"" + tipo
            + "\",\"sessao\":\"tarefa:estoque\",\"projeto\":\"Loja Teste\",\"escopo\":\"" + escopo + "\",\"se_sim\":\"o estoque passa a ser lido.\",\"criado\":\"2026-12-31T07:00:00-03:00\"}}]}";
    }
    private static final String ESCOPO = "a implementação da integração de estoque";

    public static void main(String[] args) { origem();
        // Sem repositório e chave: o card existe, diz o motivo, e nada vai à rede.
        Mundo m = new Mundo(); eq(m.r.receber(ARQUIVO, arquivo(ESCOPO, "autorizar"), m.agora), "[agente-loja/" + ID + "]");
        eq(m.central.todos().size(), 1); Map<String,Object> t = m.naTela(m.card()); eq(t.get("aviso"), "Pendente de entrega: falta ligar a caixa de respostas em Ajustes"); eq(Json.map(Json.map(t.get("botoes")).get("confirmar")).get("rotulo"), "Autorizar continuidade");
        eq(Json.map(t.get("recado")).get("pedido"), ESCOPO);
        m.r.receber(ARQUIVO, arquivo(ESCOPO, "autorizar"), m.agora); eq(m.central.todos().size(), 1);
        Tela.Retorno x = m.tocar("confirmar", ""); ok(x.ok && x.texto.contains("falta ligar a caixa de respostas em Ajustes"), x.texto); eq(m.acordou, 1);
        m.r.ciclo(m.agora); eq(m.feitos.size(), 0); ok(!m.card().entregue, "pendente");
        eq(Json.map(m.naTela(m.card()).get("entrega")).get("motivo"), "falta ligar a caixa de respostas em Ajustes");
        // O aplicativo fecha; depois a caixa é ligada e a decisão guardada sai.
        m.ligar(); m.configurar(); m.r.ciclo(m.agora); ok(m.arquivos.containsKey("respostas/agente-loja/" + ID + ".json"), "gravou");
        Map<String,Object> resp = Json.object(m.arquivos.get("respostas/agente-loja/" + ID + ".json")); eq(resp.get("decisao"), "confirmado"); eq(resp.get("escopo"), ESCOPO); eq(resp.get("sessao"), "tarefa:estoque");
        ok(!m.caixa.contains(CHAVE) && !m.disco.toString().contains(CHAVE) && !m.arquivos.toString().contains(CHAVE) && !m.tela.lista().contains(CHAVE), "a chave não fica em lugar nenhum");
        // Recibo inválido não confirma.
        String quando = m.decididoEm();
        for (String ruim : new String[]{m.recibo("agente-outro", quando, "recebido"), m.recibo("agente-loja", "2020-01-01T00:00:00Z", "recebido"), m.recibo("agente-loja", quando, "recebido").replace(ID, "agente-loja-0002"), m.recibo("agente-loja", quando, "feito"), "isto não é um recibo"}) {
            m.arquivos.put("recebido/" + ID + ".json", ruim); m.r.ciclo(m.agora); ok(!m.card().entregue, "recibo ruim: " + ruim); }
        eq(Json.map(m.naTela(m.card()).get("entrega")).get("situacao"), "pendente");
        m.arquivos.put("recebido/" + ID + ".json", m.recibo("agente-loja", quando, "recebido")); m.r.ciclo(m.agora); ok(m.card().entregue, "recebido"); eq(m.card().e.estado, Evento.Estado.AGUARDANDO_TERCEIROS);
        eq(Json.map(m.naTela(m.card()).get("entrega")).get("situacao"), "recebida");
        m.arquivos.put("recebido/" + ID + ".json", m.recibo("agente-loja", quando, "concluido")); m.r.ciclo(m.agora); eq(m.card().e.estado, Evento.Estado.RESOLVIDO);

        // Escopo novo derruba a decisão que ainda não saiu; card antigo encerra.
        m = new Mundo(); m.r.receber(ARQUIVO, arquivo(ESCOPO, "autorizar"), m.agora); Central.Item velho = m.card(); String revisao = Tela.revisao(velho); m.tocar("confirmar", "");
        m.r.receber(ARQUIVO, arquivo("apagar o estoque de teste", "autorizar"), m.agora); ok(m.card() != velho, "card novo"); eq(velho.e.estado, Evento.Estado.EXPIRADO);
        ok(!m.tela.decidir(m.card().e.id, "confirmar", "", revisao).ok, "revisão antiga não vale"); m.configurar(); m.r.ciclo(m.agora); ok(m.arquivos.isEmpty(), "a decisão antiga não vai");
        // Cancelar depois de autorizar segura o envio. Retirado pelo agente sai da lista.
        m = new Mundo(); m.r.receber(ARQUIVO, arquivo(ESCOPO, "autorizar"), m.agora); m.tocar("confirmar", ""); m.tocar("cancelar", ""); m.configurar(); m.r.ciclo(m.agora); ok(m.arquivos.isEmpty(), "cancelado não vai");
        m = new Mundo(); m.r.receber(ARQUIVO, arquivo(ESCOPO, "autorizar"), m.agora); Central.Item i = m.card(); m.r.receber(ARQUIVO, "{\"version\":1,\"agente\":\"agente-loja\",\"notifications\":[]}", m.agora); eq(i.e.estado, Evento.Estado.EXPIRADO);
        // Resposta escrita vai como texto. Vencida não sai.
        m = new Mundo(); m.configurar(); m.r.receber(ARQUIVO, arquivo(ESCOPO, "pergunta"), m.agora); eq(Json.map(Json.map(m.naTela(m.card()).get("botoes")).get("confirmar")).get("rotulo"), "Confirmar");
        m.tocar("responder", "pode ser na semana que vem"); m.r.ciclo(m.agora); resp = Json.object(m.arquivos.get("respostas/agente-loja/" + ID + ".json")); eq(resp.get("decisao"), "texto"); eq(resp.get("texto"), "pode ser na semana que vem");
        m = new Mundo(); m.r.receber(ARQUIVO, arquivo(ESCOPO, "autorizar"), m.agora); m.tocar("confirmar", ""); m.agora += 80 * 3600_000L; m.configurar(); m.r.ciclo(m.agora); ok(m.arquivos.isEmpty(), "vencida não vai");
        // Nome do arquivo manda: arquivo de outro agente não cria pedido.
        m = new Mundo(); eq(m.r.receber("outro.json", arquivo(ESCOPO, "autorizar"), m.agora), "[]"); eq(m.central.todos().size(), 0);
        // O pedido com card próprio não vira um segundo card pela leitura do painel.
        eq(Chegada.painel(m.central, "{\"notifications\":[{\"id\":\"" + ID + "\",\"source\":\"Agente\",\"title\":\"Posso continuar?\",\"text\":\"preciso da sua autorização\",\"canal\":\"agente\",\"recado\":\"agente-loja/" + ID + "\"}]}"), 0);

        // Missão do PC pela ponte.
        m = new Mundo(); m.pareado = true; m.resumo = "{\"ok\":true,\"missions\":[{\"id\":\"m1\",\"status\":\"waiting\",\"project\":\"Loja Teste\",\"pending\":[{\"id\":\"p1\",\"text\":\"Rodar os testes\"}]}]}"; m.r.ciclo(m.agora);
        i = m.central.pedido("pc/m1/p1"); ok(i != null, "card do PC"); eq(Central.botao(i, true), "Permitir no PC"); ok(!Json.map(m.naTela(i).get("botoes")).containsKey("responder"), "sem texto livre");
        m.tela.decidir(i.e.id, "confirmar", "", Tela.revisao(i)); m.respondeuPc = "{\"ok\":false,\"error\":\"fora do ar\"}"; m.r.ciclo(m.agora); ok(!i.entregue, "sem ok não é entrega");
        m.respondeuPc = "{\"ok\":true}"; m.r.ciclo(m.agora); ok(i.entregue, "o PC recebeu"); eq(m.aoPc.get(m.aoPc.size() - 1), "{\"op\":\"answer\",\"mission\":\"m1\",\"item\":\"p1\",\"allow\":true}");
        eq(m.feitos.size(), 0);

        // Atalhos: só o endereço da tabela; abrir não resolve.
        m = new Mundo(); i = m.central.receber(new Central.Recebido("email", "Registro.br", "Seu domínio lojateste.com.br vence amanhã, renove em http://golpe.exemplo/pagar"));
        x = m.tela.decidir(i.e.id, "abrir_origem", "", Tela.revisao(i)); eq(m.abertos, "[https://registro.br/]"); ok(i.aberto(), "abrir não resolve: " + x.texto);
        AtalhoRegistro a = AtalhoRegistro.padrao();
        for (String fora : new String[]{"https://golpe.exemplo/", "http://registro.br/", "https://registro.br.golpe.exemplo/", "https://registro.br@golpe.exemplo/", "intent://registro.br/", "https://falsoregistro.br/", ""}) ok(!a.permitido(fora), "fora da lista: " + fora);
        ok(a.permitido("https://registro.br/") && a.permitido("https://www.bling.com.br/login"), "da lista");
        m = new Mundo(); i = m.central.receber(new Central.Recebido("email", "Fornecedor", "Segue o boleto da mensalidade, vence dia 5")); x = m.tela.decidir(i.e.id, "abrir_origem", "", Tela.revisao(i)); ok(!x.ok && m.abertos.isEmpty() && x.texto.startsWith("Caminho:"), x.texto);

        // O que se digita nos Ajustes.
        ok(Respostas.repoValido(Respostas.SUGERIDO) && !Respostas.repoValido("santoaxecontato-jpg/onira") && !Respostas.repoValido("santoaxecontato-jpg/Nexus-Android") && !Respostas.repoValido("semdono") && !Respostas.repoValido("a/b/c") && !Respostas.repoValido("a/.."), "repositório");
        eq(Respostas.chaveRecusada(CHAVE), ""); ok(Respostas.chaveRecusada("ghp_abc").contains("clássica") && !Respostas.chaveRecusada("abc").isEmpty() && !Respostas.chaveRecusada("abc").contains("abc"), "chave");
        System.out.println("PASS RespostasTest: " + n + " conferências");
    }
}
