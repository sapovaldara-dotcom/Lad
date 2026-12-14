package ua.lad.app;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/* Reads only bank and wallet notifications; everything else is ignored and never stored. */
public class LadNotifService extends NotificationListenerService {
    static final Set<String> PKGS = new HashSet<>(Arrays.asList(
        "com.fuib.android.spot.online",
        "com.google.android.apps.walletnfcrel"
    ));

    private static String s(CharSequence c) { return c == null ? "" : c.toString(); }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null || !PKGS.contains(sbn.getPackageName())) return;
            Notification n = sbn.getNotification();
            if (n == null || n.extras == null) return;
            Bundle e = n.extras;
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            JSONObject o = new JSONObject();
            o.put("pkg", sbn.getPackageName());
            o.put("t", sbn.getPostTime());
            o.put("key", sbn.getKey() == null ? "" : sbn.getKey());
            o.put("title", s(e.getCharSequence(Notification.EXTRA_TITLE)));
            o.put("text", s(e.getCharSequence(Notification.EXTRA_TEXT)));
            o.put("big", s(e.getCharSequence(Notification.EXTRA_BIG_TEXT)));
            CharSequence[] lines = e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null) {
                StringBuilder b = new StringBuilder();
                for (CharSequence l : lines) { if (b.length() > 0) b.append('\n'); b.append(s(l)); }
                o.put("lines", b.toString());
            }
            if (o.optString("title").isEmpty() && o.optString("text").isEmpty() && o.optString("big").isEmpty()) return;
            LadStore.add(this, o);
            LadNativePlugin.ping();
        } catch (Exception ex) { }
    }
}
