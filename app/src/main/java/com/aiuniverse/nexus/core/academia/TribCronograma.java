package com.aiuniverse.nexus.core.academia;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Cronograma da transição 2026 a 2033 (EC 132/2023, ADCT arts. 125 a 129; LC 214/2025; acordo no STF nas ADIs 8.053 e 8.071). */
final class TribCronograma {
    private TribCronograma() {}
    static final class Marco { final LocalDate de, ate; final String quando, o_que; Marco(String de, String ate, String quando, String o) { this.de = LocalDate.parse(de); this.ate = LocalDate.parse(ate); this.quando = quando; this.o_que = o; }
        String situacao(LocalDate hoje) { return hoje.isBefore(de) ? "ainda não vale" : hoje.isAfter(ate) ? "já passou" : "valendo"; } }

    static List<Marco> marcos() {
        List<Marco> l = new ArrayList<>();
        l.add(new Marco("2026-01-01", "2026-12-31", "2026", "ano de teste: CBS 0,9% e IBS 0,1%; quem cumpre as obrigações acessórias fica dispensado de recolher"));
        l.add(new Marco("2027-01-01", "2027-02-28", "Janeiro e fevereiro de 2027", "seguem PIS, Cofins, IPI, ICMS e ISS como em 2026; CBS de 10,4% e IBS de 0,1% só aparecem na nota como teste (Simples sem regime regular não destaca)"));
        l.add(new Marco("2027-03-01", "2028-12-31", "De 1º de março de 2027 a 2028", "começa a cobrança da CBS (10,4% em 2027), do IBS (0,1%) e do Imposto Seletivo; acabam PIS e Cofins; IPI zerado, salvo produtos ligados à Zona Franca de Manaus"));
        l.add(new Marco("2029-01-01", "2029-12-31", "2029", "ICMS e ISS a 9/10 das alíquotas; o IBS sobe"));
        l.add(new Marco("2030-01-01", "2030-12-31", "2030", "ICMS e ISS a 8/10"));
        l.add(new Marco("2031-01-01", "2031-12-31", "2031", "ICMS e ISS a 7/10"));
        l.add(new Marco("2032-01-01", "2032-12-31", "2032", "ICMS e ISS a 6/10"));
        l.add(new Marco("2033-01-01", "9999-12-31", "2033", "ICMS e ISS extintos; só IBS e CBS sobre o consumo (alíquotas ainda serão fixadas)"));
        return l;
    }
    static String texto(LocalDate hoje) {
        StringBuilder b = new StringBuilder("Cronograma da reforma tributária sobre o consumo:");
        for (Marco m : marcos()) b.append("\n- ").append(m.quando).append(" (").append(m.situacao(hoje)).append("): ").append(m.o_que).append('.');
        return b.toString();
    }
}
