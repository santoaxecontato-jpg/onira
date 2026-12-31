# Auditoria do conhecimento empresarial (31/12/2026)

Documento público: sem dado de empresa.

## O que a ONIRA já sabia
| Onde | O quê |
|---|---|
| `resources/onira/negocios/indicadores.txt` | 43 indicadores com fórmula, limite e causas (ROAS, CAC, LTV, margens, giro, churn...) |
| `negocios/metodos.txt` | SWOT, PESTEL, Porter, Canvas, Lean, PDCA, OKR, SMART, BSC, gargalo, Pareto, causa raiz, cinco porquês, Ishikawa, AARRR, RFM, ABC, funil, coortes, teste A/B, ICE, RICE |
| `negocios/problemas.txt`, `estrategias.txt`, `processos.txt`, `segmentos.txt` | diagnóstico por sintoma, estratégias, rotinas e sete segmentos |
| `negocios/dados.txt`, `integracoes.txt`, `fontes.txt` | catálogo de dados, limites de APIs e registro de fontes |
| `core/business/*` | cálculo com período e fonte, diagnóstico, alertas, calendário, caixa, pedidos, concorrentes, método EMP-CRIAR (`Venture`) |
| `manual/saber.tsv` | o que a ONIRA sabe sobre ela mesma (não é conhecimento de empresa) |
| Skills `onira-business` e `emp-criar` (lidas, não alteradas) | regras de trabalho, contas que enganam, gates, separação FATO / HIPÓTESE / NÃO VERIFICADO |

## Lacunas encontradas e o que entrou
Não havia texto consultável sobre: direito do consumidor, comércio eletrônico, marcas, autorais, contratos, franquia, locação, LGPD, incidentes, plataformas de venda, projetos e clientes, tecnologia, segurança e economia. Entraram 133 assuntos em `resources/onira/academia/*.txt` (10 arquivos, cerca de 110 KB, lidos sob demanda), respondidos por `core/academia/Conhecimento`.

Não repetidos de propósito: os indicadores e métodos acima continuam no Business; a área devolve nulo para os indicadores (testado).

## Conflitos e cuidados
- "Funil", "RFM", "Curva ABC" e "Lean Startup/MVP" já existem em `metodos.txt`. A base nova tem "curva ABC no estoque" e "processo de vendas"; onde o Business já responde a frase, ele deve vir antes.
- "Ponto de reposição", "estoque de segurança" e "rentabilidade por projeto" não existiam como indicador; aqui são explicação com fórmula testada. Calcular com dados da empresa continua sendo do Business.
- `manual/saber.tsv` já usa "backup", "missão", "MCP" e "perfil da empresa" para a própria ONIRA. A base evita esses nomes soltos (testado contra todas as perguntas do manual).
- `integracoes.txt` é de 29/12; a API SGS do Banco Central exige filtro de datas em consultas longas de séries diárias. Para o último valor usa-se `/dados/ultimos/N` (endereço visto na busca, não testado daqui).

## Desatualização vigiada
- ANPD passou a agência (Lei 15.352/2026).
- Plataformas (recursos, taxas, políticas), Scrum, MCP e IGP-M estão marcados como não conferidos nesta revisão.
- Número que muda (Selic, CDI, IPCA, IGP-M, câmbio) não é gravado.

## Capacidade de recuperar e aplicar
Antes: os textos de `negocios/` eram alcançados pelo Business (indicadores, métodos, diagnóstico). Agora, cada um dos 133 assuntos novos tem no campo `testes` uma pergunta que precisa recuperá-lo, e há 51 casos em `qa/academia/exame/saber.tsv` (16 adversariais). Rodar: `bash qa/academia/run.sh`.

## O que não está coberto
- Tributário (DAS, split payment, reforma) e trabalhista (jornada, escalas, folha, RH) não estão nesta base: têm áreas próprias (`Tributario`, `Trabalho`), que entraram na Academy em paralelo. Pergunta desses temas vai para elas.
- Licenças, alvarás e vigilância sanitária por município.
- Concorrência (Lei 12.529), patentes em detalhe, setores regulados.
- Regras oficiais de Nuvemshop, Shopify, marketplaces, Google e Meta Ads (só a política de spam da Meta e a do WhatsApp Business foram abertas).
- Reconhecimento de frase livre: a área entende "o que é", "como", "diferença", "prazo", "erros", "exemplo" e "para que serve" com o nome do assunto; fora disso devolve nulo.
