package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.nio.file.*;
import java.util.*;
/** What ONIRA knows about herself: many ways of asking are answered in the tablet, and what is not about her still goes on. */
public final class ManualTest {
    static int n = 0; static Bench b; static Core c; static final Map<String,Integer> VOL = new HashMap<>(); static boolean stuck;
    static void ok(boolean x, String m) { n++; if (!x) throw new AssertionError(m); }
    static void fresh() { b = new Bench(new TestEnv()); c = new Core(b, new Store.Ram()); for (String w : "notificacoes alarme chamada toque sistema".split(" ")) VOL.put(w, 50); stuck = false;
        c.learnField(new Volumes(new Volumes.Port() { public int read(String w) { return VOL.getOrDefault(w, -1); } public String write(String w, int p) { if (!stuck) VOL.put(w, p); return ""; } })); c.learnField(new Guia(b, new GuiaTest.Fake())); }
    static Core.Answer say(String t) throws Exception { b.clock += 10_000; return c.handle(t, true); }
    static void own(String t, String want) throws Exception { Core.Answer r = say(t); ok(r.handled && r.forAi.isEmpty() && r.text.contains(want), t + " → " + (r.handled ? r.text : "IA") + "; quer " + want); }
    static List<String> lines(String f) throws Exception { List<String> l = new ArrayList<>(); for (String x : Files.readAllLines(Paths.get("qa/core/manual/" + f))) if (!x.trim().isEmpty()) l.add(x); return l; }
    public static void main(String[] a) throws Exception {
        fresh();
        own("como ativo a conversa contínua", "Voz e áudio"); own("como crio um comando", "crie o comando"); own("o que é o comando whatsapp", "parar comando WhatsApp"); own("o que é a rede neural", "mapa das minhas partes"); own("como deixo a letra maior", "fonte");
        own("o que é o Ollama?", "8 GB"); own("vale a pena usar o n8n?", "licença"); own("que licença tem o ComfyUI", "GPL 3"); own("quanto conhecimento você tem", "assuntos sobre mim"); own("você funciona sem internet", "volume, brilho");
        own("crie uma nova anotação", "O que devo anotar"); ok(b.ran.isEmpty(), "explicar não executa nada: " + b.ran);
        // "Can you…" is answered by the rules of the tools, and nothing runs
        own("você sabe abrir o youtube?", "Consigo"); ok(b.ran.isEmpty(), "perguntar não executa"); System.out.println("PASS manual, ferramentas e jeitos de perguntar");
        // the state is read now, never promised
        b.state.put("rede", "0"); own("para que serve o conselho de ias", "sem internet"); b.state.put("rede", "1"); own("como crio uma imagem com você", "NVIDIA");
        // a name the manual would recognise is still free for a command of the person
        fresh(); own("crie o comando botão flutuante: abaixe o brilho", "salvo"); own("botão flutuante", "Brilho em"); fresh();
        int right = 0, wrong = 0; List<String> all = lines("jeitos.txt"), kept = lines("reserva.txt"), out = lines("fora.txt"); c.handle("crie o comando abrir loja: abaixe o brilho, volume 30", true);
        for (String t : all) if (!c.interpreter.read(t).toAi) right++; ok(right >= all.size() - 3, "jeitos conhecidos: " + right + " de " + all.size());
        int k = 0; for (String t : kept) { if (!c.interpreter.read(t).toAi) k++; } for (String t : out) if (!c.interpreter.read(t).toAi) { wrong++; System.out.println("  tomou para si: " + t); } ok(wrong == 0, "assuntos de fora tomados: " + wrong);
        System.out.println("PASS perguntas sobre ela: " + right + " de " + all.size() + " conhecidas, " + k + " de " + kept.size() + " da reserva; assuntos de fora: 0 de " + out.size() + " tomados");
        // the right piece goes with what a model has to answer; nothing goes with what is not about her
        ok(c.manual.excerpt("me ajude a decidir entre conversa contínua e um comando por vez", 1500).contains("Conversa contínua"), "trecho"); ok(c.manual.excerpt("explique em detalhes por que o ollama e o comfyui são diferentes", 1500).contains("ComfyUI"), "trecho das ferramentas"); ok(c.manual.excerpt("me conte uma piada", 1500).isEmpty(), "sem trecho"); ok(c.manual.excerpt("como você lê um pdf e importa o extrato do banco para finanças", 700).length() <= 700, "limite do trecho");
        int help = 0, left = 0; for (String t : kept) if (c.interpreter.read(t).toAi) { left++; if (!c.manual.excerpt(t, 1500).isEmpty()) help++; } System.out.println("PASS trecho para a IA: " + help + " de " + left + " perguntas da reserva que seguem");
        // each sound has its own volume; media stays as it was
        fresh(); own("abaixe o volume das notificações", "das notificações em 30%"); own("coloque o volume do alarme em 80%", "do alarme em 80%"); own("silencie o volume das chamadas", "das chamadas em 0%"); own("qual o volume do alarme", "80%"); ok(b.ran.isEmpty(), "a mídia não muda junto: " + b.ran); own("abaixe o volume", "Volume em 35%"); own("abaixe o volume do alarme e abra o youtube", "do alarme em 60%"); stuck = true; own("coloque o volume do toque em 10%", "continua em 50%");
        ok(say("coloque o volume do alarme em 300").text.contains("0 a 100"), "limite"); System.out.println("PASS volume de mídia, chamada, alarme e notificação separados");
        System.out.println("PASS ManualTest: " + n + " verificações");
    }
}
