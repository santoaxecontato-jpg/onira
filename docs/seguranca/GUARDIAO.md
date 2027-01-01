# ONIRA Guardião: o que foi mudado

Registro curto das proteções aplicadas. Pendências e detalhes ficam só no repositório particular.

A próxima execução analisa o que mudou desde a data da última linha.

- 01/01/2027 01:11 (ramo `nexus-seguranca-20270101`): respostas com números da empresa ou ações recomendadas ficam no tablet; o sim para mandar um arquivo à IA vale só para o pedido; o texto dos avisos lidos em voz alta não é guardado; pedido sensível não é autorizado por voz e o escopo é dito antes do sim; "Cancelar" não promete desfazer resposta que já saiu. Analisado: `main` até `bfd81fa` e leitura parcial de `nexus-26`.
- 01/01/2027 revisão completa (ramo `nexus-seguranca-completa-20270101`, sobre `nexus-seguranca-20270101`): e-mails, agenda e anotações não voltam à IA como conversa; resposta privada não entra no histórico de avisos e mantém a marca no backup; anexo com chave ou senha não é lido nem enviado; tempo e pergunta sobre vídeo pedem o sim depois de ler algo privado; planilha malformada ou exagerada é recusada; ajustes menores nas Missões, na Central e no laboratório de voz.

## Blocos revistos (alternar o mais antigo primeiro)
| Bloco | Última revisão | Profundidade |
|---|---|---|
| Java do app | 01/01/2027 | parcial: alguns arquivos só por trechos e busca |
| core/ | 01/01/2027 | parcial: academia, fin e parte de business por ler |
| assets (JS/HTML) | 01/01/2027 | parcial: desenho do planeta só por busca |
| recursos (res, resources) | 01/01/2027 | busca por segredos e dados; res quase não lido |
| companion/ | 01/01/2027 | lido |
| CI, scripts e terceiros embutidos | 01/01/2027 | lido; sha256 de assets/vendor conferidos |
