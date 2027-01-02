# Voz do NEXUS (regras e números de 29/12/2026)

## Caminho da fala
`Ear` grava ou escuta → `Stt` transcreve → `VoiceLogic.fix` corrige → `nexus-voice.js` confere ou envia → `AgentEngine` age.
Ficam separados: áudio (só memória), texto como foi ouvido, texto corrigido, dúvidas da escuta, pedido executado.

- **Sessão numerada.** Cada escuta tem um número. Evento de número antigo é descartado. Prévia (`voice_partial`) é trocada inteira, nunca somada.
- **Ordem.** Trechos se juntam pela hora da gravação (`VoiceLogic.join`), não pela ordem de chegada. Dentro do trecho valem as marcas de tempo do Whisper.
- **Fim da fala.** `Vad` (energia na faixa da voz, piso de ruído adaptativo) e `Turn`: 0,85 s no comando, 1,15 s na conversa, mais a pausa escolhida. Frase incompleta ("quero falar sobre o…") espera até 2,6 s. Fala que volta durante a transcrição entra como o próximo trecho.
- **Ditado.** Até 10 minutos, trechos de 11 a 27 s cortados em silêncio, sempre com revisão antes do envio.

## A conversa, do microfone à resposta
`onira-talk.js` é o único controlador: IDLE, WAKE_WORD, LISTENING, RECORDING, TRANSCRIBING, SUBMITTING, THINKING, RESPONDING, SPEAKING, INTERRUPTED, CANCELLED, ERROR, SESSION_ENDED, com a tabela do que pode vir depois de cada um. Tela, botões e animação só leem (`NXtalk.state`, `body[data-talk]`, evento `nx:talk`).

- **Defeito de 29/12/2026 (fala reconhecida e não enviada).** O reconhecedor do Android pode mostrar a frase nas prévias e terminar com erro, com texto final vazio ou sem final nenhum. `Ear.listen` só entregava o texto final e descartava a prévia; com um toque para concluir, virava cancelamento. O Ditar escapava porque a prévia já estava no campo. Agora `take()` entrega a prévia nesses casos, e `VoiceLogic.fuller` a usa quando o final traz só um pedaço.
- **Outras perdas corrigidas:** nome ouvido pelo detector e mal escrito pela transcrição descartava o pedido; uma falha passageira encerrava a conversa contínua; autorização falada não reabria o microfone; pedido feito com outro em andamento sumia; frase parecida com a última resposta era tomada por eco a qualquer momento (agora só enquanto fala ou até 5 s depois).
- **Uma entrada:** toda origem passa por `submitDirect` → `agent_run` → `AgentEngine.run`; o botão flutuante e as rotinas chamam o mesmo `AgentEngine.run`.
- **Exatamente uma vez:** o Android devolve `agent_ack`. Sem recibo em 2,5 s, a tela repete com o mesmo número (o Android não executa duas vezes); depois de 3 tentativas o texto volta para o campo. `agent_sync` recupera resposta perdida.
- **Escuta numerada pela tela:** `voice_start` leva `turn`; o que chega com outro número é recusado (`NXtalk.stale`).
- **Botões:** quadrado durante a gravação descarta; durante trabalho ou fala interrompe. Microfone durante a fala da pessoa conclui e envia. "Encerrar conversa" desliga tudo. Ao parar, a ONIRA não diz que desfez o que já fez.
- **Conversa contínua** termina por silêncio (1 minuto, ajustável), pedido, botão, falta de permissão ou quatro falhas seguidas. É alternada: não escuta enquanto fala.
- **Diagnóstico:** cada escuta deixa uma linha em Ajustes, Relatório de erros, com motor, tempo, número de prévias e motivo do fim. Nunca o que foi dito.
- **Testes:** `node qa/voz/conversa.mjs` (os 28 itens do protocolo, com Android simulado) e `AgentDeviceTest`, que no Android emulado fala com o ouvinte real no lugar do serviço de fala e erra de 7 maneiras.

## Motores
| Ordem | Motor | Quando |
|---|---|---|
| 1 | Whisper Large V3 Turbo na Groq | internet e chave; confiança abaixo de 52% pede uma segunda leitura ao Large V3 |
| 2 | Gemini | só se o Lucca permitir, porque o Google pode usar o áudio |
| 3 | Android | sem chave, sem limite ou por escolha. Até 5 leituras, confiança, dica de nomes; usa o serviço com internet, não o reconhecedor local |
| 4 | Vosk pequeno | último recurso sem internet, se o detector estiver instalado |

Contrato de um motor novo: recebe som 16 kHz e a dica; devolve `Stt.Heard` (texto, confiança de 0 a 1 ou -1, tempo, se é ruído); lança `Stt.Limit` com a espera quando o limite acabar. Entra em `Ear.hear` e em `Ear.compare`. Nunca dois serviços ao mesmo tempo com o mesmo áudio.

## Laboratório (qa/voz)
70 frases de pessoas reais (FLEURS, CC BY 4.0) e as 50 frases do NEXUS com 3 vozes sintéticas (Piper). Modelos rodados no servidor de teste; a Groq usa o mesmo Whisper.

| Motor | Erro, vozes reais | Erro, frases do NEXUS | Nomes certos |
|---|---|---|---|
| Whisper Turbo + dica | 3,7% (30 frases) | 9,6% | 91% |
| Whisper Turbo sem dica, só corretor | não medido | 11,1% | 76% (52% sem corretor) |
| Whisper Large V3 + dica | 4,6% (10 frases) | 4,8% (25 frases) | 100% |
| Faster-Whisper small + dica | 6,6% | 12,8% | 93% |
| Faster-Whisper base + dica | 12,2% | 26,9% | 64% |
| Vosk pequeno | 22,2% | 38,0% | 18% |

- Ordem das palavras: 97,7% a 100% em todos. O corretor consertou frases e não piorou nenhuma.
- Fim da fala: nenhuma das 70 frases reais foi cortada. Só as 3 frases com pausa de 1,4 s ou mais fecham antes, e a continuação entra como trecho seguinte. Por isso o Silero VAD, que exigiria uma biblioteca de vários MB, não entrou.
- Detector do nome "ONI" (`qa/voz/nome.py`, 3 vozes sintéticas para as chamadas, 70 frases de pessoas reais e 48 sintéticas com palavras parecidas): "ONI" não está no vocabulário do Vosk pequeno, que escreve "omni" ou "home". Com o pedido na mesma frase, 58 de 60 ouvidas; o nome sozinho, só 5 de 36; 3 alarmes falsos em 118, barrados depois porque a transcrição também precisa conter o nome. Whisper com a dica "ONI" acertou o nome em todas as frases com pedido testadas.
- Detector antigo, "Nexus": 45 de 48 chamadas ouvidas, 0 alarme falso em 120 frases. Sem as palavras de apoio de `Wake.REST` eram 84.
- Faster-Whisper no PC: com 2 núcleos o modelo small levou 6 s por frase curta; o PC é um i5-6200U de 2 núcleos. Não serve para conversa e não foi instalado. whisper.cpp no tablet teria o mesmo problema.
- Android: não dá para medir fora do tablet. Usar Ajustes › Comparar motores com a minha voz.

## Correção
Ordem: repetição involuntária → correções validadas → trocas conhecidas (`USUAL`) → nomes por som → pontuação. Sem internet, em milissegundos.
1. Número, valor, data, dia, senha, "sim" e "não" nunca mudam. Se a lista de números mudar, a correção inteira é desfeita.
2. Palavra comum não é trocada sozinha. Nome de pessoa (Cláudio) não vira marca.
3. Parecido, mas não o bastante, vira dúvida, não troca.
4. Raciocínio de contexto: as dúvidas e as outras leituras vão junto do pedido para a mesma IA que já ia responder. Não há chamada extra, e nunca Opus.
5. Pedido sensível com escuta incerta pergunta antes (`VoiceLogic.doubtful`).

## Vocabulário
Base em `VoiceLogic.BASE`; palavras e correções do Lucca em `Vocab`, no tablet. Só aprende com um sim. Palavra comum só se aprende com a vizinha. A dica enviada tem até 420 letras, com as palavras dele primeiro.

## Microfone
Origem `VOICE_RECOGNITION`, 16 kHz. No máximo um filtro de ruído, e só em ambiente barulhento. Ganho aplicado uma vez, antes do envio. Durante a fala o microfone só abre para o detector do nome (ONI INTERRUPT, abaixo). Música pausa durante a escuta.

## Privacidade e custo
- Só escuta com o NEXUS na tela. Escuta do nome é local e para após o tempo sem uso escolhido.
- Áudio nunca vai para o disco. A última gravação fica 2 minutos na memória para "Tentar de novo".
- Registro só de texto, 30 pedidos, com botão de apagar e de não guardar.
- Groq grátis: 100 pedidos e 2 h de áudio por dia em cada modelo. Acabou, volta para o Android. Nada pago.

## Obrigatório antes de publicar mudança de voz
`qa/jvm` (corretor, fim da fala, junção), `qa/router/run.sh` (serviços simulados), `qa/ui-smoke.mjs`, Android emulado. Trocar motor, dica ou detector exige rodar `qa/voz` e não piorar a tabela acima.

## Botão flutuante (29/12/2026)
`VoiceChat` é um serviço de microfone em primeiro plano. O Android só deixa usar o microfone fora do app se esse serviço foi aberto com o NEXUS na tela; por isso ele abre junto com o NEXUS e espera parado. O botão (camada do Controle de tela) liga a conversa: escuta, responde em voz, escuta de novo. Toque sem fala ou três silêncios seguidos desligam. Some quando o NEXUS está na tela.

## Toque no microfone (igual ao modo de voz do app do Claude)
Com fala em andamento, o toque encerra e envia. Sem fala, encerra a conversa (`voice_cancel`). Cada escuta deixa uma linha de números em Ajustes, Relatório de erros: ruído, voz, pico, quando começou a ouvir e por que terminou.

## Início da gravação e troca de escuta (29/12/2026)
- Muitos aparelhos entregam silêncio digital, e às vezes uma rampa, antes do som real. O `Vad` ignora esse trecho e acerta o piso rápido nos 2 primeiros segundos. Antes, 0,1 s de zeros fazia o ruído da sala valer como fala por 6 a 12 s. Teste em `qa/jvm`.
- O microfone é um só para o app inteiro (`Ear.busy`): tela e botão flutuante têm cada um o seu `Ear`. A espera não pode depender de variável que `stop()` apaga, porque a tela sempre manda parar antes de começar.
- Detector do nome cede com `voice_stop` calado (`quiet`): o aviso de "desligado" chegava por cima do pedido novo e encerrava o ditado.
- Fonte VOICE_RECOGNITION muda em 1,5 s: tenta uma vez a fonte MIC antes de avisar.

## Uma boca, um ouvido (29/12/2026, V-02)
`Mouth` é a única fala do aplicativo e `Ear.get` a única escuta. A tela e o botão flutuante só dizem para onde vão as palavras (`Ear.to`) e de quem é a fala (`Mouth.Owner`). `VoiceChat` não tem ouvido, voz nem cérebro próprios.

## Sons da conversa
- Onze sinais feitos por cálculo em `qa/som/gerar.py` (nenhuma gravação de terceiros), 88 KB no total, em `res/raw`. `Sons` usa um `SoundPool` carregado uma vez. Sem internet e sem IA.
- Quem toca é o lugar onde a coisa acontece: `Ear` (abriu, terminou, cancelou, falhou, nome), `Mouth` (vai falar, interrompida), o recibo de `AgentEngine.run` (encaminhado). Nunca o clique.
- `core/Cues` decide: dois juntos, só o mais importante; depois do nome não toca "microfone ligado"; voltar a ouvir é mais baixo; depois de silêncio, nada.
- Enquanto um som sai (`Sons.deafUntil`), o ouvido troca o que chega por silêncio: não vira fala nem vai para a transcrição. No reconhecedor do Android isso não é possível, porque quem grava é ele.
- Se a pessoa emenda o pedido no nome, o sinal do nome não toca por cima.

## ONI INTERRUPT
- Enquanto a ONIRA fala, `Ear.guard` abre o microfone na origem de chamada, com o cancelamento de eco do tablet, só para o detector local. Nada sai do aparelho e nada é gravado. Depende do detector do nome instalado; dá para desligar em Ajustes.
- Contra a própria voz: a frase que está saindo (`Mouth.saying`, palavra por palavra) não pode ter nada parecido com o nome, e o som precisa passar do eco habitual (`VoiceLogic.Over`).
- Ouviu: a fala para, a fila é descartada, o pedido em andamento é cancelado, toca o sinal e o microfone reabre. O contexto fica.
- Sem detector, ou se o tablet não separar o eco: toque no microfone ou no botão flutuante.
- Laboratório (`qa/voz/interrompe.py`, ramo voz-oni, vozes sintéticas, eco com sala simulada, 16 chamadas de cada tipo): só "ONI" por cima da fala, 0 de 16. "ONI, para" ou "ONI, espera", 9 de 16 com a voz 12 dB acima do eco, 7 de 16 com 6 dB, 1 de 16 empatada. Nenhum alarme falso em 48 frases da própria ONIRA. Mais apelidos na lista quase não ajudam e trazem alarme falso.
- Conclusão: o detector pequeno não conhece "ONI" dito sozinho. Caminho a testar: um modelo da voz do Lucca, gravado por ele no tablet (3 a 5 vezes "ONI") e comparado ali mesmo, sem internet. Até lá, "ONI, para" ou um toque.
- Falta medir no VAIO TL10. Cada interrupção deixa uma linha em Ajustes, Relatório de erros.

## Botão flutuante
Símbolo da ONIRA (`ic_oni_mark`, vetor), anel colorido e sinal escrito: aguardando, abrindo, escutando, processando, falando, erro. "Escutando" só aparece com o microfone aberto de verdade. Falha toca, muda a cor e escreve o motivo. Se o Android entregar silêncio fora da ONIRA, ela pede para abrir uma vez e refaz o serviço (`VoiceChat.renew`).

## O nome FOM (31/12/2026)
Desde 31/12/2026 a assistente se chama FOM e a empresa e a interface, OFOM. "ONI" não acorda mais a escuta, mas continua aceito quando vem escrito ou transcrito.
- Laboratório `qa/voz/nome_fom.py` (ramo `lab-fom`): 144 chamadas de 3 vozes sintéticas, 70 frases de pessoas reais e 48 sintéticas com palavras parecidas. "Fom" ou "Ofom" com o pedido, "Ei, Fom" e "Ok, Ofom": 119 de 120. O nome sozinho: 6 de 24. Falsos: 4 de 118, todos "estou com fome".
- Trava: com o detector acordado, uma frase com "com fome", "de fome" e parecidas, sem o nome, é descartada (`HUNGRY`, no index.html).
- Só "fon" no detector dá 0 falso, mas ouve 101 de 144.
- Vozes sintéticas: falta medir com a voz do Lucca no VAIO. O FOM INTERRUPT (nome por cima da fala) não foi medido de novo.
- A voz do Android soletraria as siglas: `Mouth.voiced` entrega "Fom" e "Ofom".

## Som de abertura
`som_inicio.wav`, 2,4 s, calculado em `qa/som/gerar.py`: dois toques e um acorde suspenso que descansa (tensão e alívio). `Sons.welcome` toca uma vez quando a tela é criada; voltar para ela, girar ou a página ser refeita não toca. Calado com música ou ligação, cede para qualquer sinal da conversa e tem botão em Ajustes, Sons da conversa.

## Nome sozinho (02/01/2027)
"FOM" dito sozinho falhava: o detector só ouvia bem o nome seguido de um pedido. Laboratório com vozes sintéticas, não com a voz do Lucca nem no VAIO:

| Forma | Nome sozinho ouvido | Falso com palavra curta parecida |
|---|---|---|
| Antes | cerca de 1 em 4 | quase nenhum |
| Vocabulário pequeno | 57 de 90 | 4 de 240 |
| Cinco exemplos da própria voz, fator 1,15 | 337 de 360 | 184 de 2160 |

- Ficou: exemplos da voz quando existem (fator 1,12, mais rígido que o medido), vocabulário pequeno quando não existem.
- Ajustes, Voz, "Ensinar o nome com a sua voz": cinco vezes. Guarda só números do formato do som, nunca a gravação. "Esquecer" apaga.
- Para de escutar após 2 horas sem uso (antes, 30 minutos); ajustável.
