package com.ninetiesphone;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public class AdminReceiver extends DeviceAdminReceiver {
    /**
     * Called just before the lock is removed from outside the app (scripts/unlock.sh), while the
     * app may still use its owner rights: undo everything the lock set, so the phone's own launcher
     * is Home again and the apps the parent allowed are no longer suspended.
     */
    @Override
    public void onDisabled(Context c, Intent intent) {
        DevicePolicyManager d = c.getSystemService(DevicePolicyManager.class);
        ComponentName admin = new ComponentName(c, AdminReceiver.class);
        try {
            d.clearPackagePersistentPreferredActivities(admin, c.getPackageName());
            d.setPackagesSuspended(admin, new Store(c).apps().toArray(new String[0]), false);
            d.setLockTaskPackages(admin, new String[0]);
        } catch (RuntimeException ignored) {
            // no longer the owner: nothing left to undo
        }
    }
}
