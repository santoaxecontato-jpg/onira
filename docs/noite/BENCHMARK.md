# Benchmark da ONIRA (frente Research & Benchmark)
Consulta: 30/12/2026. Código lido: `84dd1ee` (12.0.215), só leitura. Chamadas web usadas: 20 de 20.

**Como ler.** Uma afirmação sobre um concorrente vale só com fonte `[n]` (lista no fim). "NV" = não verificado: não abri página oficial, então não digo se tem ou não. Sobre a ONIRA, "código" quer dizer lido no código e "JVM" quer dizer executado por mim aqui no Linux. Nada foi testado no tablet, no Windows nem no Android.

---

## 0. Antes das propostas: defeito grave achado na 215
**A área de empresas não consegue ligar.** `Sistema` e `Business` registram uma ferramenta com o mesmo nome, `diagnostico`, e textos diferentes. `ToolBook.add` recusa nome repetido com exceção.

- Ordem real: `CoreDevice` (linha 44) registra `Sistema` primeiro. Depois o construtor de `BusinessLink` (linha 53) chama `learnField(z)`, que lança `Ferramenta repetida: diagnostico`.
- Como o construtor falha, `BusinessLink.shared` nunca é preenchido. Pela leitura do código, isso derruba as ações `biz_*` da tela Empresas e as perguntas de empresa por voz; o erro fica só no Relatório de erros ("empresas").
- Pior: no trabalho de hora em hora (`BusinessLink.java`, linha 174), `get(c)` roda numa thread própria, **fora** do `try`. Exceção não tratada ali pode fechar o aplicativo inteiro. É leitura de código, não reproduzi no Android. Vale pôr o `get` dentro do `try` mesmo depois de corrigir o nome.
- Prova (JVM, na mesma ordem do app): `FALHOU: java.lang.IllegalStateException: Ferramenta repetida: diagnostico`, com 1 área ligada em vez de 2. Comparei todos os nomes de `Sistema`, `Guia`, `Velocidade` e `Business` com a lista base: este é o único repetido.
- Por que passou: `qa/business` testa `Business` sem `Sistema`, e `qa/core` testa `Sistema` sem `Business`. `AgentDeviceTest` não cita empresas.
- Correção sugerida à frente Business: trocar para `diagnostico_empresa` em `Business.java` (linhas 24, 85 e 145; conferir também `Doctor.java` 76 e 77) e criar um teste que registre **todas** as especialidades juntas, na ordem do app.
- Falta confirmar no tablet: abrir Ajustes, Relatório de erros, e procurar "empresas".

---

## 1. As 5 propostas (alto impacto, baixo risco, custo zero)
Conferi no código que nenhuma existe. Passei 21 frases pelo interpretador real, com as especialidades `Sistema` e `Guia` ligadas e, em outra rodada, com `Business`. As frases abaixo caem todas em "vai para a IA".

Ordem sugerida: 1, 2, 3 (mesmos arquivos), depois 4 e 5 (independentes).

### 1. Agendada nunca some em silêncio
**Problema (código).** Em `Sched.Fire.onReceive`, se a ONIRA está ocupada, há 5 novas tentativas de 2 em 2 minutos. Quando a última falha, a função retorna **antes** de `armAll`: a ação diária deixa de tocar até o app ser aberto de novo, o tablet reiniciar ou alguém salvar outra ação. Se o tablet estava desligado na hora, `armAll` marca só a próxima vez e ninguém avisa. Uma ação de "uma vez" perdida continua "ligada" para sempre.
**Referência.** O Zapier deixa filtrar execuções por situação e repetir as que falharam; a repetição automática é só dos planos pagos [4]. O Home Assistant explica em qual passo ou condição uma execução parou [5].
- **Arquivos:** novo `core/Missed.java` (regra pura: dado o último horário previsto, o último executado e agora, diz "rodou", "perdida" ou "tentar"); `Sched.java` (rearmar sempre, guardar `last_due` e `last_ran`, incluir a perdida em `results`).
- **Pronto quando:** depois da última tentativa o próximo horário está marcado; cada perda vira um aviso com horário e motivo ("não rodou às 7h: o tablet estava desligado"); a de "uma vez" perdida é desligada. Nada é executado com atraso sem pedir: o aviso oferece "Fazer agora".
- **Teste:** `qa/core/.../MissedTest.java` com ocupado 6 vezes, desligado por 3 dias, ação de uma vez vencida, relógio adiantado e atrasado. Deve falhar com a regra atual. A parte de `AlarmManager` só se prova no CI ou no tablet.

### 2. Agendar por dia da semana e dia do mês
**Problema (JVM e código).** "Todo dia às 7h" funciona sem IA. "Toda segunda às 9h…", "toda segunda e quinta…" e "todo dia 5…" vão para a IA. Lá é pior: `AgentTools` (caso `agendar`) transforma qualquer repetição desconhecida em **todo dia**. A pergunta de confirmação mostra "todo dia", mas quem responde rápido aceita errado.
**Referência.** O Gemini agenda por texto livre, com exemplos diários, semanais e mensais, e aceita até 10 agendamentos ativos [1]. No ChatGPT, tarefas agendadas não estão no plano gratuito [2]. A ONIRA já aceita 30.
- **Arquivos:** novo `core/Repeat.java` (lê a frase, calcula o próximo horário e escreve em português: "toda segunda e quinta"); `Interpreter.later`; `Sched.save` e `Sched.next`; caso `agendar` em `AgentTools`. Em `nexus-v13.js` (linhas 396, 491 e 507), a lista de repetição precisa conhecer o valor novo; sem isso, editar pela tela volta para "todo dia".
- **Pronto quando:** as três frases viram agendamento sem IA; repetição que ninguém entende gera pergunta, nunca "todo dia"; ações já guardadas continuam iguais; dia 31 em mês curto usa o último dia, e a confirmação diz isso.
- **Teste:** frases novas em `qa/core/frases-dev.tsv`; `RepeatTest` com virada de mês, de ano e 29 de fevereiro; em `ui-smoke.mjs`, editar e salvar sem perder os dias.

### 3. Ver, pausar e cancelar agendadas por voz
**Problema (JVM).** "Quais são minhas ações agendadas", "cancele a ação agendada das 7h" e "por que não rodou a ação das 7h" vão para a IA, e não há ferramenta para ela usar: só existe `agendar`. O painel falado diz apenas quantas existem.
**Referência.** O Gemini tem tela única de agendamentos com pausar, retomar, editar e excluir, e aceita mudança por conversa [1].
- **Arquivos:** `core/ToolBook.java` (dois contratos: `agendadas`, que só lê, e `agendada_mudar`, com `op` e `qual`); `Interpreter.java`; `CoreDevice.java` e `AgentTools.java` (ponte para `Sched.list`, `save` e `delete`).
- **Pronto quando:** a lista falada traz hora, repetição e pedido; duas ações parecidas geram a pergunta "qual delas?"; excluir pede o sim; pausar não pede e pode ser revertido por voz; "por que não rodou" usa o registro da proposta 1.
- **Teste:** `CoreTest` com agenda simulada: nenhuma, uma, duas iguais, pausada, nome mal ouvido. Prova de segurança: "cancele tudo" não apaga nada sem o sim.

### 4. "O que faz a rotina…?" e ensaio sem executar
**Problema (JVM).** "Quais são minhas rotinas" responde só os nomes. "O que faz a rotina modo trabalho" vai para a IA, que não tem os passos.
**Referência.** O Home Assistant mostra cada execução passo a passo e permite rodar só as ações para achar o erro [5].
- **Arquivos:** `core/Routines.java` (novo `describe(nome)`, sem somar uso, ao contrário de `steps`); `core/Core.java` (junto das ordens de rotina já existentes).
- **Pronto quando:** a resposta lista os passos na ordem, com as condições em português, e diz o que falharia agora por falta de permissão. "Ensaie a rotina X" faz o mesmo e termina com "não executei nada". O contador de usos não muda.
- **Teste:** `CoreTest` com ambiente que **reprova se qualquer ferramenta for chamada** durante o ensaio; casos de rotina inexistente, desativada e com condição de bateria.

### 5. Contas, porcentagens e datas sem IA
**Problema (JVM).** "Quanto é 15% de 230", "48 vezes 12" e "quantos dias faltam para 10 de março" vão para uma IA. Gasta cota gratuita, não funciona sem internet e pode errar. O quadro do projeto já registra (P-01) que o Gemini Flash-Lite errou o lucro em 3 de 3 testes e recomenda deixar conta no código.
**Referência.** O Home Assistant roda um conjunto fechado de frases 100% no aparelho, em menos de 1 segundo em equipamento simples; a versão lida não cita português [3].
- **Arquivos:** novo `core/Conta.java` (`BigDecimal`, sem avaliar código); contrato em `ToolBook`; chamada em `Interpreter.read1`, **depois** das especialidades, para não tomar "calcule o ROAS…" do Business.
- **Pronto quando:** 15% de 230 responde 34,50; 230 menos 15% responde 195,50; divisão por zero responde em português; vírgula e ponto de milhar no formato brasileiro; frase ambígua continua indo para a IA; a resposta repete a conta entendida, para quem só ouve.
- **Teste:** `ContaTest` com valores fixos; no relógio dos testes (05/01/2027), faltam 64 dias para 10 de março; mais 20 frases com número que **não** são conta ("abra o canal 15", "volume 30"), sem falso positivo; `qa/business` continua verde.

---

## 2. Matriz competitiva
Sim / Parcial / Não aparece na página lida / NV. A coluna ONIRA vem de código e docs do projeto.

| Critério | ONIRA | ChatGPT [2] | Gemini [1] | Claude [6] | Home Assistant [3][5] | Open WebUI [7] |
|---|---|---|---|---|---|---|
| Voz | Sim, português, interromper por voz ainda limitado (docs/VOZ.md) | Sim; com vídeo só pago | NV | NV | Sim, local; português não citado | Sim |
| Ordens sem IA e sem internet | Sim | NV | NV | NV | Sim | NV |
| Agendar pedidos | Parcial (ver 1 e 2) | Só pago | Sim, 10 ativos | NV | Sim (automações) | Sim, horário ou webhook |
| Explicar por que não rodou | Não | NV | Não aparece | NV | Sim | NV |
| Administrar o aparelho | Sim, com o sim da pessoa | NV | NV | NV | Casa, não tablet | NV |
| Contexto visual (ler a tela) | Sim, menos banco e senha | NV | NV | NV | NV | NV |
| Projetos | Sim, simples | Sim | NV | Sim, memória separada | Não se aplica | Pastas com contexto |
| Memória que a pessoa vê e apaga | Parcial: tela sim, voz não | Limitada no grátis | NV | Sim, por tela e conversa; pausar e zerar | Não se aplica | Lembra; ver e apagar NV |
| Aprendizagem de frases novas | Sim (Evolution, com o sim) | NV | NV | NV | Frases cadastradas | NV |
| Integrações | Poucas e só leitura | Plugins em todos os planos | Apps conectados | NV | NV | Ferramentas e MCP |
| Custo | Zero; pago bloqueado | Grátis e pagos | A página não diz | Memória também no grátis | A página não diz | NV |

Outros lidos: **Zapier** [4], histórico filtrável e repetição manual de erros no grátis. **n8n** [8], edição gratuita não inclui projetos nem compartilhamento; pastas e depuração exigem registro por e-mail. **Trello** [9], grátis com até 10 quadros, vencimentos e 250 automações por mês, sem IA. **Samsung** [10], Modos e Rotinas no formato "se… então…", com sugestões prontas; a página não cita histórico. **Bling** [11], planos de R$ 60 a R$ 1.250 ou mais por mês, no pagamento anual, com assistente por créditos e conexão MCP com ChatGPT, Claude e Gemini.

**Não verificados (NV em tudo):** Microsoft Copilot, a Bixby em si, a troca do Google Assistente pelo Gemini, Make, Notion, ClickUp, Monday, Odoo, Power BI, Looker Studio, HubSpot, RD Station e plataformas de agentes colaborativos. O limite de 20 chamadas acabou antes. Não preenchi de memória. A página de tarefas agendadas da ajuda da OpenAI não abriu; usei a de planos.

### Critérios sem comparação justa
- **Velocidade:** só achei número do Home Assistant [3]. A ONIRA tem medidor próprio (`Lat`, `Velocidade`), mas falta medida do VAIO.
- **Acessibilidade e clareza das configurações:** nenhuma página lida trata disso.

---

## 3. A ONIRA hoje
**Já tem e não precisa refazer:** núcleo de regras sem IA com recibo por passo; confirmação por nível de risco; desfazer brilho e volume; rotinas ensinadas por voz; diário do tablet que separa causa de hipótese; troca automática entre IAs gratuitas; exportação dos dados da tela em JSON; relatório do dia sem IA; catálogo único de ajustes; "movimento reduzido" respeitado nas telas.

**Pode melhorar, além das 5:**
- Esquecer por voz: "esqueça que preciso de velas" e "o que você sabe sobre mim" vão para a IA (JVM), embora a tela já liste e apague.
- Concluir tarefa por voz não existe (JVM), e tarefas não têm data (código).
- Velocidade da fala é fixa em 1,08 (`Mouth.java`, linha 74), sem ajuste.
- Há textos de 8 e 9 px em `index.html` e `nexus-v13.js`: pequenos para um tablet de mesa. Recado para a frente de interface.

**Diferenciais reais (e o limite de cada um):**
1. Age no próprio tablet, confere o resultado e diz quando não conseguiu. Verifiquei isso só na ONIRA; não provei que os outros não fazem.
2. O mesmo pedido mistura passo sem IA e pergunta para IA, sem mandar dado pessoal do passo já feito.
3. Números de empresa com regra própria: não soma fontes e diz quando falta dado. **Hoje depende de corrigir o item 0.**
4. Custo zero com bloqueio de serviço pago no código, não só na intenção.

---

## 4. Propostas classificadas
Impacto, complexidade e risco: B baixo, M médio, A alto. São julgamento meu, não medida. Todas têm custo zero e nenhuma pede biblioteca nova.

| Proposta | Impacto | Complex. | Segurança | Desempenho | Dependências | Viável agora | Benefício comercial |
|---|---|---|---|---|---|---|---|
| 0. Corrigir `diagnostico` repetido | A | B | risco B | nenhum | frente Business | Sim | A: sem isso não há módulo para mostrar |
| 1. Agendada nunca some | A | M | melhora | nenhum | `Sched` | Sim | M: confiança |
| 2. Dias da semana e do mês | A | M | risco B, com o sim | nenhum | 1; tela em uso por outra frente | Sim | M: relatório toda segunda |
| 3. Agendadas por voz | A | M | excluir pede o sim | nenhum | 1 e 2 | Sim | M |
| 4. Explicar e ensaiar rotina | M | B | melhora | nenhum | nenhuma | Sim | M: boa demonstração |
| 5. Contas e datas sem IA | A | M | melhora: menos dado sai | melhora | nenhuma | Sim | M: preço e desconto na hora |
| 6. Esquecer e consultar memória por voz | M | M | melhora | nenhum | dados estão na página, não no núcleo | Depois | B |
| 7. Velocidade da fala ajustável | M | B | nenhum | nenhum | `Mouth`, `onira-sistema.js` | Reserva | B; ajuda acessibilidade |
| 8. Tarefa com data e "concluir" por voz | M | M | risco B | nenhum | página e cópia para o núcleo | Depois | M |
| 9. Ler Bling pela conexão MCP oficial | NV | A | chave e conta novas | nenhum | plano pago do Bling e termos | Não agora | A, se o plano já existir |

Se uma das 5 travar, a 7 é a melhor troca.

---

## 5. Descartadas de propósito
| Ideia | Por que não |
|---|---|
| Rodar modelo de linguagem ou Whisper no tablet | docs/VOZ.md já mediu lentidão no PC de 2 núcleos e descartou os dois lugares |
| Trocar a voz pelo Speech-to-Phrase | português não aparece na página [3], e a ONIRA precisa de ditado livre |
| Instalar n8n ou Open WebUI no PC | outro servidor ligado o dia todo, para um só usuário |
| Editor visual de automações com blocos | pesado para a tela e a GPU; falar é mais rápido. A proposta 4 entrega a clareza |
| Quadro kanban completo, estilo Trello | refaz um produto pronto; a ONIRA só precisa de poucas tarefas com data |
| Painel com muitos gráficos ao vivo | GPU fraca, e o Business já mostra os números que importam |
| Criar CRM ou ERP próprio | o Bling já é a fonte; duplicar cria número divergente |
| Repetir sozinha a ação perdida, horas depois | pode enviar ou mudar algo fora de hora; avisar e perguntar é mais seguro |
| Vários agentes conversando entre si | gasta cota gratuita; o Conselho sob pedido cobre o caso |
| Loja de plugins de terceiros | abre porta para código não conferido |
| Vídeo ao vivo com IA | consumo de cota, calor e privacidade |

---

## 6. Fontes
Consultadas em 30/12/2026. "Cópia" é a data da cópia guardada que a ferramenta entregou; a página pode ter mudado depois. O texto chegou resumido pela ferramenta: confira na página antes de usar em material público. Nenhuma citação literal foi usada.

1. Gemini, agendamentos: https://support.google.com/gemini/answer/16316416?hl=en&co=GENIE.Platform%3DAndroid (cópia 05/12/2026)
2. ChatGPT, planos: https://chatgpt.com/pricing/ (cópia 15/12/2026)
3. Home Assistant, Speech-to-Phrase: https://www.home-assistant.io/blog/2025/02/13/voice-chapter-9-speech-to-phrase/ (texto de 02/2025, cópia 26/12/2026; idiomas podem ter aumentado)
4. Zapier, repetir execuções: https://help.zapier.com/hc/en-us/articles/8496241726989-Replay-Zap-runs (vale para os Zaps clássicos)
5. Home Assistant, automações com problema: https://www.home-assistant.io/docs/automation/troubleshooting/ (cópia 29/12/2026)
6. Claude, memória e busca: https://support.claude.com/en/articles/11817273-use-claude-s-chat-search-and-memory-to-build-on-previous-context
7. Open WebUI, funções: https://docs.openwebui.com/features/ (cópia 30/12/2026)
8. n8n, edição gratuita: https://docs.n8n.io/hosting/community-edition-features/ (cópia 29/12/2026)
9. Trello, preços: https://trello.com/pricing (cópia 29/12/2026)
10. Samsung, Modos e Rotinas: https://www.samsung.com/us/support/answer/ANS10002538/ (cópia 29/12/2026)
11. Bling, preços: https://www.bling.com.br/planos-e-precos (cópia 30/12/2026)
