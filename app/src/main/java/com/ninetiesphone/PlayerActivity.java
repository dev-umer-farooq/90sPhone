package com.ninetiesphone;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.VideoView;

import java.util.ArrayList;

/**
 * Plays one video full screen, then moves on to the next. Only three things to learn: swipe
 * left or right for the next or previous video, the round button in the middle to pause, and
 * the slider to move within the video. The usual back button stays at the bottom-left.
 */
public class PlayerActivity extends Activity {
    private ArrayList<String> videos;
    private int index;
    private VideoView view;
    private ImageView pause;
    private SeekBar slider;
    private boolean wantPlaying = true;
    private boolean dragging;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!dragging && view.getDuration() > 0) {
                slider.setMax(view.getDuration());
                slider.setProgress(view.getCurrentPosition());
            }
            view.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        videos = getIntent().getStringArrayListExtra("videos");
        index = b != null ? b.getInt("index") : getIntent().getIntExtra("index", 0);
        if (videos == null || videos.isEmpty()) {
            finish();
            return;
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        view = new VideoView(this);
        root.addView(view, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        // Swipes anywhere on the picture change the video.
        GestureDetector swipes = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onFling(MotionEvent a, MotionEvent z, float vx, float vy) {
                if (a == null || z == null) {
                    return false;
                }
                float dx = z.getX() - a.getX();
                if (Math.abs(dx) < Ui.dp(PlayerActivity.this, 60) || Math.abs(dx) < Math.abs(z.getY() - a.getY())) {
                    return false;
                }
                int n = videos.size();
                slideTo(dx < 0 ? (index + 1) % n : (index - 1 + n) % n, dx < 0 ? 1 : -1);
                return true;
            }
        });
        root.setOnTouchListener((v, e) -> swipes.onTouchEvent(e));

        pause = new ImageView(this);
        pause.setBackground(Ui.oval(0x80000000));
        pause.setContentDescription("Pause or play");
        pause.setOnClickListener(v -> togglePause());
        root.addView(pause, new FrameLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84), Gravity.CENTER));
        showPauseState();

        slider = new SeekBar(this);
        slider.setProgressTintList(ColorStateList.valueOf(Ui.CORAL));
        slider.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(0xAAFFFFFF));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                dragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                view.seekTo(s.getProgress());
                dragging = false;
            }
        });
        // Sits beside the back button, level with it.
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, Ui.BACK_SIZE_DP), Gravity.BOTTOM);
        sl.setMargins(Ui.dp(this, Ui.BACK_LEFT_DP + Ui.BACK_SIZE_DP + 6), 0, Ui.dp(this, 10),
                Ui.dp(this, Ui.BACK_BOTTOM_DP));
        root.addView(slider, sl);

        setContentView(root);
        Ui.backButton(this);

        view.setOnCompletionListener(mp -> play((index + 1) % videos.size()));
        view.setOnErrorListener((mp, what, extra) -> {
            // Skip a clip the phone cannot decode instead of leaving the screen.
            if (videos.size() > 1 && index + 1 < videos.size()) {
                play(index + 1);
            } else {
                finish();
            }
            return true;
        });
        // Turn the screen to match each clip, so phone videos shot upright fill the display.
        view.setOnPreparedListener(mp -> {
            setRequestedOrientation(mp.getVideoWidth() >= mp.getVideoHeight()
                    ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            // The new video glides in from the side it was swiped from.
            view.animate().translationX(0).setDuration(240).start();
        });
        play(index);
    }

    private void togglePause() {
        wantPlaying = !wantPlaying;
        if (wantPlaying) {
            view.start();
        } else {
            view.pause();
        }
        showPauseState();
    }

    /** Faint pause bars while playing; a clear play triangle while paused. */
    private void showPauseState() {
        pause.setImageDrawable(new Glyph(!wantPlaying));
        pause.setAlpha(wantPlaying ? 0.45f : 1f);
    }

    /** Swipe: the current video slides off one way and the new one comes in from the other. */
    private void slideTo(int i, int dir) {
        float w = getWindow().getDecorView().getWidth();
        view.animate().translationX(-dir * w).setDuration(180).withEndAction(() -> {
            view.setTranslationX(dir * w);
            play(i);
        }).start();
    }

    private void play(int i) {
        if (i < 0 || i >= videos.size()) {
            return;
        }
        index = i;
        wantPlaying = true;
        showPauseState();
        slider.setProgress(0);
        view.setVideoPath(videos.get(i));
        view.start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        if (view != null) {
            view.removeCallbacks(tick);
            view.post(tick);
            if (wantPlaying && !view.isPlaying()) {
                view.start();
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (view != null) {
            view.removeCallbacks(tick);
            view.pause();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("index", index);
    }

    /** Pause bars or a play triangle, drawn in white. */
    private static final class Glyph extends Drawable {
        private final boolean play;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Glyph(boolean play) {
            this.play = play;
            paint.setColor(Color.WHITE);
        }

        @Override
        public void draw(Canvas c) {
            float w = getBounds().width();
            float h = getBounds().height();
            if (play) {
                Path p = new Path();
                p.moveTo(w * 0.38f, h * 0.28f);
                p.lineTo(w * 0.72f, h * 0.5f);
                p.lineTo(w * 0.38f, h * 0.72f);
                p.close();
                c.drawPath(p, paint);
            } else {
                float r = w * 0.04f;
                c.drawRoundRect(w * 0.33f, h * 0.3f, w * 0.44f, h * 0.7f, r, r, paint);
                c.drawRoundRect(w * 0.56f, h * 0.3f, w * 0.67f, h * 0.7f, r, r, paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter f) {
            paint.setColorFilter(f);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
