package teste;
import android.graphics.*; import android.os.Bundle; import android.view.*; import android.widget.*;
/** A notebook to write by hand, like the real ones: welcome, icon without words, template, text tool and a blank page that opens a text box where it is touched. */
public class Caderno extends android.app.Activity {
    LinearLayout l; static final StringBuilder NOTAS = new StringBuilder();
    Button b(String s, Runnable r) { Button x = new Button(this); x.setAllCaps(false); x.setText(s); x.setOnClickListener(v -> r.run()); l.addView(x); return x; }
    void limpa() { l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); setContentView(l); }
    @Override protected void onCreate(Bundle s) { super.onCreate(s); limpa(); TextView t = new TextView(this); t.setText("Bem-vindo"); l.addView(t); b("Assinar Premium", () -> { NOTAS.append("ASSINOU"); inicio(); }); b("Pular", this::inicio); }
    void inicio() { limpa(); TextView t = new TextView(this); t.setText("Minhas páginas\n" + NOTAS); l.addView(t); ImageButton i = new ImageButton(this); i.setImageResource(android.R.drawable.ic_input_add); i.setContentDescription("Nova nota"); i.setOnClickListener(v -> modelo()); l.addView(i); b("Mais opções", this::mais); }
    void mais() { limpa(); b("Criar pasta", () -> { limpa(); EditText x = new EditText(this); x.setHint("Nome da pasta"); l.addView(x); b("Continuar", () -> { NOTAS.append("PASTA ").append(x.getText()).append('\n'); inicio(); }); }); }
    void modelo() { limpa(); b("Cornell", () -> {}); b("Criar", this::folha); }
    void folha() { limpa(); boolean[] texto = {false}; b("Caneta", () -> texto[0] = false); b("Texto", () -> texto[0] = true); FrameLayout f = new FrameLayout(this); f.setBackgroundColor(Color.WHITE); l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        f.setOnTouchListener((v, e) -> { if (e.getAction() == MotionEvent.ACTION_DOWN && texto[0] && f.getChildCount() == 0) { EditText x = new EditText(this); x.setTextColor(Color.BLACK); f.addView(x, new FrameLayout.LayoutParams(600, -2, Gravity.CENTER)); b("Concluir", () -> { NOTAS.append(x.getText()).append('\n'); inicio(); }); } return true; }); }
}
