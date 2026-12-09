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

/** Prius 2016 dashboard theme identity and compact gallery preview. */
final class PriusTheme {
    private PriusTheme() { }

    static final String ID = "prius2016";
    static final String NIGHTFALL_ID = "prius2016_nightfall";

    static boolean matches(String id) { return ID.equals(id) || NIGHTFALL_ID.equals(id); }

    static int nightfallAccent(boolean light) { return light ? 0xFF086F65 : 0xFF78E6CF; }


    static final String WALLPAPER_PREF = "prius_wallpaper";
    static final String[] WALLPAPER_NAMES = {"Sunset Road", "Forest Dawn", "Desert Dusk"};
    private static final String[] WALLPAPER_FILES = {"prius_sunset.jpg", "prius_forest.jpg", "prius_desert.jpg"};

    static int wallpaperIndex(android.content.SharedPreferences prefs) {
        int index = prefs.getInt(WALLPAPER_PREF, 0);
        return index >= 0 && index < WALLPAPER_FILES.length ? index : 0;
    }

    static void paintWallpaper(Context context, Canvas canvas, float w, float h, boolean light, int wallpaper) {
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
        if (!Prem.nightfall()) {
            canvas.drawColor(light ? 0x30FFF8F1 : 0x38000000);
        } else {
            Paint atmosphere = new Paint(Paint.DITHER_FLAG);
            atmosphere.setShader(new LinearGradient(0, 0, w, h,
                light ? new int[]{0xBFE0F5F4, 0x5085BCBF, 0x879CBDBE}
                      : new int[]{0xD806182A, 0x780B4050, 0xE0071224},
                null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, atmosphere);
        }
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
        private final int surface;

        WallpaperRefresh(Context context, int surface) {
            super(context);
            this.surface = surface | 0xFF000000;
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
            paint.setColor(FaroGauge.PRIUS_TEXT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            canvas.drawRoundRect(picture, 2, 2, paint);
            canvas.drawPath(mountain, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(13.2f, 7.6f, 1.3f, paint);
            paint.setColor(surface);
            canvas.drawRoundRect(new RectF(10.5f, 10.5f, 24f, 24f), 4, 4, paint);
            paint.setColor(FaroGauge.PRIUS_TEXT);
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
        private final boolean light, nightfall;
        boolean selected;

        Thumb(Context context, float scale, boolean light, boolean nightfall) {
            super(context);
            this.scale = scale;
            this.light = light;
            this.nightfall = nightfall;
            car = CarPhoto.loadPrius(context);
            setMinimumHeight((int) (92 * scale));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.save();
            android.graphics.Path clip = new android.graphics.Path();
            clip.addRoundRect(new RectF(0, 0, w, h), 12 * scale, 12 * scale, android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);
            if (nightfall) canvas.drawColor(light ? 0xFFD3E8E7 : 0xFF10283A);
            else PriusTheme.paint(canvas, w, h, light);
            canvas.restore();
            p.setColor(nightfall ? nightfallAccent(light) : 0xFFFE3211);
            canvas.drawRoundRect(new RectF(10 * scale, 11 * scale, 13 * scale, h - 11 * scale), 2 * scale, 2 * scale, p);
            p.setColor(light ? 0xFF222831 : 0xFFF4F5F7);
            p.setTextSize(11 * scale);
            p.setFakeBoldText(true);
            canvas.drawText(nightfall ? "PRIUS NIGHTFALL" : "PRIUS 2016", 20 * scale, 24 * scale, p);
            p.setFakeBoldText(false);
            p.setColor(light ? 0xFF69717C : 0xFF9AA3AF);
            p.setTextSize(8 * scale);
            canvas.drawText("HYBRID  ·  LIVE DASHBOARD", 20 * scale, 37 * scale, p);
            float carH = Math.min(h * 0.78f, w * 0.31f);
            float carW = carH * 0.667f;
            float left = w - carW - 18 * scale;
            if (car != null && !car.isRecycled()) {
                p.setAlpha(255);
                drawCarFit(canvas, car, left, (h - carH) / 2, left + carW, (h + carH) / 2, p);
            }
            p.setColor(nightfall ? nightfallAccent(light) : 0xFFFE3211);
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
