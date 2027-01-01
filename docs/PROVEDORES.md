# Provedores e capacidades (verificado em 29/12/2026)
| Serviço | Uso no NEXUS | Grátis | Limite publicado | Condição |
|---|---|---|---|---|
| Gemini | conversa, foto, PDF, áudio, vídeo, YouTube, pesquisa | sim (Flash e Flash-Lite) | por conta; YouTube 8 h/dia | Google pode usar o conteúdo. Imagem e vídeo gerados são pagos: não usar |
| NVIDIA | conversa, imagem (flux.3-image-klein), vídeo (cosmos3-nano) | teste | cerca de 40/min | API Trial Terms: só avaliação; sem dados pessoais; não publicar o resultado |
| OpenRouter | conversa, só modelos `:free` | sim | 20/min e 50/dia | parte dos modelos guarda o que recebe |
| Groq | conversa muito rápida, voz (docs/VOZ.md) | sim | 10/min e 100/dia por modelo | não configurado até o Lucca criar a chave |
| Cerebras | conversa | não: crédito único de US$ 5 por 30 dias, pede forma de pagamento | por modelo | bloqueado até "Permitir serviços pagos" |
| Mistral | conversa | sim (modo grátis, pede telefone) | não publicado na página lida | pode treinar com o conteúdo; dá para desligar |
| Cloudflare Workers AI | conversa | sim, todo dia | 10.000 neurons/dia | não treina com o conteúdo |
| DeepSeek | conversa | não | paga por uso | bloqueado até "Permitir serviços pagos" |
| Claude no PC | arquivos e código | incluído no Max | limites do plano | ver SEGURANCA.md |
| Claude no app do tablet | conversas antigas | incluído | limites do plano | usa a tela do app |

## Incluir uma capacidade nova
1. Confirmar na documentação oficial: endpoint, limite, preço, termos. Gratuito de teste não é gratuito para uso comercial.
2. Só entra se acrescentar uma habilidade que o NEXUS não tem.
3. Declarar em `Media.ALL` (id, serviço, modelo, limite, termos, instrução da ferramenta) e tratar em `AgentTools.run`. Conversa: declarar em `AiRouter.ALL`.
4. Conteúdo pessoal ou arquivo: pedir confirmação antes de enviar. Serviço pago: `paid()` e bloqueado.
5. Teste com servidor simulado, versão de teste e aprovação antes de publicar.

## Provedores gratuitos avaliados em 29/12/2026
Fontes: páginas oficiais abertas nessa data. "Não confirmado" = a página lida não diz. Lista de partida: https://github.com/Alishahryar1/free-claude-code

| Serviço | Grátis | Cartão | Limite | Treina com os dados | Uso comercial | Decisão | Fonte |
|---|---|---|---|---|---|---|---|
| Mistral | recorrente | não (pede telefone) | não confirmado | sim, pode; há como desligar | não confirmado | **entrou** | https://help.mistral.ai/en/articles/450104-how-can-i-try-the-api-for-free-with-the-experiment-plan e https://help.mistral.ai/en/articles/323757-do-you-use-my-user-data-to-train-your-artificial-intelligence-models |
| Cloudflare Workers AI | recorrente; no plano Free para ao acabar | não confirmado | 10.000 neurons/dia | não | não confirmado | **entrou** | https://developers.cloudflare.com/workers-ai/platform/pricing/ e https://developers.cloudflare.com/workers-ai/platform/data-usage/ |
| Z.ai (GLM Flash) | modelos marcados "Free" | não confirmado | não confirmado | não confirmado | não confirmado | fora: termos não conferidos | https://docs.z.ai/guides/overview/pricing |
| Cohere | chave de teste, 1.000 chamadas/mês | não confirmado | 20/min | não confirmado | não confirmado (produção pede outra chave) | fora | https://docs.cohere.com/docs/rate-limits |
| Cerebras | crédito único US$ 5, 30 dias | forma de pagamento obrigatória | por modelo | não confirmado | não confirmado | bloqueado como pago | https://inference-docs.cerebras.ai/support/rate-limits |
| SambaNova | não | obrigatório | 60/min | não confirmado | não confirmado | fora | https://docs.sambanova.ai/docs/en/models/rate-limits |
| Hugging Face | não (conta grátis sem crédito) | não confirmado | - | não confirmado | não confirmado | fora | https://huggingface.co/docs/inference-providers/pricing |
| Ollama Cloud | paga por uso | não confirmado | 3 ao mesmo tempo | não (diz a página) | não confirmado | fora | https://ollama.com/pricing |
| OpenCode Zen | modelos grátis por tempo limitado, só dentro do OpenCode | não confirmado | - | varia por modelo | não confirmado | fora | https://opencode.ai/docs/zen |
| GitHub Models | encerrado em 2026 (título do aviso oficial; página não aberta) | - | - | - | - | fora | - |
| LLM7, Kilo, SiliconFlow | não conferido em fonte oficial | - | - | - | - | fora | - |

Habilidades: nesta versão os dois entram só para **conversa** (mais cota gratuita e reserva quando outro falha). OCR da Mistral e transcrição, tradução e embeddings da Cloudflare existem nos serviços, mas a ONIRA ainda não os usa.

Não confirmado nesta sessão (conhecimento prévio, testar com o botão Testar): endereço `https://api.mistral.ai/v1` e os nomes dos modelos de conversa.

### Como criar cada chave (Ajustes, lista de inteligências, Adicionar)
**Mistral:** 1) entre em https://console.mistral.ai ; 2) confirme o telefone e escolha o modo grátis; 3) se quiser, desligue o treino com seus dados em privacidade; 4) crie a chave em "API keys" e cole na ONIRA.

**Cloudflare Workers AI:** 1) crie a conta em https://dash.cloudflare.com e fique no plano Free (não ative o Workers Paid); 2) abra "Workers AI" e "Use REST API"; 3) copie o Account ID (32 letras e números) e crie o API Token por ali; se criar à mão, as permissões são Workers AI: Read e Edit; 4) na ONIRA, Ajustes, Cloudflare Workers AI, Adicionar: um campo para cada um e "Salvar e testar".

### Cloudflare Workers AI por dentro (30/12/2026)
- Regras em `core/Nuvem.java`; pedidos em `AiRouter`. Endereço `https://api.cloudflare.com/client/v4/accounts/{ACCOUNT_ID}/ai/v1`, compatível com OpenAI.
- Account ID (`ai:cloudflare:conta`) e API Token (`ai:cloudflare`) são dois segredos do cofre, criptografados. A chave antiga `conta:token` é separada sozinha.
- **Teste real:** um pedido curto a `gpt-oss-20b`. Só se for recusado por acesso, pergunta à Cloudflare se o token está ativo, para dizer o que está errado.
- **Modelos:** só os da lista de `Nuvem.RATES`. Modelo fora dela não é chamado, nem fixado à mão, nem com "Permitir serviços pagos" ligado. Modelo novo só entra depois de conferir na página de preços que não exige plano pago.
- **Cota:** 10.000 neurons por dia para a conta, renovados à 0h UTC (21h de Brasília). O tablet reserva o custo máximo antes de cada pedido, troca pelo real depois e para em 9.000. Resposta 3036 da Cloudflare encerra o dia.
- **Limite do que se sabe:** o tablet só conta o próprio uso. Se a mesma conta for usada em outro lugar e estiver no Workers Paid, o que passar de 10.000 é cobrado pela Cloudflare. No plano Free, ela recusa em vez de cobrar.
- Fontes: https://developers.cloudflare.com/workers-ai/platform/pricing/ , https://developers.cloudflare.com/workers-ai/platform/errors/ , https://developers.cloudflare.com/workers-ai/configuration/open-ai-compatibility/ e https://developers.cloudflare.com/workers-ai/get-started/rest-api/

## Catálogo e troca inteligente de ferramenta (31/12/2026)
- **Uma lista só:** as colunas novas de `app/src/main/resources/onira/manual/ferramentas.tsv` (capacidades, classe, sem internet, depende do PC, entrada e saída, parâmetros, cuidados, cota e custo, fonte e data, id interno). O Manual lê o mesmo arquivo; `core/Catalogo` lê as colunas novas. O estado na hora (chave, cota, descanso) vem do `AiRouter.estado(id)`.
- **Ordem (`core/Fallback`):** nativa, habilidade aprendida, ferramenta local, modelo local, grátis feito para a tarefa, outro grátis que também faz, conta paga já ligada **só com o sim da pessoa**, serviço pago novo **nunca** (não há contratação no código). Ferramenta sem a capacidade não recebe o pedido: modelo só de texto nunca recebe "gerar imagem". Dentro de cada degrau fica a ordem do roteador (velocidade, privacidade) e a preferência da pessoa vem primeiro, se for grátis ou já autorizada.
- **Cada falha (`core/Etapa.Falha`):** passageira espera 1,5 s e tenta mais 1 vez a mesma (na conversa, só se falhou rápido e nada foi mostrado); limite marca até quando e pula; sem internet pula para o que é local (a ponte do PC conta como local); permissão ou configuração diz o que falta; formato ajusta uma vez (imagem quadrada) e depois pula; resultado ruim passa para a próxima. Limites: conversa 10 tentativas e 240 s; imagem 4 tentativas e 300 s; no máximo 1 conta paga por tarefa.
- **Ação que pode ter acontecido** (enviar, publicar, pedir, marcada `naoIdempotente` e falha com `talvezFeito`): nunca é repetida nem passada a outra ferramenta; a ONIRA pede para conferir.
- **Esgotou o grátis:** "Não consegui gerar a imagem pelas ferramentas gratuitas disponíveis. Posso consultar o Claude utilizando sua franquia?" só aparece se o Claude tiver a capacidade no catálogo. Hoje o Claude (PC) não gera imagem, então para imagem não há pergunta: ela diz que o Gemini gera, mas é pago. Na conversa: assinatura ("utilizando sua franquia") e API cobrada ("que cobra por uso na sua conta") são ditas de jeitos diferentes. O sim vale 30 minutos, só para aquela conta. Claude escolhido como preferido, ou como única IA ligada, não pergunta.
- **Aprendizado:** registro por tarefa (capacidade, pedido curto e impessoal só em imagem, ferramentas tentadas, falhas e motivos, a que funcionou, tempo, consumo grátis ou pago), até 40 tarefas e 16 KB, em `nexus_ai/aprendizado`. Falha passageira, limite, sem internet, permissão e configuração nunca viram incapacidade; incapaz só com 3 falhas reais recentes e quase nenhum sucesso; subir na ordem só com 3 sucessos; tudo perde metade do peso a cada 7 dias. Quando uma ferramenta vira incapaz, `Evolution.ferramenta` registra uma falha para contar à pessoa.

### Imagem grátis: alternativas conferidas
| Ferramenta | Situação | Custo e limite | Fonte (data) |
|---|---|---|---|
| FLUX.3 klein na NVIDIA | em uso, primeira | teste, cerca de 40/min, só uso pessoal | https://build.nvidia.com/black-forest-labs/flux-3-image-klein (29/12/2026) |
| FLUX.1 schnell na Cloudflare (`@cf/black-forest-labs/flux-1-schnell`) | **entrou**, segunda | 4,80 neurons por pedaço de 512x512 e 9,60 por passo; a ONIRA reserva 173 neurons por imagem (4 passos, quadrada) dentro da mesma trava de 9.000/dia | https://developers.cloudflare.com/workers-ai/platform/pricing/ e https://developers.cloudflare.com/workers-ai/models/flux-1-schnell/ (30/12/2026) |
| FLUX.2 klein 4B na Cloudflare | possibilidade | 104,2 neurons por megapixel; formato do pedido não conferido | pricing acima (30/12/2026) |
| lucid-origin, phoenix-1.0 na Cloudflare | não entram | 530 a 636 neurons por pedaço: gastariam a cota da conversa | pricing acima (30/12/2026) |
| Gemini 2.5 Flash Image, Gemini 3 Pro Image, Imagen 4 | possibilidade paga | sem plano grátis na API; de US$ 0,02 a 0,24 por imagem | https://ai.google.dev/gemini-api/docs/pricing (31/12/2026) |

A FLUX.1 schnell da Cloudflare recebe só a descrição (até 2.048 letras) e os passos (até 8); a imagem sai quadrada. A resposta é `result.image` em base64 (a página do modelo mostra o campo `image`; o envelope `result` é o padrão da API REST, não visto com uma chamada real daqui).

### Conferido nesta sessão (31/12/2026)
Groq: 10/min, 100/dia, 8 mil tokens/min por modelo; Whisper turbo 7.200 s de áudio/dia (https://console.groq.com/docs/rate-limits; a página não separa com clareza o plano grátis do Developer). Tavily: 1.000 créditos/mês sem cartão, busca básica 1 crédito (https://docs.tavily.com/documentation/api-credits). OpenRouter: comprar 10 créditos aumenta o limite diário; o número por minuto não está na página (https://openrouter.ai/docs/api/reference/limits). Gemini Flash e Flash-Lite grátis, e no grátis o Google usa o conteúdo. NVIDIA, Mistral, Cerebras e Claude: não conferidos nesta sessão (valem as datas acima).

## Imagem e vídeo: o que as páginas oficiais dizem em 31/12/2026
Lido daqui, sem chave e sem chamada real. Nada abaixo prova o que acontece com a conta do Lucca.

| Item | O que diz | Fonte |
|---|---|---|
| FLUX.3 klein na NVIDIA | "Free Endpoint: Not available". Endereço e formato (`artifacts[0].base64`) continuam documentados e iguais aos usados | https://build.nvidia.com/black-forest-labs/flux-3-image-klein e /apireference |
| Cosmos3 Nano na NVIDIA | "Free Endpoint: Available". Pedido com `model_mode`, `prompt`, `resolution`, `num_frames`, `fps`; imagem em `input_reference`; resposta `b64_video` | https://build.nvidia.com/nvidia/cosmos3-nano , /apireference e /modelcard |
| FLUX.1 schnell na Cloudflare | `prompt` até 2.048, `steps` até 8, resposta com `image` em base64; 4,80 neurons por bloco e 9,60 por passo; 10.000 neurons grátis por dia | https://developers.cloudflare.com/workers-ai/models/flux-1-schnell/ e /workers-ai/platform/pricing/ |

Relato de um usuário, não confirmado pela NVIDIA (fórum, 28 e 29/12/2026): Cosmos3 Nano respondendo 404, FLUX.1 retirado (410, em 06/12/2026). https://forums.developer.nvidia.com/t/cosmos3-nano-returns-http-404-not-provisioned-public-api-endpoints-and-flux-2-klein-4b-returns-content-filtered-for-every-prompt/394076

Consequência: o caminho grátis de imagem em que dá para contar é a Cloudflare. A NVIDIA continua na lista; se responder 404 ou 410, a ONIRA diz o motivo e passa adiante. Vídeo por serviço grátis só tem a NVIDIA; a segunda saída é montar o vídeo no tablet (abaixo).

## Vídeo: cadeia e provedores conferidos em 01/01/2027
Páginas lidas daqui, sem chave e sem chamada real. Parte delas é cópia guardada pelo leitor, com data anterior.

| Serviço | Vídeo grátis com as chaves que a ONIRA usa? | O que foi lido | Fonte |
|---|---|---|---|
| NVIDIA Cosmos3 Nano | sim, de teste | "Free Endpoint: Available" (há relato de 404, ver acima) | https://build.nvidia.com/nvidia/cosmos3-nano |
| NVIDIA, outros modelos | nenhum confirmado | a primeira das 3 páginas da busca "video" não mostra outro gerador com endpoint grátis; a página do cosmos-predict1-5b diz "Available", mas o exemplo dela chama o cosmos3-nano | https://build.nvidia.com/search?q=video e /nvidia/cosmos-predict1-5b/modelcard |
| Gemini (Veo, Omni) | não | Omni 1.2 Flash: "Free Tier: Not available". A parte do Veo não veio na leitura de hoje; vale o registro de 29/12 (vídeo gerado é pago) | https://ai.google.dev/gemini-api/docs/pricing |
| Cloudflare Workers AI | não | a tabela de neurons não tem modelo de vídeo; os de vídeo do catálogo são de terceiros, pagos por crédito do AI Gateway | https://developers.cloudflare.com/workers-ai/platform/pricing/ , https://developers.cloudflare.com/ai/models/ e /ai-gateway/features/unified-billing/ |
| OpenRouter | não | nenhum modelo de vídeo `:free`; preços por segundo ou por token | https://openrouter.ai/collections/video-models |
| Hugging Face | não (e não há chave ligada) | a página não lista crédito mensal para conta grátis | https://huggingface.co/docs/inference-providers/pricing |

**Cadeia (`core/Filme` sobre `core/Fallback`, capacidade `video-gerar`):**
1. NVIDIA Cosmos3 Nano.
2. Montado no tablet: 3 a 6 imagens da cadeia grátis de imagem (NVIDIA, depois Cloudflare; a que fez a primeira faz as outras) viram um MP4 H.264 720p com zoom, deslocamento e transição (`MontaVideo`, MediaCodec e MediaMuxer). Com foto da própria pessoa, só a foto é usada e nada é pedido a IA de imagem. Duas imagens já bastam se as outras falharem, e isso é dito. Na Cloudflare, cada imagem reserva cerca de 173 neurons (3 imagens: ~520; 6: ~1.040, dos 9.000 do dia).
3. Serviço pago: nunca sem autorização; nenhum está na cadeia.

Pelo PC (FFmpeg): não entrou. As missões do Claude devolvem texto; não há caminho pronto para compor e trazer o arquivo de volta.

**Aprendizado:** se um caminho falha de verdade (ex.: 404) e outro entrega, o que entregou passa a ser o primeiro por 7 dias; depois a ordem normal é tentada de novo. Limite, falha passageira, sem internet, permissão e configuração não ensinam nada. Fica em `nexus_ai/aprendizado` (`caminhos` e `ultimos`), e "como você fez o vídeo da última vez?" é respondido de lá, sem IA.

**Não provado:** o codificador do VAIO, o tempo para montar e a coerência entre as imagens só aparecem no tablet.
