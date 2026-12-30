package android.app;
import android.content.Context;
import android.graphics.drawable.Icon;
import java.util.*;
public class Notification { public String title = "", text = ""; public final List<Action> actions = new ArrayList<>();
    public static class Action { public CharSequence label; public PendingIntent go; public static class Builder { final Action a = new Action(); public Builder(Icon i, CharSequence t, PendingIntent p) { a.label = t; a.go = p; } public Action build() { return a; } } }
    public static class Style {} public static class BigTextStyle extends Style { public BigTextStyle bigText(CharSequence t) { return this; } }
    public static class Builder { final Notification n = new Notification(); public Builder(Context c, String ch) {} public Builder setSmallIcon(int i) { return this; } public Builder setContentTitle(CharSequence t) { n.title = "" + t; return this; } public Builder setContentText(CharSequence t) { n.text = "" + t; return this; } public Builder setStyle(Style s) { return this; } public Builder setContentIntent(PendingIntent p) { return this; } public Builder setAutoCancel(boolean b) { return this; } public Builder addAction(Action a) { n.actions.add(a); return this; } public Notification build() { return n; } } }
