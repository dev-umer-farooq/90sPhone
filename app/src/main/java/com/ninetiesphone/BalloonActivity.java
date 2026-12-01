package com.ninetiesphone;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Balloons drift up; popping one says its colour and adds to the count. Nothing to lose. */
public class BalloonActivity extends Activity {
    private static final String[] NAMES = {"red", "blue", "green", "yellow", "orange", "purple", "pink"};
    private static final int[] COLORS = {
            Color.parseColor("#E5484D"), Color.parseColor("#2F86E0"), Color.parseColor("#2FA36B"),
            Color.parseColor("#F5C518"), Color.parseColor("#F2843B"), Color.parseColor("#7C5CE0"),
            Color.parseColor("#EC6BAE")};

    private Sound sound;
    private Field field;

    private static final class Balloon {
        float x;
        float y;
        float r;
        float speed;
        float sway;
        int color;
    }

    private static final class Burst {
        float x;
        float y;
        float r;
        int color;
        long start;
    }

    private final class Field extends View {
        private final List<Balloon> balloons = new ArrayList<>();
        private final List<Burst> bursts = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Random random = new Random();
        private final float d;
        private long last;
        private long lastSpawn;
        private int popped;
        boolean running;

        Field(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            text.setColor(Ui.INK);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        }

        private void spawn() {
            Balloon b = new Balloon();
            b.r = (48 + random.nextInt(22)) * d;
            b.x = b.r + random.nextFloat() * Math.max(1, getWidth() - 2 * b.r);
            b.y = getHeight() + b.r * 1.4f;
            b.speed = (46 + random.nextInt(34)) * d; // points per second: slow enough for small hands
            b.sway = random.nextFloat() * 6.28f;
            b.color = random.nextInt(COLORS.length);
            balloons.add(b);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            long now = System.currentTimeMillis();
            float dt = last == 0 ? 0 : Math.min(0.05f, (now - last) / 1000f);
            last = now;
            if (getWidth() > 0 && balloons.size() < 6 && now - lastSpawn > 850) {
                spawn();
                lastSpawn = now;
            }

            text.setTextSize(64 * d);
            canvas.drawText(String.valueOf(popped), getWidth() / 2f, 130 * d, text);

            for (Iterator<Balloon> it = balloons.iterator(); it.hasNext(); ) {
                Balloon b = it.next();
                b.y -= b.speed * dt;
                b.sway += dt * 1.6f;
                float x = b.x + (float) Math.sin(b.sway) * 10 * d;
                if (b.y < -b.r * 2) {
                    it.remove();
                    continue;
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2 * d);
                paint.setColor(0x66000000);
                canvas.drawLine(x, b.y + b.r * 1.2f, x, b.y + b.r * 2.2f, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(COLORS[b.color]);
                canvas.drawOval(new RectF(x - b.r * 0.84f, b.y - b.r, x + b.r * 0.84f, b.y + b.r * 1.08f), paint);
                Path knot = new Path();
                knot.moveTo(x, b.y + b.r * 1.02f);
                knot.lineTo(x - b.r * 0.14f, b.y + b.r * 1.24f);
                knot.lineTo(x + b.r * 0.14f, b.y + b.r * 1.24f);
                knot.close();
                canvas.drawPath(knot, paint);
                paint.setColor(0x55FFFFFF);
                canvas.drawOval(new RectF(x - b.r * 0.5f, b.y - b.r * 0.7f, x - b.r * 0.2f, b.y - b.r * 0.2f), paint);
            }

            for (Iterator<Burst> it = bursts.iterator(); it.hasNext(); ) {
                Burst s = it.next();
                float t = (now - s.start) / 320f;
                if (t >= 1f) {
                    it.remove();
                    continue;
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(8 * d * (1 - t));
                paint.setColor(COLORS[s.color]);
                paint.setAlpha((int) (255 * (1 - t)));
                canvas.drawCircle(s.x, s.y, s.r * (0.6f + t), paint);
                paint.setAlpha(255);
            }
            if (running) {
                postInvalidateOnAnimation();
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() != MotionEvent.ACTION_DOWN
                    && e.getActionMasked() != MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            float tx = e.getX(e.getActionIndex());
            float ty = e.getY(e.getActionIndex());
            // Topmost balloon first; the touch area is a little bigger than the balloon.
            for (int i = balloons.size() - 1; i >= 0; i--) {
                Balloon b = balloons.get(i);
                float x = b.x + (float) Math.sin(b.sway) * 10 * d;
                if (Math.hypot(tx - x, ty - b.y) <= b.r * 1.25f) {
                    balloons.remove(i);
                    Burst s = new Burst();
                    s.x = x;
                    s.y = b.y;
                    s.r = b.r;
                    s.color = b.color;
                    s.start = System.currentTimeMillis();
                    bursts.add(s);
                    popped++;
                    String name = NAMES[b.color];
                    sound.play("sounds/pop.m4a", () -> sound.say(name + "."));
                    break;
                }
            }
            return true;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        sound = new Sound(this);
        field = new Field(this);
        field.setBackground(Ui.background());
        setContentView(field);
        Ui.backButton(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        field.running = true;
        field.last = 0;
        field.invalidate();
    }

    @Override
    protected void onPause() {
        super.onPause();
        field.running = false;
        sound.stop();
    }
}
