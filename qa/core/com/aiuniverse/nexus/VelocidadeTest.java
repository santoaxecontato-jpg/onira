package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import com.aiuniverse.nexus.core.Velocidade.Linha;
import com.aiuniverse.nexus.core.Velocidade.Veredito;
import java.util.*;

/** Speed by version: what is kept, when it concludes and how it is asked. */
public final class VelocidadeTest {
    static int n = 0; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static final class Mem implements Store { final Map<String,String> m = new HashMap<>(); public String read(String k) { return m.get(k); } public void write(String k, String v) { m.put(k, v); } }
    static String put(String h, long version, String stage, int times, long value) { for (int i = 0; i < times; i++) h = Velocidade.add(h, version, stage, value); return h; }
    static Linha line(String h, long current, String stage) { for (Linha l : Velocidade.compare(h, current)) if (l.etapa.equals(stage)) return l; throw new AssertionError(stage); }
    @SuppressWarnings("unchecked") static List<Map<String,Object>> kept(String h) { return (List<Map<String,Object>>) Json.object(h).get("versoes"); }

    public static void main(String[] x) throws Exception {
        ok(line("", 5, "voz").veredito == Veredito.SEM_ANTES && Velocidade.say(null, 5).startsWith("Ainda não dá para dizer"), "sem nada");
        ok(line("lixo{", 5, "voz").nAgora == 0 && kept(Velocidade.add("lixo{", 5, "voz", 1)).size() == 1, "histórico estragado não derruba");
        // Limits: 200 per stage, 4 versions, unknown stages and negative values ignored.
        String h = ""; for (int i = 0; i < 250; i++) h = Velocidade.add(h, 1, "voz", i); ok(((List<?>) kept(h).get(0).get("voz")).size() == 200 && ((Number) ((List<?>) kept(h).get(0).get("voz")).get(0)).intValue() == 50, "últimas 200");
        ok(Velocidade.add(h, 1, "segredo", 3).equals(h) && Velocidade.add(h, 1, "voz", -1).equals(h), "só etapas conhecidas");
        for (int v = 2; v <= 6; v++) h = Velocidade.add(h, v, "voz", 1); ok(kept(h).size() == 4 && ((Number) kept(h).get(0).get("v")).intValue() == 3, "4 versões: " + h);
        // Minimum sample, in each side.
        h = put("", 0, "voz", 12, 2000); h = put(h, 101, "voz", 9, 1000); Linha l = line(h, 101, "voz"); ok(l.veredito == Veredito.FALTA && l.texto.equals("ainda preciso de 1 medida"), l.texto);
        ok(line(h, 102, "voz").texto.equals("ainda preciso de 10 medidas") || line(h, 102, "voz").antes == 0, "versão nova sem medida");
        h = put(h, 101, "voz", 1, 1000); l = line(h, 101, "voz"); ok(l.veredito == Veredito.MELHOR && l.antes == 0 && l.p50Antes == 2000 && l.p50Agora == 1000 && l.nAntes == 12, l.texto);
        h = put("", 0, "voz", 9, 2000); h = put(h, 101, "voz", 20, 1000); l = line(h, 101, "voz"); ok(l.veredito == Veredito.ANTES_POUCO && l.texto.contains("só 9 medidas"), l.texto);
        // Median and p95; same, worse, and a worse tail told apart.
        h = put("", 100, "total", 10, 3000); h = put(h, 101, "total", 10, 3100); ok(line(h, 101, "total").veredito == Veredito.IGUAL, "diferença pequena");
        h = put("", 100, "total", 10, 1000); h = put(h, 101, "total", 10, 1500); l = line(h, 101, "total"); ok(l.veredito == Veredito.PIOR && l.texto.equals("mais lenta"), l.texto);
        h = put("", 100, "primeira", 20, 2000); h = put(h, 101, "primeira", 8, 1000); h = put(h, 101, "primeira", 2, 9000); l = line(h, 101, "primeira"); ok(l.veredito == Veredito.MELHOR && l.p50Agora == 1000 && l.p95Agora == 9000 && l.texto.contains("pior caso piorou"), l.texto);
        h = put("", 100, "comando", 10, 200); h = put(h, 101, "comando", 10, 120); ok(line(h, 101, "comando").veredito == Veredito.MELHOR, "comando sem IA usa margem menor");
        // Frames: more is better. Stored times ten.
        h = put("", 100, "quadros", 10, 300); h = put(h, 101, "quadros", 10, 590); ok(line(h, 101, "quadros").veredito == Veredito.MELHOR && line(h, 101, "quadros").texto.equals("mais fluida"), "quadros");
        ok(Velocidade.say(h, 101).contains("de 30,0 quadros por segundo para 59,0"), Velocidade.say(h, 101));
        // The newest earlier version with enough measures is the one compared; a thin one in between is skipped.
        h = put("", 100, "voz", 10, 2000); h = put(h, 101, "voz", 3, 500); h = put(h, 102, "voz", 10, 1000); l = line(h, 102, "voz"); ok(l.antes == 100 && l.veredito == Veredito.MELHOR, "pula versão com pouca medida " + l.antes);
        // What is said.
        h = put("", 0, "voz", 10, 2000); h = put(h, 101, "voz", 10, 900); h = put(h, 101, "total", 4, 900); h = put(h, 0, "total", 10, 900); String s = Velocidade.say(h, 101);
        ok(s.startsWith("Sim,") && s.contains("de 2,0 s para 900 ms") && s.contains("6 de total") && s.contains("Sem base anterior suficiente") && s.contains("abrir o aplicativo"), s);
        h = put(h, 101, "total", 6, 9000); ok(Velocidade.say(h, 101).startsWith("Em parte"), Velocidade.say(h, 101));
        ok(Velocidade.table(h, 101).contains("\"versao\":\"12.0.101\"") && Velocidade.table(h, 101).contains("antes desta contagem"), "tabela");
        // Phrases, through the same mind as the other tools.
        final String kept = h;
        TestEnv env = new TestEnv() { @Override public String probe(String w) { return w.startsWith("tem:") ? "1" : null; } };
        Core core = new Core(env, new Mem()); Velocidade z = new Velocidade(() -> kept, 101); core.learnField(z);
        for (String p : new String[]{"compare a velocidade com a versão anterior", "você ficou mais rápida?", "FOM, você está mais rápida?", "ficou mais rápida depois da atualização?", "compare sua velocidade antes e depois", "a nova versão é mais rápida?", "compare a velocidade"}) {
            Reading r = core.interpreter.read(p); ok(r.acts.size() == 1 && r.acts.get(0).tool.equals("comparar_velocidade"), p + " → " + r.acts); ok(ToolBook.check(r.acts.get(0)).isEmpty(), p); }
        for (String p : new String[]{"compare a velocidade da internet", "o site ficou mais rápido?", "o tablet está mais lento", "compare o desempenho da loja com o mês passado", "fale mais devagar"}) ok(z.read(p, true) == null, p);
        Core.Answer a = core.handle("você ficou mais rápida?", true); ok(a.handled && a.text.startsWith("Em parte"), a.text);
        System.out.println("PASS velocidade por versão: " + n + " verificações");
    }
}
