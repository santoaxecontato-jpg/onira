package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.nio.file.*;
import java.util.regex.*;
/** Every instant command tested in LogicTest must give the same tool through the core. */
public final class Legacy {
    static String withDirect(Act a) { return a.direct ? a.tool + "(direto)" + a.args : a.tool + a.args; }
    static String old(AgentLogic.Command c) { java.util.Map<String,String> m = new java.util.LinkedHashMap<>(c.args); return m.remove("direto") == null ? c.tool + m : c.tool + "(direto)" + m; }
    public static void main(String[] a) throws Exception {
        String src = new String(Files.readAllBytes(Paths.get("qa/jvm/com/aiuniverse/nexus/LogicTest.java")), "UTF-8"); Matcher m = Pattern.compile("local\\(\"([^\"]+)\"\\)").matcher(src); Interpreter it = new Interpreter(new TestEnv()); int n = 0, better = 0; StringBuilder bad = new StringBuilder();
        while (m.find()) { String s = m.group(1); AgentLogic.Command old = AgentLogic.local(s); Reading r = it.read(s); if (old == null) { if (r.operational()) { better++; System.out.println("  novo sem IA: " + s + " → " + Planner.plan(r.acts)); } continue; } n++; String now = r.acts.size() == 1 ? withDirect(r.acts.get(0)) : r.toString(); if (!now.equals(old(old))) bad.append("\n  ").append(s).append(": antes ").append(old).append(", agora ").append(now); }
        if (bad.length() > 0) throw new AssertionError("Comando antigo mudou:" + bad); System.out.println("PASS " + n + " comandos antigos iguais; " + better + " que iam para a IA agora são nativos");
    }
}
