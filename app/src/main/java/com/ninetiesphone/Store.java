package com.ninetiesphone;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Everything the parent configures, kept in private app storage. */
final class Store {
    static final class Call {
        final String name;
        /** "male" or "female": which voice answers when the name has no voice of its own. */
        final String voice;

        Call(String name, String voice) {
            this.name = name;
            this.voice = "male".equals(voice) ? "male" : "female";
        }
    }

    private final SharedPreferences p;

    Store(Context c) {
        p = c.getSharedPreferences("kid", Context.MODE_PRIVATE);
    }

    boolean hasPin() {
        return p.contains("pin_hash");
    }

    void setPin(String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String s = Base64.encodeToString(salt, Base64.NO_WRAP);
        p.edit().putString("pin_salt", s).putString("pin_hash", hash(s, pin)).apply();
    }

    boolean checkPin(String pin) {
        String s = p.getString("pin_salt", "");
        return hasPin() && hash(s, pin).equals(p.getString("pin_hash", ""));
    }

    private static String hash(String salt, String pin) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] out = (salt + ":" + pin).getBytes(StandardCharsets.UTF_8);
            for (int i = 0; i < 20000; i++) {
                out = d.digest(out);
            }
            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** The child's first name, or an empty string when the family chose not to give one. */
    String childName() {
        return p.getString("child", "").trim();
    }

    void setChildName(String name) {
        p.edit().putString("child", name == null ? "" : name.trim()).apply();
    }

    boolean kidMode() {
        return p.getBoolean("kid_mode", true);
    }

    void setKidMode(boolean on) {
        p.edit().putBoolean("kid_mode", on).apply();
    }

    Set<String> apps() {
        return new HashSet<>(p.getStringSet("apps", new HashSet<>()));
    }

    void setApps(Set<String> apps) {
        p.edit().putStringSet("apps", new HashSet<>(apps)).apply();
    }

    List<Call> calls() {
        List<Call> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("calls", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Call(o.getString("name"), o.optString("voice", "female")));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    void setCalls(List<Call> calls) {
        JSONArray a = new JSONArray();
        try {
            for (Call c : calls) {
                a.put(new JSONObject().put("name", c.name).put("voice", c.voice));
            }
        } catch (Exception ignored) {
        }
        p.edit().putString("calls", a.toString()).apply();
    }

    /** Folder the parent copies videos into: Movies/90sPhone on the phone's storage. */
    static File videoDir() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "90sPhone");
    }
}
