package com.ninetiesphone;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * The things in the driving world, seen from above: houses, trees, ponds, barns, animals and the
 * ground textures. Each is painted once into a bitmap and then only drawn, so the world can look
 * finished (soft shadows, shading) and still run smoothly on a budget phone.
 */
final class Scenery {
    // prop kinds
    static final int HOUSE = 0, TREE = 1, PINE = 2, PALM = 3, CACTUS = 4, BUSH = 5, ROCK = 6, BARN = 7, SILO = 8,
            HAY = 9, POND = 10, FIELD = 11, SNOWMAN = 12, IGLOO = 13, UMBRELLA = 14, FLOWERS = 15,
            FOUNTAIN = 16, SNOWPINE = 17, DUNE = 18, SHOP = 19;
    // animal kinds
    static final int SHEEP = 0, COW = 1, DUCK = 2;
    static final String[] ANIMAL_NAMES = {"sheep", "cow", "duck"};

    private static final Map<String, Bitmap> CACHE = new HashMap<>();
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF R = new RectF();
    static float scale = 2.5f;

    interface Art {
        void draw(Canvas c);
    }

    private Scenery() {
    }

    /** A picture w by h dp (plus a margin for shadow), painted around its middle. */
    static Bitmap get(String key, float w, float h, Art art) {
        Bitmap b = CACHE.get(key);
        if (b == null) {
            float pad = 9;
            b = Bitmap.createBitmap((int) ((w + 2 * pad) * scale), (int) ((h + 2 * pad) * scale), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.scale(scale, scale);
            c.translate(w / 2 + pad, h / 2 + pad);
            art.draw(c);
            CACHE.put(key, b);
        }
        return b;
    }

    static final float PAD = 9;

    // ---- helpers ------------------------------------------------------------------------------

    private static void shadow(Canvas c, float l, float t, float r, float b, float rad) {
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(60, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        R.set(l + 3, t + 4, r + 3, b + 4);
        c.drawRoundRect(R, rad, rad, P);
        P.setMaskFilter(null);
    }

    private static void ball(Canvas c, float x, float y, float r, int color) {
        P.setStyle(Paint.Style.FILL);
        P.setShader(new RadialGradient(x - r * 0.3f, y - r * 0.35f, r * 1.35f,
                new int[]{Rides.mix(color, Color.WHITE, 0.35f), color, Rides.shade(color, 0.68f)},
                new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, P);
        P.setShader(null);
    }

    private static void rect(Canvas c, float l, float t, float r, float b, float rad, int color) {
        P.setStyle(Paint.Style.FILL);
        P.setShader(null);
        P.setColor(color);
        R.set(l, t, r, b);
        c.drawRoundRect(R, rad, rad, P);
    }

    // ---- ground textures ----------------------------------------------------------------------

    private static final Shader[] GROUNDS = new Shader[4];
    private static Shader seaShader;

    /** A speckled tile that repeats across a block's ground (one tile is about 100 dp). */
    static Shader ground(int biome) {
        if (GROUNDS[biome] != null) {
            return GROUNDS[biome];
        }
        int[] base = {Color.parseColor("#8FCB7B"), Color.parseColor("#EFD59A"), Color.parseColor("#F0F5FB"),
                Color.parseColor("#F2DFA8")};
        int n = 256;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(base[biome]);
        Random rnd = new Random(biome + 5);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 380; i++) {
            float x = rnd.nextFloat() * n, y = rnd.nextFloat() * n, r = 3 + rnd.nextFloat() * 9;
            p.setColor(rnd.nextBoolean() ? Rides.shade(base[biome], 0.94f) : Rides.mix(base[biome], Color.WHITE, 0.22f));
            p.setAlpha(100);
            for (int dx = -n; dx <= n; dx += n) {
                for (int dy = -n; dy <= n; dy += n) {
                    c.drawCircle(x + dx, y + dy, r, p);
                }
            }
        }
        p.setStrokeCap(Paint.Cap.ROUND);
        if (biome == 0) {      // little grass tufts
            p.setStrokeWidth(3f);
            p.setColor(Color.parseColor("#6FB064"));
            for (int i = 0; i < 46; i++) {
                float x = rnd.nextFloat() * (n - 12) + 6, y = rnd.nextFloat() * (n - 16) + 12;
                c.drawLine(x, y, x - 4, y - 10, p);
                c.drawLine(x, y, x + 4, y - 10, p);
                c.drawLine(x, y, x, y - 12, p);
            }
        } else if (biome == 1 || biome == 3) {   // ripples in the sand
            p.setStrokeWidth(2.4f);
            p.setColor(Rides.shade(base[biome], 0.9f));
            for (int i = 0; i < 18; i++) {
                float x = rnd.nextFloat() * (n - 40) + 10, y = rnd.nextFloat() * (n - 10) + 5;
                c.drawLine(x, y, x + 16 + rnd.nextFloat() * 16, y + 2, p);
            }
        } else {                                  // sparkles in the snow
            p.setColor(Color.argb(200, 255, 255, 255));
            for (int i = 0; i < 30; i++) {
                c.drawCircle(rnd.nextFloat() * n, rnd.nextFloat() * n, 2.2f, p);
            }
        }
        BitmapShader sh = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(0.4f, 0.4f);
        sh.setLocalMatrix(m);
        GROUNDS[biome] = sh;
        return sh;
    }

    static Shader sea() {
        if (seaShader != null) {
            return seaShader;
        }
        int n = 128;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.parseColor("#3FA7DB"));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        Random rnd = new Random(9);
        for (int i = 0; i < 20; i++) {
            float x = rnd.nextFloat() * n, y = rnd.nextFloat() * n;
            p.setColor(Color.argb(rnd.nextBoolean() ? 90 : 60, 255, 255, 255));
            for (int dx = -n; dx <= n; dx += n) {
                for (int dy = -n; dy <= n; dy += n) {
                    c.drawLine(x - 9 + dx, y + dy, x + 9 + dx, y + dy, p);
                }
            }
        }
        BitmapShader sh = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(0.7f, 0.7f);
        sh.setLocalMatrix(m);
        seaShader = sh;
        return sh;
    }

    // ---- props --------------------------------------------------------------------------------

    static final int[] ROOFS = {Color.parseColor("#D2674B"), Color.parseColor("#5B7FA8"), Color.parseColor("#6BA36B"),
            Color.parseColor("#8B5E4B"), Color.parseColor("#C94B5A"), Color.parseColor("#8E7BB5")};

    /** Size in dp of a prop (width, height), used for placing and drawing it. */
    static float[] size(int kind, int variant) {
        switch (kind) {
            case HOUSE:
                return new float[]{66 + (variant % 3) * 8, 58 + ((variant / 3) % 2) * 10};
            case SHOP:
                return new float[]{92, 64};
            case TREE:
                return new float[]{52 + (variant % 3) * 7, 52 + (variant % 3) * 7};
            case PINE:
            case SNOWPINE:
                return new float[]{40 + (variant % 3) * 6, 40 + (variant % 3) * 6};
            case PALM:
                return new float[]{66, 66};
            case CACTUS:
                return new float[]{26, 26};
            case BUSH:
                return new float[]{34, 30};
            case ROCK:
                return new float[]{30 + (variant % 3) * 8, 26 + (variant % 3) * 6};
            case BARN:
                return new float[]{88, 64};
            case SILO:
                return new float[]{34, 34};
            case HAY:
                return new float[]{26, 26};
            case POND:
                return new float[]{128, 92};
            case FIELD:
                return new float[]{138, 96};
            case SNOWMAN:
                return new float[]{28, 28};
            case IGLOO:
                return new float[]{64, 78};
            case UMBRELLA:
                return new float[]{44, 44};
            case FLOWERS:
                return new float[]{62, 34};
            case FOUNTAIN:
                return new float[]{58, 58};
            default:
                return new float[]{110, 70};
        }
    }

    static Bitmap prop(int kind, int variant) {
        float[] s = size(kind, variant);
        final float w = s[0], h = s[1];
        final int v = variant;
        return get("p" + kind + "_" + variant, w, h, c -> {
            switch (kind) {
                case HOUSE:
                case SHOP:
                    house(c, w, h, v, kind == SHOP);
                    break;
                case TREE:
                    tree(c, w, v);
                    break;
                case PINE:
                    pine(c, w, v, false);
                    break;
                case SNOWPINE:
                    pine(c, w, v, true);
                    break;
                case PALM:
                    palm(c, w);
                    break;
                case CACTUS:
                    cactus(c, w);
                    break;
                case BUSH:
                    bush(c, w, v);
                    break;
                case ROCK:
                    rock(c, w, h);
                    break;
                case BARN:
                    barn(c, w, h);
                    break;
                case SILO:
                    silo(c, w);
                    break;
                case HAY:
                    hay(c, w);
                    break;
                case POND:
                    pond(c, w, h, v);
                    break;
                case FIELD:
                    field(c, w, h, v);
                    break;
                case SNOWMAN:
                    snowman(c, w);
                    break;
                case IGLOO:
                    igloo(c, w, h);
                    break;
                case UMBRELLA:
                    umbrella(c, w, v);
                    break;
                case FLOWERS:
                    flowers(c, w, h, v);
                    break;
                case FOUNTAIN:
                    fountain(c, w);
                    break;
                default:
                    dune(c, w, h, v);
                    break;
            }
        });
    }

    private static void house(Canvas c, float w, float h, int v, boolean shop) {
        int roof = shop ? Color.parseColor("#4F8FBF") : ROOFS[v % ROOFS.length];
        shadow(c, -w / 2, -h / 2, w / 2, h / 2, 5);
        // wall showing at the edge, then the two roof slopes
        rect(c, -w / 2, -h / 2, w / 2, h / 2, 5, Color.parseColor("#F3E9DA"));
        boolean ridgeAcross = w >= h;
        P.setStyle(Paint.Style.FILL);
        if (ridgeAcross) {
            P.setShader(new LinearGradient(0, -h / 2 + 3, 0, 0, Rides.mix(roof, Color.WHITE, 0.28f), roof, Shader.TileMode.CLAMP));
            R.set(-w / 2 + 3, -h / 2 + 3, w / 2 - 3, 0);
            c.drawRoundRect(R, 4, 4, P);
            P.setShader(new LinearGradient(0, 0, 0, h / 2 - 3, Rides.shade(roof, 0.82f), Rides.shade(roof, 0.62f), Shader.TileMode.CLAMP));
            R.set(-w / 2 + 3, 0, w / 2 - 3, h / 2 - 3);
            c.drawRoundRect(R, 4, 4, P);
            P.setShader(null);
            P.setColor(Color.argb(55, 0, 0, 0));
            P.setStrokeWidth(0.8f);
            for (float x = -w / 2 + 9; x < w / 2 - 4; x += 7) {
                c.drawLine(x, -h / 2 + 5, x, h / 2 - 5, P);
            }
            rect(c, -w / 2 + 3, -1.2f, w / 2 - 3, 1.2f, 1, Rides.shade(roof, 0.55f));
            rect(c, w / 2 - 18, -h / 2 + 8, w / 2 - 11, -h / 2 + 15, 1.2f, Color.parseColor("#7C6A5C"));
        } else {
            P.setShader(new LinearGradient(-w / 2 + 3, 0, 0, 0, Rides.mix(roof, Color.WHITE, 0.28f), roof, Shader.TileMode.CLAMP));
            R.set(-w / 2 + 3, -h / 2 + 3, 0, h / 2 - 3);
            c.drawRoundRect(R, 4, 4, P);
            P.setShader(new LinearGradient(0, 0, w / 2 - 3, 0, Rides.shade(roof, 0.82f), Rides.shade(roof, 0.62f), Shader.TileMode.CLAMP));
            R.set(0, -h / 2 + 3, w / 2 - 3, h / 2 - 3);
            c.drawRoundRect(R, 4, 4, P);
            P.setShader(null);
            P.setColor(Color.argb(55, 0, 0, 0));
            P.setStrokeWidth(0.8f);
            for (float y = -h / 2 + 9; y < h / 2 - 4; y += 7) {
                c.drawLine(-w / 2 + 5, y, w / 2 - 5, y, P);
            }
            rect(c, -1.2f, -h / 2 + 3, 1.2f, h / 2 - 3, 1, Rides.shade(roof, 0.55f));
            rect(c, w / 2 - 17, h / 2 - 20, w / 2 - 10, h / 2 - 13, 1.2f, Color.parseColor("#7C6A5C"));
        }
        if (shop) {   // a striped awning along the front
            for (int i = 0; i < 8; i++) {
                rect(c, -w / 2 + 6 + i * (w - 12) / 8, h / 2 - 11, -w / 2 + 6 + (i + 1) * (w - 12) / 8, h / 2 - 3, 0.5f,
                        i % 2 == 0 ? Color.parseColor("#E5484D") : Color.WHITE);
            }
        }
    }

    private static void tree(Canvas c, float w, int v) {
        int[] greens = {Color.parseColor("#4CBF5E"), Color.parseColor("#6CC24A"), Color.parseColor("#37B07C")};
        int g = greens[v % 3];
        float r = w / 2;
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(70, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(4, 5, r * 0.92f, P);
        P.setMaskFilter(null);
        // a ring of leaf clumps, then a lighter crown in the middle
        for (int i = 0; i < 7; i++) {
            float a = i * 0.898f + v;
            ball(c, (float) Math.cos(a) * r * 0.5f, (float) Math.sin(a) * r * 0.5f, r * 0.52f,
                    Rides.shade(g, 0.8f + 0.06f * (i % 3)));
        }
        for (int i = 0; i < 5; i++) {
            float a = i * 1.257f + v * 0.7f;
            ball(c, (float) Math.cos(a) * r * 0.26f, (float) Math.sin(a) * r * 0.26f - 1, r * 0.4f,
                    Rides.mix(g, Color.WHITE, 0.08f * (i % 3)));
        }
        ball(c, -r * 0.1f, -r * 0.14f, r * 0.34f, Rides.mix(g, Color.WHITE, 0.2f));
        P.setStyle(Paint.Style.FILL);
        if (v == 1) {   // blossom
            for (int i = 0; i < 9; i++) {
                float a = i * 2.4f;
                P.setColor(i % 2 == 0 ? Color.parseColor("#FF8FA3") : Color.parseColor("#FFD6E0"));
                c.drawCircle((float) Math.cos(a) * r * 0.62f, (float) Math.sin(a) * r * 0.58f, 2.4f, P);
            }
        }
    }

    private static void pine(Canvas c, float w, int v, boolean snow) {
        float r = w / 2;
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(60, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(3.5f, 4.5f, r * 0.92f, P);
        P.setMaskFilter(null);
        int g = Color.parseColor("#2C7A56");
        for (int i = 0; i < 3; i++) {
            float rr = r * (1f - i * 0.3f);
            ball(c, 0, 0, rr, Rides.mix(g, Color.WHITE, 0.1f * i));
            // needles: short strokes around each ring
            P.setStyle(Paint.Style.STROKE);
            P.setStrokeWidth(1.2f);
            P.setColor(Rides.shade(g, 0.7f));
            for (int k = 0; k < 10; k++) {
                float a = k * 0.628f + i * 0.3f;
                c.drawLine((float) Math.cos(a) * rr * 0.55f, (float) Math.sin(a) * rr * 0.55f,
                        (float) Math.cos(a) * rr * 0.95f, (float) Math.sin(a) * rr * 0.95f, P);
            }
        }
        P.setStyle(Paint.Style.FILL);
        if (snow) {
            P.setColor(Color.argb(230, 255, 255, 255));
            c.drawCircle(-r * 0.25f, -r * 0.3f, r * 0.4f, P);
            c.drawCircle(r * 0.3f, r * 0.05f, r * 0.28f, P);
            c.drawCircle(-r * 0.05f, r * 0.4f, r * 0.2f, P);
        }
    }

    private static void palm(Canvas c, float w) {
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(55, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(5f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(4, 5, w * 0.34f, P);
        P.setMaskFilter(null);
        for (int i = 0; i < 8; i++) {
            c.save();
            c.rotate(i * 45 + 10);
            P.setStyle(Paint.Style.FILL);
            P.setShader(new LinearGradient(0, 0, 0, -w / 2, Color.parseColor("#2F8F4E"), Color.parseColor("#7BD16A"), Shader.TileMode.CLAMP));
            R.set(-4.5f, -w / 2 + 2, 4.5f, 0);
            c.drawRoundRect(R, 4.5f, 4.5f, P);
            P.setShader(null);
            P.setColor(Color.argb(90, 20, 80, 40));
            P.setStrokeWidth(1f);
            c.drawLine(0, -2, 0, -w / 2 + 5, P);
            c.restore();
        }
        ball(c, 0, 0, 5.5f, Color.parseColor("#8B5A2B"));
        ball(c, -2, 1, 2.6f, Color.parseColor("#6E4520"));
        ball(c, 2.4f, -1.5f, 2.4f, Color.parseColor("#6E4520"));
    }

    private static void cactus(Canvas c, float w) {
        shadow(c, -5, -5, 5, 5, 5);
        int g = Color.parseColor("#4FA35F");
        rect(c, -4.5f, -w / 2 + 2, 4.5f, w / 2 - 2, 4.5f, g);
        rect(c, -w / 2 + 2, -3, 0, 3, 3, Rides.shade(g, 0.9f));
        rect(c, 0, -1, w / 2 - 2, 4.5f, 3, Rides.shade(g, 0.9f));
        P.setColor(Color.argb(150, 255, 255, 255));
        P.setStrokeWidth(0.9f);
        for (float y = -w / 2 + 4; y < w / 2 - 3; y += 3.6f) {
            c.drawPoint(-1.5f, y, P);
            c.drawPoint(1.5f, y, P);
        }
        ball(c, 0, -w / 2 + 3, 2.6f, Color.parseColor("#F26B93"));
    }

    private static void bush(Canvas c, float w, int v) {
        int g = Color.parseColor(v % 2 == 0 ? "#4DAA57" : "#3C9A5F");
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(55, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(3f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(3, 4, w * 0.4f, P);
        P.setMaskFilter(null);
        ball(c, -w * 0.18f, 0, w * 0.28f, g);
        ball(c, w * 0.17f, -2, w * 0.3f, Rides.mix(g, Color.WHITE, 0.08f));
        ball(c, 0, w * 0.1f, w * 0.26f, Rides.shade(g, 0.92f));
        int[] flowers = {Color.parseColor("#FFD43B"), Color.parseColor("#FF8FA3"), Color.WHITE};
        P.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 5; i++) {
            P.setColor(flowers[(i + v) % 3]);
            c.drawCircle((i - 2) * 5f, ((i * 7 + v) % 5 - 2) * 3f, 1.8f, P);
        }
    }

    private static void rock(Canvas c, float w, float h) {
        shadow(c, -w / 2, -h / 2, w / 2, h / 2, h / 2);
        ball(c, -w * 0.12f, 0, h * 0.5f, Color.parseColor("#9AA1AD"));
        ball(c, w * 0.18f, h * 0.05f, h * 0.38f, Color.parseColor("#B1B7C1"));
    }

    private static void barn(Canvas c, float w, float h) {
        shadow(c, -w / 2, -h / 2, w / 2, h / 2, 4);
        int red = Color.parseColor("#C8453F");
        rect(c, -w / 2, -h / 2, w / 2, h / 2, 4, Color.parseColor("#E8DCCB"));
        P.setStyle(Paint.Style.FILL);
        P.setShader(new LinearGradient(0, -h / 2, 0, 0, Rides.mix(red, Color.WHITE, 0.22f), red, Shader.TileMode.CLAMP));
        R.set(-w / 2 + 2, -h / 2 + 2, w / 2 - 2, 0);
        c.drawRoundRect(R, 3, 3, P);
        P.setShader(new LinearGradient(0, 0, 0, h / 2, Rides.shade(red, 0.82f), Rides.shade(red, 0.62f), Shader.TileMode.CLAMP));
        R.set(-w / 2 + 2, 0, w / 2 - 2, h / 2 - 2);
        c.drawRoundRect(R, 3, 3, P);
        P.setShader(null);
        P.setColor(Color.argb(60, 0, 0, 0));
        P.setStrokeWidth(0.9f);
        for (float x = -w / 2 + 8; x < w / 2 - 3; x += 7) {
            c.drawLine(x, -h / 2 + 4, x, h / 2 - 4, P);
        }
        rect(c, -w / 2 + 2, -1.3f, w / 2 - 2, 1.3f, 1, Rides.shade(red, 0.5f));
        rect(c, w / 2 - 16, -h / 2 + 7, w / 2 - 7, -h / 2 + 14, 1.5f, Color.parseColor("#F3E9DA"));
    }

    private static void silo(Canvas c, float w) {
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(60, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(4, 5, w * 0.5f, P);
        P.setMaskFilter(null);
        ball(c, 0, 0, w / 2, Color.parseColor("#C9CFD8"));
        ball(c, -1, -1, w * 0.2f, Color.parseColor("#E9EDF2"));
    }

    private static void hay(Canvas c, float w) {
        shadow(c, -w / 2, -w / 2, w / 2, w / 2, w / 2);
        ball(c, 0, 0, w / 2 - 1, Color.parseColor("#E5BE5B"));
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1f);
        P.setColor(Color.argb(110, 140, 100, 20));
        c.drawCircle(0, 0, w * 0.34f, P);
        c.drawCircle(0, 0, w * 0.18f, P);
    }

    private static void pond(Canvas c, float w, float h, int v) {
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(55, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        R.set(-w / 2 + 2, -h / 2 + 3, w / 2 + 2, h / 2 + 3);
        c.drawOval(R, P);
        P.setMaskFilter(null);
        R.set(-w / 2, -h / 2, w / 2, h / 2);
        P.setStyle(Paint.Style.FILL);
        P.setColor(Color.parseColor("#D8C9A3"));      // sandy shore
        c.drawOval(R, P);
        R.set(-w / 2 + 5, -h / 2 + 5, w / 2 - 5, h / 2 - 5);
        P.setShader(new RadialGradient(0, 0, w / 2, new int[]{Color.parseColor("#7CCBF0"), Color.parseColor("#3FA7DB"),
                Color.parseColor("#2E86C0")}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
        c.drawOval(R, P);
        P.setShader(null);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(1.6f);
        P.setColor(Color.argb(110, 255, 255, 255));
        c.drawArc(-w * 0.28f, -h * 0.2f, w * 0.0f, h * 0.2f, 200, 120, false, P);
        c.drawArc(w * 0.05f, -h * 0.05f, w * 0.3f, h * 0.22f, 20, 120, false, P);
        P.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 3; i++) {             // lily pads
            float x = (i - 1) * w * 0.2f + (v % 2) * 6, y = (i % 2 == 0 ? -1 : 1) * h * 0.12f;
            P.setColor(Color.parseColor("#4DAA57"));
            c.drawCircle(x, y, 6, P);
            P.setColor(Color.parseColor("#FF8FA3"));
            c.drawCircle(x + 1, y - 1, 2.2f, P);
        }
        P.setColor(Color.parseColor("#B3A57F"));    // pebbles on the shore
        for (int i = 0; i < 14; i++) {
            float a = i * 0.45f;
            c.drawCircle((float) Math.cos(a) * (w / 2 - 2.2f), (float) Math.sin(a) * (h / 2 - 2.2f), 1.7f, P);
        }
    }

    private static void field(Canvas c, float w, float h, int v) {
        int[] cols = {Color.parseColor("#C9B04A"), Color.parseColor("#7FB347"), Color.parseColor("#B07C4A")};
        int col = cols[v % 3];
        rect(c, -w / 2, -h / 2, w / 2, h / 2, 6, Rides.shade(col, 0.72f));
        P.setStyle(Paint.Style.FILL);
        for (float x = -w / 2 + 6; x < w / 2 - 8; x += 10) {
            P.setShader(new LinearGradient(x, 0, x + 7, 0, Rides.shade(col, 0.9f), Rides.mix(col, Color.WHITE, 0.25f), Shader.TileMode.CLAMP));
            R.set(x, -h / 2 + 5, x + 7, h / 2 - 5);
            c.drawRoundRect(R, 3, 3, P);
        }
        P.setShader(null);
    }

    private static void snowman(Canvas c, float w) {
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(55, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(3f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(3, 4, w * 0.5f, P);
        P.setMaskFilter(null);
        ball(c, 0, 0, w * 0.46f, Color.parseColor("#F4F8FC"));
        ball(c, 0, 0, w * 0.26f, Color.parseColor("#FFFFFF"));
        rect(c, -w * 0.3f, -w * 0.05f, w * 0.3f, w * 0.07f, 2, Color.parseColor("#E5484D"));   // scarf
        rect(c, -w * 0.2f, -w * 0.28f, w * 0.2f, -w * 0.1f, 2, Color.parseColor("#2B2A33"));   // hat
        ball(c, 0, w * 0.04f, 1.8f, Color.parseColor("#F2843B"));                               // nose
    }

    private static void igloo(Canvas c, float w, float h) {
        shadow(c, -w / 2, -h / 2 + 6, w / 2, h / 2 - 6, w / 2);
        rect(c, -9, h / 2 - 22, 9, h / 2, 4, Color.parseColor("#C9D6E8"));
        ball(c, 0, -4, w / 2 - 1, Color.parseColor("#F4F8FC"));
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(0.9f);
        P.setColor(Color.argb(90, 130, 150, 180));
        for (float r = 10; r < w / 2; r += 9) {
            c.drawCircle(0, -4, r, P);
        }
        rect(c, -6, h / 2 - 20, 6, h / 2 - 4, 3, Color.parseColor("#7F95B3"));
    }

    private static void umbrella(Canvas c, float w, int v) {
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(55, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(3f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(3, 4, w * 0.5f, P);
        P.setMaskFilter(null);
        P.setStyle(Paint.Style.FILL);
        int a = Rides.COLORS[(v * 2) % Rides.COLORS.length];
        for (int i = 0; i < 8; i++) {
            P.setColor(i % 2 == 0 ? a : Color.WHITE);
            R.set(-w / 2, -w / 2, w / 2, w / 2);
            c.drawArc(R, i * 45, 45, true, P);
        }
        P.setColor(Color.argb(60, 0, 0, 0));
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(0.8f);
        c.drawCircle(0, 0, w / 2, P);
        ball(c, 0, 0, 2.4f, Color.parseColor("#F5F5F5"));
    }

    private static void flowers(Canvas c, float w, float h, int v) {
        Random r = new Random(v + 11);
        rect(c, -w / 2, -h / 2, w / 2, h / 2, 8, Color.parseColor("#7A5A3A"));
        int[] cols = {Color.parseColor("#FF6B8B"), Color.parseColor("#FFD43B"), Color.parseColor("#B28CFF"),
                Color.WHITE, Color.parseColor("#FF9F43")};
        P.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 22; i++) {
            float x = -w / 2 + 6 + r.nextFloat() * (w - 12), y = -h / 2 + 6 + r.nextFloat() * (h - 12);
            P.setColor(Color.parseColor("#3F9A4F"));
            c.drawCircle(x, y, 3.4f, P);
            P.setColor(cols[r.nextInt(cols.length)]);
            c.drawCircle(x, y, 2.5f, P);
            P.setColor(Color.parseColor("#FFE9A8"));
            c.drawCircle(x, y, 0.9f, P);
        }
    }

    private static void fountain(Canvas c, float w) {
        P.reset();
        P.setAntiAlias(true);
        P.setColor(Color.argb(55, 0, 0, 0));
        P.setMaskFilter(new BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(3, 4, w * 0.5f, P);
        P.setMaskFilter(null);
        ball(c, 0, 0, w / 2, Color.parseColor("#D7DBE2"));
        ball(c, 0, 0, w / 2 - 4, Color.parseColor("#59B6E8"));
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f);
        P.setColor(Color.argb(150, 255, 255, 255));
        c.drawCircle(0, 0, w * 0.3f, P);
        c.drawCircle(0, 0, w * 0.2f, P);
        ball(c, 0, 0, 5, Color.parseColor("#E9EDF2"));
        ball(c, 0, 0, 2.4f, Color.parseColor("#BFE8FF"));
    }

    private static void dune(Canvas c, float w, float h, int v) {
        P.setStyle(Paint.Style.FILL);
        P.setShader(new RadialGradient(-w * 0.1f, -h * 0.1f, w * 0.55f, new int[]{Color.argb(120, 255, 244, 205),
                Color.argb(70, 220, 180, 110), Color.argb(0, 220, 180, 110)}, new float[]{0, 0.65f, 1}, Shader.TileMode.CLAMP));
        R.set(-w / 2, -h / 2, w / 2, h / 2);
        c.drawOval(R, P);
        P.setShader(null);
    }

    // ---- animals (about 40 dp long, pointing up) ----------------------------------------------

    static Bitmap animal(int kind) {
        float w = kind == COW ? 30 : kind == SHEEP ? 28 : 18;
        float h = kind == COW ? 52 : kind == SHEEP ? 40 : 28;
        return get("animal" + kind, w, h, c -> {
            switch (kind) {
                case COW:
                    cow(c, w, h);
                    break;
                case SHEEP:
                    sheep(c, w, h);
                    break;
                default:
                    duck(c, w, h);
                    break;
            }
        });
    }

    static float[] animalSize(int kind) {
        return kind == COW ? new float[]{30, 52} : kind == SHEEP ? new float[]{28, 40} : new float[]{18, 28};
    }

    private static void sheep(Canvas c, float w, float h) {
        shadow(c, -w / 2 + 2, -h / 2 + 8, w / 2 - 2, h / 2 - 2, 10);
        ball(c, 0, -h / 2 + 7, 6.5f, Color.parseColor("#4A4650"));      // head
        ball(c, -5.5f, -h / 2 + 8, 2.6f, Color.parseColor("#3A3640"));
        ball(c, 5.5f, -h / 2 + 8, 2.6f, Color.parseColor("#3A3640"));
        P.setColor(Color.WHITE);
        P.setStyle(Paint.Style.FILL);
        for (float[] p : new float[][]{{0, 4, 12}, {-6, 0, 9}, {6, 0, 9}, {-5, 10, 9}, {5, 10, 9}, {0, 13, 9}}) {
            ball(c, p[0], p[1], p[2] * 0.62f + 2, Color.parseColor("#F7F5F0"));
        }
    }

    private static void cow(Canvas c, float w, float h) {
        shadow(c, -w / 2 + 2, -h / 2 + 8, w / 2 - 2, h / 2 - 2, 10);
        rect(c, -w / 2 + 3, -h / 2 + 12, w / 2 - 3, h / 2 - 3, 11, Color.parseColor("#F6F3EE"));
        P.setColor(Color.parseColor("#3A3640"));
        P.setStyle(Paint.Style.FILL);
        c.drawOval(-9, -3, 0, 9, P);
        c.drawOval(2, 8, 11, 17, P);
        c.drawOval(-3, 14, 5, 20, P);
        rect(c, -7, -h / 2 + 1, 7, -h / 2 + 15, 6, Color.parseColor("#F3E3D8"));    // head
        rect(c, -4.5f, -h / 2 + 1, 4.5f, -h / 2 + 7, 3, Color.parseColor("#F4A9B8"));  // muzzle
        ball(c, -5, -h / 2 + 12, 2.2f, Color.parseColor("#3A3640"));
        ball(c, 5, -h / 2 + 12, 2.2f, Color.parseColor("#3A3640"));
        rect(c, -1, h / 2 - 4, 1, h / 2 + 3, 1, Color.parseColor("#3A3640"));       // tail
    }

    private static void duck(Canvas c, float w, float h) {
        shadow(c, -w / 2 + 2, -h / 2 + 8, w / 2 - 2, h / 2 - 2, 8);
        ball(c, 0, 4, 8, Color.parseColor("#F4F1EA"));
        ball(c, 0, -h / 2 + 7, 5.2f, Color.parseColor("#2F8F4E"));
        rect(c, -2.4f, -h / 2, 2.4f, -h / 2 + 3.4f, 1.4f, Color.parseColor("#F2A02B"));
        P.setColor(Color.parseColor("#2B2A33"));
        c.drawCircle(-2.4f, -h / 2 + 6, 0.8f, P);
        c.drawCircle(2.4f, -h / 2 + 6, 0.8f, P);
    }
}
