package com.ninetiesphone;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * Finger painting. A row of colours on top, a big page underneath with a simple line
 * picture to colour in. The page button gives a clean sheet with the next picture.
 * Nothing is saved.
 */
public class DrawActivity extends Activity {
    private static final int[] COLORS = {
            Color.parseColor("#E5484D"), Color.parseColor("#F2843B"), Color.parseColor("#F5C518"),
            Color.parseColor("#2FA36B"), Color.parseColor("#2F86E0"), Color.parseColor("#7C5CE0"),
            Color.parseColor("#EC6BAE"), Color.parseColor("#3A2E2A")};
    private static final int PICTURES = 7; // six line pictures plus one blank page

    private Page page;
    private final View[] rings = new View[COLORS.length];

    private static final class Page extends View {
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path stroke = new Path();
        private Bitmap bitmap;
        private Canvas canvas;
        private float lastX;
        private float lastY;
        int picture;

        Page(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeCap(Paint.Cap.ROUND);
            brush.setStrokeJoin(Paint.Join.ROUND);
            brush.setStrokeWidth(26 * d);
            brush.setColor(COLORS[0]);
            outline.setStyle(Paint.Style.STROKE);
            outline.setStrokeCap(Paint.Cap.ROUND);
            outline.setStrokeJoin(Paint.Join.ROUND);
            outline.setStrokeWidth(7 * d);
            outline.setColor(Color.parseColor("#3A2E2A"));
        }

        void setColor(int color) {
            brush.setColor(color);
        }

        void clear() {
            if (canvas != null) {
                canvas.drawColor(Color.WHITE);
            }
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            if (w <= 0 || h <= 0) {
                return;
            }
            Bitmap fresh = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(fresh);
            c.drawColor(Color.WHITE);
            if (bitmap != null) {
                c.drawBitmap(bitmap, 0, 0, null);
                bitmap.recycle();
            }
            bitmap = fresh;
            canvas = c;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (bitmap != null) {
                c.drawBitmap(bitmap, 0, 0, null);
            }
            // The picture is drawn on top, so its lines stay visible over the colouring.
            float r = Math.min(getWidth(), getHeight()) * 0.36f;
            Path pic = Shapes.picture(picture, getWidth() / 2f, getHeight() / 2f, r);
            if (pic != null) {
                c.drawPath(pic, outline);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (canvas == null) {
                return true;
            }
            float x = e.getX();
            float y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = x;
                    lastY = y;
                    // A tap alone leaves a dot.
                    canvas.drawPoint(x, y, brush);
                    break;
                case MotionEvent.ACTION_MOVE:
                    stroke.reset();
                    stroke.moveTo(lastX, lastY);
                    stroke.quadTo(lastX, lastY, (x + lastX) / 2f, (y + lastY) / 2f);
                    stroke.lineTo(x, y);
                    canvas.drawPath(stroke, brush);
                    lastX = x;
                    lastY = y;
                    break;
                default:
                    break;
            }
            invalidate();
            return true;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.background());
        int pad = Ui.dp(this, 12);
        root.setPadding(pad, Ui.dp(this, 48), pad, Ui.dp(this, Ui.BACK_STRIP_DP));
        root.setClipChildren(false);
        root.setClipToPadding(false);

        LinearLayout palette = new LinearLayout(this);
        palette.setGravity(Gravity.CENTER);
        palette.setWeightSum(COLORS.length);
        for (int i = 0; i < COLORS.length; i++) {
            final int index = i;
            // A white ring shows which colour is picked.
            FrameLayout ring = new FrameLayout(this);
            int inset = Ui.dp(this, 4);
            ring.setPadding(inset, inset, inset, inset);
            View dot = new View(this);
            dot.setBackground(Ui.oval(COLORS[i]));
            ring.addView(dot);
            ring.setOnClickListener(v -> choose(index));
            int size = Ui.dp(this, 40);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, size, 1f);
            palette.addView(ring, lp);
            rings[i] = ring;
        }
        root.addView(palette, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        page = new Page(this);
        Ui.card(page, Color.WHITE, 24);
        page.setClipToOutline(true);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        plp.topMargin = Ui.dp(this, 10);
        root.addView(page, plp);
        setContentView(root);
        Ui.backButton(this);

        // Clean sheet with the next picture, opposite the back button.
        ImageView next = new ImageView(this);
        next.setImageDrawable(new Ui.Icon(Ui.Icon.PAGE, Color.WHITE));
        next.setBackground(Ui.oval(Color.parseColor("#2FA36B")));
        int ipad = Ui.dp(this, 12);
        next.setPadding(ipad, ipad, ipad, ipad);
        next.setElevation(Ui.dp(this, 6));
        next.setContentDescription("New page");
        next.setOnClickListener(v -> {
            page.picture = (page.picture + 1) % PICTURES;
            page.clear();
        });
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(
                Ui.dp(this, Ui.BACK_SIZE_DP), Ui.dp(this, Ui.BACK_SIZE_DP), Gravity.BOTTOM | Gravity.END);
        nlp.setMargins(0, 0, Ui.dp(this, Ui.BACK_LEFT_DP), Ui.dp(this, Ui.BACK_BOTTOM_DP));
        ((FrameLayout) findViewById(android.R.id.content)).addView(next, nlp);
        choose(0);
    }

    private void choose(int index) {
        page.setColor(COLORS[index]);
        for (int i = 0; i < rings.length; i++) {
            rings[i].setBackground(i == index ? Ui.oval(Ui.INK) : null);
            rings[i].setScaleX(i == index ? 1.15f : 1f);
            rings[i].setScaleY(i == index ? 1.15f : 1f);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }
}
