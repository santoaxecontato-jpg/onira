package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.nio.file.*;
import java.util.*;
/** The Android guide against a simulated tablet: catalogue, phrases, confirmation and honesty about what did not change. */
public final class GuiaTest {
    static int n = 0; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static final class Mem implements Store { final Map<String,String> m = new HashMap<>(); public String read(String k) { return m.get(k); } public void write(String k, String v) { m.put(k, v); } }
    /** A developer screen in English, two rows per page, with the wireless debugging question. */
    static final class Fake implements Guia.Port {
        boolean touch = true, stuck = false, readable = true, strange = false; int page = 0, taps = 0, backs = 0; String dialog = "", opened = "", front = "com.aiuniverse.nexus";
        final Map<String,String> set = new HashMap<>(); final Map<String,Boolean> sw = new LinkedHashMap<>(); final Map<String,String> keys = new HashMap<>(); final List<Integer> tapped = new ArrayList<>();
        Fake() { set.put("development_settings_enabled", "1"); row("Stay awake", "stay_on_while_plugged_in", false); row("USB debugging", "adb_enabled", true); row("Wireless debugging", "adb_wifi_enabled", true); row("Show taps", "show_touches", false); row("Pointer location", "pointer_location", false); }
        void row(String name, String key, boolean on) { sw.put(name, on); keys.put(name, key); set.put(key, on ? "1" : "0"); }
        public String read(String scope, String key) { return !readable && !key.equals("development_settings_enabled") ? null : set.get(key); }
        public boolean canTouch() { return touch; }
        public boolean open(String a) { opened = a; page = 0; front = "com.android.settings"; return true; }
        public String front() { return front; }
        public List<Guia.Row> rows() {
            List<Guia.Row> r = new ArrayList<>();
            if (!dialog.isEmpty()) { r.add(new Guia.Row(1, "texto", dialog.equals("wifi") ? "Allow wireless debugging on this network?" : "Factory reset?")); r.add(new Guia.Row(2, "botão", "Cancel")); r.add(new Guia.Row(3, "botão", "Allow")); return r; }
            List<String> names = new ArrayList<>(sw.keySet()); for (int i = page * 2; i < Math.min(names.size(), page * 2 + 2); i++) { r.add(new Guia.Row(i * 2 + 1, "botão", names.get(i) + " · some summary")); r.add(new Guia.Row(i * 2 + 2, sw.get(names.get(i)) ? "marcado" : "desmarcado", "(switchWidget)")); }
            return r;
        }
        public int switchOf(int id) { return id % 2 == 1 ? id + 1 : id; }
        public boolean tap(int id) {
            taps++; tapped.add(id);
            if (!dialog.isEmpty()) { if (id == 3) { flip("Wireless debugging", true); dialog = ""; } return true; }
            String name = new ArrayList<>(sw.keySet()).get((id - 1) / 2); if (id % 2 == 1) return true; // the row itself would only open a sub screen
            if (strange) { dialog = "reset"; return true; } if (stuck) return true; if (name.equals("Wireless debugging") && !sw.get(name)) { dialog = "wifi"; return true; } flip(name, !sw.get(name)); return true;
        }
        void flip(String name, boolean on) { sw.put(name, on); set.put(keys.get(name), on ? "1" : "0"); }
        public boolean scroll() { if ((page + 1) * 2 >= sw.size()) return false; page++; return true; }
        public void back() { backs++; }
        public void pause(long ms) {}
    }
    static boolean yes = true; static final List<String> asked = new ArrayList<>();
    static TestEnv env() { return new TestEnv() { @Override public boolean confirm(String t) { asked.add(t); return yes; } long t; @Override public long clock() { return t += 60_000; } @Override public void pause(long ms) {} }; }
    static String read(Core c, String said) { Reading r = c.interpreter.read(said); StringBuilder b = new StringBuilder(); if (r.operational()) for (Act a : r.acts) b.append(b.length() == 0 ? "" : " ; ").append(a); else b.append(r.toString()); return b.toString(); }

    public static void main(String[] x) throws Exception {
        // Catalogue.
        Set<String> names = new HashSet<>(), ids = new HashSet<>();
        // Values of android.provider.Settings.ACTION_* in the SDK jar.
        Set<String> actions = new HashSet<>(Arrays.asList("android.search.action.SEARCH_SETTINGS", "android.settings.action.MANAGE_OVERLAY_PERMISSION", "android.settings.action.MANAGE_WRITE_SETTINGS", "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS", "android.settings.ACTION_PRINT_SETTINGS"));
        for (String a : "ACCESSIBILITY ADD_ACCOUNT AIRPLANE_MODE ALL_APPS_NOTIFICATION APPLICATION_DEVELOPMENT AUTO_ROTATE BATTERY_SAVER BLUETOOTH CAPTIONING CAST DATA_USAGE DATE DEVICE_INFO DISPLAY DREAM HARD_KEYBOARD IGNORE_BATTERY_OPTIMIZATION INPUT_METHOD INTERNAL_STORAGE LOCALE LOCATION_SOURCE MANAGE_APPLICATIONS MANAGE_DEFAULT_APPS NFC NIGHT_DISPLAY NOTIFICATION_POLICY_ACCESS PRIVACY SECURITY SOUND SYNC USAGE_ACCESS USER_DICTIONARY VOICE_INPUT VPN WIFI WIRELESS ZEN_MODE_PRIORITY".split(" ")) actions.add("android.settings." + a + "_SETTINGS");
        actions.addAll(Arrays.asList("android.settings.SETTINGS", "android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION", "android.settings.MANAGE_UNKNOWN_APP_SOURCES"));
        ok(Guia.items().size() >= 70, "pelo menos 70: " + Guia.items().size());
        for (Guia.Item i : Guia.items()) {
            ok(ids.add(i.id) && names.add(Text.key(i.name)), "repetido: " + i.id);
            ok(!i.name.isEmpty() && i.what.length() > 10 && i.use.length() > 5 && i.steps.startsWith("Configurações > "), "linha incompleta " + i.id);
            ok(actions.contains(i.action), "action desconhecida " + i.id + " " + i.action);
            ok(i.type.equals(Guia.SWITCH) || i.type.equals(Guia.OPEN) || i.type.equals(Guia.EXPLAIN), "tipo " + i.id);
            ok(i.scope.isEmpty() || i.scope.matches("[GSY]") && !i.key.isEmpty(), "estado " + i.id);
            ok(!(i.risk.equals(Guia.SENSITIVE) && i.type.equals(Guia.SWITCH)) || !i.warn.isEmpty(), "chave sensível sem dizer o que expõe: " + i.id);
            ok(Guia.find(i.name) == i, "nome não acha: " + i.id);
        }
        for (String id : new String[]{"bloqueio_tela","biometria","contas","adicionar_conta","redefinir","oem","fontes_desconhecidas"}) ok(Guia.item(id).type.equals(Guia.OPEN), "só abre: " + id);
        ok(Guia.item("depuracao_usb").key.equals("adb_enabled") && Guia.item("depuracao_wifi").key.equals("adb_wifi_enabled"), "chaves de depuração");

        Fake p = new Fake(); TestEnv env = env(); Core core = new Core(env, new Mem()); core.learnField(new Guia(env, p));
        String[][] phrases = {
            {"desative a depuração por wifi nas opções do desenvolvedor", "android_ajuste{nome=Depuração por Wi-Fi,acao=desligar}"}, {"ONI, desative a depuração de Wi-Fi nas opções do desenvolvedor", "?"},
            {"desligue a depuração sem fio", "android_ajuste{nome=Depuração por Wi-Fi,acao=desligar}"}, {"ative a depuração USB", "android_ajuste{nome=Depuração USB,acao=ligar}"},
            {"o que é depuração USB e pra que serve", "android_explica{nome=Depuração USB}"}, {"para que serve o desbloqueio de OEM?", "android_explica{nome=Desbloqueio de OEM}"},
            {"como ativo o modo escuro", "android_explica{nome=Tema escuro}"}, {"como faço para ativar as opções do desenvolvedor", "android_explica{nome=Opções do desenvolvedor}"},
            {"ative o modo escuro", "android_ajuste{nome=Tema escuro,acao=ligar}"}, {"ligue o modo avião", "android_ajuste{nome=Modo avião,acao=ligar}"}, {"mostrar toques está ligado?", "android_estado{nome=Mostrar toques}"},
            {"a depuração wifi está ligada?", "android_estado{nome=Depuração por Wi-Fi}"}, {"abra as opções do desenvolvedor", "android_ajuste{nome=Opções do desenvolvedor,acao=abrir}"},
            {"desative a instalação", "-"}, {"ligue o desbloqueio de OEM", "android_ajuste{nome=Desbloqueio de OEM,acao=ligar}"},
        };
        for (String[] q : phrases) { String got = read(core, q[0]); if (q[1].equals("?")) ok(got.startsWith("android_ajuste{nome=Depuração por Wi-Fi"), q[0] + " → " + got); else if (q[1].equals("-")) ok(!got.contains("android_"), q[0] + " → " + got); else ok(got.equals(q[1]), q[0] + " → " + got); }
        // What already belonged to others stays exactly as it was.
        Core plain = new Core(env(), new Mem()); List<String> old = new ArrayList<>(Arrays.asList("desligue o wifi", "ligue o bluetooth", "ative a localização", "abra as configurações de wifi", "ligue o som", "desligue o som", "aumente o volume", "brilho automático", "abaixe o brilho", "como está a internet", "quanto tem de bateria", "abra o YouTube", "abra o bluetooth", "mostre as notificações", "mostre as contas", "o que é margem de lucro", "como ativo a campanha", "ative o modo avião e abra o waze", "a loja está ativa", "abra a agenda", "explique o que é juros"));
        for (String f : new String[]{"frases-dev", "frases-ia-externa", "frases-reserva"}) for (String l : Files.readAllLines(Paths.get("qa/core/" + f + ".tsv"))) if (!l.trim().isEmpty() && !l.startsWith("#")) old.add(l.split("\t")[0]);
        for (String s : old) ok(read(core, s).equals(read(plain, s)), "roubou a frase: " + s + " → " + read(core, s) + " em vez de " + read(plain, s));

        // The case that failed: turn wireless debugging off.
        asked.clear(); Core.Answer a = core.handle("desative a depuração por wifi nas opções do desenvolvedor", true);
        ok(asked.size() == 1 && asked.get(0).startsWith("Desligar Depuração por Wi-Fi?") && !p.sw.get("Wireless debugging") && p.taps == 1 && p.tapped.get(0) == 6 && p.sw.get("USB debugging") && p.backs == 1 && a.text.contains("desligado") && a.text.contains("Conferi"), a.text + asked + p.tapped);
        a = core.handle("desative a depuração por wifi", true); ok(a.text.contains("já está desligado") && p.taps == 1, a.text);
        // Turning it on says what it exposes and answers only the expected question.
        asked.clear(); yes = false; a = core.handle("ative a depuração por wifi", true); ok(asked.get(0).contains("sem cabo") && !p.sw.get("Wireless debugging") && p.taps == 1 && a.text.contains("não mudei"), a.text + asked);
        yes = true; a = core.handle("ligue a depuração por wifi", true); ok(p.sw.get("Wireless debugging") && a.text.contains("Conferi") && p.tapped.get(p.tapped.size() - 1) == 3, a.text + p.tapped);
        p.strange = true; a = core.handle("ligue mostrar toques", true); ok(a.text.contains("não esperava") && !p.sw.get("Show taps") && !p.dialog.isEmpty(), a.text); p.strange = false; p.dialog = "";
        // Nothing changed is said as nothing changed.
        p.stuck = true; a = core.handle("desative a depuração usb", true); ok(a.text.contains("continua ligado") && !a.text.contains("Conferi"), a.text); p.stuck = false;
        // Key Android does not give: the switch on screen is the proof.
        p.readable = false; a = core.handle("ative o permanecer ativo", true); ok(p.sw.get("Stay awake") && a.text.contains("pela chave na tela"), a.text); int taps = p.taps; a = core.handle("permanecer ativo está ligado?", true); ok(a.text.contains("ligado") && a.text.contains("sem tocar") && p.taps == taps, a.text); p.readable = true;
        // Row not on the screen.
        a = core.handle("ative o não manter atividades", true); ok(a.text.contains("Não achei a linha") && p.taps == taps, a.text);
        // Without the screen control service: opens and tells the missing step.
        p.touch = false; asked.clear(); p.opened = ""; a = core.handle("ligue o local do ponteiro", true); ok(a.text.contains("Acessibilidade") && a.text.contains("Não mudei") && !p.opened.isEmpty() && asked.isEmpty() && p.taps == taps, a.text); p.touch = true;
        // Developer options hidden: explains, does nothing.
        p.set.put("development_settings_enabled", "0"); p.opened = ""; a = core.handle("desative a depuração por wifi", true); ok(a.text.contains("7 vezes") && a.text.contains("Número da versão") && p.opened.isEmpty() && p.taps == taps, a.text); p.set.put("development_settings_enabled", "1");
        // Never touched by her.
        for (String s : new String[]{"ligue o desbloqueio de OEM", "desative o bloqueio de tela", "ative as fontes desconhecidas"}) { a = core.handle(s, true); ok(a.text.contains("não mudo sozinha") && p.taps == taps, s + " → " + a.text); }
        // A model asking gets the same confirmation, once.
        asked.clear(); yes = false; String r = core.fromModel(new Act("android_ajuste", "nome", "depuracao_usb", "acao", "desligar")); ok(asked.size() == 1 && p.sw.get("USB debugging") && r.contains("não mudei"), r); yes = true;
        ok(core.fromModel(new Act("android_explica", "nome", "teletransporte")).contains("Não conheço"), "função inexistente");
        ok(core.fromModel(new Act("android_ajuste", "nome", "Depuração USB", "acao", "explodir")).contains("ligar, desligar ou abrir"), "ação inválida");
        System.out.println("PASS " + n + " verificações do guia do Android (" + Guia.items().size() + " funções)");
    }
}
