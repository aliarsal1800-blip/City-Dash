package com.ali.citydash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Start-up show: wings emblem, then the car with the welcome message. Tap to skip. */
class Intro extends FrameLayout {
    private final Runnable showCar, finish;

    Intro(Context context, Drawable car, boolean headlights, String title, String message,
          Runnable speak) {
        super(context);
        setBackground(new Backdrop());
        setClickable(true);

        View wings = new Wings(context);
        addView(wings, new LayoutParams(-1, -1));

        LinearLayout scene = new LinearLayout(context);
        scene.setOrientation(LinearLayout.VERTICAL);
        scene.setGravity(Gravity.CENTER_HORIZONTAL);
        scene.setPadding(40, 20, 40, 40);
        scene.setAlpha(0);
        CarStage stage = new CarStage(context);
        if (car != null && car.getConstantState() != null) {
            stage.setImageDrawable(car.getConstantState().newDrawable().mutate());
        }
        stage.headlights = headlights;
        scene.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        scene.addView(line(context, title, 30));
        scene.addView(line(context, message, 16));
        addView(scene, new LayoutParams(-1, -1));

        showCar = () -> {
            wings.animate().alpha(0).setDuration(500);
            stage.restart();
            scene.animate().alpha(1).setDuration(800);
            speak.run();
        };
        finish = this::close;
        setOnClickListener(v -> close());
        postDelayed(showCar, 2200);
        // Longer messages stay on screen longer.
        postDelayed(finish, 2200 + Math.max(6000, message.length() * 90L));
    }

    private void close() {
        removeCallbacks(showCar);
        removeCallbacks(finish);
        setClickable(false);
        animate().alpha(0).setDuration(600).withEndAction(() -> {
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null) parent.removeView(this);
        });
    }

    private TextView line(Context context, String value, int size) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    /** An original pair of wings that unfold. */
    private static class Wings extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long born = android.os.SystemClock.elapsedRealtime();

        Wings(Context context) {
            super(context);
        }

        @Override protected void onDraw(Canvas canvas) {
            float t = Math.min(1, (android.os.SystemClock.elapsedRealtime() - born) / 1400f);
            float x = getWidth() / 2f, y = getHeight() / 2f, size = getHeight() * 0.45f * t;
            paint.setColor(Color.parseColor("#BFD6FF"));
            paint.setShadowLayer(30, 0, 0, Color.parseColor("#4F8CFF"));
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 3; i++) {
                    float reach = size * (1 - i * 0.22f), drop = i * size * 0.14f;
                    Path feather = new Path();
                    feather.moveTo(x + side * 20, y + drop);
                    feather.quadTo(x + side * reach * 0.5f, y - size * 0.25f + drop,
                            x + side * reach, y - size * 0.3f + drop);
                    feather.quadTo(x + side * reach * 0.6f, y + drop,
                            x + side * 20, y + drop + size * 0.08f);
                    feather.close();
                    canvas.drawPath(feather, paint);
                }
            }
            canvas.drawCircle(x, y + size * 0.14f, size * 0.07f, paint);
            if (t < 1) invalidate();
        }
    }
}
