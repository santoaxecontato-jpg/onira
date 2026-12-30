# NEXUS Android 12

Agente pessoal para tablet Android (alvo: VAIO TL10, Android 13; mínimo Android 10). Projeto privado.

## Como funciona
- **Tela única.** Marte é o início. Ao abrir Agenda, Painel, Aplicativos ou Arquivos, o planeta encolhe e o painel sai dele. Tocar no planeta volta.
- **Agente no tablet.** `AgentEngine` conversa com uma IA, escolhe uma ferramenta de `AgentTools`, observa o resultado e repete até concluir (máx. 16 passos ou 5 min, sempre com botão Parar). Comandos simples ("abrir YouTube", "agenda", "volume 40") rodam na hora, sem IA.
- **IAs dinâmicas.** `AiRouter` usa Groq, Gemini, NVIDIA, OpenRouter (só modelos gratuitos), Cerebras, um provedor compatível à escolha e a ponte do PC. Pedidos curtos vão primeiro às rápidas; textos e análises, às mais fortes. Se uma falha ou atinge o limite, passa para a próxima. O modelo é escolhido no catálogo atual de cada provedor.
- **Voz.** Conversa contínua: ouve, age, responde em voz alta e volta a ouvir. "Tchau" encerra.
- **Atualização.** Cada envio à `main` que passa nos testes gera uma versão, publicada em Releases depois de assinada. O tablet verifica a cada 4 horas e instala quando o NEXUS não está em uso.

## Proteções (no código, não na IA)
- Permissões especiais começam desligadas e são ativadas por quem usa, no Android.
- Enviar, comprar, publicar, excluir, instalar, aceitar termos, botões sem nome e qualquer toque em Configurações pedem autorização.
- Telas de banco, carteiras, gerenciadores de senha e diálogos de permissão não são lidas nem tocadas. Senhas nunca são digitadas pelo agente.
- Depois de ler tela, arquivo ou agenda, acessar endereços da internet exige autorização, para que um texto malicioso não leve dados embora.
- Exclusões vão para `NEXUS_Lixeira`. Chaves ficam criptografadas no Android Keystore e não chegam à página.
- O texto da tela ou do arquivo lido durante um pedido é enviado ao provedor de IA em uso.

## Configuração única
1. **Assinatura:** a chave (`NEXUS_ASSINATURA.txt`, formato `senha:base64 do PKCS12`) fica fora do GitHub. Cada envio à `main` gera uma pré-versão `base-N` sem assinatura; quem tem a chave assina com `ci/sign-and-publish.sh` e publica `v12.0.N`, que o tablet instala. Alternativa automática: gravar o conteúdo no segredo `NEXUS_SIGNING`. Sem a chave não há como atualizar o app instalado.
2. **Chave do tablet:** token fine-grained do GitHub, só neste repositório, `Contents: Read-only`. Colar em Ajustes > Atualização > Chave.
3. **IA:** adicionar pelo menos uma chave em Ajustes > Inteligências.

## Desenvolvimento
```bash
python3 qa/bridge_smoke.py        # ponte do PC
node qa/ui-smoke.mjs              # interface, com Android simulado
gradle :app:assembleDebug         # JDK 17, SDK 35
bash qa/device.sh                 # agente em emulador ou aparelho de teste
```
Ramos `nexus-*` compilam e testam sem publicar. A `main` publica.

A ponte do Windows está em `companion/`; o contrato do painel, em `INTEGRACAO_CLAUDE_MASTERBRAIN.md`. O OpenJarvis (Apache 2.0) serviu de referência de arquitetura (laço ReAct e proteção contra repetição); nenhum código dele foi incorporado.

> Documentação por assunto em `docs/`.

## Versão 13: decisões

- **Planeta (`nexus-gl.js`)**: uma única tela WebGL desenha planeta, faixas, estrelas e nomes. Malha, textura e relevo sobem uma vez para a placa; por quadro mudam só ângulos e tempo. A causa principal dos trancos era a precisão de 16 bits (`mediump`) das GPUs Mali: com o tempo aberto, o ângulo perdia posições. Os ângulos agora são calculados em `highp` no estágio de vértices.
- **GLB e motor 3D externo**: não adotados. Um GLB de esfera levaria à placa exatamente a mesma malha e texturas, somando um leitor de arquivo e um motor (Three.js) sem ganho.
- **Desenho anterior**: continua como reserva (sem WebGL, ou `nx-engine=classic`) e é usado pelo botão Medir desempenho para comparar no próprio tablet.
- **Claude no PC (`companion/nexus_claude.py`)**: executa o programa oficial `claude` com o login já feito no Windows; variáveis de API são removidas; aprovações usam `--permission-prompt-tool`. Nenhuma credencial é lida ou copiada.
- **Testes**: `qa/ui-smoke.mjs`, `qa/claude_hub.py`, `qa/bridge_smoke.py`, `qa/jvm`, `qa/perf.mjs` (medição comparativa; não representa o tablet).
- **Recuperação**: ramo `backup-12.0.131`.

---
**Código visível só para desenvolvimento.** Todos os direitos reservados: não há licença de uso, cópia ou redistribuição. Dados reais, painel, coordenação e versões assinadas ficam fora deste repositório.
