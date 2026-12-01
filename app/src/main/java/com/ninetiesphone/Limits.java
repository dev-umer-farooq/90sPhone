package com.ninetiesphone;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;


/**
 * Screen-time budgets. There are two, each with its own clock: {@link #APPS} for the other
 * apps the parent put on the home screen, and {@link #VID} for the "My videos" section. Time counts from opening one
 * until the child is back on the home screen. When a budget is used up its tile disappears
 * from the home screen until a parent gives fresh time from the parent screen. "My videos"
 * also comes back by itself: two hours after the child last watched, its budget is full again.
 */
final class Limits {
    static final String APPS = "apps";
    static final String VID = "vid";
    static final int[] CHOICES_MIN = {10, 15, 20, 30, 45, 60};
    /** How long after the last watching "My videos" gets a full budget again. */
    static final long VID_RETURN_MS = 2 * 60 * 60_000L;

    private Limits() {
    }

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("limits", Context.MODE_PRIVATE);
    }

    /** Every app the parent adds to the home screen shares the one "apps" budget. */
    static boolean isTimed(String pkg) {
        return true;
    }

    static int limitMin(Context c, String g) {
        return p(c).getInt(g + "_limit_min", VID.equals(g) ? 20 : 30);
    }

    static void setLimitMin(Context c, String g, int min) {
        p(c).edit().putInt(g + "_limit_min", min).apply();
    }

    static boolean locked(Context c, String g) {
        refill(c, g);
        return p(c).getBoolean(g + "_locked", false);
    }

    /** Gives "My videos" its full budget back once the rest period since last watching is over. */
    private static void refill(Context c, String g) {
        if (!VID.equals(g)) {
            return;
        }
        SharedPreferences sp = p(c);
        long stamp = sp.getLong(g + "_stamp", 0);
        long now = System.currentTimeMillis();
        if (stamp == 0) {
            // Used before this rule existed: the rest period starts now.
            if (sp.getLong(g + "_used_ms", 0) > 0 && sp.getLong("session_start", 0) == 0) {
                sp.edit().putLong(g + "_stamp", now).apply();
            }
        } else if (now - stamp >= VID_RETURN_MS || now < stamp) {
            sp.edit().putLong(g + "_used_ms", 0).putBoolean(g + "_locked", false)
                    .putLong(g + "_stamp", 0).apply();
        }
    }

    /** Milliseconds until a hidden "My videos" tile returns by itself; 0 when nothing is pending. */
    static long msUntilReturn(Context c, String g) {
        if (!locked(c, g)) {
            return 0;
        }
        long stamp = p(c).getLong(g + "_stamp", 0);
        return stamp == 0 ? 0 : Math.max(1000, stamp + VID_RETURN_MS - System.currentTimeMillis());
    }

    static long remainingMs(Context c, String g) {
        return Math.max(0, limitMin(c, g) * 60_000L - p(c).getLong(g + "_used_ms", 0));
    }

    /** Called right before timed content opens: starts that clock and arms the time-up alarm. */
    static void startSession(Context c, String g) {
        refill(c, g);
        long now = SystemClock.elapsedRealtime();
        p(c).edit().putLong("session_start", now).putString("session_group", g).apply();
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long at = now + remainingMs(c, g);
        if (am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, alarm(c));
        } else {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, alarm(c));
        }
    }

    /** Called when the child is back on the home screen: books the time that was used. */
    static void endSession(Context c) {
        long start = p(c).getLong("session_start", 0);
        String g = p(c).getString("session_group", null);
        if (start == 0 || g == null) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        // After a reboot the clock restarts, so a start time in the "future" counts as nothing.
        long spent = now >= start ? now - start : 0;
        long used = p(c).getLong(g + "_used_ms", 0) + spent;
        SharedPreferences.Editor e = p(c).edit().putLong("session_start", 0)
                .remove("session_group").putLong(g + "_used_ms", used)
                .putLong(g + "_stamp", System.currentTimeMillis());
        if (used >= limitMin(c, g) * 60_000L) {
            e.putBoolean(g + "_locked", true);
        }
        e.apply();
        c.getSystemService(AlarmManager.class).cancel(alarm(c));
    }

    /** The alarm fired: the budget that was running is used up. */
    static void timeUp(Context c) {
        String g = p(c).getString("session_group", null);
        if (g == null) {
            return;
        }
        p(c).edit().putLong("session_start", 0).remove("session_group")
                .putLong(g + "_used_ms", limitMin(c, g) * 60_000L)
                .putBoolean(g + "_locked", true)
                .putLong(g + "_stamp", System.currentTimeMillis()).apply();
    }

    /** A parent gave more time: a fresh budget for that group. */
    static void unlock(Context c, String g) {
        p(c).edit().putLong(g + "_used_ms", 0).putBoolean(g + "_locked", false)
                .putLong(g + "_stamp", 0).apply();
    }

    private static PendingIntent alarm(Context c) {
        return PendingIntent.getBroadcast(c, 1, new Intent(c, TimeUpReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
