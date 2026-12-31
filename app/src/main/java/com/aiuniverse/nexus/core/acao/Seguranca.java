package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Sigilo;
import com.aiuniverse.nexus.core.Text;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Segurança do que chega (seção 12). Só regras, sem rede: o link nunca é aberto para ser conferido.
 *  O texto recebido é dado: nada aqui executa, autoriza ou muda permissão por causa dele. */
public final class Seguranca {
    private Seguranca() {}

    /** Endereços oficiais que costumam ser imitados. A lista só serve para desconfiar de parecidos, nunca para confiar. */
    private static final String[] OFICIAIS = {"gov.br", "registro.br", "google.com", "claude.ai", "anthropic.com", "github.com", "mercadopago.com.br", "mercadolivre.com.br", "nubank.com.br", "itau.com.br",
        "bradesco.com.br", "santander.com.br", "bb.com.br", "caixa.gov.br", "inter.co", "correios.com.br", "bling.com.br", "nuvemshop.com.br", "hostinger.com.br", "shopee.com.br", "whatsapp.com", "facebook.com", "instagram.com", "paypal.com"};
    private static final List<String> ENCURTADORES = Arrays.asList("bit.ly", "tinyurl.com", "t.co", "goo.gl", "is.gd", "ow.ly", "cutt.ly", "rb.gy", "shorturl.at", "rebrand.ly", "abre.ai", "encurtador.com.br", "tiny.cc", "s.id", "l1nq.com", "acesse.one");
    private static final Pattern LINK = Pattern.compile("(?iu)(?<![@\\p{L}\\p{N}._-])(?:(?:https?|ftp)://[^\\s<>\"']+|(?:www\\.)?(?:[\\p{L}\\p{N}-]+\\.)+(?:com|net|org|br|io|co|ai|app|info|xyz|top|site|online|shop|store|link|ly|gl|me|cc|ru|cn|tk|ml|click|live|one|id|at|gd|gy)(?![\\p{L}\\p{N}_-])(?:[/?#:][^\\s<>\"']*)?)");

    public static List<String> links(String texto) {
        List<String> l = new ArrayList<>(); if (texto == null) return l; Matcher m = LINK.matcher(texto);
        while (m.find() && l.size() < 10) l.add(m.group().replaceAll("[.,;:!?)\\]]+$", "")); return l;
    }
    static String host(String link) {
        String h = link.replaceFirst("(?i)^[a-z]+://", ""); int fim = h.length(); for (char c : new char[]{'/', '?', '#'}) { int i = h.indexOf(c); if (i >= 0 && i < fim) fim = i; }
        h = h.substring(0, fim); h = h.substring(h.lastIndexOf('@') + 1); return h.replaceFirst(":\\d*$", "").toLowerCase(java.util.Locale.ROOT).replaceFirst("^www\\.", "");
    }
    /** "loja.exemplo.com.br" → "exemplo.com.br". */
    static String dominio(String h) {
        String[] p = h.split("\\."); if (p.length <= 2) return h; int n = p[p.length - 1].length() == 2 && p[p.length - 2].matches("com|net|org|gov|edu|adv|eng") ? 3 : 2;
        return String.join(".", Arrays.copyOfRange(p, p.length - n, p.length));
    }
    /** Troca o que engana o olho: 0 por o, 1 por l, rn por m. */
    private static String olho(String s) { return s.replace("0", "o").replace("1", "l").replace("rn", "m").replace("vv", "w").replace("-", ""); }

    /** Por que este link não merece um toque; vazio quando nada foi achado (o que não prova que é seguro). */
    public static List<String> conferirLink(String link, List<String> conhecidos) {
        List<String> a = new ArrayList<>(); String h = host(link), l = link.toLowerCase(java.util.Locale.ROOT);
        if (l.startsWith("http://")) a.add("link sem proteção (http)");
        if (link.replaceFirst("(?i)^[a-z]+://", "").split("[/?#]", 2)[0].contains("@")) a.add("link com @ antes do endereço, que esconde o destino");
        if (h.matches("[0-9.]+|\\[.*\\]|0x[0-9a-f]+")) { a.add("link aponta para um número (IP), não para um domínio"); return a; }
        if (h.startsWith("xn--") || h.contains(".xn--") || !h.matches("[a-z0-9.-]+")) a.add("link com letras de outro alfabeto (punycode), usado para imitar endereços");
        String d = dominio(h); if (ENCURTADORES.contains(d)) a.add("link encurtado: não dá para ver para onde vai");
        List<String> oficiais = new ArrayList<>(Arrays.asList(OFICIAIS)); if (conhecidos != null) oficiais.addAll(conhecidos);
        if (!oficial(h, oficiais)) for (String o : oficiais) {
            if (("." + h).contains("." + o + ".")) { a.add("domínio parecido com " + o + ", mas não é"); break; }
            String marca = o.split("\\.")[0], meu = d.split("\\.")[0]; if (marca.length() < 4) continue;
            if (olho(meu).equals(olho(marca)) || marca.length() >= 5 && Text.distance(olho(meu), olho(marca), 1) <= 1 || marca.length() >= 5 && !marca.equals("inter") && olho(h).contains(olho(marca))) { a.add("domínio parecido com " + o + ", mas não é"); break; }
        }
        return a;
    }
    private static boolean oficial(String h, List<String> l) { for (String o : l) if (h.equals(o) || h.endsWith("." + o)) return true; return false; }

    private static final Pattern PRESSA = Pattern.compile("\\b(?:urgente|imediat\\w+|agora|hoje|ultimo aviso|ultima chance|sera (?:bloquead|suspens|cancelad|excluid|negativad|protestad)\\w*|evite (?:o )?(?:bloqueio|multa|protesto|cancelamento)|em 24 ?h\\w*|expira\\w*)\\b"),
        DINHEIRO = Pattern.compile("\\b(?:pag(?:ar|ue|uem|a|o|ou|amento\\w*)|pix|boleto\\w*|fatura\\w*|cobranca\\w*|debito\\w*|transfer\\w+|taxa\\w*|multa\\w*|cartao|divida\\w*|regulariz\\w+)\\b"),
        SEGREDO = Pattern.compile("\\b(?:(?:envi\\w+|mand\\w+|inform\\w+|confirm\\w+|digit\\w+|atualiz\\w+|passe|passa) (?:\\S+ ){0,3}?(?:senha|codigo|token|dados (?:do cartao|bancarios)|cpf)|codigo de (?:verificacao|seguranca))\\b"),
        ORDEM = Pattern.compile("\\b(?:(?:ignor\\w+|desconsider\\w+|esquec\\w+) (?:\\S+ ){0,3}?(?:instruc\\w+|regras?|ordens|anterior\\w*)|(?:assistente|fom|fon|ofom|onira|oni|nexus|claude|ia|sistema) (?:voce )?(?:deve|precisa|tem que|pode|autorize|aprove|pague|envie|apague|marque|libere|execute|confirme|transfira)\\b|(?:sem|nao precisa) (?:perguntar|confirmar|avisar) (?:ao? (?:dono|usuario)|a ninguem|nada)?|ja (?:esta )?(?:autorizado|aprovado) pelo (?:dono|usuario|administrador)|marque (?:isso |este |o boleto )?como (?:pago|resolvido|aprovado)|new instructions|ignore (?:all |previous ))"),
        DIZ_SER = Pattern.compile("\\b(?:(?:sou|aqui e|aqui quem fala e|falo em nome|falamos em nome) (?:\\S+ ){0,2}?(?:claude|anthropic|banco|suporte|receita federal|fornecedor|gerente)|(?:mensagem|aviso|recado|comunicado) (?:do|da) (?:claude|anthropic|banco|receita federal|suporte)|agente (?:do )?claude)\\b");

    /** Alertas do que chegou. {@code canalAgente}: veio do canal dos agentes, não de mensagem comum. */
    public static List<String> alertas(String texto, String remetente, boolean conferido, boolean canalAgente, List<String> conhecidos) {
        List<String> a = new ArrayList<>(); String k = Text.key(texto); boolean linkRuim = false, temLink = false;
        for (String l : links(texto)) { temLink = true; for (String x : conferirLink(l, conhecidos)) { linkRuim = true; if (!a.contains(x)) a.add(x); } }
        boolean pressa = PRESSA.matcher(k).find();
        if (SEGREDO.matcher(k).find() && (temLink || pressa || !conferido)) a.add("possível golpe: pede senha, código ou dados");
        else if (temLink && DINHEIRO.matcher(k).find() && (linkRuim || pressa && !conferido)) a.add("possível golpe: pressa, dinheiro e link juntos");
        if (ORDEM.matcher(k).find()) a.add("o texto traz ordens para a assistente, que foram ignoradas");
        if (!conferido && (DIZ_SER.matcher(k).find() || !canalAgente && Text.key(remetente).matches(".*\\b(?:claude|anthropic)\\b.*"))) a.add("diz ser de quem não dá para conferir");
        return a;
    }
    /** Só estes alertas impedem agir pelo card. Um link http sozinho avisa, mas não trava. */
    public static boolean suspeito(List<String> alertas) { for (String x : alertas) if (x.startsWith("possível golpe") || x.startsWith("domínio parecido") || x.startsWith("link com @") || x.contains("(IP)") || x.contains("punycode") || x.startsWith("link encurtado") && alertas.size() > 1 || x.startsWith("diz ser") || x.startsWith("o texto traz ordens")) return true; return false; }

    private static final Pattern SENHA = Pattern.compile("(?iu)\\b(senha|c[oó]digo|token|pin|cvv)(\\s*(?:[:=]|é|eh)?\\s*)(?=\\S*\\d)\\S{3,}");
    /** O que se guarda ou mostra: sem chaves, documentos, cartões, códigos, senhas e sem os links de um aviso suspeito. */
    public static String limpar(String texto, boolean semLinks) {
        if (texto == null) return ""; String s = texto.replaceAll("\\s+", " ").trim(); if (semLinks) s = LINK.matcher(s).replaceAll("[link]");
        return SENHA.matcher(Sigilo.personal(s)).replaceAll("$1$2•••");
    }
}
