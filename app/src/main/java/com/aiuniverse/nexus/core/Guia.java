package com.aiuniverse.nexus.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What OFOM knows about the functions of Android 13 and how she uses them: explain, open the screen, read the state, flip one switch.
 *  Pure rules, including the walk on the Settings screen; the tablet gives only the primitives of {@link Port}. How to add a function: docs/ANDROID.md. */
public final class Guia implements Specialty {
    /** One line of what is on the screen: element number, kind ("botão", "marcado", "desmarcado", "texto"…) and words. */
    public static final class Row { public final int id; public final String kind, text; public Row(int id, String kind, String text) { this.id = id; this.kind = kind; this.text = text; } }
    public interface Port {
        /** Value of a system setting (scope G = Global, S = Secure, Y = System). Null when Android does not let an ordinary app read it, or it was never set. */ String read(String scope, String key);
        /** True when the screen control service is on. */ boolean canTouch();
        boolean open(String action);
        /** Package in front. */ String front();
        List<Row> rows();
        /** Element number of the switch of this row, or 0. */ int switchOf(int id);
        boolean tap(int id);
        boolean scroll();
        void back();
        void pause(long ms) throws InterruptedException;
    }

    public static final String NONE = "nenhum", CARE = "atenção", SENSITIVE = "sensível";
    public static final String SWITCH = "liga", OPEN = "abre", EXPLAIN = "explica";

    /** One function of Android. */
    public static final class Item {
        public String id, name, what, use, risk, action, steps, type, scope = "", key = "", warn = "";
        /** Other names people say. */ public final List<String> also = new ArrayList<>();
        /** Names the row may have on the screen, Portuguese and English. */ public final List<String> rows = new ArrayList<>();
        /** Words of the only system question that may appear after turning it on. */ public final List<String> dialog = new ArrayList<>();
        public boolean developer() { return action.equals(DEV) && !id.equals("opcoes_desenvolvedor"); }
    }

    private static final String DEV = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS", NET = "android.settings.WIRELESS_SETTINGS", SHOW = "android.settings.DISPLAY_SETTINGS",
        SOUND = "android.settings.SOUND_SETTINGS", ACC = "android.settings.ACCESSIBILITY_SETTINGS", SEC = "android.settings.SECURITY_SETTINGS", PRIV = "android.settings.PRIVACY_SETTINGS",
        HOME = "android.settings.SETTINGS", KEYB = "android.settings.INPUT_METHOD_SETTINGS", DATE = "android.settings.DATE_SETTINGS", APPS = "android.settings.MANAGE_APPLICATIONS_SETTINGS";

    private static final Map<String,Item> ALL = new LinkedHashMap<>();
    static int count() { return ALL.size(); }
    /** id | name in Settings | other names (;) | what it is | what it is for | risk | action | steps | type | state (G:, S: or Y: key) */
    private static void add(String line) {
        String[] f = line.split("\\|", -1); if (f.length != 10) throw new IllegalStateException("Função incompleta: " + line);
        Item i = new Item(); i.id = f[0]; i.name = f[1]; for (String x : f[2].split(";")) if (!x.trim().isEmpty()) i.also.add(x.trim()); i.what = f[3]; i.use = f[4];
        i.risk = f[5].equals("s") ? SENSITIVE : f[5].equals("a") ? CARE : NONE; i.action = f[6]; i.steps = "Configurações > " + f[7]; i.type = f[8];
        if (!f[9].isEmpty()) { i.scope = f[9].substring(0, 1); i.key = f[9].substring(2); }
        i.rows.add(i.name); if (ALL.put(i.id, i) != null) throw new IllegalStateException("Função repetida: " + i.id);
    }
    /** Screen names (Portuguese and English) besides the name itself. */
    private static void rows(String id, String... names) { ALL.get(id).rows.addAll(Arrays.asList(names)); }
    private static void warn(String id, String text) { ALL.get(id).warn = text; }

    static {
        // ---- network ----
        add("wifi|Wi-Fi|wifi;rede sem fio|A conexão sem fio com o roteador|Entrar na internet sem cabo|n|android.settings.WIFI_SETTINGS|Rede e Internet > Internet > Wi-Fi|liga|G:wifi_on"); rows("wifi", "Wi-Fi", "Wi‑Fi");
        add("bluetooth|Bluetooth|blutufe|Ligação sem fio de curto alcance|Usar fone, caixa de som, teclado e mouse sem fio|n|android.settings.BLUETOOTH_SETTINGS|Dispositivos conectados > Preferências de conexão > Bluetooth|liga|G:bluetooth_on"); rows("bluetooth", "Usar Bluetooth", "Use Bluetooth");
        add("modo_aviao|Modo avião|modo de avião;modo aeronave|Desliga de uma vez os rádios do tablet|Usar em voo ou ficar sem conexão|a|android.settings.AIRPLANE_MODE_SETTINGS|Rede e Internet > Modo avião|liga|G:airplane_mode_on"); rows("modo_aviao", "Modo de avião", "Airplane mode", "Aeroplane mode"); warn("modo_aviao", "A internet cai e eu fico sem as inteligências externas até você desligar.");
        add("localizacao|Localização|local;gps|Permite que aplicativos saibam onde o tablet está|Mapas, clima e entregas|a|android.settings.LOCATION_SOURCE_SETTINGS|Local > Usar local|liga|S:location_mode"); rows("localizacao", "Usar local", "Usar localização", "Use location", "Local", "Location"); warn("localizacao", "Os aplicativos com permissão passam a ver onde o tablet está.");
        add("nfc|NFC|aproximação;pagamento por aproximação|Comunicação encostando um aparelho no outro. Muitos tablets, como alguns VAIO, não têm|Pagar e parear por aproximação, quando o aparelho tem a peça|a|android.settings.NFC_SETTINGS|Dispositivos conectados > Preferências de conexão > NFC, se o tablet tiver|abre|");
        add("internet|Internet|redes;rede e internet|A tela com Wi-Fi, redes salvas e uso de dados|Ver e trocar a rede|n|" + NET + "|Rede e Internet|abre|");
        add("dados_uso|Uso de dados|consumo de dados;dados de internet|Quanto de internet cada aplicativo gastou|Achar quem consome a franquia|n|android.settings.DATA_USAGE_SETTINGS|Rede e Internet > Internet > Uso de dados|abre|");
        add("vpn|VPN|rede privada|Um túnel protegido para a internet, feito por um aplicativo ou perfil|Acessar a rede de uma empresa ou esconder o caminho em redes públicas|a|android.settings.VPN_SETTINGS|Rede e Internet > VPN|abre|"); warn("vpn", "Quem opera a VPN consegue ver para onde o seu tráfego vai.");
        add("dns_privado|DNS privado|dns;dns particular|Consulta os endereços dos sites por um canal cifrado|Dar privacidade ou usar um serviço que filtra anúncios|a|" + NET + "|Rede e Internet > DNS privado|abre|");
        add("ponto_acesso|Ponto de acesso|roteador do tablet;hotspot;ancoragem;compartilhar internet|O tablet vira um roteador Wi-Fi|Dividir a internet com outro aparelho|a|" + NET + "|Rede e Internet > Ponto de acesso e tethering|abre|"); warn("ponto_acesso", "Quem tiver a senha usa a sua internet.");
        add("redes_salvas|Redes salvas|redes wifi salvas;senha do wifi salva|A lista de redes que o tablet lembra|Esquecer uma rede antiga ou compartilhar a rede por QR code|a|android.settings.WIFI_SETTINGS|Rede e Internet > Internet > Redes salvas|abre|");
        add("transmissao|Transmitir tela|transmissão;transmitir;espelhar tela;chromecast|Envia a tela ou o vídeo para uma TV|Mostrar no televisor o que está no tablet|a|android.settings.CAST_SETTINGS|Dispositivos conectados > Preferências de conexão > Transmitir|abre|");
        add("impressao|Impressão|impressora;imprimir|Os serviços que ligam o tablet a uma impressora|Imprimir documentos e criar PDF|n|android.settings.ACTION_PRINT_SETTINGS|Dispositivos conectados > Preferências de conexão > Impressão|abre|");
        add("dispositivos|Dispositivos conectados|aparelhos pareados;parear|Os aparelhos ligados ao tablet|Parear fone, teclado ou mouse|n|android.settings.BLUETOOTH_SETTINGS|Dispositivos conectados|abre|");
        // ---- screen ----
        add("tela|Tela|configurações de tela|Ajustes da aparência e do apagar da tela|Conforto e bateria|n|" + SHOW + "|Tela|abre|");
        add("brilho|Nível de brilho|brilho;brilho da tela|A força da luz da tela|Enxergar bem e gastar menos bateria|n|" + SHOW + "|Tela > Nível de brilho|abre|Y:screen_brightness");
        add("brilho_adaptavel|Brilho adaptável|brilho automático;brilho adaptativo|O brilho muda sozinho com a luz do ambiente|Não precisar ajustar na mão|n|" + SHOW + "|Tela > Brilho adaptável|liga|Y:screen_brightness_mode"); rows("brilho_adaptavel", "Adaptive brightness");
        add("tema_escuro|Tema escuro|modo escuro;modo noturno;tema preto|Fundo escuro nas telas do sistema e dos aplicativos que aceitam|Cansar menos a vista à noite|n|" + SHOW + "|Tela > Tema escuro|liga|S:ui_night_mode"); rows("tema_escuro", "Dark theme", "Usar tema escuro", "Use Dark theme");
        add("luz_noturna|Luz noturna|filtro de luz azul;modo leitura da tela|Deixa a tela amarelada|Atrapalhar menos o sono|n|android.settings.NIGHT_DISPLAY_SETTINGS|Tela > Luz noturna|liga|S:night_display_activated"); rows("luz_noturna", "Night Light", "Usar Luz noturna", "Usar a Luz noturna", "Use Night Light");
        add("rotacao|Girar a tela automaticamente|rotação;rotação automática;girar tela;auto girar|A tela acompanha a posição do tablet|Usar deitado ou em pé sem travar|n|android.settings.AUTO_ROTATE_SETTINGS|Tela > Girar a tela automaticamente|liga|Y:accelerometer_rotation"); rows("rotacao", "Usar giro automático", "Usar rotação automática", "Auto-rotate screen", "Use auto-rotate", "Auto-rotate");
        add("tempo_tela|Tempo limite da tela|tempo de tela;tempo para apagar a tela;apagar a tela sozinho|Quanto tempo parado até a tela apagar|Economizar bateria e proteger quando você sai de perto|n|" + SHOW + "|Tela > Tempo limite da tela|abre|Y:screen_off_timeout");
        add("tamanho_fonte|Tamanho da fonte|tamanho da letra;aumentar a letra;fonte|O tamanho das letras do sistema|Ler melhor|n|" + SHOW + "|Tela > Tamanho da fonte e texto|abre|Y:font_scale");
        add("tamanho_exibicao|Tamanho de exibição|zoom da tela;tamanho dos ícones|O tamanho de tudo que aparece|Ver maior ou caber mais coisas|n|" + SHOW + "|Tela > Tamanho de exibição e texto|abre|");
        add("papel_parede|Plano de fundo|papel de parede;fundo de tela;cores do tema|A imagem e as cores da tela inicial|Personalizar|n|" + SHOW + "|Plano de fundo e estilo|abre|");
        add("protetor_tela|Protetor de tela|descanso de tela|O que aparece enquanto carrega parado|Mostrar fotos ou relógio|n|android.settings.DREAM_SETTINGS|Tela > Protetor de tela|abre|");
        // ---- sound and notifications ----
        add("som|Som e vibração|som;configurações de som|Volumes, toques e avisos|Ajustar o que toca e quanto|n|" + SOUND + "|Som e vibração|abre|");
        add("volume|Volume de mídia|volume;volume da música|A altura do som de músicas e vídeos|Ouvir melhor ou incomodar menos|n|" + SOUND + "|Som e vibração > Volume de mídia|abre|");
        add("toque|Toque e sons de aviso|toque do tablet;som de notificação;alarme padrão|Os sons de chamada, aviso e alarme|Escolher o que toca|n|" + SOUND + "|Som e vibração > Som de notificação padrão|abre|");
        add("nao_perturbe|Não perturbe|modo não perturbe;não perturbar|Silencia avisos e chamadas, com exceções que você escolhe|Trabalhar ou dormir sem interrupção|n|android.settings.ZEN_MODE_PRIORITY_SETTINGS|Notificações > Não perturbe|abre|");
        add("sons_toque|Sons de toque|sons ao tocar;barulho dos toques;som de clique|Um estalo quando você toca na tela|Retorno ao tocar|n|" + SOUND + "|Som e vibração > Sons de toque|liga|Y:sound_effects_enabled"); rows("sons_toque", "Tap & click sounds", "Touch sounds", "Sons ao tocar");
        add("sons_bloqueio|Som de bloqueio de tela|som ao bloquear|Um som quando a tela trava|Confirmar que travou|n|" + SOUND + "|Som e vibração > Som de bloqueio de tela|liga|S:lockscreen_sounds_enabled"); rows("sons_bloqueio", "Screen locking sound", "Screen lock sound");
        add("sons_carga|Sons de carregamento|som do carregador|Um som ao plugar o carregador|Saber que começou a carregar|n|" + SOUND + "|Som e vibração > Sons e vibrações de carregamento|liga|S:charging_sounds_enabled"); rows("sons_carga", "Sons e vibração ao carregar", "Charging sounds and vibration", "Charging sounds");
        add("vibracao|Vibração ao toque|vibrar ao tocar;resposta tátil|Uma vibração curta ao tocar. Muitos tablets não têm motor de vibração|Sentir o toque|n|" + ACC + "|Acessibilidade > Vibração e resposta tátil|abre|Y:haptic_feedback_enabled");
        add("notificacoes|Notificações|avisos;configurações de notificações|O que cada aplicativo pode avisar|Cortar aviso que atrapalha|n|android.settings.ALL_APPS_NOTIFICATION_SETTINGS|Notificações > Notificações de apps|abre|");
        add("notificacoes_app|Notificações por aplicativo|notificações dos apps;notificações de apps|A chave de aviso de cada aplicativo|Desligar só os avisos de um aplicativo|n|android.settings.ALL_APPS_NOTIFICATION_SETTINGS|Notificações > Notificações de apps > escolha o aplicativo|abre|");
        add("acesso_notificacoes|Acesso às notificações|leitura de notificações|Quais aplicativos podem ler os seus avisos|A OFOM mostrar os avisos, por exemplo|s|android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS|Apps > Acesso especial para apps > Acesso às notificações|abre|"); warn("acesso_notificacoes", "Quem tem esse acesso lê mensagens e códigos que aparecem nos avisos.");
        add("acesso_nao_perturbe|Acesso ao Não perturbe|permissão do não perturbe|Quais aplicativos podem silenciar o tablet|Automatizar o silêncio|a|android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS|Apps > Acesso especial para apps > Acesso ao Não perturbe|abre|");
        // ---- battery and storage ----
        add("bateria|Bateria|consumo de bateria;uso de bateria|Carga e o que está gastando|Descobrir o que consome|n|android.settings.BATTERY_SAVER_SETTINGS|Bateria|abre|");
        add("economia_bateria|Economia de bateria|modo de economia;poupar bateria;modo economia|Reduz o que roda por trás para a carga durar|Aguentar mais tempo longe da tomada|a|android.settings.BATTERY_SAVER_SETTINGS|Bateria > Economia de bateria|liga|G:low_power"); rows("economia_bateria", "Usar Economia de bateria", "Usar a Economia de bateria", "Battery Saver", "Use Battery Saver"); warn("economia_bateria", "O tablet fica mais lento e alguns avisos atrasam.");
        add("bateria_adaptavel|Bateria adaptável|bateria adaptativa|O Android limita aplicativos que você quase não usa|Gastar menos sem mexer em nada|n|android.settings.BATTERY_SAVER_SETTINGS|Bateria > Preferências adaptáveis > Bateria adaptável|liga|G:adaptive_battery_management_enabled"); rows("bateria_adaptavel", "Usar Bateria adaptável", "Adaptive Battery", "Use Adaptive Battery");
        add("otimizacao_bateria|Otimização de bateria|apps sem restrição de bateria|Quais aplicativos podem rodar sem limite|Impedir que um app importante seja encerrado|a|android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS|Apps > Acesso especial para apps > Otimização de bateria|abre|");
        add("armazenamento|Armazenamento|espaço;memória interna;memória do tablet|O espaço para fotos, apps e arquivos|Ver o que ocupa e liberar|n|android.settings.INTERNAL_STORAGE_SETTINGS|Armazenamento|abre|");
        // ---- applications and permissions ----
        add("aplicativos|Apps|aplicativos;lista de aplicativos;todos os apps|A lista de tudo que está instalado|Abrir os detalhes, limpar ou desinstalar|n|" + APPS + "|Apps > Ver todos os apps|abre|");
        add("apps_padrao|Apps padrão|aplicativos padrão;navegador padrão;app padrão|Qual aplicativo abre cada tipo de coisa|Escolher navegador, tela inicial e assistente|n|android.settings.MANAGE_DEFAULT_APPS_SETTINGS|Apps > Apps padrão|abre|");
        add("permissoes|Gerenciador de permissões|permissões;permissões dos apps|O que cada aplicativo pode usar: câmera, microfone, arquivos|Tirar acesso de quem não precisa|a|" + PRIV + "|Privacidade > Gerenciador de permissões|abre|"); rows("permissoes", "Permission manager");
        add("acesso_uso|Acesso aos dados de uso|dados de uso dos apps|Quais aplicativos veem o que você usa e por quanto tempo|Controle de tempo de tela|a|android.settings.USAGE_ACCESS_SETTINGS|Apps > Acesso especial para apps > Acesso ao uso|abre|");
        add("sobrepor_apps|Sobrepor a outros apps|aparecer na frente;janela flutuante|Permite desenhar por cima de outras telas|Botões flutuantes|s|android.settings.action.MANAGE_OVERLAY_PERMISSION|Apps > Acesso especial para apps > Exibir sobre outros apps|abre|"); warn("sobrepor_apps", "Um app mal-intencionado pode cobrir botões e enganar o seu toque.");
        add("alterar_ajustes|Alterar ajustes do sistema|permissão de brilho|Quais aplicativos podem mudar ajustes como o brilho|A OFOM mudar o brilho, por exemplo|a|android.settings.action.MANAGE_WRITE_SETTINGS|Apps > Acesso especial para apps > Alterar configurações do sistema|abre|");
        add("todos_arquivos|Acesso a todos os arquivos|gerenciar todos os arquivos|Quais aplicativos leem e apagam qualquer arquivo|Gerenciadores de arquivos e a OFOM|s|android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION|Apps > Acesso especial para apps > Acesso a todos os arquivos|abre|"); warn("todos_arquivos", "O app passa a ver e apagar todos os seus arquivos.");
        add("fontes_desconhecidas|Instalar apps desconhecidos|fontes desconhecidas;instalar de fonte desconhecida;fonte desconhecida;instalar apk|Permite que um aplicativo instale outros fora da Play Store. É liberado app por app|Instalar um APK em que você confia|s|android.settings.MANAGE_UNKNOWN_APP_SOURCES|Apps > Acesso especial para apps > Instalar apps desconhecidos|abre|"); warn("fontes_desconhecidas", "É o caminho mais comum de vírus: um arquivo baixado pode instalar um programa que rouba dados.");
        // ---- accessibility ----
        add("acessibilidade|Acessibilidade|recursos de acessibilidade|Ajudas para ver, ouvir e tocar, e o controle de tela da OFOM|Adaptar o tablet a quem usa|a|" + ACC + "|Acessibilidade|abre|"); warn("acessibilidade", "Um serviço de acessibilidade lê a tela e toca por você; só ligue o que confia.");
        add("talkback|TalkBack|leitor de tela|Fala o que está na tela e muda o jeito de tocar|Usar o tablet sem enxergar|a|" + ACC + "|Acessibilidade > TalkBack|abre|");
        add("ampliacao|Ampliação|lupa;zoom de acessibilidade|Aumenta um pedaço da tela|Ler coisas pequenas|n|" + ACC + "|Acessibilidade > Ampliação|abre|");
        add("legendas|Legendas|legendas automáticas;preferências de legenda|Texto do que é falado em vídeos|Assistir sem som|n|android.settings.CAPTIONING_SETTINGS|Acessibilidade > Preferências de legenda|abre|");
        add("inversao_cores|Inversão de cores|cores invertidas;inverter cores|Troca claro por escuro e inverte as cores|Contraste para quem precisa|n|" + ACC + "|Acessibilidade > Cor e movimento > Inversão de cores|liga|S:accessibility_display_inversion_enabled"); rows("inversao_cores", "Color inversion", "Usar inversão de cores", "Use color inversion");
        add("correcao_cor|Correção de cor|correção de cores;daltonismo|Ajusta as cores para daltonismo|Distinguir melhor as cores|n|" + ACC + "|Acessibilidade > Cor e movimento > Correção de cor|abre|S:accessibility_display_daltonizer_enabled");
        add("remover_animacoes|Remover animações|reduzir movimento|Tira o movimento das trocas de tela|Evitar enjoo e parecer mais rápido|n|" + ACC + "|Acessibilidade > Cor e movimento > Remover animações|liga|"); rows("remover_animacoes", "Remove animations");
        add("texto_voz|Conversão de texto em voz|voz do sistema;leitura em voz alta do sistema|A voz que o Android usa para ler|Escolher idioma e velocidade da fala|n|" + ACC + "|Acessibilidade > Conversão de texto em voz|abre|");
        add("audicao|Áudio mono|audio mono;som nos dois lados|Junta os dois lados do som em um|Ouvir tudo com um fone só|n|" + ACC + "|Acessibilidade > Áudio e texto na tela > Áudio mono|abre|");
        // ---- system ----
        add("idioma|Idiomas|idioma;linguagem;mudar idioma|A língua do sistema|Usar o tablet em português ou outra língua|a|android.settings.LOCALE_SETTINGS|Sistema > Idiomas e entrada > Idiomas|abre|");
        add("teclado|Teclado virtual|teclado;teclado na tela|Os teclados instalados e como escrevem|Trocar teclado, corretor e ditado|a|" + KEYB + "|Sistema > Idiomas e entrada > Teclado virtual|abre|S:default_input_method"); warn("teclado", "Um teclado vê tudo que você digita; use só os de confiança.");
        add("teclado_fisico|Teclado físico|teclado externo|Ajustes do teclado com cabo ou Bluetooth|Escolher o layout ABNT|n|android.settings.HARD_KEYBOARD_SETTINGS|Sistema > Idiomas e entrada > Teclado físico|abre|");
        add("dicionario|Dicionário pessoal|dicionário do teclado|Palavras que o teclado aprende|Parar de corrigir nomes próprios|n|android.settings.USER_DICTIONARY_SETTINGS|Sistema > Idiomas e entrada > Dicionário pessoal|abre|");
        add("voz_entrada|Entrada de voz|digitação por voz;ditado do sistema;assistente de voz|O serviço que transforma fala em texto|Ditar mensagens|a|android.settings.VOICE_INPUT_SETTINGS|Apps > Apps padrão > App assistente digital|abre|");
        add("data_hora|Data e hora|relógio do sistema;fuso horário;horário|Relógio e fuso do tablet|Agenda e alarmes na hora certa|n|" + DATE + "|Sistema > Data e hora|abre|");
        add("hora_automatica|Definir hora automaticamente|hora automática;data automática;data e hora automática|A hora vem da internet|Nunca ficar com o relógio errado|n|" + DATE + "|Sistema > Data e hora > Definir hora automaticamente|liga|G:auto_time"); rows("hora_automatica", "Set time automatically", "Automatic date & time", "Usar horário da rede", "Usar hora fornecida pela rede");
        add("fuso_automatico|Definir fuso horário automaticamente|fuso automático;fuso horário automático|O fuso vem da rede|Viajar sem acertar na mão|n|" + DATE + "|Sistema > Data e hora > Definir fuso horário automaticamente|liga|G:auto_time_zone"); rows("fuso_automatico", "Set time zone automatically", "Automatic time zone");
        add("formato_24h|Usar formato de 24 horas|formato 24 horas;relógio 24 horas|Mostra 15:00 em vez de 3:00 PM|Ler a hora como no Brasil|n|" + DATE + "|Sistema > Data e hora > Usar formato de 24 horas|liga|Y:time_12_24"); rows("formato_24h", "Use 24-hour format");
        add("backup|Backup|cópia de segurança|Cópia dos dados na conta|Recuperar tudo num aparelho novo|a|" + PRIV + "|Sistema > Backup|abre|");
        add("atualizacoes|Atualização do sistema|atualizações;atualizar o android;atualizar o sistema|Versões novas do Android e correções de segurança|Manter o tablet protegido|n|" + HOME + "|Sistema > Atualização do sistema|abre|");
        add("sobre|Sobre o tablet|informações do sistema;versão do android;número da versão;número da build|Modelo, versão do Android, número de série e número da versão|Saber o que você tem e liberar as opções do desenvolvedor|n|android.settings.DEVICE_INFO_SETTINGS|Sobre o tablet|abre|");
        add("redefinir|Opções de redefinição|redefinir;restaurar de fábrica;formatar o tablet;redefinição de fábrica|Apaga ajustes ou o tablet inteiro|Vender o aparelho ou resolver defeito grave|s|" + HOME + "|Sistema > Opções de redefinição|abre|"); warn("redefinir", "Apaga tudo e não tem volta. Eu nunca toco nessa tela.");
        add("usuarios|Vários usuários|usuários;perfil de convidado|Perfis separados no mesmo tablet|Emprestar sem mostrar as suas coisas|a|" + HOME + "|Sistema > Vários usuários|abre|");
        add("gestos|Gestos|navegação por gestos;botões de navegação|O jeito de voltar e ir ao início|Escolher gestos ou três botões|n|" + HOME + "|Sistema > Gestos|abre|");
        add("busca|Pesquisa|busca do sistema|Ajustes da barra de busca|Escolher o que a busca mostra|n|android.search.action.SEARCH_SETTINGS|Apps > Apps padrão > Pesquisa|abre|");
        // ---- security and accounts ----
        add("seguranca_tela|Segurança|segurança do tablet|Proteções do aparelho: tela, criptografia, Play Protect|Ver se está protegido|a|" + SEC + "|Segurança|abre|");
        add("bloqueio_tela|Bloqueio de tela|senha da tela;pin;padrão de desbloqueio;tela de bloqueio|A senha, PIN ou padrão para abrir o tablet|Proteger os dados se perder o aparelho|s|" + SEC + "|Segurança > Bloqueio de tela|abre|"); warn("bloqueio_tela", "Só você digita senha. Eu apenas abro a tela.");
        add("biometria|Impressão digital|biometria;digital;reconhecimento facial|Destravar com o dedo ou o rosto, se o tablet tiver o sensor|Entrar mais rápido|s|" + SEC + "|Segurança > Impressão digital|abre|");
        add("play_protect|Play Protect|verificador de apps;antivírus do android|A verificação de aplicativos feita pelo Google|Achar app perigoso|s|" + SEC + "|Segurança > Google Play Protect|abre|");
        add("privacidade|Privacidade|painel de privacidade|Quem usou câmera, microfone e localização|Conferir acessos|n|" + PRIV + "|Privacidade|abre|");
        add("contas|Contas|contas do google;contas do tablet;senhas e contas|As contas conectadas ao tablet|Sincronizar e-mail, agenda e fotos|s|android.settings.SYNC_SETTINGS|Senhas e contas|abre|"); warn("contas", "Entrar ou sair de conta é com você. Eu apenas abro a tela.");
        add("adicionar_conta|Adicionar conta|nova conta;entrar em outra conta|Liga mais uma conta ao tablet|Usar outro e-mail|s|android.settings.ADD_ACCOUNT_SETTINGS|Senhas e contas > Adicionar conta|abre|");
        // ---- developer options ----
        add("opcoes_desenvolvedor|Opções do desenvolvedor|modo desenvolvedor;opções de desenvolvedor;opções do programador|Menu escondido com ajustes técnicos|Testar, depurar e acelerar animações|a|" + DEV + "|Sistema > Opções do desenvolvedor|abre|G:development_settings_enabled"); warn("opcoes_desenvolvedor", "Mexer sem saber pode deixar o tablet instável ou exposto.");
        String d = "Sistema > Opções do desenvolvedor > ";
        add("depuracao_usb|Depuração USB|depuração por usb;depuração de usb;adb|Deixa um computador ligado por cabo comandar o tablet|Instalar e testar aplicativos pelo computador|s|" + DEV + "|" + d + "Depuração USB|liga|G:adb_enabled"); rows("depuracao_usb", "USB debugging"); warn("depuracao_usb", "Um computador ligado ao cabo e autorizado pode instalar programas, ler arquivos e controlar o tablet.");
        ALL.get("depuracao_usb").dialog.addAll(Arrays.asList("allow usb debugging", "permitir depuracao usb", "permitir a depuracao usb"));
        add("depuracao_wifi|Depuração por Wi-Fi|depuração wifi;depuração de wifi;depuração sem fio;depuração por rede;adb sem fio|Deixa um computador da mesma rede comandar o tablet, sem cabo|Testar aplicativos sem fio|s|" + DEV + "|" + d + "Depuração por Wi-Fi|liga|G:adb_wifi_enabled"); rows("depuracao_wifi", "Depuração sem fio", "Wireless debugging", "Usar depuração por Wi-Fi", "Usar depuração sem fio", "Use wireless debugging"); warn("depuracao_wifi", "Um computador pareado na mesma rede pode instalar programas, ler arquivos e controlar o tablet sem cabo.");
        ALL.get("depuracao_wifi").dialog.addAll(Arrays.asList("wireless debugging on this network", "depuracao sem fio nesta rede", "depuracao por wifi nesta rede", "depuracao wifi nesta rede"));
        add("revogar_usb|Revogar autorizações de depuração USB|revogar depuração;esquecer computadores autorizados|Esquece os computadores que você já autorizou|Cortar o acesso de um computador antigo|a|" + DEV + "|" + d + "Revogar autorizações de depuração USB|abre|");
        add("autorizacao_adb|Desativar limite de tempo da autorização adb|limite da autorização adb|Faz a autorização de depuração nunca vencer|Só para quem testa todo dia|s|" + DEV + "|" + d + "Desativar limite de tempo da autorização adb|abre|");
        add("verificar_usb|Verificar apps via USB|verificação de apps por usb|Confere os aplicativos instalados pelo cabo|Barrar app perigoso vindo do computador|s|" + DEV + "|" + d + "Verificar apps via USB|abre|");
        add("oem|Desbloqueio de OEM|oem;desbloquear bootloader;desbloqueio do fabricante|Permite destravar o carregador de inicialização do aparelho|Instalar outro sistema; quase ninguém precisa|s|" + DEV + "|" + d + "Desbloqueio de OEM|abre|"); warn("oem", "Enfraquece a proteção contra roubo e permite trocar o sistema; destravar apaga o tablet. Eu não mexo nessa chave.");
        add("ficar_ativo|Permanecer ativo|ficar ativo;tela sempre ligada;manter a tela ligada|A tela não apaga enquanto está na tomada|Acompanhar algo sem tocar|a|" + DEV + "|" + d + "Permanecer ativo|liga|G:stay_on_while_plugged_in"); rows("ficar_ativo", "Ficar ativo", "Stay awake"); warn("ficar_ativo", "Tela acesa por horas pode marcar o visor.");
        add("mostrar_toques|Mostrar toques|mostrar os toques;exibir toques|Um círculo aparece onde o dedo toca|Gravar tutoriais|n|" + DEV + "|" + d + "Mostrar toques|liga|Y:show_touches"); rows("mostrar_toques", "Show taps", "Exibir toques");
        add("ponteiro|Local do ponteiro|localização do ponteiro;posição do toque|Mostra linhas e coordenadas do toque|Testar falhas no toque|n|" + DEV + "|" + d + "Local do ponteiro|liga|Y:pointer_location"); rows("ponteiro", "Localização do ponteiro", "Pointer location");
        add("anim_janela|Escala de animação da janela|animação da janela|A velocidade das janelas abrindo|0,5x deixa o tablet parecer mais rápido|n|" + DEV + "|" + d + "Escala de animação da janela|abre|G:window_animation_scale");
        add("anim_transicao|Escala de animação de transição|animação de transição|A velocidade da troca de telas|0,5x deixa a troca mais ágil|n|" + DEV + "|" + d + "Escala de animação de transição|abre|G:transition_animation_scale");
        add("anim_duracao|Escala de duração do Animator|duração do animator;escalas de animação;velocidade das animações|A duração das animações dentro dos apps|0,5x encurta; desligada tira o movimento, inclusive o meu|n|" + DEV + "|" + d + "Escala de duração do Animator|abre|G:animator_duration_scale");
        add("limite_processos|Limite de processos em segundo plano|limite de processos;processos em segundo plano|Quantos apps podem continuar rodando por trás|Testar; em uso normal deixe no padrão|a|" + DEV + "|" + d + "Limite de processos em segundo plano|abre|"); warn("limite_processos", "Pode parar alarmes, músicas e a própria OFOM.");
        add("nao_manter|Não manter atividades|não guardar atividades|Fecha cada tela assim que você sai dela|Teste de aplicativos|a|" + DEV + "|" + d + "Não manter atividades|liga|G:always_finish_activities"); rows("nao_manter", "Não manter ativid.", "Don't keep activities"); warn("nao_manter", "Aplicativos perdem o que estava na tela e ficam lentos.");
        add("limites_layout|Mostrar limites de layout|limites de layout;bordas do layout|Desenha as bordas de cada elemento|Para quem faz aplicativos|n|" + DEV + "|" + d + "Mostrar limites de layout|liga|"); rows("limites_layout", "Show layout bounds");
        add("direita_esquerda|Forçar direção do layout da direita para a esquerda|layout da direita para a esquerda;rtl|Espelha as telas|Testar idiomas como árabe|a|" + DEV + "|" + d + "Forçar layout da direita para a esquerda|liga|G:debug.force_rtl"); rows("direita_esquerda", "Forçar layout da direita para a esquerda", "Force RTL layout direction"); warn("direita_esquerda", "As telas ficam ao contrário até desligar.");
        add("forcar_redimensionar|Forçar atividades a serem redimensionáveis|forçar redimensionamento;forçar tela dividida|Permite dividir a tela até com apps que não aceitam|Usar dois apps lado a lado|a|" + DEV + "|" + d + "Forçar atividades a serem redimensionáveis|liga|G:force_resizable_activities"); rows("forcar_redimensionar", "Force activities to be resizable"); warn("forcar_redimensionar", "Alguns apps podem aparecer cortados.");
        add("forcar_gpu|Forçar renderização da GPU|forçar gpu;forçar a gpu|Obriga o desenho 2D a usar o chip gráfico. No Android 13 essa chave pode não aparecer mais, porque isso já é o normal|Nada a ganhar na maioria dos tablets|a|" + DEV + "|" + d + "Forçar renderização da GPU, se aparecer|abre|");
        add("msaa|Forçar 4x MSAA|msaa;suavização de bordas|Suaviza bordas em jogos|Imagem um pouco melhor, gastando bateria|a|" + DEV + "|" + d + "Forçar 4x MSAA|liga|"); rows("msaa", "Force 4x MSAA"); warn("msaa", "Gasta mais bateria e pode esquentar.");
        add("sobreposicoes_hw|Desativar sobreposições de HW|sobreposições de hardware;sobreposições de hw|O chip gráfico passa a montar toda a tela|Teste de desenho|a|" + DEV + "|" + d + "Desativar sobreposições de HW|liga|"); rows("sobreposicoes_hw", "Desativar sobreposições HW", "Disable HW overlays"); warn("sobreposicoes_hw", "Gasta mais bateria.");
        add("superdesenho|Depurar sobreposição de GPU|sobreposição de gpu;overdraw|Pinta áreas desenhadas várias vezes|Para quem otimiza aplicativos|n|" + DEV + "|" + d + "Depurar sobreposição de GPU|abre|");
        add("perfil_gpu|Renderização HWUI do perfil|barras da gpu;perfil de gpu|Barras com o tempo de cada quadro|Medir engasgos|n|" + DEV + "|" + d + "Renderização HWUI do perfil|abre|");
        add("dados_sempre|Dados móveis sempre ativados|dados sempre ligados|Mantém o 4G pronto mesmo no Wi-Fi, só em tablet com chip|Trocar de rede mais rápido|a|" + DEV + "|" + d + "Dados móveis sempre ativados|liga|G:mobile_data_always_on"); rows("dados_sempre", "Mobile data always active"); warn("dados_sempre", "Gasta mais bateria.");
        add("config_usb|Configuração USB padrão|configuração usb;modo usb|O que o cabo faz ao conectar no computador|Só carregar ou transferir arquivos|a|" + DEV + "|" + d + "Configuração USB padrão|abre|");
        add("local_ficticio|Selecionar app de local fictício|localização falsa;local fictício|Um app passa a informar um lugar inventado|Testar mapas|s|" + DEV + "|" + d + "Selecionar app de local fictício|abre|"); warn("local_ficticio", "Aplicativos passam a acreditar num lugar falso.");
        add("relatorio_bug|Relatório de bugs|relatório de erro;informar bug|Um arquivo com o estado do tablet para suporte|Ajudar a achar um defeito|s|" + DEV + "|" + d + "Relatório de bugs|abre|"); warn("relatorio_bug", "O relatório leva dados pessoais; só envie a quem confia.");
        add("servicos_execucao|Serviços em execução|apps rodando;o que está rodando|O que está ligado agora e quanta memória usa|Achar quem pesa|n|" + DEV + "|" + d + "Serviços em execução|abre|");
    }

    public static List<Item> items() { return new ArrayList<>(ALL.values()); }
    public static Item item(String id) { return ALL.get(id); }

    private static final String AREA = "Android";
    private static final String[] TOOLS = {
        "android_explica|"+AREA+"|Explica uma função do Android, para que serve e o passo a passo|Aprender o tablet|o que é depuração USB e pra que serve; como ativo o modo escuro|nome|||nenhuma|nenhum|0|nunca|texto do catálogo|leitura|repete paralelo fala",
        "android_ajuste|"+AREA+"|Liga, desliga ou abre uma função das Configurações do Android|Administração|desative a depuração por Wi-Fi nas opções do desenvolvedor|nome,acao|||o controle de tela ligado para tocar na chave|muda uma chave das Configurações, depois do sim|1|ferramenta|o estado lido depois é o pedido|texto|tela",
        "android_estado|"+AREA+"|Diz se uma função do Android está ligada ou como está|Informação|a depuração wifi está ligada|nome|||nenhuma|pode abrir a tela para olhar|0|nunca|valor lido do Android ou da tela|leitura|repete fala tela"
    };
    public static final String GUIDE = "\nandroid_explica{nome} o que é uma função do Android, para que serve e passos (depuração USB, tema escuro…)\nandroid_ajuste{nome,acao:ligar|desligar|abrir} mexe nas Configurações (pede o sim e confere); use em vez de tocar na tela por conta própria\nandroid_estado{nome} se está ligado";

    private final Env env; private final Port port;
    public Guia(Env e, Port p) { env = e; port = p; }
    @Override public String[] tools() { return TOOLS; }

    /* ---- Names and phrases ---- */
    private static String norm(String s) { return Text.key(s).replaceAll("\\bwi fi\\b|\\buai fai\\b", "wifi").trim(); }
    private static final Map<String,Item> NAMES = new LinkedHashMap<>();
    static { for (Item i : ALL.values()) { List<String> n = new ArrayList<>(i.also); n.add(i.name); for (String x : n) { Item old = NAMES.put(norm(x), i); if (old != null && old != i) throw new IllegalStateException("Nome repetido: " + x); } } }
    /** The function with this name, or null. Accepts "o", "a modo", "a opção de" in front. */
    public static Item find(String said) {
        String n = norm(said).replaceFirst("^(?:o|a|os|as) ", ""); Item i = NAMES.get(n); if (i != null) return i; i = ALL.get(said == null ? "" : said.trim()); if (i != null) return i;
        String bare = n.replaceFirst("^(?:modo|opcao|funcao|chave|recurso|menu|tela)(?: de| do| da)? ", ""); return bare.equals(n) ? null : NAMES.get(bare);
    }
    /** These already have their own tools or screens in the core: "ligue", "desligue" and "abra as configurações de" stay there. */
    private static final List<String> CORE = Arrays.asList("wifi","bluetooth","localizacao","brilho","volume");
    /** Not switches, but the person may ask to turn them on: she answers instead of leaving it to guesswork. */
    private static final List<String> GUARDED = Arrays.asList("oem","fontes_desconhecidas","bloqueio_tela","redefinir","opcoes_desenvolvedor","verificar_usb","autorizacao_adb","talkback");
    private static final Pattern PLACE = Pattern.compile("(?: (?:la )?(?:nas?|nos?|das?|dos?|em|dentro d[ao]s?) (?:(?:opcoes|configuracoes|ajustes)(?: d[oe] (?:desenvolvedor|programador|tablet|android|sistema))?|tablet|android|sistema|meu tablet))+$| pra mim$| para mim$");
    private static final Pattern TURN = Pattern.compile("(ligue|liga|ligar|ative|ativa|ativar|habilite|habilita|habilitar|desligue|desliga|desligar|desative|desativa|desativar|desabilite|desabilita|desabilitar) (.{2,70})");
    private static final Pattern GO = Pattern.compile("(?:abra|abre|abrir|mostre|mostra|mostrar|va (?:para|em)|vai (?:para|em|no|na)|entre (?:em|no|na|nas|nos)) (.{2,70})");
    private static final Pattern WHAT = Pattern.compile("(?:(?:me )?(?:explique|explica|explicar)(?: o que (?:e|sao))?|o que (?:e|sao|significa|faz|quer dizer)|(?:pra|para) (?:o )?que (?:serve|servem)) (?:essa |esse |o tal de |a tal )?(.{2,70}?)(?: e (?:pra|para) que (?:serve|servem))?");
    private static final Pattern WHAT2 = Pattern.compile("(.{2,70}?) (?:serve (?:pra|para) que|(?:e )?(?:pra|para) que serve)");
    private static final Pattern HOW = Pattern.compile("(?:como|onde)(?: e que)?(?: eu)?(?: faco)?(?: pra| para)?(?: eu)? (?:ativ(?:o|ar|a)|lig(?:o|ar|a)|desativ(?:o|ar|a)|deslig(?:o|ar|a)|habilit(?:o|ar|a)|ach(?:o|ar)|encontr(?:o|ar)|fica|mud(?:o|ar)|abr(?:o|ir)|us(?:o|ar)|coloc(?:o|ar)|vejo|ver|configur(?:o|ar)) (.{2,70})");
    private static final String ON_OFF = "(?:ligad[oa]s?|ativad[oa]s?|ativ[oa]|desligad[oa]s?|desativad[oa]s?|habilitad[oa])";
    private static final Pattern STATE = Pattern.compile("(?:(?:ve|veja|verifique|verifica|confira|confere|me diga|diga) se )?(.{2,70}?) (?:esta|ta) " + ON_OFF);
    private static final Pattern STATE2 = Pattern.compile("(?:esta|ta) " + ON_OFF + " (.{2,70})");

    /** Only whole sentences: a request with other things in it goes on by the old paths. */
    @Override public Act read(String said, boolean whole) {
        if (!whole) return null; String s = Text.tidy(said).replaceAll("[\\s.!?]+$", ""), k = norm(s.replaceFirst("(?i)^(?:ei |oi |ok )?(?:fom|fon|ofom|oni|onira)[, ]+", "")); if (k.length() < 5 || k.length() > 200) return null;
        String core = PLACE.matcher(k).replaceAll(""); Matcher m; Item i;
        if ((m = HOW.matcher(core)).matches() && (i = find(m.group(1))) != null) return new Act("android_explica", "nome", i.name);
        if (((m = WHAT.matcher(core)).matches() || (m = WHAT2.matcher(core)).matches()) && (i = find(m.group(1))) != null) return new Act("android_explica", "nome", i.name);
        if ((m = STATE.matcher(core)).matches() && (i = find(m.group(1))) != null) return new Act("android_estado", "nome", i.name);
        if ((m = STATE2.matcher(core)).matches() && (i = find(m.group(1))) != null && !CORE.contains(i.id)) return new Act("android_estado", "nome", i.name);
        if ((m = TURN.matcher(core)).matches() && (i = find(m.group(2))) != null && !CORE.contains(i.id) && (i.type.equals(SWITCH) || GUARDED.contains(i.id)))
            return new Act("android_ajuste", "nome", i.name, "acao", m.group(1).startsWith("des") ? "desligar" : "ligar");
        // "abra as opções do desenvolvedor": the name itself holds words that PLACE would cut, so the sentence is tried whole first.
        if ((m = GO.matcher(k)).matches()) {
            String what = m.group(1).replaceFirst("^(?:o|a|os|as) ", ""); i = find(what); String inner = what.replaceFirst("^(?:tela|menu)(?: de| do| da)? |^(?:configuracoes|ajustes)(?: de| do| da| das| dos)? ", "");
            if (i == null && !inner.equals(what)) i = find(inner); if (i == null) i = find(PLACE.matcher(what).replaceAll("")); if (i == null) return null;
            boolean setting = !inner.equals(what) || !core.equals(k);
            if (CORE.contains(i.id) && !i.id.equals("volume")) return null;
            if (setting && inner.matches("(?:wifi|bluetooth|tela|som|bateria|armazenamento|aplicativos|rede|internet|acessibilidade|notificacoes|data|idioma|teclado|localizacao|seguranca|brilho|modo aviao)")) return null;
            if (!setting && !i.developer() && !norm(i.name).contains(" ")) return null; // "mostre as contas" is not about Android
            Act old = env.known(s); if (old != null && !(old.tool.equals("abrir_app") && env.app(old.arg("nome")) == null)) return null;
            return new Act("android_ajuste", "nome", i.name, "acao", "abrir");
        }
        return null;
    }

    /* ---- Answers ---- */
    private static final String NO = "SEM_DADOS: Certo, não mudei nada.";
    private static final String HIDDEN = "As Opções do desenvolvedor estão escondidas neste tablet. Para aparecerem: Configurações > Sobre o tablet, toque 7 vezes em \"Número da versão\" e digite o PIN se o tablet pedir. Depois ficam em Sistema > Opções do desenvolvedor. Esses toques são com você.";
    @Override public synchronized String run(Act a) throws Exception {
        Item i = find(a.arg("nome")); if (i == null) return "SEM_DADOS: Não conheço essa função do Android pelo nome \"" + a.arg("nome") + "\".";
        try {
            switch (a.tool) {
                case "android_explica": return explain(i);
                case "android_estado": return state(i);
                case "android_ajuste": { String op = Text.key(a.arg("acao")); if (op.matches("abrir|abra|abre")) return show(i, ""); if (op.matches("ligar|ligue|ativar|on")) return change(i, true); if (op.matches("desligar|desligue|desativar|off")) return change(i, false); return "SEM_DADOS: A ação precisa ser ligar, desligar ou abrir."; }
                default: return "SEM_DADOS: não sei fazer isso.";
            }
        } catch (IllegalStateException | IllegalArgumentException | SecurityException e) { return "SEM_DADOS: A tela mudou no meio do caminho e parei. Não dá para afirmar que " + i.name + " mudou; confira em " + i.steps + "."; }
    }
    private static String low(String s) { return s.isEmpty() ? s : s.substring(0, 1).toLowerCase(java.util.Locale.ROOT) + s.substring(1); }
    static String explain(Item i) {
        StringBuilder b = new StringBuilder(i.name + ": " + low(i.what) + ". Serve para: " + low(i.use) + ". Caminho: " + i.steps + ".");
        if (i.developer()) b.append(" Se o menu do desenvolvedor não aparecer, toque 7 vezes em \"Número da versão\" em Sobre o tablet.");
        if (i.type.equals(SWITCH)) b.append(" Lá, toque na chave para ligar ou desligar.");
        if (!i.risk.equals(NONE)) b.append(" Risco: ").append(i.risk).append(i.warn.isEmpty() ? "." : ". " + i.warn);
        if (i.type.equals(SWITCH) && !CORE.contains(i.id)) b.append(" Se quiser, eu faço: é só pedir para ligar ou desligar, e confirmo antes.");
        return b.toString();
    }
    private boolean hidden(Item i) { return i.developer() && "0".equals(port.read("G", "development_settings_enabled")); }
    /** What the setting says, or null when it cannot be told. */
    private Boolean on(Item i) {
        if (i.key.isEmpty() || !i.type.equals(SWITCH)) return null; String v = port.read(i.scope, i.key); if (v == null) return null;
        switch (i.key) { case "time_12_24": return v.equals("24"); case "ui_night_mode": return v.equals("2") ? Boolean.TRUE : v.equals("1") ? Boolean.FALSE : null; default: break; }
        try { return Double.parseDouble(v.trim()) != 0; } catch (NumberFormatException e) { return null; }
    }
    private static String word(boolean on) { return on ? "ligado" : "desligado"; }

    private String state(Item i) throws InterruptedException {
        if (hidden(i)) return "SEM_DADOS: " + i.name + " fica nas Opções do desenvolvedor, que estão escondidas; com elas escondidas não há o que mostrar. " + HIDDEN;
        if (i.id.equals("opcoes_desenvolvedor")) { String v = port.read("G", "development_settings_enabled"); return v == null ? "SEM_DADOS: O Android não me diz se as Opções do desenvolvedor estão liberadas." : v.equals("0") ? HIDDEN : "As Opções do desenvolvedor estão liberadas, em Sistema > Opções do desenvolvedor."; }
        Boolean now = on(i); if (now != null) return i.name + ": " + word(now) + ". Li agora no Android.";
        String raw = i.key.isEmpty() || i.type.equals(SWITCH) ? null : port.read(i.scope, i.key);
        if (raw != null) {
            if (i.key.equals("screen_off_timeout") && raw.matches("\\d+")) { long sec = Long.parseLong(raw) / 1000; return "A tela apaga depois de " + (sec < 60 ? sec + " segundos" : sec / 60 + (sec / 60 == 1 ? " minuto" : " minutos")) + " sem toque."; }
            if (i.key.endsWith("_scale")) return i.name + ": " + raw.replace('.', ',') + "x.";
        }
        if (!i.type.equals(SWITCH)) return "SEM_DADOS: Não consigo ler o estado de " + i.name + ". Veja em " + i.steps + "; posso abrir a tela se você pedir.";
        if (!port.canTouch()) { boolean opened = port.open(i.action); return "SEM_DADOS: O Android não deixa eu ler " + i.name + " direto, e sem o controle de tela não enxergo a chave. " + (opened ? "Abri a tela: olhe em " : "Olhe em ") + i.steps + "."; }
        Look l = look(i); if (l.on == null) return "SEM_DADOS: " + l.why + " Não sei se está ligado. Caminho: " + i.steps + ".";
        port.back(); return i.name + ": " + word(l.on) + ". Olhei a chave na tela, sem tocar.";
    }

    private String show(Item i, String why) throws InterruptedException {
        if (hidden(i)) return "SEM_DADOS: " + why + HIDDEN;
        if (!port.open(i.action)) return "SEM_DADOS: " + why + "O Android não abriu essa tela. Caminho: " + i.steps + ".";
        return why + "Abri a tela de " + i.name + ". Caminho: " + i.steps + ".";
    }

    private String change(Item i, boolean on) throws Exception {
        String verb = on ? "ligar" : "desligar";
        if (!i.type.equals(SWITCH)) {
            if (i.id.equals("opcoes_desenvolvedor") && on && "0".equals(port.read("G", "development_settings_enabled"))) return "SEM_DADOS: " + HIDDEN;
            return "SEM_DADOS: " + show(i, "Isso eu não mudo sozinha" + (i.warn.isEmpty() ? ". " : ": " + i.warn + " ")).replaceFirst("^SEM_DADOS: ", "");
        }
        if (hidden(i)) return "SEM_DADOS: Não dá para " + verb + " " + i.name + ": " + HIDDEN;
        Boolean now = on(i); if (now != null && now == on) return i.name + " já está " + word(on) + ". Não precisei mexer.";
        if (!port.canTouch()) { boolean opened = port.open(i.action); return "SEM_DADOS: Não mudei. Para eu tocar por você, ligue o controle de tela da OFOM em Configurações > Acessibilidade. " + (opened ? "Abri a tela: toque na chave de " + i.name + "." : "Caminho: " + i.steps + "."); }
        String ask = (on ? "Ligar " : "Desligar ") + i.name + "? Abro as Configurações e toco na chave uma vez.";
        if (on && !i.warn.isEmpty()) ask += " Atenção: " + i.warn;
        if (!on && i.id.equals("wifi")) ask += " Atenção: a internet cai.";
        if (!env.confirm(ask)) return NO;
        Look l = look(i); if (l.on == null) return "SEM_DADOS: Não mudei. " + l.why + " Caminho: " + i.steps + ".";
        if (l.on == on) { port.back(); return i.name + " já está " + word(on) + ". Não precisei mexer."; }
        if (!port.tap(l.toggle)) return "SEM_DADOS: O Android não aceitou o toque. " + i.name + " continua " + word(l.on) + ".";
        port.pause(700);
        Boolean seen = seen(i);
        if (seen == null) { // the row is gone: the system is asking something
            List<Row> q = port.rows(); Row yes = on ? expected(i, q) : null;
            if (yes == null && seenDialog(q)) return "SEM_DADOS: O sistema fez uma pergunta que eu não esperava e não respondi. Leia e decida na tela; não dá para dizer que " + i.name + " mudou.";
            if (yes != null) { port.tap(yes.id); port.pause(900); seen = seen(i); }
        }
        Boolean read = on(i); for (int t = 0; t < 4 && read != null && read != on; t++) { port.pause(300); read = on(i); }
        Boolean got = read != null ? read : seen; port.back();
        if (got == null) return "SEM_DADOS: Toquei na chave, mas não consegui conferir. Veja em " + i.steps + " se " + i.name + " ficou " + word(on) + ".";
        if (got != on) return "SEM_DADOS: Toquei na chave, mas " + i.name + " continua " + word(got) + ". O Android pode estar pedindo algo ou bloqueando.";
        return i.name + ": " + word(on) + ". Conferi" + (read != null ? " no Android." : " pela chave na tela.");
    }

    /* ---- Walking the Settings screen ---- */
    private static final class Look { Boolean on; int toggle; String why = ""; }
    /** The title is what comes before the summary. Exact names only: "Depuração USB" never matches "Revogar autorizações de depuração USB". */
    static boolean sameRow(String text, List<String> names) { String t = norm(text.split(" · | \u00b7 ", 2)[0]); if (t.isEmpty()) return false; for (String n : names) if (t.equals(norm(n))) return true; return false; }
    private static Row row(List<Row> rows, int id) { for (Row r : rows) if (r.id == id) return r; return null; }
    private static Boolean checked(Row r) { return r == null ? null : r.kind.equals("marcado") ? Boolean.TRUE : r.kind.equals("desmarcado") ? Boolean.FALSE : null; }
    /** The switch of this function on what is visible now, or null. */
    private Boolean seen(Item i) {
        List<Row> rows = port.rows(); for (Row r : rows) if (sameRow(r.text, i.rows)) { int s = port.switchOf(r.id); Boolean c = s == 0 ? null : checked(row(rows, s)); if (c != null) return c; }
        return null;
    }
    /** Opens the screen, scrolls until the row with a switch is found. Nothing is tapped. */
    private static final String MAIN = "android.settings.SETTINGS";
    private Look look(Item i) throws InterruptedException {
        Look o = new Look(); if (!port.open(i.action)) { o.why = "O Android não abriu a tela."; return o; }
        for (int t = 0; t < 50 && !port.front().contains("settings"); t++) port.pause(150); port.pause(600);
        if (!port.front().contains("settings") && !i.action.equals(MAIN)) {
            // Some screens (developer options) only exist after Settings itself has run once since the tablet started.
            if (port.open(MAIN)) { for (int t = 0; t < 40 && !port.front().contains("settings"); t++) port.pause(150); port.pause(1200); port.open(i.action); port.pause(400); for (int t = 0; t < 40 && !port.front().contains("settings"); t++) port.pause(150); port.pause(600); }
        }
        if (!port.front().contains("settings")) { o.why = "As Configurações não vieram para a frente."; return o; }
        // The window comes before its list: wait until the rows are there and stop changing.
        String before = ""; boolean noSwitch = false; int still = 0, count = -1; for (int t = 0; t < 30 && still < 2; t++) { int n = port.rows().size(); still = n > 2 && n == count ? still + 1 : 0; count = n; if (still < 2) port.pause(250); }
        int same = 0;
        for (int step = 0; step < 30; step++) {
            List<Row> rows = port.rows(); StringBuilder all = new StringBuilder();
            for (Row r : rows) { all.append(r.text).append('\n'); if (sameRow(r.text, i.rows)) { int s = port.switchOf(r.id); Boolean c = s == 0 ? null : checked(row(rows, s)); if (c != null) { o.on = c; o.toggle = s; return o; } noSwitch = true; } }
            same = all.toString().equals(before) ? same + 1 : 0; boolean moved = port.scroll(); if (same > 1 || !moved && same > 0) break; before = all.toString(); port.pause(450);
        }
        o.why = noSwitch ? "Achei a linha, mas sem uma chave que eu possa conferir." : "Não achei a linha \"" + i.name + "\" nessa tela."; return o;
    }
    private static boolean seenDialog(List<Row> rows) { for (Row r : rows) if (norm(r.text).matches("cancelar|cancel|nao|no|negar|deny|agora nao")) return true; return false; }
    /** The yes button of the one question this switch is known to ask; null for anything else. */
    static Row expected(Item i, List<Row> rows) {
        StringBuilder all = new StringBuilder(); for (Row r : rows) all.append(norm(r.text)).append(' '); boolean mine = false; for (String w : i.dialog) mine |= all.toString().contains(w);
        if (!mine || !seenDialog(rows)) return null; for (Row r : rows) if (r.kind.equals("botão") && norm(r.text).matches("ok|permitir|allow")) return r; return null;
    }

    /* Learning by lessons belongs to the general mind. */
    @Override public boolean owns(Map<String,Object> g) { return false; } @Override public boolean solved(Map<String,Object> g) { return false; } @Override public String lesson(Map<String,Object> g) { return ""; } @Override public String study(Map<String,Object> g, String a) { return ""; }
}
