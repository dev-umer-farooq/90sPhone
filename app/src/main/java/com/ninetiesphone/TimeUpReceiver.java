package com.ninetiesphone;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires when a screen-time budget runs out: locks the apps and brings the home screen back. */
public class TimeUpReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Limits.timeUp(c);
        Kiosk.applyTimedLock(c, new Store(c));
        c.startActivity(new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("timeup", true));
    }
}
