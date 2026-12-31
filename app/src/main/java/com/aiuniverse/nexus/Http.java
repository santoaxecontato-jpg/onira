package com.aiuniverse.nexus;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Small HTTPS helper. Credentials are never forwarded to a redirect target. */
final class Http {
    static final class Response {
        final int code; final byte[] body; final String type, retryAfter, url; String requestId, location;
        Response(int c, byte[] b, String t, String r, String u) { code = c; body = b; type = t == null ? "" : t; retryAfter = r; url = u; }
        String text() { return new String(body, StandardCharsets.UTF_8); }
    }
    private Http() {}

    static Response request(String url, Map<String,String> headers, String json, int readMs, int limit) throws Exception {
        return request(json == null ? "GET" : "POST", url, headers, json, readMs, limit);
    }
    /** Só GET, POST e PUT (gravar arquivo no GitHub), pela mesma conexão https. */
    static Response request(String method, String url, Map<String,String> headers, String json, int readMs, int limit) throws Exception {
        if (!method.matches("GET|POST|PUT")) throw new IllegalArgumentException("método não permitido");
        HttpURLConnection c = open(url);
        try {
            c.setConnectTimeout(8000); c.setReadTimeout(readMs);
            if (headers != null) for (Map.Entry<String,String> h : headers.entrySet()) c.setRequestProperty(h.getKey(), h.getValue());
            if (json != null) {
                byte[] b = json.getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod(method); c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json");
                c.setFixedLengthStreamingMode(b.length);
                try (OutputStream o = c.getOutputStream()) { o.write(b); }
            }
            int code = c.getResponseCode();
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
                byte[] body = in == null ? new byte[0] : BridgeClient.readLimited(in, limit);
                Response r = new Response(code, body, c.getContentType(), c.getHeaderField("Retry-After"), url); r.requestId = c.getHeaderField("NVCF-REQID"); r.location = c.getHeaderField("Location"); return r;
            }
        } catch (Exception e) { c.disconnect(); throw e; } // a finished answer keeps the connection ready for the next one
    }
    interface Lines { void line(String s) throws Exception; }
    /** Server-sent events. The first byte has its own deadline; the open connection is handed over so a stop can cut it. */
    static Response stream(String url, Map<String,String> headers, String json, int firstMs, int idleMs, java.util.function.Consumer<HttpURLConnection> live, Lines out) throws Exception {
        HttpURLConnection c = open(url); live.accept(c); boolean clean = false;
        try {
            c.setConnectTimeout(6000); c.setReadTimeout(firstMs);
            for (Map.Entry<String,String> h : headers.entrySet()) c.setRequestProperty(h.getKey(), h.getValue());
            c.setRequestProperty("Accept", "text/event-stream"); byte[] b = json.getBytes(StandardCharsets.UTF_8);
            c.setRequestMethod("POST"); c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json"); c.setFixedLengthStreamingMode(b.length);
            try (OutputStream o = c.getOutputStream()) { o.write(b); }
            int code = c.getResponseCode();
            if (code != 200) { try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) { return new Response(code, in == null ? new byte[0] : BridgeClient.readLimited(in, 200_000), c.getContentType(), c.getHeaderField("Retry-After"), url); } }
            if (c.getContentType() == null || !c.getContentType().contains("event-stream")) { try (InputStream in = c.getInputStream()) { return new Response(200, BridgeClient.readLimited(in, 2_000_000), c.getContentType(), null, url); } }
            c.setReadTimeout(idleMs);
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String s; long total = 0; while ((s = r.readLine()) != null) { total += s.length(); if (total > 6_000_000) throw new java.io.IOException("resposta grande demais"); if (s.startsWith("data:")) out.line(s.substring(5).trim()); } }
            clean = true; return null;
        } finally { live.accept(null); if (!clean) c.disconnect(); } // a finished connection stays open for the next question
    }
    /** Public web pages only: each hop is checked so a page cannot reach devices on the home network. */
    static Response page(String url, int limit) throws Exception {
        com.aiuniverse.nexus.core.SoBase.exigir("internet"); // antes até de procurar o nome na rede
        for (int hop = 0; hop < 6; hop++) {
            URL at = new URL(url); if (at.getPort() != -1 && at.getPort() != 443) throw new SecurityException("Porta não permitida"); publicHost(at.getHost());
            HttpURLConnection c = open(url);
            try {
                c.setConnectTimeout(8000); c.setReadTimeout(15000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Tablet) NEXUS/12 (assistente pessoal)");
                c.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.6");
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String to = c.getHeaderField("Location");
                    if (to == null) throw new IllegalStateException("Redirecionamento inválido");
                    url = new URL(new URL(url), to).toString(); continue;
                }
                if (code >= 400) return new Response(code, new byte[0], c.getContentType(), null, url);
                try (InputStream in = c.getInputStream()) { return new Response(code, head(in, limit), c.getContentType(), null, url); }
            } finally { c.disconnect(); }
        }
        throw new IllegalStateException("Redirecionamentos demais");
    }
    static HttpURLConnection open(String url) throws Exception {
        com.aiuniverse.nexus.core.SoBase.exigir("internet"); // modo só base: o caminho de saída para a internet fica fechado
        URL u = new URL(url);
        if (!"https".equalsIgnoreCase(u.getProtocol()) || u.getUserInfo() != null) throw new IllegalArgumentException("Só endereços https são aceitos");
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setInstanceFollowRedirects(false);
        return c;
    }
    private static void publicHost(String host) throws Exception {
        for (InetAddress a : InetAddress.getAllByName(host)) if (!com.aiuniverse.nexus.core.Rede.open(a.getAddress())) throw new SecurityException("Endereço de rede interna não permitido");
    }
    private static byte[] head(InputStream in, int limit) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
        while (out.size() < limit && (n = in.read(b, 0, Math.min(b.length, limit - out.size()))) != -1) out.write(b, 0, n);
        return out.toByteArray();
    }
}
