package ua.lad.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* Home screen widgets: the app writes a small summary, the widgets only show it and open the app. */
public class LadWidgets {
    static final String PREFS = "lad_widget";
    static final int INK = 0xFF2A201B, MUTE = 0xFF8A7F74, DONE = 0xFFA39A90;
    static final int[] ROWS = { R.id.lw_r0, R.id.lw_r1, R.id.lw_r2, R.id.lw_r3, R.id.lw_r4, R.id.lw_r5 };

    static void save(Context c, String json) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("data", json).apply();
        refreshAll(c);
    }

    static JSONObject data(Context c) {
        try { return new JSONObject(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    static String todayKey() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    static PendingIntent open(Context c, String url, int rq) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url), c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, rq, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, LadTodayWidget.class))) render(c, m, id, "today");
        for (int id : m.getAppWidgetIds(new ComponentName(c, LadNextWidget.class))) render(c, m, id, "next");
        for (int id : m.getAppWidgetIds(new ComponentName(c, LadAddWidget.class))) render(c, m, id, "add");
    }

    static void render(Context c, AppWidgetManager m, int id, String kind) {
        try {
            if ("add".equals(kind)) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.lad_widget_add);
                v.setOnClickPendingIntent(R.id.lw_root, open(c, "lad://add", id * 16 + 15));
                m.updateAppWidget(id, v);
                return;
            }
            JSONObject d = data(c);
            boolean fresh = todayKey().equals(d.optString("d"));
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.lad_widget_list);
            v.setOnClickPendingIntent(R.id.lw_root, open(c, "lad://today", id * 16 + 14));
            v.setOnClickPendingIntent(R.id.lw_add, open(c, "lad://add", id * 16 + 13));
            JSONArray L = fresh ? d.optJSONArray("today".equals(kind) ? "focus" : "next") : null;
            int n = L == null ? 0 : L.length();
            if ("today".equals(kind)) {
                v.setTextViewText(R.id.lw_title, fresh ? d.optString("date", "Сьогодні") : "Сьогодні");
                int done = d.optInt("done"), total = d.optInt("total");
                v.setTextViewText(R.id.lw_sub, !fresh ? "Відкрийте «Лад», щоб оновити" : total == 0 ? "Фокус порожній: натисніть, щоб обрати" : "фокус · зроблено " + done + " з " + total);
            } else {
                v.setTextViewText(R.id.lw_title, "Найближче");
                v.setTextViewText(R.id.lw_sub, !fresh ? "Відкрийте «Лад», щоб оновити" : n == 0 ? "На сьогодні й завтра нічого" : "сьогодні й завтра");
            }
            for (int i = 0; i < ROWS.length; i++) {
                if (i >= n) { v.setViewVisibility(ROWS[i], View.GONE); continue; }
                JSONObject x = L.optJSONObject(i);
                boolean ok = x.optBoolean("done");
                String line = "today".equals(kind) ? (ok ? "✓  " : "○  ") + x.optString("t") : x.optString("tm") + "   " + x.optString("t");
                v.setViewVisibility(ROWS[i], View.VISIBLE);
                v.setTextViewText(ROWS[i], line);
                v.setTextColor(ROWS[i], ok ? DONE : INK);
                String tid = x.optString("id");
                v.setOnClickPendingIntent(ROWS[i], open(c, tid.isEmpty() ? "lad://today" : "lad://task/" + Uri.encode(tid), id * 16 + i));
            }
            m.updateAppWidget(id, v);
        } catch (Exception e) { }
    }
}
