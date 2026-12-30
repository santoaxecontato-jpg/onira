package com.aiuniverse.nexus;

import android.content.Context;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Last problems seen on this tablet, so they can be read in Ajustes and sent for diagnosis. No request text, keys or personal data. */
final class ErrLog {
    private static File file; private static String version = ""; private ErrLog() {}
    static synchronized void init(Context c) { if (file == null) { file = new File(c.getApplicationContext().getFilesDir(), "erros.txt"); version = Updater.name(c); } }
    static synchronized void add(String where, Throwable e) { StringBuilder b = new StringBuilder(String.valueOf(e)); StackTraceElement[] s = e.getStackTrace(); for (int i = 0; i < Math.min(6, s.length); i++) b.append(" ← ").append(s[i].getClassName().replace("com.aiuniverse.nexus.", "")).append('.').append(s[i].getMethodName()).append(':').append(s[i].getLineNumber()); Throwable c = e.getCause(); if (c != null && c != e) b.append(" | causa: ").append(c); add(where, b.toString()); }
    static synchronized void add(String where, String what) {
        // Cleaned before both: Android's own log is read by a cable and by the test reports.
        what = com.aiuniverse.nexus.core.Sigilo.log(what); android.util.Log.w("NEXUS", where + ": " + what); if (file == null) return;
        try { List<String> l = file.isFile() ? new ArrayList<>(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) : new ArrayList<>(); String t = new SimpleDateFormat("dd/MM HH:mm:ss", Locale.ROOT).format(new Date());
            l.add(t + " · " + version + " · " + where + " · " + what); while (l.size() > 60) l.remove(0); Files.write(file.toPath(), l, StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }
    static synchronized String read() { try { return file != null && file.isFile() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : ""; } catch (Exception e) { return ""; } }
    static synchronized void clear() { if (file != null) file.delete(); }
    static List<String> lines() { return new ArrayList<>(Arrays.asList(read().split("\n"))); }
}
