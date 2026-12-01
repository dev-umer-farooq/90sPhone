package com.ninetiesphone;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

/**
 * Parent screen for recording one person's own voice: as many short clips as they like. The
 * pretend calls and the chat take turns through all of them, so more clips means more variety.
 * Entirely optional; any clip can be played back or deleted.
 */
public class RecordActivity extends Activity {
    /** Ideas only: the person may say anything, in any language. */
    private static final String[] IDEAS = {
            "Hello!", "How are you?", "What are you doing?", "I love you!", "Did you eat?",
            "I miss you!", "Let's play later!", "Give me a big hug!", "You are so clever!",
            "Be good, okay?", "Sing a little song", "Bye bye!"};
    private static final int BLUE = Color.parseColor("#2F6FED");
    private static final int GREY = Color.parseColor("#495057");
    private static final int RED = Color.parseColor("#C92A2A");

    private String name;
    private LinearLayout list;
    private MediaRecorder recorder;
    private File recording;
    private MediaPlayer player;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        name = getIntent().getStringExtra("name");
        if (name == null || !getIntent().getBooleanExtra("authed", false)) {
            finish();
            return;
        }
        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        list.setPadding(pad, Ui.dp(this, 40), pad, pad);
        scroll.addView(list);
        setContentView(scroll);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Kiosk.grantOwnPermissions(this);
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            }
        }
        build();
    }

    private void build() {
        list.removeAllViews();
        list.addView(Ui.text(this, name + "'s voice", 28, Ui.INK, true));
        TextView hint = Ui.text(this, "Record as many short clips as you like, up to 20 seconds each. "
                + "Every pretend call plays a few of them and the chat answers with one, taking turns "
                + "so all of them get heard. Say anything, in any language. With no clips, a friendly "
                + "built-in voice speaks instead.", 15, Ui.MUTED, false);
        hint.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        list.addView(hint);
        TextView ideas = Ui.text(this, "Ideas: " + String.join("  ·  ", IDEAS), 14, Ui.MUTED, false);
        ideas.setPadding(0, 0, 0, Ui.dp(this, 14));
        list.addView(ideas);

        boolean live = recorder != null;
        TextView rec = Ui.button(this, live ? "■  Stop recording" : "●  Record a new clip", live ? RED : BLUE);
        rec.setOnClickListener(v -> {
            if (recorder != null) {
                stopRecording();
            } else {
                startRecording();
            }
        });
        list.addView(rec, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        java.util.List<String> clips = Family.voices(this, name);
        if (recording != null) {
            clips.remove(recording.getAbsolutePath()); // still being written: listed once it stops
        }
        TextView count = Ui.text(this, clips.isEmpty() ? "No clips yet" : clips.size() + " clip"
                + (clips.size() == 1 ? "" : "s"), 18, Ui.INK, true);
        count.setPadding(0, Ui.dp(this, 22), 0, Ui.dp(this, 4));
        list.addView(count);
        for (int i = 0; i < clips.size(); i++) {
            File f = new File(clips.get(i));
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            TextView label = Ui.text(this, "Clip " + (i + 1) + "   " + seconds(f), 16, Ui.INK, false);
            row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(button("Play", GREY, () -> play(f)));
            row.addView(button("Delete", GREY, () -> {
                stopAll();
                f.delete();
                build();
            }));
            list.addView(row);
        }
        TextView done = Ui.button(this, "Done", BLUE);
        done.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 28);
        list.addView(done, lp);
    }

    private String seconds(File f) {
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setDataSource(f.getPath());
            mp.prepare();
            return Math.max(1, Math.round(mp.getDuration() / 1000f)) + " s";
        } catch (Exception e) {
            return "";
        } finally {
            mp.release();
        }
    }

    private TextView button(String label, int color, Runnable action) {
        TextView b = Ui.button(this, label, color);
        b.setTextSize(15);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        b.setLayoutParams(lp);
        return b;
    }

    private void startRecording() {
        stopAll();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Ui.toast(this, "The microphone permission is needed");
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            return;
        }
        // Named by time, so clips keep the order they were made in and never overwrite each other.
        File f = new File(Family.voiceDir(this, name), System.currentTimeMillis() + ".m4a");
        f.getParentFile().mkdirs();
        try {
            MediaRecorder r = new MediaRecorder();
            r.setAudioSource(MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioSamplingRate(44100);
            r.setAudioEncodingBitRate(96000);
            r.setMaxDuration(20_000);
            r.setOnInfoListener((mr, what, extra) -> {
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    stopRecording();
                }
            });
            r.setOutputFile(f.getPath());
            r.prepare();
            r.start();
            recorder = r;
            recording = f;
        } catch (Exception e) {
            f.delete();
            Ui.toast(this, "Could not record");
        }
        build();
    }

    private void stopRecording() {
        if (recorder == null) {
            return;
        }
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            recording.delete(); // stopped before anything was captured
        }
        recorder.release();
        recorder = null;
        recording = null;
        build();
    }

    private void play(File f) {
        stopAll();
        try {
            player = new MediaPlayer();
            player.setDataSource(f.getPath());
            player.prepare();
            player.start();
        } catch (Exception e) {
            Ui.toast(this, "Could not play it");
        }
    }

    private void stopAll() {
        if (recorder != null) {
            stopRecording();
        }
        if (player != null) {
            player.release();
            player = null;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopAll();
        // Like the parent settings, this screen closes when left, so the PIN is needed again.
        finish();
    }
}
