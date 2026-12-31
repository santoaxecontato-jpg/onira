# Código de terceiros embutido

Regra: só o registro oficial do npm, versão exata, sem rodar scripts do pacote; arquivos copiados sem alteração; este registro atualizado junto. Obtido em 31/12/2026.

## Plyr 3.8.5 (MIT)
- Oficial: https://github.com/sampotts/plyr · https://www.npmjs.com/package/plyr
- Publicado em 06/10/2026. Etiqueta `v3.8.5` = commit `de3eeb6b60fbcb592a5961731183be7f603b5ddf`, igual ao `gitHead` do pacote.
- Integridade do pacote: `sha512-SqGU1s76fq4lI8ABYhi1uxwrcLGYqmyiMazFAUIOQKKwt6S7FfflEMljLaM3SV8HUUb1KdZ04FY/SNFRpPZHUw==`
- Junto no arquivo minificado: loadjs e rangetouch (MIT).

## hls.js 1.7.4 (Apache-2.0)
- Oficial: https://github.com/video-dev/hls.js · https://www.npmjs.com/package/hls.js
- Publicado em 28/10/2026 (a 1.7.5, mais nova, não foi usada). Etiqueta `v1.7.4` = commit `142fcab1fd0de99beafb0e1b07102ec674a9ddf9`, igual ao `gitHead`.
- Integridade do pacote: `sha512-3GlxGdPvT2YHvQYOt+yOzT/DEior/qJVNIylHA77kgeoBTdQQqi70GwefNEUmHQeNGyjC8U62+bruqW/Tpm+tg==`

## Conferências feitas
- sha512 do arquivo baixado igual ao do registro, nos dois.
- Assinatura do registro npm (ECDSA) verificada com a chave pública do registro, nos dois.
- Comprovante de origem (SLSA) aponta para o repositório oficial e o mesmo commit; o resumo dele bate com o pacote. A cadeia do Sigstore **não** foi verificada: `npm audit signatures` precisa de um endereço bloqueado neste ambiente.
- `npm audit`: nenhuma vulnerabilidade.

## Arquivos embutidos (sha256)
| Arquivo em `assets/vendor/` | sha256 |
|---|---|
| `plyr-3.8.5/plyr.min.js` | `3861802c6e5e46c0acc104a5ecec761c2992a7e93a685fab349004c44436410a` |
| `plyr-3.8.5/plyr.css` | `b5b0b0d4a4042361e89378924d82120994b4f9e3193508e6c0f6d15754f80259` |
| `plyr-3.8.5/LICENSE.md` | `3092a30a4ded08145e3745173479f476ab47290334980cbeeb62f5d451d49850` |
| `plyr-3.8.5/plyr-icones.js` | `eca965d3b837f0e40d223d76438ab58fee2e4acdd2a597705e8e472432a30cae` |
| `hls.js-1.7.4/hls.min.js` | `cfc70cc9e9fc63d071919e087670abc760c8fd1bc889b88588026e4d22193bbe` |
| `hls.js-1.7.4/LICENSE` | `ca8773cf798c7ed997d4dd7c8e23c348699f8d5b7462636694cc14de6cda12db` |

`plyr-icones.js` é gerado aqui: o `dist/plyr.svg` original (sha256 `83469ecb0b22dfd7729d38cc2979d4be1f81deefe5aa4dae5a326a34b9ca7020`) dentro de uma variável, porque a página não pode buscar o arquivo.

## Revisão do código embutido
Por busca de padrões nos arquivos distribuídos e leitura das partes do código-fonte do Plyr ligadas a rede e a texto na página. Não é auditoria linha a linha dos arquivos minificados.

| O que se procurou | Plyr | hls.js |
|---|---|---|
| `eval`, `new Function`, `document.write`, `sendBeacon`, `WebSocket`, cookies | nada | nada |
| Rede | endereços de CDN (ícones, vídeo vazio), YouTube, Vimeo, anúncios (aniview, Google IMA) e carregador de script | XHR/fetch para os endereços da transmissão |
| Armazenamento | `localStorage` | nada |
| Outros | `innerHTML` com o nome da faixa de legenda no menu | pode criar Worker |

O que foi desligado em `onira-video.js`:
- Plyr: `loadSprite:false`, `iconUrl:''`, `blankVideo:''`, `storage` e `ads` desligados. YouTube e Vimeo não são alcançados (só recebe `<video>` e `<audio>` criados por nós). A lista de ajustes tem só velocidade, sem o menu de legendas.
- hls.js: sem Worker, sem DRM, sem intervalos publicitários, sem direcionamento de conteúdo e sem legendas vindas da transmissão (o nome delas é texto de terceiros). Consequência: legenda embutida em HLS não aparece.
- Sem telemetria encontrada em nenhum dos dois. O teste mostra que, em uso, nenhum pedido sai além do link aberto.

## Para atualizar
`npm pack <pacote>@<versão> --ignore-scripts` em pasta vazia, repetir as conferências, trocar a pasta (o número está no caminho), atualizar os dois caminhos em `onira-video.js` e esta página, e rodar `node qa/onira/video.mjs`.
