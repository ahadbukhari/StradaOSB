package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Base class for StradaOSB's own themes. A "lite" theme reuses Aurora's layout (header, full-width map, pill dock)
 * and only defines its palette and how its background is painted. Everything is drawn in code, once, at half
 * resolution (see Prem.background), so there are no real-time blurs.
 *
 * To add a theme: subclass this, add an instance to {@link #ALL}. Prem and Main pick it up from there.
 */
abstract class LiteTheme {
    /** All of StradaOSB's own themes, in gallery order. */
    static final LiteTheme[] ALL = {new Nocturne(), new Bukhari(), new TTheme(), new HTheme(), new ATheme()};

    static LiteTheme byId(String id) {
        if (id != null) for (LiteTheme t : ALL) if (t.id().equals(id)) return t;
        return null;
    }

    /** True if this theme uses Cobalto's three-column layout instead of Aurora's (a free upstream layout). */
    boolean usesCobalto() { return false; }

    abstract String id();
    abstract String name();
    abstract String desc();

    abstract int base(boolean light);
    abstract int glass(boolean light);
    abstract int glassEdge(boolean light);
    abstract int pill(boolean light);
    abstract int pillEdge(boolean light);
    abstract int pillIcon(boolean light);
    abstract int soft(boolean light);
    abstract float mapAlpha(boolean light);
    abstract int grain(boolean light);
    /** Text color used in the gallery thumbnail. */
    abstract int text(boolean light);
    /** Two highlight colors used in the thumbnail (date, route line, etc.). */
    abstract int hot(boolean light);
    abstract int cool(boolean light);
    /** Fill of the map card in the thumbnail. */
    abstract int mapCard(boolean light);

    /** Paints the background into c (w x h px). */
    abstract void paint(Canvas c, float w, float h, boolean light, int accent);

    static int a(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, (int) (alpha * 255))) << 24);
    }

    /** Thumbnail for the Personalization gallery (same proportions as the other themes). */
    static final class Thumb extends View {
        final LiteTheme t;
        final boolean portrait, light;
        boolean selected;
        private final float s;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private Bitmap bg;

        Thumb(Context c, float s, boolean portrait, boolean light, LiteTheme t) {
            super(c);
            this.s = s;
            this.portrait = portrait;
            this.light = light;
            this.t = t;
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            setMeasuredDimension(w, (int) (w * (portrait ? 1.42f : 0.586f)));
        }

        private void rr(Canvas c, float l, float tp, float rt, float b, float rad, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(color);
            r.set(l, tp, rt, b);
            c.drawRoundRect(r, rad, rad, p);
        }

        private void card(Canvas c, float l, float tp, float rt, float b, float rad) {
            rr(c, l, tp, rt, b, rad, t.glass(light));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, s * 0.8f));
            p.setColor(t.glassEdge(light));
            r.set(l, tp, rt, b);
            c.drawRoundRect(r, rad, rad, p);
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float u = portrait ? w : h, rad = u * 0.06f;
            if (bg == null || bg.getWidth() != w || bg.getHeight() != h) {
                try {
                    bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    t.paint(new Canvas(bg), w, h, light, Main.RED);
                } catch (Throwable e) { bg = null; }
            }
            r.set(0, 0, w, h);
            if (bg != null) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new BitmapShader(bg, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
                c.drawRoundRect(r, rad, rad, p);
                p.setShader(null);
            } else rr(c, 0, 0, w, h, rad, t.base(light));

            int text = t.text(light);
            float pad = w * 0.035f, gap = u * 0.02f, cw = w - 2 * pad, crad = u * 0.04f;
            float pillH = portrait ? w * 0.09f : h * 0.11f, pillY = h - pad - pillH;
            // large clock with the date in the highlight color
            float top = h * 0.05f, th = u * 0.07f;
            rr(c, pad, top, pad + cw * 0.34f, top + th, th * 0.3f, a(text, 0.92f));
            rr(c, pad, top + th * 1.35f, pad + cw * 0.22f, top + th * 1.75f, th * 0.2f, a(t.hot(light), 0.95f));
            if (t.usesCobalto()) { cobaltoBody(c, pad, top, th, cw, gap, crad, pillY, u); drawDock(c, w, cw, pillY, pillH); drawSelected(c, w, h, rad); return; }
            // two cards on top and the map below
            float cy = top + th * 2.3f, ch = h * (portrait ? 0.14f : 0.2f), cwid = (cw - gap) / 2;
            card(c, pad, cy, pad + cwid, cy + ch, crad);
            card(c, pad + cwid + gap, cy, pad + cw, cy + ch, crad);
            rr(c, pad + cwid * 0.12f, cy + ch * 0.3f, pad + cwid * 0.7f, cy + ch * 0.45f, ch * 0.07f, a(text, 0.85f));
            rr(c, pad + cwid + gap + cwid * 0.12f, cy + ch * 0.3f, pad + cwid + gap + cwid * 0.5f, cy + ch * 0.45f, ch * 0.07f, a(t.cool(light), 0.95f));
            float my = cy + ch + gap;
            rr(c, pad, my, pad + cw, pillY - gap, crad, t.mapCard(light));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, u * 0.024f));
            p.setColor(a(t.cool(light), 0.9f));
            c.drawLine(pad + cw * 0.2f, pillY - gap - u * 0.02f, pad + cw * 0.75f, my + u * 0.02f, p);
            drawDock(c, w, cw, pillY, pillH);
            drawSelected(c, w, h, rad);
        }

        /** Cobalto-style arrangement: the map fills the top, with the vehicle and player cards below it. */
        private void cobaltoBody(Canvas c, float pad, float top, float th, float cw, float gap, float crad, float pillY, float u) {
            float mapB = top + (pillY - top) * 0.58f;
            rr(c, pad, top, pad + cw, mapB, crad, t.mapCard(light));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, u * 0.024f));
            p.setColor(a(t.cool(light), 0.9f));
            c.drawLine(pad + cw * 0.2f, mapB - u * 0.03f, pad + cw * 0.75f, top + u * 0.03f, p);
            // clock over the map
            rr(c, pad + cw * 0.04f, top + th * 0.4f, pad + cw * 0.34f, top + th * 1.3f, th * 0.3f, a(t.text(light), 0.92f));
            rr(c, pad + cw * 0.04f, top + th * 1.6f, pad + cw * 0.2f, top + th * 2.0f, th * 0.2f, a(t.hot(light), 0.95f));
            // two cards under the map: vehicle (left) and player with a round cover (right)
            float cy = mapB + gap, cwid = (cw - gap) / 2, ch = pillY - gap - cy;
            card(c, pad, cy, pad + cwid, cy + ch, crad);
            card(c, pad + cwid + gap, cy, pad + cw, cy + ch, crad);
            rr(c, pad + cwid * 0.12f, cy + ch * 0.25f, pad + cwid * 0.6f, cy + ch * 0.42f, ch * 0.06f, a(t.text(light), 0.85f));
            p.setStyle(Paint.Style.FILL);
            p.setColor(a(t.cool(light), 0.95f));
            c.drawCircle(pad + cwid + gap + cwid * 0.5f, cy + ch * 0.45f, Math.min(cwid, ch) * 0.26f, p);
        }

        private void drawDock(Canvas c, int w, float cw, float pillY, float pillH) {
            float pw = cw * (portrait ? 0.78f : 0.52f), px = (w - pw) / 2;
            rr(c, px, pillY, px + pw, pillY + pillH, pillH / 2, t.pill(light));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, s * 0.8f));
            p.setColor(t.pillEdge(light));
            r.set(px, pillY, px + pw, pillY + pillH);
            c.drawRoundRect(r, pillH / 2, pillH / 2, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(a(t.pillIcon(light), 0.9f));
            for (int i = 0; i < 7; i++) c.drawCircle(px + pw * (i + 0.5f) / 7f, pillY + pillH / 2, pillH * 0.16f, p);
        }

        private void drawSelected(Canvas c, int w, int h, float rad) {
            if (!selected) return;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * s);
            p.setColor(Main.RED);
            r.set(1.25f * s, 1.25f * s, w - 1.25f * s, h - 1.25f * s);
            c.drawRoundRect(r, rad, rad, p);
        }
    }
}
