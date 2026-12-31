# Operação Open Intelligence: cada pedido e o estado real (30/12/2026)

**Pronto** = existe no aplicativo, com teste. **Feito agora** = neste ramo, ainda não publicado. **Falta** = não começou ou está incompleto. **Depende** = espera o Lucca. Nada aqui foi medido no VAIO, salvo quando dito.

| Seção do pedido | Estado | O que há e o que falta |
|---|---|---|
| 1. Auditoria e rastreabilidade | Feito agora | Esta matriz, tirada do código e do quadro |
| 2. Equipe de agentes | Pronto | Quadro único com dono por arquivo. Não abri doze sessões: gastaria o plano sem ganho |
| 3. Três níveis | Parte | Tablet e nuvem: pronto. Computador sem internet: a ligação existe, mas não há modelo que caiba nele |
| 4. Funcionar sem internet | Feito agora | Volume e brilho já eram entendidos sem IA; quem falhava era a voz. Corrigido: Wi-Fi sem internet contava como internet, e a voz não passava para o reconhecedor local. **Depende** de instalar o detector do nome ou o pacote de voz |
| 4. Volumes separados | Feito agora | Mídia, chamada, alarme, notificação e toque. Antes, "volume do alarme" mexia na mídia |
| 4. Fila de sincronização | Falta | Só ações agendadas têm fila com aviso |
| 5. Palavra ONIRA | Falta | O detector ainda espera "ONI". Trocar exige medir com a sua voz (frente de voz) |
| 5. Controlador único de voz | Pronto | docs/VOZ.md |
| 6. Catálogo de capacidades | Feito agora | Capacidades com estado real, mais 47 ferramentas de fora com motivo e licença |
| 7. MCPs e soluções grátis | Parte | Todas as citadas foram avaliadas, menos a "Skill UI Reverse Engineering", que não identifiquei. Descoberta periódica: já existe a tarefa semanal Evolution |
| 8. Roteador e cotas | Parte | Ordem, reserva e consumo prontos. Hora de renovação da cota: falta, e nem todo serviço informa |
| 9 e 10. Projetos citados | Feito agora | docs/evolucao/FERRAMENTAS.md |
| 11. Comandos | Pronto | Criar, editar, ensaiar. Falta sinônimos por comando |
| 12. Notificações | Falta | Duplicidade do WhatsApp não investigada nesta frente |
| 13. Botão flutuante | Falta | O código existe e depende do Controle de tela. O sumiço precisa ser visto no tablet |
| 14 e 15. Empresas | Pronto | Módulo Business. Pesquisa pública automática de perfis: falta |
| 16. Primeira instalação | Falta | Sem cartões de apresentação |
| 17. Quanto ela sabe | Feito agora | "Quanto conhecimento você tem" responde com números contados |
| 17. Legislação | Falta | Só DAS e MEI. CDC, LGPD e trabalhista não entraram |
| 18. Imagem e vídeo | Parte | Teste da NVIDIA. No computador não cabe |
| 19. Modo Claude | Parte | Funciona por ferramentas do tablet. Conferir se carrega as skills exige a conta real |
| 20. WhatsApp e 15 dias | Parte | Comando WhatsApp pronto. O programa de 15 dias não começou |
| 21. Aprendizagem | Pronto | Evolution, com teste antes de guardar |
| 22. Licenças | Feito agora | Licença de cada ferramenta lida no repositório oficial |
| 23. Conhecer a si mesma | Feito agora | Manual próprio, docs/MANUAL.md |
| 24. Desempenho | Pronto | Trava de desempenho no CI. Manual lido só no primeiro uso |
| 26. Testes de aceitação | Parte | Os que dependem do tablet continuam por fazer |
| Pluggy e Google | Feito agora | docs/FONTES.md. **Depende** das suas autorizações |

## Ordem sugerida
1. Publicar este ramo e testar volume e voz sem internet no tablet.
2. Palavra ONIRA, botão flutuante e notificações repetidas (tudo no tablet).
3. Legislação com fonte oficial e primeira instalação.
4. Programa de 15 dias do WhatsApp.
