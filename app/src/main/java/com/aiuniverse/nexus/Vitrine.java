package com.aiuniverse.nexus;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Base64;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.NewsWheel;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Content of the glass cards. News come from the public feeds of the papers; videos, from the YouTube channels the person chose.
 *  What YouTube and Google themselves recommend by notification joins in, only in memory. Nothing here needs a key, an account or an AI. */
final class Vitrine {
    private Vitrine() {}
    private static final String[][] NEWS = {{"G1", "https://g1.globo.com/rss/g1/"}, {"BBC News Brasil", "https://feeds.bbci.co.uk/portuguese/rss.xml"}, {"G1 Economia", "https://g1.globo.com/rss/g1/economia/"}, {"Agência Brasil", "https://agenciabrasil.ebc.com.br/feed/ultimasnoticias/feed.xml"}};
    private static final long STALE = 30 * 60_000L, RETRY = 3 * 60_000L;
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(), NET = Executors.newFixedThreadPool(3);
    private static volatile long tried;
    /** Recommendations that arrived as notifications of YouTube and Google. */
    private static final Map<String,Map<String,Object>> HINTS = new LinkedHashMap<>();

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("onira_vitrine", Context.MODE_PRIVATE); }
    static JSONArray channels(Context c) { try { return new JSONArray(prefs(c).getString("channels", "[]")); } catch (Exception e) { return new JSONArray(); } }

    static boolean hints(String pkg) { return pkg.matches("com\\.google\\.android\\.(?:youtube|googlequicksearchbox|apps\\.magazines)"); }
    static void hint(JSONObject o) {
        boolean video = o.optString("package").endsWith(".youtube"); String title = o.optString("title"), text = o.optString("text");
        String head = text.length() > title.length() ? text : title; if (o.optBoolean("media") || o.optBoolean("secret") || !o.optBoolean("open") || head.length() < 24) return; // a short line is a reminder, not a recommendation
        Map<String,Object> x = new LinkedHashMap<>(); x.put("id", "h:" + o.optString("key")); x.put("kind", video ? "video" : "news"); x.put("title", head); x.put("source", video ? "YouTube" : "Google"); x.put("text", head.equals(title) ? text : title); x.put("url", ""); x.put("image", ""); x.put("key", o.optString("key")); x.put("package", o.optString("package")); x.put("at", o.optLong("at"));
        synchronized (HINTS) { HINTS.remove(o.optString("key")); HINTS.put(o.optString("key"), x); while (HINTS.size() > 6) HINTS.remove(HINTS.keySet().iterator().next()); }
    }
    static void forget(String key) { synchronized (HINTS) { HINTS.remove(key); } }

    /** What is stored, with the pictures already small. */
    private static List<Object> stored(Context c) {
        List<Object> l = new ArrayList<>(); synchronized (HINTS) { List<Map<String,Object>> h = new ArrayList<>(HINTS.values()); java.util.Collections.reverse(h); l.addAll(h.subList(0, Math.min(3, h.size()))); }
        l.addAll(Json.list(Json.object("{\"items\":" + prefs(c).getString("items", "[]") + "}").get("items"))); return l.size() > NewsWheel.CARDS + 3 ? new ArrayList<>(l.subList(0, NewsWheel.CARDS + 3)) : l;
    }
    private static JSONObject pack(Context c) throws Exception {
        JSONArray a = new JSONArray(); for (Object o : stored(c)) { Map<String,Object> x = Json.map(o); JSONObject j = new JSONObject(); for (Map.Entry<String,Object> e : x.entrySet()) if (!e.getKey().equals("image")) j.put(e.getKey(), e.getValue()); File f = file(c, Json.str(x.get("image"))); if (f != null && f.exists()) { String[] p = new String(Files.readAllBytes(f.toPath()), "UTF-8").split("\n", 2); if (p.length == 2) j.put("tint", p[0]).put("image", p[1]); } a.put(j); }
        return new JSONObject().put("items", a).put("channels", channels(c)).put("updated", prefs(c).getLong("at", 0));
    }
    /** Shows at once what is stored and, if it is old, fetches and shows again. */
    static void get(Context c, boolean force, Consumer<JSONObject> out) {
        WORK.execute(() -> { try { out.accept(pack(c)); if (stale(c) || force) { refresh(c); out.accept(pack(c)); } } catch (Exception e) { ErrLog.add("vitrine", e); } });
    }
    private static boolean stale(Context c) { long now = System.currentTimeMillis(); return now - prefs(c).getLong("at", 0) > STALE && now - tried > RETRY; }

    private static void refresh(Context c) throws Exception {
        tried = System.currentTimeMillis(); List<Future<List<Map<String,Object>>>> n = new ArrayList<>(), v = new ArrayList<>();
        for (String[] s : NEWS) n.add(NET.submit(() -> feed(s[1], s[0]))); JSONArray ch = channels(c);
        for (int i = 0; i < ch.length(); i++) { JSONObject k = ch.getJSONObject(i); v.add(NET.submit(() -> feed("https://www.youtube.com/feeds/videos.xml?channel_id=" + k.optString("id"), k.optString("name")))); }
        List<List<Map<String,Object>>> news = new ArrayList<>(); List<Map<String,Object>> videos = new ArrayList<>(); for (Future<List<Map<String,Object>>> f : n) news.add(done(f)); for (Future<List<Map<String,Object>>> f : v) videos.addAll(done(f));
        // A source that failed keeps what it had: an unstable feed never empties the wheel.
        java.util.Set<String> came = new java.util.HashSet<>(); for (List<Map<String,Object>> l : news) if (!l.isEmpty()) came.add(Json.str(l.get(0).get("source"))); for (Map<String,Object> x : videos) came.add(Json.str(x.get("source")));
        for (Object o : stored(c)) { Map<String,Object> x = Json.map(o); String s = Json.str(x.get("source")); if (Json.str(x.get("id")).startsWith("h:") || came.contains(s)) continue; if ("video".equals(x.get("kind"))) { if (follows(ch, s)) videos.add(x); } else for (int i = 0; i < NEWS.length; i++) if (NEWS[i][0].equals(s)) news.get(i).add(x); }
        List<Map<String,Object>> mix = NewsWheel.mix(news, videos, System.currentTimeMillis()); if (mix.isEmpty()) { ErrLog.add("vitrine", "nenhuma das " + (NEWS.length + ch.length()) + " fontes entregou notícias novas"); return; }
        List<Future<?>> pics = new ArrayList<>(); java.util.Set<String> keep = new java.util.HashSet<>(); for (Map<String,Object> x : mix) { String u = Json.str(x.get("image")); File f = file(c, u); if (f == null) continue; keep.add(f.getName()); if (!f.exists()) pics.add(NET.submit(() -> picture(u, f))); }
        for (Future<?> f : pics) try { f.get(20, TimeUnit.SECONDS); } catch (Exception ignored) { f.cancel(true); } // the card is shown without the picture
        JSONArray a = new JSONArray(); for (Map<String,Object> x : mix) a.put(new JSONObject(x)); prefs(c).edit().putString("items", a.toString()).putLong("at", System.currentTimeMillis()).apply();
        File[] old = dir(c).listFiles(); if (old != null) for (File f : old) if (!keep.contains(f.getName())) f.delete();
    }
    private static boolean follows(JSONArray ch, String name) { for (int i = 0; i < ch.length(); i++) if (name.equals(ch.optJSONObject(i).optString("name"))) return true; return false; }
    private static List<Map<String,Object>> done(Future<List<Map<String,Object>>> f) { try { return f.get(25, TimeUnit.SECONDS); } catch (Exception e) { f.cancel(true); return new ArrayList<>(); } }
    private static List<Map<String,Object>> feed(String url, String source) throws Exception { Http.Response r = Http.page(url, 2_500_000); return r.code == 200 ? NewsWheel.parse(r.body, source) : new ArrayList<>(); }

    private static File dir(Context c) { File d = new File(c.getCacheDir(), "vitrine"); d.mkdirs(); return d; }
    private static File file(Context c, String url) { return url.isEmpty() ? null : new File(dir(c), Integer.toHexString(url.hashCode()) + "-" + url.length()); }
    /** 352x198 is what the card shows: a full photograph would only waste memory. The first line is the mean colour, used on the glass edge. */
    private static void picture(String url, File to) {
        try {
            byte[] b = Http.page(url, 3_000_000).body; BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(b, 0, b.length, o); if (o.outWidth < 80 || o.outHeight < 60) return;
            o.inSampleSize = 1; while (o.outWidth / (o.inSampleSize * 2) >= 352 && o.outHeight / (o.inSampleSize * 2) >= 198) o.inSampleSize *= 2; o.inJustDecodeBounds = false; Bitmap s = BitmapFactory.decodeByteArray(b, 0, b.length, o); if (s == null) return;
            int w = s.getWidth(), h = s.getHeight(), cw = Math.min(w, h * 16 / 9), chh = Math.min(h, w * 9 / 16), x = (w - cw) / 2, y = (h - chh) / 3; Bitmap d = Bitmap.createBitmap(352, 198, Bitmap.Config.ARGB_8888); new Canvas(d).drawBitmap(s, new Rect(x, y, x + cw, y + chh), new Rect(0, 0, 352, 198), new Paint(Paint.FILTER_BITMAP_FLAG));
            long r = 0, g = 0, l = 0; int k = 0; for (int i = 8; i < 352; i += 24) for (int j = 8; j < 198; j += 24) { int p = d.getPixel(i, j); r += p >> 16 & 255; g += p >> 8 & 255; l += p & 255; k++; }
            ByteArrayOutputStream out = new ByteArrayOutputStream(); d.compress(Bitmap.CompressFormat.JPEG, 74, out); s.recycle(); d.recycle(); File tmp = new File(to.getPath() + ".tmp");
            Files.write(tmp.toPath(), (r / k + "," + g / k + "," + l / k + "\ndata:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)).getBytes("UTF-8")); tmp.renameTo(to);
        } catch (Exception ignored) {} // no picture: the card uses the text alone
    }

    /** @return what went wrong, or empty */
    static String follow(Context c, String typed) {
        String page = NewsWheel.channelPage(typed); if (page.isEmpty()) return "Escreva o @ do canal ou cole o link dele.";
        try {
            JSONArray a = channels(c); if (a.length() >= 12) return "O limite é de 12 canais. Tire um antes de colocar outro."; Http.Response r = Http.page(page, 2_500_000); if (r.code == 404) return "Não achei esse canal no YouTube. Confira o @ ou cole o link."; String t = r.text(), id = page.contains("/channel/") ? page.substring(page.lastIndexOf('/') + 1) : NewsWheel.channelFeed(t); if (id.isEmpty()) return "O YouTube não informou o endereço desse canal. Cole o link do canal.";
            for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optString("id").equals(id)) return "Esse canal já está na lista.";
            List<Map<String,Object>> v = new ArrayList<>(); try { v = feed("https://www.youtube.com/feeds/videos.xml?channel_id=" + id, typed.trim()); } catch (Exception ignored) {} String name = v.isEmpty() ? typed.trim().replaceFirst("^.*/", "") : Json.str(v.get(0).get("source"));
            a.put(new JSONObject().put("id", id).put("name", name)); prefs(c).edit().putString("channels", a.toString()).apply(); return v.isEmpty() ? "Canal guardado, mas o YouTube não entregou os vídeos agora. Tento de novo sozinho." : "";
        } catch (Exception e) { return "Não consegui abrir o YouTube agora. Confira a internet e tente de novo."; }
    }
    static void unfollow(Context c, String id) { JSONArray a = channels(c), b = new JSONArray(); String gone = ""; for (int i = 0; i < a.length(); i++) { JSONObject k = a.optJSONObject(i); if (k.optString("id").equals(id)) gone = k.optString("name"); else b.put(k); }
        JSONArray keep = new JSONArray(); for (Object o : Json.list(Json.object("{\"items\":" + prefs(c).getString("items", "[]") + "}").get("items"))) { Map<String,Object> x = Json.map(o); if (!("video".equals(x.get("kind")) && gone.equals(x.get("source")))) keep.put(new JSONObject(x)); } prefs(c).edit().putString("channels", b.toString()).putString("items", keep.toString()).apply(); }
    static void channel(Context c, String add, String remove, Consumer<String> told, Consumer<JSONObject> out) { WORK.execute(() -> { try { String s = ""; if (!remove.isEmpty()) unfollow(c, remove); else { s = follow(c, add); if (s.isEmpty()) told.accept("Canal adicionado."); else told.accept(s); refresh(c); } out.accept(pack(c)); } catch (Exception e) { ErrLog.add("vitrine", e); } }); }

    static String speak(Context c, String kind) {
        try { if (stale(c)) WORK.submit(() -> { try { refresh(c); } catch (Exception e) { ErrLog.add("vitrine", e); } }).get(12, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } catch (Exception ignored) {} // slow network: what is stored answers
        return NewsWheel.speak(stored(c), kind, System.currentTimeMillis());
    }
}
