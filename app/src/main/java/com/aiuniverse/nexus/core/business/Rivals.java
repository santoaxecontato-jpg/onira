package com.aiuniverse.nexus.core.business;

import com.aiuniverse.nexus.core.Etapa;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Pesquisa;
import com.aiuniverse.nexus.core.Text;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Buscar concorrentes": reads the Business DNA, finds regional competitors on OpenStreetMap (Nominatim to place the city,
 * Overpass for shops of the same kind within the radius) and references on the web (Tavily, else Gemini with Google Search),
 * compares them with the company in 14 points and turns the gaps into a plan. Counting, distances, sorting and priorities are
 * done here; an outside model only writes an optional summary, from public data, never the company's numbers.
 * Nothing is invented: a point without data says so, and each statement is "verificada", "estimada", "hipótese" or "sem dado".
 */
public final class Rivals {
    /** What the tablet gives. Keys are read at the moment of the search, so a key typed later is used at once. */
    public interface Fontes {
        Pesquisa.Rede rede();
        String tavily();
        String gemini();
        /** A short text written by an outside model from {@code pedido}; "" when there is none. */
        String escrever(String pedido) throws IOException;
    }
    public static final int RAIO = 100, RAIO_MAX = 300, VERSOES = 5, REGIONAIS = 15, NACIONAIS = 8;
    /** Seconds between two searches of the same company: no bursts on the free services. */
    static final long PAUSA_S = 120;
    public static final String NOMINATIM = "https://nominatim.openstreetmap.org/search", OVERPASS = "https://overpass-api.de/api/interpreter";
    /** Words of the niche → OpenStreetMap tags and how to say them. A niche without a clear tag is not searched on the map, and that is said. */
    static final String[][] TIPOS = {
        {"religios|umbanda|candomble|esoter|orixa|\\baxe\\b|vela|incenso|santeria|terreiro", "shop=religion|shop=esoteric", "lojas de artigos religiosos e esotéricos"},
        {"padaria|\\bpaes?\\b|confeitar|doceria|bolo", "shop=bakery|shop=pastry|shop=confectionery", "padarias e confeitarias"},
        {"roupa|moda|vestuario|confeccao|boutique|lingerie", "shop=clothes|shop=boutique|shop=fashion", "lojas de roupa"},
        {"calcado|sapato|tenis", "shop=shoes", "lojas de calçados"},
        {"cosmetic|maquiagem|perfum|beleza", "shop=cosmetics|shop=beauty|shop=perfumery", "lojas de cosméticos e beleza"},
        {"cabeleir|salao|barbear|barbearia", "shop=hairdresser", "salões e barbearias"},
        {"restaurante|lanchonete|hamburgu|pizza|comida", "amenity=restaurant|amenity=fast_food", "restaurantes e lanchonetes"},
        {"cafeteria|\\bcafe\\b", "amenity=cafe", "cafeterias"},
        {"supermercado|mercearia|mercadinho", "shop=supermarket|shop=convenience", "mercados"},
        {"\\bpet\\b|racao|animais", "shop=pet", "pet shops"},
        {"farmacia|drogaria", "amenity=pharmacy|shop=chemist", "farmácias"},
        {"livr", "shop=books", "livrarias"},
        {"brinquedo", "shop=toys", "lojas de brinquedos"},
        {"eletronic|celular|informatica", "shop=electronics|shop=mobile_phone|shop=computer", "lojas de eletrônicos"},
        {"movel|moveis|decorac", "shop=furniture|shop=interior_decoration", "lojas de móveis e decoração"},
        {"joia|bijuteria|semijoia", "shop=jewelry", "joalherias"},
        {"floricultura|\\bflores?\\b|plantas", "shop=florist|shop=garden_centre", "floriculturas"},
        {"artesanato|presente|souvenir", "shop=gift|shop=craft", "lojas de presentes e artesanato"},
        {"academia|fitness|musculacao", "leisure=fitness_centre", "academias"},
        {"otica|oculos", "shop=optician", "óticas"},
        {"construcao|ferragem|ferramenta", "shop=hardware|shop=doityourself", "lojas de material de construção"}};
    /** Sites that list or sell for many sellers: they are a sales channel, not a competitor. */
    static final List<String> CANAIS = Arrays.asList("mercadolivre", "shopee", "amazon", "magazineluiza", "magalu", "olx", "americanas", "aliexpress", "shein", "elo7", "enjoei", "casasbahia", "submarino");
    /** Pages that are not a business: encyclopedia, news, video, government, complaints, lists of places. */
    static final List<String> FORA = Arrays.asList("wikipedia.org", "youtube.com", "gov.br", "jusbrasil", "reclameaqui", "g1.globo.com", "uol.com.br", "news.google", "tripadvisor", "guiamais", "apontador", "telelistas", "econodata", "cnpj", "vertexaisearch");

    private final Fontes fontes; private final Etapa.Ouvinte ouvinte; private final String tarefa; private final java.util.function.LongSupplier relogio;
    public Rivals(Fontes f, Etapa.Ouvinte o, String tarefa, java.util.function.LongSupplier relogio) { fontes = f; ouvinte = o; this.tarefa = tarefa; this.relogio = relogio; }
    private void conta(Etapa.Tipo t, String texto, String ferramenta, Etapa.Falha f) { if (ouvinte != null) try { ouvinte.etapa(new Etapa(tarefa, t, texto, ferramenta, t == Etapa.Tipo.FERRAMENTA ? 1 : 0, -1, f, relogio == null ? System.currentTimeMillis() : relogio.getAsLong())); } catch (RuntimeException e) { /* the screen never stops the search */ } }

    /* ================= the profile ================= */
    /** Fields of the DNA this command uses, in the order shown on the screen. */
    public static final String[][] PERFIL = {{"segmento", "Segmento"}, {"nicho", "Nicho"}, {"produtos", "Produtos e serviços"}, {"localizacao", "Cidade ou região comercial"}, {"atuacao", "Área de atuação"}, {"formato", "Digital ou físico"}, {"publico", "Público"}, {"modelo", "Modelo de negócio"}, {"canais_venda", "Canais de venda"}, {"canais_atendimento", "Canais de atendimento"}, {"metas", "Objetivos"}, {"posicionamento", "Posicionamento"}, {"diferencial", "Diferencial"}, {"concorrentes", "Concorrentes já conhecidos"}};
    public static List<Object> perfil(Company c) { List<Object> l = new ArrayList<>(); for (String[] f : PERFIL) { Map<String,Object> m = new LinkedHashMap<>(); m.put("campo", f[0]); m.put("rotulo", f[1]); m.put("valor", c.dna(f[0])); m.put("estado", c.certainty(f[0])); l.add(m); } return l; }
    /** Sells only on the internet: the map does not apply, the market does. */
    static boolean digital(Company c) { String f = Text.key(c.dna("formato") + " " + c.dna("segmento")); return f.matches(".*\\b(?:internet|online|on line|digital|virtual|e ?commerce|site)\\b.*") && !f.matches(".*\\b(?:fisic\\w*|ambos|dois|presencial|balcao)\\b.*"); }
    /** What the search is about, most precise first. */
    static String termo(Company c) { for (String k : new String[]{"nicho", "produtos", "segmento"}) { String v = c.dna(k).split("[;,.\\n]")[0].trim(); if (v.length() >= 3) return v.length() > 60 ? v.substring(0, 60) : v; } return ""; }
    static String cidade(Company c) { String v = c.dna("localizacao").trim(); return v.length() > 80 ? v.substring(0, 80) : v; }
    /** Only what is indispensable, at most two questions. */
    public static List<String> falta(Company c) {
        List<String> l = new ArrayList<>(); if (termo(c).isEmpty()) l.add("O que a " + c.name() + " vende? Diga: anote no cadastro da " + c.name() + ": nicho é, e o nicho.");
        if (!digital(c) && cidade(c).isEmpty()) l.add("Em que cidade a " + c.name() + " vende? Diga: anote no cadastro da " + c.name() + ": cidade é, e a cidade. Se vende só pela internet, diga: formato é só internet.");
        return l;
    }
    /** OpenStreetMap tags for this company, or empty. */
    static String[] tipo(Company c) { String t = " " + Text.key(c.dna("nicho") + " " + c.dna("produtos") + " " + c.dna("segmento")) + " "; for (String[] x : TIPOS) if (Pattern.compile(x[0]).matcher(t).find()) return x; return null; }
    /** Where the web search looks: the city, or the market of a digital business. */
    static String mercado(Company c) { String a = c.dna("atuacao").trim(); if (digital(c)) return a.isEmpty() || Text.key(a).matches(".*\\b(?:brasil|nacional|todo o pais)\\b.*") ? "Brasil" : a; return cidade(c); }

    /** The search adds the public profile of the company to a question about it. Never numbers. Null when it is not about a company. */
    public static String[] contexto(Books books, String consulta) {
        String k = Text.key(consulta); Company c = books.named(k); List<Company> all = books.all();
        if (c == null && all.size() == 1 && k.matches(".*\\b(?:minha empresa|meu negocio|minha loja|nossa loja|nossa empresa|concorrent\\w*|fornecedor\\w*|preco de mercado|precos de mercado|tendencias?|meu segmento|meu nicho|meus clientes|meu publico)\\b.*")) c = all.get(0);
        if (c == null) return null; List<String> p = new ArrayList<>(); String t = termo(c), m = mercado(c); if (!t.isEmpty() && !k.contains(Text.key(t))) p.add(t); if (!m.isEmpty() && !k.contains(Text.key(m))) p.add(m); if (p.isEmpty()) return null;
        return new String[]{consulta + " (" + String.join(", ", p) + ")", "Usei o perfil de " + c.name() + ": " + String.join(", ", p) + ". Nenhum número da empresa foi enviado."};
    }

    /* ================= formats of the outside services ================= */
    /** Nominatim search, one result, in Brazil (operations.osmfoundation.org/policies/nominatim: 1 request per second at most, identified app, cache). */
    static String urlLugar(String cidade) { return NOMINATIM + "?format=jsonv2&limit=1&countrycodes=br&accept-language=pt-BR&q=" + Pesquisa.enc(cidade); }
    static double[] lerLugar(String json) { Object o; try { o = Json.parse(json); } catch (RuntimeException e) { return null; } List<Object> l = Json.list(o); if (l.isEmpty()) return null; Map<String,Object> m = Json.map(l.get(0)); try { return new double[]{Double.parseDouble(Json.str(m.get("lat"))), Double.parseDouble(Json.str(m.get("lon")))}; } catch (NumberFormatException e) { return null; } }
    /** One Overpass query with every tag of the kind, nodes, ways and relations, with their centre. */
    static String consultaMapa(String[] tipo, double lat, double lon, int raioKm) {
        StringBuilder q = new StringBuilder("[out:json][timeout:25];("); String at = String.format(Locale.ROOT, "(around:%d,%.5f,%.5f)", raioKm * 1000, lat, lon);
        for (String t : tipo[1].split("\\|")) { String[] kv = t.split("="); q.append("nwr[\"").append(kv[0]).append("\"=\"").append(kv[1]).append("\"]").append(at).append(';'); }
        return q.append(");out center 120;").toString();
    }
    static String urlMapa(String consulta) { return OVERPASS + "?data=" + Pesquisa.enc(consulta); }
    /** Shops with a name, within the radius, nearest first; the company itself and repeats are left out. */
    static List<Map<String,Object>> lerMapa(String json, double lat, double lon, int raioKm, String proprio, String quando) {
        Map<String,Object> o = Json.object(json); List<Map<String,Object>> l = new ArrayList<>(); if (o == null) return null; Set<String> seen = new LinkedHashSet<>(); String me = Company.slug(proprio);
        for (Object x : Json.list(o.get("elements"))) {
            Map<String,Object> e = Json.map(x), tags = Json.map(e.get("tags")), at = e.get("lat") != null ? e : Json.map(e.get("center")); String nome = Pesquisa.limpa(Json.str(tags.get("name")), 80); if (nome.isEmpty() || at.get("lat") == null) continue;
            double la = ((Number) at.get("lat")).doubleValue(), lo = ((Number) at.get("lon")).doubleValue(), d = km(lat, lon, la, lo); String id = Company.slug(nome); if (d > raioKm || id.isEmpty() || !me.isEmpty() && (id.contains(me) || me.contains(id))) continue;
            if (!seen.add(id + "|" + Math.round(la * 100) + "|" + Math.round(lo * 100))) continue;
            Map<String,Object> m = new LinkedHashMap<>(); m.put("id", id); m.put("nome", nome); m.put("lat", la); m.put("lon", lo); m.put("km", Math.round(d * 10) / 10.0);
            String site = first(tags, "website", "contact:website", "url"); if (site.matches("(?i)https?://[^\\s\"<>]{3,200}")) m.put("site", site); else if (site.matches("(?i)(?:www\\.)?[a-z0-9-]+(?:\\.[a-z0-9-]+)+(?:/\\S*)?")) m.put("site", "https://" + site);
            String social = first(tags, "contact:instagram", "contact:facebook", "instagram", "facebook"); if (!social.isEmpty()) m.put("rede_social", Pesquisa.limpa(social, 120));
            if (!first(tags, "opening_hours").isEmpty()) m.put("horario", Pesquisa.limpa(first(tags, "opening_hours"), 120));
            if (!first(tags, "phone", "contact:phone", "contact:whatsapp").isEmpty()) m.put("telefone_publico", true);
            String rua = first(tags, "addr:street"), num = first(tags, "addr:housenumber"), cid = first(tags, "addr:city"); String end = (rua + (num.isEmpty() ? "" : ", " + num) + (cid.isEmpty() ? "" : " · " + cid)).trim(); if (!end.isEmpty()) m.put("endereco", Pesquisa.limpa(end, 140));
            m.put("tipo", first(tags, "shop", "amenity", "leisure")); String type = Json.str(e.get("type")); m.put("fonte", "OpenStreetMap"); m.put("fonte_url", "https://www.openstreetmap.org/" + (type.matches("node|way|relation") ? type : "node") + "/" + Json.str(e.get("id")));
            m.put("mapa", String.format(Locale.ROOT, "https://www.openstreetmap.org/?mlat=%.5f&mlon=%.5f#map=17/%.5f/%.5f", la, lo, la, lo)); m.put("marca", "verificada"); m.put("em", quando);
            l.add(m);
        }
        l.sort((a, b) -> Double.compare((Double) a.get("km"), (Double) b.get("km"))); return l.size() > REGIONAIS ? new ArrayList<>(l.subList(0, REGIONAIS)) : l;
    }
    private static String first(Map<String,Object> t, String... k) { for (String x : k) { String v = Json.str(t.get(x)).trim(); if (!v.isEmpty()) return v; } return ""; }
    /** Great-circle distance in km. */
    static double km(double a, double b, double c, double d) { double r = Math.PI / 180, x = Math.sin((c - a) * r / 2), y = Math.sin((d - b) * r / 2), h = x * x + Math.cos(a * r) * Math.cos(c * r) * y * y; return 12742 * Math.asin(Math.min(1, Math.sqrt(h))); }
    static String dominio(String url) { Matcher m = Pattern.compile("^https?://(?:www\\.)?([^/:?#]+)").matcher(url == null ? "" : url.toLowerCase(Locale.ROOT)); return m.find() ? m.group(1) : ""; }
    /** A rating written on the page itself ("4,8 estrelas", "4.7/5"), with how many reviews when said. Never estimated. */
    static Map<String,Object> nota(String texto, String url) {
        Matcher m = Pattern.compile("(?i)\\b([1-5][.,]\\d)\\s*(?:estrelas|/\\s*5|de 5)\\b(?:[^0-9]{0,40}?(\\d{1,3}(?:[.]\\d{3})*|\\d+)\\s*(?:avalia\\w*|opini\\w*|reviews?))?").matcher(texto); if (!m.find()) return null;
        Map<String,Object> n = new LinkedHashMap<>(); n.put("valor", Double.parseDouble(m.group(1).replace(',', '.'))); if (m.group(2) != null) n.put("avaliacoes", Long.parseLong(m.group(2).replace(".", ""))); n.put("fonte", url); n.put("marca", "verificada"); n.put("como", "escrita no trecho da página; não é a nota do Google Perfil, a menos que a página seja dele"); return n;
    }

    /* ================= the search ================= */
    public static final class Saida { public String texto = ""; public Map<String,Object> versao; public boolean nova; }

    /** Runs the whole command on {@code c} (a copy: the caller saves it). @param raioKm 0 for the default */
    public Saida buscar(Company c, int raioKm, LocalDateTime agora) {
        Saida s = new Saida(); int raio = raioKm <= 0 ? RAIO : Math.min(RAIO_MAX, raioKm); Map<String,Object> mem = c.part("concorrencia"); List<Object> versoes = Json.list(mem.get("versoes"));
        conta(Etapa.Tipo.INICIO, "Buscando concorrentes de " + c.name() + ".", "", null);
        conta(Etapa.Tipo.ETAPA, "Lendo o perfil da empresa.", "", null);
        List<String> f = falta(c); if (!f.isEmpty()) { conta(Etapa.Tipo.AUTORIZACAO, f.get(0), "", Etapa.Falha.CONFIGURACAO); s.texto = "SEM_DADOS: " + String.join(" ", f); return s; }
        Map<String,Object> last = versoes.isEmpty() ? null : Json.map(versoes.get(versoes.size() - 1));
        if (last != null && Json.num(last.get("raio_km")) == raio && within(Json.str(last.get("em")), agora, PAUSA_S)) { s.versao = last; s.texto = "Fiz essa busca há menos de dois minutos; mostro o mesmo resultado para não sobrecarregar as fontes gratuitas. " + Json.str(last.get("resumo")); conta(Etapa.Tipo.CONCLUIDO, "Resultado recente reaproveitado.", "", null); return s; }
        String quando = agora.withNano(0).toString(), termo = termo(c), mercado = mercado(c); boolean dig = digital(c); String[] tipo = tipo(c);
        Map<String,Object> v = new LinkedHashMap<>(); List<Object> fontesUsadas = new ArrayList<>(), avisos = new ArrayList<>(), criterios = new ArrayList<>(); v.put("versao", versoes.isEmpty() ? 1L : Json.num(last.get("versao")) + 1); v.put("em", quando); v.put("raio_km", (long) raio); v.put("termo", termo); v.put("mercado", mercado); v.put("digital", dig);
        List<Map<String,Object>> regionais = new ArrayList<>(); Map<String,Object> centro = null;
        Pesquisa.Rede rede = fontes.rede();

        /* ---- regional, on the map ---- */
        if (dig) { avisos.add("Negócio só digital: não há mapa regional; a busca olha o mercado onde vende (" + mercado + ")."); conta(Etapa.Tipo.ETAPA, "Negócio digital: sem busca no mapa.", "", null); }
        else {
            criterios.add("Regionais: lugares com nome cadastrados no OpenStreetMap como " + (tipo == null ? "o mesmo tipo de loja" : tipo[2]) + ", até " + raio + " km de " + mercado + ", do mais perto ao mais longe, no máximo " + REGIONAIS + "; a própria empresa fica de fora.");
            Map<String,Object> geo = Json.map(mem.get("geo")); double[] p = null;
            if (Text.key(Json.str(geo.get("cidade"))).equals(Text.key(mercado)) && geo.get("lat") instanceof Number) p = new double[]{((Number) geo.get("lat")).doubleValue(), ((Number) geo.get("lon")).doubleValue()};
            else { conta(Etapa.Tipo.FERRAMENTA, "Localizando " + mercado + " no OpenStreetMap.", "Nominatim", null);
                try { Pesquisa.Resposta r = rede.chamar(urlLugar(mercado), null, null); if (r.codigo == 200) p = lerLugar(r.texto); else { avisos.add("O OpenStreetMap não localizou a cidade (" + r.codigo + ")."); conta(Etapa.Tipo.FALHA, "O OpenStreetMap respondeu " + r.codigo + ".", "Nominatim", r.codigo == 429 ? Etapa.Falha.LIMITE : Etapa.Falha.TEMPORARIA); } }
                catch (IOException e) { Etapa.Falha x = Pesquisa.falhaRede(e); avisos.add(x == Etapa.Falha.SEM_INTERNET ? "Sem internet." : "O OpenStreetMap não respondeu."); conta(Etapa.Tipo.FALHA, "O OpenStreetMap não respondeu.", "Nominatim", x); if (x == Etapa.Falha.SEM_INTERNET) { s.texto = "SEM_DADOS: O tablet está sem internet; nenhuma fonte resolve isso agora."; conta(Etapa.Tipo.DESISTENCIA, "Sem internet.", "", x); return s; } }
                if (p == null && avisos.isEmpty()) avisos.add("O OpenStreetMap não encontrou \"" + mercado + "\". Confira a cidade no cadastro.");
                if (p != null) { geo = new LinkedHashMap<>(); geo.put("cidade", mercado); geo.put("lat", p[0]); geo.put("lon", p[1]); geo.put("em", quando); mem.put("geo", geo); fontesUsadas.add(fonte("OpenStreetMap Nominatim", "https://nominatim.openstreetmap.org/", quando)); } }
            if (p != null) { centro = new LinkedHashMap<>(); centro.put("lat", p[0]); centro.put("lon", p[1]); centro.put("nome", mercado); }
            if (p != null && tipo == null) avisos.add("O OpenStreetMap não tem uma categoria clara para \"" + termo + "\"; os regionais vêm só da busca na web.");
            if (p != null && tipo != null) { conta(Etapa.Tipo.FERRAMENTA, "Procurando " + tipo[2] + " num raio de " + raio + " km.", "Overpass", null);
                try { Pesquisa.Resposta r = rede.chamar(urlMapa(consultaMapa(tipo, p[0], p[1], raio)), null, null);
                    if (r.codigo == 200) { List<Map<String,Object>> l = lerMapa(r.texto, p[0], p[1], raio, c.name(), quando); if (l == null) avisos.add("O mapa respondeu num formato inesperado."); else { regionais.addAll(l); fontesUsadas.add(fonte("OpenStreetMap (Overpass API)", "https://www.openstreetmap.org/copyright", quando)); } }
                    else { Etapa.Falha x = r.codigo == 429 ? Etapa.Falha.LIMITE : r.codigo == 504 ? Etapa.Falha.INDISPONIVEL : Etapa.Falha.TEMPORARIA; avisos.add("O mapa (Overpass) respondeu " + r.codigo + (r.codigo == 429 || r.codigo == 504 ? ", servidor cheio; tente mais tarde" : "") + "."); conta(Etapa.Tipo.FALHA, "O mapa respondeu " + r.codigo + ".", "Overpass", x); } }
                catch (IOException e) { avisos.add("O mapa (Overpass) não respondeu."); conta(Etapa.Tipo.FALHA, "O mapa não respondeu.", "Overpass", Pesquisa.falhaRede(e)); } }
        }
        /* ---- on the web: regional pages and national references ---- */
        String tav = fontes.tavily(), gem = fontes.gemini(); List<Map<String,Object>> nacionais = new ArrayList<>(), web = new ArrayList<>(); int canais = 0; Set<String> canaisVistos = new LinkedHashSet<>(); Map<String,String> porSite = new LinkedHashMap<>();
        if (tav.isEmpty() && gem.isEmpty()) avisos.add("Sem chave da Tavily ou do Gemini em Ajustes: não procurei sites nem referências nacionais.");
        else {
            criterios.add("Na web: resultados da busca por \"" + termo + "\"; um site por domínio; marketplaces, redes de anúncios, notícias, enciclopédia, governo e listas de empresas não contam como concorrente, só como sinal de canal.");
            criterios.add("Referências nacionais: a ordem de relevância da própria busca, não o número de seguidores; no máximo " + NACIONAIS + ".");
            for (int q = 0; q < 2; q++) {
                if (q == 0 && dig) continue; String consulta = q == 0 ? termo + " em " + mercado : "melhores lojas de " + termo + (dig ? " online" : "") + " no Brasil";
                Pesquisa.Pedido ped = new Pesquisa.Pedido(consulta); ped.pais = "brazil"; ped.maximo = 10; ped.resumo = false; ped.basica = false;
                Pesquisa.Resultado r = new Pesquisa(rede, ouvinte == null ? null : e -> { if (e.tipo != Etapa.Tipo.INICIO && e.tipo != Etapa.Tipo.CONCLUIDO && e.tipo != Etapa.Tipo.DESISTENCIA) ouvinte.etapa(e); }, tarefa, relogio).buscar(ped, tav, gem); for (String a : r.avisos) if (!avisos.contains(a)) avisos.add(a);
                if (r.parou == Etapa.Falha.SEM_INTERNET) break; if (!r.itens.isEmpty()) { Map<String,Object> fo = fonte(r.fonte + ": \"" + consulta + "\"", r.fonte.startsWith("Tavily") ? "https://tavily.com" : "https://ai.google.dev", quando); if (!fontesUsadas.contains(fo)) fontesUsadas.add(fo); }
                for (Pesquisa.Item i : r.itens) {
                    String d = dominio(i.url); if (d.contains("vertexaisearch")) { String t = i.titulo.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", ""); d = t.matches("[a-z0-9-]+(?:\\.[a-z0-9-]+)+") ? t : ""; } porSite.merge(d.isEmpty() ? i.url : d, Text.key(i.titulo + " " + i.trecho), (x1, x2) -> x1 + " " + x2); boolean canal = false; for (String x : CANAIS) if (d.contains(x)) { canal = true; canaisVistos.add(x); } if (canal) { canais++; continue; } boolean fora = d.isEmpty(); for (String x : FORA) fora |= d.contains(x); if (fora) continue;
                    String key = d.isEmpty() ? Company.slug(i.titulo) : d; if (key.isEmpty() || contains(regionais, web, nacionais, key)) continue; if (Company.slug(i.titulo).contains(Company.slug(c.name())) && !Company.slug(c.name()).isEmpty()) continue;
                    Map<String,Object> m = new LinkedHashMap<>(); m.put("id", key); m.put("nome", nomeDe(i.titulo, d)); m.put("url", i.url); m.put("trecho", i.trecho); m.put("fonte", i.fonte); m.put("marca", "verificada"); m.put("em", quando); Map<String,Object> n = nota(i.titulo + " " + i.trecho, i.url); if (n != null) m.put("nota", n);
                    String rg = Text.key(i.titulo + " " + i.trecho); boolean local = q == 0 && !mercado.isEmpty() && rg.contains(Text.key(mercado).split(" ")[0]);
                    Map<String,Object> same = match(regionais, i.titulo); if (same != null) { if (!same.containsKey("site")) { same.put("site", i.url); same.put("site_fonte", i.fonte); } if (n != null) same.put("nota", n); continue; }
                    if (local) { m.put("como", "a página cita " + mercado + "; sem posição no mapa"); if (web.size() < 8) web.add(m); } else if (q == 1 && nacionais.size() < NACIONAIS) nacionais.add(m); else if (q == 0 && web.size() < 8) { m.put("marca", "estimada"); m.put("como", "apareceu na busca da cidade, mas a página não confirma o lugar"); web.add(m); }
                }
            }
        }
        for (String x : Text.key(c.dna("concorrentes")).isEmpty() ? new String[0] : c.dna("concorrentes").split("[;,\\n]| e ")) { String n = x.trim(); if (n.length() < 2) continue; Map<String,Object> m = match(regionais, n); if (m == null) m = matchList(web, n); if (m == null) m = matchList(nacionais, n); if (m != null) m.put("conhecido", true); else { Map<String,Object> k = new LinkedHashMap<>(); k.put("id", Company.slug(n)); k.put("nome", Pesquisa.limpa(n, 80)); k.put("fonte", "dito por você no cadastro"); k.put("marca", "verificada"); k.put("conhecido", true); k.put("como", "não apareceu nesta busca"); web.add(k); } }
        if (centro != null) project(regionais, centro, raio);

        v.put("centro", centro); v.put("regionais", regionais); v.put("web_regional", web); v.put("nacionais", nacionais); v.put("canais_vistos", new ArrayList<Object>(canaisVistos)); v.put("criterios", criterios); v.put("fontes", fontesUsadas); v.put("avisos", avisos);
        conta(Etapa.Tipo.ETAPA, "Comparando com a empresa.", "", null);
        List<Object> bench = benchmark(c, regionais, web, nacionais, canais, canaisVistos, new ArrayList<>(porSite.values())); v.put("benchmark", bench); v.put("plano", plano(bench));
        if (last != null) v.put("mudancas", diff(last, v));
        String sint = ""; if (!regionais.isEmpty() || !nacionais.isEmpty() || !web.isEmpty()) try { conta(Etapa.Tipo.FERRAMENTA, "Escrevendo o resumo.", "IA de fora", null); sint = Pesquisa.limpa(fontes.escrever(pedidoSintese(c, v)), 1500); } catch (IOException | RuntimeException e) { avisos.add("O resumo por IA não veio; o resto não depende dele."); conta(Etapa.Tipo.FALHA, "O resumo por IA não veio.", "IA de fora", Etapa.Falha.TEMPORARIA); }
        if (!sint.isEmpty()) { Map<String,Object> m = new LinkedHashMap<>(); m.put("texto", sint); m.put("marca", "hipótese"); m.put("como", "escrito por uma IA só com os nomes, sites e trechos públicos listados aqui; confira nas fontes"); v.put("sintese", m); }
        v.put("resumo", resumo(c, v)); versoes.add(v); while (versoes.size() > VERSOES) versoes.remove(0); mem.put("versoes", versoes); mem.put("ultima", quando);
        s.versao = v; s.nova = true; s.texto = Json.str(v.get("resumo")); conta(Etapa.Tipo.CONCLUIDO, "Benchmark salvo em " + c.name() + ".", "", null); return s;
    }
    static boolean within(String iso, LocalDateTime now, long s) { try { LocalDateTime t = LocalDateTime.parse(iso); return !t.isAfter(now) && java.time.Duration.between(t, now).getSeconds() < s; } catch (RuntimeException e) { return false; } }
    private static Map<String,Object> fonte(String nome, String url, String em) { Map<String,Object> m = new LinkedHashMap<>(); m.put("nome", nome); m.put("url", url); m.put("em", em); return m; }
    @SafeVarargs private static boolean contains(String key, List<Map<String,Object>>... ls) { for (List<Map<String,Object>> l : ls) for (Map<String,Object> m : l) if (key.equals(m.get("id")) || key.equals(dominio(Json.str(m.get("site"))))) return true; return false; }
    private static boolean contains(List<Map<String,Object>> a, List<Map<String,Object>> b, List<Map<String,Object>> c, String key) { return contains(key, a, b, c); }
    /** Same business by name: all the words of the shorter name are in the other. */
    static Map<String,Object> match(List<Map<String,Object>> l, String titulo) { String t = " " + Text.key(titulo) + " "; for (Map<String,Object> m : l) { String n = Text.key(Json.str(m.get("nome"))); if (n.length() >= 4 && t.contains(" " + n + " ")) return m; } return null; }
    static Map<String,Object> matchList(List<Map<String,Object>> l, String nome) { String k = Company.slug(nome); for (Map<String,Object> m : l) { String n = Company.slug(Json.str(m.get("nome"))); if (k.length() >= 4 && (n.contains(k) || k.contains(n) && n.length() >= 4)) return m; } return null; }
    /** The brand in a page title: usually the first part, but the last one when the first is the title of an article. */
    static String nomeDe(String titulo, String dominio) { String[] p = titulo.split("\\s[|–—-]\\s"); String t = p[0].trim(); if (p.length > 1 && Text.key(t).matches("(?:como|o que|por que|porque|guia|dicas?|melhores|top|\\d+)\\b.*")) t = p[p.length - 1].trim(); return Pesquisa.limpa(t.isEmpty() ? dominio : t, 80); }
    /** Position on a square map, 0 to 100, with the company in the middle and the radius at the edge. The direction is true;
     *  the distance is on a square-root scale, so shops a few km away do not all fall on the centre. The ring at 23 is a quarter of the radius. */
    static void project(List<Map<String,Object>> l, Map<String,Object> centro, int raio) {
        double la = (Double) centro.get("lat"), lo = (Double) centro.get("lon"), kx = 111.32 * Math.cos(Math.toRadians(la)), ky = 110.57;
        for (Map<String,Object> m : l) { double dx = ((Double) m.get("lon") - lo) * kx, dy = ((Double) m.get("lat") - la) * ky, d = Math.hypot(dx, dy), r = d == 0 ? 0 : Math.sqrt(Math.min(1, d / raio)) * 46 / d; m.put("x", Math.round((50 + dx * r) * 10) / 10.0); m.put("y", Math.round((50 - dy * r) * 10) / 10.0); }
    }

    /* ================= comparison ================= */
    static final String[] PONTOS = {"O que eles fazem melhor", "O que a empresa faz melhor", "Oportunidades não exploradas", "Produtos com potencial", "Diferenciais competitivos", "Atendimento", "Site", "Redes sociais", "Google Perfil da Empresa", "Canais de venda", "Conteúdo", "Posicionamento", "Possíveis gargalos", "Inovação"};
    private static Map<String,Object> ponto(int n, String texto, String marca, String evidencia, Map<String,Object> acao) { Map<String,Object> m = new LinkedHashMap<>(); m.put("n", (long) n); m.put("ponto", PONTOS[n - 1]); m.put("texto", texto); m.put("marca", marca); m.put("evidencia", evidencia); if (acao != null) m.put("acao", acao); return m; }
    /** impacto 1-3, dificuldade 1-3, custo 0-3, prazo in days. */
    private static Map<String,Object> acao(String titulo, int impacto, int dificuldade, int custo, int prazo) { Map<String,Object> m = new LinkedHashMap<>(); m.put("titulo", titulo); m.put("impacto", (long) impacto); m.put("dificuldade", (long) dificuldade); m.put("custo", (long) custo); m.put("prazo_dias", (long) prazo); return m; }
    private static boolean tem(Company c, String campos, String rx) { StringBuilder b = new StringBuilder(); for (String f : campos.split(",")) b.append(' ').append(c.dna(f)); return Pattern.compile(rx).matcher(" " + Text.key(b.toString()) + " ").find(); }
    private static int count(List<Map<String,Object>> l, String k) { int n = 0; for (Map<String,Object> m : l) if (m.get(k) != null) n++; return n; }
    private static String frac(int a, int b) { return a + " de " + b; }
    /** Words that show up on at least two different sites, and are not in the company's own product list. */
    static List<String> palavras(List<String> textos, String proprios, String termo) {
        Set<String> stop = new LinkedHashSet<>(Arrays.asList("para com sem mais loja lojas online site melhor melhores brasil compre compra comprar entrega frete gratis produtos produto preco precos aqui sobre todos todas nossa nosso voce como onde quando qual quais desde sempre muito mais encontre confira oferta ofertas venda vendas loja virtual oficial".split(" "))); for (String w : Text.key(termo + " " + proprios).split(" ")) stop.add(w);
        Map<String,Integer> n = new HashMap<>(); for (String t : textos) { Set<String> once = new LinkedHashSet<>(Arrays.asList(t.split(" "))); for (String w : once) if (w.length() >= 5 && !stop.contains(w) && !w.matches(".*\\d.*")) n.merge(w, 1, Integer::sum); }
        List<String> l = new ArrayList<>(); n.entrySet().stream().filter(e -> e.getValue() >= 2).sorted((a, b) -> b.getValue() - a.getValue() == 0 ? a.getKey().compareTo(b.getKey()) : b.getValue() - a.getValue()).limit(6).forEach(e -> l.add(e.getKey())); return l;
    }
    static List<Object> benchmark(Company c, List<Map<String,Object>> reg, List<Map<String,Object>> web, List<Map<String,Object>> nac, int canais, Set<String> canaisVistos, List<String> textos) {
        List<Object> b = new ArrayList<>(); int R = reg.size(), site = count(reg, "site"), hora = count(reg, "horario"), social = count(reg, "rede_social"), fone = count(reg, "telefone_publico"); int W = web.size() + nac.size();
        boolean temSite = tem(c, "canais_venda,canais_atendimento,ferramentas,formato", "\\b(?:site|loja virtual|e ?commerce|nuvemshop|shopify|loja online|www)\\b"), temRede = tem(c, "canais_venda,canais_atendimento", "\\b(?:instagram|facebook|tiktok|redes sociais)\\b"), temZap = tem(c, "canais_venda,canais_atendimento", "\\b(?:whatsapp|zap|telefone)\\b"), temMarket = tem(c, "canais_venda", "\\b(?:mercado livre|shopee|amazon|magalu|marketplace|elo7)\\b");
        String fonteMapa = "OpenStreetMap, " + frac(R, R) + " regionais encontrados", sem = "Não há dado público coletado para isso nesta busca.";
        // 1
        if (R > 0 && site > 0 && !temSite) b.add(ponto(1, frac(site, R) + " concorrentes da região têm site conhecido (no mapa ou na busca); o cadastro da empresa não cita site.", "verificada", fonteMapa + " e busca na web", acao("Publicar um site ou página de produtos com endereço e horário", 3, 2, 1, 30)));
        else if (W > 0) b.add(ponto(1, W + " páginas de concorrentes aparecem na busca por \"" + termo(c) + "\"; aparecer ali é algo que eles já fazem.", "verificada", "resultados da busca listados nas fontes", null));
        else b.add(ponto(1, sem, "sem dado", "", null));
        // 2
        b.add(c.dna("diferencial").isEmpty() ? ponto(2, "O cadastro não tem diferencial. Diga: anote no cadastro da " + c.name() + ": diferencial é, e o motivo de o cliente escolher a empresa.", "sem dado", "", acao("Escrever em uma frase por que o cliente escolhe a empresa", 2, 1, 0, 7))
            : ponto(2, "Segundo o cadastro: " + c.dna("diferencial") + ". Vale confirmar com clientes.", "hipótese", "dito por você no cadastro", null));
        // 3
        if (R >= 3 && hora * 2 < R) b.add(ponto(3, "Só " + frac(hora, R) + " concorrentes da região mostram horário no mapa. Horário, fotos e endereço completos fazem a empresa ser achada primeiro.", "estimada", fonteMapa, acao("Completar horário, endereço e fotos nos mapas (Google Maps e OpenStreetMap)", 2, 1, 0, 7)));
        else if (canais > 0 && !temMarket) b.add(ponto(3, canais + " resultados da busca são de marketplaces (" + String.join(", ", canaisVistos) + "): o nicho vende por lá e o cadastro não cita marketplace.", "verificada", "resultados da busca", acao("Testar um marketplace com poucos produtos", 2, 2, 1, 30)));
        else b.add(ponto(3, sem, "sem dado", "", null));
        // 4
        List<String> pal = palavras(textos, c.dna("produtos") + " " + mercado(c) + " " + c.name(), termo(c)); b.add(pal.isEmpty() ? ponto(4, sem, "sem dado", "", null) : ponto(4, "Palavras que se repetem nas páginas dos concorrentes e não estão nos seus produtos: " + String.join(", ", pal) + ". Se são produtos, vale avaliar.", "hipótese", "trechos das páginas listadas", acao("Avaliar se vale ter: " + String.join(", ", pal.subList(0, Math.min(3, pal.size()))), 2, 2, 2, 30)));
        // 5
        String dif = Text.key(c.dna("diferencial") + " " + c.dna("posicionamento")); int iguais = 0; if (!dif.isEmpty()) for (String t : textos) { int hit = 0; for (String w : dif.split(" ")) if (w.length() >= 6 && t.contains(w)) hit++; if (hit >= 2) iguais++; }
        b.add(dif.isEmpty() ? ponto(5, "Sem diferencial e posicionamento no cadastro, não dá para comparar.", "sem dado", "", null) : iguais > 0 ? ponto(5, iguais + " páginas de concorrentes usam palavras parecidas com o seu diferencial: ele pode não parecer único.", "estimada", "trechos das páginas listadas", acao("Reescrever o diferencial com algo que os concorrentes não dizem", 2, 1, 0, 14)) : ponto(5, "Nenhuma página encontrada repete o seu diferencial.", "estimada", "trechos das páginas listadas", null));
        // 6
        b.add(R > 0 ? ponto(6, frac(fone, R) + " concorrentes da região informam telefone ou WhatsApp no mapa" + (temZap ? "; o cadastro da empresa cita WhatsApp ou telefone." : "; o cadastro da empresa não cita WhatsApp nem telefone."), "verificada", fonteMapa, temZap ? null : acao("Divulgar um WhatsApp de atendimento com horário de resposta", 3, 1, 0, 7)) : ponto(6, sem, "sem dado", "", null));
        // 7
        b.add(temSite ? ponto(7, "A empresa tem site segundo o cadastro. " + (nac.isEmpty() ? "" : "Compare com as " + nac.size() + " referências nacionais: busca, fotos, frete e prova de confiança."), nac.isEmpty() ? "hipótese" : "estimada", "cadastro e sites listados", nac.isEmpty() ? null : acao("Comparar o site com as duas primeiras referências nacionais e copiar o que falta (busca, frete, fotos)", 2, 2, 1, 30))
            : ponto(7, "O cadastro não cita site." + (R > 0 ? " " + frac(site, R) + " concorrentes da região têm site conhecido." : ""), R > 0 ? "verificada" : "hipótese", R > 0 ? fonteMapa + " e busca na web" : "cadastro", null));
        // 8
        b.add(R > 0 ? ponto(8, frac(social, R) + " concorrentes da região informam rede social no mapa" + (temRede ? "; a empresa usa rede social, segundo o cadastro." : "; o cadastro não cita rede social."), "verificada", fonteMapa + " (o mapa costuma ter menos redes do que existem)", temRede ? null : acao("Abrir um perfil de rede social com catálogo e endereço", 2, 1, 0, 14)) : ponto(8, sem, "sem dado", "", null));
        // 9
        int notas = 0; for (List<Map<String,Object>> l : Arrays.asList(reg, web, nac)) notas += count(l, "nota");
        Map<String,Object> gp = acao("Revisar o Google Perfil da Empresa: horário, fotos recentes e responder todas as avaliações", 3, 1, 0, 7); gp.put("evidencia", "hipótese: boa prática; o Google Perfil de ninguém foi lido");
        b.add(ponto(9, notas > 0 ? notas + (notas == 1 ? " concorrente tem" : " concorrentes têm") + " nota escrita nas páginas encontradas (veja nos cards). Não li o Google Perfil de ninguém: não há fonte pública gratuita para isso aqui." : "Não li avaliações do Google Perfil: não há fonte pública gratuita para isso aqui. Confira à mão: horário, fotos, respostas às avaliações.", notas > 0 ? "verificada" : "sem dado", notas > 0 ? "trechos das páginas" : "", gp));
        // 10
        b.add(canais > 0 ? ponto(10, canais + " resultados da busca são de marketplaces: " + String.join(", ", canaisVistos) + "." + (temMarket ? " A empresa já usa marketplace." : ""), "verificada", "resultados da busca", null) : ponto(10, c.dna("canais_venda").isEmpty() ? "O cadastro não diz por onde a empresa vende." : "Canais da empresa: " + c.dna("canais_venda") + ". Nenhum marketplace apareceu na busca.", c.dna("canais_venda").isEmpty() ? "sem dado" : "estimada", "cadastro e busca", null));
        // 11
        int conteudo = 0; for (Map<String,Object> m : nac) if (Json.str(m.get("url")).matches(".*/(?:blog|artigos?|dicas|guia|conteudo)s?/.*") || Text.key(Json.str(m.get("trecho"))).matches(".*\\b(?:como usar|significado|o que e|guia|dicas)\\b.*")) conteudo++;
        b.add(nac.isEmpty() ? ponto(11, sem, "sem dado", "", null) : ponto(11, frac(conteudo, nac.size()) + " referências nacionais aparecem com página de conteúdo (blog, guia, dicas).", "estimada", "endereços e trechos das páginas", conteudo > 0 ? acao("Publicar um conteúdo por semana que responda dúvidas do cliente sobre " + termo(c), 2, 2, 0, 30) : null));
        // 12
        Map<String,Integer> pos = new LinkedHashMap<>(); String[][] eixos = {{"preço", "\\b(?:barato|baratos|promocao|desconto|menor preco|atacado)\\b"}, {"qualidade", "\\b(?:premium|qualidade|artesanal|exclusiv\\w+|luxo)\\b"}, {"tradição", "\\b(?:tradicao|tradicional|desde \\d{4}|anos de)\\b"}, {"rapidez", "\\b(?:entrega rapida|pronta entrega|envio imediato|mesmo dia)\\b"}};
        for (String[] e : eixos) { int n = 0; for (String t : textos) if (Pattern.compile(e[1]).matcher(" " + t + " ").find()) n++; if (n > 0) pos.put(e[0], n); }
        b.add(pos.isEmpty() ? ponto(12, "As páginas encontradas não deixam claro como os concorrentes se posicionam.", textos.isEmpty() ? "sem dado" : "estimada", "trechos das páginas", null) : ponto(12, "Nas páginas dos concorrentes aparece: " + eixo(pos) + "." + (c.dna("posicionamento").isEmpty() ? " O seu posicionamento não está no cadastro." : " O seu: " + c.dna("posicionamento") + "."), "estimada", "trechos das páginas", c.dna("posicionamento").isEmpty() ? acao("Definir o posicionamento num eixo pouco ocupado pelos concorrentes", 2, 1, 0, 14) : null));
        // 13
        b.add(!c.dna("problemas").isEmpty() ? ponto(13, "Segundo o cadastro: " + c.dna("problemas") + ".", "hipótese", "dito por você no cadastro", null) : !c.dna("capacidade_dia").isEmpty() ? ponto(13, "Capacidade informada: " + c.dna("capacidade_dia") + " por dia. Se a busca trouxer mais clientes, confira se a operação aguenta.", "hipótese", "cadastro", null) : ponto(13, "O cadastro não cita problemas nem capacidade.", "sem dado", "", null));
        // 14
        List<String> ideias = new ArrayList<>(); String all = String.join(" ", textos); for (String[] i : new String[][]{{"\\b(?:assinatura|clube)\\b", "assinatura ou clube"}, {"\\b(?:kit|kits|combo)\\b", "kits e combos"}, {"\\bpersonaliz\\w*", "produto personalizado"}, {"\\b(?:curso|aula|workshop|oficina)\\b", "cursos e aulas"}, {"\\b(?:retirada|retire na loja)\\b", "compre online e retire na loja"}}) if (Pattern.compile(i[0]).matcher(all).find()) ideias.add(i[1]);
        b.add(ideias.isEmpty() ? ponto(14, sem, "sem dado", "", null) : ponto(14, "Ideias vistas nas páginas dos concorrentes: " + String.join(", ", ideias) + ". Se fazem sentido para a empresa, é teste, não certeza.", "hipótese", "trechos das páginas", acao("Testar por um mês: " + ideias.get(0), 2, 2, 1, 30)));
        return b;
    }
    private static String eixo(Map<String,Integer> pos) { List<String> l = new ArrayList<>(); for (Map.Entry<String,Integer> e : pos.entrySet()) l.add(e.getKey() + " (" + e.getValue() + (e.getValue() == 1 ? " página)" : " páginas)")); return String.join(", ", l); }
    /** Actions of the comparison, best ratio first: impact counts three times, difficulty and cost once each. */
    static List<Object> plano(List<Object> bench) {
        List<Map<String,Object>> l = new ArrayList<>(); for (Object x : bench) { Map<String,Object> p = Json.map(x), a = Json.map(p.get("acao")); if (a.isEmpty()) continue; Map<String,Object> m = new LinkedHashMap<>(a); long s = Json.num(a.get("impacto")) * 3 - Json.num(a.get("dificuldade")) - Json.num(a.get("custo")); m.put("pontos", s); m.put("prioridade", s >= 7 ? "alta" : s >= 4 ? "média" : "baixa"); m.put("evidencia", a.get("evidencia") != null ? a.get("evidencia") : p.get("marca") + (Json.str(p.get("evidencia")).isEmpty() ? "" : ": " + p.get("evidencia"))); m.put("de", p.get("ponto")); m.put("impacto_txt", word(a.get("impacto"), "baixo", "médio", "alto")); m.put("dificuldade_txt", word(a.get("dificuldade"), "fácil", "média", "difícil")); m.put("custo_txt", Json.num(a.get("custo")) == 0 ? "sem custo" : word(a.get("custo"), "baixo", "médio", "alto")); m.put("prazo", Json.num(a.get("prazo_dias")) + " dias"); m.put("autorizacao", Json.num(a.get("custo")) > 0); l.add(m); }
        l.sort((a, b) -> Long.compare(Json.num(b.get("pontos")), Json.num(a.get("pontos"))) != 0 ? Long.compare(Json.num(b.get("pontos")), Json.num(a.get("pontos"))) : Long.compare(Json.num(a.get("prazo_dias")), Json.num(b.get("prazo_dias"))));
        return new ArrayList<Object>(l.size() > 6 ? l.subList(0, 6) : l);
    }
    private static String word(Object n, String a, String b, String c) { long v = Json.num(n); return v <= 1 ? a : v == 2 ? b : c; }
    /** What entered, left and changed since the previous version. */
    static Map<String,Object> diff(Map<String,Object> before, Map<String,Object> now) {
        Map<String,Map<String,Object>> a = index(before), b = index(now); List<Object> in = new ArrayList<>(), out = new ArrayList<>(), changed = new ArrayList<>();
        for (String k : b.keySet()) if (!a.containsKey(k)) in.add(b.get(k).get("nome")); else { Map<String,Object> x = a.get(k), y = b.get(k); List<String> w = new ArrayList<>(); if (!Json.str(x.get("site")).equals(Json.str(y.get("site"))) && !Json.str(y.get("site")).isEmpty()) w.add("site"); if (!Json.str(x.get("horario")).equals(Json.str(y.get("horario")))) w.add("horário"); if (!Json.str(Json.map(x.get("nota")).get("valor")).equals(Json.str(Json.map(y.get("nota")).get("valor")))) w.add("nota"); if (!w.isEmpty()) changed.add(y.get("nome") + " (" + String.join(", ", w) + ")"); }
        for (String k : a.keySet()) if (!b.containsKey(k)) out.add(a.get(k).get("nome"));
        Map<String,Object> m = new LinkedHashMap<>(); m.put("desde", before.get("em")); m.put("versao_anterior", before.get("versao")); m.put("entraram", in); m.put("sairam", out); m.put("mudaram", changed); if (Json.num(before.get("raio_km")) != Json.num(now.get("raio_km"))) m.put("aviso", "O raio mudou de " + Json.num(before.get("raio_km")) + " para " + Json.num(now.get("raio_km")) + " km: parte da diferença vem disso."); return m;
    }
    private static Map<String,Map<String,Object>> index(Map<String,Object> v) { Map<String,Map<String,Object>> m = new LinkedHashMap<>(); for (String k : new String[]{"regionais", "web_regional", "nacionais"}) for (Object x : Json.list(v.get(k))) { Map<String,Object> e = Json.map(x); if (!Json.str(e.get("id")).isEmpty()) m.put(Json.str(e.get("id")), e); } return m; }
    /** For the outside model: public names, sites and excerpts, and the company's segment and city. No numbers, no customers. */
    static String pedidoSintese(Company c, Map<String,Object> v) {
        StringBuilder b = new StringBuilder("Escreva em português simples, em no máximo 5 frases, o que estes concorrentes públicos têm em comum e uma oportunidade para uma empresa de ").append(termo(c)).append(" em ").append(mercado(c)).append(". Use só o que está abaixo; se não der para concluir, diga isso. Não invente nota, faturamento nem campanha.\n");
        int n = 0; for (String k : new String[]{"regionais", "web_regional", "nacionais"}) for (Object x : Json.list(v.get(k))) { if (n++ >= 14) break; Map<String,Object> e = Json.map(x); b.append("- ").append(e.get("nome")).append(e.get("site") != null ? " | " + e.get("site") : e.get("url") != null ? " | " + e.get("url") : "").append(Json.str(e.get("trecho")).isEmpty() ? "" : " | " + Pesquisa.limpa(Json.str(e.get("trecho")), 200)).append('\n'); }
        return b.toString();
    }
    static String resumo(Company c, Map<String,Object> v) {
        int r = Json.list(v.get("regionais")).size(), w = Json.list(v.get("web_regional")).size(), n = Json.list(v.get("nacionais")).size(); StringBuilder b = new StringBuilder();
        if (Boolean.TRUE.equals(v.get("digital"))) b.append(c.name()).append(" vende pela internet, então olhei o mercado: ").append(v.get("mercado")).append(". ");
        else if (v.get("centro") != null) b.append("Encontrei ").append(r).append(r == 1 ? " concorrente" : " concorrentes").append(" no mapa, num raio de ").append(v.get("raio_km")).append(" km de ").append(v.get("mercado")).append(". ");
        if (w > 0) b.append(w).append(w == 1 ? " página da região na web. " : " páginas da região na web. "); b.append(n).append(n == 1 ? " referência nacional." : " referências nacionais.");
        Map<String,Object> d = Json.map(v.get("mudancas")); if (!d.isEmpty()) { List<Object> in = Json.list(d.get("entraram")), out = Json.list(d.get("sairam")); b.append(" Desde a busca de ").append(Calc.day(Json.str(d.get("desde")))).append(": ").append(in.isEmpty() && out.isEmpty() ? "nenhum entrou ou saiu" : (in.isEmpty() ? "" : in.size() + (in.size() == 1 ? " novo" : " novos")) + (in.isEmpty() || out.isEmpty() ? "" : " e ") + (out.isEmpty() ? "" : out.size() + (out.size() == 1 ? " sumiu" : " sumiram"))).append('.'); }
        List<Object> p = Json.list(v.get("plano")); if (!p.isEmpty()) b.append(" Primeira ação: ").append(Json.map(p.get(0)).get("titulo")).append('.');
        List<Object> a = Json.list(v.get("avisos")); if (r + w + n == 0 && !a.isEmpty()) b.append(" ").append(a.get(0));
        return b.append(" O resultado completo, com fontes, está em Empresas.").toString().trim();
    }
    /** The saved benchmark for the screen: the newest version and the list of dates. */
    public static Map<String,Object> view(Company c) { Map<String,Object> mem = c.part("concorrencia"); List<Object> l = Json.list(mem.get("versoes")); if (l.isEmpty()) return null; Map<String,Object> m = new LinkedHashMap<>(Json.map(l.get(l.size() - 1))); List<Object> h = new ArrayList<>(); for (Object x : l) h.add(Json.map(x).get("em")); m.put("historico", h); return m; }
    /** Saved benchmark, said. */
    public static String said(Company c) { Map<String,Object> v = view(c); return v == null ? "SEM_DADOS: Ainda não busquei concorrentes de " + c.name() + ". Diga: buscar concorrentes." : "Benchmark de " + Calc.day(Json.str(v.get("em"))) + ". " + v.get("resumo"); }
    /** True when the address is one this company's saved benchmark points to: the screen can only open those. */
    public static boolean known(Company c, String url) { for (Object x : Json.list(c.part("concorrencia").get("versoes"))) { Map<String,Object> v = Json.map(x); for (String k : new String[]{"regionais", "web_regional", "nacionais", "fontes"}) for (Object y : Json.list(v.get(k))) { Map<String,Object> e = Json.map(y); for (String f : new String[]{"url", "site", "mapa", "fonte_url"}) if (url.equals(e.get(f))) return true; if (url.equals(Json.map(e.get("nota")).get("fonte"))) return true; } } return false; }
}
