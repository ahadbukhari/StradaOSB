package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * "TTheme": a topographic map. Deep navy-slate with wobbly contour lines around two "peaks" and a cyan glow.
 * Light mode: pale survey paper with blue-gray contours.
 */
final class TTheme extends LiteTheme {
    static final String ID = "ttheme";
    static final int CYAN = 0xFF3CC8E8;
    static final int ORANGE = 0xFFFF8A3D;

    String id() { return ID; }
    String name() { return "TTheme"; }
    String desc() {
        return "A topographic map look: deep navy with contour lines rippling around two peaks and a cyan glow (pale survey paper in light mode). Same layout as Aurora, including the map-only button.";
    }

    int base(boolean light) { return light ? 0xFFE8EEF1 : 0xFF08121D; }
    int glass(boolean light) { return light ? 0x99FFFFFF : 0x22A9E4FF; }
    int glassEdge(boolean light) { return light ? 0xCCFFFFFF : 0x383CC8E8; }
    int pill(boolean light) { return light ? 0x5C8FA3B2 : 0xE00B1A29; }
    int pillEdge(boolean light) { return light ? 0xA6FFFFFF : 0x4D3CC8E8; }
    int pillIcon(boolean light) { return light ? 0xFF14222E : 0xFFE3F3FA; }
    int soft(boolean light) { return light ? 0x14000000 : 0x1A9FDFFF; }
    float mapAlpha(boolean light) { return light ? 0.68f : 0.72f; }
    int grain(boolean light) { return light ? 8 : 12; }
    int text(boolean light) { return light ? 0xFF14222E : 0xFFE9F5FA; }
    int hot(boolean light) { return ORANGE; }
    int cool(boolean light) { return CYAN; }
    int mapCard(boolean light) { return light ? 0xD6E3ECF0 : 0xDB0C1B2A; }

    void paint(Canvas c, float w, float h, boolean light, int accent) {
        c.drawColor(base(light));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        float big = Math.max(w, h);
        p.setShader(new RadialGradient(w * 0.72f, h * 0.30f, big * 0.60f,
            new int[]{a(CYAN, light ? 0.18f : 0.20f), a(CYAN, light ? 0.06f : 0.07f), 0},
            new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, big / 520f));
        int line = light ? 0xFF3C6A86 : CYAN;
        contours(c, p, w * 0.74f, h * 0.30f, big * 0.04f, big * 0.10f, 11, 0.7f, a(line, light ? 0.20f : 0.16f));
        contours(c, p, w * 0.18f, h * 0.84f, big * 0.03f, big * 0.085f, 9, 2.1f, a(line, light ? 0.18f : 0.13f));
        // a few orange "index" contours, every fifth line, to read like a real map
        contours(c, p, w * 0.74f, h * 0.30f, big * 0.04f + big * 0.10f * 4, big * 0.10f * 5, 1, 0.7f, a(ORANGE, light ? 0.30f : 0.22f));
        p.setStyle(Paint.Style.FILL);
        // accent touch at the top left
        p.setShader(new RadialGradient(w * 0.04f, 0f, big * 0.32f,
            new int[]{a(accent, light ? 0.18f : 0.15f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    /** n wobbly closed rings around (cx, cy), starting at radius r0 and growing by step; phase shifts the wobble. */
    private static void contours(Canvas c, Paint p, float cx, float cy, float r0, float step, int n, float phase, int color) {
        p.setColor(color);
        Path path = new Path();
        final int pts = 72;
        for (int k = 0; k < n; k++) {
            float rk = r0 + step * k;
            path.reset();
            for (int i = 0; i <= pts; i++) {
                double th = 2 * Math.PI * i / pts;
                float wob = 1f + 0.10f * (float) Math.sin(3 * th + k * 0.55f + phase) + 0.05f * (float) Math.sin(5 * th - k * 0.4f + phase * 1.7f);
                float x = cx + (float) Math.cos(th) * rk * wob * 1.25f, y = cy + (float) Math.sin(th) * rk * wob * 0.85f;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close();
            c.drawPath(path, p);
        }
    }
}
