package android.app;
import android.os.Bundle;
public class Application extends android.content.Context { public final java.util.List<ActivityLifecycleCallbacks> calls = new java.util.concurrent.CopyOnWriteArrayList<>(); public void registerActivityLifecycleCallbacks(ActivityLifecycleCallbacks c) { calls.add(c); } public void unregisterActivityLifecycleCallbacks(ActivityLifecycleCallbacks c) { calls.remove(c); }
  public interface ActivityLifecycleCallbacks { void onActivityCreated(Activity a, Bundle b); void onActivityStarted(Activity a); void onActivityResumed(Activity a); void onActivityPaused(Activity a); void onActivityStopped(Activity a); void onActivitySaveInstanceState(Activity a, Bundle b); void onActivityDestroyed(Activity a); } }
