# Integração definitiva

Só depois de o Lucca confirmar que todas as frentes terminaram. Vai tudo em uma versão só.

1. Juntar o ramo com a `main` final. Rodar `python3 onira-business/ligar.py --conferir`; se algum encaixe mudou, ele para e diz qual.
2. `python3 onira-business/ligar.py`. Depois `qa/core/run.sh`, `qa/business/run.sh`, `qa/business/painel.py` e `qa/business/tela.py`.
3. Incluir `bash qa/business/run.sh` na etapa "Agent rules" de `android.yml`.
4. Enviar em um ramo `nexus-business`, que dispara a compilação e o Android emulado. Corrigir o que aparecer.
5. No emulado: cadastrar, escolher planilha, guardar, reiniciar e perguntar de novo; disparar a rotina diária.
6. Copiar `onira-business/robo/loja.yml` para `.github/workflows/`.
7. Levar as decisões de `PROGRESSO.md` para `docs/DECISOES.md`.

## Primeiro uso no tablet
Dizer: "cadastre a empresa Santo Axé"; "anote no cadastro da Santo Axé: segmento é loja virtual"; "cadastre a empresa SantoDrop"; "anote no cadastro da SantoDrop: segmento é produto digital"; "a campanha catálogo é do Santo Axé".

## O que o Lucca faz, porque envolve chave
- **Bling:** em developer.bling.com.br, criar um aplicativo novo, só para a ONIRA, com leitura de pedidos de venda, produtos, situações, canais de venda, contas a receber e contas a pagar. Link de redirecionamento: `http://127.0.0.1:53682/onira`. No tablet: Painel, Empresas, Bling, Conectar, depois Autorizar.
- **Nuvemshop:** primeiro caminho, o app Santo Axé Revenda (`docs/CONECTOR_ONIRA.md`). Alternativa, aplicativo sob medida (abaixo).
- **Banco:** baixar o extrato em .ofx e usar "Escolher arquivo".

## Nuvemshop por aplicativo sob medida (alternativa)
1. Painel da loja, **Aplicativos sob medida > Criar aplicativo sob medida**, nome "ONIRA leitura". Não existe no plano Começo; só quem tem acesso total (ou a permissão) vê.
2. **Perfis de acesso:** leitura de Produtos e de Pedidos. Salvar. Não mexer no ROBO DO BLOG nem no Santo Axé Revenda.
3. Abrir o aplicativo, **Revelar**, **Copiar token** (aparece inteiro uma vez).
4. Tablet: Empresas, **Aplicativo sob medida**: endereço ou número da loja, chave e seu e-mail. A ONIRA testa antes de guardar.
Robô do GitHub (opcional): segredos `NUVEMSHOP_LOJA`, `NUVEMSHOP_CHAVE`, `NUVEMSHOP_CONTATO`.

## O que a API exige (conferido em 29/12/2026)
- Base `https://api.nuvemshop.com.br/2025-03/{loja}`. Antes o código usava `/v1/`.
- A documentação atual pede `Authorization: Bearer`; o robô em produção usa `Authentication: bearer`. O tablet manda os dois. `User-Agent` com contato é obrigatório (sem ele, 400).
- Até 200 por página; 404 é lista vazia depois da última página. Por isso, lista vazia na primeira página confere `/store` para não confundir com loja errada.
- 2 chamadas por segundo, reserva de 40; 429 com `x-rate-limit-reset` em milissegundos. 401 chave; 403 permissão ou rede; 402 loja suspensa.
- Token não expira (até gerar outro ou desinstalar).
- IPs: a partir de 20/12/2026 os aplicativos do **Portal de Parceiros** precisam de lista de IPs (fonte: projeto de terceiro, não vista na documentação oficial; o app 59284 já tem o bloqueio, só redes GitHub e Google). Aplicativo sob medida, segundo a mesma fonte, fica de fora. Se vier bloqueio, a tela diz isso.
- Descobrir o número da loja pelo endereço lê a página pública (`LS.store`), **sem a chave**, e só vale se a chave abrir esse número. Não testado numa loja real.
- "Abra meus pedidos na Nuvemshop" só abre o app `com.nuvemshop.admin`. Nada é alterado na loja.

## Contratos
- `Specialty.read(frase, inteira)` devolve uma ação ou nada. Nada quer dizer que o fluxo antigo segue igual.
- Falta de dados: resposta começa com `SEM_DADOS: ` e vira passo pulado, nunca feito.
- Arquivos: `negocios`, `negocios.avisos`, `negocio.<id>` e `negocio.<id>.{produtos,pedidos,extrato}`, cada um com `.copia`.
- Robô: `negocios/<id>.json` no ramo `painel`, formato `onira-loja-1`.
- Mensagens da tela: `biz_*` (`biz_web` abre só páginas fixas). Chaves no cofre: `biz:*` (inclui `biz:revenda:<empresa>:url|chave`); nunca passam pela página.
- Dado de empresa não vai para IA nem para a exportação de habilidades.

## Voltar atrás
Desfazer o commit do passo 2. O resto fica parado e nenhum dado antigo muda.
