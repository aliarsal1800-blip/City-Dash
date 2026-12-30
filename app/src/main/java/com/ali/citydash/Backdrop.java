package com.ali.citydash;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** A dark night-drive background: drifting stars over a moving neon road grid. */
class Backdrop extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable next = this::invalidateSelf;

    @Override public void draw(Canvas canvas) {
        Rect area = getBounds();
        float w = area.width(), h = area.height();
        long now = SystemClock.uptimeMillis();
        float horizon = h * 0.62f;

        paint.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{Color.parseColor("#020308"), Color.parseColor("#0B1024"),
                        Color.parseColor("#030409")},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        paint.setAlpha(255);
        canvas.drawRect(area, paint);
        paint.setShader(null);

        // Stars, placed by a fixed pattern so they don't jump around.
        paint.setColor(Color.WHITE);
        for (int i = 0; i < 60; i++) {
            float x = (i * 0.6180339f % 1f * w + now * (0.004f + i % 3 * 0.003f)) % w;
            float y = i * 0.7548776f % 1f * horizon;
            paint.setAlpha(40 + (int) (80 * Math.abs(Math.sin(now / 900.0 + i))));
            canvas.drawCircle(x, y, 1 + i % 3, paint);
        }

        // Road grid moving towards the driver
        paint.setColor(Color.parseColor("#3D6BFF"));
        paint.setStrokeWidth(2);
        for (int i = -8; i <= 8; i++) {
            paint.setAlpha(45);
            canvas.drawLine(w / 2 + i * w * 0.02f, horizon, w / 2 + i * w * 0.16f, h, paint);
        }
        float move = (now % 1600) / 1600f;
        for (int i = 0; i < 8; i++) {
            float depth = (i + move) / 8f;
            float y = horizon + depth * depth * (h - horizon);
            paint.setAlpha((int) (90 * depth));
            canvas.drawLine(0, y, w, y, paint);
        }
        unscheduleSelf(next);
        scheduleSelf(next, now + 50);
    }

    @Override public void setAlpha(int alpha) { }

    @Override public void setColorFilter(ColorFilter filter) { }

    @Override public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
