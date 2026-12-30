# Velocidade de resposta
- **Medição:** `Lat.java` guarda só tempos das últimas 60 respostas: voz, primeira palavra, escolha de ferramenta, ferramenta, resto da resposta, início da fala, total. Tela: Ajustes › Velocidade das respostas (mediana e percentil 95).
- **Fluxo:** respostas chegam em pedaços (SSE). `AgentLogic.Live` mostra só o texto para a pessoa, nunca chamada de ferramenta. A fala sai frase por frase.
- **Escolha:** `AiRouter.order`. Pedido rápido vai à IA com menor tempo medido até a primeira palavra, somando penalidade por falha. Uma IA responde; outra entra só se a primeira falhar. Texto já mostrado não é refeito por outra.
- **Limites por modelo:** no 429 da Groq e do Gemini troca o modelo antes de trocar o provedor.
- **Sem IA:** `CoreDevice.handle` antes de qualquer modelo; ele usa também os comandos de `AgentLogic.local`. Tempo e pesquisa repetidos reutilizam a resposta (10 e 5 minutos).
- **Conversa própria:** `core/Conversa` responde cumprimento, identidade, datas, medidas, moeda, dado e sorteio sem rede. Só entra frase inteira e sem dúvida; o resto segue para a IA externa. No chat com o Claude, quem conversa é o Claude. Teste: `ConversaTest`.
- **Conexão:** é aberta quando a pessoa termina de falar e reaproveitada. Parar corta a conexão.
- **Instruções:** parte fixa primeiro, data e memória no fim.
- **Teste:** `qa/router/run.sh` usa o roteador real contra servidores simulados.

## Antes e depois (por versão instalada)
- `Lat` guarda as medidas com o número da versão (`versionCode`): só números, últimas 200 por etapa e últimas 4 versões que mediram algo. O que já estava guardado antes disso conta como "antes".
- Regra em `core/Velocidade`: compara a versão atual com a anterior mais recente que tenha 10 medidas da etapa, por mediana e pior caso (p95). Sem 10 de cada lado, diz quantas faltam. Diferença menor que 10% (e que 100 ms, 50 ms nos comandos sem IA, 2 quadros) é "parecida".
- Etapas: fala→texto, texto→primeira palavra, total, comandos sem IA, abertura (início do processo até a tela responder; fora se passar de 30 s) e quadros por segundo de "Medir desempenho".
- Pedir: "você ficou mais rápida?" ou "compare a velocidade com a versão anterior". Tela: Ajustes › Desempenho › Antes e depois.
- "Zerar medidas" apaga também o histórico por versão.
