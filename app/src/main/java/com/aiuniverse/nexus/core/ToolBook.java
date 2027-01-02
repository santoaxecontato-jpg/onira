package com.aiuniverse.nexus.core;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** The contract of every tool NEXUS has. Nothing runs through the core unless it is written here. */
public final class ToolBook {
    /** risk: 0 only reads · 1 changes something easy to undo · 2 changes data or leaves the tablet · 3 can lose data, money or reach other people. */
    public static final class Tool {
        public final String id, area, about, goal, says, pre, effect, how, success, verify, undo; public final Set<String> params = new LinkedHashSet<>(), required = new LinkedHashSet<>(), needs = new LinkedHashSet<>(), depends = new LinkedHashSet<>();
        public final int risk; /** nunca · ferramenta (the tool itself asks) · nucleo (the core asks). */ public final String confirm;
        /** Same call twice leaves the same state, so one retry is safe. */ public final boolean repeatable; public final boolean cancel, screen, parallel, network, speaks;
        Tool(String line) {
            String[] f = line.split("\\s*\\|\\s*", -1); if (f.length != 15) throw new IllegalStateException("Contrato incompleto: " + line);
            id = f[0].trim(); area = f[1]; about = f[2]; goal = f[3]; says = f[4];
            for (String p : f[5].split(",")) if (!p.trim().isEmpty()) { String n = p.trim(); boolean opt = n.endsWith("?"); if (opt) n = n.substring(0, n.length() - 1); params.add(n); if (!opt) required.add(n); }
            for (String p : f[6].split(",")) if (!p.trim().isEmpty()) needs.add(p.trim());
            for (String p : f[7].split(",")) if (!p.trim().isEmpty()) depends.add(p.trim());
            pre = f[8]; effect = f[9]; risk = Integer.parseInt(f[10]); confirm = f[11]; success = f[12]; verify = f[13]; String x = " " + f[14] + " ";
            repeatable = x.contains(" repete "); cancel = !x.contains(" sem-cancelar "); screen = x.contains(" tela "); parallel = x.contains(" paralelo "); network = depends.contains("internet"); speaks = x.contains(" fala ");
            undo = x.contains(" desfaz ") ? "volta ao valor anterior" : ""; how = depends.isEmpty() ? "nativo" : "nativo, com " + String.join(" e ", depends);
        }
    }
    private static final Map<String,Tool> ALL = new LinkedHashMap<>();
    //  id | área | descrição | finalidade | exemplos | parâmetros (? = opcional) | permissões | depende de | pré-condição | efeito | risco | confirmação | sucesso | validação | marcas
    private static final String[] LINES = {
        "brilho|Tablet|Ajusta o brilho da tela|Conforto e bateria|abaixe o brilho; brilho em 40%|nivel|brilho||permissão de alterar ajustes|muda o brilho do sistema|1|nunca|o brilho lido depois é o pedido|brilho|repete desfaz",
        "volume|Tablet|Ajusta o volume da mídia|Som|aumente o som; volume 30|nivel|||nenhuma|muda o volume da mídia|1|nunca|o volume lido depois é o pedido|volume|repete desfaz",
        "midia|Tablet|Pausa, toca e troca a música ou o vídeo|Som|pause a música; próxima|acao|||algum app tocando|envia a tecla de mídia|1|nunca|a tecla foi enviada|envio|",
        "bateria|Tablet|Diz a carga da bateria|Informação|quanto tem de bateria||||nenhuma|nenhum|0|nunca|valor lido do Android|leitura|repete paralelo fala",
        "rede|Tablet|Diz se há internet e por onde|Informação|estou na internet||||nenhuma|nenhum|0|nunca|valor lido do Android|leitura|repete paralelo fala",
        "armazenamento|Tablet|Diz o espaço livre|Informação|quanto espaço livre tem||||nenhuma|nenhum|0|nunca|valor lido do Android|leitura|repete paralelo fala",
        "dispositivo|Tablet|Modelo, Android, brilho, volume e bateria|Informação|informações do tablet||||nenhuma|nenhum|0|nunca|valores lidos do Android|leitura|repete paralelo fala",
        "hora|Tablet|Diz a hora e o dia|Informação|que horas são||||nenhuma|nenhum|0|nunca|relógio do tablet|leitura|repete paralelo fala",
        "abrir_config|Tablet|Abre uma tela das configurações do Android|Administração|abra as configurações de wifi|tela|||nenhuma|troca a tela|1|nunca|a tela abriu|envio|repete tela",
        "tecla|Tablet|Voltar, início, recentes e notificações|Navegação|voltar|nome|||controle de tela para agir em outro aplicativo|troca a tela|1|nunca|o Android aceitou a tecla|envio|tela",
        "abrir_app|Aplicativos|Abre um aplicativo instalado|Navegação|abra o YouTube|nome|||aplicativo instalado|troca a tela|1|nunca|o aplicativo está na frente|app|repete tela",
        "fechar_app|Aplicativos|Sai de um aplicativo e volta para a OFOM|Navegação|feche o YouTube|nome?|||nenhuma|troca a tela e pausa o que ele tocava|1|nunca|a OFOM está na frente|texto|repete tela",
        "listar_apps|Aplicativos|Lista os aplicativos instalados|Informação|quais aplicativos tenho||||nenhuma|nenhum|0|nunca|lista lida do Android|leitura|repete paralelo fala",
        "instalar_app|Aplicativos|Procura, instala pela Play Store e estuda um aplicativo|Instalação|instale o Waze|nome||internet|Play Store e o seu sim|instala o aplicativo; nunca compra|2|ferramenta|o aplicativo aparece no tablet|texto|tela",
        "desinstalar_app|Aplicativos|Pede ao Android para excluir um aplicativo|Limpeza|desinstale o TikTok|nome|||aplicativo instalado e que não seja banco ou senha|apaga o aplicativo e os dados dele|3|ferramenta|o aplicativo não está mais na lista|sem_app|tela",
        "abrir_link|Aplicativos|Abre um endereço https|Navegação|pesquise samba no YouTube|url||internet|endereço https|troca a tela|1|nunca|o endereço abriu|envio|repete tela",
        "painel|NEXUS|Abre um painel do NEXUS|Navegação|abra a agenda|nome|||nenhuma|troca a página do NEXUS|1|nunca|o painel abriu|envio|repete tela",
        "ler_painel|NEXUS|Lê vendas, recados e ações agendadas|Informação|leia os recados||||painel já sincronizado|nenhum|0|nunca|texto do painel|leitura|repete fala",
        "diario_tablet|NEXUS|Explica por que a tela apagou, o app fechou ou o tablet reiniciou|Informação|por que a tela apagou||||diário guardado no tablet|nenhum|0|nunca|explicação com a certeza de cada causa|leitura|repete fala",
        "relatorio_dia|NEXUS|Lê em voz alta os e-mails e os avisos dos agentes|Informação|relatório do dia||||painel já sincronizado|nenhum|0|nunca|texto do relatório|leitura|repete fala",
        "vitrine|NEXUS|Lê em voz alta as notícias do dia e as sugestões de vídeo|Informação|leia as notícias do dia|tipo?|||feeds públicos|nenhum|0|nunca|texto das notícias|leitura|fala",
        "dicas|NEXUS|Diz em voz alta o estágio de cada empresa e dicas para vender mais e melhorar processos|Informação|dicas de melhorias|sobre?|||análise já sincronizada|nenhum|0|nunca|texto das dicas|leitura|fala",
        "projetos|NEXUS|Projetos ativos, pendências e prioridades|Projetos|quais projetos estão ativos|ver|||dados enviados pela tela do NEXUS|nenhum|0|nunca|dados reais das tarefas|leitura|repete fala",
        "capacidades|NEXUS|Explica o que o NEXUS sabe fazer e como ele está|Autoconhecimento|o que você consegue fazer|pergunta|||nenhuma|nenhum|0|nunca|estado real|leitura|repete fala",
        "lembrar|NEXUS|Guarda um texto na memória|Memória|anote que preciso de velas|texto,titulo?|||nenhuma|cria uma memória|1|ferramenta|a memória foi enviada à tela|envio|",
        "tarefa_criar|NEXUS|Cria uma tarefa|Projetos|crie a tarefa revisar catálogo|titulo|||nenhuma|cria uma tarefa|1|nunca|a tarefa foi enviada à tela|envio|",
        "agendar|NEXUS|Faz um pedido sozinho na hora marcada|Automação|todo dia às 7h leia os recados|texto,hora,repetir,data?|||nenhuma|cria uma ação agendada|2|ferramenta|a ação foi salva|texto|",
        "conta|NEXUS|Faz contas, porcentagens e dias entre datas|Informação|quanto é 15% de 230; quantos dias faltam para 10 de março|pedido|||nenhuma|nenhum|0|nunca|conta exata, feita no tablet|leitura|repete paralelo fala",
        "conversa|NEXUS|Conversa simples, datas, medidas e sorteios|Informação|que dia é amanhã; 10 milhas em km; cara ou coroa|pedido|||nenhuma|nenhum|0|nunca|resposta feita no tablet|leitura|repete paralelo fala",
        "agenda_listar|Agenda|Lê os compromissos|Agenda|o que tenho amanhã|de,ate?|agenda||agenda liberada|nenhum|0|nunca|lista lida da agenda|leitura|repete fala",
        "compromisso|Agenda|Cria um compromisso, com lembrete se pedir|Agenda|marque dentista sexta às 15h|titulo,data,hora?,duracao_min?,local?,lembrete?|agenda||agenda liberada|grava na agenda|2|nucleo|o compromisso aparece na agenda|evento|",
        "agenda_criar|Agenda|Cria um compromisso (ferramenta antiga)|Agenda||titulo,data,hora?,duracao_min?,local?|agenda||agenda liberada|grava na agenda|2|ferramenta|o compromisso aparece na agenda|evento|",
        "alarme|Agenda|Cria um alarme no relógio|Agenda|me acorde às 6:30|hora,rotulo?|||app de relógio|cria um alarme|1|nunca|o relógio recebeu o pedido|envio|",
        "temporizador|Agenda|Inicia um timer|Agenda|timer de 10 minutos|minutos,rotulo?|||app de relógio|inicia um timer|1|nunca|o relógio recebeu o pedido|envio|",
        "clima|Internet|Previsão do tempo|Informação|clima em Salvador|cidade||internet|nenhuma|nenhum|0|nunca|dados do Open-Meteo|leitura|repete paralelo fala",
        "pesquisar_web|Internet|Pesquisa na internet|Informação||consulta||internet|nenhuma|envia a consulta para fora|1|ferramenta|resultados recebidos|leitura|repete",
        "ler_pagina|Internet|Lê o texto de uma página|Informação||url||internet|nenhuma|acessa o endereço|1|ferramenta|texto recebido|leitura|repete",
        "ler_tela|Tela|Lê os elementos do app aberto|Operar apps|||controle_tela||app que não seja banco ou senha|nenhum|0|nunca|elementos lidos|leitura|repete",
        "tocar|Tela|Toca em um elemento da tela|Operar apps||id,segurar?|controle_tela||tela lida antes|depende do botão|2|ferramenta|o Android aceitou o toque|texto|",
        "digitar|Tela|Digita em um campo|Operar apps||id,texto,enter?|controle_tela||tela lida antes|preenche ou envia|2|ferramenta|o campo aceitou|texto|",
        "rolar|Tela|Rola a tela|Operar apps||direcao?|controle_tela||nenhuma|move a tela|0|nunca|a tela rolou|texto|",
        "esperar|Tela|Espera alguns segundos|Operar apps||segundos|||nenhuma|nenhum|0|nunca|tempo passou|leitura|repete",
        "listar_arquivos|Arquivos|Lista uma pasta|Arquivos||pasta?|arquivos||nenhuma|nenhum|0|nunca|lista lida|leitura|repete",
        "buscar_arquivos|Arquivos|Procura arquivos pelo nome|Arquivos||nome|arquivos||nenhuma|nenhum|0|nunca|lista lida|leitura|repete",
        "ler_arquivo|Arquivos|Lê um arquivo de texto ou do Office|Arquivos||caminho|arquivos||nenhuma|nenhum|0|nunca|texto lido|leitura|repete",
        "escrever_arquivo|Arquivos|Cria um arquivo de texto|Arquivos||caminho,texto|arquivos||nenhuma|cria ou substitui (o antigo vai para a lixeira)|2|ferramenta|arquivo salvo|texto|",
        "mover_arquivo|Arquivos|Move ou renomeia|Arquivos||de,para|arquivos||nenhuma|muda o lugar do arquivo|2|ferramenta|arquivo no novo lugar|texto|",
        "copiar_arquivo|Arquivos|Copia um arquivo sem substituir outro|Arquivos||de,para|arquivos||nenhuma|cria uma cópia|2|ferramenta|cópia do mesmo tamanho|texto|",
        "arquivos_grandes|Arquivos|Mostra os maiores arquivos|Arquivos|quais são os maiores arquivos||arquivos||nenhuma|nenhum|0|nunca|tamanhos lidos|leitura|repete fala",
        "arquivos_repetidos|Arquivos|Encontra cópias iguais|Arquivos|tenho arquivos repetidos||arquivos||nenhuma|nenhum|0|nunca|conteúdo comparado|leitura|repete fala",
        "excluir_arquivo|Arquivos|Manda para a lixeira do NEXUS|Arquivos||caminho|arquivos||nenhuma|tira o arquivo do lugar|3|ferramenta|arquivo na lixeira|texto|",
        "abrir_arquivo|Arquivos|Abre um arquivo no app certo|Arquivos||caminho|arquivos||nenhuma|troca a tela|1|nunca|o arquivo abriu|texto|repete tela",
        "reproduzir_video|Arquivos|Toca um vídeo do tablet ou de um link, dentro da OFOM|Arquivos|reproduza o último vídeo; que vídeos eu tenho|nome?,onde?,ultimo?,url?,listar?,acao?|arquivos||nenhuma|abre o reprodutor|1|nunca|o reprodutor abriu|texto|repete tela",
        "claude_missao|Claude|Manda um trabalho ao Claude no computador|Projetos|no Claude, continue o projeto Site|texto,projeto?,modelo?,continuar?|computador|computador,assinatura Claude|PC ligado com a ponte aberta|usa o limite do plano|2|ferramenta|a missão foi criada|texto|fala",
        "claude_app|Claude|Pergunta ao Claude no app do tablet|Projetos|pergunte ao Claude…|pergunta,continuar?|controle_tela|internet,assinatura Claude|app do Claude com login|envia a pergunta|2|ferramenta|a resposta apareceu|texto|fala",
        "claude_status|Claude|Diz como estão as missões|Projetos|como estão as missões||computador|computador|ponte pareada|nenhum|0|nunca|estado lido do computador|leitura|repete fala",
        "conselho|Claude|Várias inteligências respondem e o NEXUS compara|Decisões|pergunte ao conselho…|pergunta||internet,mais de uma IA ligada|IAs conectadas|envia a pergunta a várias IAs|1|nunca|a comparação chegou|texto|fala",
        "corrigir_palavra|NEXUS|Aprende a grafia de um nome ouvido errado|Voz|quando eu disser bling, escreva Bling|certo,errado?|||nenhuma|muda o vocabulário da voz|1|nunca|a palavra foi guardada|texto|repete",
        "criar_imagem|Criação|Cria uma imagem|Criação||descricao,formato?|arquivos|internet,NVIDIA (teste)|chave da NVIDIA|envia a descrição|2|ferramenta|imagem salva|texto|",
        "criar_video|Criação|Cria um vídeo curto|Criação||descricao,imagem?,segundos?,formato?|arquivos|internet,NVIDIA (teste) ou Cloudflare|chave da NVIDIA ou da Cloudflare|envia a descrição|2|ferramenta|vídeo salvo|texto|",
        "analisar_arquivo|Criação|Analisa foto, PDF, áudio ou vídeo|Criação||caminho,pergunta|arquivos|internet,Gemini|chave do Gemini|envia o arquivo ao Google|2|ferramenta|análise recebida|texto|",
        "analisar_youtube|Criação|Resume um vídeo do YouTube|Criação||url,pergunta||internet,Gemini|chave do Gemini|envia o endereço ao Google|1|nunca|análise recebida|texto|"
    };
    static { for (String l : LINES) { Tool t = new Tool(l); ALL.put(t.id, t); } }
    private ToolBook() {}
    /** Contracts of a specialty. The same id twice is an error, so nobody can replace an existing tool. */
    static synchronized void add(String[] lines) { for (String l : lines) { Tool t = new Tool(l), old = ALL.get(t.id); if (old != null && !old.about.equals(t.about)) throw new IllegalStateException("Ferramenta repetida: " + t.id); ALL.put(t.id, t); } }
    public static Tool get(String id) { return ALL.get(id); }
    public static Collection<Tool> all() { return ALL.values(); }

    /** Why this call may not run, or "" when it is well formed. Used for every step, above all the ones a model suggested. */
    public static String check(Act a) {
        Tool t = get(a.tool); if (t == null) return "A ferramenta \"" + a.tool + "\" não existe.";
        for (String k : a.args.keySet()) if (!t.params.contains(k)) return "A ferramenta " + a.tool + " não aceita \"" + k + "\".";
        for (String k : t.required) if (a.arg(k).trim().isEmpty()) return "Faltou informar \"" + k + "\" para " + a.tool + ".";
        String n = a.arg("nivel");
        if (a.tool.equals("brilho") && !n.matches("[+-]\\d{0,3}|\\d{1,3}|auto|manual") || a.tool.equals("volume") && !n.matches("[+-]\\d{0,3}|\\d{1,3}")) return "Nível inválido: " + n + ".";
        if (n.matches("\\d+") && Integer.parseInt(n) > 100) return "O nível vai de 0 a 100, e o pedido foi " + n + ".";
        if (!a.arg("hora").isEmpty() && !a.arg("hora").matches("([01]?\\d|2[0-3]):[0-5]\\d")) return "Horário inválido: " + a.arg("hora") + ".";
        if (a.tool.equals("abrir_link") && !a.arg("url").startsWith("https://")) return "Só abro endereços https.";
        for (Map.Entry<String,String> e : a.args.entrySet()) if (e.getValue().length() > 8000) return "Texto longo demais em \"" + e.getKey() + "\".";
        return "";
    }
    static boolean oneOf(String s, String... v) { return Arrays.asList(v).contains(s); }
}
