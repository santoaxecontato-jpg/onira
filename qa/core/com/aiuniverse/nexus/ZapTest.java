package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.util.*;
/** Comando WhatsApp: questions taken from real chats (no names or numbers), answered from the base, sent to Claude or to the owner. */
public final class ZapTest {
    static int n = 0; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static final class Mem implements Store { final Map<String,String> m = new HashMap<>(); public String read(String k) { return m.get(k); } public void write(String k, String v) { m.put(k, v); } }
    public static void main(String[] x) {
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
