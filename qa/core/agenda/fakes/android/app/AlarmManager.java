package android.app;
import java.util.*;
/** One alarm per PendingIntent identity, as Android does. Test double. */
public class AlarmManager { public static final int RTC_WAKEUP = 0; public final Map<String,Long> at = new LinkedHashMap<>(); public final Map<String,PendingIntent> who = new LinkedHashMap<>();
    public void setAndAllowWhileIdle(int type, long t, PendingIntent p) { at.put(p.key(), t); who.put(p.key(), p); } public void cancel(PendingIntent p) { at.remove(p.key()); who.remove(p.key()); } }
