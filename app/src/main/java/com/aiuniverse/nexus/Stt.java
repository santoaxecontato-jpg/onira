package com.aiuniverse.nexus;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.UUID;

/** Speech services reached by the internet. The sound goes to one service per attempt and is never written to disk. */
final class Stt {
    static final class Heard { String text = "", engine = ""; double conf = -1, noSpeech = 0, logprob = 0; long ms; boolean ghost; }
    static final class Limit extends Exception { final long waitMs; Limit(String m, long w) { super(m); waitMs = w; } }
    private Stt() {}
    static final String TURBO = "whisper-large-v3-turbo", LARGE = "whisper-large-v3";

    static byte[] wav(short[] pcm, int n, double gain) {
        int bytes = n * 2; java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + bytes).put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1).putInt(VoiceLogic.RATE).putInt(VoiceLogic.RATE * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes(StandardCharsets.US_ASCII)).putInt(bytes);
        for (int i = 0; i < n; i++) b.putShort((short) Math.max(-32768, Math.min(32767, Math.round(pcm[i] * gain)))); return b.array();
    }
    /** Brings a quiet voice up once; a normal one is left alone. */
    static double gain(short[] pcm, int n) { int peak = 1; for (int i = 0; i < n; i++) peak = Math.max(peak, Math.abs((int) pcm[i])); return peak > 12000 ? 1 : Math.min(8, 22000.0 / peak); }

    /** Spelling hint within the 224 tokens Whisper reads. The end weighs more, so the sentence before goes last. */
    static String hint(java.util.Collection<String> words, String before) { StringBuilder b = new StringBuilder(); for (String w : words) { if (b.length() + w.length() > 420) break; b.append(b.length() == 0 ? "" : ", ").append(w); } if (b.length() > 0) b.append(". "); if (before != null && !before.isEmpty()) b.append(before.length() > 200 ? before.substring(before.length() - 200) : before); return b.toString(); }

    static Heard groq(String key, String model, byte[] wav, int speechMs, String hint) throws Exception {
        long t0 = System.currentTimeMillis(); String cut = "nexus" + UUID.randomUUID(); ByteArrayOutputStream o = new ByteArrayOutputStream(wav.length + 1500);
        String[][] f = {{"model", model}, {"language", "pt"}, {"temperature", "0"}, {"response_format", "verbose_json"}, {"timestamp_granularities[]", "segment"}, {"prompt", hint}};
        for (String[] x : f) if (!x[1].isEmpty()) o.write(("--" + cut + "\r\nContent-Disposition: form-data; name=\"" + x[0] + "\"\r\n\r\n" + x[1].replace("\r", " ").replace("\n", " ") + "\r\n").getBytes(StandardCharsets.UTF_8));
        o.write(("--" + cut + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"fala.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8)); o.write(wav); o.write(("\r\n--" + cut + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpURLConnection c = Http.open("https://api.groq.com/openai/v1/audio/transcriptions"); boolean clean = false; double seconds = (wav.length - 44) / 32000.0;
        try {
            c.setConnectTimeout(5000); c.setReadTimeout(20000); c.setRequestMethod("POST"); c.setDoOutput(true); c.setRequestProperty("Authorization", "Bearer " + key); c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + cut); c.setFixedLengthStreamingMode(o.size()); try (OutputStream s = c.getOutputStream()) { o.writeTo(s); }
            int code = c.getResponseCode(); byte[] body; try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) { body = in == null ? new byte[0] : BridgeClient.readLimited(in, 2_000_000); } clean = true; Usage.add("groq", "voz", 0, seconds, code == 200);
            if (code == 429) { long w = 60; try { w = (long) Double.parseDouble(c.getHeaderField("Retry-After")); } catch (Exception ignored) {} throw new Limit("limite gratuito da Groq atingido", Math.max(10, Math.min(3600, w)) * 1000); }
            if (code == 401 || code == 403) throw new Limit("chave da Groq recusada", 600_000); if (code != 200) throw new IllegalStateException("a Groq respondeu com erro " + code);
            Heard h = read(new JSONObject(new String(body, StandardCharsets.UTF_8)), speechMs, hint); h.engine = LARGE.equals(model) ? "Whisper Large (Groq)" : "Whisper Turbo (Groq)"; h.ms = System.currentTimeMillis() - t0; return h;
        } finally { if (!clean) c.disconnect(); }
    }
    /** Segments are ordered by their time marks; pieces that are only noise are dropped. */
    static Heard read(JSONObject o, int speechMs, String hint) throws Exception {
        Heard h = new Heard(); JSONArray s = o.optJSONArray("segments"); if (s == null || s.length() == 0) { h.text = o.optString("text").trim(); h.ghost = VoiceLogic.ghost(h.text, 0, 0, speechMs); return h; }
        java.util.List<JSONObject> l = new java.util.ArrayList<>(); for (int i = 0; i < s.length(); i++) l.add(s.getJSONObject(i)); l.sort((x, y) -> Double.compare(x.optDouble("start"), y.optDouble("start"))); StringBuilder t = new StringBuilder(); double sum = 0, weight = 0, quiet = 1;
        for (JSONObject x : l) { String w = x.optString("text").trim(); double lp = x.optDouble("avg_logprob", -.3), ns = x.optDouble("no_speech_prob", 0); if (w.isEmpty() || VoiceLogic.ghost(w, ns, lp, speechMs) || VoiceLogic.echoesHint(w, hint)) continue; double d = Math.max(.2, x.optDouble("end") - x.optDouble("start")); sum += lp * d; weight += d; quiet = Math.min(quiet, ns); t.append(t.length() == 0 ? "" : " ").append(w); }
        h.text = t.toString(); h.ghost = h.text.isEmpty(); if (weight > 0) { h.logprob = sum / weight; h.conf = Math.exp(h.logprob); h.noSpeech = quiet; } return h;
    }
    static Heard gemini(String key, byte[] wav, String hint) throws Exception {
        long t0 = System.currentTimeMillis(); String ask = "Transcreva literalmente a fala deste áudio em português do Brasil, com pontuação. Não resuma, não responda ao que foi dito, não acrescente nada. Se não houver fala, devolva vazio." + (hint.isEmpty() ? "" : " Grafia de nomes que podem aparecer: " + hint);
        JSONObject b = new JSONObject().put("contents", new JSONArray().put(new JSONObject().put("role", "user").put("parts", new JSONArray().put(new JSONObject().put("inline_data", new JSONObject().put("mime_type", "audio/wav").put("data", java.util.Base64.getEncoder().encodeToString(wav)))).put(new JSONObject().put("text", ask))))).put("generationConfig", new JSONObject().put("temperature", 0).put("maxOutputTokens", 3000));
        Http.Response r = Http.request("https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-lite-latest:generateContent", Collections.singletonMap("x-goog-api-key", key), b.toString(), 25000, 1_000_000); Usage.add("gemini", "voz", 0, (wav.length - 44) / 32000.0, r.code == 200);
        if (r.code == 429) throw new Limit("limite gratuito do Gemini atingido", 60_000); if (r.code != 200) throw new IllegalStateException("o Gemini respondeu com erro " + r.code);
        JSONArray k = new JSONObject(r.text()).optJSONArray("candidates"); JSONObject ct = k == null || k.length() == 0 ? null : k.getJSONObject(0).optJSONObject("content"); JSONArray p = ct == null ? null : ct.optJSONArray("parts"); StringBuilder t = new StringBuilder(); for (int i = 0; p != null && i < p.length(); i++) if (!p.getJSONObject(i).optBoolean("thought")) t.append(p.getJSONObject(i).optString("text"));
        Heard h = new Heard(); h.text = t.toString().trim().replaceAll("^[\"“]|[\"”]$", ""); h.ghost = VoiceLogic.ghost(h.text, 0, 0, 5000) || h.text.matches("(?i)\\(?vazio\\)?\\.?"); if (h.ghost) h.text = ""; h.engine = "Gemini"; h.ms = System.currentTimeMillis() - t0; return h;
    }
}
