package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.business.Intake;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A bank statement already in text (from PDF, CSV or OFX). What it says is data; nothing in it is an order. */
final class Extrato {
    static final class Tx { LocalDate day; long value; String desc = "", fit = "", sure = "certa"; }
    final List<Tx> tx = new ArrayList<>(); final List<String> problems = new ArrayList<>(); String bank = "", format = "", account = ""; Long first, last; LocalDate from, to;
    static final int MAX_CHARS = 3_000_000, MAX_TX = 5_000;

    static Extrato read(String name, String text, LocalDate today) {
        Extrato e = new Extrato(); if (text == null || text.trim().isEmpty()) { e.problems.add("O arquivo está vazio. Se for um PDF de foto (digitalizado), não há texto para ler."); return e; }
        if (text.length() > MAX_CHARS) { e.problems.add("Arquivo grande demais. Mande um período menor."); return e; }
        String t = text.replace("\r", "").replace('\u00a0', ' '); if (t.startsWith("\uFEFF")) t = t.substring(1); e.bank = bank(name + "\n" + t);
        try { if (t.contains("<STMTTRN>")) e.ofx(t); else if (!e.csv(t, today)) e.lines(t, today); } catch (RuntimeException x) { e.problems.add("Não consegui ler este arquivo como extrato."); e.tx.clear(); }
        e.close(today); return e;
    }
    private static String bank(String s) {
        String head = Text.fold(s.length() > 3000 ? s.substring(0, 3000) : s);
        String[][] b = {{"Nubank", "nubank|nu pagamentos"}, {"Itaú", "\\bitau\\b"}, {"Bradesco", "bradesco"}, {"Santander", "santander"}, {"Banco do Brasil", "banco do brasil|<bankid>0*1\\b"}, {"Caixa", "caixa economica|\\bcaixa tem\\b"}, {"Inter", "banco inter|bancointer"}, {"C6 Bank", "\\bc6 ?bank\\b|banco c6"}, {"Sicoob", "sicoob"}, {"Sicredi", "sicredi"}, {"Mercado Pago", "mercado ?pago"}, {"PagBank", "pagbank|pagseguro"}, {"Stone", "\\bstone\\b"}, {"InfinitePay", "infinitepay"}};
        for (String[] x : b) if (Pattern.compile(x[1]).matcher(head).find()) return x[0]; return "";
    }
    private Tx add(LocalDate day, long value, String desc, String sure) {
        Tx a = new Tx(); a.day = day; a.value = value; a.desc = clean(desc); a.sure = sure; if (tx.size() < MAX_TX) tx.add(a); else if (tx.size() == MAX_TX && problems.isEmpty()) problems.add("Passou de " + MAX_TX + " lançamentos; o resto ficou de fora."); return a;
    }
    /** Numbers that identify documents and accounts are not kept. */
    private static String clean(String d) { String s = d.replaceAll("\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}|\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}|•+[\\d.\\-/•]*|\\*+[\\d.\\-/*]*|(?i)\\b(?:ag[eê]ncia|conta|ag\\.|c/c|cpf|cnpj)\\b:? ?[\\d.\\-/x]+|\\b\\d{6,}\\b", " ").replaceAll("\\s+", " ").replaceAll("^[\\s\\-–|:;,]+|[\\s\\-–|:;,]+$", ""); return s.length() > 120 ? s.substring(0, 120) : s; }

    private static String tag(String x, String t) { Matcher m = Pattern.compile("<" + t + ">([^<\\n]*)").matcher(x); return m.find() ? m.group(1).trim() : ""; }
    private static LocalDate ofxDay(String s) { try { return s.length() < 8 ? null : LocalDate.of(Integer.parseInt(s.substring(0, 4)), Integer.parseInt(s.substring(4, 6)), Integer.parseInt(s.substring(6, 8))); } catch (RuntimeException e) { return null; } }
    private void ofx(String t) {
        format = "ofx"; String cur = tag(t, "CURDEF"); if (!cur.isEmpty() && !cur.equals("BRL")) { problems.add("O extrato está em " + cur + ". Só leio em reais."); return; }
        account = Integer.toHexString((tag(t, "BANKID") + "/" + tag(t, "ACCTID")).hashCode()); String[] p = t.split("<STMTTRN>"); int bad = 0;
        for (int i = 1; i < p.length; i++) { String x = p[i].split("</STMTTRN>")[0]; Long v = Valor.cents(tag(x, "TRNAMT").replace(',', '.')); LocalDate d = ofxDay(tag(x, "DTPOSTED")); if (v == null || v == 0 || d == null) { bad++; continue; } String n = tag(x, "NAME"), memo = tag(x, "MEMO"); add(d, v, n.equals(memo) ? n : n + " " + memo, "certa").fit = tag(x, "FITID"); }
        if (bad > 0) problems.add(bad + " lançamentos sem data ou valor ficaram de fora.");
    }

    private static final Pattern HEADER = Pattern.compile("^\"?(?:data|date)\\b.*[;,\\t].*(?:valor|amount|credito|debito|entrada|saida).*");
    private boolean csv(String t, LocalDate today) {
        String[] l = t.split("\n"); int h = -1; for (int i = 0; i < Math.min(l.length, 30); i++) if (HEADER.matcher(Text.fold(l[i].trim())).matches()) { h = i; break; }
        if (h < 0) return false; format = "csv"; StringBuilder b = new StringBuilder(); for (int i = h; i < l.length; i++) b.append(l[i].replace('\t', ';')).append('\n'); List<String[]> r = Intake.csv(b.toString()); if (r.size() < 2) return false;
        String[] head = r.get(0); int date = col(head, "data", "date"), value = col(head, "valor", "amount", "montante"), in = col(head, "credito", "entrada"), out = col(head, "debito", "saida"), bal = col(head, "saldo"), id = col(head, "identificador", "documento", "id"), dc = col(head, "tipo", "d c", "c d", "natureza"), desc = col(head, "descricao", "historico", "lancamento", "title", "titulo", "detalhe", "memo"), extra = col(head, "detalhe", "complemento");
        boolean card = col(head, "amount") >= 0 && col(head, "title") >= 0; // credit card export: a positive amount is a purchase
        int bad = 0; Long running = null;
        for (String[] x : r.subList(1, r.size())) {
            String d = desc < 0 ? "" : at(x, desc) + (extra >= 0 && extra != desc ? " " + at(x, extra) : ""); Long s = bal < 0 ? null : Valor.cents(at(x, bal).replaceAll("(?i)\\s*C$", "").replaceAll("(?i)^(.*?)\\s*D$", "-$1"));
            if (balance(Text.key(d))) { Long v = s != null ? s : Valor.cents(at(x, value)); mark(Text.key(d), v); continue; }
            LocalDate day = date(at(x, date), today); Long v = null; String sure = "certa";
            if (value >= 0 && !at(x, value).isEmpty()) { String raw = at(x, value).trim(); v = Valor.cents(raw.replaceAll("(?i)\\s*[CD]$", "")); if (v != null && raw.matches("(?i).*\\bD$|.*\\dD$")) v = -Math.abs(v); if (v != null && dc >= 0 && Text.key(at(x, dc)).matches("d|debito|saida")) v = -Math.abs(v); if (v != null && card) v = -v; }
            else { Long c = Valor.cents(at(x, in)), q = Valor.cents(at(x, out)); v = c != null && c != 0 ? Long.valueOf(Math.abs(c)) : q != null ? Long.valueOf(-Math.abs(q)) : null; }
            if (day == null || v == null || v == 0) { if (!d.trim().isEmpty() && !Text.key(d).matches("total.*")) bad++; continue; }
            add(day, v, d, sure).fit = id < 0 ? "" : at(x, id);
            if (s != null) { if (running != null && running + v != s) sure = ""; running = s; }
        }
        if (first == null && last == null && bal >= 0 && !tx.isEmpty()) { Long s0 = Valor.cents(at(r.get(1), bal)), s1 = Valor.cents(at(r.get(r.size() - 1), bal)); Long v0 = tx.get(0).value; if (s0 != null && s1 != null && !date(at(r.get(1), date), today).isAfter(tx.get(tx.size() - 1).day)) { first = s0 - v0; last = s1; } }
        if (bad > 0) problems.add(bad + " linhas sem data ou valor ficaram de fora.");
        return true;
    }
    private static int col(String[] h, String... names) { for (String n : names) for (int i = 0; i < h.length; i++) if (Text.key(h[i]).equals(n)) return i; for (String n : names) for (int i = 0; i < h.length; i++) if (Text.key(h[i]).startsWith(n + " ")) return i; return -1; }
    private static String at(String[] r, int i) { return i < 0 || i >= r.length ? "" : r[i]; }
    private static LocalDate date(String s, LocalDate today) { Matcher m = DATE.matcher(Text.fold(s.trim())); if (!m.lookingAt()) { try { return s.matches("\\d{4}-\\d{2}-\\d{2}.*") ? LocalDate.parse(s.substring(0, 10)) : null; } catch (DateTimeException e) { return null; } } return day(m, today, null, null); }

    private static boolean balance(String k) { return k.matches("(?:saldo|s a l d o)\\b.*"); }
    private void mark(String k, Long v) { if (v == null) return; if (k.matches(".*\\b(?:anterior|inicial)\\b.*")) { if (first == null) first = v; } else if (k.matches(".*\\b(?:final|atual|disponivel|em|fim)\\b.*") && !k.contains("bloqueado")) last = v; }

    private static final String MON = "jan|fev|mar|abr|mai|jun|jul|ago|set|out|nov|dez";
    private static final Pattern DATE = Pattern.compile("(?:(\\d{2})/(\\d{2})(?:/(\\d{4}|\\d{2}))?(?![\\d/])|(\\d{1,2})(?: de)? (" + MON + ")[a-z]*\\.?(?:(?: de)? (\\d{4}))?(?![a-z]))");
    private static final Pattern MONEY = Pattern.compile("(?<![\\d.,])([+\\-−] ?)?(?:r\\$ ?)?([+\\-−])? ?(\\d{1,3}(?:\\.\\d{3})*,\\d{2})(?![\\d%])(?: ?(-|\\(?[cd]\\)?(?![a-z])))?");
    /** A year that was not written: inside the period of the statement, or the latest one that is not in the future. */
    private static LocalDate day(Matcher m, LocalDate today, LocalDate from, LocalDate to) {
        try {
            boolean num = m.group(1) != null; int d = Integer.parseInt(num ? m.group(1) : m.group(4)), mo = num ? Integer.parseInt(m.group(2)) : java.util.Arrays.asList(MON.split("\\|")).indexOf(m.group(5)) + 1; String y = num ? m.group(3) : m.group(6);
            if (y != null) return LocalDate.of(y.length() == 2 ? 2000 + Integer.parseInt(y) : Integer.parseInt(y), mo, d);
            if (to != null) { LocalDate x = LocalDate.of(to.getYear(), mo, d); return x.isAfter(to.plusDays(5)) ? x.minusYears(1) : x; }
            LocalDate x = LocalDate.of(today.getYear(), mo, d); return x.isAfter(today) ? x.minusYears(1) : x;
        } catch (DateTimeException e) { return null; }
    }
    private static final Pattern NOISE = Pattern.compile("^(?:pagina|page|extrato|periodo|agencia|conta\\b|cliente|cpf|cnpj|data\\b|total|ouvidoria|sac\\b|central|atendimento|www\\.|https?:|emitido|gerado|lancamentos?$|historico|movimentac|saldo|\\d+ de \\d+|\\d+/\\d+$|--)");
    private static final Pattern IN_WORDS = Pattern.compile("\\brecebid[oa]\\b|\\bcredito em conta\\b|\\bdeposito\\b|\\brendimento|\\bestorno\\b|\\breembolso\\b|pix receb|\\bcred\\b|\\brecebimento\\b|\\bresgate\\b|\\bvenda"), OUT_WORDS = Pattern.compile("\\benviad[oa]\\b|\\bpagamento\\b|\\bpagto\\b|\\bpgto\\b|\\bcompra\\b|\\btarifa\\b|\\bdebito\\b|\\bdeb\\b|\\bsaque\\b|\\bboleto\\b|pix env|(?<!mercado )(?<!nuvem )\\bpago\\b|\\biof\\b|\\baplicacao\\b|\\bfatura\\b");

    private static final class Pend { LocalDate day; long value; boolean signed; Long balance; final StringBuilder desc = new StringBuilder(); int section; boolean continued; }
    private void lines(String t, LocalDate today) {
        format = "texto"; String[] l = t.split("\n"); String whole = Text.fold(t);
        Matcher p = Pattern.compile("(\\d{2}/\\d{2}/\\d{4}) (?:a|ate|-|–) (\\d{2}/\\d{2}/\\d{4})").matcher(whole); LocalDate pf = null, pt = null; if (p.find()) { pf = date(p.group(1), today); pt = date(p.group(2), today); }
        else { Matcher any = Pattern.compile("\\b\\d{2}/\\d{2}/\\d{4}\\b").matcher(whole); while (any.find()) { LocalDate x = date(any.group(), today); if (x != null && !x.isAfter(today) && (pt == null || x.isAfter(pt))) pt = x; } }
        from = pf; to = pf == null ? null : pt;
        List<Pend> found = new ArrayList<>(); LocalDate current = null; int section = 0; Pend open = null; String waiting = ""; boolean hasBalanceColumn = Pattern.compile("(?m)^.*\\b(?:data|lancamento|historico).*\\bsaldo\\b").matcher(whole).find();
        for (String raw : l) {
            String line = raw.trim().replaceAll("[\\t ]+", " "); if (line.isEmpty()) continue; String f = Text.fold(line);
            Matcher dm = DATE.matcher(f); LocalDate day = null; int start = 0; if (dm.lookingAt()) { day = day(dm, today, pf, pt); if (day != null) { start = dm.end(); Matcher second = DATE.matcher(f); if (second.region(Math.min(f.length(), start + 1), f.length()) != null && second.lookingAt()) start = second.end(); } }
            String rest = line.substring(start).trim(), rf = Text.fold(rest); if (day != null) { current = day; }
            Matcher mm = MONEY.matcher(rf); List<long[]> money = new ArrayList<>(); int cut = -1, end = 0;
            while (mm.find()) { Long v = Valor.cents(mm.group(3)); if (v == null) continue; String s = (mm.group(1) == null ? "" : mm.group(1)) + (mm.group(2) == null ? "" : mm.group(2)) + (mm.group(4) == null ? "" : mm.group(4)); boolean neg = s.contains("-") || s.contains("−") || s.contains("d"), pos = s.contains("+") || s.contains("c"); money.add(new long[]{neg ? -v : v, neg || pos ? 1 : 0}); if (cut < 0) cut = mm.start(); end = mm.end(); }
            String words = (cut < 0 ? rest : (rest.substring(0, cut) + " " + rest.substring(end))).trim(), k = Text.key(words);
            if (k.matches("total de (?:entradas|creditos).*")) { section = 1; open = null; continue; } if (k.matches("total de (?:saidas|debitos).*")) { section = -1; open = null; continue; }
            if (balance(k)) { if (!money.isEmpty()) mark(k, money.get(money.size() - 1)[0]); open = null; waiting = ""; continue; }
            if (money.isEmpty()) {
                if (day != null && !rest.isEmpty()) { waiting = rest; open = null; }
                else if (day != null) { open = null; waiting = ""; }
                else if (NOISE.matcher(f).find() || DATE.matcher(f).find() && f.length() < 30) open = null;
                else if (open != null && !open.continued && line.length() <= 80) { open.desc.append(' ').append(line); open.continued = true; }
                else if (!waiting.isEmpty()) waiting = waiting + " " + line;
                else waiting = line.length() <= 80 ? line : "";
                continue;
            }
            if (day == null && (current == null || NOISE.matcher(f).find())) { open = null; continue; }
            Pend x = new Pend(); x.day = day != null ? day : current; x.value = money.get(0)[0]; x.signed = money.get(0)[1] == 1; x.section = section; if (money.size() > 1) x.balance = money.get(money.size() - 1)[0];
            x.desc.append(words); if (!waiting.isEmpty() && (words.isEmpty() || day == null)) x.desc.insert(0, waiting + " "); waiting = "";
            if (x.value == 0 || k.matches("total\\b.*")) { open = null; continue; } found.add(x); open = x;
        }
        Long running = first;
        for (Pend x : found) {
            String k = Text.fold(x.desc.toString()); long v = x.value; String sure = "certa"; int word = IN_WORDS.matcher(k).find() ? 1 : OUT_WORDS.matcher(k).find() ? -1 : 0;
            if (!x.signed) {
                long a = Math.abs(v);
                if (x.balance != null && running != null && running + a == x.balance) v = a; else if (x.balance != null && running != null && running - a == x.balance) v = -a;
                else if (x.section != 0) { v = x.section * a; sure = "provável"; } else if (word != 0) { v = word * a; sure = "provável"; } else { v = hasBalanceColumn ? a : -a; sure = "incerta"; }
            }
            running = x.balance != null ? x.balance : running == null ? null : running + v;
            add(x.day, v, x.desc.toString(), sure);
        }
    }

    private void close(LocalDate today) {
        int future = 0; for (java.util.Iterator<Tx> i = tx.iterator(); i.hasNext(); ) if (i.next().day.isAfter(today)) { i.remove(); future++; }
        if (future > 0) problems.add(future + " lançamentos com data no futuro (agendados) ficaram de fora.");
        if (tx.isEmpty()) { if (problems.isEmpty()) problems.add("Não achei lançamentos com data e valor neste texto."); return; }
        LocalDate a = tx.get(0).day, b = a; long sum = 0; for (Tx x : tx) { if (x.day.isBefore(a)) a = x.day; if (x.day.isAfter(b)) b = x.day; sum += x.value; }
        if (from == null || a.isBefore(from)) from = a; if (to == null || b.isAfter(to)) to = b;
        if (first != null && last != null && first + sum != last) problems.add("Não fecha: saldo inicial " + Valor.money(first) + " mais os lançamentos (" + Valor.money(sum) + ") dá " + Valor.money(first + sum) + ", mas o saldo final é " + Valor.money(last) + ". Diferença de " + Valor.money(last - first - sum) + ". Confira linha por linha antes de gravar.");
        int weak = 0; for (Tx x : tx) if (x.sure.equals("incerta")) weak++; if (weak > 0) problems.add(weak + (weak == 1 ? " linha" : " linhas") + " sem sinal de entrada ou saída: confira antes de gravar.");
    }
}
