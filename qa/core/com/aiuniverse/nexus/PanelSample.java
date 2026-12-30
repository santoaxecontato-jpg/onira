package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
/** Prints the panel after a short, simulated session: the screen test uses the real format of the core. */
public final class PanelSample {
    public static void main(String[] a) throws Exception {
        Bench b = new Bench(new TestEnv()); Core c = new Core(b, new Store.Ram()); String[] say = {"abaixe o brilho e abra o youtube","quanto tem de bateria","sempre que eu disser modo trabalho, diminua o brilho para 40% e abra a agenda","modo trabalho","joga a luz pra 35","derruba o barulho pra 10"}; for (String s : say) { b.clock += 10_000; c.handle(s, true); }
        c.evolution.cycle(p -> p.contains("joga a luz") ? CoreTest.REAL : "{\"molde\":\"derruba o barulho pra {n}\",\"comando\":\"volume {n}\",\"parecidos\":[]}", false); b.clock += 10_000; c.handle("joga a luz pra 35", true); c.wentToAi("acende a luz da sala"); b.denied.add("arquivos"); b.broken.add("clima"); b.clock += 10_000; c.handle("clima em Salvador", true);
        System.out.println(c.panel());
    }
}
