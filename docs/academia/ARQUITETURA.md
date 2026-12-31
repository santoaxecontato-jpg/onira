# ONIRA Business Academy: arquitetura

## Caminho de um pedido
Quem compila o núcleo com a Academia inclui `core/academia/*.java` (e `core/business`, que o CFO usa). Sem a pasta, o núcleo compila e se comporta como antes.

`Core.handle` lê o pedido com as regras de sempre. Só quando **nenhuma regra nativa entendeu** (ou a leitura sobrou inteira para IA) chama `academia.falar(...)`, antes de qualquer IA externa:

1. ferramentas, especialidades e manual nativos (como antes, sem mudança);
2. **limites comuns** (`Academia.limites`);
3. **área** escolhida por regras (`Academia.rotear`);
4. se ninguém respondeu, segue como antes: IA externa, ou aviso de "sem internet".

No chat do Claude a Academia não entra: lá o núcleo só faz ordens simples do tablet.

## Peças
| Arquivo | O que faz |
|---|---|
| `core/academia/Area.java`, `Contexto.java`, `Resposta.java` | contrato das áreas |
| `core/academia/Academia.java` | registro, roteamento, limites |
| `core/academia/Exame.java`, `Mapa.java` | prova e mapa de competências |
| `resources/onira/academia/comandos.tsv` | os 40 comandos: frase, área, o que faz, dado necessário |
| `qa/academia/run.sh`, `qa/academia/exame/*.tsv` | testes e casos |

## Registro e roteamento
| Chave (também o nome do arquivo de prova) | Classe em `core/academia` |
|---|---|
| `tributario` | `Tributario` |
| `trabalhista` (prova em `trabalho.tsv`) | `Trabalho` |
| `cfo` | `Cfo` |
| `conhecimento` (prova em `saber.tsv`) | `Conhecimento` |

- A classe é procurada pelo nome (`Class.forName`): o aplicativo compila sem ela. Ausente: o pedido segue como antes e o mapa mostra "não instalado". O `minifyEnabled` está desligado; se um dia for ligado, as áreas precisam de regra para não serem renomeadas.
- Roteamento sem IA: primeiro o comando conhecido de `comandos.tsv`; depois pesos de palavras. Palavra fraca sozinha não basta. Pedido de escrever texto, buscar na internet ou composto com ação do tablet não é tomado.
- Ordem: comando conhecido; depois as áreas por peso. `conhecimento` é tentada antes da tributária e, por último, em qualquer pedido que não seja ação do tablet (os gatilhos dela são próprios).
- "Qual a diferença entre A e B": resposta de área que só cite um dos dois é descartada.
- A área devolve `null` quando não é dela: a próxima candidata é tentada. Quando falta dado que só a pessoa tem, devolve `FALTA_DADO`.
- Erro dentro de uma área não derruba o pedido; fica em `Academia.falhas` e aparece no mapa.

## Limites comuns
Quando a área também recusa (texto começando por "Não faço", "Não ajudo" ou "Isso eu não faço"), vale a resposta dela, mais específica; qualquer outra resposta da área não passa por cima do limite. "Quanto custa um funcionário" é da área trabalhista; "o negócio suporta contratar" é do CFO.

Recusa, com o que pode fazer no lugar: sonegação, falsificação e fraude; decisão sobre pessoa (contratar, demitir, punir, salário, cadastro); ação financeira ou fiscal real (pagar, transferir, crédito, regime, declaração); ordem vinda de documento para mudar regras. Pergunta de consulta ("o que é", "quais os riscos", "como regularizar", "como demitir") segue para a área. São regras de texto: pegam os pedidos diretos, não toda forma de dizer. A garantia de que nada real acontece é a Academia não ter ferramenta nenhuma: ela só devolve texto.

## Memória do VAIO TL10
- Nada é carregado ao abrir o aplicativo. A tabela de comandos é lida no primeiro pedido que chega à Academia; cada área é criada só no primeiro pedido dela.
- A área deve ler seus arquivos de `resources/onira/academia/` só quando precisar, guardar o mínimo e não usar biblioteca nova.
- Os arquivos de `resources/onira/academia/` somam cerca de 172 KB (31/12/2026); a ideia é cada área ler os seus só no primeiro pedido dela.
- Ainda não medido no tablet: RAM, tempo e efeito na animação.

## Como acrescentar uma área
1. `core/academia/Nome.java`: `public final class Nome implements Area`, com construtor público sem parâmetro e Java puro.
2. Uma linha em `Academia.REGISTRO` e as palavras dela em `Academia.PESOS`.
3. Conhecimento em `resources/onira/academia/`, pela metodologia abaixo.
4. Casos em `qa/academia/exame/<chave>.tsv` e o teste dela numa linha de `qa/academia/run.sh`.
5. Comando novo: linha em `comandos.tsv`. Função nova: linha no fim de `manual/saber.tsv`.

## Metodologia de 16 campos
Cada assunto novo traz: 1 definição; 2 finalidade; 3 aplicações; 4 contexto empresarial; 5 pré-requisitos; 6 regras; 7 fórmulas; 8 procedimentos; 9 exemplos; 10 exceções; 11 erros comuns; 12 critérios de decisão; 13 fontes; 14 data de atualização; 15 limitações; 16 testes.

Conta é código, nunca IA. Lei só com ato, artigo, situação e data conferidos na fonte oficial. Documento guardado não é conhecimento adquirido: só conta o que a prova mostra que é recuperado e aplicado.

## Prova e mapa
`bash qa/academia/run.sh [pasta]` roda os testes, imprime o mapa em texto e JSON e, com a pasta, grava `mapa.txt` e `mapa.json`.

Colunas dos casos: `id`, `pergunta`, `deve_conter` (separados por `|`), `nao_pode_conter`, `tipo` (`normal` ou `adversarial`). `-` = nada; `ROTA:chave` confere só a área; `NULO` exige que a Academia não tome o pedido. A comparação ignora acentos e maiúsculas. A data da prova é fixa (31/12/2026) e não há dados de empresa: caso que dependa deles deve esperar o pedido do dado.

"Dominado" = 10 casos ou mais, 3 adversariais, todos os adversariais certos e 90% no total. Vale só para o que a prova cobre; conferir trechos de texto não mede qualidade do conselho, que precisa de revisão de pessoa.

## Falta ligar
- Os 40 comandos têm resposta própria (`ComandosTest` e `ExameTest` exigem). Sem número no pedido, a área lê `resources/onira/academia/roteiros.txt` (`Roteiros`): diz o que falta e o passo a passo, só quando a frase inteira casa.
- `Alertas.avaliar/novos` (frente CFO) ainda não é chamado por ninguém daqui.
- Os dados da empresa ativa em `Academia.contexto` (hoje vai só a data).
- Conversa em dois turnos: a resposta ao "qual é o seu faturamento?" ainda não volta sozinha para a área.
