package com.ninetiesphone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * What the driving game shares with the rest of the app: the colour palette and its names, small
 * colour helpers, the repeatable per-place random number, the smiling star, and the confetti.
 */
final class Rides {
    static final String[] NAMES = {"red", "blue", "green", "yellow", "orange", "purple", "pink"};
    static final int[] COLORS = {
            Color.parseColor("#E5484D"), Color.parseColor("#2F86E0"), Color.parseColor("#2FA36B"),
            Color.parseColor("#F5C518"), Color.parseColor("#F2843B"), Color.parseColor("#7C5CE0"),
            Color.parseColor("#EC6BAE")};
    private static final int DARK = Color.parseColor("#2B2A33");
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF R = new RectF();

    private Rides() {
    }

    // ---- small helpers ------------------------------------------------------------------------

    static int shade(int color, float f) {
        return Color.rgb(Math.min(255, (int) (Color.red(color) * f)),
                Math.min(255, (int) (Color.green(color) * f)),
                Math.min(255, (int) (Color.blue(color) * f)));
    }

    static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /** A repeatable "random" number in [0, 1) for a place in the world, so scenery never changes. */
    static float rnd(int a, int b) {
        long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return (h >>> 11) / (float) (1L << 53);
    }

    static int saved(Context c, String key, int fallback) {
        return c.getSharedPreferences("rides", Context.MODE_PRIVATE).getInt(key, fallback);
    }

    static void save(Context c, String key, int value) {
        c.getSharedPreferences("rides", Context.MODE_PRIVATE).edit().putInt(key, value).apply();
    }

    private static void disc(Canvas c, float x, float y, float r, int color) {
        P.setStyle(Paint.Style.FILL);
        P.setColor(color);
        c.drawCircle(x, y, r, P);
    }

    private static final Path STAR = new Path();

    static {
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = (i % 2 == 0) ? 1f : 0.48f;
            float x = (float) Math.cos(a) * rr;
            float y = (float) Math.sin(a) * rr;
            if (i == 0) {
                STAR.moveTo(x, y);
            } else {
                STAR.lineTo(x, y);
            }
        }
        STAR.close();
    }

    /** A five-point star with a smile, drawn pointing up. The outline is built once. */
    static void star(Canvas c, float cx, float cy, float r, int fill, int edge) {
        c.save();
        c.translate(cx, cy);
        c.scale(r, r);
        P.setStyle(Paint.Style.FILL);
        P.setColor(fill);
        c.drawPath(STAR, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeJoin(Paint.Join.ROUND);
        P.setStrokeWidth(0.14f);
        P.setColor(edge);
        c.drawPath(STAR, P);
        P.setStrokeJoin(Paint.Join.MITER);
        disc(c, -0.2f, -0.05f, 0.07f, DARK);
        disc(c, 0.2f, -0.05f, 0.07f, DARK);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(0.07f);
        P.setColor(DARK);
        R.set(-0.2f, -0.05f, 0.2f, 0.28f);
        c.drawArc(R, 20, 140, false, P);
        c.restore();
    }

    // ---- confetti -----------------------------------------------------------------------------

    /** A shower of coloured paper for finishing something. Harmless and short. */
    static final class Confetti {
        private final List<float[]> bits = new ArrayList<>(); // x, y, vx, vy, spin, angle, color, life
        private final Random random = new Random();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        void burst(float width, float d) {
            for (int i = 0; i < 46; i++) {
                bits.add(new float[]{random.nextFloat() * width, -20 * d - random.nextFloat() * 200 * d,
                        (random.nextFloat() - 0.5f) * 60 * d, (120 + random.nextFloat() * 120) * d,
                        (random.nextFloat() - 0.5f) * 9, random.nextFloat() * 6.28f,
                        COLORS[random.nextInt(COLORS.length)], 4f});
            }
        }

        boolean active() {
            return !bits.isEmpty();
        }

        void draw(Canvas c, float dt, float d, float height) {
            for (Iterator<float[]> it = bits.iterator(); it.hasNext(); ) {
                float[] b = it.next();
                b[0] += b[2] * dt;
                b[1] += b[3] * dt;
                b[5] += b[4] * dt;
                b[7] -= dt;
                if (b[7] <= 0 || b[1] > height + 40 * d) {
                    it.remove();
                    continue;
                }
                paint.setColor((int) b[6]);
                c.save();
                c.translate(b[0], b[1]);
                c.rotate((float) Math.toDegrees(b[5]));
                c.drawRect(-6 * d, -3 * d, 6 * d, 3 * d, paint);
                c.restore();
            }
        }
    }
}
