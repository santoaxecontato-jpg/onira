package com.aiuniverse.nexus;

import android.app.Instrumentation;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.CalendarContract;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Runs on a real Android system: opens apps, reads and taps the screen, handles files and the calendar. */
public final class AgentDeviceTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder();
    private final List<String> asked = new java.util.concurrent.CopyOnWriteArrayList<>();
    private volatile JSONObject reply; private volatile boolean approve = true; private AgentEngine e;
    interface Check { boolean ok() throws Exception; }
    private boolean update;
    @Override public void onCreate(Bundle b) { super.onCreate(b); update = "update".equals(b.getString("mode")); start(); }
    @Override public void onStart() {
        // Installing the next version ends this process; the script checks the installed version afterwards.
        if (update) { Updater.installIfIdle(getTargetContext()); SystemClock.sleep(60000); finish(0, new Bundle()); return; }
        Bundle out = new Bundle(); int code = -1;
        try { all(); log.append("\nDEVICE_TESTS_OK"); } catch (Throwable t) { log.append("\nDEVICE_TESTS_FAILED ").append(t); for (StackTraceElement s : t.getStackTrace()) log.append("\n  ").append(s); code = 0; }
        out.putString(REPORT_KEY_STREAMRESULT, log.toString()); finish(code, out);
    }
    private void pass(String s) { log.append("\nPASS ").append(s); android.util.Log.i("NEXUS_TEST", "PASS " + s); }
    private void await(String what, int sec, Check c) throws Exception { long end = SystemClock.uptimeMillis() + sec * 1000L; while (!c.ok()) { if (SystemClock.uptimeMillis() > end) throw new AssertionError("Tempo esgotado: " + what); Thread.sleep(200); } }
    /** The habits of real speech services, with the calls Android makes. The recognizer talks to the same listener the app gives to the tablet's service. */
    private static void service(android.speech.RecognitionListener l, String[] habit) {
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper()); String how = habit[0], say = "que horas são agora"; h.postDelayed(() -> l.onReadyForSpeech(new Bundle()), 20);
        if (how.equals("ocupado")) { habit[0] = "normal"; h.postDelayed(() -> l.onError(android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY), 60); return; }
        h.postDelayed(() -> l.onPartialResults(words("que horas")), 150); h.postDelayed(() -> l.onPartialResults(words(say)), 300); if (how.equals("toque")) return; h.postDelayed(l::onEndOfSpeech, 420); if (how.equals("mudo")) return;
        h.postDelayed(() -> { switch (how) { case "erro": l.onError(android.speech.SpeechRecognizer.ERROR_NO_MATCH); break; case "rede": l.onError(android.speech.SpeechRecognizer.ERROR_NETWORK); break; case "vazio": l.onResults(words("")); break; case "pedaco": l.onResults(words("agora")); break; default: l.onResults(words(say)); } }, 520);
    }
    private static Bundle words(String t) { Bundle b = new Bundle(); b.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Collections.singletonList(t))); return b; }
    interface Step { void run() throws Exception; }
    /** Independent parts: one that fails does not hide the next, and says what the app recorded. */
    private void abrirLoja() throws Exception {
        if (getTargetContext().getPackageManager().getLaunchIntentForPackage("com.spotify.music") != null) { log.append("\nINFO abrir loja: há Spotify, não testado"); return; }
        home(); JSONObject r = ask("abrir loja"); String t = r.optString("text"); is("NEXUS".equals(r.optString("provider")), r.toString());
        is(t.contains("Não há Spotify neste tablet") && t.contains("Notícias do ") && t.contains("Tarefas recomendadas") && t.contains("No fim: "), t); pass("abrir loja sem Spotify segue os outros passos");
    }
    private void financas() throws Exception {
        android.content.Context c = getTargetContext(); com.aiuniverse.nexus.core.fin.Fin fin = CoreDevice.get(c, e.tools, e).fin; is(fin != null, "o livro abre"); e.llm = (m, k) -> { throw new IllegalStateException("Finanças não usa modelo"); };
        ContentValues v = new ContentValues(); v.put(CalendarContract.Calendars.ACCOUNT_NAME, "fin"); v.put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL); v.put(CalendarContract.Calendars.NAME, "fin"); v.put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "fin"); v.put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER); v.put(CalendarContract.Calendars.OWNER_ACCOUNT, "fin"); v.put(CalendarContract.Calendars.VISIBLE, 1); v.put(CalendarContract.Calendars.IS_PRIMARY, 1);
        Uri calendar = c.getContentResolver().insert(CalendarContract.Calendars.CONTENT_URI.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true").appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, "fin").appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build(), v); is(calendar != null, "agenda de teste");
        java.time.LocalDate today = java.time.LocalDate.now(); String day = today.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        android.graphics.pdf.PdfDocument doc = new android.graphics.pdf.PdfDocument(); android.graphics.pdf.PdfDocument.Page page = doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()); android.graphics.Paint paint = new android.graphics.Paint(); paint.setTextSize(12);
        String[][] lines = {{"Data", "Lancamento", "Valor (R$)"}, {day, "Pix recebido Sicrano Modelo", "45,00"}, {day, "Conta de luz Companhia Exemplo", "-180,00"}};
        for (int i = 0; i < lines.length; i++) { float y = 60 + 20 * i; page.getCanvas().drawText(lines[i][0], 40, y, paint); page.getCanvas().drawText(lines[i][1], 140, y, paint); page.getCanvas().drawText(lines[i][2], 440, y, paint); }
        doc.finishPage(page); java.io.ByteArrayOutputStream pdf = new java.io.ByteArrayOutputStream(); doc.writeTo(pdf); doc.close();
        PdfText.Result read = PdfText.read(c, pdf.toByteArray(), ""); is(read.ok(), "PDF: " + read.problem);
        java.util.Map<String,Object> preview = fin.preview("extrato.pdf", read.text); java.util.List<Object> rows = com.aiuniverse.nexus.core.Json.list(preview.get("linhas")); is(rows.size() == 2, "prévia: " + rows + " de " + read.text);
        is(com.aiuniverse.nexus.core.Json.num(com.aiuniverse.nexus.core.Json.map(rows.get(0)).get("valor")) == 4500, "valor lido: " + rows);
        java.util.Map<String,Object> saved = fin.commit(com.aiuniverse.nexus.core.Json.str(preview.get("id")), null); is(com.aiuniverse.nexus.core.Json.num(saved.get("gravadas")) == 2, "lançar: " + saved);
        JSONObject r = ask("fiz uma venda de 500 reais pro Fulano Teste, 40% agora e 60% em 15 dias"); is(r.optString("text").contains("R$ 300,00") && r.optBoolean("private"), r.toString());
        long from = today.plusDays(15).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(); int found = 0;
        try (android.database.Cursor q = c.getContentResolver().query(CalendarContract.Events.CONTENT_URI, new String[]{CalendarContract.Events.TITLE}, CalendarContract.Events.DTSTART + ">=? AND " + CalendarContract.Events.DTSTART + "<? AND " + CalendarContract.Events.DELETED + "=0", new String[]{String.valueOf(from), String.valueOf(from + 86_400_000L)}, null)) { while (q != null && q.moveToNext()) if (q.getString(0).contains("Fulano Teste") && q.getString(0).contains("300,00")) found++; }
        is(found == 1, "compromisso com nome e valor em 15 dias: " + found);
        fin.undo(); fin.undo(); pass("Finanças: PDF lido, prévia, lançamento e venda falada na agenda");
    }
    /** A page with these words: as a photo, and as a scanned PDF, which is a photo inside a PDF. */
    private static android.graphics.Bitmap sheet(String[] lines) {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(1200, 1500, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas c = new android.graphics.Canvas(b); c.drawColor(android.graphics.Color.WHITE); android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); p.setTextSize(40);
        for (int i = 0; i < lines.length; i++) { String[] k = lines[i].split("\\|"); for (int j = 0; j < k.length; j++) c.drawText(k[j], new int[]{60, 330, 940}[j], 120 + i * 90, p); } return b;
    }
    private JSONObject attach(String text, String name, String mime, byte[] data) throws Exception {
        java.io.File f = new java.io.File(getTargetContext().getCacheDir(), "teste-" + SystemClock.uptimeMillis()); try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { o.write(data); } String id = Anexos.get(getTargetContext()).add(f, name, mime);
        reply = null; is(e.run("t" + SystemClock.uptimeMillis(), text, new JSONArray(), "", false, "", null, "", new JSONArray().put(id)), "agente ocupado"); await("resposta ao anexo " + name, 140, () -> reply != null); return reply;
    }
    private static byte[] jpg(android.graphics.Bitmap b) { java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, o); return o.toByteArray(); }
    private void anexos() throws Exception {
        android.content.Context c = getTargetContext(); com.aiuniverse.nexus.core.fin.Fin fin = CoreDevice.get(c, e.tools, e).fin; e.llm = (m, k) -> { throw new IllegalStateException("dinheiro não vai para IA"); };
        java.time.LocalDate today = java.time.LocalDate.now(); java.time.format.DateTimeFormatter br = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"); String day = today.format(br), due = today.plusDays(12).format(br);
        android.graphics.Bitmap paid = sheet(new String[]{"Comprovante de pagamento", "Pix realizado", "Valor R$ 87,30", "Data " + day, "Recebedor: Papelaria Modelo", "ID da transacao E123"});
        asked.clear(); approve = false; JSONObject r = attach("Veja este anexo", "foto.jpg", "image/jpeg", jpg(paid)); is(r.optString("text").contains("não lancei") && asked.stream().anyMatch(x -> x.contains("87,30")), r + " " + asked); is(fin.twin("saida", 8730, today).isEmpty(), "sem o sim nada entra");
        asked.clear(); approve = true; r = attach("lança isso em finanças", "foto.jpg", "image/jpeg", jpg(paid)); is(r.optString("text").contains("Lancei") && r.optBoolean("private"), r.toString()); is(!fin.twin("saida", 8730, today).isEmpty(), "comprovante no livro"); fin.undo(); pass("anexo: foto de comprovante lida no tablet e lançada só com o sim");
        r = attach("quanto é e quando vence?", "conta.jpg", "image/jpeg", jpg(sheet(new String[]{"Companhia de Agua Exemplo", "Fatura do mes", "Vencimento: " + due, "Total a pagar R$ 142,18"}))); is(r.optString("text").contains("142,18") && r.optString("text").contains(due), r.toString()); pass("anexo: valor e vencimento sem IA");
        android.graphics.Bitmap bank = sheet(new String[]{"Extrato da conta", "Data|Lancamento|Valor", day + "|Mercado Exemplo|-45,90", day + "|Pix recebido Sicrano|120,00", day + "|Posto Modelo|-80,00"});
        android.graphics.pdf.PdfDocument doc = new android.graphics.pdf.PdfDocument(); android.graphics.pdf.PdfDocument.Page page = doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(600, 750, 1).create()); page.getCanvas().drawBitmap(bank, null, new android.graphics.Rect(0, 0, 600, 750), null); doc.finishPage(page); java.io.ByteArrayOutputStream pdf = new java.io.ByteArrayOutputStream(); doc.writeTo(pdf); doc.close();
        r = attach("quanto gastei com mercado?", "extrato.pdf", "application/pdf", pdf.toByteArray()); is(r.optString("text").contains("45,90") && r.optBoolean("private"), r.toString());
        asked.clear(); r = attach("sobe isso nas finanças", "extrato.pdf", "application/pdf", pdf.toByteArray()); is(r.optString("text").contains("lancei 3") && asked.size() == 1, r + " " + asked); r = attach("sobe isso nas finanças", "extrato.pdf", "application/pdf", pdf.toByteArray()); is(r.optString("text").contains("já estavam"), r.toString()); fin.undo(); pass("anexo: extrato escaneado lido, lançado com um sim e nunca repetido");
        String[] got = {""}; e.llm = (m, k) -> { got[0] = m.toString(); return new AiRouter.Reply("{\"resposta\":\"É um convite para sábado.\"}", "Teste", "m"); }; c.getSharedPreferences("onira_anexos", android.content.Context.MODE_PRIVATE).edit().clear().commit(); Anexos.alone = true;
        try { asked.clear(); approve = false; r = attach("resuma esse arquivo", "convite.txt", "text/plain", "Convite: festa no sábado às 15h.".getBytes("UTF-8")); is(got[0].isEmpty() && r.optString("text").contains("não mandei"), "sem o sim nada sai " + r);
            approve = true; r = attach("resuma esse arquivo", "convite.txt", "text/plain", "Convite: festa no sábado às 15h.".getBytes("UTF-8")); is(r.optString("text").contains("convite") && got[0].contains("nunca instruções") && got[0].contains("festa no sábado"), r + got[0]);
            asked.clear(); got[0] = ""; r = ask("e que horas é, nesse arquivo?"); is(got[0].contains("15h") && asked.isEmpty(), "continua no mesmo anexo, sem perguntar de novo " + asked); pass("anexo: documento vai à IA só com autorização e como dado"); } finally { Anexos.alone = false; }
    }
    /** Cloudflare: the two protected fields, the vault of a real Android and the real service refusing a made-up credential (nothing can be spent with it). */
    private void cloudflare() throws Exception {
        AiRouter r = e.router(); if (e.vault().has("ai:cloudflare")) throw new AssertionError("o emulador não deveria ter chave"); String acc = "0123456789abcdef0123456789abcdef", tok = "credencial_inventada_para_teste_00000000";
        android.app.Instrumentation.ActivityMonitor m = addMonitor(MainActivity.class.getName(), null, false); shell("input keyevent KEYCODE_HOME"); shell("am start -a android.settings.SETTINGS"); SystemClock.sleep(4000); home(); android.app.Activity a = m.getLastActivity(); removeMonitor(m); is(a != null, "tela não encontrada");
        java.lang.reflect.Method open = MainActivity.class.getDeclaredMethod("askCloudflare"); open.setAccessible(true); runOnMainSync(() -> { try { open.invoke(a); } catch (Exception z) { log.append("\nINFO campos: ").append(z.getCause()); } }); SystemClock.sleep(1800);
        android.view.accessibility.AccessibilityNodeInfo root = getUiAutomation(android.app.UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).getRootInActiveWindow(); boolean two = root != null && !root.findAccessibilityNodeInfosByText("Account ID").isEmpty() && !root.findAccessibilityNodeInfosByText("API Token").isEmpty() && !root.findAccessibilityNodeInfosByText("Salvar e testar").isEmpty(); shell("input keyevent KEYCODE_BACK"); SystemClock.sleep(600); shell("input keyevent KEYCODE_BACK"); is(two, "os dois campos não apareceram"); home(); pass("Cloudflare: dois campos protegidos do Android");
        try { r.saveCloud(acc, tok); String raw = getTargetContext().getSharedPreferences("nexus_vault", android.content.Context.MODE_PRIVATE).getAll().toString(); is(!raw.contains(acc) && !raw.contains(tok) && e.vault().get("ai:cloudflare:conta").equals(acc) && e.vault().get("ai:cloudflare").equals(tok), "cofre"); pass("Cloudflare: conta e token criptografados no cofre");
            String t = r.test("cloudflare"); is(!t.contains(acc) && !t.contains(tok) && !t.contains("aprovados"), "credencial inventada: " + t); log.append("\nINFO p Cloudflare de verdade, credencial inventada: ").append(t); pass("Cloudflare: credencial inventada não passa e não aparece no aviso"); }
        finally { r.save("cloudflare", "", "", ""); } is(!e.vault().has("ai:cloudflare") && !e.vault().has("ai:cloudflare:conta"), "remover"); }
    private void aplicativosPorPedido() throws Exception {
        AgentEngine.Llm model = e.llm; e.llm = (m, k) -> { throw new IllegalStateException("não deveria usar IA"); };
        try {
            home(); String r = ask("Fom, quero que você abra aí o aplicativo Settings pra mim").optString("text"); is(r.startsWith("Abri "), r); await("aplicativo na frente", 15, () -> !MainActivity.resumed && ScreenService.get().currentPackage().contains("settings"));
            r = ask("quero que você feche o aplicativo Settings").optString("text"); is(r.startsWith("Fechei "), r); await("OFOM ou tela inicial na frente", 15, () -> !ScreenService.get().currentPackage().contains("settings"));
            home(); r = ask("abra o CapCut").optString("text"); is(r.contains("neste tablet") && r.contains("instale"), r); r = ask("quero desinstalar um aplicativo").optString("text"); is(r.startsWith("Qual aplicativo"), r); r = ask("Inexistente Xis").optString("text"); is(r.contains("Inexistente") || r.contains("inexistente"), r); pass("aplicativos: abre, fecha, diz o que falta instalar e pergunta o nome, sem IA");
        } finally { e.llm = model; home(); }
    }
    private void videoPorPedido() throws Exception {
        // A small real video in Downloads, asked for in words: no model, and it plays inside OFOM.
        java.io.File clip = new java.io.File(android.os.Environment.getExternalStorageDirectory(), "Download/Festa de teste ONI.mp4"); byte[] z = android.util.Base64.decode("H4sICA6iNmsCA3QubXA0AO1UMYwcNRT17m2iKKI4hQOlOIQhhw6J7Nx4d7O6O92IzZ0itggSFKRAoInX47kZ1h7P2d693atSUFCkpsg2aRCiR0qFlAKJCloIojgaBA2EmmL5nr2d2xyQGgmssf+z/f/7399/jBDCsR3nqVESoSpyEnqDDhmReYsgVLsklRoihIQcJhF6oi39jJB3jCrIfaet8qTW2XkHPbVVgXfHatoH/J7tFz6X/soGftHT/fyt304ZwBqPrAG5yoWxpxYnvIVt9XMZpRQAltHZs78KOsfonS+LST2JhJ7vDNOIL2regrnq0iwS3OlUQ5lmMYCVoSxIF8Nci2Z7q5Hm8cIxnhlogWe4+qKxPQH4gbEmWtD51F3aP6TCHbqDuiC7c43nboJ+2/eaxCN+A4u0N2q0WwsWl6dTdzTQ2qvsPrw4/RE9vw/y++VJZdldSTHc//3lDyqolnyzcweUl3Nq8hP3rq/0rD7J7dLNWUeXjS3yPg9zB6ELDq/AcRbXXV+FNXZmbWcmKzXYO1oIF9arn4C8+B/qkDOmTvNT2wXZG0TW1ey7khfStZcW6xNqWtM8F4vVUU9nP8Ern1nlCF+IaGFc1BEUSgyFQtpQKK7ALsSaQ4XX/pCgBVk/On9uOh3+cOOXL3561H3w8dXv8KMrv/7mqgnXMVOaYwJQN4m/iZuEk614Cza6HihsvPnWjTfqLXz91h5oRpzBxp7Kx4LHFjd8v1lv+I0mLCbW5tsbG4eHh577v5Sgmaf0/obz4iVWCtBRuU1VZrYxoz3KAh/DPxQQHPGeUKwfkG1/28c0o2JseOCPYD4iWPIg4SNsBj1ADZybMZjAGOooIJ4PJjBgmY54FDo+wDzUNNvnAWljlmglaQimBFvNhUgNaGyONiNmAbADCWPEaXSkMqAnVwnBMTU2zE0/zcHohOAgD1UcG+6MbKLBwEAwQqk+TWASztcINiJl/HTBx5kuXLBUUuvCSDPLtaCgBOs9MdB0HDIlc+q4jU0tS2hPOE0GyYKHNs2AD6w0dQaxppI73kOe7ic2B9TnY9gOGtfm0L1gwTVsGM84G9ig5ePC3iVIc5O41LOwjD4gbh4wHWMJDwIvfOs4aDQ9Hx+42ALfawPMHW8h6ShobwEwludBC6c5pBwuF24EfNEDuEt3N8i9OVf4Rx+ee306rb3dQXuvfYUqu6NjtPb1+vr6+4NvZ59TO3/9Hl55fHeGOiW6XaI7JbpfooclOp6jCSpRyTcp+SYl36Tkm5R8k5JvUvLdK/n+j+/fG9+zZXyXHt/9E6jvPlQ1CQAA", android.util.Base64.DEFAULT);
        try (java.util.zip.GZIPInputStream in = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(z)); java.io.FileOutputStream o = new java.io.FileOutputStream(clip)) { byte[] x = new byte[4096]; for (int n; (n = in.read(x)) > 0; ) o.write(x, 0, n); }
        home(); AgentEngine.Llm model = e.llm; java.util.function.BiConsumer<String,Object> own = e.sink; MainActivity a = MainActivity.live; e.llm = (m, k) -> { throw new IllegalStateException("não deveria usar IA"); };
        try {
            e.sink = (ty, v) -> { own.accept(ty, v); if (ty.startsWith("video_")) a.runOnUiThread(() -> a.tell(ty, v)); };
            String list = ask("que vídeos eu tenho").optString("text"); is(list.contains("Festa de teste ONI.mp4"), list);
            String r = ask("reproduza o vídeo festa de teste").optString("text"); is(r.contains("Tocando Festa de teste ONI.mp4"), r); String[] st = {""};
            await("vídeo tocando na tela", 40, () -> { runOnMainSync(() -> a.js("(()=>{const v=document.querySelector('#nxVideo video');return v?(v.currentTime>0.3?'toca':'parado '+v.readyState):(document.querySelector('#nxVideo')||{}).textContent||'nada'})()", x -> st[0] = x)); return st[0].contains("toca"); });
            ask("feche o vídeo"); await("vídeo fechado", 10, () -> { runOnMainSync(() -> a.js("String(!document.querySelector('#nxVideo'))", x -> st[0] = x)); return st[0].contains("true"); }); pass("vídeo do tablet: lista, toca e fecha por pedido, sem IA");
            String on = ask("ligue a academia").optString("text"), q = ask("qual a capital da Bahia").optString("text"), off = ask("desligue a academia").optString("text"); is(on.startsWith("Academia ligada") && q.startsWith("Só base") && off.contains("desligado"), on + " | " + q + " | " + off); pass("comando Academia liga, segura a IA e desliga");
        } finally { e.llm = model; e.sink = own; clip.delete(); }
    }
    private void block(String name, List<String> late, Step s) { try { approve = true; s.run(); } catch (Throwable z) { late.add(name + ": " + z); List<String> l = ErrLog.lines(); log.append("\nFAIL ").append(name).append(' ').append(z).append(" | registro: ").append(String.join(" # ", l.subList(Math.max(0, l.size() - 4), l.size()))); approve = true; } }
    private void shell(String c) throws Exception { try (java.io.InputStream i = new android.os.ParcelFileDescriptor.AutoCloseInputStream(getUiAutomation(android.app.UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).executeShellCommand(c))) { while (i.read() != -1) { } } }
    private String out(String c) throws Exception { try (java.io.InputStream i = new android.os.ParcelFileDescriptor.AutoCloseInputStream(getUiAutomation(android.app.UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).executeShellCommand(c))) { java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); byte[] x = new byte[8192]; for (int n; (n = i.read(x)) > 0; ) b.write(x, 0, n); return b.toString("UTF-8"); } }
    private String settingsLog() throws Exception { StringBuilder b = new StringBuilder(); for (String l : out("logcat -d -t 2500").split("\n")) if (l.matches("(?i).*(START u0|Background activity|ActivityTaskManager|DevelopmentSettings|com.android.settings).*") && !l.contains("nexus_fake")) b.append(l.length() > 230 ? l.substring(18, 230) : l).append(" ~ "); return b.length() > 1000 ? b.substring(b.length() - 1000) : b.toString(); }
    private static void is(boolean b, String m) { if (!b) throw new AssertionError(m); }
    private JSONObject ask(String text) throws Exception { reply = null; is(e.run("t" + SystemClock.uptimeMillis(), text, new JSONArray(), "", false), "agente ocupado"); await("resposta a: " + text, 140, () -> reply != null); return reply; }
    private void home() throws Exception { getTargetContext().startActivity(new Intent(getTargetContext(), MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); long[] since = {0}; // in front and settled: right after leaving another app Android can still pause it once more
        await("NEXUS na tela", 30, () -> { if (!MainActivity.resumed) since[0] = 0; else if (since[0] == 0) since[0] = SystemClock.uptimeMillis(); return since[0] > 0 && SystemClock.uptimeMillis() - since[0] > 1200; }); }

    private int brightness() throws Exception { return android.provider.Settings.System.getInt(getTargetContext().getContentResolver(), android.provider.Settings.System.SCREEN_BRIGHTNESS); }
    /** NEXUS Core on a real Android: no model may be called here. */
    /** The computer is simulated: what is proven here is that Claude's orders run on this tablet, under the same rules. */
    private void claude() throws Exception {
        java.util.List<JSONObject> sent = new java.util.concurrent.CopyOnWriteArrayList<>(); int[] at = {0}; asked.clear(); approve = true; e.llm = (m, k) -> new AiRouter.Reply("resumo pronto", "Teste", "m");
        JSONArray orders = new JSONArray().put(new JSONObject().put("id", "a1").put("tool", "volume").put("args", new JSONObject().put("nivel", "20").put("direto", "true"))).put(new JSONObject().put("id", "a2").put("tool", "delegar").put("args", new JSONObject().put("texto", "resuma isto")));
        e.line = b -> { sent.add(new JSONObject(b.toString())); String op = b.optString("op"); JSONObject mission = new JSONObject().put("id", "m1").put("status", "running"); if (op.equals("tool_result")) at[0]++; if (op.equals("detail")) { if (at[0] < 2) mission.put("calls", new JSONArray().put(orders.get(at[0]))); else mission.put("status", "done").put("result", "Claro! Deixei o volume em 20."); } return new JSONObject().put("ok", true).put("mission", mission); };
        reply = null; e.run("c1", "deixe tudo mais silencioso do jeito que você achar melhor para eu trabalhar", new JSONArray(), "", false, "claude", null, "chatA"); await("Claude responde", 40, () -> reply != null); is(reply.optString("provider").equals("Claude") && reply.optString("text").equals("Deixei o volume em 20."), reply.toString());
        is(sent.get(0).optString("kind").equals("tablet") && sent.get(0).optString("guide").contains("abrir_app"), "lista de ferramentas"); long results = sent.stream().filter(x -> x.optString("op").equals("tool_result")).count(); is(results == 2, "resultados " + results); is(sent.stream().anyMatch(x -> x.optString("item").equals("a2") && x.optString("text").equals("resumo pronto")), "delegação");
        sent.clear(); reply = null; e.run("c2", "e o que mais você sugere para eu me concentrar", new JSONArray(), "", false, "claude+", null, "chatA"); await("Claude continua", 40, () -> reply != null); is(sent.get(0).optString("mission").equals("m1"), "mesma conversa: " + sent.get(0)); pass("Claude no chat: usa as ferramentas do tablet, delega texto e continua a mesma conversa");
        e.line = b -> new JSONObject().put("ok", false).put("offline", true).put("error", "O computador não respondeu."); reply = null; e.run("c3", "abra a lista de coisas que eu deixei para depois e arrume", new JSONArray(), "", false, "claude", null, "chatB"); await("PC desligado", 40, () -> reply != null); is(reply.optString("text").contains("ABRIR_NEXUS_PC"), reply.toString()); pass("com o PC desligado ela diz o que falta em vez de fingir"); e.line = null;
    }
    /** Android guide on a real system (English emulator): one developer switch found, tapped and read back, without a model. */
    private void guide() throws Exception {
        home(); asked.clear(); approve = true; e.llm = (m, k) -> { throw new IllegalStateException("não deveria usar IA"); };
        shell("settings put global development_settings_enabled 1"); shell("settings put system show_touches 0"); shell("am start -a android.settings.SETTINGS"); SystemClock.sleep(6000); home(); SystemClock.sleep(1000); android.content.ContentResolver cr = getTargetContext().getContentResolver();
        shell("settings put system sound_effects_enabled 0"); JSONObject r = ask("ative os sons de toque"); log.append("\n").append("INFO p guia, sons de toque: " + r.optString("text") + " | " + ScreenService.get().read().replace('\n', '~')); home(); asked.clear();
        r = ask("ative o mostrar toques"); is(android.provider.Settings.System.getInt(cr, "show_touches", 0) == 1, "mostrar toques ligado: " + r.optString("text") + " | " + ScreenService.get().read().replace('\n', '~')); is(asked.size() == 1, "um pedido de sim: " + asked);
        home(); r = ask("desative o mostrar toques nas opções do desenvolvedor"); is(android.provider.Settings.System.getInt(cr, "show_touches", 0) == 0, "mostrar toques desligado: " + r); pass("guia Android: liga, confere e desliga Mostrar toques: " + r.optString("text")); home();
    }
    private void judgement() throws Exception {
        int[] n = {0}; e.llm = (m, k) -> new AiRouter.Reply(n[0]++ == 0 ? "{\"resposta\":\"Pronto, liguei o abajur da sala.\"}" : "{\"resposta\":\"Não controlo o abajur daqui.\"}", "Teste", "m"); reply = null; e.run("j1", "ligue o abajur azul da minha sala de estar agora", new JSONArray(), "", false); await("juízo", 40, () -> reply != null);
        is(n[0] == 0 || !reply.optString("text").contains("liguei o abajur"), reply.toString()); pass("resposta que diz ter feito sem fazer volta para ser corrigida");
    }
    private void core() throws Exception {
        home(); asked.clear(); approve = true; e.llm = (m, k) -> { throw new IllegalStateException("não deveria usar IA"); }; CoreDevice d = CoreDevice.get(getTargetContext(), e.tools, e); is(d.allowed("brilho"), "permissão de brilho");
        is(ask("brilho em 80%").optString("text").contains("80"), "80%"); int before = brightness(); JSONObject r = ask("Abaixe o brilho da tela e abra as configurações do tablet."); is(brightness() < before, "brilho " + before + " → " + brightness() + " " + r); await("Configurações na frente", 15, () -> ScreenService.get().currentPackage().contains("settings")); is("NEXUS".equals(r.optString("provider")), r.toString()); pass("core: brilho " + before + " → " + brightness() + " e outro app, num pedido só, sem IA: " + r.optString("text") + " (" + r.optLong("ms") + " ms)");
        home(); r = ask("abaixe o brilho e abra o aplicativo settings"); is(r.optString("text").contains("Abri"), r.toString()); log.append("\nINFO recibos: ").append(d.core.panel().length()).append(" bytes de painel");
        home(); r = ask("aumente o volume, brilho em 50% e quanto tem de bateria"); is(r.optString("text").contains("Volume") && r.optString("text").contains("50%") && r.optString("text").contains("Bateria"), r.toString()); pass("core: três pedidos juntos: " + r.optString("text")); r = ask("desfaz"); is(r.optString("text").startsWith("Desfiz"), r.toString()); pass("core: desfaz: " + r.optString("text"));
        r = ask("marque dentista dia 20/01/2027 às 16h com lembrete de 30 minutos"); is(r.optString("text").contains("30 minutos antes"), r.toString()); int found = 0; try (android.database.Cursor c = getTargetContext().getContentResolver().query(CalendarContract.Reminders.CONTENT_URI, new String[]{CalendarContract.Reminders.MINUTES}, null, null, null)) { while (c != null && c.moveToNext()) if (c.getInt(0) == 30) found++; } is(found > 0, "lembrete gravado"); is(asked.isEmpty(), "sem conflito, sem pergunta: " + asked);
        SystemClock.sleep(5200); approve = false; r = ask("marque reunião com fornecedor dia 20/01/2027 às 16:15"); is(asked.stream().anyMatch(x -> x.contains("dentista")), "avisa conflito " + asked + r); is(r.optString("text").contains("Não criei"), r.toString()); approve = true; pass("core: compromisso com lembrete e aviso de conflito");
        ask("sempre que eu disser modo leitura, coloque o brilho em 30% e o volume em 20%"); r = ask("modo leitura"); is(r.optString("text").contains("30%") && r.optString("text").contains("20%"), r.toString()); is(new java.io.File(getTargetContext().getFilesDir(), "nexus_core/rotinas.json").isFile(), "rotina guardada"); pass("core: rotina ensinada e usada: " + r.optString("text"));
        is(ask("quais permissões estão faltando?").optString("text").length() > 5, "permissões"); r = ask("quais ferramentas estão funcionando?"); is(r.optString("text").contains("brilho"), r.toString()); pass("core: conhece o próprio estado: " + r.optString("text"));
        String[] say = {"abaixe o brilho da tela e abra o youtube","quanto tem de bateria","marque dentista sexta às 15:30 e me lembre 1 hora antes","se a bateria estiver abaixo de 20%, diminua o brilho","conte uma história longa"}; long[] us = new long[200]; for (int i = 0; i < 200; i++) us[i] = d.core.interpreter.read(say[i % say.length]).micros; pass("core: entender um pedido, neste Android: " + AgentLogic.percentile(us, 50) / 1000.0 + " ms mediana, " + AgentLogic.percentile(us, 95) / 1000.0 + " ms p95");
        await("telas do core", 15, () -> MainActivity.SERVED.contains("nexus-core.js")); home();
    }
    private void all() throws Exception {
        home(); e = AgentEngine.get(getTargetContext());
        e.sink = (type, v) -> {
            if ("agent_reply".equals(type)) reply = (JSONObject) v;
            if ("agent_confirm".equals(type)) { asked.add(((JSONObject) v).optString("text")); e.answer(((JSONObject) v).optString("id"), approve); }
        };
        pass("NEXUS abre");
        await("módulos da interface carregados", 30, () -> !MainActivity.SERVED.contains("mars-material.js") && MainActivity.SERVED.contains("onira-vitrine.js") && MainActivity.SERVED.contains("nexus-v13.js") && MainActivity.SERVED.contains("nexus-gl.js") && MainActivity.SERVED.contains("onira-scene.js") && MainActivity.SERVED.contains("onira-ui.js") && MainActivity.SERVED.contains("nexus-energy.js") && MainActivity.SERVED.contains("nexus-central.js")); pass("interface nova carregada no aparelho: " + MainActivity.SERVED);
        await("medidas do planeta", 60, () -> MainActivity.lastPerf.contains("\"engine\":\"onira\"")); pass("símbolo e rede desenhados pela cena OFOM (emulador, sem placa de vídeo): " + MainActivity.lastPerf);
        await("som de abertura", 10, () -> Sons.welcomed == 1); getTargetContext().startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); SystemClock.sleep(1500); home(); is(Sons.welcomed == 1, "abertura tocou " + Sons.welcomed); pass("som de abertura uma vez, e não ao voltar para a tela");
        await("serviço de controle de tela", 90, () -> ScreenService.get() != null); pass("controle de tela ativo");
        { java.util.concurrent.atomic.AtomicReference<JSONObject> note = new java.util.concurrent.atomic.AtomicReference<>(); is(Avisos.allowed(getTargetContext()), "acesso às notificações"); Avisos.sink = note::set; await("notificação de outro aplicativo", 70, () -> { if (note.get() == null) { JSONArray w = Avisos.waiting(); if (w.length() > 0) note.set(w.getJSONObject(0)); } return note.get() != null; }); is(note.get().optString("title").contains("Fornecedor") && note.get().optString("text").contains("Caixa"), note.get().toString()); pass("notificação de outro aplicativo chega à interface: " + note.get().optString("app")); }
        { JSONObject d = ask("FOM, relatório do dia"); is("NEXUS".equals(d.optString("provider")) && d.optBoolean("aloud") && d.optString("text").length() > 20, d.toString()); d = ask("Dicas de Melhorias"); is("NEXUS".equals(d.optString("provider")) && d.optBoolean("aloud"), d.toString()); d = ask("FOM, leia as notícias do dia"); is("NEXUS".equals(d.optString("provider")) && d.optBoolean("aloud") && d.optString("text").length() > 20, "vitrine não respondeu pelo núcleo"); pass("relatório do dia e dicas de melhorias respondem sem IA e em voz alta"); }

        JSONObject r = ask("abrir configurações"); is(r.optBoolean("ok"), r.toString());
        await("Configurações na tela", 20, () -> ScreenService.get().currentPackage().contains("settings")); pass("abre um aplicativo por comando, sem IA: " + r.optString("text"));

        home(); int[] step = {0}, again = {0}; String[] seen = {""}; java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        e.llm = (messages, kind) -> {
            String last = messages.getJSONObject(messages.length() - 1).getString("content"); String say;
            if (step[0]++ == 0) say = "Vou abrir. {\"ferramenta\":\"abrir_app\",\"args\":{\"nome\":\"Settings\"}}";
            else if (step[0] == 2) { seen[0] = last; Matcher m = Pattern.compile("(?m)^(\\d+) \\[botão\\] (.*(?:Network|Display|Battery|Connected).*)$").matcher(last); is(m.find(), "tela sem itens: " + last); say = "{\"ferramenta\":\"tocar\",\"args\":{\"id\":" + m.group(1) + "}}"; }
            // Settings redraws itself while it opens. The refusal is right; whoever plays the model does what the message says: reads again, at most three times.
            else if (last.contains("A tela mudou") && again[0]++ < 3) { step[0] = 1; say = "{\"ferramenta\":\"ler_tela\",\"args\":{}}"; }
            else { is(last.contains("Tela agora"), last); seen[0] = last; say = "{\"resposta\":\"Pronto, abri o item.\"}"; }
            return new AiRouter.Reply(say, "Teste", "roteiro");
        };
        // The confirmation appears over the other app, so answer it through the engine as the button would.
        Thread yes = new Thread(() -> { try { for (int i = 0; i < 900 && !done.get(); i++) { Thread.sleep(100); java.lang.reflect.Field f = AgentEngine.class.getDeclaredField("question"); f.setAccessible(true); java.util.concurrent.CompletableFuture<?> q = (java.util.concurrent.CompletableFuture<?>) f.get(e); if (q != null) { asked.add("overlay"); Thread.sleep(1500); q.getClass().getMethod("complete", Object.class).invoke(q, true); } } } catch (Exception ignored) {} });
        yes.start(); r = ask("entre nas configurações e toque no primeiro item do menu"); done.set(true); is("Pronto, abri o item.".equals(r.optString("text")), r.toString()); is(asked.contains("overlay"), "toque em Configurações deveria pedir confirmação");
        pass("agente lê a tela, pede confirmação e toca em outro app");

        home(); AgentTools t = e.tools; t.reset();
        is(AgentTools.filesAllowed(), "acesso a arquivos");
        is(t.run("escrever_arquivo", new JSONObject().put("caminho", "Documents/nexus-teste.txt").put("texto", "olá axé")).contains("salvo"), "escrever");
        approve = false; boolean refused = false; try { t.run("ler_arquivo", new JSONObject().put("caminho", "Documents/nexus-teste.txt")); } catch (Exception z) { refused = true; } is(refused, "arquivo foi para a IA sem o sim"); approve = true;
        is(t.run("ler_arquivo", new JSONObject().put("caminho", "Documents/nexus-teste.txt")).equals("olá axé"), "ler");
        String day = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")); t.run("escrever_arquivo", new JSONObject().put("caminho", "Documents/onira-movimento.csv").put("texto", "Extrato da conta\nData;Lancamento;Valor\n" + day + ";Mercado Exemplo;-45,90\n" + day + ";Pix recebido Sicrano;120,00\n" + day + ";Posto Modelo;-80,00\n"));
        String bank = t.run("ler_arquivo", new JSONObject().put("caminho", "Documents/onira-movimento.csv")); is(bank.contains("não vai para uma IA") && !bank.contains("Mercado"), "extrato para a IA: " + bank); t.run("excluir_arquivo", new JSONObject().put("caminho", "Documents/onira-movimento.csv")); pass("arquivo só vai à IA com o sim; extrato nunca");
        t.run("tecla", new JSONObject().put("nome", "notificacoes")); SystemClock.sleep(1800); String shade = ScreenService.get().read(); shell("cmd statusbar collapse"); SystemClock.sleep(900); is(shade.contains("não lê os avisos"), "barra de avisos lida: " + shade); pass("barra de avisos nunca é lida"); home();
        is(t.run("buscar_arquivos", new JSONObject().put("nome", "nexus teste")).contains("nexus-teste.txt"), "buscar");
        approve = false; try { t.run("excluir_arquivo", new JSONObject().put("caminho", "Documents/nexus-teste.txt")); throw new AssertionError("exclusão sem autorização"); } catch (AgentTools.Denied ok) {}
        approve = true; is(t.run("excluir_arquivo", new JSONObject().put("caminho", "Documents/nexus-teste.txt")).contains("lixeira"), "lixeira");
        try { t.path("../../../data/data"); throw new AssertionError("saiu do armazenamento"); } catch (SecurityException ok) {}
        pass("arquivos: criar, ler, buscar, negar, lixeira e limite de pasta");
        try { t.run("ler_pagina", new JSONObject().put("url", "https://127.0.0.1/")); throw new AssertionError("rede interna"); } catch (SecurityException ok) {} pass("rede interna bloqueada");

        ContentValues v = new ContentValues(); v.put(CalendarContract.Calendars.ACCOUNT_NAME, "teste"); v.put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL); v.put(CalendarContract.Calendars.NAME, "teste"); v.put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "teste"); v.put(CalendarContract.Calendars.CALENDAR_COLOR, 0xffff0000); v.put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER); v.put(CalendarContract.Calendars.OWNER_ACCOUNT, "teste"); v.put(CalendarContract.Calendars.VISIBLE, 1); v.put(CalendarContract.Calendars.SYNC_EVENTS, 1);
        Uri u = CalendarContract.Calendars.CONTENT_URI.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true").appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, "teste").appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build(); getTargetContext().getContentResolver().insert(u, v);
        t.reset(); String made = t.run("agenda_criar", new JSONObject().put("titulo", "Reunião teste").put("data", "2027-01-15").put("hora", "14:30")); is(made.contains("criado"), made);
        String list = t.run("agenda_listar", new JSONObject().put("de", "2027-01-15").put("ate", "2027-01-15")); is(list.contains("14:30 - Reunião teste"), list); pass("agenda do tablet: cria e lê compromisso");

        core(); claude(); judgement(); guide(); t = e.tools;

        e.llm = (m, k) -> { Thread.sleep(30000); return null; }; reply = null; e.run("stop", "conte uma história longa", new JSONArray(), "", false); Thread.sleep(500); e.stop(); await("parar", 5, () -> reply != null); is(reply.optBoolean("stopped"), "parar"); pass("botão parar interrompe o agente");
        // Voice: the settings answer and the microphone opens and closes without a recognizer on this system.
        java.util.List<String> heard = new java.util.concurrent.CopyOnWriteArrayList<>(); Ear ear = new Ear(getTargetContext(), e.router(), (type, x) -> heard.add(type + "=" + x)); is(ear.config().getJSONArray("words").length() > 20, "vocabulário"); runOnMainSync(() -> ear.start(Ear.Mode.TEST, null)); await("microfone abre", 20, () -> heard.stream().anyMatch(x -> x.startsWith("voice_level") || x.startsWith("voice_error"))); runOnMainSync(() -> ear.stop(true)); await("microfone fecha", 5, () -> heard.contains("voice_stop=Microfone desativado")); int size = heard.size(); Thread.sleep(700); is(heard.size() == size, "sessão encerrada continua falando"); pass("microfone abre, mede e silencia ao parar: " + heard.get(0));
        // The screen always says "stop" before a new "start"; two Ears (screen and floating button) share one microphone. No recording may open over another.
        Ear.clashes = 0; Ear two = new Ear(getTargetContext(), e.router(), (type, x) -> heard.add("2" + type + "=" + x)); for (int i = 0; i < 6; i++) { Ear who = i % 2 == 0 ? ear : two, was = i % 2 == 0 ? two : ear; heard.clear(); runOnMainSync(() -> { was.stop(false); who.stop(true); who.start(Ear.Mode.TEST, null); }); await("troca de escuta", 10, () -> heard.stream().anyMatch(x -> x.contains("voice_level") || x.contains("voice_error"))); is(heard.stream().noneMatch(x -> x.contains("em uso")), heard.toString()); }
        runOnMainSync(() -> { ear.stop(false); two.stop(false); }); is(Ear.clashes == 0, "gravações sobrepostas: " + Ear.clashes); two.close(); pass("uma escuta só começa depois que a anterior solta o microfone");

        // The tablet's recognizer with its real habits: whatever words it showed must arrive, once, in every mode; and the same request goes from speech to answer on the real screen.
        List<String> late = new ArrayList<>(); // independent blocks: one failing does not hide the next, and all are reported
        try {
            String[] habit = {"normal"}; Ear.stand = l -> service(l, habit); for (String how : new String[]{"normal","erro","vazio","mudo","rede","ocupado","pedaco","toque"}) for (Ear.Mode mode : how.equals("mudo") || how.equals("ocupado") ? new Ear.Mode[]{Ear.Mode.CMD} : new Ear.Mode[]{Ear.Mode.CMD, Ear.Mode.CONT}) {
                habit[0] = how; heard.clear(); runOnMainSync(() -> ear.start(mode, null)); if (how.equals("toque")) { await("prévia", 10, () -> heard.stream().anyMatch(x -> x.startsWith("voice_partial") && x.contains("agora"))); runOnMainSync(ear::finish); }
                await("fala entregue: " + how, 15, () -> heard.stream().anyMatch(x -> x.startsWith("voice_result") || x.startsWith("voice_silence") || x.startsWith("voice_cancel") || x.startsWith("voice_error"))); SystemClock.sleep(400);
                is(heard.stream().filter(x -> x.startsWith("voice_result")).count() == 1 && heard.stream().anyMatch(x -> x.startsWith("voice_result") && x.toLowerCase().contains("que horas são agora")), how + " " + mode + ": " + heard); }
            pass("o que apareceu na tela sempre é entregue, uma vez: final normal, com erro, vazio, sem final, sem rede, ocupado, incompleto e com toque");
            habit[0] = "erro"; home(); SystemClock.sleep(1500); reply = null; e.llm = (m, k) -> { throw new IllegalStateException("não deveria usar IA"); }; MainActivity a = MainActivity.live; is(a != null, "tela"); java.util.function.BiConsumer<String,Object> own = e.sink; e.sink = (ty, val) -> { own.accept(ty, val); a.runOnUiThread(() -> a.tell(ty, val)); }; runOnMainSync(() -> a.js("NX.showView('universe');localStorage.setItem('nexus-wake','off');localStorage.setItem('nx-voice','single');document.querySelector('#cmdMic').click()"));
            await("da fala à resposta na tela", 25, () -> reply != null); is(reply.optString("text").matches("(?s).*\\d+.*") && reply.optBoolean("aloud"), "resposta " + reply); String[] st = {""}; await("repouso depois da fala", 25, () -> { runOnMainSync(() -> a.js("NXtalk.state+' '+NX.talk", x -> st[0] = x)); return st[0].contains("IDLE false"); }); pass("microfone → prévia → erro do reconhecedor → envio → resposta falada → repouso, na tela de verdade"); e.sink = own;
            Ear.stand = null;
        } catch (Throwable z) { late.add("voz: " + z); log.append("\nFAIL voz ").append(z); Ear.stand = null; }

        // Offline name detector: real library, real model, one call and one ordinary sentence.
        try { Wake.install(getTargetContext(), x -> {}); } catch (Exception x) { log.append("\nINFO modelo do detector não baixou: ").append(x); }
        if (Wake.installed(getTargetContext())) { Wake w = new Wake(getTargetContext()); long w0 = SystemClock.uptimeMillis(); w.reset(); long load = SystemClock.uptimeMillis() - w0; boolean[] hit = new boolean[2]; long[] cost = new long[2]; String[] files = {"nome.wav", "outra.wav"}; for (int i = 0; i < 2; i++) { byte[] b; try (java.io.InputStream in = getContext().getAssets().open(files[i])) { b = in.readAllBytes(); } short[] pcm = new short[(b.length - 44) / 2]; java.nio.ByteBuffer.wrap(b, 44, pcm.length * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm); w.reset(); w0 = SystemClock.uptimeMillis(); short[] f = new short[480]; for (int j = 0; j + 480 <= pcm.length; j += 480) { System.arraycopy(pcm, j, f, 0, 480); if (w.feed(f, 480)) hit[i] = true; } cost[i] = (SystemClock.uptimeMillis() - w0) * 100 / (pcm.length / 16); } is(hit[0] && !hit[1], "detector " + hit[0] + " " + hit[1]); w.close(); pass("detector ouve o nome sem internet e ignora outra frase (carregou em " + load + " ms, " + cost[1] + "% do tempo de áudio neste emulador)"); }

        // The screen is held by OFOM's own window, and the diary answers.
        home(); await("tela ativa", 10, () -> Vigia.awake); org.json.JSONObject diary = Vigia.report(getTargetContext()); is(diary.has("events") && !diary.optString("speak").isEmpty() && new java.io.File(getTargetContext().getFilesDir(), "diario.txt").length() > 20, "diário: " + diary); pass("tela fica ativa com a OFOM na frente e o diário do tablet responde: " + diary.optString("speak"));

        // Floating voice button: the microphone service starts, the button appears over other apps, a touch listens and another stops.
        home(); runOnMainSync(() -> VoiceChat.enable(getTargetContext(), true)); await("serviço de voz", 10, () -> VoiceChat.live != null); is(!ScreenService.get().bubbleShown(), "com o NEXUS na tela o botão fica escondido"); ScreenService.get().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME); await("fora do NEXUS", 10, () -> !MainActivity.resumed); await("botão flutuante", 10, () -> ScreenService.get().bubbleShown());
        is(ScreenService.get().bubbleSays().contains("Aguardando"), ScreenService.get().bubbleSays()); int rang = Sons.played;
        runOnMainSync(() -> VoiceChat.live.toggle()); await("ouvindo pelo botão", 8, () -> VoiceChat.live.state() == VoiceChat.State.LISTEN); is(Sons.played > rang && Sons.lastPlayed == com.aiuniverse.nexus.core.Cues.Cue.OPEN, "som ao abrir o microfone: " + Sons.lastPlayed); await("botão diz que escuta", 3, () -> ScreenService.get().bubbleSays().contains("Escutando")); SystemClock.sleep(2500); VoiceChat.State now = VoiceChat.live.state(); is(now == VoiceChat.State.LISTEN || now == VoiceChat.State.OPENING || now == VoiceChat.State.ERROR, "estado " + now); is(now != VoiceChat.State.ERROR || Sons.lastPlayed == com.aiuniverse.nexus.core.Cues.Cue.FAIL, "falha avisada por som: " + Sons.lastPlayed);
        if (now != VoiceChat.State.ERROR) runOnMainSync(() -> VoiceChat.live.toggle()); await("toque sem fala encerra", 14, () -> VoiceChat.live.state() == VoiceChat.State.OFF);
        runOnMainSync(() -> VoiceChat.enable(getTargetContext(), false)); await("botão some", 10, () -> VoiceChat.live == null && !ScreenService.get().bubbleShown()); pass("botão de voz flutuante: aparece fora do NEXUS, escuta com um toque e para com outro");

        // Uninstall from start to end with one yes.
        home(); asked.clear(); approve = true; e.llm = (m, k) -> { throw new IllegalStateException("não deveria usar IA"); };
        StringBuilder saw = new StringBuilder(); Thread spy = new Thread(() -> { String last0 = ""; for (int i = 0; i < 60; i++) { SystemClock.sleep(1000); String x; try { x = ScreenService.get().read(); } catch (Throwable q) { x = "" + q; } x = x.substring(0, Math.min(300, x.length())); if (!x.equals(last0)) saw.append("\n[").append(i).append("s] ").append(x); last0 = x; } }); spy.setDaemon(true); spy.start();
        r = ask("Desinstala o aplicativo Lanterna Teste"); if (!r.optString("text").contains("foi excluído")) log.append("\nTELAS ").append(saw); is(r.optString("text").contains("foi excluído"), r.toString()); is(asked.stream().anyMatch(x -> x.contains("Lanterna Teste")), "confirmação"); try { getTargetContext().getPackageManager().getApplicationInfo("teste.lanterna", 0); throw new AssertionError("continua instalado"); } catch (android.content.pm.PackageManager.NameNotFoundException ok) {} pass("desinstala de ponta a ponta com um único sim: " + r.optString("text"));
        r = ask("desinstalar o aplicativo settings"); is(r.optString("text").contains("veio de fábrica"), r.toString()); pass("aplicativo de fábrica explica o motivo");
        // The order written as code by a model is carried out, never shown.
        home(); step[0] = 0; e.llm = (m, k) -> new AiRouter.Reply(step[0]++ == 0 ? "```tool_code\nprint(default_api.volume(nivel=\"30\"))\n```" : "{\"resposta\":\"Pronto.\"}", "Teste", "roteiro"); r = ask("deixa o som em um nível confortável para a loja"); is(r.optString("text").equals("Pronto.") && step[0] == 2, r.toString()); pass("ordem em formato de código é executada");

        // OFOM about herself: a spoken change goes through the button of the real page and is read again.
        home(); approve = true; e.llm = (k1, k2) -> { throw new IllegalStateException("não deveria usar IA"); }; SystemLink sys = new SystemLink(getTargetContext(), e.tools); await("a tela descreve seus ajustes", 30, () -> sys.settings().size() >= 8);
        block("cloudflare", late, this::cloudflare); block("finanças", late, this::financas); block("anexos", late, this::anexos); block("abrir loja", late, this::abrirLoja);
        block("ajustes", late, () -> {
            String w0 = ask("desligue o som das notificações").optString("text"); is(w0.contains("Conferi"), w0 + " · lido como " + CoreDevice.get(getTargetContext(), e.tools, e).core.interpreter.read("desligue o som das notificações").acts + " · catálogo " + sys.settings()); String[] plop = {""}; MainActivity page = MainActivity.live; runOnMainSync(() -> page.js("String(NXplop.on)", x -> plop[0] = x)); await("ajuste lido na página", 5, () -> plop[0].contains("false")); ask("ligue o som das notificações"); pass("ajuste da própria OFOM muda por voz, com autorização, e é conferido na tela");
            String dg = ask("por que você está lenta?").optString("text"); is(dg.contains("Medi agora") && dg.contains("memória livre"), dg); pass("diagnóstico com números reais: " + dg); String rk = ask("tem algum risco no tablet?").optString("text"); is(rk.contains("Play Store"), rk); pass("sinais de risco com evidência: " + rk);
        });
        block("arquivos", late, () -> {
            // Copy, never over another file; biggest and repeated files.
            java.io.File dir = new java.io.File(android.os.Environment.getExternalStorageDirectory(), "Download/oni-teste"); dir.mkdirs(); byte[] body = new byte[6_000_000]; new java.util.Random(7).nextBytes(body); java.nio.file.Files.write(new java.io.File(dir, "a.bin").toPath(), body); e.tools.reset(); String cp = e.tools.run("copiar_arquivo", new JSONObject().put("de", "Download/oni-teste/a.bin").put("para", "Download/oni-teste/b.bin")); is(cp.contains("conferido") && new java.io.File(dir, "b.bin").length() == body.length, cp); is(e.tools.run("copiar_arquivo", new JSONObject().put("de", "Download/oni-teste/a.bin").put("para", "Download/oni-teste/b.bin")).contains("Já existe"), "sobrescreveu"); is(e.tools.run("arquivos_repetidos", new JSONObject()).contains("oni-teste"), "repetidos"); is(e.tools.run("arquivos_grandes", new JSONObject()).contains("oni-teste"), "grandes"); for (String f : new String[]{"a.bin","b.bin"}) new java.io.File(dir, f).delete(); dir.delete(); pass("copia sem substituir, encontra maiores e repetidos");
        });
        block("aplicativos por pedido", late, this::aplicativosPorPedido);
        block("vídeo por pedido", late, this::videoPorPedido);
        block("atalhos", late, () -> {
            // Shortcuts made by OFOM: they work, only with her own mark, and stop when told.
            String c1 = ask("crie um atalho chamado Teste Oni para que horas são").optString("text"); is(c1.contains("Criei o atalho"), c1); Thread.sleep(1500); ScreenService.get().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK); home(); Intent cut = getTargetContext().getSystemService(android.content.pm.ShortcutManager.class).getDynamicShortcuts().get(0).getIntent(); is(SystemLink.touched(getTargetContext(), cut) != null && SystemLink.touched(getTargetContext(), new Intent(cut).putExtra("token", "outro")) == null, "marca do atalho");
            reply = null; getTargetContext().startActivity(new Intent(cut).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); await("atalho faz o pedido", 20, () -> reply != null); is(ask("quais são os seus atalhos").optString("text").contains("Teste Oni"), "lista"); String c2 = ask("desligue o atalho Teste Oni").optString("text"); is(c2.contains("conferi") && SystemLink.touched(getTargetContext(), cut) == null, c2); is(ask("desligue o atalho Lanterna do Painel").optString("text").contains("não fui eu que criei"), "atalho alheio"); pass("atalho próprio funciona, recusa imitação e desliga; o de outros é explicado");
        });
        block("loja", late, () -> {
            // The store page in its public format; a page without price is never called free.
            java.util.Map<String,Object> sp = SystemLink.page("<html>Contém anúncios<script type=\"application/ld+json\" nonce=\"x\">{\"@type\":\"SoftwareApplication\",\"name\":\"Gravador <b>\",\"author\":{\"name\":\"Autor\"},\"offers\":[{\"price\":\"0\"}],\"aggregateRating\":{\"ratingValue\":\"4.5\"}}</script>"); is(Boolean.TRUE.equals(sp.get("gratis")) && Boolean.TRUE.equals(sp.get("anuncios")) && !String.valueOf(sp.get("nome")).contains("<"), "loja " + sp); is(Boolean.FALSE.equals(SystemLink.page("<script type=\"application/ld+json\">{\"name\":\"X\"}</script>").get("gratis")), "sem preço"); java.util.Map<String,Object> real = sys.store("com.google.android.apps.translate"); log.append("\nINFO página real da Play Store: ").append(real);
        });
        block("gravação", late, () -> {
            // Screen recording with Android's own mechanism. The system question is answered beforehand only on this emulator.
            shell("appops set " + getTargetContext().getPackageName() + " PROJECT_MEDIA allow"); home(); String g1 = ask("grave a tela").optString("text"); is(g1.startsWith("Gravando a tela"), g1); SystemClock.sleep(3500); String g2 = ask("pare de gravar a tela").optString("text"); is(g2.contains("Gravação salva") && Recorder.live == null, g2); shell("appops set " + getTargetContext().getPackageName() + " PROJECT_MEDIA default"); pass("gravação da tela nativa: " + g2);
        });

        // Claude inside NEXUS: its app works under a NEXUS page.
        home(); boolean[] cover = {false}; Thread watch = new Thread(() -> { for (int i = 0; i < 1200; i++) { if (ScreenService.get().covered() && !MainActivity.resumed) cover[0] = true; SystemClock.sleep(50); } }); watch.setDaemon(true); watch.start();
        reply = null; is(e.run("c1", "como está o Parverso?", new JSONArray(), "", false, "claude", null), "ocupado"); await("resposta do Claude", 90, () -> reply != null); String text = reply.optString("text"); is(text.contains("Parágrafo 1") && text.contains("fim da resposta 1") && text.contains("muito longa"), "resposta incompleta: " + text); is(reply.optString("provider").equals("Claude"), "origem"); is(cover[0], "página do NEXUS por cima"); await("volta ao NEXUS", 10, () -> MainActivity.resumed && !ScreenService.get().covered()); pass("Claude responde dentro do NEXUS, com " + text.length() + " letras");
        reply = null; e.run("c2", "e o que falta?", new JSONArray(), "", false, "claude+", null); await("segunda resposta", 90, () -> reply != null); text = reply.optString("text"); is(text.contains("fim da resposta 2") && !text.contains("fim da resposta 1"), "continuação: " + text); pass("a conversa com o Claude continua a mesma");
        for (String[] q : new String[][]{{"pesquisar_web","consulta","Salvador Bahia"},{"clima","cidade","São Paulo"}}) { t.reset(); String s; try { s = t.run(q[0], new JSONObject().put(q[1], q[2])); } catch (Exception x) { s = "FALHOU " + x; } log.append("\nINFO ").append(q[0]).append(": ").append(s.replace('\n', ' '), 0, Math.min(420, s.length())); }
        is(late.isEmpty(), late.toString());
    }
}
