# Integração com a versão principal

**Integrada em 2026-12-29**, depois de o Lucca confirmar o fim da frente de voz. Base: `7f55c5f` (12.0.147). Backup: `backup-12.0.147`. Consolidação: ramo `nexus-16`.

Android 13 emulado: brilho e outro app num pedido só (88 → 34 na escala do Android), três pedidos juntos, desfazer, compromisso com lembrete e conflito, rotina, autoconhecimento, e todos os testes antigos. Entender um pedido: 2 ms mediana, 27 ms p95.

Três rodadas falharam em pontos diferentes (app do Claude, desinstalação, primeira abertura). Em uma, a tela mostrava "Process system isn't responding"; em outra passagem o registro foi "ANR in system". Nenhum travamento do NEXUS. Desde então, travamento do NEXUS ou atualização que não entra reprovam a versão. A rodada final passou inteira, junto com a `nexus-15` na mesma hora.

Encaixes além do ensaio: ferramentas do Core visíveis para as IAs (`CoreDevice.GUIDE`, `fromModel`), dúvida da voz confirmada antes de gravar, permissão "Brilho da tela" em Ajustes.

## Ensaio feito (cópia descartável, nada enviado)
`nexus-15` 7f55c5f + `nexus-core-evolution`:
- junção sem conflito de arquivo;
- encaixe em 4 arquivos, 14 linhas: `encaixes/nexus-15-7f55c5f.patch`;
- nenhum erro novo de compilação (conferido contra a biblioteca do Android 6; a compilação completa é no CI);
- 37 comandos antigos iguais, 156 regras do agente, interface, protocolo gráfico: passaram.
- Não rodaram aqui: Gradle, lint, teste do roteador e Android 13 emulado (rede bloqueada). Dependem do CI.

## Contratos
| Contrato | Arquivo | Quem chama | Onde encaixa |
|---|---|---|---|
| `CoreDevice.get(...).handle(texto, haIA)` → `Core.Answer` ou `null` (vai inteiro à IA) | CoreDevice.java | `AgentEngine.work` | antes do ciclo da IA, só com `target` vazio |
| `core.wentToAi(texto)` | core/Core.java | `AgentEngine.work` | quando `handle` devolve `null` |
| Ações `core_*` da tela | CoreDevice.ui | `MainActivity.handle` | primeira linha |
| Permissão `brilho` | manifesto WRITE_SETTINGS | `MainActivity.permission` | `ACTION_MANAGE_WRITE_SETTINGS` |
| Correção de palavra | `corrigir_palavra` da frente de voz | Interpreter devolve a ação original | sem mudança |
| `Interpreter.heard` | core/Interpreter.java | `Vocab` pode alimentar | opcional |
| Validar ferramenta pedida por modelo: `ToolBook.check(Act)` | core/ToolBook.java | ciclo do `AgentEngine` | recomendado, ainda não encaixado |
| `Facts.get("contas" / "agora" / "consumo" / "computador")` | CoreDevice.java | `Usage`, `BridgeClient` | ainda não encaixado: o NEXUS responde que não conseguiu ler |
| `NXmissions.list` e `NX.persist` | nexus-core.js | envio de projetos à memória | conferir nomes na versão final |

## Passos
Seguir PROTOCOLO.md, seção 5. Aplicar o encaixe com `git apply core-evolution/encaixes/nexus-15-7f55c5f.patch`.

## Só o tablet pode provar
Brilho pela permissão especial, curva de brilho do VAIO, abrir app com o NEXUS em segundo plano, lembrete tocando, tempo de interpretação, bateria e uso prolongado.
