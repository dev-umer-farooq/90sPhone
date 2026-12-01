package com.ninetiesphone;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * "Where is the star?" Three big shapes; a voice asks for one. The right one bounces and
 * cheers, a wrong one just wobbles, and a new round follows.
 */
public class ShapesActivity extends Activity {
    private static final int[] COLORS = {
            Color.parseColor("#E5484D"), Color.parseColor("#2F86E0"), Color.parseColor("#2FA36B"),
            Color.parseColor("#F2A93B"), Color.parseColor("#7C5CE0")};

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final ShapeView[] cards = new ShapeView[3];
    private Sound sound;
    private TextView prompt;
    private String target;
    private String lastTarget = "";
    private boolean busy;

    /** One card: a white tile with a single coloured shape in the middle. */
    private static final class ShapeView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        String shape = "circle";

        ShapeView(Context c) {
            super(c);
        }

        void set(String shape, int color) {
            this.shape = shape;
            paint.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float r = Math.min(getWidth(), getHeight()) * 0.36f;
            canvas.drawPath(Shapes.byName(shape, getWidth() / 2f, getHeight() / 2f, r), paint);
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        sound = new Sound(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.background());
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 52), pad, Ui.dp(this, Ui.BACK_STRIP_DP));
        root.setClipChildren(false);
        root.setClipToPadding(false);

        // Tapping the question repeats it.
        prompt = Ui.text(this, "", 28, Ui.INK, true);
        prompt.setGravity(Gravity.CENTER);
        Ui.card(prompt, Color.WHITE, 24);
        prompt.setOnClickListener(v -> ask());
        root.addView(prompt, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 84)));

        for (int i = 0; i < cards.length; i++) {
            ShapeView card = new ShapeView(this);
            Ui.card(card, Color.WHITE, 28);
            card.setOnClickListener(v -> pick((ShapeView) v));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
            lp.topMargin = Ui.dp(this, 14);
            root.addView(card, lp);
            cards[i] = card;
        }
        setContentView(root);
        Ui.backButton(this);
        newRound();
    }

    private void newRound() {
        busy = false;
        List<String> names = new ArrayList<>(java.util.Arrays.asList(Shapes.NAMES));
        Collections.shuffle(names, random);
        // Avoid asking for the same shape twice in a row.
        if (names.get(0).equals(lastTarget)) {
            Collections.swap(names, 0, 3);
        }
        target = names.get(0);
        lastTarget = target;
        List<String> shown = new ArrayList<>(names.subList(0, 3));
        Collections.shuffle(shown, random);
        int colorStart = random.nextInt(COLORS.length);
        for (int i = 0; i < cards.length; i++) {
            cards[i].set(shown.get(i), COLORS[(colorStart + i * 2) % COLORS.length]);
            cards[i].setScaleX(1f);
            cards[i].setScaleY(1f);
            cards[i].setAlpha(1f);
        }
        prompt.setText("Where is the " + target + "?");
        ask();
    }

    private void ask() {
        sound.say("Where is the " + target + "?");
    }

    private void pick(ShapeView card) {
        if (busy) {
            return;
        }
        if (card.shape.equals(target)) {
            busy = true;
            for (ShapeView other : cards) {
                if (other != card) {
                    other.animate().alpha(0.25f).setDuration(200);
                }
            }
            card.animate().scaleX(1.12f).scaleY(1.12f).setDuration(180)
                    .withEndAction(() -> card.animate().scaleX(1f).scaleY(1f).setDuration(180));
            prompt.setText("Yes! " + target + "!");
            sound.play("sounds/win.m4a", () -> sound.say(random.nextBoolean() ? "Yay!" : "Good job!"));
            h.postDelayed(this::newRound, 2600);
        } else {
            // A gentle wobble, then the question again. No buzzer, no "wrong".
            card.animate().translationX(Ui.dp(this, 14)).setDuration(60).withEndAction(() ->
                    card.animate().translationX(-Ui.dp(this, 14)).setDuration(90).withEndAction(() ->
                            card.animate().translationX(0).setDuration(60)));
            sound.say("Try again.", this::ask);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacksAndMessages(null);
        sound.stop();
    }
}
