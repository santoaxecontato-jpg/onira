package com.aiuniverse.nexus.core.academia;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pedidos sem número ("analise meu caixa", "organize minhas obrigações"): o que a área precisa saber e o passo a passo,
 * lidos de onira/academia/roteiros.txt. A frase inteira tem de casar; fora disso é null e o pedido segue.
 * Nenhum número é suposto: só entra o que está no cadastro da empresa. O arquivo é relido a cada vez.
 */
final class Roteiros {
    private Roteiros() {}

    static final class Roteiro {
        final Map<String, String> c = new LinkedHashMap<>();
        String id() { return c.get("id"); }
        String campo(String k) { return c.getOrDefault(k, ""); }
    }

    private static final String[][] PECAS = {
        {"{ver}", "(?:analis[ea]r?|revis[ea]r?|avali[ea]r?|confir[ae]|conferir|olh[ea]r?|veja|ver|identifi(?:que|ca|car))"},
        {"{fazer}", "(?:prepar[ea]r?|organiz[ea]r?|mont[ea]r?|faca|faz|fazer|cri[ea]r?|planej[ea]r?)"},
        {"{meu}", "(?:(?:o|a|os|as|um|uma|esse|essa) )?(?:(?:meu|minha|meus|minhas) )?"},
        {"{fim}", "(?: (?:da|do|de) (?:minha |meu )?(?:empresa|negocio|loja)| (?:deste|desse|do) mes| (?:desta|dessa|da|nesta|nessa|esta|essa|na) semana| atualmente| hoje| agora)?"},
    };
    private static final String PEDIDO = "(?:(?:quero|preciso|vamos|me ajude a|me ajuda a) )?";

    static List<Roteiro> todos() {
        List<Roteiro> l = new ArrayList<>(); Roteiro r = null;
        try (InputStream in = Roteiros.class.getResourceAsStream("/onira/academia/roteiros.txt")) {
            if (in == null) return l;
            BufferedReader b = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String x; (x = b.readLine()) != null; ) {
                if (x.isBlank() || x.startsWith("#")) continue;
                if (x.startsWith("@ ")) { r = new Roteiro(); r.c.put("id", x.substring(2).trim()); l.add(r); continue; }
                int i = x.indexOf(": "); if (r != null && i > 0) r.c.put(x.substring(0, i), x.substring(i + 2).trim());
            }
        } catch (IOException e) { l.clear(); }
        return l;
    }

    static Pattern padrao(Roteiro r) {
        String f = r.campo("fala");
        for (String[] p : PECAS) f = f.replace(p[0], p[1]);
        return Pattern.compile(PEDIDO + "(?:" + f + ")");
    }

    /** O roteiro da área cuja frase inteira é este pedido, ou null. */
    static Roteiro achar(String area, String pedido) {
        if (pedido == null || pedido.length() > 200) return null;
        String k = Academia.limpo(pedido);
        for (Roteiro r : todos()) if (r.campo("area").equals(area) && padrao(r).matcher(k).matches()) return r;
        return null;
    }

    static Resposta responder(Roteiro r, Contexto ctx) {
        List<String> tem = new ArrayList<>();
        for (String par : r.campo("cadastro").split(" ; ")) {
            String[] p = par.split("=", 2);
            if (p.length == 2 && ctx.dado(p[0]) != null) tem.add(p[1] + " " + ctx.dado(p[0]));
        }
        boolean completo = !r.campo("completo").isEmpty();
        for (String k : r.campo("completo").split(",")) completo &= ctx.dado(k) != null;

        StringBuilder b = new StringBuilder(r.campo("titulo")).append('.');
        Resposta.Situacao s = Resposta.Situacao.valueOf(completo ? r.campo("situacao_completa") : r.campo("situacao"));
        String alertas = alertas(r, ctx);
        if (!alertas.isEmpty()) { b.append("\nO que os números do cadastro mostram:").append(alertas); s = Resposta.Situacao.ESTIMATIVA; }
        if (!tem.isEmpty()) b.append("\nDo cadastro da empresa: ").append(String.join("; ", tem)).append('.');
        if (!completo && !r.campo("preciso").isEmpty()) b.append(alertas.isEmpty() ? "\nPara fazer com os seus dados, preciso de: " : "\nPara ir além, preciso de: ").append(r.campo("preciso")).append('.');
        int i = 1; b.append("\nPasso a passo:");
        for (String passo : r.campo("passos").split(" \\| ")) b.append('\n').append(i++).append(". ").append(passo);
        Resposta x = new Resposta(r.campo("area"), b.toString(), s).conferido(r.campo("data"));
        for (String f : r.campo("fontes").split(" ; ")) if (!f.isEmpty()) x.fonte(f);
        if (!r.campo("nota").isEmpty()) x.limite(r.campo("nota"));
        if (r.campo("profissional").equals("sim")) x.comProfissional();
        if (r.campo("decisao").equals("sim")) x.comDecisaoHumana();
        return x;
    }

    private static String alertas(Roteiro r, Contexto ctx) {
        String quais = r.campo("alertas"); if (quais.isEmpty()) return "";
        StringBuilder b = new StringBuilder(); int n = 0;
        for (Alerta a : Alertas.avaliar(ctx.empresa, ctx.hoje)) {
            if (quais.equals("oportunidade") && a.nivel != Resposta.Nivel.OPORTUNIDADE || n++ >= 3) continue;
            b.append('\n').append(a.falar());
        }
        return b.toString();
    }
}
