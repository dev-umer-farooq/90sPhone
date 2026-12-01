package com.ninetiesphone;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * The app-drawer icon. It only hands over to the home screen as a real Home launch, so the
 * system treats this app as the home task and the Home button always leads back to it.
 */
public class EntryActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .setClass(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }
}
