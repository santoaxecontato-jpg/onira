package com.aiuniverse.nexus.core.acao;

import com.aiuniverse.nexus.core.Act;
import com.aiuniverse.nexus.core.Env;
import com.aiuniverse.nexus.core.Specialty;
import com.aiuniverse.nexus.core.Text;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A Central de Ações por voz: "o que preciso resolver?", "confirme a primeira", "adie a cobrança".
 *  Responde só com o que está registrado e só mexe no item certo; na dúvida, pergunta. Sem modelo. */
public final class AcoesFala implements Specialty {
    /** O que só o aplicativo sabe fazer: entregar a resposta ao agente e abrir o caminho de uma pendência. */
    public interface Porta {
        /** Verdadeiro só quando a sessão certa confirmou o recebimento. */
        boolean entregar(Central.Decisao d);
        /** Vazio quando abriu; senão, o motivo ou o caminho para a pessoa fazer. */
        String abrir(Central.Item item, String acao);
        /** "Abrir origem": o que foi aberto, numa frase; vazio quando não há caminho até lá. */
        default String origem(Central.Item item) { return ""; }
        /** Por que a resposta deste card ainda não chegaria, numa frase sem ponto; vazio quando não há impedimento. */
        default String motivo(Central.Item item) { return ""; }
    }
    private static final String[] TOOLS = {
        "acoes_ver|Central de ações|Diz o que está registrado para resolver e o que fazer primeiro|Organização|o que preciso resolver; o que está aguardando minha autorização|sobre?,empresa?|||nenhuma|nenhum|0|nunca|situações registradas|leitura|repete fala",
        "acoes_detalhar|Central de ações|Lê os detalhes de uma pendência|Organização||qual|||a pendência existir|nenhum|0|nunca|dados registrados|leitura|repete fala",
        "acoes_decidir|Central de ações|Confirma, nega, adia, resolve ou muda a prioridade de uma pendência|Organização||op,qual?,valor?|||a pendência existir|muda a pendência; uma autorização vai ao agente|2|ferramenta|o estado mudou|texto|fala"};
    private final Env env; private final Central central; private final Porta porta;
    private volatile List<String> ditos = new ArrayList<>(); private volatile String foco = ""; private volatile long quando = -1;
    public AcoesFala(Env env, Central central, Porta porta) { this.env = env; this.central = central; this.porta = porta; }
    @Override public String[] tools() { return TOOLS; }

    /* ---------------- ler ---------------- */
    private static final String FIM = "(?: (?:hoje|agora|para resolver|pra resolver|ai))?";
    private static final Pattern
        RESOLVER = p("(?:o que (?:e que )?(?:eu )?(?:preciso|tenho que|tenho pra|tenho para|falta|devo) resolver|o que (?:falta|precisa) (?:eu )?resolver|o que (?:esta )?precisando de mim|(?:(?:quais (?:sao )?|mostre |abra )?(?:as )?acoes recomendadas)|(?:quais (?:sao )?)?(?:as )?(?:minhas )?tarefas (?:mais )?importantes)" + FIM),
        URGENTES = p("(?:(?:quais (?:sao )?|tenho |tem |ha |me (?:diga|mostre) |mostre )?(?:as |minhas |alguma )?(?:tarefas?|pendencias?|coisas?) urgentes?|(?:tem|tenho|ha) (?:algo|alguma coisa) urgente|o que (?:e|esta) urgente|o que (?:eu )?tenho de urgente)" + FIM),
        PRIMEIRO = p("(?:o que (?:e que )?(?:eu )?(?:faco|devo fazer|vou fazer|resolvo|devo resolver) primeiro|por onde (?:eu )?(?:comeco|devo comecar))" + FIM),
        PRIORIDADES = p("(?:quais (?:sao )?(?:as )?(?:minhas )?prioridades|qual (?:e )?(?:a )?minha prioridade)(?: de hoje| hoje| agora)?"),
        AUTORIZAR = p("(?:(?:o que|quem|quais (?:agentes|pedidos)|(?:tem |tenho |ha )?(?:algo|alguma coisa|alguem|algum (?:agente|pedido))) (?:que )?(?:esta |estao )?(?:aguardando|esperando|precisando d[ae]|precisa d[ae]|pendente de) (?:a |o )?(?:minha |meu )?(?:autorizacao|aprovacao|confirmacao|ok)|(?:tem|tenho|ha) (?:algo|alguma coisa) (?:para|pra) (?:eu )?(?:autorizar|aprovar)|o que (?:eu )?(?:tenho|preciso) (?:que |para |pra )?(?:autorizar|aprovar)|(?:quais (?:sao )?(?:as )?)?(?:minhas )?autorizacoes pendentes)" + FIM),
        CLIENTES = p("(?:(?:tenho|tem|ha) (?:algum |alguns )?clientes? (?:me )?(?:esperando|aguardando|sem resposta)(?: (?:uma )?(?:resposta|retorno|eu responder|por mim))?|(?:quais|que|quantos) clientes? (?:estao |esta )?(?:me )?(?:esperando|aguardando|sem resposta)(?: (?:resposta|retorno))?)" + FIM),
        ORCAMENTOS = p("(?:(?:quais|quantos|que)(?: sao)?(?: os| meus)? orcamentos? (?:estao |ficaram |tenho )?(?:pendentes?|em aberto|abertos?|esperando(?: resposta)?|sem resposta)|(?:tenho|tem|ha) (?:algum )?orcamentos? (?:pendentes?|em aberto|(?:para|pra) (?:fazer|responder|enviar))|orcamentos (?:pendentes|em aberto))" + FIM),
        CONTAS = p("(?:(?:tenho|tem|ha|quais(?: sao)?|que) )?(?:as |minhas |algumas? )?(?:contas?|boletos?|cobrancas?) (?:(?:que )?(?:estao |esta )?)?(?:(?:perto|proxim[oa]s?) d[oe] vencimento|proxim[oa]s? de vencer|perto de vencer|vencendo|a vencer)" + FIM),
        BLOQUEIOS = p("(?:o que (?:e que )?(?:esta )?(?:bloque\\w+|trav\\w+|imped\\w+|segur\\w+) (?:os )?(?:meus )?projetos?|(?:tem|tenho|ha) (?:algum )?projetos? (?:parado|bloqueado|travado)s?|(?:quais )?projetos (?:estao )?(?:parados|bloqueados|travados))" + FIM),
        TUDO = p("(?:resolv\\w+|faca|faz) (?:as |todas as )?(?:tarefas|pendencias|coisas) que (?:voce |vc )?(?:puder|conseguir|der)(?: .*)?"),
        PRIORIZAR = p("(?:mud\\w+|alter\\w+|coloqu\\w+|coloc\\w+|bot\\w+|defin\\w+) a prioridade d(.{2,50}?) (?:para|pra|como) (urgente|alta|normal|baixa)"),
        RESOLVIDO = p("(?:marqu?\\w*) (.{2,50}?) como (?:resolvid|feit|concluid)[ao]|(?:ja )?resolvi (.{2,50})"),
        PREPARAR = p("(?:prepar\\w+|escrev\\w+|mont\\w+) (?:a |uma )?resposta(?: (?:d[aeo]|para(?: o| a)?|pro|pra) (.{2,40}))?"),
        VERBO = p("(?:(?:pode|quero) )?(nao (?:autoriz\\w+|aprov\\w+|confirm\\w+)|confirm(?:a|e|ar)|autoriz(?:a|e|ar|o)|aprov(?:a|e|ar|o)|neg(?:a|ue|ar|o)|recus(?:a|e|ar|o)|adi(?:a|e|ar)|deix(?:a|e|ar)|abr(?:a|e|ir)|leia|ler|le|detalh\\w+|me (?:conte|fale|conta|fala) mais(?: sobre)?)(?: (.{1,60}))?"),
        REF = p("(?:(?:a|o|as|os|aquel[ea]|ess[ea]|est[ea]) )?(?:(?:(primeir[ao]|segund[ao]|terceir[ao]|quart[ao]|quint[ao]|ultim[ao]|numero \\d|\\d)(?: (solicitacao|tarefa|pendencia|autorizacao|opcao|cobranca|orcamento|reclamacao))?)|(?:(detalhes|solicitacao|tarefa|pendencia|autorizacao|cobranca|conta|boleto|orcamento|reclamacao|pedido|reuniao|compromisso|aviso|cliente)(?: (?:d[aeo]|para o|para a) (.{2,30}))?)|(essa|esse|esta|este|isso|ela|ele))");
    private static Pattern p(String r) { return Pattern.compile("^(?:" + r + ")$"); }
    private boolean recente() { return quando >= 0 && env.clock() - quando < 300_000; }

    @Override public Act read(String said, boolean whole) {
        if (!whole || said == null) return null; String k = Text.key(said).replaceFirst("^(?:fom|fon|ofom|oni|onira) ", ""); if (k.length() < 2 || k.length() > 120) return null;
        String empresa = ""; // a lista só é montada quando a frase casa com algo daqui: isto roda a cada pedido
        for (Central.Item i : central.todos()) { String e = Text.key(i.e.empresa); if (!e.isEmpty() && k.matches(".*\\b(?:d[aeo]|n[ao]|em) (?:empresa )?" + Pattern.quote(e) + "$")) { empresa = i.e.empresa; k = k.replaceFirst(" (?:d[aeo]|n[ao]|em) (?:empresa )?" + Pattern.quote(e) + "$", ""); break; } }
        String sobre = RESOLVER.matcher(k).matches() ? "" : URGENTES.matcher(k).matches() ? "urgentes" : PRIMEIRO.matcher(k).matches() ? "primeiro" : AUTORIZAR.matcher(k).matches() ? "autorizacao" : CLIENTES.matcher(k).matches() ? "clientes"
            : ORCAMENTOS.matcher(k).matches() ? "orcamentos" : BLOQUEIOS.matcher(k).matches() ? "bloqueios" : null;
        // Frases que outras áreas também respondem: só são daqui quando há algo registrado sobre elas.
        if (sobre == null && PRIORIDADES.matcher(k).matches() && !central.cards().isEmpty()) sobre = "primeiro";
        if (sobre == null && CONTAS.matcher(k).matches() && !filtrar(central.cards(), "contas", empresa).isEmpty()) sobre = "contas";
        if (sobre != null) { Act a = new Act("acoes_ver"); if (!sobre.isEmpty()) a.args.put("sobre", sobre); if (!empresa.isEmpty()) a.args.put("empresa", empresa); return a; }
        if (TUDO.matcher(k).matches()) return new Act("acoes_decidir", "op", "tudo");
        Matcher m;
        if ((m = PRIORIZAR.matcher(k)).matches()) { String q = m.group(1).replaceFirst("^(?:a|o|e|aquel)\\b ?", "").replaceFirst("^(?:ess|est)", "ess"); return alvo("prioridade", q, m.group(2)); }
        if ((m = RESOLVIDO.matcher(k)).matches()) return alvo("resolver", m.group(1) != null ? m.group(1) : m.group(2), null);
        if ((m = PREPARAR.matcher(k)).matches()) return alvo("preparar", m.group(1) == null ? "essa" : m.group(1).equals("cliente") ? "cliente" : "cliente de " + m.group(1), null);
        if (!(m = VERBO.matcher(k)).matches()) return null;
        String v = m.group(1), resto = m.group(2) == null ? "" : m.group(2), quanto = "";
        Matcher t = Pattern.compile(" ?(?:(?:para|pra|ate) )?(depois|amanha|mais tarde|semana que vem)$").matcher(resto); if (t.find()) { quanto = t.group(1); resto = resto.substring(0, t.start()); }
        String op = v.startsWith("nao ") || v.matches("(?:neg|recus)\\w*") ? "negar" : v.matches("(?:confirm|autoriz|aprov)\\w*") ? "confirmar" : v.startsWith("adi") ? "adiar" : v.startsWith("deix") ? "adiar" : "detalhar";
        if (v.startsWith("deix") && quanto.isEmpty()) return null; if (!op.equals("adiar") && !quanto.isEmpty()) return null;
        if (resto.isEmpty()) return recente() && !foco.isEmpty() && !op.equals("detalhar") ? alvo(op, "essa", quanto) : null;
        return alvo(op, resto, quanto);
    }
    /** A ferramenta, só quando a referência aponta para algo daqui; senão a frase segue para quem a entende. */
    private Act alvo(String op, String ref, String valor) {
        Matcher m = REF.matcher(ref); if (!m.matches()) return null; List<Central.Item> cards = central.cards();
        boolean ordem = m.group(1) != null, pronome = m.group(5) != null; String nome = m.group(3);
        if (ordem || pronome) { if (!recente() && !(ordem && m.group(2) != null && !cards.isEmpty())) return null; }
        else if (nome.equals("detalhes")) { if (!recente()) return null; }
        else if (!recente() && (nome.matches("tarefa|pendencia|pedido|conta|aviso") || achar(ref, cards).isEmpty())) return null;
        else if (achar(ref, cards).isEmpty()) return null;
        Act a = op.equals("detalhar") ? new Act("acoes_detalhar", "qual", ref) : new Act("acoes_decidir", "op", op, "qual", ref);
        if (valor != null && !valor.isEmpty() && !op.equals("detalhar")) a.args.put("valor", valor); return a;
    }

    /** As pendências que a referência pode querer dizer. Mais de uma: é preciso perguntar. */
    private List<Central.Item> achar(String ref, List<Central.Item> cards) {
        List<Central.Item> l = new ArrayList<>(); if (ref.startsWith("#")) { Central.Item i = central.item(ref.substring(1)); if (i != null) l.add(i); return l; }
        Matcher m = REF.matcher(Text.key(ref)); if (!m.matches()) return l;
        List<Central.Item> falados = new ArrayList<>(); if (recente()) for (String id : ditos) { Central.Item i = central.item(id); if (i != null) falados.add(i); }
        Central.Item atual = recente() ? central.item(foco) : null;
        if (m.group(1) != null) {
            if (falados.isEmpty()) return new ArrayList<>(cards);
            String o = m.group(1); int n = o.matches("(?:numero )?\\d") ? o.charAt(o.length() - 1) - '1' : o.startsWith("prim") ? 0 : o.startsWith("seg") ? 1 : o.startsWith("terc") ? 2 : o.startsWith("quar") ? 3 : o.startsWith("quin") ? 4 : falados.size() - 1;
            if (n >= 0 && n < falados.size()) l.add(falados.get(n)); return l;
        }
        String nome = m.group(3), de = m.group(4);
        if (m.group(5) != null || "detalhes".equals(nome) && de == null) { if (atual != null) l.add(atual); else l.addAll(falados); return l; }
        for (Central.Item i : cards) if (doTipo(i, nome) && (de == null || Text.key(i.e.remetente + " " + i.e.projeto + " " + i.e.empresa).contains(de.replaceFirst("^(?:cliente de |cliente |projeto )", "")) || de.equals("cliente"))) l.add(i);
        if (atual != null && de == null && l.contains(atual)) { l.clear(); l.add(atual); return l; }
        if (l.size() > 1) { List<Central.Item> f = new ArrayList<>(l); f.retainAll(falados); if (f.size() == 1) return f; }
        return l;
    }
    private static boolean doTipo(Central.Item i, String nome) {
        if (nome == null) return true;
        switch (nome) {
            case "autorizacao": case "solicitacao": return i.tema.equals(Central.AUTORIZACAO); case "cobranca": case "conta": case "boleto": return i.tema.equals(Central.FINANCEIRO); case "orcamento": return i.tema.equals(Central.ORCAMENTO);
            case "reclamacao": return i.tema.equals(Central.RECLAMACAO); case "reuniao": case "compromisso": return i.tema.equals(Central.COMPROMISSO); case "cliente": return doCliente(i); default: return true;
        }
    }
    private static boolean doCliente(Central.Item i) { return i.tema.equals(Central.RECLAMACAO) || i.tema.equals(Central.ATENDIMENTO) || i.tema.equals(Central.ORCAMENTO); }

    /* ---------------- responder ---------------- */
    @Override public String run(Act a) throws Exception {
        if (a.tool.equals("acoes_ver")) return ver(a.arg("sobre"), a.arg("empresa"));
        String op = a.tool.equals("acoes_detalhar") ? "detalhar" : Text.key(a.arg("op")), ref = a.arg("qual");
        if (op.equals("tudo")) return "Não executo nada em lote: cada pendência que sobrou precisa de uma decisão sua ou de outra pessoa. " + ver("", "");
        List<Central.Item> l = achar(ref.isEmpty() ? "essa" : ref, central.cards());
        if (l.isEmpty()) return "SEM_DADOS: Não achei essa pendência. " + (ditos.isEmpty() ? "Pergunte o que há para resolver." : "Diga o número dela na lista.");
        if (l.size() > 1) return qual(l);
        Central.Item i = l.get(0); foco = i.e.id; quando = env.clock();
        if (op.equals("detalhar")) return detalhes(i);
        if (!i.aberto()) return "SEM_DADOS: Essa pendência já está " + Central.nome(i.e.estado) + "; não fiz nada.";
        switch (op) {
            case "confirmar": case "negar": return decidir(i, op.equals("confirmar"));
            case "preparar": if (!doCliente(i)) return "SEM_DADOS: Essa pendência não é de cliente."; return "Rascunho para " + i.e.remetente + ": \"" + Central.rascunho(i) + "\" Não enviei nada.";
            case "adiar": { LocalDateTime now = env.now(); String v = a.arg("valor"); LocalDateTime ate = v.equals("mais tarde") ? now.plusHours(3) : now.toLocalDate().plusDays(v.equals("semana que vem") ? 7 : 1).atTime(9, 0);
                return central.adiar(i.e.id, ate) ? "Adiei " + curto(i) + " até " + Central.dia(ate.toString()) + "." : "SEM_DADOS: Não consegui adiar."; }
            case "resolver": return central.resolver(i.e.id) ? "Marquei como resolvido: " + curto(i) + "." : "SEM_DADOS: Não consegui marcar.";
            case "prioridade": { String v = a.arg("valor"); int n = v.equals("urgente") ? 90 : v.equals("alta") ? 70 : v.equals("baixa") ? 15 : v.equals("normal") ? 40 : -1;
                return n >= 0 && central.alterarPrioridade(i.e.id, n) ? "Prioridade " + v + " para " + curto(i) + ". Vou levar isso em conta nas próximas." : "SEM_DADOS: Diga urgente, alta, normal ou baixa."; }
            default: return "SEM_DADOS: Posso confirmar, negar, adiar, resolver ou mudar a prioridade.";
        }
    }
    private String decidir(Central.Item i, boolean sim) throws InterruptedException {
        boolean autoriza = i.tema.equals(Central.AUTORIZACAO);
        if (autoriza && sim && i.decisao.isEmpty() && (Recado.sensivel(i.escopo) || i.e.alertas.stream().anyMatch(x -> x.startsWith("o escopo envolve")))) return "SEM_DADOS: Esse pedido envolve dinheiro, exclusão, envio, contrato ou publicação: confira e autorize tocando no card. Não respondi nada.";
        // The effect of an agent's or the PC's button does not say what is being asked: the scope is said before the yes.
        if (autoriza && i.decisao.isEmpty() && !(sim && (Seguranca.suspeito(i.e.alertas) || !i.e.remetenteConferido)) && !env.confirm(central.efeito(i.e.id, sim) + (i.pedido == null || i.escopo.isEmpty() ? "" : " O pedido é: " + i.escopo.replaceAll("[.\\s]+$", "") + ".") + " Confirmo?")) return "SEM_DADOS: Não respondi nada; continua aguardando você.";
        Central.Decisao d = sim ? central.confirmar(i.e.id) : central.negar(i.e.id);
        if (!d.aceita) return "SEM_DADOS: " + d.motivo;
        if (autoriza) {
            boolean chegou = porta != null && porta.entregar(d) && central.entregue(i.e.id, d.sessao, "o agente confirmou o recebimento");
            String porque = chegou || porta == null ? "" : porta.motivo(i);
            return (sim ? "Autorizado, só no escopo pedido. " : "Negado. ") + (chegou ? i.e.remetente + " confirmou o recebimento." : porque.isEmpty() ? "A resposta ainda está pendente de entrega." : "Pendente de entrega: " + porque + ".");
        }
        if (!sim) return "Dispensei " + curto(i) + ". Não enviei nada.";
        if (d.acao.equals("preparar_resposta")) return "Rascunho: \"" + d.texto + "\" Não enviei nada.";
        String no = porta == null ? "Ainda não sei abrir isso daqui." : porta.abrir(i, d.acao);
        String depois = d.acao.equals("abrir_cobranca") ? " Abrir não é pagar: continua pendente." : d.acao.equals("preparar_orcamento") ? " Nada foi enviado." : " Continua pendente até haver prova de que terminou.";
        return (no.isEmpty() ? "Abri o caminho para " + curto(i) + "." : no) + depois;
    }

    private static List<Central.Item> filtrar(List<Central.Item> cards, String sobre, String empresa) {
        List<Central.Item> l = new ArrayList<>(); for (Central.Item i : cards) {
            if (!empresa.isEmpty() && !Text.key(empresa).equals(Text.key(i.e.empresa))) continue;
            boolean entra;
            switch (sobre) {
                case "urgentes": entra = i.comPessoa() && i.e.prioridade >= Prioridade.URGENTE; break; case "autorizacao": entra = i.tema.equals(Central.AUTORIZACAO) && i.comPessoa(); break;
                case "clientes": entra = doCliente(i) && i.comPessoa(); break; case "orcamentos": entra = i.tema.equals(Central.ORCAMENTO); break; case "contas": entra = i.tema.equals(Central.FINANCEIRO); break;
                case "bloqueios": entra = i.tema.equals(Central.AUTORIZACAO) && i.comPessoa() || !i.e.projeto.isEmpty() && (i.e.estado == Evento.Estado.FALHOU || i.e.tipos.contains(Evento.Tipo.AGUARDANDO_OUTRO)); break;
                default: entra = i.comPessoa();
            }
            if (entra) l.add(i);
        }
        return l;
    }
    private String ver(String sobre, String empresa) {
        List<Central.Item> cards = central.cards(), l = filtrar(cards, sobre, empresa); String onde = empresa.isEmpty() ? "" : " na " + empresa;
        if (l.isEmpty()) {
            ditos = new ArrayList<>(); foco = "";
            String que = sobre.equals("urgentes") ? "Nada urgente registrado" : sobre.equals("autorizacao") ? "Nenhuma autorização esperando por você" : sobre.equals("clientes") ? "Nenhum cliente esperando, pelo que está registrado" : sobre.equals("orcamentos") ? "Nenhum orçamento pendente registrado" : sobre.equals("contas") ? "Nenhuma cobrança registrada na Central" : sobre.equals("bloqueios") ? "Nenhum bloqueio de projeto registrado" : "Nenhuma pendência registrada na Central de Ações";
            int resto = filtrar(cards, "", empresa).size(); return que + onde + "." + (resto > 0 && !sobre.isEmpty() ? " Há " + resto + (resto == 1 ? " outra pendência." : " outras pendências.") : "");
        }
        Central.Item p = Central.primeiro(l); StringBuilder b = new StringBuilder(); List<String> ids = new ArrayList<>(); int n = Math.min(sobre.equals("primeiro") ? 3 : 5, l.size());
        List<Central.Item> falar = new ArrayList<>(l.subList(0, n)); if (!falar.remove(p)) falar.remove(falar.size() - 1); falar.add(0, p); // "a primeira" é sempre a recomendada
        b.append(l.size() == 1 ? "Há uma pendência" : "Há " + l.size() + " pendências").append(onde).append(". ");
        for (Central.Item i : falar) { ids.add(i.e.id); b.append(falar.size() == 1 ? "" : ids.size() + ": ").append(situacao(i)).append(". "); }
        if (l.size() > n) b.append("E mais ").append(l.size() - n).append(" na tela. ");
        ditos = ids; foco = p.e.id; quando = env.clock();
        if (l.size() > 1) b.append("Recomendo começar pela primeira, porque ").append(central.porque(p)).append('.');
        return b.toString().trim();
    }
    private static String trecho(String s) { s = s.replaceAll("[\"]", "").replaceAll("[.!?…]+$", ""); return s.length() > 90 ? s.substring(0, 90).replaceAll("\\s+\\S*$", "") + "…" : s; }
    private static String quem(Central.Item i) { return i.e.remetente.isEmpty() ? "alguém" : i.e.remetente; }
    private static String situacao(Central.Item i) {
        Evento e = i.e; String emp = e.empresa.isEmpty() ? "" : " (" + e.empresa + ")", prazo = e.prazo.isEmpty() ? "" : ", prazo " + Central.dia(e.prazo);
        if (Seguranca.suspeito(e.alertas)) return "aviso suspeito de " + quem(i) + ": não clique nem responda" + emp;
        switch (i.tema) {
            case Central.AUTORIZACAO: return quem(i) + " aguarda sua autorização" + (e.projeto.isEmpty() ? "" : " no projeto " + e.projeto) + emp;
            case Central.RECLAMACAO: return quem(i) + (Central.reservado(i) ? " fez uma reclamação" : " reclamou: \"" + trecho(e.resumo) + "\"") + emp;
            case Central.ORCAMENTO: return (i.etapa.equals("enviado") ? "orçamento de " + quem(i) + " enviado, aguardando resposta" : i.etapa.equals("aprovado") ? quem(i) + " aprovou o orçamento; falta registrar o pedido" : quem(i) + " pediu orçamento") + emp;
            case Central.FINANCEIRO: return "cobrança de " + quem(i) + (e.prazo.isEmpty() ? "" : ", vence em " + Central.dia(e.prazo)) + emp;
            case Central.ATENDIMENTO: return quem(i) + " espera resposta" + emp;
            default: return Central.reservado(i) ? curto(i) + prazo : (e.remetente.isEmpty() ? "" : e.remetente + ": ") + trecho(e.resumo) + prazo + emp;
        }
    }
    private static String curto(Central.Item i) { String s = Central.titulo(i); return Character.toLowerCase(s.charAt(0)) + s.substring(1); }
    private String qual(List<Central.Item> l) {
        StringBuilder b = new StringBuilder("SEM_DADOS: Qual delas?"); List<String> ids = new ArrayList<>(); for (Central.Item i : l.subList(0, Math.min(4, l.size()))) { ids.add(i.e.id); b.append(' ').append(ids.size()).append(": ").append(situacao(i)).append('.'); }
        ditos = ids; foco = ""; quando = env.clock(); return b.append(" Ainda não mudei nada.").toString();
    }
    private String detalhes(Central.Item i) {
        StringBuilder b = new StringBuilder(Central.titulo(i)).append(". ");
        if (Seguranca.suspeito(i.e.alertas)) b.append("Alerta: ").append(String.join("; ", i.e.alertas)).append(". ").append(i.e.sugestao);
        else {
            b.append(Central.reservado(i) ? "O texto do aviso você vê no aplicativo de origem" : i.e.resumo).append(!Central.reservado(i) && i.e.resumo.matches(".*[.!?…]$") ? " " : ". ").append("Prioridade ").append(Prioridade.palavra(i.e.prioridade)).append(", ").append(Central.nome(i.e.estado)).append(". ");
            if (!i.e.prazo.isEmpty()) b.append("Prazo ").append(Central.dia(i.e.prazo)).append(". ");
            if (i.tema.equals(Central.AUTORIZACAO)) b.append("Se autorizar: ").append(central.efeito(i.e.id, true)).append(". Se negar: ").append(central.efeito(i.e.id, false)); else b.append("Sugestão: ").append(i.e.sugestao);
            if (!i.e.alertas.isEmpty()) b.append(" Atenção: ").append(String.join("; ", i.e.alertas)).append('.');
            if (!i.notas.isEmpty()) b.append(" Sua anotação: ").append(i.notas.get(i.notas.size() - 1)).append('.');
        }
        return b.toString().trim();
    }

    /* Nada aqui é aprendido com um modelo. */
    @Override public boolean owns(Map<String,Object> g) { return false; } @Override public boolean solved(Map<String,Object> g) { return false; } @Override public String lesson(Map<String,Object> g) { return ""; } @Override public String study(Map<String,Object> g, String a) { return ""; }
}
