package com.stradaos.launcher;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Music widget with tabs (Android 5+). One tab per source: Bluetooth, the default music app, and any apps the user
 * adds with the "+" tab. Tapping a tab shows that app's track and controls it without opening it: through its media
 * session when it has one, or with a media-button broadcast addressed only to that app when it has none yet.
 *
 * It talks to the system's media sessions directly (same notification-access permission as MediaWatcher), so it is
 * independent of the home screen's other player pipeline.
 */
final class MusicTabs extends FrameLayout {
    private static final String KEY_EXTRA = "mtabs_extra", KEY_SEL = "mtabs_sel";
    static final String BT = "bt", DEFAULT = "def";

    private final float s;
    private final int text, muted, accent, soft;
    private final SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ComponentName listener;
    private final LinearLayout tabRow;
    private final ImageView art;
    private final TextView titleTv, artistTv;
    private final Icon prevB, playB, nextB;
    private final View progress;
    private MediaSessionManager msm;
    private MediaController current;
    private String selected;
    private boolean denied;

    MusicTabs(Context c, float s, int text, int muted, int accent, int soft) {
        super(c);
        this.s = s;
        this.text = text;
        this.muted = muted;
        this.accent = accent;
        this.soft = soft;
        prefs = c.getSharedPreferences("launcher", 0);
        listener = new ComponentName(c, MediaListener.class);
        selected = prefs.getString(KEY_SEL, DEFAULT);

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(10), dp(8), dp(10), dp(6));
        addView(root, new LayoutParams(-1, -1));

        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        tabRow = new LinearLayout(c);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(tabRow, new LayoutParams(-2, -2));
        root.addView(hs, new LinearLayout.LayoutParams(-1, dp(28)));

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setBackground(rounded(soft, 10));
        art.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(10)); }
        });
        art.setClipToOutline(true);
        row.addView(art, new LinearLayout.LayoutParams(dp(50), dp(50)));
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        titleTv = label(14, text, true);
        artistTv = label(11, muted, false);
        texts.addView(titleTv);
        texts.addView(artistTv);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
        tl.leftMargin = dp(10);
        row.addView(texts, tl);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, 0, 1f);
        rl.topMargin = dp(6);
        root.addView(row, rl);

        LinearLayout ctl = new LinearLayout(c);
        ctl.setGravity(Gravity.CENTER);
        prevB = new Icon(c, 0, text);
        playB = new Icon(c, 1, 0xFFFFFFFF);
        nextB = new Icon(c, 3, text);
        prevB.setBackground(rounded(soft, 18));
        nextB.setBackground(rounded(soft, 18));
        playB.setBackground(rounded(accent, 20));
        ctl.addView(prevB, ctlLp(36, 14));
        ctl.addView(playB, ctlLp(40, 14));
        ctl.addView(nextB, ctlLp(36, 0));
        root.addView(ctl, new LinearLayout.LayoutParams(-1, dp(42)));

        progress = new View(c);
        progress.setBackground(rounded(accent, 2));
        FrameLayout bar = new FrameLayout(c);
        bar.setBackground(rounded(soft, 2));
        bar.addView(progress, new LayoutParams(0, -1));
        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(3)));

        prevB.setOnClickListener(new OnClickListener() { public void onClick(View v) { command(KeyEvent.KEYCODE_MEDIA_PREVIOUS); } });
        nextB.setOnClickListener(new OnClickListener() { public void onClick(View v) { command(KeyEvent.KEYCODE_MEDIA_NEXT); } });
        playB.setOnClickListener(new OnClickListener() { public void onClick(View v) { command(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); } });
        texts.setOnClickListener(new OnClickListener() { public void onClick(View v) { if (denied) openAccess(); } });

        rebuildTabs();
    }

    // ── helpers ──

    private int dp(float v) { return Math.round(v * s); }

    private GradientDrawable rounded(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        return d;
    }

    private TextView label(float size, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s);
        t.setTextColor(color);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams ctlLp(int size, int rightMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(size), dp(size));
        lp.rightMargin = dp(rightMargin);
        return lp;
    }

    /** Play/pause/previous/next glyphs drawn in code (no image assets needed). */
    static final class Icon extends View {
        int kind;   // 0 previous, 1 play, 2 pause, 3 next
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Icon(Context c, int kind, int color) {
            super(c);
            this.kind = kind;
            p.setColor(color);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), u = Math.min(w, h) * 0.26f, cx = w / 2, cy = h / 2;
            path.reset();
            if (kind == 1) {
                path.moveTo(cx - u * 0.7f, cy - u); path.lineTo(cx + u * 1.0f, cy); path.lineTo(cx - u * 0.7f, cy + u); path.close();
            } else if (kind == 2) {
                path.addRect(cx - u * 0.9f, cy - u, cx - u * 0.25f, cy + u, Path.Direction.CW);
                path.addRect(cx + u * 0.25f, cy - u, cx + u * 0.9f, cy + u, Path.Direction.CW);
            } else if (kind == 3) {
                path.moveTo(cx - u * 0.9f, cy - u); path.lineTo(cx + u * 0.5f, cy); path.lineTo(cx - u * 0.9f, cy + u); path.close();
                path.addRect(cx + u * 0.6f, cy - u, cx + u * 1.0f, cy + u, Path.Direction.CW);
            } else {
                path.moveTo(cx + u * 0.9f, cy - u); path.lineTo(cx - u * 0.5f, cy); path.lineTo(cx + u * 0.9f, cy + u); path.close();
                path.addRect(cx - u * 1.0f, cy - u, cx - u * 0.6f, cy + u, Path.Direction.CW);
            }
            c.drawPath(path, p);
        }
    }

    // ── tabs ──

    private List<String> extras() {
        List<String> l = new ArrayList<String>();
        String raw = prefs.getString(KEY_EXTRA, "");
        for (String x : raw.split(",")) if (x.length() > 0 && !l.contains(x)) l.add(x);
        return l;
    }

    private void saveExtras(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String x : l) { if (sb.length() > 0) sb.append(','); sb.append(x); }
        prefs.edit().putString(KEY_EXTRA, sb.toString()).apply();
    }

    private String appLabel(String pkg) {
        try {
            PackageManager pm = getContext().getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Throwable e) { return pkg; }
    }

    private void rebuildTabs() {
        tabRow.removeAllViews();
        addChip("Bluetooth", BT, false);
        addChip("Default", DEFAULT, false);
        for (String pkg : extras()) addChip(appLabel(pkg), pkg, true);
        TextView plus = chip("+", false);
        plus.setOnClickListener(new OnClickListener() { public void onClick(View v) { pickApp(); } });
        tabRow.addView(plus, chipLp());
    }

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -1);
        lp.rightMargin = dp(6);
        return lp;
    }

    private TextView chip(String label, boolean on) {
        TextView t = label(11.5f, on ? 0xFFFFFFFF : text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), 0, dp(12), 0);
        t.setBackground(rounded(on ? accent : soft, 14));
        t.setText(label);
        return t;
    }

    private void addChip(String label, final String id, boolean removable) {
        TextView t = chip(label, id.equals(selected));
        t.setOnClickListener(new OnClickListener() { public void onClick(View v) { select(id); } });
        if (removable) t.setOnLongClickListener(new OnLongClickListener() {
            public boolean onLongClick(View v) { confirmRemove(id); return true; }
        });
        tabRow.addView(t, chipLp());
    }

    private void select(String id) {
        selected = id;
        prefs.edit().putString(KEY_SEL, id).apply();
        rebuildTabs();
        refresh();
    }

    private void confirmRemove(final String pkg) {
        new AlertDialog.Builder(getContext()).setTitle("Remove " + appLabel(pkg) + "?")
            .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    List<String> l = extras();
                    l.remove(pkg);
                    saveExtras(l);
                    if (pkg.equals(selected)) selected = DEFAULT;
                    prefs.edit().putString(KEY_SEL, selected).apply();
                    rebuildTabs();
                    refresh();
                }
            }).setNegativeButton("Cancel", null).show();
    }

    /** Apps that can be controlled with media buttons (they register a media-button receiver), minus those already listed. */
    private void pickApp() {
        PackageManager pm = getContext().getPackageManager();
        List<String> have = extras();
        final List<String> pkgs = new ArrayList<String>();
        final List<String> names = new ArrayList<String>();
        try {
            for (ResolveInfo ri : pm.queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON), 0)) {
                String p = ri.activityInfo.packageName;
                if (p.equals(getContext().getPackageName()) || have.contains(p) || pkgs.contains(p) || isBluetooth(p)) continue;
                pkgs.add(p);
            }
        } catch (Throwable ignored) { }
        try {
            List<MediaController> l = msm != null ? msm.getActiveSessions(listener) : null;
            if (l != null) for (MediaController m : l) {
                String p = m.getPackageName();
                if (!have.contains(p) && !pkgs.contains(p) && !isBluetooth(p) && !p.equals(getContext().getPackageName())) pkgs.add(p);
            }
        } catch (Throwable ignored) { }
        final List<String> order = new ArrayList<String>();
        final List<String[]> pairs = new ArrayList<String[]>();
        for (String p : pkgs) pairs.add(new String[]{appLabel(p), p});
        Collections.sort(pairs, new java.util.Comparator<String[]>() {
            public int compare(String[] a, String[] b) { return a[0].compareToIgnoreCase(b[0]); }
        });
        for (String[] pr : pairs) { names.add(pr[0]); order.add(pr[1]); }
        if (names.isEmpty()) {
            new AlertDialog.Builder(getContext()).setTitle("Add an app")
                .setMessage("No other media apps found. Install one (for example Spotify or a local music player) and it will show up here.")
                .setPositiveButton("OK", null).show();
            return;
        }
        new AlertDialog.Builder(getContext()).setTitle("Add an app")
            .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    List<String> l = extras();
                    l.add(order.get(which));
                    saveExtras(l);
                    select(order.get(which));
                }
            }).setNegativeButton("Cancel", null).show();
    }

    // ── sessions ──

    static boolean isBluetooth(String pkg) { return pkg != null && pkg.toLowerCase().contains("bluetooth"); }

    private String defaultMusicPkg() {
        PackageManager pm = getContext().getPackageManager();
        String pref = prefs.getString("music_app", null);   // the home screen's "preferred music app"
        if (pref != null && pref.indexOf('.') > 0) return pref;
        try {
            Intent i = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC);
            ResolveInfo ri = pm.resolveActivity(i, 0);
            if (ri != null && ri.activityInfo != null && !"android".equals(ri.activityInfo.packageName)) return ri.activityInfo.packageName;
        } catch (Throwable ignored) { }
        return null;
    }

    private static boolean playing(MediaController m) {
        try {
            PlaybackState st = m.getPlaybackState();
            return st != null && (st.getState() == PlaybackState.STATE_PLAYING || st.getState() == PlaybackState.STATE_BUFFERING);
        } catch (Throwable e) { return false; }
    }

    private List<MediaController> sessions() {
        denied = false;
        try {
            if (msm == null) msm = (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> l = msm.getActiveSessions(listener);
            List<MediaController> others = new ArrayList<MediaController>();
            if (l != null) for (MediaController m : l)
                if (!getContext().getPackageName().equals(m.getPackageName())) others.add(m);
            return others;
        } catch (SecurityException e) {
            denied = true;   // notification access is off
            return new ArrayList<MediaController>();
        } catch (Throwable e) {
            return new ArrayList<MediaController>();
        }
    }

    private MediaController resolve() {
        List<MediaController> l = sessions();
        if (BT.equals(selected)) {
            for (MediaController m : l) if (isBluetooth(m.getPackageName())) return m;
            return null;
        }
        if (DEFAULT.equals(selected)) {
            String pkg = defaultMusicPkg();
            if (pkg != null) for (MediaController m : l) if (pkg.equals(m.getPackageName())) return m;
            for (MediaController m : l) if (!isBluetooth(m.getPackageName()) && playing(m)) return m;
            for (MediaController m : l) if (!isBluetooth(m.getPackageName())) return m;
            return null;
        }
        for (MediaController m : l) if (selected.equals(m.getPackageName())) return m;
        return null;
    }

    /** The package a tab stands for when it has no session (null for Bluetooth). */
    private String tabPackage() {
        if (BT.equals(selected)) return null;
        if (DEFAULT.equals(selected)) return defaultMusicPkg();
        return selected;
    }

    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { render(); }
        @Override public void onPlaybackStateChanged(PlaybackState st) { render(); }
        @Override public void onSessionDestroyed() { refresh(); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsCb = new MediaSessionManager.OnActiveSessionsChangedListener() {
        @Override public void onActiveSessionsChanged(List<MediaController> list) { refresh(); }
    };

    private void refresh() {
        MediaController next = resolve();
        boolean same = next != null && current != null && next.getSessionToken().equals(current.getSessionToken());
        if (!same) {
            if (current != null) try { current.unregisterCallback(cb); } catch (Throwable ignored) { }
            current = next;
            if (current != null) try { current.registerCallback(cb, ui); } catch (Throwable ignored) { }
        }
        render();
    }

    // ── controls ──

    private void command(int code) {
        MediaController c = current;
        if (c != null) {
            try {
                MediaController.TransportControls tc = c.getTransportControls();
                if (code == KeyEvent.KEYCODE_MEDIA_NEXT) tc.skipToNext();
                else if (code == KeyEvent.KEYCODE_MEDIA_PREVIOUS) tc.skipToPrevious();
                else if (playing(c)) tc.pause(); else tc.play();
                return;
            } catch (Throwable ignored) { }
        }
        // no session yet: ask the app itself, without opening it (a media-button broadcast addressed to its package)
        String pkg = tabPackage();
        if (pkg == null) return;
        int key = code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ? KeyEvent.KEYCODE_MEDIA_PLAY : code;
        for (int a = 0; a < 2; a++) {
            Intent i = new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg);
            i.putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(a == 0 ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, key));
            try { getContext().sendBroadcast(i); } catch (Throwable ignored) { }
        }
        ui.postDelayed(new Runnable() { public void run() { refresh(); } }, 800);
    }

    private void openAccess() {
        try {
            getContext().startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) { }
    }

    // ── drawing the current state ──

    private void render() {
        String title, artist;
        Bitmap bmp = null;
        boolean on = false;
        float frac = 0;
        if (current != null) {
            MediaMetadata m = null;
            try { m = current.getMetadata(); } catch (Throwable ignored) { }
            title = m != null ? m.getString(MediaMetadata.METADATA_KEY_TITLE) : null;
            if (title == null && m != null) title = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            artist = m != null ? m.getString(MediaMetadata.METADATA_KEY_ARTIST) : null;
            if (artist == null && m != null) artist = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
            if (title == null) title = appLabel(current.getPackageName());
            if (artist == null) artist = appLabel(current.getPackageName());
            if (m != null) {
                bmp = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (bmp == null) bmp = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (bmp == null) bmp = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                long d = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                PlaybackState st = current.getPlaybackState();
                if (d > 0 && st != null && st.getPosition() >= 0) {
                    long pos = st.getPosition();
                    if (playing(current) && st.getLastPositionUpdateTime() > 0)
                        pos += (long) ((SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime()) * st.getPlaybackSpeed());
                    frac = Math.max(0f, Math.min(1f, pos / (float) d));
                }
            }
            on = playing(current);
        } else if (denied) {
            title = "Allow notification access";
            artist = "Tap here to let B Launcher see your media apps";
        } else if (BT.equals(selected)) {
            title = "No Bluetooth player";
            artist = "Connect a phone and start playing";
        } else {
            String pkg = tabPackage();
            title = pkg != null ? appLabel(pkg) : "No music app found";
            artist = pkg != null ? "Press play to start it, no need to open it" : "Add one with the + tab";
        }
        titleTv.setText(title);
        artistTv.setText(artist);
        if (bmp != null) art.setImageBitmap(bmp);
        else {
            String pkg = current != null ? current.getPackageName() : tabPackage();
            Drawable ic = null;
            try { if (pkg != null) ic = getContext().getPackageManager().getApplicationIcon(pkg); } catch (Throwable ignored) { }
            art.setImageDrawable(ic);
        }
        playB.kind = on ? 2 : 1;
        playB.invalidate();
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) progress.getLayoutParams();
        View bar = (View) progress.getParent();
        lp.width = (int) (bar.getWidth() * frac);
        progress.setLayoutParams(lp);
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (denied) {
                // notification access was missing: check again, and subscribe to session changes once it is granted
                refresh();
                if (!denied) registerSessions();
            } else if (current != null && playing(current)) render();
            ui.postDelayed(this, 1000);
        }
    };

    private void registerSessions() {
        try {
            if (msm == null) msm = (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
            msm.removeOnActiveSessionsChangedListener(sessionsCb);
            msm.addOnActiveSessionsChangedListener(sessionsCb, listener);
        } catch (Throwable ignored) { }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        registerSessions();
        refresh();
        ui.postDelayed(tick, 1000);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        ui.removeCallbacks(tick);
        try { if (msm != null) msm.removeOnActiveSessionsChangedListener(sessionsCb); } catch (Throwable ignored) { }
        if (current != null) try { current.unregisterCallback(cb); } catch (Throwable ignored) { }
        current = null;
    }
}
