package com.aiuniverse.nexus;

import android.content.Context;
import com.aiuniverse.nexus.core.Core;
import com.aiuniverse.nexus.core.Etapa;
import java.util.*;
import org.json.*;

/* Só o que o AgentEngine de verdade usa do Android e das outras partes, sem tela, sem rede e sem IA. O motor, o núcleo, o ToolCall e o ClaudeMode são os do aplicativo. */
final class AiRouter {
    static final class Reply { final String text, provider, model; Reply(String t, String p, String m) { text = t; provider = p; model = m; } }
    volatile java.util.function.Consumer<String> onText; volatile boolean personal; String tarefa = "";
    AgentTools.Perguntar perguntar; Etapa.Ouvinte ouvinte;
    AiRouter(Context c, Vault v) {}
    Reply chat(JSONArray m, String kind) throws Exception { throw new IllegalStateException("sem modelo"); }
    boolean any() { return true; } void abort() {}
    static String safe(Exception e) { return String.valueOf(e.getMessage()); }
    JSONObject council(String t, boolean b, java.util.function.Consumer<String> s) { return new JSONObject(); }
}
final class AgentTools {
    interface Host { boolean confirm(String t) throws InterruptedException; void ui(String type, Object payload); AiRouter router(); }
    interface Perguntar { boolean ask(String t) throws InterruptedException; }
    static final String GUIDE = "\npesquisar_web{consulta} pesquisa\ncriar_video{descricao} cria um vídeo";
    /** What each tool answers, and what ran. */ static final Map<String,java.util.function.Function<JSONObject,String>> ANSWERS = new HashMap<>(); static final List<String> RAN = new ArrayList<>(); static Host host;
    AgentTools(Context c, Host h) { host = h; }
    static final List<Map<String,Object>> TRILHA = new ArrayList<>(); List<Map<String,Object>> trilha() { return new ArrayList<>(TRILHA); }
    void reset() {} boolean personal() { return false; }
    String run(String tool, JSONObject a) throws Exception { RAN.add(tool); java.util.function.Function<JSONObject,String> f = ANSWERS.get(tool); if (f == null) throw new IllegalStateException("sem internet"); return f.apply(a); }
    static String describe(String tool, JSONObject a) { return tool.equals("pesquisar_web") ? "Pesquisando na internet" : "Usando " + tool; }
    static boolean changesScreen(String t) { return false; } String readScreen() { return ""; } void sawFile() {}
}
final class CoreDevice implements com.aiuniverse.nexus.core.Env {
    public java.time.LocalDateTime now() { return NativaTest.b.now(); } public List<String> apps() { return NativaTest.b.apps(); } public String app(String n) { return NativaTest.b.app(n); }
    public String panel(String n) { return NativaTest.b.panel(n); } public com.aiuniverse.nexus.core.Act known(String c) { return NativaTest.b.known(c); } public String run(com.aiuniverse.nexus.core.Act a) throws Exception { return NativaTest.b.run(a); }
    public String probe(String w) { return NativaTest.b.probe(w); } public boolean allowed(String p) { return NativaTest.b.allowed(p); } public boolean confirm(String t) throws InterruptedException { return NativaTest.b.confirm(t); } public void progress(String t) {}
    /** The real core, as the tablet builds it (NativaTest). */ static Core real; final com.aiuniverse.nexus.core.Aprende aprende = new com.aiuniverse.nexus.core.Aprende(this, new com.aiuniverse.nexus.core.Store.Ram(), APPS); Core core;
    static final Map<String,String> TEM = new HashMap<>();
    private static final com.aiuniverse.nexus.core.Aprende.Port APPS = new com.aiuniverse.nexus.core.Aprende.Port() {
        public Map<String,String> instalados() { return TEM; } public boolean sistema(String p) { return false; } public boolean bloqueado(String p, String n) { return false; } public Map<String,Object> pagina(String p) { return null; } public List<String> procurar(String b) { return new ArrayList<>(); }
        public String instalar(String p, String n) { return ""; } public boolean abrirBusca(String b) { return true; } public boolean abrir(String p) { return true; } public boolean entregar(String p, String t) { return false; } public com.aiuniverse.nexus.core.Operador.Tela tela(String p) { return null; } public void casa() {} public void guardar(String t) {} };
    private static final CoreDevice ONE = new CoreDevice();
    static CoreDevice get(Context c, AgentTools t, AgentTools.Host h) { ONE.core = real; return ONE; }
    static final String GUIDE = ""; static boolean owns(String tool) { return false; } String fromModel(String tool, JSONObject args) { return ""; }
    Core.Answer handle(String text, boolean canAsk, JSONObject heard) throws InterruptedException { return handle(text, canAsk, heard, false); }
    Core.Answer handle(String text, boolean canAsk, JSONObject heard, boolean agendado) throws InterruptedException { Core.Answer a = core.handle(text, canAsk, new ArrayList<>(), agendado); return a.handled ? a : null; }
}
final class Anexos { static Anexos get(Context c) { return new Anexos(); } String turn(String said, JSONArray ids, AgentEngine e, JSONObject out) { return null; } }
final class ZapLink { static String voice(Context c, String t) { return null; } }
final class ScreenService { static ScreenService get() { return null; } void hide() {} void status(String t, Runnable r) {} void ask(String t, java.util.function.Consumer<Boolean> c) {} }
final class MainActivity { static boolean resumed = true; static boolean staysInFront(int ms) { return true; } }
final class Sched { static void finished(Context c, JSONObject out) {} }
final class VoiceChat { static final String BUBBLE = "bolha-"; }
final class Avisos { static String said(Context c) { return ""; } }
final class ErrLog { static void init(Context c) {} static void add(String a, Object b) {} }
final class Lat { static void init(Context c) {} static void drop(String k) {} static void markOnce(String k) {} static long since(String k) { return -1; } static void add(String k, long v) {} }
final class Usage { static void add(String a, String b, int c, int d, boolean e) {} }
final class BusinessLink { static BusinessLink get(Context c) { throw new IllegalStateException("sem empresas"); } final Z z = new Z(); static final class Z { String publicProfile(String t) { return ""; } } }
final class Vault { Vault(Context c) {} }
final class BridgeClient { static JSONObject claude(Context c, JSONObject b) { try { return new JSONObject().put("ok", false).put("offline", true); } catch (Exception e) { throw new AssertionError(e); } } }
final class Media { static String guide(AiRouter r) { return ""; } }
