# Extrato do banco e contas do Gmail e do Drive

Regra mudada a pedido do Lucca em 30/12/2026, 21h23: a ONIRA pode ler o extrato pelo Open Finance. **Só leitura.** Telas de banco, senhas, Pix e pagamento continuam proibidos.

`core/fontes`: `Pluggy`, `Google`, `Fontes` (voz e ordem dos passos). `FontesLink.java`: janelas do Android e cofre. Tela: Finanças, Importar extrato. Testes: `bash qa/fin/run.sh`, `node qa/business/google.mjs`, `node qa/fin-tela/tela.mjs`.

## Conectar o banco (Pluggy Passport, antigo Meu Pluggy)
1. Abra `https://passport.pluggy.ai`, crie a conta e autorize o seu banco.
2. Abra **Acesso via API**, ligue e escolha o banco.
3. Copie Client ID, Client Secret e Item ID.
4. No tablet: Finanças, **Importar extrato**, **Conectar banco**. Cole os três e toque em Testar e salvar.
5. Diga: "atualize meu extrato do banco".

- O segredo vale 180 dias. A ONIRA avisa nos últimos 15.
- A autorização do banco também vence. Se vencer, ela diz; não mostra mês vazio.
- Cartão fica de fora: a fatura já aparece na conta.
- Movimento pendente, em outra moeda ou sem tipo não entra, e isso é dito.
- **Risco aceito:** a Pluggy recomenda guardar o segredo em servidor. Aqui ele fica no cofre do tablet (Keystore), porque é uso pessoal. Para vender a ONIRA, isso precisa passar para um servidor.
- A saída para a internet só aceita o login e três leituras (`Net.pluggy`). Pagamento não é alcançável pelo aplicativo.
- Não confirmado nas páginas lidas: preço futuro do uso pessoal.

## Conectar Gmail e Drive
Um script pequeno na sua conta do Google, só com permissão de leitura. Por que não o MCP do Google Workspace: ele exige projeto no Google Cloud, e projeto em modo de teste perde o acesso a cada 7 dias. O login por código, próprio para aparelhos, não permite Gmail.
1. No computador, abra `https://script.google.com` e clique em **Novo projeto**. Nome: ONIRA Pessoal.
2. Clique na engrenagem (Configurações do projeto) e marque **Mostrar arquivo de manifesto "appsscript.json" no editor**.
3. No editor, abra `appsscript.json`, apague tudo e cole o conteúdo de `companion/google-pessoal/appsscript.json`.
4. Abra `Código.gs`, apague tudo e cole `companion/google-pessoal/Onira_Pessoal.gs`. Salve.
5. **Implantar > Nova implantação > App da Web.** Executar como: **Eu**. Quem pode acessar: **Qualquer pessoa**. Autorize com a sua conta. O Google avisa que o aplicativo não foi verificado, porque é seu.
6. No alto, escolha **gerarCodigoGoogle** e clique em **Executar**. Copie o código que começa com `ONIRA2`. É como uma senha.
7. No tablet: Finanças, **Importar extrato**, **Conectar Google**. Cole e toque em Testar e salvar.
8. Diga: "procure boletos no meu e-mail".

- Só PDF de até 5 MB, dos últimos 45 dias, com nome ou texto de cobrança. O texto, o assunto e o endereço dos e-mails não saem do Google.
- "Qualquer pessoa" deixa o endereço aberto, mas sem a chave ele recusa tudo.
- Cada conta entra em Finanças com um sim. Repetida é avisada.
- Para desligar de vez: apague o projeto em script.google.com.

## Não testado
Conta real da Pluggy, conta real do Google e o tablet. Os testes usam respostas de mentira montadas pela documentação.
