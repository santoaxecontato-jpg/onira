# Volta para os agentes, botões com contexto e atalhos

**Situação:** ligada ao aplicativo (`core/acao/Respostas` e `RespostaLink`), testada na JVM (`bash qa/acao/run.sh`) e no navegador. **Não testada** no tablet, no GitHub real nem com uma tarefa agendada de verdade. Para configurar: [PASSO-A-PASSO.md](PASSO-A-PASSO.md).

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

## Chave das respostas (só a pessoa cria)
Decisão do Lucca em 31/12/2026: ele cria um repositório privado só para as respostas (sugerido `santoaxecontato-jpg/onira-respostas`) e uma chave fine-grained só para ele, com Contents, Read and write. **Chave sem validade é aceita**, desde que oculta e protegida. O GitHub não limita uma chave a um ramo ou pasta ([tokens](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens), conferido em 31/12/2026): por isso não se usa o repositório do aplicativo.

- Colada em campo nativo (Ajustes, Provedores de IA, Respostas aos agentes) e guardada no cofre do app (`github:respostas`, Android Keystore), como as outras chaves.
- A tela só sabe se há chave; ela nunca é mostrada, nem em parte, não vai para log nem para IA, e só sai no cabeçalho do pedido ao `api.github.com`.
- O app recusa chave clássica (`ghp_`), a própria chave de leitura e, como caixa, os repositórios do aplicativo.

As tarefas agendadas leem e gravam nesse repositório com o acesso delas, configurado pelo Lucca. O texto para elas está no [passo a passo](PASSO-A-PASSO.md).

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

## Como está ligado
- `Feed.check`: cada `novidades/<agente>.json` baixado passa por `Respostas.receber` (o nome do arquivo diz o agente; ids são únicos por agente). Pedido válido vira um card próprio na Central (`Central.pedido`) e não é lido de novo como texto.
- A decisão fica guardada na Central. O toque só pede um ciclo (`Feed.ciclo`), na mesma thread do Feed; o mesmo ciclo roda a cada leitura do painel: grava as respostas, lê os recibos e atualiza o card. Fechar o app não perde a decisão.
- Sem repositório ou chave: "Pendente de entrega: falta ligar a caixa de respostas em Ajustes".
- Cancelar o card antes da gravação segura o envio. Pedido que mudou encerra o card antigo e a decisão dele.
- Missões do PC: autorizações viram cards ("Permitir no PC") e a resposta vai pela ponte pareada (`/claude`, op `answer`); só `ok` conta como entregue. Perguntas abertas continuam na tela de Missões.
- Atalhos: "Abrir origem" e os botões com contexto abrem só `https` de domínio do `atalhos.tsv` (Intent `ACTION_VIEW`); reunião abre o calendário preenchido (`ACTION_INSERT`). Sem página, o card mostra o caminho. Abrir nunca marca como pago ou resolvido.
- Aviso comum que pede autorização sem o campo `pedido` continua com card, mas não há para onde responder: ele diz para responder na conversa do agente.
