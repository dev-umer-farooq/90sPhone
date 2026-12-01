package com.ninetiesphone;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A pretend phone call: it rings like a real outgoing call, "answers", and plays a few
 * lines (the family's own recordings, or the phone's speech voice) with pauses in between so the child can talk back. No real call is placed.
 */
public class FakeCallActivity extends Activity {
    private static final int RING_MS = 6000;
    private static final int GAP_MS = 2800;
    /** How many of the family's own recordings one call plays. */
    private static final int CLIPS_PER_CALL = 5;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<String> clips = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private float pitch = 1f;
    private MediaPlayer player;
    private TextView status;
    private ObjectAnimator pulse;
    private int next;
    private long connectedAt;
    private boolean over;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        String name = getIntent().getStringExtra("name");
        String voice = getIntent().getStringExtra("voice");
        if (name == null) {
            finish();
            return;
        }
        findClips(name, voice);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#1F4E5F"), Color.parseColor("#123440")}));
        int pad = Ui.dp(this, 24);
        root.setPadding(pad, Ui.dp(this, 96), pad, Ui.dp(this, 64));

        TextView title = Ui.text(this, name, 42, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        status = Ui.text(this, "Calling…", 22, Color.parseColor("#BFE3EC"), false);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, Ui.dp(this, 6), 0, 0);
        root.addView(status);

        // Face on a white disc inside a soft ring that pulses while it rings.
        FrameLayout stage = new FrameLayout(this);
        View ring = new View(this);
        ring.setBackground(Ui.oval(0x33FFFFFF));
        int ringSize = Ui.dp(this, 268);
        stage.addView(ring, new FrameLayout.LayoutParams(ringSize, ringSize, Gravity.CENTER));
        FrameLayout disc = new FrameLayout(this);
        disc.setBackground(Ui.oval(Color.WHITE));
        int dpad = Ui.dp(this, 16);
        disc.setPadding(dpad, dpad, dpad, dpad);
        Bitmap face = Faces.load(this, name);
        if (face != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(face);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            disc.addView(iv);
        } else {
            TextView initial = Ui.text(this, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT),
                    96, Ui.INK, true);
            initial.setGravity(Gravity.CENTER);
            disc.addView(initial, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        int discSize = Ui.dp(this, 220);
        stage.addView(disc, new FrameLayout.LayoutParams(discSize, discSize, Gravity.CENTER));
        root.addView(stage, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        pulse = ObjectAnimator.ofPropertyValuesHolder(ring,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.86f, 1.12f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.86f, 1.12f),
                PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0.25f));
        pulse.setDuration(1100);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.RESTART);
        pulse.start();

        ImageView end = new ImageView(this);
        end.setImageDrawable(new Ui.Icon(Ui.Icon.HANG_UP, Color.WHITE));
        end.setBackground(Ui.oval(Color.parseColor("#E5484D")));
        end.setElevation(Ui.dp(this, 6));
        int epad = Ui.dp(this, 22);
        end.setPadding(epad, epad, epad, epad);
        end.setContentDescription("End call");
        end.setOnClickListener(v -> endCall());
        root.addView(end, new LinearLayout.LayoutParams(Ui.dp(this, 104), Ui.dp(this, 104)));
        setContentView(root);

        // Outgoing-call ringing tone, looping until the other side "picks up".
        play("sounds/ring.m4a", true, null);
        h.postDelayed(this::connect, RING_MS);
    }

    /**
     * What the other side says. A few of the person's own recordings, taking turns from call to
     * call so every recording gets played; otherwise the bundled voice (a man's or a woman's)
     * says hello, three of its lines in rotation, and bye bye. The phone's speech voice is the
     * last resort, for a build without the bundled clips.
     */
    private void findClips(String name, String voice) {
        clips.addAll(Family.nextRecordings(this, name, CLIPS_PER_CALL));
        if (!clips.isEmpty()) {
            return;
        }
        List<String> bundled = Family.bundledLines(this, voice);
        if (bundled.size() >= 3) {
            String gender = "male".equals(voice) ? "male" : "female";
            clips.add(bundled.get(0));
            clips.addAll(Family.rotate(this, "bundled_" + gender,
                    bundled.subList(1, bundled.size() - 1), 3));
            clips.add(bundled.get(bundled.size() - 1));
            return;
        }
        pitch = "male".equals(voice) ? 0.75f : 1.2f;
        String child = new Store(this).childName();
        lines.add(child.isEmpty() ? "Hello!" : "Hello " + child + "!");
        lines.add("How are you?");
        lines.add("I love you!");
        lines.add("Bye bye!");
    }

    /** Plays one bundled sound; runs {@code after} when it finishes (never for looping sounds). */
    private void play(String asset, boolean loop, Runnable after) {
        releasePlayer();
        try {
            player = new MediaPlayer();
            Sound.setSource(this, player, asset); // a family recording or a bundled sound
            player.setLooping(loop);
            if (after != null) {
                player.setOnCompletionListener(mp -> after.run());
                player.setOnErrorListener((mp, what, extra) -> {
                    after.run();
                    return true;
                });
            }
            player.prepare();
            player.start();
        } catch (Exception e) {
            if (after != null) {
                h.postDelayed(after, 300);
            }
        }
    }

    private void connect() {
        if (over) {
            return;
        }
        pulse.cancel();
        connectedAt = System.currentTimeMillis();
        tick();
        play("sounds/pickup.m4a", false, () -> h.postDelayed(this::playNext, 500));
    }

    private void tick() {
        if (over) {
            return;
        }
        long s = (System.currentTimeMillis() - connectedAt) / 1000;
        status.setText(String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60));
        h.postDelayed(this::tick, 1000);
    }

    private void playNext() {
        if (over) {
            return;
        }
        if (next >= Math.max(clips.size(), lines.size())) {
            h.postDelayed(this::endCall, 1000);
            return;
        }
        Runnable then = () -> h.postDelayed(this::playNext, GAP_MS);
        if (!clips.isEmpty()) {
            play(clips.get(next++), false, then);
        } else {
            Speaker.get(this).speak(lines.get(next++), pitch, () -> {
                if (!over) {
                    then.run();
                }
            });
        }
    }

    private void endCall() {
        if (over) {
            return;
        }
        over = true;
        h.removeCallbacksAndMessages(null);
        Speaker.get(this).stop();
        if (pulse != null) {
            pulse.cancel();
        }
        status.setText("Call ended");
        // The short beeps a phone makes when the other side hangs up.
        play("sounds/end.m4a", false, () -> h.postDelayed(this::finish, 200));
    }

    private void releasePlayer() {
        if (player != null) {
            player.release();
            player = null;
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
        // Leaving the screen for any reason ends the pretend call.
        over = true;
        h.removeCallbacksAndMessages(null);
        if (pulse != null) {
            pulse.cancel();
        }
        releasePlayer();
        Speaker.get(this).stop();
        finish();
    }

    @Override
    public void onBackPressed() {
        endCall();
    }
}
