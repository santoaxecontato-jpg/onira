# A ONIRA e as funções do Android

`core/Guia.java` (catálogo, frases, regras e o passeio pela tela), `GuiaLink.java` (lado Android). Feito para Android 13 quase puro, em português.

## O que ela faz
- `android_explica`: o que é, para que serve, caminho e risco.
- `android_estado`: lê o ajuste; se o Android não deixar, olha a chave na tela sem tocar.
- `android_ajuste`: abre a tela, ou liga/desliga depois do "sim", toca uma vez, confere e volta.

## Acrescentar uma função
Uma linha em `Guia`: `id|nome como nas Configurações|outros nomes (;)|o que é|para que serve|risco (n, a, s)|action|caminho|tipo|estado`.
- `action`: constante `android.settings.*`, conferida com `javap` no SDK.
- `tipo`: `liga` (tem chave e ela pode tocar), `abre` (só mostra), `explica`.
- `estado`: `G:`, `S:` ou `Y:` mais a chave (Global, Secure, System). Vazio se não houver.
- Nome diferente na tela ou em inglês: `rows("id", "...")`. Aviso ao ligar: `warn("id", "...")`, obrigatório em chave sensível.
- Pergunta do sistema que pode ser respondida: palavras dela em `dialog`. Sem isso, qualquer pergunta fica para a pessoa.
Rode `bash qa/core/run.sh` (`GuiaTest` confere as linhas e que nenhuma frase antiga mudou).

## Limites reais
- Para tocar, o controle de tela (Acessibilidade) precisa estar ligado. Sem ele, ela só abre a tela.
- Os nomes das linhas seguem o Android puro. O fabricante ou uma atualização pode mudar um nome; aí ela diz que não achou e não toca em nada.
- Opções do desenvolvedor escondidas: ela ensina os 7 toques, não faz.
- Nunca mexe em bloqueio de tela, senhas, contas, redefinição, desbloqueio de OEM nem em fontes desconhecidas.
- Sem permissão de ajustes seguros, sem adb, sem root: algumas chaves o Android não deixa ler.
- Duas colunas (tablet deitado em algumas versões) não testadas no VAIO.
- As Opções do desenvolvedor só existem depois que as Configurações abriram uma vez desde que o tablet ligou; ela abre as Configurações antes, sozinha.
- Frases com mais de um pedido não passam pelo guia; vão pelo caminho antigo.
- Conferido no Android 13 emulado (tela em inglês): Sons de toque e Mostrar toques, ligar, conferir e desligar. No VAIO ainda não.

## Ações (31/12/2026)
`core/AcoesTablet.java` tem as frases e os contratos; `TabletLink.java` faz e confere. Lido antes de qualquer outra regra. Para acrescentar: uma linha em `RULES`, um caso em `TabletLink`, frases em `qa/core/nativa/frases.tsv` e uma prova em `acoesDoTablet` (teste no Android).
O Android não deixa um aplicativo: desligar ou reiniciar sozinho (só abre o menu), saber o nome do Wi-Fi sem localização, mandar SMS ou ligar sem a pessoa tocar, tirar print de tela protegida.
