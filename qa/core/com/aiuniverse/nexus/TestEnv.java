package com.aiuniverse.nexus;
import com.aiuniverse.nexus.core.*;
import java.time.LocalDateTime;
import java.util.*;
/** Fixed facts for tests: Tuesday 2027-01-05, 10:00, and the commands NEXUS 12.0.141 already had. */
class TestEnv implements Env {
    static final List<String> APPS = new ArrayList<>(Arrays.asList("YouTube","YouTube Music","WhatsApp Business","Instagram","Configurações","Google Chrome","Câmera","Play Store","Bling","Agenda","Spotify","Calculadora","Galeria","TikTok","Waze","Gmail","Claude","Netflix"));
    public LocalDateTime now() { return LocalDateTime.of(2027, 1, 5, 10, 0); }
    public List<String> apps() { return APPS; }
    public String app(String n) { int i = AgentLogic.matchApp(n, APPS); return i < 0 ? null : APPS.get(i); }
    public String panel(String f) { return AgentLogic.panel(f); }
    public Act known(String c) { AgentLogic.Command k = AgentLogic.local(c); if (k == null) return null; Act a = new Act(k.tool, k.args); if (a.args.remove("direto") != null) a.direct = true; return a; }
    public String run(Act a) { throw new IllegalStateException("use Bench"); }
    public String probe(String w) { return null; } public boolean allowed(String p) { return true; } public boolean confirm(String t) { return true; } public void progress(String t) {}
}
