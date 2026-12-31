# Auditoria dos avisos e da conversa com os agentes (31/12/2026)
Base: ramo `nexus-smart` (ramo desta frente: `acao/ponte`). Leitura do código, sem tablet. O ramo `painel` é do repositório privado e não foi aberto: o formato vem da especificação do projeto e do que `Feed.java` lê.

## Como os avisos chegam
| Origem | Caminho e formato | Quando | O que o app faz |
|---|---|---|---|
| Agentes (tarefas agendadas do Claude) | `novidades/<agente>.json` no ramo `painel`: `{"version":1,"agente","updated_at","notifications":[{"id","title","text","source"}]}` | `Feed.check`, a cada 15 min e quando a tela pede | junta até 25 arquivos e 10 recados de cada, tira id repetido, mostra card e aviso do Android ("ONI · novidade"), lê em voz alta |
| Painel | `dashboard.json` no ramo `painel` (vendas, campanhas, agenda, e-mails, posts, actions, notifications) | idem | guarda a última cópia boa; os recados entram depois dos de `novidades/` |
| Painel pelo PC | `dashboard.json` em `%LOCALAPPDATA%\NexusBridge`, pela ponte pareada | tela aberta | mesmo card; `index.html` não repete id já visto (300) |
| Dicas | `dicas.json` no ramo `painel` (docs/DICAS.md) | idem | lidas quando pedidas |
| Robô da loja | `negocios/<id>.json` | `BusinessLink`, a cada hora | entra nos números da empresa; alertas viram aviso do Android |
| Notificações do tablet | `Avisos.java` (acesso dado pela pessoa) | na hora | card; texto só na memória (desde 31/12, mensagem comercial vai à Central sem o texto, docs/SEGURANCA.md); banco e senha nunca; código escondido; vai também a `ZapLink` (WhatsApp) e `FinLink.pix`, quando ligados |
| Missões no PC | ponte pareada, `/claude` op `summary` | `Feed.Job` e tela de Missões | aviso "Claude espera sua resposta"; card com Autorizar e Recusar (`op answer`) |
| Ações agendadas do tablet | `Sched` | no horário | resultado ou "não rodou" com "Fazer agora" |

`BusinessLink` e `SystemLink` não trazem recados: o primeiro lê dados de empresa; o segundo lê o estado do tablet e cria atalhos da própria ONIRA.

## Comunicação com os agentes hoje
- **Ida (agente para a pessoa):** existe, pelo painel. É só texto.
- **Volta (pessoa para o agente):** não existe para tarefas na nuvem. Existe apenas para missões que a ponte do PC iniciou (`nexus_claude.answer` e `start` com a missão), com o PC ligado.
- Nenhum caminho do app escreve dentro de um chat do claude.ai, e não há acesso oficial por programa registrado no projeto (docs/DECISOES.md, 28/12).

## Lacunas
1. O recado não diz se pede decisão, qual a sessão, o escopo, o projeto nem a validade.
2. `source` é escrito pelo próprio JSON: um arquivo pode se dizer qualquer um. `Feed` junta tudo e perde o nome do arquivo, que é a única pista de origem conferida.
3. Id repetido entre agentes esconde o segundo recado.
4. Não há caixa de saída, recibo nem estado "pendente de entrega".
5. A chave do GitHub do app é de leitura; para responder é preciso outra, criada pela pessoa.
6. Erros do `Feed` são engolidos: a pessoa não sabe que a chave venceu.
7. Mais de 10 recados num arquivo são cortados sem aviso.
8. O histórico de cards (80) fica no `localStorage` da tela, sem estado de decisão.
