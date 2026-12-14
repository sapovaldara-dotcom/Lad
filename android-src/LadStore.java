package ua.lad.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

/* A small queue of bank notifications, kept until the app has saved them. */
public class LadStore {
    private static final String PREFS = "lad_bank";
    private static final String KEY = "q";
    private static final int MAX = 400;

    public static synchronized void add(Context c, JSONObject o) {
        try {
            SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            JSONArray a = new JSONArray(p.getString(KEY, "[]"));
            String sig = o.optString("key") + "|" + o.optString("pkg") + "|" + o.optString("title") + "|" + o.optString("text") + "|" + o.optString("big");
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.getJSONObject(i);
                String s2 = x.optString("key") + "|" + x.optString("pkg") + "|" + x.optString("title") + "|" + x.optString("text") + "|" + x.optString("big");
                if (s2.equals(sig)) return;
            }
            a.put(o);
            JSONArray b = a;
            if (a.length() > MAX) {
                b = new JSONArray();
                for (int i = a.length() - MAX; i < a.length(); i++) b.put(a.get(i));
            }
            p.edit().putString(KEY, b.toString()).apply();
        } catch (Exception e) { /* keep the listener alive whatever happens */ }
    }

    public static synchronized String read(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]");
    }

    public static synchronized void ack(Context c, long upTo) {
        try {
            SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            JSONArray a = new JSONArray(p.getString(KEY, "[]")), b = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.getJSONObject(i);
                if (x.optLong("t", 0) > upTo) b.put(x);
            }
            p.edit().putString(KEY, b.toString()).apply();
        } catch (Exception e) { }
    }
}
