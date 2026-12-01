package com.ninetiesphone;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Drive: an endless, free world to roam in. First the child picks a vehicle (car, taxi, ambulance,
 * fire truck, school bus, truck, tractor, digger) and its colour, then drives it with a big
 * steering wheel and one big pedal. There are no missions and almost no obstacles: a few slow
 * cars, animals that step aside, stars to scoop up. Bumping anything is a soft "boing"; nothing
 * breaks and nothing can be lost. The world is made of blocks between roads, and each block is
 * always the same town, park, farm, forest, desert, snowfield or beach.
 */
public class DriveActivity extends Activity {
    private static final float B = 420f;        // distance between roads, dp
    private static final float RW = 84f;        // road width
    private static final float WALK = 8f;       // pavement beside the road
    private static final float INSET = RW / 2 + WALK + 6;
    private static final float ZOOM = 1.1f;
    private static final float VMAX = 150f;     // dp per second: a gentle drive
    private static final int SLOTS = 10;

    private Sound sound;
    private World world;
    private Picker picker;
    private int kind;
    private int color;

    // ---- world data ---------------------------------------------------------------------------

    private static final class Prop {
        int kind;
        int variant;
        float x;
        float y;
        int shape;      // 0 none, 1 circle (a = radius), 2 box (a, b = half sizes)
        float a;
        float b;
        boolean high;   // drawn over the vehicles (treetops)
    }

    private static final class Animal {
        int kind;
        float x;
        float y;
        float heading;
        float tx;
        float ty;
        float pause;
        float hop;
        float l;        // the area it may wander in
        float t;
        float r;
        float bt;
        boolean water;
    }

    private static final class Star {
        float x;
        float y;
        boolean taken;
        float phase;
    }

    private static final class Block {
        int bx;
        int by;
        int biome;
        float[] sea;    // l, t, r, b or null
        final List<Prop> props = new ArrayList<>();
        final List<Animal> animals = new ArrayList<>();
        final List<Star> stars = new ArrayList<>();
    }

    private static final class Ai {
        float x;
        float y;
        float dx;
        float dy;
        float speed;
        int kind;
        int color;
    }

    private static long key(int bx, int by) {
        return ((long) bx << 32) ^ (by & 0xffffffffL);
    }

    private static int biomeOf(int bx, int by) {
        int sx = Math.floorDiv(bx + 1, 3), sy = Math.floorDiv(by + 1, 3);
        if (sx == 0 && sy == 0) {
            return 0;
        }
        float r = Rides.rnd(sx * 31 + 7, sy * 17 + 3);
        return r < 0.5f ? 0 : r < 0.67f ? 1 : r < 0.84f ? 2 : 3;
    }

    private final class World {
        final Map<Long, Block> blocks = new HashMap<>();

        Block get(int bx, int by) {
            Block b = blocks.get(key(bx, by));
            if (b == null) {
                b = make(bx, by);
                blocks.put(key(bx, by), b);
            }
            return b;
        }

        void prune(int pbx, int pby) {
            for (Iterator<Block> it = blocks.values().iterator(); it.hasNext(); ) {
                Block b = it.next();
                if (Math.abs(b.bx - pbx) > 3 || Math.abs(b.by - pby) > 3) {
                    it.remove();
                }
            }
        }

        private boolean free(Block blk, List<float[]> used, float x, float y, float hw, float hh) {
            float l = blk.bx * B + INSET, t = blk.by * B + INSET, r = (blk.bx + 1) * B - INSET, bt = (blk.by + 1) * B - INSET;
            if (x - hw < l || x + hw > r || y - hh < t || y + hh > bt) {
                return false;
            }
            for (float[] u : used) {
                if (Math.abs(u[0] - x) < u[2] + hw + 5 && Math.abs(u[1] - y) < u[3] + hh + 5) {
                    return false;
                }
            }
            return true;
        }

        /** Puts a prop somewhere free in the block, trying a few times. Returns it or null. */
        private Prop put(Block blk, List<float[]> used, Random rnd, int kind, int variant, boolean solid, boolean high) {
            float[] sz = Scenery.size(kind, variant);
            float hw = sz[0] / 2, hh = sz[1] / 2;
            float shw = hw * 0.9f, shh = hh * 0.9f;
            if (kind == Scenery.TREE || kind == Scenery.PINE || kind == Scenery.SNOWPINE || kind == Scenery.PALM) {
                shw = shh = 10;      // only the trunk is solid; the leaves reach over the car
            }
            float l = blk.bx * B + INSET, t = blk.by * B + INSET;
            float iw = B - 2 * INSET;
            for (int tries = 0; tries < 14; tries++) {
                float x = l + hw + rnd.nextFloat() * (iw - 2 * hw), y = t + hh + rnd.nextFloat() * (iw - 2 * hh);
                if (free(blk, used, x, y, shw, shh)) {
                    return add(blk, used, kind, variant, x, y, solid, high, shw, shh);
                }
            }
            return null;
        }

        private Prop add(Block blk, List<float[]> used, int kind, int variant, float x, float y, boolean solid,
                         boolean high, float hw, float hh) {
            Prop p = new Prop();
            p.kind = kind;
            p.variant = variant;
            p.x = x;
            p.y = y;
            p.high = high;
            if (solid) {
                boolean round = kind == Scenery.TREE || kind == Scenery.PINE || kind == Scenery.SNOWPINE
                        || kind == Scenery.PALM || kind == Scenery.SILO || kind == Scenery.HAY
                        || kind == Scenery.ROCK || kind == Scenery.CACTUS || kind == Scenery.SNOWMAN
                        || kind == Scenery.UMBRELLA || kind == Scenery.FOUNTAIN;
                if (round) {
                    p.shape = 1;
                    p.a = kind == Scenery.TREE || kind == Scenery.PINE || kind == Scenery.SNOWPINE || kind == Scenery.PALM
                            ? 9 : Math.min(hw, hh) * (kind == Scenery.SILO ? 1f : 0.85f);
                } else {
                    p.shape = 2;
                    p.a = hw;
                    p.b = hh;
                }
            }
            blk.props.add(p);
            used.add(new float[]{x, y, hw, hh});
            return p;
        }

        private Animal animal(Block blk, Random rnd, int kind) {
            Animal a = new Animal();
            a.kind = kind;
            a.l = blk.bx * B + INSET + 12;
            a.t = blk.by * B + INSET + 12;
            a.r = (blk.bx + 1) * B - INSET - 12;
            a.bt = (blk.by + 1) * B - INSET - 12;
            a.x = a.l + rnd.nextFloat() * (a.r - a.l);
            a.y = a.t + rnd.nextFloat() * (a.bt - a.t);
            a.heading = rnd.nextFloat() * 6.28f;
            a.tx = a.x;
            a.ty = a.y;
            a.pause = rnd.nextFloat() * 3;
            blk.animals.add(a);
            return a;
        }

        private Block make(int bx, int by) {
            Block blk = new Block();
            blk.bx = bx;
            blk.by = by;
            blk.biome = biomeOf(bx, by);
            Random rnd = new Random(bx * 73856093L ^ by * 19349663L ^ 0x5DEECE66DL);
            List<float[]> used = new ArrayList<>();
            float l = bx * B + INSET, t = by * B + INSET, iw = B - 2 * INSET;
            float roll = rnd.nextFloat();
            int plot = blk.biome == 0 ? (bx == 0 && by == 0 ? 0 : roll < 0.42f ? 0 : roll < 0.62f ? 1 : roll < 0.82f ? 2 : 3) : 4;
            switch (blk.biome == 0 ? plot : 10 + blk.biome) {
                case 0:     // town: a loose grid of houses with gardens in between
                    for (int cy = 0; cy < 3; cy++) {
                        for (int cx = 0; cx < 3; cx++) {
                            float ccx = l + (cx + 0.5f) * iw / 3, ccy = t + (cy + 0.5f) * iw / 3;
                            float r = rnd.nextFloat();
                            if (r < 0.6f) {
                                boolean shop = rnd.nextFloat() < 0.15f;
                                int v = rnd.nextInt(6);
                                float[] sz = Scenery.size(shop ? Scenery.SHOP : Scenery.HOUSE, v);
                                float jx = (rnd.nextFloat() - 0.5f) * Math.max(0, iw / 3 - sz[0] - 6);
                                float jy = (rnd.nextFloat() - 0.5f) * Math.max(0, iw / 3 - sz[1] - 6);
                                add(blk, used, shop ? Scenery.SHOP : Scenery.HOUSE, v, ccx + jx, ccy + jy, true, false,
                                        sz[0] / 2 * 0.92f, sz[1] / 2 * 0.92f);
                            } else if (r < 0.8f) {
                                add(blk, used, Scenery.TREE, rnd.nextInt(3), ccx, ccy, true, true, 10, 10);
                            } else if (r < 0.92f) {
                                add(blk, used, Scenery.FLOWERS, rnd.nextInt(5), ccx, ccy, false, false, 31, 17);
                            } else {
                                add(blk, used, Scenery.BUSH, rnd.nextInt(4), ccx, ccy, false, false, 17, 15);
                            }
                        }
                    }
                    break;
                case 1:     // park with a pond or a fountain
                    if (rnd.nextFloat() < 0.65f) {
                        Prop pond = put(blk, used, rnd, Scenery.POND, rnd.nextInt(2), true, false);
                        if (pond != null) {
                            pond.a = 52;
                            pond.b = 34;
                            for (int i = 0; i < 2; i++) {
                                Animal duck = animal(blk, rnd, Scenery.DUCK);
                                duck.water = true;
                                duck.l = pond.x - 44;
                                duck.r = pond.x + 44;
                                duck.t = pond.y - 26;
                                duck.bt = pond.y + 26;
                                duck.x = pond.x + (rnd.nextFloat() - 0.5f) * 60;
                                duck.y = pond.y + (rnd.nextFloat() - 0.5f) * 30;
                            }
                        }
                    } else {
                        put(blk, used, rnd, Scenery.FOUNTAIN, 0, true, false);
                    }
                    for (int i = 0; i < 2; i++) {
                        put(blk, used, rnd, Scenery.FLOWERS, rnd.nextInt(5), false, false);
                    }
                    for (int i = 0; i < 9; i++) {
                        put(blk, used, rnd, Scenery.TREE, rnd.nextInt(3), true, true);
                    }
                    for (int i = 0; i < 4; i++) {
                        put(blk, used, rnd, Scenery.BUSH, rnd.nextInt(4), false, false);
                    }
                    break;
                case 2:     // farm
                    put(blk, used, rnd, Scenery.BARN, 0, true, false);
                    put(blk, used, rnd, Scenery.SILO, 0, true, false);
                    for (int i = 0; i < 2; i++) {
                        put(blk, used, rnd, Scenery.FIELD, rnd.nextInt(3), false, false);
                    }
                    for (int i = 0; i < 3; i++) {
                        put(blk, used, rnd, Scenery.HAY, 0, true, false);
                    }
                    for (int i = 0; i < 3; i++) {
                        put(blk, used, rnd, Scenery.TREE, rnd.nextInt(3), true, true);
                    }
                    for (int i = 0; i < 2; i++) {
                        animal(blk, rnd, Scenery.COW);
                    }
                    for (int i = 0; i < 3; i++) {
                        animal(blk, rnd, Scenery.SHEEP);
                    }
                    break;
                case 3:     // forest
                    for (int i = 0; i < 15; i++) {
                        put(blk, used, rnd, Scenery.TREE, rnd.nextInt(3), true, true);
                    }
                    for (int i = 0; i < 4; i++) {
                        put(blk, used, rnd, Scenery.BUSH, rnd.nextInt(4), false, false);
                    }
                    for (int i = 0; i < 3; i++) {
                        put(blk, used, rnd, Scenery.ROCK, rnd.nextInt(3), true, false);
                    }
                    put(blk, used, rnd, Scenery.FLOWERS, rnd.nextInt(5), false, false);
                    break;
                case 11:    // desert
                    for (int i = 0; i < 4; i++) {
                        put(blk, used, rnd, Scenery.DUNE, rnd.nextInt(3), false, false);
                    }
                    for (int i = 0; i < 7; i++) {
                        put(blk, used, rnd, Scenery.CACTUS, 0, true, false);
                    }
                    for (int i = 0; i < 4; i++) {
                        put(blk, used, rnd, Scenery.ROCK, rnd.nextInt(3), true, false);
                    }
                    for (int i = 0; i < 2; i++) {
                        put(blk, used, rnd, Scenery.HOUSE, 3, true, false);
                    }
                    break;
                case 12:    // snow
                    for (int i = 0; i < 10; i++) {
                        put(blk, used, rnd, Scenery.SNOWPINE, rnd.nextInt(3), true, true);
                    }
                    for (int i = 0; i < 3; i++) {
                        put(blk, used, rnd, Scenery.SNOWMAN, 0, true, false);
                    }
                    put(blk, used, rnd, Scenery.IGLOO, 0, true, false);
                    for (int i = 0; i < 3; i++) {
                        put(blk, used, rnd, Scenery.ROCK, rnd.nextInt(3), true, false);
                    }
                    break;
                default:    // beach: the sea along one side
                    int side = rnd.nextInt(4);
                    float depth = 118f;
                    float r0 = bx * B + INSET - 6, t0 = by * B + INSET - 6, r1 = (bx + 1) * B - INSET + 6, b1 = (by + 1) * B - INSET + 6;
                    blk.sea = side == 0 ? new float[]{r0, t0, r1, t0 + depth + 6}
                            : side == 1 ? new float[]{r0, b1 - depth - 6, r1, b1}
                            : side == 2 ? new float[]{r0, t0, r0 + depth + 6, b1}
                            : new float[]{r1 - depth - 6, t0, r1, b1};
                    Prop sea = new Prop();      // an invisible wall for the water's edge
                    sea.kind = -1;
                    sea.shape = 2;
                    sea.x = (blk.sea[0] + blk.sea[2]) / 2;
                    sea.y = (blk.sea[1] + blk.sea[3]) / 2;
                    sea.a = (blk.sea[2] - blk.sea[0]) / 2;
                    sea.b = (blk.sea[3] - blk.sea[1]) / 2;
                    blk.props.add(sea);
                    float sl = blk.sea[0], st = blk.sea[1], sr = blk.sea[2], sb = blk.sea[3];
                    used.add(new float[]{(sl + sr) / 2, (st + sb) / 2, (sr - sl) / 2, (sb - st) / 2});
                    for (int i = 0; i < 2; i++) {
                        put(blk, used, rnd, Scenery.DUNE, rnd.nextInt(3), false, false);
                    }
                    for (int i = 0; i < 5; i++) {
                        put(blk, used, rnd, Scenery.PALM, 0, true, true);
                    }
                    for (int i = 0; i < 3; i++) {
                        put(blk, used, rnd, Scenery.UMBRELLA, rnd.nextInt(7), true, false);
                    }
                    for (int i = 0; i < 2; i++) {
                        put(blk, used, rnd, Scenery.ROCK, rnd.nextInt(3), true, false);
                    }
                    break;
            }
            // two stars along the roads next to this block
            for (int i = 0; i < 2; i++) {
                Star s = new Star();
                float along = 0.1f + rnd.nextFloat() * 0.8f, lane = (rnd.nextBoolean() ? 1 : -1) * RW / 4;
                if (rnd.nextBoolean()) {
                    s.x = bx * B + along * B;
                    s.y = by * B + lane;
                } else {
                    s.x = bx * B + lane;
                    s.y = by * B + along * B;
                }
                s.phase = rnd.nextFloat() * 6.28f;
                blk.stars.add(s);
            }
            return blk;
        }
    }

    // ---- the driving view ---------------------------------------------------------------------

    private final class WorldView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path arrow = new Path();
        private final Random random = new Random();
        private final Rides.Confetti confetti = new Rides.Confetti();
        private final List<Ai> traffic = new ArrayList<>();
        private final List<float[]> bits = new ArrayList<>();   // x, y, vx, vy, life, max, type, size
        private final Shader[] grounds = new Shader[4];
        private Shader seaShader;
        private final float d;
        private final float sc;
        private float w;
        private float h;
        private float x = RW / 4;
        private float y = 120;
        private float heading;
        private float v;
        private float wheel;
        private float camX = x;
        private float camY = y - 60;
        private float spin;
        private int stars;
        private float sirenT;
        private float sprayT;
        private float armT;
        private float puffT;
        private long last;
        private long lastBoing;
        private long lastVroom;
        private float spawnT = 2;
        private float pruneT;
        private int wheelPtr = -1;
        private int pedalPtr = -1;
        private boolean pedal;
        float bounce;
        Runnable onGarage;

        WorldView(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            sc = d * ZOOM;
            Scenery.scale = sc;
            arrow.moveTo(0, -1);
            arrow.lineTo(1, 0.2f);
            arrow.lineTo(0.4f, 0.2f);
            arrow.lineTo(0.4f, 1);
            arrow.lineTo(-0.4f, 1);
            arrow.lineTo(-0.4f, 0.2f);
            arrow.lineTo(-1, 0.2f);
            arrow.close();
        }

        @Override
        protected void onSizeChanged(int nw, int nh, int ow, int oh) {
            w = nw;
            h = nh;
        }

        private float wheelCx() {
            return w * 0.30f;
        }

        private float wheelCy() {
            return h - 152 * d;
        }

        private float wheelR() {
            return 60 * d;
        }

        private float pedalL() {
            return w - 112 * d;
        }

        private float pedalT() {
            return h - 156 * d;
        }

        private float specialCx() {
            return w - 66 * d;
        }

        private float specialCy() {
            return pedalT() - 52 * d;
        }

        void reset() {
            touchesUp();
        }

        private void touchesUp() {
            wheelPtr = -1;
            pedalPtr = -1;
            pedal = false;
        }

        // ---- input ----

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int act = e.getActionMasked();
            int idx = e.getActionIndex();
            switch (act) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                    down(e.getPointerId(idx), e.getX(idx), e.getY(idx));
                    break;
                case MotionEvent.ACTION_MOVE:
                    for (int i = 0; i < e.getPointerCount(); i++) {
                        if (e.getPointerId(i) == wheelPtr) {
                            steer(e.getX(i));
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_POINTER_UP:
                    int id = e.getPointerId(idx);
                    if (id == wheelPtr) {
                        wheelPtr = -1;
                    }
                    if (id == pedalPtr) {
                        pedalPtr = -1;
                        pedal = false;
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                    touchesUp();
                    break;
                default:
                    break;
            }
            return true;
        }

        private void steer(float tx) {
            wheel = Math.max(-1f, Math.min(1f, (tx - wheelCx()) / (wheelR() * 0.9f)));
        }

        private void down(int id, float tx, float ty) {
            if (Math.hypot(tx - (w - 44 * d), ty - 62 * d) < 40 * d) {
                if (onGarage != null) {
                    onGarage.run();
                }
                return;
            }
            if (Math.hypot(tx - specialCx(), ty - specialCy()) < 50 * d) {
                special();
                return;
            }
            if (Math.hypot(tx - wheelCx(), ty - wheelCy()) < wheelR() * 1.4f) {
                wheelPtr = id;
                steer(tx);
                return;
            }
            if (tx > pedalL() - 14 * d && ty > pedalT() - 14 * d) {
                pedalPtr = id;
                pedal = true;
                return;
            }
            // a tap on the world: an animal says hello
            float wx = (tx - w / 2) / sc + camX, wy = (ty - h * 0.56f) / sc + camY;
            Animal best = null;
            float bd = 34;
            for (Block b : nearBlocks()) {
                for (Animal a : b.animals) {
                    float dd = (float) Math.hypot(a.x - wx, a.y - wy);
                    if (dd < bd) {
                        bd = dd;
                        best = a;
                    }
                }
            }
            if (best != null) {
                greet(best);
            }
        }

        private void greet(Animal a) {
            a.hop = 1;
            sound.play("animals/" + Scenery.ANIMAL_NAMES[a.kind] + ".m4a");
        }

        private List<Block> nearBlocks() {
            List<Block> out = new ArrayList<>();
            int pbx = (int) Math.floor(x / B), pby = (int) Math.floor(y / B);
            for (int j = -1; j <= 1; j++) {
                for (int i = -1; i <= 1; i++) {
                    out.add(world.get(pbx + i, pby + j));
                }
            }
            return out;
        }

        private void special() {
            bounce = 1;
            for (Block b : nearBlocks()) {       // animals nearby jump at the sound
                for (Animal a : b.animals) {
                    if (Math.hypot(a.x - x, a.y - y) < 170) {
                        a.hop = Math.max(a.hop, 0.9f);
                    }
                }
            }
            switch (kind) {
                case Vehicles.AMBULANCE:
                    sirenT = 3.4f;
                    sound.play("sounds/siren.m4a");
                    break;
                case Vehicles.FIRE:
                    sirenT = 2.8f;
                    sprayT = 2.6f;
                    sound.play("sounds/whoop.m4a");
                    break;
                case Vehicles.BUS:
                case Vehicles.TRUCK:
                    sound.play("sounds/honk.m4a");
                    break;
                case Vehicles.TRACTOR:
                    sound.play("sounds/toot.m4a");
                    puffT = 1.2f;
                    break;
                case Vehicles.DIGGER:
                    sound.play("sounds/clank.m4a");
                    armT = 1f;
                    break;
                default:
                    sound.play("sounds/beep.m4a");
                    break;
            }
        }

        // ---- update ----

        private void update(float dt) {
            float vmax = VMAX * (offRoad() ? 0.78f : 1f);
            if (pedal) {
                v = Math.min(vmax, v + 95 * dt);
            } else {
                v = Math.max(0, v - 120 * dt);
            }
            if (v > vmax) {
                v = Math.max(vmax, v - 140 * dt);
            }
            if (wheelPtr < 0) {
                wheel -= Math.signum(wheel) * Math.min(Math.abs(wheel), 3.2f * dt);
            }
            heading += wheel * 2.3f * Math.min(1f, 0.4f + v / 60f) * dt * (v > 0.5f || pedal ? 1f : 0.45f);
            float mv = v * dt;
            x += (float) Math.sin(heading) * mv;
            y -= (float) Math.cos(heading) * mv;
            long now = System.nanoTime() / 1000000;
            if (pedal && v < 8 && now - lastVroom > 3500) {
                lastVroom = now;
                sound.play("sounds/vroom.m4a");
            }
            collide(now);
            updateTraffic(dt, now);
            updateAnimals(dt);
            pickStars();
            // timers and particles
            sirenT = Math.max(0, sirenT - dt);
            armT = Math.max(0, armT - dt);
            bounce = Math.max(0, bounce - dt * 3);
            spin += dt;
            if (sprayT > 0) {
                sprayT -= dt;
                for (int i = 0; i < 2; i++) {
                    float a = heading + (random.nextFloat() - 0.5f) * 0.28f, sp = 150 + random.nextFloat() * 60;
                    float fx = x + (float) Math.sin(heading) * (Vehicles.L[kind] * 0.5f);
                    float fy = y - (float) Math.cos(heading) * (Vehicles.L[kind] * 0.5f);
                    bits.add(new float[]{fx, fy, (float) Math.sin(a) * sp, -(float) Math.cos(a) * sp, 0.75f, 0.75f, 1, 4 + random.nextFloat() * 3});
                }
            }
            if (puffT > 0 || (kind == Vehicles.TRACTOR && v > 20)) {
                puffT -= dt;
                if (random.nextFloat() < dt * 7) {
                    float ex = x + (float) Math.sin(heading) * 18 + (float) Math.cos(heading) * 8;
                    float ey = y - (float) Math.cos(heading) * 18 + (float) Math.sin(heading) * 8;
                    bits.add(new float[]{ex, ey, (random.nextFloat() - 0.5f) * 12, (random.nextFloat() - 0.5f) * 12 - 6, 1.1f, 1.1f, 0, 3});
                }
            }
            if (kind == Vehicles.DIGGER && armT > 0.3f && armT < 0.8f && random.nextFloat() < dt * 12) {
                float fx = x + (float) Math.sin(heading) * 40, fy = y - (float) Math.cos(heading) * 40;
                bits.add(new float[]{fx, fy, (random.nextFloat() - 0.5f) * 50, (random.nextFloat() - 0.5f) * 50, 0.6f, 0.6f, 2, 3});
            }
            for (Iterator<float[]> it = bits.iterator(); it.hasNext(); ) {
                float[] b = it.next();
                b[0] += b[2] * dt;
                b[1] += b[3] * dt;
                b[4] -= dt;
                if (b[4] <= 0) {
                    it.remove();
                }
            }
            camX += ((x + (float) Math.sin(heading) * v * 0.45f) - camX) * Math.min(1f, dt * 3.5f);
            camY += ((y - (float) Math.cos(heading) * v * 0.45f) - camY) * Math.min(1f, dt * 3.5f);
            pruneT -= dt;
            if (pruneT <= 0) {
                pruneT = 2;
                world.prune((int) Math.floor(x / B), (int) Math.floor(y / B));
            }
        }

        private boolean offRoad() {
            float ax = Math.abs(((x % B) + B) % B), ay = Math.abs(((y % B) + B) % B);
            float dx = Math.min(ax, B - ax), dy = Math.min(ay, B - ay);
            return dx > RW / 2 + WALK && dy > RW / 2 + WALK;
        }

        /** Soft collisions: the vehicle is two circles; things push it out and it says "boing". */
        private void collide(long now) {
            float r = Vehicles.W[kind] * 0.52f;
            float off = Vehicles.L[kind] * 0.26f;
            boolean hit = false;
            for (int pass = 0; pass < 2; pass++) {
                for (int k = -1; k <= 1; k += 2) {
                    float cx = x + (float) Math.sin(heading) * off * k, cy = y - (float) Math.cos(heading) * off * k;
                    for (Block b : nearBlocks()) {
                        for (Prop pr : b.props) {
                            if (pr.shape == 0) {
                                continue;
                            }
                            float px, py, dist;
                            if (pr.shape == 1) {
                                px = pr.x;
                                py = pr.y;
                                float dx = cx - px, dy = cy - py;
                                dist = (float) Math.hypot(dx, dy);
                                float min = r + pr.a;
                                if (dist < min && dist > 0.001f) {
                                    float push = min - dist;
                                    x += dx / dist * push;
                                    y += dy / dist * push;
                                    cx += dx / dist * push;
                                    cy += dy / dist * push;
                                    hit = true;
                                }
                            } else {
                                float nx = Math.max(pr.x - pr.a, Math.min(cx, pr.x + pr.a));
                                float ny = Math.max(pr.y - pr.b, Math.min(cy, pr.y + pr.b));
                                float dx = cx - nx, dy = cy - ny;
                                dist = (float) Math.hypot(dx, dy);
                                if (dist < r) {
                                    float ux, uy, push;
                                    if (dist > 0.001f) {
                                        ux = dx / dist;
                                        uy = dy / dist;
                                        push = r - dist;
                                    } else {        // centre is inside: leave by the nearest side
                                        float l = cx - (pr.x - pr.a), rr = (pr.x + pr.a) - cx, t = cy - (pr.y - pr.b), bt = (pr.y + pr.b) - cy;
                                        float m = Math.min(Math.min(l, rr), Math.min(t, bt));
                                        ux = m == l ? -1 : m == rr ? 1 : 0;
                                        uy = m == t ? -1 : m == bt ? 1 : 0;
                                        push = m + r;
                                    }
                                    x += ux * push;
                                    y += uy * push;
                                    cx += ux * push;
                                    cy += uy * push;
                                    hit = true;
                                }
                            }
                        }
                    }
                }
            }
            if (hit) {
                if (v > 30 && now - lastBoing > 1400) {
                    lastBoing = now;
                    sound.play("sounds/boing.m4a");
                    bounce = 1;
                }
                v *= 0.9f;
                if (v > 40) {
                    v *= 0.8f;
                }
            }
        }

        private void updateTraffic(float dt, long now) {
            spawnT -= dt;
            if (traffic.size() < 3 && spawnT <= 0) {
                spawnT = 4 + random.nextFloat() * 4;
                boolean vertical = random.nextBoolean();
                int dir = random.nextBoolean() ? 1 : -1;
                Ai a = new Ai();
                float halfH = h / sc * 0.6f, halfW = w / sc * 0.6f;
                if (vertical) {
                    float line = Math.round(x / B) * B;
                    a.x = line + (dir > 0 ? -RW / 4 : RW / 4);
                    a.y = y - dir * (halfH + 120);
                    a.dx = 0;
                    a.dy = dir;
                } else {
                    float line = Math.round(y / B) * B;
                    a.y = line + (dir > 0 ? RW / 4 : -RW / 4);
                    a.x = x - dir * (halfW + 120);
                    a.dx = dir;
                    a.dy = 0;
                }
                if (Math.hypot(a.x - x, a.y - y) < 600) {
                    int[] kinds = {Vehicles.CAR, Vehicles.CAR, Vehicles.TAXI, Vehicles.BUS, Vehicles.TRUCK, Vehicles.AMBULANCE};
                    a.kind = kinds[random.nextInt(kinds.length)];
                    a.color = random.nextInt(Rides.COLORS.length);
                    a.speed = 50;
                    traffic.add(a);
                }
            }
            float pr = Vehicles.W[kind] * 0.52f;
            for (Iterator<Ai> it = traffic.iterator(); it.hasNext(); ) {
                Ai a = it.next();
                if (Math.abs(a.x - x) > 700 || Math.abs(a.y - y) > 900) {
                    it.remove();
                    continue;
                }
                float ahead = (x - a.x) * a.dx + (y - a.y) * a.dy;
                float side = Math.abs((x - a.x) * a.dy - (y - a.y) * a.dx);
                boolean blocked = ahead > 0 && ahead < Vehicles.L[a.kind] / 2 + 70 && side < 34;
                float target = blocked ? 0 : 50;
                a.speed += (target - a.speed) * Math.min(1f, dt * 3f);
                a.x += a.dx * a.speed * dt;
                a.y += a.dy * a.speed * dt;
                // a gentle bump with the player
                float min = Vehicles.L[a.kind] * 0.3f + pr;
                for (int k = -1; k <= 1; k += 2) {
                    float cx = x + (float) Math.sin(heading) * Vehicles.L[kind] * 0.26f * k;
                    float cy = y - (float) Math.cos(heading) * Vehicles.L[kind] * 0.26f * k;
                    for (int j = -1; j <= 1; j += 2) {
                        float ax = a.x + a.dx * Vehicles.L[a.kind] * 0.26f * j, ay = a.y + a.dy * Vehicles.L[a.kind] * 0.26f * j;
                        float dx = cx - ax, dy = cy - ay;
                        float dist = (float) Math.hypot(dx, dy);
                        float lim = Vehicles.W[a.kind] * 0.52f + pr;
                        if (dist < lim && dist > 0.001f) {
                            x += dx / dist * (lim - dist);
                            y += dy / dist * (lim - dist);
                            if (v > 25 && now - lastBoing > 1400) {
                                lastBoing = now;
                                sound.play("sounds/boing.m4a");
                                bounce = 1;
                            }
                            v *= 0.85f;
                        }
                    }
                }
                if (min < 0) {
                    it.remove();
                }
            }
        }

        private void updateAnimals(float dt) {
            for (Block b : nearBlocks()) {
                for (Animal a : b.animals) {
                    a.hop = Math.max(0, a.hop - dt * 2.2f);
                    float dx = a.x - x, dy = a.y - y;
                    float dist = (float) Math.hypot(dx, dy);
                    float speed = 0;
                    if (dist < 70 && !a.water) {          // step aside from the vehicle
                        a.heading = (float) Math.atan2(dx, -dy);
                        speed = 52;
                    } else {
                        a.pause -= dt;
                        if (a.pause <= 0 && Math.hypot(a.tx - a.x, a.ty - a.y) < 4) {
                            a.tx = a.l + random.nextFloat() * (a.r - a.l);
                            a.ty = a.t + random.nextFloat() * (a.bt - a.t);
                            a.pause = 1.5f + random.nextFloat() * 3.5f;
                        }
                        if (a.pause <= 0 || Math.hypot(a.tx - a.x, a.ty - a.y) > 4 && a.pause < 1.5f) {
                            float ex = a.tx - a.x, ey = a.ty - a.y;
                            float tgt = (float) Math.atan2(ex, -ey);
                            float da = tgt - a.heading;
                            while (da > Math.PI) {
                                da -= 6.2832f;
                            }
                            while (da < -Math.PI) {
                                da += 6.2832f;
                            }
                            a.heading += da * Math.min(1f, dt * 3f);
                            speed = a.water ? 9 : 14;
                            if (Math.hypot(ex, ey) < 4) {
                                speed = 0;
                            }
                        }
                    }
                    float nx = a.x + (float) Math.sin(a.heading) * speed * dt;
                    float ny = a.y - (float) Math.cos(a.heading) * speed * dt;
                    if (!blockedByProp(b, nx, ny)) {
                        a.x = Math.max(a.l, Math.min(a.r, nx));
                        a.y = Math.max(a.t, Math.min(a.bt, ny));
                    } else {
                        a.tx = a.x;
                        a.ty = a.y;
                    }
                }
            }
        }

        private boolean blockedByProp(Block b, float px, float py) {
            for (Prop pr : b.props) {
                if (pr.shape == 2 && Math.abs(px - pr.x) < pr.a + 8 && Math.abs(py - pr.y) < pr.b + 8
                        && pr.kind != Scenery.POND) {
                    return true;
                }
                if (pr.shape == 1 && Math.hypot(px - pr.x, py - pr.y) < pr.a + 10) {
                    return true;
                }
            }
            return false;
        }

        private void pickStars() {
            for (Block b : nearBlocks()) {
                for (Star s : b.stars) {
                    if (!s.taken && Math.hypot(s.x - x, s.y - y) < 36) {
                        s.taken = true;
                        stars++;
                        sound.play("sounds/ding.m4a");
                        for (int i = 0; i < 8; i++) {
                            float a = i * 0.785f;
                            bits.add(new float[]{s.x, s.y, (float) Math.cos(a) * 70, (float) Math.sin(a) * 70, 0.5f, 0.5f, 3, 4});
                        }
                        if (stars % SLOTS == 0) {
                            confetti.burst(w, d);
                            sound.play("sounds/win.m4a");
                        }
                    }
                }
            }
        }

        // ---- drawing ----

        private void vehicle(Canvas c, int k, int ci, int state, float vx, float vy, float headingRad, float scale) {
            Bitmap b = Vehicles.sprite(sc, k, ci, state);
            c.save();
            c.translate(vx, vy);
            c.rotate((float) Math.toDegrees(headingRad));
            c.scale(scale / sc, scale / sc);
            c.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, bmp);
            c.restore();
        }

        @Override
        protected void onDraw(Canvas c) {
            long now = System.nanoTime();
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1e9f);
            last = now;
            update(dt);

            c.drawColor(Color.parseColor("#8FCB7B"));
            c.save();
            c.translate(w / 2 - camX * sc, h * 0.56f - camY * sc);
            c.scale(sc, sc);
            float x0 = camX - w / 2 / sc - 40, x1 = camX + w / 2 / sc + 40;
            float y0 = camY - h * 0.56f / sc - 40, y1 = camY + h * 0.44f / sc + 40;
            int bx0 = (int) Math.floor(x0 / B), bx1 = (int) Math.floor(x1 / B);
            int by0 = (int) Math.floor(y0 / B), by1 = (int) Math.floor(y1 / B);

            // ground
            for (int by = by0; by <= by1; by++) {
                for (int bx = bx0; bx <= bx1; bx++) {
                    Block blk = world.get(bx, by);
                    if (grounds[blk.biome] == null) {
                        grounds[blk.biome] = Scenery.ground(blk.biome);
                    }
                    p.setShader(grounds[blk.biome]);
                    c.drawRect(bx * B, by * B, (bx + 1) * B + 1, (by + 1) * B + 1, p);
                    p.setShader(null);
                    if (blk.sea != null) {
                        drawSea(c, blk.sea);
                    }
                }
            }
            drawRoads(c, x0, y0, x1, y1);
            // low props, stars
            for (int by = by0; by <= by1; by++) {
                for (int bx = bx0; bx <= bx1; bx++) {
                    Block blk = world.get(bx, by);
                    for (Prop pr : blk.props) {
                        if (!pr.high && pr.kind >= 0) {
                            drawProp(c, pr);
                        }
                    }
                }
            }
            for (int by = by0; by <= by1; by++) {
                for (int bx = bx0; bx <= bx1; bx++) {
                    for (Star s : world.get(bx, by).stars) {
                        if (!s.taken) {
                            drawStar(c, s);
                        }
                    }
                }
            }
            // animals, traffic, the player's vehicle
            for (int by = by0; by <= by1; by++) {
                for (int bx = bx0; bx <= bx1; bx++) {
                    for (Animal a : world.get(bx, by).animals) {
                        Bitmap ab = Scenery.animal(a.kind);
                        float hs = 1 + 0.22f * (float) Math.sin(Math.PI * a.hop);
                        c.save();
                        c.translate(a.x, a.y - 7 * (float) Math.sin(Math.PI * a.hop));
                        c.rotate((float) Math.toDegrees(a.heading));
                        c.scale(hs / sc, hs / sc);
                        c.drawBitmap(ab, -ab.getWidth() / 2f, -ab.getHeight() / 2f, bmp);
                        c.restore();
                    }
                }
            }
            for (Ai a : traffic) {
                vehicle(c, a.kind, a.color, 0, a.x, a.y, (float) Math.atan2(a.dx, -a.dy), 1f);
                if (a.kind == Vehicles.AMBULANCE) {
                    flash(c, a.kind, a.x, a.y, (float) Math.atan2(a.dx, -a.dy), true);
                }
            }
            for (float[] b : bits) {
                drawBit(c, b);
            }
            int state = kind == Vehicles.DIGGER && armT > 0.2f && armT < 0.85f ? 1 : 0;
            float squash = 1 + 0.05f * (float) Math.sin(Math.PI * bounce);
            vehicle(c, kind, color, state, x, y, heading, squash);
            if (sirenT > 0) {
                flash(c, kind, x, y, heading, false);
            }
            // treetops over everything
            for (int by = by0; by <= by1; by++) {
                for (int bx = bx0; bx <= bx1; bx++) {
                    for (Prop pr : world.get(bx, by).props) {
                        if (pr.high) {
                            drawProp(c, pr);
                        }
                    }
                }
            }
            c.restore();
            drawControls(c, dt);
            if (confetti.active()) {
                confetti.draw(c, dt, d, h);
            }
            postInvalidateOnAnimation();
        }

        private void drawSea(Canvas c, float[] s) {
            if (seaShader == null) {
                seaShader = Scenery.sea();
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.parseColor("#F8EBC2"));          // wet sand edge
            c.drawRect(s[0] - 5, s[1] - 5, s[2] + 5, s[3] + 5, p);
            p.setShader(seaShader);
            c.drawRect(s[0], s[1], s[2], s[3], p);
            p.setShader(null);
            p.setColor(Color.argb(150, 255, 255, 255));      // foam along the shore
            c.drawRect(s[0] - 2, s[1] - 2, s[2] + 2, s[1] + 1.5f, p);
            c.drawRect(s[0] - 2, s[3] - 1.5f, s[2] + 2, s[3] + 2, p);
            c.drawRect(s[0] - 2, s[1] - 2, s[0] + 1.5f, s[3] + 2, p);
            c.drawRect(s[2] - 1.5f, s[1] - 2, s[2] + 2, s[3] + 2, p);
        }

        private void drawProp(Canvas c, Prop pr) {
            Bitmap b = Scenery.prop(pr.kind, pr.variant);
            c.save();
            c.translate(pr.x, pr.y);
            c.scale(1f / Scenery.scale, 1f / Scenery.scale);
            c.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, bmp);
            c.restore();
        }

        private void drawStar(Canvas c, Star s) {
            float bob = 1 + 0.08f * (float) Math.sin(spin * 4 + s.phase);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(70, 255, 213, 74));
            c.drawCircle(s.x, s.y, 20 * bob, p);
            // a picture of the star, scaled: a path whose size changes every frame is slow to draw
            Bitmap sb = Scenery.get("star", 30, 30, cv -> Rides.star(cv, 0, 0, 13, Color.parseColor("#FFD43B"),
                    Color.parseColor("#E0A800")));
            c.save();
            c.translate(s.x, s.y);
            c.scale(bob / Scenery.scale, bob / Scenery.scale);
            c.drawBitmap(sb, -sb.getWidth() / 2f, -sb.getHeight() / 2f, bmp);
            c.restore();
        }

        private void drawBit(Canvas c, float[] b) {
            float t = b[4] / b[5];
            int type = (int) b[6];
            p.setStyle(Paint.Style.FILL);
            if (type == 1) {
                p.setColor(Color.argb((int) (190 * t + 40), 150, 210, 255));
                c.drawCircle(b[0], b[1], b[7] * (1.2f - 0.4f * t), p);
            } else if (type == 0) {
                p.setColor(Color.argb((int) (120 * t), 110, 110, 118));
                c.drawCircle(b[0], b[1], b[7] + (1 - t) * 9, p);
            } else if (type == 2) {
                p.setColor(Color.argb((int) (220 * t), 140, 100, 60));
                c.drawCircle(b[0], b[1], b[7], p);
            } else {
                p.setColor(Color.argb((int) (255 * t), 255, 213, 74));
                c.drawCircle(b[0], b[1], b[7] * t + 1, p);
            }
        }

        /** Flashing lights on an ambulance or fire truck: a pulsing red and blue glow. */
        private void flash(Canvas c, int k, float vx, float vy, float hd, boolean quiet) {
            float[] lb = Vehicles.lightBar(k);
            boolean phase = ((int) (spin * 5)) % 2 == 0;
            c.save();
            c.translate(vx, vy);
            c.rotate((float) Math.toDegrees(hd));
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 2; i++) {
                boolean red = (i == 0) == phase;
                int col = red ? Color.rgb(255, 60, 60) : Color.rgb(70, 140, 255);
                float lx = lb[i * 2], ly = lb[i * 2 + 1];
                p.setColor(Color.argb(quiet ? 40 : 70, Color.red(col), Color.green(col), Color.blue(col)));
                c.drawCircle(lx, ly, quiet ? 18 : 30, p);
                p.setColor(Color.argb(quiet ? 100 : 150, Color.red(col), Color.green(col), Color.blue(col)));
                c.drawCircle(lx, ly, quiet ? 9 : 15, p);
                p.setColor(col);
                c.drawCircle(lx, ly, 3.4f, p);
            }
            c.restore();
        }

        private void drawRoads(Canvas c, float x0, float y0, float x1, float y1) {
            int vx0 = (int) Math.ceil(x0 / B - 0.2f), vx1 = (int) Math.floor(x1 / B + 0.2f);
            int hy0 = (int) Math.ceil(y0 / B - 0.2f), hy1 = (int) Math.floor(y1 / B + 0.2f);
            vx0 = (int) Math.floor((x0 - RW) / B);
            vx1 = (int) Math.ceil((x1 + RW) / B);
            hy0 = (int) Math.floor((y0 - RW) / B);
            hy1 = (int) Math.ceil((y1 + RW) / B);
            int kerb = Color.parseColor("#D8D5CE");
            int asphalt = Color.parseColor("#4A4D57");
            p.setStyle(Paint.Style.FILL);
            // pavements, then tarmac (so crossings come out clean)
            p.setColor(kerb);
            for (int i = vx0; i <= vx1; i++) {
                c.drawRect(i * B - RW / 2 - WALK, y0, i * B + RW / 2 + WALK, y1, p);
            }
            for (int j = hy0; j <= hy1; j++) {
                c.drawRect(x0, j * B - RW / 2 - WALK, x1, j * B + RW / 2 + WALK, p);
            }
            p.setColor(asphalt);
            for (int i = vx0; i <= vx1; i++) {
                c.drawRect(i * B - RW / 2, y0, i * B + RW / 2, y1, p);
            }
            for (int j = hy0; j <= hy1; j++) {
                c.drawRect(x0, j * B - RW / 2, x1, j * B + RW / 2, p);
            }
            // a lighter, slightly worn strip down each lane
            p.setColor(Color.argb(22, 255, 255, 255));
            for (int i = vx0; i <= vx1; i++) {
                c.drawRect(i * B - RW / 4 - 9, y0, i * B - RW / 4 + 9, y1, p);
                c.drawRect(i * B + RW / 4 - 9, y0, i * B + RW / 4 + 9, y1, p);
            }
            for (int j = hy0; j <= hy1; j++) {
                c.drawRect(x0, j * B - RW / 4 - 9, x1, j * B - RW / 4 + 9, p);
                c.drawRect(x0, j * B + RW / 4 - 9, x1, j * B + RW / 4 + 9, p);
            }
            // markings: white edge lines, yellow dashes in the middle, crossings at the junctions
            float edge = RW / 2 - 4;
            p.setColor(Color.argb(210, 255, 255, 255));
            for (int i = vx0; i <= vx1; i++) {
                c.drawRect(i * B - edge - 1, y0, i * B - edge + 1, y1, p);
                c.drawRect(i * B + edge - 1, y0, i * B + edge + 1, y1, p);
            }
            for (int j = hy0; j <= hy1; j++) {
                c.drawRect(x0, j * B - edge - 1, x1, j * B - edge + 1, p);
                c.drawRect(x0, j * B + edge - 1, x1, j * B + edge + 1, p);
            }
            // re-cover the junction squares so edge lines stop at the crossings
            p.setColor(asphalt);
            for (int i = vx0; i <= vx1; i++) {
                for (int j = hy0; j <= hy1; j++) {
                    c.drawRect(i * B - RW / 2, j * B - RW / 2, i * B + RW / 2, j * B + RW / 2, p);
                }
            }
            p.setColor(Color.parseColor("#F6C945"));
            for (int i = vx0; i <= vx1; i++) {
                for (float yy = (float) Math.floor(y0 / 36) * 36; yy < y1; yy += 36) {
                    if (nearLine(yy + 9, hy0, hy1)) {
                        continue;
                    }
                    c.drawRect(i * B - 1.5f, yy, i * B + 1.5f, yy + 18, p);
                }
            }
            for (int j = hy0; j <= hy1; j++) {
                for (float xx = (float) Math.floor(x0 / 36) * 36; xx < x1; xx += 36) {
                    if (nearLine(xx + 9, vx0, vx1)) {
                        continue;
                    }
                    c.drawRect(xx, j * B - 1.5f, xx + 18, j * B + 1.5f, p);
                }
            }
            p.setColor(Color.argb(235, 255, 255, 255));
            for (int i = vx0; i <= vx1; i++) {
                for (int j = hy0; j <= hy1; j++) {
                    float cx = i * B, cy = j * B, o = RW / 2 + 5;
                    for (float s = -RW / 2 + 5; s < RW / 2 - 4; s += 10) {
                        c.drawRect(cx + s, cy - o - 14, cx + s + 5, cy - o, p);
                        c.drawRect(cx + s, cy + o, cx + s + 5, cy + o + 14, p);
                        c.drawRect(cx - o - 14, cy + s, cx - o, cy + s + 5, p);
                        c.drawRect(cx + o, cy + s, cx + o + 14, cy + s + 5, p);
                    }
                }
            }
        }

        private boolean nearLine(float v, int i0, int i1) {
            for (int i = i0; i <= i1; i++) {
                if (Math.abs(v - i * B) < RW / 2 + 22) {
                    return true;
                }
            }
            return false;
        }

        private void drawControls(Canvas c, float dt) {
            // star counter
            float sx = 14 * d, sy = 30 * d, sh = 34 * d;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(190, 255, 255, 255));
            rect.set(sx, sy, sx + (SLOTS * 22 + 16) * d, sy + sh);
            c.drawRoundRect(rect, sh / 2, sh / 2, p);
            int filled = stars % SLOTS;
            for (int i = 0; i < SLOTS; i++) {
                float cx = sx + (16 + i * 22 + 5) * d, cy = sy + sh / 2;
                if (i < filled) {
                    Rides.star(c, cx, cy, 8.5f * d, Color.parseColor("#FFD43B"), Color.parseColor("#E0A800"));
                } else {
                    p.setColor(Color.argb(70, 120, 120, 140));
                    c.drawCircle(cx, cy, 4.5f * d, p);
                }
            }
            // garage button
            float gx = w - 44 * d, gy = 62 * d;
            p.setColor(Color.argb(60, 0, 0, 0));
            c.drawCircle(gx, gy + 3 * d, 30 * d, p);
            p.setColor(Color.WHITE);
            c.drawCircle(gx, gy, 30 * d, p);
            Bitmap thumb = Vehicles.sprite(d * 0.5f, kind, color, 0);
            c.save();
            c.translate(gx, gy);
            c.rotate(35);
            c.scale(0.62f * 0.62f * 2, 0.62f * 0.62f * 2);
            c.drawBitmap(thumb, -thumb.getWidth() / 2f, -thumb.getHeight() / 2f, bmp);
            c.restore();
            // steering wheel
            float wcx = wheelCx(), wcy = wheelCy(), wr = wheelR();
            p.setColor(Color.argb(60, 255, 255, 255));
            c.drawCircle(wcx, wcy, wr * 1.25f, p);
            p.setColor(Color.argb(70, 0, 0, 0));
            c.drawCircle(wcx + 2 * d, wcy + 5 * d, wr, p);
            c.save();
            c.translate(wcx, wcy);
            c.rotate(wheel * 100f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(wr * 0.2f);
            p.setColor(Color.parseColor("#3C3F4D"));
            c.drawCircle(0, 0, wr * 0.9f, p);
            p.setStrokeWidth(wr * 0.07f);
            p.setColor(Color.argb(120, 255, 255, 255));
            c.drawCircle(0, 0, wr * 0.96f, p);
            p.setStrokeWidth(wr * 0.16f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(Color.parseColor("#4A4E5E"));
            c.drawLine(-wr * 0.8f, 0, wr * 0.8f, 0, p);
            c.drawLine(0, 0, 0, wr * 0.8f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.parseColor("#F2684A"));
            c.drawCircle(0, -wr * 0.9f, wr * 0.11f, p);
            p.setColor(Color.parseColor("#FFD43B"));
            c.drawCircle(0, 0, wr * 0.27f, p);
            p.setColor(Color.parseColor("#E0A800"));
            c.drawCircle(0, 0, wr * 0.15f, p);
            c.restore();
            p.setStrokeCap(Paint.Cap.BUTT);
            // pedal
            float pl = pedalL(), pt = pedalT(), pw = 94 * d, ph = 136 * d;
            float press = pedal ? 5 * d : 0;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(70, 0, 0, 0));
            rect.set(pl, pt + 8 * d, pl + pw, pt + ph + 4 * d);
            c.drawRoundRect(rect, 22 * d, 22 * d, p);
            p.setColor(pedal ? Color.parseColor("#238A58") : Color.parseColor("#2FA36B"));
            rect.set(pl, pt + press, pl + pw, pt + ph - 6 * d + press);
            c.drawRoundRect(rect, 22 * d, 22 * d, p);
            p.setColor(Color.argb(60, 255, 255, 255));
            rect.set(pl + 8 * d, pt + 8 * d + press, pl + pw - 8 * d, pt + 30 * d + press);
            c.drawRoundRect(rect, 12 * d, 12 * d, p);
            c.save();
            c.translate(pl + pw / 2, pt + ph / 2 - 3 * d + press);
            c.scale(26 * d, 30 * d);
            p.setColor(Color.WHITE);
            c.drawPath(arrow, p);
            c.restore();
            // special button
            float spx = specialCx(), spy = specialCy();
            float sz = 1 + 0.1f * (float) Math.sin(Math.PI * bounce);
            p.setColor(Color.argb(70, 0, 0, 0));
            c.drawCircle(spx, spy + 4 * d, 40 * d * sz, p);
            p.setColor(Color.parseColor("#FFD43B"));
            c.drawCircle(spx, spy, 40 * d * sz, p);
            p.setColor(Color.argb(90, 255, 255, 255));
            c.drawCircle(spx - 8 * d, spy - 10 * d, 20 * d * sz, p);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(38 * d);
            p.setColor(Color.BLACK);
            c.drawText(specialIcon(kind), spx, spy + 13 * d, p);
        }
    }

    static String specialIcon(int kind) {
        switch (kind) {
            case Vehicles.AMBULANCE:
                return "🚨";
            case Vehicles.FIRE:
                return "💧";
            case Vehicles.DIGGER:
                return "⛏️";
            case Vehicles.TRACTOR:
                return "💨";
            default:
                return "📣";
        }
    }

    static String specialSound(int kind) {
        switch (kind) {
            case Vehicles.AMBULANCE:
                return "sounds/siren.m4a";
            case Vehicles.FIRE:
                return "sounds/whoop.m4a";
            case Vehicles.BUS:
            case Vehicles.TRUCK:
                return "sounds/honk.m4a";
            case Vehicles.TRACTOR:
                return "sounds/toot.m4a";
            case Vehicles.DIGGER:
                return "sounds/clank.m4a";
            default:
                return "sounds/beep.m4a";
        }
    }

    // ---- the vehicle picker -------------------------------------------------------------------

    private final class Picker extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path play = new Path();
        private final float d;
        private float w;
        private float h;
        private float bounce;
        private float t;
        private long last;
        private Shader sky;
        Runnable onStart;

        Picker(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            play.moveTo(-0.55f, -0.8f);
            play.lineTo(0.9f, 0);
            play.lineTo(-0.55f, 0.8f);
            play.close();
        }

        @Override
        protected void onSizeChanged(int nw, int nh, int ow, int oh) {
            w = nw;
            h = nh;
            sky = new LinearGradient(0, 0, 0, nh, Color.parseColor("#BFE6FF"), Color.parseColor("#FFF6E3"),
                    Shader.TileMode.CLAMP);
        }

        private float platformCy() {
            return h * 0.235f;
        }

        private float platformR() {
            return Math.min(w * 0.36f, h * 0.155f);
        }

        private float cell() {
            return Math.min((w - 2 * 16 * d - 3 * 10 * d) / 4, 80 * d);
        }

        private float gridTop() {
            return platformCy() + platformR() + 66 * d;
        }

        private float gridLeft() {
            return (w - (4 * cell() + 3 * 10 * d)) / 2;
        }

        private float dotsY() {
            return h - (16 + 76 + 46) * d;
        }

        private float startL() {
            return 88 * d;
        }

        private float startT() {
            return h - (16 + 76) * d;
        }

        @Override
        protected void onDraw(Canvas c) {
            long now = System.nanoTime();
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1e9f);
            last = now;
            t += dt;
            bounce = Math.max(0, bounce - dt * 2.4f);

            p.setStyle(Paint.Style.FILL);
            p.setShader(sky);
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            // soft clouds
            p.setColor(Color.argb(110, 255, 255, 255));
            for (int i = 0; i < 4; i++) {
                float cx = ((i * 0.31f + t * 0.01f) % 1.2f - 0.1f) * w, cy = h * (0.06f + 0.05f * i);
                c.drawCircle(cx, cy, 26 * d, p);
                c.drawCircle(cx + 22 * d, cy + 4 * d, 20 * d, p);
                c.drawCircle(cx - 22 * d, cy + 5 * d, 18 * d, p);
            }

            // the platform with the chosen vehicle
            float cx = w / 2, cy = platformCy(), r = platformR();
            p.setColor(Color.argb(45, 0, 0, 0));
            c.drawCircle(cx, cy + 8 * d, r, p);
            p.setColor(Color.WHITE);
            c.drawCircle(cx, cy, r, p);
            p.setColor(Rides.mix(Rides.COLORS[Vehicles.paintable(kind) ? color : 1], Color.WHITE, 0.82f));
            c.drawCircle(cx, cy, r * 0.9f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d);
            p.setColor(Color.argb(90, 255, 255, 255));
            c.drawCircle(cx, cy, r * 0.74f, p);
            p.setStyle(Paint.Style.FILL);
            float fit = (r * 1.55f) / d / Vehicles.L[kind];
            fit = Math.round(fit * 4) / 4f;
            Bitmap big = Vehicles.sprite(d * fit, kind, color, 0);
            float sw = 1 + 0.08f * (float) Math.sin(Math.PI * bounce);
            c.save();
            c.translate(cx, cy);
            c.rotate((float) Math.sin(t * 1.4f) * 5f + 8f);
            c.scale(sw, sw);
            c.drawBitmap(big, -big.getWidth() / 2f, -big.getHeight() / 2f, bmp);
            c.restore();
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(30 * d);
            p.setFakeBoldText(true);
            p.setColor(Ui.INK);
            c.drawText(Vehicles.NAMES[kind], cx, cy + r + 38 * d, p);
            p.setFakeBoldText(false);

            // the row of vehicles to choose from
            float cell = cell(), gl = gridLeft(), gt = gridTop();
            for (int i = 0; i < Vehicles.COUNT; i++) {
                float l = gl + (i % 4) * (cell + 10 * d), tp = gt + (i / 4) * (cell + 10 * d);
                boolean sel = i == kind;
                p.setColor(Color.argb(50, 0, 0, 0));
                rect.set(l, tp + 4 * d, l + cell, tp + cell + 4 * d);
                c.drawRoundRect(rect, 18 * d, 18 * d, p);
                p.setColor(sel ? Color.parseColor("#FFF3B8") : Color.WHITE);
                rect.set(l, tp, l + cell, tp + cell);
                c.drawRoundRect(rect, 18 * d, 18 * d, p);
                if (sel) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(4 * d);
                    p.setColor(Color.parseColor("#4F5BD5"));
                    c.drawRoundRect(rect, 18 * d, 18 * d, p);
                    p.setStyle(Paint.Style.FILL);
                }
                float f = Math.round((cell * 0.74f) / d / Vehicles.L[i] * 4) / 4f;
                Bitmap tb = Vehicles.sprite(d * f, i, Vehicles.paintable(i) ? color : 0, 0);
                c.save();
                c.translate(l + cell / 2, tp + cell / 2);
                c.rotate(i == kind ? (float) Math.sin(t * 3) * 4 : 0);
                c.drawBitmap(tb, -tb.getWidth() / 2f, -tb.getHeight() / 2f, bmp);
                c.restore();
            }

            // colours
            boolean paintable = Vehicles.paintable(kind);
            float dy = dotsY(), dot = 17 * d, gap = 10 * d;
            float total = Rides.COLORS.length * 2 * dot + (Rides.COLORS.length - 1) * gap;
            float dx0 = (w - total) / 2 + dot;
            for (int i = 0; i < Rides.COLORS.length; i++) {
                float dcx = dx0 + i * (2 * dot + gap);
                int a = paintable ? 255 : 60;
                p.setColor(Color.argb(a, Color.red(Rides.COLORS[i]), Color.green(Rides.COLORS[i]), Color.blue(Rides.COLORS[i])));
                c.drawCircle(dcx, dy, dot * (paintable && i == color ? 1.15f : 1f), p);
                if (paintable && i == color) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(4 * d);
                    p.setColor(Ui.INK);
                    c.drawCircle(dcx, dy, dot * 1.15f + 3 * d, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }

            // the big start button
            float sl = startL(), st = startT(), sr = w - 16 * d, sb = h - 16 * d;
            float pulse = 1 + 0.025f * (float) Math.sin(t * 4);
            p.setColor(Color.parseColor("#1F7F52"));
            rect.set(sl, st + 6 * d, sr, sb + 4 * d);
            c.drawRoundRect(rect, 38 * d, 38 * d, p);
            p.setColor(Color.parseColor("#2FA36B"));
            rect.set(sl, st, sr, sb - 2 * d);
            c.save();
            c.scale(pulse, pulse, (sl + sr) / 2, (st + sb) / 2);
            c.drawRoundRect(rect, 38 * d, 38 * d, p);
            p.setColor(Color.argb(70, 255, 255, 255));
            rect.set(sl + 10 * d, st + 8 * d, sr - 10 * d, st + 26 * d);
            c.drawRoundRect(rect, 10 * d, 10 * d, p);
            c.save();
            c.translate((sl + sr) / 2, (st + sb) / 2 - 2 * d);
            c.scale(24 * d, 24 * d);
            p.setColor(Color.WHITE);
            c.drawPath(play, p);
            c.restore();
            c.restore();
            postInvalidateOnAnimation();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() != MotionEvent.ACTION_DOWN) {
                return true;
            }
            float tx = e.getX(), ty = e.getY();
            if (tx > startL() && ty > startT()) {
                onStart.run();
                return true;
            }
            float cell = cell(), gl = gridLeft(), gt = gridTop();
            for (int i = 0; i < Vehicles.COUNT; i++) {
                float l = gl + (i % 4) * (cell + 10 * d), tp = gt + (i / 4) * (cell + 10 * d);
                if (tx >= l && tx <= l + cell && ty >= tp && ty <= tp + cell) {
                    choose(i);
                    return true;
                }
            }
            if (Math.hypot(tx - w / 2, ty - platformCy()) < platformR()) {
                bounce = 1;
                sound.play(specialSound(kind));
                return true;
            }
            if (Vehicles.paintable(kind) && Math.abs(ty - dotsY()) < 30 * d) {
                float dot = 17 * d, gap = 10 * d;
                float total = Rides.COLORS.length * 2 * dot + (Rides.COLORS.length - 1) * gap;
                float dx0 = (w - total) / 2;
                int i = (int) ((tx - dx0) / (2 * dot + gap));
                if (i >= 0 && i < Rides.COLORS.length) {
                    color = i;
                    Rides.save(DriveActivity.this, "drive_color", i);
                    bounce = 1;
                    sayColour(Rides.NAMES[i]);
                }
            }
            return true;
        }

        private void choose(int i) {
            kind = i;
            Rides.save(DriveActivity.this, "drive_kind", i);
            bounce = 1;
            sound.play(specialSound(i));
        }
    }

    private void sayColour(String name) {
        sound.say(name + ".");
    }

    // ---- activity -----------------------------------------------------------------------------

    private WorldView view;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        sound = new Sound(this);
        kind = Math.min(Vehicles.COUNT - 1, Rides.saved(this, "drive_kind", 0));
        color = Math.min(Rides.COLORS.length - 1, Rides.saved(this, "drive_color", 0));
        world = new World();

        FrameLayout root = new FrameLayout(this);
        view = new WorldView(this);
        view.setVisibility(View.GONE);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        picker = new Picker(this);
        root.addView(picker, new FrameLayout.LayoutParams(-1, -1));
        picker.onStart = () -> {
            picker.setVisibility(View.GONE);
            view.reset();
            view.setVisibility(View.VISIBLE);
            sound.play("sounds/vroom.m4a");
        };
        view.onGarage = () -> {
            view.reset();
            view.setVisibility(View.GONE);
            picker.setVisibility(View.VISIBLE);
        };
        setContentView(root);
        Ui.backButton(this);
    }

    @Override
    public void onBackPressed() {
        if (view != null && view.getVisibility() == View.VISIBLE) {
            view.onGarage.run();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        sound.stop();
    }
}
