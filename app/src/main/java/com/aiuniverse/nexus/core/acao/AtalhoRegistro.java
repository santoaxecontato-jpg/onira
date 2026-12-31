package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Text;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O caminho mais curto entre o aviso e a solução (resources/onira/acao/atalhos.tsv).
 * Endereço só sai da tabela conferida ou do que a pessoa cadastrou: nunca do texto recebido. Abrir não paga, não compra e não resolve.
 */
public final class AtalhoRegistro {
    public static final class Atalho {
        public final String tipo, chave, nome, url, caminho, passos, motivo, conferido;
        /** True quando foi a pessoa que cadastrou. */
        public final boolean daPessoa;
        Atalho(String tipo, String chave, String nome, String url, String caminho, String passos, String motivo, String conferido, boolean daPessoa) {
            this.tipo = tipo; this.chave = chave; this.nome = nome; this.url = url; this.caminho = caminho; this.passos = passos; this.motivo = motivo; this.conferido = conferido; this.daPessoa = daPessoa;
        }
    }
    public static final class Plano {
        public final Atalho atalho;
        /** O domínio do texto, quando o aviso é de domínio. */
        public String dominio = "";
        public final List<String> alertas = new ArrayList<>();
        Plano(Atalho a) { atalho = a; }
        public String efeito() { return atalho.url.isEmpty() ? "Não há página para abrir direto. Mostro o caminho." : "Abre " + atalho.url + ". Abrir não paga, não compra e não altera nada."; }
    }

    private static final Pattern LINK = Pattern.compile("(?i)\\bhttps?://[^\\s<>\"]+|\\bwww\\.[^\\s<>\"]+|\\b(?:[a-z0-9-]+\\.)+[a-z]{2,}/[^\\s<>\"]*");
    private static final Pattern DOMINIO = Pattern.compile("(?i)(?<![@\\w.-])(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+(?:com\\.br|net\\.br|org\\.br|br|com|net|org|store|shop|online|site|app|io)(?![\\w-]|\\.\\w)");

    private final List<Atalho> tabela = new ArrayList<>(), pessoa = new ArrayList<>();

    public AtalhoRegistro(String tsv) {
        for (String l : tsv.split("\n")) {
            if (l.startsWith("#") || l.trim().isEmpty()) continue; String[] c = l.split("\t", -1); if (c.length != 8) throw new IllegalArgumentException("linha de atalho com " + c.length + " colunas: " + c[0]);
            tabela.add(new Atalho(c[0], Text.fold(c[1]), c[2], c[3].trim(), c[4], c[5], c[6], c[7].trim(), false));
        }
    }
    public static AtalhoRegistro padrao() {
        try (InputStream in = AtalhoRegistro.class.getResourceAsStream("/onira/acao/atalhos.tsv")) {
            if (in == null) return new AtalhoRegistro(""); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[4096]; for (int n; (n = in.read(x)) > 0;) b.write(x, 0, n);
            return new AtalhoRegistro(new String(b.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException e) { return new AtalhoRegistro(""); }
    }
    public List<Atalho> todos() { return new ArrayList<>(tabela); }

    /** Um endereço que a pessoa digitou. {@code chave}: o domínio ou o nome do fornecedor. Só https, sem usuário embutido. */
    public boolean cadastrar(String tipo, String chave, String url) {
        String k = Text.fold(chave.trim()); if (k.length() < 3 || host(url).isEmpty() || !url.startsWith("https://")) return false;
        pessoa.add(0, new Atalho(tipo, k, chave.trim(), url, "", "", "", "", true)); return true;
    }

    /** O caminho para este aviso. Null quando não há nada registrado para o tipo. */
    public Plano plano(String tipo, String texto) {
        String t = Text.fold(texto == null ? "" : texto); String dominio = "";
        if (tipo.equals("dominio")) { Matcher m = DOMINIO.matcher(LINK.matcher(t).replaceAll(" ")); while (m.find()) if (!oficial(m.group())) { dominio = m.group(); break; } }
        Atalho achado = null;
        for (Atalho a : pessoa) if (achado == null && a.tipo.equals(tipo) && (t.contains(a.chave))) achado = a;
        for (Atalho a : tabela) if (achado == null && a.tipo.equals(tipo) && !a.chave.equals("*") && !a.chave.startsWith(".") && contem(t, a.chave)) achado = a;
        for (Atalho a : tabela) if (achado == null && a.tipo.equals(tipo) && a.chave.startsWith(".") && dominio.endsWith(a.chave)) achado = a;
        for (Atalho a : tabela) if (achado == null && a.tipo.equals(tipo) && a.chave.equals("*")) achado = a;
        if (achado == null) return null;
        Plano p = new Plano(achado); p.dominio = dominio; p.alertas.addAll(suspeitos(texto));
        if (achado.chave.startsWith(".")) p.alertas.add("sugeri pelo final do domínio; se você o registrou por uma revenda, cadastre o endereço dela");
        return p;
    }
    private static boolean contem(String t, String chaves) { for (String k : chaves.split(";")) if (Pattern.compile("(?<![a-z0-9])" + Pattern.quote(k) + "(?![a-z0-9])").matcher(t).find()) return true; return false; }

    /** Links do texto que não são de um endereço oficial nem cadastrado. A ONIRA não os abre por atalho. */
    public List<String> suspeitos(String texto) {
        List<String> l = new ArrayList<>(); if (texto == null) return l;
        Matcher m = LINK.matcher(texto); while (m.find()) { String u = m.group().replaceAll("[).,;!?]+$", ""), h = host(u.matches("(?i)https?://.*") ? u : "https://" + u); if (h.isEmpty() || !oficial(h)) l.add("link não conferido, não vou abrir: " + (h.isEmpty() ? "endereço disfarçado" : h)); }
        return l;
    }
    /** Só https de um domínio da tabela conferida ou cadastrado pela pessoa. É a última conferência antes de abrir. */
    public boolean permitido(String url) { if (url == null || !url.startsWith("https://")) return false; String h = host(url); return !h.isEmpty() && oficial(h); }
    private boolean oficial(String h) {
        List<Atalho> a = new ArrayList<>(tabela); a.addAll(pessoa);
        for (Atalho x : a) { String o = host(x.url); if (o.startsWith("www.")) o = o.substring(4); if (!o.isEmpty() && (h.equals(o) || h.endsWith("." + o))) return true; }
        return false;
    }
    /** "" quando o endereço não é simples: com usuário antes de @, porta, letras de outro alfabeto ou punycode. */
    static String host(String url) {
        try { URI u = new URI(url); String h = u.getHost(); if (h == null || u.getUserInfo() != null || u.getPort() != -1 || h.contains("xn--")) return ""; return h.toLowerCase(Locale.ROOT); }
        catch (URISyntaxException e) { return ""; }
    }

    /** Depois de abrir: o estado não muda para resolvido. */
    public static void aberto(Evento e, Plano p) {
        if (e.estado == Evento.Estado.NOVO) e.estado = Evento.Estado.PENDENTE;
        e.evidencia = "Abri " + p.atalho.nome + ". " + (p.atalho.tipo.equals("boleto") || p.atalho.tipo.equals("dominio") ? "Pagamento não confirmado." : "Nada confirmado ainda.");
    }
}
