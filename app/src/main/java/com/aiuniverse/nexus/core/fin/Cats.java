package com.aiuniverse.nexus.core.fin;

import com.aiuniverse.nexus.core.Text;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Categories and the rules that choose them: first what the person taught, then these words. */
final class Cats {
    private Cats() {}
    static final String VENDA = "Venda", OUTRAS = "Outras receitas", FORNECEDOR = "Fornecedor", LOJA = "Loja física", FIXO = "Custo fixo", MARKETING = "Marketing", FRETE = "Frete e envio", EMBALAGEM = "Embalagem", TAXAS = "Taxas e tarifas", IMPOSTOS = "Impostos", PESSOAL = "Pessoal", PROLABORE = "Pró-labore", TRANSFERENCIA = "Transferência entre contas próprias", ABERTA = "A classificar";
    static final List<String> BASE = Arrays.asList(VENDA, OUTRAS, FORNECEDOR, LOJA, FIXO, MARKETING, FRETE, EMBALAGEM, TAXAS, IMPOSTOS, PESSOAL, PROLABORE, TRANSFERENCIA, ABERTA);

    private static final Object[][] RULES = {
        {TRANSFERENCIA, "mesma titularidade|entre contas|conta propria|\\bresgate\\b|\\baplicacao\\b"},
        {PROLABORE, "pro ?labore"},
        {IMPOSTOS, "simples nacional|\\b(?:pgto|pag|pagamento|paguei|pagar|boleto)(?: do| o| de)? das\\b|\\bdas (?:mei|simples)\\b|\\b(?:impostos?|darf|gps|inss|fgts|icms|iptu|ipva|tributos?|receita federal|gnre|sefaz)\\b"},
        {TAXAS, "\\b(?:tar|pacote (?:de )?servicos|tarifas?|taxas?|maquininha|anuidade|iof|juros|multa|cesta de servicos|manutencao de conta)\\b"},
        {FRETE, "\\b(?:frete|fretes|correios|sedex|jadlog|melhor ?envio|loggi|motoboy|transportadora|envio)\\b"},
        {EMBALAGEM, "\\b(?:embalage\\w+|sacolas?|papelao|plastico bolha|caixas de envio|etiquetas?)\\b"},
        {MARKETING, "\\b(?:anuncios?|trafego|impulsion\\w+|facebk|facebook|meta ads|google ads|tiktok ads|panfletos?|marketing|publicidade|influenciador\\w*)\\b"},
        {PESSOAL, "\\b(?:pessoal|pra mim|para mim|de casa|em casa|pra casa|ifood|lanche|pizza|almoco|jantar|restaurante|bar|farmacia|uber|cinema|netflix|spotify|academia|escola|faculdade|supermercado|salao|barbeiro|roupa|viagem|lazer|presente)\\b"},
        {FIXO, "\\b(?:luz|energia|agua|internet|telefone|celular|aluguel|condominio|contador|contabilidade|sistema|assinatura|mensalidade|salario|funcionari\\w+|energisa|cemig|enel|cpfl|copasa|sabesp|vivo|claro|tim|bling|nuvemshop|canva)\\b"},
        {LOJA, "\\b(?:da loja|pra loja|para a loja|na loja|loja fisica|vitrine|prateleiras?|reforma|balcao|manequim|decoracao|limpeza)\\b"},
        {FORNECEDOR, "\\b(?:fornecedor\\w*|mercadorias?|estoque|materia prima|atacado|distribuidora)\\b"}};
    private static final Pattern[] P = new Pattern[RULES.length]; static { for (int i = 0; i < P.length; i++) P[i] = Pattern.compile((String) RULES[i][1]); }
    /** Money that reaches the account from a card machine or a sales platform: it belongs to sales that may already be in the orders. */
    static final Pattern PAYOUT = Pattern.compile("\\b(?:mercado ?pago|pagseguro|pagbank|stone|cielo|getnet|sumup|infinitepay|nuvem ?pago|pagar ?me|mercado ?livre|shopee|asaas|recebimento de vendas|antecipacao)\\b");

    /** The rule the person taught that fits the text, or "". */
    static String learned(Map<String,Object> rules, String text) {
        String t = " " + Text.key(text) + " ", best = ""; int len = 0; for (Map.Entry<String,Object> e : rules.entrySet()) if (e.getKey().length() > len && t.contains(" " + e.getKey() + " ")) { best = String.valueOf(e.getValue()); len = e.getKey().length(); } return best;
    }
    static String guess(Map<String,Object> rules, String text, boolean in) {
        String own = learned(rules, text); if (!own.isEmpty()) return own; String t = Text.key(text);
        if (in) return P[0].matcher(t).find() ? TRANSFERENCIA : PAYOUT.matcher(t).find() || t.matches(".*\\bvendas?\\b.*") ? VENDA : t.matches(".*\\b(?:rendimento|estorno|reembolso|cashback)\\w*\\b.*") ? OUTRAS : ABERTA;
        for (int i = 0; i < P.length; i++) if (P[i].matcher(t).find()) return (String) RULES[i][0]; return ABERTA;
    }
    private static final String[][] SAY = {{FORNECEDOR, "fornecedor|fornecedores|fornecedora|mercadoria|mercadorias|estoque|compra de fornecedor"}, {LOJA, "loja fisica|loja"}, {FIXO, "custo fixo|custos fixos|contas fixas|despesa fixa"}, {MARKETING, "marketing|anuncio|anuncios|publicidade|trafego"}, {FRETE, "frete|fretes|envio|correios"}, {EMBALAGEM, "embalagem|embalagens"}, {TAXAS, "taxa|taxas|tarifa|tarifas"}, {IMPOSTOS, "imposto|impostos"}, {PESSOAL, "pessoal|coisas pessoais|gasto pessoal|comigo"}, {PROLABORE, "pro labore|prolabore"}, {TRANSFERENCIA, "transferencia|transferencias|entre contas"}, {VENDA, "venda|vendas"}, {OUTRAS, "outras receitas|outra receita"}};
    /** The category these words name, or "". */
    static String named(String words, List<String> all) {
        String k = Text.key(words).replaceFirst("^(?:o |a |os |as )", ""); for (String c : all) if (Text.key(c).equals(k)) return c; for (String[] s : SAY) if (k.matches(s[1])) return s[0]; return "";
    }
    static List<String> all(Object extra) { List<String> l = new ArrayList<>(BASE); for (Object x : com.aiuniverse.nexus.core.Json.list(extra)) if (!l.contains(String.valueOf(x))) l.add(l.size() - 1, String.valueOf(x)); return l; }
}
