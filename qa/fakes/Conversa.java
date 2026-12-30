package teste;
import android.os.*; import android.view.*; import android.widget.*;
/** Same shape as a chat screen: list, field, send, new chat, stop while answering. */
public class Conversa extends android.app.Activity {
    LinearLayout list; EditText in; Button send; int n = 0; final Handler h = new Handler(Looper.getMainLooper()); ScrollView sc;
    @Override protected void onCreate(Bundle b) { super.onCreate(b); LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); setContentView(box); Button novo = new Button(this); novo.setText("New chat"); novo.setAllCaps(false); novo.setOnClickListener(v -> { list.removeAllViews(); }); box.addView(novo);
        sc = new ScrollView(this); list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); sc.addView(list); box.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1)); LinearLayout row = new LinearLayout(this); in = new EditText(this); in.setHint("Reply to Claude"); row.addView(in, new LinearLayout.LayoutParams(0, -2, 1)); send = new Button(this); send.setAllCaps(false); send.setText("Send message"); row.addView(send); box.addView(row); send.setOnClickListener(v -> go()); }
    void line(String t) { TextView x = new TextView(this); x.setText(t); x.setTextSize(17); x.setPadding(20, 14, 20, 14); list.addView(x); }
    void go() { String t = in.getText().toString(); if (t.isEmpty() || send.getText().toString().startsWith("Stop")) return; in.setText(""); line(t); int me = ++n; send.setText("Stop response"); StringBuilder big = new StringBuilder("Uma frase muito longa"); for (int i = 0; i < 40; i++) big.append(" com mais detalhes"); String[] p = {"Parágrafo 1 da resposta " + me, big.toString(), "Parágrafo 3", "Parágrafo 4", "Parágrafo 5", "Parágrafo 6 com conteúdo", "Parágrafo 7 com conteúdo", "Parágrafo 8 com conteúdo", "Parágrafo 9 com conteúdo", "fim da resposta " + me};
        for (int i = 0; i < p.length; i++) { String s = p[i]; h.postDelayed(() -> line(s), 900 + i * 260); } h.postDelayed(() -> send.setText("Send message"), 900 + p.length * 260); }
}
