package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.academia.Alerta;
import com.aiuniverse.nexus.core.academia.Alertas;
import com.aiuniverse.nexus.core.academia.Contexto;
import com.aiuniverse.nexus.core.academia.Resposta;
import com.aiuniverse.nexus.core.acao.Central;
import com.aiuniverse.nexus.core.acao.Evento.Categoria;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Leva os números e o cadastro de UMA empresa para a Business Academy e os alertas dela para a Central de Ações.
 *  Só o que está registrado: sem o dado, a chave não vai. Períodos diferentes não se misturam. */
public final class Cadastro {
    private Cadastro() {}
    /** Indicadores do período (nomes de onira/negocios, lidos pela Academia e pelos alertas). */
    private static final String[] DO_PERIODO = {"receita_bruta", "receita_liquida", "cmv", "custos_fixos", "margem_contribuicao_pct", "investimento_ads", "receita_atribuida", "roas", "roas_equilibrio", "margem_antes_ads_pct",
        "recebimentos_previstos", "pagamentos_previstos", "clientes_recorrentes", "clientes_novos", "pedidos_validos", "pedidos_por_dia", "ticket_medio", "cac", "visitas", "conversao", "reclamacoes", "horas_extras", "atraso_fornecedor_dias",
        "maior_cliente_pct", "maiores_5_clientes_pct", "anunciados_sem_estoque", "variaveis_sem_ads", "impostos_lucro", "custo_aquisicao_extra", "compras", "compras_por_cliente_ano", "anos_de_relacao", "contribuicao_mensal_por_cliente", "parcelas_mes", "ebitda", "dias_periodo"};
    /** Retratos de um dia (saldo, o que há a receber, estoque): vale o mais novo que não esteja velho. */
    private static final String[] RETRATO = {"saldo_inicial", "contas_receber", "contas_pagar", "contas_vencidas", "valor_estoque", "estoque_parado", "capacidade_dia", "ativo_total", "passivo_exigivel", "divida", "caixa_30", "caixa_60", "caixa_90"};
    private static final String UFS = "AC|AL|AP|AM|BA|CE|DF|ES|GO|MA|MT|MS|MG|PA|PB|PR|PE|PI|RJ|RN|RS|RO|RR|SC|SP|SE|TO";

    /** A empresa do pedido: a citada pelo nome ou a única que existe. Com várias e nenhuma citada, nenhuma. */
    static Company escolhe(Business z, String pedido) {
        Company c = z.books.named(Text.key(pedido == null ? "" : pedido)); List<Company> l = z.books.all();
        return c != null ? c : l.size() == 1 ? l.get(0) : null;
    }

    public static Contexto contexto(Business z, String pedido, LocalDate hoje) {
        synchronized (z) {
            Contexto x = Contexto.em(hoje); Company c = escolhe(z, pedido); if (c == null) return x;
            x.nomeEmpresa = c.name();
            String[] p = periodo(c); x.empresa.putAll(indicadores(z, c, p));
            // Conta de mês (ponto de equilíbrio, DRE) só com custo de um mês.
            if (p != null && !mes(p)) { x.empresa.remove("custos_fixos"); x.empresa.remove("custos_fixos_anterior"); }
            String fixos = numeroDito(dna(c, "custos_fixos_mes"));
            if (fixos != null) { x.empresa.put("custos_fixos_mes", fixos); x.empresa.putIfAbsent("custos_fixos", fixos); }
            if (p != null && mes(p) && x.empresa.containsKey("receita_bruta")) x.empresa.put("faturamento_mes", x.empresa.get("receita_bruta"));
            String ano = dozeMeses(c); if (ano != null) x.empresa.put("faturamento_12m", ano);
            String regime = dna(c, "regime"); if (!regime.isEmpty()) x.com("regime", regime);
            String atividade = dna(c, "atividade"); if (atividade.isEmpty()) atividade = (dna(c, "segmento") + " " + dna(c, "nicho")).trim(); if (!atividade.isEmpty()) x.com("atividade", atividade);
            String pessoas = dna(c, "funcionarios").replaceFirst("^(\\d{1,4})(?: (?:pessoas|funcion[aá]ri[oa]s|empregad[oa]s|colaboradores))?$", "$1"); if (pessoas.matches("\\d{1,4}")) x.com("funcionarios", pessoas);
            String anexo = dna(c, "anexo").toUpperCase(java.util.Locale.ROOT).replace("ANEXO ", ""); if (anexo.matches("I|II|III|IV|V")) x.com("anexo", anexo);
            String uf = uf(c); if (uf != null) x.com("uf", uf);
            return x;
        }
    }
    /** Só o que foi dito ou conferido: dado velho ou a validar não entra em conta. */
    private static String dna(Company c, String campo) { String s = c.certainty(campo); return s.equals("confirmado") || s.equals("estimado") ? c.dna(campo).trim() : ""; }
    private static String numeroDito(String s) {
        String t = s.toLowerCase(java.util.Locale.ROOT).replace("r$", "").replace("reais", "").replaceAll("(?:por|ao) m[eê]s", "").trim();
        if (!t.matches("\\d[\\d.,]*(?: ?mil)?")) return null;
        double v = Intake.number(t.replaceAll(" ?mil$", "")); if (Double.isNaN(v)) return null; return num(t.endsWith("mil") ? v * 1000 : v);
    }
    private static String uf(Company c) {
        String u = dna(c, "uf").toUpperCase(java.util.Locale.ROOT); if (u.matches(UFS)) return u;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:[/,-]|\\s-)\\s*(" + UFS + ")\\s*$").matcher(dna(c, "localizacao")); return m.find() ? m.group(1) : null;
    }
    /** Duas casas sempre: assim "1234.50" nunca é lido como milhar. */
    private static String num(double v) { return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).toPlainString(); }
    private static boolean mes(String[] p) { long d = ChronoUnit.DAYS.between(LocalDate.parse(p[0]), LocalDate.parse(p[1])) + 1; return d >= 28 && d <= 31; }
    /** O mês fechado mais novo com vendas ou custos; sem mês, o período mais novo. */
    private static String[] periodo(Company c) {
        List<String[]> l = c.periods();
        for (String[] p : l) if (mes(p) && (c.num("receita_bruta", p[0], p[1]) != null || c.num("receita_liquida", p[0], p[1]) != null || c.num("custos_fixos", p[0], p[1]) != null || c.num("receita_pedidos_validos", p[0], p[1]) != null)) return p;
        return l.isEmpty() ? null : l.get(0);
    }
    private static Map<String,String> indicadores(Business z, Company c, String[] p) {
        Map<String,String> m = new LinkedHashMap<>(); if (p == null) return m; Calc calc = z.numbers(c);
        for (String k : DO_PERIODO) { Calc.Out o = calc.at(k, p[0], p[1]); if (!o.ok() || k.equals("dias_periodo") && m.isEmpty()) continue; m.put(k, num(o.v)); Calc.Out antes = calc.before(o); if (antes != null && !k.equals("dias_periodo")) m.put(k + "_anterior", num(antes.v)); }
        for (String k : RETRATO) { Calc.Out o = calc.last(k); if (!o.ok() || o.stale) continue; m.put(k, num(o.v)); Calc.Out antes = calc.before(o); if (antes != null) m.put(k + "_anterior", num(antes.v)); }
        if (!m.isEmpty()) { m.put("periodo", dia(p[0]) + " a " + dia(p[1])); m.put("dados_de", p[1]); LocalDate fim = LocalDate.parse(p[0]).minusDays(1); if (m.keySet().stream().anyMatch(k -> k.endsWith("_anterior"))) m.put("periodo_anterior", "o período até " + dia(fim.toString())); }
        return m;
    }
    private static String dia(String iso) { return iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4); }
    /** Soma de doze meses seguidos de faturamento, ou um período de um ano. Faltando um mês, não há número. */
    private static String dozeMeses(Company c) {
        LocalDate hoje = null; java.time.YearMonth esperado = null; double soma = 0; int n = 0;
        for (String[] p : c.periods()) {
            LocalDate a = LocalDate.parse(p[0]), b = LocalDate.parse(p[1]); long d = ChronoUnit.DAYS.between(a, b) + 1; Company.Num v = c.num("receita_bruta", p[0], p[1]); if (v == null) continue;
            if (d >= 360 && d <= 366 && hoje == null) return num(v.v);
            if (!mes(p) || a.getDayOfMonth() != 1) continue;
            java.time.YearMonth y = java.time.YearMonth.from(a); if (esperado != null && !y.equals(esperado)) { if (y.isAfter(esperado)) continue; return null; }
            hoje = b; soma += v.v; esperado = y.minusMonths(1); if (++n == 12) return num(soma);
        }
        return null;
    }

    /* ---------------- alertas para a Central ---------------- */
    /** Alerta da Academia → os alertas do radar (Doctor) que já falam do mesmo assunto. */
    private static final String[][] NO_RADAR = {{"margem", "margem_contribuicao_pct", "abaixo_equilibrio"}, {"despesas", "custos_fixos"}, {"anuncio_sem_estoque", "sem_estoque"}, {"roas", "ads_abaixo", "roas"}, {"recompra", "recompra"}, {"conversao", "conversao"}, {"dados_antigos", "fonte_parada"}};

    /** Põe na Central os alertas novos ou que pioraram. Respeita os alertas desligados. @return quantos entraram ou mudaram. */
    public static int avisar(Business z, Central central, LocalDate hoje) {
        synchronized (z) {
            Map<String,Object> cfg = z.watch.settings(); if (!Boolean.TRUE.equals(cfg.get("ligado"))) return 0; int n = 0;
            for (Company c : z.books.all()) {
                if (Json.map(cfg.get("fora")).containsKey(c.id)) continue;
                try { n += empresa(z, central, c, hoje); } catch (RuntimeException e) { /* dado danificado de uma empresa não cala as outras */ }
            }
            return n;
        }
    }
    private static int empresa(Business z, Central central, Company c, LocalDate hoje) {
        List<Alerta> agora = Alertas.avaliar(indicadores(z, c, periodo(c)), hoje);
        // Com números velhos, a única coisa certa a dizer é que estão velhos.
        for (Alerta a : agora) if (a.id.equals("dados_antigos")) { agora = new ArrayList<>(java.util.Collections.singletonList(a)); break; }
        Set<String> presentes = new LinkedHashSet<>(); for (Alerta a : agora) presentes.add(a.id);
        central.alertasSumiram(c.name(), presentes);
        Map<String,Object> guardado = c.part("avisados_academia"); Map<String,String> avisados = new LinkedHashMap<>(); for (Map.Entry<String,Object> e : guardado.entrySet()) avisados.put(e.getKey(), Json.str(e.getValue()));
        Set<String> radar = new LinkedHashSet<>(); for (Map<String,Object> a : new Doctor(c, z.numbers(c), hoje).radar(true)) radar.add(Json.str(a.get("id")));
        List<Alerta> novos = Alertas.novos(agora, avisados, hoje); int n = 0;
        for (Alerta a : novos) {
            if (noRadar(a.id, radar)) continue;
            boolean oportunidade = a.nivel == Resposta.Nivel.OPORTUNIDADE, tarefa = a.nivel != Resposta.Nivel.INFORMATIVO;
            central.alerta(c.name(), a.id, a.nivel.ordinal(), a.titulo.replaceAll("\\.$", ""), a.titulo + " Evidência: " + a.evidencia + ".", "Hipótese: " + a.hipotese + ". Confira: " + a.validar + ". " + a.acao + ".",
                area(a), a.nivel == Resposta.Nivel.CRITICO ? 85 : a.nivel == Resposta.Nivel.URGENTE ? 75 : a.nivel == Resposta.Nivel.IMPORTANTE ? 50 : 30, tarefa, oportunidade);
            n++;
        }
        if (!novos.isEmpty() || avisados.size() != guardado.size()) { guardado.clear(); guardado.putAll(avisados); z.books.save(c); }
        return n;
    }
    private static boolean noRadar(String id, Set<String> radar) { for (String[] r : NO_RADAR) if (r[0].equals(id)) for (int i = 1; i < r.length; i++) if (radar.contains(r[i])) return true; return false; }
    private static Categoria area(Alerta a) {
        if (a.nivel == Resposta.Nivel.OPORTUNIDADE) return Categoria.OPORTUNIDADES;
        switch (a.id) {
            case "caixa_negativo": case "margem": case "despesas": case "capital_giro": case "inadimplencia": return Categoria.FINANCEIRO;
            case "reclamacoes": return Categoria.ATENDIMENTO;
            case "concentracao": case "recompra": case "conversao": return Categoria.ACOMPANHAMENTO;
            default: return Categoria.OPERACIONAIS;
        }
    }
}
