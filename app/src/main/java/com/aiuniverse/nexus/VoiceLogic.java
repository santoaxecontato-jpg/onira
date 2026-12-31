package com.aiuniverse.nexus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Hearing rules without Android types: when speech starts and ends, how a transcription is repaired, how engines are compared. */
final class VoiceLogic {
    private VoiceLogic() {}
    static final int RATE = 16000, FRAME = 480; // 30 ms

    /* ---- Speech or silence ---- */

    /** Follows the noise of the room and marks a frame as speech when the voice band rises above it. */
    static final class Vad {
        private double floor = -90, speech = -90, hpX, hpY, lpY; private int run, quiet; private boolean on; private final double[] recent = new double[100]; private final double[] sorted = new double[100]; private int seen, zeros;
        double level = -90, peak; long clipped, samples;
        /** One frame of 16-bit audio. Returns whether someone is speaking now.
         *  The noise is the quiet tenth of the last 3 s, with no fixed limits: a tablet with a loud microphone or a noisy room only moves it.
         *  While someone speaks, a drop well below their own voice also counts as silence, so a fan or a TV in the background cannot hold the turn open. */
        boolean add(short[] f, int n) {
            double e = 0; int zc = 0; double before = 0;
            for (int i = 0; i < n; i++) { double x = f[i] / 32768.0; double a = Math.abs(x); if (a > peak) peak = a; if (a > .985) clipped++;
                double hp = .92 * (hpY + x - hpX); hpX = x; hpY = hp; lpY += .72 * (hp - lpY); e += lpY * lpY; if (lpY * before < 0) zc++; before = lpY; }
            samples += n; level = 10 * Math.log10(e / Math.max(1, n) + 1e-9);
            // A recorder often delivers digital silence, then a ramp, before the real sound. Taken as the noise of the room it made the room itself look like speech for 6 to 12 s.
            if (seen == 0 && level < -84) { if (++zeros < 200) return false; } double heard = Math.max(level, -75);
            recent[seen++ % recent.length] = heard; int k = Math.min(seen, recent.length); System.arraycopy(recent, 0, sorted, 0, k); java.util.Arrays.sort(sorted, 0, k); double low = sorted[k / 10];
            floor = seen <= 8 ? (seen == 1 ? heard : Math.min(floor, heard)) : low < floor ? floor + .4 * (low - floor) : floor + Math.min(seen < 70 ? 3 : .15, (seen < 70 ? .4 : .05) * (low - floor));
            // The first third of a second only measures the room; whoever is already talking is not lost, because the recording keeps the moments before the start.
            if (seen <= 11) { if (seen == 11) { System.arraycopy(recent, 5, sorted, 0, 6); System.arraycopy(sorted, 0, recent, 0, 6); seen = 12; for (int i = 6; i < 12; i++) recent[i] = sorted[i - 6]; floor = 0; for (int i = 0; i < 6; i++) floor = Math.min(floor, sorted[i]); } return false; }
            boolean voice; if (!on) voice = level > Math.max(floor + 9.5, -66) && !(zc > n * .42 && level < floor + 14);
            else voice = level > Math.max(Math.max(floor + 5.5, speech - 16), -68);
            if (voice) { run++; quiet = 0; if (on) speech = speech < -80 ? level : speech + (level > speech ? .08 : .02) * (level - speech); } else { quiet++; if (quiet > 2) run = 0; }
            if (!on && run >= 4) { on = true; speech = level; } if (on && quiet >= 7) on = false; return on;
        }
        double noise() { return floor; } double voiceLevel() { return speech; }
        boolean saturated() { return samples > 0 && clipped > samples / 250; }
    }

    /** Loudness over OFOM's own voice: a call counts only when something louder than the usual echo was just heard. */
    static final class Over {
        private final double[] past = new double[134], sorted = new double[100]; private int seen; private final double gate; Over(double gate) { this.gate = gate; }
        void add(short[] f, int n) { double e = 0; for (int i = 0; i < n; i++) { double x = f[i] / 32768.0; e += x * x; } past[seen++ % past.length] = 10 * Math.log10(e / Math.max(1, n) + 1e-9); }
        /** The loudest of the last second against the loud part (85%) of the three seconds before. With little history, any sound counts. */
        boolean louder() { double top = -99; int k = 0; for (int i = 1; i <= Math.min(seen, past.length); i++) { double v = past[Math.floorMod(seen - i, past.length)]; if (i <= 34) top = Math.max(top, v); else if (v > -55) sorted[k++] = v; } if (k <= 10) return true; java.util.Arrays.sort(sorted, 0, k); return top >= sorted[Math.min(k - 1, k * 85 / 100)] + gate; }
    }
    private static final java.util.regex.Pattern LIKE_NAME = java.util.regex.Pattern.compile("(?i)(?<![\\p{L}])(?:o?f[oõ][mn]|[oô]n[iy]|onira|omni|home[mn]?s?|homens|homenage\\p{L}*|nomes?|[oô]nibus|onde|ontem|ione|t[oô]n[iy]|r[oô]n[iy]|s[oô]n[iy]|come|some|fome)(?![\\p{L}])");
    /** OFOM's own sentence has a word the detector takes for the name: a call over it cannot be told apart, so it is not obeyed. */
    static boolean soundsLikeName(String t) { return t != null && LIKE_NAME.matcher(t).find(); }

    /** Decides when the person finished. A short sentence closes sooner; a long thought tolerates longer pauses. */
    static final class Turn {
        enum State { WAIT, SPEAK, DONE, NOTHING }
        final int endMs, waitMs, maxMs; private int ms, speech, silence; private boolean began;
        Turn(int endMs, int waitMs, int maxMs) { this.endMs = endMs; this.waitMs = waitMs; this.maxMs = maxMs; }
        State add(boolean voice, int frameMs) {
            ms += frameMs; if (voice) { began = true; speech += frameMs; silence = 0; } else silence += frameMs;
            if (!began) return ms >= waitMs ? State.NOTHING : State.WAIT;
            if (ms >= maxMs) return State.DONE;
            if (silence >= endMs) { if (speech < 150) { began = false; speech = 0; ms = Math.min(ms, waitMs / 2); return State.WAIT; } return State.DONE; }
            return State.SPEAK;
        }
        int silence() { return silence; } int speech() { return speech; } boolean began() { return began; }
    }

    /* ---- Numbers, money, dates and secrets are never touched ---- */

    private static final String NUMWORD = "zero|um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez|onze|doze|treze|quatorze|catorze|quinze|dezesseis|dezessete|dezoito|dezenove|vinte|trinta|quarenta|cinquenta|sessenta|setenta|oitenta|noventa|cem|cento|duzentos|duzentas|trezentos|trezentas|quatrocentos|quinhentos|seiscentos|setecentos|oitocentos|novecentos|mil|milhao|milhoes|meia|meio";
    private static final Pattern GUARD = Pattern.compile("\\d|^(" + NUMWORD + "|real|reais|centavos?|janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro|segunda|terca|quarta|quinta|sexta|sabado|domingo|hoje|amanha|ontem|senha|pin|codigo|cpf|cnpj|pix|sim|nao|autorizo|autorizar|confirmo|cancelar?)$");
    private static final Pattern FACT = Pattern.compile("\\d[\\d.,:h/]*|\\b(" + NUMWORD + ")\\b");
    static boolean guarded(String word) { return GUARD.matcher(AgentLogic.norm(word)).find(); }
    static List<String> facts(String t) { List<String> o = new ArrayList<>(); Matcher m = FACT.matcher(AgentLogic.norm(t)); while (m.find()) o.add(m.group().replaceAll("[.,:]+$", "")); return o; }
    /** A rewrite by a model is accepted only when it keeps every number and about the same amount of text. */
    static boolean faithful(String before, String after) {
        String a = AgentLogic.norm(before), b = AgentLogic.norm(after); if (b.isEmpty() || !facts(before).equals(facts(after))) return false; int x = a.split(" ").length, y = b.split(" ").length; if (y > x * 1.25 + 2 || y < x * .75 - 2) return false;
        if (a.matches(".*\\bnao\\b.*") != b.matches(".*\\bnao\\b.*")) return false; return wer(before, after) < .45;
    }

    /* ---- How a word sounds in Brazilian Portuguese ---- */

    static String sound(String w) {
        String s = AgentLogic.norm(w).replaceAll("[^a-z]", "");
        s = s.replace("ph", "f").replace("th", "t").replace("sch", "x").replace("sh", "x").replace("ch", "x").replace("lh", "li").replace("nh", "ni").replace("qu", "k").replaceAll("gu(?=[ei])", "g").replaceAll("c(?=[ei])", "s").replaceAll("sc(?=[ei])", "s").replace("ck", "k").replace('c', 'k').replace('q', 'k').replace('w', 'v').replace('y', 'i').replaceAll("g(?=[ei])", "j").replace('z', 's').replace("ks", "x").replaceAll("^h|h", "");
        s = s.replaceAll("(.)\\1+", "$1").replaceAll("n(?=[pbkgtdfvsxjlmr]|$)", "m").replaceAll("e$", "i").replaceAll("o$", "u").replaceAll("l$", "u").replaceAll("^e(?=[sm][^aeiou])", "i");
        return s;
    }
    static double alike(String a, String b) {
        if (a.equals(b)) return 1; int n = Math.max(a.length(), b.length()); if (n == 0) return 0; int[] p = new int[b.length() + 1]; for (int j = 0; j < p.length; j++) p[j] = j * 2;
        for (int i = 1; i <= a.length(); i++) { int prev = p[0]; p[0] = i * 2; for (int j = 1; j <= b.length(); j++) { int t = p[j]; char x = a.charAt(i - 1), y = b.charAt(j - 1); int c = x == y ? 0 : near(x, y) ? 1 : 2; p[j] = Math.min(Math.min(p[j] + 2, p[j - 1] + 2), prev + c); prev = t; } }
        return 1 - p[b.length()] / (2.0 * n);
    }
    private static boolean near(char x, char y) { for (String g : new String[]{"pb","td","kg","fv","sxj","ei","ou","mn","lru","ao"}) if (g.indexOf(x) >= 0 && g.indexOf(y) >= 0) return true; return false; }

    /* ---- Repairing a transcription ---- */

    static final class Fixed {
        String text; final List<String> changes = new ArrayList<>(); final List<String> doubts = new ArrayList<>();
        Fixed(String t) { text = t; }
    }
    /** Mishearings already known, checked by hand. Left: how it arrives, right: the right spelling. Ambiguous words need their neighbour. */
    private static final String[][] USUAL = {{"free (?:cloud|clode|clod|claude|clout|code) (?:code|coude|cold)","Free Claude Code"},{"fri (?:cloud|clode|claude) code","Free Claude Code"},{"(?:cloud|clode|clod|claud|clout|claudio|claudia) (?:code|coude)","Claude Code"},
        {"(?<=\\b(?:ao|pro|pelo|no|do|o|com o|para o) )(?:cloud|clode|clod|claud|clout|clo[ud]i|claudi)(?! (?:storage|computing|run|do google))","Claude"},{"sant[oa] (?:axe|ache|achei|axei|achar|aixe|eixe|asher|axel|axer)","Santo Axé"},{"santo ?(?:drop|dropi|dropp|trop|drope|droga)s?","SantoDrop"},
        {"(?:par|para|pra|pai|per|pah) ?ver[sc]o","Parverso"},{"(?:nuvem|nuven|nuvens) ?(?:shop|chop|chope|shopping|xop|chopp|show)","Nuvemshop"},{"(?:master|mester|mister|masters) ?(?:brain|brem|bren|brein|breno|brains|bram)","MasterBrain"},{"(?:envidia|invidia|em vidia|n vidia|en vidia|nvidea)","NVIDIA"},{"(?:jeminai|jemini|geminai|gemini|jemina|geminy|geminae|geminei)","Gemini"},
        {"groc|groque|groqui","Groq"},{"m ?c ?p|eme ce pe|emecepe","MCP"},{"(?:glam|gleam|glan|clam|glem) (?:criativa|creativa|criativo)","Glam Criativa"},{"visite? (?:o )?(?:guaruja|(?:igual|guara|guaru) ?ja)","Visite Guarujá"},{"^(?:nexos|necsus|nexo|lexus|neksus|nexius|nessus)(?=,| (?:abr|pergunt|me |que |mostr|desinstal|instal|procur|pesquis|qual|como|manda|cri|le |fal))","NEXUS"}};
    /** Said twice on purpose. */
    private static final Set<String> TWICE = new HashSet<>(Arrays.asList("muito","nao","sim","bem","ja","la","cada","tudo","rapido","devagar","quase","ha","ah","oi","tchau","mais"));
    static final List<String> BASE = Arrays.asList("Santo Axé","SantoDrop","Parverso","Glam Criativa","Ruvets","Visite Guarujá","FOM","OFOM","NEXUS","Claude","Claude Code","Free Claude Code","Opus","Sonnet","Haiku","Groq","Gemini","NVIDIA","OpenRouter","Nuvemshop","MasterBrain","MCP","Bling","Kiwify","Buffer","Canva","Figma","GitHub","WhatsApp","Instagram","TikTok","YouTube");

    private static final class Tok { String w, n; final int a, b; Tok(String w, int a, int b) { this.w = w; n = AgentLogic.norm(w); this.a = a; this.b = b; } }
    private static List<Tok> toks(String t) { List<Tok> o = new ArrayList<>(); Matcher m = Pattern.compile("[\\p{L}\\p{M}\\d]+(?:[.,:'’-][\\p{L}\\d]+)*%?").matcher(t); while (m.find()) o.add(new Tok(m.group(), m.start(), m.end())); return o; }

    /** Dictionary and sound only: no network, a few milliseconds. {@code learned} holds the corrections the person validated. */
    static Fixed fix(String raw, Collection<String> vocab, Map<String,String> learned, Set<String> common) {
        Fixed f = new Fixed(raw == null ? "" : raw.replaceAll("\\s+", " ").replaceAll(" ([,.!?;:])", "$1").trim()); if (f.text.isEmpty()) return f; List<String> before = facts(f.text);
        repeated(f); for (Map.Entry<String,String> e : learned.entrySet()) phrase(f, Pattern.quote(AgentLogic.norm(e.getKey())), e.getValue());
        for (String[] u : USUAL) phrase(f, u[0], u[1]); names(f, vocab, common);
        if (!facts(f.text).equals(before)) { f.text = raw.trim(); f.changes.clear(); }
        f.text = dress(f.text); return f;
    }
    /** "eu eu quero que que" and a whole group said twice in a row. Numbers always stay. */
    private static void repeated(Fixed f) {
        for (int size = 4; size >= 1; size--) for (boolean again = true; again; ) { again = false; List<Tok> t = toks(f.text);
            for (int i = 0; i + 2 * size <= t.size(); i++) { boolean same = true; for (int k = 0; k < size && same; k++) same = t.get(i + k).n.equals(t.get(i + size + k).n) && !guarded(t.get(i + k).w); if (!same) continue;
                if (size == 1 && (TWICE.contains(t.get(i).n) || t.get(i).n.isEmpty())) continue; String gap = f.text.substring(t.get(i + size - 1).b, t.get(i + size).a); if (gap.matches(".*[.!?].*")) continue;
                f.changes.add("repetição de “" + f.text.substring(t.get(i).a, t.get(i + size - 1).b) + "”"); f.text = f.text.substring(0, t.get(i + size - 1).b) + f.text.substring(t.get(i + 2 * size - 1).b); again = true; break; } }
    }
    /** Replaces a sequence of words found in the simplified text, keeping the rest exactly as it was. */
    private static void phrase(Fixed f, String regex, String right) {
        Pattern p = Pattern.compile("(?<![a-z0-9])(?:" + regex + ")(?![a-z0-9])");
        for (int guard = 0; guard < 6; guard++) { List<Tok> t = toks(f.text); StringBuilder n = new StringBuilder(); List<int[]> at = new ArrayList<>(); for (int i = 0; i < t.size(); i++) { if (n.length() > 0) n.append(f.text.substring(t.get(i - 1).b, t.get(i).a).contains(",") ? "," : ""); if (n.length() > 0) n.append(' '); at.add(new int[]{n.length(), n.length() + t.get(i).n.length()}); n.append(t.get(i).n); }
            Matcher m = p.matcher(n); boolean done = true;
            while (m.find()) { int a = -1, b = -1; for (int i = 0; i < at.size(); i++) { if (at.get(i)[0] == m.start()) a = i; if (at.get(i)[1] == m.end()) b = i; } if (a < 0 || b < a) continue; String was = f.text.substring(t.get(a).a, t.get(b).b); if (was.equals(right) || was.matches(".*[,.;!?].*")) continue;
                f.text = f.text.substring(0, t.get(a).a) + right + f.text.substring(t.get(b).b); f.changes.add("“" + was + "” → " + right); done = false; break; }
            if (done) return; }
    }
    private static final Set<String> SMALL = new HashSet<>(Arrays.asList("o a os as um uma de do da dos das em no na nos nas ao aos e ou com por para pra pro pelo pela que se me te lhe meu minha seu sua esse essa este esta ja so mais".split(" ")));
    /** Names that sound like one of the known ones. A common word is never replaced alone; a close call becomes a doubt, not a change. */
    private static void names(Fixed f, Collection<String> vocab, Set<String> common) {
        List<String[]> keys = new ArrayList<>(); for (String v : vocab) { StringBuilder k = new StringBuilder(); for (String x : AgentLogic.norm(v).split(" ")) k.append(sound(x)); if (k.length() >= 4) keys.add(new String[]{v, k.toString(), AgentLogic.norm(v).replace(" ", "")}); }
        for (int size = 3; size >= 1; size--) { List<Tok> t = toks(f.text);
            for (int i = 0; i + size <= t.size(); i++) { boolean skip = false; int rare = 0; StringBuilder s = new StringBuilder(), n = new StringBuilder();
                for (int k = 0; k < size; k++) { Tok x = t.get(i + k); if (guarded(x.w) || x.n.isEmpty()) skip = true; if (!common.contains(x.n)) rare++; s.append(sound(x.w)); n.append(x.n); if (k > 0 && !f.text.substring(t.get(i + k - 1).b, x.a).equals(" ")) skip = true; }
                // An article next to a name belongs to the sentence, not to the name.
                if (size > 1 && (SMALL.contains(t.get(i).n) || SMALL.contains(t.get(i + size - 1).n))) skip = true;
                if (skip || rare == 0 || s.length() < 4) continue; String was = f.text.substring(t.get(i).a, t.get(i + size - 1).b), best = null; double top = 0, second = 0; boolean exact = false;
                for (String[] v : keys) { if (v[2].equals(n.toString())) { best = v[0]; exact = true; top = 1; break; } double q = alike(s.toString(), v[1]); if (q > top) { second = top; top = q; best = v[0]; } else if (q > second) second = q; }
                if (best == null) continue; if (exact) { if (!was.equals(best) && AgentLogic.norm(best).replace(" ", "").equals(n.toString())) { f.text = f.text.substring(0, t.get(i).a) + best + f.text.substring(t.get(i + size - 1).b); t = toks(f.text); } continue; }
                double need = s.length() >= 8 ? .80 : s.length() >= 6 ? .84 : .9; if (size > 1 && rare < size) need += .04;
                if (top >= need && top - second > .06) { f.text = f.text.substring(0, t.get(i).a) + best + f.text.substring(t.get(i + size - 1).b); f.changes.add("“" + was + "” → " + best); t = toks(f.text); }
                else if (top >= need - .1 && rare == size) f.doubts.add(was + " (" + best + "?)"); } }
    }
    private static final Pattern ASKS = Pattern.compile("^(que |qual|quais|quem|quando|onde|como|quanto|quantos|quantas|por que|o que|cade|sera que).*");
    /** Capital letter and final mark when the engine sent none. */
    static String dress(String t) {
        if (t.isEmpty()) return t; t = t.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + t.substring(1); if (!t.matches("(?s).*[.!?…:;,]$") && t.split(" ").length > 2) t += ASKS.matcher(AgentLogic.norm(t)).matches() ? "?" : "."; return t;
    }

    /** The sentence stops in the middle of an idea, so listening goes on for a moment. */
    /** The final text, unless it lost most of what the preview had already shown (recognizers that only return the last stretch). */
    static String fuller(String last, String shown) { String a = last == null ? "" : last.trim(), b = shown == null ? "" : shown.trim(); if (a.isEmpty()) return b; int n = a.split("\\s+").length, m = b.isEmpty() ? 0 : b.split("\\s+").length; return m >= 4 && n * 2 < m ? b : a; }
    static boolean unfinished(String t) {
        if (t == null) return false; String s = t.trim(); if (s.endsWith("...") || s.endsWith("…") || s.endsWith(",")) return true; String q = AgentLogic.norm(s); if (q.isEmpty()) return false;
        return q.matches(".*\\b(e|ou|mas|que|de|do|da|dos|das|para|pra|pro|com|sem|por|pelo|pela|em|no|na|nos|nas|um|uma|o|a|os|as|se|quando|porque|sobre|entre|ate|meu|minha|esse|essa|tipo|entao|quer dizer|eu queria|eu quero|eu preciso|eu gostaria|queria|gostaria|por exemplo|ao|aquele|aquela)") && !q.matches("(.* )?(o que|por que|para que|com quem|nao e|e o que|esse|essa|ta com o que)") && q.split(" ").length > 1;
    }

    /* ---- Choosing between hypotheses ---- */

    /** Android may return several readings. Rank and confidence come first; a reading that forms a known name or command gains a little. */
    static int choose(List<String> hyps, float[] conf, Collection<String> vocab, Set<String> common) {
        int best = 0; double top = -9; for (int i = 0; i < hyps.size(); i++) { String h = hyps.get(i); if (h == null || h.trim().isEmpty()) continue; double s = -.07 * i; if (conf != null && i < conf.length && conf[i] > 0) s += .5 * conf[i]; else if (i == 0) s += .02;
            String q = " " + AgentLogic.norm(h) + " "; for (String v : vocab) if (q.contains(" " + AgentLogic.norm(v) + " ")) { s += .13; break; } if (AgentLogic.local(h) != null) s += .16; int odd = 0, all = 0; for (String w : q.trim().split(" ")) { all++; if (!common.contains(w) && !w.matches(".*\\d.*")) odd++; } s -= .12 * odd / Math.max(1, all);
            if (s > top) { top = s; best = i; } }
        return best;
    }
    private static final Pattern RISKY = Pattern.compile("\\b(envi\\w*|mand(a|e|ar) (mensagem|email|e mail|para|pra|o|a)|pag(a|ar|ue|amento)|pix|transfer\\w*|compr(a|ar|e)|exclu\\w*|apag\\w*|delet\\w*|desinstal\\w*|public\\w*|post(a|ar|e)|cancel\\w*|autoriz\\w*|agend\\w*|marc(a|ar|que)|alarme|lig(a|ar|ue) para|respond\\w*)\\b");
    /** A short question is due when the action matters and the hearing was not certain. */
    static boolean doubtful(String text, double conf, List<String> hyps, List<String> doubts) {
        boolean risky = RISKY.matcher(AgentLogic.norm(text)).find(), numbers = false; for (String h : hyps) if (!facts(h).equals(facts(text))) numbers = true;
        if (risky) return (conf >= 0 && conf < .62) || (numbers && conf < .9) || !doubts.isEmpty(); return conf >= 0 && conf < .32;
    }

    /* ---- What Whisper invents over silence ---- */
    private static final Pattern GHOST = Pattern.compile("^(legendas?|legendado|transcricao|transcrito)( (e|por|pela|feita|em|da|do|sincronizacao|comunidade|amara|org|automatica|quality|ligia|\\w+)){0,8}$|^(obrigad[oa]|obrigad[oa] por assistir|tchau tchau|e ai|amem|inscreva se( no canal)?( e ative o sininho)?|ate a proxima|ate o proximo video|www \\w+.*|musica|aplausos|risos|silencio)$");
    static boolean ghost(String t, double noSpeech, double logprob, int speechMs) {
        String q = AgentLogic.norm(t); if (q.isEmpty()) return true; if (noSpeech > .82 && logprob < -.6) return true; boolean g = GHOST.matcher(q).matches(); return g && (noSpeech > .25 || speechMs < 900 || q.startsWith("legenda") || q.startsWith("inscreva")) || ghostLoop(q);
    }
    private static boolean ghostLoop(String q) { String[] w = q.split(" "); if (w.length < 12) return false; return new HashSet<>(Arrays.asList(w)).size() * 6 < w.length; }
    /** The model may answer with the hint instead of the speech. */
    static boolean echoesHint(String t, String hint) { String q = AgentLogic.norm(t); return q.split(" ").length >= 5 && AgentLogic.norm(hint).contains(q); }

    /* ---- Long dictation: pieces by time, never by arrival ---- */
    static final class Piece { final int seq; final long fromMs; final String text; Piece(int s, long f, String t) { seq = s; fromMs = f; text = t; } }
    /** Joins in recording order and removes the words repeated at the seam. */
    static String join(Collection<Piece> pieces) {
        List<Piece> p = new ArrayList<>(pieces); p.sort((x, y) -> x.fromMs != y.fromMs ? Long.compare(x.fromMs, y.fromMs) : Integer.compare(x.seq, y.seq)); StringBuilder o = new StringBuilder(); Set<Integer> had = new HashSet<>();
        for (Piece x : p) { if (!had.add(x.seq) || x.text.trim().isEmpty()) continue; String t = x.text.trim(); if (o.length() > 0) { List<Tok> a = toks(o.toString()), b = toks(t); int cut = 0; for (int k = Math.min(6, Math.min(a.size(), b.size())); k >= 3 && cut == 0; k--) { boolean same = true; for (int i = 0; i < k && same; i++) same = a.get(a.size() - k + i).n.equals(b.get(i).n); if (same) cut = b.get(k - 1).b; } t = t.substring(cut).replaceFirst("^[\\s,.;:]+", ""); if (t.isEmpty()) continue; o.append(o.toString().matches("(?s).*\\s$") ? "" : " "); } o.append(t); }
        return o.toString();
    }
    /** Spoken marks, only while dictating a long text. */
    static String marks(String t) {
        String[][] m = {{"ponto de interrogação","?"},{"ponto de exclamação","!"},{"ponto final","."},{"dois pontos",":"},{"ponto e vírgula",";"}}; for (String[] x : m) t = t.replaceAll("(?iu)[\\s,.]*\\b" + x[0] + "[.,]?(?=\\s|$)", x[1]);
        t = t.replaceAll("(?iu)[\\s,]*\\b(nova linha|novo parágrafo)[.,]?\\s*", "\n"); Matcher c = Pattern.compile("(^|[.!?\\n]\\s*)(\\p{Ll})").matcher(t); StringBuffer b = new StringBuffer(); while (c.find()) c.appendReplacement(b, Matcher.quoteReplacement(c.group(1) + c.group(2).toUpperCase(java.util.Locale.ROOT))); c.appendTail(b); return b.toString();
    }

    /* ---- Learning from an edit ---- */
    /** Words the person changed while reviewing: "santo achei" → "Santo Axé". Numbers and long rewrites are ignored. */
    static Map<String,String> learn(String heard, String edited) {
        Map<String,String> out = new LinkedHashMap<>(); List<Tok> a = toks(heard), b = toks(edited); int[][] l = new int[a.size() + 1][b.size() + 1];
        for (int i = a.size() - 1; i >= 0; i--) for (int j = b.size() - 1; j >= 0; j--) l[i][j] = a.get(i).w.equals(b.get(j).w) ? l[i + 1][j + 1] + 1 : Math.max(l[i + 1][j], l[i][j + 1]);
        for (int i = 0, j = 0; i < a.size() || j < b.size(); ) { if (i < a.size() && j < b.size() && a.get(i).w.equals(b.get(j).w)) { i++; j++; continue; } int i0 = i, j0 = j; while ((i < a.size() || j < b.size()) && !(i < a.size() && j < b.size() && a.get(i).w.equals(b.get(j).w))) if (j >= b.size() || i < a.size() && l[i + 1][j] >= l[i][j + 1]) i++; else j++;
            if (i > i0 && j > j0 && i - i0 <= 3 && j - j0 <= 3) { String x = heard.substring(a.get(i0).a, a.get(i - 1).b), y = edited.substring(b.get(j0).a, b.get(j - 1).b); boolean ok = !x.matches(".*\\d.*") && !y.matches(".*\\d.*"); for (int k = i0; k < i; k++) ok &= !guarded(a.get(k).w); if (ok && alike(joined(x), joined(y)) > .5) out.put(x, y); } }
        return out;
    }
    private static String joined(String x) { StringBuilder s = new StringBuilder(); for (String w : AgentLogic.norm(x).split(" ")) s.append(sound(w)); return s.toString(); }

    /* ---- Measuring ---- */
    private static String[] plain(String t) { String q = AgentLogic.norm(t.replace("R$", " ")).replaceAll("[:/]", " ").replaceAll("\\s+", " ").trim(); return q.isEmpty() ? new String[0] : q.split(" "); }
    private static int distance(Object[] a, Object[] b) { int[] p = new int[b.length + 1]; for (int j = 0; j < p.length; j++) p[j] = j; for (int i = 1; i <= a.length; i++) { int prev = p[0]; p[0] = i; for (int j = 1; j <= b.length; j++) { int t = p[j]; p[j] = Math.min(Math.min(p[j] + 1, p[j - 1] + 1), prev + (a[i - 1].equals(b[j - 1]) ? 0 : 1)); prev = t; } } return p[b.length]; }
    /** Word error rate; several right answers may be separated by "#". */
    static double wer(String ref, String got) { double best = 9; for (String r : ref.split("#")) { String[] a = plain(r), b = plain(got); best = Math.min(best, a.length == 0 ? (b.length == 0 ? 0 : 1) : distance(a, b) / (double) a.length); } return best; }
    static double cer(String ref, String got) { double best = 9; for (String r : ref.split("#")) { Object[] a = String.join(" ", plain(r)).chars().boxed().toArray(), b = String.join(" ", plain(got)).chars().boxed().toArray(); best = Math.min(best, a.length == 0 ? 1 : distance(a, b) / (double) a.length); } return best; }
    /** Share of the names written exactly right; -1 when the sentence has none. */
    static double names(String wanted, String got) { if (wanted.isEmpty()) return -1; int ok = 0; String[] w = wanted.split(";"); for (String x : w) if (Pattern.compile("(?iu)(?<![\\p{L}\\d])" + Pattern.quote(x) + "(?![\\p{L}\\d])").matcher(got).find()) ok++; return ok / (double) w.length; }
    /** 1 when the words both texts share come in the same order. */
    static double order(String ref, String got) {
        double best = 0; for (String r : ref.split("#")) { List<String> b = new ArrayList<>(Arrays.asList(plain(got))); List<Integer> at = new ArrayList<>(); for (String w : plain(r)) { int i = b.indexOf(w); if (i >= 0 && Collections.frequency(b, w) == 1) at.add(i); } int good = 0, all = 0; for (int i = 0; i < at.size(); i++) for (int j = i + 1; j < at.size(); j++) { all++; if (at.get(i) < at.get(j)) good++; } best = Math.max(best, all == 0 ? 1 : good / (double) all); } return best;
    }
    private static final java.util.regex.Pattern MIND = java.util.regex.Pattern.compile("^(?:(?:fom|fon|ofom|oni|onira|nexus|claude),? )?(?:(?:eu )?(?:quero|queria) )?(?:(?:mudar?|muda|trocar?|ativar?|ative|usar?|use|falar?|fale|conversar?|passar?|passe|chamar?|chame|voltar?|volte|modo)(?: (?:para|pra|pro|com|modo|modelo|chat|voz|o|a|ao))* )(claude|ofom|fom|fon|onira|oni)$");
    /** "Fala com o Claude", "volta para a OFOM": who answers from now on; null when the sentence is something else. The screen has the same rule. */
    static String mind(String said) { java.util.regex.Matcher m = MIND.matcher(java.text.Normalizer.normalize(said == null ? "" : said, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).replaceAll("[.!?]+$", "").trim()); return m.matches() ? m.group(1).equals("claude") ? "claude" : "" : null; }
}
