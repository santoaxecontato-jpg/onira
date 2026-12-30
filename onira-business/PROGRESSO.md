# ONIRA Business: registro de progresso

Atualizado em 29/12/2026. Ramo `onira-business`, criado de `ce9c7b2` (versão 12.0.170). Não está ligado ao aplicativo e não dispara compilação.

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
| Painel | `app/src/main/assets/onira-business.js` | tela pronta, desligada |

## Segunda etapa (29/12/2026, pedido do Lucca)
| Pedido | Como ficou | Onde |
|---|---|---|
| Botão de planilha | .xlsx e .csv de vendas ou produtos, .ofx do banco; resumo antes de guardar | `Sheet.java`, `Intake.java`, `BusinessLink.file` |
| Alertas automáticos | uma olhada por dia, das 7 às 20 horas, sem repetir por três dias; volta se o problema voltar | `Watch.java`, `BusinessLink.tick` |
| Filtros | período, canal, produto e campanha, somados; número que não se divide some e é explicado | `Orders.java`, `View.java`, `onira-business.js` |
| Bling | pedidos, itens, produtos, custo, estoque e contas; só leitura | `link/Bling.java`, `link/Login.java`, `Sync.java` |
| Nuvemshop | direto pelo tablet ou pelo robô no GitHub | `link/Nuvemshop.java`, `robo/` |
| Banco | extrato .ofx, .csv ou .xlsx, separado em 24 categorias de entrada e saída; aprende com a pessoa; meses completos viram custo fixo estimado | `Cash.java` |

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
