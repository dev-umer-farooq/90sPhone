package com.ninetiesphone;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * A pretend chat for children who love sending voice notes: hold the round button to record,
 * let go to "send", tap a note to hear it again, or type a message. Nothing leaves the phone;
 * notes are kept in the app's own storage and the oldest are dropped. The other side answers
 * with one of that person's recorded phrases when the family made some, otherwise with a
 * little text. The look is deliberately its own and does not copy any real messaging app.
 */
public class ChatActivity extends Activity {
    private static final int HEADER = Color.parseColor("#3B5BDB");
    private static final int WALL = Color.parseColor("#F3F4F8");
    private static final int OUT = Color.parseColor("#DCE4FF");
    private static final int IN = Color.WHITE;
    private static final int ACCENT = Color.parseColor("#3B5BDB");
    private static final int GREY = Color.parseColor("#667781");
    private static final int ICON = Color.parseColor("#54656F");
    private static final int TICK = Color.parseColor("#3B5BDB");
    private static final int BAR = Color.parseColor("#B3C0C7");
    private static final int TEXT = Color.parseColor("#111B21");
    private static final int KEEP = 40;
    private static final int MAX_RECORD_MS = 60_000;
    private static final String[] TEXT_REPLIES = {"❤️", "😘", "👍", "😄", "🥰", "🤗"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Msg> msgs = new ArrayList<>();
    private final Random random = new Random();
    private String who;
    /** "male" or "female": which bundled voice answers when the family recorded none. */
    private String whoVoice = "female";
    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;
    private ImageView action;
    private View typing;
    private LinearLayout recording;
    private TextView timer;
    private TextView status;

    private MediaRecorder recorder;
    private File recordFile;
    private long recordStart;
    private final List<Float> amps = new ArrayList<>();
    private float downX;
    private boolean cancelled;

    private MediaPlayer player;
    private Bubble playing;

    /** One chat entry. Voice notes have a file (the child's own) or an "asset": the path of a reply clip. */
    private static final class Msg {
        boolean out;
        String text;
        String file;
        String asset;
        int durMs;
        float[] amps;
        long time;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().setStatusBarColor(HEADER);
        getWindow().setNavigationBarColor(WALL);
        // White status-bar icons on the green header.
        getWindow().getDecorView().setSystemUiVisibility(0);
        Store.Call first = firstCall();
        who = first != null ? first.name : "Friend";
        if (first != null) {
            whoVoice = first.voice;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(WALL);
        root.setClipChildren(false);
        root.addView(header(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(60)));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(inputBar());
        setContentView(root);

        load();
        for (Msg m : msgs) {
            list.addView(new Bubble(m).row);
        }
        toBottom();
    }

    private Store.Call firstCall() {
        try {
            List<Store.Call> calls = new Store(this).calls();
            return calls.isEmpty() ? null : calls.get(0);
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- layout

    private View header() {
        LinearLayout h = new LinearLayout(this);
        h.setBackgroundColor(HEADER);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(4), 0, dp(8), 0);

        ImageView back = new ImageView(this);
        back.setImageDrawable(new Glyph(Glyph.BACK, Color.WHITE));
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setContentDescription("Back");
        back.setOnClickListener(v -> finish());
        h.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));

        h.addView(avatar(dp(40)), new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(10), 0, 0, 0);
        TextView name = label(who, 18, Color.WHITE);
        name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        names.addView(name);
        status = label("online", 13, 0xDDFFFFFF);
        names.addView(status);
        h.addView(names, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        for (int kind : new int[]{Glyph.DOTS}) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(new Glyph(kind, Color.WHITE));
            iv.setPadding(dp(9), dp(9), dp(9), dp(9));
            h.addView(iv, new LinearLayout.LayoutParams(dp(42), dp(42)));
        }
        return h;
    }

    private ImageView avatar(int size) {
        ImageView iv = new ImageView(this);
        iv.setBackground(oval(Color.parseColor("#DFE5E7")));
        Bitmap face = Faces.load(this, who);
        if (face != null) {
            iv.setImageBitmap(face);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            iv.setImageDrawable(new Glyph(Glyph.PERSON, Color.WHITE));
        }
        iv.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setOval(0, 0, v.getWidth(), v.getHeight());
            }
        });
        iv.setClipToOutline(true);
        return iv;
    }

    private View inputBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.BOTTOM);
        bar.setPadding(dp(6), dp(4), dp(6), dp(6));
        bar.setClipChildren(false);
        bar.setClipToPadding(false);

        FrameLayout pill = new FrameLayout(this);
        pill.setBackground(round(Color.WHITE, 24));
        pill.setElevation(dp(1));

        // Normal state: a smiley and the text box.
        LinearLayout typingRow = new LinearLayout(this);
        typingRow.setGravity(Gravity.CENTER_VERTICAL);
        typingRow.addView(decor(Glyph.SMILE), new LinearLayout.LayoutParams(dp(44), dp(48)));
        input = new EditText(this);
        input.setBackground(null);
        input.setHint("Message");
        input.setHintTextColor(Color.parseColor("#8696A0"));
        input.setTextColor(TEXT);
        input.setTextSize(18);
        input.setPadding(0, dp(10), 0, dp(10));
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                showAction();
            }
        });
        typingRow.addView(input, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        typingRow.setPadding(0, 0, dp(14), 0);
        typing = typingRow;
        pill.addView(typingRow);

        // Recording state: red mic, running time, "slide to cancel".
        recording = new LinearLayout(this);
        recording.setGravity(Gravity.CENTER_VERTICAL);
        recording.setVisibility(View.GONE);
        ImageView red = new ImageView(this);
        red.setImageDrawable(new Glyph(Glyph.MIC, Color.parseColor("#E53935")));
        red.setPadding(dp(11), dp(12), dp(7), dp(12));
        recording.addView(red, new LinearLayout.LayoutParams(dp(44), dp(48)));
        timer = label("0:00", 18, TEXT);
        recording.addView(timer);
        TextView slide = label("‹  Slide to cancel", 16, GREY);
        slide.setGravity(Gravity.CENTER);
        recording.addView(slide, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        pill.addView(recording, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(48)));

        bar.addView(pill, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        action = new ImageView(this);
        action.setBackground(oval(ACCENT));
        action.setPadding(dp(12), dp(12), dp(12), dp(12));
        action.setElevation(dp(1));
        action.setOnTouchListener(this::onAction);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(48), dp(48));
        alp.leftMargin = dp(6);
        bar.addView(action, alp);
        showAction();
        return bar;
    }

    private ImageView decor(int kind) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Glyph(kind, ICON));
        iv.setPadding(dp(10), dp(12), dp(10), dp(12));
        return iv;
    }

    private boolean hasText() {
        return input.getText().toString().trim().length() > 0;
    }

    private void showAction() {
        action.setImageDrawable(new Glyph(hasText() ? Glyph.SEND : Glyph.MIC, Color.WHITE));
        action.setContentDescription(hasText() ? "Send" : "Hold to record");
    }

    // ---------------------------------------------------------------- sending

    private boolean onAction(View v, MotionEvent e) {
        if (hasText()) {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                Msg m = new Msg();
                m.out = true;
                m.text = input.getText().toString().trim();
                m.time = System.currentTimeMillis();
                input.setText("");
                add(m);
                replyLater(false);
            }
            return true;
        }
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX();
                cancelled = false;
                startRecording();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (recorder != null && downX - e.getRawX() > dp(90)) {
                    cancelled = true;
                    stopRecording();
                }
                return true;
            case MotionEvent.ACTION_UP:
                stopRecording();
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelled = true;
                stopRecording();
                return true;
            default:
                return true;
        }
    }

    private final Runnable recordTick = new Runnable() {
        @Override
        public void run() {
            if (recorder == null) {
                return;
            }
            long ms = SystemClock.elapsedRealtime() - recordStart;
            timer.setText(clock((int) ms));
            try {
                amps.add(Math.min(1f, recorder.getMaxAmplitude() / 14000f));
            } catch (RuntimeException ignored) {
            }
            if (ms >= MAX_RECORD_MS) {
                stopRecording();
                return;
            }
            main.postDelayed(this, 70);
        }
    };

    private void startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Kiosk.grantOwnPermissions(this);
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
                return;
            }
        }
        stopPlayback();
        File dir = new File(getFilesDir(), "chat");
        dir.mkdirs();
        recordFile = new File(dir, System.currentTimeMillis() + ".m4a");
        try {
            MediaRecorder r = new MediaRecorder();
            r.setAudioSource(MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioSamplingRate(44100);
            r.setAudioEncodingBitRate(64000);
            r.setOutputFile(recordFile.getPath());
            r.prepare();
            r.start();
            recorder = r;
        } catch (Exception e) {
            recorder = null;
            recordFile.delete();
            return;
        }
        recordStart = SystemClock.elapsedRealtime();
        amps.clear();
        typing.setVisibility(View.INVISIBLE);
        recording.setVisibility(View.VISIBLE);
        timer.setText("0:00");
        action.animate().scaleX(1.7f).scaleY(1.7f).setDuration(120);
        main.post(recordTick);
    }

    private void stopRecording() {
        if (recorder == null) {
            return;
        }
        main.removeCallbacks(recordTick);
        int ms = (int) (SystemClock.elapsedRealtime() - recordStart);
        boolean ok = true;
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            ok = false; // released before anything was captured
        }
        recorder.release();
        recorder = null;
        recording.setVisibility(View.GONE);
        typing.setVisibility(View.VISIBLE);
        action.animate().scaleX(1f).scaleY(1f).setDuration(120);
        if (!ok || cancelled || ms < 700) {
            recordFile.delete();
            return;
        }
        Msg m = new Msg();
        m.out = true;
        m.file = recordFile.getPath();
        m.durMs = ms;
        m.amps = shrink(amps, 34);
        m.time = System.currentTimeMillis();
        add(m);
        replyLater(true);
    }

    /** The other side "answers": a voice note (the family's own or a bundled one), or a little text. */
    private void replyLater(boolean withVoice) {
        main.removeCallbacksAndMessages("reply");
        main.postAtTime(() -> status.setText(withVoice ? "recording audio…" : "typing…"),
                "reply", SystemClock.uptimeMillis() + 900);
        main.postAtTime(() -> {
            status.setText("online");
            Msg m = new Msg();
            m.time = System.currentTimeMillis();
            String clip = withVoice ? randomClip() : null;
            if (clip != null) {
                m.asset = clip;
                m.durMs = assetDuration(clip);
                m.amps = new float[34];
                Random r = new Random(clip.hashCode());
                for (int i = 0; i < m.amps.length; i++) {
                    m.amps[i] = 0.2f + 0.8f * r.nextFloat() * (float) Math.sin(Math.PI * (i + 1) / 35f);
                }
            } else {
                m.text = TEXT_REPLIES[random.nextInt(TEXT_REPLIES.length)];
            }
            add(m);
        }, "reply", SystemClock.uptimeMillis() + 3200);
    }

    /**
     * The next of this person's recordings, taking turns so each gets played; without any, the
     * next bundled line in a man's or a woman's voice. Null only if neither exists.
     */
    private String randomClip() {
        List<String> clips = Family.nextRecordings(this, who, 1);
        if (clips.isEmpty()) {
            clips = Family.rotate(this, "chat_" + whoVoice, Family.bundledLines(this, whoVoice), 1);
        }
        return clips.isEmpty() ? null : clips.get(0);
    }

    private int assetDuration(String path) {
        MediaPlayer mp = new MediaPlayer();
        try {
            Sound.setSource(this, mp, path);
            mp.prepare();
            return mp.getDuration();
        } catch (Exception e) {
            return 2000;
        } finally {
            mp.release();
        }
    }

    private static float[] shrink(List<Float> src, int n) {
        float[] out = new float[n];
        if (src.isEmpty()) {
            java.util.Arrays.fill(out, 0.15f);
            return out;
        }
        for (int i = 0; i < n; i++) {
            int a = i * src.size() / n;
            int z = Math.max(a + 1, (i + 1) * src.size() / n);
            float max = 0;
            for (int j = a; j < z && j < src.size(); j++) {
                max = Math.max(max, src.get(j));
            }
            out[i] = Math.max(0.12f, max);
        }
        return out;
    }

    private void add(Msg m) {
        msgs.add(m);
        list.addView(new Bubble(m).row);
        while (msgs.size() > KEEP) {
            Msg old = msgs.remove(0);
            if (old.file != null) {
                new File(old.file).delete();
            }
            list.removeViewAt(0);
        }
        save();
        toBottom();
    }

    private void toBottom() {
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    // ---------------------------------------------------------------- playback

    private void toggle(Bubble b) {
        if (playing == b && player != null) {
            if (player.isPlaying()) {
                player.pause();
            } else {
                player.start();
                main.post(playTick);
            }
            b.showPlaying(player.isPlaying());
            return;
        }
        stopPlayback();
        MediaPlayer mp = new MediaPlayer();
        try {
            // The child's own note, or a reply: one of the other person's recorded phrases.
            Sound.setSource(this, mp, b.m.asset != null ? b.m.asset : b.m.file);
            mp.prepare();
        } catch (Exception e) {
            mp.release();
            return;
        }
        player = mp;
        playing = b;
        mp.setOnCompletionListener(done -> stopPlayback());
        mp.start();
        b.showPlaying(true);
        main.post(playTick);
    }

    private final Runnable playTick = new Runnable() {
        @Override
        public void run() {
            if (player == null || playing == null || !player.isPlaying()) {
                return;
            }
            int dur = Math.max(1, player.getDuration());
            playing.wave.setProgress(player.getCurrentPosition() / (float) dur);
            playing.length.setText(clock(player.getCurrentPosition()));
            main.postDelayed(this, 50);
        }
    };

    private void stopPlayback() {
        main.removeCallbacks(playTick);
        if (player != null) {
            player.release();
            player = null;
        }
        if (playing != null) {
            playing.showPlaying(false);
            playing.wave.setProgress(0);
            playing.length.setText(clock(playing.m.durMs));
            playing = null;
        }
    }

    // ---------------------------------------------------------------- bubbles

    /** The views of one message. */
    private final class Bubble {
        final Msg m;
        final FrameLayout row;
        Wave wave;
        TextView length;
        ImageView play;

        Bubble(Msg m) {
            this.m = m;
            row = new FrameLayout(ChatActivity.this);
            LinearLayout box = new LinearLayout(ChatActivity.this);
            box.setBackground(round(m.out ? OUT : IN, 9));
            box.setElevation(dp(1));
            if (m.text != null) {
                buildText(box);
            } else {
                buildVoice(box);
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    m.out ? Gravity.END : Gravity.START);
            lp.setMargins(m.out ? dp(48) : dp(2), dp(2), m.out ? dp(2) : dp(48), dp(3));
            row.addView(box, lp);
        }

        private void buildText(LinearLayout box) {
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(9), dp(6), dp(8), dp(4));
            TextView t = label(m.text, 18, TEXT);
            box.addView(t);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.END;
            box.addView(stamp(), lp);
        }

        private void buildVoice(LinearLayout box) {
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.setPadding(dp(6), dp(6), dp(6), dp(4));
            // The person's picture with a small mic, on the side the real app puts it.
            FrameLayout face = new FrameLayout(ChatActivity.this);
            ImageView pic;
            if (m.out) {
                pic = new ImageView(ChatActivity.this);
                pic.setBackground(oval(Color.parseColor("#DFE5E7")));
                pic.setImageDrawable(new Glyph(Glyph.PERSON, Color.WHITE));
            } else {
                pic = avatar(dp(46));
            }
            face.addView(pic, new FrameLayout.LayoutParams(dp(46), dp(46)));
            ImageView mic = new ImageView(ChatActivity.this);
            mic.setImageDrawable(new Glyph(Glyph.MIC, m.out ? TICK : ACCENT));
            face.addView(mic, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.BOTTOM | Gravity.END));
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(dp(50), dp(48));

            play = new ImageView(ChatActivity.this);
            play.setPadding(dp(6), dp(6), dp(6), dp(6));
            play.setContentDescription("Play voice note");
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(42), dp(42));

            LinearLayout mid = new LinearLayout(ChatActivity.this);
            mid.setOrientation(LinearLayout.VERTICAL);
            wave = new Wave(ChatActivity.this, m.amps);
            mid.addView(wave, new LinearLayout.LayoutParams(dp(150), dp(30)));
            LinearLayout foot = new LinearLayout(ChatActivity.this);
            foot.setGravity(Gravity.CENTER_VERTICAL);
            length = label(clock(m.durMs), 12, GREY);
            foot.addView(length, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            foot.addView(stamp());
            mid.addView(foot, new LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mlp.setMargins(dp(2), dp(6), dp(6), 0);

            if (m.out) {
                box.addView(face, flp);
                box.addView(play, plp);
                box.addView(mid, mlp);
            } else {
                box.addView(play, plp);
                box.addView(mid, mlp);
                box.addView(face, flp);
            }
            showPlaying(false);
            box.setOnClickListener(v -> toggle(this));
            play.setOnClickListener(v -> toggle(this));
        }

        void showPlaying(boolean on) {
            if (play != null) {
                play.setImageDrawable(new Glyph(on ? Glyph.PAUSE : Glyph.PLAY, ICON));
            }
        }

        /** Time and, on the child's own messages, a small "sent" tick. */
        private View stamp() {
            LinearLayout s = new LinearLayout(ChatActivity.this);
            s.setGravity(Gravity.CENTER_VERTICAL);
            String at = new SimpleDateFormat("h:mm a", Locale.US).format(new Date(m.time)).toLowerCase(Locale.US);
            s.addView(label(at, 11, GREY));
            if (m.out) {
                ImageView ticks = new ImageView(ChatActivity.this);
                ticks.setImageDrawable(new Glyph(Glyph.TICKS, TICK));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(12), dp(12));
                lp.leftMargin = dp(3);
                s.addView(ticks, lp);
            }
            return s;
        }
    }

    /** The row of little bars in a voice note, with a dot showing how far it has played. */
    private static final class Wave extends View {
        private final float[] amps;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float progress;

        Wave(Context c, float[] amps) {
            super(c);
            this.amps = amps != null && amps.length > 0 ? amps : new float[]{0.2f};
        }

        void setProgress(float p) {
            progress = Math.max(0, Math.min(1, p));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float dot = h * 0.22f;
            float left = dot;
            float span = w - 2 * dot;
            float step = span / amps.length;
            float bar = step * 0.5f;
            for (int i = 0; i < amps.length; i++) {
                float x = left + i * step + step / 2;
                float half = Math.max(bar / 2, amps[i] * h * 0.42f);
                paint.setColor((i + 0.5f) / amps.length <= progress ? TICK : BAR);
                c.drawRoundRect(x - bar / 2, h / 2 - half, x + bar / 2, h / 2 + half, bar / 2, bar / 2, paint);
            }
            paint.setColor(TICK);
            c.drawCircle(left + span * progress, h / 2, dot, paint);
        }
    }

    // ---------------------------------------------------------------- storage

    private File storeFile() {
        return new File(getFilesDir(), "chat.json");
    }

    private void load() {
        try {
            JSONArray a = new JSONArray(new String(Files.readAllBytes(storeFile().toPath()), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Msg m = new Msg();
                m.out = o.optBoolean("out");
                m.text = o.has("text") ? o.getString("text") : null;
                m.file = o.has("file") ? o.getString("file") : null;
                m.asset = o.has("asset") ? o.getString("asset") : null;
                m.durMs = o.optInt("dur");
                m.time = o.optLong("time");
                JSONArray am = o.optJSONArray("amps");
                if (am != null) {
                    m.amps = new float[am.length()];
                    for (int j = 0; j < am.length(); j++) {
                        m.amps[j] = (float) am.getDouble(j);
                    }
                }
                if (m.asset != null && m.asset.startsWith("/") && !new File(m.asset).exists()) {
                    continue;
                }
                if (m.file != null && !new File(m.file).exists()) {
                    continue;
                }
                msgs.add(m);
            }
        } catch (Exception ignored) {
            // First visit, or an unreadable file: start with an empty chat.
        }
    }

    private void save() {
        try {
            JSONArray a = new JSONArray();
            for (Msg m : msgs) {
                JSONObject o = new JSONObject();
                o.put("out", m.out);
                o.put("time", m.time);
                o.put("dur", m.durMs);
                if (m.text != null) {
                    o.put("text", m.text);
                }
                if (m.file != null) {
                    o.put("file", m.file);
                }
                if (m.asset != null) {
                    o.put("asset", m.asset);
                }
                if (m.amps != null) {
                    JSONArray am = new JSONArray();
                    for (float f : m.amps) {
                        am.put(Math.round(f * 100) / 100.0);
                    }
                    o.put("amps", am);
                }
                a.put(o);
            }
            Files.write(storeFile().toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        cancelled = true;
        stopRecording();
        stopPlayback();
        main.removeCallbacksAndMessages("reply");
        if (status != null) {
            status.setText("online");
        }
    }

    // ---------------------------------------------------------------- helpers

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private TextView label(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private static String clock(int ms) {
        int s = Math.max(0, ms) / 1000;
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    private static GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    private GradientDrawable round(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    /** The small line icons of the chat screen, drawn so no image files are needed. */
    private static final class Glyph extends Drawable {
        static final int BACK = 0;
        static final int MIC = 1;
        static final int SEND = 2;
        static final int PLAY = 3;
        static final int PAUSE = 4;
        static final int TICKS = 5;
        static final int DOTS = 6;
        static final int PHONE = 7;
        static final int VIDEO = 8;
        static final int SMILE = 9;
        static final int CLIP = 10;
        static final int CAMERA = 11;
        static final int PERSON = 12;

        private final int kind;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

        Glyph(int kind, int color) {
            this.kind = kind;
            fill.setColor(color);
            line.setColor(color);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        public void draw(Canvas c) {
            float w = getBounds().width();
            float h = getBounds().height();
            float s = Math.min(w, h);
            c.save();
            c.translate(getBounds().left + (w - s) / 2, getBounds().top + (h - s) / 2);
            line.setStrokeWidth(s * 0.09f);
            Path p = new Path();
            switch (kind) {
                case BACK:
                    c.drawLine(s * 0.2f, s * 0.5f, s * 0.82f, s * 0.5f, line);
                    c.drawLine(s * 0.2f, s * 0.5f, s * 0.48f, s * 0.22f, line);
                    c.drawLine(s * 0.2f, s * 0.5f, s * 0.48f, s * 0.78f, line);
                    break;
                case MIC:
                    c.drawRoundRect(s * 0.38f, s * 0.1f, s * 0.62f, s * 0.6f, s * 0.12f, s * 0.12f, fill);
                    c.drawArc(s * 0.24f, s * 0.2f, s * 0.76f, s * 0.74f, 0, 180, false, line);
                    c.drawLine(s * 0.5f, s * 0.74f, s * 0.5f, s * 0.9f, line);
                    break;
                case SEND:
                    p.moveTo(s * 0.14f, s * 0.14f);
                    p.lineTo(s * 0.92f, s * 0.5f);
                    p.lineTo(s * 0.14f, s * 0.86f);
                    p.lineTo(s * 0.14f, s * 0.58f);
                    p.lineTo(s * 0.62f, s * 0.5f);
                    p.lineTo(s * 0.14f, s * 0.42f);
                    p.close();
                    c.drawPath(p, fill);
                    break;
                case PLAY:
                    p.moveTo(s * 0.26f, s * 0.14f);
                    p.lineTo(s * 0.86f, s * 0.5f);
                    p.lineTo(s * 0.26f, s * 0.86f);
                    p.close();
                    c.drawPath(p, fill);
                    break;
                case PAUSE:
                    c.drawRoundRect(s * 0.22f, s * 0.16f, s * 0.42f, s * 0.84f, s * 0.04f, s * 0.04f, fill);
                    c.drawRoundRect(s * 0.58f, s * 0.16f, s * 0.78f, s * 0.84f, s * 0.04f, s * 0.04f, fill);
                    break;
                case TICKS:
                    line.setStrokeWidth(h * 0.14f);
                    c.restore();
                    c.save();
                    c.translate(getBounds().left, getBounds().top);
                    c.drawLine(w * 0.1f, h * 0.55f, w * 0.4f, h * 0.85f, line);
                    c.drawLine(w * 0.4f, h * 0.85f, w * 0.9f, h * 0.15f, line);
                    break;
                case DOTS:
                    for (float y : new float[]{0.22f, 0.5f, 0.78f}) {
                        c.drawCircle(s * 0.5f, s * y, s * 0.085f, fill);
                    }
                    break;
                case PHONE:
                    p.moveTo(s * 0.26f, s * 0.14f);
                    p.quadTo(s * 0.12f, s * 0.86f, s * 0.86f, s * 0.74f);
                    line.setStrokeWidth(s * 0.17f);
                    c.drawPath(p, line);
                    break;
                case VIDEO:
                    c.drawRoundRect(s * 0.1f, s * 0.27f, s * 0.64f, s * 0.73f, s * 0.08f, s * 0.08f, fill);
                    p.moveTo(s * 0.68f, s * 0.47f);
                    p.lineTo(s * 0.92f, s * 0.29f);
                    p.lineTo(s * 0.92f, s * 0.71f);
                    p.lineTo(s * 0.68f, s * 0.53f);
                    p.close();
                    c.drawPath(p, fill);
                    break;
                case SMILE:
                    line.setStrokeWidth(s * 0.075f);
                    c.drawCircle(s * 0.5f, s * 0.5f, s * 0.4f, line);
                    c.drawCircle(s * 0.36f, s * 0.42f, s * 0.05f, fill);
                    c.drawCircle(s * 0.64f, s * 0.42f, s * 0.05f, fill);
                    c.drawArc(s * 0.3f, s * 0.36f, s * 0.7f, s * 0.72f, 20, 140, false, line);
                    break;
                case CLIP:
                    line.setStrokeWidth(s * 0.075f);
                    c.rotate(40, s / 2, s / 2);
                    c.drawRoundRect(s * 0.36f, s * 0.08f, s * 0.64f, s * 0.92f, s * 0.14f, s * 0.14f, line);
                    c.drawLine(s * 0.5f, s * 0.3f, s * 0.5f, s * 0.7f, line);
                    break;
                case CAMERA:
                    line.setStrokeWidth(s * 0.075f);
                    c.drawRoundRect(s * 0.08f, s * 0.26f, s * 0.92f, s * 0.84f, s * 0.1f, s * 0.1f, line);
                    c.drawRoundRect(s * 0.34f, s * 0.14f, s * 0.66f, s * 0.28f, s * 0.04f, s * 0.04f, fill);
                    c.drawCircle(s * 0.5f, s * 0.55f, s * 0.15f, line);
                    break;
                default: // PERSON
                    c.drawCircle(s * 0.5f, s * 0.38f, s * 0.19f, fill);
                    c.drawArc(s * 0.14f, s * 0.62f, s * 0.86f, s * 1.3f, 180, 180, true, fill);
                    break;
            }
            c.restore();
        }

        @Override
        public void setAlpha(int alpha) {
            fill.setAlpha(alpha);
            line.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter f) {
            fill.setColorFilter(f);
            line.setColorFilter(f);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
