# Comandos da ONIRA

Um comando é um nome que você diz e a ONIRA faz vários passos, um depois do outro.
Eles aparecem no grupo **Comandos** da rede (modelo 3D) e da lista ao lado. Toque em um para ver o que faz, os passos e a última vez.

## Os que já vêm

| Comando | O que faz | O que dá para mudar |
| --- | --- | --- |
| Comando WhatsApp | Responde clientes com o que está na base da empresa. Só liga quando você manda. | Ligar e desligar |
| Relatório do dia | Lê e-mails e avisos dos agentes. | Nada, é fixo |
| Abrir loja | Toca a playlist, lê as notícias do painel e do mundo e passa as tarefas recomendadas. | Passos, playlist, link, ligar, desligar, excluir |
| Buscar concorrentes | Lê o perfil da empresa, procura concorrentes da região (OpenStreetMap, raio de 100 km) e referências nacionais (Tavily ou Gemini), compara em 14 pontos e monta um plano. Fica guardado na empresa e a próxima busca compara. | O raio: "buscar concorrentes num raio de 50 km". O perfil, em Empresas ou falando |

## Buscar concorrentes

É um comando nativo: está no código (`core/business/Rivals.java`), não na lista de comandos que você cria, porque precisa de internet e das contas dele.

- "Buscar concorrentes", "buscar concorrentes da Padaria Sol", "buscar concorrentes num raio de 50 km", "quem são meus concorrentes".
- "Mostre o benchmark dos concorrentes" lê o último salvo, sem internet.
- Falta nicho ou cidade? Ela pergunta só isso. Negócio só digital não precisa de cidade: a busca olha o mercado onde vende.
- Duas buscas iguais em menos de dois minutos devolvem o mesmo resultado, para não sobrecarregar as fontes grátis.
- Tela: Empresas, Concorrentes. Mapa simples, cards (toque, Enter ou abrir os dedos), plano, fontes e critérios.

## Ensinar e mudar falando

- "Crie o comando fechar loja: leia o relatório do dia, volume 20 e me passe as tarefas recomendadas"
- "Sempre que eu disser modo atendimento, ..."
- "Edite o comando abrir loja: toque a playlist da loja e leia as notícias do mundo"
- "Adicione ao comando fechar loja: ..."
- "O que faz o comando abrir loja"
- "Desligue o comando abrir loja", "ative o comando abrir loja", "exclua o comando abrir loja"

Excluiu o "Abrir loja"? É só criar de novo com esse nome.

Não entram em comando: excluir, enviar, comprar, pagar, instalar, o Comando WhatsApp e pedidos que precisam de inteligência artificial. A ONIRA diz qual passo não deu.
Se um passo falhar, ela segue para os próximos e conta no fim. O botão Parar interrompe.

## A playlist

- O nome que vem pronto é "candomblé". Mude dizendo "mude a playlist da loja para ..." ou tocando em Editar.
- O mais certo é guardar o link: no Spotify, Compartilhar, Copiar link, e cole no campo do link.
- O Android não informa qual playlist está tocando. A ONIRA diz o que conseguiu ver e não afirma o resto.
- O Android pode não deixar a ONIRA voltar para a frente depois de abrir o Spotify. Se isso acontecer, ela avisa.

## Tarefas recomendadas

Diga "tarefas recomendadas". Uma regra fixa do aplicativo (sem inteligência artificial) junta:

- a agenda de hoje e de amanhã;
- os avisos dos agentes e as pendências do painel;
- os avisos do aparelho das últimas 24 horas que a tela recebeu desde que a ONIRA foi aberta (banco e senha nunca);
- as contas a vencer, quando a parte de Finanças estiver ligada a esta lista.

São no máximo 9, em: Urgente, Trabalho, Clientes, Financeiro, Pessoal e Pode esperar. Cada uma diz o porquê e de onde veio.
Na voz e na conversa, um aviso aparece só com o nome do aplicativo. O conteúdo aparece apenas na lista da tela e não é guardado.

Na tela, use **Feita** ou **Adiar** (volta amanhã). Falando: "marque a tarefa 2 como feita", "adie a tarefa 3".
Se alguma fonte falhar, a lista diz qual foi.

## Para quem programa

- Regra: `core/Comandos.java`. Ligação com o Android: `CoreDevice.java`. Tela: `assets/onira-comandos.js`.
- Testes: `qa/core/run.sh` (ComandosTest) e `QA_PORT=9322 node qa/onira/comandos.mjs`.
- Para o grupo ter lugar e título próprios no 3D, `onira-scene.js` precisa de `cmd` em `CLUSTERS` e `TITLE` e de `groups` na API. Sem isso, os comandos aparecem junto de Automações.
- Finanças entrega as contas em `Comandos.contas`: mapas com `titulo`, `vencimento` (AAAA-MM-DD), `centavos` (inteiro) e `paga`.
