# Ações recomendadas: a tela e o contrato com o Java

`app/src/main/assets/onira-acoes.js` desenha a seção no topo da aba Painel. Não calcula prioridade, não muda estado, não abre endereço e não executa nada: mostra o que o aplicativo manda e devolve a decisão da pessoa. Os textos entram como texto puro, nunca como HTML.

## Mensagens

Mesmo canal das outras telas (`{type, payload}` para a página, `{action, ...}` para o Java).

| Direção | Mensagem | Conteúdo |
|---|---|---|
| Java → tela | `acoes` | `{"itens":[Evento, ...]}`, sempre a lista inteira |
| Java → tela | `acao_retorno` | `{"id","ok","texto"}`: o que houve com uma decisão; libera os botões |
| tela → Java | `acao_listar` | pedido da lista, ao abrir o Painel |
| tela → Java | `acao_decidir` | `{"id","decisao","texto","revisao"}` |

## Evento em JSON

Os campos de `core/acao/Evento.java`, com os mesmos nomes; enums como texto (`"AUTORIZAR"`, `"AGUARDANDO_AUTORIZACAO"`); `quando` em milissegundos; `prazo` como `AAAA-MM-DD` ou `AAAA-MM-DDTHH:MM`; `prioridade` de 0 a 100. `sentido` não vai.

Campos que só a tela usa (quem monta é o Java; todos opcionais):

| Campo | Para quê |
|---|---|
| `revisao` | identifica o escopo do pedido; volta em `acao_decidir`. Mude sempre que o escopo mudar |
| `botoes.confirmar`, `botoes.negar` | `{"rotulo","efeito"}`. **Sem `efeito` o botão não aparece.** Ex.: rótulo "Autorizar continuidade" |
| `botoes.responder` | `true` mostra "Responder" |
| `recado` | pedido de um agente: `{"sessao","pedido","contexto","consequencia","validade"}`; o agente vem em `remetente` |
| `aviso` | frase de atenção antes da decisão (ex.: falta ligar a caixa de respostas) |
| `entrega` | `{"situacao","quando","texto","motivo"}`; `situacao`: `pendente`, `recebida` ou `falhou`. Só `recebida` deixa de aparecer como pendente de entrega |
| `anotacao`, `delegado`, `lembrete`, `adiadoAte` | o que a pessoa já registrou |

## Decisões

| `decisao` | `texto` |
|---|---|
| `confirmar`, `negar` | vazio (a resposta ao agente é escrita pelo Java, a partir do evento guardado) |
| `responder` | o que a pessoa escreveu |
| `adiar`, `lembrete` | `AAAA-MM-DDTHH:MM`, hora do tablet |
| `prioridade` | `90` urgente, `70` alta, `45` normal, `15` baixa |
| `anotacao`, `delegar` | texto livre (delegar só registra; não envia nada) |
| `resolvido`, `cancelar`, `abrir_origem` | vazio |
| `reenviar` | vazio; repetir a entrega que falhou, sem criar nova autorização |

"Expandir" é só da tela.

## O que o Java precisa garantir

A tela ajuda, mas não é a trava de segurança.

1. Recusar `acao_decidir` com `id` desconhecido, `revisao` diferente da atual, prazo vencido, remetente não conferido (para autorizar) ou evento já decidido.
2. Não executar duas vezes a mesma decisão (`id` + `revisao` + `decisao`).
3. Responder sempre com `acao_retorno` ou com nova lista `acoes`. A tela só libera os botões com `acao_retorno` ou quando `estado`, `entrega`, `evidencia` ou o escopo mudam.
4. Em `abrir_origem`, abrir só endereço oficial conferido ou cadastrado pela pessoa.
5. "Resolvido" só com prova em `evidencia`; o toque da pessoa vale como "marcado por você".

## Como a tela se comporta

- Grupos na ordem da lista de `Categoria`; dentro deles, maior prioridade primeiro. São 4 cards por grupo e "Mostrar mais".
- Tarefa é o evento com `precisaAutorizacao`, `recado` ou algum tipo além de `INFORMATIVO` e `RESOLVIDO`. O resto (elogio, opinião, aviso) fica recolhido em "Só para saber", sem botões de decisão. `RESOLVIDO`, `NEGADO` e `EXPIRADO` ficam em "Encerradas".
- Confirmar, Negar, Resolvido e Cancelar pedem um segundo toque, com o efeito escrito. Se o escopo mudar com a confirmação aberta, ela cai.
- Remetente não conferido ou validade vencida: sem botão de autorizar.
- Pinça de abrir no card (ou o botão ⤢, também por teclado) expande; pinça de fechar recolhe. A pinça na página continua recolhendo o Painel. Nada na seção é animado; a expansão respeita o movimento reduzido.
- Com o Painel fechado nada é desenhado.

## Teste

`node qa/onira/acoes.mjs` (Chromium, dados inventados; `ACOES_TELAS=<pasta>` guarda as telas). Falta conferir no VAIO TL10: toque, leitor de tela (TalkBack) e fluidez.
