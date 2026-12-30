import com.aiuniverse.nexus.core.business.*;
import com.aiuniverse.nexus.core.business.link.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;

/** Lê a Nuvemshop no GitHub e grava um arquivo com pedidos (sem cliente), preço e estoque (sem custo). args: empresa arquivo */
public class Robo {
    public static void main(String[] a) throws Exception {
        String loja = env("NUVEMSHOP_LOJA"), chave = env("NUVEMSHOP_CHAVE"), contato = env("NUVEMSHOP_CONTATO"); LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo")), de = hoje.minusMonths(3).withDayOfMonth(1); if (loja.isEmpty() || chave.isEmpty() || contato.isEmpty()) { System.out.println("Faltam os segredos NUVEMSHOP_LOJA, NUVEMSHOP_CHAVE e NUVEMSHOP_CONTATO."); System.exit(1); }
        Net.Keys k = new Net.Keys() { public String get(String n) { return n.endsWith(":token") ? chave : n.endsWith(":loja") ? loja : n.endsWith(":contato") ? contato : ""; } public void put(String n, String v) {} }; Company c = Company.named(a[0]); String r = Sync.nuvemshop(c, new Nuvemshop(Net.WEB, k, Net.REAL, c.id), hoje); System.out.println(r.replace("SEM_DADOS: ", "")); if (r.startsWith("SEM_DADOS")) System.exit(2); Files.write(Paths.get(a[1]), Sync.pack(c, de, hoje).getBytes(StandardCharsets.UTF_8));
    }
    static String env(String n) { String v = System.getenv(n); return v == null ? "" : v.trim(); }
}
