package com.aiuniverse.nexus.core.fontes;

import com.aiuniverse.nexus.core.Act;
import com.aiuniverse.nexus.core.Anexo;
import com.aiuniverse.nexus.core.Env;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Specialty;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.Text;
import com.aiuniverse.nexus.core.business.link.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Where the numbers of Finanças come from without a file being downloaded: the bank (Open Finance) and the bills of Gmail and Drive.
 *  Everything is read, shown and only written with a yes. Tools start with "fin_", so question and answer never go to a model. */
public final class Fontes implements Specialty {
    public interface Port {
        /** Shows the statement and asks before entering, as with a file. */ String statement(String name, String ofx) throws Exception;
        /** Text of a PDF, read in the tablet. Null when it has a password or could not be read. */ String pdf(byte[] b);
        String twin(Anexo.Facts f); /** The problem, or empty. */ String enter(Anexo.Facts f);
        /** The person is in front of the screen: only then a "no" means no. */ boolean present();
    }
    private static final String SEEN = "google_vistos"; private static final int AT_ONCE = 8;
    private final Env env; private final Port port; private final Store store; public final Pluggy bank; public final Google google;
    public Fontes(Env e, Port p, Store s, Net n, Net.Keys k) { env = e; port = p; store = s; bank = new Pluggy(n, k); google = new Google(n, k); }

    private static final String GET = "(?:atualiz\\w+|traz\\w*|traga|busc\\w+|busque|pux\\w+|baix\\w+|peg\\w+|pegue|import\\w+|sincroniz\\w+|le(?:ia|r)?|ver|veja|verifi\\w+|procur\\w+|confir\\w+|confer\\w+)";
    private static final Pattern BANK = Pattern.compile("(?:" + GET + ") (?:o |os |a |as )?(?:meus? |minhas? |novos? )?(?:extratos?|movimentac\\w+|lancamentos)(?: (?:novos?|direto))? (?:d[oae]s?|no|pel[oa]) (?:meus? |minhas? )?(?:bancos?|contas? (?:do banco|bancarias?)|open finance|pluggy)|(?:atualiz\\w+|sincroniz\\w+) (?:o |os |meus? |com o )*(?:bancos?|open finance|extrato(?: do mes)?)"),
        BILLS = Pattern.compile("(?:" + GET + ") (?:se (?:tem|ha|chegou|chegaram) )?(?:os |as |o |a )?(?:meus? |minhas? |novos? |novas? )?(?:boletos?|faturas?|notas?(?: fiscais| fiscal)?|contas?(?: (?:a|para|pra) pagar)?)(?: (?:e|ou) (?:os |as )?(?:boletos?|faturas?|notas?(?: fiscais)?|contas?))? (?:no|nos|do|dos|na|da|em|que chegaram (?:no|na|por|pelo)|por|pelo) (?:meus? |minha )?(?:gmail|e ?mails?|drive|google(?: drive)?|caixa de entrada)(?: (?:e|ou) (?:no |do |meu )*(?:gmail|e ?mails?|drive|google))?|(?:tem|chegou|chegaram) (?:algum |alguma |novos? )?(?:boletos?|faturas?|contas?) (?:novos? |novas? )?(?:no|em|por) (?:meu )?(?:gmail|e ?mail|drive)");
    @Override public Act read(String said, boolean whole) { String k = Text.key(said); if (BANK.matcher(k).matches()) return new Act("fin_banco"); return BILLS.matcher(k).matches() ? new Act("fin_google") : null; }
    @Override public String[] tools() { return new String[]{
        "fin_banco|Finanças|Traz o extrato do banco pelo Open Finance, só leitura|Finanças|atualize meu extrato do banco||||banco conectado em Finanças|lança em Finanças só com o seu sim|2|ferramenta|o extrato foi lido|leitura|",
        "fin_google|Finanças|Procura boletos, faturas e notas no seu Gmail e Drive, só leitura|Finanças|procure boletos no meu e-mail||||Google conectado em Finanças|lança em Finanças só com o seu sim|2|ferramenta|os arquivos foram lidos|leitura|"}; }
    @Override public String run(Act a) throws Exception {
        try { return a.tool.equals("fin_banco") ? bank() : bills(); } catch (Net.Stop e) { return "SEM_DADOS: " + e.getMessage(); } catch (java.io.IOException e) { return "SEM_DADOS: Sem resposta da internet. Nada foi lançado."; }
    }
    private String bank() throws Exception {
        java.time.LocalDate t = env.now().toLocalDate(); if (bank.connected()) env.progress("Lendo o extrato do banco…"); Pluggy.Result r = bank.statements(bank.from(t), t); StringBuilder b = new StringBuilder(); int skipped = 0, odd = 0;
        for (Pluggy.Statement s : r.list) { skipped += s.pending; odd += s.foreign + s.unsure; if (s.count == 0) { b.append(s.name).append(": nenhum movimento novo no período. "); continue; } b.append(port.statement(s.name, s.ofx)).append(' '); }
        if (r.list.isEmpty() && r.notes.isEmpty()) b.append("Não achei conta corrente nesta conexão. "); if (skipped > 0) b.append(skipped).append(skipped == 1 ? " movimento ainda está pendente no banco e ficou" : " movimentos ainda estão pendentes no banco e ficaram").append(" para a próxima. "); if (odd > 0) b.append(odd).append(" em outra moeda ou sem dados completos ficaram de fora. "); for (String n : r.notes) b.append(n).append(' ');
        long left = bank.left(t); if (left <= 15) b.append(left <= 0 ? "O segredo da Pluggy já deve ter vencido: gere outro no site dela." : "O segredo da Pluggy vence em cerca de " + left + (left == 1 ? " dia" : " dias") + ". Gere outro no site dela."); if (!r.list.isEmpty()) bank.read(t); return b.toString().trim();
    }
    private String bills() throws Exception {
        if (google.connected()) env.progress("Procurando contas no Gmail e no Drive…"); List<Google.Item> all = google.list(45); List<Object> seen = new ArrayList<>(); Object old = store.read(SEEN) == null ? null : Json.parse(store.read(SEEN)); if (old instanceof List) seen.addAll(Json.list(old)); all.removeIf(i -> seen.contains(i.id)); if (all.isEmpty()) return "Não achei boleto, fatura ou nota nova no Gmail e no Drive, nos últimos 45 dias.";
        int in = 0, no = 0, hard = 0, late = Math.max(0, all.size() - AT_ONCE); StringBuilder names = new StringBuilder();
        for (Google.Item i : all.subList(0, Math.min(AT_ONCE, all.size()))) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException(); String text; try { text = port.pdf(google.file(i.id)); } catch (Net.Stop e) { text = null; } Anexo.Facts f = text == null ? null : Anexo.sort("application/pdf", text, 0, "", env.now().toLocalDate());
            boolean money = f != null && (f.kind == Anexo.Kind.BOLETO || f.kind == Anexo.Kind.NOTA || f.kind == Anexo.Kind.COMPROVANTE); if (!money || !f.sure()) { hard++; if (names.length() < 160) names.append(names.length() == 0 ? "" : ", ").append(i.name); if (port.present()) seen.add(i.id); continue; }
            boolean bill = f.kind == Anexo.Kind.BOLETO; String twin = port.twin(f), who = f.who.isEmpty() ? "" : (f.type.equals("entrada") ? " de " : " para ") + f.who, q = (twin.isEmpty() ? "" : "Atenção: já existe " + twin + ". ") + "Achei " + i.name + (i.from.isEmpty() ? "" : ", de " + i.from) + ". Lançar " + (bill ? "a conta" : f.type.equals("entrada") ? "a entrada" : "a saída") + " de " + Anexo.money(f.value) + who + (f.day == null ? "" : bill ? ", com vencimento em " + Anexo.br(f.day) : ", em " + Anexo.br(f.day)) + "?";
            if (!env.confirm(q)) { no++; if (port.present()) seen.add(i.id); continue; } String bad = port.enter(f); if (bad.isEmpty()) { in++; seen.add(i.id); } else hard++;
        }
        while (seen.size() > 600) seen.remove(0); store.write(SEEN, Json.write(seen));
        return (in == 0 ? "Não lancei nenhuma conta." : in == 1 ? "Lancei 1 conta em Finanças." : "Lancei " + in + " contas em Finanças.") + (no > 0 ? " " + no + (no == 1 ? " ficou" : " ficaram") + " de fora, como você pediu." : "") + (hard > 0 ? " Não consegui ler com certeza: " + names + ". Abra pelo clipe, se quiser lançar." : "") + (late > 0 ? " Ainda há " + late + " para ver: peça de novo." : "");
    }
    @Override public boolean owns(Map<String,Object> g) { return false; } @Override public boolean solved(Map<String,Object> g) { return false; } @Override public String lesson(Map<String,Object> g) { return ""; } @Override public String study(Map<String,Object> g, String x) { return ""; }
}
