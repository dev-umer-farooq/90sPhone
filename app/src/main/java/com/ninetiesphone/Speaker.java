package com.ninetiesphone;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Says words out loud with the phone's own text-to-speech voice, so the app ships no voice
 * recordings of its own. If the phone has no speech engine the words are simply skipped and
 * whatever was waiting for them carries on.
 */
final class Speaker {
    private static Speaker instance;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Runnable> waiting = new HashMap<>();
    private TextToSpeech tts;
    private boolean ready;
    private boolean failed;
    private Runnable pending;
    private int serial;

    static synchronized Speaker get(Context c) {
        if (instance == null) {
            instance = new Speaker(c.getApplicationContext());
        }
        return instance;
    }

    private Speaker(Context c) {
        tts = new TextToSpeech(c, status -> main.post(() -> {
            if (status == TextToSpeech.SUCCESS) {
                ready = true;
                // The built-in words are English; fall back to the phone's language if needed.
                if (tts.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE) {
                    tts.setLanguage(Locale.US);
                }
                tts.setSpeechRate(0.9f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String id) {
                    }

                    @Override
                    public void onDone(String id) {
                        finished(id);
                    }

                    @Override
                    public void onError(String id) {
                        finished(id);
                    }
                });
            } else {
                failed = true;
            }
            if (pending != null) {
                Runnable r = pending;
                pending = null;
                r.run();
            }
        }));
    }

    private void finished(String id) {
        main.post(() -> {
            Runnable after = waiting.remove(id);
            if (after != null) {
                after.run();
            }
        });
    }

    /** Speaks the text; {@code pitch} 1 is normal, lower is deeper. Runs {@code after} when done. */
    void speak(String text, float pitch, Runnable after) {
        if (failed) {
            if (after != null) {
                main.post(after);
            }
            return;
        }
        if (!ready) {
            // Still starting up: say it as soon as the engine is there (latest request wins).
            pending = () -> speak(text, pitch, after);
            return;
        }
        waiting.clear();
        String id = "u" + (serial++);
        if (after != null) {
            waiting.put(id, after);
        }
        tts.setPitch(pitch);
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, new Bundle(), id) != TextToSpeech.SUCCESS) {
            finished(id);
        }
    }

    void stop() {
        pending = null;
        waiting.clear();
        if (ready) {
            tts.stop();
        }
    }
}
