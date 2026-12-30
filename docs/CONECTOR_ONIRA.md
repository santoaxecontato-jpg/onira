# Ligar a ONIRA ao app Santo Axé Revenda (só leitura)

A ONIRA pergunta ao conector que já existe (Google Apps Script). Nenhuma chave de loja vai para o tablet. Nada muda na loja nem na planilha.

## No computador (uma vez)
1. Abra a planilha **Revendedores Santo Axé** e clique em **Extensões > Apps Script** (ou abra o projeto em script.google.com).
2. Ao lado de "Arquivos", clique em **+ > Script** e dê o nome **Onira**. Apague o que vier, cole todo o `companion/conector-onira/Onira.gs` e salve.
3. Abra o arquivo **Code.gs** e procure `function doPost(e)`. Logo **abaixo** da linha que começa com `try { body = JSON.parse(` cole esta linha e salve:
   `if (body.acao === 'onira') return onira(body);`
   (Acima dela não funciona: o `body` ainda não foi lido.)
4. No alto, escolha a função **gerarCodigoOnira** e clique em **Executar**. Se o Google pedir autorização, é você quem aceita.
5. No registro de execução, copie o código inteiro que começa com `ONIRA1`. Ele é como uma senha: não mande para ninguém nem guarde em arquivo público.
6. Clique em **Implantar > Gerenciar implantações > lápis (Editar) > Versão: Nova versão > Implantar**. Não crie uma implantação nova: o endereço precisa continuar **o mesmo**, senão o app dos revendedores para de funcionar. "Quem pode acessar" continua **Qualquer pessoa**.

## No tablet
**Painel > Empresas > Santo Axé > Usar meu app Santo Axé Revenda (recomendado)**, cole o código e toque em **Testar e salvar**. O campo de endereço fica vazio, a não ser que o registro tenha pedido.

Depois pergunte: "quais revendedores estão com problema", "o que está esgotado na loja", "como estão as vendas da loja".

## O que vem e o que não vem
- Vem: produtos publicados, quantos sem foto, itens esgotados (até 200, nome e SKU), revendedores (loja, ativa, montada, último status, data) e vendas pagas de hoje, 7 e 30 dias com número do pedido, dia, valor e situação.
- Não vem: chave de loja, e-mail, nome, telefone ou endereço de cliente, custo, fornecedor. A Nuvemshop manda o custo junto das variações; o conector descarta.
- Vendas só aparecem se o app tiver permissão de pedidos. Sem ela, a tela diz "sem permissão" (não é zero). Para ter, seria preciso pedir o escopo de leitura de pedidos no Portal de Parceiros e autorizar de novo na loja Santo Axé; isso também muda o que os revendedores autorizam, então decida com calma.
- A resposta fica guardada 10 minutos no Google.

## Trocar ou desligar
Rodar **gerarCodigoOnira** de novo troca a chave e desliga o tablet até colar o código novo. Para desligar de vez, apague a propriedade `CHAVE_ONIRA` em Configurações do projeto.

## Se der errado
| A tela diz | O que fazer |
|---|---|
| recusou o código | Gere de novo e cole o código novo |
| ainda não tem a parte da ONIRA | Confira a linha do passo 3 e publique Nova versão |
| não está aberto para o tablet | Em "Quem pode acessar", Qualquer pessoa |
| loja não conectada | Instale o app na própria loja Santo Axé pelo link de instalação |

## Teste
`node qa/business/conector.mjs [caminho do Code.gs]` (Google e Nuvemshop de mentira).
