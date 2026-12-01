package com.ninetiesphone;

import android.graphics.Path;
import android.graphics.RectF;

/** Path builders shared by the games. All take a centre point and a radius-like size. */
final class Shapes {
    static final String[] NAMES = {"circle", "square", "triangle", "star", "heart"};

    private Shapes() {
    }

    static Path byName(String name, float cx, float cy, float r) {
        switch (name) {
            case "square":
                return square(cx, cy, r);
            case "triangle":
                return triangle(cx, cy, r);
            case "star":
                return star(cx, cy, r);
            case "heart":
                return heart(cx, cy, r);
            default:
                return circle(cx, cy, r);
        }
    }

    static Path circle(float cx, float cy, float r) {
        Path p = new Path();
        p.addCircle(cx, cy, r, Path.Direction.CW);
        return p;
    }

    static Path square(float cx, float cy, float r) {
        Path p = new Path();
        float s = r * 0.88f;
        p.addRoundRect(new RectF(cx - s, cy - s, cx + s, cy + s), r * 0.12f, r * 0.12f, Path.Direction.CW);
        return p;
    }

    static Path triangle(float cx, float cy, float r) {
        Path p = new Path();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r, cy + r * 0.82f);
        p.lineTo(cx - r, cy + r * 0.82f);
        p.close();
        return p;
    }

    static Path star(float cx, float cy, float r) {
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rad = i % 2 == 0 ? r : r * 0.45f;
            float x = cx + (float) Math.cos(a) * rad;
            float y = cy + (float) Math.sin(a) * rad;
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.close();
        return p;
    }

    static Path heart(float cx, float cy, float r) {
        Path p = new Path();
        p.moveTo(cx, cy + r * 0.9f);
        p.cubicTo(cx - r * 1.5f, cy - r * 0.1f, cx - r * 0.7f, cy - r * 1.2f, cx, cy - r * 0.4f);
        p.cubicTo(cx + r * 0.7f, cy - r * 1.2f, cx + r * 1.5f, cy - r * 0.1f, cx, cy + r * 0.9f);
        p.close();
        return p;
    }

    /** Simple line pictures to colour in, by index; null means a blank page. */
    static Path picture(int index, float cx, float cy, float r) {
        Path p = new Path();
        switch (index) {
            case 0: // car
                p.addRoundRect(new RectF(cx - r, cy - r * 0.1f, cx + r, cy + r * 0.45f),
                        r * 0.15f, r * 0.15f, Path.Direction.CW);
                p.moveTo(cx - r * 0.6f, cy - r * 0.1f);
                p.lineTo(cx - r * 0.35f, cy - r * 0.6f);
                p.lineTo(cx + r * 0.4f, cy - r * 0.6f);
                p.lineTo(cx + r * 0.65f, cy - r * 0.1f);
                p.addCircle(cx - r * 0.55f, cy + r * 0.5f, r * 0.24f, Path.Direction.CW);
                p.addCircle(cx + r * 0.55f, cy + r * 0.5f, r * 0.24f, Path.Direction.CW);
                return p;
            case 1:
                return star(cx, cy, r);
            case 2: // house
                p.addRect(cx - r * 0.75f, cy - r * 0.1f, cx + r * 0.75f, cy + r * 0.85f, Path.Direction.CW);
                p.moveTo(cx - r * 0.95f, cy - r * 0.1f);
                p.lineTo(cx, cy - r * 0.95f);
                p.lineTo(cx + r * 0.95f, cy - r * 0.1f);
                p.close();
                p.addRect(cx - r * 0.18f, cy + r * 0.3f, cx + r * 0.18f, cy + r * 0.85f, Path.Direction.CW);
                return p;
            case 3: // fish
                p.addOval(new RectF(cx - r * 0.9f, cy - r * 0.5f, cx + r * 0.5f, cy + r * 0.5f), Path.Direction.CW);
                p.moveTo(cx + r * 0.45f, cy);
                p.lineTo(cx + r, cy - r * 0.5f);
                p.lineTo(cx + r, cy + r * 0.5f);
                p.close();
                p.addCircle(cx - r * 0.5f, cy - r * 0.12f, r * 0.07f, Path.Direction.CW);
                return p;
            case 4:
                return heart(cx, cy, r);
            case 5: // sun
                p.addCircle(cx, cy, r * 0.5f, Path.Direction.CW);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    p.moveTo(cx + (float) Math.cos(a) * r * 0.65f, cy + (float) Math.sin(a) * r * 0.65f);
                    p.lineTo(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r);
                }
                return p;
            default:
                return null;
        }
    }
}
