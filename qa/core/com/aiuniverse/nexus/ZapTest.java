package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.util.*;
/** Comando WhatsApp: questions taken from real chats (no names or numbers), answered from the base, sent to Claude or to the owner. */
public final class ZapTest {
    static int n = 0; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static final class Mem implements Store { final Map<String,String> m = new HashMap<>(); public String read(String k) { return m.get(k); } public void write(String k, String v) { m.put(k, v); } }
    /** Lucca, 01/01/2027: what he answers is learned, for always or for 30 days, and recognized when asked in other words. */
    static void ensinar() {
        long[] now = {2_000_000_000_000L}; Mem m = new Mem(); String base = "site | - | site | Nossa loja: https://velas.exemplo.com\nfrete | - | frete | Enviamos para todo o Brasil.\nlucca | - | quebr;meu pedido;cartao;reclam | LUCCA"; Zap z = new Zap(m, base); z.clock = () -> now[0];
        ok(z.learn("vocês abrem no sábado?", "Abrimos sim, das 9h às 13h.", "", Zap.SEMPRE) && z.learn("quanto custa a guia de Oxum?", "Custa 45 reais.", "", Zap.MES) && z.learn("tem a imagem azul de 30 cm?", "Temos sim.", "", Zap.MES) && z.learn("aceita cartão?", "Não, só Pix e boleto.", "", Zap.SEMPRE) && z.learn("vocês não entregam no domingo?", "Domingo não.", "", Zap.SEMPRE), "ensinou");
        String[][] same = {{"Oi, bom dia! vcs abrem sábado?", "9h"}, {"abre aos sábados", "9h"}, {"a loja funciona no sábado?", ""}, {"qual o valor da guia de Oxum?", "45"}, {"qual o preço das guias de oxum", "45"}, {"quanto é a guia de Oxum por favor", "45"}, {"voces teriam imagem azul de 30 cm?", "Temos"}, {"vcs aceitam cartão", ""}, {"aceita cartao?", "Pix e boleto"}};
        for (String[] x : same) { Zap.Decision d = z.fromBase(x[0]); ok(x[1].isEmpty() ? !d.why.equals("aprendida") || !d.text.isEmpty() : d.kind == Zap.Kind.SEND && d.text.contains(x[1]), x[0] + " → " + d); }
        for (String x : new String[]{"abre domingo?", "fecha no sábado?", "qual o valor da guia de Ogum?", "tem a imagem vermelha de 30 cm?", "tem a imagem azul de 20 cm?", "tem a guia de Oxum?", "vocês entregam no domingo?", "abrem sábado à noite?", "tem esse azul de 30 cm?"}) { Zap.Decision d = z.fromBase(x); ok(!d.why.matches("aprendida|parecida"), "pergunta diferente: " + x + " → " + d); }
        ok(z.fromBase("abre aos sábados").why.equals("parecida") && z.fromBase("vocês abrem no sábado?").why.equals("aprendida"), "diz quando é só parecida"); ok(z.learn("meu pedido chegou quebrado e aceita cartão", "x", "", Zap.SEMPRE) && z.fromBase("meu pedido chegou quebrado e aceita cartão").kind == Zap.Kind.LUCCA, "reclamação nunca ganha resposta guardada");
        // the base changes: only what was Claude's leaves. Thirty days later only "sempre" stays.
        z.learn("vela de sete dias apaga no vento", "Não deveria.", ""); Zap n = new Zap(m, base.replace("todo o Brasil", "o Brasil")); n.clock = () -> now[0]; ok(n.fromBase("vela de sete dias apaga no vento").kind == Zap.Kind.CLAUDE && n.fromBase("abre sábado?").kind == Zap.Kind.SEND && n.fromBase("qual o valor da guia de oxum").text.contains("45"), "a base muda e o que você ensinou fica");
        now[0] += 31 * 86_400_000L; ok(n.fromBase("abre sábado?").kind == Zap.Kind.SEND && !n.fromBase("qual o valor da guia de oxum").why.matches("aprendida|parecida"), "30 dias depois só fica o que vale sempre");
        java.util.List<Object> l = n.aprendidas(); ok(!l.isEmpty() && l.stream().allMatch(o -> "sempre".equals(Json.map(o).get("v"))), "lista"); String q = ""; for (Object o : l) if (Json.str(Json.map(o).get("r")).contains("9h")) q = Json.str(Json.map(o).get("q")); ok(n.mudar(q, "Abrimos das 10h às 14h.", Zap.SEMPRE) && n.fromBase("abre sábado?").text.contains("10h") && n.mudar(q, "", "") && n.fromBase("abre sábado?").kind != Zap.Kind.SEND && !n.mudar("nada", "x", ""), "corrigir e esquecer");
        ok(!Zap.naoEnsina("tem esse?", "Sim").isEmpty() && !Zap.naoEnsina("qual o telefone do entregador", "É (11) 91234-5678").isEmpty() && Zap.naoEnsina("vocês abrem no sábado?", "Sim").isEmpty(), "diz por que não dá para ensinar");
        for (int i = 0; i < 400; i++) n.learn("pergunta número inventada " + (char) ('a' + i % 26) + "x" + i + "z", "r", "", Zap.MES); ok(n.learnedCount() == 300 && n.fromBase("aceita cartão?").text.contains("Pix"), "cheia, o que vale sempre não sai: " + n.learnedCount());
        // a product question gets the shop's search, never a price
        String[][] find = {{"vocês têm guia de Oxum?", "q=guia+de+oxum"}, {"quanto custa a vela de sete dias?", "q=vela+de+sete+dias"}, {"Oi, boa tarde! tem defumador em estoque?", "q=defumador"}, {"qual o preço da imagem de São Jorge", "q=imagem+de+sao+jorge"}}; for (String[] x : find) ok(z.procura(x[0]).contains("https://velas.exemplo.com/search/?" + x[1] + "\n"), x[0] + " → " + z.procura(x[0]));
        for (String x : new String[]{"tem frete grátis?", "tem charuto?", "qual o valor do boleto", "bom dia", "tem alguém aí?", "quanto custa a mensalidade do drop"}) ok(z.procura(x).isEmpty(), "não é produto: " + x + " → " + z.procura(x));
        String[][] wait = {{"paguei agora, segue o comprovante", "conferir o pagamento"}, {"cadê meu pedido", "número do pedido"}, {"vocês mandam nota fiscal?", "nota fiscal"}, {"meu pedido veio errado", "transtorno"}, {"faz orçamento?", "lista com os itens"}, {"vocês fazem parceria?", "proposta"}, {"fazem guia personalizada?", "tamanho"}}; for (String[] x : wait) ok(Zap.espera(x[0], new Zap(new Mem(), base.replace("reclam", "reclam;errado")).fromBase(x[0])).contains(x[1]), x[0] + " → " + Zap.espera(x[0], null));
    }
    public static void main(String[] x) { ensinar();
        Mem mem = new Mem(); Zap z = new Zap(mem, null); ok(z.size() >= 15, "base carregada: " + z.size());
        Object[][] cases = {
            {"Olá! Tenho uma dúvida sobre o SantoDrop.", Zap.Kind.SEND, "SantoDrop", "R$ 129,90"},
            {"a mensalidade já inclui a loja pronta?", Zap.Kind.SEND, "SantoDrop", "36 a 80 minutos"},
            {"Bom dia\nTudo bem?\nComo funciona a loja, para ser revendedor", Zap.Kind.SEND, "SantoDrop", "drop.santoaxeoficial"},
            {"Qual o site para atacado", Zap.Kind.SEND, "Atacado", "account/register/wholesale"},
            {"Esse seria catálogo para lojistas", Zap.Kind.SEND, "Atacado", "drive.google.com"},
            {"Valores pra revenda", Zap.Kind.SEND, "Atacado", "R$ 300"},
            {"vocês entregam ou posso retirar aí tbm?", Zap.Kind.SEND, "", "Rua José Pires"},
            {"tem charuto?", Zap.Kind.SEND, "Orçamento", "loja física"},
            {"Precisa de CNPJ pra começar o drop?", Zap.Kind.SEND, "SantoDrop", "não precisa de CNPJ"},
            {"Boa tarde", Zap.Kind.SEND, "", "Como posso ajudar"},
            {"tem cupom de desconto?", Zap.Kind.SEND, "", "VEM2027"},
            // To the owner, never answered by the tablet.
            {"Recebi a entrega e 5 alguidares vieram quebrados, muito mal embalado", Zap.Kind.LUCCA, "", ""},
            {"Muito insatisfeita com vcs demoram muito p entregar", Zap.Kind.LUCCA, "", ""},
            {"Quando fizer o reembolso vc poderia me enviar o comprovante por favor", Zap.Kind.LUCCA, "", ""},
            {"Atendimento humano", Zap.Kind.LUCCA, "", ""},
            {"Como faço pra falar com um humano", Zap.Kind.LUCCA, "", ""},
            {"Eu quero fazer o pagamento são 2 caixas", Zap.Kind.CLAUDE, "", ""},
            {"QUERO COMEÇAR", Zap.Kind.LUCCA, "", ""},
            {"você é robô?", Zap.Kind.LUCCA, "", ""},
            {"Áudio 0:32", Zap.Kind.LUCCA, "", ""},
            {"sou Atacado.\n- Anis-estrelado — 5 pacotes\n- Azeite de dendê 200 ml — 12 unidades\n- Banho de limpeza — 10 unidades\n- Breu-branco — 3 pacotes\n- Carvão — 12 pacotes", Zap.Kind.LUCCA, "Orçamento", ""},
            // Not in the base: Claude decides.
            {"Vcs tem dessa pulseira, mas toda preta?", Zap.Kind.CLAUDE, "Orçamento", ""},
            {"Boa tarde vocês vendem convidados pra terreiro", Zap.Kind.CLAUDE, "Atacado", ""},
        };
        for (Object[] c : cases) {
            Zap.Decision d = z.fromBase((String) c[0]);
            ok(d.kind == c[1], c[0] + " → " + d); if (!((String) c[2]).isEmpty()) ok(d.label.equals(c[2]), c[0] + " etiqueta " + d.label);
            if (!((String) c[3]).isEmpty()) ok(d.text.contains((String) c[3]), c[0] + " → " + d.text);
        }
        ok(!z.fromBase("oi, quanto custa a vela de 7 dias?").text.equals("Olá, tudo bem? Como posso ajudar?"), "saudação com pergunta não vira só saudação");
        // About the company or not: what is not in the base is asked to the owner; only the rest may go to an AI.
        for (String m : new String[]{"Vcs tem dessa pulseira, mas toda preta?", "qual o valor da imagem de 30 cm", "meu pedido saiu?", "aceita cartão em 3x", "abre sábado?", "a mensalidade tem contrato?", "cadê minha encomenda"}) ok(Zap.empresa(m), "é da empresa: " + m);
        for (String m : new String[]{"qual a capital da Bahia?", "feliz ano novo!", "me explica o que é Umbanda", "quem foi Zé Pilintra?", "qual a diferença entre Umbanda e Candomblé"}) ok(!Zap.empresa(m), "é geral: " + m);
        ok(Zap.espera("veio quebrado", z.fromBase("veio quebrado")).contains("transtorno") && Zap.espera("você é robô?", z.fromBase("você é robô?")).contains("responsável") && Zap.espera("seu código é 123456", null).isEmpty() && Zap.espera("tem a azul?", z.fromBase("tem a azul?")).contains("confirmar"), "frase segura");
        for (String m : new String[]{"veio quebrado", "tem a azul?", "Áudio 0:32"}) ok(z.problem(m, Zap.espera(m, z.fromBase(m))).isEmpty(), "a frase segura não promete nada: " + m);
        // Groups and chats where the owner already answered are left alone.
        ok(z.decide("A", "tem cupom?", true, true, 0).kind == Zap.Kind.SKIP, "grupo");
        ok(z.decide("A", "tem cupom?", false, false, 0).kind == Zap.Kind.SKIP, "última mensagem é do dono");
        // Pace: one answer per chat every few minutes, and an hourly limit. Complaints are never held back.
        long t = 1_000_000_000L; ok(z.decide("A", "tem cupom?", false, true, t).kind == Zap.Kind.SEND, "primeira"); z.sent("A", t);
        ok(z.decide("A", "e o pix?", false, true, t + 60_000).kind == Zap.Kind.SKIP, "logo depois espera");
        ok(z.decide("A", "e o pix?", false, true, t + Zap.GAP + 1).kind == Zap.Kind.SEND, "depois do intervalo volta");
        ok(z.decide("A", "veio quebrado", false, true, t + 1).kind == Zap.Kind.LUCCA, "reclamação passa na hora");
        for (int i = 0; i < Zap.PER_HOUR; i++) z.sent("c" + i, t + 10 + i);
        ok(z.decide("Z", "tem cupom?", false, true, t + 1000).why.contains("por hora"), "limite por hora");
        ok(z.decide("Z", "tem cupom?", false, true, t + 3_700_000L).kind == Zap.Kind.SEND, "limite volta depois de uma hora");
        // Learning: what Claude answered is reused, without names or numbers.
        ok(z.learn("vocês tem pulseira toda preta de onix", "Temos a de ônix preta por R$ 34,60: https://santoaxeoficial.com.br/x", "Orçamento"), "aprende");
        Zap.Decision d = z.fromBase("tem pulseira toda preta de onix?"); ok(d.kind == Zap.Kind.SEND && d.text.contains("ônix") && d.why.equals("aprendida"), "usa o aprendido: " + d);
        ok(!z.learn("me liga 11987654321", "ok", ""), "não guarda número"); ok(!z.learn("algo qualquer aqui", "LUCCA", ""), "LUCCA não é resposta");
        ok(!mem.read("zap_aprendido").contains("11987654321"), "nenhum telefone guardado");
        // The subject has to be the same: name, colour, size, number and "não" are never close enough.
        long[] now = {2_000_000_000L}; Mem m2 = new Mem(); Zap l = new Zap(m2, null); l.clock = () -> now[0];
        ok(l.learn("vocês têm firma riscada para Exu Tranca Ruas?", "Temos a do Tranca Ruas.", ""), "aprende firma"); ok(l.learn("a imagem serve para criança", "Serve, com um adulto por perto.", ""), "aprende serve"); ok(l.learn("tem guia vermelha de 7 fios", "Temos a vermelha de 7.", ""), "aprende guia"); ok(l.learn("troca vela preta por vela branca", "Trocamos a preta pela branca.", "") && l.learn("tem alguidar 1,5 litro", "Temos.", ""), "aprende ordem e medida");
        ok(l.fromBase("Bom dia! Voces tem firma riscada pra Exu Tranca Ruas, por favor?").why.equals("aprendida"), "mesma pergunta com cumprimento: " + l.fromBase("Bom dia! Voces tem firma riscada pra Exu Tranca Ruas, por favor?"));
        for (String q : new String[]{"vocês têm firma riscada para Exu Caveira?", "vocês têm firma riscada para Exu Tranca Ruas das Almas?", "firma riscada para Exu Tranca Ruas chegou?", "a imagem não serve para criança", "a imagem n serve para criança", "tem guia preta de 7 fios", "tem guia vermelha de 9 fios", "tem guia vermelha de sete fios", "tem guia vermelha 7", "tem guia vermelha de 7 fios 🖤", "tem alguidar 15 litro", "tem alguidar 1-5 litro", "tem alguidar 5,1 litro"}) ok(l.fromBase(q).kind == Zap.Kind.CLAUDE, q + " → " + l.fromBase(q)); ok(!l.fromBase("troca vela branca por vela preta").why.equals("aprendida"), "ordem trocada");
        ok(!l.learn("tem dessa pulseira preta", "Temos.", "") && !l.learn("tem cabaça 🖤 grande", "Temos.", "") && !l.learn("chegou o pacote 4821 ontem", "Chegou.", ""), "pergunta que depende de outra coisa não é guardada");
        now[0] += Zap.LEARNED_FOR - 1; ok(l.fromBase("a imagem serve para criança").why.equals("aprendida"), "ainda no prazo"); now[0] += 1; ok(l.fromBase("a imagem serve para criança").kind == Zap.Kind.CLAUDE, "venceu");
        ok(l.learn("a imagem serve para criança", "Serve.", "") && l.learnedCount() == 1, "o vencido sai da memória: " + l.learnedCount()); Zap nova = new Zap(m2, Zap.builtIn().replace("3% de desconto", "5% de desconto")); nova.clock = l.clock; ok(nova.fromBase("a imagem serve para criança").kind == Zap.Kind.CLAUDE, "base nova não usa resposta da antiga");
        Mem old = new Mem(); old.write("zap_aprendido", "[{\"p\":\"a imagem serve para crianca\",\"r\":\"Serve.\",\"e\":\"\"}]"); ok(new Zap(old, null).fromBase("a imagem serve para criança").kind == Zap.Kind.CLAUDE, "aprendida sem data não vale");
        // Names for contacts: said by the person, or the profile name of an unsaved number. Never invented.
        ok(Zap.name("+55 11 91234-5678", "Oi! Sou a Eliana, de Dom Pedrito").equals("Eliana"), "nome dito");
        ok(Zap.name("+55 11 91234-5678", "Olá, quero informações").isEmpty(), "sem nome não salva");
        ok(Zap.name("+55 11 91234-5678", "sou lojista").isEmpty(), "lojista não é nome");
        ok(Zap.unsaved("+55 11 91234-5678") && !Zap.unsaved("Gabriela"), "número sem contato");
        // Claude gets the same base and the rules.
        ok(z.guide().contains("LUCCA") && z.guide().contains("R$ 189,90") && !z.guide().contains("assunto do Lucca"), "guia do Claude");
        // A base sent through the panel replaces the built-in one.
        Zap other = new Zap(new Mem(), "pix | - | pix | Pix com 5%"); ok(other.size() == 1 && other.fromBase("aceita pix?").text.equals("Pix com 5%"), "base do painel");
        System.out.println("ZapTest: " + n + " verificações ok");
    }
}
