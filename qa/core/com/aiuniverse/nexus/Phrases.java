package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.nio.file.*;
import java.util.*;
/** Reads a phrase file (phrase TAB expected) with the old rules or with the core. args: file base|core [-v] */
public final class Phrases {
    public static void main(String[] a) throws Exception {
        TestEnv e = new TestEnv(); Interpreter it = new Interpreter(e); int ok = 0, n = 0, native_ = 0, wrong = 0; long[] t = new long[0];
        for (String l : Files.readAllLines(Paths.get(a[0]))) { if (l.trim().isEmpty() || l.startsWith("#")) continue; String[] p = l.split("\t"); n++; String got;
            if (a[1].equals("base")) { AgentLogic.Command c = AgentLogic.local(p[0]); got = c == null ? "IA" : c.toString().replace(", ", ","); }
            else { long t0 = System.nanoTime(); Reading r = it.read(p[0]); long d = System.nanoTime() - t0; t = Arrays.copyOf(t, t.length + 1); t[t.length - 1] = d / 1000; if (r.operational()) { List<Act> x = Planner.plan(r.acts); StringBuilder b = new StringBuilder(); for (Act y : x) b.append(b.length() == 0 ? "" : " ; ").append(y); got = b.toString(); } else got = r.toString(); }
            boolean good = got.equals(p[1].trim()); if (good) ok++; if (!got.equals("IA")) { native_++; if (!good) wrong++; }
            if (a.length > 2 && !good) System.out.println("✗ " + p[0] + "\n    quer " + p[1] + "\n    veio " + got); }
        System.out.println(Paths.get(a[0]).getFileName() + " [" + a[1] + "]: " + ok + "/" + n + " certas; " + native_ + " tratadas sem IA; " + wrong + " tratadas de forma diferente do esperado" + (t.length == 0 ? "" : "; leitura " + AgentLogic.percentile(t, 50) + " µs mediana, " + AgentLogic.percentile(t, 95) + " µs p95"));
    }
}
