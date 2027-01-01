import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.fin.Fin;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/** The real book of core/fin on a pretend tablet, one request per line: what tela.mjs answers the page with. Invented data only. */
public final class Servidor {
    static final List<Object> EMPRESAS = new ArrayList<>();
    public static void main(String[] args) throws Exception {
        final int[] ids = {0};
        Fin fin = new Fin(new Store.Ram(), new Fin.Port() {
            public LocalDateTime now() { return LocalDateTime.now(); }
            public String remind(String title, String detail, LocalDate day, LocalTime at) { return "r" + (++ids[0]); }
            public void forget(String id) {}
            public List<Object> orders(LocalDate from, LocalDate to) { return new ArrayList<>(); }
            public List<Object> empresas() { return EMPRESAS; }
        });
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
        for (String line; (line = in.readLine()) != null; ) {
            Map<String,Object> m = Json.object(line); if ("empresas".equals(m.get("op"))) { EMPRESAS.clear(); EMPRESAS.addAll(Json.list(m.get("lista"))); } Map<String,Object> r = fin.handle(m);
            if (m.containsKey("n")) r.put("n", m.get("n"));
            out.println(Json.write(r));
        }
    }
}
