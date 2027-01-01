package com.aiuniverse.nexus.core;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Making pictures and videos: the clear request that needs no model to choose the tool, and the real reason said when it does not work.
 *  Only rules, no network. NVIDIA pages read on 31/12/2026: build.nvidia.com/black-forest-labs/flux-3-image-klein says the free endpoint is not
 *  available; build.nvidia.com/nvidia/cosmos3-nano says it is. */
public final class Criacao {
    private Criacao() {}
    public static final class Pedido {
        public final String ferramenta, descricao, formato; public final int segundos;
        Pedido(String f, String d, String forma, int s) { ferramenta = f; descricao = d; formato = forma; segundos = s; }
    }
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern ASK = Pattern.compile("^(?:(?:ei|oi|ok|fom|fon|ofom|oni|onira|nexus)[,!]? +)*(?:(?:por favor|voc[eê] (?:pode|consegue)|pode|consegue),? +)?(?:me +)?"
            + "(crie|cria|criar|gere|gera|gerar|fa[cç]a|faz|fazer|desenhe|desenha|desenhar|quero)(?: +(?:para|pra) mim)? +(.+)$", FLAGS);
    private static final Pattern WHAT = Pattern.compile("^(?:(?:um|uma) +(?:(?:nova?|bel[ao]|linda?|curto) +)?)(imagem|foto|desenho|ilustra[cç][aã]o|arte|logo|logotipo|v[ií]deo)(?![\\p{L}])(.*)$", FLAGS);
    /** Words that point at something said before, or at more work after the picture: those go to a model, which has the conversation. */
    private static final Pattern CONTEXT = Pattern.compile("(?<![\\p{L}])(?:isso|disso|disto|nisso|dele|dela|deles|delas|daquil[oa]|daquel[ea]|ess[ea]s?|est[ea]s?|dess[ea]s?|dest[ea]s?|anterior|mesm[oa]s?|acima|anexos?|meus?|minhas?|noss[oa]s?|a partir|falei|falamos|conversamos|mandei|depois"
            + "|e (?:envie|envia|mande|manda|poste|posta|publique|publica|salve|salva|coloque|coloca|abra|abre))(?![\\p{L}])", FLAGS);
    /** A request such as "faça uma imagem de um gato"; null for anything that is not plainly that. */
    public static Pedido ler(String said) {
        if (said == null || said.length() > 600) return null; Matcher m = ASK.matcher(said.trim().replaceAll("\\s+", " ").replaceFirst("[.!?]+$", "")); if (!m.matches()) return null;
        String verb = m.group(1).toLowerCase(Locale.ROOT), rest = m.group(2); Matcher w = WHAT.matcher(rest); String noun = "", d;
        if (w.matches()) { noun = w.group(1).toLowerCase(Locale.ROOT); d = w.group(2); }
        else if (verb.startsWith("desenh") && rest.matches("(?i)(?:um|uma) +.+")) d = rest;
        else return null;
        boolean video = noun.startsWith("v");
        // "quero um vídeo de gatos" asks to watch one, and "faz uma foto" may mean the camera.
        if (verb.equals("quero") && video || noun.equals("foto") && !verb.matches("cri.*|ger.*")) return null;
        String forma = d.matches("(?i).*\\bhorizontal\\b.*") ? "horizontal" : d.matches("(?i).*\\bvertical\\b.*") ? "vertical" : "";
        Matcher s = Pattern.compile("(\\d{1,2}) *segundos?", FLAGS).matcher(d); int seg = 4; if (video && s.find()) { seg = Math.max(2, Math.min(8, Integer.parseInt(s.group(1)))); d = d.substring(0, s.start()) + d.substring(s.end()); }
        d = d.replaceAll("(?i)(?:(?:no|em) formato +)?\\b(?:horizontal|vertical|quadrad[ao])\\b", " ").replaceAll("\\s+", " ").trim().replaceFirst("(?i)^(?:(?:de|com|sobre|mostrando)\\s+)+", "").trim();
        if (d.length() < 3 || d.matches("(?i)(?:de|com|sobre|para|pra|por ia)") || CONTEXT.matcher(d).find()) return null;
        if (noun.startsWith("logo") || noun.equals("desenho") || noun.startsWith("ilustra") || noun.equals("arte")) d = noun + ": " + d;
        return new Pedido(video ? "criar_video" : "criar_imagem", d, forma, seg);
    }

    /** Vision models of Groq, in order of preference, for photos when Gemini cannot answer. */
    public static final String[] VISAO_GROQ = {"qwen/qwen3.8-27b"};

    /** What an error number of NVIDIA means. The words are also what {@link Fallback#tipo} reads. */
    public static String erroNvidia(int code, String oQue) {
        if (code == 401 || code == 403) return "sua chave da NVIDIA não tem acesso ao modelo de " + oQue + "; abra a página do modelo e aceite o uso";
        if (code == 402 || code == 429) return "limite gratuito da NVIDIA atingido; tente mais tarde";
        if (code == 404 || code == 410) return "o modelo de " + oQue + " da NVIDIA não está disponível para a sua chave: saiu do ar ou não é mais gratuito (erro " + code + ")";
        if (code == 422) return "o pedido foi recusado pelo filtro de conteúdo ou pelo formato";
        if (code == 202) return "a NVIDIA demorou demais para entregar o " + oQue;
        return "a NVIDIA respondeu com erro " + code;
    }
    public static final String SEM_IMAGEM = "Falta conectar quem cria imagens. Em Ajustes, adicione a Cloudflare Workers AI (grátis todo dia, com Account ID e API Token). A NVIDIA também serve, se a sua chave ainda tiver o modelo de imagem.";
    public static final String SEM_VIDEO = "Para fazer vídeo, conecte em Ajustes a Cloudflare Workers AI (grátis todo dia, crio as imagens e monto o vídeo no tablet) ou a NVIDIA (vídeo de teste).";
    /** After a picture did not come out: says what would give a second way, when there is none yet. */
    public static String comSaida(String motivo, boolean cloudflarePronta) {
        return cloudflarePronta ? motivo : motivo + " Para ter outra saída grátis, adicione a Cloudflare Workers AI em Ajustes.";
    }
    /** The whole reason, as the person should read it: without the internal mark of a missing permission. */
    public static String motivo(Throwable e) {
        if (e instanceof java.net.UnknownHostException) return "Sem conexão com a internet.";
        if (e instanceof java.net.SocketTimeoutException) return "O serviço demorou demais para responder.";
        String m = e == null || e.getMessage() == null ? "Falha de conexão." : e.getMessage().replaceFirst("^PERMISSAO: ", "");
        return m.isEmpty() ? "Falha de conexão." : Character.toUpperCase(m.charAt(0)) + m.substring(1);
    }
}
