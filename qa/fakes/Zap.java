package teste;
import android.app.*;import android.content.*;import android.os.Bundle;import android.widget.TextView;
/** Stand-in for WhatsApp Business on the test machine: posts a conversation and shows what was answered by its Reply button. */
public class Zap extends Activity{
 static final StringBuilder GOT=new StringBuilder();TextView t;
 @Override public void onCreate(Bundle b){super.onCreate(b);t=new TextView(this);setContentView(t);go(getIntent());}
 @Override public void onNewIntent(Intent i){super.onNewIntent(i);go(i);}
 void eco(String de,String quem,CharSequence texto){
  PendingIntent p=PendingIntent.getActivity(this,de.hashCode(),new Intent(this,Zap.class).putExtra("de",de),PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification.Action a=new Notification.Action.Builder(null,"Responder",p).addRemoteInput(new RemoteInput.Builder("resposta").setLabel("Responder").build()).setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).build();
  getSystemService(NotificationManager.class).notify(de,1,new Notification.Builder(this,"c").setSmallIcon(android.R.drawable.stat_notify_chat).setStyle(new Notification.MessagingStyle(new Person.Builder().setName("Loja").build()).addMessage("tem cupom de desconto?",System.currentTimeMillis()-60000,new Person.Builder().setName(de).build()).addMessage(texto,System.currentTimeMillis(),new Person.Builder().setName(quem).build())).addAction(a).build());}
 void go(Intent i){
  Bundle r=RemoteInput.getResultsFromIntent(i);if(r!=null){GOT.insert(0,"RECEBIDO "+i.getStringExtra("de")+": "+r.getCharSequence("resposta")+"\n");getSystemService(NotificationManager.class).cancel(i.getStringExtra("de"),1);
   // Like the real one: the answer comes back in the same conversation. "Eva" as "Você", "Gil" with the name of the store.
   if("Eva".equals(i.getStringExtra("de")))eco("Eva","Você",r.getCharSequence("resposta"));if("Gil".equals(i.getStringExtra("de")))eco("Gil","Santo Teste",r.getCharSequence("resposta"));}
  String de=i.getStringExtra("de"),m=i.getStringExtra("msg");if(m!=null)m=m.replace('_',' ');
  if(de!=null&&m!=null&&r==null){NotificationManager n=getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel("c","c",NotificationManager.IMPORTANCE_DEFAULT));
   PendingIntent p=PendingIntent.getActivity(this,de.hashCode(),new Intent(this,Zap.class).putExtra("de",de),PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   Notification.Action a=new Notification.Action.Builder(null,"Responder",p).addRemoteInput(new RemoteInput.Builder("resposta").setLabel("Responder").build()).setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).build();
   Person eu=new Person.Builder().setName("Loja").build(),ela=new Person.Builder().setName(de).build();
   n.notify(de,1,new Notification.Builder(this,"c").setSmallIcon(android.R.drawable.stat_notify_chat).setStyle(new Notification.MessagingStyle(eu).addMessage(m,System.currentTimeMillis(),ela)).setContentIntent(PendingIntent.getActivity(this,de.hashCode()+1,new Intent(this,Zap.class).putExtra("conversa",de),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).addAction(a).build());}
  if(i.getStringExtra("conversa")!=null)GOT.insert(0,"CONVERSA "+i.getStringExtra("conversa")+"\n");
  if(i.getData()!=null)GOT.append("ABERTO ").append(i.getData());
  t.setText(GOT.toString());}
}
