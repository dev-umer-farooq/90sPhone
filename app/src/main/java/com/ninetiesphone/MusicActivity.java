package com.ninetiesphone;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A toy xylophone: eight coloured bars from low to high. Touching a bar plays its note and
 * makes it bounce; several fingers can play at once. There is nothing to get wrong.
 */
public class MusicActivity extends Activity {
    private static final String[] COLORS = {
            "#E5484D", "#F2994A", "#F2C94C", "#2FA36B", "#12A5A5", "#2F86E0", "#7C5CE0", "#D6409F"};
    private SoundPool pool;
    private final int[] notes = new int[8];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        pool = new SoundPool.Builder().setMaxStreams(6)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        for (int i = 0; i < notes.length; i++) {
            try (AssetFileDescriptor afd = getAssets().openFd("notes/" + (i + 1) + ".wav")) {
                notes[i] = pool.load(afd, 1);
            } catch (Exception ignored) {
            }
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.background());
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setClipChildren(false);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 52), Ui.dp(this, 16), Ui.dp(this, Ui.BACK_STRIP_DP));
        TextView title = Ui.text(this, "Music", 30, Ui.INK, true);
        title.setPadding(Ui.dp(this, 6), 0, 0, Ui.dp(this, 6));
        root.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        int full = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 32);
        for (int i = 0; i < 8; i++) {
            final int n = i;
            View bar = new View(this);
            Ui.card(bar, Color.parseColor(COLORS[i]), 18);
            bar.setContentDescription("Note " + (i + 1));
            bar.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    pool.play(notes[n], 1f, 1f, 1, 0, 1f);
                    v.animate().cancel();
                    v.setScaleX(0.93f);
                    v.setScaleY(0.86f);
                    v.animate().scaleX(1f).scaleY(1f).setDuration(260)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(3f));
                }
                return true;
            });
            // Low notes are long bars, high notes short, like the real instrument.
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    (int) (full * (1f - i * 0.065f)), 0, 1f);
            lp.setMargins(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            root.addView(bar, lp);
        }
        root.setMotionEventSplittingEnabled(true);
        setContentView(root);
        Ui.backButton(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (pool != null) {
            pool.release();
        }
    }
}
