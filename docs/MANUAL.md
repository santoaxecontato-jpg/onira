# O que a ONIRA sabe sobre si mesma

`core/Manual.java` lê três arquivos de `app/src/main/resources/onira/manual`, sem internet e sem IA:

| Arquivo | O que tem |
|---|---|
| `saber.tsv` | Um assunto por linha: título, jeitos de perguntar, resposta, do que precisa e a ferramenta cujo estado real é lido na hora |
| `ferramentas.tsv` | Ferramentas de fora: tipo, situação (em uso, pronta, vale instalar, reserva, não cabe, fora), para que serve, motivo e licença |
| `jeitos.tsv` | Outros jeitos de pedir algo que já existe. Só aponta para ferramenta que explica ou abre uma tela |

## Regras
1. **Função nova entra aqui no mesmo envio.** Sem linha em `saber.tsv`, a ONIRA diz que não conhece a própria função.
2. Só o que existe no aplicativo. O repositório é público: nenhum dado de cliente, empresa ou chave.
3. Só é consultado quando nenhuma outra regra entendeu, antes de chamar uma IA. Não toma frase que já funcionava.
4. Resposta curta, para ser ouvida.
5. Quando o pedido precisa de IA externa, até 3 assuntos próximos (1.500 letras) vão junto. Só o manual, nunca dado da pessoa.
6. Assunto do mundo não é dela. `qa/core/manual/fora.txt` guarda perguntas que têm de seguir; nenhuma pode ser tomada.

## Medida (30/12/2026)
- Antes: 0 de 29 perguntas sobre ela eram respondidas no tablet. As mesmas 29 agora são.
- Lista de ajuste: 83 de 85.
- Lista de reserva, escrita sem olhar o manual: na primeira leitura, 18 de 31 atendidas, 15 com a resposta certa. As outras seguem com o trecho do manual quando há um próximo.
- Perguntas de fora: 0 de 54 tomadas.
- 31/12: assuntos novos `volumes`, `guia_android`, `contas_rapidas`, `velocidade`, `tarefas_recomendadas`; `anotacoes`, `evolution` e `offline` dizem o que mudou. As mesmas medidas acima continuam (83 de 85, 18 de 31, 0 de 54). Frases da reserva (`qa/core/manual/reserva.txt`) não foram copiadas para o manual.
- Frase negativa ("não abra esse aplicativo") não é mais respondida pelo manual.
