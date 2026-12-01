package com.ninetiesphone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/** Shared look: one warm background, white cards, soft pastel accents, dark ink text. */
final class Ui {
    static final int INK = Color.parseColor("#2B2A33");
    static final int MUTED = Color.parseColor("#6B6A75");
    static final int BG_TOP = Color.parseColor("#FFF9F1");
    static final int BG_BOTTOM = Color.parseColor("#FFEEDD");
    static final int CARD = Color.WHITE;
    static final int CORAL = Color.parseColor("#F2684A");
    /** Soft tints for the people cards, used in order. */
    static final int[] PASTELS = {
            Color.parseColor("#D9ECFF"), Color.parseColor("#FFE0D2"), Color.parseColor("#DDF3E4"),
            Color.parseColor("#EAE2FF"), Color.parseColor("#FFF0C2")};

    private Ui() {
    }

    interface PinResult {
        void onPin(String pin);
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    static GradientDrawable background() {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{BG_TOP, BG_BOTTOM});
    }

    static RippleDrawable pressable(Context c, int color, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(0x22000000), rounded(c, color, radiusDp),
                rounded(c, Color.WHITE, radiusDp));
    }

    /** Gives a view a rounded card background with a soft shadow. */
    static void card(View v, int color, float radiusDp) {
        v.setBackground(pressable(v.getContext(), color, radiusDp));
        v.setElevation(dp(v.getContext(), 5));
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        }
        return t;
    }

    static TextView button(Context c, String label, int color) {
        TextView b = text(c, label, 18, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(pressable(c, color, 16));
        b.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        b.setMinHeight(dp(c, 56));
        return b;
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    /** Hides the system bars and lets the background run under the camera cut-out. */
    static void immersive(Activity a) {
        WindowManager.LayoutParams lp = a.getWindow().getAttributes();
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        a.getWindow().setAttributes(lp);
        a.getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** Size and position of the back button, the same on every screen and over other apps. */
    static final int BACK_SIZE_DP = 56;
    static final int BACK_LEFT_DP = 14;
    static final int BACK_BOTTOM_DP = 16;
    /** Height kept free at the bottom of scrolling screens so nothing hides under the button. */
    static final int BACK_STRIP_DP = BACK_BOTTOM_DP + BACK_SIZE_DP + 8;

    static ImageView backView(Context c) {
        ImageView b = new ImageView(c);
        b.setImageDrawable(new Icon(Icon.BACK, Color.WHITE));
        b.setBackground(oval(CORAL));
        int pad = dp(c, 11);
        b.setPadding(pad, pad, pad, pad);
        b.setElevation(dp(c, 6));
        b.setContentDescription("Back");
        return b;
    }

    /** Puts the big round back button at the bottom-left of a screen, above everything else. */
    static void backButton(Activity a) {
        ImageView b = backView(a);
        b.setOnClickListener(v -> a.onBackPressed());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(a, BACK_SIZE_DP), dp(a, BACK_SIZE_DP), Gravity.BOTTOM | Gravity.START);
        lp.setMargins(dp(a, BACK_LEFT_DP), 0, 0, dp(a, BACK_BOTTOM_DP));
        ((ViewGroup) a.findViewById(android.R.id.content)).addView(b, lp);
    }

    static void askPin(Activity a, String title, PinResult onPin) {
        EditText e = new EditText(a);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        e.setTextSize(24);
        e.setGravity(Gravity.CENTER);
        FrameLayout box = new FrameLayout(a);
        int pad = dp(a, 24);
        box.setPadding(pad, dp(a, 8), pad, 0);
        box.addView(e);
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("OK", (x, y) -> onPin.onPin(e.getText().toString()))
                .setNegativeButton("Cancel", null)
                .create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
    }

    /** A short word drawn as a logo, for the 123 and ABC cards. */
    static final class TextIcon extends Drawable {
        private final String text;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        TextIcon(String text, int color) {
            this.text = text;
            p.setColor(color);
            p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        public void draw(Canvas c) {
            float s = Math.min(getBounds().width(), getBounds().height());
            p.setTextSize(s * 0.36f);
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(text, getBounds().exactCenterX(),
                    getBounds().exactCenterY() - (fm.ascent + fm.descent) / 2f, p);
        }

        @Override
        public void setAlpha(int alpha) {
            p.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter f) {
            p.setColorFilter(f);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** Simple drawn icons, so nothing depends on how the phone renders emoji. */
    static final class Icon extends Drawable {
        static final int PLAY = 0;
        static final int HANG_UP = 1;
        static final int LOCK = 2;
        static final int BACK = 3;
        static final int HOME = 4;
        static final int CAMERA = 5;
        static final int FLIP = 6;
        static final int BRUSH = 7;
        static final int BALLOON = 8;
        static final int STAR = 9;
        static final int PAW = 10;
        static final int PAGE = 11;

        private final int kind;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Icon(int kind, int color) {
            this.kind = kind;
            p.setColor(color);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        public void draw(Canvas c) {
            float w = getBounds().width();
            float h = getBounds().height();
            float s = Math.min(w, h);
            c.save();
            c.translate(getBounds().left + (w - s) / 2f, getBounds().top + (h - s) / 2f);
            if (kind == PLAY) {
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                p.setStrokeWidth(s * 0.08f);
                Path t = new Path();
                t.moveTo(s * 0.36f, s * 0.26f);
                t.lineTo(s * 0.74f, s * 0.5f);
                t.lineTo(s * 0.36f, s * 0.74f);
                t.close();
                c.drawPath(t, p);
            } else if (kind == HANG_UP) {
                // A handset lying face down: an arch with two thicker ends.
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.13f);
                c.drawArc(new RectF(s * 0.2f, s * 0.36f, s * 0.8f, s * 0.92f), 205, 130, false, p);
                p.setStrokeWidth(s * 0.2f);
                c.drawLine(s * 0.22f, s * 0.56f, s * 0.26f, s * 0.6f, p);
                c.drawLine(s * 0.78f, s * 0.56f, s * 0.74f, s * 0.6f, p);
            } else if (kind == LOCK) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.09f);
                c.drawArc(new RectF(s * 0.32f, s * 0.16f, s * 0.68f, s * 0.6f), 180, 180, false, p);
                c.drawLine(s * 0.32f, s * 0.38f, s * 0.32f, s * 0.48f, p);
                c.drawLine(s * 0.68f, s * 0.38f, s * 0.68f, s * 0.48f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(s * 0.22f, s * 0.46f, s * 0.78f, s * 0.86f), s * 0.08f, s * 0.08f, p);
            } else if (kind == CAMERA) {
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(s * 0.2f, s * 0.34f, s * 0.8f, s * 0.74f), s * 0.08f, s * 0.08f, p);
                c.drawRoundRect(new RectF(s * 0.38f, s * 0.26f, s * 0.62f, s * 0.4f), s * 0.04f, s * 0.04f, p);
                Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
                hole.setColor(0x55000000);
                c.drawCircle(s * 0.5f, s * 0.54f, s * 0.12f, hole);
            } else if (kind == FLIP) {
                // Two curved arrows chasing each other.
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.08f);
                RectF r = new RectF(s * 0.26f, s * 0.26f, s * 0.74f, s * 0.74f);
                c.drawArc(r, 200, 130, false, p);
                c.drawArc(r, 20, 130, false, p);
                c.drawLine(s * 0.74f, s * 0.3f, s * 0.72f, s * 0.44f, p);
                c.drawLine(s * 0.26f, s * 0.7f, s * 0.28f, s * 0.56f, p);
            } else if (kind == BRUSH) {
                // A fat crayon: slanted body with a dot of colour at the tip.
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.16f);
                c.drawLine(s * 0.68f, s * 0.3f, s * 0.42f, s * 0.6f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(s * 0.32f, s * 0.72f, s * 0.08f, p);
            } else if (kind == BALLOON) {
                p.setStyle(Paint.Style.FILL);
                c.drawOval(new RectF(s * 0.3f, s * 0.18f, s * 0.7f, s * 0.64f), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.04f);
                c.drawLine(s * 0.5f, s * 0.64f, s * 0.5f, s * 0.86f, p);
            } else if (kind == STAR) {
                p.setStyle(Paint.Style.FILL);
                c.drawPath(Shapes.star(s * 0.5f, s * 0.52f, s * 0.3f), p);
            } else if (kind == PAW) {
                p.setStyle(Paint.Style.FILL);
                c.drawOval(new RectF(s * 0.34f, s * 0.46f, s * 0.66f, s * 0.76f), p);
                c.drawCircle(s * 0.3f, s * 0.42f, s * 0.07f, p);
                c.drawCircle(s * 0.43f, s * 0.31f, s * 0.07f, p);
                c.drawCircle(s * 0.57f, s * 0.31f, s * 0.07f, p);
                c.drawCircle(s * 0.7f, s * 0.42f, s * 0.07f, p);
            } else if (kind == PAGE) {
                // A fresh sheet with a folded corner.
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.07f);
                Path sheet = new Path();
                sheet.moveTo(s * 0.32f, s * 0.24f);
                sheet.lineTo(s * 0.56f, s * 0.24f);
                sheet.lineTo(s * 0.7f, s * 0.38f);
                sheet.lineTo(s * 0.7f, s * 0.76f);
                sheet.lineTo(s * 0.32f, s * 0.76f);
                sheet.close();
                c.drawPath(sheet, p);
            } else if (kind == HOME) {
                // A little house: roof line plus a filled body.
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.1f);
                Path roof = new Path();
                roof.moveTo(s * 0.12f, s * 0.5f);
                roof.lineTo(s * 0.5f, s * 0.16f);
                roof.lineTo(s * 0.88f, s * 0.5f);
                c.drawPath(roof, p);
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(s * 0.26f, s * 0.46f, s * 0.74f, s * 0.86f), s * 0.06f, s * 0.06f, p);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.1f);
                Path a = new Path();
                a.moveTo(s * 0.58f, s * 0.26f);
                a.lineTo(s * 0.34f, s * 0.5f);
                a.lineTo(s * 0.58f, s * 0.74f);
                c.drawPath(a, p);
            }
            c.restore();
        }

        @Override
        public void setAlpha(int alpha) {
            p.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter f) {
            p.setColorFilter(f);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
