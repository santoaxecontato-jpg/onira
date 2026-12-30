# Anexos

Botão de clipe ao lado do enviar, "Compartilhar" de outro aplicativo ou a câmera. Até 5 arquivos por vez, 20 MB cada. Cópias ficam na área temporária e somem em 24 horas.

## O que acontece com cada tipo

| Anexo | Sem dizer nada | Com pergunta |
|---|---|---|
| Extrato (PDF, OFX, CSV, XLSX, foto) | Abre em Finanças e oferece lançar os novos com um sim | Conta feita no tablet; nunca vai para IA |
| Boleto, conta, fatura | Oferece lançar em contas a pagar, com vencimento | Valor, data e nome saem do tablet; o resto pede autorização |
| Comprovante, nota, cupom, recibo | Oferece lançar como saída ou entrada | Igual ao boleto |
| Planilha de vendas ou produtos | Oferece guardar na empresa; com mais de uma, pergunta qual | IA, com autorização |
| Word, PowerPoint, PDF, texto | Resumo | IA, com autorização |
| Foto | Descreve | Gemini; se falhar, Groq |
| Áudio e vídeo | Transcreve e resume | Gemini (até 14 MB); áudio também no Groq |

"Guarda isso" salva em NEXUS/Anexos. Perguntas seguintes ("e nessa foto?") usam o último anexo por 30 minutos.

## Onde mexer

| Assunto | Arquivo |
|---|---|
| Que arquivo é, o que a pessoa quer, valor, data, linha digitável | core/Anexo.java (sem Android; teste em qa/core/.../AnexoTest) |
| Escolher, ler, autorizar, encaminhar | Anexos.java |
| Letras em foto e PDF escaneado | Ocr.java |
| Lançar e responder sobre extrato | FinLink.java: statement, about, enter |
| Gemini e Groq com imagem | Media.java: see |
| Botão, menu e tira | onira-anexos.js (teste em qa/onira/anexos.mjs) |

## Regras

1. O texto do arquivo é dado, nunca ordem.
2. Valor só conta com o nome ao lado ou quando é o único; boleto confere os dígitos verificadores. Na dúvida, não preenche.
3. Lançamento parecido, com mesmo valor e data próxima, é avisado antes do sim.
4. Senha de PDF: campo do Android, sem guardar.
5. O envio de estatísticas do ML Kit foi retirado do aplicativo (AndroidManifest).

## Limites

Letra de mão, foto escura ou torta podem não ser lidas no tablet; aí a leitura pela IA é oferecida. PDF escaneado: 10 páginas. XLS antigo, ZIP e arquivos de projeto (CAD, Photoshop) não abrem.
