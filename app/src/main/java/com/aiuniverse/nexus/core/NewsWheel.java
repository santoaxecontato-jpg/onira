package com.aiuniverse.nexus.core;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** News and videos of the glass cards: reads RSS and Atom, chooses what goes on the wheel and writes what ONI says. No network here. */
public final class NewsWheel {
    private NewsWheel() {}
    public static final int CARDS = 12, MAX = 3300;
    private static final long HOUR = 3_600_000L;

    /** One feed. Broken entries are skipped; an unreadable file gives an empty list. */
    public static List<Map<String,Object>> parse(byte[] xml, String source) {
        List<Map<String,Object>> out = new ArrayList<>();
        if (xml == null || new String(xml, 0, Math.min(xml.length, 4000), StandardCharsets.ISO_8859_1).toUpperCase(Locale.ROOT).contains("<!ENTITY")) return out;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance(); f.setExpandEntityReferences(false); javax.xml.parsers.DocumentBuilder b = f.newDocumentBuilder(); // nosemgrep: documentbuilderfactory-disallow-doctype-decl-missing -- arquivo com <!ENTITY é recusado antes e nada de fora é aberto; o Android não aceita a opção que a regra pede
            b.setErrorHandler(null); b.setEntityResolver((p, s) -> new org.xml.sax.InputSource(new java.io.StringReader(""))); // nothing outside the file is ever opened
            List<Element> items = new ArrayList<>(); collect(b.parse(new ByteArrayInputStream(xml)).getDocumentElement(), items, 0);
            for (Element e : items) { Map<String,Object> x = item(e, source); if (x != null) out.add(x); if (out.size() >= 40) break; }
        } catch (Exception e) { return new ArrayList<>(); }
        return out;
    }
    private static void collect(Element e, List<Element> out, int depth) { for (Element k : kids(e)) { String n = name(k); if (n.equals("item") || n.equals("entry")) out.add(k); else if (depth < 2) collect(k, out, depth + 1); } }
    private static List<Element> kids(Element e) { List<Element> l = new ArrayList<>(); for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element) l.add((Element) n); return l; }
    private static String name(Element e) { String n = e.getTagName().toLowerCase(Locale.ROOT); return n.substring(n.indexOf(':') + 1); }
    private static Map<String,Object> item(Element e, String source) {
        String title = "", link = "", text = "", html = "", image = "", video = "", by = ""; long at = 0;
        for (Element k : kids(e)) {
            String full = k.getTagName().toLowerCase(Locale.ROOT), t = k.getTextContent().trim();
            switch (full) {
                case "title": title = plain(t); break;
                case "link": if (!k.getAttribute("href").isEmpty()) { if (link.isEmpty() || k.getAttribute("rel").equals("alternate")) link = k.getAttribute("href"); } else link = t; break;
                case "description": case "summary": text = plain(t); if (html.isEmpty()) html = t; break;
                case "content:encoded": case "content": html = t; if (text.isEmpty()) text = plain(t); break;
                case "pubdate": case "published": case "dc:date": at = when(t); break;
                case "updated": if (at == 0) at = when(t); break;
                case "yt:videoid": video = t; break;
                case "author": for (Element a : kids(k)) if (name(a).equals("name")) by = a.getTextContent().trim(); break;
                case "imagem-destaque": if (image.isEmpty()) image = t; break;
                case "enclosure": if (image.isEmpty() && k.getAttribute("type").startsWith("image")) image = k.getAttribute("url"); break;
                case "media:content": case "media:thumbnail": case "media:group": if (image.isEmpty()) image = media(k); break;
                default: break;
            }
        }
        if (image.isEmpty()) { Matcher m = Pattern.compile("<img[^>]+src=[\"']([^\"']+)").matcher(html); if (m.find()) image = m.group(1).replace("&amp;", "&"); }
        boolean yt = video.matches("[\\w-]{11}"); if (yt) { link = "https://www.youtube.com/watch?v=" + video; if (image.isEmpty()) image = "https://i.ytimg.com/vi/" + video + "/mqdefault.jpg"; }
        link = https(link); if (title.isEmpty() || link.isEmpty()) return null;
        Map<String,Object> x = new LinkedHashMap<>(); x.put("id", (yt ? "v:" + video : "n:" + Integer.toHexString(link.hashCode()))); x.put("kind", yt ? "video" : "news"); x.put("title", cut(title, 160)); x.put("source", yt && !by.isEmpty() ? by : source); x.put("text", yt ? "" : cut(repeat(title, text), 420)); x.put("url", link); x.put("image", https(image)); x.put("at", at); return x;
    }
    private static String media(Element k) { String u = k.getAttribute("url"); if (!u.isEmpty() && (name(k).equals("thumbnail") || k.getAttribute("medium").equals("image") || k.getAttribute("type").startsWith("image") || u.matches("(?i).*\\.(?:jpe?g|png|webp)(?:\\?.*)?"))) return u; for (Element c : kids(k)) { String v = media(c); if (!v.isEmpty()) return v; } return ""; }
    private static String https(String u) { u = u.trim(); if (u.startsWith("http://")) u = "https://" + u.substring(7); return u.matches("https://[^\\s\"'<>]{4,1500}") ? u : ""; }
    /** Several papers open the summary with the headline itself. */
    private static String repeat(String title, String text) { return text.startsWith(title) ? text.substring(title.length()).replaceFirst("^[\\s.:–-]+", "") : text; }
    static String plain(String s) {
        s = s.replaceAll("(?s)<(script|style)[^>]*>.*?</\\1>", " ").replaceAll("(?i)<br ?/?>|</p>", " ").replaceAll("<[^>]+>", " ");
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]{1,6});").matcher(s); StringBuffer b = new StringBuffer(); while (m.find()) { int c = 32; try { c = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16); } catch (NumberFormatException ignored) {} m.appendReplacement(b, Matcher.quoteReplacement(Character.isValidCodePoint(c) ? new String(Character.toChars(c)) : " ")); } m.appendTail(b);
        return b.toString().replace("&nbsp;", " ").replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replaceAll("[\\s\\u00a0]+", " ").trim();
    }
    private static String cut(String s, int n) { if (s.length() <= n) return s; int w = s.lastIndexOf(' ', n - 1); return s.substring(0, w > n / 2 ? w : n - 1).replaceAll("[,;:.]$", "") + "…"; }
    static long when(String s) {
        for (String f : new String[]{"yyyy-MM-dd'T'HH:mm:ssXXX", "EEE, d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm:ss zzz", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "d MMM yyyy HH:mm:ss Z"}) try { SimpleDateFormat d = new SimpleDateFormat(f, Locale.US); d.setLenient(false); return d.parse(s.trim()).getTime(); } catch (java.text.ParseException ignored) {} // the next format
        return 0;
    }

    /** Finds the channel's own feed address inside its page. */
    public static String channelFeed(String page) {
        Matcher m = Pattern.compile("feeds/videos\\.xml\\?channel_id=(UC[\\w-]{22})").matcher(page); if (m.find()) return m.group(1);
        m = Pattern.compile("\"(?:externalId|browseId)\":\"(UC[\\w-]{22})\"").matcher(page); return m.find() ? m.group(1) : "";
    }
    /** What the person typed, as a channel page: a name, @name or link. Empty when it is not a YouTube channel. */
    public static String channelPage(String typed) {
        String t = typed == null ? "" : typed.trim().replaceFirst("^(?:https?://)?(?:www\\.|m\\.)?youtube\\.com/", "").replaceAll("[?#].*$", "").replaceAll("/(?:videos|featured|shorts|streams)?/?$", "");
        if (t.matches("channel/UC[\\w-]{22}")) return "https://www.youtube.com/" + t; if (t.matches("UC[\\w-]{22}")) return "https://www.youtube.com/channel/" + t;
        t = t.replaceFirst("^@", "").replace(" ", ""); return t.matches("[\\p{L}\\p{N}._-]{2,40}") ? "https://www.youtube.com/@" + t : "";
    }

    /** The wheel: today's news from every source in turns, with the videos in between. */
    public static List<Map<String,Object>> mix(List<List<Map<String,Object>>> news, List<Map<String,Object>> videos, long now) {
        List<Map<String,Object>> n = new ArrayList<>(), v = new ArrayList<>(), out = new ArrayList<>();
        for (int day = 24; day <= 72 && n.size() < 4; day *= 3) { n.clear(); for (int i = 0; i < 40; i++) for (List<Map<String,Object>> l : news) if (i < l.size()) { Map<String,Object> x = l.get(i); long age = now - at(x); if (age < -2 * HOUR || age > day * HOUR) continue; boolean twin = false; for (Map<String,Object> y : n) if (same(x, y)) { twin = true; break; } if (!twin) n.add(x); } }
        List<Map<String,Object>> sorted = new ArrayList<>(videos); sorted.sort((a, b) -> Long.compare(at(b), at(a)));
        for (Map<String,Object> x : sorted) { int same = 0; boolean twin = false; for (Map<String,Object> y : v) { if (y.get("source").equals(x.get("source"))) same++; if (y.get("id").equals(x.get("id"))) twin = true; } if (same < 2 && !twin && now - at(x) < 21 * 24 * HOUR) v.add(x); }
        int i = 0, k = 0; while (out.size() < CARDS && (i < n.size() || k < v.size())) { if (i < n.size()) out.add(n.get(i++)); if (k < v.size() && out.size() < CARDS) out.add(v.get(k++)); }
        return out;
    }
    private static long at(Map<String,Object> x) { return x.get("at") instanceof Number ? ((Number) x.get("at")).longValue() : 0; }
    private static boolean same(Map<String,Object> x, Map<String,Object> y) { if (x.get("url").equals(y.get("url"))) return true; Set<String> a = words(Json.str(x.get("title"))), b = words(Json.str(y.get("title"))); int k = 0; for (String w : a) if (b.contains(w)) k++; int small = Math.min(a.size(), b.size()); return small > 2 && k >= 3 && k * 10 >= small * 6; }
    private static Set<String> words(String s) { Set<String> o = new HashSet<>(Arrays.asList(Text.fold(s).replaceAll("[^a-z0-9 ]", " ").trim().split("\\s+"))); o.removeIf(w -> w.length() < 4); return o; }

    /** @param kind "news", "video" or empty for both */
    public static String speak(List<Object> items, String kind, long now) {
        List<Map<String,Object>> n = new ArrayList<>(), v = new ArrayList<>(); for (Object o : items) { Map<String,Object> x = Json.map(o); (Json.str(x.get("kind")).equals("video") ? v : n).add(x); }
        StringBuilder b = new StringBuilder();
        if (!kind.equals("video")) {
            if (n.isEmpty()) b.append("Ainda não tenho notícias de hoje. Confira a internet e peça de novo. ");
            else { b.append("Notícias do dia. "); int i = 0, most = kind.isEmpty() ? 4 : 7; for (Map<String,Object> x : n) { String s = Json.str(x.get("source")) + ": " + end(Json.str(x.get("title"))) + Briefing.clip(Json.str(x.get("text")).replace("…", "."), 230) + " "; if (i >= most || b.length() + s.length() > MAX - (kind.isEmpty() ? 1300 : 100)) break; b.append(s); i++; } }
        }
        if (!kind.equals("news")) {
            if (v.isEmpty()) b.append("Ainda não tenho sugestões de vídeo. Em Ajustes, Vitrine, escolha os canais do YouTube que você quer acompanhar. ");
            else { b.append(v.size() == 1 ? "Uma sugestão de vídeo. " : "Sugestões de vídeo. "); int i = 0; for (Map<String,Object> x : v) { String s = "Do canal " + Json.str(x.get("source")) + ", " + ago(now - at(x)) + ": " + end(Json.str(x.get("title"))); if (i++ >= 6 || b.length() + s.length() > MAX) break; b.append(s); } }
        }
        return b.toString().replaceAll("https?://\\S+|[*_#|•]+", " ").replaceAll("\\s+", " ").trim();
    }
    private static String end(String s) { return s.matches("(?s).*[.!?…]") ? s + " " : s + ". "; }
    private static String ago(long ms) { long h = ms / HOUR; return h < 1 ? "agora há pouco" : h < 24 ? (h == 1 ? "há uma hora" : "há " + h + " horas") : h < 48 ? "ontem" : "há " + h / 24 + " dias"; }
}
