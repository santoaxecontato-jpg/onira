package com.aiuniverse.nexus.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Answers that wait for the owner to take over. One entry per conversation: its newest message and whether its notification is still there.
 *  The notification leaves when the owner reads or answers on any device; an app may also take it away and post it again at once, just to update it. */
public final class Pendente {
    public enum Now { /** Still the newest message, still unread. */ GO, /** It has just left: look again in {@link #GRACE}. */ WAIT, /** Somebody dealt with it, or a newer message came. */ DROP }
    /** Time for an update that removes and posts again. */ public static final long GRACE = 4_000L;
    private static final class Chat { final String mark; long gone = -1; Chat(String m) { mark = m; } }
    private final Map<String,Chat> chats = new LinkedHashMap<String,Chat>() { private static final long serialVersionUID = 1L; @Override protected boolean removeEldestEntry(Map.Entry<String,Chat> e) { return size() > 300; } };

    /** @return true when this message was not seen yet and has to be handled */
    public synchronized boolean posted(String chat, String mark) {
        Chat c = chats.get(chat); if (c != null && c.mark.equals(mark)) { c.gone = -1; return false; }
        chats.remove(chat); chats.put(chat, new Chat(mark)); return true;
    }
    public synchronized void removed(String chat, long now) { Chat c = chats.get(chat); if (c != null && c.gone < 0) c.gone = now; }
    public synchronized Now look(String chat, String mark, long now) {
        Chat c = chats.get(chat); if (c == null || !c.mark.equals(mark)) return Now.DROP;
        return c.gone < 0 ? Now.GO : now - c.gone < GRACE ? Now.WAIT : Now.DROP;
    }
    public synchronized void clear() { chats.clear(); }
}
