package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Text;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Léxicos, normalização e divisão em orações do Action Center. Carrega sob demanda, uma vez. */
final class InterpTexto {
    private InterpTexto() {}

    static final class Regra {
        final Sentido.Intencao intencao; final double peso; final boolean imune, inteira; final Pattern p;
        Regra(Sentido.Intencao i, double peso, String marcas, String re) { intencao = i; this.peso = peso; imune = marcas.contains("n"); inteira = marcas.contains("b"); p = Pattern.compile(re); }
    }
    static final class Assunto { final String nome; final Pattern p; Assunto(String n, String re) { nome = n; p = Pattern.compile("\\b(?:" + re + ")\\b"); } }
    static final Map<String,String> ABREV = new HashMap<>();
    static final List<Assunto> ASSUNTOS = new ArrayList<>();
    static final List<Regra> REGRAS = new ArrayList<>();
    static {
        for (String l : linhas("lexico")) {
            String[] p = l.split("\\|", 3); if (p.length < 3) continue;
            if (p[0].equals("ab")) ABREV.put(Text.fold(p[1]), p[2]); else if (p[0].equals("as")) ASSUNTOS.add(new Assunto(p[1], p[2]));
        }
        for (String l : linhas("padroes")) { String[] p = l.split(" ;; ", 4); if (p.length == 4) REGRAS.add(new Regra(Sentido.Intencao.valueOf(p[0].trim()), Double.parseDouble(p[1].trim()), p[2].trim(), p[3].trim())); }
    }
    static List<String> linhas(String nome) {
        List<String> out = new ArrayList<>();
        try (InputStream in = InterpTexto.class.getResourceAsStream("/onira/acao/" + nome + ".txt")) {
            if (in == null) throw new IllegalStateException("Falta a biblioteca acao/" + nome);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String l; (l = r.readLine()) != null; ) { l = l.trim(); if (!l.isEmpty() && !l.startsWith("#")) out.add(l); }
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
        return out;
    }

    /** Uma oração: o trecho como foi escrito, o texto normalizado e se era pergunta. */
    static final class Oracao { final String trecho, n; final boolean pergunta; Oracao(String t, String n, boolean q) { trecho = t; this.n = n; pergunta = q; } }

    private static final Pattern LINK = Pattern.compile("(?i)\\b(?:https?://|www\\.)\\S+");
    private static final Pattern FRASE = Pattern.compile("[^.!?;\\n]+(?:[.!?;]+(?!\\d)|\\n|$)|[^\\n]+?(?:\\n|$)");
    // "." entre números (1.250) e "," decimal (35,90) não dividem.
    private static final Pattern FIM = Pattern.compile("(?:(?<!\\d)\\.+|\\.+(?!\\d)|[!?;\\n]+)");
    private static final Pattern CORTE = Pattern.compile("(?iu),(?!\\d)|\\s+(?:mas|por[eé]m|s[oó] que|entretanto|contudo|pois|porque|pq|ent[aã]o|por[- ]isso)\\s+(?!n[aã]o\\?)|\\s+e\\s+(?=(?:j[aá]|n[aã]o|nem|tamb[eé]m|preciso|precisamos|quero|queria|gostaria|pode|poderia|me|manda|mande|envia|envie|avisa|confirma|aguardo|estou|vou|o pagamento|a entrega|quanto|quando|qual|ainda)(?![\\p{L}]))|(?<=\\p{L})\\s+(?=j[aá] (?:aprovei|paguei|autorizei|recebi|fiz|mandei|enviei)(?![\\p{L}]))");

    static List<Oracao> dividir(String texto) {
        List<Oracao> out = new ArrayList<>(); String s = LINK.matcher(texto).replaceAll(" link "); int at = 0; java.util.regex.Matcher m = FIM.matcher(s);
        while (at <= s.length()) {
            boolean achou = m.find(at); String frase = s.substring(at, achou ? m.start() : s.length()); boolean q = achou && m.group().contains("?");
            String[] pedacos = CORTE.split(frase); List<Oracao> desta = new ArrayList<>();
            for (String p : pedacos) { String n = normal(p); if (!n.isEmpty()) desta.add(new Oracao(p.trim(), n, q)); }
            out.addAll(desta);
            if (!achou) break; at = m.end(); if (at >= s.length()) break;
        }
        return out;
    }

    private static final Pattern SUJEIRA = Pattern.compile("[^a-z0-9%:/$ ,.]+"), PONTO = Pattern.compile("(?<!\\d)[.,:]|[.,:](?!\\d)"), ESPACOS = Pattern.compile("\\s+"),
        REPETIDA = Pattern.compile("([a-z])\\1{2,}"), GAGUEIRA = Pattern.compile("\\b(?:ne|tipo assim|tipo|eh|hum+|ahn?|aham)\\b"), DUPLA = Pattern.compile("\\b([a-z]+)(?: \\1\\b)+");
    /** Sem acento, abreviações abertas, sem os tropeços da fala ("é... né", palavra repetida). */
    static String normal(String s) {
        String f = SUJEIRA.matcher(Text.fold(Text.tidy(s))).replaceAll(" "); f = PONTO.matcher(f).replaceAll(" "); f = REPETIDA.matcher(f).replaceAll("$1");
        StringBuilder b = new StringBuilder();
        for (String w : ESPACOS.split(f.trim())) { if (w.isEmpty()) continue; String v = ABREV.get(w); if (b.length() > 0) b.append(' '); b.append(v == null ? w : v); }
        String r = GAGUEIRA.matcher(b).replaceAll(" "); r = DUPLA.matcher(r).replaceAll("$1");
        return ESPACOS.matcher(r).replaceAll(" ").trim();
    }
}
