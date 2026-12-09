package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/** Opens the selected home at boot, with a delayed recovery for units that start their factory menu late. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !"QUICKBOOT_POWERON".equals(action)
                && !"com.htc.intent.action.QUICKBOOT_POWERON".equals(action)) return;
        Context app = context.getApplicationContext();
        boolean optedIn = app.getSharedPreferences("launcher", 0).getBoolean("boot_open", false);
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo selected = app.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        boolean defaultHome = selected != null && selected.activityInfo != null
            && app.getPackageName().equals(selected.activityInfo.packageName);
        if (!optedIn && !defaultHome) return;
        if (Build.VERSION.SDK_INT >= 29 && !Modern.canOverlay(app)) return;
        if (!optedIn) {
            open(app);
            return;
        }
        PendingResult pending = goAsync();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try { open(app); }
            finally { pending.finish(); }
        }, 5000);
    }

    private static void open(Context app) {
        try {
            app.startActivity(new Intent(app, Main.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        } catch (RuntimeException ignored) { }
    }
}
