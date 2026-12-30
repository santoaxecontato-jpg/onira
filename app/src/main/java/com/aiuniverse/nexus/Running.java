package com.aiuniverse.nexus;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Process;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Apps used in the last hours, for the stars around the planet. Needs the "usage access" the person grants in Android settings. */
final class Running {
    private Running() {}
    static boolean allowed(Context c) {
        AppOpsManager ops = c.getSystemService(AppOpsManager.class);
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }
    static JSONObject list(Context c) {
        JSONObject out = new JSONObject();
        try {
            out.put("granted", allowed(c)); JSONArray a = new JSONArray(); out.put("apps", a);
            if (!allowed(c)) return out;
            long now = System.currentTimeMillis();
            List<UsageStats> stats = new ArrayList<>(c.getSystemService(UsageStatsManager.class).queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 3 * 3600_000L, now));
            stats.sort((x, y) -> Long.compare(y.getLastTimeUsed(), x.getLastTimeUsed()));
            PackageManager pm = c.getPackageManager(); java.util.Set<String> seen = new java.util.HashSet<>();
            for (UsageStats u : stats) {
                String p = u.getPackageName();
                if (a.length() >= 9 || u.getLastTimeUsed() < now - 3 * 3600_000L) break;
                if (p.equals(c.getPackageName()) || !seen.add(p) || pm.getLaunchIntentForPackage(p) == null || AgentLogic.blockedPackage(p)) continue;
                if (p.contains("launcher") || p.equals("com.android.systemui")) continue;
                ApplicationInfo ai = pm.getApplicationInfo(p, 0);
                a.put(new JSONObject().put("package", p).put("label", ai.loadLabel(pm).toString()).put("category", category(ai.category))
                        .put("system", (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0).put("last", u.getLastTimeUsed()).put("minutes", u.getTotalTimeInForeground() / 60000));
            }
        } catch (Exception ignored) {}
        return out;
    }
    private static String category(int k) {
        switch (k) {
            case ApplicationInfo.CATEGORY_AUDIO: return "música e áudio";
            case ApplicationInfo.CATEGORY_VIDEO: return "vídeo";
            case ApplicationInfo.CATEGORY_GAME: return "jogo";
            case ApplicationInfo.CATEGORY_IMAGE: return "fotos e imagens";
            case ApplicationInfo.CATEGORY_SOCIAL: return "rede social e mensagens";
            case ApplicationInfo.CATEGORY_NEWS: return "notícias";
            case ApplicationInfo.CATEGORY_MAPS: return "mapas e navegação";
            case ApplicationInfo.CATEGORY_PRODUCTIVITY: return "produtividade";
            case ApplicationInfo.CATEGORY_ACCESSIBILITY: return "acessibilidade";
            default: return "";
        }
    }
    /** Stops an app that is in the background. Android does not let one app close another that is on screen. */
    static String close(Context c, String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.equals(c.getPackageName())) return "Não dá para fechar este app.";
        try { c.getSystemService(ActivityManager.class).killBackgroundProcesses(pkg); return "Fechei o que estava rodando em segundo plano."; }
        catch (Exception e) { return "O Android não deixou fechar."; }
    }
}
