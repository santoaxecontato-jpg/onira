package com.aiuniverse.nexus;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.OpenableColumns;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.service.notification.StatusBarNotification;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.business.Company;
import com.aiuniverse.nexus.core.business.Sheet;
import com.aiuniverse.nexus.core.business.Sync;
import com.aiuniverse.nexus.core.fin.Fin;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Finanças on the tablet: the screen, the encrypted files, the reminders, the statement the person chooses and the Pix notices of the banks he marked.
 *  Sums and rules live in {@link Fin}. Nothing here goes to an AI, to the internet, to a panel or to a log. */
final class FinLink {
    static final int PICK = 7432, EXPORT = 7433;
    private static final String PREFS = "onira_fin", REMINDERS = "lembretes";
    static volatile BiConsumer<String,Object> screen;
    private static FinLink shared; private static Box box; private static Fin ledger;
    private static final ExecutorService NOTICES = Executors.newSingleThreadExecutor();
    private final Context app; private final Fin fin; private final ExecutorService work = Executors.newSingleThreadExecutor();
    private volatile String export; private final Set<String> heard = new HashSet<>();

    static synchronized FinLink get(Context c) { if (shared == null) shared = new FinLink(c.getApplicationContext()); return shared; }
    private FinLink(Context c) { app = c; AgentEngine e = AgentEngine.get(c); fin = CoreDevice.get(c, e.tools, e).fin; }
    /** The one book, which {@link CoreDevice} registers for the voice and the screen uses too. Reading it takes a while: never on the screen thread.
     *  Null when the saved book cannot be opened: the rest of the application goes on, and nothing is written over it. */
    static synchronized Fin book(Context c) {
        if (ledger == null) try {
            Context app = c.getApplicationContext(); Box files = box(app); files.changed = name -> { if (!name.equals(REMINDERS)) tell(op("mudou")); };
            ledger = new Fin(files, new Phone(app));
        } catch (RuntimeException e) { ErrLog.add("finanças", "não consegui abrir o livro"); }
        return ledger;
    }
    private static synchronized Box box(Context c) { if (box == null) box = new Box(new File(c.getNoBackupFilesDir(), "financas"), new Keystore()); return box; }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /* ---------- the files: encrypted, replaced all at once, the last 7 versions kept ---------- */
    /** Protects the key of the files. On the tablet it is the Android Keystore; the key never leaves it. */
    interface Wrapper { byte[] wrap(byte[] key) throws GeneralSecurityException; byte[] unwrap(byte[] wrapped) throws GeneralSecurityException; }
    /** Envelope: a random key encrypts the content (fast even with thousands of lines) and goes beside it, locked by the {@link Wrapper}. No Android in here, so it is tried on a computer. */
    static final class Box implements Store {
        static final int VERSIONS = 7; private static final byte[] MARK = {'O','F','N','1'};
        private final File dir; private final Wrapper lock; private byte[] key, wrapped; private final SecureRandom random = new SecureRandom();
        volatile java.util.function.Consumer<String> changed;
        Box(File dir, Wrapper lock) { this.dir = dir; this.lock = lock; }
        private File file(String name) { if (!name.matches("[A-Za-z0-9_.-]{1,60}") || name.startsWith(".")) throw new IllegalArgumentException("nome"); return new File(dir, name); }
        /** Null when nothing was saved. A damaged file gives the newest version that still opens; with none, it fails instead of passing as empty (and being overwritten). */
        public synchronized String read(String name) {
            File f = file(name); if (!f.exists()) return null;
            for (int i = 0; i <= VERSIONS; i++) {
                File x = i == 0 ? f : new File(dir, name + "." + i); if (!x.exists()) continue;
                try {
                    String t = open(Files.readAllBytes(x.toPath()));
                    if (i > 0) { Files.move(f.toPath(), new File(dir, name + ".ruim").toPath(), StandardCopyOption.REPLACE_EXISTING); put(f, seal(t)); }
                    return t;
                } catch (IOException | GeneralSecurityException | RuntimeException e) { /* try the version before */ }
            }
            throw new IllegalStateException("Não consegui abrir os dados de Finanças. Nada foi apagado.");
        }
        public synchronized void write(String name, String text) {
            File f = file(name);
            try {
                if (text == null) { rotate(name, f); Files.deleteIfExists(f.toPath()); }
                else { if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("pasta"); byte[] sealed = seal(text); rotate(name, f); put(f, sealed); }
            } catch (IOException | GeneralSecurityException e) { throw new IllegalStateException("Não consegui guardar os dados de Finanças. Confira o espaço livre do tablet."); }
            java.util.function.Consumer<String> c = changed; if (c != null) c.accept(name);
        }
        /** The current file stays in place (copied, not moved): there is no instant without it. */
        private void rotate(String name, File f) throws IOException {
            if (!f.exists()) return;
            for (int i = VERSIONS - 1; i >= 1; i--) { File a = new File(dir, name + "." + i); if (a.exists()) Files.move(a.toPath(), new File(dir, name + "." + (i + 1)).toPath(), StandardCopyOption.REPLACE_EXISTING); }
            File tmp = new File(dir, name + ".copia"); Files.copy(f.toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING); Files.move(tmp.toPath(), new File(dir, name + ".1").toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        private void put(File f, byte[] bytes) throws IOException {
            File tmp = new File(dir, f.getName() + ".novo"); try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(bytes); o.getFD().sync(); }
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        private byte[] seal(String text) throws GeneralSecurityException {
            if (key == null) { byte[] k = new byte[32]; random.nextBytes(k); wrapped = lock.wrap(k); key = k; }
            byte[] iv = new byte[12]; random.nextBytes(iv); Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] body = c.doFinal(text.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(4 + 2 + wrapped.length + 12 + body.length).put(MARK).putShort((short) wrapped.length).put(wrapped).put(iv).put(body).array();
        }
        private String open(byte[] b) throws GeneralSecurityException {
            ByteBuffer in = ByteBuffer.wrap(b); byte[] mark = new byte[4]; in.get(mark); if (!Arrays.equals(mark, MARK)) throw new GeneralSecurityException("formato");
            int n = in.getShort(); if (n <= 0 || n > 1024) throw new GeneralSecurityException("formato"); byte[] w = new byte[n], iv = new byte[12]; in.get(w); in.get(iv);
            byte[] k = key != null && Arrays.equals(w, wrapped) ? key : lock.unwrap(w);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, iv));
            String t = new String(c.doFinal(b, in.position(), in.remaining()), StandardCharsets.UTF_8); key = k; wrapped = w; return t;
        }
    }
    /** Same protection as the keys of {@link Vault}, with a key of its own. */
    private static final class Keystore implements Wrapper {
        private static final String ALIAS = "onira-fin-v1";
        private static SecretKey key() throws GeneralSecurityException {
            try {
                KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null); if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
                KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
                g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
                return g.generateKey();
            } catch (IOException e) { throw new GeneralSecurityException(e); }
        }
        public byte[] wrap(byte[] k) throws GeneralSecurityException { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key()); byte[] body = c.doFinal(k); return ByteBuffer.allocate(12 + body.length).put(c.getIV()).put(body).array(); }
        public byte[] unwrap(byte[] w) throws GeneralSecurityException { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, w, 0, 12)); return c.doFinal(w, 12, w.length - 12); }
    }

    /* ---------- what the core asks of the tablet ---------- */
    private static final class Phone implements Fin.Port {
        private final Context app; Phone(Context c) { app = c; }
        public LocalDateTime now() { return LocalDateTime.now(); }
        public String remind(String title, String detail, LocalDate day, LocalTime at) { return FinLink.remind(app, title, detail, day, at == null ? LocalTime.of(9, 0) : at); }
        public void forget(String id) { FinLink.forget(app, id); }
        public List<Object> orders(LocalDate from, LocalDate to) { return FinLink.orders(app, from, to); }
        public List<Object> empresas() {
            List<Object> out = new ArrayList<>();
            BusinessLink open = BusinessLink.aberto(); if (open == null) return out;
            try { com.aiuniverse.nexus.core.business.Business z = open.z; synchronized (z) { for (Company c : z.books.all()) { Map<String,Object> m = new LinkedHashMap<>(); m.put("id", c.id); m.put("nome", c.name()); m.put("apelidos", c.nicknames()); m.put("canais", c.canais()); out.add(m); } } } catch (RuntimeException e) { ErrLog.add("finanças", "não li as empresas"); }
            return out;
        }
        public String canal(String empresa, String canal) { com.aiuniverse.nexus.core.business.Business z = BusinessLink.get(app).z; synchronized (z) { Company c = z.books.get(empresa); if (c == null) return "Não achei essa empresa."; String no = c.canal(canal, LocalDate.now()); if (no.isEmpty()) z.books.save(c); return no; } }
    }
    /** Read only, from what Business already keeps of Nuvemshop and Bling. An order of the site also enters Bling, so one source answers for each company. */
    private static List<Object> orders(Context app, LocalDate from, LocalDate to) {
        List<Object> out = new ArrayList<>();
        try {
            com.aiuniverse.nexus.core.business.Business z = BusinessLink.get(app).z; String a = from.toString(), b = to.toString();
            synchronized (z) {
                for (Company c : z.books.all()) {
                    List<Object> best = new ArrayList<>();
                    for (String source : new String[]{Sync.STORE, Sync.BLING}) {
                        List<Object> l = new ArrayList<>(); String short_ = source.equals(Sync.BLING) ? "bling" : "nuvemshop";
                        for (Map.Entry<String,Object> e : Json.map(c.part("pedidos").get(source)).entrySet()) {
                            Map<String,Object> r = Json.map(e.getValue()); String d = Json.str(r.get("d")); if (!"V".equals(r.get("s")) || d.compareTo(a) < 0 || d.compareTo(b) > 0 || !(r.get("t") instanceof Number)) continue;
                            Map<String,Object> o = new LinkedHashMap<>(); o.put("fonte", short_); o.put("pedido", e.getKey()); o.put("data", d); o.put("total", Math.round(((Number) r.get("t")).doubleValue() * 100)); o.put("empresa", c.id); l.add(o);
                        }
                        if (l.size() > best.size()) best = l;
                    }
                    out.addAll(best);
                }
            }
        } catch (RuntimeException e) { ErrLog.add("finanças", "não li os pedidos das empresas"); }
        return out;
    }

    /* ---------- reminders: an event in the agenda and an alarm of our own, both with name and value ---------- */
    private static List<Object> reminders(Context c) { String t = box(c).read(REMINDERS); Object o = t == null ? null : Json.parse(t); return o instanceof List ? Json.list(o) : new ArrayList<>(); }
    static synchronized String remind(Context c, String title, String detail, LocalDate day, LocalTime at) {
        try {
            long when = day.atTime(at).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), now = System.currentTimeMillis();
            long event = event(c, title, detail, when);
            boolean alarm = day.compareTo(LocalDate.now()) >= 0 && c.getSystemService(NotificationManager.class).areNotificationsEnabled();
            if (event <= 0 && !alarm) return "";
            String id = "f" + UUID.randomUUID().toString().substring(0, 12);
            Map<String,Object> r = new LinkedHashMap<>(); r.put("id", id); r.put("quando", when); r.put("titulo", title); r.put("texto", detail); r.put("evento", event); r.put("avisado", !alarm);
            List<Object> l = reminders(c);
            // Old ones that already rang leave the list; their event stays in the agenda.
            l.removeIf(x -> Boolean.TRUE.equals(Json.map(x).get("avisado")) && Json.num(Json.map(x).get("quando")) < now - 90L * 86_400_000L);
            l.add(r); box(c).write(REMINDERS, Json.write(l));
            if (alarm) arm(c, id, Math.max(when, now + 60_000L));
            return id;
        } catch (RuntimeException e) { ErrLog.add("finanças", "não consegui criar o lembrete"); return ""; }
    }
    static synchronized void forget(Context c, String id) {
        if (id == null || id.isEmpty()) return; List<Object> l = reminders(c);
        for (Object x : l) { Map<String,Object> r = Json.map(x); if (!id.equals(r.get("id"))) continue; long ev = Json.num(r.get("evento"));
            if (ev > 0) try { c.getContentResolver().delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, ev), null, null); } catch (RuntimeException e) { ErrLog.add("finanças", "não apaguei o compromisso da agenda"); } }
        c.getSystemService(AlarmManager.class).cancel(alarm(c, id)); NotificationManager nm = c.getSystemService(NotificationManager.class); nm.cancel(id, 1); nm.cancel(id, 2);
        if (l.removeIf(x -> id.equals(Json.map(x).get("id")))) box(c).write(REMINDERS, Json.write(l));
        changedAgenda();
    }
    private static boolean agenda(Context c) { return c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED && c.checkSelfPermission(android.Manifest.permission.WRITE_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    private static void changedAgenda() { BiConsumer<String,Object> s = screen; if (s != null) s.accept("calendar_changed", ""); }
    /** Its id, or 0. No reminder of the calendar application: its notification would show the value on the lock screen. */
    private static long event(Context c, String title, String detail, long begin) {
        if (!agenda(c)) return 0;
        try {
            long calendar = -1; int best = -1;
            try (Cursor q = c.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI, new String[]{CalendarContract.Calendars._ID, CalendarContract.Calendars.IS_PRIMARY},
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL + ">=" + CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR + " AND " + CalendarContract.Calendars.VISIBLE + "=1", null, null)) {
                while (q != null && q.moveToNext()) if (q.getInt(1) > best) { best = q.getInt(1); calendar = q.getLong(0); }
            }
            if (calendar < 0) return 0;
            ContentValues v = new ContentValues(); v.put(CalendarContract.Events.CALENDAR_ID, calendar); v.put(CalendarContract.Events.TITLE, title); v.put(CalendarContract.Events.DESCRIPTION, detail);
            v.put(CalendarContract.Events.DTSTART, begin); v.put(CalendarContract.Events.DTEND, begin + 1_800_000L); v.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
            Uri made = c.getContentResolver().insert(CalendarContract.Events.CONTENT_URI, v); if (made == null) return 0; changedAgenda(); return ContentUris.parseId(made);
        } catch (RuntimeException e) { ErrLog.add("finanças", "a agenda recusou o compromisso"); return 0; }
    }
    private static PendingIntent alarm(Context c, String id) { return PendingIntent.getBroadcast(c, id.hashCode(), new Intent(c, Alarm.class).setAction("nexus.fin." + id).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
    /** Same kind of alarm as the scheduled actions: it rings even with the tablet idle, possibly some minutes late. */
    private static void arm(Context c, String id, long when) { c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, alarm(c, id)); }
    /** After a restart or an update the alarms are set again; one whose time passed meanwhile rings now. {@code id} is the one that just rang. */
    static synchronized void look(Context c, String id) {
        List<Object> l = reminders(c); long now = System.currentTimeMillis(); boolean rang = false;
        for (Object x : l) { Map<String,Object> r = Json.map(x); if (Boolean.TRUE.equals(r.get("avisado"))) continue; String k = Json.str(r.get("id")); long when = Json.num(r.get("quando"));
            if (k.equals(id) || when <= now) { notice(c, k, Json.str(r.get("titulo")), Json.str(r.get("texto"))); r.put("avisado", true); rang = true; } else arm(c, k, when); }
        if (rang) box(c).write(REMINDERS, Json.write(l));
    }
    /** Two notices: one without name or value, that may show on the locked screen and rings; the full one, which Android never shows there. */
    private static void notice(Context c, String id, String title, String text) {
        NotificationManager nm = c.getSystemService(NotificationManager.class); if (!nm.areNotificationsEnabled()) return;
        nm.createNotificationChannel(new NotificationChannel("financas", "Lembretes de Finanças", NotificationManager.IMPORTANCE_HIGH));
        NotificationChannel quiet = new NotificationChannel("financas_valores", "Lembretes de Finanças com valores", NotificationManager.IMPORTANCE_LOW); quiet.setLockscreenVisibility(Notification.VISIBILITY_SECRET); nm.createNotificationChannel(quiet);
        PendingIntent open = PendingIntent.getActivity(c, EXPORT, new Intent(c, MainActivity.class).putExtra("fin", "1"), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(id, 1, new Notification.Builder(c, "financas").setSmallIcon(R.drawable.ic_nexus).setContentTitle("Lembrete de Finanças").setContentText("Toque para ver.").setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open).setAutoCancel(true).build());
        nm.notify(id, 2, new Notification.Builder(c, "financas_valores").setSmallIcon(R.drawable.ic_nexus).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(open).setAutoCancel(true).build());
    }
    /** A touch on a reminder opens Finanças. */
    static boolean wanted(Intent i) { if (i == null || i.getStringExtra("fin") == null) return false; i.removeExtra("fin"); return true; }
    public static final class Alarm extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Context app = c.getApplicationContext(); String id = i.getStringExtra("id"); PendingResult hold = goAsync();
            new Thread(() -> { try { look(app, id == null ? "" : id); } catch (RuntimeException e) { ErrLog.add("finanças", "um lembrete não pôde ser avisado"); } finally { hold.finish(); } }).start();
        }
    }

    /* ---------- Pix: only the apps the person marked, only the text of the notice ---------- */
    private static final java.util.regex.Pattern TRANSFER = java.util.regex.Pattern.compile("(?i)pix|transfer(?:[eê]ncia|iu)");
    /** Called for every notification. Anything from another app is dropped here, unread and unkept. */
    static void pix(Context c, StatusBarNotification s) {
        try {
            SharedPreferences p = prefs(c); if (!p.getBoolean("pix", false) || !p.getStringSet("bancos", java.util.Collections.emptySet()).contains(s.getPackageName())) return;
            Notification n = s.getNotification(); if ((n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_GROUP_SUMMARY)) != 0) return;
            CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE), x = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT); if (x == null) x = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            String title = t == null ? "" : t.toString(), text = x == null ? "" : x.toString(), all = title + " " + text;
            if (!TRANSFER.matcher(all).find() || AgentLogic.secretText(all) || all.length() > 1500) return;
            String pkg = s.getPackageName(); long at = s.getPostTime(); Context app = c.getApplicationContext();
            NOTICES.execute(() -> {
                FinLink f = get(app); if (f.fin == null) return;
                // The same notice posted again (the bank updated it) is one Pix.
                synchronized (f.heard) { if (!f.heard.add(s.getKey() + "\n" + all)) return; if (f.heard.size() > 200) f.heard.clear(); }
                try { synchronized (f.fin) { Map<String,Object> l = f.fin.notice(f.label(pkg), title, text, at, prefs(app).getBoolean("pix_auto", false)); if (l != null) tell(op("pix_novo").put("linha", new JSONObject(Json.write(l)))); } } catch (Exception e) { ErrLog.add("finanças", "não consegui guardar um Pix"); }
            });
        } catch (RuntimeException e) { ErrLog.add("finanças", "não consegui olhar uma notificação"); }
    }
    /** The same notice, for "leia meus avisos": only while turned on, only the marked banks, only a finished Pix. */
    static String pixSaid(Context c, StatusBarNotification s) {
        SharedPreferences p = prefs(c); if (!p.getBoolean("pix", false) || !p.getStringSet("bancos", java.util.Collections.emptySet()).contains(s.getPackageName())) return null;
        android.os.Bundle x = s.getNotification().extras; CharSequence t = x.getCharSequence(Notification.EXTRA_TITLE), b = x.getCharSequence(Notification.EXTRA_BIG_TEXT); if (b == null) b = x.getCharSequence(Notification.EXTRA_TEXT);
        String title = t == null ? "" : t.toString(), text = b == null ? "" : b.toString(); if (AgentLogic.secretText(title + " " + text)) return null; String r = com.aiuniverse.nexus.core.fin.Fin.said(get(c).label(s.getPackageName()), title, text);
        return r == null ? null : r + ", às " + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(new java.util.Date(s.getPostTime()));
    }
    /** Turned on, with at least one bank and with Android's own permission. */
    static boolean pixReady(Context c) { SharedPreferences p = prefs(c); return p.getBoolean("pix", false) && p.getBoolean("pix_auto", false) && !p.getStringSet("bancos", java.util.Collections.emptySet()).isEmpty() && Avisos.allowed(c); }
    /** One window for the whole permission: which banks, and what is going to happen with their notices. */
    void askPix(Activity a, Runnable after) {
        work.execute(() -> { try {
            JSONArray apps = pixState().getJSONArray("apps"); int n = apps.length(); String[] ids = new String[n], names = new String[n]; boolean[] on = new boolean[n]; for (int i = 0; i < n; i++) { ids[i] = apps.getJSONObject(i).getString("id"); names[i] = apps.getJSONObject(i).getString("nome"); on[i] = apps.getJSONObject(i).getBoolean("marcado"); }
            a.runOnUiThread(() -> {
                if (n == 0) { new android.app.AlertDialog.Builder(a).setTitle("Pix dos bancos").setMessage("Não achei aplicativo de banco neste tablet. O aviso do Pix chega no aparelho em que o aplicativo do banco está instalado.").setPositiveButton("Entendi", null).show(); return; }
                new android.app.AlertDialog.Builder(a).setTitle("De quais bancos leio o Pix?").setMultiChoiceItems(names, on, (d, i, v) -> on[i] = v).setNegativeButton("Cancelar", null).setPositiveButton("Liberar e lançar sozinha", (d, w) -> {
                    Set<String> set = new HashSet<>(); for (int i = 0; i < n; i++) if (on[i] && Protegido.is(app, ids[i])) set.add(ids[i]);
                    prefs(app).edit().putStringSet("bancos", set).putBoolean("pix", !set.isEmpty()).putBoolean("pix_auto", !set.isEmpty()).apply(); if (after != null) after.run(); work.execute(() -> { try { tell(pixState()); } catch (Exception ignored) {} });
                    if (!set.isEmpty() && !Avisos.allowed(app)) new android.app.AlertDialog.Builder(a).setTitle("Falta um passo").setMessage("Na tela que vai abrir, ligue “OFOM · notificações”. Do banco eu leio só o aviso de Pix concluído: valor, nome, data e hora. Código e senha nunca, e não abro o aplicativo do banco.").setPositiveButton("Abrir", (x, y) -> { try { a.startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); } catch (RuntimeException ignored) {} }).show();
                }).show();
            });
        } catch (Exception e) { ErrLog.add("finanças", "janela do Pix: " + e.getClass().getSimpleName()); } });
    }
    private String label(String pkg) { android.content.pm.PackageManager m = app.getPackageManager(); try { return m.getApplicationLabel(m.getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { return pkg; } }
    private static final java.util.regex.Pattern PASSWORDS = java.util.regex.Pattern.compile("(?i)senha|password|passwd|authenticator|autenticador|pass\\b|keeper|bitwarden|1password|dashlane|keepass|authy|enpass|roboform");
    /** Banks and money apps installed, for the person to mark one by one. Password apps never appear. */
    private JSONObject pixState() throws Exception {
        SharedPreferences p = prefs(app); Set<String> on = p.getStringSet("bancos", java.util.Collections.emptySet()); Map<String,String> found = new LinkedHashMap<>();
        for (ResolveInfo r : app.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String pkg = r.activityInfo.packageName; if (pkg.equals(app.getPackageName()) || !Protegido.is(app, pkg)) continue; String name = label(pkg); if (PASSWORDS.matcher(pkg + " " + name).find()) continue; found.put(pkg, name);
        }
        List<Map.Entry<String,String>> l = new ArrayList<>(found.entrySet()); l.sort(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER));
        JSONArray apps = new JSONArray(); for (Map.Entry<String,String> e : l) apps.put(new JSONObject().put("id", e.getKey()).put("nome", e.getValue()).put("marcado", on.contains(e.getKey())));
        return op("pix").put("ligado", p.getBoolean("pix", false)).put("sozinho", p.getBoolean("pix_auto", false)).put("acesso", Avisos.allowed(app)).put("apps", apps);
    }
    private JSONObject state() throws Exception { return op("estado").put("agenda", agenda(app)).put("notificar", app.getSystemService(NotificationManager.class).areNotificationsEnabled()); }

    /* ---------- the screen ---------- */
    private static JSONObject op(String name) { try { return new JSONObject().put("op", name); } catch (org.json.JSONException e) { throw new IllegalStateException(e); } }
    private static void tell(JSONObject o) { BiConsumer<String,Object> s = screen; if (s != null) s.accept("fin", o); }
    private static JSONObject done(String name, String problem) throws Exception { return op(name).put("erro", problem == null ? "" : problem); }
    private static Map<String,Object> map(JSONObject o) { Map<String,Object> m = o == null ? null : Json.object(o.toString()); return m == null ? new LinkedHashMap<>() : m; }
    private static JSONObject json(Map<String,Object> m) throws Exception { return new JSONObject(Json.write(m)); }

    void ui(Activity a, JSONObject m) { work.execute(() -> handle(a, m)); }
    /** The screen speaks the protocol of {@link Fin#handle}; only what needs Android is done here. */
    private void handle(Activity a, JSONObject m) {
        String what = m.optString("op");
        try {
            if (fin == null) { String why = "Não consegui abrir os dados de Finanças. Nada foi apagado."; JSONObject o = what.equals("pick") ? op("previa").put("erro", why) : done(what, why); if (m.has("n")) o.put("n", m.optInt("n")); tell(o); return; }
            if (BusinessLink.aberto() == null) BusinessLink.get(app);
            synchronized (fin) {
                if (FontesLink.ui(a, what, m.optString("qual"), FinLink::tell)) return;
                switch (what) {
                    case "pick": a.runOnUiThread(() -> pick(a)); break;
                    case "export": { export = fin.csv(map(m.optJSONObject("filtro"))); String name = m.optString("nome").matches("[A-Za-z0-9-]{1,40}") ? m.optString("nome") : "financas"; a.runOnUiThread(() -> save(a, name + ".csv")); break; }
                    case "pix": tell(pixState()); break;
                    case "pix_set": prefs(app).edit().putBoolean("pix", m.optBoolean("on")).apply(); tell(pixState()); break;
                    case "pix_auto": prefs(app).edit().putBoolean("pix_auto", m.optBoolean("on")).apply(); tell(pixState()); break;
                    case "pix_app": { Set<String> on = new HashSet<>(prefs(app).getStringSet("bancos", java.util.Collections.emptySet())); String pkg = m.optString("app"); if (m.optBoolean("on") && Protegido.is(app, pkg)) on.add(pkg); else on.remove(pkg); prefs(app).edit().putStringSet("bancos", on).apply(); tell(pixState()); break; }
                    default: {
                        if (what.equals("view")) tell(state());
                        // The file of a statement only comes from the chooser, never as text from the page.
                        if (what.equals("preview")) break;
                        JSONObject out = json(fin.handle(map(m))); if (m.has("n")) out.put("n", m.optInt("n")); tell(out);
                    }
                }
            }
        } catch (Exception e) {
            // The message of an unexpected fault may carry data, so only the kind is logged.
            ErrLog.add("finanças", what + ": " + e.getClass().getSimpleName());
            try { JSONObject o = done(what, e instanceof IllegalStateException && e.getMessage() != null ? e.getMessage() : "Não consegui fazer isso. Tente de novo."); if (m.has("n")) o.put("n", m.optInt("n")); tell(o); } catch (Exception ignored) {}
        }
    }

    /* ---------- the chosen statement ---------- */
    private void pick(Activity a) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*");
        try { a.startActivityForResult(i, PICK); } catch (android.content.ActivityNotFoundException e) { problem("", "Este tablet não tem um seletor de arquivos."); }
    }
    /** Answers of Android to the two windows opened here. */
    void result(Activity a, int request, Uri u) {
        if (request == EXPORT) { String text = export; export = null; if (u == null || text == null) return;
            work.execute(() -> { try (OutputStream o = app.getContentResolver().openOutputStream(u, "wt")) { if (o == null) throw new IOException(); o.write(text.getBytes(StandardCharsets.UTF_8)); tell(done("exportado", "")); } catch (Exception e) { try { tell(done("exportado", "Não consegui salvar a planilha. Escolha outra pasta.")); } catch (Exception ignored) {} } });
            return; }
        if (request != PICK || u == null) return;
        tell(op("lendo"));
        work.execute(() -> {
            String name = "arquivo";
            try {
                try (Cursor q = app.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (q != null && q.moveToFirst() && q.getString(0) != null) name = q.getString(0); }
                byte[] b; try (InputStream in = app.getContentResolver().openInputStream(u)) { if (in == null) throw new IOException(); b = BridgeClient.readLimited(in, PdfText.MAX_BYTES); }
                if (b.length > 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') pdf(a, name, b, "");
                else preview(name, text(b));
            } catch (IOException e) { problem(name, "Não consegui abrir o arquivo. Ele passa de 20 MB ou não está mais disponível."); }
            catch (IllegalArgumentException e) { problem(name, e.getMessage()); }
            catch (Exception e) { ErrLog.add("finanças", "arquivo: " + e.getClass().getSimpleName()); problem(name, "Não consegui ler o arquivo. Baixe o extrato em OFX ou CSV."); }
        });
    }
    /* ---- what the person attached in the talk; called on the thread of the request ---- */
    /** How many movements a text has, as the reader of statements sees it. */
    int moves(String name, String text) { if (fin == null) return 0; synchronized (fin) { return Json.list(fin.preview(name, text).get("linhas")).size(); } }
    String twin(String type, long value, LocalDate day) { if (fin == null) return ""; synchronized (fin) { return fin.twin(type, value, day == null ? LocalDate.now() : day); } }
    /** A bill to pay, or something already paid or received. @return the problem, or empty */
    String enter(com.aiuniverse.nexus.core.Anexo.Facts f) {
        if (fin == null) return "não abri os dados de Finanças."; boolean bill = f.kind == com.aiuniverse.nexus.core.Anexo.Kind.BOLETO, in = f.type.equals("entrada"); String day = (f.day == null ? LocalDate.now() : f.day).toString(); Map<String,Object> m = new LinkedHashMap<>();
        m.put("tipo", f.type); m.put("data", bill ? LocalDate.now().toString() : day); m.put("valor", f.value); m.put("descricao", f.who.isEmpty() ? f.kind.label : (bill ? "Conta: " : "") + f.who); m.put("obs", "Lido de um anexo.");
        if (bill) { Map<String,Object> p = new LinkedHashMap<>(); p.put("valor", f.value); p.put("vence", day); List<Object> l = new ArrayList<>(); l.add(p); m.put("parcelas", l); }
        synchronized (fin) { m.put("categoria", fin.guess(f.who, in)); return fin.save(m); }
    }
    private static long[] sums(List<Object> rows, boolean fresh) { long[] s = new long[3]; for (Object o : rows) { Map<String,Object> r = Json.map(o); if (fresh && Boolean.TRUE.equals(r.get("ja_importada"))) continue; s["entrada".equals(r.get("tipo")) ? 0 : 1] += Json.num(r.get("valor")); s[2]++; } return s; }
    private static String head(Map<String,Object> p) { String bank = Json.str(p.get("banco")); Map<String,Object> d = Json.map(p.get("periodo")); String a = Json.str(d.get("de")), b = Json.str(d.get("ate")); return "Extrato" + (bank.isEmpty() ? "" : " do " + bank) + (a.isEmpty() || b.isEmpty() ? "" : ", de " + com.aiuniverse.nexus.core.Anexo.br(LocalDate.parse(a)) + " a " + com.aiuniverse.nexus.core.Anexo.br(LocalDate.parse(b))); }
    /** Shows the statement in Finanças and, when every line was read without doubt, offers to enter the new ones with a single yes. */
    String statement(String name, String text, AgentEngine e) throws Exception {
        if (fin == null) return "Não consegui abrir os dados de Finanças. Nada foi apagado."; Map<String,Object> p; synchronized (fin) { p = fin.preview(name, text); }
        List<Object> rows = Json.list(p.get("linhas")), pick = new ArrayList<>(); if (rows.isEmpty()) return "É um extrato, mas não consegui separar os lançamentos. Baixe em OFX ou CSV no aplicativo do banco."; int had = 0, doubt = 0;
        for (Object o : rows) { Map<String,Object> r = Json.map(o); if (Boolean.TRUE.equals(r.get("ja_importada"))) had++; else if (r.get("possivel_repetida") != null || !Json.str(r.get("certeza")).matches("certa|provável")) doubt++; else pick.add(r.get("i")); }
        tell(op("previa").put("nome", name).put("abrir", true).put("data", json(p)));
        long[] s = sums(rows, true); String all = head(p) + ": " + rows.size() + " lançamentos"; if (s[2] == 0) return all + ". Todos já estavam em Finanças; não lancei nada de novo.";
        String sum = all + ". Entraram " + com.aiuniverse.nexus.core.Anexo.money(s[0]) + " e saíram " + com.aiuniverse.nexus.core.Anexo.money(s[1]) + (had > 0 ? "; " + had + " já estavam lá" : "") + ".", see = " Abri em Finanças para você conferir";
        if (pick.isEmpty() || !Json.list(p.get("problemas")).isEmpty()) return sum + see + "; nada foi lançado ainda.";
        if (!e.confirm(sum + " Lançar " + (pick.size() == 1 ? "o lançamento novo" : "os " + pick.size() + " lançamentos novos") + " em Finanças?")) return sum + see + "; nada foi lançado.";
        Map<String,Object> r; synchronized (fin) { r = fin.commit(Json.str(p.get("id")), pick); } String no = Json.str(r.get("erro")); if (!no.isEmpty()) return no; tell(json(r).put("op", "commit").put("erro", ""));
        long rep = Json.num(r.get("repetidas")); return "Pronto: lancei " + Json.num(r.get("gravadas")) + ". Entraram " + com.aiuniverse.nexus.core.Anexo.money(s[0]) + " e saíram " + com.aiuniverse.nexus.core.Anexo.money(s[1]) + "." + (doubt > 0 ? " Deixei " + doubt + " de fora por parecerem repetidos ou duvidosos; confira em Importar." : "") + (rep > 0 ? " Há " + rep + " em Conferir que parecem repetidos." : "");
    }
    private static final Set<String> COMMON = new HashSet<>(Arrays.asList("quanto", "quantos", "quantas", "gastei", "gasto", "gastos", "neste", "nesse", "desse", "deste", "extrato", "esse", "este", "esta", "essa", "qual", "quais", "foram", "valor", "total", "recebi", "entrou", "saiu", "mais", "maior", "maiores", "para", "pelo", "pela", "conta", "banco", "resuma", "resumo", "tudo", "lancamentos", "gente", "meses", "mostre", "explique", "analise", "sobre", "fale", "tenho", "teve", "houve", "isso", "aqui", "onde", "como", "pode", "favor"));
    /** Questions about a statement are answered here, by sums: its content never goes to an AI. */
    String about(String name, String text, String asked) {
        if (fin == null) return "Não consegui abrir os dados de Finanças."; Map<String,Object> p; synchronized (fin) { p = fin.preview(name, text); } List<Object> rows = Json.list(p.get("linhas")); long[] s = sums(rows, false);
        for (String w : com.aiuniverse.nexus.core.Text.key(asked).split(" ")) { if (w.length() < 4 || COMMON.contains(w)) continue; long in = 0, out = 0; int n = 0; for (Object o : rows) { Map<String,Object> r = Json.map(o); if (!(" " + com.aiuniverse.nexus.core.Text.key(Json.str(r.get("descricao")) + " " + Json.str(r.get("categoria")))).contains(" " + w)) continue; n++; if ("entrada".equals(r.get("tipo"))) in += Json.num(r.get("valor")); else out += Json.num(r.get("valor")); }
            if (n > 0) return "Com \"" + w + "\" há " + n + (n == 1 ? " lançamento" : " lançamentos") + (out > 0 ? ", saíram " + com.aiuniverse.nexus.core.Anexo.money(out) : "") + (in > 0 ? ", entraram " + com.aiuniverse.nexus.core.Anexo.money(in) : "") + "."; }
        Map<String,Long> cat = new LinkedHashMap<>(); Map<String,Object> top = null; for (Object o : rows) { Map<String,Object> r = Json.map(o); if ("entrada".equals(r.get("tipo"))) continue; cat.merge(Json.str(r.get("categoria")), Json.num(r.get("valor")), Long::sum); if (top == null || Json.num(r.get("valor")) > Json.num(top.get("valor"))) top = r; }
        List<Map.Entry<String,Long>> l = new ArrayList<>(cat.entrySet()); l.sort((a, b) -> Long.compare(b.getValue(), a.getValue())); StringBuilder b = new StringBuilder(head(p)).append(": ").append(rows.size()).append(" lançamentos. Entraram ").append(com.aiuniverse.nexus.core.Anexo.money(s[0])).append(" e saíram ").append(com.aiuniverse.nexus.core.Anexo.money(s[1])).append('.');
        if (top != null) b.append(" Maior saída: ").append(Json.str(top.get("descricao"))).append(", ").append(com.aiuniverse.nexus.core.Anexo.money(Json.num(top.get("valor")))).append('.'); for (int i = 0; i < Math.min(3, l.size()); i++) b.append(i == 0 ? " Onde mais saiu: " : ", ").append(l.get(i).getKey()).append(' ').append(com.aiuniverse.nexus.core.Anexo.money(l.get(i).getValue())); if (!l.isEmpty()) b.append('.'); return b.append(" Para lançar, diga: lança esse extrato em Finanças.").toString();
    }
    private void problem(String name, String why) { try { tell(op("previa").put("nome", name).put("erro", why)); } catch (Exception ignored) {} }
    private void preview(String name, String text) throws Exception { JSONObject o; synchronized (fin) { o = json(fin.preview(name, text)); } tell(op("previa").put("nome", name).put("data", o)); }
    private void pdf(Activity a, String name, byte[] b, String password) throws Exception {
        PdfText.Result r = PdfText.read(app, b, password);
        if (r.ok()) preview(name, r.text);
        else if (r.password) a.runOnUiThread(() -> askPassword(a, name, b, r.problem));
        else problem(name, r.problem);
    }
    /** Android's own field: the password never reaches the page, a file or a log. */
    private void askPassword(Activity a, String name, byte[] b, String why) {
        if (a.isFinishing() || a.isDestroyed()) return;
        EditText e = new EditText(a); e.setHint("Senha do PDF"); e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); e.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); int pad = (int) (20 * a.getResources().getDisplayMetrics().density); l.setPadding(pad, 0, pad, 0); l.addView(e);
        new AlertDialog.Builder(a).setTitle(why).setMessage("A senha é usada só para abrir este arquivo e não é guardada.").setView(l)
            .setNegativeButton("Cancelar", (d, w) -> problem(name, "Sem a senha não consigo ler o PDF.")).setOnCancelListener(d -> problem(name, "Sem a senha não consigo ler o PDF."))
            .setPositiveButton("Abrir", (d, w) -> { String p = e.getText().toString(); e.setText(""); tell(op("lendo")); work.execute(() -> { try { pdf(a, name, b, p); } catch (Exception x) { problem(name, "Não consegui ler o PDF."); } }); }).show();
    }
    /** OFX and CSV as they are (Brazilian systems still write the old Windows encoding); .xlsx read the way Business reads it, turned into CSV. */
    static String text(byte[] b) throws Exception {
        if (b.length == 0) throw new IllegalArgumentException("O arquivo está vazio.");
        if (b.length > 8 && (b[0] & 0xff) == 0xD0 && (b[1] & 0xff) == 0xCF) throw new IllegalArgumentException("Esse é o formato antigo do Excel (.xls). Abra e salve como .xlsx ou .csv.");
        if (b.length > Sheet.LIMIT) throw new IllegalArgumentException("O arquivo passa de 15 MB. Exporte um período menor.");
        if (b[0] == 'P' && b[1] == 'K') return sheet(b);
        String t; try { t = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString(); } catch (CharacterCodingException e) { t = new String(b, Charset.forName("windows-1252")); }
        if (t.indexOf('\0') >= 0) throw new IllegalArgumentException("Não reconheci esse arquivo. Use PDF, OFX, CSV ou XLSX.");
        return t.startsWith("\uFEFF") ? t.substring(1) : t;
    }
    private static String sheet(byte[] b) throws Exception {
        java.lang.reflect.Method m = Sheet.class.getDeclaredMethod("xlsx", byte[].class); m.setAccessible(true); List<?> rows;
        try { rows = (List<?>) m.invoke(null, (Object) b); } catch (java.lang.reflect.InvocationTargetException e) { throw new IllegalArgumentException("Não consegui ler essa planilha. Salve como .csv e tente de novo."); }
        StringBuilder s = new StringBuilder(); Set<Integer> dates = new HashSet<>();
        for (Object r : rows) {
            String[] c = (String[]) r; boolean header = dates.isEmpty();
            for (int i = 0; i < c.length; i++) {
                String v = plain(c[i] == null ? "" : c[i]);
                if (header && v.toLowerCase(java.util.Locale.ROOT).matches("(data|date|dt\\.?)( .*)?")) dates.add(i);
                else if (dates.contains(i)) v = day(v);
                if (i > 0) s.append(';'); s.append(quoted(v));
            }
            s.append('\n');
        }
        return s.toString();
    }

    /* ---------- the sheet that leaves, only where the person chooses ---------- */
    /** Excel keeps a date as the number of days since 1899; only in the columns the sheet calls a date. */
    private static String day(String v) {
        if (!v.matches("[2-7]\\d{4}(\\.\\d+)?")) return v; LocalDate d = LocalDate.of(1899, 12, 30).plusDays((long) Double.parseDouble(v));
        return String.format(java.util.Locale.ROOT, "%02d/%02d/%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }
    /** Some programs write accented letters as "&#231;". */
    private static String plain(String v) {
        if (!v.contains("&#")) return v; java.util.regex.Matcher m = java.util.regex.Pattern.compile("&#(x?)([0-9A-Fa-f]{1,6});").matcher(v); StringBuffer b = new StringBuffer();
        while (m.find()) { String c = m.group(); try { int n = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16); if (n >= 32 && Character.isValidCodePoint(n)) c = new String(Character.toChars(n)); } catch (NumberFormatException e) { /* stays as written */ } m.appendReplacement(b, java.util.regex.Matcher.quoteReplacement(c)); }
        m.appendTail(b); return b.toString();
    }
    private static String quoted(String v) { return v.indexOf(';') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 ? "\"" + v.replace("\"", "\"\"") + "\"" : v; }
    private void save(Activity a, String name) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE, name);
        try { a.startActivityForResult(i, EXPORT); } catch (android.content.ActivityNotFoundException e) { export = null; try { tell(done("exportado", "Este tablet não tem onde salvar arquivos.")); } catch (Exception ignored) {} }
    }
}
