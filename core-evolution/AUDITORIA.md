# Auditoria da 12.0.141 (base-141, 8df4922) — 2026-12-29

Feita por leitura do código e execução dos testes que rodam sem Android. Nada foi medido no tablet nesta etapa.

## A falha do "abaixe o brilho e abra o YouTube"
1. Não existia ferramenta de brilho: nem em `AgentTools.run`, nem na lista enviada às IAs, nem permissão no manifesto.
2. `AgentLogic.local` só aceita uma ação; qualquer frase com " e " devolvia `null` e ia para a IA externa.
3. A IA, limitada a "uma ferramenta por vez" e sem ver brilho na lista, inventou que não faz duas coisas.

## Mapa
| Parte | Onde | Nativo? |
|---|---|---|
| Comandos na hora | `AgentLogic.local` | sim, uma ação por frase |
| Ciclo do agente (16 passos, 5 min) | `AgentEngine` | depende de IA |
| Ferramentas e confirmações | `AgentTools` | execução nativa, escolha pela IA |
| Escolha de IA, limites, pagos bloqueados | `AiRouter` | — |
| Imagem, vídeo, arquivos, YouTube | `Media` | NVIDIA (teste) e Gemini |
| Claude no PC / no app | `BridgeClient` + `companion/` / `AgentTools.claudeApp` | plano do dono, sem API |
| Agendadas, painel, tempos | `Sched`, `Feed`, `Lat` | sim |
| Memória | `localStorage` da tela | sim, mas só texto livre |

## Problemas encontrados
- Resultado aceito pelo texto da ferramenta: "Abri X" vale mesmo que o app não tenha vindo para a frente.
- `volume` recebe "+10" como valor absoluto 10 (`Integer.parseInt("+10")`). O Core converte antes de chamar.
- Compromisso sem lembrete, sem aviso de conflito e sem releitura.
- Sem memória de falhas, de capacidades ou de rotinas.
- Tokens gastos sem necessidade: todo pedido composto ou de bateria, rede, espaço e agenda ia à IA com cerca de 900 tokens de instruções fixas por chamada (estimativa: caracteres ÷ 4), uma chamada por ação mais a final.
- `AgentTools.createEvent` tem um e-mail do dono fixo no código: precisa virar configuração antes de vender.
- E-mail: não há integração própria. Playlists: não há. Ligar Wi-Fi/Bluetooth: o Android não permite a apps.
- Skills citadas no plano que não existem nesta conta: NEXUS-AI-BRIDGE, NEXUS-ORBIT-UI, NEXUS-DEVICE, BUILD-QA, TRUST-AI, PRODUCT-LAB. O conteúdo equivalente está em `docs/`.

## Medida inicial × Core (116 frases de teste)
| | 12.0.141 | Core |
|---|---|---|
| Resolvidas sem IA | 8 | 87 |
| Resultado esperado | 34 | 116 |

As outras 29 são conversa, "não faça" ou pedidos que devem ir à IA. As frases viraram testes, então 116/116 mostra que não há regressão, não que acerta tudo no mundo real.
**Teste cego** (35 frases escritas por uma IA externa, antes de qualquer ajuste): 32 certas; 24/24 no lote simples e 8/11 no difícil. Os erros foram corrigidos e viraram teste.
Tempo de interpretação em computador: 0,14 ms mediana e 0,36 ms p95 (aquecido). No tablet: a medir.
