# Decisões
- 28/12/2026 Desenho único em WebGL; GLB e Three.js descartados (mesma malha, mais peso).
- 28/12/2026 Claude no PC pelo programa oficial, sem chave de API.
- 28/12/2026 Conversas antigas do Claude: pelo app do tablet, porque não há acesso oficial por programa.
- 29/12/2026 Funções saem do anel e vão para a superfície do planeta.
- 29/12/2026 Serviços pagos bloqueados por padrão; imagem e vídeo da NVIDIA só para teste pessoal.
- 29/12/2026 Transições principais 100 ms mais longas.
- 29/12/2026 Voz: Whisper da Groq primeiro, Android depois. Antes o NEXUS preferia o reconhecedor local do Android, o menos preciso.
- 29/12/2026 Faster-Whisper no PC e Silero VAD medidos e descartados (docs/VOZ.md).
- 29/12/2026 Claude responde em página do NEXUS por cima do app dele; a pessoa não troca de tela.
- 29/12/2026 Desinstalar é uma ferramenta completa: um sim, toque em OK e conferência. Ordem de IA em formato de código é executada, nunca mostrada.
- 29/12/2026 Conselho: até três inteligências gratuitas e uma síntese, só quando pedido (quatro pedidos do limite).
- 29/12/2026 Skills públicas de transcrição indicadas pelo Lucca: nenhuma instalada. Uma virou só um aviso de arquivo movido; as outras duas não puderam ser abertas para auditoria.
- 29/12/2026 NEXUS Core: pedidos entendidos por regras próprias rodam sem IA; o que não é entendido por inteiro vai inteiro à IA.
- 29/12/2026 Um passo só é dado como feito quando o estado do tablet confirma.
- 29/12/2026 Evolution: a IA professora só sugere frase e comando equivalente; bancada, sim da pessoa no primeiro uso e 6 consultas por dia.
- 29/12/2026: a ONIRA substitui o planeta, a pedido do Lucca, na mesma versão que leva o NEXUS Core. O planeta continua no aplicativo (Ajustes, Desempenho, Usar NEXUS). Regras visuais em `docs/onira/NEURAL_UI.md`; nomes que não podem mudar em `docs/onira/MANIFESTO.md`.
- 29/12/2026: a assistente atende por "ONI", não mais por "Nexus", a pedido do Lucca. "Nexus" no começo de um pedido escrito continua aceito, sem acordar a escuta.
- 29/12/2026: avisos entram e saem sozinhos (6 a 16 s; respostas, até 30 s e enquanto a fala durar). Pedido de autorização e formulário ficam até a pessoa decidir. Som "plop" gerado no aplicativo, com botão de desligar.
- 29/12/2026: pinça contraindo fecha, nesta ordem: detalhe, janela, aviso, lista, painel. Nunca decide uma autorização.
- 29/12/2026: "relatório do dia" e "dicas de melhorias" são montados sem IA, a partir de `dashboard.json`, `novidades/` e `dicas.json` do ramo `painel`. A análise das empresas é escrita pelo Claude fora do tablet; os números das campanhas são lidos na hora.
- 29/12/2026: ONIRA Business entra como especialidade do Core, na mesma versão que junta todas as frentes (pedido do Lucca). Decisões dessa frente:
  - Especialidade do Core, não segundo cérebro.
  - Receita da plataforma de anúncio nunca entra como venda confirmada, nem é somada entre plataformas.
  - Falta de dado é dita. Nenhum indicador é estimado em silêncio.
  - Um resultado é um caso; orientação geral exige três casos em pelo menos duas empresas ou períodos.
  - Clientes não são guardados, só totais.
  - Pergunta de empresa sem nome, com mais de uma cadastrada, pede o nome.
  - Pedido de aula curto: o modelo gratuito não respondeu ao longo.
  - Santo Axé vende produtos físicos e é dona da CAMPANHA CATÁLOGO; SantoDrop é digital (Lucca, 29/12/2026).
  - Fontes de venda nunca são somadas: o pedido do site também entra no Bling. Vale a mais confiável para o período.
  - Nada sobe até todas as frentes terminarem; então vai tudo junto (Lucca, 29/12/2026).
  - Conexões só leem. Não existe no código comando de gravar no Bling ou na Nuvemshop.
  - Cada robô com seu próprio aplicativo no Bling, para um não derrubar a conexão do outro.
  - Extrato: guarda só a categoria. O texto do banco fica só nas saídas a classificar, sem números, e some quando é classificado. Texto de dinheiro que entrou nunca é guardado; entrada sem regra conta como venda provável, com aviso.
  - Compra de mercadoria pelo extrato é o que foi pago, não o custo do que foi vendido. Fatura do cartão aparece inteira.
  - "Quanto gastei com…" é respondido pela área de empresas quando cita uma categoria; antes, caía na pergunta sobre o consumo do próprio aplicativo.
- 29/12/2026: o robô da loja (`onira-business/robo/loja.yml`) só vai para `.github/workflows/` depois que o Lucca criar NUVEMSHOP_LOJA, NUVEMSHOP_CHAVE e NUVEMSHOP_CONTATO; antes disso falharia quatro vezes por dia.
- 29/12/2026: vitrine de notícias e vídeos à esquerda da tela inicial, a pedido do Lucca. O Discover do Google e a página inicial do YouTube não são abertos a outros aplicativos; por isso as notícias vêm dos feeds públicos dos jornais e os vídeos, dos canais que ele escolher. O que o YouTube e o Google recomendam por notificação entra junto, só na memória.
- 29/12/2026: tocar, segurar e arrastar um card para a esquerda esconde a vitrine; a aba na borda ou Ajustes traz de volta. A escolha fica guardada.
- 29/12/2026 (Protocolo Master e Capability Discovery, pedidos do Lucca):
  - Palavra mostrada na tela nunca é descartada; um só controlador da conversa (docs/VOZ.md).
  - O quadrado cancela a gravação; o microfone conclui e envia.
  - Conversa contínua alternada primeiro; interromper falando por cima fica para depois de medir o eco no TL10.
  - Mudar ajuste da própria ONIRA sempre pede o sim e é conferido (docs/SISTEMA.md).
  - Gravação de tela é nativa; nenhum aplicativo foi adicionado para isso.
  - Frentes coordenadas pelo ramo `coordenacao`.
- 29/12/2026 (pedido do Lucca, frente D-01):
  - Símbolo 3D fixo no centro. Substitui a regra de deslizar para o lado quando um card abria.
  - Neural Collapse é o padrão de sair de uma página com pinça (docs/onira/NEURAL_UI.md).
  - Tela ativa com a ONIRA aberta, ligada por padrão, com o recurso próprio da janela do Android. Solta sozinha com calor severo ou bateria em 5% ou menos.
  - Diário do tablet (`Vigia`, `core/Diary`): só números e estados, só no aparelho, 500 linhas. Causa registrada e hipótese nunca se misturam. O Android não informa se foi o botão ou a capa que apagou a tela.
  - Se o Android encerra o motor que desenha a página, a ONIRA reabre a tela em vez de cair junto.
  - Pedido do Lucca, 29/12 19:06: a animação do símbolo com a pinça na tela inicial (abrir e fechar a rede neural) está aprovada e não muda. Conferido contra a 12.0.187: mesmo curso com os dedos, mesma posição e tamanho, imagens iguais em quatro momentos da abertura.
- 29/12/2026: vitrine pede as notícias quando o Android se conecta e repete sozinha a cada 22 s enquanto estiver vazia. Antes, o primeiro pedido saía cedo demais e só um "voltar para a ONIRA" trazia os cards; com a tela sempre ativa, isso ficou raro.
- 29/12/2026 (pedido do Lucca, frente V-02):
  - Interromper dizendo "ONI" entra ligado para quem instalou o detector. Substitui a espera decidida no mesmo dia; a medida do eco no TL10 continua devida.
  - Sons próprios, nascidos de cálculo, disparados pelo acontecimento e nunca pelo clique.
- 29/12/2026 (pedidos do Lucca, 22h29 e 22h42):
  - Chat no destino Claude age no tablet pelo Claude Code do PC, com a conta principal. O app do Claude no tablet continua só para texto. Detalhes em docs/CLAUDE_TABLET.md.
  - Ajustes do Android: catálogo próprio (`core/Guia`), porque aplicativo comum não muda a depuração direto; precisa passar pela tela, com o sim. Desbloqueio de OEM, fontes desconhecidas, senhas e redefinição nunca são tocados.
  - "Ler" fala só a resposta, sem o título.
  - Nuvemshop: primeiro caminho é o app Santo Axé Revenda, por uma chave só de leitura; a chave que devolve os acessos das lojas não vai para o tablet. Aplicativo sob medida fica como alternativa.
  - Cerebras virou teste pago: fica desligada sem autorização de serviço pago. Entram Mistral e Cloudflare.
  - NEXUS Evolution cria correções sozinho em ramo próprio, com teste antes e depois; juntar e publicar continuam com o Lucca.
- 30/12/2026 Comando WhatsApp: resposta pela notificação do WhatsApp no tablet, base sem IA, dúvida ao Claude no PC. A IA paga da Nuvemshop foi pausada a pedido do Lucca.
- 30/12/2026 (pedido do Lucca): Ajustes com menu de categorias, busca e estados escritos; controle nunca aparece duas vezes, só atalho. Detalhes em docs/noite/CONFIGURACOES.md.
- 30/12/2026 (pedido do Lucca): a Agenda sai do lado da ONI e fica no Painel e em Produtividade. Dados, alarmes, ações agendadas e voz não mudam.
- 30/12/2026 (Operação Overnight, ramo `nexus-overnight`; relatórios em `docs/noite/`):
  - PC reconhecido pela chave pública, não pelo endereço nem pelo certificado. Token trocado a cada 7 dias e vencido com 90 dias sem uso (docs/CONEXAO.md).
  - Não há fila de tarefas para o PC: pedido que ficou sem resposta não começa sozinho horas depois.
  - Ação agendada perdida vira aviso com "Fazer agora"; nunca roda atrasada sozinha.
  - Repetição não entendida vira pergunta, nunca "todo dia".
  - Nome de ferramenta é único entre todas as especialidades; `TogetherTest` reprova repetição.
  - Apresentação para cliente nunca mostra custo, margem, lucro nem caixa.
  - Voltar para versão anterior a esta: pausar antes as ações semanais e mensais, que as antigas leem como diárias.
- 30/12/2026 (pedido do Lucca, franquia do GitHub esgotada em 3 dias): CI econômico. Documento sozinho não roda testes; envio novo no mesmo ramo cancela a rodada anterior; o Android emulado (metade do tempo) roda sempre na `main`, à mão, ou com `[android]` na mensagem. Detalhes em docs/ENTREGA.md.
- 30/12/2026 (pedidos do Lucca, 12h27):
  - Símbolo: o losango vira estrela; as metades, com um terço da profundidade, orbitam soltas só no repouso e fecham o logo em qualquer atividade. Verde e azul ao pensar ou executar. A marca (ícone, abertura, assinatura) não muda.
  - "Pensando…" aparece na legenda da barra de comando assim que o pedido sai.
  - Comandos na rede neural: só os que ele pediu ou ensinou. "Abrir loja" vem pronto e é editável. Nada liga o Comando WhatsApp sozinho.
  - Finanças: livro próprio, cifrado no tablet, sem IA em nenhuma conta. Pergunta e resposta com dinheiro ficam fora do histórico mandado às IAs. Lançamento manual nunca é fundido nem apagado sozinho; repetição só é apontada.
  - Pix por notificação: exceção pedida por ele à regra dos bancos. Desligado de fábrica, só nos aplicativos marcados, só a frase de Pix concluído. As telas dos bancos continuam proibidas.
  - Compromisso de cobrança leva nome e valor para a agenda, que sincroniza com a conta Google dele.
  - PDF lido no próprio tablet com pdfbox-android (Apache 2.0). Documento escaneado não é lido.
- 30/12/2026 (pedidos do Lucca, 14h49 e 15h13, ramo `nexus-22`): o símbolo é um só corpo 3D (estrela em malha com textura pronta, metades e luz no mesmo espaço e com profundidade). Céu, estrelas e rede ambiente são pintados uma vez e reaproveitados; nada é enviado à placa a cada quadro. A volta leva cerca de 10 segundos no relógio real, em qualquer velocidade de quadros, e o modo econômico também gira. A estrela ficou menor. Finanças ganhou botão na barra da tela inicial e atende por voz. Falta medir no VAIO.
- 30/12/2026 (pedido do Lucca, 17h59, ramo `nexus-propria`): a inteligência própria é a base e as externas são a reserva. O núcleo já lia todo pedido primeiro, mas não sabia conversar: "oi" e "quem é você" iam para fora. Entrou `core/Conversa`. Cortesia não conta como pedido resolvido na autonomia e não atrapalha "desfaz" nem "de novo". Rotina com nome de cumprimento ("boa noite") vale mais que a resposta pronta. Texto livre e conhecimento geral continuam precisando de IA externa.
- 30/12/2026 (pedido do Lucca, 19h09, ramo `nexus-anexos`): anexos ao lado do botão de enviar. Detalhes em docs/ANEXOS.md.
  - O arquivo é lido no tablet primeiro, inclusive foto e PDF escaneado (ML Kit, modelo dentro do aplicativo, sem custo). Muda a regra anterior, de que documento escaneado não era lido.
  - Extrato bancário nunca vai para uma IA, nem para responder pergunta: a conta é feita no tablet.
  - Nada entra em Finanças ou Empresas sem um sim; um sim só vale para o extrato inteiro quando nenhuma linha ficou em dúvida entre entrada e saída; as duvidosas ou parecidas com outras ficam de fora.
  - Anexo comum: uma autorização para usar a IA em nuvem, que pode ser retirada no menu do anexo. Com dado pessoal ou de dinheiro: pergunta a cada vez.
- 30/12/2026 (pedido do Lucca, 22h16, ramo `nexus-23`): Cloudflare Workers AI com Account ID e API Token em campos separados, teste real, diagnóstico por código de erro e trava da cota grátis em 9.000 de 10.000 neurons por dia. Só modelos sem exigência de plano pago; a permissão geral de serviços pagos não vale para ela. Detalhes em docs/PROVEDORES.md.
- 30/12/2026 (pedidos do Lucca, 21h23 e 21h24, ramo `nexus-saber`):
  - O que ela sabe de si mesma mora no aplicativo (`resources/onira/manual`) e é consultado antes de qualquer IA. Função nova entra no manual no mesmo envio.
  - Muda a regra dos bancos, só para leitura: extrato pelo Open Finance (Pluggy), com autorização e códigos digitados por ele. Tela de banco, senha, Pix e pagamento continuam proibidos.
  - Boletos do Gmail e do Drive por um script na conta dele, só leitura. O MCP do Google Workspace fica de fora: exige projeto no Google Cloud e, em teste, perde o acesso a cada 7 dias.
  - Wi-Fi sem internet conta como sem internet. Sem internet e sem o pacote de português, o reconhecedor do detector do nome assume.
  - Ollama e ComfyUI não entram: não cabem no computador atual.
- 31/12/2026 (revisões pedidas pelo Lucca, ramo `nexus-24`): auditoria do prometido e revisão da interface. Nenhuma regra mudou; o código passou a cumprir as que já existiam.
  - Conteúdo de arquivo só vai a uma IA com o sim, um por arquivo; extrato é recusado e segue pelo anexo. Barra de avisos e tela de bloqueio nunca são lidas; tela protegida também não é rolada.
  - "Outro compatível" conta como pago até ele marcar que é grátis.
  - Ações recomendadas dizem só o que fazem: a resposta ao agente fica guardada, sem canal de entrega.
  - "Medir desempenho" comparava o desenho com ele mesmo desde a troca do símbolo, e a página não vê o atraso da placa de vídeo. Agora mede a nitidez de hoje e um degrau abaixo, com os números do próprio Android (`FrameLog`). A nitidez automática só muda depois dessa medida no VAIO.
  - Voltar fecha o que está por cima, um de cada vez. Silêncio depois do nome volta a esperar o nome.

## 31/12/2026: rede sem a confirmação do Android conta como conectada
Na base-347 a ONIRA passou a recusar na hora os pedidos que precisam de IA quando o Android dizia "sem internet". Ela usava o selo VALIDATED do Android, que algumas redes Wi-Fi nunca recebem mesmo navegando normalmente, e o Lucca recebeu "sem internet" com internet funcionando. Agora só conta como sem internet quando não há rede nenhuma; se a rede existe mas não foi confirmada, ela tenta, e a falha real é tratada pela troca inteligente (Smart Fallback).

## 31/12/2026, 10h45: notificações nas Ações recomendadas, sem o texto
Pedido do Lucca: "pode sim, gravar em disco o remetente, o assunto, o prazo e o estado das mensagens do WhatsApp e das notificações, sem o texto, para elas entrarem nas Ações recomendadas. Só verifique se está em armazenamento infinito e se isso não vai sobrecarregar o aparelho, se for uma informação que possa se livrar faça uma limpeza após certo limite de dados ou prazo".
- Guarda: remetente, assunto classificado, prazo, estado, datas, identificadores e as decisões dele. Nunca o texto.
- Não era infinito: a Central já tinha teto de 200 cards, mas sem prazo. Agora os avisos do tablet têm teto próprio de 150 cards e 64 KB, saem 30 dias depois de encerrados (90 se abertos e parados) e a limpeza roda ao gravar. Detalhes em docs/SEGURANCA.md.
- Só entra mensagem comercial que pede algo, de aplicativos de mensagem e e-mail; em notícia e propaganda o título é o próprio conteúdo.
- Medido na JVM (não é o tablet): 10.000 avisos simulados deixam o arquivo em 56 KB, cerca de 2 ms por aviso.
- 31/12/2026 (decisão do Lucca, 10h36): respostas aos agentes vão para um repositório privado novo, só para isso, com uma chave fine-grained criada por ele só para esse repositório (Contents: leitura e escrita) e digitada no campo da ONIRA. Nas palavras dele: "Pode ter chaves sem expiração sim, só tem que estar oculto e protegido". A chave sem validade é aceita, fica só no cofre do app, nunca é mostrada, registrada em log ou enviada a IA. Detalhes em docs/acao/PONTE.md e docs/acao/PASSO-A-PASSO.md.
- 31/12/2026 (pedido do Lucca, "ela não conseguiu fazer imagem nem vídeo"): pedido claro de imagem ou vídeo ("faça uma imagem de…") chama a ferramenta direto, sem depender de um modelo escolher (`core/Criacao`). Pedido que depende da conversa ("disso", "minha loja") ou tem outro passo continua com a IA. O motivo da falha aparece inteiro no card, na resposta e em Ajustes. A foto na NVIDIA desiste em 90 s para não segurar a próxima ferramenta.

## 31/12/2026: modo só base
Pedido do Lucca, para testar o conhecimento da ONIRA sem consultar nada externo. A garantia é uma trava nos pontos de saída (core/SoBase), não só o roteamento. Vale para o pedido da frase, ou por 30 minutos quando ligado. Detalhes em docs/SISTEMA.md. Medido na JVM, não no tablet.
- 31/12/2026 (pedido do Lucca): reprodutor de vídeos próprio com Plyr 3.8.5 (descontinuado, só correções de segurança; escolhido por ser pequeno e fácil de revisar) e hls.js 1.7.4; DASH e AVI abrem em outro aplicativo. A rede da página só abre para o servidor do link em exibição (docs/onira/VIDEO.md).
- 31/12/2026 (pedido do Lucca, 12h33, ramo `nexus-24`):
  - Avisos podem ser lidos em voz alta no tablet ("leia meus avisos"), sem código e sem passar por IA. A leitura da barra pela tela continua bloqueada, porque ela iria para um modelo.
  - Pix avisado pelo banco entra sozinho em Finanças, com banco, valor, nome, data e hora, depois de liberado em Permissões.
  - Aba DNA em Empresas (`core/business/Dna.java`): as respostas do cadastro num lugar só, editáveis, com perigos, correções, próximos passos e pontos a favor. Cada conclusão diz se vem de número, do cadastro, se é hipótese ou se falta resposta.
- 31/12/2026 (pedido do Lucca, 15h31, ramo `nexus-25`):
  - Vídeo por pedido: "reproduza o vídeo…", "que vídeos eu tenho", "feche o vídeo" são entendidos sem IA (`core/Assistir`) e tocam no reprodutor próprio (ferramenta `reproduzir_video`, também oferecida às IAs). Antes só tocava ao encostar no arquivo, e nada dizia a ela que sabia tocar. YouTube segue no aplicativo dele.
  - Esperar pelo nome da assistente não pausa mais o vídeo; quando ela fala, o vídeo pausa e continua depois.
  - Regra do Lucca (15h56): todo pedido passa primeiro pela inteligência própria; outra IA só recebe o que ela não consegue mesmo fazer. Instalar, desinstalar, abrir e fechar aplicativo são sempre dela (`core/Aplicativos`), em qualquer jeito de falar, e um aplicativo que não está instalado não vai mais para uma IA. Falta o nome: ela pergunta e entende a resposta. Vale também dentro de um chat do Claude, mesmo com a fala ouvida com baixa confiança; excluir continua pedindo o sim.
  - Fechar (`fechar_app`): o Android não deixa um aplicativo encerrar outro. Ela pausa o que ele tocava e volta para a OFOM. Nenhuma permissão nova.
  - O comando "Academia" passa a ligar o modo só base (30 minutos, ou uma pergunta: "academia: …"). Antes a estrela só mostrava exemplos. Um comando criado pela pessoa com esse nome vale mais.

## 31/12/2026: OFOM e FOM
Decisão do Lucca: a empresa e a interface passam a se chamar OFOM; a assistente, FOM. O símbolo, as cores e as letras não mudam (assinatura em `docs/ofom/marca`). Nomes internos ficam como estão: pacote, chaves guardadas, arquivos `onira-*`, códigos `ONIRA1|` e `ONIRA2|`, ponte do PC e scripts do Google. Marca ainda sem parecer de advogado: usar só em desenvolvimento.
- 31/12/2026 (pedido do Lucca, 18h53, ramo `nexus-26`):
  - Toda ação no Android é da FOM, sem outra IA (`core/AcoesTablet` + `TabletLink`): print, bloquear, menu de energia, lanterna, silencioso, Não perturbe, tempo de tela, letra, rotação, avisos, copiar e colar, foto, arquivos pelo nome, contatos, mapa, relógio, tocar/escrever/rolar pelo que está escrito, página do aplicativo e informações.
  - Ordem para o tablet que nenhuma ferramenta cobre: ela diz que ainda não sabe, e não passa para outra IA.
  - Cada ação tem prova no Android emulado, pedida em palavras, com qualquer IA proibida e o efeito conferido no próprio Android (`acoesDoTablet`). Ação nova só entra com a prova dela.
  - Continuam com o sim: apagar, mover, renomear, esvaziar a lixeira, forçar parada, limpar cache, chaves das Configurações e toque em botão sensível. SMS, e-mail, ligação e compartilhar só abrem preenchidos: quem envia é a pessoa. Tela de banco: nem print, nem toque.
  - Nenhuma permissão nova. A tela da OFOM não recarrega mais quando muda a letra, o tema ou a divisão da tela.
- 01/01/2027 (pedido do Lucca, 1h27, ramo `nexus-27`): o Comando WhatsApp passa a propor. Antes, fora da base, a mensagem ia ao Claude do PC e, com o PC desligado, virava só "Responda você". Agora toda mensagem de cliente ganha resposta pronta, editável, com Enviar (cartão na OFOM, ou notificação com os botões quando outro aplicativo está na frente). "Abrir no WhatsApp" leva o texto já escrito para a conversa quando o número é conhecido. O envio automático da base fica desligado até ele pedir. O que ele responde a uma pergunta vira sugestão para a próxima igual.
- 01/01/2027 (ramo `nexus-28`): junção da nexus-26, da nexus-27 e das proteções do Guardião. Contato e texto copiado, quando quem pede é uma IA, precisam do sim; resposta do Comando WhatsApp, que traz nome de cliente, não volta à IA como conversa.
- 01/01/2027 (pedidos do Lucca, 13h45 e 13h49, ramo `nexus-29`):
  - Ensinar a FOM: a resposta enviada pelo cartão vale sempre, por 30 dias ou só daquela vez. O que ele ensinou vem antes da base, não some quando ela muda, reconhece a mesma pergunta em outras palavras (mesmas palavras de conteúdo; "não", "sem", "para", cor, medida e dia nunca são ignorados) e pode ser visto, corrigido e esquecido. Reclamação nunca ganha resposta guardada. O que veio do Claude sem marca continua preso à edição da base.
  - Pergunta de produto ("tem…", "quanto custa…") fora da base: a proposta é o link da busca da loja, nunca um preço.
  - Abrir origem: primeiro o toque da própria notificação, guardado na memória mesmo depois de ela sair da barra; depois o endereço do campo `link` do arquivo do painel (lista fechada de sites em `core/acao/Origem`); depois a página oficial; por último o aplicativo. Nunca um endereço lido do texto.
  - Empresas vindas prontas: `empresas/cadastro.json` no ramo `painel` do repositório particular (`core/business/Ficha`). Cria a empresa e preenche só o que está vazio; empresa apagada não volta. Dado real de empresa nunca entra no repositório público.
  - Finanças: cada lançamento tem empresa e canal de venda. Os canais são os do DNA. Um canal de uma empresa só define a empresa. Resumo, lista, relatório e planilha filtram por empresa e canal; o DAS continua do livro inteiro, porque o imposto é do CNPJ.

## 01/01/2027: promessa sem ação não encerra tarefa

- Pedido do Lucca: o que a OFOM disser que vai fazer, faz; se não conseguir, avisa.
- `core/Promessa`: resposta que só anuncia ("vou pesquisar", "aguarde") volta ao modelo para executar, no máximo 2 vezes; depois sai a frase "Não consegui fazer X porque Y". Vale também na conversa com o Claude do computador.
- `core/Pendencias`: vídeo e missão no computador ficam registrados; o fim (com sucesso ou motivo) entra na conversa que pediu, mesmo com o app reaberto, e só sai do registro quando a tela confirma.
- Split payment e reforma: a Academia entende a escrita torta da escuta e vai junto do pedido quando quem responde é uma IA.
- Prova: `bash qa/agente/run.sh` (AgentEngine de verdade, modelo simulado).
## 01/01/2027: vídeo não termina na primeira falha
Pedido do Lucca: "conferir se ele ainda consegue persistir (OFOM faz um vídeo) > não consegui na NVIDIA > aí tenta com outras IA que sabe que faz vídeo e entrega o vídeo. Ele tem essas ferramentas. Precisa conseguir e aí aprender o caminho que fez para isso."
- Conferido: com as chaves ligadas, só a NVIDIA tem vídeo grátis. A segunda saída é montar o vídeo no tablet com imagens grátis (docs/PROVEDORES.md). Nada pago entrou.
- A resposta diz qual caminho foi usado, e que o montado é animação de imagens paradas.
- Aprende o caminho com uma falha real seguida de uma entrega, por 7 dias. É uma exceção, só para vídeo, à regra de subir na ordem com 3 sucessos: repetir 3 vezes um pedido que demora minutos e já respondeu que não existe não ajuda.
- O vídeo segue em segundo plano, com card próprio; "Cancelar" no card para só o vídeo.
- 01/01/2027 Janela com campo de texto em uso não é fechada, escondida nem redesenhada por teclado ou atualização de fundo; o que chega espera o campo perder o foco (`NXui.later`). Vale para toda tela nova (teste: qa/onira/teclado.mjs).
- 01/01/2027 A FOM instala aplicativos pela Play Store com um sim que traz o nome, estuda o que fazem e aprende a trabalhar dentro deles (docs/APLICATIVOS.md). Antes ela só abria a loja. Compra continua fora.
- 01/01/2027 "Anote que…" vai para o aplicativo de anotações, com cópia na memória; senha e código ficam só na memória.
- 01/01/2027 A resposta a um pedido aparece só na legenda acima da barra e no chat. Não vira notificação, nem entra no histórico do sino.
- 02/01/2027 (Lucca): resposta enviada no WhatsApp pelo FOM ou pelo dono nunca é tratada como mensagem nova. Texto curto ("ok") só é reconhecido como nosso por 90 segundos, porque o cliente também escreve isso.
- 02/01/2027 (Lucca): modo só base entende, explica e usa os aplicativos sem provedor. Quando não sabe, diz quanto falta para o modo acabar e oferece sair; nunca sai sozinho.
- 02/01/2027 (Lucca): o que uma IA ensina sobre um aplicativo é guardado como passos conferidos, para a segunda vez não depender dela.
- 02/01/2027: nome sozinho reconhecido por cinco exemplos da voz do dono; só o formato do som fica guardado.
