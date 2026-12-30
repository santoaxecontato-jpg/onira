# Configurações (página Ajustes): inventário e nova organização (30/12/2026)

O nome da página continua **Ajustes**, porque as falas da ONIRA usam "Configurações" para as telas do Android. Código: `onira-ajustes.js`. Teste: `node qa/ajustes.mjs`. Inventário em dados: `qa/ajustes-inventario.json`, tirado da versão 12.0.215 (`84dd1ee`) antes de qualquer mudança.

## Como ficou
| Categoria | Para que serve | Blocos |
|---|---|---|
| Geral | Tela do tablet, som dos avisos e cópia de segurança. | Tela e saúde do tablet; Notificações; Memória e backup |
| Aparência e interface | O que aparece na tela inicial, movimento, cores e tema. | Vitrine; Movimento e tema; Sinapses |
| Voz e áudio | Como você fala com a ONI, como ela ouve e como responde. | Voz; Reconhecimento de voz; Sons da conversa; Teste do microfone; Meu vocabulário; Também usado com a voz (atalhos) |
| Inteligência | O que a ONIRA sabe fazer sozinha e o que ela aprendeu com você. | Capacidades do NEXUS; NEXUS Evolution; Relacionado (atalhos) |
| Provedores de IA | As inteligências conectadas, o consumo e a velocidade de cada uma. | Inteligências; O que as inteligências sabem fazer; Central de consumo; Velocidade das respostas |
| Dispositivos e conexões | A ligação com o seu computador e com os serviços de fora. | Computador; Outras conexões (atalhos) |
| Aplicativos e ferramentas | Abrir aplicativos e arquivos, e encontrar o que ainda falta. | No tablet; Expansão de Capacidades; Relacionado (atalhos) |
| Permissões e privacidade | O que você liberou no Android e o que fica guardado. | Permissões; Privacidade (atalhos) |
| Segurança | Conferir o tablet, bloquear cobranças e cuidar das chaves. | Conferir agora; Chaves e cobranças (atalhos); Sempre assim |
| Business | Os números, as lojas conectadas e os alertas das suas empresas. | Suas empresas |
| Produtividade | Agenda, ações na hora marcada, missões, notas e relatórios. | Agenda e tarefas; Notas e relatórios; Relacionado (atalhos) |
| Desempenho | Qualidade do desenho, medidas do tablet e comparação entre versões. | Desempenho; Relacionado (atalhos) |
| Sobre | Versão instalada, atualização e registro de erros. | Atualização; Relatório de erros |

- Os blocos foram **movidos**, com os mesmos ids e tratadores. Nenhum controle foi refeito.
- Em um segundo lugar só existe **atalho** (seta à direita): mostra o estado e leva ao ajuste de verdade.
- Uma categoria aparece por vez. Com quatro blocos ou mais, há botões para ir direto a cada um.
- Estados escritos: Ligado, Desligado, Liberada, Precisa de permissão, Falta a chave, Em pausa, Instalado. Saem do que a linha já mostra; nada é guardado de novo.
- Busca: ignora acento e maiúscula, aceita outras palavras (`WORDS` e `SAME`) e uma letra trocada, diz onde está e leva ao item.
- Largura até 640 px: primeiro a lista de categorias, depois a página, com botão de volta. Altura até 640 px: cabeçalho compacto.
- Ponto laranja em Sobre: atualização pronta.
- Novos botões, todos para algo que já existia: Lista de aplicativos, Pastas e arquivos, Sinais de risco (faz o pedido "tem algum risco no tablet?"), Empresas, Painel, Agenda, Missões e Nova ação agendada.

## Para quem cria um bloco novo
Crie um `div.set` com `<h3>` dentro de `#settingsView` e ponha `data-cat` com o id da categoria (`geral aparencia voz inteligencia provedores dispositivos apps permissoes seguranca business produtividade desempenho sobre`). Pode chegar depois da página pronta. Sem `data-cat`, vai para Geral. A conexão com o PC usa `<div id="conexaoPc"></div>`, já no HTML, em Dispositivos e conexões.

`NXajustes.go('#id' | 'Título da linha' | 'perm:Título' | 'id da categoria')` leva até o lugar.

## Voz e Core
- `onira-sistema.js`: cada ajuste tem `cat`, `alvo` e `explica`. O catálogo `sys_catalog` envia também `categoria`, `onde` e os lugares da página (`tipo: "lugar"`).
- `core/Sistema`: ferramenta `ajuste_abrir` (só mostra, não pede sim) e `ajustes` com explicação e lugar. Mudar continua em `ajuste_mudar`, com o sim.
- O caminho usa a mensagem que já existia, `sys_set`, com id `abrir:…`; a tela responde `aberto` só se chegou lá.
- Frases: "onde fica o modo de voz", "me leve até o som das notificações", "abra os seus ajustes de voz", "para que serve o som das notificações". Sem "seus" ou "da ONIRA", nome que é do Android continua com o Android.

## Agenda
Saiu o botão ao lado da ONI. A página, os dados, os compromissos, os alarmes, as ações agendadas e a voz não mudaram. Acesso pela tela: botão Agenda no Painel, coluna Agenda do Painel, Ajustes › Produtividade. Continuam também os pontos da rede neural (Agenda, compromissos e ações), que não são a navegação principal.
**Não existia antes e não existe agora:** comando próprio para encontrar reuniões em e-mails. O pedido vai inteiro à inteligência, como antes; o relatório do dia lê os e-mails que os agentes mandam ao painel.

## O que é guardado
| Chave no aparelho | Ajuste |
|---|---|
| `nx-voice`, `nexus-wake` | Modo de voz |
| `nx-talk-quiet` | Encerrar a conversa contínua |
| `nx-wake-idle` | Parar de escutar o nome sem uso |
| `nx-plop` | Som das notificações |
| `onira-vitrine` | Cards de notícias e vídeos |
| `nx-fx` | Modo de efeitos |
| `nexus-motion-paused` | Movimento reduzido |
| `nx-colors` | Cores das sinapses |
| `onira` | Aparência anterior |
| `nx-level`, `onira-nitidez`, `nx-bench`, `nx-engine`, `nx-missions`, `nx-history`, `ai-universe-v3` | Estado automático, medidas e dados; não são escolhas |

A leitura em voz alta das respostas digitadas não é guardada: volta desligada ao reabrir. Já era assim. O restante fica no lado Android: `voice_set` (engine, review, pause, noise, input, gemini_ok, cut, keep_log), `sound_set` (on, volume, nivel, um), `voice_bubble`, `awake`, `ai_*`, `tts_set`, `shelf_channel`.

A página recebe: `status`, `ai_list`, `ai_models`, `ai_test`, `tts_voices`, `voice_cfg`, `voice_test`, `voice_bench`, `usage`, `errors`, `update`, `core_panel`, `core_export`, `sys_panel`, `sys_set`, `shelf`, `vigia`, `sched`.

## Ajustes que ficam em outras páginas (não mudaram)
- **Conexão com o PC** (`councilView`): `bridgePairFile`, `bridgePairPaste`, `bridgeCheck`, `bridgeForget`, testes de NVIDIA e OpenRouter, `nexusExport`, `nexusImport`.
- **Memória** (`memoryView`): `exportMemory`, `memoryImport`, importação de conversas.
- **Empresas** (`businessView`): lojas, extratos, alertas.
- **Barra de comando**: `voiceModeChip` (mesma janela de Modo de voz).
- **Oculto há tempos** (`legacyDevice`): tela inicial, launcher e inventário. Não aparece em nenhuma versão recente; não mexi.

## Os 113 controles de antes e onde estão
Tirados com todos os blocos opcionais preenchidos. Nomes como “w1” e “Canal um” são dados de teste.

### Permissões
| Controle | O que faz | Onde ficou |
|---|---|---|
| `Controlar a tela / Ativar` | `permission` which=screen | Permissões e privacidade › Permissões |
| `Controlar a tela / Está bloqueado?` | abre janela “Liberar a permissãoCom…” | Permissões e privacidade › Permissões |
| `Brilho da tela / Ativar` | `permission` which=brilho | Permissões e privacidade › Permissões |
| `Instalar atualizações / Ativar` | `permission` which=install | Permissões e privacidade › Permissões |
| `Notificações do tablet / Ativar` | `permission` which=notes | Permissões e privacidade › Permissões |
| `Notificações do tablet / Está bloqueado?` | abre janela “Liberar a permissãoCom…” | Permissões e privacidade › Permissões |
| `Apps em uso / Ativar` | `permission` which=usage | Permissões e privacidade › Permissões |

### NEXUS Evolution
| Controle | O que faz | Onde ficou |
|---|---|---|
| `[data-core=core_approve][data-x=w1]` | `core_approve` id=w1 | Inteligência › NEXUS Evolution |
| `[data-core=core_reject][data-x=w1]` | `core_reject` id=w1 | Inteligência › NEXUS Evolution |
| `[data-core=core_reject][data-x=k1]` | `core_reject` id=k1 | Inteligência › NEXUS Evolution |
| `[data-core=core_routine][data-x=modo trabalho/0]` | `core_routine` name=modo trabalho, on=false | Inteligência › NEXUS Evolution |
| `[data-core=core_routine_delete][data-x=modo trabalho]` | `core_routine_delete` name=modo trabalho | Inteligência › NEXUS Evolution |
| `[data-core=core_learn][data-x=]` | `core_learn` id= | Inteligência › NEXUS Evolution |
| `[data-core=core_export][data-x=]` | `core_export` id= | Inteligência › NEXUS Evolution |

### Capacidades do NEXUS
| Controle | O que faz | Onde ficou |
|---|---|---|
| `summary: Tablet` | abre o grupo | Inteligência › Capacidades do NEXUS |
| `[data-core=permission][data-x=brilho]` | `permission` which=brilho | Inteligência › Capacidades do NEXUS |
| `summary: Som` | abre o grupo | Inteligência › Capacidades do NEXUS |

### Expansão de Capacidades
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#expAsk` | campo de texto ou ação só na tela | Aplicativos e ferramentas › Expansão de Capacidades |
| `#expGo` | `agent_run` text=…, history=, notes=; abre a página chat | Aplicativos e ferramentas › Expansão de Capacidades |
| `[data-exp=testar][data-x=editar_video]` | `open_app` package=com.b | Aplicativos e ferramentas › Expansão de Capacidades |
| `[data-exp=funcionou][data-x=editar_video]` | `sys_item` id=editar_video, op=funcionou | Aplicativos e ferramentas › Expansão de Capacidades |
| `[data-exp=nao_funcionou][data-x=editar_video]` | `sys_item` id=editar_video, op=nao_funcionou | Aplicativos e ferramentas › Expansão de Capacidades |
| `[data-exp=aprovar][data-x=c3]` | `sys_item` id=c3, op=aprovar | Aplicativos e ferramentas › Expansão de Capacidades |
| `[data-exp=adiar][data-x=c3]` | `sys_item` id=c3, op=adiar | Aplicativos e ferramentas › Expansão de Capacidades |
| `[data-exp=rejeitar][data-x=c3]` | `sys_item` id=c3, op=rejeitar | Aplicativos e ferramentas › Expansão de Capacidades |
| `[data-exp=esquecer][data-x=pdf2]` | `sys_item` id=pdf2, op=esquecer | Aplicativos e ferramentas › Expansão de Capacidades |

### Central de consumo
| Controle | O que faz | Onde ficou |
|---|---|---|
| `[data-days=1]` | escolhe o período | Provedores de IA › Central de consumo |
| `[data-days=7]` | escolhe o período | Provedores de IA › Central de consumo |
| `[data-days=30]` | escolhe o período | Provedores de IA › Central de consumo |
| `#useClear` | `usage_clear` | Provedores de IA › Central de consumo |

### Relatório de erros
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#errShow` | `errors` | Sobre › Relatório de erros |
| `#errClear` | `errors_clear` | Sobre › Relatório de erros |

### Inteligências
| Controle | O que faz | Onde ficou |
|---|---|---|
| `Groq / Trocar` | `ai_key` id=groq | Provedores de IA › Inteligências |
| `Groq / Testar` | `ai_test` id=groq | Provedores de IA › Inteligências |
| `Groq / Modelos` | `ai_models` id=groq | Provedores de IA › Inteligências |
| `Groq / Remover` | `ai_remove` id=groq | Provedores de IA › Inteligências |
| `Groq / Desativar` | `ai_on` id=groq, on=false | Provedores de IA › Inteligências |
| `Groq / Tirar preferência` | `ai_first` id=groq | Provedores de IA › Inteligências |
| `Gemini / Adicionar` | `ai_key` id=gemini | Provedores de IA › Inteligências |
| `Mistral / Trocar` | `ai_key` id=mistral | Provedores de IA › Inteligências |
| `Mistral / Testar` | `ai_test` id=mistral | Provedores de IA › Inteligências |
| `Mistral / Modelos` | `ai_models` id=mistral | Provedores de IA › Inteligências |
| `Mistral / Remover` | `ai_remove` id=mistral | Provedores de IA › Inteligências |
| `Mistral / Ativar` | `ai_on` id=mistral, on=true | Provedores de IA › Inteligências |
| `Mistral / Preferir` | `ai_first` id=mistral | Provedores de IA › Inteligências |
| `Ponte do PC / Conectar` | abre a página council | Provedores de IA › Inteligências |
| `Tavily / Adicionar` | `ai_key` id=tavily | Provedores de IA › Inteligências |

### O que as inteligências sabem fazer
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#paidBtn` | `ai_paid` on=true | Provedores de IA › O que as inteligências sabem fazer |

### Velocidade das respostas
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#latBench` | `ai_bench` | Provedores de IA › Velocidade das respostas |
| `#latClear` | `lat_clear` | Provedores de IA › Velocidade das respostas |

### Atualização
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#updInstall` | `update_install` | Sobre › Atualização |
| `#updCheck` | `update_check` | Sobre › Atualização |
| `#updKey` | `update_token` | Sobre › Atualização |

### Voz
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#directRead` | liga ou desliga na própria tela | Voz e áudio › Voz |
| `#wakeBtn` | abre janela “Modo de vozUm comandoT…” | Voz e áudio › Voz |
| `Voz 1 / Ouvir` | `tts_set` id=v1 | Voz e áudio › Voz |
| `Voz 2 / Usar` | `tts_set` id=v2 | Voz e áudio › Voz |
| `Mais vozes / Abrir` | `tts_engine` | Voz e áudio › Voz |

### Sons da conversa
| Controle | O que faz | Onde ficou |
|---|---|---|
| `Sons ao conversar / Desligar` | `sound_set` key=on, value=false | Voz e áudio › Sons da conversa |
| `Volume dos sons` | `sound_set` key=volume, value=35; `sound_try` id=OPEN | Voz e áudio › Sons da conversa |
| `Quantidade de sinais / lista` | `sound_set` key=nivel, value=completo | Voz e áudio › Sons da conversa |
| `summary: Escolher som por som` | abre o grupo | Voz e áudio › Sons da conversa |
| `Microfone ligado / Ouvir` | `sound_try` id=OPEN | Voz e áudio › Sons da conversa |
| `Microfone ligado / Desligar` | `sound_set` key=um, value=OPEN | Voz e áudio › Sons da conversa |
| `Algo falhou / Ouvir` | `sound_try` id=FAIL | Voz e áudio › Sons da conversa |
| `Algo falhou / Ligar` | `sound_set` key=um, value=FAIL | Voz e áudio › Sons da conversa |

### Reconhecimento de voz
| Controle | O que faz | Onde ficou |
|---|---|---|
| `Botão de voz sobre outros apps / Ligar` | `voice_bubble` on=true | Voz e áudio › Reconhecimento de voz |
| `Interromper dizendo “ONI” / Desligar` | `voice_set` key=cut, value=false | Voz e áudio › Reconhecimento de voz |
| `Motor de voz / lista` | `voice_set` key=engine, value=android | Voz e áudio › Reconhecimento de voz |
| `Ativar o Whisper (Groq) / Criar chave` | `ai_key` id=groq | Voz e áudio › Reconhecimento de voz |
| `Usar o Gemini como reserva / Permitir` | `voice_set` key=gemini_ok, value=true | Voz e áudio › Reconhecimento de voz |
| `Conferir antes de enviar / lista` | `voice_set` key=review, value=always | Voz e áudio › Reconhecimento de voz |
| `Pausa para pensar / lista` | `voice_set` key=pause, value=500 | Voz e áudio › Reconhecimento de voz |
| `Encerrar a conversa contínua / lista` | grava `nx-talk-quiet` | Voz e áudio › Reconhecimento de voz |
| `Redução de ruído / lista` | `voice_set` key=noise, value=on | Voz e áudio › Reconhecimento de voz |
| `Microfone / lista` | `voice_set` key=input, value=1 | Voz e áudio › Reconhecimento de voz |
| `Detector do nome “ONI” / Remover` | `wake_remove` | Voz e áudio › Reconhecimento de voz |
| `Parar de escutar o nome sem uso / lista` | grava `nx-wake-idle` | Voz e áudio › Reconhecimento de voz |

### Teste do microfone
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#vTest` | `voice_start` mode=test | Voz e áudio › Teste do microfone |
| `#vBench` | abre janela “Comparar motoresVocê l…” | Voz e áudio › Teste do microfone |

### Meu vocabulário
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#vWord` | campo de texto ou ação só na tela | Voz e áudio › Meu vocabulário |
| `#vAdd` | `voice_word` op=add, word=texto do teste | Voz e áudio › Meu vocabulário |
| `Remover Parverso` | `voice_word` op=remove, word=Parverso | Voz e áudio › Meu vocabulário |
| `Remover Santo Axé` | `voice_word` op=remove, word=Santo Axé | Voz e áudio › Meu vocabulário |
| `“par verso” → Parverso / Esquecer` | `voice_word` op=forget, wrong=par verso | Voz e áudio › Meu vocabulário |
| `Últimos pedidos falados / Não guardar` | `voice_set` key=keep_log, value=false | Voz e áudio › Meu vocabulário |
| `Apagar registros` | `voice_forget` | Voz e áudio › Meu vocabulário |
| `Abre o Parverso. / Corrigir` | abre janela “Corrigir o que eu ouvi…” | Voz e áudio › Meu vocabulário |

### Notificações
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#plopTry` | campo de texto ou ação só na tela | Geral › Notificações |
| `#plopSet` | grava `nx-plop` | Geral › Notificações |

### Desempenho
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#nxFx` | grava `nx-fx` | Desempenho |
| `#motionToggle` | grava `nexus-motion-paused`; escolhe o período | Aparência e interface › Movimento e tema |
| `#nxBench` | troca o visual ou mede, reiniciando a página | Desempenho |
| `#oniraOff` | troca o visual ou mede, reiniciando a página | Aparência e interface › Movimento e tema |

### Sinapses
| Controle | O que faz | Onde ficou |
|---|---|---|
| `[data-c=project]` | grava `nx-colors` | Aparência e interface › Sinapses |
| `[data-c=ai]` | grava `nx-colors` | Aparência e interface › Sinapses |
| `[data-c=auto]` | grava `nx-colors` | Aparência e interface › Sinapses |
| `[data-c=time]` | grava `nx-colors` | Aparência e interface › Sinapses |
| `[data-c=app]` | grava `nx-colors` | Aparência e interface › Sinapses |
| `[data-c=alert]` | grava `nx-colors` | Aparência e interface › Sinapses |
| `[data-c=info]` | grava `nx-colors` | Aparência e interface › Sinapses |
| `#nxColors` | grava `nx-colors` | Aparência e interface › Sinapses |

### Tela e saúde do tablet
| Controle | O que faz | Onde ficou |
|---|---|---|
| `Manter tela ativa enquanto a ONIRA estiver aberta / Desligar` | `awake` on=false | Geral › Tela e saúde do tablet |
| `Por que a tela apagou? / Verificar` | `vigia` | Geral › Tela e saúde do tablet |

### Vitrine
| Controle | O que faz | Onde ficou |
|---|---|---|
| `#vitShow` | grava `onira-vitrine` | Aparência e interface › Vitrine |
| `Tirar Canal um` | `shelf_channel` remove=UC1 | Aparência e interface › Vitrine |
| `#vitAdd` | campo de texto ou ação só na tela | Aparência e interface › Vitrine |
| `Adicionar canal` | `shelf_channel` add=teste de campo | Aparência e interface › Vitrine |

### Mais
| Controle | O que faz | Onde ficou |
|---|---|---|
| `[data-open=council]` | abre a página council | Dispositivos e conexões › Computador |
| `[data-open=memory]` | abre a página memory | Geral › Memória e backup |
| `[data-open=chats]` | abre a página chats | Produtividade › Notas e relatórios |
| `[data-open=reports]` | abre a página reports | Produtividade › Notas e relatórios |
| `#resetOrbit` | campo de texto ou ação só na tela | Aparência e interface › Movimento e tema |
