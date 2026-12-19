package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.RectF;
import android.view.View;

/** Shared styling and artwork for the three car dashboards. */
final class CarTheme {
    private CarTheme() { }

    // Preserve saved selections and backups from the original theme names.
    static final String ID = "prius2016";
    static final String NIGHTFALL_ID = "prius2016_nightfall";

    static final String MERIDIAN_ID = "prius2016_meridian";
    static final String STUDIO_ID = "car_studio";
    static final int MERIDIAN_ACCENT = 0xFFFFBD79;

    /** Faint grid behind the vehicle portrait, sized to the vehicle column. */
    static final class MeridianGrid extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean light;

        MeridianGrid(Context context, boolean light) {
            super(context);
            this.light = light;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float width = getWidth(), height = getHeight();
            if (width <= 0 || height <= 0) return;
            float step = width / 6f;
            paint.setShader(new RadialGradient(width / 2, height * 0.52f, width * 0.66f,
                light ? 0x24233950 : 0x32C5D5E4, 0x00000000, Shader.TileMode.CLAMP));
            for (int i = 1; i < 6; i++) {
                float x = i * step;
                canvas.drawLine(x, 0, x, height, paint);
            }
            for (float y = height / 2 % step; y < height; y += step) {
                canvas.drawLine(0, y, width, y, paint);
            }
            paint.setShader(null);
        }
    }

    /** Edge-faded mesh and a soft spotlight behind the Car Studio artwork. */
    static final class StudioMesh extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private RadialGradient glow;
        private RadialGradient mesh;

        StudioMesh(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            if (w <= 0 || h <= 0) return;
            glow = new RadialGradient(0, 0, 1,
                new int[]{0x3D7996A7, 0x167996A7, 0x007996A7},
                new float[]{0, 0.49f, 1}, Shader.TileMode.CLAMP);
            mesh = new RadialGradient(w * 0.5f, h * 0.52f, Math.max(w, h) * 0.63f,
                new int[]{0x54A0AFB7, 0x32A0AFB7, 0x00A0AFB7},
                new float[]{0, 0.53f, 1}, Shader.TileMode.CLAMP);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (mesh == null || glow == null) return;
            float w = getWidth(), h = getHeight();
            canvas.save();
            canvas.translate(w * 0.5f, h * 0.53f);
            canvas.scale(w * 0.54f, h * 0.43f);
            paint.setShader(glow);
            canvas.drawCircle(0, 0, 1, paint);
            canvas.restore();

            paint.setShader(mesh);
            float step = w / 6f;
            for (int column = 0; column <= 6; column++) {
                float x = column * step;
                canvas.drawLine(x, 0, x, h, paint);
            }
            for (float y = h / 2 % step; y < h; y += step) {
                canvas.drawLine(0, y, w, y, paint);
            }
            paint.setShader(null);
        }
    }

    /** Instrument-style record graphic for the dedicated music screen. */
    static final class StudioRecord extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        StudioRecord(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float radius = Math.min(x, y) * 0.90f;
            paint.setColor(0xFF0C1015);
            canvas.drawCircle(x, y, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xFF343E47);
            for (int groove = 4; groove <= 11; groove++)
                canvas.drawCircle(x, y, radius * groove / 12f, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF39536A);
            canvas.drawCircle(x, y, radius * 0.32f, paint);
            paint.setColor(0xFF8EBBD7);
            canvas.drawCircle(x, y, radius * 0.14f, paint);
            paint.setColor(0xFF0C1015);
            canvas.drawCircle(x, y, radius * 0.035f, paint);
        }
    }

    static boolean matches(String id) {
        return ID.equals(id) || NIGHTFALL_ID.equals(id) || MERIDIAN_ID.equals(id) || STUDIO_ID.equals(id);
    }

    static boolean retired(String id) {
        return "rav4_2026".equals(id) || "atheme".equals(id) || "htheme".equals(id)
            || "ttheme".equals(id) || "bukhari".equals(id);
    }

    static int nightfallAccent(boolean light) { return light ? 0xFF086F65 : 0xFF78E6CF; }


    static final String BACKGROUND_PALETTE_PREF = "car_background_palette";
    static final String[] BACKGROUND_NAMES = {
        "Neutral", "Blue", "Green", "Lavender", "Earth", "Teal", "Olive",
        "Rose", "Amber", "Indigo", "Ice", "Copper", "Mint", "Berry"
    };
    private static final int[] DARK_BACKGROUNDS = {
        0xFF1B1D21, 0xFF25334A, 0xFF23403A, 0xFF40303D, 0xFF463630, 0xFF273B40, 0xFF3B3827,
        0xFF4C3039, 0xFF493A22, 0xFF30324F, 0xFF344452, 0xFF4D3529, 0xFF29443D, 0xFF452841
    };
    private static final int[] LIGHT_BACKGROUNDS = {
        0xFFECEEF1, 0xFFDDEBF6, 0xFFE1EDD9, 0xFFECE1F2, 0xFFF3DDDA, 0xFFDCEDEC, 0xFFF3E8D7,
        0xFFF8E0E9, 0xFFF9EDCA, 0xFFE0E2FA, 0xFFE5F2FA, 0xFFF7E3D3, 0xFFD9F2E4, 0xFFF0D9EE
    };

    static int[] backgroundColors(boolean light) {
        return light ? LIGHT_BACKGROUNDS : DARK_BACKGROUNDS;
    }

    static int backgroundIndex(android.content.SharedPreferences prefs) {
        int index = prefs.getInt(BACKGROUND_PALETTE_PREF, -1);
        if (index >= 0 && index < BACKGROUND_NAMES.length) return index;
        int legacyDark = prefs.getInt("car_background", DARK_BACKGROUNDS[0]);
        for (int i = 1; i < DARK_BACKGROUNDS.length; i++) {
            if (DARK_BACKGROUNDS[i] == legacyDark) return i;
        }
        int legacyLight = prefs.getInt("car_background_light", LIGHT_BACKGROUNDS[0]);
        for (int i = 1; i < LIGHT_BACKGROUNDS.length; i++) {
            if (LIGHT_BACKGROUNDS[i] == legacyLight) return i;
        }
        return 0;
    }

    static int background(Context context, boolean light) {
        return backgroundColors(light)[backgroundIndex(context.getSharedPreferences("launcher", Context.MODE_PRIVATE))];
    }

    static int text(boolean light) { return light ? 0xFF20262D : 0xFFF8F4F0; }
    static int muted(boolean light) { return light ? 0xFF4B5663 : 0xFFD8CFC7; }

    static int mix(int from, int to, float amount) {
        int r = Math.round(android.graphics.Color.red(from) * (1 - amount) + android.graphics.Color.red(to) * amount);
        int g = Math.round(android.graphics.Color.green(from) * (1 - amount) + android.graphics.Color.green(to) * amount);
        int b = Math.round(android.graphics.Color.blue(from) * (1 - amount) + android.graphics.Color.blue(to) * amount);
        return android.graphics.Color.rgb(r, g, b);
    }

    static android.graphics.drawable.Drawable surface(int color, int opacity, float radius) {
        int top = mix(color, android.graphics.Color.WHITE, 0.10f);
        int mask = opacity << 24;
        android.graphics.drawable.GradientDrawable layer = new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[]{mask | (top & 0xFFFFFF), mask | (color & 0xFFFFFF)});
        layer.setCornerRadius(radius);
        return withGrain(layer, radius);
    }

    static android.graphics.drawable.Drawable flatPanel(int color, float radius) {
        android.graphics.drawable.GradientDrawable fill = new android.graphics.drawable.GradientDrawable();
        fill.setColor(color);
        fill.setCornerRadius(radius);
        return withGrain(fill, radius);
    }

    static final String WALLPAPER_ENABLED = "car_wallpaper_enabled";
    static final String ARTWORK_PREF = "car_artwork_mode";
    static final String TITLE_PREF = "prius_show_song";
    static final String OIL_PREF = "car_show_oil";

    static final String WALLPAPER_PREF = "prius_wallpaper";
    static final String[] WALLPAPER_NAMES = {"Sunset Road", "Forest Dawn", "Desert Dusk"};
    private static final String[] WALLPAPER_FILES = {"prius_sunset.jpg", "prius_forest.jpg", "prius_desert.jpg"};

    static int wallpaperIndex(android.content.SharedPreferences prefs) {
        int index = prefs.getInt(WALLPAPER_PREF, 0);
        return index >= 0 && index < WALLPAPER_FILES.length ? index : 0;
    }

    static void paintWallpaper(Context context, Canvas canvas, float w, float h, boolean light, int wallpaper, int color) {
        if (wallpaper < 0) {
            canvas.drawColor(color);
            return;
        }
        Bitmap photo;
        try (java.io.InputStream stream = context.getAssets().open("vehicle/" + WALLPAPER_FILES[wallpaper])) {
            photo = android.graphics.BitmapFactory.decodeStream(stream);
        } catch (java.io.IOException e) {
            photo = null;
        }
        if (photo == null) {
            paint(canvas, w, h, light);
            return;
        }
        float fit = Math.max(w / photo.getWidth(), h / photo.getHeight());
        float width = photo.getWidth() * fit, height = photo.getHeight() * fit;
        Paint filter = new Paint(Paint.FILTER_BITMAP_FLAG);
        canvas.save();
        canvas.scale(-1, 1, w / 2, h / 2);
        canvas.drawBitmap(photo, null, new RectF((w - width) / 2, (h - height) / 2,
            (w + width) / 2, (h + height) / 2), filter);
        canvas.restore();
        photo.recycle();
        if (Prem.meridian()) {
            Paint tint = new Paint(Paint.DITHER_FLAG);
            tint.setShader(new LinearGradient(0, 0, w, h,
                light ? new int[]{0xD9E8E3DB, 0x7AA19788, 0xBDDAD0C3}
                      : new int[]{0xF01A1D20, 0x9A262729, 0xF00D1013},
                null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, tint);
        } else if (!Prem.nightfall()) {
            canvas.drawColor(light ? 0x30FFF8F1 : 0x38000000);
        } else {
            Paint atmosphere = new Paint(Paint.DITHER_FLAG);
            atmosphere.setShader(new LinearGradient(0, 0, w, h,
                light ? new int[]{0xBFE0F5F4, 0x5085BCBF, 0x879CBDBE}
                      : new int[]{0xD806182A, 0x780B4050, 0xE0071224},
                null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, atmosphere);
        }
        canvas.drawColor((light ? 0x76000000 : 0x56000000) | (color & 0xFFFFFF));
    }

    static void paint(Canvas canvas, float w, float h, boolean light) {
        Paint paint = new Paint(Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0, 0, w * 0.28f, h,
            light ? 0xFFF4F2EF : 0xFF303332, light ? 0xFFD5D2CE : 0xFF151615, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        // A soft horizon light behind the map gives the neutral glass something to reflect.
        paint.setShader(new RadialGradient(w * 0.86f, h * 0.10f, Math.max(w, h) * 0.62f,
            light ? new int[]{0xFFEEC5AA, 0x56E9BA9A, 0x00E9BA9A}
                  : new int[]{0xFF80543D, 0x755B392B, 0x005B392B},
            new float[]{0f, 0.44f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(new RadialGradient(w * 0.19f, h * 0.54f, Math.max(w, h) * 0.33f,
            light ? 0xA6FFFFFF : 0x596E736E, light ? 0x00FFFFFF : 0x006E736E, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
    }

    static android.graphics.drawable.Drawable withGrain(android.graphics.drawable.Drawable surface, float radius) {
        float[] corners = new float[8];
        java.util.Arrays.fill(corners, radius);
        android.graphics.drawable.ShapeDrawable grain = new android.graphics.drawable.ShapeDrawable(
            new android.graphics.drawable.shapes.RoundRectShape(corners, null, null));
        grain.getPaint().setAntiAlias(true);
        grain.getPaint().setShader(new android.graphics.BitmapShader(MeridianGrain.TILE,
            Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        return new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[]{surface, grain});
    }

    private static final class MeridianGrain {
        private static final Bitmap TILE = createTile();

        private static Bitmap createTile() {
            int size = 64;
            int[] pixels = new int[size * size];
            java.util.Random noise = new java.util.Random(2016);
            for (int i = 0; i < pixels.length; i++) {
                int tone = noise.nextInt(37) - 18;
                pixels[i] = (Math.abs(tone) << 24) | (tone > 0 ? 0xFFFFFF : 0);
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
        }
    }

    static final class VehicleShadow extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RadialGradient falloff = new RadialGradient(0, 0, 1,
            new int[]{0xA0000000, 0x58000000, 0x00000000}, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP);

        VehicleShadow(Context context) {
            super(context);
            paint.setShader(falloff);
        }

        @Override protected void onDraw(Canvas canvas) {
            drawContact(canvas, 0.49f, 0.51f, 0.51f, 0.47f);
            drawContact(canvas, 0.15f, 0.43f, 0.15f, 0.37f);
            drawContact(canvas, 0.55f, 0.72f, 0.19f, 0.27f);
        }

        private void drawContact(Canvas canvas, float x, float y, float width, float height) {
            canvas.save();
            canvas.translate(getWidth() * x, getHeight() * y);
            canvas.scale(getWidth() * width, getHeight() * height);
            canvas.drawCircle(0, 0, 1, paint);
            canvas.restore();
        }
    }

    static final class WallpaperRefresh extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF picture = new RectF(2, 3, 19, 18);
        private final android.graphics.Path mountain = new android.graphics.Path();
        private final android.graphics.Path arrow = new android.graphics.Path();
        private final int surface, iconColor;

        WallpaperRefresh(Context context, int surface, int iconColor) {
            super(context);
            this.surface = surface | 0xFF000000;
            this.iconColor = iconColor;
            mountain.moveTo(4, 15);
            mountain.lineTo(8.5f, 10);
            mountain.lineTo(12, 13.5f);
            mountain.lineTo(14, 11.3f);
            mountain.lineTo(17, 14.3f);
            arrow.moveTo(12.7f, 17.7f);
            arrow.cubicTo(12.7f, 15.2f, 14.8f, 13.8f, 17f, 13.8f);
            arrow.lineTo(22.4f, 13.8f);
            arrow.moveTo(20.1f, 11.5f);
            arrow.lineTo(22.4f, 13.8f);
            arrow.lineTo(20.1f, 16.1f);
            arrow.moveTo(22.4f, 17.7f);
            arrow.cubicTo(22.4f, 20.2f, 20.3f, 21.6f, 18.1f, 21.6f);
            arrow.lineTo(12.7f, 21.6f);
            arrow.moveTo(15, 19.3f);
            arrow.lineTo(12.7f, 21.6f);
            arrow.lineTo(15, 23f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.scale(getWidth() / 24f, getHeight() / 24f);
            paint.setColor(iconColor);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            canvas.drawRoundRect(picture, 2, 2, paint);
            canvas.drawPath(mountain, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(13.2f, 7.6f, 1.3f, paint);
            paint.setColor(surface);
            canvas.drawRoundRect(new RectF(10.5f, 10.5f, 24f, 24f), 4, 4, paint);
            paint.setColor(iconColor);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawPath(arrow, paint);
            canvas.restore();
        }
    }

    static final class SettingsCog extends View {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path teeth = new android.graphics.Path();

        SettingsCog(Context context, int color) {
            super(context);
            stroke.setColor(color);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setStrokeWidth(1.55f);
            for (int i = 0; i < 32; i++) {
                double angle = Math.PI * i / 16;
                float radius = i % 4 == 1 || i % 4 == 2 ? 10 : 7.7f;
                float x = 12 + radius * (float) Math.cos(angle);
                float y = 12 + radius * (float) Math.sin(angle);
                if (i == 0) teeth.moveTo(x, y); else teeth.lineTo(x, y);
            }
            teeth.close();
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.scale(getWidth() / 24f, getHeight() / 24f);
            canvas.drawPath(teeth, stroke);
            canvas.drawCircle(12, 12, 3.4f, stroke);
            canvas.restore();
        }
    }

    static final class Thumb extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Bitmap car;
        private final float scale;
        private final boolean light, nightfall, meridian, studio;
        boolean selected;

        Thumb(Context context, float scale, boolean light, String id) {
            super(context);
            this.scale = scale;
            this.light = light;
            nightfall = NIGHTFALL_ID.equals(id);
            meridian = MERIDIAN_ID.equals(id);
            studio = STUDIO_ID.equals(id);
            car = CarPhoto.loadPrius(context);
            setMinimumHeight((int) (92 * scale));
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                resolveSize(getSuggestedMinimumHeight(), heightMeasureSpec));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.save();
            android.graphics.Path clip = new android.graphics.Path();
            clip.addRoundRect(new RectF(0, 0, w, h), 12 * scale, 12 * scale, android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);
            if (studio) canvas.drawColor(0xFF192C3C);
            else if (meridian) canvas.drawColor(0xFF242629);
            else if (nightfall) canvas.drawColor(light ? 0xFFD3E8E7 : 0xFF10283A);
            else CarTheme.paint(canvas, w, h, light);
            canvas.restore();
            int accent = studio ? 0xFF96D6FF : meridian ? MERIDIAN_ACCENT : nightfall ? nightfallAccent(light) : 0xFFFE3211;
            p.setColor(accent);
            canvas.drawRoundRect(new RectF(10 * scale, 11 * scale, 13 * scale, h - 11 * scale), 2 * scale, 2 * scale, p);
            p.setColor(light && !meridian && !studio ? 0xFF222831 : 0xFFF4F5F7);
            p.setTextSize(11 * scale);
            p.setFakeBoldText(true);
            canvas.drawText(studio ? "CAR STUDIO" : meridian ? "CAR MERIDIAN" : nightfall ? "CAR NIGHTFALL" : "CAR", 20 * scale, 24 * scale, p);
            p.setFakeBoldText(false);
            p.setColor(light && !meridian && !studio ? 0xFF69717C : 0xFF9AA3AF);
            p.setTextSize(8 * scale);
            canvas.drawText("LIVE DASHBOARD", 20 * scale, 37 * scale, p);
            float carH = Math.min(h * 0.78f, w * 0.31f);
            float carW = carH * 0.667f;
            float left = w - carW - 18 * scale;
            if (car != null && !car.isRecycled()) {
                p.setAlpha(255);
                drawCarFit(canvas, car, left, (h - carH) / 2, left + carW, (h + carH) / 2, p);
            }
            p.setColor(accent);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(selected ? 2 * scale : 1 * scale);
            canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), 12 * scale, 12 * scale, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    static void drawCarFit(Canvas canvas, Bitmap bitmap, float left, float top, float right, float bottom, Paint paint) {
        if (bitmap == null || bitmap.isRecycled() || right <= left || bottom <= top) return;
        float targetW = right - left, targetH = bottom - top;
        float scale = Math.min(targetW / bitmap.getWidth(), targetH / bitmap.getHeight());
        float drawW = bitmap.getWidth() * scale, drawH = bitmap.getHeight() * scale;
        float x = left + (targetW - drawW) / 2, y = top + (targetH - drawH) / 2;
        canvas.drawBitmap(bitmap, null, new RectF(x, y, x + drawW, y + drawH), paint);
    }
}
