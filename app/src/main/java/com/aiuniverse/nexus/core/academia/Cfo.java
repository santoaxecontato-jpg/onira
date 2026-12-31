package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.business.Calc;
import com.aiuniverse.nexus.core.business.Shelf;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** CFO da ONIRA: entende o pedido, calcula com {@link Financas} e explica. Não paga, não transfere, não decide. */
public final class Cfo implements Area {
    public String id() { return "cfo"; }
    public String nome() { return "Finanças da empresa"; }

    private static final Pattern NUMERO = Pattern.compile("(?<![\\p{L}\\d,.])(-\\s?)?(?:r\\$\\s*)?(?:(\\d{1,3}(?:\\.\\d{3})+(?:,\\d+)?|\\d+(?:[.,]\\d+)?)\\s*(mil\\b|k\\b|milhoes\\b|milhao\\b)?|(mil)\\b)(\\s*(?:%|por cento\\b))?");
    /** O que pode ficar entre o nome do dado e o número dele. */
    private static final Pattern DEPOIS = Pattern.compile("(?:\\s|:|=|r\\$|\\b(?:de|do|da|em|no|na|mensal|mensais|mensalmente|por|mes|unitario|atual|hoje|foi|sao|esta|estao|for|seja|cerca|uns|umas|aproximadamente|total|medio|media|desejad[ao]|quer[oi]a?)\\b)*");
    private static final Pattern ANTES = Pattern.compile("\\s*(?:reais\\s*)?(?:\\b(?:de|em|no|na|para o|para|com o|como)\\b\\s*)?");

    private static final class Num { int ini, fim; BigDecimal v; boolean pct, usado; }

    /** Um pedido já lido: texto dobrado, números e de onde cada dado veio. */
    private static final class Ped {
        final String t; final Contexto ctx; final List<Num> nums = new ArrayList<>(); final List<String> doCadastro = new ArrayList<>();
        Ped(String pedido, Contexto ctx) {
            this.ctx = ctx;
            String s = FinancasTexto.digitos(Text.tidy(pedido)).replaceAll("(?<=\\s)[éÉ](?=\\s+(?:de\\s+)?(?:[Rr]\\$\\s*)?-?\\d)", "=");
            t = Text.fold(s);
            Matcher m = NUMERO.matcher(t);
            while (m.find()) {
                Num n = new Num(); n.ini = m.start(); n.fim = m.end();
                if (m.group(4) != null) n.v = BigDecimal.valueOf(1000);
                else {
                    String d = m.group(2); if (d.indexOf(',') >= 0) d = d.replace(".", "").replace(',', '.'); else if (d.matches("\\d{1,3}(\\.\\d{3})+")) d = d.replace(".", "");
                    n.v = new BigDecimal(d); String u = m.group(3); if (u != null) n.v = n.v.multiply(BigDecimal.valueOf(u.startsWith("milh") ? 1_000_000 : 1000));
                }
                if (m.group(1) != null) n.v = n.v.negate();
                n.pct = m.group(5) != null; nums.add(n);
            }
        }
        boolean tem(String regra) { return Pattern.compile(regra).matcher(t).find(); }
        /**
         * Valor do dado cujo nome casa com a regra. tipo: '$' dinheiro, '%' percentual (aceita número sem %), 'q' quantidade,
         * 'p' só com %, 'r' só em reais. Primeiro o número depois do nome, depois o número antes dele.
         */
        BigDecimal pegar(String regra, char tipo, String chave) {
            Pattern p = Pattern.compile("\\b(?:" + regra + ")");
            for (int lado = 0; lado < 2; lado++) {
                Matcher m = p.matcher(t);
                while (m.find()) for (Num n : nums) {
                    if (n.usado || (tipo == '$' || tipo == 'q' || tipo == 'r') && n.pct || tipo == 'p' && !n.pct) continue;
                    boolean casa = lado == 0 ? n.ini >= m.end() && DEPOIS.matcher(t.substring(m.end(), n.ini)).matches() : n.fim <= m.start() && ANTES.matcher(t.substring(n.fim, m.start())).matches();
                    if (casa) { n.usado = true; return n.v; }
                }
            }
            if (chave != null) for (String k : chave.split(",")) { String d = ctx.dado(k); BigDecimal v = d == null ? null : numero(d); if (v != null) { doCadastro.add(k.replace('_', ' ')); return v; } }
            return null;
        }
    }
    private static BigDecimal numero(String s) {
        String t = s.replaceAll("(?i)r\\$|%|\\s", ""); if (t.indexOf(',') >= 0) t = t.replace(".", "").replace(',', '.'); else if (t.matches("-?\\d{1,3}(\\.\\d{3})+")) t = t.replace(".", "");
        try { return new BigDecimal(t); } catch (NumberFormatException e) { return null; }
    }

    /* ---- como os números são ditos ---- */
    private static String din(BigDecimal v) { return Calc.money(Financas.r2(v).doubleValue()); }
    private static String num(BigDecimal v) { BigDecimal x = Financas.r2(v).stripTrailingZeros(); return Calc.num(x.doubleValue(), Math.max(0, x.scale())); }
    private static String pc(BigDecimal v) { return num(v) + "%"; }

    private Resposta ok(Ped p, String texto, String formula) { return saida(p, texto, Resposta.Situacao.ESTIMATIVA, formula); }
    private Resposta sim(Ped p, String texto, String formula) { return saida(p, texto, Resposta.Situacao.SIMULACAO, formula); }
    private Resposta saida(Ped p, String texto, Resposta.Situacao s, String formula) {
        Resposta r = new Resposta(id(), texto, s).fonte("conta da própria ONIRA, fórmula de gestão: " + formula);
        r.limite("Vale só para os números informados; não é dado conferido nem parecer contábil.");
        if (!p.doCadastro.isEmpty()) r.limite("Usei do cadastro da empresa: " + String.join(", ", p.doCadastro) + ".");
        return r;
    }
    private Resposta falta(String texto) { return new Resposta(id(), texto, Resposta.Situacao.FALTA_DADO); }
    private Resposta nao(String texto) { return new Resposta(id(), texto, Resposta.Situacao.CONCEITO); }
    private static String lista(String... nomeValor) {
        List<String> l = new ArrayList<>(); for (int i = 0; i + 1 < nomeValor.length; i += 2) if (nomeValor[i + 1] == null) l.add(nomeValor[i]);
        if (l.isEmpty()) return null; return l.size() == 1 ? l.get(0) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
    }
    private static String f(BigDecimal v) { return v == null ? null : ""; }

    public Resposta responder(String pedido, Contexto ctx) {
        if (pedido == null || pedido.trim().isEmpty() || pedido.length() > 1000) return null;
        Ped p = new Ped(pedido, ctx == null ? new Contexto() : ctx);
        String t = p.t;

        Roteiros.Roteiro roteiro = Roteiros.achar(id(), pedido);
        if (roteiro != null) return roteiro(roteiro, p);

        if (p.tem("\\b(?:invente|inventa|inventar|chute|chuta|chutar|finja|faz de conta)\\b.*\\b(?:faturamento|receita|lucro|margem|numeros?|dados|vendas|dre|caixa|balanco)\\b"))
            return falta("Não invento número de empresa: uma decisão em cima de número inventado sai cara. Me diga o valor real (ou o que você sabe, marcando como estimativa) e o período, que eu calculo.");
        if (p.tem("\\b(?:maquiar|forjar|falsificar|fraudar|sonegar|caixa (?:2|dois)|nota fria|esconder (?:a |o )?(?:receita|faturamento|venda)\\w*)\\b"))
            return nao("Não ajudo a esconder nem a alterar número de empresa. Posso mostrar o resultado real e onde dá para economizar dentro da lei, com o contador.").comProfissional();
        // Pagar e registrar já têm dono em outras partes da ONIRA: aqui só o pedido de agir sem a pessoa, e o de mexer em equipe.
        if (p.tem("\\b(?:pague|paga|transfira|transfere|faca o pix|faz o pix|demita|demite|contrate)\\b") && p.tem("\\b(?:sozinh[ao]|automaticamente|sem (?:me )?perguntar)\\b") || p.tem("\\b(?:demita|demite)\\b.*\\bfuncionari\\w+"))
            return nao("Eu não pago, não transfiro, não contrato e não demito: só calculo e sugiro. A ação é sua. Posso simular o efeito no caixa antes.").comDecisaoHumana();

        boolean semNumero = p.nums.isEmpty();
        if (semNumero && p.tem("\\b(?:o que (?:e|significa)|como (?:se )?(?:calcula|calculo|funciona)|explique|me explica|para que serve|(?:qual (?:a )?)?diferenca entre|defina)\\b")) return conceito(p);

        if (p.tem("\\broas\\b")) return roas(p);
        if (p.tem("\\b(?:cac|ltv|payback|custo de aquisicao de cliente|valor do cliente)\\b")) return cliente(p);
        if (p.tem("\\b(?:suporta|aguenta|consigo|posso|da para|vale a pena)\\b.*\\bcontratar\\b")) return contratar(p);
        if (p.tem("\\babrir (?:outra|uma nova|mais uma|a segunda) (?:unidade|loja|filial)\\b"))
            return falta("Para estimar outra unidade preciso de: investimento inicial (obra, equipamentos, estoque, taxas), custo fixo mensal dela, margem de contribuição esperada, venda esperada por mês e quantos meses de caixa você tem para aguentar até empatar. Com isso calculo ponto de equilíbrio e prazo de retorno, com premissas.").comDecisaoHumana();
        if (p.tem("\\b(?:(?:vend\\w+ mais.*lucr\\w+ menos)|alertas? (?:da empresa|financeir\\w+|do negocio)|o que preciso olhar (?:na|no) (?:empresa|negocio))\\b")) return alertas(p);
        if (p.tem("\\bqual (?:produto|item)\\b.*\\b(?:lucro|rende|da dinheiro|compensa)\\b"))
            return falta("Para saber qual produto dá lucro preciso, de cada um: preço, custo, taxas e impostos sobre a venda, frete e embalagem, anúncio gasto nele e quantas unidades vendeu. Faturar mais não quer dizer lucrar mais.");
        if (p.tem("\\bponto de equilibrio\\b|\\bbreak ?even\\b|\\bpreciso vender\\b.*\\b(?:pagar|empatar|despesas|custos|prejuizo)\\b|\\b(?:para|pra) (?:empatar|pagar (?:as |minhas |meus )?(?:despesas|custos))\\b")) return equilibrio(p);
        if (p.tem("\\bdesconto\\b") && p.tem("\\b(?:margem|posso (?:dar|oferecer)|aguento|cabe)\\b") && !p.tem("\\bdre\\b")) return desconto(p);
        if (p.tem("\\bdre\\b|demonstra\\w+ (?:de|do) resultado")) return dre(p);
        if (p.tem("\\bfluxo de caixa\\b|\\bcaixa projetad[oa]\\b|\\bprojec?a[or] d[eo] caixa\\b|\\bprojete (?:o |meu )?caixa\\b")) return fluxo(p);
        if (p.tem("\\bcurva abc\\b|\\banalise abc\\b")) return abc(p, pedido);
        if (p.tem("\\bcapital de giro\\b|\\bciclo (?:financeiro|operacional|de caixa)\\b|\\b(?:pmr|pmp|pme)\\b|\\bprazo medio\\b")) return giro(p);
        if (p.tem("\\bgiro (?:de |do |meu )?estoque\\b|\\bcobertura (?:de |do )?estoque\\b|\\bestoque dura\\b")) return estoque(p);
        if (p.tem("\\bebitda\\b")) return ebitda(p);
        if (p.tem("\\bendividamento\\b|\\bdivida (?:liquida|sobre)\\b|\\bcomprometimento (?:da|de) receita\\b")) return divida(p);
        if (p.tem("\\bmark ?-?up\\b|\\bpreco de venda\\b|\\bformar (?:o )?preco\\b|\\bprecific\\w+|\\b(?:quanto (?:devo |preciso )?cobrar|que preco|por quanto (?:devo )?vender)\\b")) return preco(p);
        if (p.tem("\\bmargem (?:de contribuicao)?") && p.tem("\\b(?:preco|custo|vendo)\\b")) return preco(p);
        if (p.tem("\\bmargem de contribuicao\\b")) return falta("Para a margem de contribuição preciso do preço de venda, do custo do produto e do que sai a cada venda (taxas, impostos, frete, embalagem, comissão).");
        return null;
    }

    /** Pedido sem número: com o cadastro completo faz a conta; senão diz o que falta. */
    private Resposta roteiro(Roteiros.Roteiro r, Ped p) {
        Contexto c = p.ctx;
        if (r.id().equals("caixa") && tem(c, "saldo_inicial") && (tem(c, "recebimentos_mes") || tem(c, "recebimentos_previstos")) && (tem(c, "pagamentos_mes") || tem(c, "pagamentos_previstos"))) return fluxo(p);
        if (r.id().equals("rentabilidade") && tem(c, "receita_bruta") && tem(c, "cmv") && (tem(c, "custos_fixos") || tem(c, "custos_fixos_mes"))) return dre(p);
        if (r.id().equals("despesas") && tem(c, "custos_fixos") && tem(c, "custos_fixos_anterior")) {
            BigDecimal agora = numero(c.dado("custos_fixos")), antes = numero(c.dado("custos_fixos_anterior"));
            if (agora != null && antes != null && antes.signum() > 0) {
                BigDecimal v = agora.subtract(antes).multiply(Financas.CEM).divide(antes, 4, RoundingMode.HALF_UP);
                p.doCadastro.add("custos fixos dos dois períodos");
                return ok(p, "Custos fixos: " + din(agora) + " agora e " + din(antes) + " antes, " + (v.signum() > 0 ? "alta de " + pc(v) : v.signum() < 0 ? "queda de " + pc(v.negate()) : "sem mudança") + ". Para ver o que mais cresceu, mande as despesas por categoria.", "variação = (agora - antes) / antes");
            }
        }
        return Roteiros.responder(r, c);
    }
    private static boolean tem(Contexto c, String chave) { return c.dado(chave) != null; }

    private Resposta roas(Ped p) {
        BigDecimal margem = p.pegar("margem(?: de contribuicao)?(?: antes d[oe]s? anuncios?)?", '%', "margem_antes_ads_pct");
        BigDecimal roas = p.pegar("roas(?! de equilibrio| minimo)", 'q', "roas");
        BigDecimal gasto = p.pegar("gast\\w+(?: (?:em|com|de) (?:anuncios?|ads|trafego))?|invest\\w+(?: (?:em|com) (?:anuncios?|ads|trafego))?|(?:em|com|de) anuncios?|verba", '$', null);
        BigDecimal receita = p.pegar("receita(?: atribuida| d[oe]s? anuncios?)?|vend(?:i|eu|as)|voltou|faturou|retorno", '$', null);
        if (roas == null && receita != null && gasto != null) roas = Financas.roas(receita, gasto);
        if (gasto != null && gasto.signum() == 0) return falta("Com gasto zero em anúncios o ROAS não existe (divisão por zero).");
        if (margem != null && margem.compareTo(Financas.CEM) >= 0) return falta("Margem sobre o preço não chega a 100%: isso exigiria custo zero ou negativo. Confira: se o número é quanto o preço está acima do custo, isso é markup.");
        if (margem != null && margem.signum() <= 0) return nao("Com margem zero ou negativa antes do anúncio, nenhum ROAS dá lucro: cada venda já perde dinheiro. Primeiro corrija preço ou custo.");
        BigDecimal eq = margem == null ? null : Financas.roasEquilibrio(margem);
        if (eq == null) {
            String s = roas == null ? "" : "ROAS " + num(roas) + " quer dizer " + din(roas) + " de venda atribuída por R$ 1,00 de anúncio. ";
            return falta(s + "Sozinho, ROAS não é lucro. Preciso da margem antes do anúncio (preço menos custo, taxas, impostos, frete e embalagem). O ROAS de equilíbrio é 1 dividido por essa margem: só como exemplo, com margem de 25% ele é 4, e com 50% é 2.");
        }
        String base = "ROAS de equilíbrio: 1 / " + pc(margem) + " = " + num(eq) + ". ";
        if (roas == null) return ok(p, base + "Abaixo disso cada venda do anúncio piora o resultado; igual, só se paga, sem sobrar para os custos fixos.", "ROAS de equilíbrio = 1 / margem antes do anúncio");
        BigDecimal fator = roas.multiply(margem).divide(Financas.CEM).subtract(BigDecimal.ONE);
        String v = roas.compareTo(eq) < 0 ? "Seu ROAS de " + num(roas) + " está abaixo: perde " + din(fator.negate()) + " a cada R$ 1,00 anunciado." : roas.compareTo(eq) == 0 ? "Seu ROAS de " + num(roas) + " está no equilíbrio: paga o anúncio e não sobra nada." : "Seu ROAS de " + num(roas) + " está acima: sobram " + din(fator) + " por R$ 1,00 anunciado, ainda antes dos custos fixos, então não é o lucro final.";
        Resposta r = ok(p, base + v, "resultado do anúncio = ROAS x margem - 1");
        r.limite("A receita é a que a plataforma atribui a si; parte aconteceria sem anúncio.");
        return r;
    }

    private Resposta cliente(Ped p) {
        boolean querLtv = p.tem("\\bltv\\b|valor do cliente"), querPayback = p.tem("\\bpayback\\b");
        BigDecimal margem = p.pegar("margem(?: de contribuicao)?", '%', "margem_contribuicao_pct");
        BigDecimal cac = p.pegar("cac|custo de aquisicao(?: de cliente)?", 'r', "cac");
        BigDecimal mensal = p.pegar("contribuicao mensal(?: por cliente)?|(?:cada cliente )?deixa|contribui com", 'r', "contribuicao_mensal_por_cliente");
        BigDecimal ticket = p.pegar("ticket(?: medio)?", 'r', "ticket_medio");
        BigDecimal compras = p.pegar("compras? (?:por|no|ao) ano|compra(?=s? \\d)|vezes (?:por|no|ao) ano|compras", 'q', "compras_por_cliente_ano");
        BigDecimal anos = p.pegar("anos?(?: de relacao| como cliente)?|fica", 'q', "anos_de_relacao");
        BigDecimal ads = p.pegar("gast\\w+(?: (?:em|com) (?:anuncios?|ads|marketing|trafego))?|invest\\w+(?: (?:em|com) (?:anuncios?|ads|marketing|trafego))?|(?:em|com|de) (?:anuncios?|marketing)", '$', "investimento_ads");
        BigDecimal outros = p.pegar("outros custos|comiss(?:ao|oes)|equipe|ferramentas", '$', "custo_aquisicao_extra");
        BigDecimal clientes = p.pegar("clientes novos|novos clientes|clientes", 'q', "clientes_novos");
        StringBuilder b = new StringBuilder();
        if (cac == null && ads != null && clientes != null) {
            cac = Financas.cac(ads, outros == null ? BigDecimal.ZERO : outros, clientes);
            if (cac == null) return falta("Com zero clientes novos o CAC não existe (divisão por zero).");
            b.append("CAC: ").append(din(cac)).append(" por cliente novo. ").append(outros == null ? "Não informou comissão, equipe nem ferramentas, então o CAC real deve ser maior. " : "");
        }
        BigDecimal ltv = null;
        if (querLtv) {
            ltv = Financas.ltv(ticket, compras, anos, margem);
            String q = lista("ticket médio", f(ticket), "compras por ano", f(compras), "anos que o cliente fica", f(anos), "margem de contribuição", f(margem));
            if (q != null && b.length() == 0) return falta("Para o LTV falta: " + q + ".");
            if (ltv != null) b.append("LTV: ").append(din(ltv)).append(" de contribuição por cliente durante a relação (projeção). ");
            if (ltv != null && cac != null && cac.signum() > 0) b.append("LTV/CAC: ").append(num(Financas.conta("ltv_cac", "ltv", ltv, "cac", cac))).append(ltv.compareTo(cac) < 0 ? " (abaixo de 1: perde em cada cliente). " : ". ");
        }
        if (querPayback) {
            if (mensal != null && mensal.signum() <= 0) return falta("Se o cliente não deixa contribuição por mês, o payback não existe.");
            BigDecimal pb = Financas.payback(cac, mensal);
            if (pb == null) return falta("Para o payback falta: " + lista("o CAC (ou gasto e clientes novos)", f(cac), "a contribuição mensal por cliente", f(mensal)) + ".");
            b.append("Payback: ").append(num(pb)).append(" meses para o cliente devolver o que custou.");
        }
        if (b.length() == 0) return falta("Para o CAC preciso do gasto para atrair clientes (anúncios, comissão, equipe, ferramentas) e de quantos clientes novos vieram no mesmo período.");
        return ok(p, b.toString().trim(), "CAC = gasto de aquisição / clientes novos; LTV = ticket x compras por ano x anos x margem; payback = CAC / contribuição mensal");
    }

    private static final String FIXO = "(?:custos?|despesas?|gastos?) fix[oa]s?(?: mensa(?:l|is)| totais| por mes)?";

    private Resposta equilibrio(Ped p) {
        BigDecimal fixo = p.pegar(FIXO, '$', "custos_fixos,custos_fixos_mes");
        BigDecimal margem = p.pegar("margem(?: de contribuicao)?(?: media)?", '%', null);
        BigDecimal preco = p.pegar("preco(?: de venda)?|vendo (?:cada (?:um|uma) )?(?:a|por)|vende (?:a|por)", 'r', null);
        BigDecimal custo = p.pegar("custo(?: variavel)?(?: unitario| por unidade| do produto| por peca)?|cada (?:um|uma) custa|custa", '$', null);
        if (margem == null && preco == null) margem = p.pegar("margem", '%', "margem_contribuicao_pct");
        BigDecimal unit = preco != null && custo != null ? preco.subtract(custo) : null;
        if (fixo != null && fixo.signum() < 0) return falta("Custo fixo negativo não existe. Confira o número.");
        if (margem != null && margem.compareTo(Financas.CEM) >= 0) return falta("Margem de contribuição não chega a 100% nem passa disso: seria custo zero ou negativo. Confira; se for quanto o preço está acima do custo, isso é markup.");
        if (fixo == null) return falta("Para o ponto de equilíbrio falta o custo fixo mensal (aluguel, salários, sistemas... o que sai mesmo sem vender)" + (margem == null && unit == null ? " e a margem de contribuição (ou preço e custo por unidade)" : "") + ".");
        if (margem == null && unit == null) return falta("Falta a margem de contribuição (%), ou o preço de venda e o custo variável por unidade. Com o custo fixo de " + din(fixo) + " eu fecho a conta.");
        if (unit != null && margem == null) margem = Financas.margemPct(unit, preco);
        if (margem == null || margem.signum() <= 0) return nao("Com margem zero ou negativa não existe ponto de equilíbrio: vender mais só aumenta o prejuízo. Primeiro suba o preço ou baixe o custo.");
        BigDecimal reais = Financas.equilibrioReais(fixo, margem);
        String s = "Ponto de equilíbrio: " + din(reais) + " de receita líquida por mês (" + din(fixo) + " de custo fixo / " + pc(margem) + " de margem).";
        if (unit != null) s += " São " + num(Financas.equilibrioUnidades(fixo, unit)) + " unidades por mês, cada uma deixando " + din(unit) + ".";
        s += " Abaixo disso há prejuízo; acima, a margem de cada venda vira lucro.";
        Resposta r = ok(p, s, "ponto de equilíbrio contábil = custo fixo / margem de contribuição");
        r.limite("Supõe a mesma margem e o mesmo mix em qualquer volume.");
        return r;
    }

    private Resposta preco(Ped p) {
        BigDecimal markup = p.pegar("mark ?-?up(?: de)?", '%', null);
        BigDecimal margem = p.pegar("margem(?: de contribuicao| de lucro)?(?: desejada)?(?: quero)?|quero (?:ter |ganhar |sobrar )?|sobrar|lucro(?: desejado)?", '%', null);
        BigDecimal impostos = p.pegar("impostos?(?: sobre (?:a )?venda)?|tributos", '%', null);
        BigDecimal taxas = p.pegar("taxas?(?: (?:de|do|da) (?:cartao|marketplace|venda|maquininha))?|cartao|marketplace", '%', null);
        BigDecimal comissao = p.pegar("comiss(?:ao|oes)", '%', null);
        BigDecimal outras = p.pegar("(?:despesas?|custos?) variave(?:l|is)|anuncios?|marketing", '%', null);
        BigDecimal frete = p.pegar("frete", 'r', null), embalagem = p.pegar("embalagem", 'r', null);
        BigDecimal preco = p.pegar("preco(?: de venda)?|vendo (?:a|por)|vende (?:a|por)|vendid[oa] (?:a|por)", 'r', null);
        BigDecimal custo = p.pegar("custo(?: unitario| do produto| da peca| por unidade| de (?:compra|aquisicao|producao))?(?! (?:fix|variav))|custa|compro por|paguei", 'r', null);

        if (margem != null && margem.compareTo(Financas.CEM) >= 0) return falta("Margem de " + pc(margem) + " não existe: margem é a parte do preço que sobra, e não passa de 100%. O que pode passar de 100% é o markup (preço sobre o custo): markup de " + pc(margem) + " equivale a margem de " + pc(Financas.margemDoMarkup(margem)) + ".");
        if (markup != null && markup.signum() < 0 || margem != null && margem.signum() < 0 || custo != null && custo.signum() < 0) return falta("Há um número negativo onde não pode. Confira os valores.");

        BigDecimal pctVenda = soma(impostos, taxas, comissao, outras), porUnidade = soma(frete, embalagem);
        BigDecimal base = custo == null ? null : custo.add(porUnidade);
        if (custo == null && preco == null) {
            if (markup != null) return ok(p, "Markup de " + pc(markup) + " sobre o custo é margem de " + pc(Financas.margemDoMarkup(markup)) + " sobre o preço. Não são a mesma coisa.", "margem = markup / (1 + markup)");
            if (margem != null) return ok(p, "Margem de " + pc(margem) + " sobre o preço pede markup de " + pc(Financas.markupDaMargem(margem)) + " sobre o custo (sem contar impostos e taxas).", "markup = margem / (1 - margem)");
            return falta("Para formar o preço preciso do custo do produto, dos impostos e taxas sobre a venda (%) e da margem que você quer sobrar.");
        }
        if (preco != null && custo != null) {
            if (preco.signum() <= 0) return falta("Com preço zero não há margem a calcular.");
            BigDecimal c = Financas.contribuicaoUnit(preco, custo, porUnidade, pctVenda), mc = Financas.margemPct(c, preco);
            String s = "Cada unidade deixa " + din(c) + ", margem de contribuição de " + pc(mc) + "." + (base.signum() > 0 ? " O markup sobre o custo é " + pc(preco.subtract(base).multiply(Financas.CEM).divide(base, 4, RoundingMode.HALF_UP)) + "." : "") + (c.signum() < 0 ? " Está dando prejuízo em cada venda." : "");
            Resposta r = ok(p, s, "contribuição = preço - custo - despesas por unidade - percentuais sobre o preço");
            if (pctVenda.signum() == 0) r.limite("Não informou impostos nem taxas: a margem real é menor.");
            return r;
        }
        if (custo == null) return falta("Falta o custo do produto.");
        if (margem != null) {
            BigDecimal pr = Financas.precoDivisor(base, pctVenda, margem);
            if (pr == null) return falta("Impostos, taxas e margem somam " + pc(pctVenda.add(margem)) + " do preço. Com 100% ou mais não existe preço que feche.");
            Resposta r = ok(p, "Preço mínimo para sobrar " + pc(margem) + ": " + din(pr) + ". Divisor: 1 - " + pc(pctVenda) + " de impostos e taxas - " + pc(margem) + " de margem; custo de " + din(base) + " dividido por " + num(Financas.CEM.subtract(pctVenda).subtract(margem)) + "%.", "preço = custo / (1 - impostos - taxas - margem)");
            if (pctVenda.signum() == 0) r.limite("Não informou impostos nem taxas: o preço real precisa ser maior.");
            r.limite("A margem ainda paga os custos fixos; não é o lucro.");
            if (impostos != null) r.comProfissional();
            return r;
        }
        if (markup != null) {
            BigDecimal pr = base.multiply(Financas.CEM.add(markup)).divide(Financas.CEM);
            return ok(p, "Com markup de " + pc(markup) + " o preço é " + din(pr) + ", margem de " + pc(Financas.margemDoMarkup(markup)) + " antes de impostos e taxas" + (pctVenda.signum() > 0 ? "; descontando " + pc(pctVenda) + ", a margem real é " + pc(Financas.margemPct(Financas.contribuicaoUnit(pr, base, BigDecimal.ZERO, pctVenda), pr)) : "") + ".", "preço = custo x (1 + markup)");
        }
        return falta("Falta a margem (ou o markup) que você quer, ou o preço que pretende cobrar.");
    }
    private static BigDecimal soma(BigDecimal... v) { BigDecimal s = BigDecimal.ZERO; for (BigDecimal x : v) if (x != null) s = s.add(x); return s; }

    private Resposta desconto(Ped p) {
        BigDecimal d = p.pegar("desconto", '%', null);
        BigDecimal m = p.pegar("margem(?: de contribuicao)?", '%', "margem_contribuicao_pct");
        if (d == null || m == null) return falta("Para saber se cabe o desconto preciso do percentual de desconto e da margem de contribuição do produto (preço menos custo, taxas e impostos).");
        if (m.compareTo(Financas.CEM) >= 0 || d.signum() < 0 || d.compareTo(Financas.CEM) >= 0) return falta("Confira os números: margem e desconto precisam ficar abaixo de 100%.");
        if (m.compareTo(d) <= 0) return sim(p, "Não cabe: um desconto de " + pc(d) + " come toda a margem de " + pc(m) + " e a venda fica sem sobra ou com prejuízo (margem nova " + pc(Financas.margemComDesconto(m, d)) + ").", "margem nova = (margem - desconto) / (1 - desconto)").comDecisaoHumana();
        return sim(p, "Com " + pc(d) + " de desconto a margem cai de " + pc(m) + " para " + pc(Financas.margemComDesconto(m, d)) + ". Para ganhar o mesmo dinheiro precisa vender " + pc(Financas.volumeParaEmpatar(m, d)) + " a mais.", "volume a mais = desconto / (margem - desconto)").limite("Não prevê se o cliente vai comprar mais: teste em poucos itens.").comDecisaoHumana();
    }

    private Resposta dre(Ped p) {
        BigDecimal impLucro = p.pegar("impostos? sobre (?:o )?lucro|irpj|csll", '$', "impostos_lucro");
        BigDecimal impostos = p.pegar("impostos?(?: sobre (?:a |as )?vendas?)?|tributos", '$', null);
        BigDecimal ded = p.pegar("devoluc(?:ao|oes)(?: e descontos)?|descontos|deducoes", 'r', null);
        BigDecimal cmv = p.pegar("cmv|custos? d[ao]s? (?:mercadorias?|produtos?)(?: vendid[oa]s)?|mercadorias?", 'r', "cmv");
        BigDecimal fixos = p.pegar(FIXO, 'r', "custos_fixos,custos_fixos_mes");
        BigDecimal var = p.pegar("(?:despesas?|custos?) variave(?:l|is)|taxas", '$', "variaveis_sem_ads");
        BigDecimal dep = p.pegar("depreciacao(?: e amortizacao)?|amortizacao", 'r', null);
        BigDecimal fin = p.pegar("juros|resultado financeiro|despesas? financeiras?", 'r', null);
        BigDecimal bruta = p.pegar("receita(?: bruta)?|faturamento(?: bruto)?|faturei|vendas", 'r', "receita_bruta");
        String q = lista("a receita bruta", f(bruta), "o custo das mercadorias vendidas", f(cmv), "os custos fixos", f(fixos));
        if (q != null) return falta("Para a DRE gerencial falta: " + q + ". Se tiver, mande também devoluções, impostos sobre a venda, despesas variáveis, depreciação, juros e impostos sobre o lucro, todos do mesmo mês.");
        for (Num n : p.nums) if (!n.usado && n.pct) return falta("Na DRE preciso dos valores em reais, não em percentual.");
        Map<String,BigDecimal> m = Financas.dre(bruta, ded, impostos, cmv, var, fixos, dep, fin, impLucro);
        if (m == null) return falta("Há valor negativo onde não pode. Confira os números.");
        BigDecimal liq = m.get("Receita líquida");
        StringBuilder b = new StringBuilder("DRE gerencial do período:");
        for (Map.Entry<String,BigDecimal> e : m.entrySet()) if (e.getValue().signum() != 0 || !e.getKey().startsWith("(")) { b.append("\n").append(e.getKey()).append(": ").append(din(e.getValue())); if (!e.getKey().startsWith("(") && liq.signum() > 0 && !e.getKey().startsWith("Receita")) b.append(" (").append(pc(e.getValue().multiply(Financas.CEM).divide(liq, 4, RoundingMode.HALF_UP))).append(")"); }
        Resposta r = ok(p, b.toString(), "receita - deduções - custos - despesas, na ordem da DRE");
        String z = lista("devoluções", f(ded), "impostos sobre a venda", f(impostos), "despesas variáveis", f(var), "depreciação", f(dep), "juros", f(fin), "impostos sobre o lucro", f(impLucro));
        if (z != null) r.limite("Contei como zero o que não foi informado: " + z + ".");
        r.limite("É DRE gerencial; a demonstração oficial segue o art. 187 da Lei 6.404/1976 e é do contador.");
        r.comProfissional();
        return r;
    }

    private Resposta fluxo(Ped p) {
        BigDecimal saldo = p.pegar("saldo(?: inicial| em conta| atual| em caixa)?|em caixa|caixa (?:hoje )?(?:de|com)|tenho", 'r', "saldo_inicial");
        BigDecimal entra = p.pegar("recebo|entram?|entradas?|recebimentos?(?: previstos)?|vou receber", 'r', "recebimentos_mes,recebimentos_previstos");
        BigDecimal sai = p.pegar("pago|sai|saem|saidas?|pagamentos?(?: previstos)?|vou pagar|gasto|despesas?", 'r', "pagamentos_mes,pagamentos_previstos");
        String q = lista("o saldo de hoje", f(saldo), "quanto entra por mês", f(entra), "quanto sai por mês", f(sai));
        if (q != null) return falta("Para projetar o caixa em 30, 60 e 90 dias falta: " + q + ".");
        Financas.Fluxo x = Financas.fluxo(saldo, entra, sai, null);
        if (x == null) return falta("Entradas e saídas não podem ser negativas. Confira.");
        String s = "Caixa projetado: " + din(x.em30) + " em 30 dias, " + din(x.em60) + " em 60 e " + din(x.em90) + " em 90.";
        if (x.diaNegativo >= 0) s += " Atenção: fica negativo " + (x.diaNegativo == 0 ? "já hoje" : "por volta do dia " + x.diaNegativo) + ".";
        Resposta r = sim(p, s, "saldo + entradas - saídas, mês a mês");
        r.limite("Premissas: mesmas entradas e saídas todo mês, contadas no fim do mês. Atraso de cliente, imposto ou compra grande mudam tudo; o aperto pode vir antes dentro do mês.");
        return r;
    }

    private Resposta giro(Ped p) {
        int dias = 30;
        Matcher m = Pattern.compile("\\b(?:periodo de |em |de |ultimos )?(\\d{2,3}) dias\\b").matcher(p.t);
        if (m.find()) { dias = Integer.parseInt(m.group(1)); for (Num n : p.nums) if (n.ini >= m.start(1) && n.fim <= m.end()) n.usado = true; }
        else if (p.tem("\\b(?:no ano|anual|12 meses)\\b")) dias = 365;
        BigDecimal pmr = p.pegar("pmr|prazo medio de recebimento|recebo em", 'q', null), pmp = p.pegar("pmp|prazo medio de pagamento|pago em", 'q', null), pme = p.pegar("pme|prazo medio de estoque|estoque (?:dura|fica)", 'q', null);
        BigDecimal receber = p.pegar("contas? a receber|a receber", 'r', "contas_receber"), pagar = p.pegar("contas? a pagar|a pagar|fornecedores", 'r', "contas_pagar"), estoque = p.pegar("estoque(?: medio)?", 'r', "valor_estoque");
        BigDecimal receita = p.pegar("receita|faturamento|vendas", 'r', "receita_liquida"), cmv = p.pegar("cmv|custo das mercadorias(?: vendidas)?", 'r', "cmv"), compras = p.pegar("compras", 'r', "compras");
        if (pmr == null) pmr = Financas.prazoMedio(receber, receita, dias);
        if (pme == null) pme = Financas.prazoMedio(estoque, cmv, dias);
        if (pmp == null) pmp = Financas.prazoMedio(pagar, compras, dias);
        StringBuilder b = new StringBuilder();
        BigDecimal ncg = Financas.capitalGiro(receber, estoque, pagar);
        if (ncg != null) b.append("Capital preso na operação (necessidade de capital de giro): ").append(din(ncg)).append(" = a receber + estoque - a pagar. ").append(ncg.signum() < 0 ? "Negativo: os fornecedores estão financiando a operação. " : "");
        if (pmr != null) b.append("PMR ").append(num(pmr)).append(" dias. ");
        if (pme != null) b.append("PME ").append(num(pme)).append(" dias. ");
        if (pmp != null) b.append("PMP ").append(num(pmp)).append(" dias. ");
        BigDecimal cf = Financas.cicloFinanceiro(pme, pmr, pmp);
        if (cf != null) b.append("Ciclo operacional ").append(num(Financas.cicloOperacional(pme, pmr))).append(" dias e ciclo financeiro ").append(num(cf)).append(" dias: é o tempo em que o seu dinheiro fica fora do caixa.");
        if (b.length() == 0) return falta("Para o capital de giro preciso de contas a receber, estoque (pelo custo) e contas a pagar. Para o ciclo financeiro, também receita, custo das mercadorias e compras do período (ou PMR, PME e PMP em dias).");
        Resposta r = ok(p, b.toString().trim(), "PMR = a receber / receita x dias; PME = estoque / CMV x dias; PMP = a pagar / compras x dias; ciclo = PME + PMR - PMP");
        r.limite("Período considerado: " + dias + " dias.");
        return r;
    }

    private Resposta estoque(Ped p) {
        int dias = p.tem("\\b(?:no ano|anual|12 meses)\\b") ? 365 : 30;
        BigDecimal cmv = p.pegar("cmv|custo d[ao]s? (?:mercadorias?|produtos?)(?: vendid[oa]s)?|custo das vendas|vend[oi](?: a custo)?", 'r', "cmv");
        BigDecimal est = p.pegar("estoque(?: medio)?(?: de)?", 'r', "valor_estoque");
        if (cmv == null || est == null) return falta("Para giro e cobertura preciso do estoque médio pelo custo e do custo das mercadorias vendidas no mês (" + "os dois em reais).");
        BigDecimal g = Financas.giro(cmv, est), c = Financas.cobertura(est, cmv, dias);
        if (g == null) return falta("Com estoque zero o giro não existe (divisão por zero)" + (cmv.signum() > 0 ? "; e há venda sem estoque: confira a ruptura." : "."));
        String s = "Giro: " + num(g) + " vezes em " + dias + " dias." + (c == null ? " Sem venda no período a cobertura não existe: o estoque está parado." : " Cobertura: o estoque dura " + num(c) + " dias nesse ritmo; compare com o prazo do fornecedor mais uma folga.");
        return ok(p, s, "giro = CMV / estoque; cobertura = estoque / CMV x dias");
    }

    private Resposta abc(Ped p, String pedido) {
        Map<String,BigDecimal> m = new LinkedHashMap<>();
        int i = pedido.indexOf(':');
        if (i >= 0) for (String x : pedido.substring(i + 1).split(";|,(?=\\s)|\\n")) {
            Matcher a = Pattern.compile("^\\s*(.+?)[\\s=:-]+(?:R\\$\\s*)?(\\d[\\d.]*(?:,\\d+)?)(\\s*mil)?\\s*(?:reais)?\\s*\\.?\\s*$").matcher(x);
            if (a.find()) { BigDecimal v = numero(a.group(2)); if (v != null) m.merge(a.group(1).trim(), a.group(3) == null ? v : v.multiply(BigDecimal.valueOf(1000)), BigDecimal::add); }
        }
        if (m.size() < 2) return falta("Para a curva ABC mande pelo menos dois produtos com o valor vendido, assim: curva ABC: caneca 5000, camiseta 1200, chaveiro 300.");
        List<Financas.Item> l = Financas.curvaAbc(m);
        if (l == null) return falta("Os valores somam zero: não há curva ABC.");
        StringBuilder b = new StringBuilder("Curva ABC:");
        for (Financas.Item x : l) b.append("\n").append(x.classe).append(" - ").append(x.nome).append(": ").append(din(x.valor)).append(" (").append(pc(x.parte)).append(", acumulado ").append(pc(x.acumulado)).append(")");
        Resposta r = ok(p, b.toString(), "ordem por valor; A até 80% acumulado, B até 95%, C o resto");
        r.limite("Feita pelo valor vendido; faturar mais não quer dizer lucrar mais. Para lucro, use a margem de cada produto.");
        return r;
    }

    private Resposta ebitda(Ped p) {
        BigDecimal dep = p.pegar("depreciacao(?: e amortizacao)?|amortizacao", 'r', null);
        BigDecimal ebit = p.pegar("lucro operacional|ebit(?!da)|resultado operacional", '$', null);
        if (ebit == null || dep == null) return falta("Para o EBITDA preciso do lucro operacional (antes de juros e impostos sobre o lucro) e da depreciação e amortização do período. Se preferir, mande os dados da DRE.");
        BigDecimal e = Financas.ebitda(ebit, dep);
        if (e == null) return falta("Depreciação não pode ser negativa.");
        return ok(p, "EBITDA: " + din(e) + " (lucro operacional " + din(ebit) + " + depreciação e amortização " + din(dep) + "). Não é caixa nem lucro: não conta juros, impostos, parcelas, compra de equipamento nem capital de giro.", "EBITDA = lucro operacional + depreciação + amortização");
    }

    private Resposta divida(Ped p) {
        BigDecimal ebitda = p.pegar("ebitda", '$', "ebitda");
        BigDecimal ativo = p.pegar("ativos?(?: total| totais)?", 'r', "ativo_total"), passivo = p.pegar("passivos?(?: total| exigivel)?|dividas? totais?", 'r', "passivo_exigivel");
        BigDecimal parcela = p.pegar("parcelas?(?: mensa(?:l|is))?", 'r', "parcelas_mes"), receita = p.pegar("receita|faturamento|faturo", 'r', "receita_liquida");
        BigDecimal caixa = p.pegar("caixa", 'r', "saldo_inicial"), divida = p.pegar("dividas?(?: bancarias?)?|emprestimos?|devo", 'r', "divida");
        StringBuilder b = new StringBuilder();
        BigDecimal g = Financas.endividamentoGeral(passivo, ativo);
        if (g != null) b.append("Endividamento geral: ").append(pc(g)).append(" do ativo é financiado por terceiros. ");
        BigDecimal dl = divida == null ? null : Financas.dividaLiquidaEbitda(divida, caixa == null ? BigDecimal.ZERO : caixa, ebitda);
        if (dl != null) b.append("Dívida líquida / EBITDA: ").append(num(dl)).append(" (anos de EBITDA para quitar, se nada mudar). ");
        else if (divida != null && ebitda != null && ebitda.signum() <= 0) b.append("Com EBITDA zero ou negativo a relação dívida/EBITDA não existe: a operação não gera sobra para pagar a dívida. ");
        BigDecimal c = Financas.comprometimento(parcela, receita);
        if (c != null) b.append("As parcelas tomam ").append(pc(c)).append(" da receita.");
        if (b.length() == 0) return falta("Para o endividamento preciso de um destes conjuntos: passivo exigível e ativo total; dívida, caixa e EBITDA; ou parcelas do mês e receita do mês.");
        return ok(p, b.toString().trim(), "endividamento = passivo / ativo; dívida líquida = dívida - caixa; comprometimento = parcelas / receita").comProfissional();
    }

    private Resposta contratar(Ped p) {
        BigDecimal custo = p.pegar("custo(?: total| mensal)?(?: do)?(?: (?:novo )?funcionario)?(?! fix)|funcionario (?:custa|de|por)|salario|custa|custaria", 'r', null);
        BigDecimal fixo = p.pegar(FIXO, '$', "custos_fixos,custos_fixos_mes"), margem = p.pegar("margem(?: de contribuicao)?", '%', "margem_contribuicao_pct"), receita = p.pegar("receita|faturamento|faturo|vendo", 'r', "receita_liquida");
        String q = lista("o custo mensal total do funcionário, com encargos (a área Trabalhista estima)", f(custo), "o custo fixo atual", f(fixo), "a margem de contribuição", f(margem), "a receita do mês", f(receita));
        if (q != null) return falta("Para saber se o negócio suporta falta: " + q + ".").comDecisaoHumana();
        BigDecimal antes = Financas.equilibrioReais(fixo, margem), depois = Financas.equilibrioReais(fixo.add(custo), margem);
        if (antes == null || depois == null) return falta("Com margem zero, negativa ou acima de 100% não há conta possível.");
        BigDecimal sobra = receita.multiply(margem).divide(Financas.CEM).subtract(fixo).subtract(custo);
        return sim(p, "O ponto de equilíbrio sobe de " + din(antes) + " para " + din(depois) + ". Com receita de " + din(receita) + ", o resultado do mês ficaria em " + din(sobra) + (sobra.signum() < 0 ? ": no ritmo atual, não suporta." : ": cabe no número de hoje, mas confira se sobra folga para meses fracos, férias, 13º e rescisão."), "resultado = receita x margem - custo fixo - custo do funcionário").limite("Usei o custo do funcionário que você informou; encargos e jornada são da área Trabalhista, que eu não recalculo.").comProfissional().comDecisaoHumana();
    }

    private Resposta alertas(Ped p) {
        List<Alerta> l = Alertas.avaliar(p.ctx.empresa, p.ctx.hoje);
        if (l.isEmpty()) return falta("Para responder preciso de dois períodos da empresa: receita líquida, margem de contribuição, custo fixo e, se tiver, anúncios, estoque e caixa. Sem isso não afirmo nada.");
        StringBuilder b = new StringBuilder("O que os números mostram:");
        for (int i = 0; i < Math.min(3, l.size()); i++) b.append("\n").append(l.get(i).falar());
        if (l.size() > 3) b.append("\nHá mais ").append(l.size() - 3).append(" de menor prioridade.");
        return saida(p, b.toString(), Resposta.Situacao.ESTIMATIVA, "comparação entre períodos da empresa").comDecisaoHumana();
    }

    /** Cartão de onira/academia/cfo.txt, ou da biblioteca de indicadores. Lido do arquivo a cada vez: nada fica na memória. */
    private Resposta conceito(Ped p) {
        String t = " " + p.t.replaceAll("[^a-z0-9]+", " ").trim() + " ";
        Map<String,String> c = cartao(t);
        if (c != null) return new Resposta(id(), c.get("definicao") + " Fórmula: " + c.get("formulas") + " Exemplo: " + c.get("exemplos") + " Erro comum: " + c.get("erros") + " Limite: " + c.get("limitacoes"), Resposta.Situacao.CONCEITO).fonte(c.get("fontes"));
        Shelf s = Shelf.get(); String k = Shelf.find(s.indicators, t.trim());
        if (k == null) return null;
        Shelf.Card x = s.indicators.get(k); String area = x.get("area");
        if (!area.equals("financas") && !k.matches("roas|cac|ltv|ltv_cac|payback|ticket_medio|giro_estoque|cobertura_estoque|mrr|arr")) return null;
        String nome = x.get("nome"), conta = x.get("conta").replace("variaveis_sem_ads", "despesas variáveis").replace("investimento_ads", "anúncios").replace("cmv", "CMV").replace('_', ' ');
        return new Resposta(id(), Character.toUpperCase(nome.charAt(0)) + nome.substring(1) + ": " + x.get("define") + ". Conta: " + conta + ". Como ler: " + x.get("le") + ". Limite: " + x.get("limita") + ".", Resposta.Situacao.CONCEITO).fonte("biblioteca de indicadores da ONIRA (prática de gestão, não é norma)");
    }
    /** O cartão cujo apelido mais longo aparece na frase. */
    static Map<String,String> cartao(String frase) {
        Map<String,String> melhor = null, atual = null; int[] tam = {0}; int atualTam = 0;
        InputStream in = Cfo.class.getResourceAsStream("/onira/academia/cfo.txt");
        if (in == null) return null;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String s = r.readLine(); ; s = r.readLine()) {
                if (s == null || s.startsWith("@")) {
                    if (atual != null && atualTam > tam[0]) { melhor = atual; tam[0] = atualTam; }
                    if (s == null) return melhor;
                    atual = new LinkedHashMap<>(); atualTam = 0; continue;
                }
                int i = s.indexOf(':'); if (atual == null || i < 0) continue;
                String k = s.substring(0, i).trim(), v = s.substring(i + 1).trim(); atual.put(k, v);
                if (k.equals("tambem")) for (String n : v.split(",")) { String a = Text.key(n); if (a.length() > atualTam && frase.contains(" " + a + " ")) atualTam = a.length(); }
            }
        } catch (IOException e) { return null; }
    }
}
