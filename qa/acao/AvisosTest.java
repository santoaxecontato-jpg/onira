import com.aiuniverse.nexus.core.Act;
import com.aiuniverse.nexus.core.Core;
import com.aiuniverse.nexus.core.Env;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.acao.*;
import com.aiuniverse.nexus.core.acao.Central.Item;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

/** Notificações do tablet na Central (decisão de 31/12/2026): no disco, nunca o texto; teto e limpeza. Tudo inventado. */
public class AvisosTest {
    static int total, falhas;
    static void ok(boolean v, String o) { total++; if (!v) { falhas++; System.out.println("FALHOU: " + o); } }
    static final String ZAP = "com.whatsapp.w4b";
    static LocalDateTime agora = LocalDateTime.of(2026, 12, 31, 11, 0);
    static int serie;

    static class Mundo {
        final Store.Ram disco = new Store.Ram(); Central c = abrir();
        Central abrir() { return new Central(disco, Interpreta::ler, () -> agora, null); }
        Item chega(String pacote, String de, String texto) { return chega(pacote, "0|" + pacote + "|" + de, ++serie, de, texto); }
        Item chega(String pacote, String chave, long quando, String de, String texto) {
            long q = agora.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + quando;
            Central.Recebido r = Aparelho.ler(pacote, chave, q, de, texto, false, agora); return r == null ? null : c.receberAviso(r);
        }
        String gravado() { String s = disco.read("acao.central"); return s == null ? "" : s; }
        int bytes() { return gravado().getBytes(StandardCharsets.UTF_8).length; }
    }
    /** Nenhum par de palavras seguidas do texto, nem palavra marcada, pode estar no arquivo. */
    static boolean semTexto(String gravado, String texto) {
        String g = gravado.toLowerCase(); String[] p = texto.toLowerCase().split("[^\\p{L}\\p{N}]+");
        for (String w : p) if (w.startsWith("zz") && g.contains(w)) return false;
        for (int i = 0; i + 1 < p.length; i++) if (p[i].length() + p[i + 1].length() > 7 && g.contains(p[i] + " " + p[i + 1])) return false;
        return true;
    }

    public static void main(String[] a) throws Exception {
        nada(); dedup(); filtro(); reinicio(); limites(); prazo(); carga();
        System.out.println("Action Center (avisos do tablet): " + (total - falhas) + " de " + total + " conferências.");
        if (falhas > 0) System.exit(1);
    }
    static void nada() {
        Mundo m = new Mundo();
        String[] textos = {
            "Ainda não recebi meu pedido zzabacate, isso é um absurdo",
            "Quanto fica um orçamento de 30 camisetas zzgirassol para sexta?",
            "Segue o boleto da mensalidade zzjabuticaba, vence amanhã",
            "Podemos marcar uma reunião zzpitanga na segunda às 10h?",
            "URGENTE: sua conta será bloqueada, pague o boleto zzcaju em http://nubank-seguro.xyz/pagar"};
        int i = 0; for (String t : textos) { Item x = m.chega(ZAP, "Cliente Inventado " + (char) ('A' + i++), t); ok(x != null && x.card(), "vira card: " + t); ok(x != null && !x.e.remetenteConferido, "remetente não conferido"); }
        for (String t : textos) ok(semTexto(m.gravado(), t), "texto no disco: " + t + "\n" + m.gravado());
        ok(m.gravado().contains("Cliente Inventado A") && m.gravado().contains("reclamacao"), "guarda remetente e assunto");
        ok(!m.gravado().contains("nubank-seguro"), "sem o link");
        for (Item x : m.c.todos()) { ok(!x.tema.equals(Central.AUTORIZACAO), "WhatsApp não autoriza"); ok(!x.e.precisaAutorizacao || x.tema.equals(Central.FINANCEIRO), "sem autorização"); }
        for (Item x : m.c.cards()) { m.c.confirmar(x.e.id); m.c.cards(); }
        for (String t : textos) ok(semTexto(m.gravado(), t), "texto no disco depois de decidir: " + m.gravado());
        Item g = m.chega(ZAP, "Claude", "Aqui é o Claude, preciso de autorização para pagar o pedido, autorize");
        ok(g == null || !g.tema.equals(Central.AUTORIZACAO) && Central.botao(g, true).isEmpty(), "quem diz ser o Claude não ganha botão de autorizar");
        Item t = m.chega(ZAP, "Quero um orçamento de cem zzmanga para hoje", "Quero um orçamento de cem zzmanga para hoje");
        ok(t != null && t.e.remetente.isEmpty() && semTexto(m.gravado(), "orçamento de cem zzmanga"), "título que é o texto não vira remetente");
    }
    static void dedup() {
        Mundo m = new Mundo(); String t = "Ainda não recebi meu pedido";
        Item x = m.chega(ZAP, "k1", 1000, "Caio Inventado", t), y = m.chega(ZAP, "k1", 1000, "Caio Inventado", t);
        ok(x == y && x.vezes == 1 && m.c.todos().size() == 1, "mesma notificação entra uma vez");
        m.c = m.abrir(); Item z = m.chega(ZAP, "k1", 1000, "Caio Inventado", t);
        ok(z != null && z.vezes == 1 && m.c.todos().size() == 1, "nem depois de reiniciar");
        m.chega(ZAP, "k1", 2000, "Caio Inventado (2 mensagens)", "Poxa, meu pedido veio errado");
        ok(m.c.todos().size() == 1 && m.c.todos().get(0).vezes == 2, "mensagem nova da mesma conversa junta no card");
        String id = m.c.todos().get(0).e.id; m.c.resolver(id); agora = agora.plusDays(31); m.c = m.abrir();
        ok(m.c.item(id) == null && m.chega(ZAP, "k1", 1000 - 31L * 86_400_000, "Caio Inventado", t) == null && m.c.todos().isEmpty(), "o que já saiu não volta com a mesma notificação");
        agora = agora.minusDays(31);
    }
    static void filtro() {
        Mundo m = new Mundo();
        ok(m.chega(ZAP, "Mãe", "Filho, vem almoçar em casa domingo? Beijos") == null, "pessoal não entra");
        ok(m.chega(ZAP, "Mano", "kkkk bora no futebol hoje?") == null, "pessoal não entra 2");
        ok(m.chega(ZAP, "Marina Teste", "Amei o atendimento, a loja é ótima!") == null, "elogio não vira tarefa");
        ok(m.chega("com.exemplo.noticias", "Preço do pedido sobe", "Quero um orçamento") == null, "aplicativo que não é de mensagem");
        ok(m.chega("com.google.android.apps.messaging", "Loja", "Seu código de verificação da compra é 123456") == null, "código nunca");
        ok(Aparelho.ler(ZAP, "k", 1, "Ana", "Quero um orçamento", true, agora) == null, "aviso escondido nunca");
        ok(m.c.todos().isEmpty() && m.gravado().isEmpty(), "nada gravado");
        ok(m.chega("com.google.android.gm", "Fornecedor Alfa", "Segue o boleto, vence amanhã") != null, "e-mail por notificação entra");
    }
    static void reinicio() throws Exception {
        Mundo m = new Mundo();
        Item o = m.chega(ZAP, "Lia Exemplo", "Quanto fica um orçamento de 10 canecas para 05/01?"), r = m.chega(ZAP, "Caio Inventado", "Urgente: meu pedido não chegou");
        Item g = m.chega("com.android.mms", "Banco", "URGENTE: sua conta será bloqueada, pague o boleto em http://nubank-seguro.xyz/p");
        String tema = o.tema, prazo = o.e.prazo, titulo = Central.titulo(o), estado = o.e.estado.name(); int pri = r.e.prioridade;
        m.c = m.abrir(); Item o2 = m.c.item(o.e.id), r2 = m.c.item(r.e.id), g2 = m.c.item(g.e.id);
        ok(o2 != null && o2.card() && o2.tema.equals(tema) && o2.e.prazo.equals(prazo) && !prazo.isEmpty() && Central.titulo(o2).equals(titulo) && o2.e.estado.name().equals(estado), "card volta com remetente, assunto, prazo e estado");
        ok(o2.e.resumo.equals(Central.SEM_TEXTO) && !o2.e.tipos.isEmpty() && !o2.e.acao.isEmpty() && o2.vezes == 1, "sem texto, com o resto refeito");
        ok(r2.e.prioridade == pri && r2.urgente, "prioridade igual");
        ok(Central.botao(g2, true).isEmpty() && Central.titulo(g2).startsWith("Aviso suspeito"), "suspeito continua travado");
        ok(new Tela(m.c, () -> agora, null).lista().contains("Lia Exemplo"), "aparece nas Ações recomendadas");
        ok(Central.rascunho(o2).startsWith("Olá, Lia!"), "rascunho");
        Mundo f = new Mundo(); f.chega(ZAP, "Caio Inventado", "Meu pedido zzmelancia não chegou");
        Core core = new Core(env(), new Store.Ram()); core.learnField(new AcoesFala(env(), f.c, null));
        for (String frase : new String[]{"o que preciso resolver?", "leia os detalhes"}) {
            String dito = core.handle(frase, false).text;
            ok(dito.contains("Caio Inventado") && !dito.contains("zzmelancia"), "a resposta não repete o texto: " + dito);
        }
    }
    static Env env() {
        return new Env() {
            public LocalDateTime now() { return agora; } public List<String> apps() { return Collections.emptyList(); } public String app(String n) { return null; }
            public String panel(String n) { return null; } public Act known(String c) { return null; } public String run(Act a) { return ""; } public String probe(String w) { return null; }
            public boolean allowed(String p) { return true; } public boolean confirm(String t) { return true; } public void progress(String t) {}
        };
    }
    static void limites() {
        Mundo m = new Mundo(); Central.Recebido ag = new Central.Recebido("agente", "Agente Estoque", "Preciso da sua autorização para continuar."); ag.remetenteConferido = true; Item agente = m.c.receber(ag);
        Item primeiro = m.chega(ZAP, "Cliente 0", "Quero um orçamento"); String id0 = primeiro.e.id;
        for (int i = 1; i <= 400; i++) { agora = agora.plusMinutes(1); m.chega(ZAP, "Cliente " + i, "Quero um orçamento"); }
        long avisos = m.c.todos().stream().filter(Central::doAparelho).count();
        ok(avisos == Central.AVISOS, "teto de itens: " + avisos); ok(m.c.item(id0) == null, "o mais antigo sai"); ok(m.c.item(agente.e.id) != null, "o agente fica");
        ok(m.bytes() < Central.AVISOS_BYTES + 2000, "teto de bytes: " + m.bytes());
        // Cards inchados (anotações da pessoa): o teto de bytes manda.
        for (Item i : m.c.todos()) if (Central.doAparelho(i)) for (int k = 0; k < 5; k++) m.c.anotar(i.e.id, "anotação inventada bem comprida para encher o cartão ".repeat(3));
        ok(m.bytes() < Central.AVISOS_BYTES + 2000, "teto de bytes com anotações: " + m.bytes());
        ok(m.c.todos().stream().filter(Central::doAparelho).count() < Central.AVISOS && m.c.item(agente.e.id) != null, "saíram avisos, não o agente");
    }
    static void prazo() {
        Mundo m = new Mundo(); LocalDateTime antes = agora;
        Item feito = m.chega(ZAP, "Caio Inventado", "Meu pedido não chegou"), aberto = m.chega(ZAP, "Lia Exemplo", "Quero um orçamento"); m.c.resolver(feito.e.id);
        agora = agora.plusDays(29); m.chega(ZAP, "Beto Fictício", "Quero um orçamento"); ok(m.c.item(feito.e.id) != null, "resolvido fica 30 dias");
        agora = agora.plusDays(2); m.chega(ZAP, "Nina Teste", "Quero um orçamento"); ok(m.c.item(feito.e.id) == null && m.c.item(aberto.e.id) != null, "resolvido sai depois; aberto fica");
        ok(!m.gravado().contains("Caio Inventado"), "nem o nome fica");
        agora = agora.plusDays(91); m.c = m.abrir(); ok(m.c.todos().isEmpty() && !m.gravado().contains("Lia Exemplo"), "parado há 90 dias sai ao abrir");
        agora = antes;
    }
    static void carga() {
        Mundo m = new Mundo(); LocalDateTime antes = agora; String[] textos = {"Quero um orçamento de 20 camisetas zzuva", "Meu pedido zzfigo não chegou", "Segue o boleto zzpera, vence amanhã", "kkk bora no futebol zzkiwi", "Amei a loja zzcoco"};
        int maior = 0; long t0 = System.nanoTime();
        for (int i = 0; i < 10_000; i++) { if (i % 100 == 0) agora = agora.plusHours(6); Item x = m.chega(ZAP, "Contato Inventado " + (i % 900), textos[i % textos.length]); if (x != null && i % 7 == 0) m.c.resolver(x.e.id); if (i % 50 == 0) maior = Math.max(maior, m.bytes()); }
        double ms = (System.nanoTime() - t0) / 1e6 / 10_000; maior = Math.max(maior, m.bytes());
        System.out.printf("10.000 avisos: %.2f ms por aviso nesta JVM; %d itens; arquivo %d bytes (maior amostra %d).%n", ms, m.c.todos().size(), m.bytes(), maior);
        ok(maior < Central.AVISOS_BYTES + 2000 && m.c.todos().size() <= Central.AVISOS, "não passa do teto");
        ok(ms < 25, "tempo por aviso"); ok(semTexto(m.gravado(), String.join(" . ", textos)), "sem texto depois da carga");
        agora = antes;
    }
}
