package com.aiuniverse.nexus;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import com.aiuniverse.nexus.core.Guia;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The tablet side of {@link Guia}: opens Settings screens, reads what an ordinary app may read, and lends the screen control for one switch.
 *  No secure-settings permission, adb or root. */
final class GuiaLink implements Guia.Port {
    private static final Pattern LINE = Pattern.compile("^(\\d+) \\[([^\\]]+)\\] (.*)$");
    private final Context app;
    GuiaLink(Context c) { app = c.getApplicationContext(); }

    @Override public String read(String scope, String key) {
        ContentResolver r = app.getContentResolver();
        try { return scope.equals("G") ? Settings.Global.getString(r, key) : scope.equals("S") ? Settings.Secure.getString(r, key) : Settings.System.getString(r, key); }
        catch (RuntimeException e) { return null; } // newer Android refuses some keys to ordinary apps
    }
    @Override public boolean canTouch() { return ScreenService.get() != null; }
    @Override public boolean open(String action) {
        ScreenService s = ScreenService.get();
        try { (s != null ? s : app).startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); return true; }
        catch (RuntimeException e) { ErrLog.add("abrir configuração " + action, e); return false; }
    }
    @Override public String front() { ScreenService s = ScreenService.get(); if (s == null) return ""; String p = s.currentPackage();
        // Android's own "viewing full screen" tip may lie over the Settings that just opened.
        if (p.equals("android")) try { AgentTools.clear(s, s.read()); p = s.currentPackage(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return p; }
    /** Only the system's own screens are ever read here, so a row name in another app is never touched. */
    @Override public List<Guia.Row> rows() {
        List<Guia.Row> out = new ArrayList<>(); ScreenService s = ScreenService.get(); if (s == null) return out;
        String p = s.currentPackage(); if (!p.contains("settings") && !p.equals("com.android.systemui")) return out;
        for (String l : s.read().split("\n")) { Matcher m = LINE.matcher(l); if (m.matches()) out.add(new Guia.Row(Integer.parseInt(m.group(1)), m.group(2), m.group(3))); }
        return out;
    }
    @Override public int switchOf(int id) { ScreenService s = ScreenService.get(); return s == null ? 0 : s.switchOf(id); }
    @Override public boolean tap(int id) { ScreenService s = ScreenService.get(); return s != null && s.tap(id, false); }
    @Override public boolean scroll() { ScreenService s = ScreenService.get(); return s != null && s.scroll(true); }
    @Override public void back() { ScreenService s = ScreenService.get(); if (s != null) s.key("voltar"); }
    @Override public void pause(long ms) throws InterruptedException { Thread.sleep(ms); }
}
