package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** A clean, configurable-screen inspired palette for the 2026 RAV4 multimedia system. */
final class Rav4Theme extends LiteTheme {
    static final String ID = "rav4_2026";
    static final int ICE = 0xFF75D7E8;
    static final int AMBER = 0xFFFFB66D;

    String id() { return ID; }
    String name() { return "RAV4 Horizon"; }
    String desc() {
        return "A modern RAV4-inspired cockpit: crisp graphite surfaces, cool blue highlights and a restrained warm accent, with a clear widget-and-map layout.";
    }

    int base(boolean light) { return light ? 0xFFE9EEF0 : 0xFF0D1317; }
    int glass(boolean light) { return light ? 0xCCF8FAFA : 0xC91B252B; }
    int glassEdge(boolean light) { return light ? 0xB8FFFFFF : 0x5575D7E8; }
    int pill(boolean light) { return light ? 0xE6F9FBFC : 0xE6111B20; }
    int pillEdge(boolean light) { return light ? 0xAA9BAEB4 : 0x6675D7E8; }
    int pillIcon(boolean light) { return light ? 0xFF26363D : 0xFFEAF5F7; }
    int soft(boolean light) { return light ? 0x120C252B : 0x1A9BE8F2; }
    float mapAlpha(boolean light) { return light ? 0.72f : 0.76f; }
    int grain(boolean light) { return light ? 5 : 7; }
    int text(boolean light) { return light ? 0xFF1A272C : 0xFFF0F5F6; }
    int hot(boolean light) { return AMBER; }
    int cool(boolean light) { return ICE; }
    int mapCard(boolean light) { return light ? 0xE1F5F8F8 : 0xE5121C21; }

    void paint(Canvas c, float w, float h, boolean light, int accent) {
        c.drawColor(base(light));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        float span = Math.max(w, h);

        // Deep, quiet graphite gradient keeps the map and widgets easy to read.
        p.setShader(new LinearGradient(0, 0, w, h,
            new int[]{light ? 0xFFEAF1F2 : 0xFF17242A, base(light), light ? 0xFFDDE5E7 : 0xFF0A1014},
            null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Cool edge light across the upper left, plus a warm horizon low on the screen.
        p.setShader(new RadialGradient(w * 0.04f, h * 0.02f, span * 0.78f,
            new int[]{LiteTheme.a(ICE, light ? 0.24f : 0.19f), LiteTheme.a(ICE, light ? 0.07f : 0.055f), 0},
            new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.92f, h * 1.02f, span * 0.48f,
            new int[]{LiteTheme.a(AMBER, light ? 0.20f : 0.13f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // Fine route-like contour lines add a subtle outdoor / RAV4 character without cluttering widgets.
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, span * 0.0012f));
        p.setColor(LiteTheme.a(ICE, light ? 0.12f : 0.10f));
        for (int i = 0; i < 4; i++) {
            Path line = new Path();
            float y = h * (0.72f + i * 0.07f);
            line.moveTo(w * 0.62f, y);
            line.cubicTo(w * 0.76f, y - h * 0.11f, w * 0.79f, y + h * 0.09f, w * 1.04f, y - h * 0.03f);
            c.drawPath(line, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
    }
}
