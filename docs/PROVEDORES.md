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

Não confirmado nesta sessão (conhecimento prévio, testar com o botão Testar): endereços `https://api.mistral.ai/v1` e `https://api.cloudflare.com/client/v4/accounts/CONTA/ai/v1`, e os nomes dos modelos de conversa.

### Como criar cada chave (Ajustes, lista de inteligências, Adicionar)
**Mistral:** 1) entre em https://console.mistral.ai ; 2) confirme o telefone e escolha o modo grátis; 3) se quiser, desligue o treino com seus dados em privacidade; 4) crie a chave em "API keys" e cole na ONIRA.

**Cloudflare:** 1) crie a conta em https://dash.cloudflare.com e fique no plano Free (não ative o Workers Paid, que cobra); 2) abra "Workers AI" e "Use REST API"; 3) copie o ID da conta (32 letras e números) e crie o token de Workers AI; 4) na ONIRA cole os dois juntos: `ID_DA_CONTA:TOKEN`.
