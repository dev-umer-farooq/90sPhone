package com.ninetiesphone;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import java.util.LinkedHashSet;
import java.util.Set;

/** Locks the phone to this launcher and the allowed apps when the app is device owner. */
final class Kiosk {
    private Kiosk() {
    }

    static ComponentName admin(Context c) {
        return new ComponentName(c, AdminReceiver.class);
    }

    static boolean isOwner(Context c) {
        DevicePolicyManager d = c.getSystemService(DevicePolicyManager.class);
        return d != null && d.isDeviceOwnerApp(c.getPackageName());
    }

    static boolean isLocked(Context c) {
        ActivityManager am = c.getSystemService(ActivityManager.class);
        return am != null && am.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
    }

    /** Grants this app the permissions it needs without a prompt (device owner only). */
    static void grantOwnPermissions(Context c) {
        if (!isOwner(c)) {
            return;
        }
        DevicePolicyManager d = c.getSystemService(DevicePolicyManager.class);
        for (String perm : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO}) {
            d.setPermissionGrantState(admin(c), c.getPackageName(), perm,
                    DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
        }
    }

    static void lock(Activity a, Store store) {
        if (!isOwner(a)) {
            return;
        }
        DevicePolicyManager d = a.getSystemService(DevicePolicyManager.class);
        ComponentName admin = admin(a);

        applyTimedLock(a, store);
        d.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS);

        IntentFilter home = new IntentFilter(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addCategory(Intent.CATEGORY_DEFAULT);
        d.addPersistentPreferredActivity(admin, home, new ComponentName(a, MainActivity.class));

        if (!isLocked(a)) {
            try {
                a.startLockTask();
            } catch (RuntimeException ignored) {
                // Activity not in the foreground yet; onResume will try again.
            }
        }
    }

    /**
     * Sets which apps kid mode may open. When the apps budget is used up, the chosen apps
     * leave the list (which closes them if they are open) and are suspended until a parent
     * approves more time.
     */
    static void applyTimedLock(Context c, Store store) {
        if (!isOwner(c)) {
            return;
        }
        DevicePolicyManager d = c.getSystemService(DevicePolicyManager.class);
        boolean locked = Limits.locked(c, Limits.APPS);
        Set<String> pkgs = new LinkedHashSet<>();
        pkgs.add(c.getPackageName());
        for (String pkg : store.apps()) {
            if (!(locked && Limits.isTimed(pkg))) {
                pkgs.add(pkg);
            }
        }
        // Sign-in and update screens inside the allowed apps come from Play services.
        pkgs.add("com.google.android.gms");
        d.setLockTaskPackages(admin(c), pkgs.toArray(new String[0]));
        try {
            d.setPackagesSuspended(admin(c), store.apps().toArray(new String[0]), locked && store.kidMode());
        } catch (RuntimeException ignored) {
            // A timed app that is not installed cannot be suspended; nothing to do.
        }
    }

    /** Gives up device-owner status entirely, so the phone is no longer managed by this app. */
    static void removeOwner(Activity a) {
        unlock(a);
        if (isOwner(a)) {
            a.getSystemService(DevicePolicyManager.class).clearDeviceOwnerApp(a.getPackageName());
        }
    }

    static void unlock(Activity a) {
        if (isLocked(a)) {
            try {
                a.stopLockTask();
            } catch (RuntimeException ignored) {
            }
        }
        if (isOwner(a)) {
            DevicePolicyManager d = a.getSystemService(DevicePolicyManager.class);
            d.clearPackagePersistentPreferredActivities(admin(a), a.getPackageName());
            try {
                d.setPackagesSuspended(admin(a), new Store(a).apps().toArray(new String[0]), false);
            } catch (RuntimeException ignored) {
            }
        }
    }
}
