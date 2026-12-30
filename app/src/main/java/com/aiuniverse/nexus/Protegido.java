package com.aiuniverse.nexus;

import android.content.Context;
import android.content.pm.PackageManager;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Is this one of the applications ONIRA never reads nor touches (money and passwords)? The rule is in {@link AgentLogic#blocked}; here only the name Android shows is added. */
final class Protegido {
    private static final Map<String,Boolean> KNOWN = new ConcurrentHashMap<>();
    private Protegido() {}
    static boolean is(Context c, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false; Boolean k = KNOWN.get(pkg); if (k != null) return k;
        String label = ""; boolean told = true; try { PackageManager m = c.getPackageManager(); label = m.getApplicationLabel(m.getApplicationInfo(pkg, 0)).toString(); } catch (Exception e) { told = false; }
        boolean b = AgentLogic.blocked(pkg, label); if (told || b) KNOWN.put(pkg, b); return b;
    }
}
