package android.app;
public class Activity extends android.content.Context { static final Application APP = new Application(); public Application getApplication() { return APP; } public synchronized void runOnUiThread(Runnable r) { r.run(); } }
