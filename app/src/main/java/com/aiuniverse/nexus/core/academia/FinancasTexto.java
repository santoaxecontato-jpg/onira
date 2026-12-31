package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Text;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Valores falados viram algarismos: "oito mil e quinhentos" → 8500, "1,5 mil" → 1500, "vinte e cinco por cento" → 25%.
 * O mesmo trabalho existe em core.fin.Valor, que não é público; se virar público, isto pode sair.
 */
final class FinancasTexto {
    private FinancasTexto() {}
    private static final Map<String,Integer> N = new HashMap<>();
    static {
        String[] u = "zero um dois tres quatro cinco seis sete oito nove dez onze doze treze quatorze quinze dezesseis dezessete dezoito dezenove".split(" "); for (int i = 0; i < u.length; i++) N.put(u[i], i); N.put("uma", 1); N.put("duas", 2); N.put("catorze", 14);
        String[] d = "vinte trinta quarenta cinquenta sessenta setenta oitenta noventa".split(" "); for (int i = 0; i < d.length; i++) N.put(d[i], 20 + 10 * i);
        String[] c = "cento duzentos trezentos quatrocentos quinhentos seiscentos setecentos oitocentos novecentos".split(" "); for (int i = 0; i < c.length; i++) N.put(c[i], 100 * (i + 1)); N.put("cem", 100); N.put("duzentas", 200); N.put("trezentas", 300); N.put("quinhentas", 500);
    }
    private static final Pattern PEDACO = Pattern.compile("\\d+(?:[.,]\\d+)*|[a-z]+");
    /** O que pode vir depois de "8 mil e 500" para o 500 ainda ser parte do mesmo valor. */
    private static final Pattern FECHA = Pattern.compile("\\s*(?:$|[,.;?!]|reais\\b|com\\b|por mes\\b|e (?:a )?margem\\b|de (?:custos?|despesas?|gastos?|faturamento|receita)\\b).*", Pattern.DOTALL);

    static String digitos(String s) {
        String f = Text.fold(s); Matcher m = PEDACO.matcher(f); List<int[]> p = new ArrayList<>(); while (m.find()) p.add(new int[]{m.start(), m.end()});
        StringBuilder o = new StringBuilder(); int copiado = 0;
        for (int i = 0; i < p.size(); i++) {
            String a = palavra(f, p, i);
            boolean digito = Character.isDigit(a.charAt(0));
            if (!digito && !N.containsKey(a) && !a.equals("mil")) continue;
            if (a.equals("cento") && f.substring(0, p.get(i)[0]).endsWith("por ")) continue;
            BigDecimal total = BigDecimal.ZERO, grupo = BigDecimal.ZERO, escala = null; int fim = -1, usados = 0; boolean mudou = false;
            for (int j = i; j < p.size(); j++) {
                String x = palavra(f, p, j);
                if (j > i && !f.substring(p.get(j - 1)[1], p.get(j)[0]).matches(" +")) break;
                if (x.equals("e") && j > i && j + 1 < p.size() && f.substring(p.get(j)[1], p.get(j + 1)[0]).matches(" +")) {
                    String y = palavra(f, p, j + 1);
                    if (y.equals("meio") && escala != null && grupo.signum() == 0) { total = total.add(escala.divide(BigDecimal.valueOf(2))); fim = j + 1; mudou = true; break; }
                    if (N.containsKey(y) && cabe(grupo, N.get(y)) && !porcento(f, p, j + 1)) continue;
                    if (escala != null && grupo.signum() == 0 && y.matches("[1-9]\\d\\d") && FECHA.matcher(f.substring(p.get(j + 1)[1])).matches()) continue;
                    break;
                }
                if (Character.isDigit(x.charAt(0))) {
                    boolean primeiro = j == i, depoisDoE = j > i && palavra(f, p, j - 1).equals("e");
                    if (!primeiro && !depoisDoE) break;
                    String d = x.indexOf(',') >= 0 ? x.replace(".", "").replace(',', '.') : x.matches("\\d{1,3}(\\.\\d{3})+") ? x.replace(".", "") : x;
                    if (!d.matches("\\d+(\\.\\d+)?")) break;
                    grupo = new BigDecimal(d);
                } else if (x.equals("mil") || x.equals("milhao") || x.equals("milhoes")) {
                    if (x.startsWith("milh") && grupo.signum() == 0) break;
                    escala = BigDecimal.valueOf(x.equals("mil") ? 1000 : 1_000_000);
                    total = total.add((grupo.signum() == 0 ? BigDecimal.ONE : grupo).multiply(escala)); grupo = BigDecimal.ZERO; mudou = true;
                } else if (N.containsKey(x) && cabe(grupo, N.get(x)) && (j == i || palavra(f, p, j - 1).equals("e") || palavra(f, p, j - 1).startsWith("mil"))) { grupo = grupo.add(BigDecimal.valueOf(N.get(x))); mudou = true; }
                else break;
                fim = j; usados++;
            }
            if (fim < 0 || !mudou) continue;
            // "um" e "uma" sozinhos são artigo, não número.
            if (usados == 1 && (a.equals("um") || a.equals("uma"))) continue;
            o.append(s, copiado, p.get(i)[0]).append(total.add(grupo).stripTrailingZeros().toPlainString().replace('.', ',')); copiado = p.get(fim)[1]; i = fim;
        }
        return o.append(s.substring(copiado)).toString().replaceAll("(?i)(\\d) ?(?:por ?cento|porcento)\\b", "$1%");
    }
    private static String palavra(String f, List<int[]> p, int i) { return f.substring(p.get(i)[0], p.get(i)[1]); }
    private static boolean cabe(BigDecimal grupo, int n) { int g = grupo.intValue(); return g == 0 || g % 100 == 0 && n < 100 || g % 100 >= 20 && g % 10 == 0 && n < 10; }
    /** O número que começa aqui é um percentual? Então não faz parte do valor anterior. */
    private static boolean porcento(String f, List<int[]> p, int i) {
        int j = i; while (j + 2 < p.size() && palavra(f, p, j + 1).equals("e") && N.containsKey(palavra(f, p, j + 2))) j += 2;
        return f.substring(p.get(j)[1]).matches("(?s)\\s*(?:%|por ?cento|porcento).*");
    }
}
