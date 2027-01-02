package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import com.aiuniverse.nexus.core.business.*;
import com.aiuniverse.nexus.core.fin.Fin;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** Every specialty registered together, in the order the tablet does it. Apart, each one passed its own tests while two of them used the same tool name and the last one never started. */
public final class TogetherTest {
    static int n; static void ok(boolean x, String m) { n++; if (!x) throw new AssertionError(m); }
    /** A tablet that knows nothing. */
    @SuppressWarnings("unchecked") static <T> T none(Class<T> c) { return (T) Proxy.newProxyInstance(c.getClassLoader(), new Class<?>[]{c}, (p, m, a) -> { Class<?> r = m.getReturnType(); return r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : r == long.class ? (Object) 0L : r == List.class ? new ArrayList<>() : r == Map.class ? new HashMap<>() : r == String.class ? "" : null; }); }
    static String source(String f) throws Exception { return new String(Files.readAllBytes(Paths.get("app/src/main/java/com/aiuniverse/nexus/" + f)), StandardCharsets.UTF_8); }
    /** The finances' tablet: today is fixed, nothing is in the shops and no reminder is kept. */
    static Fin finances(Store s) { return new Fin(s, new Fin.Port() { public java.time.LocalDateTime now() { return java.time.LocalDateTime.of(2027, 1, 5, 10, 0); } public String remind(String t, String d, LocalDate day, java.time.LocalTime at) { return ""; } public void forget(String id) {} public List<Object> orders(LocalDate from, LocalDate to) { return new ArrayList<>(); } }); }
    static com.aiuniverse.nexus.core.fontes.Fontes sources() { return new com.aiuniverse.nexus.core.fontes.Fontes(b, none(com.aiuniverse.nexus.core.fontes.Fontes.Port.class), s, none(com.aiuniverse.nexus.core.business.link.Net.class), none(com.aiuniverse.nexus.core.business.link.Net.Keys.class)); }
    static Core core; static Business z; static Bench b; static Store.Ram s;
    static void start() { b = new Bench(new TestEnv()); s = s == null ? new Store.Ram() : s; core = new Core(b, s); core.learnField(new Sistema(b, none(Sistema.Port.class), s)); core.learnField(new Agendadas(b, none(Agendadas.Book.class), java.time.ZoneId.of("America/Sao_Paulo"))); core.learnField(new com.aiuniverse.nexus.core.acao.AcoesFala(b, new com.aiuniverse.nexus.core.acao.Central(s, com.aiuniverse.nexus.core.acao.Interpreta::ler, () -> java.time.LocalDateTime.of(2027, 1, 5, 10, 0), core.memory), null)); core.learnField(new Guia(b, none(Guia.Port.class))); core.learnField(new Velocidade(() -> "", 215)); core.learnField(finances(s)); core.learnField(sources()); core.learnField(new Volumes(none(Volumes.Port.class))); core.learnField(new AcoesTablet(w -> "Feito.")); core.learnField(new com.aiuniverse.nexus.core.Catalogo(id -> "", () -> "")); core.learnField(new com.aiuniverse.nexus.core.Aprende(b, s, none(com.aiuniverse.nexus.core.Aprende.Port.class))); z = new Business(b, core.memory, s); core.learnField(z); }

    public static void main(String[] x) throws Exception {
        // the order here is the order written in the application; a new specialty there makes this test ask for it
        Matcher m = Pattern.compile("core\\.learnField\\((?:new com\\.aiuniverse\\.nexus\\.core\\.)?(\\w+)").matcher(source("CoreDevice.java")); List<String> order = new ArrayList<>(); while (m.find()) order.add(m.group(1)); ok(order.equals(Arrays.asList("system", "Agendadas", "acoes", "Guia", "Velocidade", "fin", "fontes", "Volumes", "AcoesTablet", "Catalogo", "aprende")), "CoreDevice registra outra lista: " + order); ok(source("BusinessLink.java").contains("d.core.learnField(z)"), "BusinessLink registra a área de empresas"); System.out.println("PASS a ordem do teste é a do aplicativo: " + order + ", depois Business");
        start(); System.out.println("PASS as onze especialidades entram juntas, sem nome de ferramenta repetido");
        Specialty[] all = {new Sistema(b, none(Sistema.Port.class), s), new Agendadas(b, none(Agendadas.Book.class), java.time.ZoneId.of("America/Sao_Paulo")), new Guia(b, none(Guia.Port.class)), new Velocidade(() -> "", 215), finances(s), sources(), new Volumes(none(Volumes.Port.class)), new AcoesTablet(w -> "Feito."), new com.aiuniverse.nexus.core.Catalogo(id -> "", () -> ""), new com.aiuniverse.nexus.core.Aprende(b, s, none(com.aiuniverse.nexus.core.Aprende.Port.class)), core.manual, z}; Map<String,String> owner = new HashMap<>(); for (Specialty f : all) for (String l : f.tools()) { String id = l.split("\\|")[0].trim(), old = owner.put(id, f.getClass().getSimpleName()); ok(old == null, id + " é de " + old + " e de " + f.getClass().getSimpleName()); ToolBook.Tool t = ToolBook.get(id); ok(t != null && l.contains(t.about), id + " esconde uma ferramenta do Core"); }
        // whoever reads the sentence first must not take what belongs to another
        Company c = z.books.add("Exemplo Velas"); LocalDate a = LocalDate.of(2026, 12, 1); c.put("receita_liquida", 1000, a, a.plusDays(30), "sistema de vendas", "confirmado", LocalDate.of(2027, 1, 5), "BRL"); c.put("receita_liquida", 2000, a.minusMonths(1), a.minusDays(1), "sistema de vendas", "confirmado", LocalDate.of(2027, 1, 5), "BRL"); z.books.save(c);
        String[][] say = {{"por que nossas vendas caíram", "diagnostico_empresa"}, {"por que as vendas da Exemplo Velas caíram", "diagnostico_empresa"}, {"FOM, faça um diagnóstico", "diagnostico"}, {"faça um diagnóstico do tablet", "diagnostico"}, {"faça um diagnóstico da memória", "diagnostico"}, {"faça um diagnóstico da Exemplo Velas", "prioridades"}, {"tem algum risco na Exemplo Velas?", "radar"}, {"verifique a segurança do aplicativo Bling", "seguranca"}, {"por que você está lenta?", "diagnostico"}, {"tem algum risco no tablet?", "seguranca"}, {"cadastre a empresa Exemplo Nova", ""}, {"como está a Exemplo Velas hoje", ""}};
        for (String[] p : say) { Reading r = core.interpreter.read(p[0]); ok(r.acts.size() == 1, p[0] + " → " + r.acts + r.question); String id = r.acts.get(0).tool; ok(p[1].isEmpty() ? "Business".equals(owner.get(id)) : id.equals(p[1]), p[0] + " → " + id); ok(ToolBook.check(r.acts.get(0)).isEmpty(), ToolBook.check(r.acts.get(0))); }
        b.clock += 10_000; Core.Answer q = core.handle("por que as vendas da Exemplo Velas caíram", true); ok(q.handled && q.text.contains("R$ 2.000,00"), "a resposta é da empresa: " + q.text); System.out.println("PASS cada frase chega à especialidade certa, e o diagnóstico da empresa responde com o dado dela");
        // a routine saved when the tool still had the old name
        s.write("rotinas", "{\"revisao da loja\":{\"nome\":\"revisão da loja\",\"frase\":\"por que as vendas da Exemplo Velas caíram\",\"passos\":[{\"ferramenta\":\"diagnostico\",\"args\":{\"empresa\":\"exemplovelas\",\"problema\":\"vendas_cairam\"},\"frase\":\"por que as vendas da Exemplo Velas caíram\"},{\"ferramenta\":\"diagnostico\",\"args\":{},\"frase\":\"faça um diagnóstico\"}],\"versao\":1,\"usos\":0,\"ativa\":true}}"); start(); b.clock += 10_000; q = core.handle("revisão da loja", true); ok(q.handled && q.text.contains("R$ 2.000,00"), "rotina antiga: " + q.text); System.out.println("PASS rotina salva com o nome antigo continua chegando à empresa, e a do tablet fica com o tablet");
        // the job always tells Android it ended, even when the start fails
        String job = source("BusinessLink.java"); int i = job.indexOf("onStartJob"); String body = job.substring(i, job.indexOf("onStopJob", i)); ok(body.indexOf("try") < body.indexOf("get(c)") && body.contains("Throwable") && body.contains("jobFinished"), "get(c) dentro do try"); System.out.println("PASS " + n + " verificações das especialidades juntas");
    }
}
