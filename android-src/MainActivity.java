package ua.lad.app;

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Window;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(LadNativePlugin.class);
        super.onCreate(savedInstanceState);
        try { paintNav(getWindow(), Color.parseColor("#F4F1EC"), true); } catch (Exception e) { }
    }

    /* the system navigation bar takes the app's own paper colour, so no black strip at the bottom */
    static void paintNav(Window w, int color, boolean light) {
        if (w == null) return;
        w.setNavigationBarColor(color);
        if (Build.VERSION.SDK_INT >= 28) w.setNavigationBarDividerColor(color);
        if (Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
        WindowInsetsControllerCompat ic = WindowCompat.getInsetsController(w, w.getDecorView());
        if (ic != null) ic.setAppearanceLightNavigationBars(light);
    }
}
