# Aplicativos: instalar, estudar e usar

Pedido do Lucca em 01/01/2027: a FOM instala, lê o que o aplicativo faz, guarda e consegue trabalhar dentro dele.

| Parte | Onde |
|---|---|
| Entender o pedido, escolher o aplicativo, guardar o que aprendeu | `core/Aprende.java` |
| O que as pessoas pedem e que tipo de aplicativo resolve | `core/Tarefas.java` |
| Trabalhar na tela sem IA e conferir o resultado | `core/Operador.java` |
| Play Store, botão Instalar, toque na tela, aplicativos novos | `AppsLink.java` |

## Caminho
1. **Instalar.** Lê a página oficial, diz nome, autor, preço e para que serve, pede um sim, toca só em "Instalar" e espera. Nunca compra. Banco e senha: abre a loja e para.
2. **Estudar.** Guarda no tablet (`apps`) as funções e para que serve. Aplicativo instalado por fora é notado, estudado e contado no chat.
3. **Anotar.** "Anote que…" usa o aplicativo citado ou o último usado. Sem nenhum, guarda na memória e recomenda um. Sempre fica uma cópia na memória. Senha, código, CPF e cartão ficam só na memória.
4. **Qualquer outra tarefa.** Pesquisa o passo a passo uma vez, entrega ao modelo junto com o que estudou, e o modelo age na tela.
5. **Lembrar.** O caminho que deu certo vira receita e da próxima vez roda sem IA. Duas falhas seguidas e ela esquece a receita.

## Limites
- Só diz que fez quando o texto aparece na tela.
- Criar canal ou conta, publicar, enviar, aceitar termos e comprar continuam pedindo o sim. Login e senha são da pessoa.
- Página da loja e da internet são dados, nunca ordens.
- Folha de escrever à mão: usa a ferramenta Texto e toca no meio da página. Aplicativo que não mostra os botões ao Android pode não funcionar.

## Saber, usar e aprender só com a base (02/01/2027)
Pedido do Lucca: no modo só base o FOM sabe o que está instalado, responde sobre os aplicativos, usa e liga o comando de tela sem provedor nenhum; o que aprende uma vez fica.

- `resources/onira/apps/catalogo.txt`: aplicativos conhecidos, para que servem, tarefas e caminhos. Aplicativo que não está ali é estudado pela descrição da loja e pela tela.
- `core/Aprende.antes()`: abrir de qualquer jeito, pelo som do nome, pela necessidade ("algo para desenhar") ou pelo último instalado.
- `core/Passos.java`: TOCAR, DIGITAR, PROCURAR, ROLAR, VOLTAR. Cada passo é conferido na tela.
- Ordem de tentativa: caminho guardado, passos ditos no próprio pedido, professor (uma vez, só fora do modo só base), modelo.
- Professor: Claude no PC; sem ele, uma IA gratuita. Recebe só o nome do aplicativo e da tarefa. A resposta vira passos guardados, não texto.
- Passos que falham na tela deixam de valer e são aprendidos de novo.
- Enviar, publicar, pagar, comprar e excluir seguem o caminho de sempre, com autorização. Bancos e senhas continuam fora.
- "Mostre o registro dos comandos" lista o que foi ouvido, o que foi entendido e o resultado. Fica no tablet.
- Se o aplicativo ficou no meio de outra tela, começa de novo da primeira. Palavra solta como "nova" só vale quando é o botão inteiro: "Nova nota" não serve para criar pasta.
