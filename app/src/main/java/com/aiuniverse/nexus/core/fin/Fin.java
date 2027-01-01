package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Act;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Specialty;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.Text;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The person's finances: one book for what is said, typed, read from the bank, from Pix notices and from the shops. No model. */
public final class Fin implements Specialty {
    /** What only the tablet can do. */
    public interface Port {
        LocalDateTime now();
        /** Creates the appointment and the alarm on the day; returns its id, or "" when it could not. */
        String remind(String title, String detail, LocalDate day, LocalTime at);
        void forget(String reminderId);
        /** Orders already read from Nuvemshop/Bling: [{fonte,pedido,data,total,cliente?}] with total in centavos. */
        List<Object> orders(LocalDate from, LocalDate to);
        /** The registered companies and where each one sells: [{id,nome,apelidos,canais}]. */
        default List<Object> empresas() { return new ArrayList<>(); }
        /** Registers one more sales channel in the company's DNA; returns what is wrong, or "". */
        default String canal(String empresa, String canal) { return "Cadastre o canal na aba DNA da empresa."; }
    }
    private static final String[] TOOLS = {
        "fin_lancar|Negócios|Lança nas finanças uma venda, compra ou gasto|Conhecer|fiz uma venda de 100 reais pro Fulano|pedido,pessoa_id?|||nenhuma|grava no livro e cria o aviso das parcelas|2|nunca|lançamento gravado|texto|fala",
        "fin_baixa|Negócios|Dá baixa no que alguém pagou|Conhecer|o Fulano me pagou|pedido,pessoa_id?|||nenhuma|marca a parcela como paga|2|nunca|baixa gravada|texto|fala",
        "fin_consulta|Negócios|Responde sobre as finanças: quem deve, gastos, vendas, relatório e DAS|Medir|quanto gastei com fornecedor este mês|pedido|||nenhuma|nenhum|0|nunca|calculado com o livro de finanças|leitura|repete fala",
        "fin_regra|Negócios|Aprende a categoria de um nome nas finanças|Conhecer|sempre que for Energia é custo fixo|pedido|||nenhuma|muda a categoria desse nome|1|nunca|regra guardada|texto|fala",
        "fin_canal|Negócios|Diz a empresa e o canal de venda do último lançamento, cadastra e lista canais|Conhecer|a última venda foi pela loja física; cadastre o canal Shopee na minha empresa|pedido|||nenhuma|muda o último lançamento ou o cadastro da empresa|1|nunca|gravado no livro ou no DNA|texto|fala",
        "fin_desfazer|Negócios|Desfaz a última gravação das finanças|Conhecer|desfaz o lançamento||||nenhuma|volta o livro e os avisos|1|nunca|gravação desfeita|texto|fala"};
    public static final String GUIDE = "\nfin_lancar{pedido} a frase da pessoa sobre venda, compra ou gasto\nfin_baixa{pedido} alguém pagou o que devia\nfin_consulta{pedido} quem deve, contas, gastos, vendas, relatório, DAS\nfin_regra{pedido} sempre que for X é a categoria Y\nfin_canal{pedido} de que empresa e canal de venda foi o último lançamento; cadastrar ou listar canais\nfin_desfazer{} desfaz o último lançamento";

    private final Port port; private final Livro book; private Contas cache; private long cacheAt = -1;
    private final Map<String,Extrato> previews = new LinkedHashMap<>(); private final Map<String,List<Map<String,Object>>> previewRows = new HashMap<>(); private int previewSeq;
    /* One question waiting for its answer. */
    private String askedSentence, askedKind; private List<String> askedIds = new ArrayList<>(); private LocalDateTime askedAt;

    public Fin(Store store, Port port) { this.port = port; this.book = new Livro(store, port); }
    @Override public String[] tools() { return TOOLS; }
    private LocalDate today() { return port.now().toLocalDate(); }
    private Contas contas() { if (cache == null || cacheAt != book.revision) { cache = new Contas(book.table(Livro.LINHAS).values(), book.table(Livro.DISTINTOS)); cacheAt = book.revision; } return cache; }
    private List<String> categories() { return Cats.all(book.table(Livro.CONFIG).get("categorias")); }
    private static String str(Map<String,Object> m, String k) { return Json.str(m.get(k)).trim(); }

    /* ================================================= speech ================================================= */
    @Override public synchronized Act read(String said, boolean whole) {
        if (!whole || said == null) return null;
        Act answer = answer(said); if (answer != null) return answer;
        LocalDate t = today(); if (canalPedido(said) != null) return new Act("fin_canal", "pedido", said);
        Canal[] onde = {null}; Fala f = fala(said, t, onde); if (f == null) return null;
        if (Text.fold(said).matches(".* e (?:abr\\w+|aument\\w+|diminu\\w+|toqu\\w+|pesquis\\w+) .*")) return null; // two requests in one: not by halves
        switch (f.kind) {
            case "desfazer": return new Act("fin_desfazer");
            case "regra": return Cats.named(f.what, categories()).isEmpty() ? null : new Act("fin_regra", "pedido", said);
            case "consulta": return claims(f, onde[0], said) ? new Act("fin_consulta", "pedido", said) : null;
            case "baixa": {
                List<String> who = people(f.person, "", false); if (who.isEmpty() && f.value == 0) return null;
                if (who.isEmpty() && !Text.fold(said).matches(".*\\b(?:me pag\\w+|recebi\\w*|recebemos|me acertou)\\b.*")) return null; // "a loja pagou 300": not sure it is about the person's money
                if (who.size() > 1) return which(said, who);
                if (who.size() == 1 && f.value == 0 && f.what.isEmpty()) { List<Contas.Ev> open = open(who.get(0), true); if (open.size() > 1) { ask(said, "baixa", who); return question(name(who.get(0)) + " deve " + Valor.money(total(open)) + " em " + open.size() + " parcelas. Pagou tudo ou só a primeira, de " + Valor.money(open.get(0).value) + "?"); } }
                return new Act("fin_baixa", "pedido", said);
            }
            default: {
                if (!f.ask.isEmpty()) { ask(said, f.ask.equals("De quanto foi?") ? "valor" : "plano", new ArrayList<>()); return question(f.ask); }
                if (!f.person.isEmpty()) { List<String> who = people(f.person, f.place, f.supplier); if (who.size() > 1) return which(said, who); }
                return new Act("fin_lancar", "pedido", said);
            }
        }
    }
    /** The sentence without the company and the channel, read as always. Without registered companies nothing changes. */
    private Fala fala(String said, LocalDate t, Canal[] out) {
        List<Object> emp = port.empresas(); Fala plain = Fala.read(said, t); if (emp == null || emp.isEmpty()) { out[0] = new Canal(); return plain; }
        String k = Text.fold(Fala.clean(said)); boolean sale = plain != null && plain.in || VENDE.matcher(k).find();
        Canal c = Canal.ler(Fala.clean(said), emp, sale, false); out[0] = c; if (c.vazio()) { String q = pergunta(k, emp, c); return q == null ? plain : Fala.read(q, t); }
        String rest = c.resto; if (rest.matches("(?iu).*\\brelat[oó]rio|.*\\bresumo|.*\\bbalan[cç]o")) rest += " financeiro"; Fala f = Fala.read(rest, t); if (f == null) return plain; if (f.kind.equals("consulta") && c.deduzida) c.empresa = ""; return f;
    }
    private static final Pattern VENDE = Pattern.compile("\\b(?:vend\\w+|fatur\\w+|recebi|recebemos|receb\\w+|lucr\\w+|entrou|relatorio|resumo|balanco|pedidos?)\\b");
    /** "quanto a Santo Exemplo vendeu este mês": the company is who sells. */
    private static String pergunta(String k, List<Object> emp, Canal c) {
        Matcher m = Pattern.compile("^quanto (?:que )?(?:a |o )?(.{2,45}?) (vendeu|faturou|gastou|recebeu|lucrou)\\b(.*)$").matcher(k); if (!m.find()) return null; Canal x = Canal.ler(m.group(1), emp, true, true); if (x.vazio() || Text.key(x.resto).length() > 2) return null;
        c.empresa = x.deduzida ? "" : x.empresa; c.canal = x.canal; String v = m.group(2); return "quanto eu " + (v.equals("vendeu") ? "vendi" : v.equals("faturou") ? "faturei" : v.equals("gastou") ? "gastei" : v.equals("recebeu") ? "recebi" : "lucrei") + m.group(3);
    }
    private static Act question(String q) { return new Act("?fin", "pergunta", q); }
    private void ask(String said, String kind, List<String> ids) { askedSentence = said; askedKind = kind; askedIds = ids; askedAt = port.now(); }
    private Act which(String said, List<String> who) {
        ask(said, "pessoa", who); StringBuilder b = new StringBuilder("Tem mais de uma pessoa com esse nome. Qual?"); int i = 0;
        for (String id : who.subList(0, Math.min(5, who.size()))) { Map<String,Object> p = book.person(id); b.append(' ').append(++i).append(": ").append(str(p, "nome")).append(str(p, "obs").isEmpty() ? "" : " (" + str(p, "obs") + ")").append(", ").append(id).append('.'); }
        return question(b.append(" Diga o número, ou \"é outra\".").toString());
    }
    /** The answer to the one question asked, within three minutes. */
    private Act answer(String said) {
        if (askedAt == null || ChronoUnit.SECONDS.between(askedAt, port.now()) > 180) return null;
        String s = Fala.clean(said), k = Text.key(s); if (k.matches("(?:cancela|deixa|deixa pra la|esquece|nao|para)")) { askedAt = null; return new Act("?fin", "pergunta", "Certo, não lancei nada."); }
        if (askedKind.equals("canal")) { Canal c = Canal.ler(s, port.empresas(), true, true); if (c.vazio() || Text.key(c.resto).replaceAll("\\b(?:foi|e|eh|na|no|pela|pelo|da|do|de|empresa|canal|venda)\\b", "").trim().length() > 0) return null; return new Act("fin_canal", "pedido", "a última venda foi " + marca(c)); }
        if (askedKind.equals("pessoa")) {
            String tool = fala(askedSentence, today(), new Canal[1]) != null && "baixa".equals(fala(askedSentence, today(), new Canal[1]).kind) ? "fin_baixa" : "fin_lancar";
            if (k.matches("(?:e |eh )?(?:outr[ao]|nov[ao])(?: pessoa| cliente| fornecedora?)?|nenhum[a]?(?: del[ae]s)?")) return new Act(tool, "pedido", askedSentence, "pessoa_id", "novo");
            Matcher m = Pattern.compile("^(?:(?:e )?(?:o|a) )?(?:numero |opcao )?(\\d|um|dois|tres|primeir[oa]|segund[oa]|terceir[oa])$").matcher(k);
            if (m.find()) { String w = m.group(1); int i = w.matches("\\d") ? Integer.parseInt(w) - 1 : w.startsWith("p") || w.equals("um") ? 0 : w.startsWith("s") || w.equals("dois") ? 1 : 2; return i >= 0 && i < askedIds.size() ? new Act(tool, "pedido", askedSentence, "pessoa_id", askedIds.get(i)) : null; }
            List<String> fit = new ArrayList<>(); String q = k.replaceFirst("^(?:e )?(?:o |a )?(?:de |da |do |la de )?", "");
            for (String id : askedIds) { Map<String,Object> p = book.person(id); if (q.length() > 2 && (" " + Text.key(str(p, "nome") + " " + str(p, "obs")) + " " + id.toLowerCase(java.util.Locale.ROOT) + " ").contains(" " + q + " ")) fit.add(id); }
            return fit.size() == 1 ? new Act(tool, "pedido", askedSentence, "pessoa_id", fit.get(0)) : null;
        }
        if (askedKind.equals("baixa")) { Fala f = fala(askedSentence, today(), new Canal[1]); if (f == null) return null; if (k.matches(".*\\b(?:tudo|todas|as duas|total)\\b.*")) return new Act("fin_baixa", "pedido", askedSentence + " tudo"); if (k.matches(".*\\b(?:primeira|so a parcela|uma|so uma)\\b.*")) return new Act("fin_baixa", "pedido", askedSentence + " " + Valor.money(open(askedIds.get(0), true).get(0).value)); return null; }
        LocalDate t = today(); Fala whole = Fala.read(s, t); if (whole != null && !whole.kind.equals("baixa") && whole.ask.isEmpty()) return null; // a new request, not an answer
        String d = Valor.digits(s); if (!Text.fold(d).matches(".*(?:\\d|metade|resto|a vista|amanha|semana|mes|segunda|terca|quarta|quinta|sexta|sabado|domingo|hoje|pago).*")) return null;
        String base = Valor.digits(Fala.clean(askedSentence)), full;
        if (askedKind.equals("valor")) full = base + " por " + d.replaceFirst("(?i)^(?:foi |foram |de |por )+", "");
        else { Matcher cut = Pattern.compile("[,;]| e ele\\b| ele | ela |\\b\\d+ ?%| metade| o resto| \\d+(?: reais)? (?:a vista|de entrada)").matcher(Text.fold(base)); boolean date = Text.fold(d).matches("(?:(?:pra|para|no|na|em|so) )*(?:o )?(?:dia \\d.*|daqui.*|amanha|semana que vem|mes que vem|\\d+ dias.*|segunda|terca|quarta|quinta|sexta|sabado|domingo)"); full = date ? base + ", pra " + d.replaceFirst("(?i)^(?:pra|para) ", "") : (cut.find() ? base.substring(0, cut.start()) : base) + ", " + d; }
        Fala f = fala(full, t, new Canal[1]);
        if (f == null || !f.kind.equals("lancar") || !f.ask.isEmpty()) { askedAt = null; return question("Não fechou, então não lancei nada. Diga o pedido inteiro de novo, com o total e como foi pago."); }
        if (!f.person.isEmpty()) { List<String> who = people(f.person, f.place, f.supplier); if (who.size() > 1) return which(full, who); }
        return new Act("fin_lancar", "pedido", full);
    }
    private String empresa(String id) { for (Object o : port.empresas()) if (str(Json.map(o), "id").equals(id)) return str(Json.map(o), "nome"); return id; }
    private String marca(Canal c) { return ((c.canal.isEmpty() ? "" : "pelo canal " + c.canal) + (c.empresa.isEmpty() ? "" : " da empresa " + empresa(c.empresa))).trim(); }
    /** ", Nuvemshop, Santo Exemplo" */
    private String dito(String empresa, String canal) { return (canal.isEmpty() ? "" : ", canal " + canal) + (empresa.isEmpty() ? "" : ", " + empresa(empresa)); }
    /** A question is only taken when the book can answer it; the rest keeps its owner. */
    private boolean claims(Fala f, Canal onde, String said) {
        if (f.what.equals("por")) return !port.empresas().isEmpty() && !book.table(Livro.LINHAS).isEmpty();
        if (onde != null && !onde.vazio()) { boolean has = false; for (Contas.Row r : contas().rows) if ((onde.empresa.isEmpty() || onde.empresa.equals(str(r.m, "empresa"))) && (onde.canal.isEmpty() || Text.key(onde.canal).equals(Text.key(str(r.m, "canal"))))) { has = true; break; } if (!has && !Text.fold(said).contains("financ")) return false; }
        if (f.what.equals("deve") || f.what.equals("das")) return true; if (book.table(Livro.LINHAS).isEmpty()) return false;
        return !f.what.equals("gasto") || f.about.isEmpty() || target(f.about) != null;
    }
    /** {kind, value}: a category, a person or a word of the descriptions. Null when the book knows nothing by that name. */
    private String[] target(String about) {
        String cat = Cats.named(about, categories()); if (!cat.isEmpty()) return new String[]{"categoria", cat};
        String k = Nomes.key(about); for (Object o : book.table(Livro.PESSOAS).values()) if (Nomes.like(k, Nomes.key(str(Json.map(o), "nome"))) > 0) return new String[]{"pessoa", k};
        String w = Text.key(about); if (w.length() < 3 || w.matches(".*\\b(?:na|no|da|do) .*")) return null;
        for (Contas.Row r : contas().rows) if (!r.in() && (" " + Text.key(r.desc + " " + str(r.m, "itens")) + " ").contains(" " + w + " ")) return new String[]{"texto", w};
        return null;
    }

    /* ================================================= people ================================================= */
    /** Who this name may be: one id, several when the person must say, none when it is new. */
    private List<String> people(String name, String place, boolean supplier) {
        String k = Nomes.key(name); List<String> same = new ArrayList<>(), alike = new ArrayList<>(); if (k.isEmpty()) return same;
        for (Map.Entry<String,Object> e : book.table(Livro.PESSOAS).entrySet()) { int l = Nomes.like(k, Nomes.key(str(Json.map(e.getValue()), "nome"))); if (l == 2) same.add(e.getKey()); else if (l == 1) alike.add(e.getKey()); }
        List<String> l = same.isEmpty() ? alike : same; if (l.size() < 2) return l;
        if (!place.isEmpty()) { List<String> p = new ArrayList<>(); for (String id : l) if (Text.key(str(book.person(id), "obs")).contains(Text.key(place))) p.add(id); if (p.size() == 1) return p; }
        List<String> t = new ArrayList<>(); for (String id : l) if (id.startsWith(supplier ? "F-" : "C-")) t.add(id); return t.size() == 1 && !same.isEmpty() ? t : l;
    }
    private boolean vendor(String id) { Map<String,Object> p = id.isEmpty() ? null : book.person(id); return p != null && Boolean.TRUE.equals(p.get("fornecedor")); }
    private String name(String id) { Map<String,Object> p = book.person(id); return p == null ? "" : str(p, "nome"); }
    private String person(Livro.Op op, String id, String name, String place, boolean supplier) {
        if (id.isEmpty() || id.equals("novo")) { List<String> l = id.equals("novo") ? new ArrayList<>() : people(name, place, supplier); id = l.size() == 1 ? l.get(0) : ""; }
        Map<String,Object> p = id.isEmpty() ? null : op.edit(Livro.PESSOAS, id);
        if (p == null) { if (name.isEmpty()) return ""; p = new LinkedHashMap<>(); id = book.newPerson(supplier); p.put("id", id); p.put("nome", name); for (String k : new String[]{"telefone", "email", "documento"}) p.put(k, ""); p.put("obs", place); op.put(Livro.PESSOAS, id, p); }
        else if (!place.isEmpty() && !Text.key(str(p, "obs")).contains(Text.key(place))) { p.put("obs", str(p, "obs").isEmpty() ? place : str(p, "obs") + "; " + place); op.put(Livro.PESSOAS, id, p); }
        return id;
    }

    /* ================================================= records ================================================= */
    private Map<String,Object> record(String type, LocalDate day, String desc, long value, String cat, String personId, String items, List<Object> parts, String origin, String ref, boolean review, String obs) {
        Map<String,Object> m = new LinkedHashMap<>(); m.put("id", book.newLine()); m.put("tipo", type); m.put("data", day.toString()); m.put("descricao", desc); m.put("valor", value); m.put("categoria", cat); m.put("pessoa_id", personId); m.put("pessoa", name(personId)); m.put("itens", items); m.put("parcelas", parts); m.put("origem", origin); m.put("ref", ref); m.put("conferir", review); m.put("obs", obs); m.put("criado", port.now().withNano(0).toString()); return m;
    }
    private static Map<String,Object> part(long value, LocalDate due, LocalDate paid) { Map<String,Object> p = new LinkedHashMap<>(); p.put("valor", value); p.put("vence", due.toString()); p.put("paga_em", paid == null ? "" : paid.toString()); p.put("lembrete", ""); return p; }

    @Override public synchronized String run(Act a) {
        if (!book.broken.isEmpty() && !a.tool.equals("fin_consulta")) return "SEM_DADOS: " + book.broken;
        askedAt = null;
        if (a.tool.equals("fin_desfazer")) return undo();
        if (a.tool.equals("fin_canal")) return canais(a.arg("pedido"));
        LocalDate t = today(); Canal[] onde = {null}; Fala f = fala(a.arg("pedido"), t, onde); if (f == null) return "SEM_DADOS: Não entendi o lançamento. Diga, por exemplo: fiz uma venda de 100 reais pro Fulano.";
        switch (a.tool) {
            case "fin_regra": return f.kind.equals("regra") ? teach(f.about, Cats.named(f.what, categories())) : "SEM_DADOS: Diga: sempre que for tal nome é tal categoria.";
            case "fin_consulta": return f.kind.equals("consulta") ? consult(f, onde[0]) : "SEM_DADOS: Não entendi a pergunta sobre as finanças.";
            case "fin_baixa": return f.kind.equals("baixa") ? receive(f, a.arg("pessoa_id")) : "SEM_DADOS: Diga quem pagou e quanto.";
            default:
                if (!f.kind.equals("lancar")) return "SEM_DADOS: Não entendi o lançamento.";
                if (!f.ask.isEmpty()) return "SEM_DADOS: " + f.ask + " Ainda não lancei nada.";
                return launch(f, a.arg("pessoa_id"), onde[0]);
        }
    }

    private String launch(Fala f, String personId, Canal onde) {
        if (book.table(Livro.LINHAS).size() >= Livro.MAX_LINES) return "SEM_DADOS: O livro está cheio. Exporte e apague lançamentos antigos.";
        LocalDate t = today(); Livro.Op op = book.op("lançar"); boolean supplier = f.supplier;
        String pid = f.person.isEmpty() && (personId.isEmpty() || personId.equals("novo")) ? "" : person(op, personId, f.person, f.place, supplier);
        String about = f.items + " " + name(pid), cat;
        if (f.in) cat = Cats.VENDA;
        else {
            cat = Cats.learned(book.table(Livro.REGRAS), f.head + " " + about); if (cat.isEmpty()) cat = Cats.guess(book.table(Livro.REGRAS), Fala.clean(f.head) + " " + f.items, false);
            // Paying someone does not make them a supplier: only a purchase, the word itself or what is already known does.
            if (!pid.isEmpty() && (f.purchase || f.vendor) && !vendor(pid)) { Map<String,Object> who = op.edit(Livro.PESSOAS, pid); who.put("fornecedor", true); op.put(Livro.PESSOAS, pid, who); }
            if (cat.equals(Cats.ABERTA) && !pid.isEmpty() && (f.purchase || f.vendor || vendor(pid))) cat = Cats.FORNECEDOR;
        }
        String items = f.items, desc = f.sale || f.in ? "Venda" + (items.isEmpty() ? "" : " de " + items) : f.purchase ? "Compra" + (items.isEmpty() ? "" : " de " + items) : items.isEmpty() ? "Gasto" : Fala.capital(items.substring(0, 1)) + items.substring(1);
        List<Object> parts = new ArrayList<>(); LocalDate day = f.date;
        if (!(f.parts.isEmpty() || f.parts.size() == 1 && f.parts.get(0).paid && f.parts.get(0).value == f.value)) for (Fala.Part p : f.parts) parts.add(part(p.value, p.paid ? day : p.due, p.paid ? day : null));
        if (f.every > 0) day = f.parts.get(0).due;
        Map<String,Object> l = record(f.in ? "entrada" : "saida", day, desc, f.value, cat, pid, items, parts, "manual", "", false, f.place);
        List<Object> emp = port.empresas(); if (!emp.isEmpty()) { if (onde.empresa.isEmpty() && emp.size() == 1) onde.empresa = str(Json.map(emp.get(0)), "id"); l.put("empresa", onde.empresa); l.put("canal", f.in ? onde.canal : ""); }
        if (f.every > 0) { l.put("recorrente", (long) f.every); l.put("serie", l.get("id")); }
        op.line(l); boolean reminded = book.commit(op);
        StringBuilder b = new StringBuilder("Lancei ").append(f.sale || f.in ? "venda" : f.purchase ? "compra" : "gasto").append(" de ").append(Valor.money(f.value));
        if (!pid.isEmpty()) b.append(f.in ? " para " : " com ").append(name(pid)); if (!f.in) b.append(", em ").append(cat); if (!day.equals(t) && f.every == 0) b.append(", no dia ").append(Valor.br(day.toString()));
        long paid = 0; List<String> open = new ArrayList<>(); for (Object o : Json.list(l.get("parcelas"))) { Map<String,Object> p = Json.map(o); if (str(p, "paga_em").isEmpty()) open.add(Valor.money(Json.num(p.get("valor"))) + " em " + Valor.br(str(p, "vence"))); else paid += Json.num(p.get("valor")); }
        if (!open.isEmpty()) { b.append(". "); if (paid > 0) b.append(f.in ? "Recebido " : "Pago ").append(Valor.money(paid)).append("; "); long rest = f.value - paid; b.append(f.in ? (paid > 0 ? "falta receber " : "Falta receber ") : (paid > 0 ? "falta pagar " : "Falta pagar ")).append(open.size() == 1 ? open.get(0) : Valor.money(rest) + " em " + open.size() + " vezes: " + String.join(", ", open.subList(0, Math.min(3, open.size()))) + (open.size() > 3 ? "..." : "")); b.append(reminded ? (open.size() == 1 ? ", e aviso nesse dia" : ", e aviso em cada dia") : ", mas não consegui criar o aviso na agenda"); }
        else b.append(f.in ? ", recebido" : ", pago");
        if (f.every > 0) b.append(". Repete todo dia ").append(f.every);
        b.append(dito(str(l, "empresa"), str(l, "canal"))).append('.');
        if (f.in && !emp.isEmpty() && (str(l, "empresa").isEmpty() || str(l, "canal").isEmpty() && !Canal.canais(emp).isEmpty())) { b.append(str(l, "canal").isEmpty() ? " Por qual canal de venda foi? " + String.join(", ", Canal.canais(emp)) + "." : " De qual empresa foi?"); ask(f.head, "canal", new ArrayList<>()); }
        if (cat.equals(Cats.ABERTA)) b.append(" Não sei a categoria; ensine dizendo: sempre que for tal nome é tal categoria.");
        Contas.Doubt d = contas().doubts.get(Json.str(l.get("id"))); if (d != null) b.append(" Atenção: pode ser repetido, ").append(d.why.replaceFirst("^parece.*?: ", "")).append(". Confira em pendências.");
        return b.toString();
    }

    private List<Contas.Ev> open(String personId, boolean in) {
        List<Contas.Ev> l = new ArrayList<>(); for (Contas.Row r : contas().rows) if (r.person.equals(personId) && r.in() == in && r.linked.isEmpty() && !r.order()) for (Contas.Ev e : r.events) if (!e.paid) l.add(e);
        l.sort((a, b) -> a.day.compareTo(b.day)); return l;
    }
    private static long total(List<Contas.Ev> l) { long s = 0; for (Contas.Ev e : l) s += e.value; return s; }

    private String receive(Fala f, String personId) {
        List<String> who = personId.isEmpty() || personId.equals("novo") ? people(f.person, "", false) : new ArrayList<>(Arrays.asList(personId)); if (who.size() > 1) return "SEM_DADOS: Tem mais de uma pessoa chamada " + f.person + ". Diga o nome completo.";
        List<Contas.Ev> open = who.isEmpty() ? new ArrayList<>() : open(who.get(0), true); LocalDate t = today(), day = f.date; long all = total(open), value = f.what.equals("tudo") ? all : f.what.equals("metade") && f.value == 0 ? all / 2 : f.value;
        if (open.isEmpty()) {
            if (value <= 0) return "SEM_DADOS: Não achei nada em aberto de " + f.person + ".";
            Livro.Op op = book.op("lançar recebimento"); String pid = person(op, who.isEmpty() ? "" : who.get(0), f.person, "", false); op.line(record("entrada", day, "Venda recebida", value, Cats.VENDA, pid, "", new ArrayList<>(), "manual", "", false, "")); book.commit(op);
            return name(pid) + " não tinha parcela em aberto. Lancei " + Valor.money(value) + " como venda recebida. Se não for venda, diga: desfaz o lançamento.";
        }
        String n = name(who.get(0)); if (value == 0) value = open.size() == 1 ? all : 0;
        if (value <= 0) return "SEM_DADOS: " + n + " deve " + Valor.money(all) + " em " + open.size() + " parcelas. Diga quanto pagou.";
        if (value > all) return "SEM_DADOS: " + n + " só deve " + Valor.money(all) + ", e você falou " + Valor.money(value) + ". Não lancei nada; diga o valor certo.";
        for (Contas.Ev e : open) if (e.value == value) { open = new ArrayList<>(Arrays.asList(e)); break; }
        Livro.Op op = book.op("dar baixa"); long left = value;
        for (Contas.Ev e : open) { if (left <= 0) break; left -= pay(op, e.row.id, e.part, Math.min(left, e.value), day); }
        book.commit(op); long rest = all - value;
        return "Baixa de " + Valor.money(value) + " de " + n + ". " + (rest == 0 ? "Não falta mais nada." : "Ainda falta " + Valor.money(rest) + ".");
    }
    /** Marks an installment (or part of it) as paid. A line without installments becomes one. Returns what was paid. */
    private long pay(Livro.Op op, String id, int index, long amount, LocalDate day) {
        Map<String,Object> l = op.edit(Livro.LINHAS, id); List<Object> parts = new ArrayList<>(Json.list(l.get("parcelas"))); if (index < 0 || index >= parts.size()) return 0;
        Map<String,Object> p = Json.map(parts.get(index)); long value = Json.num(p.get("valor")); if (!str(p, "paga_em").isEmpty()) return 0;
        if (amount < value) { Map<String,Object> rest = Json.map(Livro.copy(p)); rest.put("valor", value - amount); rest.put("lembrete", ""); parts.add(index + 1, rest); p.put("valor", amount); value = amount; }
        p.put("paga_em", day.toString()); l.put("parcelas", parts); op.line(l); return value;
    }

    private String teach(String about, String cat) {
        String k = Text.key(about); if (cat.isEmpty() || k.length() < 3) return "SEM_DADOS: Não conheço essa categoria. As que existem: " + String.join(", ", categories()) + ".";
        Livro.Op op = book.op("ensinar categoria"); op.put(Livro.REGRAS, k, cat); int n = applyRule(op, k, cat); book.commit(op);
        return "Certo: \"" + about.trim() + "\" é " + cat + "." + (n == 0 ? "" : " Mudei " + n + (n == 1 ? " lançamento." : " lançamentos."));
    }
    private int applyRule(Livro.Op op, String key, String cat) {
        int n = 0; for (String id : new ArrayList<>(book.table(Livro.LINHAS).keySet())) { Map<String,Object> l = book.line(id); if (!str(l, "categoria").equals(Cats.ABERTA) || !(" " + Text.key(str(l, "descricao") + " " + str(l, "pessoa") + " " + str(l, "itens")) + " ").contains(" " + key + " ")) continue; Map<String,Object> e = op.edit(Livro.LINHAS, id); e.put("categoria", cat); op.line(e); n++; }
        return n;
    }

    /* ================================================= answers ================================================= */
    private String consult(Fala f, Canal onde) {
        LocalDate t = today(); sync(); Contas c = so(onde.empresa, onde.canal); String k = f.head; LocalDate[] p = Fala.period(k, t); Contas.Sum s = c.sum(p[0], p[1], t); String when = when(p, t) + (onde.vazio() ? "" : " (" + (onde.canal.isEmpty() ? "" : onde.canal) + (onde.canal.isEmpty() || onde.empresa.isEmpty() ? "" : ", ") + (onde.empresa.isEmpty() ? "" : empresa(onde.empresa)) + ")");
        switch (f.what) {
            case "por": {
                boolean canal = f.about.equals("canal"); List<Object> g = grupos(c, p[0], p[1], canal ? "canal" : "empresa"); List<String> out = new ArrayList<>(); long all = 0;
                for (Object o : g) { Map<String,Object> m = Json.map(o); if (Json.num(m.get("quantos")) == 0) continue; all += Json.num(m.get("valor")); out.add(str(m, "nome") + " " + Valor.money(Json.num(m.get("valor"))) + ", " + m.get("quantos") + (Json.num(m.get("quantos")) == 1 ? " venda" : " vendas")); }
                return out.isEmpty() ? "Nenhuma venda " + when + "." : "Vendas por " + (canal ? "canal" : "empresa") + " " + when + ": " + String.join("; ", out) + ". Total " + Valor.money(all) + "." + held(s);
            }
            case "deve": {
                List<String> who = people(f.about, "", false); if (who.isEmpty()) return "Não achei nada em aberto de " + Fala.capital(f.about) + ".";
                List<String> out = new ArrayList<>(); for (String id : who) { List<Contas.Ev> l = open(id, true); out.add(l.isEmpty() ? name(id) + " não te deve nada" : name(id) + " te deve " + Valor.money(total(l)) + ": " + dues(l, t)); } return String.join(". ", out) + ".";
            }
            case "receber": case "pagar": {
                boolean in = f.what.equals("receber"); List<Contas.Ev> l = new ArrayList<>(); for (Contas.Row r : c.rows) if (r.in() == in && r.linked.isEmpty() && !r.order()) for (Contas.Ev e : r.events) if (!e.paid) l.add(e);
                if (l.isEmpty()) return in ? "Não há nada em aberto para receber." : "Não há nada em aberto para pagar."; l.sort((a, b) -> a.day.compareTo(b.day)); long late = 0; for (Contas.Ev e : l) if (e.day.isBefore(t)) late += e.value;
                StringBuilder b = new StringBuilder(in ? "A receber: " : "A pagar: ").append(Valor.money(total(l))); if (late > 0) b.append(", sendo ").append(Valor.money(late)).append(" atrasado"); b.append('.'); int n = 0;
                for (Contas.Ev e : l) { if (++n > 6) { b.append(" E mais ").append(l.size() - 6).append('.'); break; } String who = str(e.row.m, "pessoa"); b.append(' ').append(who.isEmpty() ? e.row.desc : who).append(", ").append(Valor.money(e.value)).append(e.day.isBefore(t) ? ", venceu em " : ", em ").append(Valor.br(e.day.toString())).append('.'); }
                return b.toString();
            }
            case "gasto": {
                if (f.about.isEmpty()) return "Saídas " + when + ": " + Valor.money(s.custos) + " da empresa e " + Valor.money(s.pessoal) + " pessoais." + held(s);
                String[] what = target(f.about); if (what == null) return "SEM_DADOS: Não achei lançamento com \"" + f.about + "\".";
                long sum = 0; int n = 0; for (Contas.Row r : c.rows) { if (r.in() || !r.linked.isEmpty() || r.day.isBefore(p[0]) || r.day.isAfter(p[1]) || c.doubts.containsKey(r.id) && c.doubts.get(r.id).out) continue; boolean fit = what[0].equals("categoria") ? r.cat.equals(what[1]) : what[0].equals("pessoa") ? Nomes.like(what[1], r.name) > 0 : (" " + Text.key(r.desc + " " + str(r.m, "itens")) + " ").contains(" " + what[1] + " "); if (fit) { sum += r.value; n++; } }
                return (what[0].equals("categoria") ? "Em " + what[1] : "Com " + f.about) + " " + when + " saíram " + Valor.money(sum) + " em " + n + (n == 1 ? " lançamento." : " lançamentos.") + (s.semClasseSaida > 0 && what[0].equals("categoria") ? " Ainda há " + Valor.money(s.semClasseSaida) + " sem classificar." : "") + held(s);
            }
            case "vendi": return "Vendas " + when + ": " + Valor.money(s.faturamento) + " em " + s.vendas + (s.vendas == 1 ? " venda." : " vendas.") + " Entrou no caixa " + Valor.money(s.recebido) + "." + held(s);
            case "recebi": return "Recebido " + when + ": " + Valor.money(s.recebido) + ". Ainda a receber até o fim do período: " + Valor.money(s.aReceber) + "." + held(s);
            case "lucro": return "Resultado " + when + ": receitas de " + Valor.money(s.receitas()) + " menos custos da empresa de " + Valor.money(s.custos) + " dá " + Valor.money(s.lucro()) + ". Gasto pessoal à parte: " + Valor.money(s.pessoal) + "." + open(s) + held(s);
            case "das": {
                YearMonth m = YearMonth.from(p[0]); if (!k.matches(".*\\b(?:mes|janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro)\\b.*")) m = YearMonth.from(t);
                Map<String,Object> d = das(m); List<Object> missing = Json.list(d.get("falta")); if (!missing.isEmpty()) return "SEM_DADOS: Para estimar o DAS: " + Json.str(missing.get(0)) + " " + Das.WARNING;
                return "DAS de " + month(m) + ": cerca de " + Valor.money(Json.num(d.get("valor"))) + (d.get("aliquota_efetiva") == null ? " (valor fixo do MEI)" : " (alíquota efetiva de " + d.get("aliquota_efetiva") + "% sobre " + Valor.money(Json.num(d.get("faturamento_mes"))) + " vendidos)") + ", vence em " + Valor.br(Json.str(d.get("vence"))) + ". " + Das.WARNING;
            }
            default: return Json.str(report(YearMonth.from(p[0]), onde.empresa, onde.canal).get("texto"));
        }
    }
    private static String dues(List<Contas.Ev> l, LocalDate t) { List<String> d = new ArrayList<>(); for (Contas.Ev e : l.subList(0, Math.min(4, l.size()))) d.add(Valor.money(e.value) + (e.day.isBefore(t) ? " venceu em " : " em ") + Valor.br(e.day.toString())); return String.join(", ", d) + (l.size() > 4 ? " e mais " + (l.size() - 4) : ""); }
    private static String month(YearMonth m) { return Valor.MONTH_NAMES[m.getMonthValue() - 1] + " de " + m.getYear(); }
    private static String when(LocalDate[] p, LocalDate t) { return p[0].equals(p[1]) ? (p[0].equals(t) ? "hoje" : "em " + Valor.br(p[0].toString())) : p[0].getDayOfMonth() == 1 && p[1].equals(p[0].plusMonths(1).minusDays(1)) ? "em " + month(YearMonth.from(p[0])) : "de " + Valor.br(p[0].toString()) + " a " + Valor.br(p[1].toString()); }
    private static String held(Contas.Sum s) { return s.nRetido == 0 ? "" : " Fora da conta por possível repetição: " + Valor.money(s.retido) + " (" + s.nRetido + "), até você conferir."; }
    private static String open(Contas.Sum s) { return (s.semClasseSaida == 0 ? "" : " Há " + Valor.money(s.semClasseSaida) + " de saídas sem classificar, já descontados; se forem pessoais, o resultado sobe esse tanto.") + (s.semClasseEntrada == 0 ? "" : " Há " + Valor.money(s.semClasseEntrada) + " de entradas sem classificar, fora da conta; se forem vendas, o resultado sobe esse tanto."); }

    /* ================================================= screen ================================================= */
    /** Brings the shop orders in and keeps the monthly bills running. Automatic: not part of the undo. */
    private void sync() {
        if (!book.broken.isEmpty()) return; LocalDate t = today(); Livro.Op op = book.op("atualizar");
        Set<String> have = new HashSet<>(); Map<String,String> byRef = new HashMap<>(); for (Map.Entry<String,Object> e : book.table(Livro.LINHAS).entrySet()) { String ref = str(Json.map(e.getValue()), "ref"); if (!ref.isEmpty()) byRef.put(ref, e.getKey()); }
        for (Object o : book.table(Livro.LIXEIRA).values()) have.add(str(Json.map(Json.map(o).get("linha")), "ref"));
        List<Object> orders = port.orders(t.minusMonths(13), t);
        if (orders != null) for (Object x : orders) {
            Map<String,Object> o = Json.map(x); String source = Text.key(str(o, "fonte")).startsWith("bling") ? "bling" : "nuvemshop", number = str(o, "pedido"); LocalDate d = Valor.iso(str(o, "data")); long v = Json.num(o.get("total")); if (number.isEmpty() || d == null || v <= 0) continue;
            String ref = source + ":" + number, id = byRef.get(ref); if (have.contains(ref)) continue;
            if (id != null) { Map<String,Object> l = book.line(id); if (Json.num(l.get("valor")) != v || !str(l, "data").equals(d.toString()) || str(l, "empresa").isEmpty() && !str(o, "empresa").isEmpty()) { l = op.edit(Livro.LINHAS, id); l.put("valor", v); l.put("data", d.toString()); if (str(l, "empresa").isEmpty()) { l.put("empresa", str(o, "empresa")); if (str(l, "canal").isEmpty() && source.equals("nuvemshop")) l.put("canal", "Nuvemshop"); } op.line(l); } continue; }
            if (book.table(Livro.LINHAS).size() >= Livro.MAX_LINES) break;
            Map<String,Object> l = record("entrada", d, "Pedido " + number + " (" + (source.equals("bling") ? "Bling" : "Nuvemshop") + ")", v, Cats.VENDA, "", "", new ArrayList<>(), source, ref, false, ""); l.put("pessoa", str(o, "cliente")); if (!str(o, "empresa").isEmpty()) { l.put("empresa", str(o, "empresa")); l.put("canal", source.equals("nuvemshop") ? "Nuvemshop" : ""); } op.line(l); byRef.put(ref, Json.str(l.get("id")));
        }
        Map<String,Map<String,Object>> latest = new HashMap<>(); for (Object o : book.table(Livro.LINHAS).values()) { Map<String,Object> l = Json.map(o); String serie = str(l, "serie"); if (serie.isEmpty()) continue; Map<String,Object> was = latest.get(serie); if (was == null || str(l, "data").compareTo(str(was, "data")) > 0) latest.put(serie, l); }
        for (Map.Entry<String,Map<String,Object>> e : latest.entrySet()) {
            if (book.table(Livro.CONFIG).containsKey("parou:" + e.getKey())) continue; Map<String,Object> l = e.getValue(); int every = (int) Json.num(l.get("recorrente")); LocalDate last = Valor.iso(str(l, "data")); if (every < 1 || last == null) continue;
            LocalDate next = Valor.onDay(last.plusMonths(1), every); for (int i = 0; i < 24 && !next.isAfter(t.plusDays(31)); i++, next = Valor.onDay(next.plusMonths(1), every)) {
                List<Object> parts = new ArrayList<>(); parts.add(part(Json.num(l.get("valor")), next, null)); Map<String,Object> n = record(str(l, "tipo"), next, str(l, "descricao"), Json.num(l.get("valor")), str(l, "categoria"), str(l, "pessoa_id"), str(l, "itens"), parts, "manual", "", false, str(l, "obs")); n.put("recorrente", (long) every); n.put("serie", e.getKey()); for (String k : new String[]{"empresa", "canal"}) if (!str(l, k).isEmpty()) n.put(k, str(l, k)); op.line(n);
            }
        }
        book.commit(op, false);
    }

    private Map<String,Object> das(YearMonth m) { return Das.estimate(Json.map(book.table(Livro.CONFIG).get("das")), contas().revenueByMonth(), m); }

    private List<Object> byCategory(Contas.Sum now, Contas.Sum before) {
        List<Map.Entry<String,Long>> l = new ArrayList<>(now.cat.entrySet()); l.sort((a, b) -> Long.compare(b.getValue(), a.getValue())); long all = 0; for (long v : now.cat.values()) all += v; List<Object> out = new ArrayList<>();
        for (Map.Entry<String,Long> e : l) { Map<String,Object> m = new LinkedHashMap<>(); m.put("categoria", e.getKey()); m.put("valor", e.getValue()); m.put("pct", all == 0 ? 0L : Math.round(e.getValue() * 100.0 / all)); m.put("antes", before.cat.getOrDefault(e.getKey(), 0L)); out.add(m); }
        return out;
    }
    private static Map<String,Object> numbers(Contas.Sum s) {
        Map<String,Object> m = new LinkedHashMap<>(); m.put("recebido", s.recebido); m.put("a_receber", s.aReceber); m.put("pago", s.pago); m.put("a_pagar", s.aPagar); m.put("resultado", s.lucro()); m.put("faturamento", s.faturamento); m.put("outras_receitas", s.outras); m.put("custos", s.custos); m.put("pessoal", s.pessoal); m.put("lucro", s.lucro()); m.put("sobra_caixa", s.recebido - s.pago); m.put("a_receber_total", s.aReceberTotal); m.put("a_pagar_total", s.aPagarTotal); m.put("atrasado_receber", s.atrasadoReceber); m.put("atrasado_pagar", s.atrasadoPagar); m.put("repetidas_fora_da_soma", s.retido); m.put("repetidas_quantas", (long) s.nRetido); return m;
    }

    /* ---- company and sales channel ---- */
    static final String SEM = "(sem)";
    private static boolean bate(Map<String,Object> l, String k, String want) { String v = str(l, k); return want.isEmpty() || (want.equals(SEM) ? v.isEmpty() : Text.key(v).equals(Text.key(want))); }
    /** Only the lines of one company, of one channel, or of both. What looks repeated was decided looking at the whole book. */
    private Contas so(String empresa, String canal) { return empresa.isEmpty() && canal.isEmpty() ? contas() : contas().so(r -> bate(r.m, "empresa", empresa) && bate(r.m, "canal", canal)); }
    /** Sales, costs and result of each company or channel in a period, biggest first; what was not marked comes last. */
    private List<Object> grupos(Contas c, LocalDate de, LocalDate ate, String key) {
        Map<String,long[]> g = new LinkedHashMap<>(); Map<String,String> nomes = new HashMap<>();
        if (key.equals("empresa")) for (Object o : port.empresas()) { String id = str(Json.map(o), "id"); g.put(Text.key(id), new long[3]); nomes.put(Text.key(id), id); } else for (String n : Canal.canais(port.empresas())) { g.put(Text.key(n), new long[3]); nomes.put(Text.key(n), n); }
        for (Contas.Row r : c.rows) { if (!r.linked.isEmpty() || c.transfer(r) || r.day.isBefore(de) || r.day.isAfter(ate) || c.doubts.containsKey(r.id) && c.doubts.get(r.id).out) continue; boolean sale = r.in() && r.cat.equals(Cats.VENDA) && !c.repeatsOrders(r), cost = !r.in() && !r.cat.equals(Cats.PESSOAL); if (!sale && !(cost && key.equals("empresa"))) continue; String v = str(r.m, key), k = Text.key(v); nomes.putIfAbsent(k, v); long[] x = g.computeIfAbsent(k, z -> new long[3]); if (sale) { x[0] += r.value; x[1]++; } else x[2] += r.value; }
        long all = 0; for (long[] x : g.values()) all += x[0]; List<Map.Entry<String,long[]>> l = new ArrayList<>(g.entrySet()); l.sort((a, b) -> a.getKey().isEmpty() != b.getKey().isEmpty() ? (a.getKey().isEmpty() ? 1 : -1) : Long.compare(b.getValue()[0], a.getValue()[0]));
        List<Object> out = new ArrayList<>(); for (Map.Entry<String,long[]> e : l) { long[] x = e.getValue(); if (e.getKey().isEmpty() && x[0] == 0 && x[2] == 0) continue; String v = nomes.get(e.getKey()); Map<String,Object> m = new LinkedHashMap<>(); m.put("id", e.getKey().isEmpty() ? SEM : v); m.put("nome", e.getKey().isEmpty() ? (key.equals("canal") ? "Sem canal" : "Sem empresa") : key.equals("empresa") ? empresa(v) : v); m.put("valor", x[0]); m.put("quantos", x[1]); m.put("custos", x[2]); m.put("resultado", x[0] - x[2]); m.put("pct", all == 0 ? 0L : Math.round(x[0] * 100.0 / all)); out.add(m); }
        return out;
    }
    /** {what, company, channel} of a sentence about channels; null when it is not one. */
    private String[] canalPedido(String said) {
        List<Object> emp = port.empresas(); if (emp == null || emp.isEmpty()) return null; String s = Fala.clean(said), k = Text.fold(s); Matcher m;
        if (k.matches("(?:quais (?:sao )?(?:os )?|mostr\\w+ (?:os )?|lista\\w* (?:os )?|que )(?:meus )?canais(?: de vendas?)?(?: (?:eu )?(?:tenho|cadastr\\w+))?(?: .{2,45})?")) { Canal c = Canal.ler(s, emp, true, false); return new String[]{"listar", c.empresa, ""}; }
        if ((m = Pattern.compile("^(?:cadastr\\w+|adicion\\w+|cri(?:e|a|ar)|inclu\\w+|registr\\w+|colo(?:ca|que)) (?:o |um |mais um )?(?:novo )?canal(?: de vendas?)?(?: chamado)? (.{2,40}?)(?: (?:n[ao]|para a?|pra|d[ao]|em) (?:empresa )?(.{2,45}))?$").matcher(k)).find()) {
            String id = ""; if (m.group(2) != null) { Canal c = Canal.ler(s.substring(m.start(2)), emp, true, true); id = c.empresa; if (id.isEmpty()) return null; } else if (emp.size() == 1) id = str(Json.map(emp.get(0)), "id"); return new String[]{"cadastrar", id, Fala.capital(s.substring(m.start(1), m.end(1)))}; }
        if (k.matches("(?:(?:a |essa |esta )?(?:ultima )?venda|(?:o |esse |este )?(?:ultimo )?(?:lancamento|gasto|recebimento)|(?:a |essa )?(?:ultima )?(?:compra|despesa)) (?:foi|e|veio|chegou|entrou) .*") || k.matches("(?:mud\\w+|troc\\w+|corrij\\w+|marqu\\w+|marca|coloqu\\w+|coloca|pass\\w+|poe) (?:a |o |essa |esse |esta |este )?(?:(?:ultim[ao] )?(?:venda|lancamento|gasto|compra|recebimento)|(?:canal|empresa)(?: de vendas?)?(?: d[ao] (?:ultim[ao] )?(?:venda|lancamento|gasto|compra))?) (?:para|pra|como|em|n[ao]|d[ao]|pel[ao]) .*")) {
            Canal c = Canal.ler(s.replaceFirst("(?iu)\\b(?:para|pra|como) (?=\\S)", " "), emp, true, true); return c.vazio() ? null : new String[]{"marcar", c.empresa, c.canal}; }
        return null;
    }
    private String canais(String said) {
        String[] p = canalPedido(said); List<Object> emp = port.empresas(); if (p == null) return "SEM_DADOS: Diga, por exemplo: a última venda foi pela " + (emp.isEmpty() || Canal.canais(emp).isEmpty() ? "loja física" : Canal.canais(emp).iterator().next()) + ".";
        if (p[0].equals("listar")) { List<String> l = new ArrayList<>(); for (Object o : emp) { Map<String,Object> e = Json.map(o); if (!p[1].isEmpty() && !p[1].equals(str(e, "id"))) continue; List<String> c = new ArrayList<>(); for (Object x : Json.list(e.get("canais"))) c.add(Json.str(x)); l.add(str(e, "nome") + ": " + (c.isEmpty() ? "nenhum canal cadastrado" : String.join(", ", c))); } return String.join(". ", l) + "."; }
        if (p[0].equals("cadastrar")) { if (p[1].isEmpty()) return "SEM_DADOS: Em qual empresa? Diga: cadastre o canal " + p[2] + " na " + str(Json.map(emp.get(0)), "nome") + "."; String no = port.canal(p[1], p[2]); return no.isEmpty() ? "Cadastrei o canal " + p[2] + " em " + empresa(p[1]) + "." : "SEM_DADOS: " + no; }
        Map<String,Object> last = null; for (Object o : book.table(Livro.LINHAS).values()) { Map<String,Object> l = Json.map(o); if (str(l, "origem").matches("nuvemshop|bling|extrato") || !p[2].isEmpty() && !str(l, "tipo").equals("entrada") || Text.fold(said).contains("venda") && !str(l, "tipo").equals("entrada")) continue; if (last == null || str(l, "criado").compareTo(str(last, "criado")) > 0 || str(l, "criado").equals(str(last, "criado")) && str(l, "id").compareTo(str(last, "id")) > 0) last = l; }
        if (last == null) return "SEM_DADOS: Não achei lançamento para marcar."; Livro.Op op = book.op("marcar empresa e canal"); Map<String,Object> l = op.edit(Livro.LINHAS, str(last, "id"));
        if (!p[2].isEmpty()) l.put("canal", p[2]); if (!p[1].isEmpty()) l.put("empresa", p[1]); op.line(l); book.commit(op);
        return "Marquei " + str(l, "descricao") + " de " + Valor.money(Json.num(l.get("valor"))) + dito(str(l, "empresa"), str(l, "canal")) + "." + (str(l, "empresa").isEmpty() ? " Falta dizer a empresa." : "");
    }

    public synchronized Map<String,Object> report(YearMonth month) { return report(month, "", ""); }
    /** The month compared with the one before: everything, one company, one channel, or both. */
    public synchronized Map<String,Object> report(YearMonth month, String empresa, String canal) {
        LocalDate t = today(); Contas c = so(empresa, canal); Contas.Sum s = c.sum(month.atDay(1), month.atEndOfMonth(), t), b = c.sum(month.minusMonths(1).atDay(1), month.minusMonths(1).atEndOfMonth(), t);
        Map<String,Object> m = numbers(s); m.put("mes", month.toString()); m.put("por_categoria", byCategory(s, b)); m.put("fornecedor", s.cat.getOrDefault(Cats.FORNECEDOR, 0L)); m.put("vendas", (long) s.vendas); m.put("ticket_medio", s.vendas == 0 ? 0L : s.faturamento / s.vendas); m.put("margem_pct", s.receitas() <= 0 ? null : (Object) Math.round(s.lucro() * 100.0 / s.receitas())); m.put("sobra_apos_pessoal", s.lucro() - s.pessoal);
        m.put("antes", numbers(b));
        List<Contas.Row> big = new ArrayList<>(); List<Object> late = new ArrayList<>(); int repeated = 0;
        for (Contas.Row r : c.rows) { if (!r.in() && r.linked.isEmpty() && !c.transfer(r) && !r.day.isBefore(month.atDay(1)) && !r.day.isAfter(month.atEndOfMonth()) && !(c.doubts.containsKey(r.id) && c.doubts.get(r.id).out)) big.add(r); }
        big.sort((x, y) -> Long.compare(y.value, x.value)); List<Object> top = new ArrayList<>(); for (Contas.Row r : big.subList(0, Math.min(5, big.size()))) { Map<String,Object> x = new LinkedHashMap<>(); x.put("id", r.id); x.put("descricao", r.desc); x.put("pessoa", str(r.m, "pessoa")); x.put("categoria", r.cat); x.put("valor", r.value); x.put("data", r.day.toString()); top.add(x); }
        m.put("maiores_gastos", top);
        m.put("por_empresa", grupos(so("", canal), month.atDay(1), month.atEndOfMonth(), "empresa")); m.put("por_canal", grupos(so(empresa, ""), month.atDay(1), month.atEndOfMonth(), "canal")); m.put("empresa", empresa); m.put("canal", canal);
        for (Object o : due(0)) if (c.has(str(Json.map(o), "id")) && Boolean.TRUE.equals(Json.map(o).get("atrasada")) && late.size() < 100) late.add(o); m.put("atrasados", late); m.put("repetidas", (long) c.doubts.size());
        Map<String,Object> open = new LinkedHashMap<>(); open.put("quantos", (long) s.nSemClasse); open.put("saidas", s.semClasseSaida); open.put("entradas", s.semClasseEntrada); m.put("a_classificar", open);
        m.put("recorrentes", c.recurring(t)); Map<String,Object> d = das(month); m.put("das", d);
        List<Object> ahead = due(30); ahead.removeIf(o -> !c.has(str(Json.map(o), "id"))); long in = 0, out = 0; for (Object o : ahead) { Map<String,Object> x = Json.map(o); if ("entrada".equals(x.get("tipo"))) in += Json.num(x.get("valor")); else out += Json.num(x.get("valor")); } Map<String,Object> next = new LinkedHashMap<>(); next.put("entra", in); next.put("sai", out); m.put("proximos_30_dias", next);
        StringBuilder x = new StringBuilder("Fechamento de ").append(month(month)).append(empresa.isEmpty() ? "" : ", " + (empresa.equals(SEM) ? "sem empresa" : empresa(empresa))).append(canal.isEmpty() ? "" : ", canal " + (canal.equals(SEM) ? "não informado" : canal)).append(". Faturamento ").append(Valor.money(s.faturamento)).append(", recebido ").append(Valor.money(s.recebido)).append(", custos da empresa ").append(Valor.money(s.custos)).append(", resultado ").append(Valor.money(s.lucro())).append('.');
        if (b.receitas() + b.custos > 0) x.append(" No mês anterior o resultado foi ").append(Valor.money(b.lucro())).append('.'); if (!top.isEmpty()) x.append(" Maior saída: ").append(big.get(0).desc).append(", ").append(Valor.money(big.get(0).value)).append('.');
        x.append(" Fornecedor ").append(Valor.money(s.cat.getOrDefault(Cats.FORNECEDOR, 0L))).append(", pessoal ").append(Valor.money(s.pessoal)).append(". A receber ").append(Valor.money(s.aReceber)).append('.'); if (s.atrasadoReceber > 0) x.append(" Atrasado para receber: ").append(Valor.money(s.atrasadoReceber)).append('.');
        x.append(open(s)).append(held(s)); if (empresa.isEmpty() && canal.isEmpty()) for (String g : new String[]{"por_empresa", "por_canal"}) { List<String> y = new ArrayList<>(); for (Object o : Json.list(m.get(g))) if (Json.num(Json.map(o).get("valor")) > 0) y.add(str(Json.map(o), "nome") + " " + Valor.money(Json.num(Json.map(o).get("valor")))); if (y.size() > 1) x.append(g.equals("por_empresa") ? " Vendas por empresa: " : " Vendas por canal: ").append(String.join(", ", y)).append('.'); }
        if (empresa.isEmpty() && canal.isEmpty() && Json.list(d.get("falta")).isEmpty()) x.append(" DAS estimado: ").append(Valor.money(Json.num(d.get("valor")))).append(", vence em ").append(Valor.br(Json.str(d.get("vence")))).append(". ").append(Das.WARNING);
        m.put("texto", x.toString()); return m;
    }

    public synchronized Map<String,Object> view(Map<String,Object> filter) {
        Map<String,Object> f = filter == null ? new LinkedHashMap<>() : filter; sync(); LocalDate t = today(), de = Valor.iso(str(f, "de")), ate = Valor.iso(str(f, "ate")); boolean dated = de != null || ate != null;
        LocalDate a = de != null ? de : (ate != null ? ate : t).withDayOfMonth(1), z = ate != null ? ate : a.withDayOfMonth(a.lengthOfMonth()); String emp = str(f, "empresa"), canal = str(f, "canal"); Contas all = contas(), c = so(emp, canal); Contas.Sum s = c.sum(a, z, t);
        boolean month = a.getDayOfMonth() == 1 && z.equals(a.plusMonths(1).minusDays(1)); long days = ChronoUnit.DAYS.between(a, z) + 1; Contas.Sum before = month ? c.sum(a.minusMonths(1), a.minusDays(1), t) : c.sum(a.minusDays(days), a.minusDays(1), t);
        Map<String,Object> out = new LinkedHashMap<>(); Map<String,Object> sum = numbers(s); sum.put("por_categoria", byCategory(s, before)); sum.put("de", a.toString()); sum.put("ate", z.toString()); out.put("resumo", sum);
        List<Contas.Row> rows = new ArrayList<>(); for (Contas.Row r : c.rows) if (fits(r, f, c, dated, a, z, t)) rows.add(r); rows.sort((x, y) -> y.day.equals(x.day) ? y.id.compareTo(x.id) : y.day.compareTo(x.day));
        int skip = (int) Math.max(0, Json.num(f.get("pular"))), limit = f.get("limite") == null ? 300 : (int) Math.max(0, Math.min(2000, Json.num(f.get("limite")))); List<Object> lines = new ArrayList<>(); for (int i = skip; i < rows.size() && lines.size() < limit; i++) lines.add(shown(rows.get(i), c)); out.put("linhas", lines); out.put("total_linhas", (long) rows.size());
        out.put("clientes", clients(all, t)); out.put("pendencias", pending(all)); out.put("relatorio", report(YearMonth.from(z), emp, canal)); out.put("das", das(YearMonth.from(z)));
        Map<String,Object> options = new LinkedHashMap<>(); options.put("categorias", new ArrayList<Object>(categories())); options.put("regimes", new ArrayList<Object>(Arrays.asList("mei", "simples"))); options.put("atividades", new ArrayList<Object>(Arrays.asList("comercio", "servico", "comercio_servico"))); options.put("das", Livro.copy(Json.map(book.table(Livro.CONFIG).get("das")))); options.put("regras", Livro.copy(book.table(Livro.REGRAS))); options.put("empresas", new ArrayList<Object>(port.empresas())); Set<String> known = new java.util.LinkedHashSet<>(Canal.canais(port.empresas())); Set<String> keys = new HashSet<>(); for (String k : known) keys.add(Text.key(k)); for (Contas.Row r : all.rows) { String v = str(r.m, "canal"); if (!v.isEmpty() && keys.add(Text.key(v))) known.add(v); } options.put("canais", new ArrayList<Object>(known)); out.put("opcoes", options);
        List<Object> notes = new ArrayList<>(); if (!book.broken.isEmpty()) notes.add(book.broken); String personal = emp.isEmpty() && canal.isEmpty() ? c.personalAlert(t) : null; if (personal != null) notes.add(personal); if (s.atrasadoReceber > 0) notes.add("Atrasado para receber: " + Valor.money(s.atrasadoReceber) + "."); if (s.atrasadoPagar > 0) notes.add("Contas atrasadas: " + Valor.money(s.atrasadoPagar) + "."); if (!c.doubts.isEmpty()) notes.add(c.doubts.size() + " possíveis repetições para conferir."); if (s.nSemClasse > 0) notes.add(s.nSemClasse + " lançamentos sem categoria no período."); out.put("avisos", notes);
        return out;
    }
    private boolean fits(Contas.Row r, Map<String,Object> f, Contas c, boolean dated, LocalDate a, LocalDate z, LocalDate t) {
        if (dated) { boolean in = !r.day.isBefore(a) && !r.day.isAfter(z); for (Contas.Ev e : r.events) in |= !e.day.isBefore(a) && !e.day.isAfter(z); if (!in) return false; }
        String cat = str(f, "categoria"), type = str(f, "tipo"), status = str(f, "status"), q = Text.key(str(f, "busca")), tab = str(f, "aba");
        if (!cat.isEmpty() && !r.cat.equals(cat) || !type.isEmpty() && !r.type.equals(type) || tab.equals("vendas") && !r.in() || tab.equals("despesas") && r.in()) return false;
        if (!bate(r.m, "empresa", str(f, "empresa")) || !bate(r.m, "canal", str(f, "canal"))) return false;
        if (!q.isEmpty() && !Text.key(str(r.m, "canal") + " " + r.desc + " " + str(r.m, "pessoa") + " " + str(r.m, "itens") + " " + r.cat + " " + r.id + " " + r.person).contains(q)) return false;
        boolean open = false, late = false; for (Contas.Ev e : r.events) if (!e.paid && !r.order()) { open = true; late |= e.day.isBefore(t); }
        switch (status) { case "aberto": return open; case "atrasado": return late; case "pago": return !open; case "conferir": return r.review; case "repetida": return c.doubts.containsKey(r.id); default: return true; }
    }
    private Map<String,Object> shown(Contas.Row r, Contas c) {
        Map<String,Object> m = Json.map(Livro.copy(r.m)); Contas.Doubt d = c.doubts.get(r.id); if (d != null) { Map<String,Object> x = new LinkedHashMap<>(); x.put("id", d.other); x.put("porque", d.why); x.put("tipo", d.kind); x.put("parcela", (long) d.part); m.put("possivel_repetida", x); } return m;
    }
    private List<Object> clients(Contas c, LocalDate t) {
        Map<String,long[]> sums = new HashMap<>(); Map<String,String> last = new HashMap<>();
        for (Contas.Row r : c.rows) { if (r.person.isEmpty() || !r.linked.isEmpty() || c.doubts.containsKey(r.id) && c.doubts.get(r.id).out) continue; long[] s = sums.computeIfAbsent(r.person, k -> new long[4]); s[r.in() ? 0 : 1] += r.value; for (Contas.Ev e : r.events) if (!e.paid) { s[r.in() ? 2 : 3] += e.value; } if (r.day.toString().compareTo(last.getOrDefault(r.person, "")) > 0) last.put(r.person, r.day.toString()); }
        List<Object> out = new ArrayList<>(); for (Map.Entry<String,Object> e : book.table(Livro.PESSOAS).entrySet()) { Map<String,Object> p = Json.map(Livro.copy(e.getValue())); long[] s = sums.getOrDefault(e.getKey(), new long[4]); p.put("comprou", s[0]); p.put("gasto", s[1]); p.put("a_receber", s[2]); p.put("a_pagar", s[3]); p.put("ultima", last.getOrDefault(e.getKey(), "")); out.add(p); }
        out.sort((x, y) -> Text.key(str(Json.map(x), "nome")).compareTo(Text.key(str(Json.map(y), "nome")))); return out;
    }
    private List<Object> pending(Contas c) {
        List<Object> out = new ArrayList<>();
        for (Contas.Doubt d : c.doubts.values()) { if (out.size() >= 200) break; Map<String,Object> m = new LinkedHashMap<>(); m.put("tipo", d.kind); m.put("id", d.id); m.put("outro", d.other); m.put("parcela", (long) d.part); m.put("porque", d.why); m.put("linha", Livro.copy(c.byId.get(d.id).m)); m.put("linha_outra", Livro.copy(c.byId.get(d.other).m)); out.add(m); }
        int n = 0; for (Contas.Row r : c.rows) { if (!r.linked.isEmpty() || c.doubts.containsKey(r.id) || !r.review && !r.cat.equals(Cats.ABERTA)) continue; if (++n > 200) break; Map<String,Object> m = new LinkedHashMap<>(); m.put("tipo", r.review ? "conferir" : "classificar"); m.put("id", r.id); m.put("porque", r.review ? "veio de uma notificação de Pix" : "sem categoria"); m.put("linha", Livro.copy(r.m)); out.add(m); }
        return out;
    }

    /* ================================================= edits from the screen ================================================= */
    public synchronized String save(Map<String,Object> in) {
        if (!book.broken.isEmpty()) return book.broken;
        String id = str(in, "id"); Map<String,Object> old = id.isEmpty() ? null : book.line(id); if (!id.isEmpty() && old == null) return "Esse lançamento não existe mais.";
        Map<String,Object> m = old == null ? new LinkedHashMap<>() : Json.map(Livro.copy(old)); for (Map.Entry<String,Object> e : in.entrySet()) if (Arrays.asList("tipo", "data", "descricao", "valor", "categoria", "pessoa_id", "pessoa", "itens", "parcelas", "conferir", "obs", "empresa", "canal").contains(e.getKey())) m.put(e.getKey(), Livro.copy(e.getValue()));
        String type = str(m, "tipo"); LocalDate day = Valor.iso(str(m, "data")); if (day == null && str(m, "data").isEmpty()) day = today(); long value = Json.num(m.get("valor"));
        if (!type.equals("entrada") && !type.equals("saida")) return "Diga se é entrada ou saída."; if (day == null) return "Data inválida."; if (value <= 0 || value > Valor.MAX) return "Coloque um valor maior que zero.";
        String cat = str(m, "categoria"); if (cat.isEmpty()) cat = type.equals("entrada") ? Cats.VENDA : Cats.ABERTA; if (!categories().contains(cat)) return "Categoria desconhecida: " + cat + ".";
        if (str(m, "descricao").length() > 200 || str(m, "obs").length() > 500 || str(m, "itens").length() > 500) return "Texto longo demais.";
        if (type.equals("saida")) { if (!str(m, "canal").isEmpty()) m.put("canal", ""); } else if (str(m, "canal").length() > 40) return "Nome de canal longo demais.";
        if (in.containsKey("empresa") && !str(m, "empresa").isEmpty()) { boolean known = false; for (Object o : port.empresas()) known |= str(Json.map(o), "id").equals(str(m, "empresa")); if (!known) return "Empresa desconhecida."; }
        if (!str(m, "canal").isEmpty() && str(m, "empresa").isEmpty()) { String owner = Canal.dona(port.empresas(), str(m, "canal")); if (!owner.isEmpty()) m.put("empresa", owner); }
        List<Object> parts = new ArrayList<>(); long sum = 0; for (Object o : Json.list(m.get("parcelas"))) { Map<String,Object> p = Json.map(o); long v = Json.num(p.get("valor")); LocalDate due = Valor.iso(str(p, "vence")), paid = Valor.iso(str(p, "paga_em")); if (v <= 0 || due == null || paid == null && !str(p, "paga_em").isEmpty()) return "Parcela com valor ou data inválida."; Map<String,Object> n = part(v, due, paid); n.put("lembrete", str(p, "lembrete")); parts.add(n); sum += v; }
        if (!parts.isEmpty() && sum != value) return "As parcelas somam " + Valor.money(sum) + " e o total é " + Valor.money(value) + ".";
        Livro.Op op = book.op(old == null ? "lançar" : "editar"); String pid = str(m, "pessoa_id"), name = str(m, "pessoa");
        if (!pid.isEmpty() && book.person(pid) == null) return "Pessoa desconhecida: " + pid + ".";
        if (old != null && !name.equals(str(old, "pessoa")) && pid.equals(str(old, "pessoa_id"))) pid = ""; // the name was retyped
        if (pid.isEmpty() && !name.isEmpty()) { List<String> l = people(name, "", type.equals("saida")); if (l.size() == 1 && Nomes.like(Nomes.key(name), Nomes.key(name(l.get(0)))) == 2) pid = l.get(0); else pid = person(op, "novo", name, "", type.equals("saida")); }
        if (!pid.isEmpty() && (in.containsKey("telefone") || in.containsKey("email") || in.containsKey("documento"))) { Map<String,Object> p = op.edit(Livro.PESSOAS, pid); for (String k : new String[]{"telefone", "email", "documento"}) if (!str(in, k).isEmpty()) p.put(k, str(in, k)); op.put(Livro.PESSOAS, pid, p); }
        m.put("id", old == null ? book.newLine() : id); m.put("tipo", type); m.put("data", day.toString()); m.put("descricao", str(m, "descricao").isEmpty() ? (type.equals("entrada") ? "Venda" : "Gasto") : str(m, "descricao")); m.put("valor", value); m.put("categoria", cat); m.put("pessoa_id", pid); m.put("pessoa", pid.isEmpty() ? name : name(pid)); m.put("parcelas", parts);
        if (old == null) { m.put("itens", str(m, "itens")); m.put("origem", "manual"); m.put("ref", ""); m.put("conferir", false); m.put("obs", str(m, "obs")); m.put("criado", port.now().withNano(0).toString()); }
        op.line(m); book.commit(op); return "";
    }

    public synchronized String remove(String id) {
        Livro.Op op = book.op("apagar"); Map<String,Object> l = book.line(id); if (l == null) return "Esse lançamento não existe mais.";
        Map<String,Object> t = new LinkedHashMap<>(); t.put("linha", Livro.copy(l)); t.put("em", today().toString()); op.put(Livro.LIXEIRA, id, t); op.put(Livro.LINHAS, id, null);
        for (String other : new ArrayList<>(book.table(Livro.LINHAS).keySet())) if (str(book.line(other), "ligado").equals(id)) { Map<String,Object> x = op.edit(Livro.LINHAS, other); x.put("ligado", ""); op.line(x); }
        // Removing the newest month of a bill that repeats stops it; removing an older one does not.
        if (!str(l, "serie").isEmpty()) { boolean newest = true; for (Object o : book.table(Livro.LINHAS).values()) { Map<String,Object> x = Json.map(o); if (str(x, "serie").equals(str(l, "serie")) && str(x, "data").compareTo(str(l, "data")) > 0) newest = false; } if (newest) op.put(Livro.CONFIG, "parou:" + str(l, "serie"), true); }
        book.commit(op); return "";
    }
    public synchronized String restore(String id) {
        Map<String,Object> t = Json.map(book.table(Livro.LIXEIRA).get(id)); if (t.isEmpty()) return "Não está na lixeira."; Livro.Op op = book.op("restaurar"); Map<String,Object> l = Json.map(Livro.copy(t.get("linha"))); for (Object p : Json.list(l.get("parcelas"))) Json.map(p).put("lembrete", ""); l.put("ligado", "");
        op.line(l); op.put(Livro.LIXEIRA, id, null); if (!str(l, "serie").isEmpty()) op.put(Livro.CONFIG, "parou:" + str(l, "serie"), null); book.commit(op); return "";
    }
    /** What is in the bin, newest first. */
    public synchronized List<Object> trash() { List<Object> l = new ArrayList<>(); for (Object o : book.table(Livro.LIXEIRA).values()) l.add(0, Livro.copy(o)); return l; }

    public synchronized String saveClient(Map<String,Object> in) {
        if (!book.broken.isEmpty()) return book.broken; String id = str(in, "id"), name = str(in, "nome"); Livro.Op op = book.op("pessoa");
        Map<String,Object> p = id.isEmpty() ? null : op.edit(Livro.PESSOAS, id); if (!id.isEmpty() && p == null) return "Essa pessoa não existe mais."; if (p == null && name.isEmpty()) return "Escreva o nome.";
        for (String k : new String[]{"nome", "telefone", "email", "documento", "obs"}) if (str(in, k).length() > 200) return "Texto longo demais.";
        if (p == null) { p = new LinkedHashMap<>(); id = book.newPerson("fornecedor".equals(str(in, "tipo"))); p.put("id", id); }
        if ("fornecedor".equals(str(in, "tipo"))) p.put("fornecedor", true);
        for (String k : new String[]{"nome", "telefone", "email", "documento", "obs"}) if (in.containsKey(k) && !(k.equals("nome") && name.isEmpty())) p.put(k, str(in, k)); else if (!p.containsKey(k)) p.put(k, "");
        op.put(Livro.PESSOAS, id, p);
        for (String line : new ArrayList<>(book.table(Livro.LINHAS).keySet())) { Map<String,Object> l = book.line(line); if (str(l, "pessoa_id").equals(id) && !str(l, "pessoa").equals(str(p, "nome"))) { l = op.edit(Livro.LINHAS, line); l.put("pessoa", str(p, "nome")); op.line(l); } }
        book.commit(op); return "";
    }

    /** @param parcela position in "parcelas", starting at 0. A line without installments accepts 0 only when it is an unpaid order. */
    public synchronized String settle(String id, int parcela, String dia) {
        Map<String,Object> l = book.line(id); if (l == null) return "Esse lançamento não existe mais."; LocalDate d = str(dia).isEmpty() ? today() : Valor.iso(dia); if (d == null) return "Data inválida.";
        List<Object> parts = Json.list(l.get("parcelas")); if (parcela < 0 || parcela >= parts.size()) return "Essa parcela não existe."; if (!str(Json.map(parts.get(parcela)), "paga_em").isEmpty()) return "Essa parcela já está paga.";
        Livro.Op op = book.op("dar baixa"); pay(op, id, parcela, Json.num(Json.map(parts.get(parcela)).get("valor")), d); book.commit(op); return "";
    }
    private static String str(String s) { return s == null ? "" : s.trim(); }

    /** "They are the same": the two are linked and count once. Nothing is erased. */
    public synchronized String same(String id, String other) {
        Map<String,Object> a = book.line(id), b = book.line(other); if (a == null || b == null || id.equals(other)) return "Esses lançamentos não existem mais.";
        if (!str(a, "ligado").isEmpty() || !str(b, "ligado").isEmpty()) return "Um deles já está ligado a outro.";
        if (Contas.rank(str(a, "origem")) > Contas.rank(str(b, "origem"))) { String x = id; id = other; other = x; }
        Contas.Doubt d = contas().doubts.get(id); int part = d != null && d.other.equals(other) ? d.part : -1;
        Livro.Op op = book.op("é a mesma"); Map<String,Object> low = op.edit(Livro.LINHAS, id), high = op.edit(Livro.LINHAS, other);
        List<Object> parts = Json.list(high.get("parcelas")); if (part < 0) for (int i = 0; i < parts.size(); i++) if (Json.num(Json.map(parts.get(i)).get("valor")) == Json.num(low.get("valor")) && str(Json.map(parts.get(i)), "paga_em").isEmpty()) { part = i; break; }
        low.put("ligado", other); low.put("parcela_ligada", (long) Math.max(part, 0)); op.line(low);
        if (str(high, "categoria").equals(Cats.ABERTA) && !str(low, "categoria").equals(Cats.ABERTA)) { high.put("categoria", str(low, "categoria")); op.line(high); }
        if (part >= 0 && part < parts.size() && str(Json.map(parts.get(part)), "paga_em").isEmpty()) pay(op, other, part, Json.num(Json.map(parts.get(part)).get("valor")), Valor.iso(str(low, "data")));
        book.commit(op); return "";
    }
    /** "They are different": never asked again. */
    public synchronized String distinct(String id, String other) { if (book.line(id) == null || book.line(other) == null) return "Esses lançamentos não existem mais."; Livro.Op op = book.op("são diferentes"); op.put(Livro.DISTINTOS, Contas.pair(id, other), true); book.commit(op); return ""; }
    /** Checked by the person; a category may come together, and may become a rule. */
    public synchronized String confirm(String id, String category, boolean learn) {
        if (book.line(id) == null) return "Esse lançamento não existe mais."; Livro.Op op = book.op("conferir"); Map<String,Object> l = op.edit(Livro.LINHAS, id); String cat = str(category);
        if (!cat.isEmpty()) { if (!categories().contains(cat)) return "Categoria desconhecida: " + cat + "."; l.put("categoria", cat); }
        l.put("conferir", false); op.line(l);
        if (learn && !cat.isEmpty()) { String key = Text.key(str(l, "pessoa").isEmpty() ? str(l, "descricao").replaceAll("\\d+", " ") : str(l, "pessoa")); if (key.length() >= 3) { op.put(Livro.REGRAS, key, cat); applyRule(op, key, cat); } }
        book.commit(op); return "";
    }
    public synchronized String rule(String words, String category) { String no = teach(str(words), categories().contains(str(category)) ? str(category) : ""); return no.startsWith("SEM_DADOS: ") ? no.substring(11) : ""; }
    public synchronized String addCategory(String name) {
        String n = str(name); if (n.length() < 3 || n.length() > 30 || !n.matches("[\\p{L}0-9 \\-]+")) return "Nome de categoria inválido."; if (!Cats.named(n, categories()).isEmpty()) return "Essa categoria já existe.";
        Livro.Op op = book.op("categoria"); List<Object> l = new ArrayList<>(Json.list(book.table(Livro.CONFIG).get("categorias"))); l.add(n); op.put(Livro.CONFIG, "categorias", l); book.commit(op); return "";
    }
    /** {regime: mei|simples, atividade, inicio: AAAA-MM, historico: {AAAA-MM: centavos}}; informed months are kept. */
    public synchronized String dasSettings(Map<String,Object> in) {
        Map<String,Object> d = Json.map(Livro.copy(Json.map(book.table(Livro.CONFIG).get("das"))));
        String regime = str(in, "regime"); if (!regime.isEmpty()) { if (!regime.matches("mei|simples")) return "Regime: mei ou simples."; d.put("regime", regime); }
        String what = str(in, "atividade"); if (!what.isEmpty()) { if (!what.matches("comercio|servico|comercio_servico")) return "Atividade desconhecida."; d.put("atividade", what); }
        if (in.containsKey("inicio")) { String s = str(in, "inicio"); if (!s.isEmpty() && !s.matches("\\d{4}-(?:0[1-9]|1[0-2])")) return "Início no formato AAAA-MM."; d.put("inicio", s); }
        Map<String,Object> h = Json.map(d.get("historico")); for (Map.Entry<String,Object> e : Json.map(in.get("historico")).entrySet()) { if (!e.getKey().matches("\\d{4}-(?:0[1-9]|1[0-2])")) return "Mês no formato AAAA-MM."; if (e.getValue() == null) h.remove(e.getKey()); else if (!(e.getValue() instanceof Number) || Json.num(e.getValue()) < 0) return "Faturamento inválido em " + e.getKey() + "."; else h.put(e.getKey(), Json.num(e.getValue())); }
        d.put("historico", h); Livro.Op op = book.op("dados do DAS"); op.put(Livro.CONFIG, "das", d); book.commit(op); return "";
    }

    public synchronized String undo() { if (!book.broken.isEmpty()) return "SEM_DADOS: " + book.broken; String what = book.undo(); return what.isEmpty() ? "SEM_DADOS: Não há nada das finanças para desfazer." : "Desfiz: " + what + ". O livro e os avisos voltaram ao que eram."; }

    /** Bills to pay and to receive, late ones included. */
    public synchronized List<Object> due(int dias) {
        LocalDate t = today(), until = t.plusDays(Math.max(0, dias)); List<Contas.Ev> l = new ArrayList<>();
        for (Contas.Row r : contas().rows) if (r.linked.isEmpty() && !r.order()) for (Contas.Ev e : r.events) if (!e.paid && !e.day.isAfter(until)) l.add(e);
        l.sort((a, b) -> a.day.compareTo(b.day)); List<Object> out = new ArrayList<>();
        for (Contas.Ev e : l) { String who = str(e.row.m, "pessoa"); Map<String,Object> m = new LinkedHashMap<>(); m.put("titulo", who.isEmpty() ? e.row.desc : (e.row.in() ? "Receber de " : "Pagar ") + who); m.put("vence", e.day.toString()); m.put("valor", e.value); m.put("tipo", e.row.type); m.put("atrasada", e.day.isBefore(t)); m.put("id", e.row.id); m.put("parcela", (long) e.part); out.add(m); }
        return out;
    }

    /** A Pix notification. Saved as "to check"; the raw text is never kept. Null when it is not a finished Pix or was already seen. */
    public synchronized Map<String,Object> notice(String app, String titulo, String texto, long quando) { return notice(app, titulo, texto, quando, false); }
    /** What the notice says, without the rest of it: "Banco: Pix recebido de Fulano, R$ 50,00". Null when it is not one finished Pix. Nothing is stored. */
    public static String said(String app, String titulo, String texto) { Aviso a = Aviso.read(titulo, texto); return a == null ? null : bank(app) + ": " + (a.in ? "Pix recebido" + (a.name.isEmpty() ? "" : " de " + a.name) : "Pix enviado" + (a.name.isEmpty() ? "" : " para " + a.name)) + ", " + com.aiuniverse.nexus.core.Anexo.money(a.value); }
    private static String bank(String app) { String s = str(app).replaceAll("[\\p{Cntrl}<>]", " ").trim(); return s.isEmpty() ? "Banco" : s.length() > 30 ? s.substring(0, 30) : s; }
    /** @param sozinho entra já lançado, sem esperar conferência (o dono liberou em Permissões); o que parecer repetido continua fora da soma até ele dizer. */
    public synchronized Map<String,Object> notice(String app, String titulo, String texto, long quando, boolean sozinho) {
        if (!book.broken.isEmpty()) return null; Aviso a = Aviso.read(titulo, texto); if (a == null) return null;
        LocalDateTime at = quando > 0 ? LocalDateTime.ofInstant(Instant.ofEpochMilli(quando), ZoneId.systemDefault()) : port.now(); long sec = quando > 0 ? quando / 1000 : at.atZone(ZoneId.systemDefault()).toEpochSecond();
        String who = Nomes.key(a.name), sign = (a.in ? "e" : "s") + "|" + a.value + "|" + who;
        for (Object o : book.pixSeen()) { List<Object> x = Json.list(o); if (x.size() == 2 && sign.equals(x.get(0)) && Math.abs(Json.num(x.get(1)) - sec) < 180) return null; }
        List<Object> seen = new ArrayList<>(); seen.add(sign); seen.add(sec); book.pixSeen().add(seen); while (book.pixSeen().size() > 300) book.pixSeen().remove(0);
        Livro.Op op = book.op("Pix"); String pid = ""; if (!a.name.isEmpty()) { List<String> l = people(a.name, "", !a.in); if (l.size() == 1) pid = l.get(0); }
        String cat = Cats.learned(book.table(Livro.REGRAS), a.name); if (cat.isEmpty()) cat = !a.in && vendor(pid) ? Cats.FORNECEDOR : Cats.ABERTA;
        Map<String,Object> l = record(a.in ? "entrada" : "saida", at.toLocalDate(), a.in ? "Pix recebido" : "Pix enviado", a.value, cat, pid, "", new ArrayList<>(), "pix", "pix:" + sec + ":" + a.value, !sozinho, bank(app) + ", Pix às " + String.format("%02d:%02d", at.getHour(), at.getMinute()));
        if (pid.isEmpty()) l.put("pessoa", a.name); l.put("banco", bank(app)); l.put("hora", String.format("%02d:%02d", at.getHour(), at.getMinute())); op.line(l); book.commit(op, false);
        Contas c = contas(); Contas.Row r = c.byId.get(Json.str(l.get("id"))); return r == null ? null : shown(r, c);
    }

    /* ================================================= statements ================================================= */
    public synchronized Map<String,Object> preview(String nome, String texto) {
        LocalDate t = today(); Extrato e = Extrato.read(str(nome), texto, t); String id = "p" + (++previewSeq) + "-" + port.now().toLocalTime().toSecondOfDay();
        Set<String> refs = new HashSet<>(); for (Object o : book.table(Livro.LINHAS).values()) refs.add(str(Json.map(o), "ref")); for (Object o : book.table(Livro.LIXEIRA).values()) refs.add(str(Json.map(Json.map(o).get("linha")), "ref"));
        List<Map<String,Object>> rows = new ArrayList<>(); Map<String,Integer> count = new HashMap<>(); List<Object> all = new ArrayList<>(book.table(Livro.LINHAS).values());
        for (int i = 0; i < e.tx.size(); i++) {
            Extrato.Tx x = e.tx.get(i); boolean in = x.value > 0; long v = Math.abs(x.value);
            String base = x.fit.isEmpty() ? "ext|" + x.day + "|" + x.value + "|" + Text.key(x.desc) : "ofx|" + e.account + "|" + x.fit + "|" + x.day + "|" + x.value; int n = count.merge(base, 1, Integer::sum);
            String cat = Cats.guess(book.table(Livro.REGRAS), x.desc, in), pid = "";
            for (Map.Entry<String,Object> p : book.table(Livro.PESSOAS).entrySet()) { String k = Nomes.key(str(Json.map(p.getValue()), "nome")); if (k.length() >= 4 && (" " + Text.key(x.desc) + " ").contains(" " + k + " ")) { pid = p.getKey(); break; } }
            if (cat.equals(Cats.ABERTA) && !in && vendor(pid)) cat = Cats.FORNECEDOR;
            Map<String,Object> m = new LinkedHashMap<>(); m.put("i", (long) i); m.put("data", x.day.toString()); m.put("descricao", x.desc.isEmpty() ? (in ? "Entrada" : "Saída") : x.desc); m.put("valor", v); m.put("tipo", in ? "entrada" : "saida"); m.put("categoria", cat); m.put("certeza", x.sure); m.put("ref", base + "|" + n); m.put("pessoa_id", pid); m.put("ja_importada", refs.contains(base + "|" + n)); m.put("possivel_repetida", null); rows.add(m);
            if (!refs.contains(base + "|" + n)) { Map<String,Object> l = new LinkedHashMap<>(); l.put("id", "~" + String.format("%05d", i)); l.put("tipo", m.get("tipo")); l.put("data", m.get("data")); l.put("descricao", m.get("descricao")); l.put("valor", v); l.put("categoria", cat); l.put("pessoa_id", pid); l.put("pessoa", name(pid)); l.put("origem", "extrato"); l.put("lote", id); all.add(l); }
        }
        Contas c = new Contas(all, book.table(Livro.DISTINTOS));
        for (Map<String,Object> m : rows) { Contas.Doubt d = c.doubts.get("~" + String.format("%05d", Json.num(m.get("i")))); if (d != null && !d.other.startsWith("~")) { Map<String,Object> x = new LinkedHashMap<>(); x.put("id", d.other); x.put("porque", d.why); x.put("tipo", d.kind); m.put("possivel_repetida", x); } }
        previews.put(id, e); previewRows.put(id, rows); while (previews.size() > 4) { String old = previews.keySet().iterator().next(); previews.remove(old); previewRows.remove(old); }
        Map<String,Object> out = new LinkedHashMap<>(); out.put("id", id); out.put("banco", e.bank); out.put("formato", e.format); out.put("linhas", Livro.copy(rows));
        Map<String,Object> period = new LinkedHashMap<>(); period.put("de", e.from == null ? "" : e.from.toString()); period.put("ate", e.to == null ? "" : e.to.toString()); out.put("periodo", period);
        Map<String,Object> bal = new LinkedHashMap<>(); long sum = 0; for (Extrato.Tx x : e.tx) sum += x.value; bal.put("inicial", e.first); bal.put("final", e.last); bal.put("lancamentos", sum); bal.put("fecha", e.first == null || e.last == null ? null : (Object) (e.first + sum == e.last)); out.put("saldo", bal);
        out.put("problemas", new ArrayList<Object>(e.problems)); return out;
    }
    /** The category the book would give, for what comes from a file. */
    public synchronized String guess(String desc, boolean in) { return Cats.guess(book.table(Livro.REGRAS), desc, in); }
    /** A line that looks the same as the one about to be written: same side and value, with a date or due date up to 3 days away. Empty when there is none. */
    public synchronized String twin(String type, long value, LocalDate day) {
        for (Object o : book.table(Livro.LINHAS).values()) { Map<String,Object> l = Json.map(o); if (!type.equals(str(l, "tipo")) || Json.num(l.get("valor")) != value) continue; List<LocalDate> d = new ArrayList<>(); d.add(Valor.iso(str(l, "data"))); for (Object p : Json.list(l.get("parcelas"))) d.add(Valor.iso(str(Json.map(p), "vence"))); for (LocalDate x : d) if (x != null && Math.abs(x.toEpochDay() - day.toEpochDay()) <= 3) return str(l, "descricao") + ", " + Valor.money(value) + ", de " + Valor.br(x.toString()); } return "";
    }
    /** @param escolhidas line numbers ("i") or {i, categoria?, tipo?, descricao?}; null takes every new line. */
    public synchronized Map<String,Object> commit(String previewId, List<Object> escolhidas) { return commit(previewId, escolhidas, ""); }
    /** @param empresa whose statement it is, or "" */
    public synchronized Map<String,Object> commit(String previewId, List<Object> escolhidas, String empresa) {
        Map<String,Object> out = new LinkedHashMap<>(); List<Map<String,Object>> rows = previewRows.get(previewId);
        if (!book.broken.isEmpty() || rows == null) { out.put("erro", !book.broken.isEmpty() ? book.broken : "A prévia venceu. Abra o extrato de novo."); return out; }
        Set<String> refs = new HashSet<>(); for (Object o : book.table(Livro.LINHAS).values()) refs.add(str(Json.map(o), "ref"));
        Livro.Op op = book.op("importar extrato"); int saved = 0, had = 0; List<String> cats = categories();
        List<Object> chosen = escolhidas; if (chosen == null) { chosen = new ArrayList<>(); for (Map<String,Object> m : rows) chosen.add(m.get("i")); }
        for (Object o : chosen) {
            Map<String,Object> edit = o instanceof Map ? Json.map(o) : new LinkedHashMap<>(); long i = o instanceof Number ? ((Number) o).longValue() : edit.get("i") instanceof Number ? Json.num(edit.get("i")) : -1; if (i < 0 || i >= rows.size()) continue;
            Map<String,Object> m = rows.get((int) i); String ref = str(m, "ref"); if (refs.contains(ref)) { had++; continue; } if (book.table(Livro.LINHAS).size() >= Livro.MAX_LINES) break; refs.add(ref);
            String type = str(edit, "tipo").matches("entrada|saida") ? str(edit, "tipo") : str(m, "tipo"), cat = cats.contains(str(edit, "categoria")) ? str(edit, "categoria") : str(m, "categoria"), desc = str(edit, "descricao").isEmpty() ? str(m, "descricao") : str(edit, "descricao");
            Map<String,Object> l = record(type, LocalDate.parse(str(m, "data")), desc, Json.num(m.get("valor")), cat, str(m, "pessoa_id"), "", new ArrayList<>(), "extrato", ref, false, previews.get(previewId).bank); l.put("lote", previewId + "@" + today()); if (!empresa.isEmpty()) l.put("empresa", empresa);
            if (type.equals("entrada") && cat.equals(Cats.VENDA) && Cats.PAYOUT.matcher(Text.key(desc)).find()) l.put("repasse", true);
            op.line(l); saved++;
        }
        book.commit(op); int repeated = 0, settle = 0; for (Contas.Doubt d : contas().doubts.values()) if (d.kind.equals("baixa")) settle++; else repeated++;
        out.put("gravadas", (long) saved); out.put("ja_existiam", (long) had); out.put("repetidas", (long) repeated); out.put("baixas_sugeridas", (long) settle); return out;
    }

    /* ================================================= export and screen protocol ================================================= */
    /** A sheet for Excel: ";" between columns, decimal comma. */
    public synchronized String csv(Map<String,Object> filter) {
        Map<String,Object> f = filter == null ? new LinkedHashMap<>() : filter; LocalDate de = Valor.iso(str(f, "de")), ate = Valor.iso(str(f, "ate")); LocalDate t = today(); Contas c = contas();
        StringBuilder b = new StringBuilder("\uFEFFID;Data;Tipo;Descrição;Valor;Categoria;ID da pessoa;Nome;Telefone;E-mail;CNPJ/CPF;O que comprou;Parcelas;Pago ou recebido;Falta;Origem;Observação;Empresa;Canal de venda\r\n");
        List<Contas.Row> rows = new ArrayList<>(); for (Contas.Row r : c.rows) if (fits(r, f, c, de != null || ate != null, de != null ? de : LocalDate.of(1900, 1, 1), ate != null ? ate : LocalDate.of(2999, 1, 1), t)) rows.add(r); rows.sort((x, y) -> x.day.equals(y.day) ? x.id.compareTo(y.id) : x.day.compareTo(y.day));
        for (Contas.Row r : rows) {
            Map<String,Object> p = r.person.isEmpty() ? new LinkedHashMap<>() : Json.map(book.person(r.person)); long paid = 0, open = 0; List<String> parts = new ArrayList<>(); for (Contas.Ev e : r.events) { if (e.paid) paid += e.value; else open += e.value; if (r.parts) parts.add(money(e.value) + (e.paid ? " pago " : " vence ") + Valor.br(e.day.toString())); }
            String d = r.day.toString(); String[] col = {r.id, d.substring(8) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4), r.type.equals("entrada") ? "Entrada" : "Saída", r.desc, money(r.value), r.cat, r.person, str(r.m, "pessoa"), str(p, "telefone"), str(p, "email"), str(p, "documento"), str(r.m, "itens"), String.join(" | ", parts), money(paid), money(open), r.origin + (r.linked.isEmpty() ? "" : " (ligado a " + r.linked + ", não soma)"), str(r.m, "obs"), str(r.m, "empresa").isEmpty() ? "" : empresa(str(r.m, "empresa")), str(r.m, "canal")};
            for (int i = 0; i < col.length; i++) b.append(i == 0 ? "" : ";").append(cell(col[i], i == 4 || i == 13 || i == 14)); b.append("\r\n");
        }
        return b.toString();
    }
    private static String money(long c) { return Valor.money(c).replace("R$ ", "").replace(".", ""); }
    private static String cell(String s, boolean number) { if (!number && !s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s; return s.matches("(?s).*[;\"\\r\\n].*") ? "\"" + s.replace("\"", "\"\"") + "\"" : s; }

    /** The "fin" action of the screen: {op, ...} in, {op, ...} out. */
    public synchronized Map<String,Object> handle(Map<String,Object> m) {
        String op = str(m, "op"); Map<String,Object> out = new LinkedHashMap<>(); out.put("op", op); String no = null;
        try {
            switch (op) {
                case "view": out.putAll(view(Json.map(m.get("filtro")))); break;
                case "save": no = save(Json.map(m.get("linha"))); break;
                case "remove": no = remove(str(m, "id")); break; case "restore": no = restore(str(m, "id")); break; case "trash": out.put("lixeira", trash()); break;
                case "saveClient": no = saveClient(Json.map(m.get("pessoa"))); break;
                case "settle": no = settle(str(m, "id"), (int) Json.num(m.get("parcela")), str(m, "dia")); break;
                case "preview": out.putAll(preview(str(m, "nome"), Json.str(m.get("texto")))); break;
                case "commit": out.putAll(commit(str(m, "id"), m.get("escolhidas") == null ? null : Json.list(m.get("escolhidas")), str(m, "empresa"))); break;
                case "undo": { String r = undo(); no = r.startsWith("SEM_DADOS: ") ? r.substring(11) : ""; break; }
                case "same": no = same(str(m, "id"), str(m, "outro")); break; case "distinct": no = distinct(str(m, "id"), str(m, "outro")); break;
                case "confirm": no = confirm(str(m, "id"), str(m, "categoria"), Boolean.TRUE.equals(m.get("aprender"))); break;
                case "rule": no = rule(str(m, "palavra"), str(m, "categoria")); break; case "addCategory": no = addCategory(str(m, "nome")); break;
                case "das": no = dasSettings(Json.map(m.get("dados"))); break;
                case "csv": out.put("csv", csv(Json.map(m.get("filtro")))); break;
                case "due": out.put("contas", due((int) Json.num(m.get("dias")))); break;
                default: out.put("erro", "Pedido desconhecido.");
            }
        } catch (RuntimeException e) { out.put("erro", "Não consegui fazer isso."); }
        if (no != null) out.put("erro", no); return out;
    }

    @Override public boolean owns(Map<String,Object> g) { return false; } @Override public boolean solved(Map<String,Object> g) { return false; } @Override public String lesson(Map<String,Object> g) { return ""; } @Override public String study(Map<String,Object> g, String a) { return ""; }
}
