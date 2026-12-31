package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Act;
import com.aiuniverse.nexus.core.Core;
import com.aiuniverse.nexus.core.Env;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.academia.Academia;
import com.aiuniverse.nexus.core.academia.Contexto;
import com.aiuniverse.nexus.core.acao.Central;
import com.aiuniverse.nexus.core.acao.Interpreta;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Dados da empresa na Academia e alertas na Central. Empresas inventadas; sem rede. */
public class CadastroTest {
    static int feitos, falhas;
    static void ok(boolean c, String o) { feitos++; if (!c) { falhas++; System.out.println("FALHOU: " + o); } }
    static final LocalDate HOJE = LocalDate.parse("2027-03-10");

    static final class Tablet implements Env {
        @Override public LocalDateTime now() { return HOJE.atTime(9, 0); }
        @Override public List<String> apps() { return new ArrayList<>(); }
        @Override public String app(String n) { return null; }
        @Override public String panel(String n) { return null; }
        @Override public Act known(String c) { return null; }
        @Override public String run(Act a) { return "nao_encontrado"; }
        @Override public String probe(String w) { return null; }
        @Override public boolean allowed(String p) { return true; }
        @Override public boolean confirm(String t) { return false; }
        @Override public void progress(String t) {}
        @Override public long clock() { return 1; }
    }
    static void num(Company c, String chave, double v, int mes) {
        LocalDate de = LocalDate.of(2027, mes, 1); String no = c.put(chave, v, de, de.plusMonths(1).minusDays(1), "planilha de vendas", "confirmado", HOJE, "BRL"); ok(no.isEmpty(), chave + " " + no);
    }
    static List<Central.Item> alertas(Central c, String empresa) { List<Central.Item> l = new ArrayList<>(); for (Central.Item i : c.todos()) if (i.e.origem.equals("onira") && i.e.empresa.equals(empresa)) l.add(i); return l; }
    static Central.Item card(Central c, String chave) { for (Central.Item i : c.todos()) if (i.idOrigem.equals("alerta:" + chave)) return i; return null; }

    public static void main(String[] a) throws Exception {
        Tablet t = new Tablet(); Store s = new Store.Ram(); Core core = new Core(t, s); Business z = new Business(t, core.memory, s);
        ok(Cadastro.contexto(z, "como está o caixa", HOJE).empresa.isEmpty(), "sem empresa, só a data");
        Company p = z.books.add("Padaria Sol");
        for (int mes = 1; mes <= 2; mes++) { num(p, "receita_bruta", mes == 1 ? 40000 : 50000, mes); num(p, "custos_fixos", mes == 1 ? 8000 : 8200, mes); num(p, "contas_receber", 10000, mes); num(p, "contas_vencidas", 3000, mes); }
        p.know("regime", "Simples Nacional", "confirmado", "dito pelo dono", HOJE); p.know("segmento", "padaria, loja física", "confirmado", "dito pelo dono", HOJE); p.know("localizacao", "Vila Inventada - SP", "confirmado", "dito pelo dono", HOJE);
        p.know("funcionarios", "4 pessoas", "confirmado", "dito pelo dono", HOJE); p.know("anexo", "IV", "a validar", "palpite", HOJE); z.books.save(p);
        ok("regime".equals(Company.field("regime")) && "funcionarios".equals(Company.field("funcionarios")) && "uf".equals(Company.field("uf")), "dá para cadastrar por voz");

        Contexto x = Cadastro.contexto(z, "calcule o ponto de equilíbrio", HOJE);
        ok(x.nomeEmpresa.equals("Padaria Sol") && "Simples Nacional".equals(x.dado("regime")) && "4".equals(x.dado("funcionarios")) && "SP".equals(x.dado("uf")) && x.dado("atividade").contains("padaria"), "cadastro: " + x.empresa);
        ok("50000.00".equals(x.dado("receita_bruta")) && "40000.00".equals(x.dado("receita_bruta_anterior")) && "50000.00".equals(x.dado("faturamento_mes")) && "8200.00".equals(x.dado("custos_fixos")), "números do último mês: " + x.empresa);
        ok(x.dado("faturamento_12m") == null && x.dado("anexo") == null && x.dado("saldo_inicial") == null && x.dado("cmv") == null, "o que falta não vai nem é suposto");

        Company o = z.books.add("Oficina Lua"); o.know("custos_fixos_mes", "R$ 6 mil", "confirmado", "dito pelo dono", HOJE); z.books.save(o);
        ok(Cadastro.contexto(z, "quais os custos", HOJE).empresa.isEmpty(), "duas empresas e nenhuma citada: não mistura");
        Contexto y = Cadastro.contexto(z, "custos fixos da Oficina Lua", HOJE);
        ok(y.nomeEmpresa.equals("Oficina Lua") && "6000.00".equals(y.dado("custos_fixos")) && y.dado("receita_bruta") == null && y.dado("regime") == null, "só a empresa citada: " + y.empresa);
        for (int mes = 1; mes <= 12; mes++) { LocalDate de = LocalDate.of(2026, mes, 1); o.put("receita_bruta", 1000, de, de.plusMonths(1).minusDays(1), "planilha", "confirmado", HOJE, "BRL"); }
        ok("12000.00".equals(Cadastro.contexto(z, "oficina lua", HOJE).dado("faturamento_12m")), "faturamento de doze meses seguidos");

        // A Academia recebe os dados e diz de quem são.
        Academia academia = new Academia(); Academia.empresas = (pedido, hoje) -> Cadastro.contexto(z, pedido, hoje);
        String r = academia.apply("quanto custa um funcionário com salário de 2000 na Padaria Sol", HOJE);
        ok(r != null && r.contains("simples") && r.contains("Cadastro usado: Padaria Sol") == r.contains("cadastro"), "regime do cadastro na conta: " + r);
        String q = academia.apply("revise minhas despesas da Padaria Sol", HOJE);
        ok(q != null && q.contains("8.200,00") && q.contains("8.000,00") && q.contains("Cadastro usado: Padaria Sol, números de 01/02/2027 a 28/02/2027"), "conta com os números e de quem são: " + q);
        Academia.empresas = null;

        Central central = new Central(s, Interpreta::ler, t::now, null);
        ok(Cadastro.avisar(z, central, HOJE) > 0, "alertas entram na Central");
        Central.Item i = card(central, "inadimplencia");
        ok(i != null && i.e.empresa.equals("Padaria Sol") && i.e.origem.equals("onira") && i.e.remetenteConferido && i.card() && i.e.categoria.name().matches("FINANCEIRO|URGENTES"), "categoria e origem: " + (i == null ? "-" : i.e.categoria));
        ok(i != null && Central.botao(i, true).isEmpty() && Central.botao(i, false).equals("Dispensar") && i.e.resumo.contains("venceu"), "só dispensar");
        ok(alertas(central, "Oficina Lua").stream().noneMatch(j -> j.tema.equals(Central.FINANCEIRO)), "empresa sem número não ganha cobrança");
        int quantos = central.todos().size();
        ok(Cadastro.avisar(z, central, HOJE) == 0 && central.todos().size() == quantos, "não repete no mesmo dia");
        ok(i != null && central.negar(i.e.id).aceita && Cadastro.avisar(z, central, HOJE.plusDays(4)) >= 0 && central.todos().size() == quantos && !i.aberto(), "o dispensado não volta sozinho");

        // O que o radar já avisa não entra de novo.
        Company m = z.books.add("Mercado Mar"); for (int mes = 1; mes <= 2; mes++) { num(m, "receita_liquida", 30000, mes); num(m, "custos_fixos", mes == 1 ? 5000 : 9000, mes); } z.books.save(m);
        boolean radar = new Doctor(m, z.numbers(m), HOJE).radar(true).stream().anyMatch(al -> "custos_fixos".equals(al.get("id")));
        Cadastro.avisar(z, central, HOJE);
        ok(radar && alertas(central, "Mercado Mar").stream().noneMatch(j -> j.idOrigem.equals("alerta:despesas")), "despesas já estão no radar: " + radar);

        // Sumiu dos números: sai da lista.
        Company h = z.books.add("Horta Nuvem"); for (int mes = 1; mes <= 2; mes++) { num(h, "contas_receber", 1000, mes); num(h, "contas_vencidas", 500, mes); } z.books.save(h);
        Cadastro.avisar(z, central, HOJE); Central.Item v = alertas(central, "Horta Nuvem").stream().filter(j -> j.idOrigem.equals("alerta:inadimplencia")).findFirst().orElse(null);
        num(h, "contas_vencidas", 0, 2); Cadastro.avisar(z, central, HOJE);
        ok(v != null && !v.aberto() && v.e.evidencia.contains("não aparece mais"), "condição resolvida expira o card");

        z.watch.set("ligado", "false"); ok(Cadastro.avisar(z, new Central(new Store.Ram(), Interpreta::ler, t::now, null), HOJE) == 0, "alertas desligados");
        System.out.println("Cadastro da empresa e alertas: " + (feitos - falhas) + " de " + feitos + " conferências."); if (falhas > 0) System.exit(1);
    }
}
