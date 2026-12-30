package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Cues;
import com.aiuniverse.nexus.core.Cues.Cue;
import com.aiuniverse.nexus.core.Diary;
import java.util.*;

/** The tablet's diary and the rules of the sounds. */
public final class DiaryTest {
    static int n; static void is(boolean ok, String what) { if (!ok) throw new AssertionError(what); n++; }
    static final long T = 1_798_000_000_000L; static List<String> raw; static void add(double min, String kind, String text, Object... kv) { Map<String,Double> m = new LinkedHashMap<>(); for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], ((Number) kv[i + 1]).doubleValue()); raw.add(Diary.write(T + (long) (min * 60000), kind, text, m)); }
    static Diary.Event first(Diary.Exit... e) { List<Diary.Event> l = Diary.explain(Diary.readAll(raw), Arrays.asList(e)); return l.isEmpty() ? null : l.get(0); }
    public static void main(String[] a) {
        raw = new ArrayList<>(); add(0, "frente", ""); add(1, "amostra", "", "bat", 80, "carga", 0, "temp", 31.5, "livre", 900, "calor", 0); add(6, "tela_apagou", "", "parado", 301, "limite", 300, "presa", 0, "calor", 0);
        Diary.Event e = first(); is(e.sure && !e.bad && e.title.contains("falta de uso"), e.title); is(e.evidence.contains("31,5 °C") && e.evidence.contains("80%"), e.evidence);
        raw = new ArrayList<>(); add(0, "frente", ""); add(6, "tela_apagou", "", "parado", 20, "limite", 300, "presa", 1, "calor", 0); e = first(); is(!e.sure && e.title.contains("segurando") && e.why.contains("não informa"), e.why);
        raw = new ArrayList<>(); add(1, "amostra", "", "bat", 2, "carga", 0, "temp", 30, "calor", 0); add(2, "tela_apagou", "", "parado", 5, "limite", 300, "presa", 1); is(first().title.contains("bateria no fim"), "bateria");
        raw = new ArrayList<>(); add(1, "amostra", "", "bat", 60, "carga", 1, "temp", 49, "calor", 3); add(2, "tela_apagou", "", "parado", 5, "limite", 300, "presa", 1); is(first().title.contains("quente"), "calor");
        // Reboots: announced or not, and the hypothesis follows the last measure.
        raw = new ArrayList<>(); add(1, "amostra", "", "bat", 60, "temp", 30); add(2, "desligando", ""); add(5, "ligou", ""); is(first().sure && first().title.contains("desligado ou reiniciado"), "avisado");
        raw = new ArrayList<>(); add(1, "amostra", "", "bat", 60, "temp", 30); add(50, "ligou", ""); e = first(); is(!e.sure && e.bad && e.why.contains("Hipóteses") && e.why.contains("assistência"), e.why);
        raw = new ArrayList<>(); add(1, "amostra", "", "bat", 4, "temp", 30); add(50, "ligou", ""); is(first().why.contains("bateria acabou"), "acabou"); raw = new ArrayList<>(); add(1, "amostra", "", "bat", 64, "temp", 48.5); add(50, "ligou", ""); is(first().why.contains("calor"), "calor");
        // What Android recorded about the app.
        raw = new ArrayList<>(); add(1, "amostra", "", "bat", 60, "temp", 30, "livre", 120); e = first(new Diary.Exit(T + 120000, 3, "")); is(e.sure && e.bad && e.title.contains("memória") && e.evidence.contains("120 MB"), e.evidence); is(first(new Diary.Exit(T + 120000, 10, "")) == null, "fechar por vontade própria não é falha");
        raw = new ArrayList<>(); add(1, "desenho", "encerrado pelo Android por memória"); is(first().sure && first().why.contains("memória"), "desenho"); raw.add("lixo|"); raw.add(""); raw.add("a|b"); is(Diary.readAll(raw).size() == 1, "linha estragada é ignorada"); is(!Diary.write(1, "a|b", "x\ny|z", null).substring(2).contains("\n"), "texto limpo");
        raw = new ArrayList<>(); is(Diary.speak(Diary.explain(Diary.readAll(raw), new ArrayList<>()), T).contains("Ainda não registrei"), "vazio"); add(1, "ligou", ""); String s = Diary.speak(Diary.explain(Diary.readAll(raw), new ArrayList<>()), T + 7_200_000); is(s.contains("um problema") && s.contains("não é certeza"), s);
        // Sounds.
        Cues c = new Cues(); is(c.allow(Cue.OPEN, 1000), "abre"); is(!c.allow(Cue.BACK, 1100), "dois juntos"); is(c.allow(Cue.FAIL, 1150), "a falha sempre passa"); is(!c.allow(Cue.OPEN, 1300), "nada por cima da falha");
        c = new Cues(); is(c.allow(Cue.NAME, 0), "nome"); is(!c.allow(Cue.OPEN, 900), "o nome já diz que está ouvindo"); is(c.allow(Cue.HEARD, 4000), "fim da fala"); is(!c.allow(Cue.SENT, 5000), "encaminhado logo depois não repete"); is(c.allow(Cue.SPEAK, 7000), "vai falar");
        c = new Cues(); c.allow(Cue.HEARD, 0); is(c.allow(Cue.SENT, 2500), "demorou: confirma"); is(!c.allow(Cue.SPEAK, 3500), "resposta imediata sem outro som"); c = new Cues(); c.level = "completo"; c.allow(Cue.HEARD, 0); is(c.allow(Cue.SENT, 900), "completo toca todos");
        c = new Cues(); c.level = "essencial"; is(!c.allow(Cue.SPEAK, 0) && !c.allow(Cue.SENT, 9000) && c.allow(Cue.HEARD, 20000), "essencial"); c = new Cues(); c.off.add(Cue.NAME); is(!c.allow(Cue.NAME, 0) && c.allow(Cue.OPEN, 10), "som desligado não segura os outros"); c.on = false; is(!c.allow(Cue.FAIL, 99999), "tudo desligado");
        is(Cues.opening(-1, -1) == Cue.OPEN && Cues.opening(600, -1) == Cue.BACK && Cues.opening(60000, -1) == Cue.OPEN && Cues.opening(600, 400) == null, "abrir, voltar, continuar");
        System.out.println("PASS diário do tablet e sons: " + n + " verificações");
    }
}
