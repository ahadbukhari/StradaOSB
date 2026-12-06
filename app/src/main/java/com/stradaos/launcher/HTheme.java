package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * "HTheme": a retro sunset. A violet sky fading to magenta at the horizon, a striped sun, and a dark perspective
 * grid below. Light mode: peach and rose.
 */
final class HTheme extends LiteTheme {
    static final String ID = "htheme";
    static final int SUN_TOP = 0xFFFFC857;
    static final int SUN_BOTTOM = 0xFFFF4F8B;
    static final int VIOLET = 0xFF8A4DFF;

    String id() { return ID; }
    String name() { return "HTheme"; }
    String desc() {
        return "A retro sunset: a violet sky fading to magenta, a striped sun on the horizon and a perspective grid below (peach and rose in light mode). Same layout as Aurora, including the map-only button.";
    }

    int base(boolean light) { return light ? 0xFFFBEADF : 0xFF120A22; }
    int glass(boolean light) { return light ? 0x99FFFFFF : 0x26FFD6F2; }
    int glassEdge(boolean light) { return light ? 0xCCFFFFFF : 0x40FF7AB8; }
    int pill(boolean light) { return light ? 0x5CC49A9A : 0xE01A1030; }
    int pillEdge(boolean light) { return light ? 0xA6FFFFFF : 0x59FF7AB8; }
    int pillIcon(boolean light) { return light ? 0xFF33202A : 0xFFFBE6F4; }
    int soft(boolean light) { return light ? 0x14000000 : 0x1AFFFFFF; }
    float mapAlpha(boolean light) { return light ? 0.70f : 0.74f; }
    int grain(boolean light) { return light ? 10 : 14; }
    int text(boolean light) { return light ? 0xFF33202A : 0xFFFCEAF5; }
    int hot(boolean light) { return SUN_TOP; }
    int cool(boolean light) { return SUN_BOTTOM; }
    int mapCard(boolean light) { return light ? 0xD6F7E4DC : 0xDB170E2B; }

    void paint(Canvas c, float w, float h, boolean light, int accent) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        float hy = h * 0.80f, big = Math.max(w, h);
        // sky: base color to violet to magenta at the horizon
        int top = base(light), mid = light ? 0xFFF8C9D4 : 0xFF3A1470, low = light ? 0xFFFFA9B8 : 0xFFB02A78;
        p.setShader(new LinearGradient(0, 0, 0, hy, new int[]{top, mid, low}, new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, hy, p);
        // ground: dark below the horizon
        p.setShader(null);
        p.setColor(light ? 0xFFF3D6CF : 0xFF0D0719);
        c.drawRect(0, hy, w, h, p);
        // sun: a gradient disc sitting on the horizon, cut by stripes that get thicker towards the bottom
        float cx = w * 0.5f, r = big * 0.17f;
        c.save();
        c.clipRect(0, 0, w, hy);
        p.setShader(new LinearGradient(0, hy - r * 2, 0, hy, a(SUN_TOP, light ? 0.75f : 0.62f), a(SUN_BOTTOM, light ? 0.75f : 0.62f), Shader.TileMode.CLAMP));
        c.drawCircle(cx, hy, r, p);
        p.setShader(null);
        p.setColor(low);
        for (int i = 0; i < 6; i++) {
            float y = hy - r * (0.62f - i * 0.1f), th = r * (0.02f + i * 0.018f);
            c.drawRect(cx - r, y, cx + r, y + th, p);
        }
        c.restore();
        // perspective grid below the horizon
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, big / 640f));
        p.setColor(a(VIOLET, light ? 0.28f : 0.34f));
        for (int i = -8; i <= 8; i++) c.drawLine(cx + i * w * 0.02f, hy, cx + i * w * 0.20f, h, p);
        for (int i = 1; i <= 5; i++) {
            float t = i / 5f, y = hy + (h - hy) * t * t;
            c.drawLine(0, y, w, y, p);
        }
        p.setStyle(Paint.Style.FILL);
        // glow along the horizon and a touch of the user's accent at the top right
        p.setShader(new LinearGradient(0, hy - h * 0.07f, 0, hy + h * 0.02f, new int[]{0, a(SUN_BOTTOM, light ? 0.35f : 0.30f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, hy - h * 0.07f, w, hy + h * 0.02f, p);
        p.setShader(new RadialGradient(w * 0.96f, 0f, big * 0.30f, new int[]{a(accent, light ? 0.20f : 0.16f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
