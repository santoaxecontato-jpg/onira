import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.acao.Sentido;
import com.aiuniverse.nexus.core.acao.Sentido.Intencao;
import java.time.LocalDateTime;

/** Leitor de mentira, por palavras, só para testar a Central sem a frente que interpreta. Não é o intérprete. */
public class eventosLeitor {
    private static final String[][] REGRAS = {
        {"AGUARDA", "aguardando|esperando"}, {"AUTORIZA", "ja aprovei|pode continuar|pode fazer|aprovado"}, {"NEGA", "nao autorize|nao quero|recusei"}, {"ADIA", "deixar para amanha"},
        {"RECLAMACAO", "nao recebi|atrasad|veio errado|reclamar|quebrad"}, {"ELOGIO", "gostei|otimo atendimento|amei"}, {"OPINIAO", "acho que"}, {"ORCAMENTO", "orcamento|quanto fica"},
        {"PEDIDO", "preciso|pode me|manda|quero|autorize|renove"}, {"PERGUNTA", "quanto|qual|posso|\\?"}, {"PAGAMENTO", "boleto|cobranca|pagamento|fatura|pix"}, {"PRAZO", "vence|ate amanha"},
        {"URGENCIA", "urgente"}, {"REUNIAO", "reuniao"}, {"INFORMA", "campanha|concluid|conclui|confirmado"}};
    static Sentido ler(String texto, LocalDateTime agora) {
        Sentido s = new Sentido(texto); String k = Text.key(texto) + (texto.contains("?") ? " ?" : ""); boolean naoPreciso = k.contains("nao precisa me mandar");
        for (String[] r : REGRAS) if (java.util.regex.Pattern.compile(r[1].equals("\\?") ? "\\?" : "\\b(?:" + r[1] + ")").matcher(k).find()) {
            Sentido.Parte p = new Sentido.Parte(Intencao.valueOf(r[0]), texto); if (naoPreciso && (r[0].equals("PEDIDO") || r[0].equals("ORCAMENTO"))) p.negada = true;
            if (r[0].equals("PRAZO")) p.quando = k.contains("amanha") ? agora.toLocalDate().plusDays(1).toString() : k.contains("semana que vem") || k.contains("proxima semana") ? agora.toLocalDate().plusDays(7).toString() : k.contains("mes que vem") ? agora.toLocalDate().plusDays(45).toString() : "";
            s.partes.add(p);
        }
        s.confianca = s.partes.isEmpty() ? 0.3 : 0.8; return s;
    }
}
