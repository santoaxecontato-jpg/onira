package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Text;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Datas e valores ditos. core.When e core.fin.Valor fazem isto, mas não são visíveis fora do pacote deles:
 *  quando virarem públicos, este arquivo passa a só chamá-los. */
final class InterpData {
    private InterpData() {}
    private static final String[] MESES = {"janeiro","fevereiro","marco","abril","maio","junho","julho","agosto","setembro","outubro","novembro","dezembro"};
    private static final String SEMANA = "segunda|terca|quarta|quinta|sexta|sabado|domingo";
    private static final Pattern DIA = Pattern.compile("\\b(?:(depois de amanha)|(amanha)|(hoje)|(?:daqui (?:a )?|em |dentro de )(\\d{1,3}) (dias?|semanas?|mes(?:es)?)|((?:na )?(?:semana que vem|proxima semana))|(mes que vem|proximo mes)|((?:fim|final) do mes)|(?:dia )?(\\d{1,2})(?:/| de )(\\d{1,2}|" + String.join("|", MESES) + ")(?:(?:/| de )(\\d{4}))?|dia (\\d{1,2})(?![\\d:/h])|(" + SEMANA + ")(?: feira)?)\\b");
    private static final Pattern HORA = Pattern.compile("\\b(?:(?:as|das|pelas) (\\d{1,2})(?:(?::|h)(\\d{2})| ?h(?:oras?)?)?|(\\d{1,2})(?::|h)(\\d{2})|(\\d{1,2}) ?(?:h|horas))\\b(?: da (manha|tarde|noite))?");
    // "segunda via", "segunda parcela", "quinta unidade" não são dia da semana.
    private static final Pattern NAO_DIA = Pattern.compile("^ (?:via|vez|parcela|opcao|unidade|mao|remessa|tentativa|feira de)\\b");

    /** "AAAA-MM-DD" ou "AAAA-MM-DDTHH:MM"; "" quando a oração não diz quando. */
    static String quando(String n, LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate(), d = null; Matcher m = DIA.matcher(n);
        while (d == null && m.find()) {
            try {
                if (m.group(1) != null) d = hoje.plusDays(2); else if (m.group(2) != null) d = hoje.plusDays(1); else if (m.group(3) != null) d = hoje;
                else if (m.group(4) != null) { int k = Integer.parseInt(m.group(4)); d = m.group(5).startsWith("d") ? hoje.plusDays(k) : m.group(5).startsWith("s") ? hoje.plusWeeks(k) : hoje.plusMonths(k); }
                else if (m.group(6) != null) d = hoje.plusWeeks(1); else if (m.group(7) != null) d = hoje.plusMonths(1); else if (m.group(8) != null) d = hoje.withDayOfMonth(hoje.lengthOfMonth());
                else if (m.group(9) != null) {
                    int mes = Character.isDigit(m.group(10).charAt(0)) ? Integer.parseInt(m.group(10)) : java.util.Arrays.asList(MESES).indexOf(m.group(10)) + 1;
                    d = LocalDate.of(m.group(11) == null ? hoje.getYear() : Integer.parseInt(m.group(11)), mes, Integer.parseInt(m.group(9))); if (m.group(11) == null && d.isBefore(hoje)) d = d.plusYears(1);
                } else if (m.group(12) != null) {
                    int dia = Integer.parseInt(m.group(12)); if (dia < 1 || dia > 31) continue; LocalDate base = hoje.withDayOfMonth(1);
                    for (int i = 0; i < 12 && d == null; i++, base = base.plusMonths(1)) if (dia <= base.lengthOfMonth() && !base.withDayOfMonth(dia).isBefore(hoje)) d = base.withDayOfMonth(dia);
                } else {
                    if (NAO_DIA.matcher(n.substring(m.end())).find()) continue;
                    int k = java.util.Arrays.asList(SEMANA.split("\\|")).indexOf(m.group(13)) + 1, gap = (k - hoje.getDayOfWeek().getValue() + 7) % 7; d = hoje.plusDays(gap == 0 ? 7 : gap);
                }
            } catch (DateTimeException | NumberFormatException e) { d = null; }
        }
        Matcher h = HORA.matcher(n); String hora = "";
        if (h.find()) {
            String a = h.group(1) != null ? h.group(1) : h.group(3) != null ? h.group(3) : h.group(5), min = h.group(2) != null ? h.group(2) : h.group(4);
            int hh = Integer.parseInt(a), mm = min == null ? 0 : Integer.parseInt(min); if (h.group(6) != null && !h.group(6).equals("manha") && hh < 12) hh += 12;
            if (hh < 24 && mm < 60) hora = (hh < 10 ? "0" : "") + hh + ":" + (mm < 10 ? "0" : "") + mm;
        }
        if (d == null) return hora.isEmpty() ? "" : hoje + "T" + hora;
        return hora.isEmpty() ? d.toString() : d + "T" + hora;
    }

    private static final Pattern DINHEIRO = Pattern.compile("(?:r\\$ ?(\\d{1,3}(?:\\.\\d{3})+(?:,\\d{1,2})?|\\d+(?:,\\d{1,2})?)( mil)?|\\b(\\d{1,3}(?:\\.\\d{3})+(?:,\\d{1,2})?|\\d+(?:,\\d{1,2})?)( mil)? ?(?:reais|real|conto|contos|pila|pilas)\\b|\\b(\\d+(?:,\\d+)?)( mil)\\b(?= (?:no|de|a vista|em)\\b))");
    private static final String[] NUMEROS = "zero um dois tres quatro cinco seis sete oito nove dez onze doze treze quatorze quinze dezesseis dezessete dezoito dezenove vinte trinta quarenta cinquenta sessenta setenta oitenta noventa cem cento duzentos trezentos quatrocentos quinhentos seiscentos setecentos oitocentos novecentos mil".split(" ");
    private static final int[] VALORES = {0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,30,40,50,60,70,80,90,100,100,200,300,400,500,600,700,800,900,1000};
    private static final Pattern FALADO = Pattern.compile("\\b((?:(?:" + String.join("|", NUMEROS) + ")(?: e | )?)+)(?<! ) ?(?=(?:reais|real|contos?|pilas?)\\b)");

    /** "mil e quinhentos reais" → "1500 reais". Só antes de dinheiro, para não mexer em "um dia". */
    static String falado(String n) {
        Matcher m = FALADO.matcher(n); StringBuilder o = new StringBuilder(); int at = 0;
        while (m.find()) {
            long total = 0, grupo = 0; if (m.group(1).startsWith("mil") && n.substring(0, m.start()).matches(".*\\d ?")) continue;
            for (String w : m.group(1).trim().split(" ")) { if (w.equals("e")) continue; int i = java.util.Arrays.asList(NUMEROS).indexOf(w); if (i < 0) continue; if (VALORES[i] == 1000) { total += Math.max(1, grupo) * 1000; grupo = 0; } else grupo += VALORES[i]; }
            o.append(n, at, m.start()).append(total + grupo).append(' '); at = m.end();
        }
        return o.append(n.substring(at)).toString();
    }
    /** Valores em centavos, na ordem em que aparecem. */
    static List<Long> valores(String texto) {
        List<Long> out = new ArrayList<>(); Matcher m = DINHEIRO.matcher(falado(Text.fold(Text.tidy(texto))));
        while (m.find()) {
            String v = m.group(1) != null ? m.group(1) : m.group(3) != null ? m.group(3) : m.group(5); boolean mil = m.group(2) != null || m.group(4) != null || m.group(6) != null;
            if (v.length() > 14) continue; String t = v.contains(",") || v.matches("\\d{1,3}(\\.\\d{3})+") ? v.replace(".", "").replace(',', '.') : v;
            BigDecimal b = new BigDecimal(t); if (mil) b = b.movePointRight(3); out.add(b.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue());
        }
        return out;
    }
}
