# Desenvolver, testar e publicar
1. Ramo `nexus-*` (o CI roda nele, sem o Android emulado; mudança só em documento não roda). Para incluir o Android, escreva `[android]` na mensagem do commit ou use Run workflow no GitHub. Antes de juntar na `main`, o CI do ramo precisa ter passado **com** o Android. Antes, guardar a versão estável em `backup-<versão>`.
2. Testes locais: `qa/core/run.sh`, `qa/ui-smoke.mjs`, `qa/ajustes.mjs`, `qa/perf.mjs … --limites`, `qa/router/run.sh`, `qa/jvm`, `qa/claude_hub.py`, `qa/bridge_smoke.py`. No CI também: compilação, lint, Android 13 emulado e atualização sobre a versão anterior.
3. Aprovação do Lucca. Depois `main`, esperar o CI e publicar com `ci/publicar-versao.sh <300 + número da execução no repositório público> <arquivo da assinatura>`.
4. O tablet busca a versão no ramo `versoes`. Voltar atrás = publicar o código antigo com número maior.
5. Dizer sempre o que foi testado no navegador ou emulador e o que foi testado no tablet. São coisas diferentes.

## Módulos
`nexus-gl.js` cena · `nexus-energy.js` pontos de atividade · `nexus-v13.js` cards, transições, painel · `nexus-missions.js` Claude no PC · `nexus-central.js` velocidade e capacidades · `core/` NEXUS Core e Evolution (sem Android) · `CoreDevice` o Core no tablet · `nexus-core.js` telas do Core · `onira-ajustes.js` menu, busca e estados da página Ajustes · `AgentEngine` ciclo do agente · `AgentLogic` regras testáveis · `AgentTools` ferramentas · `AiRouter` conversa · `Media` outras capacidades · `Lat` tempos · `Ear` microfone · `Stt` transcrição · `VoiceLogic` regras da voz · `Vocab` vocabulário · `Wake` detector do nome · `ToolCall` leitura das ordens da IA · `Usage` consumo · `nexus-voice.js` e `nexus-usage.js` telas · `Feed` painel e avisos · `Avisos` notificações do tablet · `Vitrine` e `core/NewsWheel` notícias e vídeos · `core/Briefing` relatório do dia e dicas · `Anexos`, `Ocr`, `core/Anexo` e `onira-anexos.js` anexos da barra (docs/ANEXOS.md) · `companion/` ponte do PC.

## Pontos de energia
Ciano projetos · roxo IAs e agentes · verde automações · dourado agenda · azul aplicativos · vermelho alertas · branco concluídas. Um ponto só pulsa forte com execução confirmada pela fonte. O anel é decorativo.

## Onde fica cada coisa
- **`santoaxecontato-jpg/onira` (público):** todo o desenvolvimento e o CI, de graça. Nada de dado real, chave, e-mail de cliente, painel ou relatório com conversas.
- **`santoaxecontato-jpg/nexus-android` (particular):** cópia de segurança do código (ramos `publico/*`), painel, quadro de coordenação e versões assinadas (`versoes`). O CI está desligado ali, para não gastar minutos.
- No lançamento comercial, o código volta a ser só do particular.
