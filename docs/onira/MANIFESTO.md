# ONIRA: manifesto da transformação
Base: 12.0.147 (`7f55c5f`), depois atualizada com o NEXUS Core consolidado (`f0ae015`, ramo `main`). Ramo: `nexus-onira`. Iniciado em 29/12/2026.
Fonte da marca: Manual V1 e Brand Kit V1 (Drive do Lucca). Cópias usadas em `docs/onira/marca`.

## Nomes
| Antes | Agora | Situação |
|---|---|---|
| NEXUS (marca) | ONIRA | na assinatura, no título e nas telas novas |
| Nexus (agente) | ONI | no estado, no botão de voz e no atalho da tela inicial |
| NEXUS-MASTERBRAIN | ONIRA-MASTERBRAIN | pendente |
| NEXUS-AI-BRIDGE, NEXUS-ORBIT-UI, NEXUS-DEVICE | ONIRA-AI-BRIDGE, ONIRA-NEURAL-UI, ONIRA-DEVICE | não existem como skills instaladas; serão criadas |
| planeta | ONI Neural Core | pronto neste ramo |
| anel e pontos | sinapses da ONIRA Neural Universe | pronto neste ramo |
| planetinha de voz | brilho do próprio símbolo (o anel foi excluído a pedido do Lucca) | pronto |

Textos, falas, notificações, nome do aplicativo, ícone e palavra de chamada ficam para a próxima etapa, depois que o NEXUS Core for publicado.

### Não renomear sem projeto próprio
`com.aiuniverse.nexus` (trocar cria outro aplicativo e perde dados, chaves e atualizações), chaves de `localStorage` (`ai-universe-v3`, `nx-*`, `nexus-*`), `nexus_ui` e Keystore, `NEXUS_CONNECT`, `NEXUS_SIGNING`, ramos `versoes` e `painel`, nomes da ponte do PC e tarefas do Windows, pasta `NEXUS_Instalador`.
"ONI" é a palavra de chamada desde 29/12/2026, medida no laboratório de voz (docs/VOZ.md). "Nexus" não acorda mais a escuta.

## Inventário: o que as estrelas faziam e onde está agora
O contrato `window.NXScene` foi mantido inteiro. `nexus-energy.js` continua sendo a única fonte dos pontos.
| Função | Identificador | Evento de origem | Ao tocar |
|---|---|---|---|
| Projetos do PC | `project:<id>` | resumo das missões | card e Missões |
| Claude em execução | `ai:m<id>` | missões | abre a missão |
| Autorização, falha, pausa | `alert:m<id>` | missões | abre a missão |
| Concluídas no dia | `info:m<id>` | missões | abre a missão |
| IAs conectadas | `ai:<id>` | `ai_list` | card com estado e tempo |
| Pedido em andamento | `ai:agora` | `agent_step`, `agent_reply` | card com Parar |
| Imagem e vídeo | `ai/info/alert:x<id>` | `media_jobs` | card e Abrir |
| Automações | `auto:<fonte>` | `bridge_dashboard` | último aviso |
| Ações agendadas | `time:s<id>`, `time:novo` | `sched` | editar ou criar |
| Compromissos | `time:c…` | `calendar` | card e Agenda |
| Apps em uso | `app:<pacote>` | `running` | abrir ou fechar |
| Páginas | `app:p<página>` | fixo | abrir |
| Permissão faltando | `alert:tela` | `status` | Ajustes |
O anel de estrelas já era só decorativo desde a versão 14; virou a poeira e os filamentos do ambiente.

## Pendências
1. Medir no VAIO TL10. Nada daqui foi medido no tablet.
2. Conferir no tablet se o sintetizador entrega cópia do áudio (`onAudioAvailable`). Se não entregar, o brilho apenas respira.
3. Nomes, ícone, abertura do aplicativo e palavra de chamada, depois que o NEXUS Core for publicado.
4. Skills ONIRA, depois da publicação.
5. Cluster de memória: o aplicativo ainda não informa memórias como pontos; nada foi simulado.

## Voltar atrás
Ajustes › Aparência e interface › Usar NEXUS. O planeta (`nexus-gl.js`) não foi alterado. No repositório: ramo `backup-12.0.147`.
