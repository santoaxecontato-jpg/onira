# ONIRA Neural UI: como funciona e o que se aprendeu
`onira-brand.js` vetores e fontes do kit · `onira-scene.js` cena única em WebGL · `onira-ui.js` tokens, estado escrito, lista · `VoiceEnvelope.java` volume da voz.

## Do planeta para cá
Mantido: uma tela WebGL, tudo enviado uma vez, ângulos em alta precisão, ritmo em divisores de 60 Hz, resolução adaptativa, custo zero fora da tela inicial, recuperação da placa de vídeo, medição.
Novo:
- **Sem multisampling na tela inteira.** Triplicava o custo. O símbolo é desenhado maior numa tela própria e reduzido (`stage`, `body`, `FS_BLIT`); as bordas do vetor ganham uma franja de 0,24 unidade.
- **Fundo em 256×160**, ampliado com granulação de meio nível para não criar faixas. O ciclo tem 96 s e só usa voltas inteiras, então não há emenda.
- **Rede montada uma vez** com grade espacial. O modo econômico desenha parte dela, já embaralhada, para continuar parecendo inteira.
- **Repouso:** `aside` leva as sinapses para os lados e respeita a área de proteção do símbolo. `surface()` repete a mesma conta para o toque; mude as duas juntas.
- **Enquadramento:** `free()` mede barra, comando, cards e lista e escolhe o maior retângulo livre.

## Regras
- Espectro só na pupila (a estrela). Brilho interno é Ember. Estado importante assume a cor e depois devolve. Exceção pedida pelo Lucca: pensando ou executando, a estrela oscila entre verde e azul.
- Todo estado tem texto e sinal em `#oniState`.
- Losango com aro é tocável. Ponto redondo é ambiente. Não misture.
- Impulso forte só em relação confirmada pelos dados.
- Sem anel de voz, por decisão do Lucca em 29/12/2026. Com o chat de voz ligado o símbolo brilha como o planeta brilhava: 62% da luz ouvindo, 100% falando, mais o volume real. Sem dado de áudio, só respira. Não simule ritmo.
- A assinatura do kit nunca gira, brilha ou muda de cor. Só o Neural Core se move.

## Testes
`node qa/onira/smoke.mjs`, `node qa/ui-smoke.mjs`, `node qa/perf.mjs app/src/main/assets versao "" --limites`, `qa/onira/EnvelopeTest.java`.

## Lição de 29/12/2026
Movimento de enquadramento anda por tempo real, nunca por quadro. Por quadro, em aparelho lento, o alvo do toque ainda estava em movimento e o toque errava. Ensaio: `taskset -c 0 node qa/ui-smoke.mjs`.

## Nitidez (29/12/2026, tarde)
O símbolo aparecia pixelado porque a tela toda dividia uma resolução e um engasgo na abertura a rebaixava para sempre.
- **Onde gastar:** símbolo (desenhado em até 2 vezes o tamanho), fios (fitas com borda suave, uma tira compartilhada por instanciamento) e nomes (textura em dobro). O que cai primeiro é a quantidade de rede ambiente; a resolução é a última (`LEVELS`).
- **Desenho guardado:** parado, o símbolo se move menos de um décimo de ponto por quadro. Ele é redesenhado 9 a 16 vezes por segundo; com toque, piscada ou voz, em todo quadro. Antes de colar a cópia, defina a mistura de cores, senão ela soma com o fundo e estoura.
- **Adaptação:** decide pela mediana, não pela média, e sempre pode voltar a subir; a espera dobra a cada queda (30 s até 10 min).
- **Medido no simulador, modo automático:** 12,5 ms por quadro contra 13,5 antes, com imagem 33% maior. No VAIO ainda não foi medido.

## Fundo e abertura (29/12/2026, 14h)
A pedido do Lucca, o fundo voltou a ser o céu do universo NEXUS: o mesmo degradê de `#starField` e as mesmas 340 estrelas de `generateStarfield()` (semente 48274), com o deslocamento leve que segue o dedo. Agora o céu é desenhado dentro da cena (`FS_SKY`, `VS_STAR`), não em 340 elementos da página. Nas outras telas vale o degradê das outras telas. A seda foi retirada.

Restos do planeta que apareciam na abertura, e onde foram limpos:
- **Ícone e abertura do Android 12 e superiores:** mostravam o planeta. Agora mostram o símbolo (`ic_nexus.xml`, `ic_onira_splash.xml`, `values-v31/styles.xml`).
- **Planeta em CSS, órbitas, pontos de projeto, rótulo, nome "AI UNIVERSE · NEXUS" e degradê azul do corpo:** apareciam até o estilo da ONIRA carregar. Agora a aparência é decidida no `<head>`, antes da primeira imagem.
- **Textura de Marte (650 KB):** só carrega no modo NEXUS anterior. A ONIRA completa aparece em cerca de metade do tempo.
- O estilo da ONIRA carrega antes da cena. A regra para conferir é filmar a abertura com o processador freado: `node film.mjs` (CPU 6x), e nenhum quadro pode mostrar o NEXUS.

## Vitrine (`onira-vitrine.js`, `Vitrine.java`, `core/NewsWheel.java`)
- Cinco elementos reaproveitados; só `transform` e `opacity` se movem, em 620 ms. Parada, a vitrine não executa nada: `qa/onira/vitrine.mjs` confere.
- O vidro esfumaçado é pintado uma vez, com degradês e sombras internas. Não use `backdrop-filter`: a cena se move atrás e o custo seria pago em todo quadro. A cor da borda é a média da foto, calculada no tablet.
- Fotos de 352×198, no máximo 15 cards. Gira a cada 10 s; no modo Econômico, mais devagar; com movimento reduzido, só com o dedo.
- Some com a rede aberta, com a lista aberta, fora da tela inicial e em tela menor que 1000×620.

## Neural Collapse: a página recolhida para dentro da ONIRA (29/12/2026)
Transição gestual de referência. Vale para toda página nova.
- **Gesto:** pinça de contração com dois dedos em uma página. Começa quando a distância cai mais de 6% e 16 px; antes disso, abrir os dedos num card continua expandindo o card.
- **Durante:** só a página muda, com `transform: scale` e `opacity`, e o ponto fixo é o centro do símbolo (`NXScene.core()`). O símbolo aparece atrás com `NXScene.peek(0..1)`: um número por quadro, no mesmo desenho.
- **Limite:** 42% do curso (dedos a 70% da distância inicial). Passou, conclui sozinha em 440 ms. Soltou antes, volta em 260 ms, na mesma altura de rolagem.
- **Fim:** a troca de página acontece só depois que ela sumiu, sem a transição de partículas. A altura da rolagem fica guardada (`NXkept`).
- **Ordem do que a pinça fecha:** card expandido, janela, card tocado, lista, página. Pedido de autorização nunca fecha por gesto.
- **Dois dedos nunca rolam a página.** Depois que o Android começa uma rolagem, informa os dedos só 5 vezes por segundo e a animação anda aos trancos. Por isso `#mainPanel` recusa a rolagem com dois dedos.
- **Movimento reduzido:** fecha direto.
- Teste: `node qa/onira/colapso.mjs`.

## O símbolo tem um lugar só
Vale só para a tela inicial. Nas outras páginas ele não aparece; a única exceção é durante a pinça que recolhe a página, enquanto a tela inicial é revelada (confirmado pelo Lucca em 29/12/2026).

Centro da tela inicial, calculado do tamanho da tela e da barra em repouso (`--h0`, `--bar0`). Notificação, resposta, card, janela, lista, legenda alta e teclado passam por cima; nenhum entra na conta (`free()` e `measure()` em `onira-scene.js`). O teclado também não redimensiona o desenho. Camadas: fundo e símbolo (`#nxScene`), interface, cards e avisos (`#nxCards`), janelas.

## Estrela e metades soltas (30/12/2026, pedido do Lucca)
**Estrela.** O losango virou uma estrela calculada na placa, em dois quadrados de frente para a tela: núcleo (losango macio, granulação viva, borda acesa) e coroa somada por cima, com quatro feixes longos saindo das pontas do losango da marca e quatro curtos. Um ruído de 128×128, feito na abertura, serve para a granulação e as labaredas. Nada muda mais de uma vez por segundo (feixes abaixo de 0,1 Hz): não crie cintilação, por causa de fotossensibilidade. A piscada da ONI continua, como um estreitar da estrela.
**Cor.** Em repouso, o espectro da marca. Pensando ou executando (`think`, `run`), verde e azul a 0,32 Hz, entrando e saindo com suavidade; as paredes internas acompanham.
**Metades.** A profundidade caiu para um terço (±2,8 unidades); de frente, os vetores oficiais não mudaram. Em repouso, depois de 2,5 s de calma, cada metade sai para a sua órbita: plano inclinado próprio, giro próprio, metade do tamanho. As duas têm a mesma velocidade média e ficam perto de lados opostos, por isso não se encontram; as perturbações têm períodos que não se dividem, então não se vê um ciclo. Com profundidade de verdade: passam na frente e atrás da estrela.
**Fechado sempre que:** microfone ouvindo, conversa por voz, pensando, executando, falando, pedindo autorização, sinais de estado (feito, falhou, aprendizado), dedo arrastando (12 px ou mais), pinça, rede aberta, Neural Collapse, fora da tela inicial, movimento reduzido e modo Econômico. A escuta que só espera o nome "ONI" não fecha.
**Transição.** Mola sem ricochete (cerca de 0,8 s para fechar, 1,5 s para soltar), que parte de onde estiver. Ângulos contados pelo caminho curto; ao soltar, a órbita começa exatamente onde as metades estão. Elas primeiro se afastam e só depois giram sobre si.
**Custo.** Fechado e calmo, as metades continuam no desenho guardado e só a estrela é desenhada ao vivo. Solto, tudo vai direto para a tela, com profundidade, sem a cópia ampliada, a 30 quadros em repouso. Sem dedo e sem atividade, portanto, o aparelho desenha menos quadros que antes nos primeiros 25 s. A granulação e a coroa são o custo novo: **falta medir no VAIO TL10**.
**Testes.** `qa/onira/smoke.mjs` amostra uma hora de órbita (folga entre as metades, limites do quadro, frente e trás), a transição sem pulo, a cor ao pensar e a legenda "Pensando…". No laboratório: `NXScene._pose({dock:0..1,tau:segundos})` congela um instante.

## Um só corpo 3D (30/12/2026, tarde)

- `onira-star.js` monta a estrela como malha; `onira-scene.js` desenha estrela, metades e luz na mesma câmera, com profundidade. Não volte a usar estrela plana por cima ou por baixo.
- O fundo é pintado uma vez numa textura e só refeito quando muda tamanho, qualidade ou centro. Em repouso: zero envios à placa e cerca de 9 desenhos por quadro.
- O movimento segue o relógio, não a contagem de quadros. Volta de cerca de 10 s, também no modo econômico.
- Guarda: `node qa/onira/fluidez.mjs` (movimento, custo, voz, tela, quadros).

## Legenda "Pensando…"
Aparece assim que o pedido sai (voz, texto, Claude ou ação no PC), dá lugar ao passo real, à resposta, ao erro ou a "Parei.", e volta depois de um sim a um pedido de autorização. A frase dita continua na conversa.
