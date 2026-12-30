# Conexão entre o tablet e o PC
Base: base-218 (`84dd1ee`; a 12.0.215 publicada tem o mesmo código de conexão). Escrito em 30/12/2026. O que foi testado e o que não foi está no fim.

## Por que caía
As causas das linhas 1, 2, 4, 5, 6 e 7 foram reproduzidas na versão antiga com `python3 qa/conexao/antes.py 84dd1ee` e não acontecem na atual (`python3 qa/conexao/antes.py`). As linhas 3, 8 e 9 foram confirmadas pela leitura do código: o tratamento simplesmente não existia.

| Causa | O que a pessoa via |
|---|---|
| O roteador dava outro endereço ao PC e o programa criava chave, certificado e token novos | "Faça o pareamento de novo", com cabo ou adb |
| Faltando 1 dia dos 30 do certificado, tudo era trocado também | o mesmo, todo mês |
| Endereço ou certificado mudando com a janela aberta não eram percebidos | caía até fechar e abrir a janela |
| `nexus_bridge.py` conferia o TLS na fila de entrada: um cliente mudo travava todos | ponte "morta" com a janela aberta (`nexus_pc.py` não tinha esse defeito) |
| Conexões e tentativas de token sem limite | qualquer aparelho da rede podia esgotar a ponte |
| O mesmo pedido repetido durante a demora virava duas missões | trabalho e limite do plano gastos em dobro |
| Token com letra acentuada derrubava a conexão sem resposta | "sem resposta" em vez de "pareamento inválido" |
| Toda falha tinha a mesma mensagem; não havia batimento nem reconexão | nada indicava o que fazer |
| `RENOVAR_PAREAMENTO.cmd` exigia o Free Claude Code aberto; `PAREAR_TABLET.cmd` não tinha como recriar o arquivo | revogar ou reparear dependia de um programa que não é usado |

Pela leitura do código, sem teste: no Windows, a opção de reaproveitar porta (`SO_REUSEADDR`) permite duas pontes na mesma porta, e o tablet cairia ora em uma, ora na outra. Agora a porta é exclusiva.

O PC dormindo continua derrubando a conexão: nada aqui muda a energia do Windows. O que mudou é que o tablet diz isso e volta sozinho.

## Como funciona agora
**Quem é o PC.** Uma chave privada que não muda. O certificado acompanha o endereço e se renova sozinho, com a mesma chave. O tablet reconhece a chave pública (SHA-256 do SPKI). Validade e endereço do certificado continuam conferidos sempre.

**Tablet já pareado.** Na primeira conversa validada pelo certificado antigo, o tablet aprende a chave. Não precisa parear de novo. Enquanto o PC não sabe que o tablet aprendeu, ele adia a troca do certificado o máximo possível (1 dia do fim; depois, 10 dias).
*Limite:* se o endereço mudar antes dessa primeira conversa, é preciso parear uma última vez.

**Arquivo de pareamento.** Continua `version: 1`, com o campo extra `spki`. Aplicativo antigo ignora o campo; ponte antiga não o envia e o tablet aprende na conversa.

**Endereço novo.** Depois da segunda falha, o tablet olha os outros endereços do mesmo /24, na porta 8765, 24 por vez, começando pelos vizinhos do antigo. Só conta quem prova a chave; o token não é enviado durante a procura. As próximas procuras ficam mais raras: 5, 10, 20, 40 e 60 minutos. Se o tablet está em outra rede, não procura sozinho. O botão "Procurar o PC agora" procura na rede em que o tablet está.

**Token.** Trocado logo após parear e a cada 7 dias, pela conexão já autenticada. O novo é gravado nos dois lados antes de valer; o atual só morre 2 minutos depois do primeiro uso do novo. Perder qualquer resposta deixa sempre um token que funciona. Vence após 90 dias sem uso. *Consequência:* um arquivo de pareamento serve a um tablet só.

**Revogar.** "Desvincular" no tablet avisa o PC para não aceitar mais aquele token. Se o PC estiver desligado, só o tablet esquece; aí use `RENOVAR_PAREAMENTO.cmd`, que troca chave e token.

**Guarda no PC.** No Windows, o token e a senha da chave ficam no cofre da conta (DPAPI, `onira_cofre.py`, o mesmo arquivo do ramo `nexus-provedores`). O arquivo aberto só é apagado depois de provar que o cofre abre; se falhar, continua como antes. Protege contra cópia do arquivo ou outro usuário do PC, não contra programa malicioso na mesma conta.

**Batimento.** Só com a ONIRA na tela: 30 s em uso, 1 min após 2 min parada, 5 min após 10 min parada. Sem Wi-Fi não tenta nada; quando o Android avisa que a rede voltou, tenta na hora. Falhando, espera de 1 s até 5 min, crescendo e com sorteio.

**Nada em dobro.** Ações do PC e pedidos do Claude que mudam algo levam um número. O PC faz uma vez e guarda a resposta (200 pedidos, 24 h, sobrevive a reiniciar). O tablet reenvia sozinho uma única vez, com o mesmo número, e só para PC que promete isso. Perguntas a modelos (`/ask`, `/agent`) nunca são reenviadas. Não existe fila que dispare missões horas depois. Se o PC desligar no meio de uma ação, ele diz que não sabe se terminou, em vez de repetir.

**Limites do servidor.** 32 conexões, 16 por aparelho, 15 s para mandar o pedido, 10 tokens errados = espera de 1 min que dobra até 15 min.

## O que a tela diz
| Estado | Quando | O que fazer |
|---|---|---|
| Conectado | o PC respondeu com a chave certa | nada |
| Reconectando | primeira falha depois de estar bem | nada |
| Computador indisponível | ninguém responde no endereço | ligar ou acordar o PC, conferir o Wi-Fi e a janela |
| Serviço interrompido | o PC recusou a conexão ou ela cai no meio | abrir `ABRIR_NEXUS_PC.cmd` |
| Autenticação necessária | outra chave, token recusado, 90 dias sem uso ou data errada | parear de novo, ou acertar a data |
| Rede indisponível | tablet sem Wi-Fi ou cabo | ligar o Wi-Fi |

*Cuidado com uma diferença:* o firewall do Windows costuma ignorar em silêncio a porta fechada, em vez de recusar. Por isso, janela fechada pode aparecer como "Computador indisponível", e o texto desse estado também manda conferir a janela.

## Instalar no PC, passo a passo
1. Feche a janela do NEXUS no PC, se estiver aberta.
2. Win+R, digite `%LOCALAPPDATA%\NexusBridge` e Enter. Copie essa pasta para outro lugar seu (é a volta atrás). Ela tem a chave do PC: não mande a ninguém.
3. Copie **todos** os arquivos da pasta `companion` nova sobre os da pasta `NEXUS_PC`, inclusive `onira_cofre.py`, que é novo.
4. Abra `ABRIR_NEXUS_PC.cmd` e espere "Pronto". A janela diz se a chave ficou protegida pela conta do Windows.
5. Atualize a ONIRA no tablet e abra com o PC ligado. O card "Conexão com o seu PC" deve ficar em "Conectado". Pronto: a chave foi aprendida.
6. Só se aparecer "Autenticação necessária": rode `PAREAR_TABLET.cmd` e, no tablet, toque em Importar pareamento.

Atualize o PC antes do tablet ou depois, tanto faz.

### Opcional: abrir junto com o Windows
`INICIAR_COM_WINDOWS.cmd` pergunta e cria um atalho só do seu usuário, sem administrador. A janela abre minimizada. Para desfazer: `NAO_INICIAR_COM_WINDOWS.cmd`, ou Win+R, `shell:startup`, Enter, e apague "ONIRA no PC". Nunca é ligado sozinho.

## Voltar atrás
- **Programa do PC:** feche a janela. Win+R, `cmd`, Enter; `cd` até a pasta `NEXUS_PC` e rode `py -3 nexus_pc.py --sem-cofre`. Depois volte os arquivos antigos. O pareamento continua valendo enquanto o endereço e o certificado não mudarem. Alternativa: devolver a cópia de `%LOCALAPPDATA%\NexusBridge` do passo 2; como o token já terá sido trocado, essa exige parear de novo.
- **Aplicativo:** a versão antiga lê o mesmo pareamento, guardado com os nomes antigos.
- **Revogar tudo:** `RENOVAR_PAREAMENTO.cmd` e parear.

## Onde está
`companion/nexus_bridge.py`: `Identidade`, `Acesso`, `Freio`, `Repetidos`, `Servidor`, `Guardiao`. `core/Enlace.java`: estados, esperas, o que pode repetir. `core/EnlaceRede.java`: TLS, chave, procura, token. `BridgeClient.java`: Keystore, Wi-Fi, tela visível. `onira-conexao.js`: o card.

Rotas novas: `GET /ola` (sem token responde só que a ponte existe; com token, que a conexão vale) e `POST /token` (`novo` ou `revogar`).

## Testes
| Comando | O que prova |
|---|---|
| `python3 qa/conexao/antes.py [commit]` | as causas, na versão indicada |
| `python3 qa/conexao/ponta.py` | ponte de verdade e `EnlaceRede` de verdade, por TLS em 127.0.0.x: migração, renovação, troca de endereço, impostor, tokens, resposta perdida, repetição, reinício, cliente mudo, cofre com cifra simulada e queda em cada passo, versões antigas nas duas direções (essa parte precisa do commit `84dd1ee` no clone) |
| `python3 qa/conexao/aparelho.py` | `BridgeClient` num Android de mentira; precisa de root para criar endereços de teste, senão se pula |
| `node qa/conexao/tela.mjs` | o card no Chromium |

**Não testado:** nada rodou no Windows (DPAPI, porta exclusiva, firewall, suspensão, `.cmd`, atalho) nem no Android (Keystore, `NetworkCallback`, consumo de bateria, textos de erro reais do sistema) nem no tablet.
