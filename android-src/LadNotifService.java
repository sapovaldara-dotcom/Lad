package ua.lad.app;

import android.app.Notification;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/* Reads only bank, wallet and parcel-delivery notifications (Нова пошта, Укрпошта, Meest);
   everything else is ignored and never stored. Nothing leaves the phone. */
public class LadNotifService extends NotificationListenerService {
    static final Set<String> PKGS = new HashSet<>(Arrays.asList(
        "com.fuib.android.spot.online",
        "com.google.android.apps.walletnfcrel"
    ));

    static final Pattern PARCEL = Pattern.compile("novaposhta|nova\\.?post|novapost|ukrposhta|ukrpost|meest|нова пошта|укрпошта|міст експрес", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    static final Map<String, Boolean> parcelApps = new HashMap<>();

    private boolean isParcelApp(String pkg) {
        Boolean b = parcelApps.get(pkg);
        if (b != null) return b;
        boolean r = PARCEL.matcher(pkg).find();
        if (!r) {
            try {
                PackageManager pm = getPackageManager();
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                CharSequence l = pm.getApplicationLabel(ai);
                r = l != null && PARCEL.matcher(l.toString()).find();
            } catch (Exception e) { }
        }
        parcelApps.put(pkg, r);
        return r;
    }

    private static String s(CharSequence c) { return c == null ? "" : c.toString(); }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null) return;
            String pkg = sbn.getPackageName();
            boolean bank = PKGS.contains(pkg), parcel = !bank && isParcelApp(pkg);
            if (!bank && !parcel) return;
            Notification n = sbn.getNotification();
            if (n == null || n.extras == null) return;
            Bundle e = n.extras;
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            JSONObject o = new JSONObject();
            o.put("pkg", pkg);
            if (parcel) o.put("kind", "parcel");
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
