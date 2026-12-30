package com.ali.citydash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.media.audiofx.Visualizer;
import android.view.MotionEvent;
import android.os.SystemClock;
import android.widget.ImageView;

/** The animated showroom: car, lights, reflection and music visuals. */
class CarStage extends ImageView {
    private static final int BARS = 32;

    /** True only for the built-in front photo, where the lamp positions are known. */
    boolean headlights = false;
    boolean playing = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] target = new float[BARS];
    private final float[] level = new float[BARS];
    private float bassTarget, bass, bassAverage, ring = 1;
    private long lastSound = 0;
    private long born = SystemClock.elapsedRealtime();
    private Visualizer visualizer;

    CarStage(Context context) {
        super(context);
    }

    private static final int[] SPIN = {R.drawable.spin_0, R.drawable.spin_1, R.drawable.spin_2,
            R.drawable.spin_3, R.drawable.spin_4, R.drawable.spin_5, R.drawable.spin_6,
            R.drawable.spin_7, R.drawable.spin_8};
    private boolean spinning = false;
    private int frame = 0;
    private float touchStart, lastX;
    private boolean dragged;
    private long lastTouch = 0, lastStep = 0;

    /** Turns the 360 view on or off. */
    void setSpin(boolean on) {
        spinning = on;
        frame = 0;
        if (on) setImageResource(SPIN[0]);
    }

    private void turn(int step) {
        frame = (frame + step + SPIN.length) % SPIN.length;
        setImageResource(SPIN[frame]);
        lastStep = SystemClock.elapsedRealtime();
        invalidate();
    }

    /** Drag sideways to spin; a plain tap still works as a click. */
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!spinning) return super.onTouchEvent(event);
        float x = event.getX();
        float step = getWidth() / 12f;
        lastTouch = SystemClock.elapsedRealtime();
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            touchStart = lastX = x;
            dragged = false;
        } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
            if (Math.abs(x - touchStart) > step / 2) dragged = true;
            if (Math.abs(x - lastX) > step) {
                turn(x > lastX ? 1 : -1);
                lastX = x;
            }
        } else if (event.getAction() == MotionEvent.ACTION_UP && !dragged) {
            performClick();
        }
        return true;
    }

    /** Plays the entry and headlight flash again. */
    void restart() {
        born = SystemClock.elapsedRealtime();
    }

    /** Listens to the sound output. Some screens block this; a steady beat is used then. */
    void startListening() {
        if (visualizer != null) return;
        try {
            visualizer = new Visualizer(0);
            visualizer.setEnabled(false);
            visualizer.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer v, byte[] wave, int rate) { }
                @Override public void onFftDataCapture(Visualizer v, byte[] fft, int rate) {
                    analyse(fft);
                }
            }, Visualizer.getMaxCaptureRate(), false, true);
            visualizer.setEnabled(true);
        } catch (Throwable e) {
            stopListening();
        }
    }

    void stopListening() {
        if (visualizer != null) {
            visualizer.release();
            visualizer = null;
        }
    }

    private void analyse(byte[] fft) {
        int bins = fft.length / 2;
        float total = 0;
        for (int i = 0; i < BARS; i++) {
            int bin = 1 + (int) (Math.pow(i / (double) BARS, 2) * (bins / 3));
            float size = (float) Math.hypot(fft[bin * 2], fft[bin * 2 + 1]);
            target[i] = Math.min(1, size / 90f);
            total += size;
        }
        if (total > 40) lastSound = SystemClock.elapsedRealtime();
        float low = 0;
        for (int bin = 1; bin <= 4; bin++) {
            low += (float) Math.hypot(fft[bin * 2], fft[bin * 2 + 1]);
        }
        bassTarget = Math.min(1, low / 360f);
        // A "drop" is bass well above its recent average.
        if (bassTarget > 0.45f && bassTarget > bassAverage * 1.45f && ring >= 0.6f) ring = 0;
        bassAverage = bassAverage * 0.93f + bassTarget * 0.07f;
    }

    private void simulate(long now) {
        float beat = (float) Math.pow(1 - (now % 600) / 600f, 3);
        for (int i = 0; i < BARS; i++) {
            target[i] = playing ? 0.15f + 0.5f * beat * (float) Math.abs(Math.sin(i * 0.7 + now / 260.0)) : 0;
        }
        bassTarget = playing ? beat * 0.7f : 0;
    }

    @Override protected void onDraw(Canvas canvas) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastSound > 1500) simulate(now);
        bass += (bassTarget - bass) * 0.35f;
        for (int i = 0; i < BARS; i++) level[i] += (target[i] - level[i]) * 0.4f;

        // Turns by itself when nobody is touching it.
        if (spinning && now - lastTouch > 5000 && now - lastStep > 1400) turn(1);

        float w = getWidth(), h = getHeight();
        Drawable car = getDrawable();
        if (car == null || w == 0 || h == 0) return;

        // Colour slowly moves from red to violet to blue while music plays.
        float hue = playing ? (now / 40f) % 360 : 10;
        int glow = Color.HSVToColor(new float[]{hue, 0.75f, 1f});

        float age = (now - born) / 1000f;
        float entry = Math.min(1, age / 1.4f);
        entry = 1 - (1 - entry) * (1 - entry) * (1 - entry);

        light(canvas, w / 2, h * 0.45f, w * (0.55f + bass * 0.15f), glow, 45 + (int) (bass * 80));
        light(canvas, w / 2, h * 0.78f, w * 0.48f, glow, 70 + (int) (bass * 120));

        // Equaliser behind the car
        paint.setColor(glow);
        paint.setAlpha(120);
        float step = w / BARS;
        for (int i = 0; i < BARS; i++) {
            float height = level[i] * h * 0.45f;
            canvas.drawRoundRect(new RectF(i * step + 2, h * 0.72f - height,
                    (i + 1) * step - 2, h * 0.72f), 6, 6, paint);
        }

        float scale = Math.min(w / car.getIntrinsicWidth(), h * 0.82f / car.getIntrinsicHeight())
                * (1 + bass * 0.03f);
        float cw = car.getIntrinsicWidth() * scale, ch = car.getIntrinsicHeight() * scale;
        float left = (w - cw) / 2 + (1 - entry) * w;
        float top = h * 0.84f - ch;
        car.setBounds((int) left, (int) top, (int) (left + cw), (int) (top + ch));

        // Faint reflection on the floor
        canvas.save();
        canvas.scale(1, -1, 0, top + ch);
        car.setAlpha(45);
        car.draw(canvas);
        car.setAlpha(255);
        canvas.restore();
        car.draw(canvas);

        if (headlights) {
            // Two flashes on welcome, then a soft glow that follows the bass.
            boolean flash = (age > 1.5f && age < 1.7f) || (age > 1.95f && age < 2.15f);
            int strength = flash ? 255 : age < 2.15f ? 0 : 110 + (int) (bass * 145);
            lamp(canvas, left + cw * LAMP_1_X, top + ch * LAMP_1_Y, cw * 0.11f, strength);
            lamp(canvas, left + cw * LAMP_2_X, top + ch * LAMP_2_Y, cw * 0.06f, strength);
        }

        // Shock wave on a bass drop
        if (ring < 1) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(8 * (1 - ring) + 1);
            paint.setColor(glow);
            paint.setAlpha((int) (220 * (1 - ring)));
            float rx = w * (0.2f + ring * 0.45f);
            canvas.drawOval(new RectF(w / 2 - rx, h * 0.8f - rx * 0.25f,
                    w / 2 + rx, h * 0.8f + rx * 0.25f), paint);
            paint.setStyle(Paint.Style.FILL);
            ring += 0.05f;
        }
        postInvalidateDelayed(33);
    }

    private void light(Canvas canvas, float x, float y, float radius, int colour, int alpha) {
        int inner = (colour & 0x00FFFFFF) | (Math.min(255, alpha) << 24);
        paint.setShader(new RadialGradient(x, y, Math.max(1, radius), inner,
                colour & 0x00FFFFFF, Shader.TileMode.CLAMP));
        paint.setAlpha(255);
        canvas.drawCircle(x, y, Math.max(1, radius), paint);
        paint.setShader(null);
    }

    private void lamp(Canvas canvas, float x, float y, float radius, int strength) {
        if (strength <= 0) return;
        light(canvas, x, y, radius, Color.rgb(215, 235, 255), strength);
        light(canvas, x, y, radius * 0.35f, Color.WHITE, strength);
    }

    private static final float LAMP_1_X = 0.639f, LAMP_1_Y = 0.548f, LAMP_2_X = 0.965f, LAMP_2_Y = 0.523f;
}
