package com.aiuniverse.nexus.core.business.link;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Receives the return of the authorization page inside the tablet itself. Only this device can reach it, and only one answer with the right secret is accepted. */
public final class Login implements AutoCloseable {
    public static final int PORT = 53682; public static final String RETURN = "http://127.0.0.1:" + PORT + "/onira"; private final ServerSocket door; public final String state;
    public Login() throws IOException { door = new ServerSocket(PORT, 2, InetAddress.getByName("127.0.0.1")); byte[] b = new byte[24]; new java.security.SecureRandom().nextBytes(b); StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); state = s.toString(); } // nosemgrep: unencrypted-socket -- só 127.0.0.1, dentro do próprio tablet, com segredo de uso único
    private static String part(String url, String k) { Matcher m = Pattern.compile("[?&]" + k + "=([^&\\s#]+)").matcher(url); return m.find() ? m.group(1) : ""; }
    /** Code of this address, "" when it is not ours. Also used when the person pastes the address by hand. */
    public String code(String url) { return part(url, "state").equals(state) && part(url, "code").matches("[A-Za-z0-9._~-]{8,400}") ? part(url, "code") : ""; }
    /** Waits up to this long. "" when the person gave up. */
    public String await(int ms) throws IOException { long end = System.nanoTime() + ms * 1_000_000L; for (;;) { long left = (end - System.nanoTime()) / 1_000_000L; if (left <= 0) return ""; door.setSoTimeout((int) left); try (Socket s = door.accept()) { s.setSoTimeout(3000); String l = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8)).readLine(), c = l == null || l.length() > 4000 || !l.startsWith("GET /onira?") ? "" : code(l); String page = "<!doctype html><meta charset=utf-8><meta name=viewport content=\"width=device-width\"><body style=\"font:20px system-ui;padding:40px;background:#0B1018;color:#F4F5F2\"><p>" + (c.isEmpty() ? "Esta página não vale. Volte à ONIRA e tente de novo." : "Pronto. Pode voltar para a ONIRA."); byte[] b = page.getBytes(StandardCharsets.UTF_8); s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nConnection: close\r\nContent-Length: " + b.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII)); s.getOutputStream().write(b); s.getOutputStream().flush(); if (!c.isEmpty()) return c; } catch (SocketTimeoutException e) { if (System.nanoTime() >= end) return ""; } catch (java.net.SocketException e) { if (door.isClosed()) return ""; } } }
    @Override public void close() throws IOException { door.close(); }
}
