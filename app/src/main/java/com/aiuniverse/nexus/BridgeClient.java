package com.aiuniverse.nexus;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.widget.EditText;
import com.aiuniverse.nexus.core.Enlace;
import com.aiuniverse.nexus.core.EnlaceRede;
import org.json.JSONObject;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Only a user-paired private TLS bridge; credentials never reach the WebView. The rules are in core/Enlace and the conversation in core/EnlaceRede;
 *  here is what only Android has: the Keystore, the Wi-Fi, and knowing whether ONIRA is on the screen. */
final class BridgeClient {
    private static final String KEY = "nexus-bridge-v1";
    private final Activity activity;
    private final SharedPreferences store;
    private final BiConsumer<String,Object> send;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean(false);
    BridgeClient(Activity activity, BiConsumer<String,Object> send) {
        this.activity=activity;this.send=send;Context app=activity.getApplicationContext();store=app.getSharedPreferences("nexus_bridge", Context.MODE_PRIVATE);
        REGRA.pareado(paired(),System.currentTimeMillis());tela=this;cm=app.getSystemService(ConnectivityManager.class);
        activity.getApplication().registerActivityLifecycleCallbacks(vida);
    }
    private void post(String type, Object value) { activity.runOnUiThread(() -> send.accept(type,value)); }
    private static SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(KEY)) return (SecretKey)ks.getKey(KEY,null);
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return kg.generateKey();
    }
    private static String[] fechar(String text) throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());byte[] b=c.doFinal(text.getBytes(StandardCharsets.UTF_8));
        return new String[]{Base64.encodeToString(b,Base64.NO_WRAP),Base64.encodeToString(c.getIV(),Base64.NO_WRAP)};
    }
    private static String abrir(SharedPreferences s,String secret,String iv) throws Exception {
        if(!s.contains(secret))return "";
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(s.getString(iv,""),Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(s.getString(secret,""),Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    /** The pairing in the private storage, tokens sealed by the Keystore. The names of the first version are kept, so an older ONIRA still reads them. */
    private static final class Guarda implements EnlaceRede.Cofre {
        private final SharedPreferences s; Guarda(SharedPreferences s){this.s=s;}
        public EnlaceRede.Par ler() throws Exception {
            if(!s.contains("host")||!s.contains("secret"))return null;
            return new EnlaceRede.Par(s.getString("par",""),s.getString("host",""),s.getInt("port",0),s.getString("fp",""),s.getString("spki",""),abrir(s,"secret","iv"),abrir(s,"novo","novo_iv"),s.getLong("giro",0),s.getInt("servidor",0));
        }
        public void gravar(EnlaceRede.Par p) throws Exception {
            String[] t=fechar(p.token);SharedPreferences.Editor e=s.edit().putString("par",p.id).putString("host",p.host).putInt("port",p.porta).putString("fp",p.fp).putString("spki",p.spki).putString("secret",t[0]).putString("iv",t[1]).putLong("giro",p.giro).putInt("servidor",p.servidor);
            if(p.novo.isEmpty())e.remove("novo").remove("novo_iv");else{String[] n=fechar(p.novo);e.putString("novo",n[0]).putString("novo_iv",n[1]);}
            if(!e.commit())throw new java.io.IOException("pairing not saved");
        }
    }
    void pair(String raw) {
        try{
            if(raw==null||raw.length()>4096)throw new IllegalArgumentException();
            JSONObject p=new JSONObject(raw);EnlaceRede.Par x=new EnlaceRede.Par(UUID.randomUUID().toString(),p.getString("host"),p.getInt("port"),p.getString("fingerprint").toLowerCase(Locale.ROOT),p.optString("spki").toLowerCase(Locale.ROOT),p.getString("token"),"",0,0);
            if(p.getInt("version")!=1||x.porta!=PORT||!x.valido(Enlace::privado))throw new IllegalArgumentException();
            synchronized(EnlaceRede.GUARDA){new Guarda(store).gravar(x);}girou=0;REGRA.pareado(true,System.currentTimeMillis());
            post("bridge_notice","Pareamento salvo no Android. Falando com o PC…");status(false);
        }catch(Exception e){post("bridge_notice","Pareamento inválido. Use o arquivo gerado pelo seu NEXUS Bridge.");}
    }
    void paste() {
        EditText field=new EditText(activity);field.setHint("Conteúdo de NEXUS_PAREAMENTO.json");field.setMinLines(3);field.setMaxLines(7);
        new AlertDialog.Builder(activity).setTitle("Pareamento privado").setMessage("Cole somente o arquivo gerado em seu PC. O token ficará protegido no Android. Não compartilhe com IAs.")
            .setView(field).setPositiveButton("Vincular",(d,w)->pair(field.getText().toString())).setNegativeButton("Cancelar",null).show();
    }
    void forget() {
        EnlaceRede.Par p=rede(store).par();synchronized(EnlaceRede.GUARDA){store.edit().clear().apply();}REGRA.pareado(false,System.currentTimeMillis());contar();
        post("bridge_state",obj("paired",false,"ok",false,"error","Ponte desconectada."));
        // The PC is told to refuse this tablet from now on; when it is off, the tablet forgets all the same.
        if(p!=null)executor.execute(()->rede(store).revogar(p));
    }
    private static JSONObject obj(Object...pairs){JSONObject o=new JSONObject();try{for(int i=0;i<pairs.length;i+=2)o.put((String)pairs[i],pairs[i+1]);}catch(Exception ignored){}return o;}
    // ---- the link
    private static final int PORT=8765;
    /** One link for the whole app: the screen, the agent and the missions tell it what happened, and it tells the screen. */
    static final Enlace REGRA=new Enlace(new Random());
    private static volatile BridgeClient tela;
    private static volatile Network wifi;
    private static EnlaceRede rede(SharedPreferences s){
        EnlaceRede r=new EnlaceRede(new Guarda(s),Enlace::privado,5000);Network n=wifi;
        if(n!=null)r.porta(new EnlaceRede.Porta(){ // the home network, even when Android prefers another for the internet
            @Override public java.net.URLConnection abrir(URL u) throws java.io.IOException{return n.openConnection(u,java.net.Proxy.NO_PROXY);}
            @Override public java.net.Socket soquete() throws java.io.IOException{return n.getSocketFactory().createSocket();}
        });
        return r;
    }
    /** Everything that goes to the PC passes here. */
    private static JSONObject falar(SharedPreferences s,String path,JSONObject body,int wait) throws Exception{
        com.aiuniverse.nexus.core.SoBase.exigir("computador");
        // In a job without the screen nobody told the rules yet; and a pairing the PC refused is not tried again by every card on the screen.
        if(!REGRA.temPar())REGRA.pareado(true,System.currentTimeMillis());if(!path.equals("/ola")&&REGRA.barrado())throw EnlaceRede.parado(REGRA.falha());
        String op=body==null?"":body.optString("op");long saiu=System.currentTimeMillis();
        // What starts or changes something carries a number, so the PC can recognise the same request arriving twice.
        if(path.equals("/claude")&&Enlace.muda(op)&&body.optString("rid").isEmpty())body=new JSONObject(body.toString()).put("rid","r"+UUID.randomUUID());
        boolean numerado=body!=null&&(!body.optString("rid").isEmpty()||!body.optString("request_id").isEmpty());
        try{
            EnlaceRede.Resposta r=rede(s).enviar(path,body==null?null:body.toString(),wait,Enlace.repete(path,op,numerado,s.getInt("servidor",0)));
            avisar(REGRA.ok(saiu,System.currentTimeMillis()),true);return new JSONObject(r.corpo);
        }catch(EnlaceRede.Erro e){
            // A long answer that did not come in time is about that request, not about the PC.
            if(path.equals("/ola")||!(e.enviado&&e.falha==Enlace.Falha.SEM_RESPOSTA))avisar(REGRA.falhou(e.falha,System.currentTimeMillis()),false);throw e;
        }
    }
    private static void avisar(boolean mudou,boolean ok){BridgeClient b=tela;if(b==null)return;if(mudou)b.contar();if(!ok)b.agendar(false);}
    private JSONObject call(String path,JSONObject body) throws Exception{return falar(store,path,body,body==null?12000:85000);}

    private final ConnectivityManager cm;
    private final ScheduledExecutorService relogio=Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> proximo;private volatile boolean visivel,batendo;private boolean ouvindo,conectou;private String meu="";private long girou;
    private final Application.ActivityLifecycleCallbacks vida=new Application.ActivityLifecycleCallbacks(){
        @Override public void onActivityResumed(Activity a){if(a==activity)frente(true);}
        @Override public void onActivityPaused(Activity a){if(a==activity)frente(false);}
        @Override public void onActivityCreated(Activity a,Bundle b){} @Override public void onActivityStarted(Activity a){} @Override public void onActivityStopped(Activity a){}
        @Override public void onActivitySaveInstanceState(Activity a,Bundle b){} @Override public void onActivityDestroyed(Activity a){}
    };
    private final ConnectivityManager.NetworkCallback redes=new ConnectivityManager.NetworkCallback(){
        @Override public void onAvailable(Network n){wifi=n;boolean m=REGRA.rede(true,System.currentTimeMillis());if(m)contar();agendar(true);}
        @Override public void onLost(Network n){if(!n.equals(wifi))return;wifi=null;if(REGRA.rede(false,System.currentTimeMillis()))contar();}
        /** Another address for the tablet usually means another network: worth looking again right away. */
        @Override public void onLinkPropertiesChanged(Network n,LinkProperties l){String ip=ipv4(l);if(ip.isEmpty()||ip.equals(meu))return;meu=ip;if(REGRA.estado()!=Enlace.Estado.CONECTADO){REGRA.zerar();agendar(true);}}
    };
    /** Only with ONIRA on the screen: no beat, no search and no listening to the network in the background. */
    private synchronized void frente(boolean sim){
        visivel=sim;
        if(sim&&!ouvindo){try{
            cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET).build(),redes);ouvindo=true;
            if(!temRede())REGRA.rede(false,System.currentTimeMillis()); // Android only reports a network that exists
        }catch(RuntimeException e){ErrLog.add("conexão: aviso de rede",e);}}
        if(!sim&&ouvindo){ouvindo=false;wifi=null;try{cm.unregisterNetworkCallback(redes);}catch(RuntimeException ignored){}}
        if(sim){REGRA.zerar();contar();agendar(true);}else if(proximo!=null)proximo.cancel(false);
    }
    private boolean temRede(){
        Network n=cm.getActiveNetwork();NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);
        return c!=null&&(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)||c.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
    }
    /** @param novo replaces the beat that was waiting; otherwise a failure only brings it closer, or the cards that keep asking would push it away forever. */
    private synchronized void agendar(boolean novo){
        if(!visivel||!paired()||relogio.isShutdown())return;long w=REGRA.espera(System.currentTimeMillis()-Vigia.touchedAt);
        if(!novo&&w>0&&proximo!=null&&!proximo.isDone()&&proximo.getDelay(TimeUnit.MILLISECONDS)<=w)return;
        if(proximo!=null)proximo.cancel(false);if(w>0)try{proximo=relogio.schedule(this::bater,w,TimeUnit.MILLISECONDS);}catch(java.util.concurrent.RejectedExecutionException ignored){}
    }
    /** One beat: is the PC there? If it is not, the rules say whether to look for it. Always on the clock thread, one at a time. */
    private void bater(){
        if(!visivel||!paired())return;
        try{
            boolean vivo=false;try{falar(store,"/ola",null,8000);vivo=true;}catch(Exception ignored){}
            if(!vivo&&REGRA.procurar(System.currentTimeMillis()))vivo=procurar(false);
            if(vivo)renovar();
        }catch(RuntimeException e){ErrLog.add("conexão",e);}finally{agendar(true);}
    }
    /** A new token right after pairing, so the file used to pair stops being worth anything, and then once a week. */
    private void renovar(){
        long t=System.currentTimeMillis();EnlaceRede.Par p=t-girou<60*Enlace.MINUTO?null:rede(store).par();if(p==null||p.servidor<2||p.novo.isEmpty()&&t-p.giro<Enlace.GIRO)return;
        girou=t;try{rede(store).girar();}catch(Exception e){ErrLog.add("conexão: troca do token",String.valueOf(e.getMessage()));}
    }
    private boolean procurar(boolean pediu){
        EnlaceRede.Par p=rede(store).par();List<String> l=p==null?java.util.Collections.emptyList():Enlace.vizinhos(p.host,meuIp(),pediu);if(l.isEmpty())return false;
        try{String h=rede(store).procurar(l,24,400);if(h==null||!visivel)return false;ErrLog.add("conexão","o PC mudou de endereço e foi reencontrado");falar(store,"/ola",null,8000);return true;}catch(Exception e){return false;}
    }
    private String meuIp(){
        Network n=wifi;if(n==null)n=cm.getActiveNetwork();return ipv4(n==null?null:cm.getLinkProperties(n));
    }
    private static String ipv4(LinkProperties l){
        if(l==null)return "";
        for(LinkAddress a:l.getLinkAddresses())if(a.getAddress() instanceof Inet4Address&&Enlace.privado(a.getAddress().getHostAddress()))return a.getAddress().getHostAddress();
        return "";
    }
    /** The state for the screen: words and times, never the address, the key or the token. */
    private static JSONObject retrato(){
        Enlace.Estado e=REGRA.estado();return obj("estado",e.id(),"titulo",e.titulo,"explica",REGRA.explica(),"fazer",REGRA.fazer(),"desde",REGRA.desde(),"visto",REGRA.visto());
    }
    private synchronized void contar(){
        JSONObject o=retrato();try{o.put("procurando",batendo);}catch(Exception ignored){}post("bridge_link",o);
        boolean sim=REGRA.estado()==Enlace.Estado.CONECTADO,voltou=sim&&!conectou;conectou=sim;if(voltou&&visivel)consultar(); // the other screens refresh by themselves
    }
    /** Agent conversation through the PC models; blocks the agent thread only. */
    AiRouter.Reply agent(org.json.JSONArray messages, String kind) throws Exception {
        if(!paired())throw new IllegalStateException("PC não pareado");
        JSONObject r=call("/agent",obj("messages",messages,"kind",kind,"request_id",java.util.UUID.randomUUID().toString()));
        if(!r.optBoolean("ok"))throw new IllegalStateException(r.optString("error","sem resposta do PC"));
        return new AiRouter.Reply(r.getString("text"),r.optString("provider","PC")+" (PC)",r.optString("reported_model"));
    }
    /** Claude Code on the PC. The PC decides what is allowed; this only carries the request over the paired connection. */
    static JSONObject claude(Context c, JSONObject body) {
        SharedPreferences s=c.getSharedPreferences("nexus_bridge", Context.MODE_PRIVATE);
        if(!s.contains("host")||!s.contains("secret"))return obj("ok",false,"paired",false,"error","Nenhum PC pareado.");
        try{JSONObject r=falar(s,"/claude",body,Enlace.muda(body.optString("op"))?85000:50000);if(!r.optBoolean("ok")&&"Rota não permitida".equals(r.optString("error")))r.put("error","O PC está com a ponte antiga aberta. Feche e abra ABRIR_NEXUS_PC.cmd.");return r;}
        catch(EnlaceRede.Erro e){
            String link=REGRA.estado().id();if(REGRA.estado()==Enlace.Estado.AUTENTICACAO)return obj("ok",false,"paired",false,"link",link,"error",REGRA.frase());
            return obj("ok",false,"offline",true,"link",link,"error",e.enviado&&e.falha==Enlace.Falha.SEM_RESPOSTA?"O computador recebeu o pedido, mas não respondeu a tempo.":REGRA.estado().titulo+". "+REGRA.explica());
        }
        catch(Exception e){return obj("ok",false,"offline",true,"error","A resposta do computador não pôde ser lida.");}
    }
    boolean paired(){return store.contains("host")&&store.contains("secret");}
    /** Starts over without waiting. @param procura the person touched "Procurar": looks in the network of the tablet right now, whatever its address. */
    void status(boolean procura){
        contar();if(!paired()){post("bridge_state",obj("paired",false,"ok",false,"error","Nenhum PC pareado."));return;}
        if(busy.get()){post("bridge_notice","Há uma resposta em andamento.");return;}
        REGRA.zerar();
        try{relogio.execute(()->{
            boolean antes=REGRA.estado()==Enlace.Estado.CONECTADO,vivo=false;if(procura){batendo=true;contar();}
            try{falar(store,"/ola",null,8000);vivo=true;}catch(Exception ignored){}
            try{if(!vivo&&procura&&!REGRA.barrado())vivo=procurar(true);}finally{batendo=false;}contar();
            if(vivo)renovar();if(antes||REGRA.estado()!=Enlace.Estado.CONECTADO)consultar();agendar(true); // a link that just came back already asked
        });}catch(java.util.concurrent.RejectedExecutionException ignored){}
    }
    private void consultar(){
        if(executor.isShutdown())return;
        executor.execute(()->{JSONObject r;try{r=call("/status",null);r.put("paired",true);}catch(Exception e){r=obj("paired",true,"ok",false,"error",REGRA.frase());}try{r.put("link",REGRA.estado().id());}catch(Exception ignored){}post("bridge_state",r);});
    }
    void ask(JSONObject m) {
        String id=m.optString("request_id"),provider=m.optString("provider"),prompt=m.optString("prompt");
        if(!paired()||!id.matches("[A-Za-z0-9_-]{8,100}")||!("NVIDIA".equals(provider)||"OpenRouter".equals(provider))||prompt.trim().isEmpty()||prompt.length()>4800){
            post("bridge_result",obj("ok",false,"request_id",id,"error","Pareamento, provedor ou texto inválido (máximo 4.800 caracteres)."));return;}
        if(!busy.compareAndSet(false,true)){post("bridge_result",obj("ok",false,"request_id",id,"error","Aguarde a resposta anterior."));return;}
        executor.execute(()->{JSONObject r;try{r=call("/ask",obj("provider",provider,"prompt",prompt,"request_id",id));r.put("request_id",id);}
            catch(Exception e){r=obj("ok",false,"error","Não foi possível receber a resposta. Confira o PC e a conexão; nenhuma repetição automática.","request_id",id);}
            finally{busy.set(false);}post("bridge_result",r);});
    }
    void dashboard() {
        if(!paired()){post("bridge_dashboard",obj("ok",false,"error","PC não pareado."));return;}
        if(busy.get()){post("bridge_dashboard",obj("ok",false,"error","Ponte ocupada; atualize após a resposta."));return;}
        executor.execute(()->{JSONObject r;try{r=call("/dashboard",null);}catch(Exception e){r=obj("ok",false,"error","Painel indisponível. Atualize a ponte Windows e verifique a rede.");}post("bridge_dashboard",r);});
    }
    void action(JSONObject m) {
        String id=m.optString("request_id"),action=m.optString("action_id");
        JSONObject params=m.optJSONObject("params");
        if(!paired()||!id.matches("[A-Za-z0-9_-]{8,100}")||!action.matches("open_calculator|open_notepad|open_explorer|calendar_create|task_create")||params==null){
            post("bridge_action",obj("ok",false,"request_id",id,"error","Ação não permitida."));return;}
        if(!busy.compareAndSet(false,true)){post("bridge_action",obj("ok",false,"request_id",id,"error","Ponte ocupada."));return;}
        executor.execute(()->{JSONObject r;try{r=call("/action",obj("action_id",action,"request_id",id,"params",params));r.put("request_id",id);}
            catch(Exception e){r=obj("ok",false,"request_id",id,"error","Sem confirmação do PC. Verifique antes de repetir.");}
            finally{busy.set(false);}post("bridge_action",r);});
    }
    static byte[] readLimited(InputStream in,int limit) throws java.io.IOException {
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
        while((n=in.read(buf))!=-1){if(out.size()+n>limit)throw new java.io.IOException("Input too large");out.write(buf,0,n);}
        return out.toByteArray();
    }
    void close(){activity.getApplication().unregisterActivityLifecycleCallbacks(vida);frente(false);if(tela==this)tela=null;relogio.shutdownNow();executor.shutdownNow();}
}
