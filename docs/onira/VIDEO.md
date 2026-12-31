# Reprodutor de vídeos da ONIRA

Pedido do Lucca em 31/12/2026. Código: `assets/onira-video.js`, `Videos.java`, `core/VideoLink.java`. Terceiros: `docs/onira/TERCEIROS.md`.

## Comparação (31/12/2026)

Tamanho = arquivo minificado do pacote no npm (entre parênteses, comprimido). "Nenhum aviso" quer dizer que `npm audit` e a busca não acharam; não prova que não exista falha.

| Opção | Licença | Tamanho | Manutenção | Segurança | Acessibilidade e peso no VAIO |
|---|---|---|---|---|---|
| **Plyr 3.8.5** (escolhido) | MIT | 114 KB (33 KB) + 33 KB de estilo | **Descontinuado**: o projeto avisa que só recebe correções de segurança e indica o Video.js 10. 3.8.5 saiu em 06/10/2026 | Nenhum aviso para a 3.8.5; publicado pelo GitHub Actions com comprovante de origem | Botões com nome, teclado, legendas; leve |
| Video.js 8 | Apache-2.0 | 692 KB (202 KB) | 8.x antigo; a linha nova é a 10 | Já teve XSS (CVE-2021-23414, corrigido na 7.14.3) | Boa; pesado para este aparelho |
| Video.js 10 | Apache-2.0 | em módulos, precisa de montagem | Muito ativo, seis versões entre 20/11 e 17/12/2026 | Nenhum aviso achado | Projeto novo; reavaliar quando assentar |
| Media Chrome 4.19 | MIT | 178 KB (43 KB) | Ativo (Mux) | Nenhum aviso achado | Boa; componentes, mais trabalho de montagem |
| Vidstack 1.15 | MIT | vários arquivos | Equipe foi para o Video.js 10 | Nenhum aviso achado | Boa; montagem maior |

| Formatos de transmissão | Licença | Tamanho | Situação |
|---|---|---|---|
| **hls.js 1.7.4** (escolhido, só `.m3u8`) | Apache-2.0 | 624 KB (189 KB) | Ativo; sem avisos publicados no GitHub. Carregado só quando há `.m3u8` |
| dash.js 5.2 | BSD-3-Clause | 801 KB (232 KB) | Ativo. Não incluído |
| Shaka Player 5 | Apache-2.0 | 966 KB (323 KB) | Ativo. Não incluído |

**Por que Plyr:** um arquivo pronto, pequeno, sem montagem, fácil de revisar. O custo é o aviso de descontinuação: se sair falha sem correção, a saída é o `<video>` com controles do próprio Android (o componente já funciona assim se o Plyr não carregar) ou o Video.js 10.
**Por que não DASH:** é raro em links comuns e custaria quase 1 MB. O aplicativo avisa e oferece abrir fora.

## Formatos

| Formato | No tablet |
|---|---|
| MP4/M4V/MOV com H.264 e AAC, WebM (VP8, VP9, Opus), 3GP | O próprio WebView toca |
| MP3, M4A, AAC, OGG, Opus, WAV, FLAC | O próprio WebView toca (anexos e links) |
| HLS `.m3u8` por link https | hls.js. WebViews novos também tocam HLS sozinhos, mas isso depende da versão |
| MKV, MOV, H.265 | Tenta tocar; depende do que vem dentro e do aparelho. Se falhar, mensagem. Áudio AC3/DTS em MKV pode tocar mudo sem erro: use "Abrir em outro app" |
| DASH `.mpd`, AVI, WMV, FLV, MPG, RMVB | Não toca. Mensagem e "Abrir em outro app" (Intent do Android) |

"Outro app" só resolve se houver um instalado que leia o formato (o VLC, gratuito, lê quase todos).

## De onde vêm os vídeos
- **Arquivos e criações da IA:** tocar em um vídeo na tela Arquivos, ou em "Abrir" no card de um vídeo pronto, abre o reprodutor (`file_open`). Legenda: arquivo `.vtt` com o mesmo nome ao lado.
- **Anexos:** tocar na miniatura do vídeo ou áudio ao lado do campo de texto.
- **Links:** endereço https que termina em extensão de vídeo, aberto pela tela (`open_url`). Por voz ou texto também ("assista https://…mp4").
- **Por pedido:** "reproduza o último vídeo", "abra o vídeo aniversário", "o vídeo que eu gravei", "que vídeos eu tenho", "feche o vídeo". Regras em `core/Assistir.java`; quem procura e abre é `AgentTools.video` (`reproduzir_video`). `abrir_arquivo` com um vídeo usa o mesmo reprodutor.

## Segurança
- A página não recebe caminho de arquivo: recebe `/video/<código aleatório>`, atendido por `Videos.serve` (com trechos, para avançar).
- Rede: fechada como antes. Só enquanto um link está na tela o tablet deixa passar pedidos `GET` https para **o servidor daquele link** (`Videos.allows`). Endereços com número, `localhost` e nomes da rede de casa são recusados.
- Limites: se o servidor do link redirecionar, o WebView segue o redirecionamento sem perguntar de novo; transmissão que guarda os pedaços em outro servidor não toca; o servidor do HLS precisa liberar leitura de outra origem (CORS).
- Onde parou: só um código do nome e o segundo, no máximo 50, no armazenamento da página.

## Testes
`node qa/onira/video.mjs` (precisa de ffmpeg e Chrome) e `qa/onira/VideoLinkTest.java`. O Chrome do computador não é o WebView do tablet.
