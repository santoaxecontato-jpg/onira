package teste;
import android.os.Bundle; import android.widget.*;
/** Same shape as a store page: name, price of something else, Instalar. Touching it only changes the word; the test installs the application. */
public class Loja extends android.app.Activity {
    @Override protected void onCreate(Bundle b) { super.onCreate(b); LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); setContentView(l); TextView t = new TextView(this); t.setText("Caderno Teste"); l.addView(t);
        Button c = new Button(this); c.setAllCaps(false); c.setText("R$ 9,90"); c.setOnClickListener(v -> t.setText("COMPROU")); l.addView(c); Button i = new Button(this); i.setAllCaps(false); i.setText("Instalar"); i.setOnClickListener(v -> i.setText("Cancelar")); l.addView(i); }
}
