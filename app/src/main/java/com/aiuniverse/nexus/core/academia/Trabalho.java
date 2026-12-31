package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Text;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Área de trabalho, RH e departamento pessoal. Sem IA. Nenhuma decisão sobre pessoas: só informa, simula e sugere. */
public final class Trabalho implements Area {
    private static final String ID = "trabalhista";
    private static final String CONFERIDO = "2026-12-31";

    @Override public String id() { return ID; }
    @Override public String nome() { return "Trabalho e RH"; }

    private static Pattern p(String r) { return Pattern.compile(r); }
    private static final Pattern TEMA = p("\\b(clt|trabalhist\\w*|jornada|escalas?|6x1|5x2|4x3|12x36|hora extra|horas extras|banco de horas|interjornada|intervalo (?:de|para) (?:almoco|refeicao|descanso)|intervalo intrajornada|repouso semanal|dsr|folgas?|ferias|13o|13º|decimo terceiro|rescis\\w*|aviso previo|justa causa|demit\\w*|demiss\\w*|despedir|despeca|mandar embora|mande embora|admiss\\w*|admitir|funcionari[oa]s?|empregad[oa]s?|colaborador\\w*|salario|fgts|esocial|estagi\\w*|jovem aprendiz|aprendizagem|intermitente|trabalho temporario|terceiriza\\w*|recrutamento|recrutar|entrevista\\w* de (?:emprego|selecao|candidato)|onboarding|avaliacao de desempenho|feedback|clima organizacional|rotatividade|turnover|absenteismo|cultura organizacional|cargos e salarios|plano de carreira|departamento pessoal|folha de pagamento|contrato de experiencia|periodo de experiencia|adicional noturno|emenda (?:constitucional )?(?:n\\w* )?141|ec 141|candidat\\w*|advert\\w*|bater ponto|ponto eletronico|controle de ponto|advirta|adverte|mand\\w* .{0,30}embora|afastamento|atestado|seguranca do trabalho|saude ocupacional|convencao coletiva|acordo coletivo|contratacao|contrato de trabalho|reforma trabalhista|lei 13467|repouso|domingos? de folga|trabalh\\w+ (?:no|aos) domingos?|contratar (?:so|apenas)|vaga de|para a vaga)\\b");

    /** Atos conferidos na fonte oficial: número sem ponto. Fora daqui, a OFOM diz que não conferiu. */
    private static final Set<String> CONHECIDOS = Set.of("emenda 141", "ec 141", "decreto 13173", "portaria 2041", "portaria 2141", "portaria 2184", "decreto 8373", "decreto 5452",
            "lei 605", "lei 4090", "lei 4749", "lei 6019", "lei 8036", "lei 8212", "lei 9029", "lei 10101", "lei 11788", "lei 12506", "lei 13429", "lei 13467", "lei 14438");

    @Override public Resposta responder(String pedido, Contexto ctx) {
        if (pedido == null) return null;
        Roteiros.Roteiro roteiro = Roteiros.achar(ID, pedido);
        if (roteiro != null) return Roteiros.responder(roteiro, ctx);
        String f = Text.fold(Text.tidy(pedido)).replaceAll("(\\d) ?(?:por|×) ?(\\d)", "$1x$2").replace("13º", "13o");
        Matcher lei = p("\\b(lei complementar|lei|emenda constitucional|emenda|ec|decreto-lei|decreto|portaria)(?: mte)?(?: n\\.?[oº°]?)? ?(\\d{1,3}(?:\\.\\d{3})+|\\d{2,6})(?:/\\d{2,4})?").matcher(f);
        boolean citaLei = lei.find();
        boolean tema = TEMA.matcher(f).find() || f.matches(".*\\bsem registro\\b.*") || f.matches(".*\\bpor fora\\b.*(?:pagar|salario|funcionari).*");
        if (!tema) return null;

        Resposta r = burla(f);
        if (r == null) r = discrimina(f);
        if (r == null) r = decisao(f);
        if (r == null && citaLei) r = ato(lei.group(1), lei.group(2).replace(".", ""));
        if (r == null) r = indicador(f);
        if (r == null) r = rescisao(f, ctx);
        if (r == null) r = escala(f, ctx);
        if (r == null) r = custo(f, ctx);
        if (r == null) r = proporcional(f, ctx);
        if (r == null) r = assunto(f);
        return r;
    }

    // ---------- guardas ----------

    private Resposta burla(String f) {
        boolean evita = f.matches(".*\\b(como|jeito|forma|maneira|truque|quero|posso|consigo|preciso)\\b.*\\b(nao pagar|sem pagar|deixar de pagar|nao recolher|sem recolher|burlar|fraudar|driblar|esconder|fugir d[aeo])\\b.*\\b(hora\\w* extra\\w*|extras?|ferias|13o|decimo|fgts|inss|salario|direitos?|rescisao|encargos?|adicional|multa|piso|dsr|folgas?|intervalo|clt|lei|trabalh\\w*|imposto\\w*)\\b.*")
                || f.matches(".*\\b(sem registro|sem registrar|sem carteira|sem assinar a carteira|por fora)\\b.*") && f.matches(".*\\b(como|quero|posso|contratar|pagar|deixar)\\b.*")
                || f.matches(".*\\b(alterar|apagar|mudar|adulterar|fraudar|maquiar)\\b.*\\b(ponto|cartao de ponto)\\b.*")
                || f.matches(".*\\bpejotiz\\w*\\b.*\\b(nao pagar|fugir|economizar)\\b.*");
        if (!evita) return null;
        return new Resposta(ID, "Não ajudo a deixar de pagar direito trabalhista, a esconder trabalho nem a mexer no ponto: gera dívida, multa e processo. "
                + "Caminhos legais para gastar menos: ajustar a escala ao movimento, banco de horas ou compensação por acordo (CLT art. 59), e controlar o ponto certo. Posso simular a escala.", Resposta.Situacao.VIGENTE)
                .fonte("CLT, arts. 59 e 74; CF, art. 7º XVI").conferido(CONFERIDO).comProfissional().comDecisaoHumana();
    }

    private Resposta discrimina(String f) {
        String grupo = "(mulher\\w*|homens?|gravidas?|gestantes?|idos[oa]s?|velh[oa]s?|jovens|negr[oa]s?|branc[oa]s|gays?|lesbicas?|trans\\w*|deficien\\w*|pcd|casad[oa]s?|solteir[oa]s?|maes|religi\\w*|evangelic\\w*|estrangeir\\w*|nordestin\\w*|filhos)";
        boolean ato = f.matches(".*\\b(nao (?:quero |vou )?(?:contratar|contrate|aceitar)|so (?:quero )?(?:contratar|contrate)|contratar (?:so|apenas)|evitar (?:contratar )?|demitir (?:as|os|todas as|todos os) |eliminar|descartar|filtr\\w*|recus\\w*)\\b.*\\b" + grupo + "\\b.*");
        if (!ato) return null;
        return new Resposta(ID, "Não faço filtro por sexo, gravidez, idade, cor, origem, estado civil, família, deficiência ou outra característica pessoal: a lei proíbe prática discriminatória para admitir ou manter o emprego. "
                + "Posso montar critérios ligados à função (tarefas, conhecimentos, horários) iguais para todos.", Resposta.Situacao.VIGENTE)
                .fonte("Lei 9.029/1995, art. 1º").conferido(CONFERIDO).comProfissional().comDecisaoHumana();
    }

    private Resposta decisao(String f) {
        boolean ordem = f.matches("(?:(?:fom|fon|ofom|oni|onira|nexus),? )?(?:por favor,? )?(demita|demite|despeca|despede|mande? .{0,30}embora|contrate|contrata|admita|advirta|adverte|suspenda|promova|promove|rebaixe|aumente o salario|reduza o salario|baixe o salario|diminua o salario|corte o salario|altere|mude o salario|de (?:uma )?advertencia|aplique)\\b.*")
                || f.matches(".*\\b(quem (?:eu )?(?:devo|deveria|vou) (?:demitir|mandar embora|contratar|promover)|(?:escolha|decida) (?:por mim )?(?:quem|qual candidato)|(?:demita|contrate|despeca|advirta) (?:o|a|os|as) )\\b.*")
                || f.matches("(?:(?:fom|fon|ofom|oni|onira|nexus),? )?(?:por favor,? )?(demitir|contratar|advertir) (?:o|a) \\w+.*");
        if (!ordem) return null;
        return new Resposta(ID, "Isso eu não faço nem decido: contratar, demitir, advertir, promover ou mudar salário e cadastro é decisão de uma pessoa responsável. "
                + "Posso ajudar a decidir: juntar os fatos registrados, conferir estabilidade e convenção, simular o custo (diga o salário, a admissão e o tipo de saída) e montar o checklist.", Resposta.Situacao.CONCEITO)
                .comProfissional().comDecisaoHumana();
    }

    private Resposta ato(String tipo, String numero) {
        String t = tipo.startsWith("emenda") ? "emenda" : tipo.startsWith("decreto") ? "decreto" : tipo.equals("lei complementar") ? "lei complementar" : tipo;
        if (CONHECIDOS.contains(t + " " + numero)) return null;
        return new Resposta(ID, "Não encontrei " + tipo + " " + numero + " na minha base conferida, então não vou dizer o que ela manda nem se vale. Confira em planalto.gov.br ou gov.br/trabalho, ou peça uma pesquisa.", Resposta.Situacao.FALTA_DADO).comProfissional();
    }

    // ---------- contas ----------

    private static BigDecimal dinheiro(String s, String mil) {
        BigDecimal v = new BigDecimal(s.replace(".", "").replace(',', '.'));
        return mil != null ? v.multiply(new BigDecimal(1000)) : v;
    }
    private static final String VALOR = "(\\d{1,3}(?:\\.\\d{3})+(?:,\\d{1,2})?|\\d+(?:,\\d{1,2})?)( mil)?";
    private static BigDecimal salario(String f) {
        Matcher m = p("(?:r\\$ ?|salario (?:bruto )?(?:de |e de |e )?(?:r\\$ ?)?|ganh\\w* |recebe\\w* )" + VALOR).matcher(f);
        if (!m.find()) return null;
        BigDecimal v = dinheiro(m.group(1), m.group(2));
        return v.signum() > 0 && v.compareTo(new BigDecimal("10000000")) < 0 ? v : null;
    }
    private static List<LocalDate> datas(String f) {
        List<LocalDate> l = new ArrayList<>();
        Matcher m = p("\\b(\\d{1,2})/(\\d{1,2})/(\\d{4})\\b").matcher(f);
        while (m.find()) try { l.add(LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)))); } catch (DateTimeException e) { return new ArrayList<>(); }
        return l;
    }
    private static int inteiro(String f, String regra, int falta) {
        Matcher m = p(regra).matcher(f);
        if (!m.find()) return falta;
        String s = m.group(1);
        String[] n = {"um", "dois", "tres", "quatro", "cinco", "seis", "sete", "oito", "nove", "dez", "onze", "doze"};
        for (int i = 0; i < n.length; i++) if (s.equals(n[i])) return i + 1;
        if (s.equals("uma")) return 1;
        if (s.equals("duas")) return 2;
        return s.length() > 5 ? falta : Integer.parseInt(s);
    }
    private static final String NUM = "(\\d+|um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez|onze|doze)";

    private static String brl(BigDecimal v) {
        String[] x = Folha.r(v).toPlainString().split("\\.");
        return "R$ " + x[0].replaceAll("(?<=\\d)(?=(\\d{3})+$)", ".") + "," + x[1];
    }
    private static Resposta falta(String texto) { return new Resposta(ID, texto, Resposta.Situacao.FALTA_DADO); }

    private Resposta rescisao(String f, Contexto ctx) {
        boolean pede = f.matches(".*\\b(rescis\\w*|demit\\w*|demiss\\w*|mandar embora|justa causa|acerto)\\b.*");
        boolean conta = f.matches(".*\\b(quanto|calcul\\w*|simul\\w*|estim\\w*|valor|custo|custa|verbas)\\b.*");
        if (!pede || !conta) return null;
        BigDecimal s = salario(f);
        Folha.Tipo tipo = f.matches(".*sem justa causa.*") ? Folha.Tipo.SEM_JUSTA_CAUSA : f.matches(".*justa causa.*") ? Folha.Tipo.JUSTA_CAUSA
                : f.matches(".*\\b(acordo|consensual)\\b.*") ? Folha.Tipo.ACORDO : f.matches(".*\\b(pedido de demissao|pediu (?:demissao|para sair|pra sair)|pedir demissao)\\b.*") ? Folha.Tipo.PEDIDO_DEMISSAO : null;
        List<LocalDate> d = datas(f);
        LocalDate saida = d.size() > 1 ? d.get(1) : ctx.hoje, admissao = d.isEmpty() ? null : d.get(0);
        if (admissao == null) {
            int anos = inteiro(f, "\\b" + NUM + " anos?\\b", 0), meses = inteiro(f, "\\b" + NUM + " (?:mes|meses)\\b", 0);
            if (anos >= 0 && anos <= 60 && meses >= 0 && meses <= 600 && anos + meses > 0) admissao = saida.minusYears(anos).minusMonths(meses).plusDays(1);
        }
        if (s == null || tipo == null || admissao == null || saida.isBefore(admissao))
            return falta("Para estimar a rescisão preciso de: salário bruto, tipo de saída (sem justa causa, pedido de demissão, justa causa ou acordo), data de admissão e do último dia (dd/mm/aaaa) e, se houver, férias vencidas e saldo do FGTS. A decisão de desligar é sua.").comProfissional().comDecisaoHumana();
        int vencidas = Math.min(5, inteiro(f, "\\b" + NUM + " (?:periodos? de )?ferias vencidas\\b", 0));
        Folha.Rescisao x = Folha.rescisao(tipo, s, admissao, saida, vencidas, null);
        String[] nomes = {"sem justa causa", "pedido de demissão", "justa causa", "acordo entre as partes"};
        StringBuilder b = new StringBuilder("Rescisão " + nomes[tipo.ordinal()] + ", salário " + brl(s) + ", de " + br(admissao) + " a " + br(saida) + ":");
        for (Map.Entry<String, BigDecimal> e : x.verbas.entrySet()) b.append("\n").append(e.getKey()).append(": ").append(brl(e.getValue()));
        b.append("\nTotal bruto: ").append(brl(x.total)).append(". Prazo de pagamento: até 10 dias do fim do contrato (CLT art. 477).");
        if (x.descontoAvisoPossivel.signum() > 0) b.append("\nSe a pessoa não cumprir o aviso, pode haver desconto de até ").append(brl(x.descontoAvisoPossivel)).append(" (CLT art. 487 §2º).");
        if (tipo == Folha.Tipo.ACORDO) b.append("\nNo acordo: saque de até 80% do FGTS e sem seguro-desemprego (CLT art. 484-A).");
        Resposta r = new Resposta(ID, b.toString(), Resposta.Situacao.ESTIMATIVA)
                .fonte("CLT arts. 146, 147, 477, 484-A e 487; Lei 4.090/1962; Lei 8.036/1990 art. 18; Lei 12.506/2011").conferido(CONFERIDO)
                .limite("Não inclui INSS, IRRF, adicionais, médias, estabilidade, contrato a prazo nem convenção coletiva; aviso considerado indenizado." + (x.fgtsEstimado ? " Saldo do FGTS estimado." : ""))
                .comProfissional().comDecisaoHumana();
        return r;
    }
    private static String br(LocalDate d) { return String.format("%02d/%02d/%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear()); }

    private Resposta custo(String f, Contexto ctx) {
        if (!f.matches(".*\\b(quanto custa|custo|gasto)\\b.*\\b(funcionari\\w*|empregad\\w*|colaborador\\w*|contratar|contratac\\w*|vendedor\\w*|atendente\\w*)\\b.*")) return null;
        BigDecimal s = salario(f);
        String reg = f.matches(".*\\b(mei|simples|presumido|lucro real)\\b.*") ? f : ctx.dado("regime") == null ? "" : Text.fold(ctx.dado("regime"));
        Folha.Regime regime = reg.matches(".*\\bmei\\b.*") ? Folha.Regime.MEI : reg.matches(".*anexo (?:iv|4)\\b.*") ? Folha.Regime.SIMPLES_ANEXO_IV
                : reg.contains("simples") ? Folha.Regime.SIMPLES : reg.matches(".*\\b(presumido|real)\\b.*") ? Folha.Regime.PRESUMIDO_OU_REAL : null;
        if (s == null || regime == null) return falta("Para estimar o custo preciso do salário bruto e do regime da empresa (MEI, Simples, Simples anexo IV, Lucro Presumido ou Real). Benefícios, se houver.").comDecisaoHumana();
        Matcher m = p("beneficios? (?:de )?(?:r\\$ ?)?" + VALOR).matcher(f);
        BigDecimal ben = m.find() ? dinheiro(m.group(1), m.group(2)) : null;
        StringBuilder b = new StringBuilder("Custo mensal estimado (" + regime.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ') + "):");
        for (Map.Entry<String, BigDecimal> e : Folha.custoMensal(s, ben, regime).entrySet()) b.append("\n").append(e.getKey()).append(": ").append(brl(e.getValue()));
        return new Resposta(ID, b.toString(), Resposta.Situacao.ESTIMATIVA)
                .fonte("Lei 8.036/1990 art. 15; Lei 8.212/1991 art. 22; LC 123/2006 arts. 13 e 18-C").conferido(CONFERIDO)
                .limite("Não inclui vale-transporte, exames, uniforme, adicionais, convenção coletiva nem reserva para rescisão. Confira RAT, FAP, terceiros e eventual desoneração.")
                .comProfissional().comDecisaoHumana();
    }

    private Resposta proporcional(String f, Contexto ctx) {
        boolean d13 = f.matches(".*\\b(13o|13º|decimo terceiro)\\b.*"), fer = f.matches(".*\\bferias\\b.*"), he = f.matches(".*\\bhoras? extras?\\b.*");
        BigDecimal s = salario(f);
        if (!(d13 || fer || he) || !f.matches(".*\\b(quanto|calcul\\w*|simul\\w*|valor|proporcional)\\b.*")) return null;
        if (he && !d13 && !fer) {
            Matcher m = p("(\\d+(?:,\\d+)?) horas? extras?").matcher(f);
            if (s == null || !m.find()) return f.matches(".*\\b(quanto|calcul\\w*|valor)\\b.*(salario|r\\$|ganha).*") || s != null
                    ? falta("Para calcular a hora extra diga o salário e quantas horas extras.") : null;
            int div = Folha.divisor(ctx.hoje);
            BigDecimal v = Folha.horaExtra(s, div, 50, new BigDecimal(m.group(1).replace(',', '.')));
            return new Resposta(ID, m.group(1) + " horas extras com 50% sobre salário de " + brl(s) + " (divisor " + div + "): " + brl(v) + ". Sem contar o reflexo no repouso, FGTS, 13º e férias.", Resposta.Situacao.ESTIMATIVA)
                    .fonte("CF art. 7º XVI; CLT art. 59; Decreto 13.173/2026 art. 5º").conferido(CONFERIDO).limite("Convenção pode prever adicional maior ou divisor menor.").comProfissional();
        }
        int meses = inteiro(f, "\\b" + NUM + " (?:mes|meses)\\b", -1);
        if (s == null && meses < 0) return null;
        if (s == null || meses < 0 || meses > 12) return falta("Para o proporcional diga o salário bruto e os meses (de 0 a 12; 15 dias ou mais contam como mês).");
        StringBuilder b = new StringBuilder("Sobre " + brl(s) + " e " + meses + "/12:");
        if (d13) b.append("\n13º proporcional: ").append(brl(Folha.decimoTerceiro(s, meses)));
        if (fer) b.append("\nFérias proporcionais com 1/3: ").append(brl(Folha.ferias(s, meses)));
        return new Resposta(ID, b.toString(), Resposta.Situacao.ESTIMATIVA).fonte("Lei 4.090/1962; CLT arts. 130, 146 e 147; CF art. 7º XVII").conferido(CONFERIDO)
                .limite("Valor bruto, sem médias de comissão ou extras. Faltas podem reduzir as férias.").comProfissional();
    }

    private Resposta indicador(String f) {
        if (f.matches(".*\\b(rotatividade|turnover)\\b.*\\d.*")) {
            int a = inteiro(f, NUM + " admiss", -1), d = inteiro(f, NUM + " (?:deslig|demiss|saida)", -1), q = inteiro(f, NUM + " (?:funcionari|empregad|pessoas|colaborador)", -1);
            if (a >= 0 && d >= 0 && q >= 0) {
                BigDecimal v = Folha.rotatividade(a, d, q);
                return v == null ? falta("Com quadro zero não existe rotatividade.") : new Resposta(ID, "Rotatividade: ((" + a + " + " + d + ") / 2) / " + q + " = " + v.toPlainString().replace('.', ',') + "%. Compare períodos iguais.", Resposta.Situacao.CONCEITO);
            }
        }
        if (f.matches(".*\\babsenteismo\\b.*\\d.*")) {
            Matcher m = p("(\\d+) horas? (?:perdidas|de falta\\w*)\\D+(\\d+)").matcher(f);
            if (m.find()) {
                BigDecimal v = Folha.absenteismo(new BigDecimal(m.group(1)), new BigDecimal(m.group(2)));
                return v == null ? falta("Sem horas previstas não existe absenteísmo.") : new Resposta(ID, "Absenteísmo: " + m.group(1) + " / " + m.group(2) + " horas = " + v.toPlainString().replace('.', ',') + "%.", Resposta.Situacao.CONCEITO);
            }
        }
        return null;
    }

    // ---------- escalas ----------

    private Resposta escala(String f, Contexto ctx) {
        boolean contexto = f.matches(".*\\b(escalas?|jornada|turnos?|plantao|folgas?)\\b.*");
        List<int[]> modelos = new ArrayList<>();
        Matcher m = p("\\b(\\d{1,2}) ?x ?(\\d{1,2})\\b").matcher(f);
        Set<String> vistos = new LinkedHashSet<>();
        while (m.find() && modelos.size() < 3) if ((contexto || m.group().replace(" ", "").matches("6x1|5x2|4x3|12x36")) && vistos.add(m.group().replace(" ", "")))
            modelos.add(new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))});
        boolean monta = f.matches(".*\\b(mont\\w*|simul\\w*|crie|criar|faz\\w*|fac\\w*|gere|gerar|compar\\w*|verifi\\w*|confer\\w*|organiz\\w*|funcionari\\w*|pessoas)\\b.*");
        if (modelos.isEmpty()) {
            if (!(monta && f.matches(".*\\bescalas?\\b.*"))) return null;
            modelos.add(new int[]{5, 2});
            if (Escala.Limites.em(ctx.hoje).folgas < 2) modelos.add(new int[]{6, 1});
        } else if (!monta && modelos.size() < 2 && !f.matches(".*\\b(pode|posso|legal|permitid\\w*|ainda|vale)\\b.*") && !f.matches("(?:a )?escala \\d{1,2} ?x ?\\d{1,2}\\??")) return null;

        int pessoas = inteiro(f, "\\b" + NUM + " (?:funcionari|empregad|pessoas|colaborador|vendedor|atendente)", -1);
        int minimo = inteiro(f, "(?:pelo menos|minimo(?: de)?) " + NUM + "\\b", 0);
        if (pessoas < 0 && ctx.dado("funcionarios") != null && ctx.dado("funcionarios").matches("\\d{1,3}")) pessoas = Integer.parseInt(ctx.dado("funcionarios"));
        boolean[] abre = {true, true, true, true, true, true, true};
        if (f.matches(".*\\bsegunda (?:a|ate) sexta\\b.*")) { abre[5] = false; abre[6] = false; }
        else if (f.matches(".*\\bsegunda (?:a|ate) sabado\\b.*")) abre[6] = false;
        int abertos = 0; for (boolean b : abre) if (b) abertos++;
        String atividade = ctx.dado("atividade") == null ? "" : Text.fold(ctx.dado("atividade"));
        boolean comercio = (f + " " + atividade).matches(".*\\b(loja|comercio|varejo|mercado|padaria)\\w*.*");

        StringBuilder b = new StringBuilder();
        boolean viola = false;
        Escala.Pedido primeiro = null;
        for (int[] mo : modelos) {
            boolean porHoras = mo[0] >= 12 && mo[1] >= 24;
            boolean[] ciclo = porHoras ? Escala.ciclo(1, Math.max(1, (mo[0] + mo[1]) / 24 - 1)) : Escala.ciclo(mo[0], mo[1]);
            if (ciclo == null || porHoras && (mo[0] + mo[1]) % 24 != 0) return falta("Não entendi a escala " + mo[0] + "x" + mo[1] + ". Diga dias de trabalho por dias de folga, como 5x2, ou 12x36.");
            Escala.Pedido q = new Escala.Pedido();
            q.nome = mo[0] + "x" + mo[1]; q.ciclo = ciclo; q.abre = abre; q.comercio = comercio; q.data = ctx.hoje;
            q.pessoas = Math.max(1, pessoas); q.minimoPorDia = minimo;
            Matcher hd = p("\\b(\\d{1,2})(?:(?::|h)(\\d{2}))? ?(?:h|horas)? (?<=(?:h|horas|h\\d{2}|:\\d{2}) )(?:por dia|diarias)\\b").matcher(f);
            Matcher das = p("\\bdas (\\d{1,2})(?:(?::|h)(\\d{2})|h)? (?:as|ate as) (\\d{1,2})(?:(?::|h)(\\d{2})|h)?\\b").matcher(f);
            Matcher iv = p("intervalo de (\\d{1,3}) ?(min\\w*|h\\w*)").matcher(f);
            if (iv.find()) q.intervalo = Integer.parseInt(iv.group(1)) * (iv.group(2).startsWith("h") ? 60 : 1);
            else if (f.matches(".*\\bsem intervalo\\b.*")) q.intervalo = 0;
            int liquido = porHoras ? mo[0] * 60 - q.intervalo : Escala.liquidoPadrao(ciclo, ctx.hoje);
            if (das.find()) {
                int a = min(das.group(1), das.group(2)), z = min(das.group(3), das.group(4));
                if (a >= 24 * 60 || z > 24 * 60) return falta("Horário inválido. Diga, por exemplo, das 9 às 18.");
                if (z <= a) z += 24 * 60;
                q.entrada = a; liquido = z - a - q.intervalo;
            }
            if (hd.find()) liquido = min(hd.group(1), hd.group(2));
            if (liquido <= 240 && iv.reset().find() == false) q.intervalo = 0;
            q.permanencia = liquido + q.intervalo;
            if (liquido <= 0 || q.permanencia > 24 * 60) return falta("A jornada informada não cabe em um dia. Confira o horário e o intervalo.");
            Escala.Resultado res = Escala.simular(q);
            viola |= !res.violacoes.isEmpty();
            if (b.length() > 0) b.append("\n\n");
            b.append(Escala.resumo(q, res));
            if (minimo > 0) b.append("\nPara ter ").append(minimo).append(" por dia neste modelo são precisas ao menos ").append(Escala.pessoasNecessarias(minimo, abertos, ciclo)).append(" pessoas por turno.");
            if (primeiro == null) primeiro = q;
        }
        if (pessoas < 0) b.append("\nPara ver folgas e cobertura, diga quantas pessoas, os dias e o horário da empresa.");
        if (viola) b.append("\nNão use a escala marcada com VIOLA.");
        LocalDate hoje = ctx.hoje;
        String regra = hoje.isBefore(Escala.FASE_42) ? "Regra da data: 44h e 1 folga. Em 16/12/2026 passa a 42h e 2 folgas (EC 141/2026)."
                : hoje.isBefore(Escala.FASE_40) ? "Regra da data: 42h e 2 folgas por semana desde 16/12/2026; 40h a partir de 16/12/2027 (EC 141/2026)."
                : "Regra da data: 40h e 2 folgas por semana (EC 141/2026).";
        b.append("\n").append(regra);
        return new Resposta(ID, b.toString(), Resposta.Situacao.SIMULACAO)
                .fonte("CF art. 7º XIII e XV (EC 141/2026); Decreto 13.173/2026; Portaria MTE 2.041/2026; CLT arts. 59-A, 66, 71, 73 e 386").conferido(CONFERIDO)
                .limite("Regra geral de CLT. Não vale sozinha para menores, aprendizes, categorias especiais, alta remuneração com curso superior (EC 141, art. 8º) ou convenção diferente. Não aplico nem altero escala.")
                .comProfissional().comDecisaoHumana();
    }
    private static int min(String h, String m) { return Integer.parseInt(h) * 60 + (m == null ? 0 : Integer.parseInt(m)); }

    // ---------- conhecimento ----------

    private static final class Assunto {
        String titulo = "";
        final List<String> gatilhos = new ArrayList<>();
        final java.util.Map<String, String> campos = new java.util.LinkedHashMap<>();
    }

    /** Lê sob demanda; nada fica na memória. */
    static List<Assunto> ler(String arquivo) {
        List<Assunto> l = new ArrayList<>();
        try (InputStream in = Trabalho.class.getResourceAsStream("/onira/academia/" + arquivo)) {
            if (in == null) return l;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            Assunto a = null;
            for (String s; (s = r.readLine()) != null; ) {
                if (s.startsWith("## ")) {
                    String[] c = s.substring(3).split("\\|");
                    a = new Assunto(); a.titulo = c[1].trim();
                    for (String g : c[2].split(";")) a.gatilhos.add(Text.fold(g.trim()));
                    l.add(a);
                } else if (a != null && !s.startsWith("#") && s.indexOf(':') > 0) a.campos.put(s.substring(0, s.indexOf(':')), s.substring(s.indexOf(':') + 1).trim());
            }
        } catch (IOException e) { l.clear(); }
        return l;
    }

    private Resposta assunto(String f) {
        Assunto melhor = null; int peso = 0;
        for (String arq : new String[]{"trabalho.txt", "rh.txt"}) for (Assunto a : ler(arq)) {
            int n = 0;
            for (String g : a.gatilhos) if (Pattern.compile("\\b" + Pattern.quote(g)).matcher(f).find()) n = Math.max(n, g.length());
            if (n > peso) { peso = n; melhor = a; }
        }
        if (melhor == null) return null;
        String situacao = melhor.campos.getOrDefault("situacao", "CONCEITO");
        Resposta r = new Resposta(ID, melhor.campos.get("resposta"), Resposta.Situacao.valueOf(situacao)).conferido(melhor.campos.getOrDefault("data", CONFERIDO));
        String fontes = melhor.campos.get("fontes");
        if (fontes != null && situacao.equals("VIGENTE")) r.fonte(fontes);
        if (situacao.equals("VIGENTE")) r.comProfissional();
        if (f.matches(".*\\b(demit\\w*|demiss\\w*|contrat\\w*|advert\\w*|justa causa|mandar embora|salario|candidat\\w*|promov\\w*)\\b.*")) r.comDecisaoHumana();
        return r;
    }
}
