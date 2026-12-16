package ua.lad.app;

import android.content.ComponentName;
import android.content.Intent;
import android.provider.Settings;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "LadNative")
public class LadNativePlugin extends Plugin {
    private static LadNativePlugin inst;
    private String shareText = null, shareSubject = null;

    @Override
    public void load() {
        inst = this;
        if (getActivity() != null) checkShare(getActivity().getIntent());
    }

    static void ping() {
        try { if (inst != null) inst.notifyListeners("bank", new JSObject()); } catch (Exception e) { }
    }

    @PluginMethod
    public void bankStatus(PluginCall call) {
        String flat = Settings.Secure.getString(getContext().getContentResolver(), "enabled_notification_listeners");
        ComponentName me = new ComponentName(getContext(), LadNotifService.class);
        boolean on = flat != null && (flat.contains(me.flattenToString()) || flat.contains(me.flattenToShortString()));
        JSObject r = new JSObject();
        r.put("enabled", on);
        call.resolve(r);
    }

    @PluginMethod
    public void bankSettings(PluginCall call) {
        try {
            Intent i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) { call.reject("settings"); }
    }

    @PluginMethod
    public void appSettings(PluginCall call) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) { call.reject("settings"); }
    }

    @PluginMethod
    public void bankRead(PluginCall call) {
        JSObject r = new JSObject();
        r.put("items", LadStore.read(getContext()));
        call.resolve(r);
    }

    @PluginMethod
    public void bankAck(PluginCall call) {
        Double up = call.getDouble("upTo", 0.0);
        LadStore.ack(getContext(), up == null ? 0L : up.longValue());
        call.resolve();
    }

    @PluginMethod
    public void widgetSet(PluginCall call) {
        try { LadWidgets.save(getContext(), call.getString("data", "{}")); call.resolve(); }
        catch (Exception e) { call.reject("widget"); }
    }

    @PluginMethod
    public void navBar(PluginCall call) {
        final String c = call.getString("color", "#F4F1EC");
        final Boolean lb = call.getBoolean("light", true);
        final boolean light = lb == null || lb;
        if (getActivity() == null) { call.reject("activity"); return; }
        getActivity().runOnUiThread(() -> {
            try { MainActivity.paintNav(getActivity().getWindow(), android.graphics.Color.parseColor(c), light); call.resolve(); }
            catch (Exception e) { call.reject("nav"); }
        });
    }

    @PluginMethod
    public void shareTake(PluginCall call) {
        JSObject r = new JSObject();
        if (shareText != null) { r.put("text", shareText); r.put("subject", shareSubject == null ? "" : shareSubject); }
        shareText = null; shareSubject = null;
        call.resolve(r);
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        checkShare(intent);
    }

    private void checkShare(Intent it) {
        if (it == null || !Intent.ACTION_SEND.equals(it.getAction())) return;
        String t = it.getStringExtra(Intent.EXTRA_TEXT);
        if (t == null || t.isEmpty()) return;
        shareText = t;
        shareSubject = it.getStringExtra(Intent.EXTRA_SUBJECT);
        it.setAction(Intent.ACTION_MAIN);
        JSObject o = new JSObject();
        o.put("text", t);
        notifyListeners("share", o);
    }
}
