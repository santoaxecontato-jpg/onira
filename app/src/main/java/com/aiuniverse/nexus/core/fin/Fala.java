package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Text;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the person said about money, read by rules. It does not look at the book and changes nothing. */
final class Fala {
    /** An installment as said: open ones have no payment date. */
    static final class Part { long value; LocalDate due; boolean paid; Part(long v, LocalDate d, boolean p) { value = v; due = d; paid = p; } }
    /** kind: lancar, baixa, consulta, regra, desfazer. */
    String kind = "", ask = ""; boolean in, sale, purchase, plain; long value; LocalDate date; String person = "", place = "", items = "", head = "", about = "", what = ""; boolean supplier, vendor; int every;
    final List<Part> parts = new ArrayList<>();

    static String capital(String n) { StringBuilder b = new StringBuilder(); for (String w : n.trim().split("\\s+")) { if (w.isEmpty()) continue; if (b.length() > 0) b.append(' '); b.append(w.matches("(?i)da|de|do|das|dos|e") && b.length() > 0 ? w.toLowerCase(java.util.Locale.ROOT) : Character.toUpperCase(w.charAt(0)) + w.substring(1)); } return b.toString(); }
    static String clean(String said) { return Text.tidy(said).replaceAll("[\\s.!?]+$", "").replaceFirst("(?iu)^(?:(?:ei|oi|ok|olá|ola)[, ]+)?(?:(?:fom|fon|ofom|oni|ôni|onira|nexus)\\b[,.!: ]*)?", "").replaceFirst("(?iu)^(?:por favor[, ]+)", ""); }

    static Fala read(String said, LocalDate today) {
        if (said == null || said.length() > 400) return null; String s = Valor.digits(clean(said)), f = Text.fold(s); if (f.length() < 4) return null;
        Fala x = new Fala(); x.date = today;
        if (f.matches("(?:desfaz\\w*|desfaca|(?:apag\\w+|cancel\\w+|remov\\w+|exclu\\w+) (?=.*\\bultim[oa]\\b))(?: (?:o|a|esse|essa|este|esta))?(?: ultim[oa])? (?:lancamento|venda|gasto|compra|despesa|recebimento|baixa)(?: das? financas)?(?: que (?:eu )?(?:fiz|lancei))?")) { x.kind = "desfazer"; return x; }
        if (x.rule(s, f)) return x;
        if (x.query(s, f, today)) return x;
        return x.statement(s, f, today) ? x : null;
    }

    private boolean rule(String s, String f) {
        Matcher m = Pattern.compile("^(?:sempre que|toda vez que|quando) (?:for|aparecer|tiver|vier|chegar) (?:o |a |um |uma |da |de |do )?(.{2,40}?),? (?:e(?: para| pra)?(?: colocar (?:em|como))?|coloca(?:r)?(?: em| como| na categoria)?|coloque(?: em| como)?|classifi\\w+ (?:como|em)|vai (?:para|pra|em)|entra (?:em|como)|lanca(?:r)? (?:em|como)) (?:a categoria )?(.{3,40})$").matcher(f);
        if (!m.find()) return false; kind = "regra"; about = s.substring(m.start(1), m.end(1)); what = m.group(2); return true;
    }

    /* ---- questions ---- */
    static final String PERIOD = "(?:hoje|ontem|(?:n?est|n?ess)[ae] (?:semana|mes|ano)|(?:na )?semana passada|(?:(?:no|do) )?mes passado|(?:(?:n[ao]|do|da|deste|desse|neste|nesse) )?(?:mes|semana|ano)|(?:em|de|no mes de) (?:" + String.join("|", Valor.MONTHS) + ")(?: de \\d{4})?|ate agora)";
    private static final String PERIOD_ONLY = "(?: " + PERIOD + ")+";
    /** {from, to} and how to say it; this month when nothing was said. */
    static LocalDate[] period(String k, LocalDate t) {
        if (k.matches(".*\\bhoje\\b.*")) return new LocalDate[]{t, t}; if (k.matches(".*\\bontem\\b.*")) return new LocalDate[]{t.minusDays(1), t.minusDays(1)};
        if (k.matches(".*\\bsemana passada\\b.*")) { LocalDate a = t.minusDays(t.getDayOfWeek().getValue() + 6); return new LocalDate[]{a, a.plusDays(6)}; }
        if (k.matches(".*\\bsemana\\b.*")) { LocalDate a = t.minusDays(t.getDayOfWeek().getValue() - 1); return new LocalDate[]{a, a.plusDays(6)}; }
        YearMonth m = YearMonth.from(t); if (k.matches(".*\\bmes passado\\b.*")) m = m.minusMonths(1);
        else for (int i = 0; i < 12; i++) { Matcher y = Pattern.compile("\\b(?:em|de|no mes de) " + Valor.MONTHS[i] + "(?: de (\\d{4}))?\\b").matcher(k); if (y.find()) { m = YearMonth.of(y.group(1) == null ? t.getYear() : Integer.parseInt(y.group(1)), i + 1); if (y.group(1) == null && m.isAfter(YearMonth.from(t))) m = m.minusYears(1); } }
        if (k.matches(".*\\bano\\b.*") && !k.matches(".*\\bmes\\b.*")) return new LocalDate[]{t.withDayOfYear(1), t.withDayOfYear(t.lengthOfYear())};
        return new LocalDate[]{m.atDay(1), m.atEndOfMonth()};
    }
    private boolean q(String what, String about) { kind = "consulta"; this.what = what; this.about = about == null ? "" : about.trim(); return true; }
    private boolean query(String s, String f, LocalDate today) {
        String k = Text.key(f); head = k; String tail = "(?: " + PERIOD + ")*"; Matcher m;
        if ((m = Pattern.compile("^quanto (?:e que )?(?:o |a )?(.{2,40}?) (?:ainda )?(?:me )?(?:deve|esta devendo|ta devendo)(?: (?:pra|para) mim)?(?: ainda)?$").matcher(f)).find() && !m.group(1).equals("eu")) return q("deve", s.substring(m.start(1), m.end(1)));
        if (k.matches("quem (?:ainda )?(?:me deve|esta me devendo|ta me devendo|esta devendo|ta devendo)(?: (?:pra|para) mim| dinheiro)?|(?:o que|quanto) (?:eu )?(?:tenho (?:a|para|pra) receber|vou receber|falta (?:eu )?receber)" + tail + "|(?:quais (?:sao )?(?:as )?|mostr\\w+ (?:as )?|ver (?:as )?)?(?:minhas )?contas a receber")) return q("receber", "");
        if (k.matches("(?:o que|quanto) (?:eu )?(?:tenho (?:a|para|pra|que|de) pagar|devo pagar|falta (?:eu )?pagar)" + tail + "|quanto (?:eu )?(?:estou )?dev(?:o|endo)|(?:quais (?:sao )?(?:as )?|mostr\\w+ (?:as )?|ver (?:as )?)?(?:minhas )?contas (?:a pagar|atrasadas|vencidas)")) return q("pagar", "");
        if ((m = Pattern.compile("^(?:quanto|qual)\\b.{0,30}?\\b(?:o|de|do) das(?: (?:vou|tenho que|devo) pagar)?(?: (?:vai dar|deu|da|sera|ficou))?" + tail + "$").matcher(k)).find()) return q("das", "");
        if (k.matches("(?:me )?(?:(?:mostr\\w+|faz\\w*|faca|gera\\w*|gere|quero(?: ver)?|ver|leia) )?(?:o |um )?(?:relatorio|fechamento|resumo|balanco) (?:financeiro|das (?:minhas )?financas|das contas|dos gastos|de gastos|do mes)(?: " + PERIOD + ")*") || k.matches("como (?:estao|vao|andam|esta) (?:as )?minhas (?:financas|contas)" + tail)) return q("relatorio", "");
        if ((m = Pattern.compile("^quanto (?:que )?(?:eu )?(?:gastei|paguei|saiu|foi gasto)(?: (?:com|de|em|no|na|pro|pra|para o|para a) (?!" + PERIOD + ")(.{2,40}?))?" + tail + "$").matcher(k)).find()) return q("gasto", m.group(1));
        if ((m = Pattern.compile("^(?:(?:me )?(?:mostr\\w+|diga|diz|faz\\w*|faca|ger\\w+|quero(?: ver)?|ver) )?(?:o |as |um )?(?:relatorio|resumo|vendas|venda|faturamento|quanto (?:eu )?(?:vendi|faturei))(?: d[aeo]s? vendas?| financeiro)?" + tail + " (?:por|em cada|de cada|separado por) (canal|canais|empresas?)(?: de vendas?)?" + tail + "$").matcher(k)).find()) return q("por", m.group(1).startsWith("cana") ? "canal" : "empresa");
        if (k.matches("(?:(?:me )?(?:mostr\\w+|diga|ger\\w+|quero(?: ver)?|ver) )?(?:o |as )?(?:relatorio|resumo|total) (?:de|das) vendas" + tail + "|(?:as )?vendas" + PERIOD_ONLY + "|quanto (?:que )?(?:eu )?(?:vendi|faturei|faturamos)" + tail + "|qual (?:e |foi )?(?:o )?(?:meu )?faturamento" + tail)) return q("vendi", "");
        if (k.matches("quanto (?:que )?(?:eu )?recebi" + tail)) return q("recebi", "");
        if (k.matches("(?:qual (?:e |foi )?(?:o )?(?:meu )?lucro|quanto (?:eu )?(?:lucrei|sobrou))" + tail)) return q("lucro", "");
        return false;
    }

    /* ---- what happened ---- */
    private static final Pattern SALE = Pattern.compile("\\b(?:fiz|fizemos|fechei|fechamos) (?:uma )?(?:nova )?venda\\b|\\b(?:vendi|vendemos)\\b|^(?:(?:lanc|registr|adicion)\\w* (?:uma |a )?)?venda (?=(?:de|a vista|nova)\\b)|^(?:lanc|registr|adicion)\\w* (?:uma |a )?venda\\b"),
        BUY = Pattern.compile("\\b(?:comprei|compramos)\\b|\\bfiz uma compra\\b|^(?:lanc|registr|adicion)\\w* (?:uma |a )?compra\\b|^compra de\\b"),
        SPEND = Pattern.compile("\\b(?:gastei|gastamos|paguei|pagamos)\\b|^(?:lanc|registr|adicion)\\w* (?:uma |um |a |o )?(?:gasto|despesa|saida|pagamento)\\b|^(?:gasto|despesa) de\\b"),
        PAYABLE = Pattern.compile("\\b(?:tenho|temos|preciso|vou ter)(?: que| de)? pagar\\b|\\bvou pagar\\b|^(?:(?:lanc|registr|adicion)\\w* (?:uma )?)?conta a pagar\\b|\\bpago\\b.*\\btodo (?:o )?(?:mes )?(?:no )?dia \\d|\\btodo (?:mes )?(?:no )?dia \\d+,? (?:eu )?pago\\b"),
        OWES = Pattern.compile("\\b(?:ficou|esta|ta) (?:me )?devendo\\b|\\b(?:vai me pagar|me deve)\\b|^(?:(?:lanc|registr|adicion)\\w* (?:uma )?)?conta a receber\\b"),
        GOT = Pattern.compile("\\b(?:me pagou|me pagaram|pagou|me acertou)\\b|\\b(?:recebi|recebemos)\\b|^(?:lanc|registr)\\w* (?:um )?recebimento\\b");
    private static final Pattern VALUE = Pattern.compile("(?<![\\d.,/])(" + Valor.NUM + ")(?![\\d/])( reais)?");
    private static final Set<String> STOP = new HashSet<>(Arrays.asList(("la ele ela eles que por no na nos nas em com a o e de do da pra para pro ao dia daqui hoje ontem amanha agora vista prazo pagar receber pagou paga pagando fiado reais real parcelado parcelada semana mes vezes metade resto restante entrada mim gente casa loja empresa negocio site estoque mercado supermercado luz agua internet aluguel pagamento cartao dinheiro pix boleto almoco um uma uns umas meu minha seu sua esse essa este esta isso tudo mais ate sem como mesma mesmo depois antes segunda terca quarta quinta sexta sabado domingo frete energia telefone contador imposto das taxa parte vender venda compra gasolina embalagem embalagens fornecedor fornecedora cliente conta contas la funcionario salario " + String.join(" ", Valor.MONTHS)).split(" ")));

    private boolean statement(String s, String f, LocalDate today) {
        if (f.matches("(?:quanto|qual|quais|como|por ?que|quando|quem|onde|sera|se|caso|o que|me (?:diga|fale|fala|conta|lembr\\w+|avis\\w+)|lembr\\w+|avis\\w+|anot\\w+|marqu\\w+|marc\\w+|agend\\w+|crie|cria|pesquis\\w+|abr\\w+|escrev\\w+|nao|nunca)\\b.*") || f.matches(".*\\b(?:nao|nunca) (?:vendi|comprei|paguei|gastei|recebi|fiz)\\b.*") || f.contains(" vai pagar ") && !f.contains("vai me pagar")) return false;
        if (f.matches("(?:adicion|anot|registr|cadastr)\\w+ (?:a |uma )?despesa (?:mensal )?(?:n[ao]|d[aeo]) .+[:,].*")) return false; // a company's monthly expense belongs to the company register
        sale = SALE.matcher(f).find(); boolean payable = !sale && PAYABLE.matcher(f).find(), owes = !sale && OWES.matcher(f).find(); purchase = !sale && BUY.matcher(f).find(); boolean spend = !sale && SPEND.matcher(f).find(), got = !sale && !payable && !owes && !purchase && !spend && GOT.matcher(f).find();
        if (!(sale || payable || owes || purchase || spend || got)) return false; in = sale || owes || got; head = s;
        Matcher every = Pattern.compile("\\btod[oa] (?:o )?(?:mes )?(?:no )?dia (\\d{1,2})(?: (?:do|de cada) mes)?\\b").matcher(f); if (every.find()) { this.every = Integer.parseInt(every.group(1)); if (this.every < 1 || this.every > 31) return false; }
        if (f.matches(".*\\banteontem\\b.*")) date = today.minusDays(2); else if (f.matches(".*\\bontem\\b.*")) date = today.minusDays(1);
        int[] at = amount(f, every.reset().find() ? new int[]{every.start(), every.end()} : null); if (at != null) { Long v = Valor.cents(f.substring(at[0], at[1])); if (v != null) value = v; }
        if (got) return received(s, f, at);
        supplier = purchase || spend || payable;
        String name = person(s, f);
        if (name.isEmpty() && owes) { Matcher d = Pattern.compile("^(?:(?:o|a) )?(?:(?:cliente|seu|dona) )?((?!ele\\b|ela\\b)[a-z][a-z']*(?: [a-z][a-z']*){0,2}?) (?:me deve|(?:ficou|esta|ta) (?:me )?devendo|vai me pagar)\\b").matcher(f); if (d.find() && !STOP.contains(d.group(1).split(" ")[0])) { name = person = capital(s.substring(d.start(1), d.end(1))); head = s.substring(d.end(1)); } } if (at == null || value <= 0) {
            if (!(sale && f.matches(".*\\b(?:venda|pro|pra)\\b.*") || (purchase || spend) && f.matches(".*\\b(?:compra|gasto|despesa|fornecedor\\w*)\\b.*"))) return false;
            kind = "lancar"; ask = "De quanto foi?"; return true; }
        kind = "lancar"; describe(s, f, at, name);
        plan(f, at, today, payable || owes);
        return true;
    }

    /** The total: a number said with "reais", else the one after "por", else the first that is not a count, a day or a share. */
    private static int[] amount(String f, int[] skip) {
        Matcher m = VALUE.matcher(f); int[] marked = null, after = null, any = null;
        while (m.find()) {
            String before = f.substring(0, m.start()), rest = f.substring(m.end(1));
            if (skip != null && m.start() >= skip[0] && m.start() < skip[1]) continue;
            if (rest.matches("(?s) ?(?:%|vezes\\b|x\\b|parcelas?\\b|dias\\b|dia\\b(?! \\d)|semanas?\\b|mes\\b|meses\\b|horas?\\b|h\\b|minutos?\\b|min\\b|unidades?\\b|anos?\\b|por ?cento|kg\\b|quilos?\\b|litros?\\b).*") || before.matches("(?s).*\\b(?:dia|daqui|daqui a|numero|as) $") || rest.matches("(?s)(?: e |, ?|/)\\d+(?:(?: e |, ?|/)\\d+)* dias\\b.*")) continue;
            if (m.group(2) == null && !before.endsWith("por ") && rest.matches("(?s) (?!(?:de|da|do|das|dos|pro|pra|para|no|na|nos|nas|em|com|por|ao|as|hoje|ontem|mais|mas|pelas?|pelos?|todos?|depois|reais)\\b)[a-z]+s\\b.*")) continue;
            int[] r = {m.start(1), m.end(1)}; if (m.group(2) != null && marked == null) marked = r; if (before.endsWith("por ") && after == null) after = r; if (any == null) any = r;
        }
        // "vendi 100, 30 reais à vista e…": the larger number said before a share is the total.
        if (marked != null && any != null && any[0] < marked[0] && f.substring(marked[1]).matches("(?s)(?: reais)? (?:a vista|de entrada|agora|na hora|no pix|em dinheiro)\\b.*")) { Long t = Valor.cents(f.substring(any[0], any[1])), m2 = Valor.cents(f.substring(marked[0], marked[1])); if (t != null && m2 != null && t > m2) return any; }
        return marked != null ? marked : after != null ? after : any;
    }

    private String person(String s, String f) {
        String[] how = {"\\b(?:pro|pra|para o|para a|para|ao) (?:(?:o|a) )?", "\\b(?:d[ao]|a|o|com [ao]) (?=fornecedor|cliente)", "\\b(?:d[ao]|n[ao]|com [ao]) ", "\\b(?:paguei|pagamos|pagar) (?:[ao] )"};
        for (int i = 0; i < how.length; i++) {
            Matcher m = Pattern.compile(how[i] + "(?:(?:seu|sr|sra|senhor|senhora) )?((?:fornecedora?|cliente) )?((?:dona )?[a-z][a-z'&]*(?: [a-z][a-z'&]*){0,3})").matcher(f);
            int from = 0; while (m.find(from)) {
                from = m.start() + 1; String kindWord = m.group(1) == null ? "" : m.group(1).trim(); int a = m.start(2), b = m.end(2); String[] w = f.substring(a, b).split(" ");
                if (w[0].length() < 2 || STOP.contains(w[0])) continue;
                // without "pro", a lower-case word after "do", "na"... is a thing and not a name
                if (i >= 2 && kindWord.isEmpty() && !Character.isUpperCase(s.charAt(a))) continue;
                int end = a + w[0].length(), pos = end; for (int j = 1; j < w.length; j++) { int start = pos + 1; pos = start + w[j].length(); if (w[j].matches("d[aeo]s?")) { if (j + 1 < w.length && Character.isUpperCase(s.charAt(pos + 1)) && !STOP.contains(w[j + 1])) continue; break; } if (STOP.contains(w[j]) || !Character.isUpperCase(s.charAt(start)) && (i >= 2 || !w[j - 1].equals("dona") && !kindWord.startsWith("fornecedor"))) break; end = pos; }
                if (kindWord.startsWith("fornecedor")) supplier = vendor = true; person = capital(s.substring(a, end));
                Matcher p = Pattern.compile("^(?:,? que e)?,? (?:la (?:de|do|da|em)|que e (?:de|do|da)) ([a-z][a-z' ]*)").matcher(f.substring(end));
                if (p.find()) { String[] q = p.group(1).split(" "); int stop = end + p.start(1); if (!STOP.contains(q[0])) { int e2 = stop + q[0].length(); for (int j = 1; j < q.length; j++) { if (STOP.contains(q[j]) && !q[j].matches("d[aeo]s?") || !q[j].matches("d[aeo]s?") && !Character.isUpperCase(s.charAt(e2 + 1))) break; e2 += 1 + q[j].length(); } place = capital(s.substring(stop, e2).replaceAll("(?i) d[aeo]s?$", "")); end = e2; } }
                head = s.substring(0, m.start()) + " " + s.substring(end); return person;
            }
        }
        return "";
    }
    /** What was bought or sold: what is left of the first part of the sentence. */
    private void describe(String s, String f, int[] at, String name) {
        String h = head, hf = Text.fold(h); Matcher cut = Pattern.compile(";|,(?!\\d)| e (?=\\d|ele|ela|o resto|metade)|\\b(?:ele|ela) (?:me )?(?:pagou|paga|vai)\\b|\\b(?:em|parcelado em) \\d+ ?(?:vezes|x|parcelas)\\b|\\bdaqui\\b|\\b(?:pra|para) (?:daqui|o dia|dia|pagar)\\b|\\b(?:a vista|a prazo|fiado|todo dia|todo mes)\\b|\\bpara \\d+ dias\\b|\\bem \\d+ dias\\b|\\bdia \\d|\\b\\d+(?:/\\d+)+ dias\\b|\\b(?:em )?\\d+ dias\\b|\\b(?:pra|para) (?:a )?(?:proxima )?(?:segunda|terca|quarta|quinta|sexta|sabado|domingo|amanha|semana|mes)\\b").matcher(hf); if (cut.find()) h = h.substring(0, cut.start());
        String num = f.substring(at[0], at[1]);
        h = h.replaceFirst("(?iu)^.*?\\b(?:venda|vendi|vendemos|comprei|compramos|compra|gastei|gastamos|paguei|pagamos|pagar|pago|despesa|gasto|saída|saida|pagamento|devendo|deve|conta a (?:pagar|receber))\\b", "");
        h = h.replaceFirst("(?iu)(?:\\b(?:no valor )?(?:de|por) )?(?<![\\d.,])" + Pattern.quote(num) + "(?![\\d])(?: reais)?", " ").replaceAll("(?iu)\\b(?:hoje|ontem|anteontem|agora|lá|ai|aí)\\b", " ").replaceAll("\\s+", " ").replaceAll("^[\\s,.:-]+|[\\s,.:-]+$", "");
        for (int i = 0; i < 3; i++) h = h.replaceFirst("(?iu)^(?:de|do|da|com|em|no|na|uma?|o|a)\\s+", "").replaceFirst("(?iu)\\s+(?:de|do|da|com|em|no|na|por|pro|pra|para|e|a)$", "");
        if (h.length() > 1 && h.length() <= 80 && !Text.fold(h).matches("(?:de|do|da|em|no|na|reais|uma?|o|a|e)")) items = h;
    }

    private static final Pattern PAY_DUE = Pattern.compile("\\b(?:pag\\w+|receb\\w+|venc\\w+|pra|para)\\b");
    private LocalDate dueIn(String chunk, LocalDate today) {
        Matcher m = Valor.DUE.matcher(chunk); while (m.find()) { if (m.group(15) != null && !chunk.substring(0, m.start()).matches(".*\\b(?:pra|para|proxim[ao]|pag\\w+|receb\\w+|venc\\w+|metade|resto|restante|outra)\\b.*") && !m.group().contains("que vem")) continue; LocalDate d = Valor.due(m, today); if (d != null) return d; } return null;
    }
    /** How it is paid: shares, installments, a later date, or all now. */
    private void plan(String f, int[] at, LocalDate today, boolean later) {
        String marked = f.substring(0, at[0]) + "§" + f.substring(at[1]);
        Matcher many = Pattern.compile("(?<![\\d.,])(\\d{1,3}(?:(?:/| e |, ?)\\d{1,3})+) dias\\b").matcher(marked);
        if (many.find()) { String[] d = many.group(1).split("/| e |, ?"); long[] w = new long[d.length]; Arrays.fill(w, 1); long[] v = Valor.split(value, w); for (int i = 0; i < d.length; i++) parts.add(new Part(v[i], today.plusDays(Integer.parseInt(d[i])), false)); return; }
        List<String> chunks = new ArrayList<>(); for (String c : marked.split("[;.](?!\\d)|,(?!\\d)| e (?=(?:\\d|o resto|o restante|resto|metade|a outra|outra|depois|ele|ela|mais))| mas | sendo (?:que )?| com (?=\\d[\\d.,]*(?: reais| ?%)? de entrada)")) if (!c.trim().isEmpty()) chunks.add(c.trim());
        int n = 0; Matcher times = Pattern.compile("\\b(\\d{1,2}) ?(?:vezes|x\\b|parcelas)").matcher(marked); if (times.find()) n = Integer.parseInt(times.group(1));
        List<String[]> shares = new ArrayList<>(); LocalDate single = null; boolean credit = later;
        for (String c : chunks) {
            String clear = c.replaceAll("\\b\\d{1,2} ?(?:vezes|x\\b|parcelas)", " "); LocalDate due = every > 0 ? null : dueIn(clear, today);
            boolean now = c.matches(".*\\b(?:a vista|na hora|no ato|de entrada|entrada|ja pagou|me pagou|paguei|pagamos|recebi)\\b.*") || c.matches(".*\\b(?:hoje|agora|no pix|em dinheiro)\\b.*") && due == null;
            if (c.matches(".*\\b(?:fiado|a prazo|devendo|depois|vai (?:me )?pagar|para pagar|pra pagar)\\b.*")) credit = true; if (due != null) now = false;
            Matcher m; String share = null;
            if ((m = Pattern.compile("(\\d{1,3}(?:[.,]\\d{1,2})?) ?%").matcher(c)).find()) share = "%" + m.group(1);
            else if (c.matches(".*\\b(?:o resto|o restante|resto|restante)\\b.*")) share = "R";
            else if (c.matches(".*\\bmetade\\b.*")) share = "%50";
            else { Matcher v = VALUE.matcher(clear); while (v.find()) { String rest = clear.substring(v.end(1)), before = clear.substring(0, v.start()); if (rest.matches(" ?(?:dias|dia(?! \\d)|semanas?|mes|meses)\\b.*") || before.matches(".*\\b(?:dia|daqui|daqui a) $")) continue; if ((now || due != null || c.contains("entrada")) && (!c.contains("§") || v.group(1) != null)) share = "$" + v.group(1); } }
            if (share != null) shares.add(new String[]{share, now ? "1" : "", due == null ? "" : due.toString(), c.contains("entrada") ? "e" : ""}); else if (due != null) single = due;
        }
        if (every > 0) { LocalDate d = Valor.onDay(today, every); if (d.isBefore(today)) d = Valor.onDay(today.plusMonths(1), every); parts.add(new Part(value, d, false)); return; }
        if (n >= 2 && n <= 60) {
            long entry = 0; for (String[] h : shares) if (h[1].equals("1") && !h[0].equals("R")) { long v = share(h[0]); if (v > 0 && v < value) entry += v; }
            if (entry > 0) parts.add(new Part(entry, today, true));
            boolean firstNow = marked.matches(".*\\bprimeira (?:a vista|hoje|agora|na hora|paga)\\b.*"); long[] w = new long[n]; Arrays.fill(w, 1); long[] v = Valor.split(value - entry, w); LocalDate base = single != null ? single : firstNow ? today : today.plusMonths(1);
            for (int i = 0; i < n; i++) parts.add(new Part(v[i], base.plusMonths(i), firstNow && i == 0)); return;
        }
        if (!shares.isEmpty()) { split(shares, single, today); return; }
        if (single != null) parts.add(new Part(value, single, false));
        else if (credit) ask = "Para quando fica o pagamento de " + Valor.money(value) + "?";
    }
    private long share(String s) { if (s.startsWith("%")) { Long p = Valor.cents(s.substring(1)); return p == null ? -1 : Valor.split(value, p, Math.max(0, 10000 - p))[0]; } Long v = Valor.cents(s.substring(1)); return v == null ? -1 : v; }
    private void split(List<String[]> shares, LocalDate single, LocalDate today) {
        long pct = 0, money = 0; int rest = 0, percents = 0; for (String[] h : shares) { if (h[0].equals("R")) rest++; else if (h[0].startsWith("%")) { Long p = Valor.cents(h[0].substring(1)); pct += p == null ? 0 : p; percents++; money += share(h[0]); } else money += share(h[0]); }
        long[] values = new long[shares.size()];
        if (rest == 0 && percents == shares.size()) { if (pct != 10000) { ask = "As partes somam " + pct / 100 + "%, e precisam fechar 100%. Como foi o pagamento de " + Valor.money(value) + "?"; return; } long[] w = new long[shares.size()]; for (int i = 0; i < w.length; i++) w[i] = Valor.cents(shares.get(i)[0].substring(1)); values = Valor.split(value, w); }
        else {
            long left = value; for (int i = 0; i < shares.size(); i++) if (!shares.get(i)[0].equals("R")) { values[i] = share(shares.get(i)[0]); left -= values[i]; }
            if (rest == 1) { for (int i = 0; i < shares.size(); i++) if (shares.get(i)[0].equals("R")) values[i] = left; if (left <= 0) { ask = "As partes passam de " + Valor.money(value) + ". Como foi o pagamento?"; return; } }
            else if (rest > 1 || left != 0) { if (shares.size() == 1 && left > 0) { ask = "Falta dizer os outros " + Valor.money(left) + ": já foram pagos ou ficam para quando?"; return; } ask = "As partes somam " + Valor.money(money) + ", e o total é " + Valor.money(value) + ". Como foi o pagamento?"; return; }
        }
        for (int i = 0; i < shares.size(); i++) {
            String[] h = shares.get(i); LocalDate due = h[2].isEmpty() ? null : LocalDate.parse(h[2]); boolean now = h[1].equals("1");
            if (!now && due == null) due = h[0].equals("R") || i == shares.size() - 1 ? single : null;
            if (!now && due == null) { ask = "Para quando fica a parte de " + Valor.money(values[i]) + "?"; parts.clear(); return; }
            if (values[i] <= 0) { ask = "Uma das partes ficou zerada. Como foi o pagamento?"; parts.clear(); return; }
            parts.add(new Part(values[i], now ? date : due, now));
        }
    }

    private boolean received(String s, String f, int[] at) {
        Matcher m; String who = "";
        if ((m = Pattern.compile("^(?:(?:lanc|registr)\\w* (?:que )?)?(?:(?:o|a) )?(?:(?:cliente|seu|dona) )?((?!ele|ela|eu)[a-z][a-z']*(?: [a-z][a-z']*){0,3}?) (?:ja )?(?:me )?(?:pagou|acertou)\\b").matcher(f)).find()) who = s.substring(m.start(1), m.end(1));
        else if ((m = Pattern.compile("\\b(?:recebi|recebemos|recebimento)\\b.*?\\b(?:do|da|de) (?:(?:cliente|seu|dona) )?([a-z][a-z']*(?: [a-z][a-z']*)?)").matcher(f)).find() && !STOP.contains(m.group(1).split(" ")[0])) who = s.substring(m.start(1), m.end(1));
        if (who.isEmpty() || STOP.contains(Text.fold(who).split(" ")[0]) || Text.fold(who).matches("(?:cliente|loja|empresa|nuvemshop|bling|banco|gente|pessoal)\\b.*")) return false;
        String tail = Text.fold(who); String[] w = who.split(" "); if (w.length > 1 && STOP.contains(tail.split(" ")[1])) who = w[0];
        kind = "baixa"; person = capital(who); what = f.matches(".*\\b(?:tudo|o resto|o restante|quitou)\\b.*") ? "tudo" : f.matches(".*\\bmetade\\b.*") ? "metade" : ""; if (at == null) value = 0; return true;
    }
}
