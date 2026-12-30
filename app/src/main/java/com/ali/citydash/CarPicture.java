package com.ali.citydash;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** A simple built-in side view of a sedan, drawn in the chosen colour. */
final class CarPicture {
    static final String[] NAMES = {"Silver", "White", "Grey", "Black", "Blue", "Red"};
    private static final String[] COLOURS =
            {"#B9BEC7", "#F1F2F4", "#6C717C", "#2B2D33", "#2D5A9E", "#B3302B"};

    static Bitmap draw(int colour) {
        Bitmap bitmap = Bitmap.createBitmap(1000, 420, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Shadow
        paint.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawOval(new RectF(60, 340, 950, 385), paint);

        // Body
        Path body = new Path();
        body.moveTo(55, 300);
        body.quadTo(45, 235, 95, 215);
        body.quadTo(160, 190, 290, 180);
        body.quadTo(390, 90, 490, 85);
        body.quadTo(620, 75, 690, 110);
        body.lineTo(790, 175);
        body.quadTo(900, 180, 940, 200);
        body.quadTo(965, 240, 950, 305);
        body.quadTo(940, 325, 900, 325);
        body.lineTo(90, 325);
        body.quadTo(60, 322, 55, 300);
        body.close();
        paint.setColor(Color.parseColor(COLOURS[colour]));
        canvas.drawPath(body, paint);

        // Windows
        paint.setColor(Color.parseColor("#1C2333"));
        Path front = new Path();
        front.moveTo(325, 180);
        front.quadTo(405, 105, 500, 101);
        front.lineTo(515, 180);
        front.close();
        canvas.drawPath(front, paint);
        Path rear = new Path();
        rear.moveTo(535, 101);
        rear.quadTo(630, 93, 680, 120);
        rear.lineTo(755, 175);
        rear.lineTo(550, 180);
        rear.close();
        canvas.drawPath(rear, paint);

        // Door lines and handles
        paint.setColor(Color.argb(110, 0, 0, 0));
        paint.setStrokeWidth(3);
        canvas.drawLine(532, 185, 532, 305, paint);
        canvas.drawLine(320, 188, 335, 305, paint);
        canvas.drawLine(735, 185, 705, 280, paint);
        canvas.drawRoundRect(new RectF(465, 205, 510, 216), 5, 5, paint);
        canvas.drawRoundRect(new RectF(665, 205, 710, 216), 5, 5, paint);

        // Lights
        paint.setColor(Color.parseColor("#FFF3C4"));
        canvas.drawOval(new RectF(70, 222, 145, 245), paint);
        paint.setColor(Color.parseColor("#E5533D"));
        canvas.drawRoundRect(new RectF(900, 208, 950, 245), 10, 10, paint);

        // Wheels
        for (int x : new int[]{230, 775}) {
            paint.setColor(Color.parseColor("#0E1119"));
            canvas.drawCircle(x, 310, 78, paint);
            paint.setColor(Color.parseColor("#17181C"));
            canvas.drawCircle(x, 310, 66, paint);
            paint.setColor(Color.parseColor("#C9CDD4"));
            canvas.drawCircle(x, 310, 42, paint);
            paint.setColor(Color.parseColor("#4A4E58"));
            paint.setStrokeWidth(9);
            for (int i = 0; i < 5; i++) {
                double angle = Math.toRadians(i * 72 - 90);
                canvas.drawLine(x, 310, x + (float) Math.cos(angle) * 38,
                        310 + (float) Math.sin(angle) * 38, paint);
            }
            canvas.drawCircle(x, 310, 11, paint);
        }
        return bitmap;
    }
}
