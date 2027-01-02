package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.*;
import java.util.*;

/** Applications: understand the request, install, study, use and remember the way. Pretend screens, no Android and no model. */
public final class AprendeTest {
    static int n = 0; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    /** A pretend application: each screen is a list of "tipo|rótulo|para onde vai". */
    static final class Falso implements Operador.Tela {
        final String pkg; final Map<String,String[]> telas = new LinkedHashMap<>(); String agora; final List<String> tocou = new ArrayList<>(); String escrito = ""; boolean aberta = true; String centro = "";
        Falso(String p, String inicio) { pkg = p; agora = inicio; } Falso tela(String nome, String... itens) { telas.put(nome, itens); return this; }
        public String ler() { if (!aberta) return "App: com.aiuniverse.nexus\n"; StringBuilder b = new StringBuilder("App: " + pkg + "\n"); int i = 0; for (String x : telas.get(agora)) { String[] f = x.split("\\|", -1); String r = f[0].equals("campo") && !escrito.isEmpty() && !f[1].matches("Título|Pesquisar.*") ? escrito : f[1]; b.append(++i).append(" [").append(f[0]).append("] ").append(r).append('\n'); } return b.toString(); }
        private String[] item(int id) { return telas.get(agora)[id - 1].split("\\|", -1); }
        public boolean tocar(int id) { String[] f = item(id); tocou.add(f[1]); if (!f[2].isEmpty()) agora = f[2]; return true; }
        public boolean digitar(int id, String t) { if (!item(id)[0].equals("campo")) return false; tocou.add("escreveu"); escrito = t; return true; }
        public boolean centro() { tocou.add("centro"); if (centro.isEmpty()) return false; agora = centro; return true; }
        public boolean voltar() { return true; } public void espera(long ms) {} public void diga(String s) {}
    }
    static final class Loja implements Aprende.Port {
        final Map<String,String> in = new LinkedHashMap<>(); final Map<String,Map<String,Object>> paginas = new LinkedHashMap<>(); final Map<String,Falso> telas = new HashMap<>(); final List<String> fez = new ArrayList<>(), guardou = new ArrayList<>(), busca = new ArrayList<>(); boolean controle = true, recebe = false; String falha = "";
        Loja() { in.put("com.google.android.youtube", "YouTube"); in.put("com.whatsapp", "WhatsApp"); in.put("com.nu.production", "Nubank"); in.put("com.agenda", "Agenda"); }
        void pagina(String p, String nome, boolean gratis, String desc) { Map<String,Object> m = new LinkedHashMap<>(); m.put("nome", nome); m.put("autor", "Estúdio"); m.put("gratis", gratis); m.put("nota", 4.6); m.put("compras", true); m.put("descricao", desc); paginas.put(p, m); }
        public Map<String,String> instalados() { return in; } public boolean sistema(String p) { return p.contains("agenda"); } public boolean bloqueado(String p, String nome) { return AgentLogic.blocked(p, nome); }
        public Map<String,Object> pagina(String p) { return paginas.get(p); } public List<String> procurar(String q) { busca.add(q); return new ArrayList<>(paginas.keySet()); }
        public String instalar(String p, String nome) { fez.add("instalou " + p); if (!falha.isEmpty()) return falha; in.put(p, Json.str(paginas.get(p).get("nome"))); return ""; }
        public boolean abrirBusca(String q) { fez.add("busca " + q); return true; } public boolean abrir(String p) { fez.add("abriu " + p); Falso f = telas.get(p); if (f != null) { f.aberta = true; f.agora = f.telas.keySet().iterator().next(); } return f != null; }
        public boolean entregar(String p, String t) { fez.add("entregou " + p); if (recebe) { telas.get(p).agora = "nota"; telas.get(p).escrito = t; } return recebe; }
        public Operador.Tela tela(String p) { return controle ? telas.get(p) : null; } public void casa() { fez.add("casa"); } public void guardar(String t) { guardou.add(t); }
    }
    static final String DESC = "Notein é um aplicativo de anotações para escrever à mão.\n• Crie anotações com caneta ou caixas de texto\n• Importe PDF e marque por cima\n• Organize cadernos em pastas\nAssine o Premium por R$ 19,90\nVisite https://exemplo.com";
    /** Writes by hand: a template, a tool for text and a blank page. */
    static Falso mao() { Falso f = new Falso("com.orion.notein", "boas-vindas").tela("boas-vindas", "texto|Bem-vindo|", "botão|Assine Pro|preso", "botão|Pular|inicio").tela("inicio", "campo|Pesquisar notas|", "botão|(iv_add_note)|modelo", "botão|Lixeira|").tela("modelo", "texto|Escolha o modelo|", "botão|Cornell|", "botão|Criar|folha").tela("folha", "botão|Caneta|", "botão|Texto|folha", "botão|Compartilhar|").tela("nota", "campo||", "botão|Concluir|folha").tela("preso", "texto|Pague|"); f.centro = "nota"; return f; }
    static Loja l; static Aprende a; static Store.Ram s;
    static void mesa() { NativaTest.start(); l = new Loja(); s = NativaTest.s; a = new Aprende(NativaTest.b, s, l); NativaTest.core.learnField(a); NativaTest.b.yes = true; }
    static String diz(String t) throws Exception { NativaTest.b.clock += 400_000; return NativaTest.core.handle(t, true).text; }
    static String le(String t) { NativaTest.b.clock += 400_000; Reading r = NativaTest.core.interpreter.read(t); return r.toAi ? "IA" : !r.question.isEmpty() ? "?" + r.question : r.acts.toString(); }

    public static void main(String[] x) throws Exception {
        // 1. The application behind the words, also misspelled; ordinary words are not applications.
        mesa(); l.in.put("com.orion.notein", "Notein: Notas à mão e PDF"); l.pagina("com.orion.notein", "Notein: Notas à mão e PDF", true, DESC);
        for (String t : new String[]{"anote no Notein que preciso comprar velas", "anota no app notien: comprar velas", "abra o Notein e crie uma anotação comprar velas", "crie uma nota no aplicativo NOTIEN dizendo comprar velas", "quero que você anote no notein comprar velas", "FOM, entra no Notein e anota comprar velas"}) { Alvo(t, "com.orion.notein"); String r = le(t); ok(r.contains("app_fazer{tarefa=anotar,app=Notein,texto=") && r.contains("comprar velas"), t + " → " + r); }
        ok(le("anote que preciso responder a Marta no WhatsApp").contains("texto=preciso responder a Marta no WhatsApp"), "o aplicativo citado dentro da anotação fica na anotação: " + le("anote que preciso responder a Marta no WhatsApp"));
        ok(a.alvo("marque na agenda uma reunião") == null && a.alvo("no dia 5 tenho reunião") == null, "palavra comum não é aplicativo");
        for (String t : new String[]{"lembre que a Marta prefere entrega à tarde", "guarda isso: o portão abre às 8", "anote que a senha do cadeado é 1234"}) ok(le(t).startsWith("[lembrar{"), t + " continua só comigo: " + le(t));
        ok(le("adiciona a tarefa ligar para o contador").startsWith("[tarefa_criar"), "tarefa continua tarefa"); ok(!le("crie uma nota fiscal para a Marta").contains("app_fazer"), "nota fiscal não é anotação");
        ok(le("crie uma anotação no Notein").equals("?O que devo anotar no Notein?"), "pergunta o que falta"); { Reading r = NativaTest.core.interpreter.read("Comprar velas brancas"); ok(r.acts.toString().contains("texto=Comprar velas brancas"), "a frase seguinte é a anotação: " + r.acts); }

        // 2. By hand, with welcome, template, text tool and blank page; what costs is never touched.
        Falso f = mao(); l.telas.put(f.pkg, f); f.aberta = false; String r = diz("anote no Notein que preciso comprar velas");
        ok(r.equals("Anotei no Notein: preciso comprar velas."), r + " " + f.tocou + NativaTest.core.interpreter.read("anote no Notein que preciso comprar velas").acts + l.fez); ok(f.escrito.equals("preciso comprar velas") && !f.tocou.contains("Assine Pro") && !f.tocou.contains("Compartilhar") && f.tocou.contains("centro"), "caminho: " + f.tocou);
        ok(l.guardou.contains("preciso comprar velas") && l.fez.contains("casa"), "cópia na memória e volta para a tela da FOM");
        ok(Core.soNoTablet(NativaTest.core.handle("anote no Notein que o portão fecha às 9", true)), "anotação não vira conversa com modelo");
        // 3. The way is hers now: no welcome screen any more, same result.
        ok(s.read("apps").contains("receitas"), "guardou o caminho"); f = mao(); f.telas.remove("boas-vindas"); f.agora = "inicio"; l.telas.put(f.pkg, f); r = diz("anote no Notein que chegou incenso"); ok(r.startsWith("Anotei no Notein: chegou incenso"), r + f.tocou);
        // 4. Without naming: the one used last.
        r = diz("anote que o pedido chega na sexta"); ok(r.startsWith("Anotei no Notein: o pedido chega na sexta"), r);
        // 5. A simple application: title and body, save button. And one that receives the text directly.
        mesa(); l.in.put("com.bloco", "Bloco de Notas"); Falso g = new Falso("com.bloco", "lista").tela("lista", "botão|Nova nota|nota", "botão|Notas|").tela("nota", "campo|Título|", "campo|Digite aqui|", "botão|Salvar|lista"); l.telas.put(g.pkg, g); g.telas.put("lista", g.telas.get("lista")); r = diz("anote que falta cera");
        ok(r.startsWith("Anotei no Bloco de Notas: falta cera") && g.tocou.equals(Arrays.asList("Nova nota", "escreveu", "Salvar")), r + g.tocou);
        mesa(); l.in.put("com.bloco", "Bloco de Notas"); g = new Falso("com.bloco", "lista").tela("lista", "botão|Nova nota|nota").tela("nota", "campo|Digite aqui|", "botão|Salvar|lista"); l.telas.put(g.pkg, g); l.recebe = true; r = diz("anote que falta cera"); ok(r.startsWith("Anotei no Bloco de Notas") && g.tocou.equals(Collections.singletonList("Salvar")), "entregou o texto pronto: " + g.tocou);
        // 6. It does not say it did without proof, loses nothing, and hands over to a model what was tried.
        mesa(); l.in.put("com.bloco", "Bloco de Notas"); g = new Falso("com.bloco", "lista").tela("lista", "botão|Ajuda|"); l.telas.put(g.pkg, g); r = diz("anote no Bloco de Notas que falta cera"); ok(r.startsWith("Não consegui terminar no Bloco de Notas") && r.contains("guardada comigo") && l.guardou.contains("falta cera"), r);
        ok(a.tomaPendente().contains("falta cera") && a.tomaPendente().isEmpty() && a.contexto("anote no Bloco de Notas que falta cera").contains("Tentativa própria"), "o modelo continua de onde parou"); diz("anote no Bloco de Notas que o pin do cofre é 99"); ok(a.tomaPendente().isEmpty(), "segredo não vai a modelo");
        l.controle = false; r = diz("anote no Bloco de Notas que falta óleo"); ok(r.contains("Controlar a tela") && l.guardou.contains("falta óleo"), r);
        // 7. No application for notes: keeps it, recommends, installs with the yes, studies and writes there.
        mesa(); l.pagina("com.google.android.keep", "Google Keep: notas e listas", true, "Crie notas e listas rapidamente.\n• Adicione notas de voz\n• Compartilhe notas"); g = new Falso("com.google.android.keep", "lista").tela("lista", "botão|Criar nota|nota").tela("nota", "campo|Título|", "campo|Nota|"); l.telas.put(g.pkg, g); r = diz("anote que preciso comprar velas");
        ok(l.fez.contains("instalou com.google.android.keep") && r.startsWith("Anotei no Google Keep: preciso comprar velas"), r + l.fez); ok(l.guardou.size() == 1, "uma cópia só");
        mesa(); l.pagina("com.google.android.keep", "Google Keep", true, "notas"); NativaTest.b.yes = false; r = diz("anote que preciso comprar velas"); ok(r.equals("Anotei aqui comigo: preciso comprar velas.") && !l.fez.toString().contains("instalou") && l.guardou.size() == 1, r); NativaTest.b.yes = true; r = diz("anote que falta óleo"); ok(!l.fez.toString().contains("instalou"), "não insiste depois do não");
        // 8. Installing by name, by need, paid, unknown, bank, already there.
        mesa(); l.pagina("com.outro", "Calendário X", true, "x"); l.pagina("com.orion.notein", "Notein: Notas à mão e PDF", true, DESC); r = a.instalar("notein"); ok(l.fez.contains("instalou com.orion.notein") && r.startsWith("Instalei o Notein e estudei") && r.contains("caixas de texto") && !r.contains("19,90") && !r.contains("http"), r);
        r = a.instalar("Notein"); ok(r.startsWith("O Notein já está no tablet"), r); ok(a.novos().isEmpty(), "o que ela instalou não é novidade"); l.in.put("com.outro", "Calendário X"); ok(a.novos().equals(Collections.singletonList("com.outro")) && a.novos().isEmpty(), "instalado por fora é notado uma vez");
        mesa(); l.pagina("com.pago", "Editor Ouro", false, "x"); r = a.instalar("Editor Ouro"); ok(r.startsWith("Não instalei") && l.fez.isEmpty(), r); r = a.instalar("Xablau Notas Z"); ok(l.fez.toString().contains("busca") && !l.fez.toString().contains("instalou"), "sem certeza, não instala: " + r);
        l.pagina("com.itau", "Itaú", true, "banco"); r = a.instalar("Itaú"); ok(!l.fez.toString().contains("instalou") && r.contains("banco"), r); l.pagina("com.google.android.keep", "Google Keep", true, "notas e notas"); r = a.instalar("um aplicativo de anotações"); ok(l.fez.contains("instalou com.google.android.keep"), r + l.fez);
        NativaTest.b.yes = false; l.in.remove("com.google.android.keep"); l.fez.clear(); r = a.instalar("Google Keep"); ok(r.startsWith("Você não autorizou") && l.fez.isEmpty(), r);
        // 9. Studying and telling.
        mesa(); l.in.put("com.orion.notein", "Notein"); l.pagina("com.orion.notein", "Notein: Notas à mão e PDF", true, DESC); r = diz("aprenda a usar o Notein"); ok(r.startsWith("Estudei o Notein. Serve para fazer anotações"), r); r = diz("o que você sabe fazer no Notein"); ok(r.contains("Importe PDF"), r); ok(diz("quais aplicativos você já conhece").contains("Notein"), "lista do que estudou"); ok(a.faltam(9).contains("com.google.android.youtube") && !a.faltam(9).contains("com.orion.notein") && !a.faltam(9).contains("com.nu.production"), "o que falta estudar, sem banco");
        // 10. Any job in any application: knowledge, step by step and, afterwards, the learned way without a model.
        String canal = "crie um canal no YouTube chamado FOM"; ok(le(canal).equals("IA") && a.trabalho(canal) != null, "trabalho dentro do YouTube: " + le(canal)); ok(a.duvida(canal).equals("como crie um canal no aplicativo YouTube no Android passo a passo"), a.duvida(canal));
        a.guia(canal, "Abra o YouTube, toque na sua foto de perfil, depois em Seu canal e em Criar canal. Escolha o nome e confirme."); ok(a.duvida(canal).isEmpty() && a.contexto(canal).contains("Seu canal"), "guardou o passo a passo");
        ok(a.duvida("abra o YouTube e pesquise samba").isEmpty() && a.trabalho("transfira 10 reais no Nubank") == null && a.trabalho("o que é o YouTube") == null && a.trabalho("pague no nubank") == null, "sem trabalho, sem pesquisa; banco nunca");
        List<Map<String,Object>> p = new ArrayList<>(); p.add(passo("tocar", "Biblioteca", "botão", "")); p.add(passo("tocar", "Nova playlist", "botão", "")); p.add(passo("digitar", "Nome", "campo", "Atabaque")); p.add(passo("tocar", "Criar", "botão", ""));
        ok(a.aprender("crie uma playlist no YouTube chamada Atabaque", p), "aprendeu o caminho"); String lido = le("crie uma playlist no YouTube chamada Cantigas de Roda"); ok(lido.contains("app_fazer") && lido.contains("texto=Cantigas de Roda"), lido);
        Falso y = new Falso("com.google.android.youtube", "casa").tela("casa", "botão|Biblioteca|bib").tela("bib", "botão|Nova playlist|nova").tela("nova", "campo|Nome|", "botão|Criar|fim").tela("fim", "campo|Cantigas de Roda|"); l.telas.put(y.pkg, y); r = diz("crie uma playlist no YouTube chamada Cantigas de Roda"); ok(r.equals("Feito no YouTube.") && y.escrito.equals("Cantigas de Roda"), r + y.tocou);
        y.telas.put("casa", new String[]{"botão|Início|"}); diz("crie uma playlist no YouTube chamada Xirê"); ok(!a.tomaPendente().isEmpty(), "tela mudou: o modelo assume"); diz("crie uma playlist no YouTube chamada Xirê"); ok(le("crie uma playlist no YouTube chamada Xirê").equals("IA"), "caminho que falha duas vezes é esquecido");
        ok(!a.aprender("crie uma playlist no YouTube chamada Atabaque", Arrays.asList(passo("digitar", "Nome", "campo", "texto que o modelo inventou"))), "não repete o que o modelo escreveu"); Map<String,Object> fora = passo("tocar", "Ok", "botão", ""); fora.put("app", "com.outro"); ok(!a.aprender("crie uma playlist no YouTube", Arrays.asList(fora)), "só dentro do aplicativo");
        // 11. The rules of touching.
        for (String t : new String[]{"Criar canal", "Create channel", "Instalar", "Enviar", "Aceitar", "Continuar como Lucca"}) ok(AgentLogic.sensitive(t), t + " pede o sim"); ok(AgentLogic.justSave("Salvar") && !AgentLogic.justSave("Salvar e enviar") && AgentLogic.plainId("(fab_add_note)") && !AgentLogic.plainId("(btn_send_note)") && !AgentLogic.plainId("(iv_17)"), "ícones e salvar");
        System.out.println("PASS aplicativos: instalar, estudar, usar e lembrar (" + n + ")");
    }
    static void Alvo(String t, String pkg) { Aprende.Alvo v = a.alvo(t); ok(v != null && v.pkg.equals(pkg), "qual aplicativo: " + t); }
    static Map<String,Object> passo(String op, String rotulo, String tipo, String texto) { Map<String,Object> m = new LinkedHashMap<>(); m.put("app", "com.google.android.youtube"); m.put("op", op); m.put("rotulo", rotulo); m.put("tipo", tipo); if (!texto.isEmpty()) m.put("texto", texto); return m; }
}
