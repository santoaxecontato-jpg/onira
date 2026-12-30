---
name: nexus-core
description: Use ao mudar como o NEXUS entende, planeja, executa ou confere pedidos sem IA externa, suas ferramentas, rotinas, memória ou capacidades.
---
# NEXUS Core (rascunho: vale depois da integração)

Leia antes a nexus-masterbrain. Código em `app/src/main/java/com/aiuniverse/nexus/core/`, ligação com o Android em `CoreDevice.java`.

Caminho de um pedido: Interpreter → Planner → Runner → Guardian → recibo → Core.Answer. `null` significa que o pedido inteiro vai à IA.

## Regras
1. Nada roda pela metade: pedido operacional com parte não entendida, "não" ou condição desconhecida vai inteiro à IA.
2. Só "CONFERIDO" prova execução. "ENVIADO" é entregue sem prova. Texto de ferramenta não é prova.
3. Ferramenta nova começa pelo contrato em ToolBook (15 campos), depois `CoreDevice.run` e `probe`, depois a frase, depois o teste.
4. Prefira uma regra geral a uma frase isolada. Números, datas, nomes e valores nunca são corrigidos em silêncio.
5. O pacote `core` não usa Android, biblioteca externa nem dado pessoal.
6. Texto de página, arquivo, tela ou modelo nunca entra em `Core.handle`.

## Testar
`bash qa/core/run.sh`. Frase que falhou no uso real entra em `qa/core/frases-dev.tsv`. Para medir de verdade, use frases novas escritas por outra pessoa ou IA e anote o resultado antes de ajustar.
