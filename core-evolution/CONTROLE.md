# Controle de alterações — NEXUS CORE & EVOLUTION

## Base
- Commit `8df49226610381f1721d0a95b87532f7bd7b629b` (tag `base-141`, versão 12.0.141 instalada).

## Arquivos criados
| Arquivo | Para quê |
|---|---|
| core/Interpreter, When, Text, Reading, Act | entender o pedido |
| core/Planner, Runner, Guardian, Receipt | ordenar, executar, conferir, provar |
| core/ToolBook | contrato de cada ferramenta |
| core/Abilities, Health | autoconhecimento e contagens reais |
| core/Routines, Memory, Evolution, Bench | rotinas, memória, aprendizagem, bancada |
| core/Core, Env, Store, Json, Speak | entrada única, fronteira com o sistema, dados, falas |
| CoreDevice.java | o Core no Android |
| assets/nexus-core.js | telas NEXUS Evolution e Capacidades |
| qa/core/ | testes |

## Arquivos modificados
- `AndroidManifest.xml`: permissão especial WRITE_SETTINGS (desligada até a pessoa ativar).

## Dependências acrescentadas
Nenhuma.

## Testes
307 verificações em bancada simulada, 30 comandos antigos (37 com a nexus-15), 116 frases, 8 verificações de tela no Chromium. Nenhum teste no tablet nem no Android emulado ainda.

## Decisões técnicas
| Decisão | Motivo |
|---|---|
| Partir de `base-141` | a nexus-15 estava em andamento |
| Core em Java puro, pacote próprio, sem bibliotecas | testar em qualquer lugar, vender separado |
| Pedido operacional não entendido por inteiro vai inteiro à IA | nunca executar pela metade |
| Condição desconhecida ou "não faça" nunca é executada pelo Core | segurança |
| O que não troca a tela roda antes de abrir apps, salvo "primeiro/depois" | o NEXUS perde a frente ao abrir outro app |
| Arquivo JSON com troca atômica em vez de SQLite | memória limitada a 512 KB; `Store` permite trocar depois |
| IA professora só devolve texto (molde + comando); a pessoa confirma o sentido no primeiro uso | teste prova que funciona, só a pessoa sabe se é o certo |
| No máximo 6 consultas de aprendizagem por dia, 2 por item, uma por vez | custo e sem laço infinito |
| Brilho mínimo pedido 5%, na mesma curva da barra do Android | a tela não apaga e o número bate com o que se vê |
| Exportação da biblioteca sem exemplos nem relatórios | continham frases da pessoa |

## Reversão
Não integrar ou apagar o ramo `nexus-core-evolution`. Depois de integrado: remover o encaixe de `AgentEngine` devolve o comportamento antigo.
