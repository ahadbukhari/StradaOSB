package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.Arrays;

/**
 * "Golden Gate": the map fills the screen, an app rail sits on the driver's side and a large glass panel with five tabs
 * floats over the map and can be slid out of the way. The layout is built in Main (buildGoldenGate); this file holds the
 * colors and the custom views.
 *
 * The glass is a translucent tint plus highlights, not a real blur: Android has no cheap way to blur a live map on old
 * head units.
 */
final class GoldenGate {
    private GoldenGate() { }

    static final String ID = "goldengate";

    /** Circle colors of the app rail, in slot order. */
    static final int[] APP_COLORS = {0xFF2F80ED, 0xFF27AE60, 0xFFEB5757, 0xFF9B51E0, 0xFFF2994A, 0xFF00A3A3,
        0xFFD6457A, 0xFF5B6B8C, 0xFF8A6D3B, 0xFF4C5FD5};

    static int base(boolean l) { return l ? 0xFFE4E9F1 : 0xFF0B0F16; }
    static int text(boolean l) { return l ? 0xFF111723 : 0xFFF5F8FC; }
    static int muted(boolean l) { return l ? 0xFF4C5668 : 0xC7E6EDF7; }
    static int glass(boolean l) { return l ? 0xD9F6F9FD : 0xD9131A26; }
    static int glassEdge(boolean l) { return l ? 0xE6FFFFFF : 0x59FFFFFF; }
    /** Fill of buttons that sit on the glass. */
    static int soft(boolean l) { return l ? 0x14101828 : 0x1FFFFFFF; }

    static int a(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, (int) (alpha * 255))) << 24);
    }

    /** Background seen while the map has no tiles yet, and behind the gallery thumbnail. */
    static void paint(Canvas c, float w, float h, boolean light, int accent) {
        c.drawColor(base(light));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        float span = Math.max(w, h);
        p.setShader(new RadialGradient(w * 0.12f, h * 0.05f, span * 0.7f, a(accent, light ? 0.22f : 0.30f), a(accent, 0f), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.95f, h, span * 0.75f, light ? 0x555AA9E6 : 0x442B6CB0, 0x002B6CB0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
    }

    /** 0 clear, 1 balanced, 2 tinted: how much of the map comes through (like the system slider in macOS 27). */
    static int level = 1;

    /** A small, blurred and saturated copy of the map, shared by every sheet of glass. Null until the first capture. */
    private static Bitmap frost;
    private static BitmapShader frostShader;
    private static View frostSource;
    private static int frostHash;

    static void forget() {
        frost = null;
        frostShader = null;
        frostSource = null;
        frostHash = 0;
    }

    /** Copies what {@code source} shows at 1/8 size and blurs it. Returns true if the picture changed. */
    static boolean capture(View source, int backColor) {
        int w = source.getWidth() / 8, h = source.getHeight() / 8;
        if (w < 8 || h < 8) return false;
        try {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.drawColor(backColor);
            c.scale(w / (float) source.getWidth(), h / (float) source.getHeight());
            source.draw(c);
            Mirage.boxBlur(b, 3, 3);
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            int hash = Arrays.hashCode(px);
            frostSource = source;
            if (hash == frostHash && frost != null) return false;
            frostHash = hash;
            frost = b;
            frostShader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            return true;
        } catch (Throwable e) {
            Guard.log("Golden Gate: glass capture: " + e);
            return false;
        }
    }

    /**
     * Draws frosted glass into {@code r} of {@code v}: a soft shadow, the blurred map, a tint and one fine edge that
     * catches the light at the top. The shadow falls outside the view, so its parent must not clip children.
     */
    static final class Material {
        private final float k;
        private final boolean light;
        private final Paint behind = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix m = new Matrix();
        private final RectF inner = new RectF();
        private final int[] at = new int[2], from = new int[2];
        private float shaderW = -1, shaderH = -1, shaderShine = -1;

        Material(float scale, boolean light) {
            k = scale;
            this.light = light;
            ColorMatrix sat = new ColorMatrix();
            sat.setSaturation(1.8f);
            behind.setColorFilter(new ColorMatrixColorFilter(sat));
            shadow.setStyle(Paint.Style.STROKE);
            shadow.setStrokeWidth(2.5f * scale);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(1f, scale));
        }

        void draw(Canvas c, View v, RectF r, float radius, float shine) {
            if (r.width() <= 0 || r.height() <= 0) return;
            // rings that fade outwards: a cheap soft shadow that works on every Android version
            for (int i = 1; i <= 5; i++) {
                float out = 2f * k * i;
                shadow.setColor(a(0xFF000000, (light ? 0.035f : 0.10f) * (6 - i) / 5f));
                inner.set(r.left - out, r.top - out + 3 * k, r.right + out, r.bottom + out + 3 * k);
                c.drawRoundRect(inner, radius + out, radius + out, shadow);
            }
            boolean seeThrough = frost != null && frostSource != null;
            if (seeThrough) {
                v.getLocationInWindow(at);
                frostSource.getLocationInWindow(from);
                m.setScale(frostSource.getWidth() / (float) frost.getWidth(), frostSource.getHeight() / (float) frost.getHeight());
                m.postTranslate(from[0] - at[0], from[1] - at[1]);
                frostShader.setLocalMatrix(m);
                behind.setShader(frostShader);
                c.drawRoundRect(r, radius, radius, behind);
            }
            // without a picture of the map the sheet has to be nearly solid to stay readable
            float alpha = !seeThrough ? 0.94f : level == 0 ? (light ? 0.45f : 0.45f) : level == 2 ? 0.92f : (light ? 0.70f : 0.72f);
            tint.setColor(a(light ? 0xFFFBFCFE : 0xFF262D3B, alpha));
            c.drawRoundRect(r, radius, radius, tint);
            if (r.width() != shaderW || r.height() != shaderH || shine != shaderShine) {
                shaderW = r.width(); shaderH = r.height(); shaderShine = shine;
                sheen.setShader(new LinearGradient(r.left, r.top, r.left, r.top + Math.min(r.height(), 140 * k),
                    light ? 0x40FFFFFF : 0x14FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                rim.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * (0.2f + 0.3f * shine), r.bottom,
                    light ? 0xFFFFFFFF : 0x59FFFFFF, light ? 0x1F101828 : 0x17FFFFFF, Shader.TileMode.CLAMP));
            }
            c.drawRoundRect(r, radius, radius, sheen);
            inner.set(r);
            float e = rim.getStrokeWidth() / 2;
            inner.inset(e, e);
            c.drawRoundRect(inner, radius - e, radius - e, rim);
        }
    }

    /** The row of small status items at the top of the map, on the same glass. */
    static final class Chip extends LinearLayout {
        private final Material material;
        private final float radius;
        private final RectF r = new RectF();

        Chip(Context c, float scale, float radiusDp, boolean light) {
            super(c);
            material = new Material(scale, light);
            radius = radiusDp * scale;
            setWillNotDraw(false);
        }

        @Override protected void onDraw(Canvas c) {
            r.set(0, 0, getWidth(), getHeight());
            material.draw(c, this, r, radius, 0);
        }
    }

    /** A sheet of liquid glass whose glint can move. */
    static class Glass extends FrameLayout {
        private final float radius;
        private float shine;
        private final Material material;
        private final RectF r = new RectF();

        Glass(Context c, float scale, float radiusDp, boolean light) {
            super(c);
            radius = radiusDp * scale;
            material = new Material(scale, light);
            setWillNotDraw(false);
        }

        /** 0..1: where the glint sits along the rim. */
        void setShine(float v) {
            shine = v;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            r.set(0, 0, getWidth(), getHeight());
            material.draw(c, this, r, radius, shine);
        }
    }

    interface Swipe { void onSwipe(int direction); }

    /** A glass sheet that reports horizontal swipes (+1 = next tab) without stealing taps from its buttons. */
    static final class Panel extends Glass {
        private final Swipe swipe;
        private final int slop;
        private float x0, y0;
        private boolean taken;

        Panel(Context c, float scale, float radiusDp, boolean light, Swipe swipe) {
            super(c, scale, radiusDp, light);
            this.swipe = swipe;
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                x0 = e.getX(); y0 = e.getY(); taken = false;
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float dx = Math.abs(e.getX() - x0);
                if (dx > slop * 2 && dx > Math.abs(e.getY() - y0) * 1.5f) return true;
            }
            return false;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0 = e.getX(); y0 = e.getY(); taken = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getX() - x0;
                    if (!taken && Math.abs(dx) > slop * 4) {
                        taken = true;
                        swipe.onSwipe(dx < 0 ? 1 : -1);
                    }
                    break;
                default:
            }
            return true;
        }
    }

    /**
     * Speedometer made of ticks that fill up with the speed; the white tick marks the current value. The posted limit is
     * drawn as a road sign on the right and the ticks turn red above it.
     */
    static final class Stripes extends View {
        private static final int N = 40;
        private final float k;
        private final boolean light;
        private final int accent;
        private float max = 180, speed;
        private boolean ok;
        private int limit;
        private String unit = "km/h";
        private final Material material;
        private final RectF sheet = new RectF();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);

        Stripes(Context c, float scale, boolean light, int accent) {
            super(c);
            k = scale;
            this.light = light;
            this.accent = accent;
            p.setStrokeCap(Paint.Cap.ROUND);
            t.setFakeBoldText(true);
            material = new Material(scale, light);
        }

        void set(float v, boolean fix, boolean mph, int limitShown) {
            unit = mph ? "mph" : "km/h";
            max = mph ? 120 : 180;
            if (Math.abs(v - speed) < 0.5f && fix == ok && limitShown == limit) return;
            speed = v;
            ok = fix;
            limit = limitShown;
            setContentDescription(ok ? Math.round(speed) + " " + unit : unit);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float signW = limit > 0 ? h * 0.8f : 0, left = h * 1.25f, x0 = left, x1 = w - signW - 14 * k;
            boolean over = ok && limit > 0 && speed > limit;
            sheet.set(0, 0, w, h);
            material.draw(c, this, sheet, 20 * k, 0);

            t.setTextAlign(Paint.Align.CENTER);
            t.setColor(over ? 0xFFFF5A4F : text(light));
            t.setTextSize(h * 0.48f);
            c.drawText(ok ? String.valueOf(Math.round(speed)) : "--", left / 2, h * 0.56f, t);
            t.setColor(muted(light));
            t.setTextSize(h * 0.18f);
            c.drawText(unit, left / 2, h * 0.82f, t);

            float step = (x1 - x0) / (N - 1);
            int now = ok ? Math.round(Math.max(0, Math.min(1, speed / max)) * (N - 1)) : -1;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, step * 0.45f));
            for (int i = 0; i < N; i++) {
                float x = x0 + step * i;
                boolean head = ok && i == now && speed >= 1;
                float tall = h * (head ? 0.62f : 0.26f + 0.22f * i / N);
                p.setColor(head ? (light ? 0xFF111723 : 0xFFFFFFFF) : i < now ? (over ? 0xFFFF5A4F : accent) : a(text(light), 0.2f));
                c.drawLine(x, h * 0.82f - tall, x, h * 0.82f, p);
            }

            if (limit > 0) {
                float cx = w - signW / 2 - 6 * k, cy = h / 2, r = h * 0.34f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(r * 0.18f);
                p.setColor(0xFFE0342B);
                c.drawCircle(cx, cy, r * 0.9f, p);
                t.setColor(0xFF111111);
                t.setTextSize(r * (limit >= 100 ? 0.78f : 0.95f));
                c.drawText(String.valueOf(limit), cx, cy + r * 0.33f, t);
            }
        }
    }

    /** Song progress drawn as a wave: it rolls while the music plays and stays still when paused. */
    static final class Wave extends Faro.Timeline {
        private final float k;
        private final int fill;
        private float at = -1, phase;
        private boolean playing;
        private long last;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Wave(Context c, float scale, int fill) {
            super(c, scale, 0, fill);
            k = scale;
            this.fill = fill;
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override void set(float f) {
            if (Math.abs(f - at) < 0.0005f) return;
            at = f;
            invalidate();
        }

        void setPlaying(boolean on) {
            if (playing == on) return;
            playing = on;
            last = 0;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            if (at < 0) return;
            float w = getWidth(), h = getHeight(), r = 6 * k, y = h / 2, x0 = r, x1 = w - r;
            float x = x0 + (x1 - x0) * Math.max(0, Math.min(1, at));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * k);
            p.setColor(0x55FFFFFF);
            c.drawLine(x, y, x1, y, p);
            path.reset();
            path.moveTo(x0, y);
            float amp = h * 0.28f, len = 26 * k;
            for (float i = x0; i <= x; i += 2 * k) {
                float ease = Math.min(1, Math.min(i - x0, x - i) / (12 * k));
                path.lineTo(i, y + (float) Math.sin((i / len - phase) * 2 * Math.PI) * amp * ease);
            }
            p.setColor(fill);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, r, p);
            if (playing) {
                long now = SystemClock.uptimeMillis();
                if (last != 0) phase = (phase + Math.min(100, now - last) / 1100f) % 1f;
                last = now;
                postInvalidateDelayed(50);   // 20 fps is enough and cheap on old head units
            }
        }
    }

    /** Three equalizer bars for the handle that stays behind when the panel is hidden. */
    static final class Bars extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean playing;

        Bars(Context c, int color) {
            super(c);
            p.setColor(color);
        }

        void setPlaying(boolean on) {
            if (playing == on) return;
            playing = on;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), bw = w / 5f;
            double t = SystemClock.uptimeMillis() / 160.0;
            for (int i = 0; i < 3; i++) {
                float v = playing ? 0.35f + 0.65f * (float) Math.abs(Math.sin(t + i * 1.9)) : 0.25f;
                c.drawRect(i * bw * 2, h * (1 - v), i * bw * 2 + bw, h, p);
            }
            if (playing && isShown()) postInvalidateDelayed(90);
        }
    }

    /** Gallery thumbnail: rail, glass panel and speed ticks over a map. */
    static final class Thumb extends View {
        final boolean portrait, light;
        boolean selected;
        private final float s;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Thumb(Context c, float s, boolean portrait, boolean light) {
            super(c);
            this.s = s;
            this.portrait = portrait;
            this.light = light;
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            setMeasuredDimension(w, (int) (w * (portrait ? 1.42f : 0.586f)));
        }

        private void rr(Canvas c, float l, float t, float rt, float b, float rad, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            r.set(l, t, rt, b);
            c.drawRoundRect(r, rad, rad, p);
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float u = portrait ? w : h, rad = u * 0.06f, pad = u * 0.04f;
            c.save();
            c.clipRect(0, 0, w, h);
            GoldenGate.paint(c, w, h, light, Main.RED);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u * 0.025f);
            p.setColor(a(text(light), 0.18f));
            c.drawLine(w * 0.35f, h, w * 0.7f, 0, p);
            c.drawLine(0, h * 0.3f, w, h * 0.55f, p);
            float rail = portrait ? 0 : w * 0.085f, px, py, pr, pb;
            if (portrait) {
                rr(c, 0, h * 0.9f, w, h, 0, glass(light));
                for (int i = 0; i < 6; i++) rr(c, w * (0.06f + i * 0.155f), h * 0.925f, w * (0.06f + i * 0.155f) + h * 0.05f, h * 0.975f, h * 0.03f, APP_COLORS[i]);
                px = pad; py = h * 0.45f; pr = w - pad; pb = h * 0.88f;
            } else {
                rr(c, 0, 0, rail, h, 0, glass(light));
                for (int i = 0; i < 5; i++) c.drawCircle(rail / 2, h * (0.22f + i * 0.15f), rail * 0.28f, fillOf(APP_COLORS[i]));
                px = rail + pad; py = pad; pr = w * 0.44f; pb = h - pad;
            }
            rr(c, px, py, pr, pb, rad, glass(light));
            rr(c, px + pad, py + pad * 2.4f, pr - pad, pb - (pb - py) * 0.3f, rad * 0.6f, a(Main.RED, 0.75f));
            for (int i = -1; i <= 1; i++) c.drawCircle((px + pr) / 2 + i * u * 0.13f, pb - (pb - py) * 0.11f, u * (i == 0 ? 0.045f : 0.03f), fillOf(text(light)));
            float sx = portrait ? pad : pr + pad, sb = portrait ? py - pad : h - pad, sh = u * 0.13f;
            rr(c, sx, sb - sh, w - pad, sb, sh * 0.3f, glass(light));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u * 0.012f);
            for (int i = 0; i < 18; i++) {
                float x = sx + pad + i * (w - pad - sx - pad * 2) / 17f;
                p.setColor(i < 8 ? Main.RED : a(text(light), 0.25f));
                c.drawLine(x, sb - sh * 0.7f, x, sb - sh * 0.3f, p);
            }
            c.restore();
            if (selected) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * s);
                p.setColor(Main.RED);
                r.set(1.25f * s, 1.25f * s, w - 1.25f * s, h - 1.25f * s);
                c.drawRoundRect(r, rad, rad, p);
            }
        }

        private Paint fillOf(int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            return p;
        }
    }
}
