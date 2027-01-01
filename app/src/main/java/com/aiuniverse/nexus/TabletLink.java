package com.aiuniverse.nexus;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.Vibrator;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.provider.Settings;
import com.aiuniverse.nexus.core.Act;
import com.aiuniverse.nexus.core.AcoesTablet;
import com.aiuniverse.nexus.core.Text;
import java.io.File;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The tablet side of {@link AcoesTablet}. Only what Android gives to an ordinary application: no root, no adb, no protected setting. Each action is looked at again before it is called done. */
final class TabletLink implements AcoesTablet.Port {
    private static final Locale PT = new Locale("pt", "BR"); private static final String NO = "SEM_DADOS: ";
    private static final Pattern LINE = Pattern.compile("^(\\d+) \\[([^\\]]+)\\] (.*)$");
    private final Context app; private final AgentTools tools; private final AgentTools.Host host;
    TabletLink(Context c, AgentTools t, AgentTools.Host h) { app = c.getApplicationContext(); tools = t; host = h; }

    /** A refusal or a missing permission is said plainly, never as a failure. */
    @Override public String faz(Act a) throws Exception {
        String r; try { r = faz1(a); } catch (AgentTools.Denied e) { return NO + "Certo, não fiz."; } catch (IllegalStateException | SecurityException | IllegalArgumentException e) { r = e.getMessage() == null ? NO + "O Android não deixou." : e.getMessage().startsWith("PERMISSAO: ") ? e.getMessage() : NO + e.getMessage(); }
        return r.startsWith("PERMISSAO: ") ? NO + Character.toUpperCase(r.charAt(11)) + r.substring(12) : r;
    }
    private String faz1(Act a) throws Exception {
        String op = a.arg("acao"), v = a.arg("valor");
        switch (a.tool) {
            case "aparelho": return aparelho(op, v, model(a));
            case "aparelho_info": return info(a.arg("o"));
            case "tela_agir": return tela(op, a.arg("texto"), model(a));
            case "arquivo_nome": return arquivo(op, a.arg("nome"), a.arg("para"));
            case "contato": if (model(a) && !op.equals("abrir") && !op.equals("criar") && !host.confirm("Uma IA pediu para procurar " + a.arg("nome") + " nos seus contatos. Ela vai ver o nome e o número ou e-mail. Permitir?")) throw new AgentTools.Denied(); return contato(op, a.arg("nome"), a.arg("numero"), a.arg("texto"));
            case "relogio": return relogio(op);
            case "app_pagina": return pagina(op, a.arg("nome"));
            default: return NO + "Não conheço essa ação.";
        }
    }
    /** The core marks what a model asked for with the words of the contract, never with the person's. */
    private static boolean model(Act a) { com.aiuniverse.nexus.core.ToolBook.Tool t = com.aiuniverse.nexus.core.ToolBook.get(a.tool); return a.said == null || a.said.isEmpty() || t != null && a.said.equals(t.about); }
    private boolean start(Intent i) { ScreenService s = ScreenService.get(); try { (s != null ? s : app).startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { ErrLog.add("abrir " + i.getAction(), e); return false; } }
    private ScreenService touch() { ScreenService s = ScreenService.get(); if (s == null) throw new IllegalStateException("PERMISSAO: para isso eu preciso do controle de tela. Ative em Ajustes, Permissões, Controlar a tela."); return s; }
    private void home() { start(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); }
    private static boolean wait(int ms, java.util.function.BooleanSupplier ok) throws InterruptedException { long end = SystemClock.uptimeMillis() + ms; while (!ok.getAsBoolean()) { if (SystemClock.uptimeMillis() > end) return false; Thread.sleep(100); } return true; }

    /* ---- The tablet ---- */
    private String aparelho(String op, String v, boolean model) throws Exception {
        switch (op) {
            case "print": return print(v);
            case "print_compartilhar": { String r = print(""); return r.startsWith("Print feito") ? "Print feito. " + arquivo("compartilhar", "ultimo print", "") : r; }
            case "gravar_audio": return start(new Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)) || tools.openApp("gravador").startsWith("Abri") ? "Abri o gravador. Toque para começar." : NO + "Este tablet não tem gravador de voz. Posso procurar um: diga instale um gravador de voz.";
            case "bloquear": { ScreenService s = touch(); s.hide(); if (!s.lock()) return NO + "O Android não aceitou bloquear a tela."; return wait(4000, () -> !app.getSystemService(PowerManager.class).isInteractive()) ? "Tela bloqueada." : NO + "Pedi o bloqueio, mas a tela continua acesa."; }
            case "menu_desligar": return touch().global("energia") ? "Abri o menu de energia. O Android só deixa você tocar em Desligar ou Reiniciar." : NO + "O Android não abriu o menu de energia.";
            case "ajustes_rapidos": return touch().global("rapidos") ? "Abri as configurações rápidas." : NO + "O Android não abriu as configurações rápidas.";
            case "fechar_avisos": return touch().global("fechar") ? "Fechei a barra." : NO + "Não consegui fechar a barra.";
            case "dividir_tela": return touch().global("dividir") ? "Pedi a tela dividida. Escolha o outro aplicativo ao lado. Se nada mudou, o aplicativo aberto não aceita dividir a tela." : NO + "Este aplicativo não aceita dividir a tela.";
            case "lanterna": return torch(!v.startsWith("des"));
            case "bluetooth": return bluetooth(!v.startsWith("des"));
            case "silencioso": case "vibrar": case "som_normal": return ringer(op);
            case "nao_perturbe": return quiet(!v.startsWith("des"));
            case "tempo_tela": return timeout(v);
            case "fonte": return letters(v);
            case "girar": return turn(v);
            case "limpar_avisos": { if (!Avisos.listening()) return "PERMISSAO: para limpar os avisos, ative “OFOM · notificações” em Ajustes, Permissões."; if (model && !host.confirm("Limpar todas as notificações da barra?")) throw new AgentTools.Denied(); int n = Avisos.clear(); return n == 0 ? "Não havia aviso para limpar." : n == 1 ? "Limpei 1 aviso." : "Limpei " + n + " avisos. Os fixos, de aplicativo em uso, ficam."; }
            case "copiar": { ClipboardManager c = app.getSystemService(ClipboardManager.class); c.setPrimaryClip(ClipData.newPlainText("OFOM", v)); return v.isEmpty() ? NO + "Diga o texto que devo copiar." : "Copiei: " + (v.length() > 80 ? v.substring(0, 80) + "…" : v) + ". É só colar."; }
            case "copiado": { if (model && !host.confirm("Uma IA pediu para ler o que você copiou. Permitir?")) throw new AgentTools.Denied(); ClipboardManager c = app.getSystemService(ClipboardManager.class); ClipData d = c.getPrimaryClip(); CharSequence t = d == null || d.getItemCount() == 0 ? null : d.getItemAt(0).coerceToText(app); if (t == null || t.length() == 0) return MainActivity.resumed ? "Não há nada copiado." : NO + "O Android só me deixa ver o que está copiado com a OFOM aberta na tela."; String s = t.toString(); return AgentLogic.secretText(s) ? "O que está copiado parece senha ou código. Não leio em voz alta." : "Está copiado: " + (s.length() > 600 ? s.substring(0, 600) + "…" : s); }
            case "limpar_copia": app.getSystemService(ClipboardManager.class).clearPrimaryClip(); return "Limpei a área de transferência.";
            case "foto": return photo();
            case "video": return start(new Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)) ? "Abri a câmera em vídeo. Toque no botão vermelho para começar." : NO + "Nenhuma câmera abriu.";
            case "pular": return skip(v);
            default: return NO + "Não conheço essa ação do tablet.";
        }
    }
    private static List<File> newest(long since, String... dirs) { List<File> l = new ArrayList<>(); for (String d : dirs) { File[] fs = new File(Environment.getExternalStorageDirectory(), d).listFiles(f -> f.isFile() && !f.getName().startsWith(".") && f.lastModified() >= since && f.length() > 0); if (fs != null) l.addAll(Arrays.asList(fs)); } l.sort(Comparator.comparingLong(File::lastModified).reversed()); return l; }
    private static final String[] PRINTS = {"Pictures/Screenshots", "DCIM/Screenshots", "Pictures/ScreenShots", "Screenshots"}, CAMERA = {"DCIM/Camera", "DCIM/100ANDRO", "Pictures", "DCIM"};
    private String print(String of) throws Exception {
        ScreenService s = touch(); if (!of.isEmpty()) { String r = tools.openApp(of); if (!r.startsWith("Abri")) return r; wait(8000, () -> !MainActivity.resumed); Thread.sleep(2500); }
        if (Protegido.is(app, s.currentPackage())) return NO + "Não tiro print de tela de banco nem de senhas.";
        long fresh = AgentTools.openedAt + 3000 - SystemClock.uptimeMillis(); if (of.isEmpty() && fresh > 0) Thread.sleep(fresh); // the application asked for in the same sentence is still opening
        s.hide(); s.bubbleHide(); Thread.sleep(500); long t = System.currentTimeMillis() / 1000 * 1000 - 1000; boolean ok = s.global("print");
        try { if (!ok) return NO + "O Android não aceitou o print.";
            if (!AgentTools.filesAllowed()) { Thread.sleep(1500); return "ENVIADO: Pedi o print ao Android. Ele fica em Imagens, Screenshots. Com o acesso aos arquivos ligado eu também confiro e compartilho."; }
            boolean got = wait(12000, () -> !newest(t, PRINTS).isEmpty()); if (!got) return NO + "Pedi o print, mas não apareceu arquivo novo. Essa tela pode ser protegida contra captura.";
            return "Print feito e guardado em " + newest(t, PRINTS).get(0).getParentFile().getName() + ". Diga \"mostre o print\" ou \"compartilhe o print\".";
        } finally { if (!MainActivity.resumed) VoiceChat.appShown(false); }
    }
    private String torch(boolean on) throws Exception {
        CameraManager c = app.getSystemService(CameraManager.class); String id = null; for (String x : c.getCameraIdList()) if (Boolean.TRUE.equals(c.getCameraCharacteristics(x).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) { id = x; break; }
        if (id == null) return NO + "Este tablet não tem luz de flash, então não há lanterna."; c.setTorchMode(id, on); return on ? "Lanterna acesa." : "Lanterna apagada.";
    }
    private String bluetooth(boolean on) throws Exception {
        if (!app.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)) return NO + "Este tablet não tem Bluetooth."; java.util.function.BooleanSupplier is = () -> Settings.Global.getInt(app.getContentResolver(), "bluetooth_on", 0) != 0; String word = on ? "ligado" : "desligado";
        if (is.getAsBoolean() == on) return "O Bluetooth já está " + word + "."; ScreenService s = ScreenService.get();
        if (s != null) { s.global("rapidos"); boolean hit = false; for (int i = 0; i < 8 && !hit; i++) { Thread.sleep(700); hit = s.tile("(?i)bluetooth\\b.*"); if (!hit && i == 4) s.swipe(true); } boolean ok = hit && wait(8000, () -> is.getAsBoolean() == on); s.global("fechar"); if (ok) return "Bluetooth " + word + "."; Thread.sleep(900);
            // No such button up there: the switch inside Settings, by its names on Android 13.
            if (start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)) && wait(8000, () -> s.currentPackage().contains("settings"))) { Thread.sleep(1500); String use = "(?i)(?:usar (?:o )?bluetooth|use bluetooth)\\b.*";
                int row = find(s, use, false); if (row == 0 && press(s, "(?i)(?:prefer[êe]ncias de conex[ãa]o|connection preferences)\\b.*")) { Thread.sleep(1500); if (press(s, "(?i)bluetooth\\b.*")) Thread.sleep(1500); row = find(s, use, false); }
                if (row > 0) { int key = s.switchOf(row); s.tap(key > 0 ? key : row, false); if (wait(8000, () -> is.getAsBoolean() == on)) { home(); return "Bluetooth " + word + "."; } } } }
        return start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) ? NO + "Não consegui mudar o Bluetooth sozinha. Abri a tela: toque na chave." : NO + "Não consegui mudar o Bluetooth.";
    }
    private static final String DND = "PERMISSAO: para silenciar o tablet, ative “OFOM · notificações” em Ajustes, Permissões.";
    private String ringer(String op) {
        AudioManager m = app.getSystemService(AudioManager.class); int want = op.equals("silencioso") ? AudioManager.RINGER_MODE_SILENT : op.equals("vibrar") ? AudioManager.RINGER_MODE_VIBRATE : AudioManager.RINGER_MODE_NORMAL;
        if (op.equals("vibrar")) { Vibrator b = app.getSystemService(Vibrator.class); if (b == null || !b.hasVibrator()) return NO + "Este tablet não vibra. Posso colocar no silencioso."; }
        try { if (op.equals("som_normal") && nm().isNotificationPolicyAccessGranted()) nm().setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL); m.setRingerMode(want); } catch (SecurityException e) { return DND; }
        return m.getRingerMode() != want ? NO + "O Android não aceitou mudar o modo do som." : op.equals("silencioso") ? "Tablet no silencioso: avisos e toques mudos. A música e a minha voz continuam." : op.equals("vibrar") ? "Tablet só vibrando." : "Som dos avisos de volta ao normal.";
    }
    private NotificationManager nm() { return app.getSystemService(NotificationManager.class); }
    private String quiet(boolean on) throws InterruptedException {
        if (!nm().isNotificationPolicyAccessGranted()) return DND; nm().setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL);
        return wait(3000, () -> (nm().getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) == on) ? on ? "Não perturbe ligado." : "Não perturbe desligado." : NO + "Pedi, mas o Não perturbe não mudou.";
    }
    private boolean write() { return Settings.System.canWrite(app); }
    private static final String WRITE = "PERMISSAO: ative \"Alterar ajustes do sistema\" para a OFOM em Ajustes, Permissões.";
    private String timeout(String v) {
        if (!write()) return WRITE; Matcher m = Pattern.compile("(\\d+) ?(\\w*)").matcher(v); if (!m.find()) return NO + "Diga em quanto tempo a tela deve apagar.";
        long ms = Long.parseLong(m.group(1)) * (m.group(2).startsWith("s") ? 1000L : m.group(2).startsWith("h") ? 3_600_000L : 60_000L), to = Math.max(15_000, Math.min(1_800_000, ms));
        Settings.System.putInt(app.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, (int) to); int is = Settings.System.getInt(app.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 0);
        return is != to ? NO + "O Android não aceitou esse tempo." : "A tela agora apaga depois de " + (is < 60_000 ? is / 1000 + " segundos" : is / 60_000 + (is == 60_000 ? " minuto" : " minutos")) + " sem toque." + (to < ms ? " É o máximo que o Android aceita." : to > ms ? " É o mínimo que o Android aceita." : "");
    }
    private String letters(String v) {
        if (!write()) return WRITE; float now = Settings.System.getFloat(app.getContentResolver(), Settings.System.FONT_SCALE, 1f), to = v.equals("+") ? now + .15f : v.equals("-") ? now - .15f : 1f; to = Math.round(Math.max(.85f, Math.min(1.45f, to)) * 100) / 100f;
        if (Math.abs(to - now) < .01f) return v.equals("+") ? "A letra já está no maior tamanho." : v.equals("-") ? "A letra já está no menor tamanho." : "A letra já está no tamanho normal.";
        Settings.System.putFloat(app.getContentResolver(), Settings.System.FONT_SCALE, to); float is = Settings.System.getFloat(app.getContentResolver(), Settings.System.FONT_SCALE, 1f);
        return Math.abs(is - to) > .02f ? NO + "O Android não aceitou mudar a letra." : "Letra em " + Math.round(is * 100) + "%. Vale para o Android e os aplicativos que acompanham.";
    }
    private String turn(String v) {
        if (!write()) return WRITE; android.content.ContentResolver r = app.getContentResolver(); boolean auto = v.startsWith("auto");
        if (!auto) { android.view.Display d = app.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(android.view.Display.DEFAULT_DISPLAY); android.graphics.Point p = new android.graphics.Point(); d.getRealSize(p); int now = d.getRotation(); boolean wide = (p.x > p.y) == (now % 2 == 0); // held as it was made, is it lying down?
            Settings.System.putInt(r, Settings.System.USER_ROTATION, v.equals("travar") ? now : v.startsWith("deit") ? wide ? 0 : 1 : wide ? 1 : 0); }
        Settings.System.putInt(r, Settings.System.ACCELEROMETER_ROTATION, auto ? 1 : 0); boolean ok = Settings.System.getInt(r, Settings.System.ACCELEROMETER_ROTATION, -1) == (auto ? 1 : 0);
        return !ok ? NO + "O Android não aceitou mudar a rotação." : auto ? "Rotação automática ligada." : v.equals("travar") ? "Rotação travada como está." : "Tela " + (v.startsWith("deit") ? "deitada" : "em pé") + ", com a rotação travada. Aplicativo que só tem uma posição não muda.";
    }
    private String photo() throws Exception {
        long t = System.currentTimeMillis() - 1000; if (!start(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) && !tools.openApp("camera").startsWith("Abri")) return NO + "Nenhuma câmera abriu.";
        ScreenService s = ScreenService.get(); String hand = "Abri a câmera. Toque no botão para tirar a foto."; if (s == null) return hand; wait(8000, () -> !MainActivity.resumed); Thread.sleep(2500);
        int id = find(s, "(?i)(?:.*\\b)?(?:obturador|tirar (?:uma )?foto|shutter|take (?:a )?(?:photo|picture)|capturar(?: foto)?|disparador)\\b.*", true); if (id == 0 || !s.tap(id, false)) return hand;
        return AgentTools.filesAllowed() && wait(9000, () -> !newest(t, CAMERA).isEmpty()) ? "Foto tirada e guardada. Diga \"mostre a última foto\"." : "ENVIADO: Toquei no botão da câmera. Confira a foto na tela.";
    }
    private String skip(String v) {
        int s; try { s = Integer.parseInt(v); } catch (NumberFormatException e) { return NO + "Diga quantos segundos."; } String said = (s < 0 ? "Voltei " : "Avancei ") + Math.abs(s) + " segundos.";
        try { for (MediaController c : app.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(app, Avisos.class))) { PlaybackState p = c.getPlaybackState(); if (p == null || p.getState() != PlaybackState.STATE_PLAYING) continue; long at = p.getPosition() + SystemClock.elapsedRealtime() - p.getLastPositionUpdateTime(); c.getTransportControls().seekTo(Math.max(0, at + s * 1000L)); return said; } } catch (SecurityException e) { /* only the player of OFOM, then */ }
        host.ui("video_pular", s); return "ENVIADO: " + said;
    }

    /* ---- Information ---- */
    private String info(String o) {
        switch (o) {
            case "carga": { BatteryManager b = app.getSystemService(BatteryManager.class); int n = b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY); return b.isCharging() ? "Sim, está carregando. Bateria em " + n + "%." : "Não está carregando. Bateria em " + n + "%."; }
            case "temperatura": { Intent i = app.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); int t = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0); return t <= 0 ? NO + "O Android não me deu a temperatura." : "A bateria está a " + String.format(PT, "%.1f", t / 10f) + " graus. " + (t >= 430 ? "Está quente: vale parar de carregar e fechar o que pesa." : t >= 380 ? "Está morna, normal em uso." : "Está normal."); }
            case "ip": { ConnectivityManager c = app.getSystemService(ConnectivityManager.class); LinkProperties l = c.getLinkProperties(c.getActiveNetwork()); if (l != null) for (LinkAddress x : l.getLinkAddresses()) if (x.getAddress() instanceof java.net.Inet4Address) return "O IP do tablet na sua rede é " + x.getAddress().getHostAddress() + "."; return NO + "O tablet está sem rede agora."; }
            case "wifi": { ConnectivityManager c = app.getSystemService(ConnectivityManager.class); android.net.NetworkCapabilities n = c.getNetworkCapabilities(c.getActiveNetwork()); boolean w = n != null && n.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI); if (!w) return "O tablet não está no Wi-Fi agora."; return start(new Intent(Settings.ACTION_WIFI_SETTINGS)) ? "Está no Wi-Fi. O Android só mostra o nome da rede na tela que acabei de abrir." : "Está no Wi-Fi."; }
            case "alarme": { AlarmManager.AlarmClockInfo n = app.getSystemService(AlarmManager.class).getNextAlarmClock(); return n == null ? "Não há alarme marcado." : "O próximo alarme toca " + new SimpleDateFormat("EEEE 'às' HH:mm", PT).format(new Date(n.getTriggerTime())) + "."; }
            case "mais_usados": { if (!Running.allowed(app)) return "PERMISSAO: ative o acesso aos dados de uso para a OFOM em Ajustes, Permissões."; java.util.Calendar d = java.util.Calendar.getInstance(); d.set(java.util.Calendar.HOUR_OF_DAY, 0); d.set(java.util.Calendar.MINUTE, 0);
                List<UsageStats> l = new ArrayList<>(app.getSystemService(UsageStatsManager.class).queryAndAggregateUsageStats(d.getTimeInMillis(), System.currentTimeMillis()).values()); l.sort((x, y) -> Long.compare(y.getTotalTimeInForeground(), x.getTotalTimeInForeground())); Map<String,String> names = tools.apps(); StringBuilder b = new StringBuilder(); int n = 0;
                for (UsageStats u : l) { long min = u.getTotalTimeInForeground() / 60_000; String x = names.get(u.getPackageName()); if (x == null || min < 1 || n == 5) continue; n++; b.append(b.length() == 0 ? "" : ", ").append(x).append(" ").append(min < 60 ? min + " min" : min / 60 + "h" + (min % 60 == 0 ? "" : String.format("%02d", min % 60))); } return n == 0 ? "Ainda não há uso medido hoje." : "Mais usados hoje: " + b + "."; }
            default: return NO + "Não sei medir isso.";
        }
    }

    /* ---- The open screen ---- */
    private int find(ScreenService s, String regex, boolean acts) { int any = 0; for (String l : s.read().split("\n")) { Matcher m = LINE.matcher(l); if (!m.matches() || m.group(2).equals("senha") || !m.group(3).matches(regex)) continue; boolean b = !m.group(2).equals("texto"); if (b) return Integer.parseInt(m.group(1)); if (any == 0) any = Integer.parseInt(m.group(1)); } return acts ? 0 : any; }
    /** The element with this label: the same words, then the beginning, then inside. */
    private int label(ScreenService s, String said) { String w = Text.fold(said).trim(); int best = 0, score = 0; for (String l : s.read().split("\n")) { Matcher m = LINE.matcher(l); if (!m.matches() || m.group(2).equals("senha") || m.group(2).startsWith("lista")) continue; String x = Text.fold(m.group(3)).trim(); int k = x.equals(w) ? 6 : x.startsWith(w + " ") || x.startsWith(w + "·") ? 4 : (" " + x.replaceAll("[^a-z0-9]+", " ") + " ").contains(" " + w.replaceAll("[^a-z0-9]+", " ").trim() + " ") ? 2 : 0; if (k > 0 && !m.group(2).equals("texto")) k++; if (k > score) { score = k; best = Integer.parseInt(m.group(1)); } } return best; }
    private static final String MINE = NO + "Agora quem está na tela sou eu. Abra o aplicativo e me chame pelo nome ou pelo botão flutuante.";
    private String tela(String op, String text, boolean model) throws Exception {
        ScreenService s = touch(); String pkg = s.currentPackage(); if (Protegido.is(app, pkg)) return NO + "Tela protegida: não leio nem opero telas de banco ou de senhas."; boolean me = MainActivity.resumed;
        if (me && !op.matches("ler|rolar")) return MINE;
        switch (op) {
            case "rolar": return s.scroll(!text.equals("cima")) ? "Rolei a tela." : NO + (text.equals("cima") ? "Já está no começo, ou esta tela não rola." : "Já está no fim, ou esta tela não rola.");
            case "deslizar": return s.swipe(!text.equals("direita")) ? "Passei a tela." : NO + "O gesto não funcionou.";
            case "ler": { StringBuilder b = new StringBuilder(); String raw = s.read(); if (!raw.startsWith("App: ")) return NO + raw; for (String l : raw.split("\n")) { Matcher m = LINE.matcher(l); if (!m.matches() || m.group(2).equals("senha") || m.group(3).startsWith("(") || m.group(3).trim().isEmpty()) continue; if (b.length() > 900) { b.append(" E continua."); break; } if (b.indexOf(m.group(3)) < 0) b.append(b.length() == 0 ? "" : ". ").append(m.group(3).trim()); } return b.length() == 0 ? NO + "Não há texto que eu consiga ler nesta tela." : "Na tela: " + b; }
            case "tocar": case "segurar": { int id = 0; for (int i = 0; i < 4 && (id = label(s, text)) == 0 && s.scroll(true); i++) Thread.sleep(700); if (id == 0) return NO + "Não achei \"" + text + "\" nesta tela."; return tools.tap(id, op.equals("segurar"), !model); }
            case "escrever": { int id = s.focused(); if (id == 0) { int n = 0; for (String l : s.read().split("\n")) { Matcher m = LINE.matcher(l); if (m.matches() && m.group(2).equals("campo")) { n++; id = Integer.parseInt(m.group(1)); } } if (n == 0) return NO + "Não há campo de texto nesta tela."; if (n > 1) return NO + "Há mais de um campo. Toque no campo certo e peça de novo."; } return tools.type(id, text, false); }
            case "colar": return s.paste() ? "Colei no campo." : NO + "Toque no campo de texto e peça de novo.";
            case "enter": { if ((model || AgentLogic.alwaysAsk(pkg)) && !host.confirm("Confirmar com Enter no aplicativo aberto?")) throw new AgentTools.Denied(); return s.enter() ? "Apertei Enter." : NO + "Não há campo com o cursor."; }
            default: return NO + "Não conheço essa ação na tela.";
        }
    }

    /* ---- Files by name ---- */
    private File folder(String said) throws Exception {
        String f = Text.fold(said).replaceFirst("^(?:a |o )?(?:pasta )?(?:d[aeo]s? )?", ""); String std = f.startsWith("download") ? "Download" : f.startsWith("documento") ? "Documents" : f.startsWith("musica") ? "Music" : f.startsWith("filme") || f.startsWith("video") ? "Movies" : f.matches("dcim|camera") ? "DCIM" : f.startsWith("imagen") ? "Pictures" : f.startsWith("print") ? "Pictures/Screenshots" : "";
        if (!std.isEmpty()) return tools.path(std); for (File x : tools.find(said, 40)) if (x.isDirectory()) return x; return null;
    }
    private File file(String said) throws Exception {
        String f = Text.fold(said); tools.path(""); List<File> l = f.equals("ultimo print") ? newest(0, PRINTS) : f.equals("ultima foto") ? newest(0, "DCIM/Camera", "DCIM/100ANDRO", "DCIM") : f.equals("ultimo baixado") ? newest(0, "Download") : null; if (l != null) return l.isEmpty() ? null : l.get(0);
        if (said.contains("/")) { File x = tools.path(said); if (x.exists()) return x; } File dir = null; for (File x : tools.find(said, 60)) if (x.getPath().contains("/NEXUS_Lixeira/")) continue; else if (x.isFile()) return x; else if (dir == null) dir = x; return dir;
    }
    private String arquivo(String op, String name, String to) throws Exception {
        String missing = NO + (name.equals("ultimo print") ? "Não há nenhum print guardado." : name.equals("ultima foto") ? "Não há foto da câmera guardada." : name.equals("ultimo baixado") ? "Não há arquivo em Downloads." : "Não achei no tablet um arquivo com \"" + name + "\" no nome.");
        switch (op) {
            case "abrir": { File f = file(name); return f == null ? missing : f.isDirectory() ? list(f) : tools.openFile(f); }
            case "procurar": { StringBuilder b = new StringBuilder(); int n = 0; for (File f : tools.find(name, 25)) { if (f.getPath().contains("/NEXUS_Lixeira/") || n == 6) continue; n++; b.append('\n').append(n).append(". ").append(f.getName()).append(", em ").append(f.getParentFile().getName().equals("0") ? "Armazenamento" : f.getParentFile().getName()); } return n == 0 ? missing : "Achei:" + b + "\nDiga: abra o arquivo e o nome."; }
            case "listar": { if (name.matches("fotos|prints")) { File f = file(name.equals("fotos") ? "ultima foto" : "ultimo print"); String r = tools.openApp("fotos"); if (!r.startsWith("Abri")) r = tools.openApp("galeria"); return r.startsWith("Abri") ? r : f == null ? NO + "Não há imagens guardadas nem galeria instalada." : tools.openFile(f); } File d = folder(name); return d == null || !d.isDirectory() ? NO + "Não achei a pasta \"" + name + "\"." : list(d); }
            case "pasta": { File p = to.isEmpty() ? tools.path("Documents") : folder(to); if (p == null) return NO + "Não achei a pasta \"" + to + "\"."; String n = name.replaceAll("[\\\\/:*?\"<>|]", " ").trim(); if (n.isEmpty()) return NO + "Diga o nome da pasta."; File d = new File(p, n); return d.isDirectory() ? "A pasta " + n + " já existe em " + p.getName() + "." : d.mkdirs() && d.isDirectory() ? "Criei a pasta " + n + " em " + p.getName() + "." : NO + "O Android não deixou criar a pasta."; }
            case "renomear": { File f = file(name); if (f == null) return missing; String n = to.replaceAll("[\\\\/:*?\"<>|]", " ").trim(), o = f.getName(); int dot = o.lastIndexOf('.'); if (f.isFile() && dot > 0 && !Text.fold(n).endsWith(Text.fold(o.substring(dot)))) n += o.substring(dot); File g = new File(f.getParentFile(), n); if (n.isEmpty()) return NO + "Diga o nome novo."; if (g.exists()) return NO + "Já existe um arquivo com esse nome."; if (f.getParentFile().equals(Environment.getExternalStorageDirectory()) && f.isDirectory()) return NO + "Não renomeio as pastas principais do tablet."; if (!host.confirm("Renomear " + o + " para " + n + "?")) throw new AgentTools.Denied(); Files.move(f.toPath(), g.toPath()); return g.exists() ? "Agora se chama " + n + "." : NO + "O nome não mudou."; }
            case "mover": case "copiar": { File f = file(name); if (f == null) return missing; File d = folder(to); if (d == null || !d.isDirectory()) return NO + "Não achei a pasta \"" + to + "\". Posso criar: diga crie a pasta " + to + "."; return op.equals("mover") ? tools.move(f, d) : tools.copy(f, d); }
            case "apagar": { File f = file(name); return f == null ? missing : tools.trash(f); }
            case "compartilhar": { File f = file(name); if (f == null || f.isDirectory()) return missing; Uri u = FileShare.share(f); Intent i = new Intent(Intent.ACTION_SEND).setType(FileShare.mime(f.getName())).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.setClipData(ClipData.newRawUri(f.getName(), u)); return start(Intent.createChooser(i, f.getName()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) ? "Escolha para onde enviar " + f.getName() + ". Quem confirma o envio é você." : NO + "O Android não abriu o compartilhamento."; }
            case "imprimir": return printer(file(name), missing);
            case "esvaziar_lixeira": { File d = tools.path("NEXUS_Lixeira"); File[] l = d.listFiles(); if (l == null || l.length == 0) return "A lixeira já está vazia."; if (!host.confirm("Apagar de vez " + (l.length == 1 ? "1 item" : l.length + " itens") + " da lixeira da OFOM? Não dá para recuperar.")) throw new AgentTools.Denied(); for (File f : l) delete(f); File[] left = d.listFiles(); return left == null || left.length == 0 ? "Lixeira vazia." : NO + "Sobraram " + left.length + " itens que o Android não deixou apagar."; }
            default: return NO + "Não conheço essa ação com arquivos.";
        }
    }
    private static void delete(File f) { if (Files.isSymbolicLink(f.toPath())) { f.delete(); return; } File[] l = f.listFiles(); if (l != null) for (File x : l) delete(x); f.delete(); }
    private String list(File d) { File[] l = d.listFiles(f -> !f.getName().startsWith(".")); if (l == null) return NO + "O Android não me deixou ver essa pasta."; if (l.length == 0) return "A pasta " + d.getName() + " está vazia."; Arrays.sort(l, Comparator.comparingLong(File::lastModified).reversed()); StringBuilder b = new StringBuilder((l.length == 1 ? "1 item" : l.length + " itens") + " em " + d.getName() + (l.length > 8 ? ". Os mais recentes:" : ":")); for (int i = 0; i < Math.min(8, l.length); i++) b.append('\n').append(i + 1).append(". ").append(l[i].getName()).append(l[i].isDirectory() ? " (pasta)" : ""); return b.toString(); }
    private String printer(File f, String missing) throws Exception {
        if (f == null || f.isDirectory()) return missing; if (!f.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) { String r = tools.outside(f); return r.startsWith("Abri") ? r + " Use Imprimir no menu dele: só mando direto quando é PDF." : r; }
        MainActivity a = MainActivity.live; if (a == null || !MainActivity.resumed) return NO + "Para imprimir, a OFOM precisa estar na tela."; java.util.concurrent.CompletableFuture<Boolean> done = new java.util.concurrent.CompletableFuture<>();
        a.runOnUiThread(() -> { try { a.getSystemService(android.print.PrintManager.class).print(f.getName(), new android.print.PrintDocumentAdapter() {
            @Override public void onLayout(android.print.PrintAttributes o, android.print.PrintAttributes n, android.os.CancellationSignal c, LayoutResultCallback r, android.os.Bundle x) { if (c.isCanceled()) r.onLayoutCancelled(); else r.onLayoutFinished(new android.print.PrintDocumentInfo.Builder(f.getName()).setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), !n.equals(o)); }
            @Override public void onWrite(android.print.PageRange[] p, android.os.ParcelFileDescriptor to, android.os.CancellationSignal c, WriteResultCallback r) { try (java.io.FileInputStream in = new java.io.FileInputStream(f); java.io.FileOutputStream out = new java.io.FileOutputStream(to.getFileDescriptor())) { byte[] b = new byte[16384]; for (int k; (k = in.read(b)) > 0; ) out.write(b, 0, k); r.onWriteFinished(new android.print.PageRange[]{android.print.PageRange.ALL_PAGES}); } catch (Exception e) { r.onWriteFailed(e.getMessage()); } }
        }, null); done.complete(true); } catch (RuntimeException e) { done.complete(false); } });
        return done.get(5, java.util.concurrent.TimeUnit.SECONDS) ? "Abri a impressão de " + f.getName() + ". Escolha a impressora e toque em Imprimir." : NO + "O Android não abriu a impressão.";
    }

    /* ---- People ---- */
    private List<String[]> people(String name, boolean mail) {
        List<String[]> l = new ArrayList<>(); String[] w = Text.fold(name).split("[^a-z0-9]+"); Uri u = mail ? ContactsContract.CommonDataKinds.Email.CONTENT_URI : ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        try (Cursor c = app.getContentResolver().query(u, new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, "data1"}, null, null, null)) { while (c != null && c.moveToNext() && l.size() < 20) { String n = c.getString(0), d = c.getString(1); if (n == null || d == null) continue; String f = " " + Text.fold(n).replaceAll("[^a-z0-9]+", " ") + " "; boolean all = true; for (String x : w) all &= x.isEmpty() || f.contains(" " + x); boolean seen = false; for (String[] o : l) seen |= o[0].equals(n) && o[1].replaceAll("\\D", "").equals(d.replaceAll("\\D", "")) && !mail; if (all && !seen) l.add(new String[]{n, d}); } } return l;
    }
    private String contato(String op, String name, String number, String text) throws Exception {
        if (op.equals("abrir")) return start(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)) ? "Abri os contatos." : NO + "Nenhum aplicativo de contatos abriu.";
        if (op.equals("criar")) { Intent i = new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).putExtra(ContactsContract.Intents.Insert.NAME, name).putExtra(ContactsContract.Intents.Insert.PHONE, number); return start(i) ? "Abri o contato novo de " + name + " já preenchido. Toque em Salvar." : NO + "Nenhum aplicativo de contatos abriu."; }
        boolean mail = op.equals("email"), direct = mail ? name.contains("@") : name.matches("[+()\\d -]{3,20}"); String who = name, to = direct ? name : ""; List<String[]> l = new ArrayList<>();
        if (!direct) { if (app.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) { if (!mail) return "PERMISSAO: para eu procurar nos seus contatos, libere Contatos para a OFOM em Ajustes, Permissões."; } else l = people(name, mail);
            if (l.isEmpty() && !mail) return NO + "Não achei \"" + name + "\" nos contatos do tablet."; if (!l.isEmpty()) { who = l.get(0)[0]; to = l.get(0)[1]; } }
        if (op.equals("telefone")) { StringBuilder b = new StringBuilder(); for (int i = 0; i < Math.min(4, l.size()); i++) b.append(b.length() == 0 ? "" : "; ").append(l.get(i)[0]).append(": ").append(l.get(i)[1]); return b.length() == 0 ? NO + "Diga o nome da pessoa." : b + "."; }
        java.util.Set<String> names = new java.util.HashSet<>(); for (String[] x : l) names.add(x[0]); if (names.size() > 1 && !Text.fold(l.get(0)[0]).equals(Text.fold(name))) return NO + "Há mais de uma pessoa com esse nome: " + String.join(", ", new java.util.TreeSet<>(names)) + ". Diga o nome completo.";
        if (op.equals("ligar")) return start(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", to, null))) ? "Abri o telefone com o número de " + who + ". Toque para ligar." : NO + "Este tablet não faz ligação. O número de " + who + " é " + to + ".";
        if (op.equals("sms")) return start(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", to, null)).putExtra("sms_body", text)) ? "Abri a mensagem para " + who + (text.isEmpty() ? "." : " já escrita.") + " Quem envia é você." : NO + "Este tablet não envia SMS. O número de " + who + " é " + to + ".";
        if (mail) return start(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(to, "@"))).putExtra(Intent.EXTRA_TEXT, text)) ? "Abri o e-mail " + (to.isEmpty() ? "novo. Não achei o endereço de " + name + " nos contatos; escreva o destinatário." : "para " + who + (text.isEmpty() ? "." : " já escrito.") + " Quem envia é você.") : NO + "Nenhum aplicativo de e-mail abriu.";
        return NO + "Não conheço essa ação com contatos.";
    }

    /* ---- Clock and one application ---- */
    private String relogio(String op) throws Exception {
        switch (op) {
            case "mostrar": { String n = info("alarme"); return start(new Intent(AlarmClock.ACTION_SHOW_ALARMS)) ? n + " Abri a lista no Relógio." : n; }
            case "desligar": return start(new Intent(AlarmClock.ACTION_DISMISS_ALARM).putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_NEXT)) ? "Pedi ao Relógio para desligar o próximo alarme. " + info("alarme") : NO + "O Relógio não aceitou. Abra a lista dizendo: mostre os alarmes.";
            case "adiar": return start(new Intent(AlarmClock.ACTION_SNOOZE_ALARM)) ? "Adiei o alarme que está tocando." : NO + "O Relógio não aceitou adiar.";
            case "parar_timer": return start(new Intent(AlarmClock.ACTION_DISMISS_TIMER)) ? "Pedi ao Relógio para parar o timer." : NO + "O Relógio não aceitou parar o timer.";
            case "cronometro": { if (!start(new Intent(AlarmClock.ACTION_SHOW_ALARMS))) return NO + "O Relógio não abriu."; ScreenService s = ScreenService.get(); if (s != null) { Thread.sleep(2000); int id = find(s, "(?i)(?:cron[ôo]metro|stopwatch)(?: .*)?", false); if (id > 0 && s.tap(id, false)) return "Abri o cronômetro."; } return "Abri o Relógio. O cronômetro fica na aba Cronômetro."; }
            default: return NO + "Não conheço essa ação do Relógio.";
        }
    }
    private boolean press(ScreenService s, String regex) throws InterruptedException { for (int i = 0; i < 4; i++) { int id = find(s, regex, false); if (id > 0) return s.tap(id, false); if (!s.scroll(true)) Thread.sleep(300); Thread.sleep(600); } return false; }
    private String pagina(String op, String name) throws Exception {
        if (op.equals("atualizar")) { return start(new Intent("com.google.android.finsky.VIEW_MY_DOWNLOADS").setPackage("com.android.vending")) || tools.openApp("Play Store").startsWith("Abri") ? "Abri a Play Store. Toque em Atualizar tudo." : NO + "A Play Store não abriu."; }
        Map<String,String> all = tools.apps(); List<String> pkgs = new ArrayList<>(all.keySet()), names = new ArrayList<>(); for (String p : pkgs) names.add(all.get(p)); int i = AgentLogic.matchApp(name, names); if (i < 0) return NO + "Não há aplicativo chamado \"" + name + "\" neste tablet."; String pkg = pkgs.get(i), label = names.get(i);
        if (!op.equals("abrir") && (pkg.equals(app.getPackageName()) || Protegido.is(app, pkg))) return NO + "Isso eu não faço com " + label + "."; Intent page = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (op.equals("abrir")) return start(page) ? "Abri a página do " + label + " nas Configurações." : NO + "O Android não abriu a página do aplicativo.";
        ScreenService s = touch(); if (!host.confirm(op.equals("parar") ? "Forçar a parada do " + label + "? O que não foi salvo nele se perde." : "Limpar o cache do " + label + "? Os seus dados ficam.")) throw new AgentTools.Denied();
        if (!start(page)) return NO + "O Android não abriu a página do aplicativo."; if (!wait(8000, () -> s.currentPackage().contains("settings"))) return NO + "As Configurações não abriram."; Thread.sleep(900);
        if (op.equals("parar")) { if (!press(s, "(?i)(?:for[çc]ar (?:parada|interrup[çc][ãa]o)|force stop)")) return NO + "Abri a página do " + label + ", mas não achei o botão Forçar parada."; Thread.sleep(900); boolean ok = press(s, "(?i)(?:ok|for[çc]ar (?:parada|interrup[çc][ãa]o)|force stop)"); Thread.sleep(700); boolean dead = (app.getPackageManager().getApplicationInfo(pkg, 0).flags & android.content.pm.ApplicationInfo.FLAG_STOPPED) != 0; s.key("voltar"); return dead ? label + " parado de vez." : ok ? NO + "Toquei em Forçar parada, mas o Android ainda mostra o " + label + " ativo." : NO + label + " já estava parado, ou o Android não pediu a confirmação."; }
        if (!press(s, "(?i)(?:armazenamento.*|storage.*)")) return NO + "Abri a página do " + label + ", mas não achei Armazenamento."; Thread.sleep(1200); boolean ok = press(s, "(?i)(?:limpar (?:o )?cache|clear cache)"); Thread.sleep(600); s.key("voltar"); return ok ? "Limpei o cache do " + label + "." : NO + "Não achei o botão Limpar cache. Toque nele na tela que abri.";
    }
}
