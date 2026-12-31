# Ferramentas avaliadas (30/12/2026)

Computador medido em 30/12/2026: i5-6200U (2 núcleos), 8 GB de memória, vídeo integrado HD 520, cerca de 9 GB livres no disco. Licenças lidas no arquivo de licença de cada repositório oficial, exceto as que dizem outra coisa. Este arquivo sai de `ferramentas.tsv`, a mesma lista que a ONIRA consulta.

| Ferramenta | Situação | Para que serve | Por quê | Licença |
|---|---|---|---|---|
| Vosk | em uso | ouvir o nome e entender fala sem internet | é o detector do nome, dentro do tablet | Apache 2.0 |
| Whisper | em uso | transcrever a fala com precisão | usado pela Groq, com chave grátis; sem internet não funciona | serviço da Groq |
| ML Kit | em uso | ler texto em foto e documento escaneado | funciona dentro do tablet, sem custo | termos do Google |
| Claude Code | em uso | trabalhar em arquivos e problemas difíceis | usa a sua assinatura, pelo programa oficial | programa da Anthropic |
| Playwright | em uso | testar telas e sites | usado pelos testes do projeto, não dentro do tablet | Apache 2.0 |
| Open Finance da Pluggy | pronta | trazer o extrato do banco, só leitura | espera você autorizar o banco e colar os códigos | serviço da Pluggy |
| Google Apps Script | pronta | ler boletos do Gmail e do Drive, e o conector da Revenda | espera você instalar o script na sua conta | termos do Google |
| Context7 | vale instalar | dar ao Claude a documentação atual das bibliotecas | leve e só para o Claude do computador; não acrescenta nada ao tablet | MIT |
| GenOffice | vale instalar | criar documento, planilha, apresentação e PDF no computador | tem comando para o Claude usar; é novo, então testar antes de confiar | Apache 2.0 |
| Semgrep | vale instalar | achar erro de segurança no código | roda de graça nos testes do projeto | LGPL 2.1 |
| Gitleaks | vale instalar | achar chave esquecida no código | leve, e o projeto é público | MIT |
| FFmpeg | vale instalar | cortar, juntar e converter vídeo no computador | leve e útil ao Claude; não cria vídeo do nada | LGPL ou GPL |
| Hugging Face Transformers | reserva | classificar texto e buscar por sentido | útil quando houver computador mais forte; hoje minhas regras fazem o mesmo gastando nada | Apache 2.0 |
| sentence-transformers | reserva | achar textos parecidos pelo sentido | o manual ainda é pequeno, e a busca por palavras resolve | Apache 2.0 |
| ONNX Runtime | reserva | rodar modelo pequeno dentro do tablet | só entra se um teste no tablet mostrar ganho | MIT |
| sherpa-onnx | reserva | palavra de ativação e voz sem internet | é a candidata para trocar o detector; falta comparar no tablet com a sua voz | Apache 2.0 |
| Piper | reserva | falar sem internet | o Android já fala sem internet | MIT |
| Node-RED | reserva | ligar serviços em fluxos | mais leve que o n8n; minhas ações agendadas já fazem o que você usa hoje | Apache 2.0 |
| Supabase | reserva | guardar dados de vários clientes na nuvem | só faz sentido na versão comercial; hoje tudo fica no tablet e funciona sem internet | Apache 2.0 |
| Strix | reserva | procurar falhas nos próprios sistemas | gasta muita inteligência paga; as conferências fixas vêm antes | Apache 2.0 |
| Trivy | reserva | achar biblioteca com falha conhecida | o projeto quase não tem bibliotecas de fora | Apache 2.0 |
| PaddleOCR | reserva | ler tabelas e documentos difíceis | pesado; só se o ML Kit falhar muito | Apache 2.0 |
| Docling | reserva | transformar documento complicado em texto | para o computador, quando houver arquivo que eu não leia | MIT |
| LibreOffice | reserva | converter documento e planilha no computador | útil para o Claude converter arquivos; ocupa mais de 1 GB, e o disco está cheio | MPL 2 e GPL |
| SQLite FTS5 | reserva | buscar em milhares de textos dentro do tablet | entra quando a memória crescer; hoje a leitura direta é mais rápida | domínio público |
| DuckDB | reserva | analisar planilha grande no computador | minhas contas já dão conta dos seus arquivos | MIT |
| Pandas | reserva | analisar planilha no computador | o Claude usa quando precisa | BSD |
| Ollama | não cabe | rodar inteligência no computador, sem internet | o seu computador tem 8 GB de memória, não tem placa de vídeo e tem cerca de 9 GB livres; só um modelo pequeno rodaria, devagar | MIT |
| llama.cpp | não cabe | rodar modelos compactos | mesmo motivo do Ollama | MIT |
| ComfyUI | não cabe | gerar imagem e vídeo no computador | precisa de placa de vídeo, e a sua é a integrada HD 520 | GPL 3 |
| whisper.cpp | não cabe | transcrever sem internet | o modelo que acerta leva segundos por frase neste tipo de processador | MIT |
| n8n | fora | ligar serviços em fluxos | pesado para o seu computador, precisa ficar sempre ligado, e a licença limita revender | Sustainable Use, não é código aberto |
| CrewAI | fora | dividir tarefas entre agentes | repetiria o meu roteador e o quadro dos agentes | MIT |
| Open WebUI | fora | administrar modelos locais | só serve com modelos locais, e a licença obriga a manter a marca deles | licença própria com cláusula de marca |
| Origin Pilot | fora | operar computadores quânticos | não é um servidor de inteligência artificial; não serve para mim | não conferida |
| Tesseract | fora | ler texto em imagem | o ML Kit já faz no tablet | Apache 2.0 |
| Apache Tika | fora | tirar texto de muitos formatos | repetiria o que já leio | Apache 2.0 |
| PyMuPDF | fora | ler PDF no computador | a licença obriga a abrir o código do produto; uso outra biblioteca | AGPL 3 |
| OpenShot | fora | editar vídeo à mão | o CapCut do tablet já resolve | GPL 3 |
| OpenCV | fora | analisar imagem | nada do que você usa precisa dela | Apache 2.0 |
| Qdrant | fora | buscar por sentido em milhões de textos | volume muito acima do seu | Apache 2.0 |
| pgvector | fora | buscar por sentido no Postgres | só com o Supabase, na versão comercial | licença PostgreSQL |
| Metabase | fora | painéis de empresa | pesado, e Empresas já mostra os seus números | AGPL 3 ou comercial |
| Apache Superset | fora | painéis de empresa | mesmo motivo do Metabase | Apache 2.0 |
| SearXNG | fora | pesquisar sem depender de um buscador | precisa de servidor ligado o dia todo | AGPL 3 |
| Appium | fora | testar aplicativos | os testes no Android simulado já fazem isso | Apache 2.0 |
| Free Claude Code | fora | usar modelos grátis no Claude Code | você já usa no computador; dentro de mim não entra, porque o login do ChatGPT dele se passa por outro programa | não se aplica |

Nada foi instalado no computador: o disco está 92% cheio e nenhuma das que valem a pena é necessária para o tablet. Origin Pilot é um sistema para computador quântico, sem relação com IA. "Skill UI Reverse Engineering" não foi identificada; falta o link original.
