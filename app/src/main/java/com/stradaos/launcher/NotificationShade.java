package com.stradaos.launcher;

import android.app.Activity;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.media.AudioManager;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.util.Date;
import java.util.List;

/** Launcher quick controls and notifications, arranged side by side on wide displays. */
final class NotificationShade {
    private final Activity activity;
    private final Runnable close;
    private final float density;
    private final boolean light = Main.LIGHT;
    private final int text = CarTheme.text(light);
    private final int muted = CarTheme.muted(light);
    private final int palette;
    private final int panel;
    private final int tile;
    private final int active;
    private final LinearLayout notificationRows;
    private final TextView clear;

    static FrameLayout create(Activity activity, Runnable close, int brightness, Main.IntCb setBrightness,
            Runnable navigate, Runnable launcherSettings) {
        return new NotificationShade(activity, close).build(brightness, setBrightness, navigate, launcherSettings);
    }

    private NotificationShade(Activity activity, Runnable close) {
        this.activity = activity;
        this.close = close;
        density = activity.getResources().getDisplayMetrics().density;
        palette = CarTheme.background(activity, light);
        panel = CarTheme.mix(palette, light ? Color.WHITE : Color.BLACK, light ? 0.48f : 0.26f);
        tile = CarTheme.mix(palette, Color.WHITE, light ? 0.75f : 0.13f);
        active = CarTheme.mix(panel, Main.RED, light ? 0.20f : 0.33f);
        notificationRows = column();
        clear = label("Clear all", 13, text, true);
    }

    private FrameLayout build(int brightness, Main.IntCb setBrightness, Runnable navigate, Runnable launcherSettings) {
        FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackground(CarTheme.flatPanel(0xF1000000 | (palette & 0xFFFFFF), 0));
        overlay.setClickable(true);

        android.content.res.Configuration screen = activity.getResources().getConfiguration();
        boolean wide = screen.screenWidthDp >= 640
            || (screen.screenWidthDp >= 480 && screen.screenWidthDp > screen.screenHeightDp);
        LinearLayout sheet = column();
        sheet.setPadding(dp(wide ? 24 : 14), dp(6), dp(wide ? 24 : 14), dp(12));
        overlay.addView(sheet, new FrameLayout.LayoutParams(-1, -1));

        View handle = new View(activity);
        handle.setBackground(pill(muted, 4));
        LinearLayout.LayoutParams handleSize = new LinearLayout.LayoutParams(dp(36), dp(4));
        handleSize.gravity = Gravity.CENTER_HORIZONTAL;
        sheet.addView(handle, handleSize);

        LinearLayout header = row();
        header.setPadding(dp(6), dp(4), 0, dp(2));
        TextView time = label(DateFormat.getTimeFormat(activity).format(new Date()), 29, text, true);
        header.addView(time, new LinearLayout.LayoutParams(-2, dp(52)));
        TextView date = label(DateFormat.format("EEE, MMM d", new Date()).toString(), 13, muted, false);
        date.setPadding(dp(12), 0, dp(8), 0);
        header.addView(date, new LinearLayout.LayoutParams(0, dp(52), 1));
        TextView done = button("Done");
        done.setOnClickListener(v -> close.run());
        header.addView(done, new LinearLayout.LayoutParams(dp(72), dp(48)));
        sheet.addView(header);

        LinearLayout content = wide ? row() : column();
        content.setGravity(Gravity.TOP);
        sheet.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout controls = controls(brightness, setBrightness, navigate, launcherSettings);
        ScrollView controlsScroll = new ScrollView(activity);
        controlsScroll.setClipToPadding(false);
        controlsScroll.addView(controls);
        LinearLayout.LayoutParams controlsSize = wide
            ? new LinearLayout.LayoutParams(0, -1, 1)
            : new LinearLayout.LayoutParams(-1, dp(Math.min(306, Math.max(110, screen.screenHeightDp / 2))));
        if (wide) controlsSize.rightMargin = dp(12);
        else controlsSize.bottomMargin = dp(8);
        content.addView(controlsScroll, controlsSize);

        LinearLayout notifications = notifications();
        content.addView(notifications, wide ? new LinearLayout.LayoutParams(0, -1, 1.25f)
            : new LinearLayout.LayoutParams(-1, 0, 1));
        return overlay;
    }

    private LinearLayout controls(int brightness, Main.IntCb setBrightness, Runnable navigate, Runnable launcherSettings) {
        LinearLayout group = panel();
        if (activity.getResources().getConfiguration().screenWidthDp >= 640) {
            group.addView(label("Quick controls", 17, text, true), new LinearLayout.LayoutParams(-1, dp(34)));
        }
        LinearLayout first = row(), second = row(), third = row();
        addTile(first, "wifi", "Wi-Fi", () -> open(Settings.ACTION_WIFI_SETTINGS), true, true);
        addTile(first, "bluetooth", "Bluetooth", () -> open(Settings.ACTION_BLUETOOTH_SETTINGS), true, false);
        addTile(second, "navigation", "Navigation", navigate, false, true);
        addTile(second, "settings", "Launcher settings", launcherSettings, false, false);
        addTile(third, "music_note", "Sound settings", () -> open(Settings.ACTION_SOUND_SETTINGS), false, true);
        addTile(third, "phone_android", "System settings", () -> open(Settings.ACTION_SETTINGS), false, false);
        group.addView(first);
        addControl(group, second, 5);
        addControl(group, third, 5);

        addSlider(group, "Brightness", 95, Math.max(0, brightness - 5), progress -> setBrightness.on(progress + 5));
        AudioManager audio = (AudioManager) activity.getSystemService(Activity.AUDIO_SERVICE);
        if (audio != null && !audio.isVolumeFixed()) {
            int stream = AudioManager.STREAM_MUSIC;
            addSlider(group, "Media volume", audio.getStreamMaxVolume(stream), audio.getStreamVolume(stream),
                value -> audio.setStreamVolume(stream, value, 0));
        }
        return group;
    }

    private void addControl(LinearLayout group, View control, int top) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(top);
        group.addView(control, size);
    }

    private void addSlider(LinearLayout group, String name, int max, int value, Main.IntCb onChange) {
        LinearLayout controls = row();
        controls.setMinimumHeight(dp(48));
        controls.setPadding(dp(12), 0, dp(7), 0);
        controls.setBackground(pill(tile, 18));
        TextView title = label(name, 13, text, true);
        controls.addView(title, new LinearLayout.LayoutParams(-2, -2));
        SeekBar slider = new SeekBar(activity);
        slider.setMax(max);
        slider.setProgress(value);
        slider.setContentDescription(name);
        if (Build.VERSION.SDK_INT >= 21) {
            ColorStateList tint = ColorStateList.valueOf(text);
            slider.setThumbTintList(tint);
            slider.setProgressTintList(tint);
        }
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) onChange.on(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        controls.addView(slider, new LinearLayout.LayoutParams(0, dp(48), 1));
        addControl(group, controls, 7);
    }

    private void addTile(LinearLayout parent, String asset, String title, Runnable action,
            boolean primary, boolean first) {
        LinearLayout button = row();
        button.setPadding(dp(11), 0, dp(5), 0);
        button.setBackground(pill(primary ? active : tile, primary ? 19 : 13));
        ImageView glyph = new ImageView(activity);
        try (InputStream stream = activity.getAssets().open("ic/" + asset + ".png")) {
            glyph.setImageBitmap(BitmapFactory.decodeStream(stream));
        } catch (IOException ignored) { }
        glyph.setColorFilter(text);
        button.addView(glyph, new LinearLayout.LayoutParams(dp(21), dp(21)));
        TextView name = label(title, 13, text, true);
        name.setPadding(dp(8), 0, 0, 0);
        button.addView(name, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, dp(50), 1);
        if (first) size.rightMargin = dp(5);
        parent.addView(button, size);
        button.setContentDescription(title);
        button.setOnClickListener(v -> { close.run(); action.run(); });
    }

    private LinearLayout notifications() {
        LinearLayout group = panel();
        LinearLayout header = row();
        header.addView(label("Notifications", 17, text, true), new LinearLayout.LayoutParams(0, dp(36), 1));
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(dp(12), 0, dp(12), 0);
        clear.setBackground(pill(tile, 14));
        header.addView(clear, new LinearLayout.LayoutParams(-2, dp(48)));
        group.addView(header);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.addView(notificationRows);
        group.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        List<StatusBarNotification> notes = MediaListener.snapshot();
        java.util.Collections.sort(notes, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
        showNotifications(notes);
        clear.setOnClickListener(v -> {
            for (StatusBarNotification note : notes) if (note.isClearable()) MediaListener.dismiss(note.getKey());
            java.util.Iterator<StatusBarNotification> iterator = notes.iterator();
            while (iterator.hasNext()) if (iterator.next().isClearable()) iterator.remove();
            showNotifications(notes);
        });
        return group;
    }

    private void showNotifications(List<StatusBarNotification> notes) {
        notificationRows.removeAllViews();
        boolean dismissible = false;
        for (StatusBarNotification note : notes) {
            addNotification(note, notes);
            dismissible |= note.isClearable();
        }
        clear.setVisibility(dismissible ? View.VISIBLE : View.GONE);
        if (!notes.isEmpty()) return;

        boolean connected = MediaListener.connected;
        TextView empty = label(connected ? "You’re all caught up" : "Enable notification access", 15, muted, true);
        empty.setGravity(Gravity.CENTER);
        empty.setMinimumHeight(dp(48));
        empty.setPadding(dp(8), dp(12), dp(8), dp(12));
        notificationRows.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        if (!connected) {
            empty.setBackground(pill(tile, 16));
            empty.setOnClickListener(v -> open("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        }
    }

    private void addNotification(StatusBarNotification note, List<StatusBarNotification> notes) {
        Notification notification = note.getNotification();
        CharSequence heading = notification.extras == null ? null : notification.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence body = notification.extras == null ? null : notification.extras.getCharSequence(Notification.EXTRA_TEXT);
        LinearLayout card = row();
        card.setPadding(dp(10), dp(7), dp(8), dp(7));
        card.setBackground(pill(tile, 16));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(5);
        notificationRows.addView(card, size);

        ImageView icon = new ImageView(activity);
        try { icon.setImageDrawable(activity.getPackageManager().getApplicationIcon(note.getPackageName())); }
        catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            if (Build.VERSION.SDK_INT >= 23 && notification.getSmallIcon() != null) icon.setImageIcon(notification.getSmallIcon());
        }
        card.addView(icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout copy = column();
        copy.setPadding(dp(9), 0, dp(5), 0);
        card.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView title = label(heading == null ? note.getPackageName() : heading, 14, text, true);
        title.setMaxLines(2);
        copy.addView(title);
        if (body != null) {
            TextView message = label(body, 12, muted, false);
            message.setMaxLines(2);
            copy.addView(message);
        }
        if (notification.contentIntent != null) card.setOnClickListener(v -> {
            try { notification.contentIntent.send(); close.run(); }
            catch (PendingIntent.CanceledException ignored) { }
        });
        if (note.isClearable()) {
            TextView dismiss = button("×");
            dismiss.setContentDescription("Dismiss notification");
            card.addView(dismiss, new LinearLayout.LayoutParams(dp(48), dp(48)));
            dismiss.setOnClickListener(v -> {
                MediaListener.dismiss(note.getKey());
                notes.remove(note);
                showNotifications(notes);
            });
        }
    }

    private LinearLayout panel() {
        LinearLayout group = column();
        group.setPadding(dp(10), dp(6), dp(10), dp(10));
        group.setBackground(CarTheme.flatPanel(panel, dp(20)));
        return group;
    }

    private TextView button(String title) {
        TextView button = label(title, 13, text, true);
        button.setGravity(Gravity.CENTER);
        button.setBackground(pill(tile, 19));
        return button;
    }

    private void open(String action) {
        try { activity.startActivity(new Intent(action)); }
        catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(activity, "Setting unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private Drawable pill(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView label(CharSequence value, int size, int color, boolean bold) {
        TextView label = new TextView(activity);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        if (bold) label.setTypeface(null, android.graphics.Typeface.BOLD);
        label.setGravity(Gravity.CENTER_VERTICAL);
        return label;
    }

    private int dp(int value) { return Math.round(value * density); }
}
