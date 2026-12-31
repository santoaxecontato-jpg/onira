package com.aiuniverse.nexus.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/** The conversation with the paired PC over TLS. The PC is known by its key, which does not change with the address or with the certificate.
 *  The token only leaves after the key, the validity and the name of the certificate were checked. Plain Java: the same code runs in the tests against the real bridge. */
public final class EnlaceRede {
    /** The pairing, as kept by the tablet. A changed pairing is a new object. */
    public static final class Par {
        public final String id, host, fp, spki, token, novo; public final int porta, servidor; public final long giro;
        public Par(String id, String host, int porta, String fp, String spki, String token, String novo, long giro, int servidor) { this.id = id; this.host = host; this.porta = porta; this.fp = fp; this.spki = spki; this.token = token; this.novo = novo; this.giro = giro; this.servidor = servidor; }
        Par em(String h) { return new Par(id, h, porta, fp, spki, token, novo, giro, servidor); }
        Par visto(String f, String k, int s) { return new Par(id, host, porta, f, k, token, novo, giro, s); }
        Par chaves(String t, String n, long g) { return new Par(id, host, porta, fp, spki, t, n, g, servidor); }
        public boolean valido(Predicate<String> casa) { return casa.test(host) && porta > 0 && fp.matches("[a-f0-9]{64}") && (spki.isEmpty() || spki.matches("[a-f0-9]{64}")) && TOKEN.test(token); }
    }
    static final Predicate<String> TOKEN = t -> t.matches("[A-Za-z0-9_-]{40,100}");
    /** Where the pairing is kept. `gravar` must be on disk when it returns. */
    public interface Cofre { Par ler() throws Exception; void gravar(Par p) throws Exception; }
    /** Lets Android choose the Wi-Fi even when its default network is another one. */
    public interface Porta { default URLConnection abrir(URL u) throws IOException { return u.openConnection(Proxy.NO_PROXY); } default Socket soquete() throws IOException { return new Socket(); } } // nosemgrep: unencrypted-socket -- só testa se a porta do PC responde; a conversa vai por TLS com a chave do PC conferida
    public static final class Resposta { public final int status; public final String corpo; Resposta(int s, String c) { status = s; corpo = c; } }
    public static final class Erro extends IOException {
        private static final long serialVersionUID = 1L; public final Enlace.Falha falha; /** The PC may have received it: repeating is only for what can be repeated. */ public final boolean enviado;
        Erro(Enlace.Falha f, boolean e, Throwable c) { super(f + (c == null ? "" : ": " + c.getClass().getSimpleName()), c); falha = f; enviado = e; }
    }

    /** Nothing was sent: the PC had already refused this pairing. */
    public static Erro parado(Enlace.Falha f) { return new Erro(f, false, null); }

    private static final int MAX = 262_144;
    private final Cofre cofre; private final Predicate<String> casa; private final int conecta;
    private volatile Porta porta = new Porta() {};
    /** @param casa which addresses may be the PC: private ones; only the tests choose others. */
    public EnlaceRede(Cofre c, Predicate<String> casa, int conectaMs) { cofre = c; this.casa = casa; conecta = conectaMs; }
    public void porta(Porta p) { porta = p == null ? new Porta() {} : p; }
    public Par par() { try { Par p = cofre.ler(); return p != null && p.valido(casa) ? p : null; } catch (Exception e) { return null; } }
    /** Writes only over the pairing it came from: an answer that arrives after "Desvincular" does not bring the PC back. */
    private Par trocar(Par antes, java.util.function.UnaryOperator<Par> f) {
        synchronized (GUARDA) { Par p = par(); if (p == null || !p.id.equals(antes.id)) return antes; Par n = f.apply(p); try { cofre.gravar(n); } catch (Exception e) { return p; } return n; }
    }
    /** Held by whoever writes the pairing, here or on the screen. */
    public static final Object GUARDA = new Object();

    private static final class Chave implements X509TrustManager {
        final Par par; volatile String spki = "", fp = ""; volatile boolean outra, data; Chave(Par p) { par = p; }
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        @Override public void checkClientTrusted(X509Certificate[] c, String a) throws CertificateException { throw new CertificateException("client not trusted"); }
        @Override public void checkServerTrusted(X509Certificate[] c, String a) throws CertificateException {
            if (c == null || c.length == 0) throw new CertificateException("no certificate");
            try {
                String f = hex(c[0].getEncoded()), k = hex(c[0].getPublicKey().getEncoded());
                // The key when it is known; until then, only the very certificate of the pairing.
                if (par.spki.isEmpty() ? !igual(f, par.fp) : !igual(k, par.spki)) { outra = true; throw new CertificateException("not the paired PC"); }
                try { c[0].checkValidity(); } catch (CertificateExpiredException | CertificateNotYetValidException e) { data = true; throw e; }
                fp = f; spki = k;
            } catch (CertificateException e) { throw e; } catch (Exception e) { throw new CertificateException("Certificate not paired", e); }
        }
    }
    private static boolean igual(String a, String b) { return MessageDigest.isEqual(a.getBytes(StandardCharsets.US_ASCII), b.getBytes(StandardCharsets.US_ASCII)); }
    private static String hex(byte[] d) throws Exception { StringBuilder s = new StringBuilder(); for (byte v : MessageDigest.getInstance("SHA-256").digest(d)) s.append(String.format(Locale.ROOT, "%02x", v & 255)); return s.toString(); }

    /** Android wraps the real reason one or two levels down, so the whole chain is read before deciding. */
    static Enlace.Falha falha(Throwable e) {
        StringBuilder b = new StringBuilder(); boolean demora = false, ligar = false; int n = 0;
        for (Throwable t = e; t != null && n++ < 8; t = t.getCause()) { b.append(t.getMessage()).append(t instanceof java.net.NoRouteToHostException ? " no route to host " : " | "); demora |= t instanceof java.net.SocketTimeoutException; ligar |= t instanceof java.net.ConnectException; }
        String m = b.toString().toLowerCase(Locale.ROOT);
        if (m.contains("network is unreachable") || m.contains("enetunreach")) return Enlace.Falha.SEM_REDE;
        if (m.contains("no route to host") || m.contains("ehostunreach")) return Enlace.Falha.SEM_ROTA;
        if (m.contains("econnrefused") || ligar && m.contains("refused")) return Enlace.Falha.RECUSOU;
        return demora || ligar ? Enlace.Falha.SEM_RESPOSTA : Enlace.Falha.CAIU;
    }

    /** One request to one address. Without a token it only proves who is there. */
    private Resposta um(Par p, String token, String caminho, String corpo, int espera, Chave[] viu) throws Erro {
        Chave c = new Chave(p); viu[0] = c; boolean enviado = false; HttpsURLConnection h = null;
        try {
            SoBase.exigir("computador");
            if (!casa.test(p.host)) throw new Erro(Enlace.Falha.SEM_ROTA, false, null);
            SSLContext tls = SSLContext.getInstance("TLS"); tls.init(null, new TrustManager[]{c}, null); // nosemgrep: weak-ssl-context -- "TLS" no Android negocia 1.2 ou 1.3; 1.0 e 1.1 já vêm desligados
            h = (HttpsURLConnection) porta.abrir(java.net.URI.create("https://" + p.host + ":" + p.porta + caminho).toURL());
            h.setSSLSocketFactory(tls.getSocketFactory()); // the check of the address in the certificate stays on
            h.setInstanceFollowRedirects(false); h.setUseCaches(false); h.setConnectTimeout(conecta); h.setReadTimeout(espera); h.setRequestProperty("Accept", "application/json");
            if (token != null) { h.setRequestProperty("Authorization", "Bearer " + token); h.setRequestProperty("X-Onira-Enlace", "2"); }
            if (corpo != null) {
                byte[] b = corpo.getBytes(StandardCharsets.UTF_8); h.setRequestMethod("POST"); h.setDoOutput(true); h.setRequestProperty("Content-Type", "application/json");
                h.setFixedLengthStreamingMode(b.length); // also keeps Java from quietly sending the same body again
                h.connect(); try (OutputStream o = h.getOutputStream()) { enviado = true; o.write(b); }
            } else h.connect();
            enviado = true; int s = h.getResponseCode(); if (s >= 300 && s < 400) throw new Erro(Enlace.Falha.CAIU, true, null);
            try (InputStream in = s >= 400 ? h.getErrorStream() : h.getInputStream()) { return new Resposta(s, in == null ? "" : ler(in)); }
        } catch (Erro e) { throw e; }
        catch (Exception e) {
            Enlace.Falha f = c.outra ? Enlace.Falha.OUTRA_CHAVE : c.data ? Enlace.Falha.DATA : !enviado && !c.fp.isEmpty() && (e instanceof SSLException || String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT).contains("hostname")) ? Enlace.Falha.OUTRO_ENDERECO : falha(e);
            throw new Erro(f, enviado, e);
        } finally { if (h != null) h.disconnect(); }
    }
    private static String ler(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int n; while ((n = in.read(b)) != -1) { if (o.size() + n > MAX) throw new IOException("too large"); o.write(b, 0, n); } return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Sends to the paired PC. Learns the key of the PC and the new certificate from a conversation that was already proven. */
    public Resposta enviar(String caminho, String corpo, int espera, boolean repete) throws Erro {
        Par p = par(); if (p == null) throw new Erro(Enlace.Falha.NAO_PAREADO, false, null);
        for (int vez = 0; ; vez++) try {
            Chave[] viu = new Chave[1]; Resposta r = um(p, p.token, caminho, corpo, espera, viu);
            if (r.status == 401 && !p.novo.isEmpty()) { // the PC already moved to the token whose arrival was not confirmed
                r = um(p, p.novo, caminho, corpo, espera, viu); if (r.status != 401) { Par q = p; p = trocar(p, x -> x.chaves(q.novo, "", System.currentTimeMillis())); }
            }
            if (r.status == 401) throw new Erro(r.corpo.contains("\"expirado\"") ? Enlace.Falha.EXPIRADO : Enlace.Falha.NAO_PAREADO, false, null);
            if (r.status == 429) throw new Erro(Enlace.Falha.ESPERE, false, null);
            Chave c = viu[0]; int s = caminho.equals("/ola") ? (r.status == 200 ? 2 : 1) : p.servidor;
            if (!c.fp.isEmpty() && (!c.fp.equals(p.fp) || !c.spki.equals(p.spki) || s != p.servidor)) p = trocar(p, x -> x.visto(c.fp, c.spki, s));
            return r;
        } catch (Erro e) {
            // Who was never reached did nothing; who may have acted only gets again what is safe to get twice.
            if (vez > 0 || !(e.falha == Enlace.Falha.CAIU || e.falha == Enlace.Falha.SEM_RESPOSTA && e.enviado && corpo != null) || e.enviado && !repete) throw e;
            try { Thread.sleep(600); } catch (InterruptedException i) { Thread.currentThread().interrupt(); throw e; }
        }
    }

    /** Finds the PC again among these addresses, a few at a time. Only the holder of the paired key counts, and nobody receives a token here.
     *  @return the new address, already kept, or null. */
    public String procurar(List<String> onde, int linhas, int toque) {
        Par p = par(); if (SoBase.fechado() || p == null || p.spki.isEmpty() || onde.isEmpty()) return null;
        AtomicInteger i = new AtomicInteger(); AtomicReference<String> achou = new AtomicReference<>(); ExecutorService ex = Executors.newFixedThreadPool(Math.max(1, linhas));
        for (int k = 0; k < linhas; k++) ex.execute(() -> {
            for (int n; achou.get() == null && !Thread.currentThread().isInterrupted() && (n = i.getAndIncrement()) < onde.size(); ) {
                String h = onde.get(n); if (!casa.test(h)) continue;
                try (Socket s = porta.soquete()) { s.connect(new InetSocketAddress(h, p.porta), toque); } catch (IOException e) { continue; }
                try { um(p.em(h), null, "/ola", null, 5000, new Chave[1]); achou.compareAndSet(null, h); } catch (Erro ignored) {}
            }
        });
        ex.shutdown(); try { if (!ex.awaitTermination(60, TimeUnit.SECONDS)) ex.shutdownNow(); } catch (InterruptedException e) { ex.shutdownNow(); Thread.currentThread().interrupt(); return null; }
        String h = achou.get(); if (h != null) trocar(p, x -> x.em(h)); return h;
    }

    /** Changes the token. The new one is on disk before it is used, and the old one is only dropped after the PC accepted the new: losing any answer leaves a token that works. */
    public boolean girar() throws Erro {
        Par p = par(); if (p == null || p.servidor < 2) return false;
        if (p.novo.isEmpty()) {
            Map<String,Object> m = Json.object(enviar("/token", "{\"op\":\"novo\"}", 12_000, true).corpo); String n = m == null ? "" : Json.str(m.get("token")); if (!TOKEN.test(n)) return false;
            p = trocar(p, x -> x.chaves(x.token, n, x.giro)); if (!p.novo.equals(n)) return false;
        }
        Resposta r = um(p, p.novo, "/ola", null, 12_000, new Chave[1]);
        if (r.status == 401) { trocar(p, x -> x.chaves(x.token, "", x.giro)); return false; }
        if (r.status != 200) return false; String n = p.novo; return trocar(p, x -> x.chaves(n, "", System.currentTimeMillis())).token.equals(n);
    }
    /** Tells the PC to stop accepting this tablet. Best effort: the tablet forgets either way. */
    public boolean revogar(Par p) {
        for (String t : new String[]{p.token, p.novo}) if (!t.isEmpty()) try { if (um(p, t, "/token", "{\"op\":\"revogar\"}", 8_000, new Chave[1]).status == 200) return true; } catch (Erro e) { return false; }
        return false;
    }
}
