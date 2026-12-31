package com.aiuniverse.nexus.core;

import java.net.URI;
import java.util.Locale;

/** Which names the built-in player takes, and which addresses of the internet it may read. No Android here, so it is tested on any computer. */
public final class VideoLink {
    private VideoLink() {}
    /** Video files and streams. The page says which of these it really plays; the others get a clear message and "open in another app". */
    public static boolean video(String name) { return name != null && name.toLowerCase(Locale.ROOT).matches("(?s).*\\.(mp4|m4v|webm|3gp|ogv|mov|mkv|m3u8|mpd|avi|wmv|flv|mpg|mpeg|rmvb)"); }
    /** The host of an https address the player accepts, or "" when it does not: no user name, no other port, no bare number, no name of the home network. */
    public static String host(String url) {
        if (url == null || url.length() > 2048) return "";
        try {
            URI u = new URI(url);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getRawUserInfo() != null || u.getPort() != -1 && u.getPort() != 443 || u.getHost() == null) return "";
            String h = u.getHost().toLowerCase(Locale.ROOT);
            if (!h.matches("[a-z0-9-]+(\\.[a-z0-9-]+)*\\.[a-z][a-z0-9-]+") || h.matches(".*\\.(local|localhost|internal|lan|home|arpa)")) return "";
            return h;
        } catch (Exception e) { return ""; }
    }
    public static String path(String url) { try { String p = new URI(url).getPath(); return p == null ? "" : p; } catch (Exception e) { return ""; } }
    /** The start and end (inclusive) asked by a "Range" header over a file of this size; null when it cannot be served. */
    public static long[] range(String header, long size) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^bytes=(\\d{0,18})-(\\d{0,18})$").matcher(header.trim());
        if (!m.matches() || m.group(1).isEmpty() && m.group(2).isEmpty()) return null;
        long a, b;
        if (m.group(1).isEmpty()) { a = Math.max(0, size - Long.parseLong(m.group(2))); b = size - 1; }
        else { a = Long.parseLong(m.group(1)); b = m.group(2).isEmpty() ? size - 1 : Math.min(size - 1, Long.parseLong(m.group(2))); }
        return a > b || a >= size ? null : new long[]{a, b};
    }
}
