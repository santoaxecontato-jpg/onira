# NEXUS CORE & EVOLUTION — Protocolo de desenvolvimento paralelo

Aberto em 2026-12-29. Vale até a integração final ser aprovada pelo Lucca.

## 1. Quem trabalha onde

| Frente | Ramo | Onde trabalha | Situação em 2026-12-29 02:54 |
|---|---|---|---|
| Áudio e voz (outra conversa) | `nexus-15`, `voz-lab` | outro ambiente | ativa (último commit 02:27 em `voz-lab`) |
| **Core & Evolution (esta conversa)** | `nexus-core-evolution` | worktree próprio `NEXUS-CORE-EVOLUTION/`, em máquina na nuvem separada | aberta |

O isolamento é físico: esta frente trabalha num clone próprio, em outro computador. Nada aqui toca o diretório, os serviços, o tablet ou as configurações da outra conversa.

O nome pedido era `NEXUS-CORE-EVOLUTION`. O ramo se chama `nexus-core-evolution` porque o CI (`.github/workflows/android.yml`) só roda em `main` e `nexus-*`. O diretório de trabalho mantém o nome pedido.

## 2. Ponto de partida

- Base: `main` = tag `base-141` = commit `8df49226610381f1721d0a95b87532f7bd7b629b` ("README neutro", 2026-12-29 00:35).
- É a versão instalada no tablet: o ramo `versoes` publica a 12.0.141 e `backup-12.0.141` aponta para o mesmo commit.
- Esta frente **não** parte de `nexus-15`, que ainda está em andamento.

## 3. Zona protegida (arquivos que a frente de voz está mudando)

Arquivos alterados em `nexus-15` ou `voz-lab` em relação à base. Esta frente **não edita** esses arquivos até a integração. Se precisar de algo neles, cria uma interface num arquivo novo e anota o ponto de encaixe em `INTEGRACAO.md`.

```
.github/workflows/android.yml        .github/workflows/voz.yml
app/build.gradle
app/src/androidTest/java/com/aiuniverse/nexus/AgentDeviceTest.java
app/src/main/assets/index.html       app/src/main/assets/nexus-frases.js
app/src/main/assets/nexus-usage.js   app/src/main/assets/nexus-voice.js
app/src/main/assets/palavras-pt.txt
app/src/main/java/com/aiuniverse/nexus/{AgentEngine,AgentLogic,AgentTools,AiRouter,
  Ear,MainActivity,Media,ScreenService,Stt,ToolCall,Usage,Vocab,VoiceLogic,Wake}.java
qa/device.sh  qa/emulator.sh  qa/fakes/*  qa/jvm/.../LogicTest.java
qa/router/fakes/android/content/{Context,SharedPreferences}.java
qa/router/run.sh  qa/router/src/.../RouterTest.java  qa/ui-smoke.mjs
qa/voz/lab.py  qa/voz/grande.py
```

A lista é refeita antes de cada etapa grande e antes da integração (`git diff --name-only base-141 origin/nexus-15`).

## 4. Regras desta frente

1. Não interromper, reiniciar ou alterar nada da outra frente.
2. Não mexer em `main`, `versoes`, `backup-*`, `nexus-15`, `voz-lab`, nem nas tags.
3. Não publicar versão, não gerar APK definitivo, não instalar no tablet.
4. Não alterar credenciais, configurações compartilhadas nem dependências globais. Dependência nova só dentro do ramo, registrada em `CONTROLE.md`.
5. Não alterar as skills compartilhadas. Propostas de skill ficam em `core-evolution/skills/` como arquivos novos.
6. Código novo vai para arquivos novos (módulos próprios do Core e do Evolution). Os arquivos da zona protegida recebem só pontos de encaixe, e só na integração.
7. Commits pequenos, com prefixo `core:`, `evolution:`, `docs:`, `test:` ou `integ:`.
8. Custo adicional zero. Nenhum serviço pago.
9. As regras de `docs/` (desempenho, latência, provedores, segurança, entrega) valem aqui também.

## 5. Integração (só depois de o Lucca confirmar que a frente de voz terminou)

Falta de commits recentes não conta como confirmação.

1. Identificar a versão estável mais recente (provavelmente `nexus-15` aprovado em `main`).
2. Comparar as duas frentes arquivo a arquivo.
3. Backup em `backup-<versão>`.
4. Ramo de consolidação `nexus-consolidacao-<versão>`.
5. Resolver conflitos mantendo as duas frentes.
6. Testes de regressão (`qa/` completo).
7. Validar áudio, voz, animações, aplicativos, integrações e inteligência operacional.
8. Validar desempenho (`qa/perf.mjs --limites`).
9. Preparar o APK pelo CI.
10. Pedir aprovação ao Lucca para publicar ou instalar.

## 6. Reversão

Esta frente vive só no ramo `nexus-core-evolution`. Para desfazer tudo, basta não integrar o ramo (ou apagá-lo). A base `base-141` continua intacta.
