# Ligar as respostas aos agentes: passo a passo

Quando isto estiver ligado, você toca em "Autorizar" (ou "Não autorizar") no card e o agente lê a sua resposta na próxima vez que rodar. Precisa da versão do aplicativo que traz o bloco **Respostas aos agentes** nos Ajustes.

Você faz três coisas, uma vez só. Faça pelo navegador do próprio tablet, para a chave não precisar viajar de um aparelho a outro.

## 1. Criar o repositório privado (a "caixa")
1. Entre em github.com com a sua conta.
2. No alto, à direita, toque em **+** e em **New repository**.
3. Em **Repository name**, escreva `onira-respostas`.
4. Marque **Private** (privado). Isso é importante.
5. Marque **Add a README file** (sem isso a caixa fica vazia demais para receber arquivos).
6. Toque em **Create repository**.

## 2. Criar a chave, só para essa caixa
1. Toque na sua foto, no alto à direita, e em **Settings**.
2. No fim da lista à esquerda, **Developer settings**.
3. **Personal access tokens**, **Fine-grained tokens**, **Generate new token**. (Não use "Tokens (classic)": a ONIRA recusa, porque essa chave abre tudo.)
4. **Token name**: `onira respostas`.
5. **Expiration**: pode escolher **No expiration** (sem prazo), como você decidiu.
6. **Repository access**: **Only select repositories**, e escolha só `onira-respostas`.
7. **Permissions**, **Repository permissions**, **Contents**: **Read and write**. Não marque mais nada (o GitHub inclui "Metadata" sozinho).
8. **Generate token** e copie a chave, que começa com `github_pat_`. Ela só aparece essa vez.

Não mande a chave por WhatsApp, e-mail ou conversa, e não a cole no texto de nenhuma tarefa.

## 3. Colar no tablet
1. Na ONIRA: **Ajustes**, **Provedores de IA**, **Respostas aos agentes**.
2. Em **Repositório das respostas**, toque em **Definir**. Já vem escrito `santoaxecontato-jpg/onira-respostas`; toque em **Salvar**.
3. Em **Chave das respostas**, toque em **Colar a chave**, cole e toque em **Salvar**.

A chave fica cifrada no tablet e nunca mais aparece na tela. Se o tablet sumir ou a chave vazar, apague-a no GitHub (mesma tela em que criou) e faça outra. Sem prazo, ela vale até você apagar.

## 4. Dar acesso às tarefas agendadas
As tarefas do Claude precisam ler e gravar em `onira-respostas` com o acesso delas ao GitHub (não com a chave do tablet). Depois acrescente o texto abaixo às instruções de cada tarefa que pode precisar de uma decisão sua. Troque `<agente>` pelo nome do arquivo dela em `novidades/`.

```
PEDIR DECISÃO PELA ONIRA
Quando só puder continuar com uma decisão do Lucca, não faça a parte que depende dela. Grave o pedido em novidades/<agente>.json, no repositório santoaxecontato-jpg/nexus-android, ramo painel. O arquivo inteiro tem este formato (mantenha os outros avisos que já estiverem nele, com o seu pedido entre os 10 primeiros):
{"version":1,"agente":"<agente>","notifications":[
 {"id":"<agente>-<AAAAMMDD>-<numero>","title":"pergunta curta","text":"resumo","source":"<agente>",
  "pedido":{"versao":1,"tipo":"autorizar","sessao":"nome desta tarefa","projeto":"nome do projeto","empresa":"nome da empresa ou vazio",
   "escopo":"exatamente o que será feito","motivo":"por que precisa","se_sim":"o que acontece","se_nao":"o que acontece",
   "criado":"2027-01-01T08:00:00-03:00","valido_ate":"2027-01-03T08:00:00-03:00"}}]}
Regras do pedido:
- <agente> é o nome do arquivo: só letras minúsculas, números e hífen. O id começa com "<agente>-", tem de 8 a 100 caracteres (letras, números, - e _).
- tipo: autorizar, proposta, sugestao ou pergunta.
- sessao e projeto são obrigatórios. Limites: título 160 letras, sessao 120, projeto e empresa 80, escopo 500, motivo 600, se_sim e se_nao 300. Passou do limite, o pedido não vira botão.
- Datas com fuso. criado é o momento real do pedido. Sem valido_ate vale 72 horas; no máximo 7 dias.
- Mantenha o item enquanto esperar a resposta; tirar o item retira o pedido. Se mudar qualquer coisa do pedido, use um id novo.
- Nunca coloque senha, chave, dado de cliente ou link no pedido.

LER A RESPOSTA (no começo de cada execução)
Para cada pedido seu em aberto, leia respostas/<agente>/<id>.json no repositório santoaxecontato-jpg/onira-respostas, ramo main. Se o arquivo não existir, continue esperando: silêncio nunca é sim.
A resposta só vale se id, agente, sessao e escopo forem iguais aos do seu pedido, valido_ate não tiver passado e você ainda não a tiver usado. Vale uma vez, só para aquele escopo.
decisao "confirmado": pode fazer só o escopo. "negado": não faça. "texto": é um recado do Lucca, não é autorização.
Pagamento, compra, exclusão, envio a cliente, contrato ou publicação continuam precisando da confirmação própria.

AVISAR QUE RECEBEU
Depois de ler, grave recebido/<id>.json no repositório santoaxecontato-jpg/onira-respostas, ramo main:
{"version":1,"id":"<id>","agente":"<agente>","decidido_em":"copie igual ao da resposta","estado":"recebido","nota":""}
estado: recebido (li), concluido (o trabalho terminou e foi conferido), escopo_mudou, expirado ou recusado (explique em nota). Para concluir, regrave o mesmo arquivo com "concluido".
```

## Como saber se funcionou
- Card com **"Pendente de entrega: falta ligar a caixa de respostas em Ajustes"**: falta o passo 3.
- **"Pendente de entrega: sem confirmação de recebimento"**: a resposta saiu (ou está saindo) e a tarefa ainda não rodou.
- **"Recebimento confirmado"**: a tarefa leu. Isso ainda não quer dizer que o trabalho terminou.
- **"O GitHub não aceitou a chave de respostas"**: confira o nome do repositório, a permissão da chave e o passo 1.

O tablet confere a caixa junto com o painel: com o aplicativo aberto ou a cada 15 minutos, mais ou menos, quando o Android permite.
