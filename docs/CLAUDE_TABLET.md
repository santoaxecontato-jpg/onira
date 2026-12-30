# Conversa com o Claude dentro da ONIRA

Chat com o destino **Claude**: quem pensa é o Claude Code oficial no PC pareado, com a conta principal do Lucca; quem age é o tablet.

## Caminho
1. Ordem simples (abrir app, volume, hora): o núcleo do tablet faz, sem IA e sem gastar o plano.
2. O resto: `ClaudeMode` → ponte `/claude` (`op:start, kind:tablet`) → `claude -p` com a lista de ferramentas da ONIRA.
3. O Claude pede uma ferramenta (`tablet`) → fila `.treq` → o tablet executa por `AgentEngine.act`, com os mesmos limites, bloqueios e "sim" de qualquer IA → `op:tool_result`.
4. Texto simples: ferramenta `delegar` usa as IAs gratuitas ligadas na ONIRA.
5. A mesma conversa continua (`--resume`) enquanto o chat for o mesmo; se não der, vão as 8 últimas mensagens como contexto.

## Limites que não mudam
- Sem comando nem arquivo do PC (`--tools ""`, pasta vazia `NexusBridge/tablet`). Trabalho em arquivos continua nas missões, com projeto cadastrado.
- 150 pedidos por dia nessa conversa (`TABLET_DAY`), separados das missões. Para sozinho se aparecer chave de API ou uso extra pago.
- PC desligado: pergunta vai para o app do Claude no tablet, só texto; pedido de ação recebe a explicação do que falta. O app do Claude não é usado para comandar o tablet: ele não oferece isso a programas.
- Ainda não testado com a conta real nem no VAIO: os testes usam um Claude de mentira (`qa/claude_hub.py`, `AgentDeviceTest.claude`).

# Juízo da resposta (`core/Juizo.java`)
Vale para toda IA. `METODO` ensina a ordem de pensar; `objection` devolve uma vez a resposta que diz "fiz" sem ferramenta usada, ou que desiste sem tentar; `clean` tira cortesia e pergunta repetida do começo.

# Quem responde na tela inicial (pedido do Lucca, 29/12/2026 23:30)
O nome abaixo do símbolo 3D diz quem responde. Toque nele, ou diga "quero falar com o Claude" / "volta para a ONIRA". A escolha vale para a tela inicial, conversas novas e botão flutuante. A voz, os sons, a animação, a interrupção e o "sim" falado são os mesmos nos dois; o símbolo não muda. No botão flutuante, com o PC desligado, ele avisa em vez de abrir o app do Claude.
