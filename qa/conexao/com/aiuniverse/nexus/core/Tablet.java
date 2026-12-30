package com.aiuniverse.nexus.core;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
/** The tablet side of the link, without Android: the same EnlaceRede of the app, commanded by qa/conexao/ponta.py. One JSON per line. */
public final class Tablet {
    static volatile boolean discoCheio = false;
    public static void main(String[] a) throws Exception {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8")); Path f = Paths.get(a[0]);
        EnlaceRede.Cofre c = new EnlaceRede.Cofre() {
            public EnlaceRede.Par ler() throws Exception { if (!Files.isRegularFile(f)) return null; Map<String,Object> m = Json.object(new String(Files.readAllBytes(f), StandardCharsets.UTF_8)); return new EnlaceRede.Par(s(m,"id"), s(m,"host"), (int) Json.num(m.get("port")), s(m,"fingerprint"), s(m,"spki"), s(m,"token"), s(m,"novo"), Json.num(m.get("giro")), (int) Json.num(m.get("servidor"))); }
            public void gravar(EnlaceRede.Par p) throws Exception { if (discoCheio) throw new IOException("disk full"); Files.write(f, json(p).getBytes(StandardCharsets.UTF_8)); }
        };
        EnlaceRede r = new EnlaceRede(c, h -> h.startsWith("127.0.0."), 1500); BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)); String l;
        while ((l = in.readLine()) != null) { Map<String,Object> m = Json.object(l), o = new LinkedHashMap<>(); long t = System.nanoTime();
            try { switch (s(m,"op")) {
                case "enviar": { String b = s(m,"corpo"); EnlaceRede.Resposta x = r.enviar(s(m,"caminho"), b.isEmpty() ? null : b, m.containsKey("espera") ? (int) Json.num(m.get("espera")) : 5000, Boolean.TRUE.equals(m.get("repete"))); o.put("status", x.status); o.put("corpo", x.corpo); break; }
                case "procurar": o.put("achou", String.valueOf(r.procurar(Enlace.vizinhos(r.par().host, "127.0.0.250", false), 24, 350))); break;
                case "girar": o.put("girou", r.girar()); break;
                case "revogar": o.put("ok", r.revogar(r.par())); break;
                case "cheio": discoCheio = Boolean.TRUE.equals(m.get("sim")); break;
                default: throw new IllegalArgumentException(l);
            } } catch (EnlaceRede.Erro e) { o.put("falha", e.falha.name()); o.put("enviado", e.enviado); o.put("causa", String.valueOf(e.getCause())); }
            o.put("ms", (System.nanoTime() - t) / 1_000_000); EnlaceRede.Par p = r.par(); o.put("par", p == null ? null : Json.object(json(p))); System.out.println(Json.write(o)); }
    }
    static String s(Map<String,Object> m, String k) { return Json.str(m.get(k)); }
    static String json(EnlaceRede.Par p) { Map<String,Object> m = new LinkedHashMap<>(); m.put("id", p.id); m.put("host", p.host); m.put("port", p.porta); m.put("fingerprint", p.fp); m.put("spki", p.spki); m.put("token", p.token); m.put("novo", p.novo); m.put("giro", p.giro); m.put("servidor", p.servidor); return Json.write(m); }
}
