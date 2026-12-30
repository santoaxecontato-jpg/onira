package android.app;
import java.util.*;
public class NotificationManager { public static final int IMPORTANCE_DEFAULT = 3; public final Map<Integer,Notification> shown = new LinkedHashMap<>(); public boolean areNotificationsEnabled() { return true; } public void createNotificationChannel(NotificationChannel c) {} public void notify(int id, Notification n) { shown.put(id, n); } public void cancel(int id) { shown.remove(id); } }
