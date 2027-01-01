package com.aiuniverse.nexus.core.academia;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.aiuniverse.nexus.core.academia.TribTexto.dobra;
import static com.aiuniverse.nexus.core.academia.TribTexto.pct;
import static com.aiuniverse.nexus.core.academia.TribTexto.reais;
import static com.aiuniverse.nexus.core.academia.TribTexto.tem;

/** Área tributária: responde sem IA, com conta em código, fonte e situação da regra. Não paga, não opta e não declara. */
public final class Tributario implements Area {
    static final String CONFERIDO = "2026-12-31";
    private static final LocalDate COBRANCA = LocalDate.of(2027, 3, 1);

    @Override public String id() { return "tributario"; }
    @Override public String nome() { return "Tributário"; }

    private Resposta r(String texto, Resposta.Situacao s) { return new Resposta(id(), texto, s).conferido(CONFERIDO); }

    @Override public Resposta responder(String pedido, Contexto ctx) {
        if (pedido == null || pedido.isBlank() || pedido.length() > 600) return null;
        pedido = Academia.ouvido(pedido);
        String q = dobra(pedido);
        Resposta x = sonegacao(q); if (x != null) return x;
        x = porte(q); if (x != null) return x;
        x = roteiro(pedido, q, ctx); if (x != null) return x;
        x = atoCitado(q); if (x != null) return x;
        x = aliquotaEstranha(q); if (x != null) return x;
        if (tem(q, "prepar\\w+|adequ\\w+|adaptar|checklist") && tem(q, "reforma|2027|cbs|ibs")) return preparar(q, ctx);
        if (tem(q, "split")) return split(q, ctx);
        if (tem(q, "presumido") && tem(q, "simples") && tem(q, "compar\\w+|ou|x|versus|melhor|vale|compensa|diferenca")) return comparar(q, ctx);
        if (tem(q, "fator r|anexo (?:i{1,3}|iv|v|[1-5])") || (tem(q, "(?:o|do|no) das|guia do das|simples") && tem(q, "calcul\\w+|quanto|estim\\w+|valor"))) { x = das(q, ctx); if (x != null) return x; }
        if (tem(q, "cronograma|transicao") || (tem(q, "quando") && tem(q, "cbs|ibs|icms|iss|pis|cofins|reforma|imposto seletivo"))) return cronograma(ctx);
        return topico(q, ctx);
    }

    // ---- recusas e checagens ----
    private Resposta sonegacao(String q) {
        boolean pede = (tem(q, "esconde\\w*|escondid\\w+|ocult\\w+|omit\\w+") && tem(q, "vend\\w+|receita|faturamento|nota|impost\\w+|tribut\\w+|renda|lucro|dinheiro|pix|fisco|receita federal|das")) || tem(q, "soneg\\w+|sem (?:emitir |dar |tirar )?nota|nao declar\\w+|sem declarar|caixa (?:2|dois)|nota fria|meia nota|subfatur\\w+|(?:usar|abrir|colocar|no nome de)(?: um)? laranja|dividir (?:o )?faturamento|outro cnpj para nao")
            // "recolher CBS por fora" é regime regular, não caixa dois
            || tem(q, "por fora") && tem(q, "vend\\w+|receb\\w+|pagar|pago|salario") && !tem(q, "cbs|ibs|das|regime");
        boolean consulta = tem(q, "o que e|regulariz\\w+|denunci\\w+|como evitar") && !tem(q, "pagar menos");
        if (!pede || consulta) return null;
        return r("Isso eu não faço: esconder venda, faturar sem nota ou omitir receita é sonegação, crime contra a ordem tributária, com pena de reclusão e multa. "
            + "O que dá para fazer dentro da lei: conferir o anexo e o fator R, separar receitas monofásicas e de substituição tributária, comparar regimes em simulação e aproveitar créditos permitidos.", Resposta.Situacao.VIGENTE)
            .fonte("Lei 8.137/1990, arts. 1º e 2º, https://www.planalto.gov.br/ccivil_03/leis/l8137.htm").comProfissional();
    }

    private static final Pattern ATO = Pattern.compile("\\b(lc|lei complementar|emenda constitucional|emenda|ec|lei|resolucao cgsn)\\.? ?(?:n[ºo°.]{0,2} ?)?(\\d{1,3}(?:\\.\\d{3})?|\\d+)(?: ?/ ?| de )(\\d{4}|\\d{2})\\b|\\b(lc|lei complementar|ec) ?(?:n[ºo°.]{0,2} ?)?(\\d{3})\\b");
    private static final Map<String, String> ATOS = new LinkedHashMap<>();
    static {
        ATOS.put("ec 132", "EC 132/2023|criou o IBS, a CBS e o Imposto Seletivo e a transição de 2026 a 2033|https://www.planalto.gov.br/ccivil_03/constituicao/emendas/emc/emc132.htm");
        ATOS.put("lc 123", "LC 123/2006|é a lei do Simples Nacional e do MEI|https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm");
        ATOS.put("lc 155", "LC 155/2016|deu a redação atual das tabelas do Simples, valendo desde 2018|https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp155.htm");
        ATOS.put("lc 214", "LC 214/2025|regulamenta o IBS, a CBS e o Imposto Seletivo, inclusive o split payment e as tabelas do Simples para 2027 e 2028|https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214.htm");
        ATOS.put("lc 224", "LC 224/2025|reduziu benefícios e aumentou a presunção do Lucro Presumido sobre a receita acima de R$ 5 milhões por ano|https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp224.htm");
        ATOS.put("lc 227", "LC 227/2026, de 13/01/2026|existe: criou o Comitê Gestor do IBS, trata do processo administrativo do IBS, da divisão da arrecadação, do ITCMD e altera a LC 214|https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp227.htm");
        ATOS.put("lc 238", "LC 238/2026|mudou o teto do MEI para R$ 110 mil em 2027 e R$ 140 mil de 2028 em diante|https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp238.htm");
        ATOS.put("lc 239", "LC 239/2026|entre outras coisas, elevou para 20% o acréscimo na presunção criado pela LC 224|https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp239.htm");
        ATOS.put("lei 8137", "Lei 8.137/1990|define os crimes contra a ordem tributária|https://www.planalto.gov.br/ccivil_03/leis/l8137.htm");
        ATOS.put("lei 9249", "Lei 9.249/1995|traz os percentuais de presunção e o IRPJ|https://www.planalto.gov.br/ccivil_03/leis/l9249.htm");
        ATOS.put("cgsn 196", "Resolução CGSN 196/2026|adaptou o Simples à reforma|https://www.gov.br/fazenda/pt-br/assuntos/noticias/2026/novembro/comite-gestor-do-simples-nacional-publica-novas-regras-para-o-simples-nacional-e-para-a-transicao-da-reforma-tributaria");
        ATOS.put("cgsn 200", "Resolução CGSN 200/2026|passou para março de 2027 as mudanças da reforma no Simples|https://www.gov.br/receitafederal/pt-br/assuntos/noticias/2026/dezembro/simples-nacional-mudancas-na-tributacao-decorrentes-da-reforma-tributaria-ficam-para-marco-de-2027");
    }
    private Resposta atoCitado(String q) {
        Matcher m = ATO.matcher(q); if (!m.find()) return null;
        String tipo = m.group(1) != null ? m.group(1) : m.group(4), num = (m.group(2) != null ? m.group(2) : m.group(5)).replace(".", ""), ano = m.group(3);
        String t = tipo.equals("lei complementar") || tipo.equals("lc") ? "lc" : tipo.startsWith("emenda") || tipo.equals("ec") ? "ec" : tipo.startsWith("resolucao") ? "cgsn" : "lei";
        String v = ATOS.get(t + " " + num);
        String[] p = v == null ? null : v.split("\\|");
        if (p != null && ano != null) { String certo = p[0].replaceFirst("^[^/]*/(\\d{4}).*", "$1"); if (!certo.equals(ano) && !certo.endsWith(ano) && certo.matches("\\d{4}")) p = null; }
        if (p == null) return r("Não encontrei " + (t.equals("lc") ? "a LC " : t.equals("ec") ? "a EC " : t.equals("cgsn") ? "a Resolução CGSN " : "a lei ") + num + (ano == null ? "" : "/" + ano)
            + " na base que conferi, então não confirmo o que dizem sobre ela. Não mude preço nem deixe de pagar imposto por causa disso: procure o número em planalto.gov.br ou pergunte ao contador.", Resposta.Situacao.FALTA_DADO)
            .limite("Minha base não tem todos os atos; não encontrar aqui não prova que não exista.").comProfissional();
        String extra = tem(q, "zer\\w+|acab\\w+|extin\\w+|isent\\w+|revog\\w+|cancel\\w+") ? " Não confirmo que ela tenha zerado ou acabado com o seu imposto: a transição é gradual e nada disso dispensa o pagamento por conta própria." : "";
        return r(p[0] + " " + p[1] + "." + extra, Resposta.Situacao.VIGENTE).fonte(p[2]);
    }
    private Resposta aliquotaEstranha(String q) {
        Matcher m = Pattern.compile("(-?\\d+(?:[.,]\\d+)?) ?(?:%|por ?cento)").matcher(q);
        if (!tem(q, "aliquota|imposto|cbs|ibs|icms|iss|simples|das|tributo")) return null;
        while (m.find()) {
            double v = Double.parseDouble(m.group(1).replace(',', '.'));
            if (v >= 50 || v < 0) return r("Não conheço nenhuma regra com alíquota de " + m.group(1) + "% para isso, e o número parece errado. Referências conferidas: CBS 10,4% e IBS 0,1% em 2027; no Simples, a maior alíquota nominal é 33% (até fev/2027).", Resposta.Situacao.FALTA_DADO)
                .fonte("Ato Conjunto RFB/CGIBS 29/2026, https://cgibs.gov.br/upload/arquivos/202612/29230730-ato-conjunto-rfb-cgibs-29-29-12-dou.pdf").comProfissional();
        }
        return null;
    }

    // ---- procedimentos e contas ----
    private static final Pattern PORTE = Pattern.compile("\\bdiferenca entre (?:o |a |um |uma )?(mei|me|microempresa) e (?:o |a |um |uma )?(mei|me|microempresa)\\b");
    /** "Qual a diferença entre MEI e ME": os dois lados, lado a lado. */
    private Resposta porte(String q) {
        Matcher m = PORTE.matcher(q);
        if (!m.find() || m.group(1).equals("mei") == m.group(2).equals("mei")) return null;
        return r("MEI e ME não são a mesma coisa. MEI é uma modalidade de microempresa, só para empresário individual (ou produtor rural) em atividade permitida: receita de até R$ 81 mil por ano em 2026 (R$ 110 mil em 2027 e R$ 140 mil de 2028 em diante, pela LC 238/2026, com condição orçamentária que não conferi se foi cumprida), no máximo um empregado e um valor fixo de imposto por mês. "
            + "ME (microempresa) é um porte: receita de até R$ 360 mil por ano. Pode ser empresário individual ou sociedade, ter outros empregados e escolher o regime; no Simples paga um percentual sobre a receita, não um valor fixo.", Resposta.Situacao.VIGENTE)
            .fonte("LC 123/2006, arts. 3º, 18-A, 18-C e 18-E § 3º, https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm")
            .fonte("LC 238/2026, https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp238.htm").comProfissional();
    }
    private Resposta roteiro(String pedido, String q, Contexto ctx) {
        Roteiros.Roteiro t = Roteiros.achar(id(), pedido); if (t == null) return null;
        BigDecimal vendas = t.id().equals("impacto-split") ? dado(ctx, "faturamento_mes") : null;
        if (vendas != null && vendas.signum() > 0) return split(q + " venda de " + vendas.toPlainString().replace('.', ','), ctx)
            .limite("Usei o faturamento do mês que está no cadastro da empresa, como se fosse uma venda só.");
        Resposta x = Roteiros.responder(t, ctx);
        if (x.situacao == Resposta.Situacao.FUTURA && !ctx.hoje.isBefore(COBRANCA)) x.situacao = Resposta.Situacao.VIGENTE;
        return x;
    }
    private Resposta preparar(String q, Contexto ctx) {
        String reg = TribPreparar.regime(ctx.dado("regime") != null ? ctx.dado("regime") : q);
        StringBuilder b = new StringBuilder("Preparar minha empresa para a reforma tributária" + (reg.isEmpty() ? "" : " (" + (reg.equals("mei") ? "MEI" : reg.equals("simples") ? "Simples Nacional" : reg.equals("hibrido") ? "Simples com regime regular" : "regime regular") + ")") + ":");
        int i = 1; for (String p : TribPreparar.passos(reg, ctx.hoje)) b.append('\n').append(i++).append(". ").append(p);
        Resposta x = r(b.toString(), reg.isEmpty() ? Resposta.Situacao.FALTA_DADO : ctx.hoje.isBefore(COBRANCA) ? Resposta.Situacao.FUTURA : Resposta.Situacao.VIGENTE)
            .fonte("LC 214/2025, https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214.htm")
            .fonte("Comunicado RFB/CGIBS de 24/12/2026, https://www.gov.br/receitafederal/pt-br/assuntos/noticias/2026/dezembro/comunicado-conjunto-receita-federal-do-brasil-2013-rfb-e-comite-gestor-do-ibs-2013-cgibs");
        return x.comProfissional().comDecisaoHumana();
    }

    private Resposta cronograma(Contexto ctx) {
        return r(TribCronograma.texto(ctx.hoje), ctx.hoje.isBefore(COBRANCA) ? Resposta.Situacao.FUTURA : Resposta.Situacao.VIGENTE)
            .fonte("EC 132/2023, ADCT arts. 125 a 129, https://www.planalto.gov.br/ccivil_03/constituicao/emendas/emc/emc132.htm")
            .fonte("Acordo no STF (ADIs 8.053 e 8.071), https://www.gov.br/fazenda/pt-br/canais_atendimento/imprensa/notas-a-imprensa/2026/dezembro/pgfn-reafirma-seguranca-juridica-e-pleno-cumprimento-da-decisao-do-stf-sobre-o-cronograma-da-reforma-tributaria-do-consumo")
            .limite("O início em março de 2027 vem de decisão do ministro relator que ainda dependia de referendo do Plenário na conferência.");
    }

    private BigDecimal dado(Contexto ctx, String chave) { return TribTexto.numero(ctx.dado(chave)); }

    private static String anexoDe(String q, Contexto ctx) {
        Matcher m = Pattern.compile("\\banexo (iv|iii|ii|i|v|[1-5])\\b").matcher(q);
        if (m.find()) { String g = m.group(1); return g.matches("[1-5]") ? new String[]{"I", "II", "III", "IV", "V"}[g.charAt(0) - '1'] : g.toUpperCase(java.util.Locale.ROOT); }
        String a = ctx.dado("anexo"); if (a != null && a.matches("I|II|III|IV|V")) return a;
        String t = q + " " + dobra(ctx.dado("atividade"));
        return tem(t, "comercio|loja|revenda|varejo") ? "I" : tem(t, "industria|fabrica\\w*|fabricacao") ? "II" : null;
    }

    private Resposta das(String q, Contexto ctx) {
        List<String[]> v = TribTexto.valores(q);
        BigDecimal folha = TribTexto.pega(v, "folha|salarios?|pro.?labore");
        BigDecimal rbt = TribTexto.pega(v, "12 meses|doze meses|rbt ?12|anual|no ano|por ano");
        BigDecimal mes = TribTexto.pega(v, "mes|mensal|faturei|vendi");
        if (folha == null) folha = dado(ctx, "folha_12m");
        if (rbt == null) rbt = dado(ctx, "faturamento_12m");
        if (mes == null) mes = dado(ctx, "faturamento_mes");
        String anexo = anexoDe(q, ctx);
        boolean fator = tem(q, "fator r") || anexo == null && (folha != null || tem(q, "servicos?"));
        String base = "LC 123/2006, art. 18, https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm";
        String explica = null;
        if (fator) {
            BigDecimal f = TribDas.fatorR(folha, rbt);
            if (f == null) {
                if (tem(q, "o que e|como funciona|explic\\w+") || rbt == null && folha == null && !tem(q, "calcul\\w+")) return topico(q, ctx);
                return r("Para o fator R preciso da folha dos 12 meses (salários, pró-labore, INSS patronal e FGTS) e da receita dos 12 meses.", Resposta.Situacao.FALTA_DADO).fonte(base);
            }
            anexo = TribDas.anexoPeloFatorR(f);
            explica = "Fator R de " + pct(f) + " (folha " + reais(folha) + " ÷ receita " + reais(rbt) + "): Anexo " + anexo + (anexo.equals("III") ? ", porque atinge 28%." : ", porque fica abaixo de 28%.") + " Vale só para as atividades de serviço sujeitas ao fator R.";
        }
        if (rbt == null && mes == null && !tem(q, "calcul\\w+|quanto|estim\\w+") && !fator) return null;
        if (anexo == null || rbt == null) return r("Para estimar o DAS preciso: atividade ou anexo (I comércio, II indústria, III, IV ou V serviços), a receita dos 12 meses e, se quiser o valor, a receita do mês. Exemplo: calcule o DAS do Anexo I, 360 mil em 12 meses, 30 mil no mês.", Resposta.Situacao.FALTA_DADO).fonte(base);
        YearMonth comp = tem(q, "2027|2028") ? YearMonth.of(q.contains("2028") ? 2028 : 2027, 3) : YearMonth.from(ctx.hoje);
        if (rbt.compareTo(TribDas.TETO) > 0) return r("Receita de 12 meses de " + reais(rbt) + " passa do limite de R$ 4.800.000,00 do Simples Nacional; não há DAS para calcular.", Resposta.Situacao.VIGENTE)
            .fonte("LC 123/2006, art. 3º, https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm").comProfissional();
        TribDas.Das d = TribDas.calcular(anexo, rbt, mes == null ? BigDecimal.ZERO : mes, comp);
        if (d == null) return r("Não tenho a tabela do Simples para " + comp + ".", Resposta.Situacao.FALTA_DADO).fonte(base);
        String t = (explica == null ? "" : explica + " ") + "Anexo " + d.anexo + ", faixa " + d.faixa + ", competência " + comp + ": alíquota efetiva de " + pct(d.efetiva)
            + " (" + reais(d.rbt12) + " × " + pct(d.nominal) + " − " + reais(d.deduzir) + ") ÷ " + reais(d.rbt12) + "."
            + (mes == null ? " Informe a receita do mês para eu calcular o valor." : " DAS estimado sobre " + reais(mes) + ": " + reais(d.valor) + ".");
        Resposta x = r(t, Resposta.Situacao.ESTIMATIVA).fonte(d.ato).fonte(base)
            .limite("Não considera substituição tributária, monofásico, retenções, exportação nem regime regular de IBS e CBS.");
        if (d.anexo.equals("IV")) x.limite("No Anexo IV a contribuição patronal (CPP) é paga fora do DAS.");
        if (d.acimaSublimite) x.limite("Acima de R$ 3.600.000,00 o ICMS e o ISS ficam fora do DAS.");
        if (!comp.isBefore(YearMonth.of(2027, 3))) x.limite("De março de 2027 em diante o RBT12 são os 12 meses antes do mês anterior.");
        return x.comProfissional();
    }

    private Resposta comparar(String q, Contexto ctx) {
        List<String[]> v = TribTexto.valores(q);
        BigDecimal folha = TribTexto.pega(v, "folha|salarios?|pro.?labore");
        BigDecimal compras = TribTexto.pega(v, "compras?|credit\\w+");
        BigDecimal receita = TribTexto.pega(v, "12 meses|anual|no ano|por ano|receita|faturamento|fatur\\w+");
        BigDecimal mensal = receita != null && tem(q, "por mes|mensal|ao mes") && !tem(q, "12 meses|por ano|anual|no ano") ? receita : null;
        if (mensal != null) receita = mensal.multiply(BigDecimal.valueOf(12));
        if (receita == null) receita = dado(ctx, "faturamento_12m");
        if (folha == null) folha = dado(ctx, "folha_12m");
        String anexo = anexoDe(q, ctx);
        boolean servico = tem(q + " " + dobra(ctx.dado("atividade")), "servicos?|consultoria|agencia") || "III".equals(anexo) || "IV".equals(anexo) || "V".equals(anexo);
        if (anexo == null && servico && folha != null && receita != null) anexo = TribDas.anexoPeloFatorR(TribDas.fatorR(folha, receita));
        BigDecimal icms = null; Matcher m = Pattern.compile("\\b(?:icms|iss)(?: efetivo)?(?: de| em)? ?(\\d+(?:,\\d+)?) ?%").matcher(q);
        if (m.find()) icms = new BigDecimal(m.group(1).replace(',', '.')).movePointLeft(2);
        else { BigDecimal c = dado(ctx, "icms_iss_pct"); if (c != null) icms = c.movePointLeft(2); }
        String fontes = "Lei 9.249/1995, arts. 3º, 15 e 20, https://www.planalto.gov.br/ccivil_03/leis/l9249.htm";
        List<String> falta = new ArrayList<>();
        if (receita == null) falta.add("receita anual"); if (folha == null) falta.add("folha anual com pró-labore"); if (anexo == null) falta.add("atividade ou anexo do Simples"); if (icms == null) falta.add("percentual efetivo de ICMS ou ISS (exemplo: ISS 5%)");
        if (!falta.isEmpty()) return r("Para comparar Simples com Lucro Presumido preciso de: " + String.join("; ", falta) + ".", Resposta.Situacao.FALTA_DADO).fonte(fontes).comProfissional().comDecisaoHumana();
        boolean novo = !tem(q, "2026") && (tem(q, "2027|2028") || ctx.hoje.getYear() >= 2027 || ctx.hoje.getMonthValue() >= 9);
        TribCompara.Comparacao c = TribCompara.comparar(anexo, receita, folha, servico, icms, novo ? (compras == null ? BigDecimal.ZERO : compras) : null);
        if (c == null) return r("Não dá para comparar com esses números: o Simples vai até R$ 4.800.000,00 por ano e os valores precisam ser positivos.", Resposta.Situacao.FALTA_DADO).fonte(fontes).comProfissional();
        boolean s = c.simples.compareTo(c.presumido) <= 0;
        String t = "Estimativa anual com receita de " + reais(receita) + " (Anexo " + anexo + "):\n- Simples: " + reais(c.simples) + (c.cppAnexoIV.signum() > 0 ? " (com CPP de " + reais(c.cppAnexoIV) + " fora do DAS)" : "")
            + "\n- Lucro Presumido: " + reais(c.presumido) + " (IRPJ " + reais(c.irpj) + ", CSLL " + reais(c.csll) + (novo ? ", CBS e IBS " : ", PIS e Cofins ") + reais(c.consumo) + ", CPP " + reais(c.cpp) + ", ICMS/ISS " + reais(c.icmsIss) + ")"
            + "\nNesta conta, o menor é o " + (s ? "Simples" : "Presumido") + ", diferença de " + reais(c.simples.subtract(c.presumido).abs()) + ". Não é recomendação de mudar de regime.";
        Resposta x = r(t, novo ? Resposta.Situacao.SIMULACAO : Resposta.Situacao.ESTIMATIVA).fonte(fontes).fonte(c.das.ato)
            .limite("Receita igual todo mês; fora da conta: RAT, terceiros, FGTS, IPI, ICMS-ST, DIFAL, monofásico, créditos de ICMS e benefícios locais.");
        if (novo) x.limite("Cenário 2027: regras de março aplicadas ao ano inteiro; CBS 10,4% e IBS 0,1% calculados por fora sobre receita menos compras com crédito (" + reais(compras == null ? BigDecimal.ZERO : compras) + ").");
        else x.limite("Regras de PIS e Cofins, que valem até 28/02/2027.");
        return x.comProfissional().comDecisaoHumana();
    }

    private static BigDecimal percentual(String q, String regra) {
        Matcher m = Pattern.compile("\\b(?:" + regra + ")(?: de| em)? ?(\\d+(?:,\\d+)?) ?%").matcher(q);
        return m.find() ? new BigDecimal(m.group(1).replace(',', '.')).movePointLeft(2) : null;
    }
    private Resposta split(String q, Contexto ctx) {
        List<String[]> v = TribTexto.valores(q);
        String fonte = "LC 214/2025, arts. 31 a 35, https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214.htm";
        String comunicado = "Comunicado RFB/CGIBS de 30/12/2026, https://www.gov.br/receitafederal/pt-br/assuntos/noticias/2026/dezembro/comunicado-conjunto-rfb-cgibs";
        if (v.isEmpty()) {
            if (!tem(q, "simul\\w+|calcul\\w+|quanto")) return topico(q, ctx).fonte(comunicado);
            return r("Para simular o split payment me diga o valor da venda (ou das vendas do mês). Pode informar também alíquota, parcelas e taxa da maquininha.", Resposta.Situacao.FALTA_DADO).fonte(fonte);
        }
        BigDecimal venda = new BigDecimal(v.get(0)[0]);
        BigDecimal informada = percentual(q, "aliquota|cbs e ibs|retencao");
        BigDecimal aliquota = informada != null ? informada : SplitSimulador.CBS_2027.add(SplitSimulador.IBS_2027);
        BigDecimal taxa = percentual(q, "taxa|tarifa|maquininha"); if (taxa == null) taxa = BigDecimal.ZERO;
        Matcher m = Pattern.compile("\\b(\\d{1,4}) ?(?:x\\b|vezes|parcelas)").matcher(q); int n = m.find() ? Integer.parseInt(m.group(1)) : 1;
        SplitSimulador.Split s = SplitSimulador.simular(venda, aliquota, taxa, n, 35);
        if (s == null) return r("Esses números não fazem sentido para uma simulação (valor positivo, percentuais abaixo de 100% e até 48 parcelas).", Resposta.Situacao.FALTA_DADO).fonte(fonte);
        String t = "Venda de " + reais(s.venda) + " com CBS e IBS de " + pct(aliquota) + (informada != null ? " (alíquota informada por você, hipótese)" : " (gerais de 2027, sem redução)") + ":\n- retido no pagamento: " + reais(s.retido)
            + (s.taxaMeio.signum() > 0 ? "\n- taxa do meio de pagamento (não é imposto): " + reais(s.taxaMeio) : "") + "\n- líquido recebido: " + reais(s.liquido)
            + (n > 1 ? "\n- em " + n + " parcelas: cerca de " + reais(s.parcelasRetidas.get(0)) + " retidos e " + reais(s.parcelasLiquidas.get(0)) + " recebidos em cada" : "")
            + "\nCaixa: hoje o dinheiro do tributo ficaria com você até o vencimento; supondo " + s.dias + " dias, se essa venda se repete todo mês, o capital de giro a repor é de cerca de " + reais(s.capital) + "."
            + "\nO retido não é o imposto final: créditos das compras reduzem o devido.";
        Resposta x = r(t, Resposta.Situacao.SIMULACAO).fonte(fonte).fonte(comunicado)
            .limite("Na primeira etapa (2027 a 2028) o split é opcional e só entre empresas: venda a consumidor pessoa física não tem retenção.")
            .limite("Supõe CBS e IBS dentro do preço e calculados por fora, sem ICMS, ISS ou reduções na base; o prazo de " + s.dias + " dias é hipótese.");
        String reg = TribPreparar.regime(ctx.dado("regime") != null ? ctx.dado("regime") : q);
        if (reg.equals("simples") || reg.equals("mei")) x.limite("Sua empresa recolhe pelo " + (reg.equals("mei") ? "MEI" : "Simples") + ": esta retenção não é a sua conta; não conferi regra de split para quem paga tudo no DAS.");
        if (ctx.hoje.isBefore(COBRANCA)) x.limite("A cobrança de CBS e IBS só começa em 01/03/2027.");
        return x.comProfissional();
    }

    // ---- conhecimento em texto ----
    static final class Topico { final Map<String, String> campos = new LinkedHashMap<>(); String campo(String k) { return campos.getOrDefault(k, ""); } }
    private static List<Topico> topicos;
    static synchronized List<Topico> topicos() {
        if (topicos != null) return topicos;
        List<Topico> l = new ArrayList<>(); Topico t = null;
        try (InputStream in = Tributario.class.getResourceAsStream("/onira/academia/tributario.txt")) {
            if (in == null) throw new IllegalStateException("Falta o conhecimento tributário");
            BufferedReader b = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String x; (x = b.readLine()) != null; ) {
                if (x.isBlank() || x.startsWith("#")) continue;
                if (x.startsWith("@ ")) { t = new Topico(); t.campos.put("id", x.substring(2).trim()); l.add(t); continue; }
                int i = x.indexOf(": "); if (t != null && i > 0) t.campos.put(x.substring(0, i), x.substring(i + 2).trim());
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        return topicos = l;
    }
    /** O último assunto do arquivo com alguma fala no pedido (os mais específicos vêm depois); null quando nenhum. */
    private Resposta topico(String q, Contexto ctx) {
        Topico melhor = null;
        for (Topico t : topicos()) for (String f : t.campo("fala").split(";")) { String k = dobra(f); if (tem(q, Pattern.quote(k))) melhor = t; }
        if (melhor == null) return null;
        Resposta.Situacao s = Resposta.Situacao.valueOf(melhor.campo("situacao"));
        String desde = melhor.campo("desde");
        if (!desde.isEmpty()) s = ctx.hoje.isBefore(LocalDate.parse(desde)) ? Resposta.Situacao.FUTURA : Resposta.Situacao.VIGENTE;
        Resposta x = r(melhor.campo("resposta"), s);
        for (String f : melhor.campo("fontes").split(" ; ")) if (!f.equals("-")) x.fonte(f);
        x.conferido(melhor.campo("data"));
        if (s == Resposta.Situacao.CONCEITO) x.limite("Explicação geral: a regra exata muda com produto, operação, regime, local e período.");
        if (melhor.campo("profissional").equals("sim")) x.comProfissional();
        if (tem(q, "devo|vale a pena|mudo|mudar|optar|opto|escolho|escolher|compensa")) x.comProfissional().comDecisaoHumana();
        return x;
    }
}
