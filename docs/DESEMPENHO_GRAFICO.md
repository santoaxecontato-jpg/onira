# Protocolo gráfico (obrigatório em toda mudança visual)

## O que de fato deixou o planeta rápido
1. **Ângulos em alta precisão no estágio de vértices.** Em GPUs Mali, `mediump` tem 16 bits: com a tela aberta há minutos, o giro avançava em degraus. Nunca calcule ângulo, tempo ou coordenada de textura em `mediump`. Guarde ângulos módulo 2π.
2. **Uma única tela WebGL** para planeta, anel, estrelas, pontos e nomes. Antes eram três telas sobrepostas e 837 desenhos 2D por quadro.
3. **Tudo sobe uma vez.** Malha, texturas e relevo vão para a placa na abertura. Por quadro mudam só números (ângulo, tempo).
4. **Nada de `backdrop-filter`, `filter` ou `background-position` animados** sobre área que se move. Anime só `transform` e `opacity`.
5. **Ritmo em divisores exatos de 60 Hz** (60 ou 30). Limites como 24 ou 40 viram 20 e 30 com trancos.
6. **Fora da tela, custo zero.** Outra página aberta, aba escondida ou app em segundo plano param o desenho; as tarefas continuam.

## Regras para componentes novos
- Elemento estático: desenhe uma vez e guarde. Elemento dinâmico: atualize só o que mudou (`setSurface` compara antes de enviar).
- Partículas: vetor fixo na placa; proibido criar objetos por quadro.
- Gráficos do painel: SVG estático. Cards: no máximo uma animação de entrada.
- Resolução adaptativa: 1,5 → 1,25 → 1 → 0,8 → 0,65; só no fim cai para 30 quadros.
- Transições principais: 460 a 720 ms. A animação nunca segura comando, resposta ou voz.

## Trava automática
`node qa/perf.mjs app/src/main/assets versao "" --limites` roda no CI e reprova acima de: 1,5 ms de JavaScript por quadro, 2 desenhos 2D por quadro, 12 repinturas/s, 40 reenvios à placa por fase, 40 MB de página, 6 s para o planeta aparecer. Não afrouxe limites para passar; corrija a causa. FPS desse teste não representa o tablet: use Ajustes › Desempenho › Medir desempenho.
