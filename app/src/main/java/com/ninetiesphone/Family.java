package com.ninetiesphone;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The family's own, optional material: a photo and recorded phrases per person, plus a small
 * settings file. All of it lives in the app's private storage under {@code files/family}:
 *
 * <pre>
 * family/family.json           settings written by scripts/family.sh (read once, then renamed)
 * family/faces/&lt;person&gt;.jpg     picture for that person's call button
 * family/voices/&lt;person&gt;/N.m4a  that person's recorded phrases, played in order
 * </pre>
 *
 * Nothing here is required. Without a photo the button shows the first letter of the name;
 * without recordings the phone's own speech voice says a few friendly lines.
 */
final class Family {
    private Family() {
    }

    static File dir(Context c) {
        return new File(c.getFilesDir(), "family");
    }

    /** File-system name for a person: lower case, anything unusual becomes an underscore. */
    static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    static File face(Context c, String name) {
        for (String ext : new String[]{"jpg", "jpeg", "png", "webp"}) {
            File f = new File(dir(c), "faces/" + key(name) + "." + ext);
            if (f.isFile()) {
                return f;
            }
        }
        return null;
    }

    static File voiceDir(Context c, String name) {
        return new File(dir(c), "voices/" + key(name));
    }

    /** The person's recorded phrases as file paths, in name order; empty when there are none. */
    static List<String> voices(Context c, String name) {
        List<String> out = new ArrayList<>();
        File[] files = voiceDir(c, name).listFiles();
        if (files != null) {
            Arrays.sort(files);
            for (File f : files) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (f.isFile() && f.length() > 0 && !n.startsWith(".") && (n.endsWith(".m4a") || n.endsWith(".mp3")
                        || n.endsWith(".ogg") || n.endsWith(".wav") || n.endsWith(".aac"))) {
                    out.add(f.getAbsolutePath());
                }
            }
        }
        return out;
    }

    /**
     * Takes the next {@code count} items from a rotating deck: every item gets its turn before
     * any repeats, the order is shuffled again for each pass, and the place in the deck is
     * remembered (per {@code deck} name) between calls and chats.
     */
    static List<String> rotate(Context c, String deck, List<String> all, int count) {
        List<String> out = new ArrayList<>();
        if (all.isEmpty()) {
            return out;
        }
        android.content.SharedPreferences p = c.getSharedPreferences("rotation", Context.MODE_PRIVATE);
        long pos = p.getLong(deck, 0);
        int n = all.size();
        for (int i = 0; i < Math.min(count, n); i++, pos++) {
            List<String> order = new ArrayList<>(all);
            java.util.Collections.shuffle(order, new java.util.Random(pos / n * 7919 + n));
            out.add(order.get((int) (pos % n)));
        }
        p.edit().putLong(deck, pos).apply();
        return out;
    }

    /** The next {@code count} of this person's own recordings, rotating; empty when there are none. */
    static List<String> nextRecordings(Context c, String name, int count) {
        return rotate(c, "rec_" + key(name), voices(c, name), count);
    }

    /** The bundled caller lines (assets/voice/call_male_N.m4a or call_female_N.m4a), in order. */
    static List<String> bundledLines(Context c, String voice) {
        String prefix = "call_" + ("male".equals(voice) ? "male" : "female") + "_";
        List<String> out = new ArrayList<>();
        for (int i = 1; ; i++) {
            String asset = "voice/" + prefix + i + ".m4a";
            try {
                c.getAssets().openFd(asset).close();
            } catch (Exception e) {
                return out;
            }
            out.add(asset);
        }
    }

    /**
     * Applies a settings file dropped in by the setup script, once. Every field is optional:
     * {@code {"child": "Sam", "people": [{"name": "Mum", "voice": "female"}],
     * "videoMinutes": 20, "appMinutes": 30}}.
     */
    static void importSettings(Context c, Store store) {
        File f = new File(dir(c), "family.json");
        if (!f.isFile()) {
            return;
        }
        try {
            JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            if (o.has("child")) {
                store.setChildName(o.optString("child", ""));
            }
            JSONArray people = o.optJSONArray("people");
            if (people != null) {
                List<Store.Call> calls = new ArrayList<>();
                for (int i = 0; i < people.length(); i++) {
                    JSONObject p = people.getJSONObject(i);
                    String name = p.optString("name", "").trim();
                    if (!name.isEmpty()) {
                        calls.add(new Store.Call(name, p.optString("voice", "female")));
                    }
                }
                store.setCalls(calls);
            }
            if (o.has("videoMinutes")) {
                Limits.setLimitMin(c, Limits.VID, Math.max(1, o.optInt("videoMinutes", 20)));
            }
            if (o.has("appMinutes")) {
                Limits.setLimitMin(c, Limits.APPS, Math.max(1, o.optInt("appMinutes", 30)));
            }
        } catch (Exception ignored) {
            // An unreadable file changes nothing.
        }
        f.renameTo(new File(dir(c), "family.applied.json"));
    }
}
