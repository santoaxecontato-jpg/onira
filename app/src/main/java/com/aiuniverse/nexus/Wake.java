package com.aiuniverse.nexus;

import android.content.Context;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.security.MessageDigest;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Offline listening (Vosk, Apache 2.0): waits for the name and serves as the last resort without internet. The model is downloaded only when asked for. */
final class Wake {
    private static final String SHA = "6e1ce909032e1afa7a88e68a3d628ecafff302bdf195befab308826c395e93b7"; private static final long SIZE = 34_000_000;
    private static final String[] FROM = {"https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip"};
    static volatile String state = ""; private final Context app; private Model model; private Recognizer name; private int hits;
    Wake(Context c) { app = c; }
    private static File dir(Context c) { return new File(c.getFilesDir(), "ouvido"); }
    static boolean installed(Context c) { return new File(dir(c), "pronto").isFile(); }
    static void remove(Context c) { wipe(dir(c)); }
    private static void wipe(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) wipe(x); f.delete(); }

    static synchronized void install(Context c, Consumer<String> tick) throws Exception {
        if (installed(c)) return; File zip = new File(c.getCacheDir(), "ouvido.zip"); Exception last = null;
        for (String u : FROM) try { fetch(u, zip, tick); last = null; break; } catch (Exception e) { last = e; zip.delete(); } if (last != null) throw last;
        state = "preparando"; tick.accept(state); File d = dir(c); wipe(d); d.mkdirs(); String root = d.getCanonicalPath() + File.separator;
        try (ZipInputStream z = new ZipInputStream(new FileInputStream(zip))) { ZipEntry e; long total = 0; byte[] b = new byte[65536]; while ((e = z.getNextEntry()) != null) { String n = e.getName().replaceFirst("^[^/]+/", ""); if (n.isEmpty()) continue; File f = new File(d, n).getCanonicalFile(); if (!f.getPath().startsWith(root)) throw new SecurityException("arquivo inválido"); if (e.isDirectory()) { f.mkdirs(); continue; } f.getParentFile().mkdirs(); try (FileOutputStream o = new FileOutputStream(f)) { int k; while ((k = z.read(b)) > 0) { total += k; if (total > 200_000_000) throw new SecurityException("arquivo grande demais"); o.write(b, 0, k); } } } }
        catch (Exception e) { wipe(d); throw e; } finally { zip.delete(); } new FileOutputStream(new File(d, "pronto")).close(); state = ""; tick.accept(state);
    }
    private static void fetch(String url, File to, Consumer<String> tick) throws Exception {
        HttpURLConnection c = Http.open(url); MessageDigest m = MessageDigest.getInstance("SHA-256"); c.setConnectTimeout(10000); c.setReadTimeout(30000);
        try { if (c.getResponseCode() != 200) throw new IllegalStateException("o servidor respondeu " + c.getResponseCode()); long n = 0; int shown = -1; try (InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(to)) { byte[] b = new byte[65536]; int k; while ((k = in.read(b)) > 0) { n += k; if (n > SIZE * 2) throw new IllegalStateException("arquivo grande demais"); m.update(b, 0, k); o.write(b, 0, k); int pc = (int) Math.min(99, n * 100 / SIZE); if (pc / 5 != shown) { shown = pc / 5; state = "baixando " + pc + "%"; tick.accept(state); } } } } finally { c.disconnect(); }
        StringBuilder h = new StringBuilder(); for (byte x : m.digest()) h.append(String.format("%02x", x)); if (!h.toString().equals(SHA)) throw new SecurityException("o arquivo baixado não é o esperado");
    }
    private synchronized Model model() throws Exception { if (model == null) { if (!installed(app)) throw new IllegalStateException("detector não instalado"); model = new Model(dir(app).getPath()); } return model; }
    /** With only the name and [unk] the detector fires on ordinary talk. These everyday and similar-sounding words give the rest of the speech somewhere to go
     *  (lab of 29/12/2026: 45 of 48 calls heard, none false in 120 other sentences; without them, 84 false). */
    private static final String REST = "néctar anexos anexo complexo sexo texas jesus neles eles nesses necessário máximo méxico conexão conexões reflexo nessas nós deus meus seus teus nesse é nas nos mas mais menos anos mesmo mesmos nele negócios nervos ônibus perplexo desde dez três esses elas venus vênus pneus ateus céus museus réus de a o que e do em da para não um uma com no se na por os eu como as dos foi ao me você ser seu sua tem são das ou à ele muito isso já também quando está meu pelo ela vai só dia pela sobre bem até pode pessoas te ter tudo ainda aqui fazer minha todos quem sem agora entre era assim depois este onde vou brasil mundo estão esse tempo vida essa há porque tenho casa nada the ver melhor bom foram sempre ano grande esta vez aos apenas coisa sou suas dois nunca todo quero mim parte outros hoje sei tão então nem nossa faz cidade qual às quer estou trabalho durante estado forma novo pra seja dias maior outro primeiro será cada lá qualquer sim acho alguém antes coisas nome";
    /** "Fom" is written "fon" or "fome" by this model.
     *  Lab of 31/12/2026 (qa/voz/nome_fom.py): 119 of 120 calls heard when something is said with the name ("Fom, abre a agenda", "Ei, Fom"), 6 of 24 when it is said alone, and 4 false in 118 other sentences,
     *  all of them "estou com fome": the screen drops that one after the transcription (HUNGRY in index.html). With "fon" only: 0 false, but 101 of 144. */
    private static final String[] NAMES = {"fon", "fome"};
    private static final String CLOSE = "ônibus onde ontem hoje homem homens onça tony toni rony sony johnny ione tome some como nome uni une unir único minha mini menino ele ali aqui daí oi olá ou ok ano ani anne bom som tom com dono sono cone fone home omni foi fomos fonte fundo forma foto fogo fora vão funk";
    static boolean named(String t) { t = " " + t + " "; for (String n : NAMES) if (t.contains(" " + n + " ")) return true; return false; }
    static final String WORDS = "[\"" + String.join("\", \"", NAMES) + "\", \"" + String.join("\", \"", new java.util.LinkedHashSet<>(java.util.Arrays.asList((REST + " " + CLOSE).split(" ")))) + "\", \"[unk]\"]";
    synchronized void reset() throws Exception { hits = 0; if (name == null) name = new Recognizer(model(), VoiceLogic.RATE, WORDS); else name.reset(); }
    synchronized boolean feed(short[] f, int n) throws Exception {
        if (name == null) reset(); boolean end = name.acceptWaveForm(f, n); String t = new JSONObject(end ? name.getResult() : name.getPartialResult()).optString(end ? "text" : "partial"); if (named(t)) { if (++hits >= 3 || end) { hits = 0; return true; } } else hits = 0; return false;
    }
    /** The name said alone, one short word between silences. Lab of 02/01/2027 (synthetic voices): 57 of 90 heard, 4 false in 240 other short words; before, 1 in 4. */
    private static final String[] ALONE = {"fon", "fome", "vão"};
    private static final String SHORT = "bom som tom com foi não sim oi tá ok homem quem bem um fone fim vou sou pão fala fogo foto hum dom nome pronto certo isso boa vamos ontem onde hoje mãe amor gente calma olha espera é a o e que já vai ai ei lá";
    synchronized boolean alone(short[] pcm) throws Exception {
        try (Recognizer r = new Recognizer(model(), VoiceLogic.RATE, "[\"" + String.join("\", \"", ALONE) + "\", \"" + SHORT.replace(" ", "\", \"") + "\", \"[unk]\"]")) { r.acceptWaveForm(pcm, pcm.length); r.acceptWaveForm(new short[VoiceLogic.RATE / 2], VoiceLogic.RATE / 2); String t = new JSONObject(r.getFinalResult()).optString("text").replace("[unk]", " ").trim(); if (t.isEmpty() || t.split("\\s+").length > 2) return false; for (String n : ALONE) if ((" " + t + " ").contains(" " + n + " ")) return true; return false; }
    }
    synchronized String transcribe(short[] pcm) throws Exception { try (Recognizer r = new Recognizer(model(), VoiceLogic.RATE)) { StringBuilder b = new StringBuilder(); short[] f = new short[4000]; for (int i = 0; i < pcm.length; i += f.length) { int n = Math.min(f.length, pcm.length - i); System.arraycopy(pcm, i, f, 0, n); if (r.acceptWaveForm(f, n)) b.append(new JSONObject(r.getResult()).optString("text")).append(' '); } b.append(new JSONObject(r.getFinalResult()).optString("text")); return b.toString().trim(); } }
    synchronized void close() { if (name != null) { name.close(); name = null; } if (model != null) { model.close(); model = null; } }
}
