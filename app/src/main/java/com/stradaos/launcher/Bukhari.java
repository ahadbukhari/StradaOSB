package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * "Bukhari": deep charcoal with an emerald light beam crossing the screen diagonally, thin gold lines on the
 * cards and the dock, and a warm glow at the bottom. Light mode: ivory with the same soft beam.
 */
final class Bukhari extends LiteTheme {
    static final String ID = "bukhari";
    static final int EMERALD = 0xFF1FBF8A;
    static final int GOLD = 0xFFD9B35A;

    String id() { return ID; }
    String name() { return "Bukhari"; }
    String desc() {
        return "Deep charcoal with an emerald light beam crossing the screen diagonally, thin gold lines on the cards and the dock, and a warm glow at the bottom (ivory in light mode). Same layout as Aurora, including the map-only button.";
    }

    int base(boolean light) { return light ? 0xFFF4F0E6 : 0xFF0C0E0D; }
    int glass(boolean light) { return light ? 0x99FFFFFF : 0x22FFFFFF; }
    int glassEdge(boolean light) { return light ? 0xCCE9D7A4 : 0x40D9B35A; }
    int pill(boolean light) { return light ? 0x5CA89F86 : 0xE0151917; }
    int pillEdge(boolean light) { return light ? 0xB3D9B35A : 0x66D9B35A; }
    int pillIcon(boolean light) { return light ? 0xFF25271F : 0xFFEDF3EF; }
    int soft(boolean light) { return light ? 0x14000000 : 0x1AFFFFFF; }
    float mapAlpha(boolean light) { return light ? 0.70f : 0.74f; }
    int grain(boolean light) { return light ? 10 : 16; }
    int text(boolean light) { return light ? 0xFF22241D : 0xFFEEF4F0; }
    int hot(boolean light) { return GOLD; }
    int cool(boolean light) { return EMERALD; }
    int mapCard(boolean light) { return light ? 0xD6F1ECDD : 0xDB121615; }

    void paint(Canvas c, float w, float h, boolean light, int accent) {
        c.drawColor(base(light));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        float big = Math.max(w, h);
        // diagonal beam: one wide faint band and one thin brighter band, running from top-left to bottom-right
        c.save();
        c.rotate(-22f, w * 0.5f, h * 0.5f);
        float bw = big * 0.55f, cx = w * 0.5f;
        p.setShader(new LinearGradient(cx - bw, 0, cx + bw, 0,
            new int[]{0, a(EMERALD, light ? 0.18f : 0.20f), a(EMERALD, light ? 0.07f : 0.06f), 0},
            new float[]{0f, 0.46f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(cx - bw, -big, cx + bw, big * 2f, p);
        float tw = big * 0.07f;
        p.setShader(new LinearGradient(cx - tw, 0, cx + tw, 0,
            new int[]{0, a(EMERALD, light ? 0.22f : 0.26f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(cx - tw - big * 0.1f, -big, cx + tw - big * 0.1f, big * 2f, p);
        c.restore();
        // warm gold glow at the bottom right
        p.setShader(new RadialGradient(w * 0.92f, h * 1.02f, big * 0.55f,
            new int[]{a(GOLD, light ? 0.34f : 0.26f), a(GOLD, light ? 0.12f : 0.09f), 0},
            new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // a touch of the user's accent color at the top right
        p.setShader(new RadialGradient(w * 0.95f, 0f, big * 0.34f,
            new int[]{a(accent, light ? 0.20f : 0.16f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
