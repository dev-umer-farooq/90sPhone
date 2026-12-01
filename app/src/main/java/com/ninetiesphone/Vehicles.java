package com.ninetiesphone;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.MaskFilter;
import android.graphics.BlurMaskFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.HashMap;
import java.util.Map;

/**
 * The vehicles of the driving game, seen from above and pointing up. Each one is painted once
 * into a bitmap (with soft shading, glass, lights and a shadow) and then only drawn, rotated,
 * which keeps the game smooth on a budget phone and lets the pictures look properly finished.
 */
final class Vehicles {
    static final int CAR = 0, TAXI = 1, AMBULANCE = 2, FIRE = 3, BUS = 4, TRUCK = 5, TRACTOR = 6, DIGGER = 7;
    static final int COUNT = 8;
    static final String[] NAMES = {"Car", "Taxi", "Ambulance", "Fire truck", "School bus", "Truck", "Tractor",
            "Digger"};
    /** Width and length in dp. */
    static final float[] W = {36, 36, 40, 42, 44, 42, 40, 42};
    static final float[] L = {66, 66, 78, 96, 104, 96, 62, 82};
    /** Extra room around a vehicle in its bitmap, in dp, for the shadow. */
    static final float PAD = 10;

    static boolean paintable(int kind) {
        return kind == CAR || kind == TRUCK || kind == TRACTOR || kind == DIGGER;
    }

    /** The vehicles that have flashing lights and a siren. */
    static boolean siren(int kind) {
        return kind == AMBULANCE || kind == FIRE;
    }

    private static final Map<Long, Bitmap> CACHE = new HashMap<>();
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF R = new RectF();
    private static final int GLASS_HI = Color.parseColor("#8EC3EE");
    private static final int GLASS_LO = Color.parseColor("#2E5E8C");
    private static final int TYRE = Color.parseColor("#26252C");

    private Vehicles() {
    }

    /** The picture of a vehicle at the given scale (pixels per dp). state 1 is the digger's raised arm. */
    static Bitmap sprite(float scale, int kind, int colorIndex, int state) {
        if (!paintable(kind)) {
            colorIndex = 0;
        }
        long key = ((long) Math.round(scale * 100) << 20) | (kind << 12) | (colorIndex << 4) | state;
        Bitmap b = CACHE.get(key);
        if (b == null) {
            b = paint(scale, kind, Rides.COLORS[colorIndex], state);
            CACHE.put(key, b);
        }
        return b;
    }

    private static Bitmap paint(float s, int kind, int color, int state) {
        float w = W[kind], l = L[kind];
        Bitmap bmp = Bitmap.createBitmap((int) ((w + 2 * PAD) * s), (int) ((l + 2 * PAD) * s), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.scale(s, s);
        c.translate(w / 2 + PAD, l / 2 + PAD);
        // soft shadow
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(70, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(4.5f, BlurMaskFilter.Blur.NORMAL));
        R.set(-w / 2 + 1, -l / 2 + 4, w / 2 + 3, l / 2 + 5);
        c.drawRoundRect(R, 9, 9, P);
        P.setMaskFilter((MaskFilter) null);
        switch (kind) {
            case CAR:
                car(c, color, false);
                break;
            case TAXI:
                car(c, Color.parseColor("#F7C61B"), true);
                break;
            case AMBULANCE:
                ambulance(c);
                break;
            case FIRE:
                fire(c);
                break;
            case BUS:
                bus(c);
                break;
            case TRUCK:
                truck(c, color);
                break;
            case TRACTOR:
                tractor(c, color);
                break;
            default:
                digger(c, color, state);
                break;
        }
        return bmp;
    }

    // ---- drawing helpers ----------------------------------------------------------------------

    private static void rr(Canvas c, float l, float t, float r, float b, float rad, int color) {
        P.setShader(null);
        P.setStyle(Paint.Style.FILL);
        P.setColor(color);
        R.set(l, t, r, b);
        c.drawRoundRect(R, rad, rad, P);
    }

    /** A rounded panel shaded like a gently curved surface, lit from the left, with a thin edge. */
    private static void panel(Canvas c, float l, float t, float r, float b, float rad, int color) {
        P.setStyle(Paint.Style.FILL);
        P.setShader(new LinearGradient(l, 0, r, 0,
                new int[]{Rides.shade(color, 0.74f), Rides.shade(color, 1.1f), Rides.shade(color, 0.9f)},
                new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP));
        R.set(l, t, r, b);
        c.drawRoundRect(R, rad, rad, P);
        P.setShader(null);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(0.9f);
        P.setColor(Rides.shade(color, 0.55f));
        c.drawRoundRect(R, rad, rad, P);
        P.setStyle(Paint.Style.FILL);
        P.setColor(Color.argb(60, 255, 255, 255));
        R.set(l + (r - l) * 0.14f, t + rad * 0.5f, l + (r - l) * 0.32f, b - rad * 0.5f);
        c.drawRoundRect(R, 2, 2, P);
    }

    private static void glass(Canvas c, float l, float t, float r, float b, float rad) {
        P.setStyle(Paint.Style.FILL);
        P.setShader(new LinearGradient(0, t, 0, b, GLASS_HI, GLASS_LO, Shader.TileMode.CLAMP));
        R.set(l, t, r, b);
        c.drawRoundRect(R, rad, rad, P);
        P.setShader(null);
        P.setColor(Color.argb(90, 255, 255, 255));
        R.set(l + 1.5f, t + 1.2f, l + (r - l) * 0.4f, b - 1.2f);
        c.drawRoundRect(R, rad / 2, rad / 2, P);
    }

    private static void wheel(Canvas c, float cx, float cy, float w, float h) {
        rr(c, cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, w * 0.35f, TYRE);
    }

    private static void lamp(Canvas c, float x, float y, float r, int color) {
        P.setShader(null);
        P.setStyle(Paint.Style.FILL);
        P.setColor(Color.argb(110, Color.red(color), Color.green(color), Color.blue(color)));
        c.drawCircle(x, y, r * 1.6f, P);
        P.setColor(color);
        c.drawCircle(x, y, r, P);
        P.setColor(Color.argb(150, 255, 255, 255));
        c.drawCircle(x - r * 0.25f, y - r * 0.25f, r * 0.4f, P);
    }

    private static void heads(Canvas c, float hw, float y) {
        lamp(c, -hw, y, 2.3f, Color.parseColor("#FFF3B8"));
        lamp(c, hw, y, 2.3f, Color.parseColor("#FFF3B8"));
    }

    private static void tails(Canvas c, float hw, float y) {
        lamp(c, -hw, y, 2f, Color.parseColor("#FF4D4D"));
        lamp(c, hw, y, 2f, Color.parseColor("#FF4D4D"));
    }

    // ---- the vehicles -------------------------------------------------------------------------

    private static void car(Canvas c, int color, boolean taxi) {
        float w = W[CAR], l = L[CAR];
        float hw = w / 2, hl = l / 2;
        wheel(c, -hw + 1, -hl + 15, 5, 11);
        wheel(c, hw - 1, -hl + 15, 5, 11);
        wheel(c, -hw + 1, hl - 15, 5, 11);
        wheel(c, hw - 1, hl - 15, 5, 11);
        // mirrors
        rr(c, -hw - 2.5f, -hl + 24, -hw + 3, -hl + 28, 2, Rides.shade(color, 0.8f));
        rr(c, hw - 3, -hl + 24, hw + 2.5f, -hl + 28, 2, Rides.shade(color, 0.8f));
        panel(c, -hw + 2, -hl, hw - 2, hl, 12, color);
        // bonnet and boot lines
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(0.8f);
        P.setColor(Rides.shade(color, 0.6f));
        c.drawLine(-hw + 6, -hl + 17, hw - 6, -hl + 17, P);
        c.drawLine(-hw + 6, hl - 13, hw - 6, hl - 13, P);
        // cabin: windscreen, roof, rear window
        glass(c, -hw + 5.5f, -hl + 18, hw - 5.5f, -hl + 28, 3);
        panel(c, -hw + 5, -hl + 27, hw - 5, hl - 22, 4, Rides.mix(color, Color.WHITE, 0.12f));
        glass(c, -hw + 6.5f, hl - 23, hw - 6.5f, hl - 15, 3);
        heads(c, hw - 7, -hl + 3.5f);
        tails(c, hw - 7, hl - 3);
        if (taxi) {
            for (int i = 0; i < 6; i++) {
                rr(c, -hw + 2.2f + i * 5.3f, -hl + 31 + 0f, -hw + 2.2f + i * 5.3f + 2.6f, -hl + 33.5f, 0.6f,
                        Color.argb(200, 30, 30, 30));
            }
            rr(c, -9, -3.5f, 9, 3.5f, 2.5f, Color.parseColor("#FFFFFF"));
            rr(c, -6.5f, -2f, 6.5f, 2f, 1.5f, Color.parseColor("#2B2A33"));
        }
    }

    private static void ambulance(Canvas c) {
        float hw = W[AMBULANCE] / 2, hl = L[AMBULANCE] / 2;
        int white = Color.parseColor("#F7F8FA");
        wheel(c, -hw + 1, -hl + 16, 5, 12);
        wheel(c, hw - 1, -hl + 16, 5, 12);
        wheel(c, -hw + 1, hl - 15, 5, 12);
        wheel(c, hw - 1, hl - 15, 5, 12);
        rr(c, -hw - 2.5f, -hl + 25, -hw + 3, -hl + 29, 2, Color.parseColor("#C9CDD4"));
        rr(c, hw - 3, -hl + 25, hw + 2.5f, -hl + 29, 2, Color.parseColor("#C9CDD4"));
        panel(c, -hw + 2, -hl, hw - 2, hl, 11, white);
        glass(c, -hw + 5.5f, -hl + 17, hw - 5.5f, -hl + 28, 3);
        // red side stripes and the cross
        rr(c, -hw + 2.2f, -hl + 35, -hw + 6, hl - 6, 1, Color.parseColor("#E5484D"));
        rr(c, hw - 6, -hl + 35, hw - 2.2f, hl - 6, 1, Color.parseColor("#E5484D"));
        rr(c, -3.4f, 3, 3.4f, 21, 1.5f, Color.parseColor("#E5484D"));
        rr(c, -8.5f, 8.5f, 8.5f, 15.5f, 1.5f, Color.parseColor("#E5484D"));
        // light bar
        rr(c, -hw + 5, -hl + 31, hw - 5, -hl + 36, 2, Color.parseColor("#9AA0AA"));
        heads(c, hw - 7, -hl + 3.5f);
        tails(c, hw - 7, hl - 3);
    }

    private static void fire(Canvas c) {
        float hw = W[FIRE] / 2, hl = L[FIRE] / 2;
        int red = Color.parseColor("#E23B3B");
        wheel(c, -hw + 1, -hl + 17, 5.5f, 13);
        wheel(c, hw - 1, -hl + 17, 5.5f, 13);
        wheel(c, -hw + 1, hl - 18, 5.5f, 13);
        wheel(c, hw - 1, hl - 18, 5.5f, 13);
        wheel(c, -hw + 1, hl - 32, 5.5f, 13);
        wheel(c, hw - 1, hl - 32, 5.5f, 13);
        panel(c, -hw + 2, -hl, hw - 2, hl, 11, red);
        glass(c, -hw + 5.5f, -hl + 17, hw - 5.5f, -hl + 28, 3);
        rr(c, -hw + 4, -hl + 29, hw - 4, -hl + 37, 3, Rides.shade(red, 0.82f));
        // ladder on the roof of the back
        rr(c, -8.5f, -hl + 41, 8.5f, hl - 6, 2, Color.parseColor("#C9CDD4"));
        for (float y = -hl + 44; y < hl - 8; y += 5.5f) {
            rr(c, -7.5f, y, 7.5f, y + 1.8f, 0.5f, Color.parseColor("#F4F5F7"));
        }
        rr(c, -8.5f, -hl + 41, -6.4f, hl - 6, 1, Color.parseColor("#8A8F99"));
        rr(c, 6.4f, -hl + 41, 8.5f, hl - 6, 1, Color.parseColor("#8A8F99"));
        // white stripe and lights
        rr(c, -hw + 3, -hl + 38, -hw + 5.5f, hl - 6, 1, Color.parseColor("#FFF4D6"));
        rr(c, hw - 5.5f, -hl + 38, hw - 3, hl - 6, 1, Color.parseColor("#FFF4D6"));
        rr(c, -hw + 8, -hl + 31, hw - 8, -hl + 35, 2, Color.parseColor("#9AA0AA"));
        heads(c, hw - 8, -hl + 3.5f);
        tails(c, hw - 8, hl - 3);
    }

    private static void bus(Canvas c) {
        float hw = W[BUS] / 2, hl = L[BUS] / 2;
        int yellow = Color.parseColor("#F7B500");
        wheel(c, -hw + 1, -hl + 17, 5.5f, 13);
        wheel(c, hw - 1, -hl + 17, 5.5f, 13);
        wheel(c, -hw + 1, hl - 20, 5.5f, 13);
        wheel(c, hw - 1, hl - 20, 5.5f, 13);
        rr(c, -hw - 2.5f, -hl + 22, -hw + 3, -hl + 26, 2, Color.parseColor("#26252C"));
        rr(c, hw - 3, -hl + 22, hw + 2.5f, -hl + 26, 2, Color.parseColor("#26252C"));
        panel(c, -hw + 2, -hl, hw - 2, hl, 10, yellow);
        glass(c, -hw + 5.5f, -hl + 14, hw - 5.5f, -hl + 25, 3);
        // roof ridges and hatches
        P.setStyle(Paint.Style.FILL);
        for (float y = -hl + 29; y < hl - 12; y += 11) {
            rr(c, -hw + 6, y, hw - 6, y + 2.2f, 1, Rides.shade(yellow, 0.8f));
        }
        rr(c, -7, -hl + 40, 7, -hl + 54, 3, Rides.mix(yellow, Color.WHITE, 0.3f));
        rr(c, -7, hl - 38, 7, hl - 24, 3, Rides.mix(yellow, Color.WHITE, 0.3f));
        // black side bands, red flashers
        rr(c, -hw + 2.2f, -hl + 28, -hw + 4.5f, hl - 8, 1, Color.parseColor("#2B2A33"));
        rr(c, hw - 4.5f, -hl + 28, hw - 2.2f, hl - 8, 1, Color.parseColor("#2B2A33"));
        lamp(c, -hw + 8, -hl + 29, 2f, Color.parseColor("#FF6B3D"));
        lamp(c, hw - 8, -hl + 29, 2f, Color.parseColor("#FF6B3D"));
        heads(c, hw - 8, -hl + 3);
        tails(c, hw - 8, hl - 3);
    }

    private static void truck(Canvas c, int color) {
        float hw = W[TRUCK] / 2, hl = L[TRUCK] / 2;
        wheel(c, -hw + 1, -hl + 15, 5.5f, 13);
        wheel(c, hw - 1, -hl + 15, 5.5f, 13);
        wheel(c, -hw + 1, hl - 14, 5.5f, 13);
        wheel(c, hw - 1, hl - 14, 5.5f, 13);
        wheel(c, -hw + 1, hl - 28, 5.5f, 13);
        wheel(c, hw - 1, hl - 28, 5.5f, 13);
        // load bed first (it sits behind the cab)
        int box = Color.parseColor("#D9A66B");
        panel(c, -hw + 2, -hl + 30, hw - 2, hl, 5, box);
        P.setStyle(Paint.Style.FILL);
        for (float y = -hl + 36; y < hl - 6; y += 8) {
            rr(c, -hw + 5, y, hw - 5, y + 1.6f, 0.8f, Rides.shade(box, 0.72f));
        }
        rr(c, -hw + 4, -hl + 31, hw - 4, -hl + 35, 1.5f, Rides.shade(box, 0.62f));
        // cab in the chosen colour
        panel(c, -hw + 2, -hl, hw - 2, -hl + 31, 9, color);
        glass(c, -hw + 5.5f, -hl + 11, hw - 5.5f, -hl + 20, 3);
        rr(c, -hw + 5, -hl + 21.5f, hw - 5, -hl + 28, 3, Rides.mix(color, Color.WHITE, 0.12f));
        rr(c, -hw - 2.5f, -hl + 12, -hw + 3, -hl + 16, 2, Rides.shade(color, 0.8f));
        rr(c, hw - 3, -hl + 12, hw + 2.5f, -hl + 16, 2, Rides.shade(color, 0.8f));
        heads(c, hw - 7, -hl + 3);
        tails(c, hw - 7, hl - 3);
    }

    private static void tractor(Canvas c, int color) {
        float hw = W[TRACTOR] / 2, hl = L[TRACTOR] / 2;
        // big back wheels with tread, small front wheels
        for (int side = -1; side <= 1; side += 2) {
            float cx = side * (hw - 3);
            rr(c, cx - 5.5f, hl - 31, cx + 5.5f, hl - 3, 4, TYRE);
            P.setColor(Color.argb(120, 90, 90, 100));
            for (float y = hl - 29; y < hl - 4; y += 4.2f) {
                c.drawRect(cx - 5.5f, y, cx + 5.5f, y + 1.1f, P);
            }
            rr(c, side * (hw - 6) - 3, -hl + 4, side * (hw - 6) + 3, -hl + 17, 2.5f, TYRE);
        }
        // engine and bonnet
        panel(c, -9, -hl + 1, 9, 6, 7, color);
        rr(c, -3.5f, -hl + 4, 3.5f, -hl + 14, 2, Rides.shade(color, 0.7f));
        lamp(c, -6.5f, -hl + 2.5f, 2f, Color.parseColor("#FFF3B8"));
        lamp(c, 6.5f, -hl + 2.5f, 2f, Color.parseColor("#FFF3B8"));
        // rear body and cabin
        panel(c, -hw + 6, 3, hw - 6, hl - 2, 6, Rides.shade(color, 0.9f));
        rr(c, -8, 8, 8, 25, 4, Color.parseColor("#E9EEF2"));
        glass(c, -6.5f, 10, 6.5f, 23, 3);
        // exhaust
        rr(c, 6, -hl + 5, 8.8f, -hl + 9, 1.2f, Color.parseColor("#4A4A52"));
    }

    private static void digger(Canvas c, int color, int state) {
        float hw = W[DIGGER] / 2, hl = L[DIGGER] / 2;
        // tracks
        for (int side = -1; side <= 1; side += 2) {
            float cx = side * (hw - 6);
            rr(c, cx - 6, -hl + 22, cx + 6, hl, 6, TYRE);
            P.setColor(Color.argb(130, 110, 110, 120));
            for (float y = -hl + 25; y < hl - 3; y += 4.4f) {
                c.drawRect(cx - 6, y, cx + 6, y + 1.2f, P);
            }
        }
        // the arm (drawn before the body so it tucks under the cab)
        int dark = Rides.shade(color, 0.78f);
        float reach = state == 0 ? 1f : 0.62f;
        float tip = -hl + 22 - 3 - 30 * reach;
        rr(c, -3.4f, tip, 3.4f, -hl + 30, 2.5f, dark);
        rr(c, -2, tip + 2, 2, -hl + 26, 1.5f, Rides.shade(color, 1.1f));
        // bucket
        float bw = state == 0 ? 17 : 21;
        float bh = state == 0 ? 11 : 15;
        P.setStyle(Paint.Style.FILL);
        P.setShader(new LinearGradient(-bw / 2, 0, bw / 2, 0, new int[]{Color.parseColor("#6E7480"),
                Color.parseColor("#B8BEC9"), Color.parseColor("#6E7480")}, null, Shader.TileMode.CLAMP));
        R.set(-bw / 2, tip - bh + 3, bw / 2, tip + 3);
        c.drawRoundRect(R, 3, 3, P);
        P.setShader(null);
        P.setColor(Color.parseColor("#4A4F59"));
        for (float x = -bw / 2 + 2.5f; x < bw / 2 - 1; x += 4.5f) {
            c.drawRect(x, tip - bh + 3, x + 2.4f, tip - bh + 6.5f, P);
        }
        // body, engine and cab
        panel(c, -hw + 4, -hl + 22, hw - 4, hl - 2, 9, color);
        panel(c, -hw + 8, -hl + 38, hw - 8, hl - 6, 6, Rides.shade(color, 0.92f));
        rr(c, -hw + 8, -hl + 27, hw - 8, -hl + 38, 4, Rides.mix(color, Color.WHITE, 0.15f));
        glass(c, -hw + 9.5f, -hl + 28.5f, hw - 9.5f, -hl + 36.5f, 2.5f);
        // beacon
        lamp(c, 0, hl - 12, 2.6f, Color.parseColor("#FF9F1C"));
    }

    /** Where the flashing lights sit on a siren vehicle, in dp from its middle: {x1, y1, x2, y2}. */
    static float[] lightBar(int kind) {
        if (kind == AMBULANCE) {
            return new float[]{-6.5f, -L[kind] / 2 + 33.5f, 6.5f, -L[kind] / 2 + 33.5f};
        }
        return new float[]{-7f, -L[kind] / 2 + 33f, 7f, -L[kind] / 2 + 33f};
    }
}
