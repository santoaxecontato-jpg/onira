package com.aiuniverse.nexus.core.business.link;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** One way out to the internet for the connections, so tests can answer in its place. */
@SuppressWarnings("deprecation") public interface Net {
    final class Reply { public final int code; public final String text; public final long waitMs; public Reply(int c, String t, long w) { code = c; text = t; waitMs = w; } }
    /** @param form null to read; the only POSTs that exist renew or ask for a key, or put the question to the owner's script */
    Reply call(String url, Map<String,String> headers, String form) throws IOException;
    /** The text of a 403 given because the address of this internet is not in the list of the app. */
    String IP_BLOCKED = "ip-blocked";
    /** Encrypted store of the tablet, or the secrets of the robot. */
    interface Keys { String get(String name); void put(String name, String value); }
    interface Clock { long now(); void sleep(long ms) throws InterruptedException; }
    Clock REAL = new Clock() { public long now() { return System.currentTimeMillis(); } public void sleep(long ms) throws InterruptedException { Thread.sleep(ms); } };
    /** The person has to do something: reconnect, allow, fix the key. The text is ready to be shown. */
    final class Stop extends IOException { private static final long serialVersionUID = 1L; public Stop(String m) { super(m); } }

    /** Https to the known hosts only, with no redirects, so a key never reaches another address. */
    Net WEB = (url, headers, form) -> {
        com.aiuniverse.nexus.core.SoBase.exigir("internet");
        URL u = new URL(url); if (!u.getProtocol().equals("https") || u.getUserInfo() != null || !u.getHost().matches("(?:api|www)\\.bling\\.com\\.br|api\\.(?:nuvemshop\\.com\\.br|tiendanube\\.com)") && !script(u, form) && !pluggy(u, form)) throw new Stop("Endereço não permitido."); boolean google = u.getHost().startsWith("script."); HttpURLConnection c = (HttpURLConnection) u.openConnection();
        try { c.setInstanceFollowRedirects(false); c.setConnectTimeout(10_000); c.setReadTimeout(google ? 300_000 : 30_000); for (Map.Entry<String,String> h : headers.entrySet()) c.setRequestProperty(h.getKey(), h.getValue()); if (form != null) { byte[] b = form.getBytes(StandardCharsets.UTF_8); c.setRequestMethod("POST"); c.setDoOutput(true); if (!headers.containsKey("Content-Type")) c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); c.setFixedLengthStreamingMode(b.length); try (OutputStream o = c.getOutputStream()) { o.write(b); } }
            int code = c.getResponseCode(); long wait = 0; for (String h : new String[]{"Retry-After", "x-rate-limit-reset"}) { String v = c.getHeaderField(h); if (v != null && v.matches("\\d{1,9}")) { wait = Long.parseLong(v) * (h.equals("Retry-After") ? 1000 : 1); break; } } ByteArrayOutputStream o = new ByteArrayOutputStream(); try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) { byte[] b = new byte[16384]; int n; while (in != null && (n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 12_000_000) throw new IOException("resposta grande demais"); } } if (google && code == 302) return new Reply(code, String.valueOf(c.getHeaderField("Location")), 0); return new Reply(code, code == 403 && "blocked".equalsIgnoreCase(c.getHeaderField("X-Ip-Allowlist")) ? IP_BLOCKED : new String(o.toByteArray(), StandardCharsets.UTF_8), wait); } finally { c.disconnect(); } };

    /** The two addresses of the owner's Apps Script connector: the question goes to /exec, the answer is read from googleusercontent. */
    static boolean script(URL u, String form) { if (u.getPort() != -1) return false; if (u.getHost().equals("script.google.com")) return form != null && u.getQuery() == null && u.getPath().matches("/macros/s/[A-Za-z0-9_-]+/exec"); return u.getHost().equals("script.googleusercontent.com") && form == null; }
    /** Open Finance, read only by construction: the login and three kinds of reading. Payments, changes and deletions of Pluggy are not reachable from here. */
    static boolean pluggy(URL u, String form) { if (!u.getHost().equals("api.pluggy.ai") || u.getPort() != -1) return false; String p = u.getPath(); return form != null ? p.equals("/auth") && u.getQuery() == null : p.equals("/accounts") || p.equals("/v2/transactions") || p.matches("/items/[0-9a-fA-F-]{36}"); }
    /** A public page, with no key, cookie or personal data: only to find the number of a store from its address. Public names only. */
    static String publicPage(String host) throws IOException {
        com.aiuniverse.nexus.core.SoBase.exigir("internet");
        String at = "https://" + host + "/";
        for (int hop = 0; hop < 4; hop++) { URL u = new URL(at); String h = u.getHost().toLowerCase(java.util.Locale.ROOT); if (!u.getProtocol().equals("https") || u.getUserInfo() != null || u.getPort() != -1 || !h.matches("(?:[a-z0-9-]+\\.)+[a-z]{2,}") || h.matches(".*\\.(?:local|lan|internal|localhost|home)$")) throw new Stop("Endereço não permitido.");
            for (java.net.InetAddress a : java.net.InetAddress.getAllByName(h)) if (a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress() || a.isAnyLocalAddress() || a.isMulticastAddress() || (a.getAddress().length == 16 && (a.getAddress()[0] & 0xfe) == 0xfc)) throw new Stop("Endereço não permitido.");
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            try { c.setInstanceFollowRedirects(false); c.setConnectTimeout(10_000); c.setReadTimeout(15_000); c.setRequestProperty("User-Agent", "ONIRA"); int code = c.getResponseCode(); if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) { at = new URL(u, c.getHeaderField("Location")).toString(); continue; } if (code != 200) return ""; ByteArrayOutputStream o = new ByteArrayOutputStream(); try (InputStream in = c.getInputStream()) { byte[] b = new byte[16384]; int n; while (o.size() < 2_000_000 && (n = in.read(b)) > 0) o.write(b, 0, n); } return new String(o.toByteArray(), StandardCharsets.UTF_8); } finally { c.disconnect(); } }
        return ""; }
}
