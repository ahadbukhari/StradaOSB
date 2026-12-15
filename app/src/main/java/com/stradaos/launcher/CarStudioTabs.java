package com.stradaos.launcher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.AnimationSet;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.util.Date;

final class CarStudioTabs {
    static final int VEHICLE = 0xFF1A2631;
    static final int BAR = 0xFF434B50;
    private static final int LINK_BAR = 0xFF343A3F;
    static final int ACTIVE = 0xFF010C18;
    static final int CONTROL = 0xFF616C74;
    static final int INK = 0xFFEFF4F8;
    static final int MUTED = 0xFFB8C4CC;
    static final String EXTRA = "com.stradaos.launcher.STUDIO_TAB";
    static final String PREVIOUS_EXTRA = "com.stradaos.launcher.STUDIO_PREVIOUS_TAB";
    static final String WEATHER_EXTRA = "com.stradaos.launcher.STUDIO_WEATHER";
    enum Tab {
        DASHBOARD("Home", "directions_car", R.drawable.studio_ic_house),
        MUSIC("Music", "music_note", R.drawable.studio_ic_music),
        FILES("Files", "folder", R.drawable.studio_ic_folder),
        BROWSER("Browser", "public", R.drawable.studio_ic_globe),
        AUTO("Android Auto", "navigation", R.drawable.studio_ic_navigation),
        APPS("Apps", "apps", R.drawable.studio_ic_grid_2x2);

        final String label, icon;
        final int outlineIcon;

        Tab(String label, String icon, int outlineIcon) {
            this.label = label;
            this.icon = icon;
            this.outlineIcon = outlineIcon;
        }
    }

    interface Selection { void select(Tab tab); }

    private CarStudioTabs() { }

    static Tab requested(Intent intent) {
        return readTab(intent, EXTRA);
    }

    static Tab previous(Intent intent) {
        return readTab(intent, PREVIOUS_EXTRA);
    }

    private static Tab readTab(Intent intent, String extra) {
        String name = intent == null ? null : intent.getStringExtra(extra);
        for (Tab tab : Tab.values()) if (tab.name().equals(name)) return tab;
        return null;
    }

    static LinearLayout bar(Context context, Tab selected, Tab previous, Status status, Selection selection) {
        boolean compact = compact(context);
        AnimatedBar bar = new AnimatedBar(context, compact, selected, previous);
        bar.addView(status, new LinearLayout.LayoutParams(0, -1, compact ? 3f : 3.8f));
        status.name.setContentDescription("Abdul Ahad Bukhari, open dashboard");
        status.name.setFocusable(true);
        status.name.setSelected(selected == Tab.DASHBOARD);
        status.name.setOnClickListener(v -> selection.select(Tab.DASHBOARD));
        for (Tab tab : Tab.values()) {
            boolean active = tab == selected;
            int color = active ? ACTIVE : MUTED;
            LinearLayout button = new LinearLayout(context);
            button.setGravity(Gravity.CENTER);
            button.setOrientation(LinearLayout.VERTICAL);
            button.setSelected(active);
            button.setFocusable(true);
            button.setContentDescription(tab.label);
            button.setOnClickListener(v -> selection.select(tab));
            ImageView icon = new ImageView(context);
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                icon.setImageResource(tab.outlineIcon);
            } else try (InputStream stream = context.getAssets().open("ic/" + tab.icon + ".png")) {
                icon.setImageDrawable(Drawable.createFromStream(stream, null));
            } catch (IOException ignored) { }
            icon.setColorFilter(color);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int iconSize = dp(context, compact ? 28 : 38);
            button.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));
            TextView text = label(context, color, compact ? 10 : 13, true);
            text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            text.setText(tab == Tab.AUTO && compact ? "Auto" : tab.label);
            text.setGravity(Gravity.CENTER);
            text.setSingleLine(true);
            text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams caption = new LinearLayout.LayoutParams(-1, -2);
            caption.topMargin = dp(context, compact ? 2 : 4);
            button.addView(text, caption);
            LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(0, -1,
                tab == Tab.AUTO && !compact ? 1.25f : 1f);
            slot.setMargins(dp(context, 2), dp(context, 5), dp(context, 2), dp(context, 5));
            bar.addView(button, slot);
            bar.buttons[tab.ordinal()] = button;
        }
        return bar;
    }

    private static final class AnimatedBar extends LinearLayout {
        private final LinearLayout[] buttons = new LinearLayout[Tab.values().length];
        private final RectF tile = new RectF();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius;
        private final Tab selected;
        private Tab previous;
        private ValueAnimator animator;

        AnimatedBar(Context context, boolean compact, Tab selected, Tab previous) {
            super(context);
            this.selected = selected;
            this.previous = previous;
            radius = dp(context, compact ? 12 : 19);
            paint.setColor(0xFFF7F9FA);
            setBackgroundColor(LINK_BAR);
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            if (!changed && previous == null && !tile.isEmpty()) return;
            View destination = buttons[selected.ordinal()];
            if (destination.getWidth() == 0) return;
            View origin = previous == null ? destination : buttons[previous.ordinal()];
            previous = null;
            if (animator != null && animator.isRunning()) animator.cancel();
            if (origin == destination) {
                paintTile(destination, destination, 1f);
                return;
            }
            paintTile(origin, destination, 0f);
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(320);
            animator.setInterpolator(new OvershootInterpolator(0.72f));
            animator.addUpdateListener(animation ->
                paintTile(origin, destination, (Float) animation.getAnimatedValue()));
            animator.start();
        }

        private void paintTile(View origin, View destination, float position) {
            tile.set(
                origin.getLeft() + (destination.getLeft() - origin.getLeft()) * position,
                destination.getTop(),
                origin.getRight() + (destination.getRight() - origin.getRight()) * position,
                destination.getBottom());
            for (LinearLayout button : buttons) {
                float center = (button.getLeft() + button.getRight()) / 2f;
                int color = center >= tile.left && center <= tile.right ? ACTIVE : MUTED;
                TextView caption = (TextView) button.getChildAt(1);
                if (caption.getCurrentTextColor() == color) continue;
                caption.setTextColor(color);
                ((ImageView) button.getChildAt(0)).setColorFilter(color);
            }
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            canvas.drawRoundRect(tile, radius, radius, paint);
            super.dispatchDraw(canvas);
        }

        @Override protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            super.onDetachedFromWindow();
        }
    }

    static void animateContent(View content, Tab previous, Tab selected) {
        if (previous == null || previous == selected) return;
        if (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return;
        int distance = dp(content.getContext(), 24);
        if (selected.ordinal() < previous.ordinal()) distance = -distance;
        if (android.os.Build.VERSION.SDK_INT >= 17
            && content.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) distance = -distance;
        AnimationSet transition = new AnimationSet(true);
        transition.addAnimation(new TranslateAnimation(distance, 0, 0, 0));
        transition.addAnimation(new AlphaAnimation(0.52f, 1f));
        transition.setInterpolator(new DecelerateInterpolator(1.35f));
        transition.setDuration(290);
        content.startAnimation(transition);
    }

    static void setUtilityContent(Activity activity, LinearLayout content, Tab selected) {
        if (requested(activity.getIntent()) != selected) {
            activity.setContentView(content);
            return;
        }
        LinearLayout shell = new LinearLayout(activity);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        Status status = new Status(activity);
        status.update(activity.getIntent().getStringExtra(WEATHER_EXTRA));
        shell.addView(bar(activity, selected, previous(activity.getIntent()), status, tab -> {
            if (tab != selected) activity.startActivity(new Intent(activity, Main.class)
                .putExtra(EXTRA, tab.name())
                .putExtra(PREVIOUS_EXTRA, selected.name()));
        }), new LinearLayout.LayoutParams(-1, barHeightPx(activity)));
        activity.setContentView(shell);
        animateContent(content, previous(activity.getIntent()), selected);
    }

    static final class Status extends LinearLayout {
        private final TextView name;
        private final TextView date, clock;
        private final TextView weather;

        Status(Context context) {
            super(context);
            boolean compact = compact(context);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(context, compact ? 6 : 16), 0, dp(context, 3), 0);
            name = label(context, INK, compact ? 13 : 22, true);
            name.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            name.setText("Abdul Ahad\nBukhari");
            name.setMaxLines(2);
            name.setGravity(Gravity.CENTER_VERTICAL);
            addView(name, new LayoutParams(0, -1, compact ? 1.25f : 1.45f));

            LinearLayout dateTime = new LinearLayout(context);
            dateTime.setOrientation(VERTICAL);
            date = label(context, MUTED, compact ? 9 : 13, false);
            date.setSingleLine(true);
            dateTime.addView(date, new LayoutParams(-1, -2));
            clock = label(context, INK, compact ? 13 : 21, true);
            clock.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            clock.setSingleLine(true);
            if (android.os.Build.VERSION.SDK_INT >= 21) clock.setFontFeatureSettings("tnum");
            dateTime.addView(clock, new LayoutParams(-1, -2));
            LinearLayout details = new LinearLayout(context);
            details.setGravity(Gravity.CENTER_VERTICAL);
            details.setOrientation(compact ? VERTICAL : HORIZONTAL);
            addView(details, new LayoutParams(0, -1, compact ? 1f : 2f));
            details.addView(dateTime, compact ? new LayoutParams(-1, -2) : new LayoutParams(0, -2, 1.35f));

            weather = label(context, MUTED, compact ? 9 : 14, true);
            weather.setSingleLine(true);
            details.addView(weather, compact ? new LayoutParams(-1, -2) : new LayoutParams(0, -2, 1f));
        }

        void update(String temperature) {
            Context context = getContext();
            String preference = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
                .getString("clock", "auto");
            boolean use24 = "24".equals(preference) || ("auto".equals(preference)
                && android.text.format.DateFormat.is24HourFormat(context));
            Date now = new Date();
            date.setText(I18n.sdf("EEE, d MMM").format(now));
            clock.setText(I18n.sdf(use24 ? "HH:mm" : "h:mm a").format(now));
            weather.setText(temperature);
            weather.setVisibility(temperature == null ? GONE : VISIBLE);
        }
    }

    private static boolean compact(Context context) {
        return context.getResources().getConfiguration().screenWidthDp < 830;
    }

    private static TextView label(Context context, int color, int size, boolean bold) {
        TextView text = new TextView(context);
        text.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        if (android.os.Build.VERSION.SDK_INT >= 21) text.setLetterSpacing(0.02f);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setIncludeFontPadding(false);
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return text;
    }

    static Drawable utilitySurface(Context context, int fill, int radius, int outline) {
        android.graphics.drawable.GradientDrawable surface = new android.graphics.drawable.GradientDrawable();
        surface.setColor(fill);
        surface.setCornerRadius(dp(context, radius));
        if (outline != 0) surface.setStroke(dp(context, 1), outline);
        return surface;
    }

    static int barHeightPx(Context context) {
        return dp(context, compact(context) ? 72 : 90);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
