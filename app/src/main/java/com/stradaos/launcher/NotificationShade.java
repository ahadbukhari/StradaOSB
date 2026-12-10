package com.stradaos.launcher;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Compact, theme-matched notification panel shown over the launcher home screen. */
final class NotificationShade {
    private NotificationShade() { }
    static FrameLayout create(final Activity a, final Runnable close) {
        final float d = a.getResources().getDisplayMetrics().density;
        final FrameLayout overlay = new FrameLayout(a);
        overlay.setBackgroundColor(0xE6101218);
        overlay.setClickable(true);
        overlay.setOnClickListener(v -> close.run());
        LinearLayout sheet = new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(px(d, 22), px(d, 18), px(d, 22), px(d, 14));
        sheet.setBackgroundColor(Main.BG);
        sheet.setOnClickListener(v -> { });
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -1, Gravity.TOP);
        overlay.addView(sheet, sl);

        LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER_VERTICAL);
        TextView date = text(a, new SimpleDateFormat("EEE, MMM d  ·  h:mm a", Locale.getDefault()).format(new Date()), 19, Main.TEXT, true);
        head.addView(date, new LinearLayout.LayoutParams(0, px(d, 46), 1));
        TextView done = text(a, "DONE", 12, Main.RED, true); done.setGravity(Gravity.CENTER); done.setPadding(px(d, 12), 0, px(d, 12), 0); done.setOnClickListener(v -> close.run()); head.addView(done, new LinearLayout.LayoutParams(-2, px(d, 42)));
        sheet.addView(head);

        LinearLayout tiles = new LinearLayout(a); tiles.setOrientation(LinearLayout.HORIZONTAL); tiles.setPadding(0, px(d, 8), 0, px(d, 14));
        addTile(a, tiles, d, "Wi-Fi", Settings.ACTION_WIFI_SETTINGS);
        addTile(a, tiles, d, "Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS);
        addTile(a, tiles, d, "Sound", Settings.ACTION_SOUND_SETTINGS);
        addTile(a, tiles, d, "Settings", Settings.ACTION_SETTINGS);
        sheet.addView(tiles, new LinearLayout.LayoutParams(-1, px(d, 70)));

        LinearLayout titleRow = new LinearLayout(a); titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(a, "Notifications", 17, Main.TEXT, true); titleRow.addView(title, new LinearLayout.LayoutParams(0, px(d, 40), 1));
        TextView clear = text(a, "CLEAR ALL", 11, Main.MUTED, true); clear.setPadding(px(d, 10), 0, px(d, 8), 0); titleRow.addView(clear); sheet.addView(titleRow);
        ScrollView scroll = new ScrollView(a); LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1); sheet.addView(scroll, sp);
        LinearLayout list = new LinearLayout(a); list.setOrientation(LinearLayout.VERTICAL); scroll.addView(list);
        List<StatusBarNotification> notes = MediaListener.snapshot();
        Collections.sort(notes, new Comparator<StatusBarNotification>() { public int compare(StatusBarNotification x, StatusBarNotification y) { return Long.compare(y.getPostTime(), x.getPostTime()); } });
        if (notes.isEmpty()) {
            TextView empty = text(a, MediaListener.connected ? "You're all caught up" : "Notification access is off. Tap to open its settings.", 14, Main.MUTED, false);
            empty.setGravity(Gravity.CENTER); empty.setPadding(px(d, 12), px(d, 28), px(d, 12), px(d, 28));
            if (!MediaListener.connected) empty.setOnClickListener(v -> open(a, "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            list.addView(empty, new LinearLayout.LayoutParams(-1, px(d, 100)));
        }
        for (final StatusBarNotification sbn : notes) {
            final android.app.Notification n = sbn.getNotification();
            CharSequence t = n.extras == null ? null : n.extras.getCharSequence(android.app.Notification.EXTRA_TITLE);
            CharSequence body = n.extras == null ? null : n.extras.getCharSequence(android.app.Notification.EXTRA_TEXT);
            LinearLayout card = new LinearLayout(a); card.setGravity(Gravity.CENTER_VERTICAL); card.setPadding(px(d, 12), px(d, 8), px(d, 10), px(d, 8));
            card.setBackground(round(Main.CARD, px(d, 14))); LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.bottomMargin = px(d, 8); list.addView(card, cp);
            ImageView icon = new ImageView(a); Drawable appIcon = null; try { appIcon = a.getPackageManager().getApplicationIcon(sbn.getPackageName()); } catch (Throwable ignored) { }
            if (appIcon != null) icon.setImageDrawable(appIcon); else if (android.os.Build.VERSION.SDK_INT >= 23 && n.getSmallIcon() != null) icon.setImageIcon(n.getSmallIcon());
            card.addView(icon, new LinearLayout.LayoutParams(px(d, 34), px(d, 34)));
            LinearLayout copy = new LinearLayout(a); copy.setOrientation(LinearLayout.VERTICAL); copy.setPadding(px(d, 10), 0, px(d, 8), 0); card.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            copy.addView(text(a, t == null ? appName(a, sbn) : t.toString(), 14, Main.TEXT, true));
            if (body != null) { TextView message = text(a, body.toString(), 12, Main.SOFT, false); message.setMaxLines(2); copy.addView(message); }
            card.setOnClickListener(v -> { try { if (n.contentIntent != null) n.contentIntent.send(); close.run(); } catch (PendingIntent.CanceledException ignored) { } });
            TextView x = text(a, "×", 22, Main.MUTED, true); x.setGravity(Gravity.CENTER); card.addView(x, new LinearLayout.LayoutParams(px(d, 34), px(d, 42))); x.setOnClickListener(v -> { MediaListener.dismiss(sbn.getKey()); list.removeView(card); });
        }
        clear.setOnClickListener(v -> { for (StatusBarNotification sbn : notes) MediaListener.dismiss(sbn.getKey()); list.removeAllViews(); TextView empty = text(a, "You're all caught up", 14, Main.MUTED, false); empty.setGravity(Gravity.CENTER); list.addView(empty, new LinearLayout.LayoutParams(-1, px(d, 90))); });
        return overlay;
    }
    private static void addTile(Activity a, LinearLayout row, float d, String label, String action) {
        TextView tile = text(a, label, 12, Main.TEXT, true); tile.setGravity(Gravity.CENTER); tile.setBackground(round(Main.CARD, px(d, 13)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, px(d, 58), 1); p.rightMargin = px(d, 7); row.addView(tile, p); tile.setOnClickListener(v -> open(a, action));
    }
    private static void open(Activity a, String action) { try { a.startActivity(new Intent(action)); } catch (Throwable e) { Toast.makeText(a, "Setting unavailable", Toast.LENGTH_SHORT).show(); } }
    private static String appName(Activity a, StatusBarNotification s) { try { ApplicationInfo i = a.getPackageManager().getApplicationInfo(s.getPackageName(), 0); return a.getPackageManager().getApplicationLabel(i).toString(); } catch (Throwable e) { return s.getPackageName(); } }
    private static TextView text(Activity a, String v, int size, int color, boolean bold) { TextView t = new TextView(a); t.setText(v); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(null, 1); t.setGravity(Gravity.CENTER_VERTICAL); return t; }
    private static android.graphics.drawable.GradientDrawable round(int color, int radius) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(color); g.setCornerRadius(radius); return g; }
    private static int px(float d, int n) { return (int)(d * n + .5f); }
}
