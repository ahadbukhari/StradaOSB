package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * "ATheme": brushed steel. Graphite with fine horizontal brushing, a soft specular sheen and an ice-blue edge
 * light. Light mode: bright silver.
 */
final class ATheme extends LiteTheme {
    static final String ID = "atheme";
    static final int ICE = 0xFF7FC8F8;
    static final int COPPER = 0xFFE29A63;

    // Cobalto's three-column layout (free upstream layout) with this theme's own colors
    @Override boolean usesCobalto() { return true; }

    String id() { return ID; }
    String name() { return "ATheme"; }
    String desc() {
        return "Brushed steel: graphite with fine horizontal brushing, a soft specular sheen and ice-blue edge lights (bright silver in light mode). Uses the Cobalto layout: the map fades into the player, with the vehicle card and speedometer beside it.";
    }

    int base(boolean light) { return light ? 0xFFDFE4E8 : 0xFF0E1114; }
    int glass(boolean light) { return light ? 0x99FFFFFF : 0x1FFFFFFF; }
    int glassEdge(boolean light) { return light ? 0xE6FFFFFF : 0x40CFE8FF; }
    int pill(boolean light) { return light ? 0x5C8C97A1 : 0xE0171B1F; }
    int pillEdge(boolean light) { return light ? 0xB3FFFFFF : 0x4D7FC8F8; }
    int pillIcon(boolean light) { return light ? 0xFF1E252B : 0xFFE8EEF2; }
    int soft(boolean light) { return light ? 0x14000000 : 0x1AFFFFFF; }
    float mapAlpha(boolean light) { return light ? 0.70f : 0.74f; }
    int grain(boolean light) { return light ? 8 : 10; }
    int text(boolean light) { return light ? 0xFF1E252B : 0xFFEAF0F4; }
    int hot(boolean light) { return COPPER; }
    int cool(boolean light) { return ICE; }
    int mapCard(boolean light) { return light ? 0xD6D3DADF : 0xDB14181C; }

    void paint(Canvas c, float w, float h, boolean light, int accent) {
        c.drawColor(base(light));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        float big = Math.max(w, h);
        // soft specular sheen: a wide diagonal band of light
        c.save();
        c.rotate(-18f, w * 0.5f, h * 0.5f);
        float bw = big * 0.5f, cx = w * 0.38f;
        int hi = light ? 0xFFFFFFFF : 0xFFFFFFFF;
        p.setShader(new LinearGradient(cx - bw, 0, cx + bw, 0,
            new int[]{0, a(hi, light ? 0.55f : 0.08f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(cx - bw, -big, cx + bw, big * 2f, p);
        c.restore();
        // brushing: thin horizontal lines with pseudo-random length and alpha (deterministic, so it never flickers)
        int seed = 0x3C6EF35F;
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        int ink = light ? 0xFF2A333B : 0xFFFFFFFF;
        for (int y = 0; y < h; y += 2) {
            seed ^= seed << 13; seed ^= seed >>> 17; seed ^= seed << 5;
            float x0 = ((seed >>> 8) & 255) / 255f * w * 0.5f, len = w * (0.3f + ((seed >>> 16) & 255) / 255f * 0.7f);
            p.setColor(a(ink, ((seed >>> 24) & 255) / 255f * (light ? 0.07f : 0.055f)));
            c.drawLine(x0, y, Math.min(w, x0 + len), y, p);
        }
        p.setStyle(Paint.Style.FILL);
        // ice-blue edge light at the top left and copper warmth at the bottom right
        p.setShader(new RadialGradient(0f, 0f, big * 0.45f, new int[]{a(ICE, light ? 0.30f : 0.22f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w, h, big * 0.40f, new int[]{a(COPPER, light ? 0.20f : 0.13f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.96f, 0f, big * 0.28f, new int[]{a(accent, light ? 0.18f : 0.14f), 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
