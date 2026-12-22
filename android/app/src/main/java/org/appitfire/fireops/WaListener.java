package org.appitfire.fireops;

import android.app.Notification;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads WhatsApp notifications and keeps the messages of the groups the user ticked.
 * Only the text shown in the notification is read. Nothing is sent anywhere.
 */
public class WaListener extends NotificationListenerService {
    private static final Pattern FIRE = Pattern.compile("fire|smoke|burn|flame|brand|vuur|rook", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAIL = Pattern.compile("\\s*\\(\\d+\\s+messages?\\)\\s*$");
    private static final Pattern NEWMSG = Pattern.compile("^\\d+\\s+(new\\s+)?messages?.*", Pattern.CASE_INSENSITIVE);

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            String pkg = sbn.getPackageName();
            if (!"com.whatsapp".equals(pkg) && !"com.whatsapp.w4b".equals(pkg)) return;
            Notification n = sbn.getNotification();
            if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            Bundle ex = n.extras;
            if (ex == null) return;

            CharSequence conv = ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
            CharSequence title = ex.getCharSequence(Notification.EXTRA_TITLE);
            boolean isGroup = ex.getBoolean("android.isGroupConversation", false) || conv != null;
            String group = conv != null ? conv.toString() : (title != null ? title.toString() : "");
            String titleSender = null;
            if (conv == null && title != null) {
                int k = title.toString().indexOf(": ");
                if (k > 0) {
                    group = title.toString().substring(0, k);
                    titleSender = title.toString().substring(k + 2);
                    isGroup = true;
                }
            }
            group = TAIL.matcher(group).replaceAll("").trim();
            if (!isGroup || group.isEmpty()) return;
            Store.seeGroup(this, group);
            boolean watched = Store.isWatched(this, group);

            Parcelable[] msgs = ex.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (msgs != null && msgs.length > 0) {
                for (Parcelable p : msgs) {
                    if (!(p instanceof Bundle)) continue;
                    Bundle b = (Bundle) p;
                    CharSequence t = b.getCharSequence("text");
                    if (t == null) continue;
                    CharSequence s = b.getCharSequence("sender");
                    long time = b.getLong("time", sbn.getPostTime());
                    handle(group, s == null ? titleSender : s.toString(), t.toString(), time, watched);
                }
            } else {
                CharSequence t = ex.getCharSequence(Notification.EXTRA_TEXT);
                if (t == null) return;
                String text = t.toString();
                String sender = titleSender;
                if (sender == null && conv == null) {
                    Matcher m = Pattern.compile("^([^:]{1,40}): (.+)$", Pattern.DOTALL).matcher(text);
                    if (m.matches()) { sender = m.group(1); text = m.group(2); }
                }
                handle(group, sender, text, sbn.getPostTime(), watched);
            }
        } catch (Exception ignored) {}
    }

    private void handle(String group, String sender, String text, long ts, boolean watched) {
        if (!watched || text == null) return;
        text = text.trim();
        if (text.isEmpty() || NEWMSG.matcher(text).matches()) return;
        if (Store.addMessage(this, group, sender, text, ts)) {
            if (FIRE.matcher(text).find()) {
                Notifier.post(this, (int) (ts % 100000) + 200000, "Possible fire report: " + group, text);
            }
            MainActivity.ping();
        }
    }
}
