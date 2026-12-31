package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Text;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Leitura dos valores escritos no pedido e escrita de dinheiro e percentual. */
final class TribTexto {
    private TribTexto() {}

    static String dobra(String s) { return Text.fold(Text.tidy(s == null ? "" : s)); }
    static boolean tem(String q, String regra) { return Pattern.compile("\\b(?:" + regra + ")\\b").matcher(q).find(); }

    private static final Pattern VALOR = Pattern.compile("(r\\$ ?)?(?<![\\d.,/-])(\\d{1,3}(?:\\.\\d{3})+(?:,\\d+)?|\\d+(?:,\\d+)?)(?![\\d])( ?(?:mil|milhao|milhoes)\\b)?");
    private static final Pattern DEPOIS_NAO = Pattern.compile("^ ?(?:%|por ?cento|meses|mes\\b|dias?\\b|x\\b|vezes|parcelas|funcionari|empregad|pessoas|anos?\\b|/)");
    private static final Pattern ANTES_NAO = Pattern.compile("(?:\\blc|\\blei|\\bec|\\bart\\.?|\\bn[ºo.]|complementar|resolucao|decreto|emenda|em|ano de|de) ?$");

    /** Valores em dinheiro (reais) com o trecho em que aparecem, classificado por quem chama. */
    static List<String[]> valores(String q) {
        List<String[]> l = new ArrayList<>();
        for (String parte : q.split(", |; |\\. (?=[a-z])|\\n| e (?=(?:a |o |com |minha |meu )?(?:folha|receita|faturamento|compras|faturei|vendi|salario))| com (?=(?:a )?folha)")) {
            Matcher m = VALOR.matcher(parte);
            while (m.find()) {
                String antes = parte.substring(0, m.start()), depois = parte.substring(m.end());
                boolean marcado = m.group(1) != null || m.group(3) != null;
                BigDecimal v = new BigDecimal(m.group(2).replace(".", "").replace(',', '.'));
                if (m.group(3) != null) v = v.multiply(BigDecimal.valueOf(m.group(3).trim().equals("mil") ? 1_000 : 1_000_000));
                if (!marcado) {
                    if (DEPOIS_NAO.matcher(depois).find()) continue;
                    boolean ano = v.scale() == 0 && v.intValue() >= 1990 && v.intValue() <= 2100;
                    if (ano && ANTES_NAO.matcher(antes).find()) continue;
                    if (v.compareTo(BigDecimal.valueOf(100)) < 0 || antes.matches(".*(?:\\blc|\\blei|\\bec|\\bart\\.?|complementar|resolucao|decreto|emenda)(?: n[ºo.]?)? $")) continue;
                }
                l.add(new String[]{v.toPlainString(), parte});
            }
        }
        return l;
    }
    /** Primeiro valor cujo trecho casa com a regra, ou null. Os já usados saem da lista. */
    static BigDecimal pega(List<String[]> l, String regra) {
        for (int i = 0; i < l.size(); i++) if (tem(l.get(i)[1], regra)) return new BigDecimal(l.remove(i)[0]);
        return null;
    }
    static BigDecimal numero(String s) {
        if (s == null) return null;
        String t = s.trim().replace("R$", "").replace("r$", "").trim();
        if (t.matches("\\d{1,3}(\\.\\d{3})+(,\\d+)?|\\d+,\\d+")) t = t.replace(".", "").replace(',', '.');
        try { BigDecimal v = new BigDecimal(t); return v.signum() < 0 ? null : v; } catch (NumberFormatException e) { return null; }
    }
    static String reais(BigDecimal v) {
        String[] p = v.setScale(2, RoundingMode.HALF_UP).abs().toPlainString().split("\\.");
        return (v.signum() < 0 ? "-R$ " : "R$ ") + p[0].replaceAll("(\\d)(?=(\\d{3})+$)", "$1.") + "," + p[1];
    }
    /** @param fracao 0.0565 vira "5,65%". */
    static String pct(BigDecimal fracao) { return fracao.movePointRight(2).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + "%"; }
}
