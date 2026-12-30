package com.aiuniverse.nexus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.widget.EditText;
import org.json.JSONObject;
import java.io.InputStream;
import java.net.URL;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/** Only a user-paired private TLS bridge; credentials never reach the WebView. */
final class BridgeClient {
    private static final String KEY = "nexus-bridge-v1";
    private final Activity activity;
    private final SharedPreferences store;
    private final BiConsumer<String,Object> send;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean(false);
    BridgeClient(Activity activity, BiConsumer<String,Object> send) {
        this.activity=activity;this.send=send;store=activity.getSharedPreferences("nexus_bridge", Context.MODE_PRIVATE);
    }
    private void post(String type, Object value) { activity.runOnUiThread(() -> send.accept(type,value)); }
    private static boolean privateIp(String host) {
        if (!host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        String[] s=host.split("\\.");int[] n=new int[4];for(int i=0;i<4;i++){n[i]=Integer.parseInt(s[i]);if(n[i]>255||!Integer.toString(n[i]).equals(s[i]))return false;}
        return n[0]==10||(n[0]==192&&n[1]==168)||(n[0]==172&&n[1]>=16&&n[1]<=31);
    }
    private static SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(KEY)) return (SecretKey)ks.getKey(KEY,null);
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return kg.generateKey();
    }
    void pair(String raw) {
        try{
            if(raw==null||raw.length()>4096)throw new IllegalArgumentException();
            JSONObject p=new JSONObject(raw);String host=p.getString("host"),fp=p.getString("fingerprint").toLowerCase(Locale.ROOT),token=p.getString("token");int port=p.getInt("port");
            if(p.getInt("version")!=1||!privateIp(host)||port!=8765||!fp.matches("[a-f0-9]{64}")||!token.matches("[A-Za-z0-9_-]{40,100}"))throw new IllegalArgumentException();
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
            String encrypted=Base64.encodeToString(c.doFinal(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)),Base64.NO_WRAP);
            store.edit().putString("host",host).putString("fp",fp).putInt("port",port).putString("secret",encrypted).putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).apply();
            post("bridge_notice","Pareamento salvo no Android. Teste a conexão com o PC.");status();
        }catch(Exception e){post("bridge_notice","Pareamento inválido. Use o arquivo gerado pelo seu NEXUS Bridge.");}
    }
    void paste() {
        EditText field=new EditText(activity);field.setHint("Conteúdo de NEXUS_PAREAMENTO.json");field.setMinLines(3);field.setMaxLines(7);
        new AlertDialog.Builder(activity).setTitle("Pareamento privado").setMessage("Cole somente o arquivo gerado em seu PC. O token ficará protegido no Android. Não compartilhe com IAs.")
            .setView(field).setPositiveButton("Vincular",(d,w)->pair(field.getText().toString())).setNegativeButton("Cancelar",null).show();
    }
    void forget() { store.edit().clear().apply();post("bridge_state",obj("paired",false,"ok",false,"error","Ponte desconectada.")); }
    private static String secret(SharedPreferences store) throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(store.getString("iv",""),Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(store.getString("secret",""),Base64.NO_WRAP)),java.nio.charset.StandardCharsets.UTF_8);
    }
    private static JSONObject obj(Object...pairs){JSONObject o=new JSONObject();try{for(int i=0;i<pairs.length;i+=2)o.put((String)pairs[i],pairs[i+1]);}catch(Exception ignored){}return o;}
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
    private JSONObject call(String path,JSONObject body) throws Exception{return call(store,path,body);}
    private static JSONObject call(SharedPreferences store,String path,JSONObject body) throws Exception{
        String host=store.getString("host",""),fp=store.getString("fp","");int port=store.getInt("port",0);
        if(!privateIp(host)||port!=8765||!fp.matches("[a-f0-9]{64}"))throw new IllegalStateException("not paired");
        X509TrustManager pinned=new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException("client not trusted");}
            public void checkServerTrusted(X509Certificate[] chain,String a)throws CertificateException{
                try{if(chain==null||chain.length==0)throw new CertificateException();chain[0].checkValidity();
                    String actual=hex(MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded()));
                    if(!MessageDigest.isEqual(actual.getBytes(java.nio.charset.StandardCharsets.US_ASCII),fp.getBytes(java.nio.charset.StandardCharsets.US_ASCII)))throw new CertificateException("pin mismatch");
                }catch(Exception e){throw new CertificateException("Certificate not paired",e);}
            }
        };
        SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,new TrustManager[]{pinned},null);
        HttpsURLConnection conn=(HttpsURLConnection)new URL("https://"+host+":"+port+path).openConnection(java.net.Proxy.NO_PROXY);
        conn.setSSLSocketFactory(tls.getSocketFactory()); // default hostname verification remains enabled
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(5000);conn.setReadTimeout(body==null?12000:85000);
        conn.setRequestProperty("Authorization","Bearer "+secret(store));conn.setRequestProperty("Accept","application/json");
        try{
            if(body!=null){conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/json");byte[] bytes=body.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);conn.setFixedLengthStreamingMode(bytes.length);try(java.io.OutputStream out=conn.getOutputStream()){out.write(bytes);}}
            int status=conn.getResponseCode();if(status>=300&&status<400)throw new SecurityException("Redirect denied");
            try(InputStream in=status>=400?conn.getErrorStream():conn.getInputStream()){if(in==null)throw new IllegalStateException();byte[] b=readLimited(in,262144);return new JSONObject(new String(b,java.nio.charset.StandardCharsets.UTF_8));}
        }finally{conn.disconnect();}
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
        try{JSONObject r=call(s,"/claude",body);if(!r.optBoolean("ok")&&"Rota não permitida".equals(r.optString("error")))r.put("error","O PC está com a ponte antiga aberta. Feche e abra ABRIR_NEXUS_PC.cmd.");return r;}
        catch(javax.net.ssl.SSLException e){return obj("ok",false,"error","O certificado do PC mudou ou venceu. Faça o pareamento de novo.");}
        catch(Exception e){return obj("ok",false,"offline",true,"error","O computador não respondeu.");}
    }
    boolean paired(){return store.contains("host")&&store.contains("secret");}
    void status(){
        if(!paired()){post("bridge_state",obj("paired",false,"ok",false,"error","Nenhum PC pareado."));return;}
        if(busy.get()){post("bridge_notice","Há uma resposta em andamento.");return;}
        executor.execute(()->{JSONObject r;try{r=call("/status",null);r.put("paired",true);}catch(Exception e){r=obj("paired",true,"ok",false,"error","PC indisponível, certificado alterado ou conexão recusada. Confira a rede e o pareamento.");}post("bridge_state",r);});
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
    void close(){executor.shutdownNow();}
}
