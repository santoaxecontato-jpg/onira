package com.aiuniverse.nexus;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Enabled only by the user in Android settings. Acts solely while a request made by the user is running. */
public final class ScreenService extends AccessibilityService {
    private static volatile ScreenService live;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private List<AccessibilityNodeInfo> nodes = new ArrayList<>();
    private List<String> labels = new ArrayList<>(), kinds = new ArrayList<>();
    private String nodesPackage = "";
    private LinearLayout panel; private TextView panelText; private LinearLayout panelButtons;

    static ScreenService get() { return live; }
    @Override protected void onServiceConnected() { live = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { /* Nothing is monitored or recorded. */ }
    @Override public void onInterrupt() {}
    @Override public void onDestroy() { if (live == this) live = null; hide(); uncover(); super.onDestroy(); }

    synchronized String currentPackage() {
        AccessibilityNodeInfo r = getRootInActiveWindow();
        return r == null || r.getPackageName() == null ? "" : r.getPackageName().toString();
    }
    synchronized String read() { return read(false); }
    /** Long texts are read whole when the answer itself is what matters. */
    private int maxText = 160, maxOut = 5200, maxNodes = 90;
    synchronized String read(boolean whole) {
        maxText = whole ? 6000 : 160; maxOut = whole ? 24000 : 5200; maxNodes = whole ? 260 : 90;
        nodes = new ArrayList<>(); labels = new ArrayList<>(); kinds = new ArrayList<>(); nodesPackage = "";
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "A tela ainda não pôde ser lida. Espere um instante e tente de novo.";
        nodesPackage = String.valueOf(root.getPackageName());
        if (Protegido.is(this, nodesPackage)) return "Tela protegida (" + nodesPackage + "): o NEXUS não lê nem opera telas de banco ou de senhas.";
        // The shade and the lock screen show other apps' notices, bank and codes included: they are never read here (notices have their own door, Avisos).
        if (nodesPackage.equals("com.android.systemui") && shade(root, 0)) return "Barra de avisos ou tela de bloqueio: a OFOM não lê os avisos por aqui.";
        StringBuilder out = new StringBuilder("App: ").append(nodesPackage).append('\n');
        walk(root, out, 0, false);
        if (nodes.isEmpty()) out.append("(nenhum elemento legível)");
        return out.toString();
    }
    private static boolean shade(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 30) return false; String id = n.getViewIdResourceName(); if (id != null && id.matches(".*:id/.*(?:notif|expanded|keyguard|shade|quick_settings|qs_|lock_icon).*")) return true;
        for (int i = 0; i < n.getChildCount(); i++) if (shade(n.getChild(i), depth + 1)) return true; return false;
    }
    private void walk(AccessibilityNodeInfo n, StringBuilder out, int depth, boolean absorbed) {
        if (n == null || depth > 45 || nodes.size() >= maxNodes || out.length() > maxOut) return;
        if (!n.isVisibleToUser()) return;
        boolean act = n.isClickable() || n.isEditable() || n.isCheckable() || n.isLongClickable();
        String own = own(n), text = own;
        if (act && own.isEmpty()) text = gather(n, 0);
        if (act || n.isScrollable() || (!absorbed && !own.isEmpty())) {
            String kind = n.isPassword() ? "senha" : n.isEditable() ? "campo" : n.isCheckable() ? (n.isChecked() ? "marcado" : "desmarcado")
                    : act ? "botão" : n.isScrollable() ? "lista rolável" : "texto";
            if (act && text.isEmpty()) text = shortId(n);
            if (text.length() > maxText) text = text.substring(0, maxText) + "…";
            nodes.add(n); labels.add(text); kinds.add(kind);
            out.append(nodes.size()).append(" [").append(kind).append("] ").append(text.replace('\n', maxText > 160 ? '\u2028' : ' ')).append('\n');
        }
        boolean next = absorbed || (act && own.isEmpty());
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, depth + 1, next);
    }
    private static String own(AccessibilityNodeInfo n) {
        if (n.isPassword()) return "(conteúdo oculto)";
        CharSequence t = n.getText(); if (t == null || t.length() == 0) t = n.getContentDescription();
        if ((t == null || t.length() == 0) && n.isEditable()) t = n.getHintText();
        return t == null ? "" : t.toString().trim();
    }
    private static String gather(AccessibilityNodeInfo n, int depth) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < n.getChildCount() && s.length() < 160 && depth < 6; i++) {
            AccessibilityNodeInfo c = n.getChild(i); if (c == null) continue;
            String t = own(c); if (t.isEmpty()) t = gather(c, depth + 1);
            if (!t.isEmpty()) s.append(s.length() == 0 ? "" : " · ").append(t);
        }
        return s.toString();
    }
    private static String shortId(AccessibilityNodeInfo n) {
        String id = n.getViewIdResourceName(); return id == null ? "" : "(" + id.substring(id.indexOf('/') + 1) + ")";
    }
    private AccessibilityNodeInfo node(int id) {
        if (id < 1 || id > nodes.size()) throw new IllegalArgumentException("Número de elemento inexistente; leia a tela de novo.");
        AccessibilityNodeInfo n = nodes.get(id - 1);
        if (!n.refresh() || !nodesPackage.equals(currentPackage())) throw new IllegalStateException("A tela mudou; leia a tela de novo.");
        return n;
    }
    synchronized String label(int id) { node(id); return labels.get(id - 1); }
    synchronized String kind(int id) { node(id); return kinds.get(id - 1); }
    /** Touches the empty middle of the screen, as on a blank page. False when a button lies there: those are touched by their name. */
    synchronized boolean center() {
        AccessibilityNodeInfo r = getRootInActiveWindow(); if (r == null || Protegido.is(this, String.valueOf(r.getPackageName()))) return false; Rect all = new Rect(); r.getBoundsInScreen(all); int x = all.centerX(), y = all.centerY(); if (all.isEmpty() || button(r, x, y, all.width() * all.height() / 3, 0)) return false;
        Path p = new Path(); p.moveTo(x, y); return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, 70)).build(), null, null);
    }
    private static boolean button(AccessibilityNodeInfo n, int x, int y, int large, int depth) { if (n == null || depth > 45 || !n.isVisibleToUser()) return false; Rect b = new Rect(); n.getBoundsInScreen(b); if (b.contains(x, y) && n.isClickable() && !n.isEditable() && b.width() * b.height() < large) return true; for (int i = 0; i < n.getChildCount(); i++) if (button(n.getChild(i), x, y, large, depth + 1)) return true; return false; }
    /** Touching here turns something on or off: the element, or a switch inside it. */
    synchronized boolean toggles(int id) { return checkable(node(id), 0); }
    private static boolean checkable(AccessibilityNodeInfo n, int depth) { if (n == null || depth > 6) return false; if (n.isCheckable()) return true; for (int i = 0; i < n.getChildCount(); i++) if (checkable(n.getChild(i), depth + 1)) return true; return false; }
    /** Touches one button of the quick settings by its name. What else is written there is never read out nor kept. */
    synchronized boolean tile(String regex) { AccessibilityNodeInfo r = getRootInActiveWindow(), n = r == null || !"com.android.systemui".contentEquals(String.valueOf(r.getPackageName())) ? null : tile(r, regex, 0); for (AccessibilityNodeInfo t = n; t != null; t = t.getParent()) if (t.isClickable()) return t.performAction(AccessibilityNodeInfo.ACTION_CLICK); return false; }
    private static AccessibilityNodeInfo tile(AccessibilityNodeInfo n, String regex, int depth) { if (n == null || depth > 40) return null; if (n.isVisibleToUser() && own(n).matches(regex)) return n; for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo c = tile(n.getChild(i), regex, depth + 1); if (c != null) return c; } return null; }
    synchronized String screenPackage() { return nodesPackage; }
    synchronized boolean isSearch(int id) {
        AccessibilityNodeInfo n = node(id);
        return AgentLogic.searchField(n.getHintText() + " " + n.getContentDescription() + " " + n.getViewIdResourceName());
    }
    synchronized boolean tap(int id, boolean hold) {
        AccessibilityNodeInfo n = node(id);
        for (AccessibilityNodeInfo t = n; t != null; t = t.getParent())
            if (hold ? t.isLongClickable() : t.isClickable()) {
                if (t.performAction(hold ? AccessibilityNodeInfo.ACTION_LONG_CLICK : AccessibilityNodeInfo.ACTION_CLICK)) return true;
                break;
            }
        Rect r = new Rect(); n.getBoundsInScreen(r);
        if (panel != null) { int[] at = new int[2]; panel.getLocationOnScreen(at);
            if (new Rect(at[0], at[1], at[0] + panel.getWidth(), at[1] + panel.getHeight()).contains(r.centerX(), r.centerY())) return false; }
        Path p = new Path(); p.moveTo(Math.max(0, r.centerX()), Math.max(0, r.centerY()));
        return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, hold ? 700 : 70)).build(), null, null);
    }
    synchronized boolean type(int id, String text, boolean enter) {
        AccessibilityNodeInfo n = node(id);
        if (n.isPassword()) throw new SecurityException("Senhas são digitadas somente por você.");
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        Bundle b = new Bundle(); b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        if (!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) return false;
        if (enter && Build.VERSION.SDK_INT >= 30) { n.refresh(); return n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId()); }
        return true;
    }
    synchronized boolean scroll(boolean forward) {
        if (Protegido.is(this, currentPackage())) return false; AccessibilityNodeInfo best = largest(getRootInActiveWindow(), 0); if (best == null) return false; int how = forward ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        // Screens with a collapsing title (Settings) put the real list inside another box that also says it scrolls but never moves.
        for (AccessibilityNodeInfo at = best; at != null; ) { AccessibilityNodeInfo in = null; for (int i = 0; i < at.getChildCount(); i++) { AccessibilityNodeInfo c = largest(at.getChild(i), 0); if (c != null && (in == null || area(c) > area(in))) in = c; } if (in == null || area(in) * 3L < area(best)) { if (!at.equals(best) && at.performAction(how)) return true; break; } at = in; }
        return best.performAction(how);
    }
    private static AccessibilityNodeInfo largest(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 45) return null;
        AccessibilityNodeInfo best = n.isScrollable() && n.isVisibleToUser() ? n : null;
        for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo c = largest(n.getChild(i), depth + 1); if (c != null && (best == null || area(c) > area(best))) best = c; }
        return best;
    }
    private static int area(AccessibilityNodeInfo n) { Rect r = new Rect(); n.getBoundsInScreen(r); return r.width() * r.height(); }
    /** Things Android does for an accessibility service by order of the person. */
    boolean global(String what) {
        switch (what) { case "print": return performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT); case "energia": return performGlobalAction(GLOBAL_ACTION_POWER_DIALOG); case "rapidos": return performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS); case "dividir": return performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN);
            case "fechar": return Build.VERSION.SDK_INT >= 31 ? performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) : performGlobalAction(GLOBAL_ACTION_BACK); default: return false; }
    }
    boolean lock() { return performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN); }
    private AccessibilityNodeInfo cursor() { AccessibilityNodeInfo r = getRootInActiveWindow(), n = r == null ? null : r.findFocus(AccessibilityNodeInfo.FOCUS_INPUT); return n != null && n.isEditable() && !n.isPassword() ? n : null; }
    /** Element number of the text field with the cursor, after reading the screen again; 0 when there is none. */
    synchronized int focused() { read(); AccessibilityNodeInfo c = cursor(); if (c != null) for (int i = 0; i < nodes.size(); i++) if (nodes.get(i).equals(c)) return i + 1; return 0; }
    synchronized boolean paste() { AccessibilityNodeInfo c = cursor(); return c != null && c.performAction(AccessibilityNodeInfo.ACTION_PASTE); }
    synchronized boolean enter() { AccessibilityNodeInfo c = cursor(); return c != null && Build.VERSION.SDK_INT >= 30 && c.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId()); }
    /** One finger from side to side, like turning a page. */
    boolean swipe(boolean next) { android.util.DisplayMetrics d = getResources().getDisplayMetrics(); Path p = new Path(); float y = d.heightPixels / 2f, a = d.widthPixels * .85f, b = d.widthPixels * .15f; p.moveTo(next ? a : b, y); p.lineTo(next ? b : a, y); return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, 260)).build(), null, null); }
    boolean key(String name) {
        switch (name) {
            case "voltar": return performGlobalAction(GLOBAL_ACTION_BACK);
            case "inicio": return performGlobalAction(GLOBAL_ACTION_HOME);
            case "recentes": return performGlobalAction(GLOBAL_ACTION_RECENTS);
            case "notificacoes": return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
            default: return false;
        }
    }

    /* Floating strip shown over other apps while the agent works: progress, stop and confirmations. */
    void status(String text, Runnable stop) {
        ui.post(() -> { build(); panelText.setText(text); panelButtons.removeAllViews(); panelButtons.addView(button("Parar", 0xff6b2430, v -> { hide(); stop.run(); })); });
    }
    void ask(String text, Consumer<Boolean> answer) {
        ui.post(() -> { build(); panelText.setText(text); panelButtons.removeAllViews();
            panelButtons.addView(button("Não", 0xff33475c, v -> answer.accept(false)));
            panelButtons.addView(button("Autorizar", 0xffb8512b, v -> answer.accept(true))); });
    }
    /* While another app works for a question asked here, its answer is shown on NEXUS's own page, over that app. */
    private android.view.View cover; private TextView coverText, coverStep; private android.widget.ScrollView coverScroll;
    void cover(String who, String question, Runnable stop, Runnable show) {
        ui.post(() -> { if (cover != null) return; float d = getResources().getDisplayMetrics().density; LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding((int)(28*d),(int)(26*d),(int)(28*d),(int)(22*d));
            box.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xff070b18, 0xff02040d, 0xff150a08}));
            TextView t = new TextView(this); t.setText("NEXUS  ·  " + who); t.setTextColor(0xffffb48a); t.setTextSize(15); t.setLetterSpacing(.08f); box.addView(t);
            TextView q = new TextView(this); q.setText(question); q.setTextColor(0xffe8f1ff); q.setTextSize(17); q.setMaxLines(4); q.setPadding((int)(16*d),(int)(12*d),(int)(16*d),(int)(12*d)); GradientDrawable g = new GradientDrawable(); g.setColor(0xff17263c); g.setCornerRadius(18*d); q.setBackground(g); LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT); ql.gravity = Gravity.END; ql.topMargin = (int)(16*d); box.addView(q, ql);
            coverStep = new TextView(this); coverStep.setTextColor(0xff8fb4d8); coverStep.setTextSize(14); coverStep.setPadding(0,(int)(16*d),0,(int)(8*d)); box.addView(coverStep);
            coverText = new TextView(this); coverText.setTextColor(Color.WHITE); coverText.setTextSize(17); coverText.setLineSpacing(0, 1.25f); coverScroll = new android.widget.ScrollView(this); coverScroll.addView(coverText); box.addView(coverScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
            LinearLayout b = new LinearLayout(this); b.setGravity(Gravity.END); b.setPadding(0,(int)(12*d),0,0); b.addView(button("Ver no aplicativo", 0xff22344f, v -> { uncover(); show.run(); })); b.addView(button("Parar", 0xff6b2430, v -> { uncover(); stop.run(); })); box.addView(b);
            // An accessibility layer does not hide the app below from this service, so it goes on being read normally.
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.OPAQUE);
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; try { getSystemService(WindowManager.class).addView(box, p); cover = box; } catch (Exception ignored) {} });
    }
    void coverStep(String s) { ui.post(() -> { if (cover != null) coverStep.setText(s); }); }
    void coverText(String s) { ui.post(() -> { if (cover != null && !s.contentEquals(coverText.getText())) { coverText.setText(s); coverScroll.post(() -> { if (coverScroll != null) coverScroll.fullScroll(android.view.View.FOCUS_DOWN); }); } }); }
    boolean covered() { return cover != null; }
    void uncover() { ui.post(() -> { if (cover != null) { try { getSystemService(WindowManager.class).removeView(cover); } catch (Exception ignored) {} cover = null; coverScroll = null; } }); }
    /** A short message over the app in use, with one way out. It leaves by itself. */
    void note(String text, String action, Runnable go) {
        ui.post(() -> { build(); panelText.setText(text); panelButtons.removeAllViews(); if (go != null) panelButtons.addView(button(action, 0xffb8512b, v -> { hide(); go.run(); })); panelButtons.addView(button("Fechar", 0xff33475c, v -> hide())); android.view.View mine = panel; ui.postDelayed(() -> { if (panel == mine && text.contentEquals(panelText.getText())) hide(); }, Math.max(8000, text.length() * 60L)); });
    }
    /* The floating button: the OFOM symbol, a ring with the colour of the state and a small sign, so it is never told by colour alone. It can be dragged to any side. */
    private android.view.View bubble; private GradientDrawable bubbleBg; private android.widget.ImageView bubbleMark; private TextView bubbleSign; private WindowManager.LayoutParams bubbleAt; private int bubbleNow;
    private static final int[] RING = {0xff354256, 0xffff6b57, 0xff8cc4ff, 0xff65d9ad, 0xffff9f9f, 0xfff7c76a}; private static final String[] SIGN = {"", "●", "…", "♪", "!", "○"}, SAYS = {"Aguardando. Toque para falar com a FOM", "Escutando. Toque para enviar", "Processando. Toque para cancelar", "Falando. Toque para interromper", "Algo falhou. Toque para tentar de novo", "Abrindo o microfone"};
    void bubble(int state, Runnable tap, Runnable hold) {
        ui.post(() -> { if (bubble == null) { float d = getResources().getDisplayMetrics().density; int size = (int)(58*d), in = (int)(5*d); android.widget.FrameLayout box = new android.widget.FrameLayout(this);
            bubbleBg = new GradientDrawable(); bubbleBg.setShape(GradientDrawable.OVAL); bubbleBg.setColor(0xf0151d2a); android.view.View disc = new android.view.View(this); disc.setBackground(bubbleBg); android.widget.FrameLayout.LayoutParams dl = new android.widget.FrameLayout.LayoutParams(size - 2*in, size - 2*in, Gravity.CENTER); box.addView(disc, dl);
            bubbleMark = new android.widget.ImageView(this); bubbleMark.setImageResource(R.drawable.ic_oni_mark); box.addView(bubbleMark, new android.widget.FrameLayout.LayoutParams((int)(28*d), (int)(28*d), Gravity.CENTER));
            bubbleSign = new TextView(this); bubbleSign.setGravity(Gravity.CENTER); bubbleSign.setTextSize(11); bubbleSign.setTextColor(0xff0b1018); bubbleSign.setIncludeFontPadding(false); bubbleSign.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); box.addView(bubbleSign, new android.widget.FrameLayout.LayoutParams((int)(18*d), (int)(18*d), Gravity.BOTTOM | Gravity.END));
            bubbleAt = new WindowManager.LayoutParams(size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
            android.content.SharedPreferences sp = getSharedPreferences("nexus_voice", MODE_PRIVATE); bubbleAt.gravity = Gravity.TOP | Gravity.START; bubbleAt.x = sp.getInt("bx", 1 << 20); bubbleAt.y = sp.getInt("by", getResources().getDisplayMetrics().heightPixels / 2); inside(size);
            float[] start = new float[4]; boolean[] moved = {false};
            box.setOnClickListener(v -> tap.run()); box.setOnTouchListener((v, e) -> { switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN: start[0] = e.getRawX(); start[1] = e.getRawY(); start[2] = bubbleAt.x; start[3] = bubbleAt.y; moved[0] = false; box.setAlpha(.7f); return true; // the touch is answered at once
                case android.view.MotionEvent.ACTION_MOVE: if (Math.hypot(e.getRawX() - start[0], e.getRawY() - start[1]) > 16 * d) moved[0] = true; if (moved[0]) { bubbleAt.x = (int)(start[2] + e.getRawX() - start[0]); bubbleAt.y = (int)(start[3] + e.getRawY() - start[1]); place(); } return true;
                case android.view.MotionEvent.ACTION_CANCEL: paint(bubbleNow); return true;
                case android.view.MotionEvent.ACTION_UP: paint(bubbleNow); if (moved[0]) { inside(size); place(); sp.edit().putInt("bx", bubbleAt.x).putInt("by", bubbleAt.y).apply(); } else if (e.getEventTime() - e.getDownTime() > 600) hold.run(); else v.performClick(); return true;
                default: return false; } });
            try { getSystemService(WindowManager.class).addView(box, bubbleAt); bubble = box; } catch (Exception e) { ErrLog.add("botão de voz", e); } }
            paint(state); });
    }
    /** Turning the tablet or a long drag never leaves the button out of reach. */
    private void inside(int size) { android.util.DisplayMetrics m = getResources().getDisplayMetrics(); int e = (int)(6 * m.density); bubbleAt.x = Math.max(e, Math.min(m.widthPixels - size - e, bubbleAt.x)); bubbleAt.y = Math.max(e, Math.min(m.heightPixels - size - e, bubbleAt.y)); }
    private void place() { try { if (bubble != null) getSystemService(WindowManager.class).updateViewLayout(bubble, bubbleAt); } catch (Exception ignored) {} }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); ui.post(() -> { if (bubble != null) { inside(bubbleAt.width); place(); } }); }
    boolean bubbleShown() { return bubble != null; }
    String bubbleSays() { return bubble == null ? "" : String.valueOf(bubble.getContentDescription()); }
    void bubbleState(int state) { ui.post(() -> paint(state)); }
    /** The voice moves the symbol a little: proof that the microphone really hears. */
    void bubbleLevel(int v) { ui.post(() -> { if (bubble == null || bubbleNow != 1) return; float k = 1 + Math.min(100, v) * .0028f; bubbleMark.setScaleX(k); bubbleMark.setScaleY(k); }); }
    private void paint(int s) { if (bubble == null) return; s = Math.max(0, Math.min(RING.length - 1, s)); bubbleNow = s; float d = getResources().getDisplayMetrics().density; bubbleBg.setStroke((int)((s == 0 ? 1.5f : 3f)*d), RING[s]); bubbleMark.setScaleX(1); bubbleMark.setScaleY(1); bubbleMark.setAlpha(s == 5 || s == 2 ? .6f : 1f); bubble.setAlpha(s == 0 ? .86f : 1f); bubble.setContentDescription("FOM. " + SAYS[s]);
        bubbleSign.setVisibility(s == 0 ? android.view.View.GONE : android.view.View.VISIBLE); bubbleSign.setText(SIGN[s]); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(RING[s]); bubbleSign.setBackground(g); }
    void bubbleHide() { ui.post(() -> { if (bubble != null) { try { getSystemService(WindowManager.class).removeView(bubble); } catch (Exception ignored) {} bubble = null; } }); }
    void hide() {
        ui.post(() -> { if (panel != null) { try { getSystemService(WindowManager.class).removeView(panel); } catch (Exception ignored) {} panel = null; } });
    }
    private void build() {
        if (panel != null) return;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this); box.setGravity(Gravity.CENTER_VERTICAL); box.setPadding((int)(16*d),(int)(10*d),(int)(10*d),(int)(10*d));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(0xf00e1929); bg.setCornerRadius(22*d); bg.setStroke((int)d, 0x66ff9d67); box.setBackground(bg);
        panelText = new TextView(this); panelText.setTextColor(Color.WHITE); panelText.setTextSize(14); panelText.setMaxLines(6);
        box.addView(panelText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        panelButtons = new LinearLayout(this); box.addView(panelButtons);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams((int)Math.min(620*d, getResources().getDisplayMetrics().widthPixels - 24*d), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; p.y = (int)(34*d);
        try { getSystemService(WindowManager.class).addView(box, p); } catch (Exception ignored) {}
        panel = box;
    }
    private Button button(String text, int color, android.view.View.OnClickListener c) {
        float d = getResources().getDisplayMetrics().density; Button b = new Button(this); b.setText(text); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(16*d); b.setBackground(g); b.setOnClickListener(c);
        b.setFilterTouchesWhenObscured(true);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (int)(48*d)); l.leftMargin = (int)(8*d); b.setLayoutParams(l); return b;
    }
    /** Element number of the on/off switch that belongs to the row {@code id}, or 0 when there is none or more than one. Used by {@link GuiaLink}. */
    synchronized int switchOf(int id) {
        AccessibilityNodeInfo n = node(id);
        for (int up = 0; n != null && up < 3 && !n.isScrollable(); up++, n = n.getParent()) {
            if (up > 0 && n.getChildCount() > 3) return 0; // already the whole list, not the row
            List<AccessibilityNodeInfo> found = new ArrayList<>(); checkables(n, found, 0);
            if (!found.isEmpty()) return found.size() == 1 ? nodes.indexOf(found.get(0)) + 1 : 0;
        }
        return 0;
    }
    private static void checkables(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 8) return; if (n.isCheckable() && n.isVisibleToUser()) out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) checkables(n.getChild(i), out, depth + 1);
    }
}
