# ONIRA Business: registro de progresso

Atualizado em 30/12/2026. Ligado ao aplicativo desde 29/12/2026 (`d8aa5ee`), mas **não iniciava na 12.0.215** (ver "Defeito corrigido"). Trabalho atual no ramo local `noite/business`.

## O que é
Uma área de conhecimento encaixada no Core que já existe, pela porta `core/Specialty.java`. Usa o mesmo interpretador, planejador, memória, fila de aprendizagem, limite de consultas e confirmações.

## Entregáveis
| Pedido | Onde | Estado |
|---|---|---|
| Conhecimento, indicadores, problemas, processos, estratégias, segmentos, integrações, fontes | `app/src/main/resources/onira/negocios/*.txt` | pronto |
| Business DNA, isolamento, dados e relações | `Company.java`, `Books.java` | pronto |
| Cálculos, equilíbrio, preço, caixa | `Formula.java`, `Calc.java` | pronto |
| Diagnóstico, radar, prioridades | `Doctor.java` | pronto |
| Calendário comercial | `Calendar.java`, `Desk.java` | pronto; peças entram por programa, ainda não por voz |
| Experimentos | `Lab.java` | cálculo pronto; sem comando de voz |
| Negócio novo | `Venture.java` | pronto; pesquisa de mercado continua com você e a IA |
| Autonomia, 5 níveis | `Autonomy.java` | regra pronta; nenhuma ação externa está ligada a ela |
| Leitura de vendas e produtos e do painel dos agentes | `Intake.java` | pronto |
| Relatórios, frases da seção 21, decisões, aprendizagem de indicadores | `Business.java`, `Desk.java` | pronto |
| Painel | `app/src/main/assets/onira-business.js` | ligado; refeito na terceira etapa |

## Segunda etapa (29/12/2026, pedido do Lucca)
| Pedido | Como ficou | Onde |
|---|---|---|
| Botão de planilha | .xlsx e .csv de vendas ou produtos, .ofx do banco; resumo antes de guardar | `Sheet.java`, `Intake.java`, `BusinessLink.file` |
| Alertas automáticos | uma olhada por dia, das 7 às 20 horas, sem repetir por três dias; volta se o problema voltar | `Watch.java`, `BusinessLink.tick` |
| Filtros | período, canal, produto e campanha, somados; número que não se divide some e é explicado | `Orders.java`, `View.java`, `onira-business.js` |
| Bling | pedidos, itens, produtos, custo, estoque e contas; só leitura | `link/Bling.java`, `link/Login.java`, `Sync.java` |
| Nuvemshop | direto pelo tablet ou pelo robô no GitHub | `link/Nuvemshop.java`, `robo/` |
| Banco | extrato .ofx, .csv ou .xlsx, separado em 24 categorias de entrada e saída; aprende com a pessoa; meses completos viram custo fixo estimado | `Cash.java` |

## Terceira etapa (30/12/2026, noite): painel executivo e apresentação
### Defeito corrigido, o mais importante
`Sistema` e `Business` registravam uma ferramenta com o mesmo nome, `diagnostico`. `ToolBook.add` recusa nome repetido, então o construtor de `BusinessLink` caía e a área de empresas não existia no aplicativo: nem voz, nem tela (ficava em "Abrindo…"), nem alertas, nem leitura de Bling e Nuvemshop. Os testes passavam porque cada especialidade era testada sozinha. Agora é `diagnostico_empresa`; rotina salva com o nome antigo é reconhecida pelos argumentos; a tarefa periódica sempre avisa o Android que terminou. `TogetherTest` registra todas juntas, na ordem lida de `CoreDevice.java`.

| Pedido | Como ficou | Onde |
|---|---|---|
| Estado, período e comparação em cada indicador | confirmado, estimado, desatualizado ou indisponível; ROAS e CPA nunca são confirmados | `Board.java`, `View.java`, `Calc.java` |
| Gráficos | evolução, comparação, funil, metas, custos, canais; o título é a pergunta; tabela em todos | `Board.java`, `onira-apresenta.js` |
| Cartão expandido | origem, cálculo, período, tendência, comparação, causas, recomendação, plano | `Board.card`, `onira-business.js` |
| Diagnóstico em seis partes | hipótese por padrão; confirmada só quando é a própria conta; até três ações | `Board.diagnosis`, sobre `Doctor.java` |
| Apresentação | 8 modelos, 3 públicos, encolhe sem dado, narração com destaque | `Deck.java`, `onira-apresenta.js` |
| PDF | janela de impressão do Android, "Salvar como PDF"; **não testado no Android** | `BusinessLink.print`, ação `biz_pdf` |
| Uma empresa por vez | botões da empresa ativa; painel ou apresentação de outra é descartado | `onira-business.js`, `Business.deck` |

Regras novas:
16. Fonte parada há mais de 3 dias deixa o número "desatualizado". Se o período começa depois do último dado, é "indisponível", nunca zero.
17. Período coberto só em parte é "estimado", e duas fontes que divergem também.
18. Empresa desconhecida nunca vira a primeira da lista.
19. Campanha com o mesmo nome em duas empresas não entra em nenhuma até a pessoa dizer de quem é.
20. Versão para cliente: sem custo, margem, lucro, caixa e meta interna. Para gestor: sem extrato e sem saldo.
21. A receita que a plataforma atribui aparece por campanha, sem linha de total, sempre com aviso.

Provas (JVM e Chromium, empresas inventadas): `bash qa/business/run.sh`, `node qa/business/apresenta.mjs [pasta]`, `python3 qa/business/painel.py`, `python3 qa/business/tela.py`. `BoardTest` compara todos os painéis, apresentações e narrações de quatro empresas com os mesmos identificadores.

Limites conhecidos:
- `speak_done` não diz qual frase terminou; a tela só aceita o fim depois do começo da frase que pediu. Sem voz, avança pelo tempo de leitura.
- "Faça um diagnóstico da <empresa>" ainda cai no diagnóstico do tablet: a regra `SLOW` de `Sistema.java` pega a frase antes. "Por que as vendas da <empresa> caíram" funciona.
- Não há comando de voz para abrir a apresentação; é pelo botão Apresentar.
- `telas-ficticias.json` sai de `ScreenSample`.

## Quarta etapa (31/12/2026): pesquisa, Business DNA e Buscar concorrentes (ramo `smart/pesquisa`)
### Auditoria da pesquisa (`AgentTools.search`, antes em 5adfdf1)
- Suspeita de devolver só o primeiro resultado da Tavily: **não confirmada**. O `return` vinha depois do laço; `PesquisaTest` roda uma transcrição da lógica antiga com resposta gravada e ela já devolvia os 5.
- Defeitos reais: erro da Tavily (chave errada 401, cota 429/432/433, pedido 400/422, servidor 5xx) e queda de rede eram engolidos sem dizer nada; sem internet ainda tentava o Gemini; o texto do Gemini sem páginas era jogado fora; a resposta não dizia qual fonte foi usada.
- Agora: `core/Pesquisa.java`, testável na JVM. Cada falha vira `Etapa.Falha` (401 Configuração, 429/432/433 Limite, 400/422 Formato, 434 Indisponível, 5xx e demora Temporária, sem rede Sem internet). Outra fonte só quando ajuda: sem internet para na hora. A resposta começa com "Fonte usada" e termina com o motivo de cada fonte pulada. Chave nunca aparece no texto.
- Tavily conferida em docs.tavily.com em 31/12/2026: `POST /search`, `Authorization: Bearer`, `topic` general/news/finance, `time_range`, `country` só com general, `include_domains`/`exclude_domains`, `search_depth` basic custa 1 crédito e advanced 2, plano grátis de 1.000 créditos por mês. Busca usa basic.
### Business DNA
`Company.FIELDS` ganhou nicho, formato (digital ou físico) e atuação. Apelidos falados: cidade, área de atuação, objetivos, canais, público alvo. Tela: "Perfil da empresa" em Empresas, com Editar em cada campo (`biz_dna`). Pesquisa na internet sobre uma empresa cadastrada leva nicho e cidade dela, nunca números (`Business.context`).
### Buscar concorrentes (`Rivals.java`)
| Parte | Como ficou |
|---|---|
| Voz | "buscar concorrentes", "... num raio de 50 km", "quem são meus concorrentes", "mostre o benchmark dos concorrentes" |
| Faltou dado | pergunta só nicho e cidade; digital não precisa de cidade |
| Regionais | Nominatim acha a cidade (guardada, uma consulta por cidade); Overpass lista lojas do tipo certo no raio (tabela `TIPOS`); com nome, sem a própria empresa, do mais perto ao mais longe, até 15 |
| Web e nacionais | Tavily, senão Gemini com Google Search; um site por domínio; marketplaces viram sinal de canal; notícia, enciclopédia, governo e listas ficam fora |
| Avaliações | só nota escrita no trecho de uma página obtida, com o endereço; Google Perfil não é lido |
| Benchmark | 14 pontos, cada um verificada, estimada, hipótese ou sem dado, com a base |
| Plano | impacto×3 − dificuldade − custo; prioridade, prazo, evidência; ação com custo pede autorização |
| IA de fora | só o resumo, com nomes, sites e trechos públicos, nicho e cidade; marcado hipótese |
| Memória | `concorrencia.versoes` na empresa, até 5, com data, raio, critérios e fontes; a nova compara (entrou, saiu, mudou) |
| Sem rajada | mesma busca em menos de 2 minutos devolve a anterior |
| Etapas | `Business.etapas` recebe `core/Etapa` (início, ferramenta, falha, troca, concluído) |
| Tela | mapa SVG sem biblioteca (direção real, distância em raiz quadrada), cards por botão, ponto, teclado e pinça, links só do benchmark salvo (`biz_link`), forças, fraquezas, oportunidades, plano, resumo, critérios e fontes |

Provas (JVM e Chromium, empresa e cidade inventadas, respostas gravadas em `qa/business/respostas/`): `bash qa/business/run.sh` (PesquisaTest 65, RivalsTest 226), `python3 qa/business/concorrentes.py [pasta]`.
Não provado: nenhuma chamada real (esta máquina não tem internet); `BusinessLink` e `AgentTools` só compilam no CI; tablet.
Atenção: a política da instância pública do Overpass desencoraja aplicativos que só leem dados. Aqui é uma consulta por busca pedida pela pessoa; se crescer, trocar por provedor próprio.

## Provas (nesta máquina, não no tablet)
- `bash qa/business/run.sh`: 2.974 verificações, empresas fictícias e servidores simulados.
- `python3 qa/business/painel.py`: painel no Chromium. `python3 qa/business/tela.py <projeto já ligado>`: tela dentro da ONIRA, 19 conferências.
- `bash qa/core/run.sh`: 317 do Core e 37 comandos antigos, sem mudança.
- Ciclo cognitivo com resposta real de IA externa em "custo por visita", trazida à mão. No tablet, com o provedor do próprio aplicativo, não foi provado.
- Ensaio com `nexus-oni` (ebb6b0c) e `voz-oni` (a330120): sem conflito; `ligar.py` aplica 8 encaixes; todos os testes passam.

## Não feito ou não provado
- Bling e Nuvemshop com conta de verdade: nenhuma chamada real foi feita. Nomes de campos do Bling vieram do pacote público bling-erp-api 6.1.0; os da Nuvemshop, da documentação antiga, porque a nova não abriu.
- Se o Bling aceita `http://127.0.0.1:53682/onira` como link de redirecionamento. Saída pronta: colar o endereço em até 30 segundos.
- Compilação oficial, Android emulado e tablet.
- Limites fixos no código: 60 empresas, 15.000 produtos, 12.000 pedidos ou 400 dias, 400 consultas por leitura.
- Gasto de campanha por período: o painel dos agentes só traz o total.
- Skills Hyper-Brand e Product-Lab: não encontradas.
- Métodos e indicadores escritos de conhecimento geral (ver `fontes.txt`).

## Banco: decidido
Só o extrato, que o Lucca baixa no banco (29/12/2026). Serve para entradas, saídas e categorias de custo. Nenhuma conexão com banco.

## Decisões
1. Especialidade do Core, não segundo cérebro.
2. Receita da plataforma de anúncio nunca entra como venda confirmada, nem é somada entre plataformas.
3. Falta de dado é dita. Nenhum indicador é estimado em silêncio.
4. Um resultado é um caso; orientação geral exige três casos em pelo menos duas empresas ou períodos.
5. Clientes não são guardados, só totais.
6. Pergunta de empresa sem nome, com mais de uma cadastrada, pede o nome.
7. Pedido de aula curto: o modelo gratuito não respondeu ao longo.
8. Santo Axé vende produtos físicos e é dona da CAMPANHA CATÁLOGO; SantoDrop é digital (Lucca, 29/12/2026).
9. Fontes de venda nunca são somadas: o pedido do site também entra no Bling. Vale a mais confiável para o período.
10. Nada sobe até todas as frentes terminarem; então vai tudo junto (Lucca, 29/12/2026).
11. Conexões só leem. Não existe no código comando de gravar no Bling ou na Nuvemshop.
12. Cada robô com seu próprio aplicativo no Bling, para um não derrubar a conexão do outro.
13. Extrato: guarda só a categoria. O texto do banco fica só nas saídas a classificar, sem números, e some quando é classificado. Texto de dinheiro que entrou nunca é guardado; entrada sem regra conta como venda provável, com aviso.
14. Compra de mercadoria pelo extrato é o que foi pago, não o custo do que foi vendido. Fatura do cartão aparece inteira.
15. "Quanto gastei com…" é respondido pela área de empresas quando cita uma categoria; antes, caía na pergunta sobre o consumo do próprio aplicativo.
