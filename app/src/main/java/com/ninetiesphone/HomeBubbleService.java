package com.ninetiesphone;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;

/**
 * The big round back button that floats over whatever app the child opened, because this
 * phone ignores the system Home button while it is locked to kid mode.
 */
public class HomeBubbleService extends Service {
    private ImageView bubble;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("bubble", "Home button",
                NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "bubble")
                .setSmallIcon(android.R.drawable.star_on)
                .setContentTitle("90sPhone")
                .build());
        if (bubble == null) {
            show();
        }
        return START_NOT_STICKY;
    }

    private void show() {
        bubble = Ui.backView(this);
        bubble.setAlpha(0.9f);
        bubble.setOnClickListener(v -> {
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .setClass(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            stopSelf();
        });
        int size = Ui.dp(this, Ui.BACK_SIZE_DP);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        // Bottom-left, exactly where the back button sits on the app's own screens.
        lp.gravity = Gravity.BOTTOM | Gravity.START;
        lp.x = Ui.dp(this, Ui.BACK_LEFT_DP);
        lp.y = Ui.dp(this, Ui.BACK_BOTTOM_DP);
        try {
            getSystemService(WindowManager.class).addView(bubble, lp);
        } catch (RuntimeException e) {
            bubble = null;
        }
    }

    @Override
    public void onDestroy() {
        if (bubble != null) {
            try {
                getSystemService(WindowManager.class).removeView(bubble);
            } catch (RuntimeException ignored) {
            }
            bubble = null;
        }
        super.onDestroy();
    }
}
