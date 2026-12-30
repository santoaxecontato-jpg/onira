# A ONIRA conhece a si mesma e ao tablet (29/12/2026)

Especialidade do Core, sem IA: `core/Sistema.java` (regras), `SystemLink.java` (leituras do Android), `Recorder.java` (gravação da tela), `onira-sistema.js` (catálogo de ajustes e Expansão de Capacidades).

## Ajustes próprios
`onira-sistema.js` tem a lista única: id, nome, outros nomes, opções, como ler e como mudar. Mudar usa a função do próprio botão, pede o sim e lê de novo. **Ajuste novo entra nessa lista**; `qa/ui-smoke.mjs` reprova se uma chave guardada não estiver nela nem em `not`.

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
- Quem instala é a pessoa. Instalado não é "funciona": só vira habilidade depois do teste confirmado por ela.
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
