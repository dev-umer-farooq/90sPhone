package com.ninetiesphone;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * One sound at a time; a new sound replaces whatever was playing. Sound effects, animal
 * recordings and spoken words are bundled files (spoken words in {@code assets/voice}, made by
 * {@code scripts/voices/make_voices.py}); words without a clip fall back to the phone's speech voice.
 */
final class Sound {
    private static Set<String> voiceClips;

    private final Context c;
    private MediaPlayer player;

    Sound(Context c) {
        this.c = c.getApplicationContext();
    }

    /**
     * Points a player at a sound: an absolute path is a file (a family recording, a voice note),
     * anything else a bundled asset.
     */
    static void setSource(Context c, MediaPlayer mp, String source) throws IOException {
        if (source.startsWith("/")) {
            mp.setDataSource(source);
        } else {
            try (AssetFileDescriptor afd = c.getAssets().openFd(source)) {
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            }
        }
    }

    /** The bundled clip that says these words, or null. "A for Apple." is voice/a_for_apple.m4a. */
    static String voiceClip(Context c, String text) {
        synchronized (Sound.class) {
            if (voiceClips == null) {
                voiceClips = new HashSet<>();
                try {
                    String[] names = c.getAssets().list("voice");
                    if (names != null) {
                        voiceClips.addAll(Arrays.asList(names));
                    }
                } catch (IOException ignored) {
                    // no bundled voice: everything is spoken by the phone
                }
            }
        }
        String name = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "") + ".m4a";
        return voiceClips.contains(name) ? "voice/" + name : null;
    }

    void play(String asset) {
        play(asset, null);
    }

    /** Plays a bundled file and runs {@code after} once it finishes (also if it cannot play). */
    void play(String asset, Runnable after) {
        stop();
        try {
            MediaPlayer mp = new MediaPlayer();
            player = mp;
            setSource(c, mp, asset);
            mp.setOnCompletionListener(done -> {
                if (player == mp && after != null) {
                    after.run();
                }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            stop();
            if (after != null) {
                after.run();
            }
        }
    }

    void say(String text) {
        say(text, null);
    }

    /** Says the words (bundled clip, else the phone's voice) and runs {@code after} once they are said. */
    void say(String text, Runnable after) {
        String clip = voiceClip(c, text);
        if (clip != null) {
            play(clip, after);
            return;
        }
        stop();
        Speaker.get(c).speak(text, 1f, after);
    }

    void stop() {
        if (player != null) {
            player.release();
            player = null;
        }
        Speaker.get(c).stop();
    }
}
