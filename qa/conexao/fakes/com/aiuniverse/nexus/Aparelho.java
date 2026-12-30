package com.aiuniverse.nexus;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
/** The app's own BridgeClient on a pretend Android, commanded by qa/conexao/aparelho.py. Every message to the screen comes out as one line. */
public final class Aparelho {
    public static void main(String[] x) throws Exception {
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8"); final java.security.Provider p = new java.security.Provider("AndroidKeyStore", "1", "") {}; p.put("KeyStore.AndroidKeyStore", Cofre.class.getName()); p.put("KeyGenerator.AES", Gera.class.getName()); java.security.Security.addProvider(p);
        Activity a = new Activity(); Application app = a.getApplication(); Context.CM.ip = x[0]; BridgeClient[] b = {null}; java.util.function.BiConsumer<String,Object> fala = (t, v) -> { synchronized (out) { out.println(t + "\t" + v); } }; b[0] = new BridgeClient(a, fala);
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)); String l;
        while ((l = in.readLine()) != null) { String[] c = l.split("\t", 2); String v = c.length > 1 ? c[1] : "";
            switch (c[0]) {
                case "frente": app.calls.forEach(k -> k.onActivityResumed(a)); break; case "fundo": app.calls.forEach(k -> k.onActivityPaused(a)); break;
                case "parear": b[0].pair(v); break; case "esquecer": b[0].forget(); break; case "verificar": b[0].status(false); break; case "procurar": b[0].status(true); break;
                case "sem_rede": Context.CM.lose(); break; case "rede": Context.CM.back(); break; case "acao": b[0].action(new JSONObject(v)); break; case "parado": Vigia.touchedAt = 0; break;
                case "claude": { JSONObject q = new JSONObject(v); new Thread(() -> fala.accept("claude", BridgeClient.claude(a, q))).start(); break; }
                case "guardado": { android.content.SharedPreferences s = a.getSharedPreferences("nexus_bridge", 0); fala.accept("guardado", new JSONObject().put("host", s.getString("host", "")).put("fp", s.getString("fp", "")).put("spki", s.getString("spki", "")).put("secret", s.getString("secret", "")).put("novo", s.getString("novo", "")).put("giro", s.getLong("giro", 0))); break; }
                case "velho": a.getSharedPreferences("nexus_bridge", 0).edit().remove("spki").remove("par").remove("giro").remove("servidor").commit(); break;
                case "fechar": b[0].close(); break; case "abrir": b[0] = new BridgeClient(a, fala); break;
                default: throw new IllegalArgumentException(l); } fala.accept("feito", c[0]); }
        System.exit(0); // the test ended: no thread stays behind
    }
    static final java.util.Map<String,java.security.Key> CHAVES = new java.util.concurrent.ConcurrentHashMap<>();
    public static final class Gera extends javax.crypto.KeyGeneratorSpi { private final javax.crypto.KeyGenerator g; public Gera() throws Exception { g = javax.crypto.KeyGenerator.getInstance("AES", "SunJCE"); g.init(256); } protected void engineInit(java.security.SecureRandom r) {} protected void engineInit(int n, java.security.SecureRandom r) {} protected void engineInit(java.security.spec.AlgorithmParameterSpec s, java.security.SecureRandom r) {} protected javax.crypto.SecretKey engineGenerateKey() { javax.crypto.SecretKey k = g.generateKey(); CHAVES.put("nexus-bridge-v1", k); return k; } }
    public static final class Cofre extends java.security.KeyStoreSpi {
        public java.security.Key engineGetKey(String a, char[] p) { return CHAVES.get(a); } public boolean engineContainsAlias(String a) { return CHAVES.containsKey(a); } public void engineLoad(InputStream i, char[] p) {} public void engineLoad(java.security.KeyStore.LoadStoreParameter p) {}
        public java.security.cert.Certificate[] engineGetCertificateChain(String a) { return null; } public java.security.cert.Certificate engineGetCertificate(String a) { return null; } public java.util.Date engineGetCreationDate(String a) { return null; } public void engineSetKeyEntry(String a, java.security.Key k, char[] p, java.security.cert.Certificate[] c) {} public void engineSetKeyEntry(String a, byte[] k, java.security.cert.Certificate[] c) {} public void engineSetCertificateEntry(String a, java.security.cert.Certificate c) {} public void engineDeleteEntry(String a) {} public java.util.Enumeration<String> engineAliases() { return null; } public int engineSize() { return 0; } public boolean engineIsKeyEntry(String a) { return true; } public boolean engineIsCertificateEntry(String a) { return false; } public String engineGetCertificateAlias(java.security.cert.Certificate c) { return null; } public void engineStore(OutputStream o, char[] p) {}
    }
}
