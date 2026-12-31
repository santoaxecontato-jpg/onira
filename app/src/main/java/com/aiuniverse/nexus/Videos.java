package com.aiuniverse.nexus;

import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import com.aiuniverse.nexus.core.VideoLink;
import java.io.File;
import java.io.FileInputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.json.JSONObject;

/** What the built-in player may read: files the person chose, each behind an unguessable address of the page itself, and, only while a link is on screen, that one https server. */
final class Videos {
    static final class One { final File file; final String name, mime; One(File f, String n, String m) { file = f; name = n; mime = m; } }
    private static final Map<String,One> FILES = new LinkedHashMap<>();
    private static volatile String open = "";
    private Videos() {}

    private static synchronized String keep(File f, String name, String mime) {
        String id = UUID.randomUUID().toString(); FILES.put(id, new One(f, name, mime));
        while (FILES.size() > 40) FILES.remove(FILES.keySet().iterator().next());
        return id;
    }
    static synchronized One one(String id) { return FILES.get(id); }

    /** A file of the tablet, with the captions of the same name (.vtt) beside it when there are any. The page gets no path. */
    static JSONObject offer(File f, String name, String mime) throws Exception {
        String type = mime == null || mime.isEmpty() ? FileShare.mime(name) : mime, id = keep(f, name, type);
        JSONObject o = new JSONObject().put("id", id).put("name", name).put("url", "/video/" + id);
        int dot = f.getName().lastIndexOf('.');
        if (dot > 0) { File vtt = new File(f.getParentFile(), f.getName().substring(0, dot) + ".vtt"); if (vtt.isFile() && vtt.length() < 2_000_000) o.put("subs", "/video/" + keep(vtt, vtt.getName(), "text/vtt")); }
        return o;
    }
    /** An https link the person is opening: its server is readable until the player closes. Null when the address is not accepted. */
    static JSONObject link(String url) throws Exception {
        String h = VideoLink.host(url); if (h.isEmpty()) return null;
        open = h; String p = VideoLink.path(url), name = p.substring(p.lastIndexOf('/') + 1);
        return new JSONObject().put("name", name.isEmpty() ? h : name).put("url", url).put("link", true);
    }
    static void close() { open = ""; }
    static boolean allows(WebResourceRequest req) { String h = open; return !h.isEmpty() && "GET".equals(req.getMethod()) && h.equals(VideoLink.host(req.getUrl().toString())); }

    /** Answers /video/<id>. With a Range header the whole stream is handed over: the WebView itself skips to the start asked for. */
    static WebResourceResponse serve(WebResourceRequest req) {
        One o = one(req.getUrl().getLastPathSegment()); if (o == null) return null;
        try {
            long size = o.file.length(); Map<String,String> headers = new HashMap<>(), asked = req.getRequestHeaders(); String range = null;
            for (Map.Entry<String,String> e : asked.entrySet()) if ("range".equalsIgnoreCase(e.getKey())) range = e.getValue();
            headers.put("Accept-Ranges", "bytes"); headers.put("Cache-Control", "no-store"); headers.put("X-Content-Type-Options", "nosniff");
            if (range == null) return new WebResourceResponse(o.mime, null, 200, "OK", headers, new FileInputStream(o.file));
            long[] r = VideoLink.range(range, size); if (r == null) return null;
            headers.put("Content-Range", "bytes " + r[0] + "-" + r[1] + "/" + size);
            return new WebResourceResponse(o.mime, null, 206, "Partial Content", headers, new FileInputStream(o.file));
        } catch (Exception e) { return null; }
    }
}
