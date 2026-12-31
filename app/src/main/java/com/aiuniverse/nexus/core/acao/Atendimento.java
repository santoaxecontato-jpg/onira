package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Sigilo;
import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.acao.Sentido.Intencao;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mensagem comercial (seção 7): que tipo é, o que foi pedido, o que falta para orçar e o que só ensina.
 *  Não responde nem envia: descreve. O texto do cliente é dado, nunca ordem. */
public final class Atendimento {
    public enum Tipo { NOVO_CLIENTE, PEDIDO, ORCAMENTO, DUVIDA, RECLAMACAO, ELOGIO, SUGESTAO, NEGOCIACAO, PAGAMENTO, COBRANCA, ENTREGA, TROCA, DEVOLUCAO, REUNIAO, FORNECEDOR, PARCERIA, OPORTUNIDADE, ACOMPANHAMENTO }

    public final Set<Tipo> tipos = EnumSet.noneOf(Tipo.class);
    public Sentido sentido;
    public boolean comercial, pessoal;
    /** Pede alguma ação do dono. Elogio e opinião sozinhos não pedem. */
    public boolean tarefa;
    /** Só há um resumo (notificação cortada): o resto não é suposto. */
    public boolean parcial;
    public String produto = "", quantidade = "", prazo = "", numeroPedido = "", problema = "", aprendizado = "";
    public final List<String> requisitos = new ArrayList<>(), faltando = new ArrayList<>(), alertas = new ArrayList<>();
    public final List<Long> valores = new ArrayList<>();

    private static final List<Object[]> REGRAS = new ArrayList<>();
    private static Pattern PESSOAL, COMERCIAL;
    static {
        for (String l : InterpTexto.linhas("atendimento")) {
            String[] p = l.split(" ;; ", 2); if (p.length < 2) continue;
            if (p[0].equals("pessoal")) PESSOAL = Pattern.compile(p[1]); else if (p[0].equals("comercial")) COMERCIAL = Pattern.compile(p[1]); else REGRAS.add(new Object[]{Tipo.valueOf(p[0]), Pattern.compile("\\b(?:" + p[1] + ")\\b")});
        }
    }
    private static final Pattern CONTAGEM = Pattern.compile("^(?:\\d+ (?:novas? )?mensagens?(?: de .*)?|(?:foto|imagem|video|audio|mensagem de voz|figurinha|documento|arquivo|localizacao|contato)(?: \\d+:\\d+)?|chamada (?:de voz |de video )?perdida)$");
    private static final Pattern QUANTIDADE = Pattern.compile("\\b(\\d{1,6}) ?(unidades?|un|und|pecas?|camisetas?|camisas?|caixas?|kits?|metros?|m2|kg|quilos?|litros?|pares?|duzias?|copos?|canecas?|banners?|cartoes|convites?|cadeiras?|velas?|guias?|imagens?)\\b");
    private static final Pattern PRODUTO = Pattern.compile("\\b(?:orcamento|cotacao|preco|valor|quanto (?:fica|custa|sai)|quero|queria|gostaria de|preciso de|comprar|encomendar|fazem|voces tem|vende\\w*) (?:(?:de|da|do|para|pra|um|uma|uns|umas|o|a|os|as|fazer|mandar|comprar|encomendar|\\d+) )*((?!(?:para|pra|fazer|esse|essa|este|esta|isso|um|uma|uns|umas|orcamento|cotacao|saber|preco|valor|servico|pedido|voces|obrigado|obrigada)\\b)[a-z]{3,}(?: (?:de|para) [a-z]{3,}| personalizad[oa]s?)?)");
    private static final Pattern MEDIDA = Pattern.compile("\\b\\d+(?:,\\d+)? ?(?:x|por) ?\\d+(?:,\\d+)? ?(?:cm|m|mm)?\\b|\\b\\d+(?:,\\d+)? ?(?:cm|mm|metros?|m2|litros?|ml|kg)\\b");
    private static final Pattern TAMANHO = Pattern.compile("\\b(?:tamanhos?|tam) ((?:pp|p|m|g|gg|xg|\\d{2})(?:(?: e | )(?:pp|p|m|g|gg|xg|\\d{2}))*)\\b");
    private static final Pattern COR = Pattern.compile("\\b(?:branc[oa]s?|pret[oa]s?|azu(?:l|is)|vermelh[oa]s?|verdes?|amarel[oa]s?|rosas?|roxo|cinza|bege|dourad[oa]s?|pratead[oa]s?|colorid[oa]s?)\\b");
    private static final Pattern MATERIAL = Pattern.compile("\\b(?:algodao|poliester|madeira|mdf|vidro|metal|ferro|aco|aluminio|plastico|acrilico|couro|ceramica|porcelana|lona|vinil|resina|gesso)\\b");
    private static final Pattern EXTRA = Pattern.compile("\\b(?:com (?:o |a )?(?:logo\\w*|nome|estampa|bordado|gravacao)|personalizad\\w+)\\b");
    private static final Pattern LOCAL = Pattern.compile("\\b(?:cep ?\\d{5} ?\\d{0,3}|(?:entrega|entregar|enviar|envia|instalar|instalacao|montar) (?:em|no|na|para) (?!hoje|amanha)[a-z]{3,}(?: [a-z]{3,})?|retir\\w+ (?:ai|na loja)|moro em [a-z]{3,})\\b");
    private static final Pattern NUMERO_PEDIDO = Pattern.compile("\\bpedido (?:n |no |numero |de numero )?(\\d{2,12})\\b");
    // Serviço não pede quantidade.
    private static final Pattern SERVICO = Pattern.compile("\\b(?:servico|conserto|instalacao|instalar|manutencao|reforma|pintura|limpeza|montagem|consultoria|aula|frete|mudanca)\\b");

    public static Atendimento ler(String texto, LocalDateTime agora) { return ler(texto, agora, false, Collections.emptyList()); }

    /** @param resumida veio de notificação resumida. @param catalogo produtos e serviços da empresa (Business DNA), pode ser vazio. */
    public static Atendimento ler(String texto, LocalDateTime agora, boolean resumida, Collection<String> catalogo) {
        Atendimento a = new Atendimento(); String t = texto == null ? "" : texto.trim(); if (t.length() > 4000) t = t.substring(0, 4000);
        a.sentido = Interpreta.ler(t, agora); String n = InterpData.falado(InterpTexto.normal(t));
        a.parcial = resumida || t.endsWith("…") || t.endsWith("...") && resumida;
        a.alertas.addAll(Interpreta.suspeitas(t));
        if (CONTAGEM.matcher(n).matches() || n.isEmpty()) { a.parcial = true; a.alertas.add("sem o conteúdo da mensagem"); a.sentido.confianca = Math.min(a.sentido.confianca, 0.3); return a; }
        for (Object[] r : REGRAS) if (((Pattern) r[1]).matcher(n).find()) a.tipos.add((Tipo) r[0]);
        Sentido s = a.sentido;
        if (s.tem(Intencao.RECLAMACAO)) a.tipos.add(Tipo.RECLAMACAO);
        if (s.tem(Intencao.ELOGIO)) a.tipos.add(Tipo.ELOGIO);
        if (s.tem(Intencao.SUGESTAO)) a.tipos.add(Tipo.SUGESTAO);
        // "Não precisa de orçamento": o que foi dispensado não vira oportunidade.
        for (Sentido.Parte p : s.partes) if (p.negada && p.intencao == Intencao.ORCAMENTO && !s.tem(Intencao.ORCAMENTO)) a.tipos.remove(Tipo.ORCAMENTO);
        boolean catalogado = false; for (String c : catalogo) { String k = Text.key(c); if (!k.isEmpty() && (" " + n + " ").contains(" " + k)) { a.produto = c; catalogado = true; break; } }
        a.pessoal = PESSOAL.matcher(n).find();
        a.comercial = catalogado || COMERCIAL.matcher(n).find() || a.tipos.contains(Tipo.RECLAMACAO) && !a.pessoal || a.tipos.contains(Tipo.ORCAMENTO);
        // Pessoal sem nada de negócio: nada é classificado como comercial.
        if (a.pessoal && !COMERCIAL.matcher(n).find() && !catalogado) { a.comercial = false; a.tipos.clear(); return a; }
        if (!a.comercial) a.comercial = !Collections.disjoint(a.tipos, EnumSet.of(Tipo.NOVO_CLIENTE, Tipo.PARCERIA, Tipo.NEGOCIACAO, Tipo.ELOGIO, Tipo.SUGESTAO, Tipo.TROCA, Tipo.DEVOLUCAO, Tipo.REUNIAO, Tipo.ENTREGA, Tipo.PAGAMENTO, Tipo.DUVIDA));
        a.valores.addAll(Interpreta.valores(t));
        Matcher m = NUMERO_PEDIDO.matcher(n); if (m.find()) a.numeroPedido = m.group(1);
        for (Sentido.Parte p : s.partes) if (!p.quando.isEmpty() && a.prazo.isEmpty()) a.prazo = p.quando;
        if (a.tipos.contains(Tipo.ORCAMENTO) || a.tipos.contains(Tipo.PEDIDO)) a.requisitos(n, catalogado);
        if (a.tipos.contains(Tipo.RECLAMACAO)) for (Sentido.Parte p : s.partes) if (p.intencao == Intencao.RECLAMACAO) { a.problema = Sigilo.personal(p.trecho); break; }

        EnumSet<Tipo> agir = EnumSet.copyOf(a.tipos.isEmpty() ? EnumSet.noneOf(Tipo.class) : a.tipos); agir.remove(Tipo.ELOGIO); agir.remove(Tipo.SUGESTAO); agir.remove(Tipo.NOVO_CLIENTE);
        a.tarefa = !agir.isEmpty() || s.tem(Intencao.PEDIDO) || s.tem(Intencao.PERGUNTA) || s.tem(Intencao.AGUARDA);
        if (a.tipos.contains(Tipo.ELOGIO)) a.aprendizado = "ponto forte";
        if (a.tipos.contains(Tipo.SUGESTAO)) a.aprendizado = "oportunidade de melhoria";
        if (a.tipos.contains(Tipo.RECLAMACAO)) a.aprendizado = "problema a observar";
        if (a.aprendizado.isEmpty() && s.tem(Intencao.OPINIAO)) a.aprendizado = "preferência do cliente";
        return a;
    }

    private void requisitos(String n, boolean catalogado) {
        Matcher m = QUANTIDADE.matcher(n);
        if (m.find()) { quantidade = m.group(1); requisitos.add("quantidade: " + m.group(1) + " " + m.group(2)); if (produto.isEmpty() && !m.group(2).matches("un|und|unidades?|metros?|m2|kg|quilos?|litros?|duzias?|pares?|pecas?|caixas?|kits?")) produto = m.group(2); }
        if (!catalogado) { m = PRODUTO.matcher(n); if (m.find() && (produto.isEmpty() || m.group(1).startsWith(produto))) produto = m.group(1); }
        for (Pattern p : new Pattern[]{MEDIDA, COR, MATERIAL, EXTRA}) { m = p.matcher(n); while (m.find() && requisitos.size() < 12) requisitos.add((p == MEDIDA ? "medida: " : p == COR ? "cor: " : p == MATERIAL ? "material: " : "detalhe: ") + m.group()); }
        m = TAMANHO.matcher(n); if (m.find()) requisitos.add("tamanho: " + m.group(1));
        m = LOCAL.matcher(n); boolean local = m.find(); if (local) requisitos.add("local: " + m.group());
        if (!prazo.isEmpty()) requisitos.add("prazo: " + prazo);
        if (parcial) { faltando.add("o restante da mensagem"); return; }
        boolean servico = SERVICO.matcher(n).find();
        if (produto.isEmpty()) faltando.add(servico ? "qual serviço" : "produto ou serviço");
        if (!servico && quantidade.isEmpty()) faltando.add("quantidade");
        if (requisitos.stream().noneMatch(r -> r.startsWith("medida") || r.startsWith("tamanho") || r.startsWith("cor") || r.startsWith("material") || r.startsWith("detalhe"))) faltando.add(servico ? "detalhes do serviço" : "especificação (tamanho, cor ou modelo)");
        if (prazo.isEmpty()) faltando.add("prazo desejado");
        if (!local) faltando.add(servico ? "local do serviço" : "local de entrega ou retirada");
    }

    @Override public String toString() { return tipos + (comercial ? " comercial" : "") + (pessoal ? " pessoal" : "") + (tarefa ? " tarefa" : "") + (parcial ? " parcial" : "") + " produto=" + produto + " req=" + requisitos + " falta=" + faltando; }
}
