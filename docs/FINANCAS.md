# Finanças da ONIRA

Um livro só para o que você fala, digita, importa do banco, recebe por Pix e vende nas lojas. As contas são feitas pelo código, em centavos, sem IA. Nada disso é enviado a um modelo.

## Frases que funcionam

Lançar:
- "ONIRA, fiz uma venda de 100 reais pro Fulano lá de Exemplópolis, ele me pagou 40% à vista e 60% pra daqui 15 dias"
- "vendi 3 velas pro Fulano por 80"
- "vendi mil e duzentos reais fiado pro Fulano, pra dia 10"
- "vendi 1.250,90 pro Fulano em 3x" / "em 30/60/90 dias"
- "vendi 200 pro Fulano, 50 de entrada e o resto em 2 vezes"
- "vendi 100 pro Fulano, metade no pix e metade sexta"
- "paguei 350 de luz" / "gastei 35 reais e 50 centavos com uber"
- "comprei 1.200 da fornecedora Beltrana em 3 vezes"
- "tenho que pagar 500 pro fornecedor Delta dia 20"
- "pago 1500 de aluguel todo dia 5" (repete todo mês)
- "o Fulano ficou me devendo 70 pra sexta"
- "lance uma despesa de 20 reais com motoboy"

Dar baixa:
- "o Fulano me pagou" / "o Fulano me pagou 25 reais" / "o Fulano me pagou metade" / "o Fulano me pagou tudo"
- "recebi 50 do Fulano"

Perguntar:
- "quanto o Fulano me deve" / "quem me deve" / "o que tenho a receber"
- "contas a pagar" / "quanto tenho que pagar"
- "quanto gastei com fornecedor este mês" / "quanto gastei com luz" / "quanto gastei este mês"
- "quanto vendi este mês" / "quanto recebi hoje" / "qual o meu lucro"
- "relatório do mês" / "como estão minhas finanças"
- "quanto vai dar o DAS" / "quanto deu o DAS do mês passado"

Ensinar e desfazer:
- "sempre que for Energisa é custo fixo"
- "desfaz o lançamento" (volta o livro e apaga o aviso)

Quando falta algo, ela pergunta uma vez (valor, data, qual das duas pessoas, partes que não fecham 100%) e não grava até fechar.

## Extrato

Recebe o **texto** do extrato (de PDF, CSV ou OFX). Mostra uma prévia com a certeza de cada linha, confere saldo inicial mais lançamentos com o saldo final e só grava o que for escolhido. Importar de novo não duplica.

## Repetidos

Nada escrito por você é apagado nem juntado sozinho. Quando duas entradas parecem o mesmo dinheiro (valor, data próxima, nome parecido), aparece em pendências com a razão, e você diz "é a mesma" ou "são diferentes". Enquanto não decidir, a que veio do extrato, Pix ou loja fica **fora da soma**; se as duas foram digitadas, as duas somam e ficam marcadas.

## Relatório

Faturamento é o que foi vendido; recebimento é o dinheiro que entrou; lucro é receita menos custos da empresa. Gasto pessoal e transferência entre contas próprias não entram no lucro. O que está sem categoria é mostrado à parte.

## DAS (estimativa, confira com o contador)

- MEI: valor fixo. 2026: R$ 82,05 comércio, 86,05 serviço, 87,05 os dois. 2027: R$ 89,15, 93,15 e 94,15.
- Simples Nacional, só Anexo I (comércio): receita dos 12 meses anteriores, alíquota efetiva. Precisa do regime e do faturamento dos meses que não estão no livro (todos os 12, ou a data de início da empresa).
- Vence dia 20 do mês seguinte (fim de semana passa para segunda; feriado não é considerado).
- Faixas e valores ficam em `app/src/main/resources/onira/financas/das.json`, com os links. Consultado em 30/12/2026.
- Fontes oficiais: [LC 155](https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp155.htm), [PGDAS no gov.br](https://www.gov.br/pt-br/servicos/declarar-apuracoes-mensais-do-simples-nacional), [Decreto 13.219](https://portaldalegislacao.presidencia.gov.br/ccivil_03/_ato2023-2026/2026/decreto/d13219.htm), [LC 238](https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp238.htm).
- De terceiros, a conferir: faixas de 2027 (cópia da Resolução CGSN 196), CBS e IBS do MEI e o salário mínimo de 2026 usado no MEI.
- Não confirmado: se 2027 muda a janela dos 12 meses. Sem tabela depois de 2028.

## Para quem programa

- Entrada: `com.aiuniverse.nexus.core.fin.Fin` (`new Fin(store, port)`), com `Fin.Port` (now, remind, forget, orders).
- Tela: `handle({op,...})` devolve `{op,...,erro}`. Ops: view, save(linha), remove(id), restore(id), trash, saveClient(pessoa), settle(id,parcela,dia), preview(nome,texto), commit(id,escolhidas), undo, same(id,outro), distinct(id,outro), confirm(id,categoria,aprender), rule(palavra,categoria), addCategory(nome), das(dados), csv(filtro), due(dias).
- `parcela` começa em 0. Em `view`, o filtro aceita também `pular` e `limite` (padrão 300) e a resposta traz `total_linhas`.
- `preview` devolve também `id`, `formato` e, por linha, `i`, `ref`, `ja_importada`, `pessoa_id`. A prévia vale enquanto o app está aberto.
- Testes: `bash qa/fin/run.sh`.

## Limites

- Não lê o PDF: recebe o texto dele. PDF de foto não tem texto.
- Banco com formato muito diferente pode sair errado: confira a prévia.
- Dois pedidos na mesma frase não são separados.
- Aviso de Pix não entra no "desfaz"; apague o lançamento.
- Venda de loja conta no faturamento, mas não no recebimento (o dinheiro vem do extrato).
- Entrada sem categoria não conta como faturamento até você classificar.
- Nada foi testado no tablet.
