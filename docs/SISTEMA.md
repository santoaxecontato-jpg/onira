# A ONIRA conhece a si mesma e ao tablet (29/12/2026)

Especialidade do Core, sem IA: `core/Sistema.java` (regras), `SystemLink.java` (leituras do Android), `Recorder.java` (gravação da tela), `onira-sistema.js` (catálogo de ajustes e Expansão de Capacidades).

## Ajustes próprios
`onira-sistema.js` tem a lista única: id, nome, outros nomes, opções, como ler e como mudar. Mudar usa a função do próprio botão, pede o sim e lê de novo. **Ajuste novo entra nessa lista**; `qa/ui-smoke.mjs` reprova se uma chave guardada não estiver nela nem em `not`. Cada ajuste diz a categoria, onde fica e para que serve; "onde fica…" e "me leve até…" mostram o lugar sem mudar nada (`ajuste_abrir`). Organização da página: `docs/noite/CONFIGURACOES.md`.

## Diagnóstico e segurança
Só causas com número: memória, calor, espaço, economia de bateria, internet, demora das IAs e o consumo da própria ONIRA. Sinais de segurança: aplicativos de fora da Play Store, outros serviços que enxergam a tela, depuração USB, idade da correção do Android. Nada é removido. Aviso sem pedir só para espaço abaixo de 4% ou 600 MB, e calor de 46 graus.

## Arquivos
Listar, buscar, ler, criar, mover, renomear, copiar sem substituir, maiores, repetidos (conteúdo comparado), lixeira com confirmação.

## Atalhos
A ONIRA só cria, lista e desliga atalhos dela. O Android não deixa um aplicativo remover atalho de outro, nem tirar da tela inicial um ícone fixado: ele é desativado e a pessoa arrasta para Remover. Até a 12.0.187 não havia nenhuma função de atalho no código; o que apareceu como "atalho criado" não foi feito por esta parte. Cada atalho tem uma marca secreta; outro aplicativo não consegue mandar pedidos por ele.

## Gravar a tela
Mecanismo do Android, sem aplicativo novo e sem som. O Android pergunta a cada gravação, isso não se contorna. Telas protegidas (bancos) saem pretas. Vai para Filmes, ONIRA; para sozinha em 30 minutos.

## Descoberta de ferramentas (Capability Discovery)
Ordem fixa em `Sistema.discover`: função própria → recurso do Android → aplicativo já instalado → aplicativo novo gratuito. Busca paga ou no PC nunca é automática.
- A IA só sugere pacotes; cada um é conferido na página oficial da Play Store (existe, preço zero, anúncios, compras, nota, desenvolvedor). Sem preço na página, não é tratado como gratuito.
- Compatibilidade e dados coletados: quem confirma é a loja, ao abrir. Consumo de bateria não é avaliado antes de instalar.
- Privacidade: lida da página pública "Segurança dos dados" da loja (o que o desenvolvedor declara: compartilha, coleta, criptografa, deixa excluir) e pesa na escolha. Sem leitura: "não consegui conferir". A leitura ainda não foi testada contra a página real, só com páginas de exemplo.

## Avaliar aplicativo instalado (`avaliar_app`)
Permissões sensíveis liberadas, origem, versão, datas, nível do Android, tamanho do instalador, sinais de segundo plano. Tempo na tela só com "Acesso ao uso" (permissão já existente). Bateria por aplicativo: o Android não entrega a um aplicativo comum. Banco e gerenciador de senha não são avaliados.
- Desde 01/01/2027, a FOM instala pela Play Store depois de um sim que traz o nome do aplicativo (docs/APLICATIVOS.md). Instalado não é "funciona": só vira habilidade depois do teste confirmado por ela.
- Recusado não é sugerido de novo. Estados em Ajustes, Expansão de Capacidades.
- Maneira nova: uma linha em `WAYS`, mais um caso em `qa/core/.../SistemaTest.java`.

## Coordenação entre conversas
Quadro único no ramo `coordenacao`, arquivo `QUADRO.md`.

## Comando WhatsApp (pedido do Lucca, 30/12/2026)
`core/Zap.java` decide, sem IA; `ZapLink.java` age no tablet; a base fica em `resources/onira/whatsapp/base.txt` ou, mais nova, em `whatsapp/base.txt` do ramo `painel`.
- Liga e desliga por voz: "comando WhatsApp", "parar comando WhatsApp", "comando WhatsApp resumo". Precisa do Acesso às notificações.
- Lê só as notificações do WhatsApp que chegam ao tablet e responde pelo botão Responder da própria notificação. Não abre conversas nem toca na tela.
- Só conversa individual, só quando o cliente escreveu por último, espera 45 segundos para o Lucca assumir, no máximo uma resposta por conversa a cada 3 minutos e 30 por hora.
- Base primeiro; o que ela não tem vai ao Claude no PC (plano do Lucca, sem custo de API), só com o texto da mensagem. Resposta do Claude é guardada e reaproveitada, sem nome nem número.
- Reclamação, pagamento, pedido feito, contrato, lista de orçamento, áudio, foto e "é robô?" nunca são respondidos: viram aviso para o Lucca.
- Contato novo é salvo como "Nome - Etiqueta" só com nome dito pela pessoa e permissão de Contatos. Etiquetas do WhatsApp continuam com a tarefa noturna.
- Teste: `qa/core/.../ZapTest.java`. O botão Responder da notificação só se confirma no tablet.

## Ações agendadas, contas e rotinas explicadas (30/12/2026)
Tudo sem IA. `core/Repeat.java` (quando repete), `core/Missed.java` (o que fazer com cada horário), `core/Agendadas.java` (voz), `core/Conta.java` (contas e datas), `Routines.describe` (rotinas). `Sched.java` só fala com o Android.
- **Nenhum horário some calado.** Cada horário roda uma vez ou vira aviso com motivo e "Fazer agora". Motivos: tablet desligado, ONIRA ocupada (6 tentativas em 10 minutos), Android não chamou, interrompida no meio. Vários dias perdidos dão um aviso só. Nada perdido roda sozinho depois.
- O Android pode atrasar um alarme em até uma hora para poupar bateria. Dentro disso a ação roda; acima, vira aviso. Se o tablet foi ligado depois do horário, é perda, mesmo por um minuto.
- **Repetição guardada**: `once`, `daily`, `weekdays` (como antes), `week:1,4` (1 = segunda) e `month:5,20`. Mês sem o dia usa o último dia. O que não é entendido é perguntado, nunca vira "todo dia". Voltar para uma versão até a 12.0.218 faz as novas `week:` e `month:` tocarem todo dia: pausar antes.
- "Toda noite às 8h" é 20h. Compromisso repetido na Agenda não existe: a ONIRA avisa em vez de criar um só.
- **Por voz**: "quais são minhas ações agendadas", "pause/retome/cancele a ação agendada das 7h", "por que não rodou a ação das 7h". Na dúvida pergunta "Qual delas?" e aceita o número por 2 minutos. Cancelar pede o sim; pedido vindo de IA pede sempre.
- "O que faz a rotina X" lista os passos e o que falharia agora; "ensaie a rotina X" também confere as condições e não executa nada.
- **Contas**: porcentagem, desconto, soma, subtração, vezes, dividido, metade, dobro, dias entre datas. Misturar soma com multiplicação falada é ambíguo e vai para a IA. Indicadores de empresa continuam no Business.
- **Relatório do dia**: "nenhum aviso" só é dito quando a pasta `novidades/` do ramo `painel` foi lida. Pasta que não existe ou não abriu é dita assim. Painel que não chegou não apaga mais o último bom.
- Testes: `qa/core/run.sh` (`AgendaTest` e `SchedTest`, este com o `Sched.java` real sobre um Android simulado). Alarme, reinício e botão da notificação de verdade só se confirmam no tablet.

## Nativo primeiro e sem internet (31/12/2026)
**Caminho real de um pedido** (digitado, falado na tela, falado no botão flutuante ou agendado), até a decisão de chamar IA de fora:
1. Entrada: `MainActivity` (`agent_run`, digitado e voz da tela), `VoiceChat` (botão flutuante; com "fale com o Claude" ligado vai como `claude+`), `Sched` (ações agendadas). Todos chamam `AgentEngine.run` → `work`.
2. `AgentEngine.work`: anexo primeiro (`Anexos`), depois Comando WhatsApp (`ZapLink.voice`), depois o núcleo (`CoreDevice.handle` → `Core.handle`). No chat do Claude o núcleo só faz ordens simples do tablet; conversa é do Claude.
3. `Core.handle`: desfazer; apagar/ligar comando; "o que faz o comando X"; `Interpreter.read`; pergunta de volta; ensinar comando; execução com recibo.
4. `Interpreter.read`, nesta ordem: ensinar comando → **comando programado e rotina** → conversa própria → "de novo"/"mais um pouco" → **especialidades** (Sistema, Agendadas, Guia do Android, Velocidade, Finanças, Fontes, Volumes, Comandos, **Anotações**, Empresas) → **contas, medidas e datas** → capacidades → agendar → **ferramentas nativas e combinações** ("abaixe o brilho e abra o YouTube") → segunda leitura com palavras ouvidas errado → **outros jeitos de dizer** (`Interpreter.SAME`) → **habilidade aprendida** (`Evolution.use`) → **procedimento validado** (`Evolution.steps`) → manual dela (`Manual`). Só o que passou por tudo isso vai à IA.
5. Sem internet (`rede` = 0 e sem ponte do PC pareada): `Core.offline` responde na hora o que falta, sem esperar provedor. Parte nativa de um pedido misto é feita e o resto é dito como "precisa de internet". Ferramenta marcada com `internet` não é tentada (`Runner.step`).

**Medida** (`qa/core/nativa`, JVM, núcleo completo com todas as especialidades e o mesmo critério de `CoreDevice.handle`; `qa/core/run.sh` roda e reprova):
| | Antes (código de 1e11bb1) | Depois |
|---|---|---|
| `frases.tsv`: 144 nativas que foram à IA sem precisar | 20 | 0 |
| ferramenta nativa errada | 3 | 0 |
| 25 que precisam de IA, tomadas | 1 ("não abra esse aplicativo agora" ia para o manual) | 0 |
| Sem internet: nativas que responderam | 121 de 144 | 144 de 144 |
| Sem internet: das 25 de IA, avisaram na hora | 1 | 25 (pior tempo 50 ms, JVM) |
| `reserva.tsv` (53, escrita depois das correções): à IA sem precisar / erradas | 7 / 1 | 3 / 1 na primeira leitura; 0 / 0 depois |
- Defeitos que são de outras frentes ficam marcados com `!` no conjunto e contam à parte (6): ver "Achados" abaixo.
- Corrigido no núcleo: anotações lidas sem IA; brilho automático pela própria ferramenta (o guia pedia controle de tela); "inicia o Waze"; "abre o iutube" quando o nome errado não está instalado; "quais aplicativos eu tenho instalados"; "minha agenda da semana"; volume do alarme e das notificações sem verbo; "tá escura demais"; "bota o YouTube Music"; desconto com "de desconto"; "soma 120 mais 85"; "um metro e meio"; "quanto gastei…" não é mais lido como consumo da ONIRA (`Abilities`); frase negativa não vai ao manual; outros jeitos (`Interpreter.SAME`): "quanto entrou hoje", "contas que vencem", "me leva até…", "rotação automática", "o tablet está lento", "quanto a empresa vendeu", "prioridades das empresas", "silencia as notificações".
- Frase nova em `SAME` só entra com caso em `qa/core/nativa/frases.tsv`; ela só é tentada quando nada entendeu e só vale se a frase reescrita for lida inteira.

## Anotações sem IA
`core/Anotacoes.java`: "o que eu anotei", "minhas anotações", "o que eu anotei sobre velas", "qual a senha do cadeado que eu guardei". A lista vem da tela a cada pedido (`Core.notes`), fica só na memória e não vai para IA (`Runner` a trata como dado pessoal). Enquanto a lista não chega, nada muda: o pedido segue como antes.

## Procedimentos aprendidos
Quando uma IA resolve um pedido usando só ferramentas nativas e todas dão certo, `Core.learnProcedure` guarda os passos para **aquela mesma frase** (`Evolution.procedure`). Estado `experimental`: no primeiro uso a ONIRA diz o que vai fazer e pergunta "É isso?"; com o sim vira `disponivel` e passa a rodar sem IA; com o não fica `desativada` e não é aprendida de novo. Nunca entram: passo que falhou, risco acima de 1, confirmação, internet, controle de tela, IA, agenda, anotação, instalar, frase pessoal ou que depende da conversa ("isso", "de novo"). Regra nativa sempre vence. Teste: `ProcedimentoTest` ("registrar uma habilidade aprendida").

## Auditoria das funções de 29 a 31/12
| Função | A ONIRA sabe (saber.tsv) | Como aciona | Permissão | Sem internet | PC | Custo/cota | Teste |
|---|---|---|---|---|---|---|---|
| Comandos programados, Abrir loja | criar_comando, mudar_comando, abrir_loja | "crie o comando…", o nome | notificações (Spotify), agenda | sim; notícias do mundo usam a última cópia | não | grátis | ComandosTest, NativaTest |
| Tarefas recomendadas | tarefas_recomendadas (nova) | "tarefas recomendadas", "marque a tarefa 2 como feita" | agenda, notificações | sim | não | grátis | ComandosTest |
| Finanças | financas, lancar_venda, lancar_gasto, quem_deve, das, pix, extrato | "gastei 50 no mercado", "quanto eu gastei" | arquivos cifrados | sim | não | grátis | qa/fin (ContaFinTest), NativaTest |
| Open Finance e Google só leitura | open_finance, contas_google | "atualiza o extrato do banco" (pede sim) | chave da pessoa | não, e não avisa antes de tentar (achado) | não | conforme o provedor | só TogetherTest (registro); leitura real do banco não testada aqui |
| Anexos | anexos, ler_pdf | botão de anexo | arquivos | sim | não | grátis | AnexoTest |
| Manual próprio | 73 assuntos | perguntas sobre ela | nenhuma | sim | não | grátis | ManualTest |
| Volumes separados | volumes (nova) | "volume do alarme em 50", "silencia as notificações" | Não perturbe pode bloquear | sim | não | grátis | NativaTest; agora a IA de fora também pode chamar (`CoreDevice.GUIDE`) |
| Inteligência própria (conversa, contas, medidas) | nucleo, contas_rapidas (nova) | frase inteira | nenhuma | sim | não | grátis | ConversaTest, NativaTest |
| Guia do Android | guia_android (nova) | "onde fica…", "me leva até…" | controle de tela só para mudar | sim | não | grátis | GuiaTest |
| Cloudflare Workers AI | cloudflare (mais jeitos de perguntar o custo) | Ajustes, Provedores | chave e Account ID | não | não | cota grátis diária com trava | NuvemTest |
| Velocidade antes e depois | velocidade (nova) | "você ficou mais rápida" | nenhuma | sim | não | grátis | VelocidadeTest |
| Anotações lidas | anotacoes (atualizada) | "o que eu anotei sobre…" | nenhuma | sim | não | grátis | NativaTest |
| Procedimentos aprendidos | evolution (atualizada) | sozinho, com o sim no primeiro uso | nenhuma | sim | não | grátis | ProcedimentoTest |
- `CoreDevice.probe("tem:")` não via as ferramentas das especialidades: Finanças, Empresas, Comandos, volumes e anotações sumiam de "o que você sabe fazer" e da contagem do manual. Corrigido.
- De propósito, a IA de fora não chama Finanças, Fontes e Empresas: dinheiro e dado de empresa não voltam para modelo. `Fin.GUIDE` existe mas não é usado em lugar nenhum (decidir: apagar ou documentar).

## Modo só base (31/12/2026)
Para testar o que a ONIRA sabe sozinha.
- Ligar para um pedido: "dentro da sua base de dados", "só com o que você sabe", "sem outras IAs", "sem IA", "sem internet", "sem consultar", na mesma frase do pedido. "Teste seu conhecimento" sozinho vale para a próxima pergunta.
- Ligar por 30 minutos: "ligue o modo só base" ou "a partir de agora, sem outras IAs". Desligar: "desligue o modo só base" ou "volte ao modo normal".
- Nesse modo ela responde só com ferramentas próprias, Manual, Academia, Business, Finanças, Ações, memória local e procedimentos aprendidos, e diz de que parte veio. Sem saber, diz "Isso eu não sei responder só com a minha base", aponta o assunto mais próximo e anota a lacuna no Core Evolution. Opinião só roda ferramenta de risco zero; "consegue fazer isso?" não executa.
- A trava fica na saída (core/SoBase): AiRouter, Fallback, Pesquisa, Http, EnlaceRede, Net, ClaudeMode, BridgeClient e as ferramentas externas do AgentTools. Saída nova precisa chamar `SoBase.exigir`; o SoBaseSaidasTest cobra isso.
- A trava vale para o aplicativo inteiro durante o pedido: rede de fundo também espera esses segundos. A transcrição da voz é entrada, não resposta, e continua como antes entre um pedido e outro.
- Ações agendadas só entram no modo quando o próprio texto delas pede.
