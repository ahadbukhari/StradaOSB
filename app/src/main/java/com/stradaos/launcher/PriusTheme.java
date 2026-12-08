package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Prius 2016 dashboard theme identity and compact gallery preview. */
final class PriusTheme {
    private PriusTheme() { }

    static final String ID = "prius2016";

    static final class Thumb extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Bitmap car;
        private final float scale;
        private final boolean light;
        boolean selected;

        Thumb(Context context, float scale, boolean light) {
            super(context);
            this.scale = scale;
            this.light = light;
            car = CarPhoto.loadPrius(context);
            setMinimumHeight((int) (92 * scale));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            p.setColor(light ? 0xFFF0F2F5 : 0xFF11141A);
            canvas.drawRoundRect(new RectF(0, 0, w, h), 12 * scale, 12 * scale, p);
            p.setColor(0xFFFE3211);
            canvas.drawRoundRect(new RectF(10 * scale, 11 * scale, 13 * scale, h - 11 * scale), 2 * scale, 2 * scale, p);
            p.setColor(light ? 0xFF222831 : 0xFFF4F5F7);
            p.setTextSize(11 * scale);
            p.setFakeBoldText(true);
            canvas.drawText("PRIUS 2016", 20 * scale, 24 * scale, p);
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
            p.setColor(0xFFFE3211);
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
