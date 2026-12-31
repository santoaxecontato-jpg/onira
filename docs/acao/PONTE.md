# Volta para os agentes, botões com contexto e atalhos

**Situação:** a lógica está pronta e testada na JVM (`bash qa/acao/run.sh`). Ainda **não está ligada** ao aplicativo.

## O que não dá para fazer
A ONIRA **não escreve dentro de um chat do Claude**. A resposta é um arquivo que a tarefa agendada ou a conversa **lê quando rodar de novo**. Uma conversa comum, que ninguém reabre, não lê nada. Até o recibo, o card diz "pendente de entrega".

## Caminhos comparados
| Caminho | Alcança | Credencial | Decisão |
|---|---|---|---|
| Ponte do PC (`/claude`, op `answer`) | missões iniciadas pela ponte | a do pareamento, que se troca sozinha | **usar** para essas missões: direto, com confirmação na hora |
| Arquivo no GitHub | tarefas agendadas e conversas com acesso ao repositório | chave nova, criada pela pessoa | **usar** para os agentes da nuvem |
| Digitar no app do Claude pelo controle de tela | o chat que estiver aberto | nenhuma | **não usar** para autorização: pode cair no chat errado |

## Arquivos
- Pedido: item em `novidades/<agente>.json` com o campo `pedido`. Versões antigas do app ignoram o campo.
- Resposta: `respostas/<agente>/<id>.json` (`decisao`: `confirmado`, `negado` ou `texto`; repete agente, sessão, projeto, empresa, escopo, `decidido_em`, `valido_ate`, `uso: unico`).
- Recibo: `recebido/<id>.json`.

## Regras que o código garante
- O agente é o do nome do arquivo; o campo `agente` tem de bater e o id começa com `<agente>-`.
- Só arquivo baixado pelo app gera botão. Texto de notificação, WhatsApp ou e-mail que "diz ser do Claude" vira informação com alerta.
- Qualquer mudança no que o card mostrou (escopo, título, motivo, consequências, prazo) descarta a decisão e pede outra. Id novo com o mesmo escopo também pede.
- Validade: 72 h se o agente não disser; no máximo 7 dias.
- Texto livre não é autorização. "Sim" falado só vale com um único card aberto e não sensível.
- Escopo com dinheiro, exclusão, envio, contrato ou publicação pede segundo toque, e a ação em si continua pedindo confirmação própria.
- Sem recibo: pendente. Recibo não é trabalho feito; só `concluido` marca resolvido.
- Recibo tem de repetir `agente`, `id` e `decidido_em`.

**Limite honesto:** quem consegue gravar no repositório privado consegue criar um pedido, e um agente enganado por um texto de fora também. O card mostra o escopo inteiro e a resposta só volta ao próprio agente: nada é executado pela ONIRA.

## Chave de respostas (só a pessoa cria)
Recomendado: um repositório privado só para isso (por exemplo `onira-caixa`), com `respostas/` e `recebido/`. O GitHub não limita uma chave a um ramo ou pasta ([tokens](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens), conferido em 31/12/2026): no repositório do aplicativo, escrever alcançaria também o código e as versões.
1. github.com, Settings, Developer settings, Fine-grained tokens, novo.
2. Repository access: só o da caixa.
3. Permissão: Contents, Read and write ([API](https://docs.github.com/en/rest/repos/contents)). Nenhuma outra.
4. Validade: 90 dias ou menos. Nunca sem expiração, mesmo o GitHub deixando.
5. Colar no campo nativo do app, guardada como `github:respostas`, separada da chave de leitura.

As tarefas agendadas também precisam ler e gravar nesse repositório: quem configura o acesso delas é o Lucca.

## Trecho para os textos das tarefas agendadas (proposta; o integrador pede ao Lucca)
```
PEDIR DECISÃO PELA ONIRA
Quando só puder continuar com uma decisão do Lucca, grave em novidades/<agente>.json (ramo painel) um item assim, e não faça a parte que depende dela:
{"id":"<agente>-<AAAAMMDD>-<numero>","title":"pergunta curta","text":"resumo","source":"<agente>",
 "pedido":{"versao":1,"tipo":"autorizar|pergunta|sugestao|proposta","sessao":"nome desta tarefa","projeto":"...","empresa":"...",
 "escopo":"exatamente o que será feito (até 500 letras)","motivo":"por que precisa","se_sim":"o que acontece","se_nao":"o que acontece",
 "criado":"2027-01-01T08:00:00-03:00","valido_ate":"2027-01-03T08:00:00-03:00"}}
<agente> é o nome do arquivo (minúsculas, números e hífen). Datas com fuso. Mantenha o item enquanto esperar (até 10 itens por arquivo). Mudou qualquer coisa do escopo: use id novo. Sem segredo, dado de cliente ou link no pedido.

LER A RESPOSTA (no começo de cada execução)
Para cada pedido seu em aberto, leia respostas/<agente>/<id>.json no repositório da caixa. Só vale se id, agente, sessão e escopo forem iguais ao seu pedido e valido_ate não tiver passado. Vale uma vez, só para aquele escopo.
"negado": suspenda. "texto": é um recado, não uma autorização. Pagamento, compra, exclusão, envio a cliente, contrato ou publicação continuam precisando da confirmação própria.
Depois grave recebido/<id>.json: {"version":1,"id":"<id>","agente":"<agente>","decidido_em":"copie igual da resposta","estado":"recebido|concluido|escopo_mudou|expirado|recusado","nota":""}
"concluido" só quando o trabalho terminou e foi conferido. Se não houver resposta, continue esperando: silêncio nunca é sim.
```

## Botões (`RecadoBotoes`)
Cada botão traz o efeito em texto, para o card mostrar antes do toque. Agente: Autorizar continuidade / Não autorizar, Aprovar proposta / Recusar, Aceitar sugestão / Dispensar, Confirmar / Negar, e Responder. Outras demandas: Abrir renovação, Preparar orçamento, Consultar pedido, Conferir cobrança, Agendar reunião, Preparar resposta, Ver proposta, Responder cliente. Nenhum destes envia autorização.

## Atalhos (`onira/acao/atalhos.tsv`)
| Tipo | Endereço conferido em 31/12/2026 | Fonte do caminho |
|---|---|---|
| Domínio | https://registro.br/ | a página só carrega com JavaScript: nomes de menu **não conferidos** |
| Pedido Nuvemshop | https://www.nuvemshop.com.br/login (o app já usa) | Vendas, Lista de vendas ([ajuda](https://atendimento.nuvemshop.com.br/vendas/minhas-vendas/como-administrar-meus-pedidos-na-minha-pagina-de-vendas)) |
| Pedido Bling | https://www.bling.com.br/login | Vendas, Pedidos de venda ([ajuda](https://ajuda.bling.com.br/hc/pt-br/articles/360036926433-Compras-e-vendas)) |
| Orçamento Bling | idem | Vendas, Propostas Comerciais, Incluir proposta ([ajuda](https://ajuda.bling.com.br/hc/pt-br/articles/360036981213-Inserir-uma-proposta-comercial)) |
| Reclamação | https://www.consumidor.gov.br/ | [perguntas](https://www.consumidor.gov.br/pages/conteudo/publico/3) |
| Boleto, reunião, outros | nenhum | caminho geral |

Endereço só sai da tabela ou do cadastro da pessoa (`cadastrar`), nunca do aviso. Link do aviso que não é de um desses vira alerta e não é aberto por atalho. Não há nome de pacote nem deep link: nenhum foi conferido.

## Para ligar no aplicativo
Um `RecadoCaixa`, usado por uma só thread (a do `Feed`), guardado com `salvar()` nas preferências privadas.
```java
// Feed.check, dentro do laço de novidades/, com o texto baixado do repositório:
caixa.receber(f.getString("name"), x.text(), System.currentTimeMillis());
// depois do laço, e após cada decisão:
String aviso = new RecadoGitHub(Feed::rede, repoDaCaixa, "main", vault.get("github:respostas")).sincronizar(caixa, System.currentTimeMillis());
prefs(c).edit().putString("recados", caixa.salvar()).apply();

static RecadoGitHub.Volta rede(String metodo, String url, Map<String,String> h, String corpo) throws IOException {
    HttpURLConnection c = Http.open(url);
    try { c.setConnectTimeout(8000); c.setReadTimeout(20000); c.setRequestMethod(metodo); for (Map.Entry<String,String> e : h.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
        if (corpo != null) { c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json"); try (OutputStream o = c.getOutputStream()) { o.write(corpo.getBytes(StandardCharsets.UTF_8)); } }
        int code = c.getResponseCode(); InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
        if (in == null) return new RecadoGitHub.Volta(code, ""); try (InputStream i = in) { return new RecadoGitHub.Volta(code, new String(BridgeClient.readLimited(i, 200_000), StandardCharsets.UTF_8)); }
    } finally { c.disconnect(); }
}

// Atalho (só depois do toque):
activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(plano.atalho.url)).addCategory(Intent.CATEGORY_BROWSABLE));
// Reunião: abre o calendário preenchido; a pessoa salva.
activity.startActivity(new Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
    .putExtra(CalendarContract.Events.TITLE, titulo).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, inicio).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, fim));
```
O card nasce de `caixa.item(chave)`; ao tocar, `decidir(chave, marcaDoCardMostrado, acao, texto, agora)`. Guarde a marca no card quando ele for desenhado. Missões do PC: `RecadoPonte.pedidos(resumo)`.

**Não testado:** nada no Android, no GitHub real (a rede dos testes é simulada) nem com uma tarefa agendada de verdade.
