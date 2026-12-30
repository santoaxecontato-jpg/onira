# Brief para integrar ONIRA no projeto NEXUS
**Não é ordem para executar automaticamente: use quando a usuária autorizar a fase de integração.**

## Fonte de verdade
- Marca do ecossistema: ONIRA.
- Nome da agente, nos diálogos e atribuição das respostas: ONI.
- Assinatura: Veja o todo. Aja com clareza.
- Posicionamento: centro de comando de inteligência e agentes.
- Interface: tema escuro por padrão; claro opcional, segundo tokens.
- Logo: opção 01, já vetorizada em `01_Logos/SVG`; não redesenhar ou gerar de novo.

## Etapas
1. Ler documentação do projeto, inventariar superfícies NEXUS/ONIRA e registrar versão atual. Fazer branch isolado e backup verificável. Não tocar em projetos paralelos ou commits não relacionados.
2. Aguardar conclusão de alterações anteriores em andamento. Sincronizar a base e impedir sobrescrita de mudanças de outros agentes.
3. Primeiro migrar apenas o branding visível, strings de interface, nome da agente, telas de abertura, avatar, logotipo, cores, tipografia e componentes. Preservar identificadores internos (package/applicationId, endpoints, tokens, bancos, nomes de serviços, tasks, pastas, integração com Windows, chaves etc.). Renomear identificadores internos somente como projeto separado, com plano e aprovação.
4. Importar SVGs originais para app web/Android e usar PNG quando necessário. Para Android adaptive icon, usar `ONIRA_Adaptive_Foreground.svg` sobre fundo sólido #0B1018; validar máscaras de vários launchers. O ícone arredondado comum destina-se a contextos que aceitam cantos transparentes.
5. Centralizar tema em `tokens.json` ou `tokens.css`. Não usar Ember como alerta. Estados de ONI devem ter texto explícito e ícone; usar apenas estados reais. Não mostrar "Concluído" se não houver confirmação da execução. Respeitar foco, 48 px de toque recomendado, contraste e preferências de movimento reduzido. Não simular microfone ativo.
6. Salvar ativos derivados, não sobrescrever o kit. Manter fontes locais e atribuições OFL. Não contratar, consumir modelos pagos nem publicar sem autorização.
7. Testar layout tablet (incluindo VAIO TL10), compacto, desktop, claro/escuro, escala de texto, ícone/atalho, controle por voz, conversa com ONI, permissões, integrações e regressões. Verificar estado real de cada ação, incluindo falhas e bloqueios.
8. Entregar relatório de alterações, capturas próprias, resultados dos testes, riscos e plano de rollback. Solicitar aprovação antes de unir o branch, distribuir APK ou publicar.

## Observação jurídica
Manual v1.0 não é parecer de disponibilidade. Manter a marca em uso interno/desenvolvimento até validação de anterioridade nominativa, fonética e figurativa. Nenhuma alteração no projeto NEXUS foi feita durante a criação do kit.
