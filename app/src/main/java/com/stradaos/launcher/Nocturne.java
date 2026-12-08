package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * "Nocturne": driving at night. Near-black teal background, an amber horizon that lights up at the bottom and a
 * turquoise veil at the top. Light mode: warm cream with the same soft horizon.
 */
final class Nocturne extends LiteTheme {
    static final String ID = "nocturne";
    static final int AMBER = 0xFFFFA83D;
    static final int TEAL = 0xFF21C4B5;

    String id() { return ID; }
    String name() { return "Nocturne"; }
    String desc() {
        return "Designed for night driving: a near-black teal background with an amber horizon that lights up at the bottom and a turquoise veil at the top. Same layout as Aurora, including the map-only button.";
    }

    int base(boolean light) { return light ? 0xFFF1EBDD : 0xFF081113; }
    int glass(boolean light) { return light ? 0x99FFFFFF : 0x24B8FFF4; }
    int glassEdge(boolean light) { return light ? 0xCCFFFFFF : 0x2EBDFFF2; }
    int pill(boolean light) { return light ? 0x5CB7A98C : 0xE0101C1F; }
    int pillEdge(boolean light) { return light ? 0xA6FFFFFF : 0x2EFFC27A; }
    int pillIcon(boolean light) { return light ? 0xFF2B2A25 : 0xFFE9F3F0; }
    int soft(boolean light) { return light ? 0x14000000 : 0x1AFFFFFF; }
    float mapAlpha(boolean light) { return light ? 0.70f : 0.74f; }
    int grain(boolean light) { return light ? 10 : 14; }
    int text(boolean light) { return light ? 0xFF22211C : 0xFFEAF4F1; }
    int hot(boolean light) { return AMBER; }
    int cool(boolean light) { return TEAL; }
    int mapCard(boolean light) { return light ? 0xD6EFE9DB : 0xDB0F1B1D; }

    void paint(Canvas c, float w, float h, boolean light, int accent) {
        c.drawColor(base(light));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        float big = Math.max(w, h);
        boolean tall = h > w * 1.05f;
        glow(c, p, w * 0.12f, -h * 0.10f, big * (tall ? 0.70f : 0.60f), TEAL, light ? 0.22f : 0.26f);
        // horizon: a wide ellipse centered below the screen (stretched with the canvas scale)
        c.save();
        float ry = h * (tall ? 0.38f : 0.55f);
        c.scale(1f, ry / (w * 0.9f), w * 0.5f, h * 1.02f);
        p.setShader(new RadialGradient(w * 0.5f, h * 1.02f, w * 0.9f,
            new int[]{a(AMBER, light ? 0.50f : 0.46f), a(AMBER, light ? 0.22f : 0.20f), 0},
            new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, -h * 4, w, h * 6, p);
        c.restore();
        // a touch of the user's accent color at the top right
        glow(c, p, w * 0.95f, h * 0.02f, big * 0.38f, accent, light ? 0.22f : 0.18f);
        // thin strip of light along the horizon
        p.setShader(new LinearGradient(0, h * 0.86f, 0, h, new int[]{0, a(AMBER, light ? 0.10f : 0.12f)}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.86f, w, h, p);
        p.setShader(null);
    }

    static void glow(Canvas c, Paint p, float x, float y, float r, int color, float alpha) {
        p.setShader(new RadialGradient(x, y, r, new int[]{a(color, alpha), a(color, alpha * 0.4f), 0},
            new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, c.getWidth(), c.getHeight(), p);
        p.setShader(null);
    }
}
