package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import com.aiuniverse.nexus.core.Fallback.Opcao;
import java.util.*;

/** Smart Fallback with pretend providers: the order, each kind of failure, the paid ones, the learning and the catalogue. No network. */
public final class FallbackTest {
    static int n = 0; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static long now = 1_767_000_000_000L;
    static Fallback novo() { Fallback f = new Fallback(new Fallback.Historico()); f.relogio = () -> now; f.sono = ms -> now += ms; return f; }
    static Opcao op(String id, Catalogo.Classe c, String... caps) { return new Opcao(id, id, c, caps); }
    /** A pretend tool: what each call answers, in order; the last repeats. */
    static final class Falso implements Fallback.Tentativa<String> {
        final Map<String,List<Object>> roteiro = new HashMap<>(); final List<String> chamadas = new ArrayList<>();
        Falso diz(String id, Object... r) { roteiro.put(id, new ArrayList<>(Arrays.asList(r))); return this; }
        public String tentar(Opcao o, boolean ajuste) throws Exception {
            chamadas.add(o.id + (ajuste ? "+ajuste" : "")); now += 100; List<Object> l = roteiro.get(o.id); if (l == null || l.isEmpty()) return "feito por " + o.id;
            Object x = l.size() > 1 ? l.remove(0) : l.get(0); if (x instanceof Exception) throw (Exception) x; return (String) x;
        }
    }
    static Exception falha(Etapa.Falha f) { return new Fallback.Falhou(f, "falha " + f.name().toLowerCase(Locale.ROOT)); }

    public static void main(String[] a) throws Exception {
        // ---- the catalogue is the same file the Manual reads ----
        List<Catalogo.Item> cat = Catalogo.ler(); ok(cat.size() >= 20, "catálogo lido: " + cat.size());
        for (Catalogo.Item i : cat) { ok(!i.caps.isEmpty() && !i.cota.isEmpty() && !i.fonte.isEmpty(), "linha completa: " + i.nome); ok(i.fonte.startsWith("não verificado") || i.fonte.matches(".*\\(\\d\\d/\\d\\d/\\d{4}\\).*"), "fonte com data ou não verificado: " + i.nome); }
        List<String> geram = new ArrayList<>(); for (Catalogo.Item i : Catalogo.com("imagem-gerar")) geram.add(i.id);
        ok(geram.containsAll(Arrays.asList("nvidia/imagem", "cloudflare/imagem", "gemini/imagem")) && !geram.contains("pc") && !geram.contains("groq") && !geram.contains("gemini"), "só quem gera imagem está em imagem-gerar: " + geram);
        ok(Catalogo.get("gemini/imagem").classe == Catalogo.Classe.PAGA_NOVA && !Catalogo.get("gemini/imagem").chamavel(), "imagem do Gemini é paga e nunca é chamada");
        ok(Catalogo.get("pc").classe == Catalogo.Classe.ASSINATURA && Catalogo.get("deepseek").classe == Catalogo.Classe.PAGA_USO, "assinatura e cobrança por uso separadas");
        ok(Catalogo.incompletas().contains("OCR da Mistral") && Catalogo.incompletas().contains("Cloudflare"), "integração incompleta aparece: " + Catalogo.incompletas());
        String q = Catalogo.quais("imagem-gerar", id -> id.startsWith("nvidia") ? "descansando, atingiu o limite" : "pronta");
        ok(q.indexOf("NVIDIA") < q.indexOf("Cloudflare") && q.contains("descansando") && q.contains("Gemini imagem (é paga") && q.contains("Modelo só de texto não recebe"), q);
        System.out.println("PASS catálogo: " + cat.size() + " ferramentas com capacidade, custo, fonte e data");

        // ---- 1. image with NVIDIA at its limit goes to the next ----
        List<Opcao> img = new ArrayList<>(); for (Catalogo.Item i : Catalogo.com("imagem-gerar")) img.add(Opcao.de(i));
        img.add(op("groq", Catalogo.Classe.GRATIS, "texto", "ferramentas")); img.add(op("pc", Catalogo.Classe.ASSINATURA, "texto", "codigo"));
        for (Opcao o : img) if (o.id.equals("pc")) o.autorizada = true;
        Fallback f = novo(); List<Etapa> passos = new ArrayList<>(); f.ouvinte = passos::add;
        Falso t = new Falso().diz("nvidia/imagem", new Fallback.Falhou(Etapa.Falha.LIMITE, "limite gratuito da NVIDIA atingido", false, now + 600_000));
        Fallback.Pedido p = new Fallback.Pedido("t1", "imagem-gerar", "gerar a imagem"); p.texto = "um gato de chapéu";
        Fallback.Resultado<String> r = f.executar(p, img, t);
        ok(r.fim == Fallback.Fim.FEITO && r.usada.id.equals("cloudflare/imagem") && t.chamadas.equals(Arrays.asList("nvidia/imagem", "cloudflare/imagem")), "NVIDIA no limite passa para a Cloudflare: " + t.chamadas);
        ok(r.texto.contains("limite de uso atingido"), "diz por que trocou: " + r.texto);
        StringBuilder tipos = new StringBuilder(); for (Etapa e : passos) tipos.append(e.tipo).append(' ');
        ok(tipos.toString().trim().equals("INICIO FERRAMENTA FALHA TROCA FERRAMENTA CONCLUIDO") && passos.get(3).falha == Etapa.Falha.LIMITE && passos.get(2).json().contains("\"falha\":\"limite\""), "etapas reais: " + tipos);
        // The limit is remembered until its time: the next picture does not knock on NVIDIA again.
        for (Opcao o : img) if (o.id.equals("nvidia/imagem")) o.descansaAte = f.historico.descansaAte("nvidia/imagem", now);
        t.chamadas.clear(); r = f.executar(new Fallback.Pedido("t2", "imagem-gerar", "gerar a imagem"), img, t); ok(t.chamadas.equals(Arrays.asList("cloudflare/imagem")), "limite lembrado: " + t.chamadas);
        now += 700_000; for (Opcao o : img) if (o.id.equals("nvidia/imagem")) o.descansaAte = f.historico.descansaAte("nvidia/imagem", now);
        t.chamadas.clear(); t.diz("nvidia/imagem"); f.executar(new Fallback.Pedido("t3", "imagem-gerar", "gerar a imagem"), img, t); ok(t.chamadas.equals(Arrays.asList("nvidia/imagem")), "passado o horário, a NVIDIA volta a ser a primeira");
        ok(f.historico.ultimaTroca().contains("FLUX.3 klein na NVIDIA falhou (limite de uso atingido), então passei para o FLUX.1 schnell na Cloudflare"), f.historico.ultimaTroca());
        System.out.println("PASS imagem: NVIDIA no limite passa para a próxima e o limite é lembrado até a hora certa");

        // ---- 2. a text model never receives an image request ----
        t = new Falso(); r = novo().executar(new Fallback.Pedido("t4", "imagem-gerar", "gerar a imagem"), Arrays.asList(op("groq", Catalogo.Classe.GRATIS, "texto"), op("gemini", Catalogo.Classe.GRATIS, "texto", "busca")), t);
        ok(t.chamadas.isEmpty() && r.fim == Fallback.Fim.DESISTIU, "texto não recebe pedido de imagem");
        ok(novo().ordenar(new Fallback.Pedido("", "imagem-gerar", ""), img).stream().noneMatch(o -> !o.caps.contains("imagem-gerar")), "a ordem só tem quem gera imagem");
        System.out.println("PASS modelo só de texto nunca recebe pedido de imagem");

        // ---- 3. everything free used up: asks, and spends nothing alone ----
        List<Opcao> livres = new ArrayList<>(Arrays.asList(op("nvidia/imagem", Catalogo.Classe.TESTE, "imagem-gerar"), op("cloudflare/imagem", Catalogo.Classe.GRATIS, "imagem-gerar")));
        Opcao claude = op("Claude", Catalogo.Classe.ASSINATURA, "imagem-gerar", "texto"); List<Opcao> comClaude = new ArrayList<>(livres); comClaude.add(claude);
        t = new Falso().diz("nvidia/imagem", falha(Etapa.Falha.LIMITE)).diz("cloudflare/imagem", new Fallback.Falhou(Etapa.Falha.LIMITE, "a cota grátis da Cloudflare de hoje está no fim"));
        r = novo().executar(new Fallback.Pedido("t5", "imagem-gerar", "gerar a imagem"), comClaude, t);
        ok(r.fim == Fallback.Fim.AUTORIZAR && r.texto.equals("Não consegui gerar a imagem pelas ferramentas gratuitas disponíveis. Posso consultar o Claude utilizando sua franquia?") && !t.chamadas.contains("Claude"), "pede autorização com a frase certa e não gasta: " + r.texto);
        Opcao api = op("DeepSeek", Catalogo.Classe.PAGA_USO, "texto"); t = new Falso().diz("groq", falha(Etapa.Falha.LIMITE));
        r = novo().executar(new Fallback.Pedido("t6", "texto", "responder"), Arrays.asList(op("groq", Catalogo.Classe.GRATIS, "texto"), api), t);
        ok(r.fim == Fallback.Fim.AUTORIZAR && r.texto.endsWith("Posso consultar o DeepSeek, que cobra por uso na sua conta?") && t.chamadas.equals(Arrays.asList("groq")), "API cobrada é dita como cobrada: " + r.texto);
        claude.autorizada = true; for (Opcao o : livres) o.descansaAte = 0; t = new Falso().diz("nvidia/imagem", falha(Etapa.Falha.LIMITE)).diz("cloudflare/imagem", falha(Etapa.Falha.LIMITE));
        r = novo().executar(new Fallback.Pedido("t7", "imagem-gerar", "gerar a imagem"), comClaude, t); ok(r.fim == Fallback.Fim.FEITO && r.usada == claude && Collections.frequency(t.chamadas, "Claude") == 1, "com o sim, chama uma vez");
        // With the real catalogue Claude has no image tool: no question, and the paid Gemini is only mentioned.
        for (Opcao o : img) o.descansaAte = 0; t = new Falso().diz("nvidia/imagem", falha(Etapa.Falha.LIMITE)).diz("cloudflare/imagem", falha(Etapa.Falha.LIMITE));
        r = novo().executar(new Fallback.Pedido("t8", "imagem-gerar", "gerar a imagem"), img, t);
        ok(r.fim == Fallback.Fim.DESISTIU && r.pedir == null && !t.chamadas.contains("pc") && !t.chamadas.contains("gemini/imagem") && r.texto.contains("O Gemini imagem faz isso, mas é pago e você não tem; não contrato nada"), "sem ferramenta de imagem no Claude, não pergunta: " + r.texto);
        Opcao nova = op("serviço novo", Catalogo.Classe.PAGA_NOVA, "imagem-gerar"); nova.autorizada = true; t = new Falso().diz("nvidia/imagem", falha(Etapa.Falha.LIMITE)).diz("cloudflare/imagem", falha(Etapa.Falha.LIMITE));
        List<Opcao> l2 = new ArrayList<>(livres); l2.add(nova); for (Opcao o : livres) o.descansaAte = 0; novo().executar(new Fallback.Pedido("t9", "imagem-gerar", "gerar a imagem"), l2, t); ok(!t.chamadas.contains("serviço novo"), "serviço pago novo nunca é chamado");
        Opcao pago1 = op("pago1", Catalogo.Classe.PAGA_USO, "texto"), pago2 = op("pago2", Catalogo.Classe.PAGA_USO, "texto"); pago1.autorizada = pago2.autorizada = true; t = new Falso().diz("pago1", falha(Etapa.Falha.INDISPONIVEL));
        novo().executar(new Fallback.Pedido("t10", "texto", "responder"), Arrays.asList(pago1, pago2), t); ok(t.chamadas.equals(Arrays.asList("pago1")), "no máximo uma conta paga por tarefa: " + t.chamadas);
        System.out.println("PASS tudo esgotado: pede autorização com a frase do pedido, distingue franquia de cobrança e não gasta sozinho");

        // ---- 4. without internet goes to the local one ----
        List<Opcao> voz = new ArrayList<>(); for (Catalogo.Item i : Catalogo.com("audio-ouvir")) if (i.chamavel()) voz.add(Opcao.de(i));
        Fallback.Pedido off = new Fallback.Pedido("t11", "audio-ouvir", "entender a fala"); off.internet = false; t = new Falso();
        r = novo().executar(off, voz, t); ok(r.fim == Fallback.Fim.FEITO && t.chamadas.equals(Arrays.asList("vosk")), "sem internet vai direto ao Vosk: " + t.chamadas);
        t = new Falso().diz("a", new java.net.UnknownHostException("api.exemplo")); List<Opcao> mista = Arrays.asList(op("a", Catalogo.Classe.GRATIS, "texto"), op("b", Catalogo.Classe.GRATIS, "texto"), op("local", Catalogo.Classe.LOCAL, "texto"));
        for (Opcao o : mista) o.internet = !o.id.equals("local");
        r = novo().executar(new Fallback.Pedido("t12", "texto", "responder"), mista, t); ok(t.chamadas.equals(Arrays.asList("local", "a")) || t.chamadas.equals(Arrays.asList("local")), "local vem antes: " + t.chamadas);
        mista = Arrays.asList(op("a", Catalogo.Classe.GRATIS, "texto"), op("b", Catalogo.Classe.GRATIS, "texto"), op("pc", Catalogo.Classe.ASSINATURA, "texto")); mista.get(2).internet = false; mista.get(2).autorizada = true;
        t = new Falso().diz("a", new java.net.UnknownHostException("api.exemplo")); r = novo().executar(new Fallback.Pedido("t13", "texto", "responder"), mista, t);
        ok(t.chamadas.equals(Arrays.asList("a", "pc")) && r.usada.id.equals("pc"), "a internet caiu no meio: pula os outros da internet: " + t.chamadas);
        System.out.println("PASS sem internet pula para o que é local");

        // ---- 5. a temporary failure does not exclude the provider ----
        f = novo(); t = new Falso().diz("groq", falha(Etapa.Falha.TEMPORARIA), "oi"); long antes = now;
        r = f.executar(new Fallback.Pedido("t14", "texto", "responder"), Arrays.asList(op("groq", Catalogo.Classe.GRATIS, "texto"), op("gemini", Catalogo.Classe.GRATIS, "texto")), t);
        ok(r.fim == Fallback.Fim.FEITO && t.chamadas.equals(Arrays.asList("groq", "groq")) && now - antes >= 1_500, "temporária: espera e tenta 1 vez a mesma: " + t.chamadas);
        t = new Falso().diz("groq", falha(Etapa.Falha.TEMPORARIA)); r = f.executar(new Fallback.Pedido("t15", "texto", "responder"), Arrays.asList(op("groq", Catalogo.Classe.GRATIS, "texto"), op("gemini", Catalogo.Classe.GRATIS, "texto")), t);
        ok(t.chamadas.equals(Arrays.asList("groq", "groq", "gemini")), "só uma repetição: " + t.chamadas);
        for (Etapa.Falha x : new Etapa.Falha[]{Etapa.Falha.TEMPORARIA, Etapa.Falha.LIMITE, Etapa.Falha.SEM_INTERNET}) for (int i = 0; i < 12; i++) f.historico.registrar("w", "texto", x, now);
        ok(!f.historico.incapaz("w", "texto", now) && f.historico.grupo("w", "texto", now) == 1, "muitas falhas passageiras, de limite ou sem internet não viram incapacidade");
        List<String[]> avisos = new ArrayList<>(); f.historico.aviso = avisos::add;
        for (int i = 0; i < 2; i++) f.historico.registrar("x", "texto", Etapa.Falha.BAIXA_QUALIDADE, now); ok(!f.historico.incapaz("x", "texto", now), "duas falhas reais ainda não bastam");
        f.historico.registrar("x", "texto", Etapa.Falha.BAIXA_QUALIDADE, now); ok(f.historico.incapaz("x", "texto", now) && avisos.size() == 1 && avisos.get(0)[0].equals("x"), "três falhas reais: incapaz, avisado uma vez");
        f.historico.registrar("x", "texto", Etapa.Falha.BAIXA_QUALIDADE, now); ok(avisos.size() == 1, "o aviso não se repete");
        ok(!f.historico.incapaz("x", "texto", now + 4 * Fallback.Historico.MEIA_VIDA), "evidência velha perde peso");
        f.historico.registrar("y", "texto", null, now); ok(f.historico.grupo("y", "texto", now) == 1, "um sucesso não vira regra");
        f.historico.registrar("y", "texto", null, now); f.historico.registrar("y", "texto", null, now); ok(f.historico.grupo("y", "texto", now) == 0, "três sucessos sobem dentro do mesmo degrau");
        List<Opcao> tres = Arrays.asList(op("x", Catalogo.Classe.GRATIS, "texto"), op("z", Catalogo.Classe.GRATIS, "texto"), op("y", Catalogo.Classe.GRATIS, "texto"));
        List<String> ordem = new ArrayList<>(); for (Opcao o : f.ordenar(new Fallback.Pedido("", "texto", ""), tres)) ordem.add(o.id); ok(ordem.equals(Arrays.asList("y", "z", "x")), "aprendizado só move com evidência: " + ordem);
        tres.get(1).preferida = true; ordem.clear(); for (Opcao o : f.ordenar(new Fallback.Pedido("", "texto", ""), tres)) ordem.add(o.id); ok(ordem.get(0).equals("z"), "a preferência da pessoa vem primeiro: " + ordem);
        Opcao caro = op("caro", Catalogo.Classe.PAGA_USO, "texto"); caro.preferida = true; ordem.clear(); for (Opcao o : f.ordenar(new Fallback.Pedido("", "texto", ""), Arrays.asList(op("g", Catalogo.Classe.GRATIS, "texto"), caro))) ordem.add(o.id); ok(ordem.get(0).equals("g"), "preferir um pago sem autorização não o põe na frente");
        System.out.println("PASS aprendizado com cautela: falha passageira não exclui, um sucesso não vira regra, evidência velha perde peso");

        // ---- 6. an action that may have happened is never repeated ----
        Fallback.Pedido envio = new Fallback.Pedido("t16", "texto", "enviar a mensagem"); envio.naoIdempotente = true;
        t = new Falso().diz("a", new Fallback.Falhou(Etapa.Falha.TEMPORARIA, "a conexão caiu depois de enviar", true, 0));
        r = novo().executar(envio, Arrays.asList(op("a", Catalogo.Classe.GRATIS, "texto"), op("b", Catalogo.Classe.GRATIS, "texto")), t);
        ok(r.fim == Fallback.Fim.CONFERIR && t.chamadas.equals(Arrays.asList("a")) && r.texto.contains("Confira antes"), "ação talvez feita não é repetida nem passada a outra: " + t.chamadas);
        t = new Falso().diz("a", new Fallback.Falhou(Etapa.Falha.TEMPORARIA, "não conectou", false, 0), "ok"); r = novo().executar(envio, Arrays.asList(op("a", Catalogo.Classe.GRATIS, "texto")), t);
        ok(r.fim == Fallback.Fim.FEITO && t.chamadas.size() == 2, "se com certeza não saiu, pode tentar de novo");
        System.out.println("PASS ação não idempotente não repete sem conferir");

        // ---- other kinds and limits ----
        t = new Falso().diz("a", falha(Etapa.Falha.FORMATO), "ok"); r = novo().executar(new Fallback.Pedido("t17", "imagem-gerar", "gerar a imagem"), Arrays.asList(op("a", Catalogo.Classe.GRATIS, "imagem-gerar")), t);
        ok(t.chamadas.equals(Arrays.asList("a", "a+ajuste")) && r.fim == Fallback.Fim.FEITO, "formato: ajusta uma vez");
        Opcao semChave = op("s", Catalogo.Classe.GRATIS, "busca"); semChave.pronta = false; semChave.falta = "falta a chave da Tavily em Ajustes";
        t = new Falso().diz("b", new Fallback.Falhou(Etapa.Falha.SEM_PERMISSAO, "PERMISSAO: ative o acesso aos arquivos")); r = novo().executar(new Fallback.Pedido("t18", "busca", "pesquisar"), Arrays.asList(semChave, op("b", Catalogo.Classe.GRATIS, "busca")), t);
        ok(r.falta.size() == 2 && r.texto.contains("ative o acesso"), "diz o que falta: " + r.falta);
        List<Opcao> muitas = new ArrayList<>(); for (int i = 0; i < 9; i++) muitas.add(op("m" + i, Catalogo.Classe.GRATIS, "texto")); t = new Falso(); for (int i = 0; i < 9; i++) t.diz("m" + i, falha(Etapa.Falha.INDISPONIVEL));
        r = novo().executar(new Fallback.Pedido("t19", "texto", "responder"), muitas, t); ok(t.chamadas.size() == 6 && r.texto.contains("limite de 6 tentativas"), "limite de tentativas: " + t.chamadas.size());
        ok(Fallback.tipo(new IllegalStateException("limite de uso atingido")) == Etapa.Falha.LIMITE && Fallback.tipo(new IllegalStateException("chave recusada; confira em Ajustes")) == Etapa.Falha.CONFIGURACAO
            && Fallback.tipo(new java.net.SocketTimeoutException()) == Etapa.Falha.TEMPORARIA && Fallback.tipo(new IllegalStateException("sem conexão com a internet")) == Etapa.Falha.SEM_INTERNET
            && Fallback.tipo(new IllegalStateException("o pedido foi recusado pelo filtro de conteúdo ou pelo formato")) == Etapa.Falha.FORMATO && Fallback.tipo(new IllegalStateException("a Cloudflare está sem capacidade agora; tente em alguns minutos")) == Etapa.Falha.TEMPORARIA, "tipos lidos das mensagens que já existem");
        System.out.println("PASS formato ajusta, falta é dita, limite de tentativas");

        // ---- the log: small, private and kept ----
        Fallback.Historico h = Fallback.Historico.de(f.historico.json()); ok(h.json().equals(f.historico.json()), "volta igual depois de guardado");
        Fallback g = novo(); String[] salvo = {""}; g.historico.guardar = j -> salvo[0] = j; Fallback.Pedido pp = new Fallback.Pedido("t20", "imagem-gerar", "gerar a imagem"); pp.texto = "foto do cpf 123.456.789-00 do João";
        g.executar(pp, Arrays.asList(op("a", Catalogo.Classe.GRATIS, "imagem-gerar")), new Falso()); ok(!salvo[0].contains("123") && salvo[0].contains("dado pessoal"), "pedido pessoal não fica no registro");
        for (int i = 0; i < 300; i++) { Fallback.Pedido x = new Fallback.Pedido("t" + i, "texto", "responder"); x.texto = "pedido número " + i + " com um texto comprido para encher o registro"; g.executar(x, Arrays.asList(op("a", Catalogo.Classe.GRATIS, "texto")), new Falso()); }
        ok(g.historico.tarefas().size() == Fallback.Historico.TAREFAS && salvo[0].length() <= Fallback.Historico.MAX, "registro com limite: " + salvo[0].length());
        ok(Fallback.Historico.de("lixo{").tarefas().isEmpty(), "registro estragado não derruba");
        System.out.println("PASS registro por tarefa: pequeno, sem dado pessoal, guardado e lido de volta");

        // ---- questions ----
        Catalogo c = new Catalogo(id -> "pronta", f.historico::json);
        for (String[] s : new String[][]{{"quais ferramentas você tem para imagem", "imagem-gerar"}, {"que ferramentas você tem para criar imagens?", "imagem-gerar"}, {"quais ferramentas você tem para pesquisa", "busca"}, {"quais ias você tem para ler fotos", "imagem-ler"}, {"por que você trocou de ferramenta", "troca"}, {"por que trocou de ia", "troca"}, {"quais ferramentas estão com integração incompleta", "incompletas"}}) {
            Act x = c.read(s[0], true); ok(x != null && x.arg("assunto").equals(s[1]), "entende: " + s[0] + " → " + (x == null ? "nada" : x.arg("assunto")));
        }
        for (String s : new String[]{"crie uma imagem de um gato", "abra o youtube", "quais ferramentas você conhece", "por que o céu é azul"}) ok(c.read(s, true) == null, "não toma: " + s);
        ok(c.run(new Act("catalogo", "assunto", "troca")).contains("passei para"), "explica a última troca");
        ok(new Catalogo(id -> "", () -> "").run(new Act("catalogo", "assunto", "troca")).startsWith("SEM_DADOS"), "sem troca, diz que não houve");
        // The whole way, as on the tablet: the core reads the sentence, the catalogue answers before the static manual.
        Core core = new Core(new Bench(new TestEnv()), new Store.Ram()); core.learnField(c); ok(ToolBook.get("catalogo") != null, "contrato da ferramenta válido");
        Core.Answer ans = core.handle("quais ferramentas você tem para imagem", false); ok(ans.handled && ans.text.contains("FLUX.3 klein na NVIDIA") && ans.text.contains("FLUX.1 schnell na Cloudflare"), "pelo núcleo: " + ans.text);
        ans = core.handle("por que você trocou de ferramenta?", false); ok(ans.handled && ans.text.contains("passei para"), "pelo núcleo: " + ans.text);
        Core sem = new Core(new Bench(new TestEnv()), new Store.Ram()); ans = sem.handle("quais ferramentas você tem para imagem", false); ok(ans.handled && ans.text.contains("NVIDIA") && ans.text.contains("Cloudflare"), "sem a ligação, o manual responde: " + ans.text);
        System.out.println("PASS perguntas: quais ferramentas para imagem, por que trocou");
        System.out.println("FallbackTest: " + n + " verificações");
    }
}
