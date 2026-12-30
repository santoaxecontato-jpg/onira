---
name: nexus-evolution
description: Use ao trabalhar na autoaprendizagem do NEXUS, como fila do que ele não entende, consulta a IA professora, validação, biblioteca de habilidades e limites de autonomia.
---
# NEXUS Evolution (rascunho: vale depois da integração)

Código: `core/Evolution.java`, `core/Memory.java`, `core/Bench.java`. Tela: `nexus-core.js`.

Estados: incapacidade → investigação → candidata → experimental → disponível; saídas: obsoleta, desativada.

## Regras
1. A IA professora devolve só dados: um molde e um comando que o Core já entende. Nunca código, ferramenta nova ou permissão.
2. Ordem: o interpretador já entende? → conhecimento próprio → uma consulta externa.
3. Toda habilidade passa na bancada simulada, não captura comandos existentes e pede o sim da pessoa no primeiro uso.
4. Risco 2 ou maior espera aprovação. Falta de ferramenta vira proposta, nunca execução.
5. Limites: 6 consultas por dia, 2 por item, uma por ciclo, nada durante tarefa da pessoa. Consumo contado à parte.
6. Pedido com dado pessoal não entra na fila. Biblioteca compartilhada leva só molde e comando, e é validada de novo na chegada.
7. Não diga que o NEXUS aprendeu sem o ciclo completo registrado. Diga se foi bancada, emulador ou tablet.
