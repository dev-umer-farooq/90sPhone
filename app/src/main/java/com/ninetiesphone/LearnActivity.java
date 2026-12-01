package com.ninetiesphone;

import android.app.Activity;
import android.view.animation.BounceInterpolator;
import java.io.InputStream;
import java.io.IOException;
import android.widget.ImageView;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Tap-and-hear learning screen with three modes: "numbers" (0 to 10, says the number),
 * "letters" (A to Z, says "A for Apple") and "animals" (says the name, then plays a real recording).
 */
public class LearnActivity extends Activity {
    private static final String[][] LETTERS = {
            {"A", "Apple", "🍎"}, {"B", "Ball", "⚽"}, {"C", "Cat", "🐱"},
            {"D", "Dog", "🐶"}, {"E", "Elephant", "🐘"}, {"F", "Fish", "🐟"},
            {"G", "Grapes", "🍇"}, {"H", "Hat", "🎩"}, {"I", "Ice cream", "🍦"},
            {"J", "Juice", "🧃"}, {"K", "Kite", "🪁"}, {"L", "Lion", "🦁"},
            {"M", "Moon", "🌙"}, {"N", "Nose", "👃"}, {"O", "Orange", "🍊"},
            {"P", "Parrot", "🦜"}, {"Q", "Queen", "👑"}, {"R", "Rabbit", "🐰"},
            {"S", "Sun", "☀️"}, {"T", "Tree", "🌳"}, {"U", "Umbrella", "☂️"},
            {"V", "Van", "🚐"}, {"W", "Watch", "⌚"}, {"X", "Xylophone", "🎶"},
            {"Y", "Yo-yo", "🪀"}, {"Z", "Zebra", "🦓"}};
    private static final String[] NUMBER_WORDS = {
            "Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten"};
    /** File name (real photo and real recording in assets/animals), word shown, fallback picture. */
    private static final String[][] ANIMALS = {
            {"cow", "Cow", "🐄"}, {"dog", "Dog", "🐕"}, {"cat", "Cat", "🐈"},
            {"duck", "Duck", "🦆"}, {"sheep", "Sheep", "🐑"}, {"lion", "Lion", "🦁"},
            {"horse", "Horse", "🐎"}, {"rooster", "Rooster", "🐓"},
            {"frog", "Frog", "🐸"}, {"monkey", "Monkey", "🐒"},
            {"elephant", "Elephant", "🐘"}, {"peacock", "Peacock", "🦚"}};

    private static final int NUMBERS = 0;
    private static final int LETTERS_MODE = 1;
    private static final int ANIMALS_MODE = 2;

    private int mode;
    private TextView big;
    private TextView sub;
    /** Real photo of the animal, shown on the stage in animals mode. */
    private ImageView photo;
    /** The tappable picture beside the letter in letters mode. */
    private TextView pic;
    private int current;
    private Sound sound;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        sound = new Sound(this);
        String m = getIntent().getStringExtra("mode");
        mode = "letters".equals(m) ? LETTERS_MODE : "animals".equals(m) ? ANIMALS_MODE : NUMBERS;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.background());
        int pad = Ui.dp(this, 14);
        // The bottom strip belongs to the back button, so scrolling content never slides under it.
        root.setPadding(0, Ui.dp(this, 52), 0, Ui.dp(this, Ui.BACK_STRIP_DP));
        root.setClipToPadding(false);

        TextView title = Ui.text(this, mode == LETTERS_MODE ? "ABC" : mode == ANIMALS_MODE ? "Animals" : "123",
                30, Ui.INK, true);
        title.setPadding(pad + Ui.dp(this, 8), 0, pad, 0);
        root.addView(title);

        // The stage: shows what was tapped, very large.
        LinearLayout stage = new LinearLayout(this);
        stage.setOrientation(LinearLayout.VERTICAL);
        stage.setGravity(Gravity.CENTER);
        Ui.card(stage, Color.WHITE, 30);
        String first = mode == LETTERS_MODE ? "A" : mode == ANIMALS_MODE ? ANIMALS[0][2] : "0";
        big = Ui.text(this, first, mode == NUMBERS ? 96 : 84, Ui.INK, true);
        big.setGravity(Gravity.CENTER);
        big.setIncludeFontPadding(false);
        if (mode == LETTERS_MODE) {
            // The letter with its picture beside it; the picture is a toy the child can tap.
            LinearLayout pair = new LinearLayout(this);
            pair.setGravity(Gravity.CENTER);
            pair.setClipChildren(false);
            stage.setClipChildren(false);
            pair.addView(big);
            pic = Ui.text(this, LETTERS[0][2], 84, Ui.INK, false);
            pic.setIncludeFontPadding(false);
            pic.setPadding(Ui.dp(this, 22), 0, 0, 0);
            pic.setContentDescription("Picture");
            pic.setOnClickListener(v -> {
                jump();
                sound.say(LETTERS[current][0] + " for " + LETTERS[current][1] + ".");
            });
            pair.addView(pic);
            stage.addView(pair);
        } else {
            stage.addView(big);
        }
        if (mode == ANIMALS_MODE) {
            big.setVisibility(View.GONE);
            photo = new ImageView(this);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Ui.card(photo, Color.parseColor("#F1E6D8"), 24);
            photo.setClipToOutline(true);
            photo.setElevation(0);
            photo.setImageBitmap(animalPhoto(0, 1));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Ui.dp(this, 190), Ui.dp(this, 190));
            plp.bottomMargin = Ui.dp(this, 6);
            stage.addView(photo, plp);
        }
        sub = Ui.text(this, "Tap one!", 24, Ui.MUTED, true);
        sub.setGravity(Gravity.CENTER);
        stage.addView(sub);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, mode == NUMBERS ? 210 : mode == ANIMALS_MODE ? 260 : 190));
        int m7 = Ui.dp(this, 7);
        slp.setMargins(pad + m7, Ui.dp(this, 10), pad + m7, Ui.dp(this, 8));
        root.addView(stage, slp);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(mode == LETTERS_MODE ? 4 : 3);
        grid.setClipChildren(false);
        int count = mode == LETTERS_MODE ? LETTERS.length : mode == ANIMALS_MODE ? ANIMALS.length : 11;
        for (int i = 0; i < count; i++) {
            grid.addView(key(i));
        }
        grid.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 16));
        grid.setClipToPadding(false);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(grid);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        Ui.backButton(this);
    }

    private Bitmap animalPhoto(int value, int sample) {
        return asset("animals/" + ANIMALS[value][0] + ".jpg", sample);
    }

    private Bitmap asset(String path, int sample) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        try (InputStream in = getAssets().open(path)) {
            return BitmapFactory.decodeStream(in, null, o);
        } catch (IOException e) {
            return null;
        }
    }

    /** The picture drops in with a bounce, then rocks a little, like a toy landing. */
    private void dropIn() {
        pic.animate().cancel();
        pic.setTranslationY(-Ui.dp(this, 140));
        pic.setRotation(0);
        pic.setScaleX(0.4f);
        pic.setScaleY(0.4f);
        pic.animate().translationY(0).scaleX(1f).scaleY(1f).setDuration(520)
                .setInterpolator(new BounceInterpolator())
                .withEndAction(() -> pic.animate().rotation(14).setDuration(130)
                        .setInterpolator(new android.view.animation.LinearInterpolator())
                        .withEndAction(() -> pic.animate().rotation(-12).setDuration(220)
                                .withEndAction(() -> pic.animate().rotation(0).setDuration(160))));
    }

    /** Tapping the picture makes it jump and spin once. */
    private void jump() {
        pic.animate().cancel();
        pic.setRotation(0);
        pic.setScaleX(1f);
        pic.setScaleY(1f);
        pic.setTranslationY(0);
        pic.animate().translationY(-Ui.dp(this, 46)).rotation(360).scaleX(1.25f).scaleY(1.25f)
                .setDuration(260).setInterpolator(new android.view.animation.DecelerateInterpolator())
                .withEndAction(() -> pic.animate().translationY(0).scaleX(1f).scaleY(1f).setDuration(420)
                        .setInterpolator(new BounceInterpolator())
                        .withEndAction(() -> pic.setRotation(0)));
    }

    /** A tile that is simply the animal's photo. */
    private View animalKey(int value) {
        ImageView k = new ImageView(this);
        k.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Ui.card(k, Ui.PASTELS[value % Ui.PASTELS.length], 22);
        k.setClipToOutline(true);
        k.setImageBitmap(animalPhoto(value, 2));
        return k;
    }

    private View key(int value) {
        String label = mode == LETTERS_MODE ? LETTERS[value][0]
                : mode == ANIMALS_MODE ? ANIMALS[value][2] : String.valueOf(value);
        View k;
        if (mode == ANIMALS_MODE) {
            k = animalKey(value);
        } else {
            TextView t = Ui.text(this, label, mode == LETTERS_MODE ? 34 : 44, Ui.INK, true);
            t.setGravity(Gravity.CENTER);
            Ui.card(t, Ui.PASTELS[value % Ui.PASTELS.length], 22);
            k = t;
        }
        k.setContentDescription(mode == ANIMALS_MODE ? ANIMALS[value][1] : label);
        k.setOnClickListener(v -> {
            v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120));
            say(value);
        });
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = Ui.dp(this, mode == LETTERS_MODE ? 78 : 104);
        int m = Ui.dp(this, 6);
        lp.setMargins(m, m, m, m);
        k.setLayoutParams(lp);
        return k;
    }

    private void say(int value) {
        if (mode == LETTERS_MODE) {
            current = value;
            big.setText(LETTERS[value][0]);
            pic.setText(LETTERS[value][2]);
            dropIn();
            sub.setText(LETTERS[value][1]);
            sound.say(LETTERS[value][0] + " for " + LETTERS[value][1] + ".");
        } else if (mode == ANIMALS_MODE) {
            photo.setImageBitmap(animalPhoto(value, 1));
            sub.setText(ANIMALS[value][1]);
            // The name, then the real animal's recording.
            sound.say(ANIMALS[value][1] + ".", () -> sound.play("animals/" + ANIMALS[value][0] + ".m4a"));
        } else {
            big.setText(String.valueOf(value));
            sub.setText(NUMBER_WORDS[value]);
            sound.say(NUMBER_WORDS[value] + ".");
        }
        View pop = mode == ANIMALS_MODE ? photo : big;
        pop.setScaleX(0.6f);
        pop.setScaleY(0.6f);
        pop.animate().scaleX(1f).scaleY(1f).setDuration(220);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        sound.stop();
    }
}
